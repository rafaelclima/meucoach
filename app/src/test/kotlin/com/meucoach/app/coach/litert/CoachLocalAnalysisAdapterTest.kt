package com.meucoach.app.coach.litert

import com.meucoach.core.coach.contract.CoachAnalysisMode
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.json.JSONObject
import org.junit.Test

class CoachLocalAnalysisAdapterTest {
    @Test
    fun `flat analysis becomes canonical sections with fixed headings`() {
        val canonical = JSONObject(
            CoachLocalAnalysisAdapter.toCanonical(
                """{"factUsed":"pack-1","title":"Análise","body":"Bom treino.",""" +
                    """"oQueFoiBem":"A","oQueObservar":"B","comoAplicar":"C","suggestedAction":"NONE"}""",
                CoachAnalysisMode.ANALYSIS,
            ),
        )
        val sections = canonical.getJSONArray("sections")

        assertThat(sections.length()).isEqualTo(3)
        assertThat(sections.getJSONObject(0).getString("heading")).isEqualTo("O que foi bem")
        assertThat(sections.getJSONObject(1).getString("heading")).isEqualTo("O que observar")
        assertThat(sections.getJSONObject(2).getString("heading")).isEqualTo("Como aplicar")
        assertThat(canonical.getJSONArray("factsUsed").length()).isEqualTo(1)
        assertThat(canonical.getJSONArray("factsUsed").getString(0)).isEqualTo("pack-1")
    }

    @Test
    fun `flat apply becomes canonical sections with apply headings`() {
        val canonical = JSONObject(
            CoachLocalAnalysisAdapter.toCanonical(
                """{"factUsed":"prescription:1","title":"Hoje","body":"Ok.",""" +
                    """"comoExecutar":"A","oQueObservar":"B","seApertar":"C","suggestedAction":"ADJUST_WEEK"}""",
                CoachAnalysisMode.APPLY,
            ),
        )
        val sections = canonical.getJSONArray("sections")

        assertThat(sections.getJSONObject(0).getString("heading")).isEqualTo("Como executar")
        assertThat(sections.getJSONObject(2).getString("heading")).isEqualTo("Se apertar")
        assertThat(canonical.getString("suggestedAction")).isEqualTo("ADJUST_WEEK")
    }

    @Test
    fun `canonical sections are accepted without rewriting`() {
        val raw = """{"title":"Análise","body":"Bom.","sections":[""" +
            """{"heading":"A","text":"1"},{"heading":"B","text":"2"},{"heading":"C","text":"3"}],""" +
            """"factsUsed":["pack-1"],"suggestedAction":"NONE"}"""

        assertThat(CoachLocalAnalysisAdapter.toCanonical(raw, CoachAnalysisMode.ANALYSIS))
            .isEqualTo(raw)
    }

    @Test
    fun `blank flat field asks for repair`() {
        val raw = """{"factUsed":"pack-1","title":"Análise","body":"Bom.",""" +
            """"oQueFoiBem":"A","oQueObservar":"","comoAplicar":"C","suggestedAction":"NONE"}"""

        assertThatThrownBy {
            CoachLocalAnalysisAdapter.toCanonical(raw, CoachAnalysisMode.ANALYSIS)
        }.isInstanceOf(LocalAnalysisShapeException::class.java)
    }

    @Test
    fun `canonical empty section asks for repair`() {
        val raw = """{"title":"Análise","body":"Bom.","sections":[""" +
            """{"heading":"A","text":"1"},{"heading":"","text":""},{"heading":"C","text":"3"}],""" +
            """"factsUsed":["pack-1"],"suggestedAction":"NONE"}"""

        assertThatThrownBy {
            CoachLocalAnalysisAdapter.toCanonical(raw, CoachAnalysisMode.ANALYSIS)
        }.isInstanceOf(LocalAnalysisShapeException::class.java)
    }

    @Test
    fun `pace outside the turn facts asks for repair`() {
        val raw = """{"factUsed":"pack-1","title":"Análise","body":"Ritmo de 6:12/km.",""" +
            """"oQueFoiBem":"A","oQueObservar":"B","comoAplicar":"C","suggestedAction":"NONE"}"""

        assertThatThrownBy {
            CoachLocalAnalysisAdapter.toCanonical(raw, CoachAnalysisMode.ANALYSIS, setOf(373))
        }.isInstanceOf(LocalAnalysisShapeException::class.java)
    }

    @Test
    fun `pace inside the turn facts is accepted`() {
        val raw = """{"factUsed":"pack-1","title":"Análise","body":"Ritmo de 6:13/km.",""" +
            """"oQueFoiBem":"A","oQueObservar":"B","comoAplicar":"C","suggestedAction":"NONE"}"""

        assertThat(CoachLocalAnalysisAdapter.toCanonical(raw, CoachAnalysisMode.ANALYSIS, setOf(373)))
            .contains("6:13/km")
    }

    @Test
    fun `blank title asks for repair`() {
        val raw = """{"factUsed":"pack-1","title":"","body":"Bom.",""" +
            """"oQueFoiBem":"A","oQueObservar":"B","comoAplicar":"C","suggestedAction":"NONE"}"""

        assertThatThrownBy {
            CoachLocalAnalysisAdapter.toCanonical(raw, CoachAnalysisMode.ANALYSIS)
        }.isInstanceOf(LocalAnalysisShapeException::class.java)
    }

