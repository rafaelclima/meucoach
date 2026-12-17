package com.meucoach.proxy

import com.meucoach.core.coach.contract.CoachSystemPrompts
import io.ktor.client.HttpClient
import io.ktor.client.engine.cio.CIO
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.timeout
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.application.call
import io.ktor.server.engine.embeddedServer
import io.ktor.server.netty.Netty
import io.ktor.server.request.receiveChannel
import io.ktor.server.response.respondText
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.routing
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.supervisorScope
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import java.nio.file.Path
import java.security.MessageDigest
import kotlin.coroutines.cancellation.CancellationException

/** Minimum accepted proxy token length (T-02): shorter secrets are brute-forceable. */
internal const val MIN_PROXY_TOKEN_LENGTH = 32

internal fun requireProxyToken(token: String) {
    require(token.isNotBlank()) { "COACH_PROXY_TOKEN required" }
    require(token.length >= MIN_PROXY_TOKEN_LENGTH) {
        "COACH_PROXY_TOKEN must be at least $MIN_PROXY_TOKEN_LENGTH characters (rotate it: openssl rand -hex 32)"
    }
}

internal fun isAuthorized(provided: String?, expected: String): Boolean {
    if (provided.isNullOrEmpty()) return false
    return MessageDigest.isEqual(
        provided.toByteArray(Charsets.UTF_8),
        expected.toByteArray(Charsets.UTF_8),
    )
}

/**
 * Health payload (T-04). The default (no probe) only reports what the process
 * itself knows — the configured chain — so the Docker healthcheck can never
 * flap on a third-party outage. Reachability is included only when the caller
 * asked for a probe. No spend/secret data ever leaves here (unauthenticated).
 */
internal fun healthReport(
    labels: List<String>,
    reachability: Map<String, Boolean>? = null,
): Pair<HttpStatusCode, String> {
    if (labels.isEmpty()) {
        return HttpStatusCode.ServiceUnavailable to "degraded upstreams=none"
    }
    val lines = mutableListOf("ok upstreams=${labels.joinToString(",")}")
    for (label in labels) {
        val suffix = if (reachability == null) {
            "configured"
        } else {
            "configured reachable=${reachability[label] == true}"
        }
        lines += "upstream $label $suffix"
    }
    return HttpStatusCode.OK to lines.joinToString("\n")
}

/** Any HTTP response within the deadline counts as reachable; errors/timeouts do not. */
internal suspend fun probeUpstream(client: HttpClient, url: String): Boolean =
    withTimeoutOrNull(2_000) { runCatching { client.get(url) }.isSuccess } ?: false

