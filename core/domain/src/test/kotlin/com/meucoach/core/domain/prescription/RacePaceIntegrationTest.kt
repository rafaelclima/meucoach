package com.meucoach.core.domain.prescription

import com.meucoach.core.domain.calibration.CalibrationCalculator
import com.meucoach.core.domain.load.LoadCoverage
import com.meucoach.core.domain.load.LoadSnapshot
import com.meucoach.core.domain.race.RacePredictionResult
import com.meucoach.core.domain.race.RaceTimePredictor
import com.meucoach.core.domain.readiness.ReadinessComponent
import com.meucoach.core.domain.readiness.ReadinessResult
import com.meucoach.core.model.AthleteProfile
import com.meucoach.core.model.DataConfidence
import com.meucoach.core.model.Experience
import com.meucoach.core.model.Pace
import com.meucoach.core.model.RaceDistance
import com.meucoach.core.model.ReadinessLevel
import com.meucoach.core.model.Sex
import com.meucoach.core.model.WeeklyAvailability
import org.assertj.core.api.Assertions.assertThat
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import kotlin.math.roundToInt

/**
 * FR-411: the PEAK session reads the current prediction, shows the goal gap and
 * falls back to RPE when there is no recent prediction.
 */
class RacePaceIntegrationTest {
    private val monday = LocalDate.of(2026, 11, 2)
    private val race = RacePlan("race-1", RaceDistance.FIVE_K, monday.plusDays(14))
    private val fiveKVdot = CalibrationCalculator.vdot(5_000.0, 1_859)!!
    private val generator = WeeklyPlanGenerator()

    @Test
    fun `peak uses the current prediction and names an ambitious goal`() {
        val profile = profile(fiveKVdot)
        val prediction = prediction(profile)
        val goalSec = (prediction.predictedSec * 0.90).roundToInt()
        val plan = generator.generate(input(profile, goalSec = goalSec))

        val quality = plan.sessions.single { it.type == WorkoutType.QUALITY }
        assertThat(quality.qualityKind).isEqualTo(QualityKind.RACE_PACE)
        assertThat(quality.targets.primary).isEqualTo(TargetKind.PACE)
        assertThat(quality.targets.pace).isNotNull
        assertThat(quality.targets.rpe).isNull()
        val pace = RacePaceResolver.pointPace(prediction)
        assertThat(quality.structure!!.blocks.single { it.kind == BlockKind.RACE_PACE }.target)
            .isEqualTo("${pace.format()}/km")
        val peakBlock = quality.structure!!.blocks.single { it.kind == BlockKind.RACE_PACE }
        assertThat(peakBlock.workDistanceM).isEqualTo(1_000)
        assertThat(peakBlock.workSec).isNull()
        assertThat(peakBlock.workEstSec).isEqualTo(pace.secondsPerKm)
        assertThat(quality.rationale).contains("ambiciosa", "previsão atual", "nunca a meta")
        val goalPaceSec = goalSec / 5
        val goalPaceLabel = "%d:%02d/km".format(goalPaceSec / 60, goalPaceSec % 60)
        assertThat(quality.rationale).doesNotContain(goalPaceLabel)
    }

    @Test
    fun `a new calibration changes the peak target`() {
        val fast = generator.generate(input(profile(fiveKVdot), goalSec = null))
        val slow = generator.generate(
            input(profile(CalibrationCalculator.vdot(5_000.0, 1_700)!!), goalSec = null),
        )

        val fastBlock = fast.sessions.single { it.type == WorkoutType.QUALITY }
            .structure!!.blocks.single { it.kind == BlockKind.RACE_PACE }.target
        val slowBlock = slow.sessions.single { it.type == WorkoutType.QUALITY }
            .structure!!.blocks.single { it.kind == BlockKind.RACE_PACE }.target

        assertThat(fastBlock).isNotEqualTo(slowBlock)
    }

    @Test
    fun `without a prediction the peak falls back to rpe`() {
        val plan = generator.generate(input(profile(vdot = null), goalSec = 1_700))
        val quality = plan.sessions.single { it.type == WorkoutType.QUALITY }

        assertThat(quality.targets.primary).isEqualTo(TargetKind.RPE)
        assertThat(quality.targets.pace).isNull()
        assertThat(quality.targets.rpe).isEqualTo(RacePaceResolver.RACE_PACE_RPE)
        assertThat(quality.structure!!.blocks.single { it.kind == BlockKind.RACE_PACE }.target)
            .isEqualTo("RPE ${RacePaceResolver.RACE_PACE_RPE}")
        val peakBlock = quality.structure!!.blocks.single { it.kind == BlockKind.RACE_PACE }
        assertThat(peakBlock.workDistanceM).isNull()
        assertThat(peakBlock.workSec).isNotNull
        assertThat(quality.rationale).contains("Sem previsão recente", "sem inventar ritmo")
    }

