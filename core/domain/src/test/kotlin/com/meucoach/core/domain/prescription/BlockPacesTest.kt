package com.meucoach.core.domain.prescription

import com.meucoach.core.model.AthleteProfile
import com.meucoach.core.model.Experience
import com.meucoach.core.model.HeatLevel
import com.meucoach.core.model.Pace
import com.meucoach.core.model.RaceDistance
import com.meucoach.core.model.Sex
import com.meucoach.core.model.WeeklyAvailability
import org.assertj.core.api.Assertions.assertThat
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate

/**
 * ADR 0113 F2 — per-block pace resolution: every number comes from the
 * calibrated threshold pace of the day; without calibration the block paces
 * stay absent and the session degrades to RPE as before.
 */
class BlockPacesTest {
    private fun intervalStructure() = WorkoutStructure(
        warmupMin = 10,
        blocks = listOf(
            WorkoutBlock(
                kind = BlockKind.WORK,
                repetitions = 5,
                workSec = 180,
                recoverySec = 120,
                target = "I",
            ),
        ),
        cooldownMin = 5,
        totalMin = 40,
    )

    @Test
    fun `calibrated intervals carry the I block pace and E warmup paces`() {
        val targets = PrescriptionPolicy.targets(
            WorkoutType.QUALITY,
            calibrated(),
            40,
            qualityKind = QualityKind.INTERVALS,
            structure = intervalStructure(),
        )

        assertThat(targets.blockPaces).hasSize(1)
        assertThat(targets.blockPaces[0]?.fast?.secondsPerKm).isEqualTo(331)
        assertThat(targets.blockPaces[0]?.slow?.secondsPerKm).isEqualTo(342)
        assertThat(targets.warmupPace?.fast?.secondsPerKm).isEqualTo(450)
        assertThat(targets.warmupPace?.slow?.secondsPerKm).isEqualTo(504)
        assertThat(targets.cooldownPace?.fast?.secondsPerKm).isEqualTo(450)
        assertThat(targets.blockPaces[0]).isEqualTo(targets.pace)
    }

    @Test
    fun `uncalibrated intervals carry no block pace`() {
        val targets = PrescriptionPolicy.targets(
            WorkoutType.QUALITY,
            uncalibrated(),
            40,
            qualityKind = QualityKind.INTERVALS,
            structure = intervalStructure(),
        )

        assertThat(targets.blockPaces).containsExactly(null)
        assertThat(targets.warmupPace).isNull()
        assertThat(targets.cooldownPace).isNull()
        assertThat(targets.rpe).isEqualTo(8)
    }

    @Test
    fun `continuous block carries the T pace`() {
        val structure = WorkoutStructure(
            warmupMin = 10,
            blocks = listOf(WorkoutBlock(kind = BlockKind.WORK, workSec = 1_200, target = "T")),
            cooldownMin = 5,
            totalMin = 40,
        )

        val targets = PrescriptionPolicy.targets(
            WorkoutType.QUALITY,
            calibrated(),
            40,
            qualityKind = QualityKind.CONTINUOUS,
            structure = structure,
        )

        assertThat(targets.blockPaces[0]?.fast?.secondsPerKm).isEqualTo(360)
        assertThat(targets.blockPaces[0]?.slow?.secondsPerKm).isEqualTo(371)
    }

    @Test
    fun `race pace block carries the predicted pace`() {
        val structure = WorkoutStructure(
            warmupMin = 10,
            blocks = listOf(
                WorkoutBlock(
                    kind = BlockKind.RACE_PACE,
                    repetitions = 5,
                    workDistanceM = 1_000,
                    workEstSec = 240,
                    recoverySec = 120,
                    target = "GOAL_5K",
                ),
            ),
            cooldownMin = 5,
            totalMin = 45,
        )
        val plan = RacePacePlan(
            distance = RaceDistance.FIVE_K,
            paceTarget = PaceTarget(Pace.fromSecondsPerKm(330), Pace.fromSecondsPerKm(330)),
            blockTarget = "GOAL_5K",
            rpe = null,
            goalGap = null,
            prediction = null,
            note = "Previsão atual.",
            ruleIds = listOf("R-PER-04"),
            evidenceIds = listOf("EV-DANIELS-2014"),
        )

        val targets = PrescriptionPolicy.targets(
            WorkoutType.QUALITY,
            calibrated(),
            45,
            racePace = plan,
            qualityKind = QualityKind.RACE_PACE,
            structure = structure,
        )

        assertThat(targets.blockPaces[0]?.fast?.secondsPerKm).isEqualTo(330)
        assertThat(targets.blockPaces[0]?.slow?.secondsPerKm).isEqualTo(330)
        assertThat(targets.warmupPace?.fast?.secondsPerKm).isEqualTo(450)
    }

