package com.meucoach.core.domain.prescription

import com.meucoach.core.domain.load.LoadCoverage
import com.meucoach.core.domain.load.LoadSnapshot
import com.meucoach.core.domain.readiness.ReadinessComponent
import com.meucoach.core.domain.readiness.ReadinessResult
import com.meucoach.core.model.AthleteProfile
import com.meucoach.core.model.DataConfidence
import com.meucoach.core.model.Experience
import com.meucoach.core.model.Pace
import com.meucoach.core.model.ReadinessLevel
import com.meucoach.core.model.Sex
import com.meucoach.core.model.WeeklyAvailability
import org.assertj.core.api.Assertions.assertThat
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate

/**
 * ADR 0093/T-44 (`R-SAFE-04`): a self-reported running problem in the last
 * 3 months is day-prescription context/copy only — never a gate, never a
 * numeric change, and absent/false keeps the current prescription identical.
 */
class PreviousRunningProblemTest {
    private val engine = DailyPrescriptionEngine()
    private val monday = LocalDate.of(2026, 12, 14)

    @Test
    fun `reported problem on a planned easy day adds caution copy and cites the rule`() {
        val neutral = engine.prescribe(
            input(planned = planned(WorkoutType.EASY, 45), recentRunningProblem = null),
        )
        val reported = engine.prescribe(
            input(planned = planned(WorkoutType.EASY, 45), recentRunningProblem = true),
        )

        assertThat(reported.rationale).contains(
            "Contexto que você relatou: problema ou lesão de corrida nos últimos 3 meses",
            "cautela hoje, sem aumentar além do prescrito",
            "caminhada de baixo impacto é uma opção",
        )
        assertThat(reported.ruleIds).contains("R-SAFE-04")
        // R-SAFE-04 is summed with, never replaces, the target provenance.
        assertThat(reported.ruleIds).contains("R-PRESC-03")
        assertThat(reported.ruleIds).contains("R-ZONE-01")
        assertThat(reported.evidenceIds).contains("EV-LINDMAN-2025")
        assertThat(reported.evidenceIds).contains("EV-DANIELS-2014")
        // Copy/context only for the numbers; the flag now fingerprints the day.
        assertThat(reported.targets).isEqualTo(neutral.targets)
        assertThat(reported.prescribedType).isEqualTo(neutral.prescribedType)
        assertThat(reported.prescribedDurationMin).isEqualTo(neutral.prescribedDurationMin)
        assertThat(reported.confidence).isEqualTo(neutral.confidence)
        assertThat(reported.inputsHash).isNotEqualTo(neutral.inputsHash)
    }

    @Test
    fun `reported problem sums safe and rpe target provenance on an uncalibrated easy day`() {
        val neutral = engine.prescribe(
            input(planned = planned(WorkoutType.EASY, 45), recentRunningProblem = null, calibrated = false),
        )
        val reported = engine.prescribe(
            input(planned = planned(WorkoutType.EASY, 45), recentRunningProblem = true, calibrated = false),
        )

        assertThat(neutral.ruleIds).contains("R-PRESC-03")
        assertThat(neutral.ruleIds).contains("R-CAL-02")
        assertThat(reported.ruleIds).contains("R-SAFE-04")
        assertThat(reported.ruleIds).contains("R-PRESC-03")
        assertThat(reported.ruleIds).contains("R-CAL-02")
        assertThat(reported.evidenceIds).contains("EV-LINDMAN-2025")
        assertThat(reported.evidenceIds).contains("EV-FRIEL-2018")
        assertThat(reported.inputsHash).isNotEqualTo(neutral.inputsHash)
    }

    @Test
    fun `absent and denied reports keep the current prescription identical`() {
        val absent = engine.prescribe(
            input(planned = planned(WorkoutType.EASY, 45), recentRunningProblem = null),
        )
        val denied = engine.prescribe(
            input(planned = planned(WorkoutType.EASY, 45), recentRunningProblem = false),
        )

        assertThat(denied.rationale).isEqualTo(absent.rationale)
        assertThat(denied.targets).isEqualTo(absent.targets)
        assertThat(denied.inputsHash).isEqualTo(absent.inputsHash)
        assertThat(absent.rationale).doesNotContain("Contexto que você relatou")
        assertThat(absent.ruleIds).doesNotContain("R-SAFE-04")
        assertThat(denied.ruleIds).doesNotContain("R-SAFE-04")
    }

