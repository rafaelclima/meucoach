package com.meucoach.app.coach.probe

import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.data.Offset
import org.json.JSONObject
import org.junit.Test
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.concurrent.thread

/**
 * Offline client tests of the CP-01 harness: a local loopback fake HTTP
 * server captures requests and returns synthetic JSON/SSE. No external
 * network, no paid API, no real token.
 */
class DeepSeekSpikeClientTest {
    @Test
    fun `non-streaming request keeps explicit thinking max_tokens and no top_p`() {
        val server = FakeHttpServer { _, _ ->
            FakeResponse(
                200,
                "application/json",
                """{"model":"deepseek-flash","choices":[{"index":0,"finish_reason":"stop",""" +
                    """"message":{"role":"assistant","content":"ok"}}],""" +
                    """"usage":{"prompt_tokens":10,"completion_tokens":2,"total_tokens":12,""" +
                    """"prompt_cache_hit_tokens":4,"prompt_cache_miss_tokens":6}}""",
            )
        }
        server.start()
        try {
            val client = DeepSeekSpikeClient(
                apiKey = "fake-token-for-test",
                baseUrl = "http://127.0.0.1:${server.port}/chat/completions",
            )
            val response = client.complete(
                SpikeChatRequest(
                    model = "deepseek-flash",
                    messages = listOf(JSONObject().put("role", "user").put("content", "Oi")),
                    maxTokens = 321,
                    temperature = 0.6,
                    thinking = SpikeThinking.DISABLED,
                    stream = false,
                ),
            )
            assertThat(response.content).isEqualTo("ok")
            assertThat(response.finishReason).isEqualTo("stop")
            assertThat(response.usage.promptTokens).isEqualTo(10)
            assertThat(response.usage.cacheHitTokens).isEqualTo(4)
            assertThat(
                DeepSeekSpikePricing.costUsd("deepseek-flash", 10, 2, 4),
            ).isCloseTo(0.000004224, Offset.offset(1e-12))
            val captured = server.requests.single()
            assertThat(captured.headers["authorization"]).isEqualTo("Bearer fake-token-for-test")
            val body = JSONObject(captured.body)
            assertThat(body.getJSONObject("thinking").getString("type")).isEqualTo("disabled")
            assertThat(body.getInt("max_tokens")).isEqualTo(321)
            assertThat(body.getDouble("temperature")).isEqualTo(0.6)
            assertThat(body.has("top_p")).isFalse()
            assertThat(body.has("tools")).isFalse()
            assertThat(body.has("user_id")).isFalse()
            assertThat(body.has("safety_check")).isFalse()
            assertThat(body.has("title")).isFalse()
            assertThat(body.getBoolean("stream")).isFalse()
        } finally {
            server.close()
        }
    }

