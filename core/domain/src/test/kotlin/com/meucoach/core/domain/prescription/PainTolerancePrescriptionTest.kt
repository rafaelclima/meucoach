package com.meucoach.core.domain.prescription

import com.meucoach.core.domain.load.LoadCoverage
import com.meucoach.core.domain.load.LoadSnapshot
import com.meucoach.core.domain.readiness.ReadinessComponent
import com.meucoach.core.domain.readiness.ReadinessFlag
import com.meucoach.core.domain.readiness.ReadinessResult
import com.meucoach.core.model.AthleteProfile
import com.meucoach.core.model.CompletionEvidence
import com.meucoach.core.model.DataConfidence
import com.meucoach.core.model.Experience
import com.meucoach.core.model.HeatLevel
import com.meucoach.core.model.Pace
import com.meucoach.core.model.RaceDistance
import com.meucoach.core.model.ReadinessLevel
import com.meucoach.core.model.Sex
import com.meucoach.core.model.WeeklyAvailability
import org.assertj.core.api.Assertions.assertThat
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate

/**
 * R-START-02 integration (ADR 0091/T-40): the orthogonal pain signal blocks
 * quality, reduces/downgrades the day or rests it, and blocks volume growth —
 * without ever touching the readiness score.
 */
class PainTolerancePrescriptionTest {
    private val engine = DailyPrescriptionEngine()
    private val monday = LocalDate.of(2026, 12, 14)

    @Test
    fun `gate blocks quality on reduced pain after the illness gate`() {
        val eligibility = gate(pain = PainTolerance.REDUCED, painLevel0to10 = 5)

        assertThat(eligibility.eligible).isFalse()
        assertThat(eligibility.reason).isEqualTo(QualityBlockReason.PAIN_TOLERANCE)
        assertThat(eligibility.ruleId).isEqualTo("R-START-02")
        assertThat(eligibility.evidenceIds).contains("EV-SAW-2016")
        assertThat(eligibility.detail).contains("dor em um ponto 5/10")
        assertThat(eligibility.unlockHint).contains("dor em um ponto")
        assertThat(QualityBlockReason.PAIN_TOLERANCE.cardTitle()).isNotBlank()
    }

    @Test
    fun `illness still wins over pain at the gate`() {
        val eligibility = gate(
            pain = PainTolerance.REST,
            gaitAltered = true,
            readiness = readiness(flags = setOf(ReadinessFlag.ILLNESS_OR_INJURY)),
        )

        assertThat(eligibility.reason).isEqualTo(QualityBlockReason.ILLNESS_OR_RED_READINESS)
    }

    @Test
    fun `pain blocks a beginner day before the beginner guard`() {
        val eligibility = gate(
            pain = PainTolerance.REDUCED,
            painLevel0to10 = 4,
            profile = profile(experience = Experience.BEGINNER),
        )

        assertThat(eligibility.reason).isEqualTo(QualityBlockReason.PAIN_TOLERANCE)
    }

    @Test
    fun `planned quality is downgraded on focal pain`() {
        val prescription = engine.prescribe(
            input(
                planned = plannedQuality(40),
                painLevel0to10 = 5,
            ),
        )

        assertThat(prescription.prescribedType).isEqualTo(WorkoutType.EASY)
        assertThat(prescription.adjustment).isEqualTo(PrescriptionAdjustment.DOWNGRADE)
        assertThat(prescription.qualityBlockReason).isEqualTo(QualityBlockReason.PAIN_TOLERANCE)
        assertThat(prescription.ruleIds).contains("R-START-02", "R-SAFE-01")
        assertThat(prescription.evidenceIds).contains("EV-SAW-2016")
        assertThat(prescription.rationale).contains("dor em um ponto 5/10")
        assertThat(prescription.rationale).doesNotContainIgnoringCase("diagnóstico")
    }

    @Test
    fun `planned long run is downgraded on focal pain`() {
        val prescription = engine.prescribe(
            input(planned = planned(WorkoutType.LONG, 60, "Longão"), painLevel0to10 = 3),
        )

        assertThat(prescription.prescribedType).isEqualTo(WorkoutType.EASY)
        assertThat(prescription.adjustment).isEqualTo(PrescriptionAdjustment.DOWNGRADE)
        assertThat(prescription.ruleIds).contains("R-START-02", "R-SAFE-01")
        assertThat(prescription.rationale).contains("dor em um ponto 3/10")
    }

