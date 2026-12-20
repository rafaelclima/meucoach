package com.meucoach.core.domain.prescription

import com.meucoach.core.model.DailyCheckIn
import org.assertj.core.api.Assertions.assertThat
import org.junit.Test
import java.time.LocalDate

/**
 * R-START-02 (ADR 0091/T-40): the focal-pain signal is orthogonal to the
 * Hooper readiness score. `null` is "not answered", never a good or bad value.
 */
class PainToleranceTest {
    private val date = LocalDate.of(2026, 12, 20)

    @Test
    fun `each trigger in isolation maps to its level`() {
        assertThat(PainToleranceEvaluator.evaluate(painLevel0to10 = 3, gaitAltered = null, painWorseNextDay = null))
            .isEqualTo(PainTolerance.REDUCED)
        assertThat(PainToleranceEvaluator.evaluate(painLevel0to10 = 10, gaitAltered = false, painWorseNextDay = false))
            .isEqualTo(PainTolerance.REDUCED)
        assertThat(PainToleranceEvaluator.evaluate(painLevel0to10 = null, gaitAltered = true, painWorseNextDay = null))
            .isEqualTo(PainTolerance.REST)
        assertThat(PainToleranceEvaluator.evaluate(painLevel0to10 = 1, gaitAltered = null, painWorseNextDay = true))
            .isEqualTo(PainTolerance.REST)
    }

    @Test
    fun `the most restrictive combination wins`() {
        assertThat(PainToleranceEvaluator.evaluate(painLevel0to10 = 8, gaitAltered = true, painWorseNextDay = null))
            .isEqualTo(PainTolerance.REST)
        assertThat(PainToleranceEvaluator.evaluate(painLevel0to10 = 8, gaitAltered = false, painWorseNextDay = true))
            .isEqualTo(PainTolerance.REST)
        assertThat(PainToleranceEvaluator.evaluate(painLevel0to10 = 8, gaitAltered = true, painWorseNextDay = true))
            .isEqualTo(PainTolerance.REST)
    }

    @Test
    fun `unanswered and low values are clear, including legacy check-ins`() {
        assertThat(PainToleranceEvaluator.evaluate(painLevel0to10 = null, gaitAltered = null, painWorseNextDay = null))
            .isEqualTo(PainTolerance.CLEAR)
        assertThat(PainToleranceEvaluator.evaluate(painLevel0to10 = 0, gaitAltered = false, painWorseNextDay = false))
            .isEqualTo(PainTolerance.CLEAR)
        assertThat(PainToleranceEvaluator.evaluate(painLevel0to10 = 2, gaitAltered = false, painWorseNextDay = false))
            .isEqualTo(PainTolerance.CLEAR)
        assertThat(PainToleranceEvaluator.evaluate(checkIn = null)).isEqualTo(PainTolerance.CLEAR)
        // Partial answers never trigger on absence alone.
        assertThat(PainToleranceEvaluator.evaluate(painLevel0to10 = null, gaitAltered = false, painWorseNextDay = null))
            .isEqualTo(PainTolerance.CLEAR)
        assertThat(PainToleranceEvaluator.evaluate(painLevel0to10 = 2, gaitAltered = null, painWorseNextDay = null))
            .isEqualTo(PainTolerance.CLEAR)
    }

    @Test
    fun `soreness five alone stays in the Hooper and does not trigger`() {
        val isolated = DailyCheckIn(
            date = date,
            sleepQuality = 5,
            fatigue = 1,
            soreness = 5,
            stress = 1,
            painLevel0to10 = null,
            gaitAltered = null,
            painWorseNextDay = null,
        )
        assertThat(PainToleranceEvaluator.evaluate(checkIn = isolated)).isEqualTo(PainTolerance.CLEAR)
        assertThat(PainToleranceEvaluator.evaluate(checkIn = isolated.copy(painLevel0to10 = 2)))
            .isEqualTo(PainTolerance.CLEAR)
        // The focal report triggers regardless of the Hooper soreness value.
        assertThat(PainToleranceEvaluator.evaluate(checkIn = isolated.copy(painLevel0to10 = 3)))
            .isEqualTo(PainTolerance.REDUCED)
        assertThat(
            PainToleranceEvaluator.evaluate(
                checkIn = isolated.copy(soreness = 1, painLevel0to10 = 9),
            ),
        ).isEqualTo(PainTolerance.REDUCED)
    }

    @Test
    fun `reasons name the report without any diagnosis`() {
        val reasons = PainToleranceEvaluator.reasons(
            painLevel0to10 = 5,
            gaitAltered = true,
            painWorseNextDay = true,
        )
        assertThat(reasons).containsExactly(
            "dor em um ponto 5/10",
            "passada alterada",
            "a dor piorou no dia seguinte",
        )
        assertThat(reasons.joinToString(" ")).doesNotContainIgnoringCase("lesão")
        assertThat(reasons.joinToString(" ")).doesNotContainIgnoringCase("diagnóstico")
    }

    @Test
    fun `recent window is the seven days up to generation`() {
        val generation = LocalDate.of(2026, 12, 20)
        val triggered = DailyCheckIn(
            date = generation.minusDays(6),
            sleepQuality = 3,
            fatigue = 3,
            soreness = 3,
            stress = 3,
            painLevel0to10 = 4,
        )
        val tooOld = triggered.copy(date = generation.minusDays(7), painLevel0to10 = 9)
        val future = triggered.copy(date = generation.plusDays(1), gaitAltered = true)
        assertThat(PainToleranceEvaluator.recentlyTriggered(listOf(triggered), generation)).isTrue()
        assertThat(PainToleranceEvaluator.recentlyTriggered(listOf(tooOld), generation)).isFalse()
        assertThat(PainToleranceEvaluator.recentlyTriggered(listOf(future), generation)).isFalse()
        assertThat(PainToleranceEvaluator.recentlyTriggered(emptyList(), generation)).isFalse()
    }
}
