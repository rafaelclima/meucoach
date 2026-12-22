package com.meucoach.core.domain.prescription

import com.meucoach.core.domain.race.RacePredictionResult
import com.meucoach.core.domain.race.RaceReference
import com.meucoach.core.domain.race.RaceTargetProjector
import com.meucoach.core.domain.race.RaceTimePredictor
import com.meucoach.core.model.AthleteProfile
import com.meucoach.core.model.DataConfidence
import com.meucoach.core.model.Experience
import com.meucoach.core.model.RaceDistance
import com.meucoach.core.model.RaceDistanceClass
import com.meucoach.core.model.Sex
import org.assertj.core.api.Assertions.assertThat
import org.junit.Test
import java.time.LocalDate

/**
 * ADR 0095: custom distances keep exact meters for display, projections and
 * prediction, while weekly/recovery rules use the conservative rule class
 * (round up to the next canonical distance).
 */
class CustomRaceDistanceTest {
    private val monday: LocalDate = LocalDate.of(2026, 11, 9)
    private val custom7 = RaceDistance(7_000.0)
    private val custom15 = RaceDistance(15_000.0)
    private val custom30 = RaceDistance(30_000.0)

    @Test
    fun `race plan rules follow the conservative class`() {
        val seven = RacePlan("race-1", custom7, monday.plusWeeks(8))
        assertThat(seven.distance.ruleClass).isEqualTo(RaceDistanceClass.TEN_K)
        assertThat(seven.taperWindowDays).isEqualTo(14)
        assertThat(seven.qualityCutoffDays).isEqualTo(10)
        assertThat(seven.stridesWindowDays()).isEqualTo(7..10)

        val fifteen = RacePlan("race-1", custom15, monday.plusWeeks(12))
        assertThat(fifteen.distance.ruleClass).isEqualTo(RaceDistanceClass.HALF_MARATHON)
        assertThat(fifteen.taperWindowDays).isEqualTo(14)
        assertThat(fifteen.qualityCutoffDays).isEqualTo(14)
        assertThat(fifteen.stridesWindowDays()).isEqualTo(10..14)

        val thirty = RacePlan("race-1", custom30, monday.plusWeeks(16))
        assertThat(thirty.distance.ruleClass).isEqualTo(RaceDistanceClass.MARATHON)
        assertThat(thirty.taperWindowDays).isEqualTo(21)
        assertThat(thirty.qualityCutoffDays).isEqualTo(14)
        assertThat(thirty.stridesWindowDays()).isEqualTo(10..14)

        // Typed 21.1 km rounds to the half class, not marathon.
        val typedHalf = RacePlan("race-1", RaceDistance(21_100.0), monday.plusWeeks(12))
        assertThat(typedHalf.distance.ruleClass).isEqualTo(RaceDistanceClass.HALF_MARATHON)
        assertThat(typedHalf.qualityCutoffDays).isEqualTo(14)
        assertThat(typedHalf.taperWindowDays).isEqualTo(14)
    }

    @Test
    fun `macro plan uses the canonical horizon of the rule class`() {
        val seven = MacroPlanResolver.resolve(
            RacePlan("race-1", custom7, monday.plusWeeks(9)),
            monday,
        )
        val fifteen = MacroPlanResolver.resolve(
            RacePlan("race-1", custom15, monday.plusWeeks(14)),
            monday,
        )
        val thirty = MacroPlanResolver.resolve(
            RacePlan("race-1", custom30, monday.plusWeeks(17)),
            monday,
        )

        assertThat(seven.horizonWeeks).isEqualTo(8)
        assertThat(fifteen.horizonWeeks).isEqualTo(12)
        assertThat(thirty.horizonWeeks).isEqualTo(16)
        assertThat(seven.isGeneral).isTrue()
        assertThat(fifteen.isGeneral).isTrue()
        assertThat(thirty.isGeneral).isTrue()
    }

    @Test
    fun `recovery window follows the conservative class`() {
        val raceDay = monday
        val seven = RecoveryWindow(CompletedRace("race-1", custom7, raceDay))
        val fifteen = RecoveryWindow(CompletedRace("race-1", custom15, raceDay))
        val thirty = RecoveryWindow(CompletedRace("race-1", custom30, raceDay))

        assertThat(seven.totalDays).isEqualTo(5)
        assertThat(seven.maxSessionMinutes(raceDay.plusDays(1))).isEqualTo(30)
        assertThat(fifteen.totalDays).isEqualTo(10)
        assertThat(fifteen.maxSessionMinutes(raceDay.plusDays(1))).isEqualTo(30)
        assertThat(fifteen.maxSessionMinutes(raceDay.plusDays(6))).isEqualTo(45)
        assertThat(thirty.totalDays).isEqualTo(16)
        assertThat(thirty.maxSessionMinutes(raceDay.plusDays(1))).isEqualTo(30)
        assertThat(thirty.maxSessionMinutes(raceDay.plusDays(8))).isEqualTo(60)
    }