    @Test
    fun `missing suggestedAction asks for repair`() {
        val raw = """{"factUsed":"pack-1","title":"Análise","body":"Bom.",""" +
            """"oQueFoiBem":"A","oQueObservar":"B","comoAplicar":"C"}"""

        assertThatThrownBy {
            CoachLocalAnalysisAdapter.toCanonical(raw, CoachAnalysisMode.ANALYSIS)
        }.isInstanceOf(LocalAnalysisShapeException::class.java)
    }

    @Test
    fun `canonical wrong section count asks for repair`() {
        val raw = """{"title":"Análise","body":"Bom.","sections":[""" +
            """{"heading":"A","text":"1"},{"heading":"B","text":"2"}],""" +
            """"factsUsed":["pack-1"],"suggestedAction":"NONE"}"""

        assertThatThrownBy {
            CoachLocalAnalysisAdapter.toCanonical(raw, CoachAnalysisMode.ANALYSIS)
        }.isInstanceOf(LocalAnalysisShapeException::class.java)
    }

    @Test
    fun `flat factsUsed array is accepted for backward compatibility`() {
        val raw = """{"factsUsed":["pack-1"],"title":"Análise","body":"Bom.",""" +
            """"oQueFoiBem":"A","oQueObservar":"B","comoAplicar":"C","suggestedAction":"NONE"}"""
        val canonical = JSONObject(
            CoachLocalAnalysisAdapter.toCanonical(raw, CoachAnalysisMode.ANALYSIS),
        )

        assertThat(canonical.getJSONArray("factsUsed").getString(0)).isEqualTo("pack-1")
    }

    @Test
    fun `missing factUsed asks for repair`() {
        val raw = """{"title":"Análise","body":"Bom.",""" +
            """"oQueFoiBem":"A","oQueObservar":"B","comoAplicar":"C","suggestedAction":"NONE"}"""

        assertThatThrownBy {
            CoachLocalAnalysisAdapter.toCanonical(raw, CoachAnalysisMode.ANALYSIS)
        }.isInstanceOf(LocalAnalysisShapeException::class.java)
    }

    @Test
    fun `malformed json asks for repair`() {
        assertThatThrownBy {
            CoachLocalAnalysisAdapter.toCanonical("""{"factsUsed":["pack-1"],""", CoachAnalysisMode.ANALYSIS)
        }.isInstanceOf(LocalAnalysisShapeException::class.java)
    }

    @Test
    fun `pace comma is normalized only with a pace unit`() {
        assertThat(CoachLocalAnalysisAdapter.normalizePaceCommas("ritmo de 6,15 por quilômetro"))
            .isEqualTo("ritmo de 6:15 por quilômetro")
        assertThat(CoachLocalAnalysisAdapter.normalizePaceCommas("pace 6,15/km"))
            .isEqualTo("pace 6:15/km")
        assertThat(CoachLocalAnalysisAdapter.normalizePaceCommas("6,15 min/km"))
            .isEqualTo("6:15 min/km")
        assertThat(CoachLocalAnalysisAdapter.normalizePaceCommas("distância de 6,15 km"))
            .isEqualTo("distância de 6,15 km")
        assertThat(CoachLocalAnalysisAdapter.normalizePaceCommas("total de 6,15"))
            .isEqualTo("total de 6,15")
    }

    @Test
    fun `spelled pace matching a fact is normalized`() {
        assertThat(
            CoachLocalAnalysisAdapter.normalizeSpelledPaces(
                "pace de 6 minutos por quilômetro",
                setOf(360),
            ),
        ).isEqualTo("pace de 6:00 por quilômetro")
        assertThat(
            CoachLocalAnalysisAdapter.normalizeSpelledPaces(
                "ritmo de 7 minutos e 13 segundos por quilómetro",
                setOf(433),
            ),
        ).isEqualTo("ritmo de 7:13 por quilómetro")
    }

    @Test
    fun `spelled pace outside the facts asks for repair`() {
        val raw = """{"factUsed":"pack-1","title":"Análise","body":"Pace de 6 minutos por quilômetro.",""" +
            """"oQueFoiBem":"A","oQueObservar":"B","comoAplicar":"C","suggestedAction":"NONE"}"""

        assertThatThrownBy {
            CoachLocalAnalysisAdapter.toCanonical(raw, CoachAnalysisMode.ANALYSIS, setOf(373))
        }.isInstanceOf(LocalAnalysisShapeException::class.java)
    }

    @Test
    fun `duration without a pace unit is not touched`() {
        assertThat(
            CoachLocalAnalysisAdapter.normalizeSpelledPaces("30 minutos de corrida", setOf(360)),
        ).isEqualTo("30 minutos de corrida")
    }

    @Test
    fun `candidate extraction tolerates fences and leading prose`() {
        assertThat(CoachLocalAnalysisAdapter.jsonCandidate("```json\n{\"a\":1}\n```"))
            .isEqualTo("{\"a\":1}")
        assertThat(CoachLocalAnalysisAdapter.jsonCandidate("resposta: {\"a\":1}"))
            .isEqualTo("{\"a\":1}")
        assertThat(CoachLocalAnalysisAdapter.jsonCandidate("sem json")).isNull()
    }
}
