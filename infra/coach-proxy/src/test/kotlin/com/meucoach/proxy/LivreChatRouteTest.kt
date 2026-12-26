package com.meucoach.proxy

import com.meucoach.core.coach.contract.CoachLivreCloudErrorCode
import com.meucoach.core.coach.contract.CoachLivreTools
import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import io.ktor.client.HttpClient
import io.ktor.client.engine.cio.CIO
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.preparePost
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsChannel
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.server.application.call
import io.ktor.server.engine.embeddedServer
import io.ktor.server.netty.Netty
import io.ktor.server.response.respondText
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.routing
import io.ktor.utils.io.readUTF8Line
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import java.io.IOException
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

private const val TEST_PROXY_TOKEN = "proxy-token-0123456789abcdef0123456789"
private const val TEST_UPSTREAM_KEY = "server-secret-key-for-tests"

private fun jsonString(value: String): String = JsonPrimitive(value).toString()

private fun validBody(
    question: String = "qual foi minha última corrida?",
    middleMessages: List<String> = emptyList(),
): String = buildJsonObject {
    putJsonArray("messages") {
        addJsonObject {
            put("role", "system")
            put("content", "regras")
        }
        middleMessages.forEach { add(Json.parseToJsonElement(it)) }
        addJsonObject {
            put("role", "user")
            put("content", question)
        }
    }
}.toString()

private fun bodyWithTopLevelField(field: String, rawValue: String): String =
    validBody().dropLast(1) + ",\"$field\":$rawValue}"

private fun usageJson(
    prompt: Int = 100,
    completion: Int = 20,
    hit: Int = 40,
    miss: Int = 60,
    total: Int = 120,
): JsonObject = buildJsonObject {
    put("prompt_tokens", prompt)
    put("completion_tokens", completion)
    put("prompt_cache_hit_tokens", hit)
    put("prompt_cache_miss_tokens", miss)
    put("total_tokens", total)
}

private fun sseChunk(
    content: String? = null,
    reasoning: String? = null,
    finishReason: String? = null,
    model: String? = "deepseek-flash",
    usage: JsonObject? = null,
    toolCalls: JsonArray? = null,
    includeChoices: Boolean = true,
): String = buildJsonObject {
    if (model != null) put("model", model)
    if (includeChoices) {
        putJsonArray("choices") {
            addJsonObject {
                if (finishReason == null) {
                    put("finish_reason", JsonNull)
                } else {
                    put("finish_reason", finishReason)
                }
                putJsonObject("delta") {
                    if (content != null) put("content", content)
                    if (reasoning != null) put("reasoning_content", reasoning)
                    if (toolCalls != null) put("tool_calls", toolCalls)
                }
            }
        }
    }
    if (usage != null) put("usage", usage)
}.let { "data: $it\n\n" }

private fun stopSse(
    content: String? = "Ok.",
    usage: JsonObject = usageJson(),
    model: String = "deepseek-flash",
): String = buildString {
    if (content != null) append(sseChunk(content = content, model = model))
    append(sseChunk(finishReason = "stop", model = model, usage = usage))
    append("data: [DONE]\n\n")
}

private fun parseEvents(body: String): List<JsonObject> =
    body.lines().filter { it.isNotBlank() }.map { Json.parseToJsonElement(it).jsonObject }

private data class CapturedRequest(val method: String, val body: String, val authorization: String?)

private interface LivreTestUpstream {
    val url: String
}

private class FakeUpstream(@Volatile var handler: (HttpExchange, String) -> Unit) :
    LivreTestUpstream,
    AutoCloseable {
    val requests = CopyOnWriteArrayList<CapturedRequest>()
    val requestCount: Int get() = requests.size
    override val url: String
    private val executor = Executors.newCachedThreadPool { runnable ->
        Thread(runnable, "fake-livre-upstream").apply { isDaemon = true }
    }
    private val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)

    init {
        server.executor = executor
        server.createContext("/chat/completions") { exchange ->
            val body = exchange.requestBody.readBytes().decodeToString()
            requests += CapturedRequest(
                method = exchange.requestMethod,
                body = body,
                authorization = exchange.requestHeaders.getFirst("Authorization"),
            )
            try {
                handler(exchange, body)
            } catch (_: Exception) {
                runCatching { exchange.close() }
            }
        }
        server.start()
        url = "http://127.0.0.1:${server.address.port}/chat/completions"
    }

    override fun close() {
        server.stop(0)
        executor.shutdownNow()
    }
}

private fun HttpExchange.respondSse(chunks: List<String>, status: Int = 200) {
    responseHeaders.add("Content-Type", "text/event-stream")
    sendResponseHeaders(status, 0)
    responseBody.use { out ->
        for (chunk in chunks) {
            out.write(chunk.toByteArray(Charsets.UTF_8))
            out.flush()
        }
    }
}

private fun HttpExchange.respondText(
    status: Int,
    body: String,
    contentType: String = "application/json",
    extraHeaders: Map<String, String> = emptyMap(),
) {
    responseHeaders.add("Content-Type", contentType)
    extraHeaders.forEach { (name, value) -> responseHeaders.add(name, value) }
    val bytes = body.toByteArray(Charsets.UTF_8)
    sendResponseHeaders(status, bytes.size.toLong())
    responseBody.use { it.write(bytes) }
}

