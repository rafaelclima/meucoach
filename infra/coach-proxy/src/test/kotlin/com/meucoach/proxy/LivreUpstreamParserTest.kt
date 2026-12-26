package com.meucoach.proxy

import com.meucoach.core.coach.contract.CoachLivreCloudErrorCode
import com.meucoach.core.coach.contract.CoachLivreCloudFinishReason
import com.meucoach.core.coach.contract.CoachLivreTools
import io.ktor.utils.io.ByteReadChannel
import kotlinx.coroutines.runBlocking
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
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class LivreUpstreamParserTest {
    private val config = LivreChatConfig(
        apiKey = "test-key",
        model = "deepseek-v4-pro",
        maxOutputTokens = 900,
        temperature = 0.25,
    )
    private val messages = listOf(
        LivreMessage.System("regras"),
        LivreMessage.User("pergunta"),
        LivreMessage.Assistant(
            content = null,
            toolCalls = listOf(LivreToolCall("call_1", "get_health", "{\"from\":\"2026-12-25\"}")),
        ),
        LivreMessage.Tool("call_1", "sono 7h"),
    )

    private fun usageJson(
        prompt: Int = 100,
        completion: Int = 20,
        hit: Int? = 40,
        miss: Int? = 60,
        total: Int? = 120,
    ): JsonObject = buildJsonObject {
        put("prompt_tokens", prompt)
        put("completion_tokens", completion)
        if (hit != null) put("prompt_cache_hit_tokens", hit)
        if (miss != null) put("prompt_cache_miss_tokens", miss)
        if (total != null) put("total_tokens", total)
    }

    private fun chunkJson(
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
    }.toString()

    private fun toolFragment(
        index: Int,
        id: String? = null,
        name: String? = null,
        arguments: String? = null,
    ): JsonObject = buildJsonObject {
        put("index", index)
        if (id != null) put("id", id)
        putJsonObject("function") {
            if (name != null) put("name", name)
            if (arguments != null) put("arguments", arguments)
        }
    }

    private suspend fun accumulate(
        lines: List<String>,
        defaultModel: String = "deepseek-flash",
    ): Pair<LivreSseAccumulator, List<String>> {
        val accumulator = LivreSseAccumulator(defaultModel)
        val emitted = mutableListOf<String>()
        for (line in lines) {
            accumulator.feedLine(line) { emitted += it }
        }
        return accumulator to emitted
    }

    private fun line(payload: String): String = "data: $payload"

    @Test
    fun `upstream body pins server fields canonical tools and no legacy extensions`() {
        val body = Json.parseToJsonElement(buildLivreUpstreamBody(config, messages)).jsonObject
        val messagesJson = body["messages"]!!.jsonArray

        assertEquals("deepseek-v4-pro", body["model"]!!.jsonPrimitive.content)
        assertEquals(encodeLivreMessages(messages), messagesJson)
        assertEquals(
            Json.parseToJsonElement(CoachLivreTools.cloudToolsJson()).jsonArray,
            body["tools"]!!.jsonArray,
        )
        assertEquals(15, body["tools"]!!.jsonArray.size)
        body["tools"]!!.jsonArray.forEach { tool ->
            val parameters = tool.jsonObject["function"]!!.jsonObject["parameters"]!!.jsonObject
            assertFalse(parameters.containsKey("strict"))
            assertEquals("false", parameters["additionalProperties"].toString())
            assertFalse(tool.jsonObject["function"]!!.jsonObject.containsKey("strict"))
        }
        assertEquals("auto", body["tool_choice"]!!.jsonPrimitive.content)
        assertEquals("disabled", body["thinking"]!!.jsonObject["type"]!!.jsonPrimitive.content)
        assertEquals(900, body["max_tokens"]!!.jsonPrimitive.content.toInt())
        assertEquals(0.25, body["temperature"]!!.jsonPrimitive.content.toDouble())
        assertEquals("true", body["stream"]!!.jsonPrimitive.content)
        assertEquals("true", body["stream_options"]!!.jsonObject["include_usage"]!!.jsonPrimitive.content)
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
            body.keys,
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
            assertFalse(body.containsKey(forbidden), "forbidden upstream field: $forbidden")
        }
        val assistant = messagesJson[2].jsonObject
        assertEquals("null", assistant["content"].toString())
        val call = assistant["tool_calls"]!!.jsonArray.single().jsonObject
        assertEquals("call_1", call["id"]!!.jsonPrimitive.content)
        assertEquals("get_health", call["function"]!!.jsonObject["name"]!!.jsonPrimitive.content)
        assertEquals(
            "{\"from\":\"2026-12-25\"}",
            call["function"]!!.jsonObject["arguments"]!!.jsonPrimitive.content,
        )
        assertTrue(body.toString().contains("sono 7h"))
    }

    @Test
    fun `accumulates fragmented text deltas and discards reasoning content`() = runBlocking {
        val lines = listOf(
            ": keep-alive",
            "event: message",
            line(chunkJson(content = "Olá", reasoning = "SEGREDO_RAZAO")),
            "",
            line(chunkJson(content = " mundo")),
            line(chunkJson(finishReason = "stop", usage = usageJson())),
            line("[DONE]"),
        )
        val (accumulator, emitted) = accumulate(lines)
        val outcome = accumulator.finish()

        assertEquals(listOf("Olá", " mundo"), emitted)
        assertTrue(accumulator.sawDone)
        assertTrue(accumulator.sawReasoning)
        assertIs<LivreStreamOutcome.Done>(outcome)
        assertEquals(CoachLivreCloudFinishReason.STOP, outcome.finishReason)
        assertEquals("deepseek-flash", outcome.model)
        assertEquals(100, outcome.usage.promptTokens)
        assertEquals(20, outcome.usage.completionTokens)
        assertEquals(40, outcome.usage.promptCacheHitTokens)
        assertEquals(60, outcome.usage.promptCacheMissTokens)
        assertEquals(120, outcome.usage.totalTokens)
        assertFalse(outcome.toString().contains("SEGREDO_RAZAO"))
    }

    @Test
    fun `accumulates fragmented parallel tool calls in index order with verbatim arguments`() = runBlocking {
        val firstFragment = buildJsonArray {
            addJsonObject {
                put("index", 1)
                put("id", "call_b")
                putJsonObject("function") {
                    put("name", "get_weath")
                    put("arguments", "{\"from\":\"2026-12-25\",")
                }
            }
            addJsonObject {
                put("index", 0)
                put("id", "call_a")
                putJsonObject("function") {
                    put("name", "get_health")
                    put("arguments", "{\"from\":\"2026-12-25\"}")
                }
            }
        }
        val secondFragment = buildJsonArray {
            addJsonObject {
                put("index", 1)
                putJsonObject("function") {
                    put("name", "er")
                    put("arguments", "\"to\":\"2026-12-25\"}")
                }
            }
            addJsonObject {
                put("index", 0)
                put("id", "call_a")
                putJsonObject("function") {
                    put("name", "get_health")
                }
            }
        }
        val lines = listOf(
            line(chunkJson(toolCalls = firstFragment)),
            line(chunkJson(toolCalls = secondFragment)),
            line(chunkJson(finishReason = "tool_calls", usage = usageJson())),
            line("[DONE]"),
        )
        val (accumulator, emitted) = accumulate(lines)
        val outcome = accumulator.finish()

        assertTrue(emitted.isEmpty())
        assertIs<LivreStreamOutcome.Done>(outcome)
        assertEquals(CoachLivreCloudFinishReason.TOOL_CALLS, outcome.finishReason)
        assertEquals(listOf("call_a", "call_b"), outcome.toolCalls.map { it.id })
        assertEquals(listOf("get_health", "get_weather"), outcome.toolCalls.map { it.name })
        assertEquals(
            listOf(
                "{\"from\":\"2026-12-25\"}",
                "{\"from\":\"2026-12-25\",\"to\":\"2026-12-25\"}",
            ),
            outcome.toolCalls.map { it.argumentsJson },
        )
    }

    @Test
    fun `keeps usage from the last chunk including usage only final chunk`() = runBlocking {
        val firstUsage = usageJson(prompt = 10, completion = 1, hit = 0, miss = 10, total = 11)
        val secondUsage = usageJson(prompt = 50, completion = 5, hit = 5, miss = 45, total = 55)
        val lines = listOf(
            line(chunkJson(content = "a", usage = firstUsage)),
            line(chunkJson(finishReason = "stop", usage = secondUsage)),
            line(chunkJson(model = "deepseek-flash", usage = usageJson(), includeChoices = false)),
            line("[DONE]"),
        )
        val (accumulator, _) = accumulate(lines)
        val outcome = accumulator.finish()

        assertIs<LivreStreamOutcome.Done>(outcome)
        assertEquals(100, outcome.usage.promptTokens)
        assertEquals(20, outcome.usage.completionTokens)
        assertEquals(40, outcome.usage.promptCacheHitTokens)
        assertEquals(60, outcome.usage.promptCacheMissTokens)
        assertEquals(120, outcome.usage.totalTokens)
    }

    @Test
    fun `derives miss and total conservatively when cache fields are absent`() {
        val parsed = parseLivreUsage(
            buildJsonObject {
                put("prompt_tokens", 100)
                put("completion_tokens", 20)
                put("prompt_cache_hit_tokens", 30)
            },
        )
        assertEquals(30, parsed.promptCacheHitTokens)
        assertEquals(70, parsed.promptCacheMissTokens)
        assertEquals(120, parsed.totalTokens)
    }

    @Test
    fun `maps stop and tool calls to done and all error finish reasons to typed errors`() = runBlocking {
        val stopLines = listOf(
            line(chunkJson(content = "ok", finishReason = "stop", usage = usageJson())),
            line("[DONE]"),
        )
        val stop = accumulate(stopLines).first.finish()
        assertIs<LivreStreamOutcome.Done>(stop)
        assertEquals(CoachLivreCloudFinishReason.STOP, stop.finishReason)

        val toolCall = toolFragment(0, id = "call_1", name = "get_profile", arguments = "{}")
        val toolLines = listOf(
            line(chunkJson(toolCalls = buildJsonArray { add(toolCall) })),
            line(chunkJson(finishReason = "tool_calls", usage = usageJson())),
            line("[DONE]"),
        )
        val toolOutcome = accumulate(toolLines).first.finish()
        assertIs<LivreStreamOutcome.Done>(toolOutcome)
        assertEquals(CoachLivreCloudFinishReason.TOOL_CALLS, toolOutcome.finishReason)
        assertEquals("get_profile", toolOutcome.toolCalls.single().name)

        val expected = mapOf(
            "length" to CoachLivreCloudErrorCode.LENGTH,
            "content_filter" to CoachLivreCloudErrorCode.CONTENT_FILTER,
            "insufficient_system_resource" to CoachLivreCloudErrorCode.INSUFFICIENT_SYSTEM_RESOURCE,
            "aborted" to CoachLivreCloudErrorCode.ABORTED,
        )
        for ((wire, code) in expected) {
            val lines = listOf(
                line(chunkJson(finishReason = wire, usage = usageJson())),
                line("[DONE]"),
            )
            val outcome = accumulate(lines).first.finish()
            assertIs<LivreStreamOutcome.Error>(outcome, "finish_reason=$wire")
            assertEquals(code, outcome.code)
            assertEquals(100, outcome.usage?.promptTokens)
        }
    }

    @Test
    fun `malformed streams and missing finish or usage become typed errors`() = runBlocking {
        val noUsage = accumulate(
            listOf(line(chunkJson(finishReason = "stop")), line("[DONE]")),
        ).first.finish()
        assertIs<LivreStreamOutcome.Error>(noUsage)
        assertEquals(CoachLivreCloudErrorCode.INVALID_RESPONSE, noUsage.code)

        val unknownFinish = accumulate(
            listOf(line(chunkJson(finishReason = "future_reason", usage = usageJson())), line("[DONE]")),
        ).first.finish()
        assertIs<LivreStreamOutcome.Error>(unknownFinish)
        assertEquals(CoachLivreCloudErrorCode.INVALID_RESPONSE, unknownFinish.code)

        val noFinish = accumulate(listOf(line(chunkJson(content = "x")), line("[DONE]"))).first.finish()
        assertIs<LivreStreamOutcome.Error>(noFinish)
        assertEquals(CoachLivreCloudErrorCode.INVALID_RESPONSE, noFinish.code)

        val toolCallsWithoutCalls = accumulate(
            listOf(line(chunkJson(finishReason = "tool_calls", usage = usageJson())), line("[DONE]")),
        ).first.finish()
        assertIs<LivreStreamOutcome.Error>(toolCallsWithoutCalls)
        assertEquals(CoachLivreCloudErrorCode.INVALID_RESPONSE, toolCallsWithoutCalls.code)

        val missingId = toolFragment(0, name = "get_profile", arguments = "{}")
        val badTool = accumulate(
            listOf(
                line(chunkJson(toolCalls = buildJsonArray { add(missingId) })),
                line(chunkJson(finishReason = "tool_calls", usage = usageJson())),
                line("[DONE]"),
            ),
        ).first.finish()
        assertIs<LivreStreamOutcome.Error>(badTool)
        assertEquals(CoachLivreCloudErrorCode.INVALID_RESPONSE, badTool.code)

        val badJson = assertFailsWith<LivreStreamException> {
            accumulate(listOf(line("{not json SEGREDO"))).first
        }
        assertEquals(CoachLivreCloudErrorCode.INVALID_RESPONSE, badJson.code)
        assertFalse(badJson.message.orEmpty().contains("SEGREDO"))

        val upstreamError = assertFailsWith<LivreStreamException> {
            accumulate(listOf(line("""{"error":{"message":"SEGREDO"}}"""))).first
        }
        assertEquals(CoachLivreCloudErrorCode.UPSTREAM_ERROR, upstreamError.code)
        assertFalse(upstreamError.message.orEmpty().contains("SEGREDO"))
    }

    @Test
    fun `usage parser rejects malformed or negative values`() {
        for (bad in listOf(
            buildJsonObject { put("completion_tokens", 1) },
            buildJsonObject {
                put("prompt_tokens", -1)
                put("completion_tokens", 1)
            },
            buildJsonObject {
                put("prompt_tokens", "100")
                put("completion_tokens", 1)
            },
            buildJsonObject {
                put("prompt_tokens", 10)
                put("completion_tokens", 1)
                put("prompt_cache_hit_tokens", -3)
            },
        )) {
            val error = assertFailsWith<LivreStreamException> { parseLivreUsage(bad) }
            assertEquals(CoachLivreCloudErrorCode.INVALID_RESPONSE, error.code)
        }
    }

    @Test
    fun `usage only chunk works and done keeps model returned by upstream`() = runBlocking {
        val lines = listOf(
            line(chunkJson(content = "oi", finishReason = "stop", model = "deepseek-flash-1214", usage = usageJson())),
            line("[DONE]"),
        )
        val (accumulator, emitted) = accumulate(lines)
        val outcome = accumulator.finish()
        assertEquals(listOf("oi"), emitted)
        assertIs<LivreStreamOutcome.Done>(outcome)
        assertEquals("deepseek-flash-1214", outcome.model)
        assertEquals(CoachLivreCloudFinishReason.STOP, outcome.finishReason)
    }

    @Test
    fun `read sse lines handles CRLF missing final newline comments and stop signal`() = runBlocking {
        val raw = "data: one\r\n\r\n: comment\ndata: two\ndata: three"
        val lines = mutableListOf<String>()
        readLivreSseLines(
            channel = ByteReadChannel(raw.toByteArray(Charsets.UTF_8)),
            inactivityTimeoutMs = 1_000,
        ) { line ->
            lines += line
            true
        }
        assertEquals(listOf("data: one", "", ": comment", "data: two", "data: three"), lines)

        val stopped = mutableListOf<String>()
        readLivreSseLines(
            channel = ByteReadChannel("data: one\n\ndata: two\n\ndata: three\n".toByteArray()),
            inactivityTimeoutMs = 1_000,
        ) { line ->
            stopped += line
            line != "data: two"
        }
        assertEquals(listOf("data: one", "", "data: two"), stopped)
    }

    @Test
    fun `read sse lines enforces inactivity timeout with typed timeout`() = runBlocking {
        val channel = ByteReadChannel(ByteArray(0))
        val error = assertFailsWith<LivreStreamException> {
            // A closed/empty channel returns EOF, so exercise the deadline branch instead.
            readLivreSseLines(
                channel = channel,
                inactivityTimeoutMs = 100,
                deadlineMs = System.currentTimeMillis() - 1,
            ) { true }
        }
        assertEquals(CoachLivreCloudErrorCode.TIMEOUT, error.code)
    }
}