fun main() {
    val port = System.getenv("PORT")?.toIntOrNull() ?: 8080
    val openRouterKey = System.getenv("OPENROUTER_API_KEY").orEmpty()
    val proxyToken = System.getenv("COACH_PROXY_TOKEN").orEmpty()
    val models = System.getenv("OPENROUTER_MODELS")?.split(",")
        ?.map { it.trim() }
        ?.filter { it.isNotBlank() }
        ?.takeIf { it.isNotEmpty() }
        ?: System.getenv("OPENROUTER_MODEL")?.takeIf { it.isNotBlank() }?.let(::listOf)
        ?: DEFAULT_MODELS
    val goUrl = System.getenv("COACH_GO_URL")?.takeIf { it.isNotBlank() }
        ?: DEFAULT_GO_URL
    val goKey = System.getenv("COACH_GO_API_KEY").orEmpty()
    val goModels = System.getenv("COACH_GO_MODELS")?.split(",")
        ?.map { it.trim() }
        ?.filter { it.isNotBlank() }
        ?.takeIf { it.isNotEmpty() }
        ?: DEFAULT_GO_MODELS
    val deepSeekUrl = System.getenv("DEEPSEEK_URL")?.takeIf { it.isNotBlank() }
        ?: DEFAULT_DEEPSEEK_URL
    val deepSeekKey = System.getenv("DEEPSEEK_API_KEY").orEmpty()
    val deepSeekModels = System.getenv("DEEPSEEK_MODELS")?.split(",")
        ?.map { it.trim() }
        ?.filter { it.isNotBlank() }
        ?.takeIf { it.isNotEmpty() }
        ?: DEFAULT_DEEPSEEK_MODELS
    val deepSeekPolicy = DeepSeekPolicy(
        routineModel = deepSeekModels.first(),
        openModel = System.getenv("DEEPSEEK_OPEN_MODEL")?.takeIf { it.isNotBlank() },
        routineThinking = parseDeepSeekThinking(System.getenv("DEEPSEEK_THINKING")),
        openThinking = parseDeepSeekThinking(System.getenv("DEEPSEEK_OPEN_THINKING")),
    )
    require(openRouterKey.isNotBlank() || goKey.isNotBlank() || deepSeekKey.isNotBlank()) {
        "DEEPSEEK_API_KEY, OPENROUTER_API_KEY or COACH_GO_API_KEY required"
    }
    requireProxyToken(proxyToken)
    val chain = buildChain(
        openRouterKey = openRouterKey,
        openRouterModels = models,
        goUrl = goUrl,
        goKey = goKey,
        goModels = goModels,
        deepSeekUrl = deepSeekUrl,
        deepSeekKey = deepSeekKey,
        deepSeekModels = deepSeekModels,
    )
    println(
        "coach upstreams=${chain.joinToString(",") { it.label }} " +
            "deepseekModels=${deepSeekModels.joinToString(",")} " +
            "deepseekOpenModel=${deepSeekPolicy.openModel ?: "-"} " +
            "deepseekThinking=${deepSeekPolicy.routineThinking.name.lowercase()} " +
            "deepseekOpenThinking=${deepSeekPolicy.openThinking.name.lowercase()}",
    )
    val monthlyBudgetUsd = System.getenv("COACH_MONTHLY_BUDGET_USD")?.toDoubleOrNull() ?: 10.0
    // The budget tracker is created after the upstream client (T-04): its
    // alert webhook reuses that client.
    val upstreamTimeoutMs = System.getenv("COACH_UPSTREAM_TIMEOUT_MS")?.toLongOrNull()
        ?: System.getenv("OPENROUTER_TIMEOUT_MS")?.toLongOrNull()
        ?: 15_000
    val freeAnswerTimeoutMs = System.getenv("COACH_FREE_ANSWER_TIMEOUT_MS")?.toLongOrNull()
        ?.takeIf { it > 0 }
        ?: FREE_ANSWER_TIMEOUT_MS
    val freeAnswerBudgetMs = System.getenv("COACH_FREE_ANSWER_BUDGET_MS")?.toLongOrNull()
        ?.takeIf { it > 0 }
        ?: FREE_ANSWER_BUDGET_MS
    // T-03: abuse ceilings. Defaults fit the fact-pack payloads the app sends
    // (tens of KB) and a single-tenant proxy behind Dokploy/Traefik.
    val maxBodyBytes = System.getenv("COACH_MAX_BODY_BYTES")?.toIntOrNull()
        ?.takeIf { it > 0 }
        ?: DEFAULT_MAX_BODY_BYTES
    val rateLimit = System.getenv("COACH_RATE_LIMIT")?.toIntOrNull()
        ?.takeIf { it > 0 }
        ?: DEFAULT_RATE_LIMIT
    val rateWindowSeconds = System.getenv("COACH_RATE_WINDOW_SECONDS")?.toLongOrNull()
        ?.takeIf { it > 0 }
        ?: DEFAULT_RATE_WINDOW_SECONDS
    val rateLimiter = RateLimiter(
        limit = rateLimit,
        refillPeriodMs = rateWindowSeconds * 1000,
    )
    println("coach limits maxBodyBytes=$maxBodyBytes rateLimit=$rateLimit rateWindowSeconds=$rateWindowSeconds")

    val upstream = HttpClient(CIO) {
        install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) }
        install(HttpTimeout) {
            requestTimeoutMillis = upstreamTimeoutMs
        }
    }

    // T-04: persistent monthly budget (state file + optional webhook alert).
    // Blocking stays opt-in (COACH_BUDGET_BLOCKING=true); default preserves
    // the quality-first, never-block policy documented in CoachBudgetTracker.
    val budgetStateFile = System.getenv("COACH_BUDGET_STATE_FILE")
        ?.takeIf { it.isNotBlank() }
        ?.let(Path::of)
    val budgetAlertWebhookUrl = System.getenv("COACH_BUDGET_ALERT_WEBHOOK_URL")
        ?.takeIf { it.isNotBlank() }
    val budgetBlocking = System.getenv("COACH_BUDGET_BLOCKING")
        ?.equals("true", ignoreCase = true) ?: false
    val budget = monthlyBudgetUsd.takeIf { it > 0.0 }?.let { limit ->
        CoachBudgetTracker(
            limitUsd = limit,
            stateFile = budgetStateFile,
            onAlert = { message ->
                val webhook = budgetAlertWebhookUrl
                if (webhook != null) {
                    Thread {
                        runBlocking {
                            runCatching {
                                upstream.post(webhook) {
                                    header(HttpHeaders.ContentType, ContentType.Application.Json.toString())
                                    setBody(buildJsonObject { put("text", message) }.toString())
                                }
                            }.onFailure { println("coach budget alert webhook failed: ${it.message}") }
                        }
                    }.apply { isDaemon = true }.start()
                }
            },
        )
    }

    embeddedServer(Netty, port = port) {
        routing {
            get("/health") {
                val reachability = if (call.request.queryParameters["probe"] == "true") {
                    chain.associate { it.label to probeUpstream(upstream, it.url) }
                } else {
                    null
                }
                val (status, body) = healthReport(chain.map { it.label }, reachability)
                call.respondText(body, ContentType.Text.Plain, status = status)
            }
            post("/api/v1/coach/{kind}") {
                if (!isAuthorized(call.request.headers["X-Coach-Token"], proxyToken)) {
                    call.respondText("unauthorized", status = HttpStatusCode.Unauthorized)
                    return@post
                }
                val kind = call.parameters["kind"] ?: "explain"
                // T-04: opt-in budget blocking (default off, see tracker doc).
                if (budgetBlocking && budget?.exhausted() == true) {
                    call.respondText(
                        "budget_exhausted",
                        status = HttpStatusCode.ServiceUnavailable,
                    )
                    return@post
                }
                // T-03: per-key rate limit (first forwarded hop when behind the
                // Dokploy/Traefik proxy, else the peer address), then the body
                // ceiling: declared length first, then while streaming.
                val rateKey = call.request.headers["X-Forwarded-For"]
                    ?.substringBefore(',')
                    ?.trim()
                    ?.takeIf { it.isNotBlank() }
                    ?: call.request.local.remoteHost
                if (!rateLimiter.tryAcquire(rateKey)) {
                    call.response.headers.append(
                        HttpHeaders.RetryAfter,
                        rateLimiter.retryAfterSeconds(rateKey).toString(),
                    )
                    call.respondText(
                        "too_many_requests",
                        status = HttpStatusCode.TooManyRequests,
                    )
                    return@post
                }
                val declaredLength = call.request.headers[HttpHeaders.ContentLength]?.toLongOrNull()
                if (declaredLength != null && declaredLength > maxBodyBytes) {
                    call.respondText(
                        "payload_too_large",
                        status = HttpStatusCode.PayloadTooLarge,
                    )
                    return@post
                }
                val payload = call.request.receiveChannel().readTextWithLimit(maxBodyBytes)
                if (payload == null) {
                    call.respondText(
                        "payload_too_large",
                        status = HttpStatusCode.PayloadTooLarge,
                    )
                    return@post
                }
                // F1: repasse mínimo com system prompt de guardrails.
                // Sem log de payload (só status/latência no Dokploy).
                val started = System.currentTimeMillis()
                try {
                    // free-answer is a short rewrite with a 25 s app budget: cap
                    // each attempt and the whole chain below it. explain/review
                    // keep the full per-model timeout.
                    val attemptCapMs =
                        if (kind == "free-answer") freeAnswerTimeoutMs else upstreamTimeoutMs
                    val totalBudgetMs = if (kind == "free-answer") freeAnswerBudgetMs else null
                    val upstream = tryModels(
                        client = upstream,
                        chain = chain,
                        kind = kind,
                        payload = payload,
                        attemptCapMs = attemptCapMs,
                        totalBudgetMs = totalBudgetMs,
                        deepSeekPolicy = deepSeekPolicy,
                        onUsage = { model, usage ->
                            val costUsd = estimateDeepSeekCostUsd(model, usage)
                            println(
                                "coach usage upstream=deepseek model=$model " +
                                    "costUsd=$costUsd",
                            )
                            budget?.record(costUsd)
                        },
                    )
                    if (upstream == null) {
                        call.respondText(
                            """{"error":"all_models_unavailable"}""",
                            ContentType.Application.Json,
                            HttpStatusCode.BadGateway,
                        )
                    } else {
                        call.respondText(
                            upstream.first,
                            ContentType.Application.Json,
                            upstream.second,
                        )
                    }
                } finally {
                    // Intencional: sem log de payload.
                    println("coach kind=$kind latencyMs=${System.currentTimeMillis() - started}")
                }
            }
        }
    }.start(wait = true)
}

