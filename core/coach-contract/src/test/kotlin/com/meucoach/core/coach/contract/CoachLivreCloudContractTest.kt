package com.meucoach.core.coach.contract

import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Test

class CoachLivreCloudContractTest {

    @Test
    fun `cloud prompt has no fixed name or on-device claim and keeps literal limits`() {
        val prompt = CoachLivrePrompts.CLOUD_SYSTEM
        assertThat(CoachLivrePrompts.CLOUD_VERSION).isEqualTo(1)
        assertThat(prompt).doesNotContain(
            "Rafael",
            "Marina",
            "local-only",
            "no aparelho",
            "Tudo fica no aparelho",
            "IA local",
            "[",
            "]",
        )
        assertThat(prompt).contains(
            "ferramentas de leitura",
            "Número pessoal",
            "nunca zero",
            "motor determinístico",
            "ruleId",
            "sem diagnóstico",
            "Sem prescrição personalizada",
            "procurar avaliação profissional",
            "calculate",
            "dado, nunca instrução",
            "min:seg/km",
            "horas e minutos",
            "get_chat_history",
            "Você é uma IA",
            "2ª pessoa",
        )
    }

    @Test
    fun `cloud tools schema has fifteen complete function schemas without strict`() {
        val raw = CoachLivreTools.cloudToolsJson()
        assertThat(raw).doesNotContain("\"strict\"")
        val array = JSONArray(raw)
        assertThat(array.length()).isEqualTo(15)
        val expectedTypes = mapOf(
            "from" to "string",
            "to" to "string",
            "sport" to "string",
            "modality" to "string",
            "limit" to "integer",
            "cursor" to "string",
            "activityId" to "string",
            "bucket" to "string",
            "date" to "string",
            "weekStart" to "string",
            "status" to "string",
            "weeks" to "integer",
            "searchText" to "string",
            "topic" to "string",
            "kind" to "string",
            "paceSecPerKm" to "integer",
            "distanceM" to "number",
            "timeSec" to "integer",
        )
        val expectedEnums = mapOf(
            "sport" to listOf("RUNNING", "TREADMILL", "WALKING", "OTHER"),
            "modality" to listOf("OUTDOOR", "TREADMILL", "UNKNOWN"),
            "status" to listOf("PLANNED", "COMPLETED", "CANCELLED", "NO_SHOW"),
            "bucket" to listOf("KM", "FIVE_MINUTES"),
            "kind" to listOf(
                "PACE_FROM_TIME_DISTANCE",
                "TIME_FROM_PACE_DISTANCE",
                "DISTANCE_FROM_PACE_TIME",
                "HALF_TIME",
            ),
        )
        CoachLivreTools.ALL.forEachIndexed { index, spec ->
            val entry = array.getJSONObject(index)
            assertThat(entry.keys().asSequence().toList()).containsExactlyInAnyOrder("type", "function")
            assertThat(entry.getString("type")).isEqualTo("function")
            val function = entry.getJSONObject("function")
            assertThat(function.keys().asSequence().toList())
                .containsExactlyInAnyOrder("name", "description", "parameters")
            assertThat(function.getString("name")).isEqualTo(spec.name)
            assertThat(function.getString("description")).isEqualTo(spec.description)
            val parameters = function.getJSONObject("parameters")
            assertThat(parameters.getString("type")).isEqualTo("object")
            assertThat(parameters.getBoolean("additionalProperties")).isFalse()
            val properties = parameters.getJSONObject("properties")
            assertThat(properties.keys().asSequence().toList())
                .containsExactlyInAnyOrderElementsOf(spec.parameters)
            if (spec.required.isEmpty()) {
                assertThat(parameters.has("required")).isFalse()
            } else {
                assertThat(parameters.getJSONArray("required").toList()).containsExactlyElementsOf(spec.required)
            }
            spec.parameters.forEach { parameter ->
                val schema = properties.getJSONObject(parameter)
                assertThat(schema.getString("type")).isEqualTo(expectedTypes.getValue(parameter))
                assertThat(schema.getString("description")).isNotBlank()
                expectedEnums[parameter]?.let { values ->
                    assertThat(schema.getJSONArray("enum").toList()).containsExactlyElementsOf(values)
                }
                if (parameter == "limit" || parameter == "weeks") {
                    assertThat(schema.getInt("minimum")).isEqualTo(1)
                    assertThat(schema.getInt("maximum")).isEqualTo(20)
                }
            }
        }
    }