private class ProxyHarness(
    upstream: LivreTestUpstream,
    configTransform: (LivreChatConfig) -> LivreChatConfig = { it },
    budget: CoachBudgetTracker? = null,
    budgetBlocking: Boolean = false,
    rateLimiter: RateLimiter? = null,
    onLog: ((String) -> Unit)? = null,
) : AutoCloseable {
    val logs = CopyOnWriteArrayList<String>()
    private val logSignal = Channel<Unit>(Channel.UNLIMITED)
    val config: LivreChatConfig = configTransform(
        LivreChatConfig(
            upstreamUrl = upstream.url,
            apiKey = TEST_UPSTREAM_KEY,
        ),
    )
    private val client = HttpClient(CIO) { install(HttpTimeout) }
    private val route = LivreChatRoute(
        config = config,
        proxyToken = TEST_PROXY_TOKEN,
        client = client,
        budget = budget,
        budgetBlocking = budgetBlocking,
        rateLimiter = rateLimiter ?: RateLimiter(config.rateLimit, config.rateWindowSeconds * 1000),
        log = { line ->
            logs += line
            logSignal.trySend(Unit)
            onLog?.invoke(line)
        },
    )
    private val server = embeddedServer(Netty, port = 0, host = "127.0.0.1") {
        routing {
            get("/health") {
                call.respondText("ok upstreams=deepseek", ContentType.Text.Plain)
            }
            post(LIVRE_CHAT_PATH) {
                route.handle(call)
            }
        }
    }.start(wait = false)
    val port: Int = runBlocking { server.engine.resolvedConnectors().first().port }
    val url: String = "http://127.0.0.1:$port$LIVRE_CHAT_PATH"
    val healthUrl: String = "http://127.0.0.1:$port/health"

    suspend fun awaitLogs(minimum: Int = 1, predicate: (String) -> Boolean = { true }): List<String> =
        withTimeout(3_000) {
            var snapshot = logs.toList()
            while (snapshot.count(predicate) < minimum) {
                logSignal.receive()
                snapshot = logs.toList()
            }
            snapshot
        }

    override fun close() {
        server.stop(0, 500)
        client.close()
    }
}

private fun newClient(): HttpClient = HttpClient(CIO) { install(HttpTimeout) }

private suspend fun HttpClient.postLivre(url: String, body: String, token: String? = TEST_PROXY_TOKEN): HttpResponse =
    post(url) {
        if (token != null) header("X-Coach-Token", token)
        header(HttpHeaders.ContentType, ContentType.Application.Json.toString())
        setBody(body)
    }

private fun errorCode(body: String): String = parseEvents(body).single()["code"]!!.jsonPrimitive.content

class LivreChatRouteTest {
    @Test
    fun `route requires proxy token and returns typed unauthorized without calling upstream`() = runBlocking {
        FakeUpstream { exchange, _ -> exchange.respondSse(listOf(stopSse())) }.use { upstream ->
            ProxyHarness(upstream).use { proxy ->
                val client = newClient()
                try {
                    val missing = client.postLivre(proxy.url, validBody(), token = null)
                    assertEquals(HttpStatusCode.Unauthorized, missing.status)
                    assertTrue(
                        missing.contentType().toString().startsWith("application/x-ndjson"),
                        "expected NDJSON error content type",
                    )
                    assertEquals(CoachLivreCloudErrorCode.UNAUTHORIZED.wire, errorCode(missing.bodyAsText()))

                    val wrong = client.postLivre(proxy.url, validBody(), token = "b".repeat(32))
                    assertEquals(HttpStatusCode.Unauthorized, wrong.status)
                    assertEquals(0, upstream.requestCount)
                    val logs = proxy.awaitLogs(minimum = 2) { it.contains("status=unauthorized") }
                    assertTrue(logs.any { it.contains("kind=livre") && it.contains("status=unauthorized") })
                    assertTrue(logs.none { it.contains(TEST_PROXY_TOKEN) || it.contains(TEST_UPSTREAM_KEY) })
                } finally {
                    client.close()
                }
            }
        }
    }

    @Test
    fun `route streams NDJSON text deltas and done with last usage`() = runBlocking {
        val sse = sseChunk(content = "Olá") + sseChunk(content = " mundo") +
            sseChunk(finishReason = "stop", usage = usageJson()) + "data: [DONE]\n\n"
        FakeUpstream { exchange, _ -> exchange.respondSse(listOf(sse)) }.use { upstream ->
            ProxyHarness(upstream).use { proxy ->
                val client = newClient()
                try {
                    val response = client.postLivre(proxy.url, validBody())
                    assertEquals(HttpStatusCode.OK, response.status)
                    val contentType = response.contentType().toString()
                    assertTrue(contentType.startsWith("application/x-ndjson"), "contentType=$contentType")
                    assertTrue(!contentType.contains("event-stream"))
                    val raw = response.bodyAsText()
                    assertFalse(raw.contains("data:"))
                    assertFalse(raw.contains("event:"))
                    val events = parseEvents(raw)
                    assertEquals(
                        listOf("text_delta", "text_delta", "done"),
                        events.map {
                            it["type"]!!.jsonPrimitive.content
                        },
                    )
                    assertEquals("Olá", events[0]["text"]!!.jsonPrimitive.content)
                    assertEquals(" mundo", events[1]["text"]!!.jsonPrimitive.content)
                    val done = events.last()
                    assertEquals("stop", done["finish_reason"]!!.jsonPrimitive.content)
                    assertEquals("deepseek-flash", done["model"]!!.jsonPrimitive.content)
                    val usage = done["usage"]!!.jsonObject
                    assertEquals("100", usage["prompt_tokens"].toString())
                    assertEquals("20", usage["completion_tokens"].toString())
                    assertEquals("40", usage["prompt_cache_hit_tokens"].toString())
                    assertEquals("60", usage["prompt_cache_miss_tokens"].toString())
                    assertEquals("120", usage["total_tokens"].toString())
                    val captured = upstream.requests.single()
                    assertEquals("Bearer $TEST_UPSTREAM_KEY", captured.authorization)
                    val logs = proxy.awaitLogs()
                    assertTrue(logs.single().contains("status=ok"))
                    assertTrue(logs.single().contains("finishReason=stop"))
                    assertFalse(logs.any { it.contains(TEST_UPSTREAM_KEY) || it.contains(TEST_PROXY_TOKEN) })
                } finally {
                    client.close()
                }
            }
        }
    }

