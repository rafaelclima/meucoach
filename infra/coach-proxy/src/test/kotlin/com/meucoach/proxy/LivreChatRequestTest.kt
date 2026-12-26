package com.meucoach.proxy

import com.meucoach.core.coach.contract.CoachLivrePrompts
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

class LivreChatRequestTest {
    private val config = LivreChatConfig(apiKey = "test-key")
    private val system = """{"role":"system","content":"regras"}"""
    private val user = """{"role":"user","content":"qual foi minha última corrida?"}"""

    private fun request(vararg messages: String): String = """{"messages":[${messages.joinToString(",")}]}"""

    private fun parse(json: String, cfg: LivreChatConfig = config): LivreRequestParse = parseLivreRequestBody(json, cfg)

    private fun assertInvalid(json: String, cfg: LivreChatConfig = config, tooLarge: Boolean? = null): String {
        val result = parse(json, cfg)
        assertIs<LivreRequestParse.Invalid>(result, "expected invalid request: $json")
        if (tooLarge != null) assertEquals(tooLarge, result.tooLarge)
        assertFalse(result.reason.isBlank())
        return result.reason
    }

    @Test
    fun `accepts valid passback with verbatim assistant tool calls and paired tool result`() {
        val assistant = """{"role":"assistant","content":null,"tool_calls":[""" +
            """{"id":"call_1","type":"function","function":{"name":"get_health",""" +
            """"arguments":"{\"from\":\"2026-12-25\"}"}}]}"""
        val tool = """{"role":"tool","tool_call_id":"call_1","content":"sono 7h"}"""

        val result = parse(request(system, user, assistant, tool, user))
        assertIs<LivreRequestParse.Valid>(result)
        assertEquals(5, result.messages.size)
        val parsedAssistant = result.messages[2] as LivreMessage.Assistant
        assertEquals(null, parsedAssistant.content)
        assertEquals(1, parsedAssistant.toolCalls.size)
        assertEquals("call_1", parsedAssistant.toolCalls.single().id)
        assertEquals("get_health", parsedAssistant.toolCalls.single().name)
        assertEquals("{\"from\":\"2026-12-25\"}", parsedAssistant.toolCalls.single().argumentsJson)
        assertEquals("sono 7h", (result.messages[3] as LivreMessage.Tool).content)
        assertTrue(result.estimatedPromptTokens > result.estimatedMessageTokens)
        assertEquals(config.toolsTokens, result.estimatedPromptTokens - result.estimatedMessageTokens)

        val encoded = encodeLivreMessages(result.messages).jsonArray
        val assistantJson = encoded[2].jsonObject
        assertEquals("null", assistantJson["content"].toString())
        val call = assistantJson["tool_calls"]!!.jsonArray.single().jsonObject
        assertEquals("call_1", call["id"]!!.jsonPrimitive.content)
        assertEquals("function", call["type"]!!.jsonPrimitive.content)
        assertEquals(
            "{\"from\":\"2026-12-25\"}",
            call["function"]!!.jsonObject["arguments"]!!.jsonPrimitive.content,
        )
    }

    @Test
    fun `accepts empty assistant content with tool calls and normal assistant content`() {
        val assistantEmpty = """{"role":"assistant","content":"","tool_calls":[""" +
            """{"id":"call_1","type":"function","function":{"name":"get_profile","arguments":"{}"}}]}"""
        val tool = """{"role":"tool","tool_call_id":"call_1","content":"perfil"}"""
        val assistantText = """{"role":"assistant","content":"resposta"}"""
        val result = parse(request(system, user, assistantEmpty, tool, assistantText))
        assertIs<LivreRequestParse.Valid>(result)
        assertEquals("", (result.messages[2] as LivreMessage.Assistant).content)
        assertEquals("resposta", (result.messages[4] as LivreMessage.Assistant).content)
    }