    @Test
    fun `race pace without prediction carries no block pace`() {
        val structure = WorkoutStructure(
            warmupMin = 10,
            blocks = listOf(
                WorkoutBlock(
                    kind = BlockKind.RACE_PACE,
                    repetitions = 5,
                    workDistanceM = 1_000,
                    workEstSec = 240,
                    recoverySec = 120,
                    target = "RPE 8",
                ),
            ),
            cooldownMin = 5,
            totalMin = 45,
        )
        val plan = RacePacePlan(
            distance = RaceDistance.FIVE_K,
            paceTarget = null,
            blockTarget = "RPE 8",
            rpe = 8,
            goalGap = null,
            prediction = null,
            note = "Sem previsão recente.",
            ruleIds = listOf("R-PER-04"),
            evidenceIds = listOf("EV-DANIELS-2014"),
        )

        val targets = PrescriptionPolicy.targets(
            WorkoutType.QUALITY,
            calibrated(),
            45,
            racePace = plan,
            qualityKind = QualityKind.RACE_PACE,
            structure = structure,
        )

        assertThat(targets.blockPaces).containsExactly(null)
        assertThat(targets.pace).isNull()
        assertThat(targets.rpe).isEqualTo(8)
    }

    @Test
    fun `heat slows block and warmup paces exactly once`() {
        val targets = PrescriptionPolicy.targets(
            WorkoutType.QUALITY,
            calibrated(),
            40,
            heat = HeatLevel.HOT,
            qualityKind = QualityKind.INTERVALS,
            structure = intervalStructure(),
        )

        assertThat(targets.pace?.fast?.secondsPerKm).isEqualTo(340)
        assertThat(targets.blockPaces[0]?.fast?.secondsPerKm).isEqualTo(340)
        assertThat(targets.blockPaces[0]?.slow?.secondsPerKm).isEqualTo(352)
        assertThat(targets.warmupPace?.fast?.secondsPerKm).isEqualTo(463)
        assertThat(targets.warmupPace?.slow?.secondsPerKm).isEqualTo(519)
        assertThat(targets.cooldownPace?.slow?.secondsPerKm).isEqualTo(519)
    }

    @Test
    fun `without a structure block paces stay empty`() {
        val targets = PrescriptionPolicy.targets(
            WorkoutType.QUALITY,
            calibrated(),
            40,
            qualityKind = QualityKind.INTERVALS,
        )

        assertThat(targets.blockPaces).isEmpty()
        assertThat(targets.warmupPace).isNull()
        assertThat(targets.cooldownPace).isNull()
    }

    @Test
    fun `walk and strides blocks carry no pace on an easy day`() {
        val structure = WorkoutStructure(
            warmupMin = 0,
            blocks = listOf(
                WorkoutBlock(kind = BlockKind.WALK, workSec = 300),
                WorkoutBlock(kind = BlockKind.WORK, workSec = 1_800, target = "E"),
                WorkoutBlock(kind = BlockKind.STRIDES, repetitions = 6, workSec = 20, recoverySec = 60),
            ),
            cooldownMin = 0,
            totalMin = 45,
        )

        val targets = PrescriptionPolicy.targets(
            WorkoutType.EASY,
            calibrated(),
            45,
            structure = structure,
        )

        assertThat(targets.blockPaces).hasSize(3)
        assertThat(targets.blockPaces[0]).isNull()
        assertThat(targets.blockPaces[1]?.fast?.secondsPerKm).isEqualTo(450)
        assertThat(targets.blockPaces[2]).isNull()
    }

    @Test
    fun `slow profile goldens follow the same multipliers`() {
        val profile = profile(thresholdPace = Pace.fromSecondsPerKm(376), lthr = 164)

        val targets = PrescriptionPolicy.targets(
            WorkoutType.QUALITY,
            profile,
            40,
            qualityKind = QualityKind.INTERVALS,
            structure = intervalStructure(),
        )

        assertThat(targets.blockPaces[0]?.fast?.secondsPerKm).isEqualTo(346)
        assertThat(targets.blockPaces[0]?.slow?.secondsPerKm).isEqualTo(357)
        assertThat(targets.warmupPace?.fast?.secondsPerKm).isEqualTo(470)
        assertThat(targets.warmupPace?.slow?.secondsPerKm).isEqualTo(526)
    }

    private fun calibrated() = profile(thresholdPace = Pace.fromSecondsPerKm(360), lthr = 180)

    private fun uncalibrated() = profile(thresholdPace = null, lthr = null)

    private fun profile(thresholdPace: Pace?, lthr: Int?) = AthleteProfile(
        id = "athlete-1",
        birthDate = LocalDate.of(1988, 1, 1),
        sex = Sex.MALE,
        restingHeartRate = 58,
        maxHeartRateObserved = 187,
        lactateThresholdHeartRate = lthr,
        thresholdPace = thresholdPace,
        experience = Experience.INTERMEDIATE,
        timezone = "America/Sao_Paulo",
        weeklyAvailability = WeeklyAvailability(mapOf(DayOfWeek.TUESDAY to 40)),
    )
}
