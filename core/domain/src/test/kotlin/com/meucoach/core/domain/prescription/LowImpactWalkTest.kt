package com.meucoach.core.domain.prescription

import com.meucoach.core.domain.load.LoadCoverage
import com.meucoach.core.domain.load.LoadSnapshot
import com.meucoach.core.domain.readiness.ReadinessComponent
import com.meucoach.core.domain.readiness.ReadinessResult
import com.meucoach.core.model.ActivitySource
import com.meucoach.core.model.AthleteProfile
import com.meucoach.core.model.DataConfidence
import com.meucoach.core.model.Experience
import com.meucoach.core.model.HeatLevel
import com.meucoach.core.model.Pace
import com.meucoach.core.model.ReadinessLevel
import com.meucoach.core.model.Sex
import com.meucoach.core.model.WeeklyAvailability
import org.assertj.core.api.Assertions.assertThat
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate

/**
 * Optional low-impact walk (ADR 0092/T-42): an explicit same-day choice swaps
 * composition only — same prescribed duration, effort-led targets, never a
 * strong run — and is ignored outside a planned easy/long day.
 */
class LowImpactWalkTest {
    private val engine = DailyPrescriptionEngine()
    private val monday = LocalDate.of(2026, 12, 14)

    @Test
    fun `accepted walk keeps the easy duration and swaps targets and structure`() {
        val prescription = engine.prescribe(
            input(planned = planned(WorkoutType.EASY, 45, "Rodagem leve"), lowImpactWalk = true),
        )

        assertThat(prescription.prescribedType).isEqualTo(WorkoutType.EASY)
        assertThat(prescription.adjustment).isEqualTo(PrescriptionAdjustment.KEEP)
        assertThat(prescription.prescribedDurationMin).isEqualTo(45)
        assertThat(prescription.title).isEqualTo("Caminhada inclinada")
        assertThat(prescription.targets.rpe).isEqualTo(3)
        assertThat(prescription.targets.primary).isEqualTo(TargetKind.RPE)
        assertThat(prescription.targets.pace).isNull()
        assertThat(prescription.targets.heartRate).isNull()
        assertThat(prescription.targets.distanceKm).isNull()
        assertThat(prescription.structure?.lowImpact).isTrue()
        assertThat(prescription.structure?.blocks?.single()?.kind).isEqualTo(BlockKind.WALK)
        assertThat(prescription.structure?.steps()).anyMatch { it.startsWith("Caminhe") }
        assertThat(prescription.ruleIds).contains("R-PLAN-16")
        assertThat(prescription.evidenceIds).contains("EV-ACSM-2018", "EV-VANHOOREN-2020")
        assertThat(prescription.rationale).contains("caminhada de baixo impacto", "45 min")
        assertThat(prescription.engineVersion).isEqualTo("daily-prescription-v16")
    }

    @Test
    fun `accepted walk on a kept long day becomes an easy long walk at the same duration`() {
        val prescription = engine.prescribe(
            input(planned = planned(WorkoutType.LONG, 60, "Longão"), lowImpactWalk = true),
        )

        assertThat(prescription.prescribedType).isEqualTo(WorkoutType.EASY)
        assertThat(prescription.adjustment).isEqualTo(PrescriptionAdjustment.DOWNGRADE)
        assertThat(prescription.prescribedDurationMin).isEqualTo(60)
        assertThat(prescription.title).isEqualTo("Caminhada longa")
        assertThat(prescription.structure?.lowImpact).isTrue()
    }

    @Test
    fun `accepted walk never returns a duration already reduced by pain`() {
        val prescription = engine.prescribe(
            input(planned = planned(WorkoutType.EASY, 50), lowImpactWalk = true, painLevel0to10 = 5),
        )

        assertThat(prescription.adjustment).isEqualTo(PrescriptionAdjustment.REDUCE)
        assertThat(prescription.prescribedDurationMin).isEqualTo(40)
        assertThat(prescription.structure?.lowImpact).isTrue()
        assertThat(prescription.ruleIds).contains("R-PLAN-16", "R-START-02")
        assertThat(prescription.rationale).contains("dor em um ponto 5/10")
    }

    @Test
    fun `the walk signal is ignored on rest quality no-plan start and finished days`() {
        val rest = engine.prescribe(
            input(planned = planned(WorkoutType.REST, null), lowImpactWalk = true),
        )
        assertThat(rest.prescribedType).isEqualTo(WorkoutType.REST)
        assertThat(rest.structure?.lowImpact).isNotEqualTo(true)
        assertThat(rest.ruleIds).doesNotContain("R-PLAN-16")

        val quality = engine.prescribe(
            input(planned = plannedQuality(40), lowImpactWalk = true),
        )
        assertThat(quality.structure?.lowImpact).isNotEqualTo(true)
        assertThat(quality.title).isNotEqualTo("Caminhada inclinada")
        assertThat(quality.ruleIds).doesNotContain("R-PLAN-16")

        val noPlan = engine.prescribe(input(planned = null, lowImpactWalk = true))
        assertThat(noPlan.structure?.lowImpact).isNotEqualTo(true)
        assertThat(noPlan.ruleIds).doesNotContain("R-PLAN-16")

        val start = engine.prescribe(
            input(planned = plannedStart(30), lowImpactWalk = true),
        )
        assertThat(start.structure?.isStartToRun).isTrue()
        assertThat(start.structure?.lowImpact).isNotEqualTo(true)

        val finished = engine.prescribe(
            input(
                planned = planned(WorkoutType.EASY, 45),
                lowImpactWalk = true,
                sessionStatus = SessionStatus.DONE,
            ),
        )
        assertThat(finished.structure?.lowImpact).isNotEqualTo(true)
        assertThat(finished.title).isEqualTo("Rodagem")
    }

