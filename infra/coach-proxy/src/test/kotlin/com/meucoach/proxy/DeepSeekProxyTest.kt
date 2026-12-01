package com.meucoach.proxy

import com.sun.net.httpserver.HttpServer
import io.ktor.client.HttpClient
import io.ktor.client.engine.cio.CIO
import io.ktor.client.plugins.HttpTimeout
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.net.InetSocketAddress
import java.time.YearMonth
import java.util.concurrent.atomic.AtomicReference
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DeepSeekProxyTest {
    @Test
    fun `deepseek body disables thinking and keeps the JSON contract`() {
        val body = buildDeepSeekBody("deepseek-flash", "explain", "{\"a\":1}")
        val parsed = Json.parseToJsonElement(body).jsonObject

        assertEquals("deepseek-flash", parsed["model"]!!.jsonPrimitive.content)
        assertEquals("disabled", parsed["thinking"]!!.jsonObject["type"]!!.jsonPrimitive.content)
        assertEquals(
            "json_object",
            parsed["response_format"]!!.jsonObject["type"]!!.jsonPrimitive.content,
        )
        val system = parsed["messages"]!!.jsonArray[0].jsonObject["content"]!!.jsonPrimitive.content
        assertTrue(system.contains("WhatsApp"), "system prompt must keep the coach voice")
        assertTrue(system.contains("\"title\""), "system prompt must keep the JSON schema")
    }

    @Test
    fun `deepseek body carries today history as chat messages and keeps the contract`() {
        val payload = """{"intent":"ASK_COACHING","question":"e amanhã?","engineContext":"dossiê","recentTurns":""" +
            """[{"role":"you","text":"por que hoje é fácil?"},{"role":"coach","text":"Porque o sono foi curto."}]}"""
        val body = buildDeepSeekBody("deepseek-flash", "free-answer", payload)
        val parsed = Json.parseToJsonElement(body).jsonObject
        val messages = parsed["messages"]!!.jsonArray

        assertEquals(4, messages.size)
        assertEquals("system", messages[0].jsonObject["role"]!!.jsonPrimitive.content)
        assertEquals("user", messages[1].jsonObject["role"]!!.jsonPrimitive.content)
        assertEquals("por que hoje é fácil?", messages[1].jsonObject["content"]!!.jsonPrimitive.content)
        assertEquals("assistant", messages[2].jsonObject["role"]!!.jsonPrimitive.content)
        assertEquals(
            "json_object",
            parsed["response_format"]!!.jsonObject["type"]!!.jsonPrimitive.content,
        )
    }

    @Test
    fun `openrouter body carries today history without breaking the contract`() {
        val payload = """{"intent":"ASK_COACHING","recentTurns":[{"role":"you","text":"valeu"}]}"""
        val body = buildOpenRouterBody("openrouter/free", "free-answer", payload)
        val parsed = Json.parseToJsonElement(body).jsonObject
        val messages = parsed["messages"]!!.jsonArray

        assertEquals(3, messages.size)
        assertEquals("user", messages[1].jsonObject["role"]!!.jsonPrimitive.content)
        assertEquals("valeu", messages[1].jsonObject["content"]!!.jsonPrimitive.content)
    }

    @Test
    fun `recent turns ignore malformed entries instead of breaking the call`() {
        assertTrue(recentTurnMessages("{}").isEmpty())
        assertTrue(recentTurnMessages("""{"recentTurns":"oops"}""").isEmpty())
        assertTrue(
            recentTurnMessages("""{"recentTurns":[{"role":"alien","text":"x"}]}""").isEmpty(),
        )
    }

    @Test
    fun `deepseek thinking tier is explicit when enabled`() {
        val body = buildDeepSeekBody("deepseek-v4-pro", "free-answer", "{}", DeepSeekThinking.Low)
        val parsed = Json.parseToJsonElement(body).jsonObject

        assertEquals("enabled", parsed["thinking"]!!.jsonObject["type"]!!.jsonPrimitive.content)
        assertEquals("low", parsed["reasoning_effort"]!!.jsonPrimitive.content)
    }

    @Test
    fun `deepseek is first in the chain when its key exists`() {
        val chain = buildChain(
            openRouterKey = "or-key",
            openRouterModels = listOf("openrouter/free"),
            goUrl = DEFAULT_GO_URL,
            goKey = "go-key",
            goModels = listOf("glm-5.3-flash"),
            deepSeekKey = "ds-key",
            deepSeekModels = listOf("deepseek-flash"),
        )

        assertEquals(listOf("deepseek", "go", "openrouter"), chain.map { it.label })
        assertEquals(UpstreamProvider.DEEPSEEK, chain.first().provider)
        assertEquals(DEFAULT_DEEPSEEK_URL, chain.first().url)
    }

    @Test
    fun `open coaching can promote model and thinking without code changes`() {
        val policy = DeepSeekPolicy(
            routineModel = "deepseek-flash",
            openModel = "deepseek-v4-pro",
            routineThinking = DeepSeekThinking.Disabled,
            openThinking = DeepSeekThinking.Low,
        )
        val open = """{"intent":"ASK_COACHING"}"""
        val routine = """{"intent":"ASK_WEEK"}"""

        assertEquals(
            listOf("deepseek-v4-pro", "deepseek-flash"),
            policy.modelsFor("free-answer", open, listOf("deepseek-flash")),
        )
        assertEquals(DeepSeekThinking.Low, policy.thinkingFor("free-answer", open, "deepseek-v4-pro"))
        assertEquals(
            DeepSeekThinking.Disabled,
            policy.thinkingFor("free-answer", open, "deepseek-flash"),
        )
        assertEquals(
            listOf("deepseek-flash"),
            policy.modelsFor("free-answer", routine, listOf("deepseek-flash")),
        )
        assertEquals(
            DeepSeekThinking.Disabled,
            policy.thinkingFor("free-answer", routine, "deepseek-flash"),
        )
    }

    @Test
    fun `usage is parsed without touching the answer text`() {
        val usage = parseUsage(
            """{"choices":[{"message":{"content":"x"}}],"usage":{"prompt_tokens":1000,""" +
                """"completion_tokens":100,"prompt_cache_hit_tokens":400}}""",
        )

        assertNotNull(usage)
        assertEquals(1000, usage.promptTokens)
        assertEquals(100, usage.completionTokens)
        assertEquals(400, usage.cacheHitTokens)
        assertNull(parseUsage("""{"choices":[]}"""))
        assertTrue(estimateDeepSeekCostUsd("deepseek-flash", usage) > 0.0)
        assertTrue(
            estimateDeepSeekCostUsd("deepseek-v4-pro", usage) >
                estimateDeepSeekCostUsd("deepseek-flash", usage),
        )
    }

    @Test
    fun `budget tracker resets on a new month and never blocks`() {
        var month = YearMonth.of(2026, 12)
        val tracker = CoachBudgetTracker(1.0) { month }

        tracker.record(0.5)
        tracker.record(0.4)
        assertEquals(0.9, tracker.spentUsd(), 0.0001)

        month = YearMonth.of(2027, 1)
        tracker.record(0.1)
        assertEquals(0.1, tracker.spentUsd(), 0.0001)
    }

    @Test
    fun `deepseek target sends thinking disabled and reports usage`() = runBlocking {
        val captured = AtomicReference<String>()
        val usage = AtomicReference<ModelUsage>()
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/") { exchange ->
            captured.set(exchange.requestBody.readBytes().decodeToString())
            val response =
                """{"choices":[{"message":{"content":"{\"title\":\"T\",\"body\":\"B\",\"bullets\":[]}"}}],""" +
                    """"usage":{"prompt_tokens":100,"completion_tokens":20,"prompt_cache_hit_tokens":50}}"""
            val bytes = response.toByteArray()
            exchange.responseHeaders.add("Content-Type", "application/json")
            exchange.sendResponseHeaders(200, bytes.size.toLong())
            exchange.responseBody.use { it.write(bytes) }
        }
        server.start()
        try {
            val client = HttpClient(CIO) { install(HttpTimeout) }
            val target = UpstreamTarget(
                label = "deepseek",
                url = "http://127.0.0.1:${server.address.port}/",
                key = "key",
                models = listOf("deepseek-flash"),
                provider = UpstreamProvider.DEEPSEEK,
            )

            val result = tryModels(
                client = client,
                chain = listOf(target),
                kind = "explain",
                payload = "{}",
                attemptCapMs = 5_000,
                totalBudgetMs = 10_000,
                deepSeekPolicy = DeepSeekPolicy(routineModel = "deepseek-flash"),
                onUsage = { _, value -> usage.set(value) },
            )

            assertNotNull(result)
            assertEquals(200, result.second.value)
            val body = Json.parseToJsonElement(captured.get()).jsonObject
            assertEquals("deepseek-flash", body["model"]!!.jsonPrimitive.content)
            assertEquals("disabled", body["thinking"]!!.jsonObject["type"]!!.jsonPrimitive.content)
            assertEquals(100, usage.get().promptTokens)
            assertEquals(20, usage.get().completionTokens)
            client.close()
        } finally {
            server.stop(0)
        }
    }
}
