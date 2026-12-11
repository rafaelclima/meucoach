package com.meucoach.core.domain.prescription

import com.meucoach.core.domain.calibration.CalibrationCalculator
import com.meucoach.core.model.AthleteProfile
import com.meucoach.core.model.Experience
import com.meucoach.core.model.Pace
import com.meucoach.core.model.RaceDistance
import com.meucoach.core.model.Sex
import com.meucoach.core.model.VdotSource
import com.meucoach.core.model.WeeklyAvailability
import org.assertj.core.api.Assertions.assertThat
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate

/**
 * ADR 0085 §2.4 (R-PLAN-08): one regime per instruction — belt speed at a
 * declared 1% when the block has an objective pace, or RPE 8 with a 5–10%
 * incline, never both. Interval/fartlek/strides also carry the belt-ramp copy.
 */
class TreadmillQualityHintTest {
    private val today = LocalDate.of(2026, 11, 2)

    @Test
    fun `no treadmill access means no hint`() {
        assertThat(hint(QualityKind.CONTINUOUS, treadmillAccess = false)).isNull()
        assertThat(hint(QualityKind.INTERVALS, treadmillAccess = false)).isNull()
    }

    @Test
    fun `continuous uses the T zone belt speed at one percent`() {
        val text = hint(QualityKind.CONTINUOUS)

        assertThat(text).contains("9,7–10,0 km/h com inclinação de 1%")
        assertThat(text).doesNotContain("5% a 10%", "esforço 8 de 10", "Antecipe")
    }

    @Test
    fun `intervals use the I zone belt speed at one percent plus ramp copy`() {
        val text = hint(QualityKind.INTERVALS)

        assertThat(text).contains("10,5–10,9 km/h com inclinação de 1%")
        assertThat(text).contains("Antecipe a troca de velocidade")
        assertThat(text).doesNotContain("5% a 10%", "esforço 8 de 10")
    }

    @Test
    fun `race pace uses the forecast pace belt speed at one percent`() {
        val profile = profile(vdot = CalibrationCalculator.vdot(5_000.0, 1_859))
        val plan = RacePaceResolver.resolve(
            profile,
            RacePlan("race-1", RaceDistance.FIVE_K, today.plusDays(14)),
            goalSec = null,
            today = today,
        )
        val text = TreadmillQualityHint.hint(profile, QualityKind.RACE_PACE, plan)

        assertThat(text).contains("km/h (ritmo da previsão) com inclinação de 1%")
        assertThat(text).doesNotContain("5% a 10%", "esforço 8 de 10", "Antecipe")
    }

    @Test
    fun `race pace without a prediction falls back to the RPE regime`() {
        val text = hint(QualityKind.RACE_PACE, racePacePlan = null)

        assertThat(text).contains("inclinação de 5% a 10% em esforço 8 de 10")
        assertThat(text).doesNotContain("km/h")
    }

    @Test
    fun `without a calibrated threshold pace every kind uses the RPE regime`() {
        QualityKind.entries.forEach { kind ->
            val text = hint(kind, thresholdPace = null)

            assertThat(text).describedAs(kind.toString()).contains("esforço 8 de 10")
            assertThat(text).describedAs(kind.toString()).doesNotContain("km/h")
        }
    }

    @Test
    fun `fartlek stays on RPE with ramp copy even when calibrated`() {
        val text = hint(QualityKind.FARTLEK)

        assertThat(text).contains("inclinação de 5% a 10% em esforço 8 de 10")
        assertThat(text).contains("Antecipe a troca de velocidade")
        assertThat(text).doesNotContain("km/h")
    }

    @Test
    fun `hills names the incline instead of an abstract stimulus`() {
        val text = hint(QualityKind.HILLS)

        assertThat(text).contains("subidas na inclinação de 5% a 10% em esforço 8 de 10")
        assertThat(text).doesNotContain("km/h", "Antecipe")
    }

    @Test
    fun `strides stay on RPE with ramp copy and no belt speed`() {
        val text = hint(QualityKind.STRIDES_ONLY)

        assertThat(text).contains("inclinação de 5% a 10% em esforço 8 de 10")
        assertThat(text).contains("Antecipe a troca de velocidade")
        assertThat(text).doesNotContain("km/h")
    }

    @Test
    fun `no kind ever mixes the speed and incline regimes`() {
        val withPlan = RacePaceResolver.resolve(
            profile(vdot = CalibrationCalculator.vdot(5_000.0, 1_859)),
            RacePlan("race-1", RaceDistance.FIVE_K, today.plusDays(14)),
            goalSec = null,
            today = today,
        )
        QualityKind.entries.forEach { kind ->
            val text = hint(kind, racePacePlan = withPlan)

            val hasSpeed = text?.contains("km/h") == true
            val hasInclineRange = text?.contains("5% a 10%") == true
            assertThat(hasSpeed && hasInclineRange)
                .describedAs("$kind mixes regimes: $text")
                .isFalse()
        }
    }

    private fun hint(
        kind: QualityKind,
        treadmillAccess: Boolean = true,
        thresholdPace: Pace? = Pace.fromSecondsPerKm(360),
        racePacePlan: RacePacePlan? = null,
    ): String? = TreadmillQualityHint.hint(
        profile(treadmillAccess = treadmillAccess, thresholdPace = thresholdPace),
        kind,
        racePacePlan,
    )

    private fun profile(
        treadmillAccess: Boolean = true,
        thresholdPace: Pace? = Pace.fromSecondsPerKm(360),
        vdot: Double? = null,
    ) = AthleteProfile(
        id = "athlete-1",
        birthDate = LocalDate.of(1988, 1, 1),
        sex = Sex.MALE,
        restingHeartRate = 58,
        maxHeartRateObserved = 187,
        lactateThresholdHeartRate = 180,
        thresholdPace = thresholdPace,
        vdot = vdot,
        vdotSource = if (vdot == null) null else VdotSource.TRAINING_ESTIMATE,
        vdotCalibratedAt = if (vdot == null) null else today.minusDays(2),
        experience = Experience.INTERMEDIATE,
        timezone = "America/Sao_Paulo",
        weeklyAvailability = WeeklyAvailability(
            mapOf(
                DayOfWeek.MONDAY to 40,
                DayOfWeek.WEDNESDAY to 40,
                DayOfWeek.SATURDAY to 90,
            ),
        ),
        treadmillAccess = treadmillAccess,
    )
}
