package com.meucoach.core.domain.coach.chat

import com.meucoach.core.coach.contract.CoachLivreTools
import org.assertj.core.api.Assertions.assertThat
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Test

class CloudContractDomainTest {

    private fun schemaFor(tool: String): JSONObject {
        val array = JSONArray(CoachLivreTools.cloudToolsJson())
        val entry = (0 until array.length())
            .map { array.getJSONObject(it) }
            .single { it.getJSONObject("function").getString("name") == tool }
        return entry.getJSONObject("function").getJSONObject("parameters")
    }

    private fun minimalArgs(tool: String): Map<String, Any?> = when (tool) {
        "get_activity", "get_activity_series" -> mapOf("activityId" to "act-1")
        "get_plan" -> mapOf("weekStart" to "2026-12-21")
        "get_knowledge" -> mapOf("topic" to "vdot")
        "calculate" -> mapOf("kind" to "HALF_TIME", "timeSec" to 1800)
        else -> emptyMap()
    }

    private fun valid(tool: String, args: Map<String, Any?>): CoachToolCall =
        (CoachToolArguments.validate(tool, args) as CoachToolValidation.Valid).call

    private fun invalid(tool: String, args: Map<String, Any?>): List<String> =
        (CoachToolArguments.validate(tool, args) as CoachToolValidation.Invalid).errors

    @Test
    fun `every cloud schema tool validates minimal args and required fields match validator`() {
        CoachLivreTools.ALL.forEach { spec ->
            val parameters = schemaFor(spec.name)
            assertThat(parameters.getBoolean("additionalProperties")).isFalse()
            val required = if (parameters.has("required")) {
                parameters.getJSONArray("required").toList()
            } else {
                emptyList()
            }
            assertThat(required).containsExactlyElementsOf(spec.required)
            valid(spec.name, minimalArgs(spec.name))
            spec.required.forEach { field ->
                val args = minimalArgs(spec.name) - field
                assertThat(invalid(spec.name, args)).contains("missing required field: $field")
            }
            assertThat(invalid(spec.name, minimalArgs(spec.name) + ("extra" to "x")))
                .contains("unknown field: extra")
        }
    }

    @Test
    fun `cloud schema enums and numeric bounds match CoachToolArguments authority`() {
        val enumParams = mapOf(
            "search_activities" to mapOf(
                "sport" to listOf("RUNNING", "TREADMILL", "WALKING", "OTHER"),
                "modality" to listOf("OUTDOOR", "TREADMILL", "UNKNOWN"),
            ),
            "get_races" to mapOf("status" to listOf("PLANNED", "COMPLETED", "CANCELLED", "NO_SHOW")),
            "get_activity_series" to mapOf("bucket" to listOf("KM", "FIVE_MINUTES")),
            "calculate" to mapOf(
                "kind" to listOf(
                    "PACE_FROM_TIME_DISTANCE",
                    "TIME_FROM_PACE_DISTANCE",
                    "DISTANCE_FROM_PACE_TIME",
                    "HALF_TIME",
                ),
            ),
        )
        enumParams.forEach { (tool, params) ->
            val properties = schemaFor(tool).getJSONObject("properties")
            params.forEach { (parameter, values) ->
                assertThat(properties.getJSONObject(parameter).getJSONArray("enum").toList())
                    .containsExactlyElementsOf(values)
                values.forEach { value ->
                    val args = if (tool == "calculate") {
                        when (value) {
                            "PACE_FROM_TIME_DISTANCE" ->
                                mapOf("kind" to value, "timeSec" to 1800, "distanceM" to 5000.0)

                            "TIME_FROM_PACE_DISTANCE" ->
                                mapOf("kind" to value, "paceSecPerKm" to 300, "distanceM" to 5000.0)

                            "DISTANCE_FROM_PACE_TIME" ->
                                mapOf("kind" to value, "paceSecPerKm" to 300, "timeSec" to 1800)

                            else -> mapOf("kind" to value, "timeSec" to 1800)
                        }
                    } else {
                        minimalArgs(tool) + mapOf(parameter to value)
                    }
                    valid(tool, args)
                }
                val invalidArgs = minimalArgs(tool) + when (tool) {
                    "calculate" -> mapOf("kind" to "INVALID", "timeSec" to 1800)
                    else -> mapOf(parameter to "INVALID")
                }
                assertThat(invalid(tool, invalidArgs)).isNotEmpty()
            }
        }
        listOf("limit" to "get_health", "weeks" to "get_progress").forEach { (parameter, tool) ->
            val schema = schemaFor(tool).getJSONObject("properties").getJSONObject(parameter)
            assertThat(schema.getInt("minimum")).isEqualTo(1)
            assertThat(schema.getInt("maximum")).isEqualTo(20)
            valid(tool, mapOf(parameter to 1))
            valid(tool, mapOf(parameter to 20))
            assertThat(invalid(tool, mapOf(parameter to 0))).isNotEmpty()
            assertThat(invalid(tool, mapOf(parameter to 21))).isNotEmpty()
        }
    }

    @Test
    fun `cloud schema types and date formats match CoachToolArguments authority`() {
        val validSamples: Map<String, Pair<String, Any?>> = mapOf(
            "from" to ("get_health" to "2026-12-20"),
            "to" to ("get_health" to "2026-12-23"),
            "date" to ("get_training_state" to "2026-12-23"),
            "weekStart" to ("get_plan" to "2026-12-21"),
            "activityId" to ("get_activity" to "act-1"),
            "cursor" to ("get_health" to "0"),
            "searchText" to ("get_chat_history" to "sono"),
            "topic" to ("get_knowledge" to "vdot"),
            "paceSecPerKm" to ("calculate" to 300),
            "timeSec" to ("calculate" to 1800),
            "distanceM" to ("calculate" to 5000.0),
        )
        validSamples.forEach { (parameter, sample) ->
            val (tool, value) = sample
            val schema = schemaFor(tool).getJSONObject("properties").getJSONObject(parameter)
            assertThat(schema.getString("type")).isIn("string", "integer", "number")
            val base = minimalArgs(tool)
            valid(tool, base + (parameter to value))
            val wrongType: Any = if (schema.getString("type") == "string") 123 else "texto"
            assertThat(invalid(tool, base + (parameter to wrongType))).isNotEmpty()
        }
        listOf("get_health", "get_training_history", "get_weather", "get_chat_history").forEach { tool ->
            assertThat(invalid(tool, mapOf("from" to "23/12/2026"))).isNotEmpty()
            assertThat(invalid(tool, mapOf("from" to "2026-12-23", "to" to "2026-12-01"))).isNotEmpty()
        }
        assertThat(invalid("get_plan", mapOf("weekStart" to "2026-12-23"))).isNotEmpty()
        assertThat(invalid("get_plan", mapOf("weekStart" to "23/12/2026"))).isNotEmpty()
        assertThat(invalid("calculate", mapOf("kind" to "HALF_TIME", "timeSec" to 2.5))).isNotEmpty()
        assertThat(invalid("get_health", mapOf("limit" to 2.5))).isNotEmpty()
        assertThat(invalid("get_health", mapOf("cursor" to "-1"))).isNotEmpty()
    }
}
