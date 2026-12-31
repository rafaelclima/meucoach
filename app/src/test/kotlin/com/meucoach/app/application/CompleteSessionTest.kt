package com.meucoach.app.application

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.meucoach.core.data.db.MeuCoachDatabase
import com.meucoach.core.data.repository.ActivityRepository
import com.meucoach.core.data.repository.DailyPrescriptionRepository
import com.meucoach.core.data.repository.NewRaceEvent
import com.meucoach.core.data.repository.RaceEventRepository
import com.meucoach.core.data.repository.SessionExecutionRepository
import com.meucoach.core.data.repository.TrainingPlanRepository
import com.meucoach.core.domain.prescription.DailyPrescription
import com.meucoach.core.domain.prescription.PlannedSession
import com.meucoach.core.domain.prescription.PrescriptionAdjustment
import com.meucoach.core.domain.prescription.PrescriptionTargets
import com.meucoach.core.domain.prescription.SessionClosureReason
import com.meucoach.core.domain.prescription.SessionStatus
import com.meucoach.core.domain.prescription.TargetKind
import com.meucoach.core.domain.prescription.WeeklyPlan
import com.meucoach.core.domain.prescription.WorkoutType
import com.meucoach.core.model.ActivitySource
import com.meucoach.core.model.CompletionEvidence
import com.meucoach.core.model.DataConfidence
import com.meucoach.core.model.ExecutionPause
import com.meucoach.core.model.ExecutionSource
import com.meucoach.core.model.ImportedActivity
import com.meucoach.core.model.Pace
import com.meucoach.core.model.RaceDistance
import com.meucoach.core.model.Sport
import kotlinx.coroutines.runBlocking
import org.assertj.core.api.Assertions.assertThat
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class CompleteSessionTest {
    private lateinit var database: MeuCoachDatabase
    private lateinit var plans: TrainingPlanRepository
    private lateinit var activities: ActivityRepository
    private lateinit var executions: SessionExecutionRepository
    private lateinit var prescriptions: DailyPrescriptionRepository
    private lateinit var useCase: CompleteSession
    private val clock = Clock.fixed(Instant.parse("2026-11-04T13:00:00Z"), ZoneOffset.UTC)
    private val today = LocalDate.of(2026, 11, 4)
    private val monday = LocalDate.of(2026, 11, 2)
    private val zone = ZoneId.of("America/Sao_Paulo")

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database =
            Room
                .inMemoryDatabaseBuilder(context, MeuCoachDatabase::class.java)
                .allowMainThreadQueries()
                .build()
        plans = TrainingPlanRepository(database, clock)
        activities = ActivityRepository(
            database = database,
            clock = clock,
            zoneId = zone,
            idGenerator = { "activity-1" },
        )
        executions = SessionExecutionRepository(database, clock)
        prescriptions = DailyPrescriptionRepository(database, clock)
        useCase = CompleteSession(
            plans,
            activities,
            executions,
            RaceEventRepository(database, clock),
            prescriptions,
        )
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun `rejects completing a legacy session on a race day`(): Unit = runBlocking {
        plans.saveWeek(plan())
        RaceEventRepository(database, clock).create(NewRaceEvent(RaceDistance.TEN_K, today))

        val result = useCase(
            request(
                evidence = CompletionEvidence.ACTIVITY,
                activityId = "activity-1",
            ),
        )

        assertThat(result).isInstanceOf(CompleteSessionResult.Rejected::class.java)
        assertThat((result as CompleteSessionResult.Rejected).message).contains("prova")
        assertThat(session(today).status).isEqualTo(SessionStatus.PLANNED)
    }

    @Test
    fun `a done session can only be created with evidence`(): Unit = runBlocking {
        plans.saveWeek(plan())

        val guided = useCase(request(evidence = CompletionEvidence.GUIDED))
        val legacy = useCase(request(evidence = CompletionEvidence.LEGACY_UNVERIFIED))

        assertThat(guided).isInstanceOf(CompleteSessionResult.Rejected::class.java)
        assertThat(legacy).isInstanceOf(CompleteSessionResult.Rejected::class.java)
        assertThat(session(today).status).isEqualTo(SessionStatus.PLANNED)
    }

    @Test
    fun `links an imported run and marks the session verified`(): Unit = runBlocking {
        plans.saveWeek(plan())
        activities.saveImportedActivity(activity())

        val result = useCase(
            request(
                evidence = CompletionEvidence.ACTIVITY,
                activityId = "activity-1",
            ),
        )

        assertThat(result).isInstanceOf(CompleteSessionResult.Completed::class.java)
        val stored = session(today)
        assertThat(stored.status).isEqualTo(SessionStatus.DONE)
        assertThat(stored.completionEvidence).isEqualTo(CompletionEvidence.ACTIVITY)
        assertThat(stored.activityId).isEqualTo("activity-1")
        assertThat(stored.executionId).isNotNull()
    }

    @Test
    fun `manual completion requires duration and RPE`(): Unit = runBlocking {
        plans.saveWeek(plan())

        val invalid = useCase(
            request(evidence = CompletionEvidence.MANUAL, durationMin = 0, rpe = 11),
        )
        assertThat(invalid).isInstanceOf(CompleteSessionResult.Rejected::class.java)
        assertThat(session(today).status).isEqualTo(SessionStatus.PLANNED)

        val valid = useCase(
            request(evidence = CompletionEvidence.MANUAL, durationMin = 30, rpe = 6),
        )
        assertThat(valid).isInstanceOf(CompleteSessionResult.Completed::class.java)
        assertThat((valid as CompleteSessionResult.Completed).warning)
            .contains("não entra em volume")
        assertThat(session(today).completionEvidence).isEqualTo(CompletionEvidence.MANUAL)
        assertThat(session(today).activityId).isNull()
    }

    @Test
    fun `rest or illness closes the day and blocks completion`(): Unit = runBlocking {
        plans.saveWeek(plan())

        val rest = useCase(
            request(
                evidence = CompletionEvidence.MANUAL,
                durationMin = 30,
                rpe = 5,
                prescription = restPrescription(),
            ),
        )

        assertThat(rest).isInstanceOf(CompleteSessionResult.Closed::class.java)
        assertThat((rest as CompleteSessionResult.Closed).reason)
            .isEqualTo(SessionClosureReason.REST_PRESCRIBED)
        val stored = session(today)
        assertThat(stored.status).isEqualTo(SessionStatus.CLOSED)
        assertThat(stored.closureReason).isEqualTo(SessionClosureReason.REST_PRESCRIBED)
    }

    @Test
    fun `illness closes the day with its own reason`(): Unit = runBlocking {
        plans.saveWeek(plan())

        val result = useCase(
            request(
                evidence = CompletionEvidence.MANUAL,
                durationMin = 30,
                rpe = 5,
                illnessOrInjury = true,
            ),
        )

        assertThat(result).isInstanceOf(CompleteSessionResult.Closed::class.java)
        assertThat((result as CompleteSessionResult.Closed).reason)
            .isEqualTo(SessionClosureReason.ILLNESS_OR_INJURY)
        assertThat(session(today).closureReason).isEqualTo(SessionClosureReason.ILLNESS_OR_INJURY)
    }

    @Test
    fun `future sessions are blocked and yesterday is allowed with a warning`(): Unit = runBlocking {
        val yesterday = today.minusDays(1)
        val tomorrow = today.plusDays(1)
        plans.saveWeek(
            plan().copy(sessions = listOf(session(yesterday), session(today), session(tomorrow))),
        )

        val future = useCase(
            request(
                evidence = CompletionEvidence.MANUAL,
                durationMin = 30,
                rpe = 5,
                date = tomorrow,
            ),
        )
        assertThat(future).isInstanceOf(CompleteSessionResult.Rejected::class.java)

        val past = useCase(
            request(
                evidence = CompletionEvidence.MANUAL,
                durationMin = 30,
                rpe = 5,
                date = yesterday,
            ),
        )
        assertThat(past).isInstanceOf(CompleteSessionResult.Completed::class.java)
        assertThat((past as CompleteSessionResult.Completed).warning)
            .contains("Você está concluindo o treino")
    }

    @Test
    fun `links an imported run with the optional perceived effort`(): Unit = runBlocking {
        plans.saveWeek(plan())
        activities.saveImportedActivity(activity())

        val result = useCase(
            request(
                evidence = CompletionEvidence.ACTIVITY,
                activityId = "activity-1",
                rpe = 7,
            ),
        )

        assertThat(result).isInstanceOf(CompleteSessionResult.Completed::class.java)
        val execution = (result as CompleteSessionResult.Completed).execution
        assertThat(execution.rpe).isEqualTo(7)
        assertThat(execution.activityId).isEqualTo("activity-1")
    }

    @Test
    fun `an invalid perceived effort on a linked run is rejected`(): Unit = runBlocking {
        plans.saveWeek(plan())
        activities.saveImportedActivity(activity())

        val result = useCase(
            request(
                evidence = CompletionEvidence.ACTIVITY,
                activityId = "activity-1",
                rpe = 11,
            ),
        )

        assertThat(result).isInstanceOf(CompleteSessionResult.Rejected::class.java)
        assertThat((result as CompleteSessionResult.Rejected).message).contains("1 e 10")
        assertThat(session(today).status).isEqualTo(SessionStatus.PLANNED)
    }

    @Test
    fun `an activity already linked to another session is rejected`(): Unit = runBlocking {
        plans.saveWeek(
            plan().copy(sessions = listOf(session(today), session(today.plusDays(1)))),
        )
        activities.saveImportedActivity(activity())
        useCase(request(evidence = CompletionEvidence.ACTIVITY, activityId = "activity-1"))

        val second = useCase(
            request(
                evidence = CompletionEvidence.ACTIVITY,
                activityId = "activity-1",
            ),
        )

        assertThat(second).isInstanceOf(CompleteSessionResult.Rejected::class.java)
    }

    @Test
    fun `manual completion of a NO_PLAN suggestion records an orphan execution`(): Unit = runBlocking {
        plans.saveWeek(planWithoutToday())
        prescriptions.append(noPlanPrescription())

        val result = useCase(
            request(
                evidence = CompletionEvidence.MANUAL,
                durationMin = 35,
                rpe = 6,
                prescription = noPlanPrescription(),
            ),
        )

        assertThat(result).isInstanceOf(CompleteSessionResult.Completed::class.java)
        val execution = (result as CompleteSessionResult.Completed).execution
        assertThat(execution.plannedSessionId).isEqualTo("noplan-$today")
        assertThat(execution.source).isEqualTo(ExecutionSource.MANUAL)
        assertThat(execution.durationSec).isEqualTo(35 * 60)
        assertThat(execution.rpe).isEqualTo(6)
        assertThat(executions.getForSession("noplan-$today")).isNotNull()
        // O plano semanal fica intacto: nenhuma sessão foi inventada para hoje.
        assertThat(plans.getWeek(monday)?.sessions?.any { it.date == today }).isFalse()
    }

    @Test
    fun `manual completion without a NO_PLAN prescription is still rejected`(): Unit = runBlocking {
        plans.saveWeek(planWithoutToday())

        val without = useCase(
            request(evidence = CompletionEvidence.MANUAL, durationMin = 30, rpe = 5),
        )
        assertThat(without).isInstanceOf(CompleteSessionResult.Rejected::class.java)
        assertThat((without as CompleteSessionResult.Rejected).message)
            .isEqualTo("Não há treino planejado para este dia.")

        prescriptions.append(restPrescription())
        val rest = useCase(
            request(
                evidence = CompletionEvidence.MANUAL,
                durationMin = 30,
                rpe = 5,
                prescription = restPrescription(),
            ),
        )
        assertThat(rest).isInstanceOf(CompleteSessionResult.Rejected::class.java)
        assertThat((rest as CompleteSessionResult.Rejected).message)
            .isEqualTo("Não há treino planejado para este dia.")
    }

    @Test
    fun `activity completion on a NO_PLAN day still requires a planned session`(): Unit = runBlocking {
        plans.saveWeek(planWithoutToday())
        prescriptions.append(noPlanPrescription())
        activities.saveImportedActivity(activity())

        val result = useCase(
            request(
                evidence = CompletionEvidence.ACTIVITY,
                activityId = "activity-1",
                prescription = noPlanPrescription(),
            ),
        )

        assertThat(result).isInstanceOf(CompleteSessionResult.Rejected::class.java)
        assertThat((result as CompleteSessionResult.Rejected).message)
            .isEqualTo("Não há treino planejado para este dia.")
        assertThat(executions.getForSession("noplan-$today")).isNull()
    }

    @Test
    fun `guided completion records the planned session with start pauses and RPE`(): Unit = runBlocking {
        plans.saveWeek(plan())
        val before = session(today)
        val pause = ExecutionPause(
            Instant.parse("2026-11-04T10:10:00Z"),
            Instant.parse("2026-11-04T10:15:00Z"),
        )

        val result = useCase(
            request(
                evidence = CompletionEvidence.GUIDED,
                rpe = 6,
                guidedStartedAt = Instant.parse("2026-11-04T10:00:00Z"),
                guidedEndedAt = Instant.parse("2026-11-04T10:35:00Z"),
                guidedPauses = listOf(pause),
            ),
        )

        assertThat(result).isInstanceOf(CompleteSessionResult.Completed::class.java)
        val execution = (result as CompleteSessionResult.Completed).execution
        assertThat(execution.source).isEqualTo(ExecutionSource.GUIDED)
        assertThat(execution.plannedSessionId).isEqualTo("2026-11-02-2026-11-04")
        assertThat(execution.activityId).isNull()
        assertThat(execution.distanceM).isNull()
        assertThat(execution.startedAt).isEqualTo(Instant.parse("2026-11-04T10:00:00Z"))
        assertThat(execution.endedAt).isEqualTo(Instant.parse("2026-11-04T10:35:00Z"))
        assertThat(execution.pauses).containsExactly(pause)
        assertThat(execution.durationSec).isEqualTo(1_800)
        assertThat(execution.rpe).isEqualTo(6)
        assertThat(executions.getForSession("2026-11-02-2026-11-04")?.id).isEqualTo(execution.id)

        val stored = session(today)
        assertThat(stored.status).isEqualTo(SessionStatus.DONE)
        assertThat(stored.completionEvidence).isEqualTo(CompletionEvidence.GUIDED)
        assertThat(stored.activityId).isNull()
        assertThat(stored.executionId).isEqualTo(execution.id)
        // O plano só muda em status/evidência: a prescrição permanece a mesma.
        assertThat(stored.date).isEqualTo(before.date)
        assertThat(stored.type).isEqualTo(before.type)
        assertThat(stored.title).isEqualTo(before.title)
        assertThat(stored.durationMin).isEqualTo(before.durationMin)
        assertThat(stored.rationale).isEqualTo(before.rationale)
        assertThat(stored.ruleIds).isEqualTo(before.ruleIds)
        assertThat(stored.evidenceIds).isEqualTo(before.evidenceIds)
    }

    @Test
    fun `guided completion of yesterday carries the same date warning as the other paths`(): Unit = runBlocking {
        val yesterday = today.minusDays(1)
        plans.saveWeek(plan().copy(sessions = listOf(session(yesterday), session(today))))

        val result = useCase(
            request(
                evidence = CompletionEvidence.GUIDED,
                rpe = 5,
                date = yesterday,
                guidedStartedAt = Instant.parse("2026-11-03T10:00:00Z"),
                guidedEndedAt = Instant.parse("2026-11-03T10:30:00Z"),
            ),
        )

        assertThat(result).isInstanceOf(CompleteSessionResult.Completed::class.java)
        assertThat((result as CompleteSessionResult.Completed).warning).contains("Você está concluindo o treino")
        assertThat(session(yesterday).completionEvidence).isEqualTo(CompletionEvidence.GUIDED)
    }

    @Test
    fun `guided completion without a startedAt is rejected`(): Unit = runBlocking {
        plans.saveWeek(plan())

        val result = useCase(
            request(
                evidence = CompletionEvidence.GUIDED,
                durationMin = 30,
                rpe = 6,
            ),
        )

        assertThat(result).isInstanceOf(CompleteSessionResult.Rejected::class.java)
        assertThat((result as CompleteSessionResult.Rejected).message).contains("início")
        assertThat(session(today).status).isEqualTo(SessionStatus.PLANNED)
        assertThat(executions.getForSession("2026-11-02-2026-11-04")).isNull()
    }

    @Test
    fun `guided completion on a NO_PLAN day is rejected like the other evidence paths`(): Unit = runBlocking {
        plans.saveWeek(planWithoutToday())
        prescriptions.append(noPlanPrescription())

        val result = useCase(
            request(
                evidence = CompletionEvidence.GUIDED,
                rpe = 6,
                prescription = noPlanPrescription(),
                guidedStartedAt = Instant.parse("2026-11-04T10:00:00Z"),
                guidedEndedAt = Instant.parse("2026-11-04T10:30:00Z"),
            ),
        )

        assertThat(result).isInstanceOf(CompleteSessionResult.Rejected::class.java)
        assertThat((result as CompleteSessionResult.Rejected).message)
            .isEqualTo("Não há treino planejado para este dia.")
        assertThat(executions.getForSession("noplan-$today")).isNull()
    }

    private fun request(
        evidence: CompletionEvidence,
        activityId: String? = null,
        durationMin: Int? = null,
        rpe: Int? = null,
        date: LocalDate = today,
        prescription: DailyPrescription? = null,
        illnessOrInjury: Boolean = false,
        guidedStartedAt: Instant? = null,
        guidedEndedAt: Instant? = null,
        guidedPauses: List<ExecutionPause> = emptyList(),
    ) = CompleteSessionRequest(
        date = date,
        today = today,
        evidence = evidence,
        activityId = activityId,
        durationMin = durationMin,
        rpe = rpe,
        prescription = prescription,
        illnessOrInjury = illnessOrInjury,
        zoneId = zone,
        guidedStartedAt = guidedStartedAt,
        guidedEndedAt = guidedEndedAt,
        guidedPauses = guidedPauses,
    )

    private suspend fun session(date: LocalDate) =
        plans.getWeek(date.with(java.time.temporal.TemporalAdjusters.previousOrSame(java.time.DayOfWeek.MONDAY)))
            ?.sessions
            ?.first { it.date == date }
            ?: PlannedSession(
                date = date,
                type = WorkoutType.EASY,
                title = "Fácil",
                durationMin = 30,
                rationale = "Base.",
                ruleIds = listOf("R-ZONE-01"),
                evidenceIds = listOf("EV-SEILER-2010"),
            )

    private suspend fun plan() = WeeklyPlan(
        weekStart = monday,
        sessions = listOf(session(today)),
        weeklyMinutes = 30,
        longRunMinutes = null,
        qualityCount = 0,
        rationale = "Plano.",
        confidence = DataConfidence.MEDIUM,
        ruleIds = listOf("R-ZONE-01"),
        evidenceIds = listOf("EV-SEILER-2010"),
    )

    private suspend fun planWithoutToday() = plan().copy(sessions = listOf(session(today.plusDays(1))))

    private fun noPlanPrescription() = DailyPrescription(
        date = today,
        plannedSessionId = null,
        plannedType = null,
        plannedTitle = null,
        plannedDurationMin = null,
        prescribedType = WorkoutType.EASY,
        title = "Rodagem leve",
        prescribedDurationMin = 30,
        targets = PrescriptionTargets(primary = TargetKind.RPE),
        adjustment = PrescriptionAdjustment.NO_PLAN,
        rationale = "Sem plano para hoje: fácil conservador.",
        ruleIds = listOf("R-PRESC-03"),
        evidenceIds = listOf("EV-SEILER-2010"),
        confidence = DataConfidence.LOW,
        engineVersion = "test",
        inputsHash = "hash-noplan",
    )

    private fun restPrescription() = DailyPrescription(
        date = today,
        plannedSessionId = "2026-11-02-2026-11-04",
        plannedType = WorkoutType.EASY,
        plannedTitle = "Fácil",
        plannedDurationMin = 30,
        prescribedType = WorkoutType.REST,
        title = "Descanso",
        prescribedDurationMin = null,
        targets = PrescriptionTargets(primary = TargetKind.RPE),
        adjustment = PrescriptionAdjustment.REST,
        rationale = "Prontidão baixa.",
        ruleIds = listOf("R-READY-03"),
        evidenceIds = listOf("EV-SAW-2016"),
        confidence = DataConfidence.HIGH,
        engineVersion = "test",
        inputsHash = "hash",
    )

    private fun activity() = ImportedActivity(
        source = ActivitySource.FIT,
        sport = Sport.RUNNING,
        startTime = Instant.parse("2026-11-04T10:00:00Z"),
        durationSec = 1_800,
        distanceM = 5_000.0,
        averagePace = Pace.fromSecondsPerKm(360),
    )
}