    @Test
    fun `planned easy is reduced on focal pain and kept honestly at the floor`() {
        val reduced = engine.prescribe(input(planned = planned(WorkoutType.EASY, 50), painLevel0to10 = 6))
        assertThat(reduced.adjustment).isEqualTo(PrescriptionAdjustment.REDUCE)
        assertThat(reduced.prescribedDurationMin).isEqualTo(40)
        assertThat(reduced.ruleIds).contains("R-START-02", "R-SAFE-01")
        assertThat(reduced.rationale).contains("dor em um ponto 6/10")

        val atFloor = engine.prescribe(input(planned = planned(WorkoutType.EASY, 20), painLevel0to10 = 6))
        assertThat(atFloor.adjustment).isEqualTo(PrescriptionAdjustment.KEEP)
        assertThat(atFloor.prescribedDurationMin).isEqualTo(20)
        assertThat(atFloor.ruleIds).contains("R-START-02")
        assertThat(atFloor.rationale).contains("piso de 20 min", "dor em um ponto 6/10")
    }

    @Test
    fun `altered gait or next-day worsening rests a planned easy day`() {
        val gait = engine.prescribe(input(planned = planned(WorkoutType.EASY, 40), gaitAltered = true))
        assertThat(gait.prescribedType).isEqualTo(WorkoutType.REST)
        assertThat(gait.adjustment).isEqualTo(PrescriptionAdjustment.REST)
        assertThat(gait.ruleIds).contains("R-START-02", "R-SAFE-01")
        assertThat(gait.rationale).contains("passada alterada", "procure avaliação")

        val worse = engine.prescribe(input(planned = planned(WorkoutType.EASY, 40), painWorseNextDay = true))
        assertThat(worse.prescribedType).isEqualTo(WorkoutType.REST)
        assertThat(worse.rationale).contains("piorou no dia seguinte")
    }

    @Test
    fun `planned rest stays planned rest on reduced pain`() {
        val prescription = engine.prescribe(input(planned = planned(WorkoutType.REST, null), painLevel0to10 = 7))

        assertThat(prescription.prescribedType).isEqualTo(WorkoutType.REST)
        assertThat(prescription.adjustment).isEqualTo(PrescriptionAdjustment.KEEP)
    }

    @Test
    fun `no plan on focal pain is a short easy day, never quality or long`() {
        val prescription = engine.prescribe(input(planned = null, painLevel0to10 = 4))

        assertThat(prescription.prescribedType).isEqualTo(WorkoutType.EASY)
        assertThat(prescription.prescribedDurationMin).isEqualTo(20)
        assertThat(prescription.ruleIds).contains("R-START-02", "R-SAFE-01")
        assertThat(prescription.rationale).contains("dor em um ponto 4/10")
    }

    @Test
    fun `no plan on altered gait is rest`() {
        val prescription = engine.prescribe(input(planned = null, gaitAltered = true))

        assertThat(prescription.prescribedType).isEqualTo(WorkoutType.REST)
        assertThat(prescription.ruleIds).contains("R-START-02", "R-SAFE-01")
    }

    @Test
    fun `finished quality day is history and is never rewritten by pain`() {
        val finished = plannedQuality(40).copy(
            status = SessionStatus.DONE,
            completionEvidence = CompletionEvidence.MANUAL,
        )
        val prescription = engine.prescribe(
            input(planned = finished, gaitAltered = true, sessionStatus = SessionStatus.DONE),
        )

        assertThat(prescription.prescribedType).isEqualTo(WorkoutType.QUALITY)
        assertThat(prescription.adjustment).isEqualTo(PrescriptionAdjustment.KEEP)
        assertThat(prescription.ruleIds).doesNotContain("R-START-02")
    }

    @Test
    fun `heat still applies on a pain-reduced easy day`() {
        val prescription = engine.prescribe(
            input(
                planned = planned(WorkoutType.EASY, 50),
                painLevel0to10 = 5,
                heat = HeatSignal.selfReport(HeatLevel.HOT),
            ),
        )

        assertThat(prescription.prescribedDurationMin).isEqualTo(40)
        assertThat(prescription.rationale).contains("dor em um ponto 5/10", "Calor informado no check-in")
        assertThat(prescription.ruleIds).contains("R-PLAN-07", "R-START-02")
    }

    @Test
    fun `start heat walk uses the pain-reduced duration`() {
        val plan = StartToRunWeekGenerator.generate(
            profile = profile(experience = Experience.BEGINNER),
            week = 1,
            weekStart = monday,
            today = monday,
        )
        val session = plan.sessions.first()
        val prescription = engine.prescribe(
            input(
                planned = session,
                painLevel0to10 = 5,
                heat = HeatSignal.selfReport(HeatLevel.HOT),
                startToRunWeek = 1,
            ),
        )

        assertThat(prescription.title).contains("caminhada (calor)")
        assertThat(prescription.structure?.blocks?.map { it.kind }).containsOnly(BlockKind.WALK)
        assertThat(prescription.prescribedDurationMin).isLessThan(session.durationMin!!)
        assertThat(prescription.ruleIds).contains("R-START-02")
        assertThat(prescription.rationale).contains("dor em um ponto 5/10")
    }