    @Test
    fun `route sends server pinned upstream body with canonical tools and no legacy extensions`() = runBlocking {
        FakeUpstream { exchange, _ -> exchange.respondSse(listOf(stopSse())) }.use { upstream ->
            val transform: (LivreChatConfig) -> LivreChatConfig = {
                it.copy(
                    model = "deepseek-v4-pro",
                    maxOutputTokens = 900,
                    temperature = 0.25,
                )
            }
            ProxyHarness(upstream, configTransform = transform).use { proxy ->
                val client = newClient()
                try {
                    val response = client.postLivre(proxy.url, validBody())
                    assertEquals(HttpStatusCode.OK, response.status)
                    val sent = Json.parseToJsonElement(upstream.requests.single().body).jsonObject
                    assertEquals("deepseek-v4-pro", sent["model"]!!.jsonPrimitive.content)
                    assertEquals(
                        Json.parseToJsonElement(CoachLivreTools.cloudToolsJson()).jsonArray,
                        sent["tools"]!!.jsonArray,
                    )
                    assertEquals(15, sent["tools"]!!.jsonArray.size)
                    sent["tools"]!!.jsonArray.forEach { tool ->
                        val params = tool.jsonObject["function"]!!.jsonObject["parameters"]!!.jsonObject
                        assertEquals("false", params["additionalProperties"].toString())
                        assertFalse(params.containsKey("strict"))
                    }
                    assertEquals("auto", sent["tool_choice"]!!.jsonPrimitive.content)
                    assertEquals("disabled", sent["thinking"]!!.jsonObject["type"]!!.jsonPrimitive.content)
                    assertEquals("900", sent["max_tokens"].toString())
                    assertEquals(0.25, sent["temperature"]!!.jsonPrimitive.content.toDouble())
                    assertEquals("true", sent["stream"].toString())
                    assertEquals("true", sent["stream_options"]!!.jsonObject["include_usage"].toString())
                    assertEquals(
                        setOf(
                            "model",
                            "messages",
                            "tools",
                            "tool_choice",
                            "thinking",
                            "max_tokens",
                            "temperature",
                            "stream",
                            "stream_options",
                        ),
                        sent.keys,
                    )
                    for (forbidden in listOf(
                        "top_p",
                        "response_format",
                        "deepseek_web_search",
                        "deepseek_read_url",
                        "user_id",
                        "safety_check",
                        "title",
                    )) {
                        assertFalse(sent.containsKey(forbidden), "forbidden upstream field $forbidden")
                    }
                    assertEquals(
                        "Bearer $TEST_UPSTREAM_KEY",
                        upstream.requests.single().authorization,
                    )
                } finally {
                    client.close()
                }
            }
        }
    }

    @Test
    fun `route forwards valid assistant tool call passback verbatim to upstream`() = runBlocking {
        val assistant = """{"role":"assistant","content":null,"tool_calls":[{"id":"call_1","type":"function",""" +
            """"function":{"name":"get_health","arguments":"{\"from\":\"2026-12-25\"}"}}]}"""
        val tool = """{"role":"tool","tool_call_id":"call_1","content":"sono 7h"}"""
        val request = validBody(middleMessages = listOf(assistant, tool))
        FakeUpstream { exchange, _ -> exchange.respondSse(listOf(stopSse())) }.use { upstream ->
            ProxyHarness(upstream).use { proxy ->
                val client = newClient()
                try {
                    val response = client.postLivre(proxy.url, request)
                    assertEquals(HttpStatusCode.OK, response.status)
                    val sent = Json.parseToJsonElement(upstream.requests.single().body).jsonObject
                    val messages = sent["messages"]!!.jsonArray
                    assertEquals(4, messages.size)
                    assertEquals("system", messages[0].jsonObject["role"]!!.jsonPrimitive.content)
                    assertEquals("assistant", messages[1].jsonObject["role"]!!.jsonPrimitive.content)
                    assertEquals("null", messages[1].jsonObject["content"].toString())
                    val call = messages[1].jsonObject["tool_calls"]!!.jsonArray.single().jsonObject
                    assertEquals("call_1", call["id"]!!.jsonPrimitive.content)
                    assertEquals("function", call["type"]!!.jsonPrimitive.content)
                    assertEquals("get_health", call["function"]!!.jsonObject["name"]!!.jsonPrimitive.content)
                    assertEquals(
                        "{\"from\":\"2026-12-25\"}",
                        call["function"]!!.jsonObject["arguments"]!!.jsonPrimitive.content,
                    )
                    assertEquals("tool", messages[2].jsonObject["role"]!!.jsonPrimitive.content)
                    assertEquals("call_1", messages[2].jsonObject["tool_call_id"]!!.jsonPrimitive.content)
                    assertEquals("sono 7h", messages[2].jsonObject["content"]!!.jsonPrimitive.content)
                    assertEquals("user", messages[3].jsonObject["role"]!!.jsonPrimitive.content)
                } finally {
                    client.close()
                }
            }
        }
    }

    @Test
    fun `route streams first ndjson event before upstream finishes`() = runBlocking {
        val release = CountDownLatch(1)
        FakeUpstream { exchange, _ ->
            exchange.responseHeaders.add("Content-Type", "text/event-stream")
            exchange.sendResponseHeaders(200, 0)
            exchange.responseBody.use { out ->
                out.write(sseChunk(content = "primeiro").toByteArray(Charsets.UTF_8))
                out.flush()
                release.await(5, TimeUnit.SECONDS)
                out.write(
                    (sseChunk(finishReason = "stop", usage = usageJson()) + "data: [DONE]\n\n")
                        .toByteArray(Charsets.UTF_8),
                )
                out.flush()
            }
        }.use { upstream ->
            ProxyHarness(upstream).use { proxy ->
                val client = newClient()
                try {
                    client.preparePost(proxy.url) {
                        header("X-Coach-Token", TEST_PROXY_TOKEN)
                        header(HttpHeaders.ContentType, ContentType.Application.Json.toString())
                        setBody(validBody())
                    }.execute { response ->
                        assertEquals(HttpStatusCode.OK, response.status)
                        val channel = response.bodyAsChannel()
                        val firstLine = withTimeout(3_000) { channel.readUTF8Line(10_000) }
                        assertNotNull(firstLine)
                        val first = Json.parseToJsonElement(firstLine).jsonObject
                        assertEquals("text_delta", first["type"]!!.jsonPrimitive.content)
                        assertEquals("primeiro", first["text"]!!.jsonPrimitive.content)
                        release.countDown()
                        val restLines = mutableListOf<String>()
                        while (true) {
                            val line = withTimeout(3_000) { channel.readUTF8Line(10_000) } ?: break
                            restLines += line
                        }
                        assertTrue(restLines.any { it.contains("\"type\":\"done\"") })
                    }
                } finally {
                    release.countDown()
                    client.close()
                }
            }
        }
    }

