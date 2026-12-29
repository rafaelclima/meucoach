package com.meucoach.app.ui.guided

import android.content.Context
import android.os.Looper
import androidx.lifecycle.viewModelScope
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.meucoach.app.application.CompleteSession
import com.meucoach.app.application.GradeWorkoutUseCase
import com.meucoach.app.time.FakeTimeProvider
import com.meucoach.app.time.TimeProvider
import com.meucoach.core.data.db.MeuCoachDatabase
import com.meucoach.core.data.db.entity.plannedSessionId
import com.meucoach.core.data.guided.GuidedPhase
import com.meucoach.core.data.guided.GuidedSessionState
import com.meucoach.core.data.guided.GuidedSessionStore
import com.meucoach.core.data.repository.ActivityRepository
import com.meucoach.core.data.repository.DailyPrescriptionRepository
import com.meucoach.core.data.repository.RaceEventRepository
import com.meucoach.core.data.repository.SessionExecutionRepository
import com.meucoach.core.data.repository.TrainingPlanRepository
import com.meucoach.core.domain.feedback.WorkoutStars
import com.meucoach.core.domain.prescription.PlannedSession
import com.meucoach.core.domain.prescription.PrescriptionTargets
import com.meucoach.core.domain.prescription.SessionStatus
import com.meucoach.core.domain.prescription.TargetKind
import com.meucoach.core.domain.prescription.WeeklyPlan
import com.meucoach.core.domain.prescription.WorkoutStep
import com.meucoach.core.domain.prescription.WorkoutType
import com.meucoach.core.model.ActivityModality
import com.meucoach.core.model.CompletionEvidence
import com.meucoach.core.model.DataConfidence
import com.meucoach.core.model.ExecutionSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.assertj.core.api.Assertions.assertThat
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

private class FakeGuidedSessionStore : GuidedSessionStore {
    var stored: GuidedSessionState? = null

    override suspend fun load(): GuidedSessionState? = stored

    override suspend fun save(state: GuidedSessionState) {
        stored = state
    }

    override suspend fun clear() {
        stored = null
    }
}

private class FakeCueVibrator : GuidedCueVibrator(ApplicationProvider.getApplicationContext()) {
    var pulses = 0

    override fun pulse() {
        pulses++
    }
}

private class FakeForegroundController : GuidedForegroundController(ApplicationProvider.getApplicationContext()) {
    var starts = 0
    var updates = 0
    var stops = 0
    var lastTitle: String? = null
    var lastText: String? = null

    override fun start(title: String, text: String) {
        starts++
        lastTitle = title
        lastText = text
    }

    override fun update(title: String, text: String) {
        updates++
        lastTitle = title
        lastText = text
    }

