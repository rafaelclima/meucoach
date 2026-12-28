package com.meucoach.core.domain.coach

import com.meucoach.core.domain.feedback.ComparisonPlan
import com.meucoach.core.domain.feedback.ComparisonVerdict
import com.meucoach.core.domain.feedback.SessionComparisonCalculator
import com.meucoach.core.domain.feedback.SessionComparisonKind
import com.meucoach.core.domain.insights.ActivityInsightRules
import com.meucoach.core.domain.insights.ActivityInsightTone
import com.meucoach.core.domain.prescription.HeartRateTarget
import com.meucoach.core.domain.prescription.PaceTarget
import com.meucoach.core.domain.prescription.PlannedSession
import com.meucoach.core.domain.prescription.PrescriptionTargets
import com.meucoach.core.domain.prescription.TargetKind
import com.meucoach.core.domain.prescription.WorkoutType
import com.meucoach.core.domain.readiness.ReadinessComponent
import com.meucoach.core.domain.readiness.ReadinessFlag
import com.meucoach.core.domain.readiness.ReadinessResult
import com.meucoach.core.model.ActivityLap
import com.meucoach.core.model.ActivitySource
import com.meucoach.core.model.ActivitySummary
import com.meucoach.core.model.DailyCheckIn
import com.meucoach.core.model.DataConfidence
import com.meucoach.core.model.Distance
import com.meucoach.core.model.Pace
import com.meucoach.core.model.ReadinessLevel
import com.meucoach.core.model.Sport
import org.assertj.core.api.Assertions.assertThat
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

class CoachRunAnalysisTest {
    private val date = LocalDate.of(2026, 12, 1)

    @Test
    fun `builds the full deterministic reading of a linked run`() {
        val input = fullInput()

        val analysis = CoachRunAnalysisCalculator.calculate(input)

        assertThat(analysis.activityId).isEqualTo("run-1")
        assertThat(analysis.date).isEqualTo(date)
        assertThat(analysis.sport).isEqualTo(Sport.RUNNING)
        assertThat(analysis.durationSec).isEqualTo(720)
        assertThat(analysis.movingTimeSec).isEqualTo(700)
        assertThat(analysis.distanceKm).isEqualTo(2.0)
        assertThat(analysis.averagePace).isEqualTo(Pace.fromSecondsPerKm(360))
        assertThat(analysis.bestPace).isEqualTo(Pace.fromSecondsPerKm(340))
        assertThat(analysis.averageHeartRate).isEqualTo(150)
        assertThat(analysis.maxHeartRate).isEqualTo(170)
        assertThat(analysis.averageCadenceSpm).isEqualTo(172)
        assertThat(analysis.elevationGainM).isEqualTo(8.0)
        assertThat(analysis.splits).hasSize(2)
        assertThat(analysis.comparison?.kind).isEqualTo(SessionComparisonKind.LINKED)
        assertThat(analysis.readiness).isNotNull()
        assertThat(analysis.checkIn).isNotNull()
        assertThat(analysis.nextSession).isNotNull()
        assertThat(analysis.missing).isEmpty()
    }

    @Test
    fun `halves report the negative split and the pacing insight`() {
        val analysis = CoachRunAnalysisCalculator.calculate(fullInput())

        val halves = requireNotNull(analysis.halves)
        assertThat(halves.firstPace).isEqualTo(Pace.fromSecondsPerKm(380))
        assertThat(halves.secondPace).isEqualTo(Pace.fromSecondsPerKm(340))
        assertThat(halves.paceChangePercent).isEqualTo(-11)
        assertThat(halves.firstDistanceKm).isEqualTo(1.0)
        assertThat(halves.secondDistanceKm).isEqualTo(1.0)
        assertThat(analysis.insights.map { it.ruleId }).contains(ActivityInsightRules.PACING)
        assertThat(analysis.insights.map { it.tone }).contains(ActivityInsightTone.POSITIVE)
        assertThat(analysis.wentWell).isNotEmpty()
        assertThat(analysis.watch).isEmpty()
    }