/**
 * OpenRouter request body built with kotlinx.serialization so system prompts
 * and payloads containing quotes/newlines can never break the JSON.
 * Manual string interpolation used to emit the inner `{"title":...}` of the
 * system prompts unescaped, which OpenRouter rejected with 400 for explain
 * while review (no inner quotes) kept working.
 *
 * `recentTurns` from the app (Fase 2b, consent v3) travel as chat history:
 * `you` becomes `user` and `coach` becomes `assistant`, between the system
 * prompt and the current payload. The contract stays `{title, body,
 * bullets[]}` and the guardrails stay on the model side.
 */
internal fun buildOpenRouterBody(model: String, kind: String, payload: String): String {
    val system = systemPrompt(kind, payload)
    val history = recentTurnMessages(payload)
    return buildJsonObject {
        put("model", model)
        putJsonArray("messages") {
            addJsonObject {
                put("role", "system")
                put("content", system)
            }
            history.forEach { (role, text) ->
                addJsonObject {
                    put("role", role)
                    put("content", text)
                }
            }
            addJsonObject {
                put("role", "user")
                put("content", payload)
            }
        }
        putJsonObject("response_format") {
            put("type", "json_object")
        }
    }.toString()
}

/**
 * Recent conversational turns of today parsed from the app payload.
 *
 * The app sends `recentTurns: [{role: "you"|"coach", text}]`, sanitized and
 * capped, oldest first, never from another day (ADR 0074). The proxy maps
 * them to OpenAI chat roles (`you` → `user`, `coach` → `assistant`) and
 * caps defensively; anything malformed is ignored instead of breaking the
 * call. No payload is ever logged.
 */
