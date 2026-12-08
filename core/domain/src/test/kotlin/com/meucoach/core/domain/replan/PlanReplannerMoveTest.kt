package com.meucoach.core.domain.replan

import com.meucoach.core.domain.load.LoadCoverage
import com.meucoach.core.domain.load.LoadSnapshot
import com.meucoach.core.domain.prescription.PlannedSession
import com.meucoach.core.domain.prescription.PrescriptionTargets
import com.meucoach.core.domain.prescription.RacePlan
import com.meucoach.core.domain.prescription.RecoveryWindow
import com.meucoach.core.domain.prescription.SessionStatus
import com.meucoach.core.domain.prescription.TargetKind
import com.meucoach.core.domain.prescription.VolumeReference
import com.meucoach.core.domain.prescription.WeeklyPlan
import com.meucoach.core.domain.prescription.WorkoutType
import com.meucoach.core.domain.readiness.ReadinessComponent
import com.meucoach.core.domain.readiness.ReadinessFlag
import com.meucoach.core.domain.readiness.ReadinessResult
import com.meucoach.core.model.AthleteProfile
import com.meucoach.core.model.CompletionEvidence
import com.meucoach.core.model.DataConfidence
import com.meucoach.core.model.Experience
import com.meucoach.core.model.Pace
import com.meucoach.core.model.RaceDistance
import com.meucoach.core.model.ReadinessLevel
import com.meucoach.core.model.Sex
import com.meucoach.core.model.WeeklyAvailability
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.Test
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate

class PlanReplannerMoveTest {
    private val planner = PlanReplanner()
    private val monday = LocalDate.of(2026, 11, 2)
    private val tuesday = monday.plusDays(1)
    private val wednesday = monday.plusDays(2)
    private val thursday = monday.plusDays(3)
    private val friday = monday.plusDays(4)
    private val saturday = monday.plusDays(5)
    private val sunday = monday.plusDays(6)

    @Test
    fun `session move intent is explicit and stable in canonical`() {
        val move = SessionMove(fromDate = wednesday, toDate = tuesday, targetMinutes = 40)
        val intent = ReplanIntent(sessionMove = move)

        assertThat(intent.isEmpty).isFalse()
        assertThat(intent.canonical).contains("sessionMove=from=$wednesday;to=$tuesday;minutes=40")
        assertThat(ReplanIntent().canonical).contains("sessionMove=null")
    }

    @Test
    fun `session move rejects same day and bad minutes`() {
        assertThatThrownBy { SessionMove(wednesday, wednesday) }
        assertThatThrownBy { SessionMove(wednesday, tuesday, targetMinutes = 0) }
        assertThatThrownBy { SessionMove(wednesday, tuesday, targetMinutes = 1_441) }
    }

    @Test
    fun `move wednesday quality to outside tuesday keeps exact training`() {
        val availability = mapOf(
            DayOfWeek.MONDAY to 40,
            DayOfWeek.WEDNESDAY to 40,
            DayOfWeek.FRIDAY to 40,
            DayOfWeek.SATURDAY to 90,
        )
        val current = planOf(
            session(monday, WorkoutType.EASY, 40),
            session(wednesday, WorkoutType.QUALITY, 40, "Tempo"),
            session(friday, WorkoutType.EASY, 40),
            session(saturday, WorkoutType.LONG, 60),
        )

        val result = planner.evaluate(
            input(
                current = current,
                today = monday,
                profile = profile(availability),
                intent = ReplanIntent(sessionMove = SessionMove(wednesday, tuesday, targetMinutes = 40)),
            ),
        )

        val suggested = result as ReplanResult.Suggest
        assertThat(suggested.suggestion.causes).containsExactly(ReplanCause.DAY_MOVED)
        assertThat(suggested.suggestion.trigger).isEqualTo(ReplanTrigger.USER_REQUEST)
        assertThat(suggested.suggestion.rationale).contains(wednesday.toString())
        assertThat(suggested.suggestion.rationale).contains(tuesday.toString())
        assertThat(suggested.suggestion.rationale).contains("mesmo tempo")
        val moved = suggested.candidate.sessions.first { it.date == tuesday }
        assertThat(moved.type).isEqualTo(WorkoutType.QUALITY)
        assertThat(moved.durationMin).isEqualTo(40)
        assertThat(moved.title).isEqualTo("Tempo")
        assertThat(moved.ruleIds).contains("R-PLAN-13")
        assertThat(suggested.candidate.sessions.none { it.date == wednesday }).isTrue()
        assertThat(suggested.candidate.ruleIds).contains("R-PLAN-13")
        assertThat(suggested.candidate.sessions.sumOf { it.durationMin ?: 0 })
            .isEqualTo(current.sessions.sumOf { it.durationMin ?: 0 })
    }