    @Test
    fun `heart rate drift is descriptive and does not become a diagnosis`() {
        val laps = listOf(
            ActivityLap(index = 0, durationSec = 360, distanceM = 1_000.0, averageHeartRate = 140),
            ActivityLap(index = 1, durationSec = 360, distanceM = 1_000.0, averageHeartRate = 142),
            ActivityLap(index = 2, durationSec = 360, distanceM = 1_000.0, averageHeartRate = 155),
            ActivityLap(index = 3, durationSec = 360, distanceM = 1_000.0, averageHeartRate = 158),
        )

        val analysis = CoachRunAnalysisCalculator.calculate(
            baseInput().copy(
                laps = laps,
                distanceM = 4_000.0,
                durationSec = 1_440,
                averageHeartRate = 149,
                maxHeartRate = 165,
            ),
        )

        assertThat(analysis.halves?.heartRateChangePercent).isEqualTo(11)
        assertThat(analysis.insights.map { it.ruleId }).contains(ActivityInsightRules.HEART_RATE_DRIFT)
        assertThat(analysis.insights.map { it.message })
            .anyMatch { it.contains("não é diagnóstico") }
    }

    @Test
    fun `declares absent facts instead of filling them with zero`() {
        val input = baseInput().copy(
            laps = listOf(ActivityLap(index = 0, durationSec = 360, distanceM = 1_000.0)),
            distanceM = 1_000.0,
            durationSec = 360,
            movingTimeSec = null,
            averageHeartRate = null,
            maxHeartRate = null,
            averageCadenceSpm = null,
            elevationGainM = null,
            comparison = null,
            readiness = null,
            checkIn = null,
            nextSession = null,
        )

        val analysis = CoachRunAnalysisCalculator.calculate(input)

        assertThat(analysis.missing).contains(
            CoachMissingFact.MOVING_TIME,
            CoachMissingFact.HEART_RATE,
            CoachMissingFact.CADENCE,
            CoachMissingFact.ELEVATION,
            CoachMissingFact.COMPARISON,
            CoachMissingFact.READINESS,
            CoachMissingFact.CHECK_IN,
            CoachMissingFact.NEXT_SESSION,
            CoachMissingFact.HALVES,
        )
        assertThat(analysis.averageHeartRate).isNull()
        assertThat(analysis.averageCadenceSpm).isNull()
        assertThat(analysis.halves).isNull()
    }

    @Test
    fun `keeps a free run without inventing a comparison target`() {
        val summary = ActivitySummary(
            id = "run-1",
            source = ActivitySource.FIT,
            sport = Sport.TREADMILL,
            startTime = Instant.parse("2026-12-01T10:00:00Z"),
            durationSec = 720,
            distance = Distance.ofKilometers(2.0),
            averageHeartRate = 150,
            maxHeartRate = 170,
            averagePace = Pace.fromSecondsPerKm(360),
            averageCadenceSpm = 172,
        )
        val freeRun = SessionComparisonCalculator.compare(linkedPlan = null, activity = summary)

        val analysis = CoachRunAnalysisCalculator.calculate(
            baseInput().copy(
                sport = Sport.TREADMILL,
                comparison = freeRun,
            ),
        )

        assertThat(analysis.comparison?.kind).isEqualTo(SessionComparisonKind.FREE_RUN)
        assertThat(analysis.comparison?.plan).isNull()
        assertThat(analysis.comparison?.paceVerdict).isNull()
        assertThat(analysis.missing).doesNotContain(CoachMissingFact.COMPARISON)
    }

    @Test
    fun `without any split data the analysis says what is missing`() {
        val analysis = CoachRunAnalysisCalculator.calculate(
            baseInput().copy(
                laps = emptyList(),
                samples = emptyList(),
                distanceM = null,
                durationSec = 1_800,
                averagePace = null,
                comparison = null,
            ),
        )

        assertThat(analysis.distanceKm).isNull()
        assertThat(analysis.averagePace).isNull()
        assertThat(analysis.splits).isEmpty()
        assertThat(analysis.halves).isNull()
        assertThat(analysis.bestPace).isNull()
        assertThat(analysis.missing).contains(
            CoachMissingFact.DISTANCE,
            CoachMissingFact.AVERAGE_PACE,
            CoachMissingFact.SPLITS,
        )
    }

    @Test
    fun `apply next repeats the existing next session instead of prescribing`() {
        val analysis = CoachRunAnalysisCalculator.calculate(fullInput())

        assertThat(analysis.applyNext).containsExactly("Fácil 30 min, 30 min.")
    }