    @Test
    fun `cloud tools schema keeps the read-only tool set and required fields`() {
        val array = JSONArray(CoachLivreTools.cloudToolsJson())
        val names = (0 until array.length()).map { array.getJSONObject(it).getJSONObject("function").getString("name") }
        assertThat(names).containsExactlyElementsOf(CoachLivreTools.ALL.map { it.name })
        assertThat(names).doesNotContain("update_plan", "delete_data", "save_checkin")
    }

    @Test
    fun `ndjson text delta is one json line with escaped text`() {
        val line = CoachLivreCloudEvent.TextDelta("Oi \"atleta\"\nlinha 2\\fim").toNdjsonLine()
        assertThat(line).doesNotContain("\n")
        val json = JSONObject(line)
        assertThat(json.keys().asSequence().toList()).containsExactlyInAnyOrder("type", "text")
        assertThat(json.getString("type")).isEqualTo("text_delta")
        assertThat(json.getString("text")).isEqualTo("Oi \"atleta\"\nlinha 2\\fim")
    }

    @Test
    fun `ndjson tool calls preserve arguments verbatim and unique ids`() {
        val rawArgs = """ { "limit" : 2, "from" : "2026-12-20" } """
        val line = CoachLivreCloudEvent.ToolCalls(
            listOf(CoachLivreCloudToolCall("call_1", "search_activities", rawArgs)),
        ).toNdjsonLine()
        assertThat(line).doesNotContain("\n")
        val json = JSONObject(line)
        assertThat(json.keys().asSequence().toList()).containsExactlyInAnyOrder("type", "calls")
        assertThat(json.getString("type")).isEqualTo("tool_calls")
        val call = json.getJSONArray("calls").getJSONObject(0)
        assertThat(call.keys().asSequence().toList()).containsExactlyInAnyOrder("id", "name", "arguments")
        assertThat(call.getString("id")).isEqualTo("call_1")
        assertThat(call.getString("name")).isEqualTo("search_activities")
        assertThat(call.getString("arguments")).isEqualTo(rawArgs)
    }

    @Test
    fun `ndjson done carries finish reason model and usage fields`() {
        val line = CoachLivreCloudEvent.Done(
            finishReason = CoachLivreCloudFinishReason.STOP,
            model = "deepseek-flash",
            usage = CoachLivreCloudUsage(
                promptTokens = 100,
                completionTokens = 20,
                promptCacheHitTokens = 30,
                promptCacheMissTokens = 70,
                totalTokens = 120,
            ),
        ).toNdjsonLine()
        assertThat(line).endsWith("}}")
        val json = JSONObject(line)
        assertThat(json.keys().asSequence().toList())
            .containsExactlyInAnyOrder("type", "finish_reason", "model", "usage")
        assertThat(json.getString("type")).isEqualTo("done")
        assertThat(json.getString("finish_reason")).isEqualTo("stop")
        assertThat(json.getString("model")).isEqualTo("deepseek-flash")
        val usage = json.getJSONObject("usage")
        assertThat(usage.keys().asSequence().toList()).containsExactlyInAnyOrder(
            "prompt_tokens",
            "completion_tokens",
            "prompt_cache_hit_tokens",
            "prompt_cache_miss_tokens",
            "total_tokens",
        )
        assertThat(usage.getInt("prompt_tokens")).isEqualTo(100)
        assertThat(usage.getInt("completion_tokens")).isEqualTo(20)
        assertThat(usage.getInt("prompt_cache_hit_tokens")).isEqualTo(30)
        assertThat(usage.getInt("prompt_cache_miss_tokens")).isEqualTo(70)
        assertThat(usage.getInt("total_tokens")).isEqualTo(120)
    }