    @Test
    fun `streaming parser assembles fragmented parallel tool calls and usage from last chunk`() {
        val sse = buildString {
            appendLine(
                """data: {"model":"deepseek-flash","choices":[{"index":0,"delta":{"role":"assistant",""" +
                    """"reasoning_content":"segredo-raciocinio","tool_calls":[{"index":0,"id":"call_1",""" +
                    """"type":"function","function":{"name":"search_activities","arguments":"{\"lim"}}]}}]}""",
            )
            appendLine(
                """data: {"choices":[{"index":0,"delta":{"tool_calls":[{"index":0,"function":""" +
                    """{"arguments":"it\":2}"}}]}}]}""",
            )
            appendLine(
                """data: {"choices":[{"index":0,"delta":{"tool_calls":[{"index":1,"id":"call_2",""" +
                    """"type":"function","function":{"name":"get_health","arguments":"{}"}}]}}]}""",
            )
            appendLine("""data: {"choices":[{"index":0,"delta":{"content":"Olá"}}]}""")
            appendLine(
                """data: {"choices":[{"index":0,"delta":{},"finish_reason":"tool_calls"}],""" +
                    """"usage":{"prompt_tokens":50,"completion_tokens":10,"prompt_cache_hit_tokens":20,""" +
                    """"prompt_cache_miss_tokens":30,"total_tokens":60}}""",
            )
            appendLine("data: [DONE]")
        }
        val server = FakeHttpServer { _, _ -> FakeResponse(200, "text/event-stream", sse) }
        server.start()
        try {
            val client = DeepSeekSpikeClient(
                apiKey = "fake-token-for-test",
                baseUrl = "http://127.0.0.1:${server.port}/chat/completions",
            )
            val deltas = mutableListOf<String>()
            val response = client.stream(
                SpikeChatRequest(
                    model = "deepseek-flash",
                    messages = listOf(JSONObject().put("role", "user").put("content", "Oi")),
                    tools = DeepSeekSpikeTools.cloudToolsJsonArray(),
                    toolChoice = "auto",
                    maxTokens = 1200,
                    temperature = 0.6,
                    thinking = SpikeThinking.DISABLED,
                    stream = true,
                ),
                onTextDelta = { deltas += it },
            )
            assertThat(deltas).containsExactly("Olá")
            assertThat(response.content).isEqualTo("Olá")
            assertThat(response.reasoningContent).isNull()
            assertThat(response.reasoningSeen).isTrue()
            assertThat(response.toolCalls).hasSize(2)
            assertThat(response.toolCalls[0].id).isEqualTo("call_1")
            assertThat(response.toolCalls[0].name).isEqualTo("search_activities")
            assertThat(response.toolCalls[0].argumentsJson).isEqualTo("""{"limit":2}""")
            assertThat(response.toolCalls[1].id).isEqualTo("call_2")
            assertThat(response.toolCalls[1].name).isEqualTo("get_health")
            assertThat(response.fragmentedToolCalls).isTrue()
            assertThat(response.toolCallFragments).isEqualTo(3)
            assertThat(response.finishReason).isEqualTo("tool_calls")
            assertThat(response.usage.promptTokens).isEqualTo(50)
            assertThat(response.usage.cacheHitTokens).isEqualTo(20)
            assertThat(response.firstContentDeltaNanos).isNotNull()
            val body = JSONObject(server.requests.single().body)
            assertThat(body.getBoolean("stream")).isTrue()
            assertThat(body.getJSONObject("stream_options").getBoolean("include_usage")).isTrue()
            assertThat(body.getJSONArray("tools").length()).isEqualTo(15)
            assertThat(body.getString("tool_choice")).isEqualTo("auto")
            assertThat(body.getJSONObject("thinking").getString("type")).isEqualTo("disabled")
            assertThat(body.has("top_p")).isFalse()
            assertThat(body.has("reasoning_content")).isFalse()
        } finally {
            server.close()
        }
    }

    @Test
    fun `thinking low is explicit and omits temperature`() {
        val server = FakeHttpServer { _, _ ->
            FakeResponse(
                200,
                "application/json",
                """{"model":"deepseek-flash","choices":[{"index":0,"finish_reason":"stop",""" +
                    """"message":{"role":"assistant","content":"ok","reasoning_content":"r"}}],""" +
                    """"usage":{"prompt_tokens":1,"completion_tokens":1,"total_tokens":2}}""",
            )
        }
        server.start()
        try {
            val client = DeepSeekSpikeClient(
                apiKey = "fake-token-for-test",
                baseUrl = "http://127.0.0.1:${server.port}/chat/completions",
            )
            val response = client.complete(
                SpikeChatRequest(
                    model = "deepseek-flash",
                    messages = listOf(JSONObject().put("role", "user").put("content", "Oi")),
                    maxTokens = 10,
                    temperature = 0.6,
                    thinking = SpikeThinking.LOW,
                    stream = false,
                ),
            )
            assertThat(response.reasoningContent).isEqualTo("r")
            val body = JSONObject(server.requests.single().body)
            assertThat(body.getJSONObject("thinking").getString("type")).isEqualTo("enabled")
            assertThat(body.getString("reasoning_effort")).isEqualTo("low")
            assertThat(body.has("temperature")).isFalse()
            assertThat(body.has("top_p")).isFalse()
        } finally {
            server.close()
        }
    }