internal fun recentTurnMessages(payload: String): List<Pair<String, String>> {
    val root = try {
        Json.parseToJsonElement(payload).jsonObject
    } catch (_: Exception) {
        return emptyList()
    }
    val rawArray = root["recentTurns"] ?: return emptyList()
    val array = try {
        rawArray.jsonArray
    } catch (_: Exception) {
        return emptyList()
    }
    return array.take(4).mapNotNull { element ->
        val obj = try {
            element.jsonObject
        } catch (_: Exception) {
            return@mapNotNull null
        }
        val role = obj["role"]?.jsonPrimitive?.content?.lowercase() ?: return@mapNotNull null
        val text = obj["text"]?.jsonPrimitive?.content?.trim()?.takeIf { it.isNotBlank() }
            ?: return@mapNotNull null
        val chatRole = when (role) {
            "you", "user" -> "user"
            "coach", "assistant" -> "assistant"
            else -> return@mapNotNull null
        }
        chatRole to text.take(500)
    }
}

/**
 * DeepSeek uses the OpenAI format but exposes an explicit thinking toggle.
 * Routine rewrites keep it disabled (short JSON, low latency); open coaching
 * answers may enable it when the eval proves the quality gain.
 *
 * Like OpenRouter, the recent turns of today travel as chat history between
 * the system prompt and the current payload (Fase 2b, ADR 0074).
 */
internal fun buildDeepSeekBody(
    model: String,
    kind: String,
    payload: String,
    thinking: DeepSeekThinking = DeepSeekThinking.Disabled,
): String = buildJsonObject {
    put("model", model)
    putJsonArray("messages") {
        addJsonObject {
            put("role", "system")
            put("content", systemPrompt(kind, payload))
        }
        recentTurnMessages(payload).forEach { (role, text) ->
            addJsonObject {
                put("role", role)
                put("content", text)
            }
        }
        addJsonObject {
            put("role", "user")
            put("content", payload)
        }
    }
    putJsonObject("response_format") {
        put("type", "json_object")
    }
    when (thinking) {
        DeepSeekThinking.Disabled -> putJsonObject("thinking") {
            put("type", "disabled")
        }

        DeepSeekThinking.Low -> {
            putJsonObject("thinking") { put("type", "enabled") }
            put("reasoning_effort", "low")
        }

        DeepSeekThinking.High -> {
            putJsonObject("thinking") { put("type", "enabled") }
            put("reasoning_effort", "high")
        }
    }
}.toString()

/** Answer mode sent by the app for a structured run analysis (ADR 0078 §7.1). */
internal fun payloadMode(payload: String): String? = runCatching {
    Json.parseToJsonElement(payload).jsonObject["mode"]?.jsonPrimitive?.content
}.getOrNull()?.trim()?.uppercase()

internal fun payloadStartToRun(payload: String): Boolean = runCatching {
    Json.parseToJsonElement(payload).jsonObject["trainingStage"]?.jsonPrimitive?.content == "START_TO_RUN"
}.getOrDefault(false)

internal fun systemPrompt(kind: String, payload: String = ""): String {
    val start = payloadStartToRun(payload)
    return when {
        kind == "free-answer" && payloadMode(payload) == "APPLY" -> CoachSystemPrompts.applyWorkout(start)
        kind == "free-answer" && payloadMode(payload) == "ANALYSIS" -> CoachSystemPrompts.runAnalysis(start)
        kind == "review" -> CoachSystemPrompts.review(start)
        kind == "replan-suggest" -> CoachSystemPrompts.REPLAN
        kind == "free-answer" -> CoachSystemPrompts.freeAnswer(start)
        else -> CoachSystemPrompts.explain(start)
    }
}