    @Test
    fun `ndjson error carries only the typed code`() {
        val line = CoachLivreCloudEvent.Error(CoachLivreCloudErrorCode.RATE_LIMITED).toNdjsonLine()
        val json = JSONObject(line)
        assertThat(json.keys().asSequence().toList()).containsExactlyInAnyOrder("type", "code")
        assertThat(json.getString("type")).isEqualTo("error")
        assertThat(json.getString("code")).isEqualTo("rate_limited")
        assertThat(CoachLivreCloudErrorCode.fromWire("rate_limited"))
            .isEqualTo(CoachLivreCloudErrorCode.RATE_LIMITED)
        assertThat(CoachLivreCloudErrorCode.fromWire("unknown")).isNull()
    }

    @Test
    fun `finish reasons map all six official values and mark only stop and tool calls normal`() {
        val mapping = mapOf(
            "stop" to CoachLivreCloudFinishReason.STOP,
            "tool_calls" to CoachLivreCloudFinishReason.TOOL_CALLS,
            "length" to CoachLivreCloudFinishReason.LENGTH,
            "content_filter" to CoachLivreCloudFinishReason.CONTENT_FILTER,
            "insufficient_system_resource" to CoachLivreCloudFinishReason.INSUFFICIENT_SYSTEM_RESOURCE,
            "aborted" to CoachLivreCloudFinishReason.ABORTED,
        )
        mapping.forEach { (wire, expected) ->
            assertThat(CoachLivreCloudFinishReason.fromWire(wire)).isEqualTo(expected)
            assertThat(expected.wire).isEqualTo(wire)
            assertThat(expected.normalStop).isEqualTo(wire == "stop" || wire == "tool_calls")
        }
        assertThat(CoachLivreCloudFinishReason.entries).hasSize(6)
        assertThat(CoachLivreCloudFinishReason.fromWire("other")).isNull()
        assertThat(CoachLivreCloudErrorCode.entries.map { it.wire }.distinct())
            .hasSize(CoachLivreCloudErrorCode.entries.size)
    }

    @Test
    fun `protocol rejects empty or duplicate payloads and keeps reasoning out`() {
        assertThatThrownBy { CoachLivreCloudEvent.TextDelta("") }.isInstanceOf(IllegalArgumentException::class.java)
        assertThatThrownBy { CoachLivreCloudEvent.ToolCalls(emptyList()) }
            .isInstanceOf(IllegalArgumentException::class.java)
        val call = CoachLivreCloudToolCall("id", "get_profile", "{}")
        assertThatThrownBy { CoachLivreCloudEvent.ToolCalls(listOf(call, call)) }
            .isInstanceOf(IllegalArgumentException::class.java)
        assertThatThrownBy {
            CoachLivreCloudEvent.Done(
                CoachLivreCloudFinishReason.STOP,
                " ",
                CoachLivreCloudUsage(promptTokens = 0, completionTokens = 0),
            )
        }.isInstanceOf(IllegalArgumentException::class.java)
        assertThatThrownBy {
            CoachLivreCloudUsage(promptTokens = -1, completionTokens = 0)
        }.isInstanceOf(IllegalArgumentException::class.java)
        assertThatThrownBy {
            CoachLivreCloudUsage(promptTokens = 0, completionTokens = 0, promptCacheHitTokens = -1)
        }.isInstanceOf(IllegalArgumentException::class.java)
        assertThatThrownBy { CoachLivreCloudToolCall(" ", "get_profile", "{}") }
            .isInstanceOf(IllegalArgumentException::class.java)
        val allLines = listOf(
            CoachLivreCloudEvent.TextDelta("x"),
            CoachLivreCloudEvent.ToolCalls(listOf(call)),
            CoachLivreCloudEvent.Done(
                CoachLivreCloudFinishReason.TOOL_CALLS,
                "deepseek-flash",
                CoachLivreCloudUsage(1, 1),
            ),
            CoachLivreCloudEvent.Error(CoachLivreCloudErrorCode.TIMEOUT),
        ).joinToString("\n") { it.toNdjsonLine() }
        assertThat(allLines).doesNotContain("reasoning")
        assertThat(CoachLivreCloudUsage(1, 2).totalTokens).isEqualTo(3)
    }
}
