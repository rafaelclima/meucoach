package com.meucoach.core.domain.replan

import com.meucoach.core.domain.load.LoadCoverage
import com.meucoach.core.domain.load.LoadSnapshot
import com.meucoach.core.domain.prescription.CompletedRace
import com.meucoach.core.domain.prescription.PlannedSession
import com.meucoach.core.domain.prescription.PrescriptionTargets
import com.meucoach.core.domain.prescription.QualityKind
import com.meucoach.core.domain.prescription.RacePlan
import com.meucoach.core.domain.prescription.RecoveryWindow
import com.meucoach.core.domain.prescription.SessionClosureReason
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
        assertThat(suggested.suggestion.rationale)
            .contains("quarta-feira (04/11)")
            .contains("terça-feira (03/11)")
            .contains("com a mesma duração")
            .doesNotContain(wednesday.toString())
            .doesNotContain(tuesday.toString())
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
    fun `move saturday to today outside availability keeps exact training`() {
        val availability = mapOf(
            DayOfWeek.MONDAY to 40,
            DayOfWeek.WEDNESDAY to 40,
            DayOfWeek.SATURDAY to 90,
        )
        val current = planOf(
            session(monday, WorkoutType.EASY, 40),
            session(wednesday, WorkoutType.EASY, 40),
            session(saturday, WorkoutType.QUALITY, 40, "Tempo"),
        )

        val result = planner.evaluate(
            input(
                current = current,
                today = friday,
                profile = profile(availability),
                intent = ReplanIntent(
                    sessionMove = SessionMove(saturday, friday, targetMinutes = 40),
                ),
            ),
        )

        val suggested = result as ReplanResult.Suggest
        assertThat(suggested.suggestion.causes).containsExactly(ReplanCause.DAY_MOVED)
        assertThat(suggested.suggestion.trigger).isEqualTo(ReplanTrigger.USER_REQUEST)
        val moved = suggested.candidate.sessions.single { it.date == friday }
        assertThat(moved.type).isEqualTo(WorkoutType.QUALITY)
        assertThat(moved.durationMin).isEqualTo(40)
        assertThat(moved.title).isEqualTo("Tempo")
        assertThat(moved.ruleIds).contains("R-PLAN-13")
        assertThat(suggested.candidate.sessions.none { it.date == saturday }).isTrue()
        assertThat(suggested.candidate.ruleIds).contains("R-PLAN-13")
        assertThat(suggested.candidate.weeklyMinutes).isEqualTo(current.weeklyMinutes)
        assertThat(suggested.candidate.qualityCount).isEqualTo(1)
    }

    @Test
    fun `move saturday to today outside availability requires the same minutes`() {
        val availability = mapOf(
            DayOfWeek.MONDAY to 40,
            DayOfWeek.WEDNESDAY to 40,
            DayOfWeek.SATURDAY to 90,
        )
        val current = planOf(
            session(monday, WorkoutType.EASY, 40),
            session(wednesday, WorkoutType.EASY, 40),
            session(saturday, WorkoutType.QUALITY, 40, "Tempo"),
        )

        val result = planner.evaluate(
            input(
                current = current,
                today = friday,
                profile = profile(availability),
                intent = ReplanIntent(sessionMove = SessionMove(saturday, friday)),
            ),
        ) as ReplanResult.NoChange

        assertThat(result.reason).contains("mesmos 40 min")
    }

    @Test
    fun `move to today replaces a planned rest row`() {
        val availability = mapOf(
            DayOfWeek.MONDAY to 40,
            DayOfWeek.WEDNESDAY to 40,
            DayOfWeek.FRIDAY to 40,
            DayOfWeek.SATURDAY to 90,
        )
        val current = planOf(
            session(monday, WorkoutType.EASY, 40),
            session(wednesday, WorkoutType.EASY, 40),
            session(friday, WorkoutType.REST, null, "Descanso"),
            session(saturday, WorkoutType.QUALITY, 40, "Tempo"),
        )

        val result = planner.evaluate(
            input(
                current = current,
                today = friday,
                profile = profile(availability),
                intent = ReplanIntent(sessionMove = SessionMove(saturday, friday)),
            ),
        )

        val suggested = result as ReplanResult.Suggest
        val fridaySessions = suggested.candidate.sessions.filter { it.date == friday }
        assertThat(fridaySessions).hasSize(1)
        assertThat(fridaySessions.single().type).isEqualTo(WorkoutType.QUALITY)
        assertThat(fridaySessions.single().durationMin).isEqualTo(40)
        assertThat(suggested.candidate.weeklyMinutes).isEqualTo(current.weeklyMinutes)
    }

    @Test
    fun `move to today rejects a trainable planned session`() {
        val availability = mapOf(
            DayOfWeek.MONDAY to 40,
            DayOfWeek.WEDNESDAY to 40,
            DayOfWeek.FRIDAY to 60,
            DayOfWeek.SATURDAY to 90,
        )
        val current = planOf(
            session(monday, WorkoutType.EASY, 40),
            session(wednesday, WorkoutType.EASY, 40),
            session(friday, WorkoutType.EASY, 30),
            session(saturday, WorkoutType.QUALITY, 40, "Tempo"),
        )

        val result = planner.evaluate(
            input(
                current = current,
                today = friday,
                profile = profile(availability),
                intent = ReplanIntent(sessionMove = SessionMove(saturday, friday)),
            ),
        ) as ReplanResult.NoChange

        assertThat(result.reason).contains("já tem um treino planejado")
        assertThat(result.reason).contains("Trocar")
    }

    @Test
    fun `move to today rejects a done or closed day`() {
        val availability = mapOf(
            DayOfWeek.MONDAY to 40,
            DayOfWeek.WEDNESDAY to 40,
            DayOfWeek.FRIDAY to 60,
            DayOfWeek.SATURDAY to 90,
        )
        val done = session(friday, WorkoutType.EASY, 30).copy(
            status = SessionStatus.DONE,
            completionEvidence = CompletionEvidence.ACTIVITY,
            executionId = "execution-1",
            activityId = "activity-1",
        )
        val closed = session(friday, WorkoutType.EASY, 30).copy(
            status = SessionStatus.CLOSED,
            closureReason = SessionClosureReason.USER_SKIPPED,
        )
        val base = planOf(
            session(monday, WorkoutType.EASY, 40),
            session(wednesday, WorkoutType.EASY, 40),
            session(saturday, WorkoutType.QUALITY, 40, "Tempo"),
        )

        val doneResult = planner.evaluate(
            input(
                current = base.copy(sessions = base.sessions + done),
                today = friday,
                profile = profile(availability),
                intent = ReplanIntent(sessionMove = SessionMove(saturday, friday)),
            ),
        ) as ReplanResult.NoChange
        assertThat(doneResult.reason).contains("concluído ou encerrado")

        val closedResult = planner.evaluate(
            input(
                current = base.copy(sessions = base.sessions + closed),
                today = friday,
                profile = profile(availability),
                intent = ReplanIntent(sessionMove = SessionMove(saturday, friday)),
            ),
        ) as ReplanResult.NoChange
        assertThat(closedResult.reason).contains("concluído ou encerrado")
    }

    @Test
    fun `move to today rejects red readiness and illness`() {
        val availability = mapOf(
            DayOfWeek.MONDAY to 40,
            DayOfWeek.WEDNESDAY to 40,
            DayOfWeek.SATURDAY to 90,
        )
        val current = planOf(
            session(monday, WorkoutType.EASY, 40),
            session(wednesday, WorkoutType.EASY, 40),
            session(saturday, WorkoutType.QUALITY, 40, "Tempo"),
        )
        val move = ReplanIntent(sessionMove = SessionMove(saturday, friday, targetMinutes = 40))

        val red = planner.evaluate(
            input(
                current = current,
                today = friday,
                profile = profile(availability),
                intent = move,
                readiness = readiness().copy(level = ReadinessLevel.RED),
            ),
        ) as ReplanResult.NoChange
        assertThat(red.reason).contains("prontidão")

        val ill = planner.evaluate(
            input(
                current = current,
                today = friday,
                profile = profile(availability),
                intent = move,
                readiness = readiness().copy(flags = setOf(ReadinessFlag.ILLNESS_OR_INJURY)),
            ),
        ) as ReplanResult.NoChange
        assertThat(ill.reason).contains("doença ou lesão")
    }

    @Test
    fun `move to today allows amber readiness because the day gate still applies`() {
        val availability = mapOf(
            DayOfWeek.MONDAY to 40,
            DayOfWeek.WEDNESDAY to 40,
            DayOfWeek.SATURDAY to 90,
        )
        val current = planOf(
            session(monday, WorkoutType.EASY, 40),
            session(wednesday, WorkoutType.EASY, 40),
            session(saturday, WorkoutType.QUALITY, 40, "Tempo"),
        )

        val result = planner.evaluate(
            input(
                current = current,
                today = friday,
                profile = profile(availability),
                intent = ReplanIntent(
                    sessionMove = SessionMove(saturday, friday, targetMinutes = 40),
                ),
                readiness = readiness().copy(
                    level = ReadinessLevel.AMBER,
                    flags = setOf(ReadinessFlag.NO_QUALITY),
                ),
            ),
        )

        assertThat(result).isInstanceOf(ReplanResult.Suggest::class.java)
    }

    @Test
    fun `move to today rejects race day, race week quality and recovery`() {
        val availability = mapOf(
            DayOfWeek.MONDAY to 40,
            DayOfWeek.WEDNESDAY to 40,
            DayOfWeek.SATURDAY to 90,
        )
        val current = planOf(
            session(monday, WorkoutType.EASY, 40),
            session(wednesday, WorkoutType.EASY, 40),
            session(saturday, WorkoutType.QUALITY, 40, "Tempo"),
        )
        val move = ReplanIntent(sessionMove = SessionMove(saturday, friday, targetMinutes = 40))

        val raceDay = planner.evaluate(
            input(
                current = current,
                today = friday,
                profile = profile(availability),
                intent = move,
                race = RacePlan("race-1", RaceDistance.FIVE_K, friday),
            ),
        ) as ReplanResult.NoChange
        assertThat(raceDay.reason).contains("prova")

        val raceWeek = planner.evaluate(
            input(
                current = current,
                today = friday,
                profile = profile(availability),
                intent = move,
                race = RacePlan("race-1", RaceDistance.FIVE_K, sunday),
            ),
        ) as ReplanResult.NoChange
        assertThat(raceWeek.reason).contains("treino forte")

        val recovery = planner.evaluate(
            input(
                current = current,
                today = friday,
                profile = profile(availability),
                intent = move,
                recovery = RecoveryWindow(
                    CompletedRace("race-1", RaceDistance.FIVE_K, thursday),
                ),
            ),
        ) as ReplanResult.NoChange
        assertThat(recovery.reason).contains("Recuperação")
    }

    @Test
    fun `move rejects a long run inside the race week`() {
        val availability = mapOf(DayOfWeek.THURSDAY to 40, DayOfWeek.FRIDAY to 40)
        val current = planOf(
            session(thursday, WorkoutType.LONG, 40, "Longão"),
            session(friday, WorkoutType.EASY, 40),
        )

        val result = planner.evaluate(
            input(
                current = current,
                today = monday,
                profile = profile(availability),
                intent = ReplanIntent(sessionMove = SessionMove(thursday, friday)),
                race = RacePlan("race-1", RaceDistance.FIVE_K, sunday),
                eventDates = setOf(sunday),
            ),
        ) as ReplanResult.NoChange
        assertThat(result.reason).contains("longão")
    }

    @Test
    fun `move rejects a micro-dose in the final forty eight hours`() {
        val availability = mapOf(DayOfWeek.THURSDAY to 40, DayOfWeek.FRIDAY to 40)
        val current = planOf(
            session(thursday, WorkoutType.QUALITY, 25, "Acelerações curtas").copy(
                qualityKind = QualityKind.STRIDES_ONLY,
            ),
            session(friday, WorkoutType.EASY, 25),
        )

        val result = planner.evaluate(
            input(
                current = current,
                today = monday,
                profile = profile(availability),
                intent = ReplanIntent(sessionMove = SessionMove(thursday, friday)),
                race = RacePlan("race-1", RaceDistance.FIVE_K, sunday),
                eventDates = setOf(sunday),
            ),
        ) as ReplanResult.NoChange
        assertThat(result.reason).contains("treino forte")
    }

    @Test
    fun `move rejects a non shakeout session on the race eve`() {
        val availability = mapOf(DayOfWeek.THURSDAY to 40, DayOfWeek.SATURDAY to 40)
        val current = planOf(
            session(thursday, WorkoutType.EASY, 40),
            session(saturday, WorkoutType.EASY, 25),
        )

        val result = planner.evaluate(
            input(
                current = current,
                today = monday,
                profile = profile(availability),
                intent = ReplanIntent(sessionMove = SessionMove(thursday, saturday)),
                race = RacePlan("race-1", RaceDistance.FIVE_K, sunday),
                eventDates = setOf(sunday),
            ),
        ) as ReplanResult.NoChange
        assertThat(result.reason).contains("Véspera da prova")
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
        readiness: ReadinessResult = readiness(),
        race: RacePlan? = null,
        recovery: RecoveryWindow? = null,
        eventDates: Set<LocalDate> = emptySet(),
    ) = ReplanInput(
        currentPlan = current,
        currentVersion = 1,
        trigger = ReplanTrigger.USER_REQUEST,
        profile = profile,
        readiness = readiness,
        load = knownLoad(),
        today = today,
        intent = intent,
        race = race,
        recovery = recovery,
        eventDates = eventDates,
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

    private fun session(date: LocalDate, type: WorkoutType, durationMin: Int?, title: String = "Rodagem") =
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