    @Test
    fun `move inside routine validates exact fit`() {
        val availability = mapOf(
            DayOfWeek.MONDAY to 40,
            DayOfWeek.WEDNESDAY to 40,
            DayOfWeek.THURSDAY to 30,
            DayOfWeek.SATURDAY to 90,
        )
        val current = planOf(
            session(monday, WorkoutType.EASY, 40),
            session(wednesday, WorkoutType.QUALITY, 40),
            session(thursday, WorkoutType.EASY, 30),
            session(saturday, WorkoutType.LONG, 60),
        )

        val short = planner.evaluate(
            input(
                current = current,
                today = monday,
                profile = profile(availability),
                intent = ReplanIntent(sessionMove = SessionMove(wednesday, thursday)),
            ),
        ) as ReplanResult.NoChange
        assertThat(short.reason).contains("30 min").contains("40 min")
    }

    @Test
    fun `move outside routine requires same minutes`() {
        val availability = mapOf(
            DayOfWeek.MONDAY to 40,
            DayOfWeek.WEDNESDAY to 40,
            DayOfWeek.SATURDAY to 90,
        )
        val current = planOf(
            session(monday, WorkoutType.EASY, 40),
            session(wednesday, WorkoutType.QUALITY, 40),
            session(saturday, WorkoutType.LONG, 60),
        )

        val missing = planner.evaluate(
            input(
                current = current,
                today = monday,
                profile = profile(availability),
                intent = ReplanIntent(sessionMove = SessionMove(wednesday, tuesday)),
            ),
        ) as ReplanResult.NoChange
        assertThat(missing.reason).contains("mesmos 40 min")

        val mismatch = planner.evaluate(
            input(
                current = current,
                today = monday,
                profile = profile(availability),
                intent = ReplanIntent(sessionMove = SessionMove(wednesday, tuesday, targetMinutes = 30)),
            ),
        ) as ReplanResult.NoChange
        assertThat(mismatch.reason).contains("mesmos 40 min")
    }

    @Test
    fun `move rejects today past and protected days`() {
        val availability = mapOf(
            DayOfWeek.MONDAY to 40,
            DayOfWeek.WEDNESDAY to 40,
            DayOfWeek.FRIDAY to 40,
        )
        val current = planOf(
            session(monday, WorkoutType.EASY, 40),
            session(wednesday, WorkoutType.EASY, 40),
            session(friday, WorkoutType.EASY, 40),
        )

        val past = planner.evaluate(
            input(
                current = current,
                today = wednesday,
                profile = profile(availability),
                intent = ReplanIntent(sessionMove = SessionMove(monday, friday, targetMinutes = 40)),
            ),
        ) as ReplanResult.NoChange
        assertThat(past.reason).contains("futuros")

        val today = planner.evaluate(
            input(
                current = current,
                today = wednesday,
                profile = profile(availability),
                intent = ReplanIntent(sessionMove = SessionMove(wednesday, friday)),
            ),
        ) as ReplanResult.NoChange
        assertThat(today.reason).contains("futuros")
    }

    @Test
    fun `move rejects combination with another intent`() {
        val availability = mapOf(
            DayOfWeek.MONDAY to 40,
            DayOfWeek.WEDNESDAY to 40,
            DayOfWeek.FRIDAY to 40,
        )
        val current = planOf(
            session(monday, WorkoutType.EASY, 40),
            session(wednesday, WorkoutType.EASY, 40),
            session(friday, WorkoutType.EASY, 40),
        )

        val result = planner.evaluate(
            input(
                current = current,
                today = monday,
                profile = profile(availability),
                intent = ReplanIntent(
                    sessionMove = SessionMove(wednesday, friday),
                    temporaryAvailability = listOf(TemporaryAvailability(friday, 20)),
                ),
            ),
        ) as ReplanResult.NoChange
        assertThat(result.reason).contains("um ajuste por vez")
    }

