package com.meucoach.app.ui.today

import org.assertj.core.api.Assertions.assertThat
import org.junit.Test

/**
 * UX-HOJE-11: o preview do resumo nunca corta no meio de palavra; quando passa do
 * orçamento, trunca em fim de frase e, sem frase completa, em fronteira de palavra.
 */
class PlanRationaleTruncateTest {

    @Test
    fun `short rationale returns in full`() {
        val text = "Semana leve."
        assertThat(truncatePlanRationalePreview(text)).isEqualTo(text)
    }

    @Test
    fun `text within budget returns in full`() {
        val text = "Sem progressão até existir histórico de conclusão."
        assertThat(truncatePlanRationalePreview(text, maxLength = 120)).isEqualTo(text)
    }

    @Test
    fun `long rationale truncates at sentence end`() {
        val text = "Semana com 3 dias e 114 min no total. Sem treino forte: prontidão não está " +
            "alta. Sem progressão até existir histórico de conclusão."
        val preview = truncatePlanRationalePreview(text, maxLength = 120)
        assertThat(preview).isNotEqualTo(text)
        assertThat(text.startsWith(preview)).isTrue()
        assertThat(preview.last()).isIn('.', '!', '?')
        // Termina em frase completa: o próximo caractere do original é espaço.
        assertThat(text[preview.length]).isEqualTo(' ')
    }

    @Test
    fun `prefers the last sentence within budget over the first`() {
        val text = "Semana com 3 dias e 114 min no total. Sem treino forte: prontidão não está alta."
        val preview = truncatePlanRationalePreview(text, maxLength = 120)
        // As duas frases cabem no orçamento: nada a truncar.
        assertThat(preview).isEqualTo(text)
    }

    @Test
    fun `tiny first sentence does not produce a tiny preview`() {
        val text = "Oi. " + "Volume consistente ao longo da semana com base aeróbica e " +
            "progressão leve controlada para o próximo ciclo de treinos fáceis."
        val preview = truncatePlanRationalePreview(text, maxLength = 120)
        assertThat(preview.length).isGreaterThan(60)
        assertThat(text.startsWith(preview)).isTrue()
        // Fronteira de palavra: o corte cai em espaço ou fim de frase.
        val next = text.getOrNull(preview.length)
        assertThat(next == null || next == ' ' || next == '.' || next == '!' || next == '?').isTrue()
    }

    @Test
    fun `without sentence end truncates at word boundary`() {
        val text = "Semana com progressão leve de volume aeróbico consistente sem nenhum " +
            "treino forte programado para estes próximos dias de base geral"
        val preview = truncatePlanRationalePreview(text, maxLength = 80)
        assertThat(preview).isNotEqualTo(text)
        assertThat(text.startsWith(preview)).isTrue()
        assertThat(text[preview.length]).isEqualTo(' ')
        assertThat(preview.last().isLetterOrDigit()).isTrue()
    }

    @Test
    fun `never cuts in the middle of a word`() {
        val cases = listOf(
            "Semana com 3 treinos e progressão leve de volume. A sessão longa consolida a base " +
                "aeróbica da semana anterior. Sem treino forte até a prontidão voltar a subir.",
            "Base aeróbica em ritmo fácil com volume semanal subindo 6 por cento sem treino " +
                "forte planejado para os próximos dias do ciclo atual",
            "Longão de domingo com ritmo confortável! Recuperação na segunda. Fácil no meio " +
                "da semana para fechar o volume total planejado?",
        )
        for (text in cases) {
            val preview = truncatePlanRationalePreview(text, maxLength = 120)
            if (preview == text) continue
            assertThat(text.startsWith(preview))
                .`as`("preview <%s> deve ser prefixo de <%s>", preview, text)
                .isTrue()
            val next = text[preview.length]
            assertThat(next == ' ' || next == '.' || next == '!' || next == '?' || next == '…')
                .`as`("corte no meio de palavra em <%s> (próximo=%s)", preview, next)
                .isTrue()
        }
    }

    @Test
    fun `trims surrounding whitespace`() {
        assertThat(truncatePlanRationalePreview("  Semana leve.  ")).isEqualTo("Semana leve.")
    }
}
