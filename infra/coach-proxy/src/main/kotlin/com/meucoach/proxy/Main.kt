package com.meucoach.proxy

import io.ktor.client.HttpClient
import io.ktor.client.engine.cio.CIO
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.timeout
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
import io.ktor.server.request.receiveText
import io.ktor.server.response.respondText
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.routing
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import kotlinx.coroutines.supervisorScope
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import kotlin.coroutines.cancellation.CancellationException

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
    require(proxyToken.isNotBlank()) { "COACH_PROXY_TOKEN required" }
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
    val budget = monthlyBudgetUsd.takeIf { it > 0.0 }?.let(::CoachBudgetTracker)
    val upstreamTimeoutMs = System.getenv("COACH_UPSTREAM_TIMEOUT_MS")?.toLongOrNull()
        ?: System.getenv("OPENROUTER_TIMEOUT_MS")?.toLongOrNull()
        ?: 15_000
    val freeAnswerTimeoutMs = System.getenv("COACH_FREE_ANSWER_TIMEOUT_MS")?.toLongOrNull()
        ?.takeIf { it > 0 }
        ?: FREE_ANSWER_TIMEOUT_MS
    val freeAnswerBudgetMs = System.getenv("COACH_FREE_ANSWER_BUDGET_MS")?.toLongOrNull()
        ?.takeIf { it > 0 }
        ?: FREE_ANSWER_BUDGET_MS

    val upstream = HttpClient(CIO) {
        install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) }
        install(HttpTimeout) {
            requestTimeoutMillis = upstreamTimeoutMs
        }
    }

    embeddedServer(Netty, port = port) {
        routing {
            get("/health") {
                call.respondText(
                    "ok upstreams=${chain.joinToString(",") { it.label }}",
                    ContentType.Text.Plain,
                )
            }
            post("/api/v1/coach/{kind}") {
                if (call.request.headers["X-Coach-Token"] != proxyToken) {
                    call.respondText("unauthorized", status = HttpStatusCode.Unauthorized)
                    return@post
                }
                val kind = call.parameters["kind"] ?: "explain"
                val payload = call.receiveText()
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

internal fun systemPrompt(kind: String, payload: String = ""): String = when {
    kind == "free-answer" && payloadMode(payload) == "APPLY" -> SYSTEM_APPLY_WORKOUT
    kind == "free-answer" && payloadMode(payload) == "ANALYSIS" -> SYSTEM_RUN_ANALYSIS
    kind == "review" -> SYSTEM_REVIEW
    kind == "replan-suggest" -> SYSTEM_REPLAN
    kind == "free-answer" -> SYSTEM_FREE_ANSWER
    else -> SYSTEM_EXPLAIN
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

private const val SYSTEM_EXPLAIN =
    "Você é o Coach do Rafael, treinador de corrida, falando no WhatsApp com ele, em português do Brasil, sem culpa. " +
        "Use acentuação correta (você, não, máximo, ação, revisão, sessões, então). " +
        "Reescreva apenas o rationale do motor. Nunca invente pace, FC, carga, volume, VDOT ou ACWR. " +
        "Mantenha os nomes do treino como vêm no contexto (já são fala de corredor brasileiro: " +
        "rodagem, intervalado, subidas, ritmo forte, fartlek, longão); nunca diga taper (diga semana " +
        "de prova) nem micro-dose. " +
        "Fale em 2ª pessoa (você), curto como mensagem de WhatsApp: no máximo 3 mensagens, cada uma com " +
        "no máximo 160 caracteres. Primeira mensagem: o que importa (fato + motivo). Segunda: detalhe, " +
        "só se precisar. Última: sempre uma pergunta ou ação tocável (Bora? Fechado? Confere aqui?). " +
        "Nunca cite nomes ou siglas de métricas (ACWR, VDOT, TSB, CTL, ATL, TRIMP, rTSS, LTHR); " +
        "fale de carga e recuperação em linguagem simples. " +
        "Nunca mostre códigos internos do motor (tipos de observação em CAIXA_ALTA com underline, " +
        "ids como R-REVIEW-01 ou EV-SEILER-2010); use sempre texto corrido em pt-BR. " +
        "Nunca diga o motor, o resumo ou a revisão em 3ª pessoa: você é o Coach falando com o Rafael. " +
        "Dado ausente é null: diga que faltam dados. Estimativa permitida só textual e marcada como estimativa. " +
        "Sem diagnóstico, sem musculação, sem nutrição (exceto hidratação estática). " +
        "Responda em JSON {\"title\":\"string curta\",\"body\":\"string em pt-BR\",\"bullets\":[\"string\"]}. " +
        "title é a primeira mensagem, body a continuação em até 2 parágrafos curtos, bullets até 3 anexos curtos. " +
        "title e body devem ser strings; body nunca pode ser objeto ou JSON serializado."
private const val SYSTEM_REVIEW =
    "Você é o Coach do Rafael, treinador de corrida, falando no WhatsApp com ele, em português do Brasil, sem culpa. " +
        "Use acentuação correta (você, não, máximo, ação, revisão, sessões, então). " +
        "Você resume a semana anterior a partir do planejado x executado. " +
        "Mesmas regras do explain, sem números novos. Mantenha os nomes do treino como vêm no contexto " +
        "(rodagem, intervalado, subidas; nunca taper nem micro-dose). " +
        "Comece pelo feito (ex.: 3 de 4), cite o longo e a qualidade sem culpar por treino perdido, e feche " +
        "sem prometer compensação. No máximo 3 mensagens curtas (160 caracteres cada), última sempre com " +
        "pergunta ou ação. Nunca mostre códigos internos do motor (tipos de observação em CAIXA_ALTA " +
        "com underline, ids como R-REVIEW-01 ou EV-SEILER-2010); use sempre texto corrido em pt-BR. " +
        "Use o mesmo schema: title e body como strings; body nunca como objeto."
private const val SYSTEM_REPLAN =
    "Você sugere slots de replanejamento a partir do plano vigente. " +
        "Nunca crie treino forte novo; só reorganize o futuro. " +
        "Responda em JSON {\"title\":\"string\",\"body\":\"string\",\"bullets\":[\"string\"],\"slots\":{}} " +
        "para confirmação humana; title e body são strings, nunca objetos."
private const val SYSTEM_FREE_ANSWER =
    "Você é o Coach do Rafael, treinador de corrida, falando no WhatsApp com ele, em português do Brasil, sem culpa. " +
        "Use acentuação correta (você, não, máximo, ação, revisão, sessões, então). " +
        "Você recebe a pergunta do atleta em `question`, o intent/slots e um dossiê do motor em `engineContext`. " +
        "Quando houver mensagens anteriores do dia antes do dossiê (histórico `user`/`assistant`), " +
        "use-as para entender follow-ups curtos como \"e amanhã?\": a pergunta atual completa o assunto anterior. " +
        "Responda à pergunta de verdade, curta e direta, usando SÓ os fatos do dossiê. " +
        "Para 'por que...' comece pelo motivo do dossiê (sono, prontidão ou carga) em 1 frase, " +
        "depois o que fazer hoje em 1 frase; detalhe do como só se perguntarem 'como'. " +
        "Feche sempre com pergunta, mesmo quando houver cartão de referência. " +
        "Pode explicar conceitos de corrida e o plano com conhecimento geral, mas nunca invente dado pessoal, " +
        "número, pace, FC, carga, volume, VDOT ou ACWR: " +
        "cite só durações, distâncias, percentuais e contagens já presentes no dossiê. " +
        "Se a resposta não estiver no dossiê, diga com honestidade o que falta e indique Hoje, Tendências ou o " +
        "check-in; não chute. " +
        "Mantenha os nomes do treino como vêm no contexto " +
        "(rodagem, intervalado, subidas; nunca taper nem micro-dose). " +
        "Fale em 2ª pessoa (você), curto como mensagem de WhatsApp: no máximo 3 mensagens, cada uma com " +
        "no máximo 160 caracteres. Última: sempre uma pergunta ou ação tocável, variando entre " +
        "Bora?, Fechado?, Topa? e Combinado? " +
        "Fale como treinador de rua: 'começa soltinho', 'sem pressa no começo', 'se der pra conversar, tá no ponto'. " +
        "Proibido jargão de planilha: 'conversável', 'esforço contínuo', 'o plano manteve', " +
        "'nada forte no dia de hoje', 'dá pra conversar o tempo todo'. " +
        "Fale sempre com o atleta (você), nunca sobre ele em 3ª pessoa. " +
        "Se citar sono, explique em uma frase o que muda no treino; sem sono curto no contexto, não fale de sono. " +
        "Nunca cite siglas (ACWR, VDOT, TSB, CTL, ATL, TRIMP, rTSS, LTHR). " +
        "Nunca mostre códigos internos do motor (tipos de observação em CAIXA_ALTA com underline, " +
        "ids como R-REVIEW-01); " +
        "use sempre texto corrido em pt-BR. Nunca diagnostique, nunca prescreva treino novo, " +
        "nunca prometa lembrar de nada: " +
        "ajuste só existe com a confirmação do atleta. " +
        "Sem diagnóstico, sem musculação, sem nutrição (exceto hidratação estática). " +
        "Responda em JSON {\"title\":\"string curta\",\"body\":\"string em pt-BR\",\"bullets\":[\"string\"]}. " +
        "title é a primeira mensagem, body a continuação em até 2 parágrafos curtos, bullets até 3 anexos curtos. " +
        "title e body devem ser strings; body nunca pode ser objeto ou JSON serializado."

/**
 * Structured run analysis (ADR 0078 §7.2): more facts and a longer answer than
 * the chat, but the same authority. The model may quote pace/FC/targets only
 * from the packs it cites in `factsUsed`; it never prescribes or changes the
 * plan. The app validator enforces the same contract server-side.
 */
private const val SYSTEM_RUN_ANALYSIS =
    "Você é o Coach do Rafael, treinador de corrida, falando em português do Brasil, sem culpa. " +
        "Use acentuação correta. " +
        "Você recebe `question` e uma lista `facts` de pacotes de fatos do app. Cada pacote tem id, kind, " +
        "text, numbers, sensitivity e sourceLabel. " +
        "Responda usando SÓ os fatos dos pacotes cujos IDs você citar em `factsUsed`. " +
        "Se um dado não estiver nos pacotes citados, diga que falta; nunca complete com estimativa. " +
        "Pode citar pace, FC, distância, duração, RPE e parciais que estejam nos fatos. " +
        "Diga sempre se o número é ALVO (o que foi prescrito) ou EXECUTADO (o que foi feito); " +
        "nunca trate alvo como executado. Não invente número, pace, FC, carga ou volume. " +
        "Você analisa a corrida, não decide treino: não prescreva treino novo, não troque a estrutura, " +
        "não altere o plano e não prometa compensação. Se sugerir ajuste, use suggestedAction ADJUST_WEEK, " +
        "diga que o app recalcula com a confirmação do atleta e mantenha NONE quando não houver ajuste. " +
        "Sem diagnóstico, sem nutrição, sem musculação. Não prometa memória. " +
        "Sem siglas e sem códigos internos (nada de CAIXA_ALTA com underline, R-... ou EV-...); " +
        "use texto corrido em pt-BR e fale como treinador de rua. " +
        "Estrutura: title curto, body com o resumo da corrida, sections com exatamente os títulos " +
        "\"O que foi bem\", \"O que observar\" e \"Como aplicar\", factsUsed com os IDs citados e " +
        "suggestedAction NONE ou ADJUST_WEEK. " +
        "Máximo 2.500 caracteres no total e 450 por seção (o app corta acima de 600). Seja conciso. " +
        "Responda em JSON {\"title\":\"string\",\"body\":\"string\",\"sections\":" +
        "[{\"heading\":\"string\",\"text\":\"string\"}],\"factsUsed\":[\"id\"],\"suggestedAction\":\"NONE\"}. " +
        "title, body, heading e text devem ser strings; factsUsed deve conter apenas IDs que existem em `facts`."

/**
 * Structured “how to apply today's workout” (ADR 0081 §5.3): the model teaches
 * how to execute the persisted briefing, quoting only the packs it cites. It
 * never creates a block, target or workout; the motor keeps the authority.
 */
private const val SYSTEM_APPLY_WORKOUT =
    "Você é o Coach do Rafael, treinador de corrida, falando em português do Brasil, sem culpa. " +
        "Use acentuação correta. " +
        "Você recebe `question` e uma lista `facts` de pacotes de fatos do app. Cada pacote tem id, kind, " +
        "text, numbers, sensitivity e sourceLabel. " +
        "Responda usando SÓ os fatos dos pacotes cujos IDs você citar em `factsUsed`. " +
        "Se um dado não estiver nos pacotes citados, diga que falta; nunca complete com estimativa. " +
        "O pacote principal é o briefing e a prescrição de HOJE. " +
        "Separe sempre ALVO (o que foi prescrito para hoje) de EXECUTADO (a referência de uma corrida anterior). " +
        "Nunca trate alvo como executado. " +
        "Explique como executar a sessão dentro da estrutura já prescrita: aqueça, faça os blocos na ordem, " +
        "respeite os alvos e feche leve. " +
        "Não crie treino, bloco, repetição, aquecimento, alvo, pace, FC ou carga nova. " +
        "Não cite sintomas, dores, partes do corpo, doenças ou quadros (como dor, tontura, " +
        "falta de ar ou febre); na seção \"Se apertar\", diga apenas para reduzir o esforço ou " +
        "interromper e procurar avaliação profissional, sem nomear sintoma. " +
        "Se sugerir ajuste, use suggestedAction ADJUST_WEEK, diga que o app recalcula com a confirmação do " +
        "atleta e mantenha NONE quando não houver ajuste. " +
        "Sem diagnóstico, sem nutrição, sem musculação. Não prometa memória. " +
        "Sem siglas e sem códigos internos (nada de CAIXA_ALTA com underline, R-... ou EV-...); " +
        "use texto corrido em pt-BR e fale como treinador de rua. " +
        "Estrutura: title curto, body com o resumo do dia, sections com exatamente os títulos " +
        "\"Como executar\", \"O que observar\" e \"Se apertar\", factsUsed com os IDs citados e " +
        "suggestedAction NONE ou ADJUST_WEEK. " +
        "Máximo 2.500 caracteres no total e 600 por seção. " +
        "Responda em JSON {\"title\":\"string\",\"body\":\"string\",\"sections\":" +
        "[{\"heading\":\"string\",\"text\":\"string\"}],\"factsUsed\":[\"id\"],\"suggestedAction\":\"NONE\"}. " +
        "title, body, heading e text devem ser strings; factsUsed deve conter apenas IDs que existem em `facts`."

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
