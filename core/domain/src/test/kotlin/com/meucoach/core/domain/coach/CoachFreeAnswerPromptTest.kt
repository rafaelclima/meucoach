package com.meucoach.core.domain.coach

import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.Test

class CoachFreeAnswerPromptTest {
    private fun prompt(mode: CoachAnswerMode = CoachAnswerMode.CHAT, facts: List<CoachFactPack> = emptyList()) =
        CoachFreeAnswerPrompt(
            inputsHash = "hash",
            intent = FreeInputIntent.ASK_COACHING,
            allowedMinutes = emptySet(),
            allowedPercents = emptySet(),
            allowedDistancesKm = emptySet(),
            question = "analisa minha última corrida",
            engineContext = "Analise a corrida.",
            mode = mode,
            facts = facts,
        )

    @Test
    fun `chat keeps the legacy contract without facts`() {
        val chat = prompt()

        assertThat(chat.mode).isEqualTo(CoachAnswerMode.CHAT)
        assertThat(chat.facts).isEmpty()
    }

    @Test
    fun `analysis requires at least one fact pack`() {
        assertThatThrownBy { prompt(mode = CoachAnswerMode.ANALYSIS) }
            .isInstanceOf(IllegalArgumentException::class.java)
            .hasMessageContaining("fact pack")
    }

    @Test
    fun `apply requires at least one fact pack`() {
        assertThatThrownBy { prompt(mode = CoachAnswerMode.APPLY) }
            .isInstanceOf(IllegalArgumentException::class.java)
            .hasMessageContaining("fact pack")
    }

    @Test
    fun `apply carries the briefing pack`() {
        val pack = CoachFactPack(
            id = "prescription:2026-12-01:session-briefing-v2",
            kind = CoachFactKind.DAILY_PRESCRIPTION,
            text = "PRESCRIÇÃO: fácil 30 min.",
            numbers = CoachFactNumbers(minutes = setOf(30)),
            sensitivity = CoachFactSensitivity.TRAINING,
            sourceLabel = "Treino de terça",
        )

        val apply = prompt(mode = CoachAnswerMode.APPLY, facts = listOf(pack))

        assertThat(apply.mode).isEqualTo(CoachAnswerMode.APPLY)
        assertThat(apply.facts).containsExactly(pack)
    }

    @Test
    fun `analysis carries the packs that authorize its numbers`() {
        val pack = CoachFactPack(
            id = "activity:2026-12-01:run-1",
            kind = CoachFactKind.ACTIVITY_DETAIL,
            text = "CORRIDA: 5,0 km.",
            numbers = CoachFactNumbers.fromText("5,0 km"),
            sensitivity = CoachFactSensitivity.TRAINING,
            sourceLabel = "Corrida de terça",
        )

        val analysis = prompt(mode = CoachAnswerMode.ANALYSIS, facts = listOf(pack))

        assertThat(analysis.mode).isEqualTo(CoachAnswerMode.ANALYSIS)
        assertThat(analysis.facts).containsExactly(pack)
    }
}