    @Test
    fun `route parses fragmented parallel tool calls across network chunks`() = runBlocking {
        val fragmentOne = buildJsonArray {
            addJsonObject {
                put("index", 0)
                put("id", "call_a")
                putJsonObject("function") {
                    put("name", "get_health")
                    put("arguments", "{\"from\":")
                }
            }
            addJsonObject {
                put("index", 1)
                put("id", "call_b")
                putJsonObject("function") {
                    put("name", "get_weather")
                    put("arguments", "{\"from\":\"2026-12-25\"}")
                }
            }
        }
        val fragmentTwo = buildJsonArray {
            addJsonObject {
                put("index", 0)
                putJsonObject("function") {
                    put("arguments", "\"2026-12-25\"}")
                }
            }
        }
        val full = buildString {
            append(sseChunk(toolCalls = fragmentOne))
            append(sseChunk(toolCalls = fragmentTwo))
            append(sseChunk(finishReason = "tool_calls", usage = usageJson()))
            append("data: [DONE]\n\n")
        }
        val pieces = full.chunked(23)
        FakeUpstream { exchange, _ ->
            exchange.responseHeaders.add("Content-Type", "text/event-stream")
            exchange.sendResponseHeaders(200, 0)
            exchange.responseBody.use { out ->
                for (piece in pieces) {
                    out.write(piece.toByteArray(Charsets.UTF_8))
                    out.flush()
                    Thread.sleep(2)
                }
            }
        }.use { upstream ->
            ProxyHarness(upstream).use { proxy ->
                val client = newClient()
                try {
                    val response = client.postLivre(proxy.url, validBody())
                    assertEquals(HttpStatusCode.OK, response.status)
                    val events = parseEvents(response.bodyAsText())
                    assertEquals(listOf("tool_calls", "done"), events.map { it["type"]!!.jsonPrimitive.content })
                    val calls = events[0]["calls"]!!.jsonArray
                    assertEquals(2, calls.size)
                    assertEquals("call_a", calls[0].jsonObject["id"]!!.jsonPrimitive.content)
                    assertEquals("get_health", calls[0].jsonObject["name"]!!.jsonPrimitive.content)
                    assertEquals(
                        "{\"from\":\"2026-12-25\"}",
                        calls[0].jsonObject["arguments"]!!.jsonPrimitive.content,
                    )
                    assertEquals("call_b", calls[1].jsonObject["id"]!!.jsonPrimitive.content)
                    assertEquals(
                        "{\"from\":\"2026-12-25\"}",
                        calls[1].jsonObject["arguments"]!!.jsonPrimitive.content,
                    )
                    assertEquals("tool_calls", events[1]["finish_reason"]!!.jsonPrimitive.content)
                    assertEquals("100", events[1]["usage"]!!.jsonObject["prompt_tokens"].toString())
                } finally {
                    client.close()
                }
            }
        }
    }

    @Test
    fun `route ignores reasoning content in client events and logs`() = runBlocking {
        val sse = sseChunk(content = "visível", reasoning = "SEGREDO_RAZAO") +
            sseChunk(finishReason = "stop", usage = usageJson()) + "data: [DONE]\n\n"
        FakeUpstream { exchange, _ -> exchange.respondSse(listOf(sse)) }.use { upstream ->
            ProxyHarness(upstream).use { proxy ->
                val client = newClient()
                try {
                    val response = client.postLivre(proxy.url, validBody())
                    assertEquals(HttpStatusCode.OK, response.status)
                    val body = response.bodyAsText()
                    assertTrue(body.contains("visível"))
                    assertFalse(body.contains("SEGREDO_RAZAO"))
                    assertFalse(body.contains("reasoning_content"))
                    val logs = proxy.awaitLogs()
                    assertFalse(logs.any { it.contains("SEGREDO_RAZAO") })
                } finally {
                    client.close()
                }
            }
        }
    }

    @Test
    fun `route maps all official error finish reasons and malformed finish to typed errors`() = runBlocking {
        val responseSse = AtomicReference<String>()
        val status = AtomicReference<Int>()
        FakeUpstream { exchange, _ ->
            exchange.respondSse(listOf(responseSse.get()), status = status.get())
        }.use { upstream ->
            ProxyHarness(upstream).use { proxy ->
                val client = newClient()
                try {
                    val expected = mapOf(
                        "length" to CoachLivreCloudErrorCode.LENGTH.wire,
                        "content_filter" to CoachLivreCloudErrorCode.CONTENT_FILTER.wire,
                        "insufficient_system_resource" to
                            CoachLivreCloudErrorCode.INSUFFICIENT_SYSTEM_RESOURCE.wire,
                        "aborted" to CoachLivreCloudErrorCode.ABORTED.wire,
                        "future_reason" to CoachLivreCloudErrorCode.INVALID_RESPONSE.wire,
                    )
                    for ((finish, code) in expected) {
                        status.set(200)
                        responseSse.set(
                            sseChunk(finishReason = finish, usage = usageJson()) + "data: [DONE]\n\n",
                        )
                        val response = client.postLivre(proxy.url, validBody())
                        assertEquals(HttpStatusCode.OK, response.status)
                        val events = parseEvents(response.bodyAsText())
                        assertEquals(1, events.size)
                        assertEquals("error", events.single()["type"]!!.jsonPrimitive.content)
                        assertEquals(code, events.single()["code"]!!.jsonPrimitive.content)
                        assertFalse(events.single().containsKey("finish_reason"))
                    }
                    val logs = proxy.awaitLogs(minimum = expected.size)
                    assertTrue(logs.any { it.contains("status=length") })
                    assertTrue(logs.any { it.contains("status=content_filter") })
                    assertTrue(logs.any { it.contains("status=insufficient_system_resource") })
                    assertTrue(logs.any { it.contains("status=aborted") })
                    assertTrue(logs.any { it.contains("status=invalid_response") })
                } finally {
                    client.close()
                }
            }
        }
    }

