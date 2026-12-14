package com.meucoach.core.domain.coach

import com.meucoach.core.domain.feedback.ComparisonPlan
import com.meucoach.core.domain.feedback.SessionComparisonCalculator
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
import com.meucoach.core.model.ActivitySample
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
import kotlin.math.abs

class CoachRunAnalysisPackBuilderTest {
    private val date = LocalDate.of(2026, 12, 1)

    @Test
    fun `pack carries stable identity, source label and training sensitivity`() {
        val pack = CoachRunAnalysisPackBuilder.build(analysis())

        assertThat(pack.id).isEqualTo("activity:2026-12-01:run-1")
        assertThat(pack.kind).isEqualTo(CoachFactKind.ACTIVITY_DETAIL)
        assertThat(pack.sensitivity).isEqualTo(CoachFactSensitivity.TRAINING)
        assertThat(pack.sourceLabel).isEqualTo("Corrida de terça")
        assertThat(pack.text).isNotBlank()
    }

    @Test
    fun `every number printed is in the allow list`() {
        val pack = CoachRunAnalysisPackBuilder.build(analysis())

        assertAllNumbersListed(pack)
        assertThat(pack.numbers.minutes).contains(12, 30)
        assertThat(pack.numbers.distancesKm).contains(2.0)
        assertThat(pack.numbers.paces).contains(360, 390, 340)
        assertThat(pack.numbers.heartRates).contains(150, 170, 140, 160)
        assertThat(pack.numbers.counts).contains(172, 8)
    }

    @Test
    fun `start phase uses total time and omits pace and heart rate`() {
        val start = CoachStageContext(com.meucoach.core.model.TrainingStage.START_TO_RUN, startToRunWeek = 1)
        val pack = CoachRunAnalysisPackBuilder.build(
            analysis(movingTimeSec = null, stage = start),
        )

        assertThat(pack.text).contains("FASE ATUAL: Começo", "tempo total")
        assertThat(pack.text).doesNotContain("pace médio", "MELHOR PARCIAL", "ALVO DE RITMO", "ALVO DE FC")
        assertThat(pack.text).contains("PARCIAIS: no Começo")
        assertThat(pack.numbers.paces).isEmpty()
        assertThat(pack.numbers.heartRates).isEmpty()
        assertAllNumbersListed(pack)
    }

    @Test
    fun `pack labels target and executed pace and heart rate`() {
        val text = CoachRunAnalysisPackBuilder.build(analysis()).text

        assertThat(text).contains("EXECUTADO:")
        assertThat(text).contains("ALVO DE RITMO: 6:00–6:30/km")
        assertThat(text).contains("ALVO DE FC: 140–160 bpm")
        assertThat(text).contains("COMPARAÇÃO COM A PRESCRIÇÃO")
    }

    @Test
    fun `pack has no calendar digits, GPS, name, raw file or samples`() {
        val text = CoachRunAnalysisPackBuilder.build(analysis()).text

        assertThat(text).doesNotMatch("""\d{4}-\d{2}-\d{2}""")
        assertThat(text).doesNotMatch("""\b\d{2}/\d{2}(/\d{2,4})?\b""")
        assertThat(text.lowercase()).doesNotContain(
            "latitude",
            "longitude",
            "gps",
            "arquivo",
            "device",
            "rafael",
            "samples",
            "amostra",
        )
    }

    @Test
    fun `free run says there is no target instead of inventing one`() {
        val freeRun = analysis(
            comparison = SessionComparisonCalculator.compare(linkedPlan = null, activity = summary()),
        )

        val pack = CoachRunAnalysisPackBuilder.build(freeRun)

        assertThat(pack.text).contains("corrida livre, sem alvo")
        assertThat(pack.text).doesNotContain("ALVO DE RITMO")
        assertAllNumbersListed(pack)
    }

    @Test
    fun `missing facts are declared in the pack`() {
        val withoutHeartRate = analysis(
            averageHeartRate = null,
            maxHeartRate = null,
            laps = listOf(ActivityLap(index = 0, durationSec = 720, distanceM = 2_000.0)),
        )

        val pack = CoachRunAnalysisPackBuilder.build(withoutHeartRate)

        assertThat(pack.text).contains("sem FC")
        assertAllNumbersListed(pack)
    }

    @Test
    fun `final partial split is labelled and counted`() {
        val samples = (0..1_800 step 60).map { offset ->
            ActivitySample(offsetSec = offset, speedMps = 1_000.0 / 360.0)
        }
        val partial = analysis(
            laps = emptyList(),
            samples = samples,
            distanceM = 4_800.0,
            durationSec = 1_800,
            averageHeartRate = null,
            maxHeartRate = null,
            averageCadenceSpm = null,
            elevationGainM = null,
        )

        val pack = CoachRunAnalysisPackBuilder.build(partial)

        assertThat(pack.text).contains("parcial")
        assertThat(pack.numbers.distancesKm).contains(0.8)
        assertAllNumbersListed(pack)
    }

