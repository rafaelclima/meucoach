package com.meucoach.core.domain.coach

import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.Test

class CoachFactPackTest {
    @Test
    fun `extracts every typed number from the pack text`() {
        val numbers = CoachFactNumbers.fromText(
            "EXECUTADO: 4,8 km · 30 min · pace médio 6:15/km · FC média 152 bpm · " +
                "cadência 172 spm · elevação 42 m · variação +4%",
        )

        assertThat(numbers.minutes).containsExactly(30)
        assertThat(numbers.percents).containsExactly(4)
        assertThat(numbers.distancesKm).containsExactly(4.8)
        assertThat(numbers.paces).containsExactly(375)
        assertThat(numbers.heartRates).containsExactly(152)
        assertThat(numbers.counts).contains(172, 42)
    }

    @Test
    fun `extracts target range as two paces and two heart rates`() {
        val numbers = CoachFactNumbers.fromText(
            "ALVO DE RITMO: 6:20–6:40/km · ALVO DE FC: 140–155 bpm",
        )

        assertThat(numbers.paces).containsExactlyInAnyOrder(380, 400)
        assertThat(numbers.heartRates).containsExactlyInAnyOrder(140, 155)
    }

    @Test
    fun `ignores invalid pace seconds`() {
        val numbers = CoachFactNumbers.fromText("pace 6:75/km")

        assertThat(numbers.paces).isEmpty()
    }

    @Test
    fun `empty text has empty number sets`() {
        val numbers = CoachFactNumbers.fromText("")

        assertThat(numbers.minutes).isEmpty()
        assertThat(numbers.percents).isEmpty()
        assertThat(numbers.distancesKm).isEmpty()
        assertThat(numbers.counts).isEmpty()
        assertThat(numbers.paces).isEmpty()
        assertThat(numbers.heartRates).isEmpty()
    }

    @Test
    fun `pack requires stable identity and readable label`() {
        assertThatThrownBy {
            CoachFactPack(
                id = " ",
                kind = CoachFactKind.ACTIVITY_DETAIL,
                text = "fato",
                numbers = CoachFactNumbers(),
                sensitivity = CoachFactSensitivity.TRAINING,
                sourceLabel = "Corrida",
            )
        }.isInstanceOf(IllegalArgumentException::class.java)

        assertThatThrownBy {
            CoachFactPack(
                id = "activity:2026-12-01:run-1",
                kind = CoachFactKind.ACTIVITY_DETAIL,
                text = " ",
                numbers = CoachFactNumbers(),
                sensitivity = CoachFactSensitivity.TRAINING,
                sourceLabel = "Corrida",
            )
        }.isInstanceOf(IllegalArgumentException::class.java)
    }

    @Test
    fun `fact numbers become the validator allow list`() {
        val allowed = CoachFactNumbers(
            minutes = setOf(30),
            percents = setOf(4),
            distancesKm = setOf(4.8),
            counts = setOf(172),
            paces = setOf(375),
            heartRates = setOf(152),
        ).toAllowList()

        assertThat(allowed.minutes).containsExactly(30)
        assertThat(allowed.paces).containsExactly(375)
        assertThat(allowed.heartRates).containsExactly(152)
    }
}