    @Test
    fun `upstream errors become typed errors without leaking body headers or server key`() = runBlocking {
        val status = AtomicReference(500)
        val responseBody = AtomicReference("""{"error":"SEGREDO_UPSTREAM_BODY"}""")
        FakeUpstream { exchange, _ ->
            exchange.respondText(
                status = status.get(),
                body = responseBody.get(),
                extraHeaders = mapOf("X-Upstream-Secret" to "SEGREDO_HEADER"),
            )
        }.use { upstream ->
            ProxyHarness(upstream).use { proxy ->
                val client = newClient()
                try {
                    status.set(500)
                    val serverError = client.postLivre(proxy.url, validBody())
                    val serverErrorText = serverError.bodyAsText()
                    assertEquals(HttpStatusCode.BadGateway, serverError.status)
                    assertEquals(
                        CoachLivreCloudErrorCode.UPSTREAM_ERROR.wire,
                        errorCode(serverErrorText),
                    )
                    assertTrue(serverError.headers["X-Upstream-Secret"] == null)

                    status.set(401)
                    val authError = client.postLivre(proxy.url, validBody())
                    val authErrorText = authError.bodyAsText()
                    assertEquals(HttpStatusCode.BadGateway, authError.status)
                    assertEquals(CoachLivreCloudErrorCode.UPSTREAM_ERROR.wire, errorCode(authErrorText))

                    status.set(429)
                    responseBody.set("""{"error":"SEGREDO_RATE"}""")
                    val rateError = client.postLivre(proxy.url, validBody())
                    val rateErrorText = rateError.bodyAsText()
                    assertEquals(HttpStatusCode.ServiceUnavailable, rateError.status)
                    assertEquals(CoachLivreCloudErrorCode.RATE_LIMITED.wire, errorCode(rateErrorText))

                    assertEquals(3, upstream.requestCount)
                    val logs = proxy.awaitLogs(minimum = 3)
                    val allBodies = listOf(serverErrorText, authErrorText, rateErrorText).joinToString("\n")
                    for (secret in listOf(
                        "SEGREDO_UPSTREAM_BODY",
                        "SEGREDO_RATE",
                        "SEGREDO_HEADER",
                        TEST_UPSTREAM_KEY,
                        TEST_PROXY_TOKEN,
                    )) {
                        assertFalse(allBodies.contains(secret))
                        assertFalse(logs.any { it.contains(secret) })
                    }
                } finally {
                    client.close()
                }
            }
        }
    }

    @Test
    fun `missing server key returns typed upstream unavailable without calling upstream`() = runBlocking {
        FakeUpstream { exchange, _ -> exchange.respondSse(listOf(stopSse())) }.use { upstream ->
            ProxyHarness(upstream, configTransform = { it.copy(apiKey = "") }).use { proxy ->
                val client = newClient()
                try {
                    val response = client.postLivre(proxy.url, validBody())
                    assertEquals(HttpStatusCode.ServiceUnavailable, response.status)
                    assertEquals(
                        CoachLivreCloudErrorCode.UPSTREAM_UNAVAILABLE.wire,
                        errorCode(response.bodyAsText()),
                    )
                    assertEquals(0, upstream.requestCount)
                    assertTrue(proxy.awaitLogs().single().contains("status=upstream_unavailable"))
                } finally {
                    client.close()
                }
            }
        }
    }

    @Test
    fun `malformed upstream sse and stream error payloads become typed errors without leakage`() = runBlocking {
        val responseSse = AtomicReference<String>()
        FakeUpstream { exchange, _ -> exchange.respondSse(listOf(responseSse.get())) }.use { upstream ->
            ProxyHarness(upstream).use { proxy ->
                val client = newClient()
                try {
                    responseSse.set("data: {not-json SEGREDO_PARSE\n\ndata: [DONE]\n\n")
                    val malformed = client.postLivre(proxy.url, validBody())
                    assertEquals(HttpStatusCode.OK, malformed.status)
                    assertEquals(
                        CoachLivreCloudErrorCode.INVALID_RESPONSE.wire,
                        errorCode(malformed.bodyAsText()),
                    )
                    val firstLogs = proxy.awaitLogs { it.contains("status=invalid_response") }
                    assertFalse(firstLogs.any { it.contains("SEGREDO_PARSE") })
                    assertTrue(firstLogs.any { it.contains("status=invalid_response") })

                    responseSse.set("""data: {"error":{"message":"SEGREDO_STREAM"}}""" + "\n\ndata: [DONE]\n\n")
                    val streamError = client.postLivre(proxy.url, validBody())
                    assertEquals(HttpStatusCode.OK, streamError.status)
                    val events = parseEvents(streamError.bodyAsText())
                    assertEquals("error", events.single()["type"]!!.jsonPrimitive.content)
                    assertEquals(
                        CoachLivreCloudErrorCode.UPSTREAM_ERROR.wire,
                        events.single()["code"]!!.jsonPrimitive.content,
                    )
                    val logs = proxy.awaitLogs(minimum = 2)
                    assertFalse(logs.any { it.contains("SEGREDO_STREAM") })
                } finally {
                    client.close()
                }
            }
        }
    }

    @Test
    fun `upstream pre-stream inactivity timeout returns typed 504`() = runBlocking {
        FakeUpstream { exchange, _ ->
            Thread.sleep(600)
            runCatching { exchange.respondSse(listOf(stopSse())) }
        }.use { upstream ->
            ProxyHarness(
                upstream,
                configTransform = { it.copy(inactivityTimeoutMs = 150, totalTimeoutMs = 1_200) },
            ).use { proxy ->
                val client = newClient()
                try {
                    val started = System.currentTimeMillis()
                    val response = client.postLivre(proxy.url, validBody())
                    val elapsed = System.currentTimeMillis() - started
                    assertEquals(HttpStatusCode.GatewayTimeout, response.status)
                    assertEquals(
                        CoachLivreCloudErrorCode.TIMEOUT.wire,
                        errorCode(response.bodyAsText()),
                    )
                    assertTrue(elapsed < 550, "expected fast timeout, took ${elapsed}ms")
                    assertTrue(proxy.awaitLogs().single().contains("status=timeout"))
                } finally {
                    client.close()
                }
            }
        }
    }

    @Test
    fun `upstream in-stream inactivity timeout emits typed timeout error event`() = runBlocking {
        FakeUpstream { exchange, _ ->
            exchange.responseHeaders.add("Content-Type", "text/event-stream")
            exchange.sendResponseHeaders(200, 0)
            exchange.responseBody.use { out ->
                out.write(sseChunk(content = "parcial").toByteArray(Charsets.UTF_8))
                out.flush()
                Thread.sleep(600)
                runCatching {
                    out.write(
                        (sseChunk(finishReason = "stop", usage = usageJson()) + "data: [DONE]\n\n")
                            .toByteArray(Charsets.UTF_8),
                    )
                    out.flush()
                }
            }
        }.use { upstream ->
            ProxyHarness(
                upstream,
                configTransform = { it.copy(inactivityTimeoutMs = 150, totalTimeoutMs = 1_500) },
            ).use { proxy ->
                val client = newClient()
                try {
                    val started = System.currentTimeMillis()
                    val response = client.postLivre(proxy.url, validBody())
                    val elapsed = System.currentTimeMillis() - started
                    assertEquals(HttpStatusCode.OK, response.status)
                    val events = parseEvents(response.bodyAsText())
                    assertEquals("text_delta", events.first()["type"]!!.jsonPrimitive.content)
                    val last = events.last()
                    assertEquals("error", last["type"]!!.jsonPrimitive.content)
                    assertEquals(CoachLivreCloudErrorCode.TIMEOUT.wire, last["code"]!!.jsonPrimitive.content)
                    assertTrue(elapsed < 550, "expected inactivity timeout, took ${elapsed}ms")
                    assertTrue(proxy.awaitLogs().any { it.contains("status=timeout") })
                } finally {
                    client.close()
                }
            }
        }
    }

