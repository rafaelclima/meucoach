package com.meucoach.app.application

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.meucoach.core.data.db.MeuCoachDatabase
import com.meucoach.core.data.db.entity.SessionExecutionEntity
import com.meucoach.core.data.db.entity.plannedSessionId
import com.meucoach.core.data.repository.ActivityRepository
import com.meucoach.core.data.repository.CompletionOutcome
import com.meucoach.core.data.repository.DailyPrescriptionRepository
import com.meucoach.core.data.repository.NewRaceEvent
import com.meucoach.core.data.repository.RaceEventRepository
import com.meucoach.core.data.repository.SaveActivityResult
import com.meucoach.core.data.repository.SessionExecutionRepository
import com.meucoach.core.data.repository.TrainingPlanRepository
import com.meucoach.core.domain.feedback.SessionComparisonKind
import com.meucoach.core.domain.prescription.BlockKind
import com.meucoach.core.domain.prescription.DailyPrescription
import com.meucoach.core.domain.prescription.PlannedSession
import com.meucoach.core.domain.prescription.PrescriptionAdjustment
import com.meucoach.core.domain.prescription.PrescriptionTargets
import com.meucoach.core.domain.prescription.SessionClosureReason
import com.meucoach.core.domain.prescription.SessionStatus
import com.meucoach.core.domain.prescription.TargetKind
import com.meucoach.core.domain.prescription.WeeklyPlan
import com.meucoach.core.domain.prescription.WorkoutBlock
import com.meucoach.core.domain.prescription.WorkoutStructure
import com.meucoach.core.domain.prescription.WorkoutType
import com.meucoach.core.model.ActivityModality
import com.meucoach.core.model.ActivitySource
import com.meucoach.core.model.CompletionEvidence
import com.meucoach.core.model.DataConfidence
import com.meucoach.core.model.ExecutionSource
import com.meucoach.core.model.ImportedActivity
import com.meucoach.core.model.ModalitySource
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
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.temporal.TemporalAdjusters

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class LinkImportedActivityToSessionTest {
    private val zone = ZoneId.of("America/Sao_Paulo")
    private val clock = Clock.fixed(Instant.parse("2026-11-06T12:00:00Z"), ZoneOffset.UTC)
    private val today = LocalDate.of(2026, 11, 6)

    private lateinit var database: MeuCoachDatabase
    private lateinit var plans: TrainingPlanRepository
    private lateinit var activities: ActivityRepository
    private lateinit var executions: SessionExecutionRepository
    private lateinit var prescriptions: DailyPrescriptionRepository
    private lateinit var events: RaceEventRepository
    private lateinit var comparison: GetSessionComparison
    private lateinit var link: LinkImportedActivityToSession
    private var nextActivityId = 0

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database =
            Room
                .inMemoryDatabaseBuilder(context, MeuCoachDatabase::class.java)
                .allowMainThreadQueries()
                .build()
        plans = TrainingPlanRepository(database, clock)
        activities =
            ActivityRepository(
                database = database,
                clock = clock,
                zoneId = zone,
                idGenerator = { "activity-${++nextActivityId}" },
            )
        executions = SessionExecutionRepository(database, clock, idGenerator = { "execution-1" })
        prescriptions = DailyPrescriptionRepository(database, clock, idGenerator = { "prescription-1" })
        // Fixture: prova histórica de 24/10 usada no teste de link.
        events = RaceEventRepository(database, clock, todayProvider = { LocalDate.of(2026, 10, 24) })
        comparison = GetSessionComparison(activities, executions, prescriptions, plans)
        link = LinkImportedActivityToSession(plans, activities, executions, prescriptions, events)
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun `links a historical run to a same-day session in an earlier week`(): Unit = runBlocking {
        val date = LocalDate.of(2026, 10, 24)
        val weekStart = weekStartOf(date)
        plans.saveWeek(
            WeeklyPlan(
                weekStart = weekStart,
                sessions = listOf(session(date, title = "Longão 40 min", durationMin = 40)),
                weeklyMinutes = 40,
                longRunMinutes = 40,
                qualityCount = 0,
                rationale = "Semana de teste.",
                confidence = DataConfidence.MEDIUM,
                ruleIds = listOf("R-ZONE-01"),
                evidenceIds = listOf("EV-FRIEL-2018"),
            ),
        )
        val id =
            saveRun(
                date = date,
                startTime = date.atTime(7, 0).atZone(zone).toInstant(),
                distanceM = 6_000.0,
                averagePace = Pace.fromSecondsPerKm(400),
                modality = ActivityModality.TREADMILL,
            )
        activities.updateUserFeedback(id, rpe = 8, note = "forte")

        val request = LinkActivityToSessionRequest(id, today, zone)
        val preview = link.preview(request)

        assertThat(preview).isNotNull()
        assertThat(preview!!.target.sessionDate).isEqualTo(date)
        assertThat(preview.target.title).isEqualTo("Longão 40 min")
        assertThat(preview.target.durationMin).isEqualTo(40)
        assertThat(preview.target.type).isEqualTo(WorkoutType.EASY)
        assertThat(preview.evidence.activityId).isEqualTo(id)
        assertThat(preview.evidence.startTime).isEqualTo(date.atTime(7, 0).atZone(zone).toInstant())
        assertThat(preview.evidence.durationSec).isEqualTo(2_400)
        assertThat(preview.evidence.hasDistance).isTrue()
        assertThat(preview.evidence.distanceM).isEqualTo(6_000.0)
        assertThat(preview.evidence.averagePaceSecPerKm).isEqualTo(400.0)
        assertThat(preview.evidence.modality).isEqualTo(ActivityModality.TREADMILL)
        assertThat(preview.otherSameDayRuns).isZero()

        val result = link.link(request)

        assertThat(result).isInstanceOf(LinkActivityToSessionResult.Linked::class.java)
        val linked = result as LinkActivityToSessionResult.Linked
        assertThat(linked.receipt.plannedSessionId).isEqualTo(plannedSessionId(weekStart, date))
        assertThat(linked.receipt.activityId).isEqualTo(id)
        assertThat(linked.receipt.sessionDate).isEqualTo(date)
        assertThat(linked.receipt.sessionTitle).isEqualTo("Longão 40 min")
        assertThat(linked.receipt.executionId).isEqualTo(linked.execution.id)
        assertThat(linked.execution.source).isEqualTo(ExecutionSource.ACTIVITY)
        assertThat(linked.execution.activityId).isEqualTo(id)
        assertThat(linked.execution.durationSec).isEqualTo(2_400)
        assertThat(linked.execution.distanceM).isEqualTo(6_000.0)
        assertThat(linked.execution.modality).isEqualTo(ActivityModality.TREADMILL)
        // ADR 0107: the activity's own RPE is record-only and never copied to execution/load.
        assertThat(linked.execution.rpe).isNull()
        assertThat(executions.getForActivity(id)?.rpe).isNull()

        val session = plans.getWeek(weekStart)!!.sessions.single()
        assertThat(session.status).isEqualTo(SessionStatus.DONE)
        assertThat(session.completionEvidence).isEqualTo(CompletionEvidence.ACTIVITY)
        assertThat(session.activityId).isEqualTo(id)
        assertThat(session.executionId).isEqualTo(linked.execution.id)

        val compared = comparison.forActivity(activities.openActivity(id)!!)!!
        assertThat(compared.kind).isEqualTo(SessionComparisonKind.LINKED)
        // Reading falls back to the activity feedback without creating load.
        assertThat(compared.actualRpe).isEqualTo(8)
    }

    @Test
    fun `links a run from today to today's planned session and carries low-impact`(): Unit = runBlocking {
        val weekStart = weekStartOf(today)
        plans.saveWeek(
            WeeklyPlan(
                weekStart = weekStart,
                sessions = listOf(session(today, title = "Fácil 40 min", durationMin = 40)),
                weeklyMinutes = 40,
                longRunMinutes = null,
                qualityCount = 0,
                rationale = "Semana de teste.",
                confidence = DataConfidence.MEDIUM,
                ruleIds = listOf("R-ZONE-01"),
                evidenceIds = listOf("EV-FRIEL-2018"),
            ),
        )
        val lowImpact =
            WorkoutStructure(
                version = 1,
                warmupMin = 0,
                blocks = listOf(WorkoutBlock(kind = BlockKind.WALK, workSec = 1_800)),
                cooldownMin = 0,
                totalMin = 30,
                lowImpact = true,
            )
        prescriptions.append(prescription(today, structure = lowImpact))
        val id = saveRun(date = today, startTime = today.atTime(7, 0).atZone(zone).toInstant())

        val preview = link.preview(LinkActivityToSessionRequest(id, today, zone))
        assertThat(preview?.target?.sessionDate).isEqualTo(today)
        assertThat(preview?.otherSameDayRuns).isZero()

        val linked = link.link(LinkActivityToSessionRequest(id, today, zone))
        assertThat(linked).isInstanceOf(LinkActivityToSessionResult.Linked::class.java)
        val execution = (linked as LinkActivityToSessionResult.Linked).execution
        assertThat(execution.lowImpact).isTrue()
        assertThat(
            plans
                .getWeek(weekStart)!!
                .sessions
                .single()
                .status,
        ).isEqualTo(SessionStatus.DONE)
    }

    @Test
    fun `preview counts other same-day runs excluding the candidate and non-runs`(): Unit = runBlocking {
        val date = LocalDate.of(2026, 10, 24)
        plans.saveWeek(
            WeeklyPlan(
                weekStart = weekStartOf(date),
                sessions = listOf(session(date)),
                weeklyMinutes = 40,
                longRunMinutes = null,
                qualityCount = 0,
                rationale = "Semana de teste.",
                confidence = DataConfidence.MEDIUM,
                ruleIds = listOf("R-ZONE-01"),
                evidenceIds = listOf("EV-FRIEL-2018"),
            ),
        )
        val main = saveRun(date = date, startTime = date.atTime(7, 0).atZone(zone).toInstant())
        val second =
            saveRun(
                date = date,
                startTime = date.atTime(18, 0).atZone(zone).toInstant(),
                sport = Sport.TREADMILL,
            )
        saveRun(
            date = date,
            startTime = date.atTime(12, 0).atZone(zone).toInstant(),
            sport = Sport.WALKING,
        )
        saveRun(
            date = date.plusDays(1),
            startTime =
            date
                .plusDays(1)
                .atTime(7, 0)
                .atZone(zone)
                .toInstant(),
        )

        val request = LinkActivityToSessionRequest(main, today, zone)
        assertThat(link.preview(request)?.otherSameDayRuns).isEqualTo(1)

        assertThat(activities.deleteActivity(second)).isTrue()
        assertThat(link.preview(request)?.otherSameDayRuns).isZero()
    }

    @Test
    fun `matches the planned session using the request zone local day`(): Unit = runBlocking {
        val date = LocalDate.of(2026, 10, 24)
        plans.saveWeek(
            WeeklyPlan(
                weekStart = weekStartOf(date),
                sessions = listOf(session(date)),
                weeklyMinutes = 40,
                longRunMinutes = null,
                qualityCount = 0,
                rationale = "Semana de teste.",
                confidence = DataConfidence.MEDIUM,
                ruleIds = listOf("R-ZONE-01"),
                evidenceIds = listOf("EV-FRIEL-2018"),
            ),
        )
        // 2026-10-25T01:00Z is still 2026-10-24 22:00 in America/Sao_Paulo.
        val id = saveRun(date = date, startTime = Instant.parse("2026-10-25T01:00:00Z"))

        assertThat(link.preview(LinkActivityToSessionRequest(id, today, zone))?.target?.sessionDate)
            .isEqualTo(date)
        // In UTC it belongs to another day, so there is no eligible session.
        assertThat(link.preview(LinkActivityToSessionRequest(id, today, ZoneOffset.UTC))).isNull()

        val linked = link.link(LinkActivityToSessionRequest(id, today, zone))
        assertThat(linked).isInstanceOf(LinkActivityToSessionResult.Linked::class.java)
        assertThat((linked as LinkActivityToSessionResult.Linked).receipt.sessionDate).isEqualTo(date)
    }

    @Test
    fun `rejects a run from a different local day`(): Unit = runBlocking {
        val date = LocalDate.of(2026, 10, 24)
        plans.saveWeek(
            WeeklyPlan(
                weekStart = weekStartOf(date),
                sessions = listOf(session(date)),
                weeklyMinutes = 40,
                longRunMinutes = null,
                qualityCount = 0,
                rationale = "Semana de teste.",
                confidence = DataConfidence.MEDIUM,
                ruleIds = listOf("R-ZONE-01"),
                evidenceIds = listOf("EV-FRIEL-2018"),
            ),
        )
        val id =
            saveRun(
                date = date.minusDays(1),
                startTime =
                date
                    .minusDays(1)
                    .atTime(7, 0)
                    .atZone(zone)
                    .toInstant(),
            )

        assertThat(link.preview(LinkActivityToSessionRequest(id, today, zone))).isNull()
        val result = link.link(LinkActivityToSessionRequest(id, today, zone))
        assertThat(result).isInstanceOf(LinkActivityToSessionResult.Rejected::class.java)
        assertThat((result as LinkActivityToSessionResult.Rejected).message)
            .isEqualTo("Não há treino planejado para este dia.")
        assertThat(
            plans
                .getWeek(weekStartOf(date))!!
                .sessions
                .single()
                .status,
        ).isEqualTo(SessionStatus.PLANNED)
    }

    @Test
    fun `rejects a future day`(): Unit = runBlocking {
        val date = today.plusDays(1)
        plans.saveWeek(
            WeeklyPlan(
                weekStart = weekStartOf(today),
                sessions = listOf(session(date)),
                weeklyMinutes = 40,
                longRunMinutes = null,
                qualityCount = 0,
                rationale = "Semana de teste.",
                confidence = DataConfidence.MEDIUM,
                ruleIds = listOf("R-ZONE-01"),
                evidenceIds = listOf("EV-FRIEL-2018"),
            ),
        )
        val id = saveRun(date = date, startTime = date.atTime(7, 0).atZone(zone).toInstant())

        assertThat(link.preview(LinkActivityToSessionRequest(id, today, zone))).isNull()
        val result = link.link(LinkActivityToSessionRequest(id, today, zone))
        assertThat(result).isInstanceOf(LinkActivityToSessionResult.Rejected::class.java)
        assertThat((result as LinkActivityToSessionResult.Rejected).message).contains("futuro")
    }

    @Test
    fun `rejects a done session`(): Unit = runBlocking {
        val date = LocalDate.of(2026, 10, 24)
        plans.saveWeek(
            WeeklyPlan(
                weekStart = weekStartOf(date),
                sessions =
                listOf(
                    session(
                        date = date,
                        status = SessionStatus.DONE,
                        completionEvidence = CompletionEvidence.MANUAL,
                    ),
                ),
                weeklyMinutes = 40,
                longRunMinutes = null,
                qualityCount = 0,
                rationale = "Semana de teste.",
                confidence = DataConfidence.MEDIUM,
                ruleIds = listOf("R-ZONE-01"),
                evidenceIds = listOf("EV-FRIEL-2018"),
            ),
        )
        val id = saveRun(date = date, startTime = date.atTime(7, 0).atZone(zone).toInstant())

        assertThat(link.preview(LinkActivityToSessionRequest(id, today, zone))).isNull()
        val result = link.link(LinkActivityToSessionRequest(id, today, zone))
        assertThat(result).isInstanceOf(LinkActivityToSessionResult.Rejected::class.java)
        assertThat((result as LinkActivityToSessionResult.Rejected).message)
            .isEqualTo("Este treino já foi concluído.")
    }

    @Test
    fun `rejects a closed session`(): Unit = runBlocking {
        val date = LocalDate.of(2026, 10, 24)
        plans.saveWeek(
            WeeklyPlan(
                weekStart = weekStartOf(date),
                sessions =
                listOf(
                    session(
                        date = date,
                        status = SessionStatus.CLOSED,
                        closureReason = SessionClosureReason.USER_SKIPPED,
                    ),
                ),
                weeklyMinutes = 40,
                longRunMinutes = null,
                qualityCount = 0,
                rationale = "Semana de teste.",
                confidence = DataConfidence.MEDIUM,
                ruleIds = listOf("R-ZONE-01"),
                evidenceIds = listOf("EV-FRIEL-2018"),
            ),
        )
        val id = saveRun(date = date, startTime = date.atTime(7, 0).atZone(zone).toInstant())

        assertThat(link.preview(LinkActivityToSessionRequest(id, today, zone))).isNull()
        val result = link.link(LinkActivityToSessionRequest(id, today, zone))
        assertThat(result).isInstanceOf(LinkActivityToSessionResult.Rejected::class.java)
        assertThat((result as LinkActivityToSessionResult.Rejected).message)
            .isEqualTo("Esta sessão já está encerrada.")
    }

    @Test
    fun `rejects a run already linked to a session in the plan`(): Unit = runBlocking {
        val date = LocalDate.of(2026, 10, 24)
        val nextDay = date.plusDays(1)
        val weekStart = weekStartOf(date)
        plans.saveWeek(
            WeeklyPlan(
                weekStart = weekStart,
                sessions =
                listOf(
                    session(date),
                    session(
                        date = nextDay,
                        status = SessionStatus.DONE,
                        completionEvidence = CompletionEvidence.ACTIVITY,
                        activityId = "activity-1",
                    ),
                ),
                weeklyMinutes = 80,
                longRunMinutes = null,
                qualityCount = 0,
                rationale = "Semana de teste.",
                confidence = DataConfidence.MEDIUM,
                ruleIds = listOf("R-ZONE-01"),
                evidenceIds = listOf("EV-FRIEL-2018"),
            ),
        )
        val id = saveRun(date = date, startTime = date.atTime(7, 0).atZone(zone).toInstant())
        assertThat(id).isEqualTo("activity-1")

        assertThat(link.preview(LinkActivityToSessionRequest(id, today, zone))).isNull()
        val result = link.link(LinkActivityToSessionRequest(id, today, zone))
        assertThat(result).isInstanceOf(LinkActivityToSessionResult.Rejected::class.java)
        assertThat((result as LinkActivityToSessionResult.Rejected).message)
            .isEqualTo("Esta corrida já está vinculada a outro treino ou prova.")
        assertThat(
            plans
                .getWeek(weekStart)!!
                .sessions
                .first()
                .status,
        ).isEqualTo(SessionStatus.PLANNED)
    }

    @Test
    fun `rejects a run already linked through an execution`(): Unit = runBlocking {
        val date = LocalDate.of(2026, 10, 24)
        val nextDay = date.plusDays(1)
        val weekStart = weekStartOf(date)
        plans.saveWeek(
            WeeklyPlan(
                weekStart = weekStart,
                sessions = listOf(session(date), session(nextDay)),
                weeklyMinutes = 80,
                longRunMinutes = null,
                qualityCount = 0,
                rationale = "Semana de teste.",
                confidence = DataConfidence.MEDIUM,
                ruleIds = listOf("R-ZONE-01"),
                evidenceIds = listOf("EV-FRIEL-2018"),
            ),
        )
        val id = saveRun(date = date, startTime = date.atTime(7, 0).atZone(zone).toInstant())
        val recorded =
            executions.recordActivityExecution(
                plannedSessionId = plannedSessionId(weekStart, nextDay),
                activityId = id,
                startedAt = date.atTime(7, 0).atZone(zone).toInstant(),
                durationSec = 2_400,
                distanceM = 6_000.0,
            )
        assertThat(recorded).isInstanceOf(CompletionOutcome.Recorded::class.java)

        assertThat(link.preview(LinkActivityToSessionRequest(id, today, zone))).isNull()
        val result = link.link(LinkActivityToSessionRequest(id, today, zone))
        assertThat(result).isInstanceOf(LinkActivityToSessionResult.Rejected::class.java)
        assertThat((result as LinkActivityToSessionResult.Rejected).message)
            .isEqualTo("Esta corrida já está vinculada a outro treino ou prova.")
    }

    @Test
    fun `rejects a session that already has an execution`(): Unit = runBlocking {
        val date = LocalDate.of(2026, 10, 24)
        val weekStart = weekStartOf(date)
        plans.saveWeek(
            WeeklyPlan(
                weekStart = weekStart,
                sessions = listOf(session(date)),
                weeklyMinutes = 40,
                longRunMinutes = null,
                qualityCount = 0,
                rationale = "Semana de teste.",
                confidence = DataConfidence.MEDIUM,
                ruleIds = listOf("R-ZONE-01"),
                evidenceIds = listOf("EV-FRIEL-2018"),
            ),
        )
        val id = saveRun(date = date, startTime = date.atTime(7, 0).atZone(zone).toInstant())
        // Inconsistent row: the PLANNED session already has an execution attached.
        database.sessionExecutionDao().insert(
            SessionExecutionEntity(
                id = "existing-execution",
                plannedSessionId = plannedSessionId(weekStart, date),
                activityId = null,
                startedAt = null,
                endedAt = null,
                pausesJson = "[]",
                durationSec = 1_800,
                distanceM = null,
                rpe = 5,
                source = ExecutionSource.MANUAL,
                createdAt = clock.millis(),
            ),
        )

        assertThat(link.preview(LinkActivityToSessionRequest(id, today, zone))).isNull()
        val result = link.link(LinkActivityToSessionRequest(id, today, zone))
        assertThat(result).isInstanceOf(LinkActivityToSessionResult.Rejected::class.java)
        assertThat((result as LinkActivityToSessionResult.Rejected).message)
            .isEqualTo("Este treino já tem uma execução registrada.")
    }

    @Test
    fun `rejects a race day with the completion-flow message`(): Unit = runBlocking {
        val date = LocalDate.of(2026, 10, 24)
        plans.saveWeek(
            WeeklyPlan(
                weekStart = weekStartOf(date),
                sessions = listOf(session(date)),
                weeklyMinutes = 40,
                longRunMinutes = null,
                qualityCount = 0,
                rationale = "Semana de teste.",
                confidence = DataConfidence.MEDIUM,
                ruleIds = listOf("R-ZONE-01"),
                evidenceIds = listOf("EV-FRIEL-2018"),
            ),
        )
        events.create(NewRaceEvent(RaceDistance.FIVE_K, date))
        val id = saveRun(date = date, startTime = date.atTime(7, 0).atZone(zone).toInstant())

        assertThat(link.preview(LinkActivityToSessionRequest(id, today, zone))).isNull()
        val result = link.link(LinkActivityToSessionRequest(id, today, zone))
        assertThat(result).isInstanceOf(LinkActivityToSessionResult.Rejected::class.java)
        assertThat((result as LinkActivityToSessionResult.Rejected).message)
            .isEqualTo(
                "Este dia tem uma prova. Conclua, cancele ou registre que não compareceu no card da prova.",
            )
    }

    @Test
    fun `rejects a rest day by prescription or session type`(): Unit = runBlocking {
        val date = LocalDate.of(2026, 10, 24)
        val weekStart = weekStartOf(date)
        plans.saveWeek(
            WeeklyPlan(
                weekStart = weekStart,
                sessions = listOf(session(date)),
                weeklyMinutes = 40,
                longRunMinutes = null,
                qualityCount = 0,
                rationale = "Semana de teste.",
                confidence = DataConfidence.MEDIUM,
                ruleIds = listOf("R-ZONE-01"),
                evidenceIds = listOf("EV-FRIEL-2018"),
            ),
        )
        prescriptions.append(prescription(date, type = WorkoutType.REST))
        val id = saveRun(date = date, startTime = date.atTime(7, 0).atZone(zone).toInstant())

        assertThat(link.preview(LinkActivityToSessionRequest(id, today, zone))).isNull()
        val byPrescription = link.link(LinkActivityToSessionRequest(id, today, zone))
        assertThat(byPrescription).isInstanceOf(LinkActivityToSessionResult.Rejected::class.java)
        assertThat((byPrescription as LinkActivityToSessionResult.Rejected).message)
            .isEqualTo("Este dia é de descanso.")

        val restDate = LocalDate.of(2026, 10, 17)
        plans.saveWeek(
            WeeklyPlan(
                weekStart = weekStartOf(restDate),
                sessions = listOf(session(restDate, type = WorkoutType.REST, title = "Descanso")),
                weeklyMinutes = 0,
                longRunMinutes = null,
                qualityCount = 0,
                rationale = "Semana de teste.",
                confidence = DataConfidence.MEDIUM,
                ruleIds = listOf("R-ZONE-01"),
                evidenceIds = listOf("EV-FRIEL-2018"),
            ),
        )
        val restRun = saveRun(date = restDate, startTime = restDate.atTime(7, 0).atZone(zone).toInstant())

        assertThat(link.preview(LinkActivityToSessionRequest(restRun, today, zone))).isNull()
        val bySession = link.link(LinkActivityToSessionRequest(restRun, today, zone))
        assertThat(bySession).isInstanceOf(LinkActivityToSessionResult.Rejected::class.java)
        assertThat((bySession as LinkActivityToSessionResult.Rejected).message)
            .isEqualTo("Este dia é de descanso.")
    }

    @Test
    fun `rejects a non-running activity`(): Unit = runBlocking {
        val date = LocalDate.of(2026, 10, 24)
        plans.saveWeek(
            WeeklyPlan(
                weekStart = weekStartOf(date),
                sessions = listOf(session(date)),
                weeklyMinutes = 40,
                longRunMinutes = null,
                qualityCount = 0,
                rationale = "Semana de teste.",
                confidence = DataConfidence.MEDIUM,
                ruleIds = listOf("R-ZONE-01"),
                evidenceIds = listOf("EV-FRIEL-2018"),
            ),
        )
        val id =
            saveRun(
                date = date,
                startTime = date.atTime(7, 0).atZone(zone).toInstant(),
                sport = Sport.WALKING,
            )

        assertThat(link.preview(LinkActivityToSessionRequest(id, today, zone))).isNull()
        val result = link.link(LinkActivityToSessionRequest(id, today, zone))
        assertThat(result).isInstanceOf(LinkActivityToSessionResult.Rejected::class.java)
        assertThat((result as LinkActivityToSessionResult.Rejected).message)
            .isEqualTo("Só corridas podem ser vinculadas a um treino.")
    }

    @Test
    fun `rejects a trashed activity and previews null when the candidate is absent`(): Unit = runBlocking {
        val date = LocalDate.of(2026, 10, 24)
        plans.saveWeek(
            WeeklyPlan(
                weekStart = weekStartOf(date),
                sessions = listOf(session(date)),
                weeklyMinutes = 40,
                longRunMinutes = null,
                qualityCount = 0,
                rationale = "Semana de teste.",
                confidence = DataConfidence.MEDIUM,
                ruleIds = listOf("R-ZONE-01"),
                evidenceIds = listOf("EV-FRIEL-2018"),
            ),
        )
        val id = saveRun(date = date, startTime = date.atTime(7, 0).atZone(zone).toInstant())
        activities.deleteActivity(id)

        assertThat(link.preview(LinkActivityToSessionRequest(id, today, zone))).isNull()
        val result = link.link(LinkActivityToSessionRequest(id, today, zone))
        assertThat(result).isInstanceOf(LinkActivityToSessionResult.Rejected::class.java)
        assertThat((result as LinkActivityToSessionResult.Rejected).message)
            .isEqualTo("Corrida não encontrada ou na lixeira.")

        assertThat(link.preview(LinkActivityToSessionRequest("missing", today, zone))).isNull()

        val outsidePlan =
            saveRun(
                date = today.minusDays(30),
                startTime =
                today
                    .minusDays(30)
                    .atTime(7, 0)
                    .atZone(zone)
                    .toInstant(),
            )
        assertThat(link.preview(LinkActivityToSessionRequest(outsidePlan, today, zone))).isNull()
    }

    @Test
    fun `undo returns the run to free run and the session to planned`(): Unit = runBlocking {
        val date = LocalDate.of(2026, 10, 24)
        val weekStart = weekStartOf(date)
        plans.saveWeek(
            WeeklyPlan(
                weekStart = weekStart,
                sessions = listOf(session(date, title = "Longão 40 min", durationMin = 40)),
                weeklyMinutes = 40,
                longRunMinutes = 40,
                qualityCount = 0,
                rationale = "Semana de teste.",
                confidence = DataConfidence.MEDIUM,
                ruleIds = listOf("R-ZONE-01"),
                evidenceIds = listOf("EV-FRIEL-2018"),
            ),
        )
        val id = saveRun(date = date, startTime = date.atTime(7, 0).atZone(zone).toInstant())
        val linked =
            link.link(LinkActivityToSessionRequest(id, today, zone))
                as LinkActivityToSessionResult.Linked
        assertThat(comparison.forActivity(activities.openActivity(id)!!)!!.kind)
            .isEqualTo(SessionComparisonKind.LINKED)

        val undo = link.undo(linked.receipt)

        assertThat(undo).isInstanceOf(UndoActivityLinkResult.Undone::class.java)
        val undone = undo as UndoActivityLinkResult.Undone
        assertThat(undone.sessionDate).isEqualTo(date)
        assertThat(undone.sessionTitle).isEqualTo("Longão 40 min")
        assertThat(undone.activityId).isEqualTo(id)
        assertThat(executions.getForActivity(id)).isNull()
        assertThat(executions.getForSession(plannedSessionId(weekStart, date))).isNull()
        val session = plans.getWeek(weekStart)!!.sessions.single()
        assertThat(session.status).isEqualTo(SessionStatus.PLANNED)
        assertThat(session.completionEvidence).isNull()
        assertThat(session.executionId).isNull()
        assertThat(session.activityId).isNull()
        val compared = comparison.forActivity(activities.openActivity(id)!!)!!
        assertThat(compared.kind).isEqualTo(SessionComparisonKind.FREE_RUN)
        assertThat(compared.plan).isNull()
        // The run is free again and can be linked to the same session.
        assertThat(link.preview(LinkActivityToSessionRequest(id, today, zone))).isNotNull()
    }

    @Test
    fun `undo rejects after the link changed without altering anything`(): Unit = runBlocking {
        val date = LocalDate.of(2026, 10, 24)
        val weekStart = weekStartOf(date)
        plans.saveWeek(
            WeeklyPlan(
                weekStart = weekStart,
                sessions = listOf(session(date)),
                weeklyMinutes = 40,
                longRunMinutes = null,
                qualityCount = 0,
                rationale = "Semana de teste.",
                confidence = DataConfidence.MEDIUM,
                ruleIds = listOf("R-ZONE-01"),
                evidenceIds = listOf("EV-FRIEL-2018"),
            ),
        )
        val id = saveRun(date = date, startTime = date.atTime(7, 0).atZone(zone).toInstant())
        val linked =
            link.link(LinkActivityToSessionRequest(id, today, zone))
                as LinkActivityToSessionResult.Linked
        // Trashing the activity suspends the evidence; the link can no longer be undone.
        activities.deleteActivity(id)

        val undo = link.undo(linked.receipt)

        assertThat(undo).isInstanceOf(UndoActivityLinkResult.Rejected::class.java)
        assertThat((undo as UndoActivityLinkResult.Rejected).message)
            .isEqualTo("Não foi possível desfazer: o vínculo mudou depois.")
        assertThat(executions.getForActivity(id)?.id).isEqualTo(linked.execution.id)
        val session = plans.getWeek(weekStart)!!.sessions.single()
        assertThat(session.status).isEqualTo(SessionStatus.DONE)
        assertThat(session.completionEvidence).isEqualTo(CompletionEvidence.LEGACY_UNVERIFIED)
        assertThat(session.activityId).isEqualTo(id)
    }

    private suspend fun saveRun(
        date: LocalDate,
        startTime: Instant,
        sport: Sport = Sport.RUNNING,
        distanceM: Double? = 5_000.0,
        averagePace: Pace? = Pace.fromSecondsPerKm(360),
        modality: ActivityModality = ActivityModality.UNKNOWN,
    ): String {
        val saved =
            activities.saveImportedActivity(
                ImportedActivity(
                    source = ActivitySource.FIT,
                    sport = sport,
                    startTime = startTime,
                    durationSec = 2_400,
                    distanceM = distanceM,
                    averagePace = averagePace,
                    modality = modality,
                    modalitySource = if (modality == ActivityModality.UNKNOWN) null else ModalitySource.PARSER,
                ),
                sourceFileSha256 = "sha-$date-$startTime-${sport.name}-$nextActivityId",
            )
        return (saved as SaveActivityResult.Saved).id
    }

    private fun session(
        date: LocalDate,
        type: WorkoutType = WorkoutType.EASY,
        title: String = "Fácil 40 min",
        durationMin: Int? = 40,
        status: SessionStatus = SessionStatus.PLANNED,
        completionEvidence: CompletionEvidence? = null,
        activityId: String? = null,
        closureReason: SessionClosureReason? = null,
    ) = PlannedSession(
        date = date,
        type = type,
        title = title,
        durationMin = durationMin,
        rationale = "Teste determinístico.",
        ruleIds = listOf("R-ZONE-01"),
        evidenceIds = listOf("EV-FRIEL-2018"),
        targets = PrescriptionTargets(primary = TargetKind.RPE),
        status = status,
        completionEvidence = completionEvidence,
        activityId = activityId,
        closureReason = closureReason,
    )

    private fun prescription(
        date: LocalDate,
        type: WorkoutType = WorkoutType.EASY,
        structure: WorkoutStructure? = null,
    ) = DailyPrescription(
        date = date,
        plannedSessionId = plannedSessionId(weekStartOf(date), date),
        plannedType = WorkoutType.EASY,
        plannedTitle = "Fácil 40 min",
        plannedDurationMin = 40,
        prescribedType = type,
        title = if (type == WorkoutType.REST) "Descanso" else "Fácil 30 min",
        prescribedDurationMin = if (type == WorkoutType.REST) null else 30,
        targets = PrescriptionTargets(primary = TargetKind.RPE),
        adjustment = if (type == WorkoutType.REST) PrescriptionAdjustment.REST else PrescriptionAdjustment.KEEP,
        rationale = "Prescrição de teste.",
        ruleIds = listOf("R-PRESC-01"),
        evidenceIds = listOf("EV-FRIEL-2018"),
        confidence = DataConfidence.MEDIUM,
        engineVersion = "daily-prescription-v14",
        inputsHash = "hash-$date-${type.name}-${structure?.lowImpact}",
        structure = structure,
    )

    private fun weekStartOf(date: LocalDate): LocalDate = date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
}