    @Test
    fun `the walk signal changes the day hash and versions the engine`() {
        val plain = engine.prescribe(input(planned = planned(WorkoutType.EASY, 45)))
        val walk = engine.prescribe(input(planned = planned(WorkoutType.EASY, 45), lowImpactWalk = true))

        assertThat(walk.inputsHash).isNotEqualTo(plain.inputsHash)
        assertThat(plain.structure?.lowImpact).isNotEqualTo(true)
        assertThat(plain.engineVersion).isEqualTo("daily-prescription-v16")
    }

    @Test
    fun `accepted walk on a hot day keeps no pace target and names the generic heat measures`() {
        val hotRun = engine.prescribe(
            input(planned = planned(WorkoutType.EASY, 45, "Rodagem leve"), heat = HeatLevel.HOT),
        )
        val prescription = engine.prescribe(
            input(
                planned = planned(WorkoutType.EASY, 45, "Rodagem leve"),
                lowImpactWalk = true,
                heat = HeatLevel.HOT,
            ),
        )

        assertThat(prescription.prescribedDurationMin).isEqualTo(hotRun.prescribedDurationMin)
        assertThat(prescription.targets.pace).isNull()
        assertThat(prescription.targets.heartRate).isNull()
        assertThat(prescription.targets.distanceKm).isNull()
        assertThat(prescription.targets.rpe).isEqualTo(3)
        assertThat(prescription.structure?.lowImpact).isTrue()
        assertThat(prescription.ruleIds).contains("R-PLAN-07", "R-PLAN-16")
        assertThat(prescription.rationale).contains(
            "caminhada de baixo impacto",
            "sem ritmo prescrito",
            "Prefira sombra ou o início do dia e beba água",
        )
    }

    @Test
    fun `low impact minutes aggregate by week outside the strong runs`() {
        val reference = VolumeReferenceBuilder.build(
            weekStart = monday,
            plan = null,
            runs = listOf(
                StrongRun(date = monday, durationMin = 40, source = ActivitySource.FIT),
            ),
            lowImpactRuns = listOf(
                LowImpactRun(date = monday.plusDays(1), durationMin = 45, source = ActivitySource.FIT),
                LowImpactRun(date = monday.plusDays(2), durationMin = 30, source = ActivitySource.MANUAL),
                LowImpactRun(date = monday.plusDays(9), durationMin = 99, source = ActivitySource.FIT),
            ),
        )

        assertThat(reference.strongMinutes).isEqualTo(40)
        assertThat(reference.lowImpactMinutes).isEqualTo(75)
    }

    private fun input(
        planned: PlannedSession?,
        lowImpactWalk: Boolean = false,
        painLevel0to10: Int? = null,
        sessionStatus: SessionStatus? = null,
        heat: HeatLevel = HeatLevel.NONE,
    ): DailyPrescriptionInput = DailyPrescriptionInput(
        date = monday,
        profile = profile(),
        readiness = readiness(),
        heatSignal = HeatSignal.selfReport(heat),
        load = load(),
        plannedSession = planned,
        plannedSessionId = planned?.let { "plan-$monday" },
        sessionStatus = sessionStatus,
        painTolerance = PainToleranceEvaluator.evaluate(painLevel0to10, null, null),
        painLevel0to10 = painLevel0to10,
        lowImpactWalk = lowImpactWalk,
    )

    private fun planned(type: WorkoutType, durationMin: Int?, title: String = "Rodagem") = PlannedSession(
        date = monday,
        type = type,
        title = title,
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

    private fun plannedStart(durationMin: Int) = PlannedSession(
        date = monday,
        type = WorkoutType.EASY,
        title = "Começo · caminhada-corrida",
        durationMin = durationMin,
        rationale = "Começo.",
        ruleIds = listOf("R-START-01"),
        evidenceIds = listOf("EV-ACSM-2018"),
        structure = WorkoutStructure(
            warmupMin = 0,
            blocks = listOf(WorkoutBlock(kind = BlockKind.WALK, workSec = durationMin * 60)),
            cooldownMin = 0,
            totalMin = durationMin,
            startToRunWeek = 3,
        ),
    )

    private fun readiness() = ReadinessResult(
        score = 80,
        level = ReadinessLevel.GREEN,
        confidence = DataConfidence.HIGH,
        components = mapOf(ReadinessComponent.SUBJECTIVE to 80),
        missing = ReadinessComponent.entries.toSet() - ReadinessComponent.SUBJECTIVE,
        flags = emptySet(),
    )

    private fun profile() = AthleteProfile(
        id = "athlete-1",
        birthDate = LocalDate.of(1988, 1, 1),
        sex = Sex.MALE,
        restingHeartRate = 58,
        maxHeartRateObserved = 187,
        lactateThresholdHeartRate = 180,
        thresholdPace = Pace.fromSecondsPerKm(360),
        experience = Experience.INTERMEDIATE,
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
            lastActivityAt = null,
            sourceFresh = true,
        ),
        subjectiveDaysInWindow = 0,
        strain = 400.0,
    )
}