    override fun stop() {
        stops++
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class GuidedSessionViewModelTest {
    private lateinit var dispatcher: TestDispatcher
    private lateinit var database: MeuCoachDatabase
    private lateinit var plans: TrainingPlanRepository
    private lateinit var activities: ActivityRepository
    private lateinit var executions: SessionExecutionRepository
    private lateinit var prescriptions: DailyPrescriptionRepository
    private lateinit var raceEvents: RaceEventRepository
    private var nextActivityId = 0
    private val viewModels = mutableListOf<GuidedSessionViewModel>()

    @Before
    fun setUp() {
        dispatcher = UnconfinedTestDispatcher()
        Dispatchers.setMain(dispatcher)
        shadowOf(Looper.getMainLooper()).idle()
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room
            .inMemoryDatabaseBuilder(context, MeuCoachDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val clock = Clock.fixed(T0, ZoneOffset.UTC)
        plans = TrainingPlanRepository(database, clock)
        activities = ActivityRepository(
            database = database,
            clock = clock,
            zoneId = ZoneId.of("America/Sao_Paulo"),
            idGenerator = { "activity-${++nextActivityId}" },
        )
        executions = SessionExecutionRepository(database)
        prescriptions = DailyPrescriptionRepository(database, clock)
        raceEvents = RaceEventRepository(database, clock)
        runBlocking { plans.saveWeek(weeklyPlan()) }
    }

    @After
    fun tearDown() {
        viewModels.forEach { it.viewModelScope.cancel() }
        runBlocking {
            viewModels.forEach { it.viewModelScope.coroutineContext[Job]?.children?.toList()?.joinAll() }
        }
        viewModels.clear()
        shadowOf(Looper.getMainLooper()).idle()
        database.close()
        Dispatchers.resetMain()
    }

    @Test
    fun `pause freezes the net elapsed and resume continues it`(): Unit = runBlocking {
        val store = FakeGuidedSessionStore()
        val time = timeProvider()
        val viewModel = createViewModel(store, time)
        viewModel.start(SESSION_ID, TODAY, twoSteps(), ActivityModality.TREADMILL, totalDurationMin = 20)
        var active = awaitActive(viewModel)
        assertThat(active.netElapsedSec).isEqualTo(0)
        assertThat(active.phase).isEqualTo(GuidedPhase.RUNNING)

        time.setNow(T0.plusSeconds(120))
        tick()
        active = viewModel.uiState.value as GuidedUiState.Active
        assertThat(active.netElapsedSec).isEqualTo(120)
        assertThat(active.currentStepIndex).isEqualTo(0)
        assertThat(active.stepElapsedSec).isEqualTo(120)
        assertThat(active.stepRemainingSec).isEqualTo(480)

        viewModel.pause()
        active = awaitActive(viewModel) { it.phase == GuidedPhase.PAUSED }
        assertThat(active.netElapsedSec).isEqualTo(120)
        assertThat(store.stored?.phase).isEqualTo(GuidedPhase.PAUSED)

        time.setNow(T0.plusSeconds(300))
        tick()
        active = viewModel.uiState.value as GuidedUiState.Active
        assertThat(active.netElapsedSec).isEqualTo(120)

        viewModel.resume()
        active = awaitActive(viewModel) { it.phase == GuidedPhase.RUNNING }

        time.setNow(T0.plusSeconds(360))
        tick()
        active = viewModel.uiState.value as GuidedUiState.Active
        assertThat(active.netElapsedSec).isEqualTo(180)
    }

    @Test
    fun `current step turns by accumulated durations`(): Unit = runBlocking {
        val store = FakeGuidedSessionStore()
        val time = timeProvider()
        val viewModel = createViewModel(store, time)
        viewModel.start(
            SESSION_ID,
            TODAY,
            listOf(WorkoutStep("A", 60), WorkoutStep("B", 60)),
            ActivityModality.OUTDOOR,
            totalDurationMin = 2,
        )
        awaitActive(viewModel)

        time.setNow(T0.plusSeconds(59))
        tick()
        var active = viewModel.uiState.value as GuidedUiState.Active
        assertThat(active.currentStepIndex).isEqualTo(0)
        assertThat(active.stepRemainingSec).isEqualTo(1)

        time.setNow(T0.plusSeconds(60))
        tick()
        active = viewModel.uiState.value as GuidedUiState.Active
        assertThat(active.currentStepIndex).isEqualTo(1)
        assertThat(active.stepElapsedSec).isEqualTo(0)
        assertThat(active.stepRemainingSec).isEqualTo(60)

        time.setNow(T0.plusSeconds(180))
        tick()
        active = viewModel.uiState.value as GuidedUiState.Active
        assertThat(active.currentStepIndex).isEqualTo(1)
        assertThat(active.stepElapsedSec).isEqualTo(60)
        assertThat(active.stepRemainingSec).isEqualTo(0)
    }

    @Test
    fun `finish records a guided execution and clears the store`(): Unit = runBlocking {
        val store = FakeGuidedSessionStore()
        val time = timeProvider()
        val viewModel = createViewModel(store, time)
        viewModel.start(SESSION_ID, TODAY, twoSteps(), ActivityModality.TREADMILL, totalDurationMin = 20)
        awaitActive(viewModel)

        time.setNow(T0.plusSeconds(120))
        viewModel.pause()
        awaitActive(viewModel) { it.phase == GuidedPhase.PAUSED }
        time.setNow(T0.plusSeconds(300))
        viewModel.resume()
        awaitActive(viewModel) { it.phase == GuidedPhase.RUNNING }

        time.setNow(T0.plusSeconds(720))
        viewModel.finish(rpe = 6)
        val finished = withTimeout(10_000) {
            viewModel.uiState.first { it is GuidedUiState.Finished }
        } as GuidedUiState.Finished

        val execution = finished.execution
        assertThat(execution.source).isEqualTo(ExecutionSource.GUIDED)
        assertThat(execution.startedAt).isEqualTo(T0)
        assertThat(execution.endedAt).isEqualTo(T0.plusSeconds(720))
        assertThat(execution.durationSec).isEqualTo(540)
        assertThat(execution.distanceM).isNull()
        assertThat(execution.activityId).isNull()
        assertThat(execution.rpe).isEqualTo(6)
        assertThat(execution.modality).isEqualTo(ActivityModality.TREADMILL)
        assertThat(execution.pauses).hasSize(1)
        assertThat(execution.pauses.single().startedAt).isEqualTo(T0.plusSeconds(120))
        assertThat(execution.pauses.single().endedAt).isEqualTo(T0.plusSeconds(300))

        assertThat(store.stored).isNull()
        assertThat(database.sessionExecutionDao().getAll()).hasSize(1)
        val session = plans.getWeek(WEEK_START)?.sessions?.single()
        assertThat(session?.status).isEqualTo(SessionStatus.DONE)
        assertThat(session?.completionEvidence).isEqualTo(CompletionEvidence.GUIDED)
    }

    @Test
    fun `finish arms the celebration with the guided grade and keeps the execution`(): Unit = runBlocking {
        // An RPE-only prescription at the finished duration/RPE grades the
        // guided execution with stars (ADR 0111 amendment: guided is timed
        // by the app, so volume and effort are measured dimensions).
        val gradedPlan = weeklyPlan()
        plans.saveWeek(
            gradedPlan.copy(
                sessions = gradedPlan.sessions.map { session ->
                    session.copy(
                        targets = PrescriptionTargets(rpe = 4, primary = TargetKind.RPE),
                    )
                },
            ),
        )
        val store = FakeGuidedSessionStore()
        val time = timeProvider()
        val grader = GradeWorkoutUseCase(activities, executions, prescriptions, plans)
        val viewModel = createViewModel(store, time, gradeWorkout = grader)
        viewModel.start(SESSION_ID, TODAY, twoSteps(), ActivityModality.TREADMILL, totalDurationMin = 20)
        awaitActive(viewModel)

        time.setNow(T0.plusSeconds(2_400))
        viewModel.finish(rpe = 4)
        val finished = withTimeout(10_000) {
            viewModel.uiState.first { it is GuidedUiState.Finished }
        } as GuidedUiState.Finished

        assertThat(finished.celebration?.stars).isEqualTo(WorkoutStars(5))
        assertThat(finished.celebration?.notGradedReason).isNull()
        assertThat(finished.execution.source).isEqualTo(ExecutionSource.GUIDED)
        assertThat(store.stored).isNull()
        assertThat(database.sessionExecutionDao().getAll()).hasSize(1)
    }

    @Test
    fun `finish with a failing grader keeps the plain finished state`(): Unit = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val brokenDb = Room
            .inMemoryDatabaseBuilder(context, MeuCoachDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val brokenClock = Clock.fixed(T0, ZoneOffset.UTC)
        val brokenGrader = GradeWorkoutUseCase(
            ActivityRepository(
                database = brokenDb,
                clock = brokenClock,
                zoneId = ZoneId.of("America/Sao_Paulo"),
                idGenerator = { "broken-activity" },
            ),
            SessionExecutionRepository(brokenDb),
            DailyPrescriptionRepository(brokenDb, brokenClock),
            TrainingPlanRepository(brokenDb, brokenClock),
        )
        brokenDb.close()

        val store = FakeGuidedSessionStore()
        val time = timeProvider()
        val viewModel = createViewModel(store, time, gradeWorkout = brokenGrader)
        viewModel.start(SESSION_ID, TODAY, twoSteps(), ActivityModality.TREADMILL, totalDurationMin = 20)
        awaitActive(viewModel)

        time.setNow(T0.plusSeconds(120))
        viewModel.finish(rpe = 6)
        val finished = withTimeout(10_000) {
            viewModel.uiState.first { it is GuidedUiState.Finished }
        } as GuidedUiState.Finished

        // The celebration never blocks or reverts the persisted completion:
        // no grade armed, so the route exits exactly as before.
        assertThat(finished.celebration).isNull()
        assertThat(finished.execution.source).isEqualTo(ExecutionSource.GUIDED)
        assertThat(database.sessionExecutionDao().getAll()).hasSize(1)
    }

    @Test
    fun `cancel discards the session without any execution`(): Unit = runBlocking {
        val store = FakeGuidedSessionStore()
        val time = timeProvider()
        val viewModel = createViewModel(store, time)
        viewModel.start(SESSION_ID, TODAY, twoSteps(), ActivityModality.TREADMILL, totalDurationMin = 20)
        awaitActive(viewModel)

        time.setNow(T0.plusSeconds(120))
        tick()
        viewModel.cancel()

        assertThat(withTimeout(10_000) { viewModel.uiState.first { it is GuidedUiState.Idle } })
            .isEqualTo(GuidedUiState.Idle)
        assertThat(store.stored).isNull()
        assertThat(database.sessionExecutionDao().getAll()).isEmpty()
        val session = plans.getWeek(WEEK_START)?.sessions?.single()
        assertThat(session?.status).isEqualTo(SessionStatus.PLANNED)
        assertThat(session?.completionEvidence).isNull()
    }

    @Test
    fun `restore of a running session comes back paused and dead time does not count`(): Unit = runBlocking {
        val store = FakeGuidedSessionStore()
        store.stored = GuidedSessionState(
            plannedSessionId = SESSION_ID,
            date = TODAY,
            startedAtEpochMs = T0.toEpochMilli(),
            pauses = emptyList(),
            phase = GuidedPhase.RUNNING,
            modality = ActivityModality.TREADMILL,
            updatedAtEpochMs = T0.plusSeconds(60).toEpochMilli(),
            steps = listOf(WorkoutStep("Sessão completa", 3_600)),
            totalDurationMin = 60,
        )
        val time = timeProvider(T0.plusSeconds(3_600))
        val viewModel = createViewModel(store, time)

        val active = awaitActive(viewModel)
        assertThat(active.phase).isEqualTo(GuidedPhase.PAUSED)
        assertThat(active.netElapsedSec).isEqualTo(60)
        assertThat(active.snapshot.pauses).hasSize(1)
        assertThat(active.snapshot.pauses.single().startedAtEpochMs)
            .isEqualTo(T0.plusSeconds(60).toEpochMilli())
        assertThat(active.snapshot.pauses.single().endedAtEpochMs).isNull()
        assertThat(store.stored?.phase).isEqualTo(GuidedPhase.PAUSED)

        time.setNow(T0.plusSeconds(3_660))
        viewModel.resume()
        awaitActive(viewModel) { it.phase == GuidedPhase.RUNNING }
        tick()
        val resumed = viewModel.uiState.value as GuidedUiState.Active
        assertThat(resumed.netElapsedSec).isEqualTo(60)
    }

    @Test
    fun `starting another session is refused and keeps the current one`(): Unit = runBlocking {
        val store = FakeGuidedSessionStore()
        val time = timeProvider()
        val viewModel = createViewModel(store, time)
        viewModel.start(SESSION_ID, TODAY, twoSteps(), ActivityModality.TREADMILL, totalDurationMin = 20)
        awaitActive(viewModel)

        viewModel.start(
            plannedSessionId = "2026-11-02-2026-11-04",
            date = TODAY.plusDays(2),
            steps = twoSteps(),
            modality = ActivityModality.OUTDOOR,
            totalDurationMin = 20,
        )
        val active = awaitActive(viewModel) { it.errorMessage != null }

        assertThat(active.snapshot.plannedSessionId).isEqualTo(SESSION_ID)
        assertThat(active.errorMessage).contains("sessão guiada em andamento")
        assertThat(store.stored?.plannedSessionId).isEqualTo(SESSION_ID)
    }

    @Test
    fun `starting the same session again reuses the persisted start`(): Unit = runBlocking {
        val store = FakeGuidedSessionStore()
        val time = timeProvider()
        val viewModel = createViewModel(store, time)
        viewModel.start(SESSION_ID, TODAY, twoSteps(), ActivityModality.TREADMILL, totalDurationMin = 20)
        awaitActive(viewModel)

        time.setNow(T0.plusSeconds(120))
        tick()
        viewModel.start(SESSION_ID, TODAY, twoSteps(), ActivityModality.TREADMILL, totalDurationMin = 20)
        val active = awaitActive(viewModel)

        assertThat(active.snapshot.startedAtEpochMs).isEqualTo(T0.toEpochMilli())
        assertThat(active.netElapsedSec).isEqualTo(120)
        assertThat(store.stored?.startedAtEpochMs).isEqualTo(T0.toEpochMilli())
    }

    @Test
    fun `finish with zero net keeps the session active with the refusal`() = runBlocking {
        val store = FakeGuidedSessionStore()
        val time = timeProvider()
        val viewModel = createViewModel(store, time)
        viewModel.start(SESSION_ID, TODAY, twoSteps(), ActivityModality.TREADMILL, totalDurationMin = 20)
        awaitActive(viewModel)

        viewModel.finish(rpe = 6)
        val active = awaitActive(viewModel) { it.errorMessage != null }

        assertThat(active.errorMessage).contains("tempo líquido")
        assertThat(store.stored).isNotNull
        assertThat(database.sessionExecutionDao().getAll()).isEmpty()
    }

    @Test
    fun `step turn pulses once when cues are enabled`(): Unit = runBlocking {
        val store = FakeGuidedSessionStore()
        val cue = FakeCueVibrator()
        val time = timeProvider()
        val viewModel = createViewModel(store, time, cueVibrator = cue)
        viewModel.start(
            SESSION_ID,
            TODAY,
            listOf(WorkoutStep("A", 60), WorkoutStep("B", 60)),
            ActivityModality.OUTDOOR,
            totalDurationMin = 2,
        )
        awaitActive(viewModel)

        viewModel.setCuesEnabled(true)
        val enabled = awaitActive(viewModel) { it.snapshot.cuesEnabled }
        assertThat(enabled.snapshot.cuesEnabled).isTrue()
        assertThat(store.stored?.cuesEnabled).isTrue()
        assertThat(cue.pulses).isEqualTo(0)

        time.setNow(T0.plusSeconds(60))
        tick()
        val turned = viewModel.uiState.value as GuidedUiState.Active
        assertThat(turned.currentStepIndex).isEqualTo(1)
        assertThat(cue.pulses).isEqualTo(1)

        time.setNow(T0.plusSeconds(90))
        tick()
        assertThat(cue.pulses).isEqualTo(1)
    }

    @Test
    fun `cues off by default never pulse on turn or finish`(): Unit = runBlocking {
        val store = FakeGuidedSessionStore()
        val cue = FakeCueVibrator()
        val time = timeProvider()
        val viewModel = createViewModel(store, time, cueVibrator = cue)
        viewModel.start(
            SESSION_ID,
            TODAY,
            listOf(WorkoutStep("A", 60), WorkoutStep("B", 60)),
            ActivityModality.OUTDOOR,
            totalDurationMin = 2,
        )
        val started = awaitActive(viewModel)
        assertThat(started.snapshot.cuesEnabled).isFalse()

        time.setNow(T0.plusSeconds(60))
        tick()
        assertThat((viewModel.uiState.value as GuidedUiState.Active).currentStepIndex).isEqualTo(1)
        assertThat(cue.pulses).isEqualTo(0)

        time.setNow(T0.plusSeconds(120))
        viewModel.finish(rpe = 5)
        withTimeout(10_000) { viewModel.uiState.first { it is GuidedUiState.Finished } }
        assertThat(cue.pulses).isEqualTo(0)
    }

    @Test
    fun `finish pulses once when cues are enabled`(): Unit = runBlocking {
        val store = FakeGuidedSessionStore()
        val cue = FakeCueVibrator()
        val time = timeProvider()
        val viewModel = createViewModel(store, time, cueVibrator = cue)
        viewModel.start(SESSION_ID, TODAY, twoSteps(), ActivityModality.TREADMILL, totalDurationMin = 20)
        awaitActive(viewModel)
        viewModel.setCuesEnabled(true)
        awaitActive(viewModel) { it.snapshot.cuesEnabled }

        time.setNow(T0.plusSeconds(120))
        viewModel.finish(rpe = 6)
        withTimeout(10_000) { viewModel.uiState.first { it is GuidedUiState.Finished } }

        assertThat(cue.pulses).isEqualTo(1)
    }

    @Test
    fun `foreground starts running, updates on step turn and stops on finish`(): Unit = runBlocking {
        val store = FakeGuidedSessionStore()
        val foreground = FakeForegroundController()
        val time = timeProvider()
        val viewModel = createViewModel(store, time, foregroundController = foreground)
        viewModel.start(
            SESSION_ID,
            TODAY,
            listOf(WorkoutStep("Aqueça", 60), WorkoutStep("Corra", 600)),
            ActivityModality.OUTDOOR,
            totalDurationMin = 11,
        )
        awaitActive(viewModel)
        assertThat(foreground.starts).isEqualTo(1)
        assertThat(foreground.updates).isEqualTo(0)
        assertThat(foreground.lastText).contains("Passo 1 de 2")

        time.setNow(T0.plusSeconds(60))
        tick()
        assertThat(foreground.starts).isEqualTo(1)
        assertThat(foreground.updates).isEqualTo(1)
        assertThat(foreground.lastText).contains("Passo 2 de 2")

        time.setNow(T0.plusSeconds(90))
        tick()
        assertThat(foreground.updates).isEqualTo(1)

        viewModel.finish(rpe = 5)
        withTimeout(10_000) { viewModel.uiState.first { it is GuidedUiState.Finished } }
        assertThat(foreground.stops).isEqualTo(1)
    }

    private fun tick() {
        // Two periods: boundary-proof against a delay landing exactly on the
        // advance target. Extra ticks are harmless — the net is re-derived
        // from the fake clock on every tick.
        dispatcher.scheduler.advanceTimeBy(2 * TICK_INTERVAL_MS)
        dispatcher.scheduler.runCurrent()
    }

    private suspend fun awaitActive(
        viewModel: GuidedSessionViewModel,
        predicate: (GuidedUiState.Active) -> Boolean = { true },
    ): GuidedUiState.Active = withTimeout(10_000) {
        viewModel.uiState.first { it is GuidedUiState.Active && predicate(it) }
    } as GuidedUiState.Active

    private fun createViewModel(
        store: GuidedSessionStore,
        time: TimeProvider,
        cueVibrator: GuidedCueVibrator = FakeCueVibrator(),
        foregroundController: GuidedForegroundController = FakeForegroundController(),
        gradeWorkout: GradeWorkoutUseCase? = null,
    ): GuidedSessionViewModel {
        val viewModel = GuidedSessionViewModel(
            store = store,
            completeSession = CompleteSession(plans, activities, executions, raceEvents),
            timeProvider = time,
            cueVibrator = cueVibrator,
            foregroundController = foregroundController,
            gradeWorkout = gradeWorkout,
        )
        viewModels += viewModel
        return viewModel
    }

    private fun timeProvider(instant: Instant = T0): FakeTimeProvider =
        FakeTimeProvider(instant, ZoneId.of("America/Sao_Paulo"))

    private fun twoSteps() = listOf(
        WorkoutStep("Aqueça 5 min.", durationSec = 600),
        WorkoutStep("Corra 10 min.", durationSec = 600),
    )

    private fun weeklyPlan() = WeeklyPlan(
        weekStart = WEEK_START,
        sessions = listOf(
            PlannedSession(
                date = TODAY,
                type = WorkoutType.EASY,
                title = "Fácil e conversável",
                durationMin = 40,
                rationale = "Base.",
                ruleIds = listOf("R-ZONE-01"),
                evidenceIds = listOf("EV-SEILER-2010"),
            ),
        ),
        weeklyMinutes = 40,
        longRunMinutes = null,
        qualityCount = 0,
        rationale = "Semana de teste.",
        confidence = DataConfidence.MEDIUM,
        ruleIds = listOf("R-ZONE-01"),
        evidenceIds = listOf("EV-SEILER-2010"),
    )

    private companion object {
        val T0: Instant = Instant.parse("2026-11-02T12:00:00Z")
        val TODAY: LocalDate = LocalDate.of(2026, 11, 2)
        val WEEK_START: LocalDate = TODAY
        val SESSION_ID: String = plannedSessionId(WEEK_START, TODAY)
        const val TICK_INTERVAL_MS = 500L
    }
}