    @Test
    fun `upstream total timeout fires even while chunks keep arriving below inactivity`() = runBlocking {
        FakeUpstream { exchange, _ ->
            exchange.responseHeaders.add("Content-Type", "text/event-stream")
            exchange.sendResponseHeaders(200, 0)
            exchange.responseBody.use { out ->
                repeat(12) { index ->
                    out.write(sseChunk(content = "parte$index").toByteArray(Charsets.UTF_8))
                    out.flush()
                    Thread.sleep(150)
                }
            }
        }.use { upstream ->
            ProxyHarness(
                upstream,
                configTransform = { it.copy(inactivityTimeoutMs = 250, totalTimeoutMs = 500) },
            ).use { proxy ->
                val client = newClient()
                try {
                    val started = System.currentTimeMillis()
                    val response = client.postLivre(proxy.url, validBody())
                    val elapsed = System.currentTimeMillis() - started
                    assertEquals(HttpStatusCode.OK, response.status)
                    val events = parseEvents(response.bodyAsText())
                    val last = events.last()
                    assertEquals("error", last["type"]!!.jsonPrimitive.content)
                    assertEquals(CoachLivreCloudErrorCode.TIMEOUT.wire, last["code"]!!.jsonPrimitive.content)
                    assertTrue(elapsed < 1_000, "expected total timeout, took ${elapsed}ms")
                    val logs = proxy.awaitLogs()
                    assertTrue(logs.any { it.contains("status=timeout") }, "logs=$logs")
                } finally {
                    client.close()
                }
            }
        }
    }

    @Test
    fun `client disconnect cancels upstream request promptly and logs cancelled`() = runBlocking {
        assertClientDisconnectCancels(RawStreamingUpstream(idleAfterFirst = false))
    }

    @Test
    fun `client disconnect cancels an idle upstream request before the inactivity timeout`() = runBlocking {
        assertClientDisconnectCancels(RawStreamingUpstream(idleAfterFirst = true))
    }

    private suspend fun assertClientDisconnectCancels(upstream: RawStreamingUpstream) {
        upstream.use { stream ->
            val cancelLogged = CountDownLatch(1)
            ProxyHarness(
                stream,
                configTransform = { it.copy(inactivityTimeoutMs = 5_000, totalTimeoutMs = 10_000) },
                onLog = { line -> if (line.contains("status=cancelled")) cancelLogged.countDown() },
            ).use { proxy ->
                val socket = Socket("127.0.0.1", proxy.port)
                socket.soTimeout = 3_000
                try {
                    val body = validBody()
                    val request = buildString {
                        append("POST $LIVRE_CHAT_PATH HTTP/1.1\r\n")
                        append("Host: 127.0.0.1:${proxy.port}\r\n")
                        append("X-Coach-Token: $TEST_PROXY_TOKEN\r\n")
                        append("Content-Type: application/json\r\n")
                        append("Content-Length: ${body.toByteArray().size}\r\n")
                        append("Connection: close\r\n\r\n")
                        append(body)
                    }
                    socket.getOutputStream().write(request.toByteArray(Charsets.UTF_8))
                    socket.getOutputStream().flush()
                    val input = socket.getInputStream()
                    val seen = StringBuilder()
                    val buffer = ByteArray(512)
                    while (!seen.contains("text_delta")) {
                        val read = input.read(buffer)
                        if (read == -1) break
                        seen.append(String(buffer, 0, read, Charsets.UTF_8))
                    }
                    assertTrue(seen.contains("text_delta"), "proxy did not stream the first event")
                    socket.close()

                    assertTrue(
                        stream.disconnected.await(2, TimeUnit.SECONDS),
                        "client disconnect did not propagate to upstream",
                    )
                    assertTrue(
                        cancelLogged.await(2, TimeUnit.SECONDS),
                        "cancellation was not logged: ${proxy.logs}",
                    )
                } finally {
                    runCatching { socket.close() }
                }
            }
        }
    }

    @Test
    fun `rate limit counts each round and returns retry-after with typed 429`() = runBlocking {
        FakeUpstream { exchange, _ -> exchange.respondSse(listOf(stopSse())) }.use { upstream ->
            ProxyHarness(
                upstream,
                configTransform = { it.copy(rateLimit = 2, rateWindowSeconds = 60) },
            ).use { proxy ->
                val client = newClient()
                try {
                    val first = client.postLivre(proxy.url, validBody())
                    assertEquals(HttpStatusCode.OK, first.status)
                    val second = client.postLivre(proxy.url, validBody())
                    assertEquals(HttpStatusCode.OK, second.status)
                    val third = client.postLivre(proxy.url, validBody())
                    assertEquals(HttpStatusCode.TooManyRequests, third.status)
                    val retryAfter = third.headers[HttpHeaders.RetryAfter]
                    assertNotNull(retryAfter)
                    assertTrue(retryAfter.toLong() > 0)
                    assertTrue(third.contentType().toString().startsWith("application/x-ndjson"))
                    assertEquals(
                        CoachLivreCloudErrorCode.RATE_LIMITED.wire,
                        errorCode(third.bodyAsText()),
                    )
                    assertEquals(2, upstream.requestCount)
                    assertTrue(proxy.awaitLogs(minimum = 3).any { it.contains("status=rate_limited") })
                } finally {
                    client.close()
                }
            }
        }
    }

