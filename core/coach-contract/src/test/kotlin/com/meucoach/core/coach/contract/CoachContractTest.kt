package com.meucoach.core.coach.contract

import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatIllegalArgumentException
import org.json.JSONObject
import org.junit.Test
import java.security.MessageDigest

class CoachContractTest {
    @Test
    fun `version is stable`() {
        assertThat(CoachSystemPrompts.VERSION).isEqualTo(1)
    }

    /**
     * The fingerprint covers every prompt and every schema shape. Changing a
     * word in a prompt or a cap in a schema without bumping [VERSION] fails
     * here, which is the reminder to invalidate the app cache.
     */
    @Test
    fun `contract fingerprint is stable`() {
        assertThat(fingerprint()).isEqualTo(EXPECTED_FINGERPRINT)
    }

    @Test
    fun `all canonical prompts are present and distinct`() {
        val prompts = with(CoachSystemPrompts) {
            listOf(EXPLAIN, REVIEW, REPLAN, FREE_ANSWER, RUN_ANALYSIS, APPLY_WORKOUT)
        }
        assertThat(prompts).allSatisfy { prompt -> assertThat(prompt).hasSizeGreaterThan(250) }
        assertThat(prompts).doesNotHaveDuplicates()
        assertThat(CoachSystemPrompts.RUN_ANALYSIS).contains("factsUsed", "não prescreva")
        assertThat(CoachSystemPrompts.APPLY_WORKOUT).contains("factsUsed", "ALVO", "EXECUTADO")
        assertThat(CoachSystemPrompts.FREE_ANSWER).contains("nunca invente", "jargão de planilha")
    }

    @Test
    fun `chat schema has title body and bounded bullets`() {
        val schema = JSONObject(CoachResponseSchemas.chat())
        val properties = schema.getJSONObject("properties")

        assertThat(schema.getString("type")).isEqualTo("object")
        assertThat(properties.getJSONObject("bullets").getInt("maxItems")).isEqualTo(3)
        assertThat(schema.getJSONArray("required").toList()).containsExactly("title", "body")
    }

    @Test
    fun `review keeps the chat shape`() {
        assertThat(CoachResponseSchemas.review()).isEqualTo(CoachResponseSchemas.chat())
    }

    @Test
    fun `analysis schema has 3 to 4 sections and the turn fact enum`() {
        val schema = JSONObject(
            CoachResponseSchemas.analysis(
                CoachAnalysisMode.ANALYSIS,
                listOf("pack-a", "pack-b"),
            ),
        )
        val properties = schema.getJSONObject("properties")
        val sections = properties.getJSONObject("sections")

        assertThat(sections.getInt("minItems")).isEqualTo(3)
        assertThat(sections.getInt("maxItems")).isEqualTo(4)
        assertThat(properties.getJSONObject("factsUsed").getInt("minItems")).isEqualTo(1)
        assertThat(properties.getJSONObject("factsUsed").getInt("maxItems")).isEqualTo(6)
        assertThat(
            properties.getJSONObject("factsUsed").getJSONObject("items").getJSONArray("enum").toList(),
        ).containsExactly("pack-a", "pack-b")
        assertThat(schema.getJSONArray("required").toList())
            .containsExactly("factsUsed", "title", "body", "sections", "suggestedAction")
        assertThat(properties.getJSONObject("suggestedAction").getJSONArray("enum").toList())
            .containsExactly("NONE", "ADJUST_WEEK")
    }

    @Test
    fun `analysis and apply cap sections differently`() {
        val analysis = JSONObject(CoachResponseSchemas.analysis(CoachAnalysisMode.ANALYSIS, listOf("p")))
        val apply = JSONObject(CoachResponseSchemas.analysis(CoachAnalysisMode.APPLY, listOf("p")))

        assertThat(analysis.getJSONObject("properties").getJSONObject("sections").getInt("maxItems"))
            .isEqualTo(4)
        assertThat(apply.getJSONObject("properties").getJSONObject("sections").getInt("maxItems"))
            .isEqualTo(3)
    }

    @Test
    fun `analysis schema escapes fact ids`() {
        val id = "pack\"a\\b"
        val schema = JSONObject(CoachResponseSchemas.analysis(CoachAnalysisMode.ANALYSIS, listOf(id)))

        assertThat(
            schema.getJSONObject("properties")
                .getJSONObject("factsUsed")
                .getJSONObject("items")
                .getJSONArray("enum")
                .getString(0),
        ).isEqualTo(id)
    }

    @Test
    fun `analysis schema requires a fact id`() {
        assertThatIllegalArgumentException().isThrownBy {
            CoachResponseSchemas.analysis(CoachAnalysisMode.ANALYSIS, emptyList())
        }
        assertThatIllegalArgumentException().isThrownBy {
            CoachResponseSchemas.analysis(CoachAnalysisMode.ANALYSIS, listOf("  "))
        }
    }

    private fun fingerprint(): String {
        val material = buildString {
            appendLine("version=${CoachSystemPrompts.VERSION}")
            with(CoachSystemPrompts) {
                appendLine("explain=$EXPLAIN")
                appendLine("review=$REVIEW")
                appendLine("replan=$REPLAN")
                appendLine("free=$FREE_ANSWER")
                appendLine("run=$RUN_ANALYSIS")
                appendLine("apply=$APPLY_WORKOUT")
                appendLine("localFormat=$LOCAL_ANALYSIS_FORMAT")
            }
            appendLine("chat=${CoachResponseSchemas.chat()}")
            appendLine("reviewSchema=${CoachResponseSchemas.review()}")
            appendLine(
                "analysis=${CoachResponseSchemas.analysis(CoachAnalysisMode.ANALYSIS, listOf("pack-a"))}",
            )
            appendLine("apply=${CoachResponseSchemas.analysis(CoachAnalysisMode.APPLY, listOf("pack-a"))}")
        }
        return MessageDigest.getInstance("SHA-256")
            .digest(material.toByteArray(Charsets.UTF_8))
            .joinToString("") { byte -> "%02x".format(byte) }
    }

    private companion object {
        const val EXPECTED_FINGERPRINT =
            "93f9de3146f9aebcc2336dfa0cdad9698e1133c1e4f5395ce41851cc7e6728ba"
    }
}