    @Test
    fun `building twice yields the same stable facts`() {
        val pack = CoachRunAnalysisPackBuilder.build(analysis())
        val again = CoachRunAnalysisPackBuilder.build(analysis())

        assertThat(again).isEqualTo(pack)
    }

    private fun analysis(
        comparison: com.meucoach.core.domain.feedback.SessionComparison? = linkedComparison(),
        laps: List<ActivityLap> = listOf(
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
        samples: List<ActivitySample> = emptyList(),
        distanceM: Double = 2_000.0,
        durationSec: Int = 720,
        averageHeartRate: Int? = 150,
        maxHeartRate: Int? = 170,
        averageCadenceSpm: Int? = 172,
        elevationGainM: Double? = 8.0,
        movingTimeSec: Int? = 700,
        stage: CoachStageContext = CoachStageContext.STANDARD,
    ) = CoachRunAnalysisCalculator.calculate(
        CoachRunInput(
            activityId = "run-1",
            date = date,
            sport = Sport.RUNNING,
            durationSec = durationSec,
            movingTimeSec = movingTimeSec,
            distanceM = distanceM,
            averagePace = null,
            averageHeartRate = averageHeartRate,
            maxHeartRate = maxHeartRate,
            averageCadenceSpm = averageCadenceSpm,
            elevationGainM = elevationGainM,
            laps = laps,
            samples = samples,
            comparison = comparison,
            readiness = ReadinessResult(
                score = 72,
                level = ReadinessLevel.AMBER,
                confidence = DataConfidence.HIGH,
                components = mapOf(ReadinessComponent.SUBJECTIVE to 70),
                missing = emptySet(),
                flags = setOf(ReadinessFlag.SHORT_SLEEP),
            ),
            checkIn = DailyCheckIn(date = date, sleepQuality = 3, fatigue = 2, soreness = 2, stress = 2),
            stage = stage,
            nextSession = PlannedSession(
                date = date.plusDays(2),
                type = WorkoutType.EASY,
                title = "Fácil 30 min",
                durationMin = 30,
                rationale = "Rodagem leve para somar volume.",
                ruleIds = listOf("R-PLAN-01"),
                evidenceIds = listOf("EV-DANIELS-2014"),
                targets = PrescriptionTargets(primary = TargetKind.RPE),
            ),
        ),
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
        activity = summary(),
        rpe = 5,
    )

    private fun summary() = ActivitySummary(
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
    )

    private fun assertAllNumbersListed(pack: CoachFactPack) {
        val text = pack.text
        val typed = mutableListOf<IntRange>()

        val minutes = CoachNumberPatterns.minutes.findAll(text).toList()
        typed += minutes.map { it.range }
        assertThat(minutes.map { it.groupValues[1].toInt() }.toSet())
            .isSubsetOf(pack.numbers.minutes)

        val percents = CoachNumberPatterns.percent.findAll(text).toList()
        typed += percents.map { it.range }
        assertThat(percents.map { it.groupValues[1].toInt() }.toSet())
            .isSubsetOf(pack.numbers.percents)

        val distances = CoachNumberPatterns.distanceKm.findAll(text).toList()
        typed += distances.map { it.range }
        distances.forEach { match ->
            val value = match.groupValues[1].replace(',', '.').toDouble()
            assertThat(pack.numbers.distancesKm.any { abs(it - value) < 1e-9 }).isTrue()
        }

        val paces = CoachNumberPatterns.pace.findAll(text).toList()
        typed += paces.map { it.range }
        paces.forEach { match ->
            val seconds = match.groupValues[1].toInt() * 60 + match.groupValues[2].toInt()
            assertThat(pack.numbers.paces).contains(seconds)
        }

        val heartRates = CoachNumberPatterns.bpm.findAll(text).toList()
        typed += heartRates.map { it.range }
        heartRates.forEach { match ->
            assertThat(pack.numbers.heartRates).contains(match.groupValues[1].toInt())
        }

        CoachNumberPatterns.bareNumber.findAll(text)
            .filterNot { match -> typed.any { range -> match.range.first in range && match.range.last in range } }
            .forEach { match ->
                val value = match.value.replace(',', '.').toDouble()
                assertThat(value).isBetween(0.0, Double.MAX_VALUE)
                assertThat(pack.numbers.counts).contains(value.toInt())
            }

        assertThat(pack.numbers.distancesKm).allMatch { it.isFinite() && it >= 0.0 }
        assertThat(pack.numbers.paces).allMatch { it > 0 }
        assertThat(pack.numbers.heartRates).allMatch { it in 30..250 }
        assertThat(pack.numbers.counts).allMatch { it >= 0 }
        assertThat(pack.numbers.counts.size).isPositive()
        assertThat(pack.numbers.distancesKm.size + pack.numbers.paces.size + pack.numbers.heartRates.size)
            .isGreaterThan(0)
    }
}