    @Test
    fun `accepts canonical cloud system prompt and estimates tokens`() {
        val systemJson = """{"role":"system","content":${JsonPrimitive(CoachLivrePrompts.CLOUD_SYSTEM)}}"""
        val result = parse(request(systemJson, user))
        assertIs<LivreRequestParse.Valid>(result)
        assertTrue(result.estimatedMessageTokens > 0)
        assertTrue(result.estimatedPromptTokens > 0)
        assertEquals(config.toolsTokens, result.estimatedPromptTokens - result.estimatedMessageTokens)
    }

    @Test
    fun `rejects every top-level field outside messages including denylist and overrides`() {
        val forbiddenFields = listOf(
            "model",
            "tools",
            "tool_choice",
            "thinking",
            "stream",
            "stream_options",
            "temperature",
            "top_p",
            "max_tokens",
            "response_format",
            "deepseek_web_search",
            "deepseek_read_url",
            "user_id",
            "safety_check",
            "title",
            "requestId",
        )
        for (field in forbiddenFields) {
            val value = if (field == "messages") "[]" else "true"
            val json = """{"messages":[$system,$user],"$field":$value}"""
            val reason = assertInvalid(json)
            assertFalse(reason.contains("true"))
        }
    }

    @Test
    fun `rejects unknown roles and unknown message fields`() {
        assertInvalid("""{"messages":[{"role":"developer","content":"x"}]}""")
        assertInvalid("""{"messages":[{"role":"function","content":"x"}]}""")
        assertInvalid("""{"messages":[{"role":"system","content":"x","user_id":"abc"}]}""")
        assertInvalid("""{"messages":[{"role":"user","content":"x","deepseek_web_search":true}]}""")
        assertInvalid("""{"messages":[{"role":"user","content":"x","title":"t"}]}""")
        assertInvalid("""{"messages":[{"role":"assistant","content":"x","safety_check":true}]}""")
        assertInvalid("""{"messages":[{"role":"tool","tool_call_id":"c","content":"x","extra":1}]}""")
        assertInvalid("""{"messages":[{"role":"user","content":123}]}""")
        assertInvalid("""{"messages":[{"role":"user","content":"   "}]}""")
        assertInvalid("""{"messages":[{"role":"system"}]}""")
    }

    @Test
    fun `rejects unknown tools, malformed tool call fields and duplicate ids`() {
        fun assistantWithToolCall(toolName: String = "get_profile", arguments: String = "\"{}\""): String =
            """{"role":"assistant","content":null,"tool_calls":[{"id":"call_1","type":"function",""" +
                """"function":{"name":"$toolName","arguments":$arguments}}]}"""

        val tool = """{"role":"tool","tool_call_id":"call_1","content":"ok"}"""
        assertInvalid(request(system, user, assistantWithToolCall("update_plan"), tool))
        assertInvalid(request(system, user, assistantWithToolCall("deepseek_web_search"), tool))
        assertInvalid(request(system, user, assistantWithToolCall(arguments = "{}"), tool))
        assertInvalid(
            """{"messages":[$system,{"role":"assistant","content":null,"tool_calls":[]}]}""",
        )
        assertInvalid(
            """{"messages":[$system,{"role":"assistant","content":null,"tool_calls":"oops"}]}""",
        )
        assertInvalid(
            """{"messages":[$system,{"role":"assistant","content":null,"tool_calls":[""" +
                """{"id":"call_1","type":"not_function","function":{"name":"get_profile","arguments":"{}"}}]}]}""",
        )
        assertInvalid(
            """{"messages":[$system,{"role":"assistant","content":null,"tool_calls":[""" +
                """{"id":"call_1","type":"function","function":{"name":"get_profile","arguments":"{}","extra":1}}]}]}""",
        )
        assertInvalid(
            """{"messages":[$system,{"role":"assistant","content":null,"tool_calls":[""" +
                """{"id":"call_1","type":"function","function":{"name":"get_profile","arguments":"{}"},"index":0}]}]}""",
        )
        assertInvalid(
            """{"messages":[$system,{"role":"assistant","content":null,"tool_calls":[""" +
                """{"id":"call_1","type":"function","function":{"name":"get_profile","arguments":"{}"}},""" +
                """{"id":"call_1","type":"function","function":{"name":"get_profile","arguments":"{}"}}]}]}""",
        )
        assertInvalid(
            """{"messages":[$system,{"role":"assistant","content":null,"tool_calls":[""" +
                """{"id":"","type":"function","function":{"name":"get_profile","arguments":"{}"}}]}]}""",
        )
        assertInvalid(
            """{"messages":[$system,{"role":"assistant","content":null,"tool_calls":[""" +
                """{"id":"call_1","type":"function","function":{"name":"get_profile"}}]}]}""",
        )
    }