    @Test
    fun `start no-plan on focal pain is a reduced walk-run`() {
        val base = engine.prescribe(input(planned = null, startToRunWeek = 1))
        val prescription = engine.prescribe(
            input(planned = null, painLevel0to10 = 5, startToRunWeek = 1),
        )

        assertThat(prescription.prescribedType).isEqualTo(WorkoutType.EASY)
        assertThat(prescription.structure?.startToRunWeek).isEqualTo(1)
        assertThat(prescription.prescribedDurationMin)
            .isLessThan(base.prescribedDurationMin!!)
        assertThat(prescription.ruleIds).contains("R-START-02", "R-SAFE-01")
    }

    @Test
    fun `inputs hash changes when the pain report changes`() {
        val unanswered = engine.prescribe(input(planned = planned(WorkoutType.EASY, 40)))
        val answeredZero = engine.prescribe(input(planned = planned(WorkoutType.EASY, 40), painLevel0to10 = 0))
        val answeredFour = engine.prescribe(input(planned = planned(WorkoutType.EASY, 40), painLevel0to10 = 4))

        assertThat(unanswered.inputsHash).isNotEqualTo(answeredZero.inputsHash)
        assertThat(answeredZero.inputsHash).isNotEqualTo(answeredFour.inputsHash)
    }

    @Test
    fun `volume growth is blocked by recent pain over a demonstrated base`() {
        val previous = monday.minusWeeks(1)
        val decision = VolumeProgression().decide(
            targetWeekStart = monday,
            availabilityCeilingMinutes = 210,
            references = listOf(volumeReference(previous, strongMinutes = 120)),
            previousWeek = completedWeek(previous, 120),
            gates = VolumeGates(painToleranceClear = false),
        )

        assertThat(decision.minutes).isEqualTo(120)
        assertThat(decision.growthPercent).isZero()
        assertThat(decision.block).isEqualTo(VolumeGrowthBlock.PAIN_TOLERANCE)

        val noHistory = VolumeProgression().decide(
            targetWeekStart = monday,
            availabilityCeilingMinutes = 210,
            references = emptyList(),
            gates = VolumeGates(painToleranceClear = false),
        )
        assertThat(noHistory.block).isEqualTo(VolumeGrowthBlock.NO_HISTORY)
        assertThat(noHistory.minutes).isEqualTo(210)
    }

    @Test
    fun `weekly plan cites pain and does not grow over a demonstrated base`() {
        val availability = mapOf(
            DayOfWeek.MONDAY to 40,
            DayOfWeek.WEDNESDAY to 40,
            DayOfWeek.FRIDAY to 40,
            DayOfWeek.SUNDAY to 90,
        )
        val previous = completedWeek(monday.minusWeeks(1), 120)
        fun generate(triggered: Boolean) = WeeklyPlanGenerator().generate(
            WeeklyPlanInput(
                profile = profile(availability = availability),
                readiness = readiness(),
                load = load(),
                weekStart = monday,
                today = monday,
                previousWeek = previous,
                recentWeeks = listOf(previous),
                race = RacePlan("race-1", RaceDistance.FIVE_K, monday.plusDays(34)),
                recentPainToleranceTriggered = triggered,
            ),
        )

        val grown = generate(triggered = false)
        val held = generate(triggered = true)

        assertThat(grown.weeklyMinutes).isGreaterThan(120)
        assertThat(held.weeklyMinutes).isEqualTo(120)
        assertThat(held.ruleIds).contains("R-START-02")
        assertThat(held.rationale).contains("dor em um ponto")
    }

    @Test
    fun `start progress repeats instead of advancing or graduating under pain`() {
        assertThat(
            StartToRunProgress.evaluate(3, plannedSessions = 3, completedSessions = 3, painToleranceTriggered = true),
        )
            .isEqualTo(StartToRunProgress.Advance(week = 3, graduated = false))
        assertThat(
            StartToRunProgress.evaluate(12, plannedSessions = 3, completedSessions = 3, painToleranceTriggered = true),
        )
            .isEqualTo(StartToRunProgress.Advance(week = 12, graduated = false))
        assertThat(StartToRunProgress.evaluate(3, plannedSessions = 3, completedSessions = 3))
            .isEqualTo(StartToRunProgress.Advance(week = 4, graduated = false))
    }