    @Test
    fun `peak quality uses the rule class and keeps the exact custom distance in copy`() {
        val seven = SessionLibrary.qualityTemplates(MesoPhase.PEAK, Experience.INTERMEDIATE, custom7).single()
        val fifteen = SessionLibrary.qualityTemplates(MesoPhase.PEAK, Experience.INTERMEDIATE, custom15).single()
        val half = SessionLibrary.qualityTemplates(
            MesoPhase.PEAK,
            Experience.INTERMEDIATE,
            RaceDistance.HALF_MARATHON,
        ).single()
        val marathon = SessionLibrary.qualityTemplates(
            MesoPhase.PEAK,
            Experience.INTERMEDIATE,
            RaceDistance.MARATHON,
        ).single()

        val sevenBlock = requireNotNull(seven.structure).blocks.single()
        val fifteenBlock = requireNotNull(fifteen.structure).blocks.single()
        val halfBlock = requireNotNull(half.structure).blocks.single()
        val marathonBlock = requireNotNull(marathon.structure).blocks.single()

        assertThat(seven.title).isEqualTo("Pace de prova 7 km")
        assertThat(sevenBlock.target).isEqualTo("GOAL_KM:7")
        assertThat(sevenBlock.workSec).isEqualTo(480)
        assertThat(fifteen.title).isEqualTo("Pace de prova 15 km")
        assertThat(fifteenBlock.target).isEqualTo("GOAL_KM:15")
        assertThat(fifteenBlock.repetitions).isEqualTo(2)
        assertThat(fifteenBlock.workSec).isEqualTo(720)
        assertThat(half.title).isEqualTo("Pace de prova 21,1 km")
        assertThat(halfBlock.target).isEqualTo("GOAL_HALF")
        assertThat(marathon.title).isEqualTo("Pace de prova 42,2 km")
        assertThat(marathonBlock.target).isEqualTo("GOAL_MARATHON")
    }

    @Test
    fun `target projection works from exact custom meters`() {
        val projection = RaceTargetProjector.project(RaceDistance(7_500.0), 2_250)!!
        assertThat(projection.targetPaceSecPerKm).isEqualTo(300)
        assertThat(projection.finishSec).isEqualTo(2_250)
        assertThat(projection.splits).hasSize(8)
        assertThat(projection.splits.last().distanceMeters).isEqualTo(7_500)
        assertThat(projection.splits.last().isFinish).isTrue()
        assertThat(projection.splits.last().cumulativeSec).isEqualTo(2_250)
    }

    @Test
    fun `prediction accepts custom distances and applies Riegel only up to the half ceiling`() {
        val date = LocalDate.of(2026, 11, 11)
        val reference = RaceReference(distanceM = 5_000.0, durationSec = 1_500)

        fun predict(distance: RaceDistance): RacePredictionResult = RaceTimePredictor.predict(
            vdot = 30.0,
            confidence = DataConfidence.HIGH,
            calibratedAt = date.minusDays(3),
            reference = reference,
            distance = distance,
            today = date,
        )

        val fifteen = predict(custom15) as RacePredictionResult.Available
        val thirty = predict(custom30) as RacePredictionResult.Available
        val four = predict(RaceDistance(4_000.0)) as RacePredictionResult.Available

        assertThat(fifteen.prediction.distance).isEqualTo(custom15)
        assertThat(fifteen.prediction.predictedSec).isPositive()
        assertThat(fifteen.prediction.rangeSec).contains(fifteen.prediction.predictedSec)
        assertThat(fifteen.prediction.usedRiegel).isTrue()
        assertThat(thirty.prediction.usedRiegel).isFalse()
        assertThat(four.prediction.usedRiegel).isFalse()
    }

    @Test
    fun `race pace rationale names the exact custom distance`() {
        val date = LocalDate.of(2026, 11, 11)
        val profile = AthleteProfile(
            id = "athlete-1",
            birthDate = LocalDate.of(1988, 1, 1),
            sex = Sex.MALE,
            vdot = 30.0,
            vdotSource = com.meucoach.core.model.VdotSource.TRAINING_ESTIMATE,
            vdotCalibratedAt = date.minusDays(3),
        )
        val plan = RacePaceResolver.resolve(
            profile,
            RacePlan("race-1", custom15, date.plusDays(30)),
            goalSec = null,
            today = date,
        )

        assertThat(plan.paceTarget).isNotNull
        assertThat(plan.note).contains("previsão atual de 15 km")
        assertThat(plan.blockTarget).endsWith("/km")
    }
}