    @Test
    fun `rejects assistant without content or tool calls and mispaired tool results`() {
        val call = """{"role":"assistant","content":null,"tool_calls":[{"id":"call_1","type":"function",""" +
            """"function":{"name":"get_profile","arguments":"{}"}}]}"""
        val wrongTool = """{"role":"tool","tool_call_id":"call_2","content":"ok"}"""
        val rightTool = """{"role":"tool","tool_call_id":"call_1","content":"ok"}"""
        val extraTool = """{"role":"tool","tool_call_id":"call_1","content":"outro"}"""

        assertInvalid("""{"messages":[$system,{"role":"assistant","content":null}]}""")
        assertInvalid("""{"messages":[$system,{"role":"assistant","content":"  "}]}""")
        assertInvalid(request(system, user, call))
        assertInvalid(request(system, user, call, wrongTool))
        assertInvalid(request(system, user, call, rightTool, extraTool))
        assertInvalid(request(system, user, rightTool))
        assertInvalid(request(user, system))
        assertInvalid("""{"messages":[]}""")
        assertInvalid("""{"messages":[$system,{"role":"tool","tool_call_id":"call_1","content":"ok"}]}""")
    }

    @Test
    fun `enforces message, tool call, field and context limits from the calibrated budget`() {
        val small = LivreChatConfig(
            apiKey = "test-key",
            contextTokens = 5_000,
            maxOutputTokens = 1_200,
            marginTokens = 500,
            maxMessages = 3,
            maxToolCalls = 1,
        )
        assertTrue(small.maxMessageChars > 100)
        val huge = "x".repeat(small.maxMessageChars + 1)
        assertInvalid(
            """{"messages":[$system,{"role":"user","content":"$huge"}]}""",
            cfg = small,
            tooLarge = true,
        )
        assertInvalid(
            request(system, user, user, user),
            cfg = small,
            tooLarge = true,
        )
        val twoCalls = """{"role":"assistant","content":null,"tool_calls":[""" +
            """{"id":"call_1","type":"function","function":{"name":"get_profile","arguments":"{}"}},""" +
            """{"id":"call_2","type":"function","function":{"name":"get_profile","arguments":"{}"}}]}"""
        assertInvalid(
            request(
                system,
                user,
                twoCalls,
                """{"role":"tool","tool_call_id":"call_1","content":"ok"}""",
                """{"role":"tool","tool_call_id":"call_2","content":"ok"}""",
            ),
            cfg = small,
            tooLarge = true,
        )
        val nearHalf = "a".repeat(small.maxMessageChars - 10)
        assertInvalid(
            """{"messages":[$system,{"role":"user","content":"$nearHalf"},{"role":"user","content":"$nearHalf"}]}""",
            cfg = small,
            tooLarge = true,
        )
    }

    @Test
    fun `rejects malformed bodies without echoing content`() {
        val secret = "SEGREDO_NAO_VAZAR"
        val reasons = listOf(
            assertInvalid("not json $secret"),
            assertInvalid("[]"),
            assertInvalid("""{"other":1}"""),
            assertInvalid("""{"messages":{}}"""),
            assertInvalid("""{"messages":["$secret"]}"""),
        )
        for (reason in reasons) {
            assertFalse(reason.contains(secret))
        }
    }
}