/** Thinking tiers supported by the DeepSeek API for this proxy. */
enum class DeepSeekThinking { Disabled, Low, High }

internal fun parseDeepSeekThinking(value: String?): DeepSeekThinking = when (value?.trim()?.lowercase()) {
    "low", "enabled" -> DeepSeekThinking.Low
    "high", "max" -> DeepSeekThinking.High
    else -> DeepSeekThinking.Disabled
}

/**
 * Quality-first routing for DeepSeek. Routine rewrites use the routine model
 * with thinking off; an open coaching answer can be promoted to another model
 * and/or thinking tier by env, without a code change.
 */
internal data class DeepSeekPolicy(
    val routineModel: String = DEFAULT_DEEPSEEK_MODELS.first(),
    val openModel: String? = null,
    val routineThinking: DeepSeekThinking = DeepSeekThinking.Disabled,
    val openThinking: DeepSeekThinking = DeepSeekThinking.Disabled,
) {
    fun modelsFor(kind: String, payload: String, models: List<String>): List<String> {
        val preferred = if (isOpenIntent(kind, payload)) openModel else routineModel
        if (preferred.isNullOrBlank()) return models
        return listOf(preferred) + models.filterNot { it == preferred }
    }

    fun thinkingFor(kind: String, payload: String, model: String): DeepSeekThinking {
        val open = isOpenIntent(kind, payload)
        return if (open && (openModel.isNullOrBlank() || model == openModel)) {
            openThinking
        } else {
            routineThinking
        }
    }
}

internal fun payloadIntent(payload: String): String? = runCatching {
    Json.parseToJsonElement(payload).jsonObject["intent"]?.jsonPrimitive?.content
}.getOrNull()

internal fun isOpenIntent(kind: String, payload: String): Boolean =
    kind == "free-answer" && payloadIntent(payload) == "ASK_COACHING"

/**
 * Upstream targets in failover order. DeepSeek direct first, Go next and
 * OpenRouter free last. Cada alvo só entra na cadeia com chave presente.
 */
enum class UpstreamProvider { OPENROUTER, GO, DEEPSEEK }

data class UpstreamTarget(
    val label: String,
    val url: String,
    val key: String,
    val models: List<String>,
    val userAgent: String? = null,
    val provider: UpstreamProvider = UpstreamProvider.OPENROUTER,
)

internal fun buildChain(
    openRouterKey: String,
    openRouterModels: List<String>,
    goUrl: String,
    goKey: String,
    goModels: List<String>,
    deepSeekUrl: String = DEFAULT_DEEPSEEK_URL,
    deepSeekKey: String = "",
    deepSeekModels: List<String> = DEFAULT_DEEPSEEK_MODELS,
): List<UpstreamTarget> = buildList {
    if (deepSeekKey.isNotBlank() && deepSeekModels.isNotEmpty()) {
        add(
            UpstreamTarget(
                label = "deepseek",
                url = deepSeekUrl,
                key = deepSeekKey,
                models = deepSeekModels,
                provider = UpstreamProvider.DEEPSEEK,
            ),
        )
    }
    if (goKey.isNotBlank() && goModels.isNotEmpty()) {
        add(
            UpstreamTarget(
                label = "go",
                url = goUrl,
                key = goKey,
                models = goModels,
                userAgent = "MeuCoach-Coach/1.0",
                provider = UpstreamProvider.GO,
            ),
        )
    }
    if (openRouterKey.isNotBlank() && openRouterModels.isNotEmpty()) {
        add(
            UpstreamTarget(
                label = "openrouter",
                url = OPENROUTER_URL,
                key = openRouterKey,
                models = openRouterModels,
                provider = UpstreamProvider.OPENROUTER,
            ),
        )
    }
}

/**
 * Sessão estável por conversa, exigida pelo roteamento do Go
 * (`x-opencode-session`; sem ela o Go devolve 400 MissingSessionID).
 * Deriva do `inputsHash` do prompt — mesmo conteúdo, mesma sessão
 * (bom para o cache deles); nunca carrega dado de saúde, só o hash.
 */
internal fun sessionIdFor(kind: String, payload: String): String {
    val hash = runCatching {
        Json.parseToJsonElement(payload).jsonObject["inputsHash"]
            ?.jsonPrimitive?.content?.takeIf { it.isNotBlank() }
    }.getOrNull()
    return "meucoach-coach-$kind-${hash ?: "unknown"}"
}

private const val OPENROUTER_URL = "https://openrouter.ai/api/v1/chat/completions"

internal const val DEFAULT_DEEPSEEK_URL = "https://api.deepseek.com/chat/completions"

