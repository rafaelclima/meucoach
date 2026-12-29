package com.meucoach.core.coach.contract

import org.assertj.core.api.Assertions.assertThat
import org.json.JSONObject
import org.junit.Test
import java.security.MessageDigest

class CoachLivreContractTest {
    @Test
    fun `livre version is independent from the legacy version`() {
        assertThat(CoachLivrePrompts.VERSION).isEqualTo(1)
        assertThat(CoachSystemPrompts.VERSION).isEqualTo(4)
    }

    /**
     * The livre fingerprint covers the local and cloud prompts, the 15 tool
     * specs, the local planner schema and the cloud JSON Schema. Changing a
     * word without bumping the matching version fails here — the
     * conscious-update reminder, same rule as the legacy hash.
     */
    @Test
    fun `livre contract fingerprint is stable`() {
        assertThat(fingerprint()).isEqualTo(EXPECTED_FINGERPRINT)
    }

    @Test
    fun `speaker prompt has no fixed name and no json answer`() {
        val withoutName = CoachLivrePrompts.speakerSystem(null)
        assertThat(withoutName).doesNotContain("Rafael", "[", "]", "\"title\"")
        val blankName = CoachLivrePrompts.speakerSystem("   ")
        assertThat(blankName).doesNotContain("[", "]")
        assertThat(blankName).isEqualTo(withoutName)
        val otherUser = CoachLivrePrompts.speakerSystem("Marina")
        assertThat(otherUser).contains("Coach do atleta Marina")
        assertThat(otherUser).doesNotContain("Rafael")
    }

    @Test
    fun `speaker prompt carries the layered grounding and safety limits`() {
        val prompt = CoachLivrePrompts.speakerSystem(null)
        assertThat(prompt).contains(
            "número pessoal só pode vir",
            "nunca zero",
            "motor determinístico",
            "ruleId",
            "sem diagnóstico",
            "Sem prescrição personalizada",
            "procurar avaliação profissional",
            "IA local",
            "min:seg/km",
            "sono, check-in, carga",
            "horas e minutos",
        )
    }

    @Test
    fun `planner prompt asks plain json calls only`() {
        val prompt = CoachLivrePrompts.PLANNER_SYSTEM
        assertThat(prompt).contains("{\"calls\":[]}", "yyyy-MM-dd", "segunda-feira")
        assertThat(prompt).doesNotContain("Rafael")
    }

    @Test
    fun `fifteen read-only tools with gateway field names`() {
        assertThat(CoachLivreTools.ALL.map { it.name }).containsExactly(
            "get_profile",
            "search_activities",
            "get_activity",
            "get_activity_series",
            "get_health",
            "get_training_state",
            "get_plan",
            "get_training_history",
            "get_races",
            "get_progress",
            "get_weather",
            "get_chat_history",
            "get_knowledge",
            "get_app_state",
            "calculate",
        )
        assertThat(CoachLivreTools.byName("get_chat_history")?.parameters)
            .containsExactly("from", "to", "searchText", "limit", "cursor")
        assertThat(CoachLivreTools.byName("calculate")?.parameters)
            .containsExactly("kind", "paceSecPerKm", "distanceM", "timeSec")
        assertThat(CoachLivreTools.byName("get_plan")?.required).containsExactly("weekStart")
        assertThat(CoachLivreTools.byName("get_health")?.description)
            .contains("check-in", "mais recentes primeiro")
        assertThat(CoachLivreTools.byName("delete_data")).isNull()
    }

    @Test
    fun `get_activity description names workoutGrade as deterministic adherence stars`() {
        val description = CoachLivreTools.byName("get_activity")?.description
        assertThat(description).contains(
            "workoutGrade",
            "nota de aderência ao plano do dia",
            "1–5 estrelas",
            "calculada pelo motor determinístico",
            "não é desempenho nem satisfação do usuário",
            "stars nulo = sem nota (motivo em notGradedReason)",
        )
        // The same description feeds the local planner schema and the cloud
        // function-calling schema, so both surfaces name the field.
        assertThat(CoachLivreTools.plannerSchemaJson()).contains("workoutGrade")
        assertThat(CoachLivreTools.cloudToolsJson()).contains("workoutGrade")
    }