    @Test
    fun `linked comparison verdicts are facts not a new rule`() {
        val analysis = CoachRunAnalysisCalculator.calculate(fullInput())

        assertThat(analysis.comparison?.durationVerdict).isEqualTo(ComparisonVerdict.WITHIN)
        assertThat(analysis.comparison?.paceVerdict).isEqualTo(ComparisonVerdict.WITHIN)
        assertThat(analysis.comparison?.heartRateVerdict).isEqualTo(ComparisonVerdict.WITHIN)
    }

    private fun fullInput(): CoachRunInput = baseInput().copy(
        laps = listOf(
            ActivityLap(
                index = 0,
                durationSec = 380,
                distanceM = 1_000.0,
                averageHeartRate = 145,
                maxHeartRate = 160,
                elevationGainM = 5.0,
            ),
            ActivityLap(
                index = 1,
                durationSec = 340,
                distanceM = 1_000.0,
                averageHeartRate = 155,
                maxHeartRate = 170,
                elevationGainM = 3.0,
            ),
        ),
        movingTimeSec = 700,
        averageCadenceSpm = 172,
        elevationGainM = 8.0,
        comparison = linkedComparison(),
        readiness = readiness(),
        checkIn = DailyCheckIn(date = date, sleepQuality = 3, fatigue = 2, soreness = 2, stress = 2),
        nextSession = nextSession(),
    )

    private fun baseInput(): CoachRunInput = CoachRunInput(
        activityId = "run-1",
        date = date,
        sport = Sport.RUNNING,
        durationSec = 720,
        movingTimeSec = 700,
        distanceM = 2_000.0,
        averagePace = null,
        averageHeartRate = 150,
        maxHeartRate = 170,
        averageCadenceSpm = 172,
        elevationGainM = 8.0,
        laps = listOf(
            ActivityLap(index = 0, durationSec = 380, distanceM = 1_000.0, averageHeartRate = 145),
            ActivityLap(index = 1, durationSec = 340, distanceM = 1_000.0, averageHeartRate = 155),
        ),
        samples = emptyList(),
        comparison = linkedComparison(),
        readiness = readiness(),
        checkIn = DailyCheckIn(date = date, sleepQuality = 3, fatigue = 2, soreness = 2, stress = 2),
        nextSession = nextSession(),
    )

    private fun linkedComparison() = SessionComparisonCalculator.compare(
        linkedPlan = ComparisonPlan(
            title = "Fácil 12 min",
            type = WorkoutType.EASY,
            durationMin = 12,
            targets = PrescriptionTargets(
                pace = PaceTarget(
                    fast = Pace.fromSecondsPerKm(360),
                    slow = Pace.fromSecondsPerKm(390),
                ),
                heartRate = HeartRateTarget(minBpm = 140, maxBpm = 160),
                primary = TargetKind.HEART_RATE,
            ),
        ),
        activity = ActivitySummary(
            id = "run-1",
            source = ActivitySource.FIT,
            sport = Sport.RUNNING,
            startTime = Instant.parse("2026-12-01T10:00:00Z"),
            durationSec = 720,
            distance = Distance.ofKilometers(2.0),
            averageHeartRate = 150,
            maxHeartRate = 170,
            averagePace = Pace.fromSecondsPerKm(360),
            averageCadenceSpm = 172,
        ),
        rpe = 5,
    )

    private fun readiness() = ReadinessResult(
        score = 72,
        level = ReadinessLevel.AMBER,
        confidence = DataConfidence.HIGH,
        components = mapOf(ReadinessComponent.SUBJECTIVE to 70),
        missing = emptySet(),
        flags = setOf(ReadinessFlag.SHORT_SLEEP),
    )

    private fun nextSession() = PlannedSession(
        date = date.plusDays(2),
        type = WorkoutType.EASY,
        title = "Fácil 30 min",
        durationMin = 30,
        rationale = "Rodagem leve para somar volume.",
        ruleIds = listOf("R-PLAN-01"),
        evidenceIds = listOf("EV-DANIELS-2014"),
        targets = PrescriptionTargets(primary = TargetKind.RPE),
    )
}