/**
 * DeepSeek's current Flash model (V4.1-Flash-1017). The Pro model can be set
 * via `DEEPSEEK_MODELS` or `DEEPSEEK_OPEN_MODEL` after the quality eval.
 */
internal val DEFAULT_DEEPSEEK_MODELS = listOf("deepseek-flash")

/**
 * Documented Go base URL (`https://opencode.ai/inference/go`) plus the OpenAI
 * Chat Completions path. The old `/zen/go/v1/...` alias answered `/models` but
 * is not in the current Console docs; keep the canonical path.
 */
internal const val DEFAULT_GO_URL = "https://opencode.ai/inference/go/openai/v1/chat/completions"

/**
 * Default OpenRouter chain. Free-only by policy: there are no credits on the
 * OpenRouter account, so every id here must end in `:free` (enforced by test).
 * `openrouter/free` is the unified free router; the pinned fallbacks must be
 * live `:free` ids (see https://openrouter.ai/api/v1/models — free ids rotate
 * and dead ones 404, e.g. inkling-2-small was retired).
 */
internal val DEFAULT_MODELS = listOf(
    "openrouter/free",
    "nvidia/nemotron-3.5-super-vl:free",
    "google/gemma-4-31b-it:free",
)

/**
 * Modelos padrão do Go, em ordem de tentativa. GLM-5.3-Flash primeiro por
 * ser o mais estável em produção (22/11/2026: MiMo estourou 3 de 4 vezes e
 * o GLM serviu todas, inclusive um free-answer em 16,4 s após o MiMo cair);
 * MiMo-V2.6-Flash em segundo como alternativa rápida sem variante de
 * pensamento, DeepSeek por último. A cota é a da assinatura Go — a perna
 * OpenRouter é free-only por política (sem créditos naquela conta) e entra
 * só se o Go falhar.
 *
 * `free-answer` corre MiMo e GLM em paralelo (o app corta a chamada em 25 s);
 * DeepSeek/OpenRouter seguem como fallback se os dois falharem.
 */
internal val DEFAULT_GO_MODELS = listOf("glm-5.3-flash", "mimo-v2.6-flash", "deepseek-v4.1-flash")

/** Ordem preferida no `free-answer`; ids fora dela mantêm a ordem configurada. */
internal val FREE_ANSWER_MODEL_PRIORITY = listOf(
    "mimo-v2.6-flash",
    "glm-5.3-flash",
    "deepseek-v4.1-flash",
)

/**
 * Timeout por tentativa no `free-answer`. O prompt de avaliação às vezes
 * passa de 12 s (GLM/MiMo); 18 s dá margem sem estourar o orçamento de 20 s.
 */
internal const val FREE_ANSWER_TIMEOUT_MS = 18_000L

/**
 * Orçamento total do `free-answer`, abaixo dos 25 s do app. O proxy devolve
 * 502 dentro do prazo em vez de deixar o app estourar o read timeout e
 * mostrar "sem conexão" para uma resposta que ainda estava a caminho.
 * Os 5 s de folga cobrem Cloudflare, TLS e o tempo de renderização do app.
 */
internal const val FREE_ANSWER_BUDGET_MS = 20_000L

private val HARD_ERROR_STATUSES = setOf(400, 401, 402, 422)

internal fun modelsForKind(kind: String, models: List<String>): List<String> {
    if (kind != "free-answer") return models
    val preferred = FREE_ANSWER_MODEL_PRIORITY.filter { it in models }
    return preferred + models.filterNot { it in preferred }
}

/** Never start an attempt that can outlive the remaining chain budget. */
internal fun attemptTimeoutMs(attemptCapMs: Long, remainingMs: Long?): Long =
    minOf(attemptCapMs, remainingMs ?: attemptCapMs).coerceAtLeast(1)

private data class ModelAttempt(
    val model: String,
    val response: Pair<String, HttpStatusCode>? = null,
    val hardError: Pair<String, HttpStatusCode>? = null,
)

private data class RaceOutcome(val winner: ModelAttempt?, val hardError: Pair<String, HttpStatusCode>?)

/**
 * Tenta os alvos em ordem (Go, depois OpenRouter) e dentro de cada alvo os
 * modelos em ordem; devolve o primeiro 2xx.
 * 429/5xx/timeout e 4xx passam para o próximo alvo/modelo; se a cadeia
 * esgotar, devolve o primeiro erro "duro" (400/401/402/422) para diagnóstico
 * — uma chave ruim num provedor não pode vetar o outro. Sem log de payload.
 *
 * No `free-answer`, os dois primeiros modelos do Go (MiMo e GLM, na ordem
 * preferida) correm em paralelo: o primeiro 2xx vence e o outro é cancelado.
 * Se ambos falharem, DeepSeek/OpenRouter seguem sequenciais com o orçamento
 * restante. [totalBudgetMs] limita a cadeia inteira; quando acaba, a função
 * devolve o que tiver para o app cair no fallback antes dos 25 s.
 */