    @Test
    fun `planner schema is valid json with every tool and field`() {
        val schema = JSONObject(CoachLivreTools.plannerSchemaJson())
        // Regression (on-device LLGuidance failure): the item's `required`
        // must sit beside `properties`, never inside it — inside, it parses
        // as a property whose value is an array, and the native constrained
        // decoder rejects the schema ("must be an object or boolean").
        val items = schema.getJSONObject("properties")
            .getJSONObject("calls").getJSONObject("items")
        assertThat(items.getJSONArray("required").toList())
            .containsExactly("tool", "arguments")
        assertThat(items.getJSONObject("properties").keys().asSequence().toList())
            .containsExactlyInAnyOrder("tool", "arguments")
        assertThat(schema.getJSONArray("required").toList()).containsExactly("calls")
        val toolEnum = items
            .getJSONObject("properties").getJSONObject("tool")
            .getJSONArray("enum")
        assertThat(toolEnum.toList()).containsExactlyElementsOf(CoachLivreTools.ALL.map { it.name })
        val arguments = schema.getJSONObject("properties")
            .getJSONObject("calls").getJSONObject("items")
            .getJSONObject("properties").getJSONObject("arguments")
            .getJSONObject("properties")
        CoachLivreTools.ALL.forEach { tool ->
            val entry = arguments.getJSONObject(tool.name)
            assertThat(entry.getString("description")).isEqualTo(tool.description)
            val properties = entry.getJSONObject("parameters").getJSONObject("properties")
            assertThat(properties.keys().asSequence().toList())
                .containsExactlyInAnyOrderElementsOf(tool.parameters)
            // Bounded numeric parameters are typed in the grammar itself, so
            // constrained decoding cannot emit a value the validator would
            // discard whole (on-device: limit outside 1..20).
            if ("limit" in tool.parameters) {
                val limit = properties.getJSONObject("limit")
                assertThat(limit.getInt("minimum")).isEqualTo(1)
                assertThat(limit.getInt("maximum")).isEqualTo(20)
            }
            if ("weeks" in tool.parameters) {
                val weeks = properties.getJSONObject("weeks")
                assertThat(weeks.getInt("minimum")).isEqualTo(1)
                assertThat(weeks.getInt("maximum")).isEqualTo(20)
            }
            // Enum parameters carry their valid values in the grammar itself,
            // so constrained decoding cannot emit a value the validator
            // would discard whole (on-device: sport/modality/kind invalid).
            val enumParams = mapOf(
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
            enumParams.forEach { (parameter, values) ->
                if (parameter in tool.parameters) {
                    assertThat(properties.getJSONObject(parameter).getJSONArray("enum").toList())
                        .containsExactlyElementsOf(values)
                }
            }
        }
    }

    private fun fingerprint(): String {
        val material = buildString {
            appendLine("livreVersion=${CoachLivrePrompts.VERSION}")
            appendLine("planner=${CoachLivrePrompts.PLANNER_SYSTEM}")
            appendLine("speakerNoName=${CoachLivrePrompts.speakerSystem(null)}")
            appendLine("cloudVersion=${CoachLivrePrompts.CLOUD_VERSION}")
            appendLine("cloudSystem=${CoachLivrePrompts.CLOUD_SYSTEM}")
            CoachLivreTools.ALL.forEach { tool ->
                appendLine(
                    "tool=${tool.name}|${tool.description}|${tool.parameters.joinToString(",")}" +
                        "|${tool.required.joinToString(",")}",
                )
            }
            appendLine("plannerSchema=${CoachLivreTools.plannerSchemaJson()}")
            appendLine("cloudTools=${CoachLivreTools.cloudToolsJson()}")
        }
        return MessageDigest.getInstance("SHA-256")
            .digest(material.toByteArray(Charsets.UTF_8))
            .joinToString("") { byte -> "%02x".format(byte) }
    }

    private companion object {
        const val EXPECTED_FINGERPRINT = "956cfce9778bcd156e4c2e363ec30a54124d922386235e5c0bc651b86df96abd"
    }
}