    @Test
    fun `budget blocking rejects exhausted budget before upstream`() = runBlocking {
        FakeUpstream { exchange, _ -> exchange.respondSse(listOf(stopSse())) }.use { upstream ->
            val budget = CoachBudgetTracker(limitUsd = 1.0)
            budget.record(1.0)
            ProxyHarness(upstream, budget = budget, budgetBlocking = true).use { proxy ->
                val client = newClient()
                try {
                    val response = client.postLivre(proxy.url, validBody())
                    assertEquals(HttpStatusCode.ServiceUnavailable, response.status)
                    assertEquals(
                        CoachLivreCloudErrorCode.BUDGET_EXCEEDED.wire,
                        errorCode(response.bodyAsText()),
                    )
                    assertEquals(0, upstream.requestCount)
                    assertTrue(proxy.awaitLogs().single().contains("status=budget_exceeded"))
                } finally {
                    client.close()
                }
            }
        }
    }

    @Test
    fun `budget records pinned cost and cache hit without blocking by default`() = runBlocking {
        val sse = sseChunk(content = "custa") + sseChunk(finishReason = "stop", usage = usageJson()) +
            "data: [DONE]\n\n"
        FakeUpstream { exchange, _ -> exchange.respondSse(listOf(sse)) }.use { upstream ->
            val budget = CoachBudgetTracker(limitUsd = 10.0)
            budget.record(10.0) // exhausted, but blocking is opt-in false by default
            ProxyHarness(upstream, budget = budget, budgetBlocking = false).use { proxy ->
                val client = newClient()
                try {
                    val response = client.postLivre(proxy.url, validBody())
                    assertEquals(HttpStatusCode.OK, response.status)
                    assertEquals(1, upstream.requestCount)
                    assertEquals(10.0 + 0.00004224, budget.spentUsd(), 1e-12)
                    val line = proxy.awaitLogs().single()
                    assertTrue(line.contains("kind=livre"))
                    assertTrue(line.contains("model=deepseek-flash"))
                    assertTrue(line.contains("status=ok"))
                    assertTrue(line.contains("promptTokens=100"))
                    assertTrue(line.contains("completionTokens=20"))
                    assertTrue(line.contains("cacheHitTokens=40"))
                    assertTrue(line.contains("estimatedCostUsd=0.000042240"))
                } finally {
                    client.close()
                }
            }
        }
    }

    @Test
    fun `logs stay structural and never carry payload question answer arguments results or tokens`() = runBlocking {
        val assistant = """{"role":"assistant","content":null,"tool_calls":[{"id":"call_1","type":"function",""" +
            """"function":{"name":"get_health","arguments":"{\"x\":\"SEGREDO_ARGS\"}"}}]}"""
        val tool = """{"role":"tool","tool_call_id":"call_1","content":"SEGREDO_RESULT"}"""
        val request = validBody(question = "SEGREDO_PERGUNTA", middleMessages = listOf(assistant, tool))
        val sse = sseChunk(content = "SEGREDO_RESPOSTA", reasoning = "SEGREDO_REASONING") +
            sseChunk(finishReason = "stop", usage = usageJson()) + "data: [DONE]\n\n"
        FakeUpstream { exchange, _ -> exchange.respondSse(listOf(sse)) }.use { upstream ->
            ProxyHarness(upstream).use { proxy ->
                val client = newClient()
                try {
                    val response = client.postLivre(proxy.url, request)
                    assertEquals(HttpStatusCode.OK, response.status)
                    val log = proxy.awaitLogs().single()
                    for (secret in listOf(
                        "SEGREDO_PERGUNTA",
                        "SEGREDO_ARGS",
                        "SEGREDO_RESULT",
                        "SEGREDO_RESPOSTA",
                        "SEGREDO_REASONING",
                        TEST_PROXY_TOKEN,
                        TEST_UPSTREAM_KEY,
                        "Bearer",
                    )) {
                        assertFalse(log.contains(secret), "log leaked $secret: $log")
                    }
                    assertTrue(log.startsWith("kind=livre "))
                    for (field in listOf(
                        " model=",
                        " status=ok",
                        " elapsedMs=",
                        " promptTokens=",
                        " completionTokens=",
                        " cacheHitTokens=",
                        " estimatedCostUsd=",
                        " finishReason=stop",
                    )) {
                        assertTrue(log.contains(field), "missing structural field $field in $log")
                    }
                } finally {
                    client.close()
                }
            }
        }
    }

    @Test
    fun `route rejects contract violations denylist and limits before upstream`() = runBlocking {
        val marker = "SEGREDO_INVALIDO"
        val invalidBodies = listOf(
            bodyWithTopLevelField("model", "\"deepseek-v4-pro\""),
            bodyWithTopLevelField("deepseek_web_search", "true"),
            bodyWithTopLevelField("deepseek_read_url", "true"),
            bodyWithTopLevelField("user_id", "\"x\""),
            bodyWithTopLevelField("safety_check", "true"),
            bodyWithTopLevelField("title", "\"x\""),
            """{"messages":[{"role":"developer","content":"$marker"}]}""",
            """{"messages":[{"role":"system","content":"x"},{"role":"assistant","content":null,""" +
                """"tool_calls":[{"id":"c1","type":"function","function":{"name":"unknown_tool",""" +
                """"arguments":"{}"}}]}]}""",
            """{"messages":[{"role":"system","content":"x"},{"role":"user","content":"y",""" +
                """"tool":"$marker"}]}""",
            "not json $marker",
        )
        FakeUpstream { exchange, _ -> exchange.respondSse(listOf(stopSse())) }.use { upstream ->
            ProxyHarness(upstream).use { proxy ->
                val client = newClient()
                try {
                    for (body in invalidBodies) {
                        val response = client.postLivre(proxy.url, body)
                        assertEquals(HttpStatusCode.BadRequest, response.status, "body=$body")
                        val raw = response.bodyAsText()
                        assertEquals(CoachLivreCloudErrorCode.INVALID_REQUEST.wire, errorCode(raw))
                        assertFalse(raw.contains(marker))
                    }
                    val logs = proxy.awaitLogs(minimum = invalidBodies.size)
                    assertFalse(logs.any { it.contains(marker) })
                    assertEquals(0, upstream.requestCount)
                } finally {
                    client.close()
                }
            }
        }
    }

