package com.meucoach.core.domain.coach.chat

import com.meucoach.core.coach.contract.CoachLivreCloudToolCall
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Test

class CloudMessagesTest {

    @Test
    fun `encoded messages carry only the exact passback fields`() {
        val rawArgs = """ { "limit" : 2, "q" : "a\"b\\c", "from" : "2026-12-20" } """
        val call = CoachLivreCloudToolCall("call_1", "search_activities", rawArgs)
        val encoded = CloudMessageJson.encode(
            listOf(
                CloudMessage.System("regras"),
                CloudMessage.User("pergunta"),
                CloudMessage.Assistant(content = null, toolCalls = listOf(call)),
                CloudMessage.Tool("call_1", """{"tool":"search_activities","count":1}"""),
                CloudMessage.Assistant(content = "resposta final"),
            ),
        )
        val array = JSONArray(encoded)
        assertThat(array.length()).isEqualTo(5)

        val system = array.getJSONObject(0)
        assertThat(system.keys().asSequence().toList()).containsExactlyInAnyOrder("role", "content")
        assertThat(system.getString("role")).isEqualTo("system")
        assertThat(system.getString("content")).isEqualTo("regras")

        val user = array.getJSONObject(1)
        assertThat(user.keys().asSequence().toList()).containsExactlyInAnyOrder("role", "content")
        assertThat(user.getString("role")).isEqualTo("user")

        val assistantWithTools = array.getJSONObject(2)
        assertThat(assistantWithTools.keys().asSequence().toList())
            .containsExactlyInAnyOrder("role", "content", "tool_calls")
        assertThat(assistantWithTools.getString("role")).isEqualTo("assistant")
        assertThat(assistantWithTools.isNull("content")).isTrue()
        val toolCalls = assistantWithTools.getJSONArray("tool_calls")
        assertThat(toolCalls.length()).isEqualTo(1)
        val toolCall = toolCalls.getJSONObject(0)
        assertThat(toolCall.keys().asSequence().toList()).containsExactlyInAnyOrder("id", "type", "function")
        assertThat(toolCall.getString("id")).isEqualTo("call_1")
        assertThat(toolCall.getString("type")).isEqualTo("function")
        val function = toolCall.getJSONObject("function")
        assertThat(function.keys().asSequence().toList()).containsExactlyInAnyOrder("name", "arguments")
        assertThat(function.getString("name")).isEqualTo("search_activities")
        assertThat(function.getString("arguments")).isEqualTo(rawArgs)

        val tool = array.getJSONObject(3)
        assertThat(tool.keys().asSequence().toList())
            .containsExactlyInAnyOrder("role", "tool_call_id", "content")
        assertThat(tool.getString("role")).isEqualTo("tool")
        assertThat(tool.getString("tool_call_id")).isEqualTo("call_1")
        assertThat(tool.getString("content")).isEqualTo("""{"tool":"search_activities","count":1}""")

        val finalAssistant = array.getJSONObject(4)
        assertThat(finalAssistant.keys().asSequence().toList()).containsExactlyInAnyOrder("role", "content")
        assertThat(finalAssistant.getString("role")).isEqualTo("assistant")
        assertThat(finalAssistant.getString("content")).isEqualTo("resposta final")
    }

    @Test
    fun `empty content and escaping are preserved byte for byte`() {
        val call = CoachLivreCloudToolCall("id", "calculate", """{"kind":"HALF_TIME","timeSec":1800}""")
        val encoded = CloudMessageJson.encode(
            listOf(
                CloudMessage.Assistant(content = "", toolCalls = listOf(call)),
                CloudMessage.User("linha\nquebra\t\\\"fim\u0001"),
            ),
        )
        val array = JSONArray(encoded)
        assertThat(array.getJSONObject(0).getString("content")).isEmpty()
        assertThat(array.getJSONObject(1).getString("content")).isEqualTo("linha\nquebra\t\\\"fim\u0001")
        assertThat(encoded).doesNotContain("\n")
    }

    @Test
    fun `message and tool call invariants reject invalid shapes`() {
        assertThatThrownBy { CloudMessage.System(" ") }.isInstanceOf(IllegalArgumentException::class.java)
        assertThatThrownBy { CloudMessage.User(" ") }.isInstanceOf(IllegalArgumentException::class.java)
        assertThatThrownBy { CloudMessage.Assistant() }.isInstanceOf(IllegalArgumentException::class.java)
        val call = CoachLivreCloudToolCall("id", "get_profile", "{}")
        assertThatThrownBy { CloudMessage.Assistant(toolCalls = listOf(call, call)) }
            .isInstanceOf(IllegalArgumentException::class.java)
        assertThatThrownBy { CloudMessage.Tool(" ", "content") }
            .isInstanceOf(IllegalArgumentException::class.java)
        assertThatThrownBy { CloudMessage.Tool("id", " ") }
            .isInstanceOf(IllegalArgumentException::class.java)
        assertThatThrownBy { CoachLivreCloudToolCall(" ", "get_profile", "{}") }
            .isInstanceOf(IllegalArgumentException::class.java)
        assertThatThrownBy { CoachLivreCloudToolCall("id", " ", "{}") }
            .isInstanceOf(IllegalArgumentException::class.java)
        assertThat(CloudMessage.Assistant(content = "ok").role).isEqualTo("assistant")
        assertThat(CloudMessage.System("ok").role).isEqualTo("system")
        assertThat(CloudMessage.User("ok").role).isEqualTo("user")
        assertThat(CloudMessage.Tool("id", "ok").role).isEqualTo("tool")
    }