    @Test
    fun `move quality next to long is refused`() {
        val availability = mapOf(
            DayOfWeek.MONDAY to 40,
            DayOfWeek.WEDNESDAY to 40,
            DayOfWeek.FRIDAY to 40,
            DayOfWeek.SATURDAY to 90,
            DayOfWeek.SUNDAY to 60,
        )
        val current = planOf(
            session(monday, WorkoutType.EASY, 40),
            session(wednesday, WorkoutType.QUALITY, 40),
            session(saturday, WorkoutType.LONG, 60),
        )

        val result = planner.evaluate(
            input(
                current = current,
                today = monday,
                profile = profile(availability),
                intent = ReplanIntent(sessionMove = SessionMove(wednesday, sunday, targetMinutes = 40)),
            ),
        ) as ReplanResult.NoChange
        assertThat(result.reason).contains("longão")
    }

    @Test
    fun `move inputs hash changes with destination`() {
        val availability = mapOf(
            DayOfWeek.MONDAY to 40,
            DayOfWeek.WEDNESDAY to 40,
            DayOfWeek.FRIDAY to 40,
        )
        val current = planOf(
            session(monday, WorkoutType.EASY, 40),
            session(wednesday, WorkoutType.EASY, 40),
            session(friday, WorkoutType.EASY, 40),
        )
        val base = input(current = current, today = monday, profile = profile(availability))
        val toFriday = base.copy(intent = ReplanIntent(sessionMove = SessionMove(monday.plusDays(2), friday)))
        val toTuesday = base.copy(
            intent = ReplanIntent(sessionMove = SessionMove(monday.plusDays(2), tuesday, targetMinutes = 40)),
        )

        assertThat(PlanReplanner.inputsHash(base)).isNotEqualTo(PlanReplanner.inputsHash(toFriday))
        assertThat(PlanReplanner.inputsHash(toFriday)).isNotEqualTo(PlanReplanner.inputsHash(toTuesday))
    }

    private fun input(
        current: WeeklyPlan,
        today: LocalDate,
        profile: AthleteProfile = profile(defaultAvailability()),
        intent: ReplanIntent = ReplanIntent(),
    ) = ReplanInput(
        currentPlan = current,
        currentVersion = 1,
        trigger = ReplanTrigger.USER_REQUEST,
        profile = profile,
        readiness = readiness(),
        load = knownLoad(),
        today = today,
        intent = intent,
    )

    private fun planOf(vararg sessions: PlannedSession, createdOn: LocalDate = monday) = WeeklyPlan(
        weekStart = monday,
        sessions = sessions.toList().sortedBy { it.date },
        weeklyMinutes = sessions.sumOf { it.durationMin ?: 0 },
        longRunMinutes = sessions.firstOrNull { it.type == WorkoutType.LONG }?.durationMin,
        qualityCount = sessions.count { it.type == WorkoutType.QUALITY },
        rationale = "Plano vigente da semana.",
        confidence = DataConfidence.MEDIUM,
        ruleIds = listOf("R-PLAN-02", "R-PLAN-03"),
        evidenceIds = listOf("EV-SEILER-2010"),
        createdOn = createdOn,
    )

    private fun session(date: LocalDate, type: WorkoutType, durationMin: Int, title: String = "Rodagem") =
        PlannedSession(
            date = date,
            type = type,
            title = title,
            durationMin = durationMin,
            rationale = "Conteúdo da sessão.",
            ruleIds = listOf("R-PLAN-02"),
            evidenceIds = listOf("EV-SEILER-2010"),
            targets = PrescriptionTargets(primary = TargetKind.RPE),
        )

    private fun defaultAvailability(): Map<DayOfWeek, Int> = mapOf(
        DayOfWeek.MONDAY to 40,
        DayOfWeek.WEDNESDAY to 40,
        DayOfWeek.FRIDAY to 40,
    )

    private fun profile(availability: Map<DayOfWeek, Int>) = AthleteProfile(
        id = "athlete-1",
        birthDate = LocalDate.of(1988, 1, 1),
        sex = Sex.MALE,
        experience = Experience.INTERMEDIATE,
        timezone = "America/Sao_Paulo",
        weeklyAvailability = WeeklyAvailability(availability),
    )

    private fun readiness() = ReadinessResult(
        score = 80,
        level = ReadinessLevel.GREEN,
        confidence = DataConfidence.HIGH,
        components = mapOf(ReadinessComponent.SUBJECTIVE to 80),
        missing = emptySet(),
        flags = emptySet<ReadinessFlag>(),
    )

    private fun knownLoad() = LoadSnapshot(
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
            lastActivityAt = Instant.parse("2026-10-30T10:00:00Z"),
            sourceFresh = true,
        ),
        strain = 400.0,
    )
}