internal suspend fun tryModels(
    client: HttpClient,
    chain: List<UpstreamTarget>,
    kind: String,
    payload: String,
    attemptCapMs: Long,
    totalBudgetMs: Long?,
    deepSeekPolicy: DeepSeekPolicy = DeepSeekPolicy(),
    onUsage: (String, ModelUsage) -> Unit = { _, _ -> },
): Pair<String, HttpStatusCode>? {
    var hardError: Pair<String, HttpStatusCode>? = null
    val session = sessionIdFor(kind, payload)
    val startedAt = System.nanoTime()
    for (target in chain) {
        val models = if (target.provider == UpstreamProvider.DEEPSEEK) {
            deepSeekPolicy.modelsFor(kind, payload, target.models)
        } else {
            modelsForKind(kind, target.models)
        }
        var startIndex = 0
        if (kind == "free-answer" && target === chain.first() && target.provider == UpstreamProvider.GO) {
            val racers = models.take(2)
            if (racers.size == 2 && racers.all { it in FREE_ANSWER_MODEL_PRIORITY }) {
                val remainingMs = totalBudgetMs?.let { it - elapsedMs(startedAt) }
                if (remainingMs != null && remainingMs <= 0) {
                    println("coach budget kind=$kind exhaustedMs=${elapsedMs(startedAt)} (aborted)")
                    return hardError
                }
                val timeoutMs = attemptTimeoutMs(attemptCapMs, remainingMs)
                val outcome = raceModels(
                    client = client,
                    target = target,
                    models = racers,
                    kind = kind,
                    payload = payload,
                    session = session,
                    timeoutMs = timeoutMs,
                    deepSeekPolicy = deepSeekPolicy,
                    onUsage = onUsage,
                )
                if (hardError == null) hardError = outcome.hardError
                outcome.winner?.response?.let { return it }
                startIndex = 2
            }
        }
        for (model in models.drop(startIndex)) {
            val remainingMs = totalBudgetMs?.let { it - elapsedMs(startedAt) }
            if (remainingMs != null && remainingMs <= 0) {
                println("coach budget kind=$kind exhaustedMs=${elapsedMs(startedAt)} (aborted)")
                return hardError
            }
            val timeoutMs = attemptTimeoutMs(attemptCapMs, remainingMs)
            val attempt = attemptModel(
                client = client,
                target = target,
                model = model,
                kind = kind,
                payload = payload,
                session = session,
                timeoutMs = timeoutMs,
                deepSeekPolicy = deepSeekPolicy,
                onUsage = onUsage,
            )
            attempt.response?.let { return it }
            if (hardError == null) hardError = attempt.hardError
        }
    }
    // Cadeia esgotada: prefere o erro duro (diagnóstico real) ao 502 genérico.
    return hardError
}

/**
 * Starts the two free-answer candidates together and returns the first 2xx.
 * A failure does not cancel the sibling; a success cancels the loser. The
 * same session id goes to both (cache/routing stable per prompt).
 */
private suspend fun raceModels(
    client: HttpClient,
    target: UpstreamTarget,
    models: List<String>,
    kind: String,
    payload: String,
    session: String,
    timeoutMs: Long,
    deepSeekPolicy: DeepSeekPolicy,
    onUsage: (String, ModelUsage) -> Unit,
): RaceOutcome = supervisorScope {
    val results = Channel<ModelAttempt>(models.size)
    val jobs = models.map { model ->
        launch {
            results.send(
                attemptModel(
                    client = client,
                    target = target,
                    model = model,
                    kind = kind,
                    payload = payload,
                    session = session,
                    timeoutMs = timeoutMs,
                    deepSeekPolicy = deepSeekPolicy,
                    onUsage = onUsage,
                ),
            )
        }
    }
    var hardError: Pair<String, HttpStatusCode>? = null
    repeat(models.size) {
        val attempt = results.receive()
        if (attempt.response != null) {
            jobs.forEach { it.cancel() }
            return@supervisorScope RaceOutcome(winner = attempt, hardError = hardError)
        }
        if (hardError == null) hardError = attempt.hardError
    }
    RaceOutcome(winner = null, hardError = hardError)
}

