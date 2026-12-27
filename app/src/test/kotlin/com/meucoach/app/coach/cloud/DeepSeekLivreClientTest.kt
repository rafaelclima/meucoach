package com.meucoach.app.coach.cloud

import com.meucoach.core.coach.contract.CoachLivreCloudErrorCode
import com.meucoach.core.coach.contract.CoachLivreCloudEvent
import com.meucoach.core.coach.contract.CoachLivreCloudFinishReason
import com.meucoach.core.coach.contract.CoachLivreCloudToolCall
import com.meucoach.core.coach.contract.CoachLivreCloudUsage
import com.meucoach.core.domain.coach.chat.CloudMessage
import com.meucoach.core.domain.coach.chat.CloudMessageJson
import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.assertj.core.api.Assertions.assertThat
import org.json.JSONObject
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLog
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class DeepSeekLivreClientTest {

    @Test
    fun `request is canonical messages only with route headers and exact body`() = runBlocking {
        val method = AtomicReference<String>()
        val path = AtomicReference<String>()
        val contentType = AtomicReference<String>()
        val token = AtomicReference<String>()
        val body = AtomicReference<String>()
        val messages = listOf(
            CloudMessage.System("Sistema seguro"),
            CloudMessage.User("Pergunta sintética"),
            CloudMessage.Tool(toolCallId = "call_9", content = "resultado"),
        )
        val response = listOf(
            """{"type":"text_delta","text":"Olá "}""",
            """{"type":"text_delta","text":"atleta"}""",
            """{"type":"done","finish_reason":"stop","model":"deepseek-flash","usage":{""" +
                """"prompt_tokens":10,"completion_tokens":5,"prompt_cache_hit_tokens":3,""" +
                """"prompt_cache_miss_tokens":7,"total_tokens":15}}""",
        ).joinToString("\n") + "\n"

        withServer(handler = { exchange ->
            method.set(exchange.requestMethod)
            path.set(exchange.requestURI.path)
            contentType.set(exchange.requestHeaders.getFirst("Content-Type"))
            token.set(exchange.requestHeaders.getFirst("X-Coach-Token"))
            body.set(exchange.requestBody.bufferedReader(Charsets.UTF_8).readText())
            respond(exchange, response)
        }) { url ->
            val client = DeepSeekLivreClient(baseUrl = url, token = "token-secreto")
            val result = client.send(messages, remainingMs = 5_000)

            assertThat(result).isEqualTo(
                CoachLivreCloudRoundResult.Completed(
                    text = "Olá atleta",
                    toolCalls = emptyList(),
                    finishReason = CoachLivreCloudFinishReason.STOP,
                    model = "deepseek-flash",
                    usage = CoachLivreCloudUsage(
                        promptTokens = 10,
                        completionTokens = 5,
                        promptCacheHitTokens = 3,
                        promptCacheMissTokens = 7,
                        totalTokens = 15,
                    ),
                ),
            )
        }

        assertThat(method.get()).isEqualTo("POST")
        assertThat(path.get()).isEqualTo("/api/v1/coach/livre/chat")
        assertThat(contentType.get()).isEqualTo("application/json")
        assertThat(token.get()).isEqualTo("token-secreto")
        // Ignore the response parsing above: validate the exact request body.
        val expected = "{\"messages\":" + CloudMessageJson.encode(messages) + "}"
        assertThat(body.get()).isEqualTo(expected)
        val json = JSONObject(body.get())
        assertThat(json.keys().asSequence().toList()).containsExactly("messages")
        assertThat(body.get()).doesNotContain("\"model\"", "\"tools\"", "\"thinking\"")
        Unit
    }

    @Test
    fun `delivers multiple text deltas incrementally before done arrives`() = runBlocking {
        val events = CopyOnWriteArrayList<CoachLivreCloudEvent>()
        val firstDeltaSeen = CountDownLatch(1)
        val secondDeltaSeen = CountDownLatch(1)
        val textOne = """{"type":"text_delta","text":"Olá "}"""
        val textTwo = """{"type":"text_delta","text":"atleta"}"""
        val done = """{"type":"done","finish_reason":"stop","model":"deepseek-flash","usage":{""" +
            """"prompt_tokens":4,"completion_tokens":2,"prompt_cache_hit_tokens":0,""" +
            """"prompt_cache_miss_tokens":4,"total_tokens":6}}"""
        withServer(handler = { exchange ->
            exchange.responseHeaders.add("Content-Type", "application/x-ndjson")
            exchange.sendResponseHeaders(200, 0)
            exchange.responseBody.use { out ->
                out.write((textOne + "\n").toByteArray(Charsets.UTF_8))
                out.flush()
                firstDeltaSeen.await(2, TimeUnit.SECONDS)
                out.write((textTwo + "\n").toByteArray(Charsets.UTF_8))
                out.flush()
                secondDeltaSeen.await(2, TimeUnit.SECONDS)
                out.write((done + "\n").toByteArray(Charsets.UTF_8))
                out.flush()
            }
        }) { url ->
            val result = DeepSeekLivreClient(baseUrl = url, token = "t").send(
                listOf(CloudMessage.User("q")),
                remainingMs = 5_000,
            ) { event ->
                events += event
                if (event == CoachLivreCloudEvent.TextDelta("Olá ")) firstDeltaSeen.countDown()
                if (event == CoachLivreCloudEvent.TextDelta("atleta")) secondDeltaSeen.countDown()
            }

            assertThat(events.filterIsInstance<CoachLivreCloudEvent.TextDelta>().map { it.text })
                .containsExactly("Olá ", "atleta")
            assertThat(events.last()).isInstanceOf(CoachLivreCloudEvent.Done::class.java)
            assertThat(result).isInstanceOf(CoachLivreCloudRoundResult.Completed::class.java)
            assertThat((result as CoachLivreCloudRoundResult.Completed).text).isEqualTo("Olá atleta")
            assertThat(firstDeltaSeen.count).isEqualTo(0)
            assertThat(secondDeltaSeen.count).isEqualTo(0)
        }
        Unit
    }

    @Test
    fun `error event after text delta becomes typed remote failure without done`() = runBlocking {
        val events = CopyOnWriteArrayList<CoachLivreCloudEvent>()
        val body = listOf(
            """{"type":"text_delta","text":"parcial "}""",
            """{"type":"error","code":"rate_limited"}""",
        ).joinToString("\n") + "\n"
        withServer(response = body) { url ->
            val result = DeepSeekLivreClient(baseUrl = url, token = "t").send(
                listOf(CloudMessage.User("q")),
                remainingMs = 5_000,
            ) { events += it }

            assertThat(result).isEqualTo(
                CoachLivreCloudRoundResult.Failed(
                    kind = DeepSeekLivreFailure.REMOTE,
                    errorCode = CoachLivreCloudErrorCode.RATE_LIMITED,
                ),
            )
            assertThat(events).containsExactly(
                CoachLivreCloudEvent.TextDelta("parcial "),
                CoachLivreCloudEvent.Error(CoachLivreCloudErrorCode.RATE_LIMITED),
            )
        }
        Unit
    }

    @Test
    fun `reasoning content and unknown fields never become events logs or text`() = runBlocking {
        val usage = """"usage":{"prompt_tokens":1,"completion_tokens":1,"prompt_cache_hit_tokens":0,""" +
            """"prompt_cache_miss_tokens":0,"total_tokens":2}"""
        val bodies = listOf(
            """{"type":"reasoning_content","reasoning_content":"SEGREDO-RAZAO-1"}""" + "\n",
            """{"type":"text_delta","text":"SEGREDO-TEXTO-2","reasoning_content":"SEGREDO-RAZAO-2"}""" +
                "\n",
            """{"type":"text_delta","text":"SEGREDO-TEXTO-3","campoDesconhecido":1}""" + "\n",
            """{"type":"done","finish_reason":"stop","model":"m",$usage,""" +
                """"reasoning_content":"SEGREDO-RAZAO-4"}""" + "\n",
        )
        bodies.forEach { body ->
            ShadowLog.clear()
            val events = CopyOnWriteArrayList<CoachLivreCloudEvent>()
            withServer(response = body) { url ->
                val result = DeepSeekLivreClient(baseUrl = url, token = "token-secreto")
                    .send(listOf(CloudMessage.User("q")), remainingMs = 5_000) { events += it }

                assertThat(result).isEqualTo(CoachLivreCloudRoundResult.Failed(DeepSeekLivreFailure.PROTOCOL))
                assertThat(events).isEmpty()
                assertThat(result.toString()).doesNotContain("SEGREDO", "token-secreto")
            }
            val logs = ShadowLog.getLogs().joinToString("\n") { it.msg.orEmpty() }
            assertThat(logs).doesNotContain("SEGREDO", "token-secreto")
        }
        Unit
    }

    @Test
    fun `parses complete tool calls verbatim and done metadata from fragmented chunks and empty lines`() = runBlocking {
        val rawArgs = """ { "limit" : 2, "from" : "2026-12-20" } """
        val toolLine = """{"type":"tool_calls","calls":[""" +
            """{"id":"call_1","name":"search_activities","arguments":" { \"limit\" : 2, """ +
            """\"from\" : \"2026-12-20\" } "},""" +
            """{"id":"call_2","name":"get_profile","arguments":"{}"}]}"""
        val doneLine = """{"type":"done","finish_reason":"tool_calls","model":"deepseek-flash","usage":{""" +
            """"prompt_tokens":20,"completion_tokens":7,"prompt_cache_hit_tokens":11,""" +
            """"prompt_cache_miss_tokens":9,"total_tokens":27}}"""
        withServer(handler = { exchange ->
            exchange.sendResponseHeaders(200, 0)
            exchange.responseBody.use { out ->
                out.write("""{"type":"text_delta","text":"Pri""".toByteArray())
                out.flush()
                out.write("""meiro "}""".toByteArray() + byteArrayOf('\n'.code.toByte()))
                out.flush()
                out.write("\n   \n".toByteArray())
                out.flush()
                out.write(toolLine.substring(0, 30).toByteArray())
                out.flush()
                out.write((toolLine.substring(30) + "\r\n").toByteArray())
                out.flush()
                out.write(doneLine.toByteArray() + byteArrayOf('\n'.code.toByte()))
                out.flush()
            }
        }) { url ->
            val events = CopyOnWriteArrayList<CoachLivreCloudEvent>()
            val client = DeepSeekLivreClient(baseUrl = url, token = "t")
            val result = client.send(listOf(CloudMessage.User("q")), remainingMs = 5_000) { events += it }

            assertThat(result).isEqualTo(
                CoachLivreCloudRoundResult.Completed(
                    text = "Primeiro ",
                    toolCalls = listOf(
                        CoachLivreCloudToolCall("call_1", "search_activities", rawArgs),
                        CoachLivreCloudToolCall("call_2", "get_profile", "{}"),
                    ),
                    finishReason = CoachLivreCloudFinishReason.TOOL_CALLS,
                    model = "deepseek-flash",
                    usage = CoachLivreCloudUsage(
                        promptTokens = 20,
                        completionTokens = 7,
                        promptCacheHitTokens = 11,
                        promptCacheMissTokens = 9,
                        totalTokens = 27,
                    ),
                ),
            )
            assertThat(events.filterIsInstance<CoachLivreCloudEvent.TextDelta>().map { it.text })
                .containsExactly("Primeiro ")
            val toolEvent = events.filterIsInstance<CoachLivreCloudEvent.ToolCalls>().single()
            assertThat(toolEvent.calls.map { it.argumentsJson }).containsExactly(rawArgs, "{}")
            assertThat(events.last()).isInstanceOf(CoachLivreCloudEvent.Done::class.java)
        }
        Unit
    }

    @Test
    fun `accumulates multiple tool_calls events and preserves arguments verbatim`() = runBlocking {
        val first = """{"type":"tool_calls","calls":[{"id":"a","name":"get_profile","arguments":"{ }"}]}"""
        val second = """{"type":"tool_calls","calls":[{"id":"b","name":"get_plan",""" +
            """"arguments":"{ \"weekStart\" : \"2026-12-21\" }"}]}"""
        val done = """{"type":"done","finish_reason":"tool_calls","model":"m","usage":{""" +
            """"prompt_tokens":1,"completion_tokens":1,"prompt_cache_hit_tokens":0,""" +
            """"prompt_cache_miss_tokens":1,"total_tokens":2}}"""
        withServer(response = listOf(first, second, done).joinToString("\n") + "\n") { url ->
            val events = CopyOnWriteArrayList<CoachLivreCloudEvent>()
            val result = DeepSeekLivreClient(baseUrl = url, token = "t")
                .send(listOf(CloudMessage.User("q")), remainingMs = 5_000) { events += it }

            val completed = result as CoachLivreCloudRoundResult.Completed
            assertThat(completed.toolCalls.map { it.id }).containsExactly("a", "b")
            assertThat(completed.toolCalls.first().argumentsJson).isEqualTo("{ }")
            assertThat(completed.toolCalls.last().argumentsJson)
                .isEqualTo("""{ "weekStart" : "2026-12-21" }""")
            val toolEvents = events.filterIsInstance<CoachLivreCloudEvent.ToolCalls>()
            assertThat(toolEvents.map { event -> event.calls.map { it.id } })
                .containsExactly(listOf("a"), listOf("b"))
            assertThat(events.last()).isInstanceOf(CoachLivreCloudEvent.Done::class.java)
        }
        Unit
    }

    @Test
    fun `ndjson error event becomes typed remote failure with code`() = runBlocking {
        withServer(
            response = """{"type":"error","code":"rate_limited"}""" + "\n",
        ) { url ->
            val events = CopyOnWriteArrayList<CoachLivreCloudEvent>()
            val result = DeepSeekLivreClient(baseUrl = url, token = "t")
                .send(listOf(CloudMessage.User("q")), remainingMs = 5_000) { events += it }

            assertThat(result).isEqualTo(
                CoachLivreCloudRoundResult.Failed(
                    kind = DeepSeekLivreFailure.REMOTE,
                    errorCode = CoachLivreCloudErrorCode.RATE_LIMITED,
                ),
            )
            assertThat(events).containsExactly(
                CoachLivreCloudEvent.Error(CoachLivreCloudErrorCode.RATE_LIMITED),
            )
        }
        Unit
    }

    @Test
    fun `done usage cache counters propagate and malformed cache fields fail protocol cleanly`() = runBlocking {
        val validDone = """{"type":"done","finish_reason":"stop","model":"deepseek-flash","usage":{""" +
            """"prompt_tokens":20,"completion_tokens":6,"prompt_cache_hit_tokens":14,""" +
            """"prompt_cache_miss_tokens":6,"total_tokens":26}}""" + "\n"
        withServer(response = validDone) { url ->
            val events = CopyOnWriteArrayList<CoachLivreCloudEvent>()
            val result = DeepSeekLivreClient(baseUrl = url, token = "token-secreto")
                .send(listOf(CloudMessage.User("q")), remainingMs = 5_000) { events += it }
            val completed = result as CoachLivreCloudRoundResult.Completed
            val expectedUsage = CoachLivreCloudUsage(
                promptTokens = 20,
                completionTokens = 6,
                promptCacheHitTokens = 14,
                promptCacheMissTokens = 6,
                totalTokens = 26,
            )
            assertThat(completed.usage).isEqualTo(expectedUsage)
            assertThat(events.last()).isEqualTo(
                CoachLivreCloudEvent.Done(
                    finishReason = CoachLivreCloudFinishReason.STOP,
                    model = "deepseek-flash",
                    usage = expectedUsage,
                ),
            )
        }
        val malformed = listOf(
            """{"type":"done","finish_reason":"stop","model":"m","usage":{""" +
                """"prompt_tokens":1,"completion_tokens":1,"prompt_cache_miss_tokens":1,"total_tokens":2}}""",
            """{"type":"done","finish_reason":"stop","model":"m","usage":{""" +
                """"prompt_tokens":1,"completion_tokens":1,"prompt_cache_hit_tokens":-1,""" +
                """"prompt_cache_miss_tokens":1,"total_tokens":2}}""",
            """{"type":"done","finish_reason":"stop","model":"m","usage":{""" +
                """"prompt_tokens":1,"completion_tokens":1,"prompt_cache_hit_tokens":0,""" +
                """"prompt_cache_miss_tokens":1.5,"total_tokens":2}}""",
        )
        malformed.forEach { line ->
            ShadowLog.clear()
            withServer(response = line + "\n") { url ->
                val events = CopyOnWriteArrayList<CoachLivreCloudEvent>()
                val result = DeepSeekLivreClient(baseUrl = url, token = "token-secreto")
                    .send(listOf(CloudMessage.User("q")), remainingMs = 5_000) { events += it }
                assertThat(result).isEqualTo(CoachLivreCloudRoundResult.Failed(DeepSeekLivreFailure.PROTOCOL))
                assertThat(events).isEmpty()
            }
            val logs = ShadowLog.getLogs().joinToString("\n") { it.msg.orEmpty() }
            assertThat(logs).doesNotContain("SEGREDO", "token-secreto")
        }
        Unit
    }

    @Test
    fun `malformed ndjson lines or missing done become typed protocol failure without leaking payload`() = runBlocking {
        val usage = """"usage":{"prompt_tokens":1,"completion_tokens":1,"prompt_cache_hit_tokens":0,""" +
            """"prompt_cache_miss_tokens":0,"total_tokens":2}"""
        val badBodies = listOf(
            "",
            "not json\n",
            """{"type":"unknown","secret":"SEGREDO-LINHA"}""" + "\n",
            """{"type":"text_delta","text":""}""" + "\n",
            """{"type":"text_delta","text":"x","extra":1}""" + "\n",
            """{"type":"tool_calls","calls":[]}""" + "\n",
            """{"type":"tool_calls","calls":[{"id":"a","name":"get_profile","arguments":"{}"},""" +
                """{"id":"a","name":"get_profile","arguments":"{}"}]}""" + "\n",
            """{"type":"tool_calls","calls":[{"id":"a","name":"get_profile","arguments":{}}]}""" + "\n",
            """{"type":"done","finish_reason":"bogus","model":"m",$usage}""" + "\n",
            """{"type":"done","finish_reason":"stop","model":"m"}""" + "\n",
            """{"type":"done","finish_reason":"stop","model":"m","usage":{"prompt_tokens":-1,""" +
                """"completion_tokens":1,"prompt_cache_hit_tokens":0,""" +
                """"prompt_cache_miss_tokens":0,"total_tokens":1}}""" + "\n",
            """{"type":"text_delta","text":"SEGREDO-INCOMPLETO"}""" + "\n",
        )
        badBodies.forEach { body ->
            withServer(response = body) { url ->
                val result = DeepSeekLivreClient(baseUrl = url, token = "token-secreto")
                    .send(listOf(CloudMessage.User("q")), remainingMs = 5_000)

                assertThat(result).isEqualTo(
                    CoachLivreCloudRoundResult.Failed(kind = DeepSeekLivreFailure.PROTOCOL),
                )
                assertThat(result.toString()).doesNotContain("SEGREDO", "token-secreto")
            }
        }
        Unit
    }

    @Test
    fun `http errors become typed status failures without reading body or leaking headers and token`() = runBlocking {
        val statuses = listOf(400, 401, 413, 429, 502, 503, 504)
        statuses.forEach { status ->
            ShadowLog.clear()
            withServer(status = status, response = """{"error":"SEGREDO-CORPO-123"}""" + "\n") { url ->
                val events = CopyOnWriteArrayList<CoachLivreCloudEvent>()
                val result = DeepSeekLivreClient(baseUrl = url, token = "token-secreto")
                    .send(listOf(CloudMessage.User("q")), remainingMs = 5_000) { events += it }

                assertThat(result).isEqualTo(
                    CoachLivreCloudRoundResult.Failed(
                        kind = DeepSeekLivreFailure.HTTP,
                        httpStatus = status,
                    ),
                )
                assertThat(events).isEmpty()
                assertThat(result.toString()).doesNotContain("SEGREDO", "token-secreto")
            }
            val logs = ShadowLog.getLogs().joinToString("\n") { it.msg.orEmpty() }
            assertThat(logs).doesNotContain("SEGREDO", "token-secreto")
        }
        Unit
    }

    @Test
    fun `read timeout within remaining deadline becomes typed timeout`() = runBlocking {
        val release = CountDownLatch(1)
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/api/v1/coach/livre/chat") { exchange ->
            exchange.sendResponseHeaders(200, 0)
            release.await(2, TimeUnit.SECONDS)
            runCatching {
                exchange.responseBody.use { out ->
                    out.write("""{"type":"text_delta","text":"tarde"}""".toByteArray())
                }
            }
        }
        server.start()
        try {
            val client = DeepSeekLivreClient(
                baseUrl = "http://127.0.0.1:${server.address.port}",
                token = "t",
                connectTimeoutMs = 500,
                readTimeoutMs = 60,
            )
            val result = client.send(listOf(CloudMessage.User("q")), remainingMs = 1_000)

            assertThat(result).isEqualTo(CoachLivreCloudRoundResult.Failed(kind = DeepSeekLivreFailure.TIMEOUT))
        } finally {
            release.countDown()
            server.stop(0)
        }
        Unit
    }

    @Test
    fun `expired remaining deadline fails timeout without touching the network`() = runBlocking {
        val hits = AtomicInteger(0)
        withServer(handler = { exchange ->
            hits.incrementAndGet()
            respond(exchange, "")
        }) { url ->
            val result = DeepSeekLivreClient(baseUrl = url, token = "t")
                .send(listOf(CloudMessage.User("q")), remainingMs = 0)

            assertThat(result).isEqualTo(CoachLivreCloudRoundResult.Failed(kind = DeepSeekLivreFailure.TIMEOUT))
        }
        assertThat(hits.get()).isEqualTo(0)
        Unit
    }

    @Test
    fun `connection failure becomes typed io failure`() = runBlocking {
        val port = ServerSocket(0).use { it.localPort }
        val client = DeepSeekLivreClient(
            baseUrl = "http://127.0.0.1:$port",
            token = "t",
            connectTimeoutMs = 300,
            readTimeoutMs = 300,
        )
        val result = client.send(listOf(CloudMessage.User("q")), remainingMs = 1_000)

        assertThat(result).isEqualTo(CoachLivreCloudRoundResult.Failed(kind = DeepSeekLivreFailure.IO))
        Unit
    }

    @Test
    fun `cancel closes the active stream and aborts the read as cancelled`() = runBlocking {
        val firstLineSent = CountDownLatch(1)
        val deltaSeen = CountDownLatch(1)
        val release = CountDownLatch(1)
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/api/v1/coach/livre/chat") { exchange ->
            exchange.sendResponseHeaders(200, 0)
            val out = exchange.responseBody
            runCatching {
                out.write("""{"type":"text_delta","text":"parcial"}""".toByteArray())
                out.write("\n".toByteArray())
                out.flush()
            }
            firstLineSent.countDown()
            release.await(2, TimeUnit.SECONDS)
            runCatching { out.close() }
        }
        server.start()
        try {
            val client = DeepSeekLivreClient(
                baseUrl = "http://127.0.0.1:${server.address.port}",
                token = "t",
                connectTimeoutMs = 500,
                readTimeoutMs = 5_000,
            )
            val events = CopyOnWriteArrayList<CoachLivreCloudEvent>()
            val startedAt = System.nanoTime()
            val deferred = async(Dispatchers.IO) {
                client.send(listOf(CloudMessage.User("q")), remainingMs = 5_000) { event ->
                    events += event
                    if (event is CoachLivreCloudEvent.TextDelta) deltaSeen.countDown()
                }
            }
            assertThat(firstLineSent.await(2, TimeUnit.SECONDS)).isTrue()
            assertThat(deltaSeen.await(2, TimeUnit.SECONDS)).isTrue()
            client.cancel()
            val result = withTimeout(2_000) { deferred.await() }
            val elapsedMs = (System.nanoTime() - startedAt) / 1_000_000

            assertThat(result).isEqualTo(CoachLivreCloudRoundResult.Failed(kind = DeepSeekLivreFailure.CANCELLED))
            assertThat(events).containsExactly(CoachLivreCloudEvent.TextDelta("parcial"))
            assertThat(elapsedMs).isLessThan(1_800)
        } finally {
            release.countDown()
            server.stop(0)
        }
        Unit
    }

    @Test
    fun `blank base url or token is unavailable without network`() = runBlocking {
        val hits = AtomicInteger(0)
        withServer(handler = { exchange ->
            hits.incrementAndGet()
            respond(exchange, "")
        }) { url ->
            val blankBase = DeepSeekLivreClient(baseUrl = " ", token = "t")
            val blankToken = DeepSeekLivreClient(baseUrl = url, token = "  ")

            assertThat(blankBase.send(listOf(CloudMessage.User("q")), remainingMs = 1_000))
                .isEqualTo(CoachLivreCloudRoundResult.Failed(kind = DeepSeekLivreFailure.UNAVAILABLE))
            assertThat(blankToken.send(listOf(CloudMessage.User("q")), remainingMs = 1_000))
                .isEqualTo(CoachLivreCloudRoundResult.Failed(kind = DeepSeekLivreFailure.UNAVAILABLE))
        }
        assertThat(hits.get()).isEqualTo(0)
        Unit
    }

    private fun respond(exchange: HttpExchange, body: String) {
        val bytes = body.toByteArray(Charsets.UTF_8)
        exchange.responseHeaders.add("Content-Type", "application/x-ndjson")
        exchange.sendResponseHeaders(200, bytes.size.toLong())
        exchange.responseBody.use { it.write(bytes) }
    }

    private suspend fun withServer(
        status: Int = 200,
        response: String = "",
        handler: ((HttpExchange) -> Unit)? = null,
        block: suspend (String) -> Unit,
    ) {
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/api/v1/coach/livre/chat") { exchange ->
            try {
                if (handler != null) {
                    handler(exchange)
                } else {
                    val bytes = response.toByteArray(Charsets.UTF_8)
                    exchange.responseHeaders.add("Content-Type", "application/x-ndjson")
                    exchange.sendResponseHeaders(status, bytes.size.toLong())
                    exchange.responseBody.use { it.write(bytes) }
                }
            } catch (error: Exception) {
                runCatching { exchange.close() }
            }
        }
        server.start()
        try {
            block("http://127.0.0.1:${server.address.port}")
        } finally {
            server.stop(0)
        }
    }
}