    @Test
    fun `passback accepts multiple paired rounds and rejects unpaired messages`() {
        val first = CoachLivreCloudToolCall("c1", "search_activities", "{}")
        val second = CoachLivreCloudToolCall("c2", "get_health", "{}")
        val valid = listOf(
            CloudMessage.System("regras"),
            CloudMessage.User("pergunta"),
            CloudMessage.Assistant(content = "", toolCalls = listOf(first, second)),
            CloudMessage.Tool("c1", "resultado 1"),
            CloudMessage.Tool("c2", "resultado 2"),
            CloudMessage.Assistant(
                content = null,
                toolCalls = listOf(CoachLivreCloudToolCall("c3", "calculate", "{}")),
            ),
            CloudMessage.Tool("c3", "resultado 3"),
            CloudMessage.Assistant(content = "resposta"),
        )
        assertThat(CloudPassback.validate(valid)).isEmpty()

        assertThat(CloudPassback.validate(emptyList())).containsExactly("messages must not be empty")
        assertThat(CloudPassback.validate(listOf(CloudMessage.User("sem sistema"))))
            .contains("first message must be system")
        assertThat(
            CloudPassback.validate(listOf(CloudMessage.System("s"), CloudMessage.Tool("c1", "resultado"))),
        ).contains("tool message without preceding assistant tool call")
        val missingSecond = listOf(
            CloudMessage.System("s"),
            CloudMessage.User("q"),
            CloudMessage.Assistant(toolCalls = listOf(first, second)),
            CloudMessage.Tool("c1", "resultado"),
        )
        assertThat(CloudPassback.validate(missingSecond))
            .containsExactly("missing tool response #2 for assistant tool call")
        val wrongPair = listOf(
            CloudMessage.System("s"),
            CloudMessage.User("q"),
            CloudMessage.Assistant(toolCalls = listOf(first)),
            CloudMessage.Tool("other", "segredo"),
        )
        val wrongErrors = CloudPassback.validate(wrongPair)
        assertThat(wrongErrors).containsExactly("tool response #1 does not match tool call")
        assertThat(wrongErrors.joinToString()).doesNotContain("segredo")
        val extra = listOf(
            CloudMessage.System("s"),
            CloudMessage.User("q"),
            CloudMessage.Assistant(toolCalls = listOf(first)),
            CloudMessage.Tool("c1", "r1"),
            CloudMessage.Tool("c1", "r2"),
        )
        assertThat(CloudPassback.validate(extra)).contains("extra tool response after all tool calls")
        val nextWithoutTool = listOf(
            CloudMessage.System("s"),
            CloudMessage.User("q"),
            CloudMessage.Assistant(toolCalls = listOf(first)),
            CloudMessage.User("outra"),
        )
        assertThat(CloudPassback.validate(nextWithoutTool))
            .contains("missing tool response #1 for assistant tool call")
    }

    @Test
    fun `pairToolResults returns ordered tool messages and rejects mismatched ids`() {
        val assistant = CloudMessage.Assistant(
            toolCalls = listOf(
                CoachLivreCloudToolCall("a", "get_profile", "{}"),
                CoachLivreCloudToolCall("b", "get_health", "{}"),
            ),
        )
        val tools = CloudPassback.pairToolResults(assistant, mapOf("b" to "B", "a" to "A"))
        assertThat(tools).containsExactly(
            CloudMessage.Tool("a", "A"),
            CloudMessage.Tool("b", "B"),
        )
        assertThatThrownBy { CloudPassback.pairToolResults(assistant, mapOf("a" to "A")) }
            .isInstanceOf(IllegalArgumentException::class.java)
        assertThatThrownBy {
            CloudPassback.pairToolResults(assistant, mapOf("a" to "A", "b" to "B", "c" to "C"))
        }.isInstanceOf(IllegalArgumentException::class.java)
        assertThatThrownBy {
            CloudPassback.pairToolResults(CloudMessage.Assistant(content = "x"), emptyMap())
        }.isInstanceOf(IllegalArgumentException::class.java)
    }
}