    @Test
    fun `withRacePace converts the peak block to distance when a prediction exists`() {
        val template = SessionLibrary.qualityTemplates(MesoPhase.PEAK, Experience.INTERMEDIATE, RaceDistance.FIVE_K)
            .single { it.qualityKind == QualityKind.RACE_PACE }

        val converted = template.withRacePace(racePacePlan(paceSecPerKm = 330))

        val block = converted.structure!!.blocks.single { it.kind == BlockKind.RACE_PACE }
        assertThat(block.workDistanceM).isEqualTo(1_000)
        assertThat(block.workSec).isNull()
        assertThat(block.workEstSec).isEqualTo(330)
        assertThat(block.target).isEqualTo("5:30/km")
        assertThat(converted.structure!!.totalMin).isEqualTo(53)
        assertThat(converted.structure!!.steps()).contains(
            "Faça 5 × 1 km no 5:30/km, com 2 min de recuperação após cada um.",
        )
    }

    @Test
    fun `withRacePace keeps the time based block without a prediction`() {
        val template = SessionLibrary.qualityTemplates(MesoPhase.PEAK, Experience.INTERMEDIATE, RaceDistance.FIVE_K)
            .single { it.qualityKind == QualityKind.RACE_PACE }

        val kept = template.withRacePace(racePacePlan(paceSecPerKm = null))

        val block = kept.structure!!.blocks.single { it.kind == BlockKind.RACE_PACE }
        assertThat(block.workDistanceM).isNull()
        assertThat(block.workSec).isEqualTo(240)
        assertThat(block.target).isEqualTo("RPE 8")
        assertThat(kept.structure!!.totalMin).isEqualTo(45)
    }

    @Test
    fun `withRacePace leaves non race pace templates untouched`() {
        val template = SessionLibrary.qualityTemplates(MesoPhase.BUILD, Experience.INTERMEDIATE)
            .single { it.qualityKind == QualityKind.INTERVALS }

        val untouched = template.withRacePace(racePacePlan(paceSecPerKm = 330))

        assertThat(untouched.structure).isEqualTo(template.structure)
    }

    private fun racePacePlan(paceSecPerKm: Int?) = RacePacePlan(
        distance = RaceDistance.FIVE_K,
        paceTarget = paceSecPerKm?.let {
            PaceTarget(Pace.fromSecondsPerKm(it), Pace.fromSecondsPerKm(it))
        },
        blockTarget = if (paceSecPerKm != null) "5:30/km" else "RPE 8",
        rpe = if (paceSecPerKm != null) null else 8,
        goalGap = null,
        prediction = null,
        note = "Nota do plano de teste.",
        ruleIds = listOf("R-PER-04"),
        evidenceIds = listOf("EV-DANIELS-2014"),
    )

    private fun prediction(profile: AthleteProfile) =
        (RaceTimePredictor.predict(profile, RaceDistance.FIVE_K, monday) as RacePredictionResult.Available)
            .prediction

    private fun input(profile: AthleteProfile, goalSec: Int?) = WeeklyPlanInput(
        profile = profile,
        readiness = ReadinessResult(
            score = 80,
            level = ReadinessLevel.GREEN,
            confidence = DataConfidence.HIGH,
            components = mapOf(ReadinessComponent.SUBJECTIVE to 80),
            missing = emptySet(),
            flags = emptySet(),
        ),
        load = LoadSnapshot(
            daily = emptyList(),
            ctlSeries = emptyList(),
            atlSeries = emptyList(),
            ctl = 0.0,
            atl = 0.0,
            tsb = 0.0,
            acuteAverage7d = 0.0,
            chronicAverage28d = 0.0,
            acwr = 1.0,
            monotony = 1.2,
            missingDays = 16,
            coverage = LoadCoverage(
                daysInWindow = 28,
                daysWithLoad = 12,
                daysWithoutActivity = 16,
                daysWithoutData = 0,
                lastActivityAt = java.time.Instant.parse("2026-10-30T10:00:00Z"),
                sourceFresh = true,
            ),
            strain = 400.0,
        ),
        weekStart = monday,
        today = monday,
        race = race,
        raceTargetTimeSec = goalSec,
    )

    private fun profile(vdot: Double?) = AthleteProfile(
        id = "athlete-1",
        birthDate = LocalDate.of(1988, 1, 1),
        sex = Sex.MALE,
        restingHeartRate = 58,
        maxHeartRateObserved = 187,
        lactateThresholdHeartRate = 180,
        thresholdPace = Pace.fromSecondsPerKm(360),
        vdot = vdot,
        vdotSource = if (vdot == null) null else com.meucoach.core.model.VdotSource.TRAINING_ESTIMATE,
        vdotCalibratedAt = if (vdot == null) null else monday.minusDays(2),
        experience = Experience.INTERMEDIATE,
        timezone = "America/Sao_Paulo",
        weeklyAvailability = WeeklyAvailability(
            mapOf(
                DayOfWeek.MONDAY to 40,
                DayOfWeek.WEDNESDAY to 40,
                DayOfWeek.FRIDAY to 40,
                DayOfWeek.SUNDAY to 90,
            ),
        ),
    )
}
