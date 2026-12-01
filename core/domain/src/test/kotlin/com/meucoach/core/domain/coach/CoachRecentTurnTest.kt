package com.meucoach.core.domain.coach

import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.Test
import java.time.Instant

class CoachRecentTurnTest {
    private val now = Instant.parse("2026-12-01T12:00:00Z")

    @Test
    fun `fromTurn mapeia YOU e ANSWER e ignora o resto`() {
        val you = ChatTurn.You("you-1", "por que hoje é fácil?", now)
        val answer = ChatTurn.Coach(
            id = "message-1",
            title = "Fácil",
            body = "Porque o sono foi curto.",
            bullets = emptyList(),
            createdAt = now,
            origin = ChatTurn.Origin.ANSWER,
        )
        val explain = ChatTurn.Coach(
            id = "message-2",
            title = "Foco",
            body = "Semana base.",
            bullets = emptyList(),
            createdAt = now,
            origin = ChatTurn.Origin.EXPLAIN,
        )

        assertThat(CoachRecentTurn.fromTurn(you)?.speaker)
            .isEqualTo(CoachRecentTurn.Speaker.YOU)
        assertThat(CoachRecentTurn.fromTurn(you)?.text).isEqualTo("por que hoje é fácil?")
        assertThat(CoachRecentTurn.fromTurn(answer)?.speaker)
            .isEqualTo(CoachRecentTurn.Speaker.COACH)
        assertThat(CoachRecentTurn.fromTurn(explain)).isNull()
    }

    @Test
    fun `prompt rejeita mais de 4 recentTurns`() {
        val turns = (1..5).map { CoachRecentTurn(CoachRecentTurn.Speaker.YOU, "pergunta $it") }

        assertThatThrownBy {
            CoachFreeAnswerPrompt(
                inputsHash = "hash",
                intent = FreeInputIntent.ASK_COACHING,
                allowedMinutes = emptySet(),
                allowedPercents = emptySet(),
                allowedDistancesKm = emptySet(),
                question = "e amanhã?",
                engineContext = "dossiê",
                recentTurns = turns,
            )
        }.isInstanceOf(IllegalArgumentException::class.java)
    }

    @Test
    fun `prompt aceita ate 4 recentTurns sanitizados`() {
        val turns = (1..4).map { CoachRecentTurn(CoachRecentTurn.Speaker.YOU, "pergunta $it") }
        val prompt = CoachFreeAnswerPrompt(
            inputsHash = "hash",
            intent = FreeInputIntent.ASK_COACHING,
            allowedMinutes = emptySet(),
            allowedPercents = emptySet(),
            allowedDistancesKm = emptySet(),
            question = "e amanhã?",
            engineContext = "dossiê",
            recentTurns = turns,
        )

        assertThat(prompt.recentTurns).hasSize(4)
    }
}
