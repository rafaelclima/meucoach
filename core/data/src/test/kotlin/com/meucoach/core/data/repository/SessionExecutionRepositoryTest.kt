package com.meucoach.core.data.repository

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.meucoach.core.data.db.MeuCoachDatabase
import com.meucoach.core.domain.prescription.PlannedSession
import com.meucoach.core.domain.prescription.SessionClosureReason
import com.meucoach.core.domain.prescription.SessionStatus
import com.meucoach.core.domain.prescription.WeeklyPlan
import com.meucoach.core.domain.prescription.WorkoutType
import com.meucoach.core.model.ActivityModality
import com.meucoach.core.model.ActivitySource
import com.meucoach.core.model.CompletionEvidence
import com.meucoach.core.model.DataConfidence
import com.meucoach.core.model.ExecutionPause
import com.meucoach.core.model.ExecutionSource
import com.meucoach.core.model.ImportedActivity
import com.meucoach.core.model.Pace
import com.meucoach.core.model.RaceCompletionSource
import com.meucoach.core.model.RaceDistance
import com.meucoach.core.model.Sport
import kotlinx.coroutines.flow.first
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
class SessionExecutionRepositoryTest {
    private lateinit var database: MeuCoachDatabase
    private lateinit var plans: TrainingPlanRepository
    private lateinit var activities: ActivityRepository
    private lateinit var executions: SessionExecutionRepository
    private val clock = Clock.fixed(Instant.parse("2026-11-02T13:00:00Z"), ZoneOffset.UTC)
    private val monday = LocalDate.of(2026, 11, 2)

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
            zoneId = ZoneId.of("America/Sao_Paulo"),
            idGenerator = { "activity-1" },
        )
        executions = SessionExecutionRepository(database, clock)
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun `records an activity execution and marks the session as verified`(): Unit = runBlocking {
        plans.saveWeek(plan())
        activities.saveImportedActivity(activity())

        val outcome = executions.recordActivityExecution(
            plannedSessionId = "2026-11-02-2026-11-02",
            activityId = "activity-1",
            startedAt = Instant.parse("2026-11-02T10:00:00Z"),
            durationSec = 1_800,
            distanceM = 5_000.0,
        )

        assertThat(outcome).isInstanceOf(CompletionOutcome.Recorded::class.java)
        val execution = (outcome as CompletionOutcome.Recorded).execution
        assertThat(execution.source.name).isEqualTo("ACTIVITY")
        assertThat(execution.activityId).isEqualTo("activity-1")
        assertThat(execution.distanceM).isEqualTo(5_000.0)
        assertThat(execution.endedAt).isEqualTo(Instant.parse("2026-11-02T10:30:00Z"))
        assertThat(executions.getForActivity("activity-1")?.id).isEqualTo(execution.id)
        assertThat(executions.getForSession("2026-11-02-2026-11-02")?.id).isEqualTo(execution.id)
        assertThat(executions.observeLinkedActivityIds().first()).containsExactly("activity-1")

        val session = plans.getWeek(monday)?.sessions?.first()
        assertThat(session?.status).isEqualTo(SessionStatus.DONE)
        assertThat(session?.completionEvidence).isEqualTo(CompletionEvidence.ACTIVITY)
        assertThat(session?.activityId).isEqualTo("activity-1")
        assertThat(session?.executionId).isEqualTo(execution.id)
    }

    @Test
    fun `records a guided execution with pauses and net duration`(): Unit = runBlocking {
        plans.saveWeek(plan())
        val pauses = listOf(
            ExecutionPause(
                Instant.parse("2026-11-02T10:10:00Z"),
                Instant.parse("2026-11-02T10:15:00Z"),
            ),
        )

        val outcome = executions.recordGuidedExecution(
            plannedSessionId = "2026-11-02-2026-11-02",
            startedAt = Instant.parse("2026-11-02T10:00:00Z"),
            endedAt = Instant.parse("2026-11-02T10:37:00Z"),
            pauses = pauses,
            durationSec = 1_920,
            rpe = 7,
            modality = ActivityModality.TREADMILL,
        )

        assertThat(outcome).isInstanceOf(CompletionOutcome.Recorded::class.java)
        val execution = (outcome as CompletionOutcome.Recorded).execution
        assertThat(execution.source.name).isEqualTo("GUIDED")
        assertThat(execution.activityId).isNull()
        assertThat(execution.distanceM).isNull()
        assertThat(execution.startedAt).isEqualTo(Instant.parse("2026-11-02T10:00:00Z"))
        assertThat(execution.endedAt).isEqualTo(Instant.parse("2026-11-02T10:37:00Z"))
        assertThat(execution.durationSec).isEqualTo(1_920)
        assertThat(execution.rpe).isEqualTo(7)
        assertThat(execution.modality).isEqualTo(ActivityModality.TREADMILL)
        assertThat(execution.pauses).isEqualTo(pauses)
        // Pausas sobrevivem ao codec JSON persistido.
        assertThat(executions.getForSession("2026-11-02-2026-11-02")?.pauses).isEqualTo(pauses)

        val session = plans.getWeek(monday)?.sessions?.first()
        assertThat(session?.status).isEqualTo(SessionStatus.DONE)
        assertThat(session?.completionEvidence).isEqualTo(CompletionEvidence.GUIDED)
        assertThat(session?.activityId).isNull()
        assertThat(session?.executionId).isEqualTo(execution.id)
    }

    @Test
    fun `a guided session cannot be recorded twice`(): Unit = runBlocking {
        plans.saveWeek(plan())
        val first = executions.recordGuidedExecution(
            plannedSessionId = "2026-11-02-2026-11-02",
            startedAt = Instant.parse("2026-11-02T10:00:00Z"),
            endedAt = Instant.parse("2026-11-02T10:30:00Z"),
            pauses = emptyList(),
            durationSec = 1_800,
            rpe = 6,
        ) as CompletionOutcome.Recorded

        val second = executions.recordGuidedExecution(
            plannedSessionId = "2026-11-02-2026-11-02",
            startedAt = Instant.parse("2026-11-02T11:00:00Z"),
            endedAt = Instant.parse("2026-11-02T11:30:00Z"),
            pauses = emptyList(),
            durationSec = 1_800,
            rpe = 5,
        )

        assertThat(second).isInstanceOf(CompletionOutcome.AlreadyCompleted::class.java)
        assertThat(executions.getForSession("2026-11-02-2026-11-02")?.id).isEqualTo(first.execution.id)
    }

    @Test
    fun `guided execution without a planned session row is rejected`(): Unit = runBlocking {
        val outcome = executions.recordGuidedExecution(
            plannedSessionId = "noplan-$monday",
            startedAt = Instant.parse("2026-11-02T10:00:00Z"),
            endedAt = Instant.parse("2026-11-02T10:30:00Z"),
            pauses = emptyList(),
            durationSec = 1_800,
            rpe = 6,
        )

        assertThat(outcome).isInstanceOf(CompletionOutcome.Rejected::class.java)
        assertThat(executions.getForSession("noplan-$monday")).isNull()
        assertThat(database.trainingPlanDao().getSession("noplan-$monday")).isNull()
    }

    @Test
    fun `persists the declared modality of manual and activity executions`(): Unit = runBlocking {
        plans.saveWeek(plan())
        activities.saveImportedActivity(activity())

        val manual = executions.recordManualExecution(
            plannedSessionId = "2026-11-02-2026-11-02",
            durationMin = 35,
            rpe = 6,
            modality = ActivityModality.TREADMILL,
        )
        assertThat((manual as CompletionOutcome.Recorded).execution.modality)
            .isEqualTo(ActivityModality.TREADMILL)
        assertThat(executions.getForSession("2026-11-02-2026-11-02")?.modality)
            .isEqualTo(ActivityModality.TREADMILL)
    }

    @Test
    fun `persists the low-impact marker and preserves it when a manual walk is replaced`(): Unit = runBlocking {
        plans.saveWeek(plan())
        activities.saveImportedActivity(activity())

        val manual = executions.recordManualExecution(
            plannedSessionId = "2026-11-02-2026-11-02",
            durationMin = 45,
            rpe = 3,
            modality = ActivityModality.TREADMILL,
            lowImpact = true,
        ) as CompletionOutcome.Recorded
        assertThat(manual.execution.lowImpact).isTrue()
        assertThat(executions.getForSession("2026-11-02-2026-11-02")?.lowImpact).isTrue()

        val replaced = executions.replaceManualWithActivity(
            plannedSessionId = "2026-11-02-2026-11-02",
            activityId = "activity-1",
            startedAt = Instant.parse("2026-11-02T10:00:00Z"),
            durationSec = 2_700,
            distanceM = 4_000.0,
        ) as CompletionOutcome.Recorded
        assertThat(replaced.execution.lowImpact).isTrue()
        assertThat(executions.getForActivity("activity-1")?.lowImpact).isTrue()
        assertThat(replaced.execution.rpe).isEqualTo(3)
    }

    @Test
    fun `preserves manual RPE when a manual completion is replaced by an imported run`(): Unit = runBlocking {
        plans.saveWeek(plan())
        activities.saveImportedActivity(activity())
        executions.recordManualExecution(
            plannedSessionId = "2026-11-02-2026-11-02",
            durationMin = 35,
            rpe = 6,
        )

        val outcome = executions.replaceManualWithActivity(
            plannedSessionId = "2026-11-02-2026-11-02",
            activityId = "activity-1",
            startedAt = Instant.parse("2026-11-02T10:00:00Z"),
            durationSec = 1_800,
            distanceM = 5_000.0,
        ) as CompletionOutcome.Recorded

        assertThat(outcome.execution.source).isEqualTo(ExecutionSource.ACTIVITY)
        assertThat(outcome.execution.rpe).isEqualTo(6)
        assertThat(executions.getForActivity("activity-1")?.rpe).isEqualTo(6)
        assertThat(executions.getForSession("2026-11-02-2026-11-02")?.rpe).isEqualTo(6)
    }

    @Test
    fun `undoes a historical activity link back to planned and deletes the execution`(): Unit = runBlocking {
        plans.saveWeek(plan())
        activities.saveImportedActivity(activity())
        val recorded = executions.recordActivityExecution(
            plannedSessionId = "2026-11-02-2026-11-02",
            activityId = "activity-1",
            startedAt = Instant.parse("2026-11-02T10:00:00Z"),
            durationSec = 1_800,
            distanceM = 5_000.0,
        ) as CompletionOutcome.Recorded

        val outcome = executions.undoActivityLink(
            plannedSessionId = "2026-11-02-2026-11-02",
            executionId = recorded.execution.id,
            activityId = "activity-1",
        )

        assertThat(outcome).isEqualTo(UndoActivityLinkOutcome.Undone)
        assertThat(executions.getExecution(recorded.execution.id)).isNull()
        assertThat(executions.getForSession("2026-11-02-2026-11-02")).isNull()
        assertThat(executions.getForActivity("activity-1")).isNull()
        val session = plans.getWeek(monday)?.sessions?.first()
        assertThat(session?.status).isEqualTo(SessionStatus.PLANNED)
        assertThat(session?.completionEvidence).isNull()
        assertThat(session?.executionId).isNull()
        assertThat(session?.activityId).isNull()
        assertThat(database.trainingPlanDao().getSession("2026-11-02-2026-11-02")?.completedAt).isNull()
        assertThat(session?.title).isEqualTo("Fácil")
        assertThat(session?.durationMin).isEqualTo(30)
        val row = database.trainingPlanDao().getPlan(monday.toString())
        assertThat(row?.version).isEqualTo(1)
        assertThat(database.weeklyPlanRevisionDao().getForWeek(monday.toString())).isEmpty()
        // The free run can be linked again after undo.
        val relinked = executions.recordActivityExecution(
            plannedSessionId = "2026-11-02-2026-11-02",
            activityId = "activity-1",
            startedAt = Instant.parse("2026-11-02T10:00:00Z"),
            durationSec = 1_800,
            distanceM = 5_000.0,
        )
        assertThat(relinked).isInstanceOf(CompletionOutcome.Recorded::class.java)
    }

    @Test
    fun `undo rejects divergent execution or session without changing anything`(): Unit = runBlocking {
        plans.saveWeek(plan())
        activities.saveImportedActivity(activity())
        val recorded = executions.recordActivityExecution(
            plannedSessionId = "2026-11-02-2026-11-02",
            activityId = "activity-1",
            startedAt = Instant.parse("2026-11-02T10:00:00Z"),
            durationSec = 1_800,
            distanceM = 5_000.0,
        ) as CompletionOutcome.Recorded

        val wrongExecution = executions.undoActivityLink(
            plannedSessionId = "2026-11-02-2026-11-02",
            executionId = "missing-execution",
            activityId = "activity-1",
        )
        assertThat(wrongExecution).isInstanceOf(UndoActivityLinkOutcome.Rejected::class.java)
        assertThat((wrongExecution as UndoActivityLinkOutcome.Rejected).reason)
            .isEqualTo("Não foi possível desfazer: o vínculo mudou depois.")

        val wrongActivity = executions.undoActivityLink(
            plannedSessionId = "2026-11-02-2026-11-02",
            executionId = recorded.execution.id,
            activityId = "other-activity",
        )
        assertThat(wrongActivity).isInstanceOf(UndoActivityLinkOutcome.Rejected::class.java)

        // Trashing the activity suspends the evidence; the link is no longer reversible.
        activities.deleteActivity("activity-1")
        val suspended = executions.undoActivityLink(
            plannedSessionId = "2026-11-02-2026-11-02",
            executionId = recorded.execution.id,
            activityId = "activity-1",
        )
        assertThat(suspended).isInstanceOf(UndoActivityLinkOutcome.Rejected::class.java)
        assertThat(executions.getForActivity("activity-1")?.id).isEqualTo(recorded.execution.id)
        val session = plans.getWeek(monday)?.sessions?.first()
        assertThat(session?.status).isEqualTo(SessionStatus.DONE)
        assertThat(session?.completionEvidence).isEqualTo(CompletionEvidence.LEGACY_UNVERIFIED)
        assertThat(session?.activityId).isEqualTo("activity-1")

        // A manual execution cannot be undone through the activity-link path.
        activities.restoreActivity("activity-1")
        val manual = executions.recordManualExecution(
            plannedSessionId = "2026-11-02-2026-11-03",
            durationMin = 30,
            rpe = 5,
        ) as CompletionOutcome.Recorded
        val manualUndo = executions.undoActivityLink(
            plannedSessionId = "2026-11-02-2026-11-03",
            executionId = manual.execution.id,
            activityId = "activity-1",
        )
        assertThat(manualUndo).isInstanceOf(UndoActivityLinkOutcome.Rejected::class.java)
        assertThat(executions.getExecution(manual.execution.id)).isNotNull()
    }

    @Test
    fun `stores the optional RPE of a linked run and exposes all executions`(): Unit = runBlocking {
        plans.saveWeek(plan())
        activities.saveImportedActivity(activity())

        val outcome = executions.recordActivityExecution(
            plannedSessionId = "2026-11-02-2026-11-02",
            activityId = "activity-1",
            startedAt = Instant.parse("2026-11-02T10:00:00Z"),
            durationSec = 1_800,
            distanceM = 5_000.0,
            rpe = 7,
        )

        val execution = (outcome as CompletionOutcome.Recorded).execution
        assertThat(execution.rpe).isEqualTo(7)
        val all = executions.observeAll().first()
        assertThat(all.map { it.id }).containsExactly(execution.id)
        assertThat(all.single().rpe).isEqualTo(7)
    }

    @Test
    fun `windowed executions and linked ids only include sessions on or after the from date`(): Unit = runBlocking {
        val oldMonday = monday.minusWeeks(4)
        plans.saveWeek(
            WeeklyPlan(
                weekStart = oldMonday,
                sessions = listOf(
                    session(oldMonday).copy(
                        status = SessionStatus.DONE,
                        activityId = "activity-old",
                        completionEvidence = CompletionEvidence.ACTIVITY,
                    ),
                    session(oldMonday.plusDays(1)),
                ),
                weeklyMinutes = 30,
                longRunMinutes = null,
                qualityCount = 0,
                rationale = "Histórico.",
                confidence = DataConfidence.MEDIUM,
                ruleIds = listOf("R-ZONE-01"),
                evidenceIds = listOf("EV-SEILER-2010"),
            ),
        )
        plans.saveWeek(plan())
        activities.saveImportedActivity(activity())
        executions.recordActivityExecution(
            "2026-11-02-2026-11-02",
            "activity-1",
            Instant.parse("2026-11-02T10:00:00Z"),
            1_800,
            5_000.0,
        )
        executions.recordManualExecution("2026-11-02-2026-11-03", durationMin = 35, rpe = 6)

        assertThat(executions.observeLinkedActivityIds().first())
            .containsExactlyInAnyOrder("activity-old", "activity-1")
        assertThat(executions.observeLinkedActivityIdsSince(monday).first())
            .containsExactly("activity-1")

        executions.recordManualExecution("$oldMonday-${oldMonday.plusDays(1)}", durationMin = 30, rpe = 5)

        assertThat(executions.observeSince(monday).first().map { it.plannedSessionId })
            .containsExactlyInAnyOrder("2026-11-02-2026-11-02", "2026-11-02-2026-11-03")
        assertThat(executions.observeAll().first()).hasSize(3)
    }

    @Test
    fun `records a manual execution without inventing distance`(): Unit = runBlocking {
        plans.saveWeek(plan())

        val outcome = executions.recordManualExecution(
            plannedSessionId = "2026-11-02-2026-11-02",
            durationMin = 35,
            rpe = 6,
        )

        val execution = (outcome as CompletionOutcome.Recorded).execution
        assertThat(execution.source.name).isEqualTo("MANUAL")
        assertThat(execution.activityId).isNull()
        assertThat(execution.distanceM).isNull()
        assertThat(execution.rpe).isEqualTo(6)
        assertThat(execution.durationSec).isEqualTo(2_100)
        val session = plans.getWeek(monday)?.sessions?.first()
        assertThat(session?.status).isEqualTo(SessionStatus.DONE)
        assertThat(session?.completionEvidence).isEqualTo(CompletionEvidence.MANUAL)
        assertThat(session?.activityId).isNull()
    }

    @Test
    fun `corrects duration and rpe of an orphan noplan manual execution`(): Unit = runBlocking {
        val orphan = executions.recordManualExecution(
            plannedSessionId = "noplan-$monday",
            durationMin = 30,
            rpe = 6,
        ) as CompletionOutcome.Recorded

        val outcome = executions.correctManualExecution(
            executionId = orphan.execution.id,
            durationSec = 2_400,
            rpe = 8,
        )

        val corrected = (outcome as CompletionOutcome.Recorded).execution
        assertThat(corrected.id).isEqualTo(orphan.execution.id)
        assertThat(corrected.plannedSessionId).isEqualTo("noplan-$monday")
        assertThat(corrected.source.name).isEqualTo("MANUAL")
        assertThat(corrected.durationSec).isEqualTo(2_400)
        assertThat(corrected.rpe).isEqualTo(8)
        val stored = executions.getForSession("noplan-$monday")
        assertThat(stored?.durationSec).isEqualTo(2_400)
        assertThat(stored?.rpe).isEqualTo(8)
        // A órfã continua sem linha em planned_sessions: nada foi marcado feito.
        assertThat(database.trainingPlanDao().getSession("noplan-$monday")).isNull()
    }

    @Test
    fun `correction rejects planned activity and unknown executions`(): Unit = runBlocking {
        plans.saveWeek(plan())
        activities.saveImportedActivity(activity())
        val plannedManual = executions.recordManualExecution(
            "2026-11-02-2026-11-02",
            durationMin = 35,
            rpe = 6,
        ) as CompletionOutcome.Recorded
        val activityExecution = executions.recordActivityExecution(
            "2026-11-02-2026-11-03",
            "activity-1",
            Instant.parse("2026-11-02T10:00:00Z"),
            1_800,
            5_000.0,
        ) as CompletionOutcome.Recorded

        assertThat(
            executions.correctManualExecution(plannedManual.execution.id, 2_400, 8),
        ).isInstanceOf(CompletionOutcome.Rejected::class.java)
        assertThat(
            executions.correctManualExecution(activityExecution.execution.id, 2_400, 8),
        ).isInstanceOf(CompletionOutcome.Rejected::class.java)
        assertThat(
            executions.correctManualExecution("execucao-inexistente", 2_400, 8),
        ).isInstanceOf(CompletionOutcome.Rejected::class.java)

        val storedManual = executions.getForSession("2026-11-02-2026-11-02")
        assertThat(storedManual?.durationSec).isEqualTo(2_100)
        assertThat(storedManual?.rpe).isEqualTo(6)
        val storedActivity = executions.getForSession("2026-11-02-2026-11-03")
        assertThat(storedActivity?.durationSec).isEqualTo(1_800)
        assertThat(storedActivity?.source?.name).isEqualTo("ACTIVITY")
    }

    @Test
    fun `replaces a manual record with the imported run`(): Unit = runBlocking {
        plans.saveWeek(plan())
        activities.saveImportedActivity(activity())
        val manual = executions.recordManualExecution(
            "2026-11-02-2026-11-02",
            durationMin = 35,
            rpe = 6,
        ) as CompletionOutcome.Recorded

        val outcome = executions.replaceManualWithActivity(
            plannedSessionId = "2026-11-02-2026-11-02",
            activityId = "activity-1",
            startedAt = Instant.parse("2026-11-02T10:00:00Z"),
            durationSec = 1_800,
            distanceM = 5_000.0,
        )

        assertThat(outcome).isInstanceOf(CompletionOutcome.Recorded::class.java)
        val execution = (outcome as CompletionOutcome.Recorded).execution
        assertThat(execution.id).isEqualTo(manual.execution.id)
        assertThat(execution.source.name).isEqualTo("ACTIVITY")
        assertThat(execution.activityId).isEqualTo("activity-1")
        assertThat(execution.distanceM).isEqualTo(5_000.0)
        // ADR 0107: the manual RPE declared by the athlete survives the correction.
        assertThat(execution.rpe).isEqualTo(6)
        assertThat(executions.getForActivity("activity-1")?.id).isEqualTo(execution.id)
        assertThat(executions.getForSession("2026-11-02-2026-11-02")?.id).isEqualTo(execution.id)

        val session = plans.getWeek(monday)?.sessions?.first()
        assertThat(session?.status).isEqualTo(SessionStatus.DONE)
        assertThat(session?.completionEvidence).isEqualTo(CompletionEvidence.ACTIVITY)
        assertThat(session?.activityId).isEqualTo("activity-1")
        assertThat(session?.executionId).isEqualTo(execution.id)
    }

    @Test
    fun `only a manual completion can be replaced`(): Unit = runBlocking {
        plans.saveWeek(plan())
        activities.saveImportedActivity(activity())

        val planned = executions.replaceManualWithActivity(
            plannedSessionId = "2026-11-02-2026-11-02",
            activityId = "activity-1",
            startedAt = Instant.parse("2026-11-02T10:00:00Z"),
            durationSec = 1_800,
            distanceM = 5_000.0,
        )
        assertThat(planned).isInstanceOf(CompletionOutcome.Rejected::class.java)

        executions.recordActivityExecution(
            "2026-11-02-2026-11-03",
            "activity-1",
            Instant.parse("2026-11-02T10:00:00Z"),
            1_800,
            5_000.0,
        )
        val verified = executions.replaceManualWithActivity(
            plannedSessionId = "2026-11-02-2026-11-03",
            activityId = "activity-1",
            startedAt = Instant.parse("2026-11-02T10:00:00Z"),
            durationSec = 1_800,
            distanceM = 5_000.0,
        )
        assertThat(verified).isInstanceOf(CompletionOutcome.Rejected::class.java)
    }

    @Test
    fun `replacement rejects an activity already linked to another session`(): Unit = runBlocking {
        plans.saveWeek(plan())
        activities.saveImportedActivity(activity())
        executions.recordActivityExecution(
            "2026-11-02-2026-11-03",
            "activity-1",
            Instant.parse("2026-11-02T10:00:00Z"),
            1_800,
            5_000.0,
        )
        executions.recordManualExecution("2026-11-02-2026-11-02", durationMin = 35, rpe = 6)

        val outcome = executions.replaceManualWithActivity(
            plannedSessionId = "2026-11-02-2026-11-02",
            activityId = "activity-1",
            startedAt = Instant.parse("2026-11-02T10:00:00Z"),
            durationSec = 1_800,
            distanceM = 5_000.0,
        )

        assertThat(outcome).isInstanceOf(CompletionOutcome.ActivityAlreadyLinked::class.java)
        val session = plans.getWeek(monday)?.sessions?.first()
        assertThat(session?.completionEvidence).isEqualTo(CompletionEvidence.MANUAL)
        assertThat(session?.activityId).isNull()
    }

    @Test
    fun `an activity cannot be linked to two sessions`(): Unit = runBlocking {
        plans.saveWeek(plan())
        activities.saveImportedActivity(activity())
        executions.recordActivityExecution(
            "2026-11-02-2026-11-02",
            "activity-1",
            Instant.parse("2026-11-02T10:00:00Z"),
            1_800,
            5_000.0,
        )

        val second = executions.recordActivityExecution(
            "2026-11-02-2026-11-03",
            "activity-1",
            Instant.parse("2026-11-02T10:00:00Z"),
            1_800,
            5_000.0,
        )

        assertThat(second).isInstanceOf(CompletionOutcome.ActivityAlreadyLinked::class.java)
        assertThat(plans.getWeek(monday)?.sessions?.last()?.status).isEqualTo(SessionStatus.PLANNED)
    }

    @Test
    fun `an activity linked to a race cannot complete a session`(): Unit = runBlocking {
        plans.saveWeek(plan())
        activities.saveImportedActivity(activity())
        val races = RaceEventRepository(database, clock)
        val race = races.create(NewRaceEvent(RaceDistance.TEN_K, monday)) as RaceEventOutcome.Saved
        races.complete(race.event.id, "activity-1", RaceCompletionSource.AUTO_IMPORT)

        val outcome = executions.recordActivityExecution(
            "2026-11-02-2026-11-02",
            "activity-1",
            Instant.parse("2026-11-02T10:00:00Z"),
            1_800,
            5_000.0,
        )

        assertThat(outcome).isInstanceOf(CompletionOutcome.ActivityAlreadyLinked::class.java)
        assertThat(plans.getWeek(monday)?.sessions?.first()?.status).isEqualTo(SessionStatus.PLANNED)
    }

    @Test
    fun `a race linked activity cannot replace a manual completion`(): Unit = runBlocking {
        plans.saveWeek(plan())
        activities.saveImportedActivity(activity())
        executions.recordManualExecution("2026-11-02-2026-11-02", durationMin = 40, rpe = 5)
        val races = RaceEventRepository(database, clock)
        val race = races.create(NewRaceEvent(RaceDistance.TEN_K, monday)) as RaceEventOutcome.Saved
        races.complete(race.event.id, "activity-1", RaceCompletionSource.AUTO_IMPORT)

        val outcome = executions.replaceManualWithActivity(
            "2026-11-02-2026-11-02",
            "activity-1",
            Instant.parse("2026-11-02T10:00:00Z"),
            1_800,
            5_000.0,
        )

        assertThat(outcome).isInstanceOf(CompletionOutcome.ActivityAlreadyLinked::class.java)
        val session = plans.getWeek(monday)?.sessions?.first()
        assertThat(session?.completionEvidence).isEqualTo(CompletionEvidence.MANUAL)
        assertThat(session?.activityId).isNull()
    }

    @Test
    fun `a session cannot be completed twice`(): Unit = runBlocking {
        plans.saveWeek(plan())
        activities.saveImportedActivity(activity())
        executions.recordActivityExecution(
            "2026-11-02-2026-11-02",
            "activity-1",
            Instant.parse("2026-11-02T10:00:00Z"),
            1_800,
            5_000.0,
        )

        val second = executions.recordManualExecution("2026-11-02-2026-11-02", durationMin = 40, rpe = 5)

        assertThat(second).isInstanceOf(CompletionOutcome.AlreadyCompleted::class.java)
    }

    @Test
    fun `closes a planned session with its reason`(): Unit = runBlocking {
        plans.saveWeek(plan())

        val closed = executions.closeSession(
            "2026-11-02-2026-11-02",
            SessionClosureReason.USER_SKIPPED,
            note = "dor no joelho",
        )

        assertThat(closed).isTrue()
        val session = plans.getWeek(monday)?.sessions?.first()
        assertThat(session?.status).isEqualTo(SessionStatus.CLOSED)
        assertThat(session?.closureReason).isEqualTo(SessionClosureReason.USER_SKIPPED)
        assertThat(session?.skipReason).isEqualTo("dor no joelho")
        assertThat(session?.closedAt).isEqualTo(clock.instant())
        assertThat(executions.recordManualExecution("2026-11-02-2026-11-02", 30, 5))
            .isInstanceOf(CompletionOutcome.AlreadyCompleted::class.java)
    }

    @Test
    fun `repairs a legacy completion and creates its execution`(): Unit = runBlocking {
        plans.saveWeek(legacyPlan())
        activities.saveImportedActivity(activity())

        val outcome = executions.repairLegacyWithActivity(
            plannedSessionId = "2026-11-02-2026-11-02",
            activityId = "activity-1",
            startedAt = Instant.parse("2026-11-02T10:00:00Z"),
            durationSec = 1_800,
            distanceM = 5_000.0,
        )

        assertThat(outcome).isInstanceOf(CompletionOutcome.Recorded::class.java)
        val execution = (outcome as CompletionOutcome.Recorded).execution
        assertThat(execution.source.name).isEqualTo("ACTIVITY")
        assertThat(execution.activityId).isEqualTo("activity-1")
        assertThat(execution.distanceM).isEqualTo(5_000.0)
        assertThat(executions.getForActivity("activity-1")?.id).isEqualTo(execution.id)
        assertThat(executions.getForSession("2026-11-02-2026-11-02")?.id).isEqualTo(execution.id)

        val session = plans.getWeek(monday)?.sessions?.first()
        assertThat(session?.status).isEqualTo(SessionStatus.DONE)
        assertThat(session?.completionEvidence).isEqualTo(CompletionEvidence.ACTIVITY)
        assertThat(session?.activityId).isEqualTo("activity-1")
        assertThat(session?.executionId).isEqualTo(execution.id)
        assertThat(database.trainingPlanDao().getSession("2026-11-02-2026-11-02")?.completedAt)
            .isEqualTo(clock.millis())
    }

    @Test
    fun `legacy repair only accepts an unlinked legacy completion`(): Unit = runBlocking {
        plans.saveWeek(plan())
        activities.saveImportedActivity(activity())
        val planned = executions.repairLegacyWithActivity(
            "2026-11-02-2026-11-02",
            "activity-1",
            Instant.parse("2026-11-02T10:00:00Z"),
            1_800,
            5_000.0,
        )
        assertThat(planned).isInstanceOf(CompletionOutcome.Rejected::class.java)

        plans.saveWeek(
            plan().copy(
                sessions = listOf(
                    session(monday).copy(
                        status = SessionStatus.DONE,
                        completionEvidence = CompletionEvidence.MANUAL,
                    ),
                    session(monday.plusDays(1)),
                ),
            ),
        )
        val manual = executions.repairLegacyWithActivity(
            "2026-11-02-2026-11-02",
            "activity-1",
            Instant.parse("2026-11-02T10:00:00Z"),
            1_800,
            5_000.0,
        )
        assertThat(manual).isInstanceOf(CompletionOutcome.Rejected::class.java)

        plans.saveWeek(
            plan().copy(
                sessions = listOf(
                    legacySession(monday, activityId = "activity-1"),
                    session(monday.plusDays(1)),
                ),
            ),
        )
        val suspended = executions.repairLegacyWithActivity(
            "2026-11-02-2026-11-02",
            "activity-1",
            Instant.parse("2026-11-02T10:00:00Z"),
            1_800,
            5_000.0,
        )
        assertThat(suspended).isInstanceOf(CompletionOutcome.Rejected::class.java)
    }

    @Test
    fun `legacy repair rejects an activity already linked to another session`(): Unit = runBlocking {
        plans.saveWeek(
            legacyPlan().copy(
                sessions = listOf(
                    legacySession(monday),
                    session(monday.plusDays(1)),
                ),
            ),
        )
        activities.saveImportedActivity(activity())
        executions.recordActivityExecution(
            "2026-11-02-2026-11-03",
            "activity-1",
            Instant.parse("2026-11-02T10:00:00Z"),
            1_800,
            5_000.0,
        )

        val outcome = executions.repairLegacyWithActivity(
            "2026-11-02-2026-11-02",
            "activity-1",
            Instant.parse("2026-11-02T10:00:00Z"),
            1_800,
            5_000.0,
        )

        assertThat(outcome).isInstanceOf(CompletionOutcome.ActivityAlreadyLinked::class.java)
        val session = plans.getWeek(monday)?.sessions?.first()
        assertThat(session?.completionEvidence).isEqualTo(CompletionEvidence.LEGACY_UNVERIFIED)
        assertThat(session?.activityId).isNull()
    }

    @Test
    fun `legacy repair keeps migrated history from other days untouched`(): Unit = runBlocking {
        val previousMonday = monday.minusWeeks(1)
        plans.saveWeek(
            WeeklyPlan(
                weekStart = previousMonday,
                sessions = listOf(legacySession(previousMonday)),
                weeklyMinutes = 40,
                longRunMinutes = null,
                qualityCount = 0,
                rationale = "Histórico.",
                confidence = DataConfidence.MEDIUM,
                ruleIds = listOf("R-ZONE-01"),
                evidenceIds = listOf("EV-SEILER-2010"),
            ),
        )
        plans.saveWeek(legacyPlan())
        activities.saveImportedActivity(activity())

        executions.repairLegacyWithActivity(
            "2026-11-02-2026-11-02",
            "activity-1",
            Instant.parse("2026-11-02T10:00:00Z"),
            1_800,
            5_000.0,
        )

        val migrated = plans.getWeek(previousMonday)?.sessions?.single()
        assertThat(migrated?.completionEvidence).isEqualTo(CompletionEvidence.LEGACY_UNVERIFIED)
        assertThat(migrated?.activityId).isNull()
        assertThat(migrated?.executionId).isNull()
        assertThat(executions.getForSession("$previousMonday-$previousMonday")).isNull()
    }

    @Test
    fun `trash suspends evidence, restore returns it and purge removes the link`(): Unit = runBlocking {
        plans.saveWeek(plan())
        activities.saveImportedActivity(activity())
        executions.recordActivityExecution(
            "2026-11-02-2026-11-02",
            "activity-1",
            Instant.parse("2026-11-02T10:00:00Z"),
            1_800,
            5_000.0,
        )

        activities.deleteActivity("activity-1")
        val suspended = plans.getWeek(monday)?.sessions?.first()
        assertThat(suspended?.completionEvidence).isEqualTo(CompletionEvidence.LEGACY_UNVERIFIED)
        assertThat(suspended?.activityId).isEqualTo("activity-1")

        activities.restoreActivity("activity-1")
        val restored = plans.getWeek(monday)?.sessions?.first()
        assertThat(restored?.completionEvidence).isEqualTo(CompletionEvidence.ACTIVITY)

        activities.deleteActivity("activity-1")
        activities.purgeActivity("activity-1")
        val purged = plans.getWeek(monday)?.sessions?.first()
        assertThat(purged?.status).isEqualTo(SessionStatus.DONE)
        assertThat(purged?.completionEvidence).isEqualTo(CompletionEvidence.LEGACY_UNVERIFIED)
        assertThat(purged?.activityId).isNull()
        assertThat(purged?.executionId).isNull()
        assertThat(database.sessionExecutionDao().getAll()).isEmpty()
    }

    private fun plan() = WeeklyPlan(
        weekStart = monday,
        sessions = listOf(
            session(monday),
            session(monday.plusDays(1)),
        ),
        weeklyMinutes = 60,
        longRunMinutes = null,
        qualityCount = 0,
        rationale = "Plano.",
        confidence = DataConfidence.MEDIUM,
        ruleIds = listOf("R-ZONE-01"),
        evidenceIds = listOf("EV-SEILER-2010"),
    )

    private fun legacyPlan() = plan().copy(
        sessions = listOf(
            legacySession(monday),
            session(monday.plusDays(1)),
        ),
    )

    private fun legacySession(date: LocalDate, activityId: String? = null) = session(date).copy(
        status = SessionStatus.DONE,
        completionEvidence = CompletionEvidence.LEGACY_UNVERIFIED,
        activityId = activityId,
    )

    private fun session(date: LocalDate) = PlannedSession(
        date = date,
        type = WorkoutType.EASY,
        title = "Fácil",
        durationMin = 30,
        rationale = "Base.",
        ruleIds = listOf("R-ZONE-01"),
        evidenceIds = listOf("EV-SEILER-2010"),
    )

    private fun activity() = ImportedActivity(
        source = ActivitySource.FIT,
        sport = Sport.RUNNING,
        startTime = Instant.parse("2026-11-02T10:00:00Z"),
        durationSec = 1_800,
        distanceM = 5_000.0,
        averagePace = Pace.fromSecondsPerKm(360),
    )
}