    @Test
    fun `reported problem never blocks a kept quality day and skips the walk mention`() {
        val neutral = engine.prescribe(
            input(planned = plannedQuality(40), recentRunningProblem = null),
        )
        val reported = engine.prescribe(
            input(planned = plannedQuality(40), recentRunningProblem = true),
        )

        assertThat(neutral.prescribedType).isEqualTo(WorkoutType.QUALITY)
        assertThat(reported.prescribedType).isEqualTo(WorkoutType.QUALITY)
        assertThat(reported.adjustment).isEqualTo(neutral.adjustment)
        assertThat(reported.targets).isEqualTo(neutral.targets)
        assertThat(reported.rationale).contains("Contexto que você relatou")
        assertThat(reported.rationale).doesNotContain("caminhada de baixo impacto é uma opção")
        assertThat(reported.ruleIds).contains("R-SAFE-04")
        assertThat(reported.ruleIds).contains("R-PRESC-03")
        assertThat(reported.ruleIds).contains("R-ZONE-01")
    }

    @Test
    fun `reported problem does not change a rest day`() {
        val neutral = engine.prescribe(
            input(planned = planned(WorkoutType.REST, null), recentRunningProblem = null),
        )
        val reported = engine.prescribe(
            input(planned = planned(WorkoutType.REST, null), recentRunningProblem = true),
        )

        assertThat(reported.prescribedType).isEqualTo(WorkoutType.REST)
        assertThat(reported.rationale).doesNotContain("Contexto que você relatou")
        assertThat(reported.ruleIds).doesNotContain("R-SAFE-04")
        assertThat(reported.targets).isEqualTo(neutral.targets)
    }

    private fun input(
        planned: PlannedSession?,
        recentRunningProblem: Boolean?,
        calibrated: Boolean = true,
    ): DailyPrescriptionInput = DailyPrescriptionInput(
        date = monday,
        profile = profile(recentRunningProblem, calibrated),
        readiness = readiness(),
        load = load(),
        plannedSession = planned,
        plannedSessionId = planned?.let { "plan-$monday" },
    )

    private fun planned(type: WorkoutType, durationMin: Int?) = PlannedSession(
        date = monday,
        type = type,
        title = "Rodagem",
        durationMin = durationMin,
        rationale = "Planejado.",
        ruleIds = listOf("R-ZONE-01"),
        evidenceIds = listOf("EV-SEILER-2010"),
    )

    private fun plannedQuality(durationMin: Int) = PlannedSession(
        date = monday,
        type = WorkoutType.QUALITY,
        title = "Ritmo forte",
        durationMin = durationMin,
        rationale = "Qualidade planejada.",
        ruleIds = listOf("R-PER-02", "R-ZONE-01"),
        evidenceIds = listOf("EV-SEILER-2010"),
        qualityKind = QualityKind.INTERVALS,
        planDecision = PlanDecision(PlanDecisionReason.QUALITY_OPPORTUNITY),
    )

    private fun readiness() = ReadinessResult(
        score = 80,
        level = ReadinessLevel.GREEN,
        confidence = DataConfidence.HIGH,
        components = mapOf(ReadinessComponent.SUBJECTIVE to 80),
        missing = emptySet(),
        flags = emptySet(),
    )

    private fun profile(recentRunningProblem: Boolean?, calibrated: Boolean = true) = AthleteProfile(
        id = "athlete-1",
        birthDate = LocalDate.of(1988, 1, 1),
        sex = Sex.MALE,
        restingHeartRate = 58,
        maxHeartRateObserved = 187,
        lactateThresholdHeartRate = if (calibrated) 180 else null,
        thresholdPace = if (calibrated) Pace.fromSecondsPerKm(360) else null,
        experience = Experience.INTERMEDIATE,
        recentRunningProblem = recentRunningProblem,
        timezone = "America/Sao_Paulo",
        weeklyAvailability = WeeklyAvailability(
            mapOf(
                DayOfWeek.MONDAY to 60,
                DayOfWeek.WEDNESDAY to 60,
                DayOfWeek.FRIDAY to 60,
                DayOfWeek.SUNDAY to 90,
            ),
        ),
    )

    private fun load() = LoadSnapshot(
        daily = emptyList(),
        ctlSeries = emptyList(),
        atlSeries = emptyList(),
        ctl = 20.0,
        atl = 21.0,
        tsb = -1.0,
        acuteAverage7d = 21.0,
        chronicAverage28d = 20.0,
        acwr = 1.05,
        monotony = 1.2,
        missingDays = 16,
        coverage = LoadCoverage(
            daysInWindow = 28,
            daysWithLoad = 12,
            daysWithoutActivity = 16,
            daysWithoutData = 0,
            lastActivityAt = null,
            sourceFresh = true,
        ),
        subjectiveDaysInWindow = 0,
        strain = 180.0,
    )
}