    @Test
    fun `http error is typed and never exposes response body or token`() {
        val server = FakeHttpServer { _, _ ->
            FakeResponse(429, "application/json", """{"error":"SEGREDO-CORPO-ERRO"}""")
        }
        server.start()
        try {
            val client = DeepSeekSpikeClient(
                apiKey = "fake-token-for-test",
                baseUrl = "http://127.0.0.1:${server.port}/chat/completions",
            )
            val error = try {
                client.complete(
                    SpikeChatRequest(
                        model = "deepseek-flash",
                        messages = listOf(JSONObject().put("role", "user").put("content", "Oi")),
                        maxTokens = 10,
                        temperature = 0.6,
                        stream = false,
                    ),
                )
                null
            } catch (caught: DeepSeekSpikeHttpException) {
                caught
            }
            assertThat(error).isNotNull()
            assertThat(error!!.statusCode).isEqualTo(429)
            assertThat(error.errorClass).isEqualTo("http_429")
            assertThat(error.message).isEqualTo("http_429")
            assertThat(error.message).doesNotContain("SEGREDO")
            assertThat(error.message).doesNotContain("fake-token-for-test")
        } finally {
            server.close()
        }
    }
}

data class FakeCapturedRequest(val headers: Map<String, String>, val body: String)

data class FakeResponse(val status: Int, val contentType: String, val body: String)

class FakeHttpServer(private val respond: (String, Map<String, String>) -> FakeResponse) {
    private val socket = ServerSocket(0, 1, InetAddress.getByName("127.0.0.1"))
    val port: Int = socket.localPort
    val requests = CopyOnWriteArrayList<FakeCapturedRequest>()

    @Volatile
    private var running = true
    private var worker: Thread? = null

    fun start() {
        worker = thread(isDaemon = true, name = "fake-deepseek-http") {
            while (running) {
                val client = try {
                    socket.accept()
                } catch (_: Exception) {
                    break
                }
                client.use { handle(it) }
            }
        }
    }

    private fun handle(client: Socket) {
        val input = client.getInputStream()
        val requestLine = readLineBytes(input, Charsets.UTF_8) ?: return
        val headers = linkedMapOf<String, String>()
        while (true) {
            val line = readLineBytes(input, Charsets.UTF_8) ?: break
            if (line.isEmpty()) break
            val index = line.indexOf(':')
            if (index > 0) headers[line.substring(0, index).trim().lowercase()] = line.substring(index + 1).trim()
        }
        val length = headers["content-length"]?.toIntOrNull() ?: 0
        val bodyBytes = ByteArray(length)
        var read = 0
        while (read < length) {
            val count = input.read(bodyBytes, read, length - read)
            if (count < 0) break
            read += count
        }
        val body = String(bodyBytes, 0, read, Charsets.UTF_8).trim()
        requests += FakeCapturedRequest(headers, body)
        val response = respond(body, headers)
        val bytes = response.body.toByteArray(Charsets.UTF_8)
        val reason = when (response.status) {
            200 -> "OK"
            429 -> "Too Many Requests"
            else -> "Error"
        }
        val head = "HTTP/1.1 ${response.status} $reason\r\n" +
            "Content-Type: ${response.contentType}\r\n" +
            "Content-Length: ${bytes.size}\r\n" +
            "Connection: close\r\n\r\n"
        client.getOutputStream().use { output ->
            output.write(head.toByteArray(Charsets.UTF_8))
            output.write(bytes)
            output.flush()
        }
        @Suppress("UNUSED_VARIABLE")
        val unused = requestLine
    }

    private fun readLineBytes(input: java.io.InputStream, charset: java.nio.charset.Charset): String? {
        val buffer = java.io.ByteArrayOutputStream()
        while (true) {
            val byte = input.read()
            if (byte < 0) {
                if (buffer.size() == 0) return null
                break
            }
            if (byte == '\n'.code) break
            if (byte != '\r'.code) buffer.write(byte)
        }
        return buffer.toString(charset.name())
    }

    fun close() {
        running = false
        runCatching { socket.close() }
        worker?.join(1000)
    }
}