    private fun gate(
        pain: PainTolerance = PainTolerance.CLEAR,
        painLevel0to10: Int? = null,
        gaitAltered: Boolean? = null,
        painWorseNextDay: Boolean? = null,
        profile: AthleteProfile = profile(),
        readiness: ReadinessResult = readiness(),
    ): QualityEligibility = QualityGate.evaluate(
        plannedSession = plannedQuality(40),
        readiness = readiness,
        load = load(),
        recovery = null,
        profile = profile,
        date = monday,
        painTolerance = pain,
        painLevel0to10 = painLevel0to10,
        gaitAltered = gaitAltered,
        painWorseNextDay = painWorseNextDay,
    )

    private fun input(
        planned: PlannedSession?,
        painLevel0to10: Int? = null,
        gaitAltered: Boolean? = null,
        painWorseNextDay: Boolean? = null,
        heat: HeatSignal = HeatSignal.NONE,
        startToRunWeek: Int? = null,
        sessionStatus: SessionStatus? = null,
    ): DailyPrescriptionInput {
        val level = PainToleranceEvaluator.evaluate(painLevel0to10, gaitAltered, painWorseNextDay)
        return DailyPrescriptionInput(
            date = monday,
            profile = profile(),
            readiness = readiness(),
            load = load(),
            heatSignal = heat,
            plannedSession = planned,
            plannedSessionId = planned?.let { "plan-$monday" },
            sessionStatus = sessionStatus,
            startToRunWeek = startToRunWeek,
            painTolerance = level,
            painLevel0to10 = painLevel0to10,
            gaitAltered = gaitAltered,
            painWorseNextDay = painWorseNextDay,
        )
    }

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

    private fun readiness(
        flags: Set<ReadinessFlag> = emptySet(),
        components: Map<ReadinessComponent, Int> = mapOf(ReadinessComponent.SUBJECTIVE to 80),
    ) = ReadinessResult(
        score = 80,
        level = ReadinessLevel.GREEN,
        confidence = DataConfidence.HIGH,
        components = components,
        missing = ReadinessComponent.entries.toSet() - components.keys,
        flags = flags,
    )

    private fun profile(
        experience: Experience = Experience.INTERMEDIATE,
        availability: Map<DayOfWeek, Int> = mapOf(
            DayOfWeek.MONDAY to 40,
            DayOfWeek.WEDNESDAY to 40,
            DayOfWeek.FRIDAY to 40,
            DayOfWeek.SUNDAY to 90,
        ),
    ) = AthleteProfile(
        id = "athlete-1",
        birthDate = LocalDate.of(1988, 1, 1),
        sex = Sex.MALE,
        restingHeartRate = 58,
        maxHeartRateObserved = 187,
        lactateThresholdHeartRate = 180,
        thresholdPace = Pace.fromSecondsPerKm(360),
        experience = experience,
        timezone = "America/Sao_Paulo",
        weeklyAvailability = WeeklyAvailability(availability),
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

    private fun volumeReference(weekStart: LocalDate, strongMinutes: Int) = VolumeReference(
        weekStart = weekStart,
        plannedMinutes = strongMinutes,
        executedMinutes = strongMinutes,
        strongMinutes = strongMinutes,
        strongSessions = 4,
        plannedSessions = 4,
        createdOn = weekStart,
        specialWeek = false,
    )

    private fun completedWeek(weekStart: LocalDate, minutes: Int): WeeklyPlan {
        val sessionsPerWeek = 4
        val base = minutes / sessionsPerWeek
        val remainder = minutes % sessionsPerWeek
        val sessions = (0 until sessionsPerWeek).map { index ->
            PlannedSession(
                date = weekStart.plusDays(index.toLong()),
                type = WorkoutType.EASY,
                title = "Fácil",
                durationMin = base + if (index < remainder) 1 else 0,
                rationale = "Base.",
                ruleIds = listOf("R-ZONE-01"),
                evidenceIds = listOf("EV-SEILER-2010"),
                status = SessionStatus.DONE,
                completionEvidence = CompletionEvidence.ACTIVITY,
                activityId = "previous-$index",
            )
        }
        return WeeklyPlan(
            weekStart = weekStart,
            sessions = sessions,
            weeklyMinutes = minutes,
            longRunMinutes = null,
            qualityCount = 0,
            rationale = "Semana anterior.",
            confidence = DataConfidence.MEDIUM,
            ruleIds = listOf("R-ZONE-01"),
            evidenceIds = listOf("EV-SEILER-2010"),
            createdOn = weekStart,
        )
    }
}
