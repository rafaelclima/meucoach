package com.meucoach.core.coach.contract

import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatIllegalArgumentException
import org.json.JSONObject
import org.junit.Test
import java.security.MessageDigest

class CoachContractTest {
    @Test
    fun `version is stable`() {
        assertThat(CoachSystemPrompts.VERSION).isEqualTo(4)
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
        listOf(CoachSystemPrompts.EXPLAIN, CoachSystemPrompts.REVIEW, CoachSystemPrompts.FREE_ANSWER)
            .forEach { prompt ->
                assertThat(prompt).contains("2 ou 3 mensagens", "160", "uma ideia por mensagem")
                assertThat(prompt).contains("pergunta ou ação")
            }
    }

    @Test
    fun `start appendix overrides long run and quality framing`() {
        assertThat(CoachSystemPrompts.explain(false)).isEqualTo(CoachSystemPrompts.EXPLAIN)
        assertThat(CoachSystemPrompts.explain(true))
            .contains(CoachSystemPrompts.EXPLAIN, CoachSystemPrompts.START_TO_RUN_APPENDIX)
        assertThat(CoachSystemPrompts.review(true))
            .contains("Começo", "Não diga longão nem qualidade", "25 min")
        assertThat(CoachSystemPrompts.freeAnswer(true)).contains("caminhada-corrida")
        assertThat(CoachSystemPrompts.runAnalysis(true)).contains("pace ou FC")
        assertThat(CoachSystemPrompts.applyWorkout(true)).contains("pace ou FC")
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

    @Test
    fun `local analysis schema is flat and carries the turn fact enum`() {
        val schema = JSONObject(
            CoachResponseSchemas.localAnalysis(
                CoachAnalysisMode.ANALYSIS,
                listOf("pack-a", "pack-b"),
            ),
        )
        val properties = schema.getJSONObject("properties")
        val required = schema.getJSONArray("required").toList()

        assertThat(properties.has("sections")).isFalse()
        assertThat(properties.has("factsUsed")).isFalse()
        assertThat(required).containsExactly(
            "factUsed",
            "title",
            "body",
            "oQueFoiBem",
            "oQueObservar",
            "comoAplicar",
            "suggestedAction",
        )
        assertThat(properties.getJSONObject("factUsed").getJSONArray("enum").toList())
            .containsExactly("pack-a", "pack-b")
        assertThat(properties.getJSONObject("suggestedAction").getJSONArray("enum").toList())
            .containsExactly("NONE", "ADJUST_WEEK")
    }

    @Test
    fun `local apply schema uses the apply headings`() {
        val schema = JSONObject(
            CoachResponseSchemas.localAnalysis(CoachAnalysisMode.APPLY, listOf("prescription:1")),
        )
        val required = schema.getJSONArray("required").toList()

        assertThat(required).containsExactly(
            "factUsed",
            "title",
            "body",
            "comoExecutar",
            "oQueObservar",
            "seApertar",
            "suggestedAction",
        )
        assertThat(CoachResponseSchemas.localAnalysisFields(CoachAnalysisMode.APPLY).map { it.heading })
            .containsExactly("Como executar", "O que observar", "Se apertar")
    }

    @Test
    fun `local format names every field and forbids the canonical sections key`() {
        listOf(CoachAnalysisMode.ANALYSIS, CoachAnalysisMode.APPLY).forEach { mode ->
            val format = CoachSystemPrompts.localAnalysisFormat(mode)
            CoachResponseSchemas.localAnalysisFields(mode).forEach { field ->
                assertThat(format).contains("\"${field.key}\"", "\"${field.heading}\"")
            }
            assertThat(format).contains(
                "factUsed",
                "Não use a chave sections nem a chave factsUsed",
                "allowedPaces",
                "m:ss",
            )
        }
    }

    @Test
    fun `local analysis schema requires a fact id`() {
        assertThatIllegalArgumentException().isThrownBy {
            CoachResponseSchemas.localAnalysis(CoachAnalysisMode.ANALYSIS, emptyList())
        }
        assertThatIllegalArgumentException().isThrownBy {
            CoachResponseSchemas.localAnalysis(CoachAnalysisMode.ANALYSIS, listOf("  "))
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
                appendLine("localFormatAnalysis=${localAnalysisFormat(CoachAnalysisMode.ANALYSIS)}")
                appendLine("localFormatApply=${localAnalysisFormat(CoachAnalysisMode.APPLY)}")
                appendLine("localRepair=$LOCAL_REPAIR")
            }
            appendLine("chat=${CoachResponseSchemas.chat()}")
            appendLine("reviewSchema=${CoachResponseSchemas.review()}")
            appendLine(
                "analysis=${CoachResponseSchemas.analysis(CoachAnalysisMode.ANALYSIS, listOf("pack-a"))}",
            )
            appendLine("apply=${CoachResponseSchemas.analysis(CoachAnalysisMode.APPLY, listOf("pack-a"))}")
            appendLine(
                "localAnalysis=${CoachResponseSchemas.localAnalysis(CoachAnalysisMode.ANALYSIS, listOf("pack-a"))}",
            )
            appendLine(
                "localApply=${CoachResponseSchemas.localAnalysis(CoachAnalysisMode.APPLY, listOf("pack-a"))}",
            )
        }
        return MessageDigest.getInstance("SHA-256")
            .digest(material.toByteArray(Charsets.UTF_8))
            .joinToString("") { byte -> "%02x".format(byte) }
    }

    private companion object {
        const val EXPECTED_FINGERPRINT =
            "1bdef232bb3b5a4a6bfb786b6f9518ce4addd23df2bcfb31cafaad5c00b9012a"
    }
}
