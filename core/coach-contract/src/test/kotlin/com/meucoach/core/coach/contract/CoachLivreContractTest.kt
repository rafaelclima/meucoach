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
     * The livre fingerprint covers both prompts and the 15 tool specs.
     * Changing a word without bumping [CoachLivrePrompts.VERSION] fails
     * here — the conscious-update reminder, same rule as the legacy hash.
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
        assertThat(CoachLivreTools.byName("delete_data")).isNull()
    }

    @Test
    fun `planner schema is valid json with every tool and field`() {
        val schema = JSONObject(CoachLivreTools.plannerSchemaJson())
        val toolEnum = schema.getJSONObject("properties")
            .getJSONObject("calls").getJSONObject("items")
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
            assertThat(entry.getJSONObject("parameters").getJSONObject("properties").keys().asSequence().toList())
                .containsExactlyInAnyOrderElementsOf(tool.parameters)
        }
    }

    private fun fingerprint(): String {
        val material = buildString {
            appendLine("livreVersion=${CoachLivrePrompts.VERSION}")
            appendLine("planner=${CoachLivrePrompts.PLANNER_SYSTEM}")
            appendLine("speakerNoName=${CoachLivrePrompts.speakerSystem(null)}")
            CoachLivreTools.ALL.forEach { tool ->
                appendLine(
                    "tool=${tool.name}|${tool.description}|${tool.parameters.joinToString(",")}" +
                        "|${tool.required.joinToString(",")}",
                )
            }
            appendLine("plannerSchema=${CoachLivreTools.plannerSchemaJson()}")
        }
        return MessageDigest.getInstance("SHA-256")
            .digest(material.toByteArray(Charsets.UTF_8))
            .joinToString("") { byte -> "%02x".format(byte) }
    }

    private companion object {
        const val EXPECTED_FINGERPRINT = "5aea7014a385e52694fd56e848aa648c236b4e29eae7a91172c0a761b2e6af33"
    }
}