    @Test
    fun `route rejects oversized body and oversized context with typed 413 before upstream`() = runBlocking {
        FakeUpstream { exchange, _ -> exchange.respondSse(listOf(stopSse())) }.use { upstream ->
            ProxyHarness(
                upstream,
                configTransform = { it.copy(maxBodyBytes = 150) },
            ).use { proxy ->
                val client = newClient()
                try {
                    val response = client.postLivre(proxy.url, validBody(question = "x".repeat(400)))
                    assertEquals(HttpStatusCode.PayloadTooLarge, response.status)
                    assertEquals(
                        CoachLivreCloudErrorCode.INVALID_REQUEST.wire,
                        errorCode(response.bodyAsText()),
                    )
                    assertTrue(proxy.awaitLogs().single().contains("status=payload_too_large"))
                    assertEquals(0, upstream.requestCount)
                } finally {
                    client.close()
                }
            }
        }
        FakeUpstream { exchange, _ -> exchange.respondSse(listOf(stopSse())) }.use { upstream ->
            ProxyHarness(
                upstream,
                configTransform = {
                    it.copy(contextTokens = 5_000, maxOutputTokens = 1_200, marginTokens = 500)
                },
            ).use { proxy ->
                val client = newClient()
                try {
                    val config = proxy.config
                    val huge = "a".repeat(config.maxMessageChars + 10)
                    val response = client.postLivre(proxy.url, validBody(question = huge))
                    assertEquals(HttpStatusCode.PayloadTooLarge, response.status)
                    assertEquals(
                        CoachLivreCloudErrorCode.INVALID_REQUEST.wire,
                        errorCode(response.bodyAsText()),
                    )
                    assertEquals(0, upstream.requestCount)
                } finally {
                    client.close()
                }
            }
        }
    }

    @Test
    fun `health stays unauthenticated and legacy routes keep matching beside livre route`() = runBlocking {
        val legacyServer = embeddedServer(Netty, port = 0, host = "127.0.0.1") {
            routing {
                get("/health") {
                    val (status, body) = healthReport(listOf("deepseek"))
                    call.respondText(body, ContentType.Text.Plain, status = status)
                }
                post(LIVRE_CHAT_PATH) { call.respondText("livre") }
                post("/api/v1/coach/{kind}") {
                    call.respondText("legacy:${call.parameters["kind"]}")
                }
            }
        }.start(wait = false)
        try {
            val port = legacyServer.engine.resolvedConnectors().first().port
            val client = newClient()
            try {
                val health = client.get("http://127.0.0.1:$port/health")
                assertEquals(HttpStatusCode.OK, health.status)
                assertTrue(health.bodyAsText().startsWith("ok upstreams=deepseek"))
                val legacy = client.post("http://127.0.0.1:$port/api/v1/coach/explain") {
                    header(HttpHeaders.ContentType, ContentType.Application.Json.toString())
                    setBody("{}")
                }
                assertEquals("legacy:explain", legacy.bodyAsText())
                val livre = client.post("http://127.0.0.1:$port$LIVRE_CHAT_PATH") {
                    header(HttpHeaders.ContentType, ContentType.Application.Json.toString())
                    setBody("{}")
                }
                assertEquals("livre", livre.bodyAsText())
            } finally {
                client.close()
            }
        } finally {
            legacyServer.stop(0, 500)
        }
        FakeUpstream { exchange, _ -> exchange.respondSse(listOf(stopSse())) }.use { upstream ->
            ProxyHarness(upstream).use { proxy ->
                val client = newClient()
                try {
                    val health = client.get(proxy.healthUrl)
                    assertEquals(HttpStatusCode.OK, health.status)
                    val body = health.bodyAsText()
                    assertTrue(body.contains("ok upstreams=deepseek"))
                    assertFalse(body.contains(TEST_UPSTREAM_KEY))
                } finally {
                    client.close()
                }
            }
        }
    }
}

private class RawStreamingUpstream(private val idleAfterFirst: Boolean = false) :
    LivreTestUpstream,
    AutoCloseable {
    private val serverSocket = ServerSocket(0)
    override val url: String = "http://127.0.0.1:${serverSocket.localPort}/chat/completions"
    val disconnected = CountDownLatch(1)
    private val socketRef = AtomicReference<Socket?>()

    private val thread = Thread {
        try {
            val socket = serverSocket.accept()
            socketRef.set(socket)
            val input = socket.getInputStream()
            val headerBytes = StringBuilder()
            while (!headerBytes.contains("\r\n\r\n")) {
                val byte = input.read()
                if (byte == -1) return@Thread
                headerBytes.append(byte.toChar())
            }
            val contentLength = headerBytes.toString().lines()
                .firstOrNull { it.startsWith("Content-Length:", ignoreCase = true) }
                ?.substringAfter(':')
                ?.trim()
                ?.toIntOrNull()
                ?: 0
            repeat(contentLength) {
                if (input.read() == -1) return@Thread
            }
            val output = socket.getOutputStream()
            fun writeRaw(text: String) {
                output.write(text.toByteArray(Charsets.UTF_8))
                output.flush()
            }

            fun writeChunk(text: String) {
                val bytes = text.toByteArray(Charsets.UTF_8)
                output.write("${Integer.toHexString(bytes.size)}\r\n".toByteArray(Charsets.UTF_8))
                output.write(bytes)
                output.write("\r\n".toByteArray(Charsets.UTF_8))
                output.flush()
            }

            writeRaw(
                "HTTP/1.1 200 OK\r\nContent-Type: text/event-stream\r\n" +
                    "Transfer-Encoding: chunked\r\nConnection: close\r\n\r\n",
            )
            writeChunk(sseChunk(content = "primeiro"))
            val reader = Thread {
                try {
                    while (input.read() != -1) {
                        // Drain until the proxy cancels the upstream connection.
                    }
                } catch (_: IOException) {
                    // Closed connection is the expected cancellation path.
                } finally {
                    disconnected.countDown()
                }
            }.apply {
                isDaemon = true
                start()
            }
            try {
                if (idleAfterFirst) {
                    disconnected.await(10, TimeUnit.SECONDS)
                } else {
                    var index = 0
                    while (!socket.isClosed) {
                        writeChunk(sseChunk(content = "tick${index++}"))
                        Thread.sleep(20)
                    }
                }
            } catch (_: Exception) {
                disconnected.countDown()
            }
            reader.join(200)
        } catch (_: Exception) {
            disconnected.countDown()
        }
    }.apply {
        isDaemon = true
        start()
    }

    override fun close() {
        runCatching { socketRef.get()?.close() }
        runCatching { serverSocket.close() }
    }
}