private suspend fun attemptModel(
    client: HttpClient,
    target: UpstreamTarget,
    model: String,
    kind: String,
    payload: String,
    session: String,
    timeoutMs: Long,
    deepSeekPolicy: DeepSeekPolicy,
    onUsage: (String, ModelUsage) -> Unit,
): ModelAttempt {
    val startedAt = System.nanoTime()
    val thinking = if (target.provider == UpstreamProvider.DEEPSEEK) {
        deepSeekPolicy.thinkingFor(kind, payload, model)
    } else {
        null
    }
    val body = if (thinking == null) {
        buildOpenRouterBody(model, kind, payload)
    } else {
        buildDeepSeekBody(model, kind, payload, thinking)
    }
    val thinkingLog = thinking?.let { " thinking=${it.name.lowercase()}" }.orEmpty()
    return try {
        val (status, responseBody) = withTimeout(timeoutMs) {
            val res = client.post(target.url) {
                timeout {
                    requestTimeoutMillis = timeoutMs
                    connectTimeoutMillis = minOf(timeoutMs, 5_000)
                    socketTimeoutMillis = timeoutMs
                }
                header(HttpHeaders.Authorization, "Bearer ${target.key}")
                header(HttpHeaders.ContentType, ContentType.Application.Json.toString())
                if (target.provider == UpstreamProvider.OPENROUTER) {
                    header("HTTP-Referer", "https://meucoach.app")
                    header("X-Title", "MeuCoach Coach")
                }
                if (target.provider == UpstreamProvider.GO) {
                    header("x-opencode-session", session)
                }
                target.userAgent?.let { header(HttpHeaders.UserAgent, it) }
                setBody(body)
            }
            res.status to res.bodyAsText()
        }
        val elapsed = elapsedMs(startedAt)
        val usage = parseUsage(responseBody)
        if (status.value in 200..299) {
            println(
                "coach upstream=${target.label} model=$model status=${status.value}$thinkingLog " +
                    "elapsedMs=$elapsed tokens=${usage?.logLine()} (served)",
            )
            if (target.provider == UpstreamProvider.DEEPSEEK && usage != null) {
                onUsage(model, usage)
            }
            ModelAttempt(model = model, response = responseBody to status)
        } else {
            println(
                "coach upstream=${target.label} model=$model status=${status.value}$thinkingLog " +
                    "elapsedMs=$elapsed (trying next)",
            )
            ModelAttempt(
                model = model,
                hardError = if (status.value in HARD_ERROR_STATUSES) responseBody to status else null,
            )
        }
    } catch (e: TimeoutCancellationException) {
        println(
            "coach upstream=${target.label} model=$model error=timeout timeoutMs=$timeoutMs " +
                "elapsedMs=${elapsedMs(startedAt)} (trying next)",
        )
        ModelAttempt(model = model)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        println(
            "coach upstream=${target.label} model=$model error=${e.message} " +
                "elapsedMs=${elapsedMs(startedAt)} (trying next)",
        )
        ModelAttempt(model = model)
    }
}

/** Token usage returned by the upstream; never contains prompt/response text. */
internal data class ModelUsage(val promptTokens: Int?, val completionTokens: Int?, val cacheHitTokens: Int?) {
    fun logLine(): String = "prompt=${promptTokens ?: "-"} completion=${completionTokens ?: "-"} " +
        "cacheHit=${cacheHitTokens ?: "-"}"
}

internal fun parseUsage(body: String): ModelUsage? = runCatching {
    val usage = Json.parseToJsonElement(body).jsonObject["usage"]?.jsonObject ?: return@runCatching null
    ModelUsage(
        promptTokens = usage["prompt_tokens"]?.jsonPrimitive?.content?.toIntOrNull(),
        completionTokens = usage["completion_tokens"]?.jsonPrimitive?.content?.toIntOrNull(),
        cacheHitTokens = usage["prompt_cache_hit_tokens"]?.jsonPrimitive?.content?.toIntOrNull(),
    )
}.getOrNull()

/**
 * Conservative peak-price estimate (USD) for DeepSeek usage. The proxy is
 * stateless; the budget tracker is an operational alert, not billing.
 */
internal fun estimateDeepSeekCostUsd(model: String, usage: ModelUsage): Double {
    val pro = model.contains("pro", ignoreCase = true)
    val inputMiss = if (pro) 1.32 else 0.30
    val inputHit = if (pro) 0.044 else 0.006
    val output = if (pro) 3.96 else 1.20
    val prompt = usage.promptTokens ?: 0
    val hit = (usage.cacheHitTokens ?: 0).coerceIn(0, prompt)
    val miss = (prompt - hit).coerceAtLeast(0)
    val completion = usage.completionTokens ?: 0
    return (miss * inputMiss + hit * inputHit + completion * output) / 1_000_000.0
}

private fun elapsedMs(startedAtNanos: Long): Long = (System.nanoTime() - startedAtNanos) / 1_000_000
