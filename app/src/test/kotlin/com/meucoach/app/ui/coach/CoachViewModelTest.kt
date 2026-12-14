package com.meucoach.app.ui.coach

import android.content.Context
import android.os.Looper
import androidx.lifecycle.viewModelScope
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.meucoach.app.application.ApplyReplan
import com.meucoach.app.application.EvaluateReplan
import com.meucoach.app.application.REPLAN_TODAY
import com.meucoach.app.application.REPLAN_WEEK_START
import com.meucoach.app.application.ReplanContextBuilder
import com.meucoach.app.application.TrainingSignalSource
import com.meucoach.app.application.UndoReplan
import com.meucoach.app.application.UndoSessionAnticipation
import com.meucoach.app.application.easySession
import com.meucoach.app.application.qualitySession
import com.meucoach.app.application.replanCheckIn
import com.meucoach.app.application.replanPlan
import com.meucoach.app.application.replanProfile
import com.meucoach.app.coach.CoachConsentStore
import com.meucoach.app.coach.CoachGuardsContext
import com.meucoach.app.coach.CoachLastRunData
import com.meucoach.app.coach.CoachLastRunSource
import com.meucoach.app.coach.CoachNewRunStore
import com.meucoach.app.coach.CoachNextContext
import com.meucoach.app.coach.CoachPlanContext
import com.meucoach.app.coach.CoachPreferences
import com.meucoach.app.coach.CoachProgressContext
import com.meucoach.app.coach.CoachSources
import com.meucoach.app.coach.CoachStageSource
import com.meucoach.app.coach.CoachTodayWorkoutData
import com.meucoach.app.coach.CoachTodayWorkoutSource
import com.meucoach.app.replan.ProfilePlanEvaluationStore
import com.meucoach.app.replan.ReplanControllerFactory
import com.meucoach.app.replan.ReplanOperations
import com.meucoach.app.replan.ReplanSuggestionStore
import com.meucoach.app.time.FakeTimeProvider
import com.meucoach.app.time.TimeProvider
import com.meucoach.app.ui.replan.LessTimeChange
import com.meucoach.core.data.coach.CoachCapabilitySource
import com.meucoach.core.data.coach.CoachDeviceCapability
import com.meucoach.core.data.coach.CoachMemoryRepository
import com.meucoach.core.data.coach.CoachRuntimeTier
import com.meucoach.core.data.coach.DisabledCoachApi
import com.meucoach.core.data.coach.FakeCoachApi
import com.meucoach.core.data.db.MeuCoachDatabase
import com.meucoach.core.data.repository.ActivityRepository
import com.meucoach.core.data.repository.CheckInRepository
import com.meucoach.core.data.repository.DailyMetricsRepository
import com.meucoach.core.data.repository.ProfileRepository
import com.meucoach.core.data.repository.RaceEventRepository
import com.meucoach.core.data.repository.SessionExecutionRepository
import com.meucoach.core.data.repository.StoredActivity
import com.meucoach.core.data.repository.TrainingPlanRepository
import com.meucoach.core.data.start.StartToRunStore
import com.meucoach.core.domain.briefing.SessionBriefingEngine
import com.meucoach.core.domain.coach.ChatTurn
import com.meucoach.core.domain.coach.CoachAnswerMode
import com.meucoach.core.domain.coach.CoachExecution
import com.meucoach.core.domain.coach.CoachFreeAnswerPrompt
import com.meucoach.core.domain.coach.CoachMessageKind
import com.meucoach.core.domain.coach.CoachNextSubject
import com.meucoach.core.domain.coach.CoachRawResponse
import com.meucoach.core.domain.coach.CoachSection
import com.meucoach.core.domain.coach.CoachStageContext
import com.meucoach.core.domain.coach.FreeInputIntent
import com.meucoach.core.domain.feedback.SessionComparisonCalculator
import com.meucoach.core.domain.prescription.BlockKind
import com.meucoach.core.domain.prescription.DailyPrescription
import com.meucoach.core.domain.prescription.PlannedSession
import com.meucoach.core.domain.prescription.PrescriptionTargets
import com.meucoach.core.domain.prescription.SessionStatus
import com.meucoach.core.domain.prescription.TargetKind
import com.meucoach.core.domain.prescription.WeeklyPlan
import com.meucoach.core.domain.prescription.WeeklyPlanGenerator
import com.meucoach.core.domain.prescription.WorkoutBlock
import com.meucoach.core.domain.prescription.WorkoutStructure
import com.meucoach.core.domain.prescription.WorkoutType
import com.meucoach.core.domain.replan.PlanReplanner
import com.meucoach.core.domain.review.WeeklyAdherence
import com.meucoach.core.domain.review.WeeklyReview
import com.meucoach.core.domain.review.WeeklyReviewObservation
import com.meucoach.core.domain.review.WeeklyReviewObservationKind
import com.meucoach.core.domain.review.WeeklyReviewStatus
import com.meucoach.core.domain.review.WeeklyVolume
import com.meucoach.core.model.ActivitySource
import com.meucoach.core.model.ActivitySummary
import com.meucoach.core.model.CompletionEvidence
import com.meucoach.core.model.DataConfidence
import com.meucoach.core.model.Distance
import com.meucoach.core.model.ImportedActivity
import com.meucoach.core.model.Pace
import com.meucoach.core.model.Sport
import com.meucoach.core.model.WeeklyAvailability
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.assertj.core.api.Assertions.assertThat
import org.junit.After
import org.junit.AfterClass
import org.junit.Before
import org.junit.BeforeClass
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.io.IOException
import java.time.Clock
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class CoachViewModelTest {
    @OptIn(ExperimentalCoroutinesApi::class)
    companion object {
        private val dispatcher = UnconfinedTestDispatcher()

        @BeforeClass
        @JvmStatic
        fun setUpClass() {
            Dispatchers.setMain(dispatcher)
        }

        @AfterClass
        @JvmStatic
        fun tearDownClass() {
            dispatcher.scheduler.advanceUntilIdle()
            Dispatchers.resetMain()
        }
    }

    private lateinit var consent: CoachConsentStore
    private lateinit var newRuns: CoachNewRunStore
    private lateinit var plans: MutableStateFlow<CoachPlanContext?>
    private lateinit var reviews: MutableStateFlow<WeeklyReview?>
    private lateinit var next: MutableStateFlow<CoachNextContext>
    private lateinit var guards: MutableStateFlow<CoachGuardsContext>
    private lateinit var progress: MutableStateFlow<CoachProgressContext>
    private lateinit var lastRun: MutableStateFlow<CoachLastRunData?>
    private lateinit var todayWorkout: MutableStateFlow<CoachTodayWorkoutData?>
    private lateinit var coachStage: MutableStateFlow<CoachStageContext>
    private var requestedDayOffset: Int? = null
    private lateinit var database: MeuCoachDatabase
    private lateinit var memory: CoachMemoryRepository
    private lateinit var profiles: ProfileRepository
    private lateinit var checkIns: CheckInRepository
    private lateinit var planRepository: TrainingPlanRepository
    private lateinit var replanFactory: ReplanControllerFactory
    private val viewModels = mutableListOf<CoachViewModel>()
    private val appScopes = mutableListOf<CoroutineScope>()
    private val clock = Clock.fixed(Instant.parse("2026-11-04T12:00:00Z"), ZoneOffset.UTC)
    private val timeProvider = FakeTimeProvider(clock.instant(), ZoneOffset.UTC)
    private val runDate = LocalDate.of(2026, 11, 4)

    private fun plan(): WeeklyPlan = WeeklyPlan(
        weekStart = LocalDate.of(2026, 11, 16),
        sessions = listOf(
            PlannedSession(
                date = LocalDate.of(2026, 11, 17),
                type = WorkoutType.EASY,
                title = "Fácil",
                durationMin = 30,
                rationale = "Base",
                ruleIds = listOf("R-ZONE-01"),
                evidenceIds = listOf("EV-SEILER-2010"),
                status = SessionStatus.PLANNED,
            ),
        ),
        weeklyMinutes = 30,
        longRunMinutes = null,
        qualityCount = 0,
        rationale = "Semana base",
        confidence = DataConfidence.MEDIUM,
        ruleIds = listOf("R-PLAN-02"),
        evidenceIds = listOf("EV-SEILER-2010"),
        createdOn = LocalDate.of(2026, 11, 16),
        engineVersion = WeeklyPlanGenerator.ENGINE_VERSION,
    )

    @OptIn(ExperimentalCoroutinesApi::class)
    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        consent = CoachConsentStore(context, "coach-vm-${System.nanoTime()}")
        newRuns = CoachNewRunStore(context, "coach-new-run-${System.nanoTime()}")
        plans = MutableStateFlow(null)
        reviews = MutableStateFlow(null)
        next = MutableStateFlow(emptyNextContext())
        guards = MutableStateFlow(CoachGuardsContext(emptyList()))
        progress = MutableStateFlow(CoachProgressContext(emptyList(), null, 0, null, LocalDate.of(2026, 11, 16)))
        lastRun = MutableStateFlow(null)
        todayWorkout = MutableStateFlow(null)
        coachStage = MutableStateFlow(CoachStageContext.STANDARD)
        database = Room
            .inMemoryDatabaseBuilder(context, MeuCoachDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        memory = CoachMemoryRepository(database, clock)
        profiles = ProfileRepository(database, clock)
        checkIns = CheckInRepository(database, clock)
        planRepository = TrainingPlanRepository(database, clock)
        val contexts = ReplanContextBuilder(
            plans = planRepository,
            profiles = profiles,
            checkIns = checkIns,
            signals = TrainingSignalSource(
                checkIns = checkIns,
                metrics = DailyMetricsRepository(database, clock),
                activities = ActivityRepository(database = database, clock = clock, zoneId = ZoneOffset.UTC),
                executions = SessionExecutionRepository(database, clock),
            ),
            raceEvents = RaceEventRepository(database, clock),
            timeProvider = timeProvider,
            startToRunStore = StartToRunStore(ApplicationProvider.getApplicationContext()),
        )
        val evaluate = EvaluateReplan(contexts, planRepository)
        replanFactory = ReplanControllerFactory(
            operations = ReplanOperations(
                evaluate = evaluate,
                apply = ApplyReplan(planRepository, contexts, evaluate),
                undo = UndoReplan(planRepository),
                undoAnticipation = UndoSessionAnticipation(planRepository),
            ),
            plans = planRepository,
            profiles = profiles,
            store = ReplanSuggestionStore(context, "coach-replan-${System.nanoTime()}"),
            profileResults = ProfilePlanEvaluationStore(),
            timeProvider = timeProvider,
        )
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @After
    fun tearDown() {
        viewModels.forEach { it.viewModelScope.cancel() }
        viewModels.clear()
        // Room writes launched in appScope can still touch the database; cancel
        // them before closing it so `Dispatchers.resetMain` never races a write.
        appScopes.forEach { it.cancel() }
        appScopes.clear()
        dispatcher.scheduler.advanceUntilIdle()
        shadowOf(Looper.getMainLooper()).idle()
        database.close()
    }

    private fun viewModel(
        api: com.meucoach.core.data.coach.CoachApi,
        viewTimeProvider: TimeProvider = timeProvider,
        capability: CoachDeviceCapability = CoachDeviceCapability(
            tier = CoachRuntimeTier.OFF,
            totalRamBytes = 11_350_000_000L,
            freeStorageBytes = 53_000_000_000L,
            isArm64 = true,
            isLowRamDevice = false,
            nanoStatus = null,
            modelId = null,
            modelBytes = null,
        ),
    ): CoachViewModel {
        val appScope = CoroutineScope(dispatcher)
        appScopes += appScope
        val vm = CoachViewModel(
            coachPrefs = CoachPreferences(consent, newRuns),
            sources = CoachSources(
                plans = object : com.meucoach.app.coach.CoachPlanSource {
                    override fun observeCurrent() = plans
                },
                reviews = object : com.meucoach.app.coach.CoachReviewSource {
                    override fun observeLastClosedWeek() = reviews
                },
                next = object : com.meucoach.app.coach.CoachNextSource {
                    override fun observeNext() = next
                },
                guards = object : com.meucoach.app.coach.CoachGuardsSource {
                    override fun observeGuards() = guards
                },
                progress = object : com.meucoach.app.coach.CoachProgressSource {
                    override fun observeProgress() = progress
                },
                lastRun = object : CoachLastRunSource {
                    override suspend fun load(dayOffset: Int?): CoachLastRunData? {
                        requestedDayOffset = dayOffset
                        return lastRun.value
                    }
                },
                todayWorkout = object : CoachTodayWorkoutSource {
                    override suspend fun load() = todayWorkout.value
                },
                stage = object : CoachStageSource {
                    override val stage = coachStage
                },
            ),
            api = api,
            capabilitySource = object : CoachCapabilitySource {
                override suspend fun evaluate() = capability
            },
            memory = memory,
            timeProvider = viewTimeProvider,
            appScope = appScope,
            replanFactory = replanFactory,
        )
        viewModels += vm
        return vm
    }

    private fun weeklyReview() = WeeklyReview(
        weekStart = LocalDate.of(2026, 11, 9),
        weekEnd = LocalDate.of(2026, 11, 15),
        status = WeeklyReviewStatus.AVAILABLE,
        adherence = WeeklyAdherence(
            planned = 4,
            done = 3,
            verified = 2,
            manual = 1,
            legacy = 0,
            skipped = 1,
        ),
        volume = WeeklyVolume(plannedMin = 120, executedMin = 90, percentOfPlan = 75, extraMin = 10),
        quality = null,
        intensity = null,
        intensitySessions = 0,
        readiness = null,
        sleep = null,
        observations = listOf(
            WeeklyReviewObservation(
                kind = WeeklyReviewObservationKind.ADHERENCE_PARTIAL,
                ruleId = "R-REVIEW-01",
                evidenceIds = emptyList(),
                confidence = DataConfidence.HIGH,
            ),
        ),
        ruleIds = listOf("R-REVIEW-01"),
        evidenceIds = emptyList(),
        confidence = DataConfidence.HIGH,
    )

    private fun awaitSettled(vm: CoachViewModel): CoachExplanationState = runBlocking {
        vm.loadExplanation()
        withTimeout(2000) {
            var state = vm.explanation.value
            while (state is CoachExplanationState.Loading || state is CoachExplanationState.Unavailable) {
                kotlinx.coroutines.delay(1)
                state = vm.explanation.value
            }
            state
        }
    }

    @Test
    fun `resposta valida vira Ready`() {
        consent.grant()
        plans.value = CoachPlanContext(plan(), "hash1")
        val vm = viewModel(
            FakeCoachApi(CoachRawResponse(title = "Foco", body = "Vamos manter os 30 min.")),
        )

        assertThat(awaitSettled(vm)).isInstanceOf(CoachExplanationState.Ready::class.java)
    }

    @Test
    fun `numero inventado vira Fallback com rationale do motor`() {
        consent.grant()
        plans.value = CoachPlanContext(plan(), "hash1")
        val vm = viewModel(FakeCoachApi(CoachRawResponse(title = "T", body = "Corra a 6:10/km")))

        val state = awaitSettled(vm)
        assertThat(state).isInstanceOf(CoachExplanationState.Fallback::class.java)
        assertThat((state as CoachExplanationState.Fallback).planRationale).isEqualTo("Semana base")
    }

    @Test
    fun `explain rejects an unauthorized percentage`(): Unit = runBlocking {
        consent.grant()
        plans.value = CoachPlanContext(plan(), "hash1")
        val vm = viewModel(FakeCoachApi(CoachRawResponse(title = "T", body = "Você fez 85% do volume.")))

        assertThat(awaitSettled(vm)).isInstanceOf(CoachExplanationState.Fallback::class.java)
        assertThat(memory.observeTurns().first()).isEmpty()
    }

    @Test
    fun `explain accepts the session count from the plan`(): Unit = runBlocking {
        consent.grant()
        plans.value = CoachPlanContext(plan(), "hash1")
        val vm = viewModel(
            FakeCoachApi(CoachRawResponse(title = "T", body = "Você tem 1 treino de 30 min nesta semana.")),
        )

        assertThat(awaitSettled(vm)).isInstanceOf(CoachExplanationState.Ready::class.java)
        assertThat(memory.observeTurns().first()).hasSize(1)
    }

    @Test
    fun `falha de rede vira Fallback`() {
        consent.grant()
        plans.value = CoachPlanContext(plan(), "hash1")
        val vm = viewModel(FakeCoachApi(error = IOException("down")))

        assertThat(awaitSettled(vm)).isInstanceOf(CoachExplanationState.Fallback::class.java)
    }

    @Test
    fun `total semanal e valido mesmo fora das sessoes`() {
        consent.grant()
        plans.value = CoachPlanContext(plan().copy(weeklyMinutes = 114), "hash1")
        val vm = viewModel(
            FakeCoachApi(CoachRawResponse(title = "Foco", body = "114 min no total, mantidos.")),
        )

        assertThat(awaitSettled(vm)).isInstanceOf(CoachExplanationState.Ready::class.java)
    }

    @Test
    fun `replanejamento reemite a explicacao mesmo com o mesmo hash`(): Unit = runBlocking {
        consent.grant()
        plans.value = CoachPlanContext(plan(), "hash1", version = 1)
        val api = FakeCoachApi(CoachRawResponse(title = "Foco", body = "Ritmo controlado."))
        val vm = viewModel(api)
        assertThat(awaitSettled(vm)).isInstanceOf(CoachExplanationState.Ready::class.java)
        assertThat(api.calls).isEqualTo(1)

        plans.value = CoachPlanContext(
            plan = plan().copy(
                sessions = plan().sessions.map { it.copy(title = "Fácil ajustado", durationMin = 25) },
                weeklyMinutes = 25,
            ),
            inputsHash = "hash1",
            version = 2,
        )

        withTimeout(2_000) {
            while (api.calls < 2) {
                kotlinx.coroutines.delay(1)
            }
        }
        withTimeout(2_000) {
            while (vm.explanation.value !is CoachExplanationState.Ready) {
                kotlinx.coroutines.delay(1)
            }
        }
        assertThat(api.calls).isEqualTo(2)
    }

    @Test
    fun `progresso local aparece sem consentimento`(): Unit = runBlocking {
        progress.value = progressContext()
        val vm = viewModel(FakeCoachApi())

        withTimeout(2000) {
            while (vm.progress.value !is CoachProgressUiState.Ready) {
                kotlinx.coroutines.delay(1)
            }
        }
        assertThat(vm.progress.value).isInstanceOf(CoachProgressUiState.Ready::class.java)
    }

    @Test
    fun `progresso pronto agrega as semanas`(): Unit = runBlocking {
        consent.grant()
        progress.value = progressContext()
        val vm = viewModel(FakeCoachApi())

        withTimeout(2000) {
            while (vm.progress.value !is CoachProgressUiState.Ready) {
                kotlinx.coroutines.delay(1)
            }
        }
        val ready = vm.progress.value as CoachProgressUiState.Ready
        assertThat(ready.summary.availableWeeks).isEqualTo(1)
        assertThat(ready.summary.adherencePercent).isEqualTo(100)
    }

    private fun progressContext() = CoachProgressContext(
        weeks = listOf(
            com.meucoach.core.domain.review.WeeklyReview(
                weekStart = LocalDate.of(2026, 11, 9),
                weekEnd = LocalDate.of(2026, 11, 15),
                status = com.meucoach.core.domain.review.WeeklyReviewStatus.AVAILABLE,
                adherence = com.meucoach.core.domain.review.WeeklyAdherence(3, 3, 3, 0, 0, 0),
                volume = com.meucoach.core.domain.review.WeeklyVolume(114, 129, 113, 28),
                quality = null,
                intensity = null,
                intensitySessions = 0,
                readiness = null,
                sleep = null,
                observations = emptyList(),
                ruleIds = emptyList(),
                evidenceIds = emptyList(),
                confidence = com.meucoach.core.model.DataConfidence.HIGH,
            ),
        ),
        easyPercent28d = 46,
        intensitySessions28d = 4,
        profile = null,
        today = LocalDate.of(2026, 11, 16),
    )

    @Test
    fun `guardas locais aparecem sem consentimento`(): Unit = runBlocking {
        guards.value = CoachGuardsContext(listOf(recoveryGuard()))
        val vm = viewModel(FakeCoachApi())

        withTimeout(2000) {
            while (vm.guards.value !is CoachGuardsUiState.Ready) {
                kotlinx.coroutines.delay(1)
            }
        }
        assertThat(vm.guards.value).isInstanceOf(CoachGuardsUiState.Ready::class.java)
    }

    @Test
    fun `guardas prontas com consentimento`(): Unit = runBlocking {
        consent.grant()
        guards.value = CoachGuardsContext(listOf(recoveryGuard()))
        val vm = viewModel(FakeCoachApi())

        withTimeout(2000) {
            while (vm.guards.value !is CoachGuardsUiState.Ready) {
                kotlinx.coroutines.delay(1)
            }
        }
        val ready = vm.guards.value as CoachGuardsUiState.Ready
        assertThat(ready.context.guards).hasSize(1)
    }

    private fun recoveryGuard() = com.meucoach.core.domain.coach.CoachGuard(
        kind = com.meucoach.core.domain.coach.CoachGuardKind.RECOVERY,
        title = "Recuperação até 18/11.",
        detail = "Teto de 30 min, sem qualidade nem longão.",
    )

    @Test
    fun `next local aparece sem consentimento`(): Unit = runBlocking {
        next.value = nextContext()
        val vm = viewModel(FakeCoachApi())

        withTimeout(2000) {
            while (vm.next.value !is CoachNextUiState.Ready) {
                kotlinx.coroutines.delay(1)
            }
        }
        assertThat(vm.next.value).isInstanceOf(CoachNextUiState.Ready::class.java)
    }

    @Test
    fun `next vazio so quando existe plano e nada pendente`(): Unit = runBlocking {
        next.value = emptyNextContext(hasPlan = true)
        val vm = viewModel(FakeCoachApi())

        withTimeout(2000) {
            while (vm.next.value !is CoachNextUiState.Empty) {
                kotlinx.coroutines.delay(1)
            }
        }
        assertThat(vm.next.value).isInstanceOf(CoachNextUiState.Empty::class.java)
    }

    @Test
    fun `next sem plano vira onboarding`(): Unit = runBlocking {
        next.value = emptyNextContext(hasPlan = false)
        val vm = viewModel(FakeCoachApi())

        withTimeout(2000) {
            while (vm.next.value !is CoachNextUiState.Onboarding) {
                kotlinx.coroutines.delay(1)
            }
        }
        assertThat(vm.next.value).isInstanceOf(CoachNextUiState.Onboarding::class.java)
    }

    @Test
    fun `next pronto com a sessao vigente`(): Unit = runBlocking {
        consent.grant()
        next.value = nextContext()
        val vm = viewModel(FakeCoachApi())

        withTimeout(2000) {
            while (vm.next.value !is CoachNextUiState.Ready) {
                kotlinx.coroutines.delay(1)
            }
        }
        val ready = vm.next.value as CoachNextUiState.Ready
        val training = ready.context.subject as CoachNextSubject.Training
        assertThat(training.session.date).isEqualTo(LocalDate.of(2026, 11, 17))
        assertThat(ready.context.isToday).isFalse()
    }

    @Test
    fun `next com prova sem sessao fica pronto`(): Unit = runBlocking {
        next.value = raceNextContext()
        val vm = viewModel(FakeCoachApi())

        withTimeout(2000) {
            while (vm.next.value !is CoachNextUiState.Ready) {
                kotlinx.coroutines.delay(1)
            }
        }
        val ready = vm.next.value as CoachNextUiState.Ready
        assertThat(ready.context.subject).isInstanceOf(CoachNextSubject.Race::class.java)
    }

    private fun nextContext() = CoachNextContext(
        subject = CoachNextSubject.Training(
            PlannedSession(
                date = LocalDate.of(2026, 11, 17),
                type = WorkoutType.EASY,
                title = "Fácil",
                durationMin = 30,
                rationale = "Base",
                ruleIds = listOf("R-ZONE-01"),
                evidenceIds = listOf("EV-SEILER-2010"),
                status = SessionStatus.PLANNED,
            ),
        ),
        today = LocalDate.of(2026, 11, 16),
        hasPlan = true,
        hasProfile = true,
    )

    private fun emptyNextContext(hasPlan: Boolean = true) = CoachNextContext(
        subject = null,
        today = LocalDate.of(2026, 11, 16),
        hasPlan = hasPlan,
        hasProfile = true,
    )

    private fun raceNextContext() = CoachNextContext(
        subject = CoachNextSubject.Race(
            com.meucoach.core.model.RaceEvent(
                id = "race-1",
                distance = com.meucoach.core.model.RaceDistance.FIVE_K,
                targetDate = LocalDate.of(2026, 11, 17),
                createdAt = Instant.parse("2026-11-16T12:00:00Z"),
                updatedAt = Instant.parse("2026-11-16T12:00:00Z"),
            ),
        ),
        today = LocalDate.of(2026, 11, 16),
        hasPlan = true,
        hasProfile = true,
    )

    @Test
    fun `sem api configurada o coach nao se diz pronto`() {
        val vm = viewModel(DisabledCoachApi())

        assertThat(vm.aiAvailable).isFalse()
    }

    @Test
    fun `sem consentimento nao chama a api`(): Unit = runBlocking {
        plans.value = CoachPlanContext(plan(), "hash1")
        val api = FakeCoachApi(error = IOException("nao deveria chamar"))
        val vm = viewModel(api)

        assertThat(vm.explanation.value).isInstanceOf(CoachExplanationState.Unavailable::class.java)
        assertThat(api.calls).isEqualTo(0)
        assertThat(database.chatTurnDao().getAll()).isEmpty()
    }

    @Test
    fun `sem pedido a abertura nao chama explain nem review`(): Unit = runBlocking {
        consent.grant()
        plans.value = CoachPlanContext(plan(), "hash1")
        reviews.value = weeklyReview()
        val api = FakeCoachApi(CoachRawResponse(title = "Foco", body = "Vamos manter os 30 min."))
        val vm = viewModel(api)

        assertThat(vm.explanation.value).isInstanceOf(CoachExplanationState.Unavailable::class.java)
        assertThat(vm.reviewState.value).isInstanceOf(CoachReviewState.Unavailable::class.java)
        assertThat(vm.review.value).isNotNull
        assertThat(api.calls).isEqualTo(0)
        assertThat(api.reviewCalls).isEqualTo(0)
        assertThat(database.chatTurnDao().getAll()).isEmpty()
    }

    @Test
    fun `retry dispara nova chamada`() {
        consent.grant()
        plans.value = CoachPlanContext(plan(), "hash1")
        val api = FakeCoachApi(CoachRawResponse(title = "Foco", body = "Vamos manter os 30 min."))
        val vm = viewModel(api)
        assertThat(awaitSettled(vm)).isInstanceOf(CoachExplanationState.Ready::class.java)
        assertThat(api.calls).isEqualTo(1)

        vm.retryExplanation()

        runBlocking {
            withTimeout(2000) {
                while (api.calls < 2) {
                    kotlinx.coroutines.delay(1)
                }
            }
        }
        assertThat(api.calls).isEqualTo(2)
    }

    @Test
    fun `resposta valida grava a mensagem do coach`(): Unit = runBlocking {
        consent.grant()
        plans.value = CoachPlanContext(plan(), "hash1")
        val vm = viewModel(
            FakeCoachApi(
                CoachRawResponse(title = "Foco", body = "Vamos manter os 30 min.", bullets = listOf("Base")),
            ),
        )
        assertThat(awaitSettled(vm)).isInstanceOf(CoachExplanationState.Ready::class.java)

        val message = database.chatTurnDao().getAll().single()

        assertThat(message.origin).isEqualTo("EXPLAIN")
        assertThat(message.inputsHash).isEqualTo("hash1")
        assertThat(message.title).isEqualTo("Foco")
        assertThat(message.bulletsJson).isEqualTo("[\"Base\"]")
    }

    @Test
    fun `fallback nao grava memoria`(): Unit = runBlocking {
        consent.grant()
        plans.value = CoachPlanContext(plan(), "hash1")
        val vm = viewModel(FakeCoachApi(CoachRawResponse(title = "T", body = "Corra a 6:10/km")))

        assertThat(awaitSettled(vm)).isInstanceOf(CoachExplanationState.Fallback::class.java)
        assertThat(database.chatTurnDao().getAll()).isEmpty()
    }

    @Test
    fun `revisao valida grava mensagem e resumo da semana`(): Unit = runBlocking {
        consent.grant()
        reviews.value = weeklyReview()
        val vm = viewModel(
            FakeCoachApi(CoachRawResponse(title = "Semana passada", body = "3 de 4 sessões, 75% do volume.")),
        )

        assertThat(awaitReviewSettled(vm)).isInstanceOf(CoachReviewState.Ready::class.java)

        val hash = com.meucoach.core.domain.coach.CoachReviewPromptBuilder.build(weeklyReview()).inputsHash
        val turns = database.chatTurnDao().getAll()
        assertThat(turns).hasSize(2)

        val message = turns.single { it.origin == "REVIEW" }
        assertThat(message.inputsHash).isEqualTo(hash)

        val summary = turns.single { it.origin == "SUMMARY" }
        assertThat(summary.id).isEqualTo("summary-2026-11-09")
        assertThat(summary.title).isEqualTo("Semana passada")
        assertThat(summary.inputsHash).isEqualTo(hash)
    }

    @Test
    fun `revogar apaga a memoria do coach e preserva os treinos`(): Unit = runBlocking {
        planRepository.saveWeek(plan())
        consent.grant()
        plans.value = CoachPlanContext(plan(), "hash1")
        val vm = viewModel(FakeCoachApi(CoachRawResponse(title = "Foco", body = "Vamos manter os 30 min.")))
        assertThat(awaitSettled(vm)).isInstanceOf(CoachExplanationState.Ready::class.java)
        assertThat(database.chatTurnDao().getAll()).hasSize(1)
        memory.recordSummary(
            weekStart = LocalDate.of(2026, 11, 9),
            inputsHash = "review-1",
            title = "Semana",
            body = "3 de 4",
            bullets = emptyList(),
        )
        assertThat(database.chatTurnDao().getAll()).hasSize(2)

        vm.revoke()

        withTimeout(2_000) {
            while (database.chatTurnDao().getAll().isNotEmpty()) {
                kotlinx.coroutines.delay(1)
            }
        }
        assertThat(consent.isConsented()).isFalse()
        assertThat(vm.consented.value).isFalse()
        assertThat(vm.explanation.value).isInstanceOf(CoachExplanationState.Unavailable::class.java)
        assertThat(database.trainingPlanDao().getPlan("2026-11-16")).isNotNull()
    }

    @Test
    fun `revogar limpa exchanges e resposta em voo nao repopula`(): Unit = runBlocking {
        consent.grant()
        plans.value = CoachPlanContext(plan(), "hash1")
        val api = GatedCoachApi()
        val vm = viewModel(api)
        vm.sendFreeText("explica minha semana?")
        withTimeout(5_000) {
            while (api.freeAnswerCalls < 1) {
                delay(1)
            }
        }
        assertThat(vm.exchanges.value).hasSize(1)
        assertThat(vm.freeAnswer.value).isEqualTo(FreeAnswerUiState.Loading)

        vm.revoke()

        assertThat(vm.consented.value).isFalse()
        assertThat(vm.exchanges.value).isEmpty()
        assertThat(vm.freeAnswer.value).isEqualTo(FreeAnswerUiState.Idle)

        api.gate.complete(CoachRawResponse(title = "Semana", body = "Tudo certo com o plano."))
        dispatcher.scheduler.advanceUntilIdle()

        assertThat(vm.exchanges.value).isEmpty()
        assertThat(vm.freeAnswer.value).isEqualTo(FreeAnswerUiState.Idle)
    }

    @Test
    fun `historico fica oculto sem consentimento`(): Unit = runBlocking {
        memory.recordMessage(CoachMessageKind.EXPLAIN, "hash-1", "Foco", "30 min", emptyList())
        val vm = viewModel(FakeCoachApi(CoachRawResponse(title = "T", body = "ok")))

        assertThat(vm.history.value).isEqualTo(CoachHistoryState.Hidden)
        assertThat(database.chatTurnDao().getAll()).hasSize(1)
    }

    @Test
    fun `historico vazio explica quando nao ha memoria`() {
        consent.grant()
        val vm = viewModel(FakeCoachApi(CoachRawResponse(title = "T", body = "ok")))

        assertThat(awaitHistory(vm)).isEqualTo(CoachHistoryState.Empty)
    }

    @Test
    fun `historico lista resumos e conversa com consentimento`(): Unit = runBlocking {
        consent.grant()
        memory.recordMessage(
            CoachMessageKind.EXPLAIN,
            "hash-1",
            "Foco",
            "30 min",
            listOf("Base"),
        )
        memory.recordSummary(LocalDate.of(2026, 11, 2), "review-1", "Semana 1", "3 de 4", emptyList())
        val vm = viewModel(FakeCoachApi(CoachRawResponse(title = "T", body = "ok")))

        val ready = awaitHistory(vm) as CoachHistoryState.Ready

        assertThat(ready.turns).hasSize(2)
        assertThat(ready.turns.filterIsInstance<ChatTurn.Coach>().map { it.origin }).containsExactly(
            ChatTurn.Origin.SUMMARY,
            ChatTurn.Origin.EXPLAIN,
        )
        assertThat(ready.turns.single { it.id.startsWith("message-") }.let { it as ChatTurn.Coach }.bullets)
            .containsExactly("Base")
    }

    @Test
    fun `apagar historico limpa apenas a memoria do coach`(): Unit = runBlocking {
        planRepository.saveWeek(plan())
        consent.grant()
        memory.recordMessage(CoachMessageKind.EXPLAIN, "hash-1", "Foco", "30 min", emptyList())
        memory.recordSummary(LocalDate.of(2026, 11, 2), "review-1", "Semana 1", "3 de 4", emptyList())
        val vm = viewModel(FakeCoachApi(CoachRawResponse(title = "T", body = "ok")))
        assertThat(awaitHistory(vm)).isInstanceOf(CoachHistoryState.Ready::class.java)

        vm.clearHistory()

        awaitHistory(vm) { it is CoachHistoryState.Empty }
        assertThat(database.chatTurnDao().getAll()).isEmpty()
        assertThat(database.trainingPlanDao().getPlan("2026-11-16")).isNotNull()
        assertThat(consent.isConsented()).isTrue()
    }

    @Test
    fun `historico oculta a revisao quando o resumo do mesmo payload existe`(): Unit = runBlocking {
        consent.grant()
        memory.recordMessage(CoachMessageKind.REVIEW, "review-1", "Revisão", "3 de 4", emptyList())
        memory.recordSummary(LocalDate.of(2026, 11, 2), "review-1", "Semana 1", "3 de 4", emptyList())
        val vm = viewModel(FakeCoachApi(CoachRawResponse(title = "T", body = "ok")))

        val ready = awaitHistory(vm) as CoachHistoryState.Ready
        assertThat(ready.turns).hasSize(1)
        assertThat((ready.turns.single() as ChatTurn.Coach).origin).isEqualTo(ChatTurn.Origin.SUMMARY)
    }

    @Test
    fun `historico nao repete a explicacao atual`(): Unit = runBlocking {
        consent.grant()
        memory.recordMessage(CoachMessageKind.EXPLAIN, "hash1", "Foco", "30 min", emptyList())
        plans.value = CoachPlanContext(plan(), "hash1")
        val vm = viewModel(FakeCoachApi(CoachRawResponse(title = "Foco", body = "Vamos manter os 30 min.")))

        assertThat(awaitSettled(vm)).isInstanceOf(CoachExplanationState.Ready::class.java)
        awaitHistory(vm) { it is CoachHistoryState.Empty }
        assertThat(vm.history.value).isEqualTo(CoachHistoryState.Empty)
    }

    @Test
    fun `historico nao repete a explicacao atual quando a ia cai`(): Unit = runBlocking {
        consent.grant()
        memory.recordMessage(CoachMessageKind.EXPLAIN, "hash1", "Foco", "30 min", emptyList())
        plans.value = CoachPlanContext(plan(), "hash1")
        val vm = viewModel(FakeCoachApi(error = IOException("down")))

        assertThat(awaitSettled(vm)).isInstanceOf(CoachExplanationState.Fallback::class.java)
        awaitHistory(vm) { it is CoachHistoryState.Empty }
        assertThat(vm.history.value).isEqualTo(CoachHistoryState.Empty)
    }

    @Test
    fun `historico nao repete o resumo da semana revisada`(): Unit = runBlocking {
        consent.grant()
        val older = LocalDate.of(2026, 11, 2)
        memory.recordSummary(LocalDate.of(2026, 11, 9), "review-current", "Semana atual", "3 de 4", emptyList())
        memory.recordSummary(older, "review-old", "Semana anterior", "4 de 4", emptyList())
        reviews.value = weeklyReview()
        val vm = viewModel(FakeCoachApi(CoachRawResponse(title = "Semana passada", body = "3 de 4 sessões.")))

        val ready = awaitHistory(vm) {
            it is CoachHistoryState.Ready &&
                it.turns.filterIsInstance<ChatTurn.Coach>().mapNotNull { turn -> turn.weekStart } == listOf(older)
        } as CoachHistoryState.Ready
        assertThat(
            ready.turns.filterIsInstance<ChatTurn.Coach>().mapNotNull { turn -> turn.weekStart },
        ).containsExactly(older)
    }

    @Test
    fun `apagar turn de mensagem mantem o restante e os treinos`(): Unit = runBlocking {
        planRepository.saveWeek(plan())
        consent.grant()
        memory.recordMessage(CoachMessageKind.EXPLAIN, "hash-1", "Foco", "30 min", emptyList())
        memory.recordSummary(LocalDate.of(2026, 11, 2), "review-1", "Semana 1", "3 de 4", emptyList())
        val vm = viewModel(FakeCoachApi(CoachRawResponse(title = "T", body = "ok")))
        val ready = awaitHistory(vm) as CoachHistoryState.Ready

        vm.deleteHistoryTurn(ready.turns.single { it.id.startsWith("message-") })

        val after = awaitHistory(vm) {
            it is CoachHistoryState.Ready && it.turns.none { turn -> turn.id.startsWith("message-") }
        } as CoachHistoryState.Ready
        assertThat(after.turns.map { it.id }).containsExactly("summary-2026-11-02")
        assertThat(database.trainingPlanDao().getPlan("2026-11-16")).isNotNull()
        assertThat(database.chatTurnDao().getAll().map { it.id }).containsExactly("summary-2026-11-02")
    }

    @Test
    fun `apagar turn de resumo mantem as mensagens`(): Unit = runBlocking {
        consent.grant()
        memory.recordMessage(CoachMessageKind.EXPLAIN, "hash-1", "Foco", "30 min", emptyList())
        memory.recordSummary(LocalDate.of(2026, 11, 2), "review-1", "Semana 1", "3 de 4", emptyList())
        val vm = viewModel(FakeCoachApi(CoachRawResponse(title = "T", body = "ok")))
        val ready = awaitHistory(vm) as CoachHistoryState.Ready

        vm.deleteHistoryTurn(ready.turns.single { it.id == "summary-2026-11-02" })

        val after = awaitHistory(vm) {
            it is CoachHistoryState.Ready && it.turns.none { turn -> turn.id == "summary-2026-11-02" }
        } as CoachHistoryState.Ready
        assertThat(after.turns).hasSize(1)
        assertThat((after.turns.single() as ChatTurn.Coach).origin).isEqualTo(ChatTurn.Origin.EXPLAIN)
        assertThat(database.chatTurnDao().getAll()).hasSize(1)
    }

    @Test
    fun `apagar turn remove so a linha do turn`(): Unit = runBlocking {
        consent.grant()
        memory.recordMessage(CoachMessageKind.EXPLAIN, "hash-1", "Foco", "30 min", emptyList())
        memory.recordSummary(LocalDate.of(2026, 11, 2), "review-1", "Semana 1", "3 de 4", emptyList())
        val vm = viewModel(FakeCoachApi(CoachRawResponse(title = "T", body = "ok")))
        val ready = awaitHistory(vm) as CoachHistoryState.Ready
        val summaryTurn = ready.turns.single { it.id == "summary-2026-11-02" }

        vm.deleteHistoryTurn(summaryTurn)

        awaitHistory(vm) {
            it is CoachHistoryState.Ready && it.turns.none { turn -> turn.id == "summary-2026-11-02" }
        }
        assertThat(database.chatTurnDao().getAll().map { it.id })
            .containsExactly(ready.turns.single { it.id.startsWith("message-") }.id)
    }

    @Test
    fun `codigo interno na explicacao vira Fallback sem gravar`(): Unit = runBlocking {
        consent.grant()
        plans.value = CoachPlanContext(plan(), "hash1")
        val vm = viewModel(FakeCoachApi(CoachRawResponse(title = "Foco", body = "Regras R-PLAN-02 aplicadas.")))

        assertThat(awaitSettled(vm)).isInstanceOf(CoachExplanationState.Fallback::class.java)
        assertThat(database.chatTurnDao().getAll()).isEmpty()
    }

    @Test
    fun `codigo interno na revisao cai para o resumo do plano sem gravar`(): Unit = runBlocking {
        consent.grant()
        reviews.value = weeklyReview()
        val vm = viewModel(
            FakeCoachApi(CoachRawResponse(title = "T", body = "Semana com ADHERENCE_PARTIAL, R-REVIEW-01.")),
        )

        assertThat(awaitReviewSettled(vm)).isInstanceOf(CoachReviewState.Fallback::class.java)
        assertThat(vm.review.value).isNotNull
        assertThat(database.chatTurnDao().getAll()).isEmpty()
    }

    @Test
    fun `revisao valida vira Ready com o resumo deterministico exposto`() {
        consent.grant()
        reviews.value = weeklyReview()
        val vm = viewModel(
            FakeCoachApi(CoachRawResponse(title = "Semana passada", body = "3 de 4 sessões, 75% do volume.")),
        )

        val state = awaitReviewSettled(vm)
        assertThat(state).isInstanceOf(CoachReviewState.Ready::class.java)
        assertThat((state as CoachReviewState.Ready).title).isEqualTo("Semana passada")
        assertThat(vm.review.value?.adherence?.done).isEqualTo(3)
    }

    @Test
    fun `revisao com porcentagem inventada cai para o resumo do plano`() {
        consent.grant()
        reviews.value = weeklyReview()
        val vm = viewModel(FakeCoachApi(CoachRawResponse(title = "T", body = "O volume ficou em 140% do plano")))

        assertThat(awaitReviewSettled(vm)).isInstanceOf(CoachReviewState.Fallback::class.java)
        assertThat(vm.review.value).isNotNull
    }

    @Test
    fun `sem consentimento a revisao local aparece mas nao chama a api`() {
        reviews.value = weeklyReview()
        val api = FakeCoachApi(error = IOException("nao deveria chamar"))
        val vm = viewModel(api)

        assertThat(vm.review.value).isNotNull
        assertThat(vm.reviewState.value).isInstanceOf(CoachReviewState.Unavailable::class.java)
        assertThat(api.reviewCalls).isEqualTo(0)
    }

    @Test
    fun `acao rapida no Coach mostra a sugestao e o aceite pode ser desfeito`(): Unit = runBlocking {
        seedReplan()
        consent.grant()
        val vm = viewModel(FakeCoachApi(CoachRawResponse(title = "T", body = "ok")))
        vm.requestReplan()

        val suggested = withTimeout(5_000) {
            vm.replan.first { !it.isLoading && it.suggestion != null }
        }
        assertThat(suggested.suggestion?.versionFrom).isEqualTo(1)
        assertThat(suggested.suggestion?.changes).isNotEmpty()

        vm.acceptReplan()
        val applied = withTimeout(5_000) {
            vm.replan.first { !it.isApplying && it.canUndo && it.message?.contains("ajustada") == true }
        }
        assertThat(applied.planVersion).isEqualTo(2)

        vm.undoReplan()
        val undone = withTimeout(5_000) {
            vm.replan.first { !it.isUndoing && it.message?.contains("desfeito") == true }
        }
        assertThat(undone.planVersion).isEqualTo(3)
        assertThat(undone.canUndo).isFalse()
        assertThat(planRepository.getWeekRecord(REPLAN_WEEK_START)?.version).isEqualTo(3)
    }

    @Test
    fun `acao rapida sem semana planejada explica o motivo`(): Unit = runBlocking {
        consent.grant()
        val vm = viewModel(FakeCoachApi(CoachRawResponse(title = "T", body = "ok")))

        vm.requestReplan()

        val state = withTimeout(5_000) {
            vm.replan.first { !it.isLoading && it.message != null }
        }
        assertThat(state.message).contains("semana planejada")
        assertThat(state.suggestion).isNull()
    }

    @Test
    fun `perdi um treino lista o treino elegivel e avalia a selecao`(): Unit = runBlocking {
        seedReplan()
        consent.grant()
        val vm = viewModel(FakeCoachApi(CoachRawResponse(title = "T", body = "ok")))

        vm.requestMissedSession()
        val picker = withTimeout(5_000) {
            vm.replan.first { !it.isLoading && it.missedSessions != null }
        }
        assertThat(picker.missedSessions!!.map { it.date })
            .containsExactly(REPLAN_WEEK_START, REPLAN_WEEK_START.plusDays(1))

        vm.replanMissed(REPLAN_WEEK_START)
        val suggested = withTimeout(5_000) {
            vm.replan.first { !it.isLoading && it.suggestion != null }
        }
        assertThat(suggested.suggestion?.requestNote).contains("perdido")
        assertThat(suggested.missedSessions).isNull()
    }

    @Test
    fun `menos tempo lista os dias futuros e nao persiste o override`(): Unit = runBlocking {
        seedReplan()
        consent.grant()
        val vm = viewModel(FakeCoachApi(CoachRawResponse(title = "T", body = "ok")))
        val friday = REPLAN_WEEK_START.plusDays(4)

        vm.requestLessTime()
        val picker = withTimeout(5_000) {
            vm.replan.first { !it.isLoading && it.lessTimeDays != null }
        }
        assertThat(picker.lessTimeDays!!.map { it.date }).containsExactly(friday)
        assertThat(picker.lessTimeDays.single().currentMinutes).isEqualTo(30)

        vm.replanLessTime(listOf(LessTimeChange(friday, 20)))
        val suggested = withTimeout(5_000) {
            vm.replan.first { !it.isLoading && it.suggestion != null }
        }
        assertThat(suggested.suggestion?.requestNote).contains("20 min")
        assertThat(suggested.lessTimeDays).isNull()

        vm.acceptReplan()
        val applied = withTimeout(5_000) {
            vm.replan.first { !it.isApplying && it.planVersion == 2 && it.canUndo }
        }
        assertThat(applied.suggestion).isNull()
        assertThat(planRepository.getWeekRecord(REPLAN_WEEK_START)!!.availabilityHash)
            .isEqualTo(PlanReplanner.availabilityHash(replanProfile().weeklyAvailability))
        assertThat(profiles.getProfile()!!.weeklyAvailability.minutesOn(DayOfWeek.FRIDAY))
            .isEqualTo(30)
    }

    @Test
    fun `menos tempo recusa um valor que nao reduz sem chamar o motor`(): Unit = runBlocking {
        seedReplan()
        consent.grant()
        val vm = viewModel(FakeCoachApi(CoachRawResponse(title = "T", body = "ok")))
        val friday = REPLAN_WEEK_START.plusDays(4)

        vm.requestLessTime()
        withTimeout(5_000) { vm.replan.first { !it.isLoading && it.lessTimeDays != null } }
        vm.replanLessTime(listOf(LessTimeChange(friday, 30)))

        val state = withTimeout(5_000) { vm.replan.first { it.message != null } }
        assertThat(state.message).contains("diminuir")
        assertThat(state.suggestion).isNull()
        assertThat(planRepository.getWeekRecord(REPLAN_WEEK_START)!!.version).isEqualTo(1)
    }

    @Test
    fun `menos tempo remove um dia e reduz outro sem persistir o override`(): Unit = runBlocking {
        val thursday = REPLAN_WEEK_START.plusDays(3)
        val friday = REPLAN_WEEK_START.plusDays(4)
        val profile = replanProfile().copy(
            weeklyAvailability = WeeklyAvailability(
                mapOf(
                    DayOfWeek.MONDAY to 40,
                    DayOfWeek.TUESDAY to 35,
                    DayOfWeek.WEDNESDAY to 40,
                    DayOfWeek.THURSDAY to 25,
                    DayOfWeek.FRIDAY to 30,
                ),
            ),
        )
        profiles.saveProfile(profile)
        checkIns.save(replanCheckIn())
        planRepository.saveWeek(replanPlan())
        planRepository.captureAvailabilityBaseline(
            REPLAN_WEEK_START,
            PlanReplanner.availabilityHash(profile.weeklyAvailability),
        )
        consent.grant()
        val vm = viewModel(FakeCoachApi(CoachRawResponse(title = "T", body = "ok")))

        vm.requestLessTime()
        val picker = withTimeout(5_000) {
            vm.replan.first { !it.isLoading && it.lessTimeDays != null }
        }
        assertThat(picker.lessTimeDays!!.map { it.date }).containsExactly(thursday, friday)

        vm.replanLessTime(
            listOf(
                LessTimeChange(thursday, 0),
                LessTimeChange(friday, 20),
            ),
        )
        val suggested = withTimeout(5_000) {
            vm.replan.first { !it.isLoading && it.suggestion != null }
        }
        assertThat(suggested.suggestion?.requestNote)
            .contains("sem treino")
            .contains("20 min")

        vm.acceptReplan()
        withTimeout(5_000) { vm.replan.first { !it.isApplying && it.planVersion == 2 } }

        val persisted = profiles.getProfile()!!.weeklyAvailability.minutesByDay
        assertThat(persisted[DayOfWeek.THURSDAY]).isEqualTo(25)
        assertThat(persisted[DayOfWeek.FRIDAY]).isEqualTo(30)
        assertThat(planRepository.getWeekRecord(REPLAN_WEEK_START)!!.availabilityHash)
            .isEqualTo(PlanReplanner.availabilityHash(profile.weeklyAvailability))
    }

    private fun seedReplan(): Unit = runBlocking {
        profiles.saveProfile(replanProfile())
        checkIns.save(replanCheckIn())
        planRepository.saveWeek(
            replanPlan(
                sessions = listOf(
                    easySession(REPLAN_WEEK_START, durationMin = 40),
                    easySession(REPLAN_WEEK_START.plusDays(1), durationMin = 35),
                    easySession(REPLAN_TODAY, durationMin = 40),
                    qualitySession(REPLAN_WEEK_START.plusDays(4)),
                ),
            ),
        )
        planRepository.captureAvailabilityBaseline(
            REPLAN_WEEK_START,
            PlanReplanner.availabilityHash(replanProfile().weeklyAvailability),
        )
    }

    private fun awaitReviewSettled(vm: CoachViewModel): CoachReviewState = runBlocking {
        vm.loadReview()
        withTimeout(2000) {
            var state = vm.reviewState.value
            while (state is CoachReviewState.Loading || state is CoachReviewState.Unavailable) {
                kotlinx.coroutines.delay(1)
                state = vm.reviewState.value
            }
            state
        }
    }

    private fun awaitHistory(
        vm: CoachViewModel,
        predicate: (CoachHistoryState) -> Boolean = {
            it is CoachHistoryState.Empty ||
                it is CoachHistoryState.Ready ||
                it is CoachHistoryState.Error
        },
    ): CoachHistoryState = runBlocking {
        withTimeout(2_000) {
            var state = vm.history.value
            while (!predicate(state)) {
                kotlinx.coroutines.delay(1)
                state = vm.history.value
            }
            state
        }
    }

    private fun awaitFreeAnswer(vm: CoachViewModel): FreeAnswerUiState = runBlocking {
        withTimeout(2_000) {
            var state = vm.freeAnswer.value
            while (state is FreeAnswerUiState.Idle || state is FreeAnswerUiState.Loading) {
                kotlinx.coroutines.delay(1)
                state = vm.freeAnswer.value
            }
            state
        }
    }

    private fun awaitApplyWorkout(vm: CoachViewModel): CoachApplyWorkoutUiState.Ready = runBlocking {
        withTimeout(2_000) {
            var state = vm.applyWorkout.value
            while (state !is CoachApplyWorkoutUiState.Ready ||
                state.narrative is CoachApplyWorkoutNarrative.Loading
            ) {
                kotlinx.coroutines.delay(1)
                state = vm.applyWorkout.value
            }
            state
        }
    }

    private fun awaitRunAnalysis(vm: CoachViewModel): CoachRunAnalysisUiState.Ready = runBlocking {
        withTimeout(2_000) {
            var state = vm.runAnalysis.value
            while (state !is CoachRunAnalysisUiState.Ready ||
                state.narrative is CoachRunAnalysisNarrative.Loading
            ) {
                kotlinx.coroutines.delay(1)
                state = vm.runAnalysis.value
            }
            state
        }
    }

    private fun awaitOffer(vm: CoachViewModel): CoachRunAnalysisOffer = runBlocking {
        withTimeout(2_000) {
            var offer = vm.runOffer.value
            while (offer == null) {
                kotlinx.coroutines.delay(1)
                offer = vm.runOffer.value
            }
            offer
        }
    }

    @Test
    fun `out-of-scope answers deterministically without calling the model`(): Unit = runBlocking {
        consent.grant()
        val api = FakeCoachApi(CoachRawResponse(title = "T", body = "Ok."))
        val vm = viewModel(api)
        vm.sendFreeText("estou com dor no joelho")

        val state = awaitFreeAnswer(vm)
        assertThat(state).isInstanceOf(FreeAnswerUiState.Ready::class.java)
        assertThat((state as FreeAnswerUiState.Ready).texts.joinToString(" ")).contains("não faço por aqui")
        assertThat(api.freeAnswerCalls).isZero()
        val turns = memory.observeTurns().first()
        assertThat(turns.filterIsInstance<ChatTurn.You>().map { it.body })
            .containsExactly("estou com dor no joelho")
        assertThat(turns.filterIsInstance<ChatTurn.Coach>().map { it.origin })
            .contains(ChatTurn.Origin.ANSWER)
    }

    @Test
    fun `pergunta de arritmia recusa sem rede e aponta check-in e avaliacao`(): Unit = runBlocking {
        consent.grant()
        val api = FakeCoachApi(CoachRawResponse(title = "T", body = "Ok."))
        val vm = viewModel(api)
        vm.sendFreeText("Tenho arritmia, posso correr?")

        val state = awaitFreeAnswer(vm)
        assertThat(state).isInstanceOf(FreeAnswerUiState.Ready::class.java)
        val copy = (state as FreeAnswerUiState.Ready).texts.joinToString(" ")
        assertThat(copy).contains("check-in", "avaliação")
        assertThat(copy).doesNotContain("é seguro para você", "pode correr")
        assertThat(api.freeAnswerCalls).isZero()
    }

    @Test
    fun `clarify answers without calling the model`(): Unit = runBlocking {
        consent.grant()
        val api = FakeCoachApi(CoachRawResponse(title = "T", body = "Ok."))
        val vm = viewModel(api)
        vm.sendFreeText("só tenho pouco tempo quinta")

        val state = awaitFreeAnswer(vm)
        assertThat(state).isInstanceOf(FreeAnswerUiState.Ready::class.java)
        assertThat((state as FreeAnswerUiState.Ready).texts.single()).contains("o dia")
        assertThat(api.freeAnswerCalls).isZero()
    }

    @Test
    fun `report answers without calling the model`(): Unit = runBlocking {
        consent.grant()
        val api = FakeCoachApi(CoachRawResponse(title = "T", body = "Ok."))
        val vm = viewModel(api)
        vm.sendFreeText("fiz o longo de hoje")

        val state = awaitFreeAnswer(vm)
        assertThat(state).isInstanceOf(FreeAnswerUiState.Ready::class.java)
        assertThat((state as FreeAnswerUiState.Ready).texts.single()).contains("Marca lá no Hoje")
        assertThat(api.freeAnswerCalls).isZero()
        assertThat(memory.observeTurns().first().filterIsInstance<ChatTurn.You>()).hasSize(1)
    }

    @Test
    fun `capabilities answer without calling the model`(): Unit = runBlocking {
        consent.grant()
        val api = FakeCoachApi(CoachRawResponse(title = "T", body = "Ok."))
        val vm = viewModel(api)
        vm.sendFreeText("o que você pode fazer?")

        val state = awaitFreeAnswer(vm)
        assertThat(state).isInstanceOf(FreeAnswerUiState.Ready::class.java)
        assertThat((state as FreeAnswerUiState.Ready).texts.joinToString(" ")).contains("Posso dizer")
        assertThat(api.freeAnswerCalls).isZero()
    }

    @Test
    fun `adjust with minutes routes to less-time and acknowledges`(): Unit = runBlocking {
        seedReplan()
        consent.grant()
        val api = FakeCoachApi(CoachRawResponse(title = "T", body = "Ok."))
        val vm = viewModel(api)
        vm.sendFreeText("só tenho 30 min na quinta")

        assertThat(awaitFreeAnswer(vm)).isInstanceOf(FreeAnswerUiState.Ready::class.java)
        withTimeout(5_000) { vm.replan.first { !it.isLoading && it.lessTimeDays != null } }
        assertThat(api.freeAnswerCalls).isZero()
    }

    @Test
    fun `adjust without minutes routes to generic replan`(): Unit = runBlocking {
        seedReplan()
        consent.grant()
        val api = FakeCoachApi(CoachRawResponse(title = "T", body = "Ok."))
        val vm = viewModel(api)
        vm.sendFreeText("perdi o treino")

        assertThat(awaitFreeAnswer(vm)).isInstanceOf(FreeAnswerUiState.Ready::class.java)
        assertThat(api.freeAnswerCalls).isZero()
        assertThat(vm.replan.value.lessTimeDays).isNull()
        assertThat(memory.observeTurns().first().filterIsInstance<ChatTurn.You>()).hasSize(1)
    }

    @Test
    fun `week question calls free-answer and shows validated bubbles`(): Unit = runBlocking {
        consent.grant()
        plans.value = CoachPlanContext(plan(), "hash1")
        val api = FakeCoachApi(
            CoachRawResponse(title = "Entendido", body = "Semana leve e consistente. Bora?"),
        )
        val vm = viewModel(api)
        vm.sendFreeText("explica minha semana?")

        val state = awaitFreeAnswer(vm)
        assertThat(state).isInstanceOf(FreeAnswerUiState.Ready::class.java)
        assertThat((state as FreeAnswerUiState.Ready).texts).contains("Bora?")
        assertThat(api.freeAnswerCalls).isEqualTo(1)
        val prompt = api.lastFreeAnswerPrompt
        assertThat(prompt?.intent).isEqualTo(FreeInputIntent.ASK_WEEK)
        assertThat(prompt?.engineContext).isEqualTo("Semana base")
        assertThat(prompt?.allowedMinutes).contains(30)
        val turns = memory.observeTurns().first()
        assertThat(turns.filterIsInstance<ChatTurn.Coach>().map { it.origin })
            .contains(ChatTurn.Origin.ANSWER)
    }

    @Test
    fun `invalid free answer falls back with a deterministic answer recorded`(): Unit = runBlocking {
        consent.grant()
        plans.value = CoachPlanContext(plan(), "hash1")
        val api = FakeCoachApi(CoachRawResponse(title = "T", body = "Corra a 6:10/km"))
        val vm = viewModel(api)
        vm.sendFreeText("explica minha semana?")

        assertThat(awaitFreeAnswer(vm)).isInstanceOf(FreeAnswerUiState.Fallback::class.java)
        val turns = memory.observeTurns().first()
        assertThat(turns.filterIsInstance<ChatTurn.Coach>().map { it.origin })
            .contains(ChatTurn.Origin.ANSWER)
        assertThat(turns.filterIsInstance<ChatTurn.You>()).hasSize(1)
    }

    @Test
    fun `free-answer network failure keeps the QA pair`(): Unit = runBlocking {
        consent.grant()
        plans.value = CoachPlanContext(plan(), "hash1")
        val api = FakeCoachApi(error = IOException("down"))
        val vm = viewModel(api)
        vm.sendFreeText("explica minha semana?")

        val state = awaitFreeAnswer(vm)
        assertThat(state).isInstanceOf(FreeAnswerUiState.Fallback::class.java)
        assertThat((state as FreeAnswerUiState.Fallback).copy).contains("Sem conexão")
        assertThat(memory.observeTurns().first().filterIsInstance<ChatTurn.You>()).hasSize(1)
        assertThat(memory.observeTurns().first().filterIsInstance<ChatTurn.Coach>().map { it.origin })
            .contains(ChatTurn.Origin.ANSWER)
    }

    @Test
    fun `review question without a closed week answers deterministically`(): Unit = runBlocking {
        consent.grant()
        val api = FakeCoachApi(CoachRawResponse(title = "T", body = "Ok."))
        val vm = viewModel(api)
        vm.sendFreeText("como foi semana passada?")

        val state = awaitFreeAnswer(vm)
        assertThat(state).isInstanceOf(FreeAnswerUiState.Ready::class.java)
        assertThat((state as FreeAnswerUiState.Ready).texts.joinToString(" ")).contains("ainda não fechou")
        assertThat(api.freeAnswerCalls).isZero()
    }

    @Test
    fun `review question calls free-answer with review context`(): Unit = runBlocking {
        consent.grant()
        reviews.value = weeklyReview()
        val api = FakeCoachApi(
            CoachRawResponse(title = "Fechamos", body = "3 de 4. Boa semana, bora manter?"),
        )
        val vm = viewModel(api)
        vm.sendFreeText("como foi semana passada?")

        val state = awaitFreeAnswer(vm)
        assertThat(state).isInstanceOf(FreeAnswerUiState.Ready::class.java)
        assertThat(api.freeAnswerCalls).isEqualTo(1)
        assertThat(api.lastFreeAnswerPrompt?.intent).isEqualTo(FreeInputIntent.ASK_REVIEW)
        assertThat(api.lastFreeAnswerPrompt?.engineContext).contains("3 de 4")
    }

    @Test
    fun `send is ignored without consent`(): Unit = runBlocking {
        val api = FakeCoachApi(CoachRawResponse(title = "T", body = "Ok."))
        val vm = viewModel(api)
        vm.sendFreeText("fiz o longo")

        assertThat(vm.freeAnswer.value).isEqualTo(FreeAnswerUiState.Idle)
        assertThat(api.freeAnswerCalls).isZero()
        assertThat(memory.observeTurns().first()).isEmpty()
    }

    private fun sessionWeek(
        weekStart: LocalDate,
        sessionDate: LocalDate,
        status: SessionStatus = SessionStatus.PLANNED,
        targets: PrescriptionTargets = PrescriptionTargets(primary = TargetKind.RPE),
        rationale: String = "Base aeróbica",
        durationMin: Int = 40,
        structure: WorkoutStructure? = null,
    ) = WeeklyPlan(
        weekStart = weekStart,
        sessions = listOf(
            PlannedSession(
                date = sessionDate,
                type = WorkoutType.EASY,
                title = "Rodagem",
                durationMin = durationMin,
                rationale = rationale,
                ruleIds = listOf("R-PLAN-02"),
                evidenceIds = listOf("EV-SEILER-2010"),
                targets = targets,
                status = status,
                structure = structure,
            ),
        ),
        weeklyMinutes = 40,
        longRunMinutes = null,
        qualityCount = 0,
        rationale = "Semana base",
        confidence = DataConfidence.MEDIUM,
        ruleIds = listOf("R-PLAN-02"),
        evidenceIds = listOf("EV-SEILER-2010"),
        createdOn = weekStart,
        engineVersion = WeeklyPlanGenerator.ENGINE_VERSION,
    )

    private fun sessionNextContext(
        sessionDate: LocalDate,
        today: LocalDate = LocalDate.of(2026, 11, 4),
        readiness: com.meucoach.core.domain.readiness.ReadinessResult? = null,
        prescription: DailyPrescription? = null,
        todayPrescription: DailyPrescription? = null,
        todayExecution: CoachExecution? = null,
        lastExecution: CoachExecution? = null,
        lastSession: PlannedSession? = null,
        lastPrescription: DailyPrescription? = null,
    ): CoachNextContext {
        val session = PlannedSession(
            date = sessionDate,
            type = WorkoutType.EASY,
            title = "Rodagem",
            durationMin = 40,
            rationale = "Base aeróbica",
            ruleIds = listOf("R-PLAN-02"),
            evidenceIds = listOf("EV-SEILER-2010"),
            status = SessionStatus.PLANNED,
        )
        return CoachNextContext(
            subject = CoachNextSubject.Training(session),
            today = today,
            hasPlan = true,
            hasProfile = true,
            readiness = readiness,
            prescription = prescription,
            todayPrescription = todayPrescription,
            todayExecution = todayExecution,
            lastExecution = lastExecution,
            lastSession = lastSession,
            lastPrescription = lastPrescription,
            todaySession = session.takeIf { it.date == today },
        )
    }

    @Test
    fun `session question calls free-answer with session context`(): Unit = runBlocking {
        consent.grant()
        plans.value = CoachPlanContext(sessionWeek(LocalDate.of(2026, 11, 2), LocalDate.of(2026, 11, 5)), "hash-s")
        next.value = sessionNextContext(LocalDate.of(2026, 11, 5))
        val api = FakeCoachApi(
            CoachRawResponse(title = "Amanhã", body = "Amanhã tem rodagem 40 min. Bora?"),
        )
        val vm = viewModel(api)
        vm.sendFreeText("o que tem amanhã?")

        val state = awaitFreeAnswer(vm)
        assertThat(state).isInstanceOf(FreeAnswerUiState.Ready::class.java)
        assertThat(api.freeAnswerCalls).isEqualTo(1)
        assertThat(api.lastFreeAnswerPrompt?.intent).isEqualTo(FreeInputIntent.ASK_SESSION)
        assertThat(api.lastFreeAnswerPrompt?.engineContext).contains("Rodagem")
        assertThat(api.lastFreeAnswerPrompt?.allowedMinutes).contains(40)
    }

    @Test
    fun `start stage reaches the session prompt and the engine context`(): Unit = runBlocking {
        consent.grant()
        plans.value = CoachPlanContext(sessionWeek(LocalDate.of(2026, 11, 2), LocalDate.of(2026, 11, 5)), "hash-s")
        next.value = sessionNextContext(LocalDate.of(2026, 11, 5))
        coachStage.value = CoachStageContext(
            com.meucoach.core.model.TrainingStage.START_TO_RUN,
            startToRunWeek = 1,
        )
        val api = FakeCoachApi(
            CoachRawResponse(title = "Amanhã", body = "Amanhã tem caminhada-corrida. Bora?"),
        )
        val vm = viewModel(api)
        vm.sendFreeText("o que tem amanhã?")

        awaitFreeAnswer(vm)
        assertThat(api.lastFreeAnswerPrompt?.trainingStage)
            .isEqualTo(com.meucoach.core.model.TrainingStage.START_TO_RUN)
        assertThat(api.lastFreeAnswerPrompt?.startToRunWeek).isEqualTo(1)
        assertThat(api.lastFreeAnswerPrompt?.engineContext).contains("FASE ATUAL: Começo")
        assertThat(api.lastFreeAnswerPrompt?.engineContext).contains("caminhada-corrida")
    }

    @Test
    fun `perguntas equivalentes do proximo treino aceitam a estrutura sem cair no fallback`(): Unit = runBlocking {
        consent.grant()
        val today = LocalDate.of(2026, 11, 4)
        val tomorrow = LocalDate.of(2026, 11, 5)
        val structure = WorkoutStructure(
            warmupMin = 8,
            blocks = listOf(
                WorkoutBlock(
                    kind = BlockKind.STRIDES,
                    repetitions = 6,
                    workSec = 20,
                    recoverySec = 60,
                ),
            ),
            cooldownMin = 9,
            totalMin = 25,
        )
        plans.value = CoachPlanContext(
            sessionWeek(
                weekStart = LocalDate.of(2026, 11, 2),
                sessionDate = tomorrow,
                durationMin = 25,
                structure = structure,
            ),
            "hash-structure",
        )
        next.value = sessionNextContext(tomorrow, today = today)
        val aiCopy = CoachRawResponse(
            title = "Amanhã",
            body = "Estrutura do dia: 8 min de aquecimento, 6 × 20 s fortes, " +
                "1 min de recuperação e 9 min de soltura.",
        )
        val api = FakeCoachApi(CoachRawResponse(title = "T", body = "Ok.")).apply {
            freeAnswerResponse = aiCopy
        }
        val vm = viewModel(api, FakeTimeProvider(Instant.parse("2026-11-04T12:00:00Z"), ZoneOffset.UTC))

        vm.sendFreeText("qual o plano para o próximo treino?")
        val first = awaitFreeAnswer(vm)
        assertThat(first).isInstanceOf(FreeAnswerUiState.Ready::class.java)
        assertThat((first as FreeAnswerUiState.Ready).texts.joinToString(" ")).contains("Estrutura do dia")
        assertThat(api.lastFreeAnswerPrompt?.allowedMinutes).contains(8, 1, 9, 25)
        assertThat(api.lastFreeAnswerPrompt?.allowedCounts).contains(6, 20)

        vm.sendFreeText("qual o plano para o treino de amanhã?")
        val second = awaitFreeAnswer(vm)
        assertThat(second).isInstanceOf(FreeAnswerUiState.Ready::class.java)
        assertThat((second as FreeAnswerUiState.Ready).texts.joinToString(" ")).contains("Estrutura do dia")

        assertThat(api.freeAnswerCalls).isEqualTo(2)
        assertThat(
            memory.observeTurns().first()
                .filterIsInstance<ChatTurn.Coach>()
                .mapNotNull { it.inputsHash }
                .none { it.contains("|fallback|") },
        ).isTrue()
    }

    @Test
    fun `how-to question calls free-answer with effort guidance`(): Unit = runBlocking {
        consent.grant()
        plans.value = CoachPlanContext(sessionWeek(LocalDate.of(2026, 11, 2), LocalDate.of(2026, 11, 5)), "hash-s")
        next.value = sessionNextContext(LocalDate.of(2026, 11, 5))
        val api = FakeCoachApi(
            CoachRawResponse(title = "Como correr", body = "Saia fácil e segure até o fim. Bora?"),
        )
        val vm = viewModel(api)
        vm.sendFreeText("me dá uma dica de como correr amanhã")

        val state = awaitFreeAnswer(vm)
        assertThat(state).isInstanceOf(FreeAnswerUiState.Ready::class.java)
        assertThat(api.freeAnswerCalls).isEqualTo(1)
        assertThat(api.lastFreeAnswerPrompt?.intent).isEqualTo(FreeInputIntent.ASK_HOW_TO_RUN)
        assertThat(api.lastFreeAnswerPrompt?.engineContext).contains("Como executar")
    }

    @Test
    fun `how-to question for today uses the structured apply card`(): Unit = runBlocking {
        consent.grant()
        plans.value = CoachPlanContext(sessionWeek(LocalDate.of(2026, 11, 2), LocalDate.of(2026, 11, 4)), "hash-s")
        next.value = sessionNextContext(LocalDate.of(2026, 11, 4), todayPrescription = todayPrescription())
        val prescription = todayPrescription()
        val briefing = requireNotNull(SessionBriefingEngine().brief(prescription, SessionStatus.PLANNED))
        todayWorkout.value = CoachTodayWorkoutData(
            today = LocalDate.of(2026, 11, 4),
            prescription = prescription,
            briefing = briefing,
            reference = null,
            sessionStatus = SessionStatus.PLANNED,
        )
        val packId = com.meucoach.core.domain.coach.CoachApplyWorkoutPackBuilder.build(briefing).id
        val api = FakeCoachApi(
            CoachRawResponse(
                title = "Como aplicar",
                body = "Hoje é rodagem: comece soltinho.",
                sections = listOf(
                    CoachSection("Como executar", "Comece soltinho."),
                    CoachSection("O que observar", "Mantenha o esforço fácil."),
                    CoachSection("Se apertar", "Reduza e feche leve."),
                ),
                factsUsed = listOf(packId),
            ),
        )
        val vm = viewModel(api)
        vm.sendFreeText("como aplico o treino de hoje?")

        val state = awaitApplyWorkout(vm)
        assertThat(api.freeAnswerCalls).isEqualTo(1)
        assertThat(api.lastFreeAnswerPrompt?.mode).isEqualTo(CoachAnswerMode.APPLY)
        assertThat(api.lastFreeAnswerPrompt?.intent).isEqualTo(FreeInputIntent.ASK_HOW_TO_RUN)
        assertThat(api.lastFreeAnswerPrompt?.facts).isNotEmpty
        assertThat(state.narrative).isInstanceOf(CoachApplyWorkoutNarrative.Ready::class.java)
        assertThat((state.narrative as CoachApplyWorkoutNarrative.Ready).sections).hasSize(3)
    }

    @Test
    fun `CTA proativo usa o mesmo fluxo do pedido digitado`(): Unit = runBlocking {
        consent.grant()
        plans.value = CoachPlanContext(sessionWeek(LocalDate.of(2026, 11, 2), LocalDate.of(2026, 11, 4)), "hash-s")
        next.value = sessionNextContext(LocalDate.of(2026, 11, 4), todayPrescription = todayPrescription())
        val prescription = todayPrescription()
        val briefing = requireNotNull(SessionBriefingEngine().brief(prescription, SessionStatus.PLANNED))
        todayWorkout.value = CoachTodayWorkoutData(
            today = LocalDate.of(2026, 11, 4),
            prescription = prescription,
            briefing = briefing,
            reference = null,
            sessionStatus = SessionStatus.PLANNED,
        )
        val packId = com.meucoach.core.domain.coach.CoachApplyWorkoutPackBuilder.build(briefing).id
        val api = FakeCoachApi(
            CoachRawResponse(
                title = "Como aplicar",
                body = "Hoje é rodagem: comece soltinho.",
                sections = listOf(
                    CoachSection("Como executar", "Comece soltinho."),
                    CoachSection("O que observar", "Mantenha o esforço fácil."),
                    CoachSection("Se apertar", "Reduza e feche leve."),
                ),
                factsUsed = listOf(packId),
            ),
        )
        val vm = viewModel(api)
        vm.requestApplyWorkout()

        val state = awaitApplyWorkout(vm)
        assertThat(api.freeAnswerCalls).isEqualTo(1)
        assertThat(api.lastFreeAnswerPrompt?.mode).isEqualTo(CoachAnswerMode.APPLY)
        assertThat(state.narrative).isInstanceOf(CoachApplyWorkoutNarrative.Ready::class.java)
    }

    @Test
    fun `apply nao persiste um segundo card alem da resposta validada`(): Unit = runBlocking {
        consent.grant()
        plans.value = CoachPlanContext(sessionWeek(LocalDate.of(2026, 11, 2), LocalDate.of(2026, 11, 4)), "hash-s")
        next.value = sessionNextContext(LocalDate.of(2026, 11, 4), todayPrescription = todayPrescription())
        val prescription = todayPrescription()
        val briefing = requireNotNull(SessionBriefingEngine().brief(prescription, SessionStatus.PLANNED))
        todayWorkout.value = CoachTodayWorkoutData(
            today = LocalDate.of(2026, 11, 4),
            prescription = prescription,
            briefing = briefing,
            reference = null,
            sessionStatus = SessionStatus.PLANNED,
        )
        val packId = com.meucoach.core.domain.coach.CoachApplyWorkoutPackBuilder.build(briefing).id
        val api = FakeCoachApi(
            CoachRawResponse(
                title = "Como aplicar",
                body = "Hoje é rodagem: comece soltinho.",
                sections = listOf(
                    CoachSection("Como executar", "Comece soltinho."),
                    CoachSection("O que observar", "Mantenha o esforço fácil."),
                    CoachSection("Se apertar", "Reduza e feche leve."),
                ),
                factsUsed = listOf(packId),
            ),
        )
        val vm = viewModel(api)
        vm.requestApplyWorkout()
        val first = awaitApplyWorkout(vm)
        assertThat(first.narrative).isInstanceOf(CoachApplyWorkoutNarrative.Ready::class.java)

        vm.requestApplyWorkout()
        withTimeout(2_000) {
            while (
                vm.exchanges.value.size < 2 ||
                vm.exchanges.value.last().answer !is FreeAnswerUiState.Attached
            ) {
                delay(1)
            }
        }

        val turns = memory.observeTurns().first()
        val you = turns.filterIsInstance<ChatTurn.You>().single()
        val answers = turns.filterIsInstance<ChatTurn.Coach>()
            .filter { it.origin == ChatTurn.Origin.ANSWER }
        assertThat(answers).hasSize(1)
        assertThat(answers.single().inputsHash).isEqualTo(first.inputsHash)
        val visibleToday = com.meucoach.core.domain.coach.ChatTurns.todayTurns(
            turns,
            timeProvider.currentDate(),
            timeProvider.zoneId.value,
        )
        val visible = filterPersistedThread(visibleToday, setOf(you.body), setOf(first.inputsHash))
        assertThat(visible).isEmpty()
    }

    @Test
    fun `rest day answers locally without a model call`(): Unit = runBlocking {
        consent.grant()
        plans.value = CoachPlanContext(sessionWeek(LocalDate.of(2026, 11, 2), LocalDate.of(2026, 11, 5)), "hash-s")
        next.value = sessionNextContext(LocalDate.of(2026, 11, 5))
        val api = FakeCoachApi(CoachRawResponse(title = "T", body = "Ok."))
        val vm = viewModel(api)
        vm.sendFreeText("o que tem domingo?")

        val state = awaitFreeAnswer(vm)
        assertThat(state).isInstanceOf(FreeAnswerUiState.Ready::class.java)
        assertThat((state as FreeAnswerUiState.Ready).texts.joinToString(" ")).contains("descanso")
        assertThat(api.freeAnswerCalls).isZero()
    }

    @Test
    fun `past day answers locally without a model call`(): Unit = runBlocking {
        consent.grant()
        plans.value = CoachPlanContext(sessionWeek(LocalDate.of(2026, 11, 2), LocalDate.of(2026, 11, 5)), "hash-s")
        next.value = sessionNextContext(LocalDate.of(2026, 11, 5))
        val api = FakeCoachApi(CoachRawResponse(title = "T", body = "Ok."))
        val vm = viewModel(api)
        vm.sendFreeText("o que tinha ontem?")

        val state = awaitFreeAnswer(vm)
        assertThat(state).isInstanceOf(FreeAnswerUiState.Ready::class.java)
        assertThat((state as FreeAnswerUiState.Ready).texts.joinToString(" ")).contains("já passou")
        assertThat(api.freeAnswerCalls).isZero()
    }

    @Test
    fun `done today answers locally without a model call`(): Unit = runBlocking {
        consent.grant()
        val today = LocalDate.of(2026, 11, 4)
        val doneSession = PlannedSession(
            date = today,
            type = WorkoutType.EASY,
            title = "Rodagem",
            durationMin = 40,
            rationale = "Base aeróbica",
            ruleIds = listOf("R-PLAN-02"),
            evidenceIds = listOf("EV-SEILER-2010"),
            status = SessionStatus.DONE,
            completionEvidence = com.meucoach.core.model.CompletionEvidence.MANUAL,
        )
        plans.value = CoachPlanContext(
            WeeklyPlan(
                weekStart = LocalDate.of(2026, 11, 2),
                sessions = listOf(doneSession),
                weeklyMinutes = 40,
                longRunMinutes = null,
                qualityCount = 0,
                rationale = "Semana base",
                confidence = DataConfidence.MEDIUM,
                ruleIds = listOf("R-PLAN-02"),
                evidenceIds = listOf("EV-SEILER-2010"),
                createdOn = LocalDate.of(2026, 11, 2),
                engineVersion = WeeklyPlanGenerator.ENGINE_VERSION,
            ),
            "hash-s",
        )
        next.value = sessionNextContext(today, today)
        val api = FakeCoachApi(CoachRawResponse(title = "T", body = "Ok."))
        val vm = viewModel(api)
        vm.sendFreeText("como corro hoje?")

        val state = awaitFreeAnswer(vm)
        assertThat(state).isInstanceOf(FreeAnswerUiState.Ready::class.java)
        assertThat(api.freeAnswerCalls).isZero()
    }

    @Test
    fun `session without a plan answers deterministically`(): Unit = runBlocking {
        consent.grant()
        val api = FakeCoachApi(CoachRawResponse(title = "T", body = "Ok."))
        val vm = viewModel(api)
        vm.sendFreeText("o que tem amanhã?")

        val state = awaitFreeAnswer(vm)
        assertThat(state).isInstanceOf(FreeAnswerUiState.Ready::class.java)
        assertThat(api.freeAnswerCalls).isZero()
    }

    @Test
    fun `amanha no domingo cai fora da semana sem chamar o modelo`(): Unit = runBlocking {
        consent.grant()
        val sunday = LocalDate.of(2026, 11, 22)
        plans.value = CoachPlanContext(
            sessionWeek(LocalDate.of(2026, 11, 16), sunday),
            "hash-sunday",
        )
        next.value = sessionNextContext(sunday, sunday)
        val api = FakeCoachApi(CoachRawResponse(title = "T", body = "Ok."))
        val sundayTime = FakeTimeProvider(Instant.parse("2026-11-22T12:00:00Z"), ZoneOffset.UTC)
        val vm = viewModel(api, sundayTime)
        vm.sendFreeText("o que tem amanhã?")

        val state = awaitFreeAnswer(vm)
        assertThat(state).isInstanceOf(FreeAnswerUiState.Ready::class.java)
        assertThat((state as FreeAnswerUiState.Ready).texts.joinToString(" ")).contains("outra semana")
        assertThat(api.freeAnswerCalls).isZero()
    }

    @Test
    fun `coach usa a data do perfil depois da meia-noite UTC`(): Unit = runBlocking {
        consent.grant()
        val localToday = LocalDate.of(2026, 11, 24)
        plans.value = CoachPlanContext(
            sessionWeek(LocalDate.of(2026, 11, 23), localToday),
            "hash-local",
        )
        next.value = sessionNextContext(localToday, today = localToday)
        val api = FakeCoachApi(CoachRawResponse(title = "T", body = "Ok."))
        val lateNight = FakeTimeProvider(
            Instant.parse("2026-11-25T00:30:00Z"),
            ZoneId.of("America/Sao_Paulo"),
        )
        val vm = viewModel(api, lateNight)
        vm.sendFreeText("como corro hoje?")

        val state = awaitFreeAnswer(vm)
        assertThat(state).isInstanceOf(FreeAnswerUiState.Ready::class.java)
        assertThat(api.freeAnswerCalls).isEqualTo(1)
        assertThat(api.lastFreeAnswerPrompt?.engineContext).contains("Hoje (2026-11-24)")
    }

    @Test
    fun `ontem usa offset exato e responde passado sem chamar o modelo`(): Unit = runBlocking {
        consent.grant()
        plans.value = CoachPlanContext(sessionWeek(LocalDate.of(2026, 11, 2), LocalDate.of(2026, 11, 5)), "hash-s")
        next.value = sessionNextContext(LocalDate.of(2026, 11, 5))
        val api = FakeCoachApi(CoachRawResponse(title = "T", body = "Ok."))
        val vm = viewModel(api)
        vm.sendFreeText("o que tem ontem?")

        val state = awaitFreeAnswer(vm)
        assertThat(state).isInstanceOf(FreeAnswerUiState.Ready::class.java)
        assertThat((state as FreeAnswerUiState.Ready).texts.joinToString(" ")).contains("já passou")
        assertThat(api.freeAnswerCalls).isZero()
    }

    @Test
    fun `deterministic rest persists ANSWER next to the question`(): Unit = runBlocking {
        consent.grant()
        plans.value = CoachPlanContext(sessionWeek(LocalDate.of(2026, 11, 2), LocalDate.of(2026, 11, 5)), "hash-s")
        next.value = sessionNextContext(LocalDate.of(2026, 11, 5))
        val api = FakeCoachApi(CoachRawResponse(title = "T", body = "Ok."))
        val vm = viewModel(api)
        vm.sendFreeText("o que tem domingo?")

        val state = awaitFreeAnswer(vm)
        assertThat(state).isInstanceOf(FreeAnswerUiState.Ready::class.java)
        assertThat(api.freeAnswerCalls).isZero()
        val turns = memory.observeTurns().first()
        assertThat(turns.filterIsInstance<ChatTurn.You>()).hasSize(1)
        val answers = turns.filterIsInstance<ChatTurn.Coach>()
            .filter { it.origin == ChatTurn.Origin.ANSWER }
        assertThat(answers).hasSize(1)
        assertThat(answers.single().inputsHash).contains("local")
        assertThat(answers.single().title).isNotBlank()
        assertThat(answers.single().body).isNotBlank()
    }

    @Test
    fun `deterministic clarify capabilities and refusal all persist ANSWER`(): Unit = runBlocking {
        consent.grant()
        val api = FakeCoachApi(CoachRawResponse(title = "T", body = "Ok."))
        val vm = viewModel(api)
        vm.sendFreeText("só tenho pouco tempo quinta")
        assertThat(awaitFreeAnswer(vm)).isInstanceOf(FreeAnswerUiState.Ready::class.java)
        vm.sendFreeText("o que você pode fazer?")
        assertThat(awaitFreeAnswer(vm)).isInstanceOf(FreeAnswerUiState.Ready::class.java)
        vm.sendFreeText("estou com dor no joelho")
        assertThat(awaitFreeAnswer(vm)).isInstanceOf(FreeAnswerUiState.Ready::class.java)

        val turns = memory.observeTurns().first()
        assertThat(turns.filterIsInstance<ChatTurn.You>()).hasSize(3)
        val answers = turns.filterIsInstance<ChatTurn.Coach>()
            .filter { it.origin == ChatTurn.Origin.ANSWER }
        assertThat(answers).hasSize(3)
    }

    @Test
    fun `second send while loading is ignored and retry reuses the exchange`(): Unit = runBlocking {
        consent.grant()
        plans.value = CoachPlanContext(sessionWeek(LocalDate.of(2026, 11, 2), LocalDate.of(2026, 11, 5)), "hash-s")
        next.value = sessionNextContext(LocalDate.of(2026, 11, 5))
        val api = GatedCoachApi()
        val vm = viewModel(api)
        vm.sendFreeText("o que tem?")
        withTimeout(5_000) {
            while (api.freeAnswerCalls < 1) {
                delay(1)
            }
        }
        vm.sendFreeText("como corro?")

        assertThat(vm.exchanges.value).hasSize(1)
        assertThat(api.freeAnswerCalls).isEqualTo(1)
        assertThat(memory.observeTurns().first().filterIsInstance<ChatTurn.You>()).hasSize(1)
        api.gate.complete(CoachRawResponse(title = "Amanhã", body = "Amanhã tem rodagem 40 min. Bora?"))

        val state = awaitFreeAnswer(vm)
        assertThat(state).isInstanceOf(FreeAnswerUiState.Ready::class.java)
        assertThat(vm.exchanges.value).hasSize(1)
        assertThat(vm.exchanges.value.single().answer).isEqualTo(state)
    }

    @Test
    fun `sono curto chega ao contexto da sessao sem numero solto`() {
        consent.grant()
        val today = LocalDate.of(2026, 11, 4)
        plans.value = CoachPlanContext(sessionWeek(LocalDate.of(2026, 11, 2), today), "hash-s")
        next.value = sessionNextContext(
            sessionDate = today,
            today = today,
            readiness = com.meucoach.core.domain.readiness.ReadinessResult(
                score = 55,
                level = com.meucoach.core.model.ReadinessLevel.AMBER,
                confidence = DataConfidence.MEDIUM,
                components = mapOf(com.meucoach.core.domain.readiness.ReadinessComponent.SUBJECTIVE to 60),
                missing = emptySet(),
                flags = setOf(com.meucoach.core.domain.readiness.ReadinessFlag.SHORT_SLEEP),
            ),
        )
        val api = FakeCoachApi(
            CoachRawResponse(title = "Hoje", body = "Comece soltinho e encaixe o ritmo. Topa?"),
        )
        val vm = viewModel(api)
        vm.sendFreeText("como corro hoje?")

        val state = awaitFreeAnswer(vm)
        assertThat(state).isInstanceOf(FreeAnswerUiState.Ready::class.java)
        assertThat(api.lastFreeAnswerPrompt?.engineContext).contains("Sono curto")
    }

    @Test
    fun `resposta de sessao carrega referencia do motor e grava nos bullets`(): Unit = runBlocking {
        consent.grant()
        val targets = PrescriptionTargets(
            pace = com.meucoach.core.domain.prescription.PaceTarget(
                fast = Pace.fromSecondsPerKm(364),
                slow = Pace.fromSecondsPerKm(392),
            ),
            heartRate = com.meucoach.core.domain.prescription.HeartRateTarget(minBpm = 140, maxBpm = 155),
            primary = TargetKind.HEART_RATE,
        )
        plans.value = CoachPlanContext(
            sessionWeek(LocalDate.of(2026, 11, 2), LocalDate.of(2026, 11, 4), targets = targets),
            "hash-s",
        )
        next.value = sessionNextContext(LocalDate.of(2026, 11, 4))
        val api = FakeCoachApi(
            CoachRawResponse(title = "Hoje", body = "Comece soltinho e encaixe o ritmo. Topa?"),
        )
        val vm = viewModel(api)
        vm.sendFreeText("como corro hoje?")

        val state = awaitFreeAnswer(vm)
        assertThat(state).isInstanceOf(FreeAnswerUiState.Ready::class.java)
        val ready = state as FreeAnswerUiState.Ready
        assertThat(ready.reference).containsExactly("Ritmo: entre 6:04 e 6:32 por km", "FC: até 155 bpm")
        val answers = memory.observeTurns().first().filterIsInstance<ChatTurn.Coach>()
            .filter { it.origin == ChatTurn.Origin.ANSWER }
        assertThat(answers.single().bullets).contains("Ritmo: entre 6:04 e 6:32 por km")
    }

    @Test
    fun `progress question calls free-answer with rollup context`(): Unit = runBlocking {
        consent.grant()
        progress.value = progressContext()
        val api = FakeCoachApi(
            CoachRawResponse(title = "Evolução", body = "3 de 3, volume bom. Bora?"),
        )
        val vm = viewModel(api)
        vm.sendFreeText("e como anda minha evolução?")

        val state = awaitFreeAnswer(vm)
        assertThat(state).isInstanceOf(FreeAnswerUiState.Ready::class.java)
        assertThat(api.freeAnswerCalls).isEqualTo(1)
        assertThat(api.lastFreeAnswerPrompt?.intent).isEqualTo(FreeInputIntent.ASK_PROGRESS)
        assertThat(api.lastFreeAnswerPrompt?.engineContext).contains("3 de 3")
        assertThat(api.lastFreeAnswerPrompt?.allowedMinutes).contains(114)
    }

    @Test
    fun `progress without closed weeks answers deterministically`(): Unit = runBlocking {
        consent.grant()
        progress.value = CoachProgressContext(emptyList(), null, 0, null, LocalDate.of(2026, 11, 16))
        val api = FakeCoachApi(CoachRawResponse(title = "T", body = "Ok."))
        val vm = viewModel(api)
        vm.sendFreeText("como anda minha evolução?")

        val state = awaitFreeAnswer(vm)
        assertThat(state).isInstanceOf(FreeAnswerUiState.Ready::class.java)
        assertThat((state as FreeAnswerUiState.Ready).texts.joinToString(" ")).contains("semanas fechadas")
        assertThat(api.freeAnswerCalls).isZero()
        assertThat(memory.observeTurns().first().filterIsInstance<ChatTurn.You>()).hasSize(1)
    }

    @Test
    fun `falha de rede na sessao responde com o motor e grava`(): Unit = runBlocking {
        consent.grant()
        plans.value = CoachPlanContext(sessionWeek(LocalDate.of(2026, 11, 2), LocalDate.of(2026, 11, 4)), "hash-s")
        next.value = sessionNextContext(LocalDate.of(2026, 11, 4))
        val api = FakeCoachApi(error = IOException("down"))
        val vm = viewModel(api)
        vm.sendFreeText("como corro hoje?")

        val state = awaitFreeAnswer(vm)
        assertThat(state).isInstanceOf(FreeAnswerUiState.Ready::class.java)
        assertThat((state as FreeAnswerUiState.Ready).texts.joinToString(" ")).contains("Hoje tem Rodagem")
        val answers = memory.observeTurns().first().filterIsInstance<ChatTurn.Coach>()
            .filter { it.origin == ChatTurn.Origin.ANSWER }
        assertThat(answers).hasSize(1)
        assertThat(answers.single().inputsHash).contains("coach-free-v1")
    }

    @Test
    fun `resposta de sessao invalida cai na dica do motor e grava`(): Unit = runBlocking {
        consent.grant()
        plans.value = CoachPlanContext(
            sessionWeek(
                weekStart = LocalDate.of(2026, 11, 2),
                sessionDate = LocalDate.of(2026, 11, 4),
                targets = PrescriptionTargets(primary = TargetKind.RPE, rpe = 7),
            ),
            "hash-s",
        )
        next.value = sessionNextContext(LocalDate.of(2026, 11, 4))
        val api = FakeCoachApi(CoachRawResponse(title = "T", body = "Mantém 5:30/km hoje."))
        val vm = viewModel(api)
        vm.sendFreeText("qual a dica para o treino de hoje?")

        val state = awaitFreeAnswer(vm)
        assertThat(state).isInstanceOf(FreeAnswerUiState.Ready::class.java)
        val ready = state as FreeAnswerUiState.Ready
        assertThat(ready.texts.joinToString(" ")).contains("Hoje tem Rodagem")
        assertThat(ready.reference).isNotEmpty()
        val answers = memory.observeTurns().first().filterIsInstance<ChatTurn.Coach>()
            .filter { it.origin == ChatTurn.Origin.ANSWER }
        assertThat(answers).hasSize(1)
        assertThat(answers.single().inputsHash).contains("fallback")
    }

    @Test
    fun `falha de rede no progresso responde com o quadro e grava`(): Unit = runBlocking {
        consent.grant()
        progress.value = progressContext()
        val api = FakeCoachApi(error = IOException("down"))
        val vm = viewModel(api)
        vm.sendFreeText("e como anda minha evolução?")

        val state = awaitFreeAnswer(vm)
        assertThat(state).isInstanceOf(FreeAnswerUiState.Ready::class.java)
        assertThat((state as FreeAnswerUiState.Ready).texts.joinToString(" ")).contains("Última semana")
        val answers = memory.observeTurns().first().filterIsInstance<ChatTurn.Coach>()
            .filter { it.origin == ChatTurn.Origin.ANSWER }
        assertThat(answers).hasSize(1)
    }

    @Test
    fun `echoQuestion appends an idle exchange and dedupes repeats`() {
        consent.grant()
        val api = FakeCoachApi(CoachRawResponse(title = "T", body = "Ok."))
        val vm = viewModel(api)
        vm.echoQuestion("Perdi o treino de ontem")
        vm.echoQuestion("Perdi o treino de ontem")
        vm.echoQuestion("  ")

        assertThat(vm.exchanges.value).hasSize(1)
        assertThat(vm.exchanges.value.single().question).isEqualTo("Perdi o treino de ontem")
        assertThat(vm.exchanges.value.single().answer).isEqualTo(FreeAnswerUiState.Idle)
        assertThat(api.freeAnswerCalls).isZero()
    }

    @Test
    fun `retry on failure reuses the exchange without duplicating the question`(): Unit = runBlocking {
        consent.grant()
        plans.value = CoachPlanContext(sessionWeek(LocalDate.of(2026, 11, 2), LocalDate.of(2026, 11, 5)), "hash-s")
        next.value = sessionNextContext(LocalDate.of(2026, 11, 5))
        val api = FakeCoachApi(error = IOException("down"))
        val vm = viewModel(api)
        vm.sendFreeText("explica minha semana?")
        val failed = vm.exchanges.value.single()

        assertThat(awaitFreeAnswer(vm)).isInstanceOf(FreeAnswerUiState.Fallback::class.java)
        vm.retryFreeAnswer(failed.id)

        val state = awaitFreeAnswer(vm)
        assertThat(state).isInstanceOf(FreeAnswerUiState.Fallback::class.java)
        assertThat(vm.exchanges.value).hasSize(1)
        assertThat(memory.observeTurns().first().filterIsInstance<ChatTurn.You>()).hasSize(1)
    }

    @Test
    fun `retry mira o exchange que falhou e nao duplica o YOU`(): Unit = runBlocking {
        consent.grant()
        val api = FakeCoachApi(error = IOException("down"))
        val vm = viewModel(api)
        vm.sendFreeText("o que é fartlek?")
        assertThat(awaitFreeAnswer(vm)).isInstanceOf(FreeAnswerUiState.Fallback::class.java)
        val first = vm.exchanges.value.single()

        api.error = null
        vm.sendFreeText("posso correr na chuva?")
        assertThat(awaitFreeAnswer(vm)).isInstanceOf(FreeAnswerUiState.Ready::class.java)
        assertThat(vm.exchanges.value).hasSize(2)

        vm.retryFreeAnswer(first.id)

        assertThat(awaitFreeAnswer(vm)).isInstanceOf(FreeAnswerUiState.Ready::class.java)
        assertThat(api.lastFreeAnswerPrompt?.question).isEqualTo("o que é fartlek?")
        assertThat(vm.exchanges.value).hasSize(2)
        assertThat(vm.exchanges.value.first().id).isEqualTo(first.id)
        assertThat(vm.exchanges.value.first().answer).isInstanceOf(FreeAnswerUiState.Ready::class.java)
        assertThat(memory.observeTurns().first().filterIsInstance<ChatTurn.You>().map { it.body })
            .containsExactlyInAnyOrder("o que é fartlek?", "posso correr na chuva?")
    }

    @Test
    fun `open question answers with the typed question and engine facts`(): Unit = runBlocking {
        consent.grant()
        plans.value = CoachPlanContext(sessionWeek(LocalDate.of(2026, 11, 2), LocalDate.of(2026, 11, 5)), "hash-s")
        next.value = sessionNextContext(LocalDate.of(2026, 11, 5), prescription = todayPrescription())
        val api = FakeCoachApi(
            CoachRawResponse(title = "Fartlek", body = "É brincar com o ritmo: acelera e alivia. Bora?"),
        )
        val vm = viewModel(api)
        vm.sendFreeText("o que é fartlek?")

        val state = awaitFreeAnswer(vm)
        assertThat(state).isInstanceOf(FreeAnswerUiState.Ready::class.java)
        val prompt = api.lastFreeAnswerPrompt
        assertThat(prompt?.intent).isEqualTo(FreeInputIntent.ASK_COACHING)
        assertThat(prompt?.question).isEqualTo("o que é fartlek?")
        assertThat(prompt?.engineContext).contains("PERGUNTA DO ATLETA", "Rodagem", "PRESCRIÇÃO")
        assertThat(prompt?.allowedCounts).isNotEmpty
    }

    @Test
    fun `open answer with an invented count falls back with a deterministic answer`(): Unit = runBlocking {
        consent.grant()
        plans.value = CoachPlanContext(sessionWeek(LocalDate.of(2026, 11, 2), LocalDate.of(2026, 11, 5)), "hash-s")
        next.value = sessionNextContext(LocalDate.of(2026, 11, 5))
        val api = FakeCoachApi(
            response = CoachRawResponse(title = "Foco", body = "Vamos manter os 40 min."),
        ).apply {
            freeAnswerResponse = CoachRawResponse(
                title = "Evolução",
                body = "Você fez 9 treinos na semana. Bora?",
            )
        }
        val vm = viewModel(api)
        vm.sendFreeText("posso correr na chuva?")

        val state = awaitFreeAnswer(vm)
        assertThat(state).isInstanceOf(FreeAnswerUiState.Fallback::class.java)
        assertThat((state as FreeAnswerUiState.Fallback).copy).doesNotContain("aqui embaixo")
        assertThat(api.freeAnswerCalls).isEqualTo(1)
        val answers = memory.observeTurns().first()
            .filterIsInstance<ChatTurn.Coach>()
            .filter { it.origin == ChatTurn.Origin.ANSWER }
        assertThat(answers).hasSize(1)
    }

    @Test
    fun `open answer network failure falls back without inventing`(): Unit = runBlocking {
        consent.grant()
        plans.value = CoachPlanContext(sessionWeek(LocalDate.of(2026, 11, 2), LocalDate.of(2026, 11, 5)), "hash-s")
        next.value = sessionNextContext(LocalDate.of(2026, 11, 5))
        val api = FakeCoachApi(error = IOException("down"))
        val vm = viewModel(api)
        vm.sendFreeText("posso correr na chuva?")

        val state = awaitFreeAnswer(vm)
        assertThat(state).isInstanceOf(FreeAnswerUiState.Fallback::class.java)
        assertThat((state as FreeAnswerUiState.Fallback).copy).contains("Sem conexão")
        assertThat(memory.observeTurns().first().filterIsInstance<ChatTurn.You>()).hasSize(1)
        assertThat(memory.observeTurns().first().filterIsInstance<ChatTurn.Coach>().map { it.origin })
            .contains(ChatTurn.Origin.ANSWER)
    }

    private fun todayPrescription() = DailyPrescription(
        date = LocalDate.of(2026, 11, 4),
        plannedSessionId = "session-1",
        plannedType = WorkoutType.EASY,
        plannedTitle = "Rodagem",
        plannedDurationMin = 40,
        prescribedType = WorkoutType.EASY,
        title = "Rodagem",
        prescribedDurationMin = 40,
        targets = PrescriptionTargets(primary = TargetKind.RPE, rpe = 4),
        adjustment = com.meucoach.core.domain.prescription.PrescriptionAdjustment.KEEP,
        rationale = "Dia verde, mantém a rodagem.",
        ruleIds = listOf("R-PRESC-01"),
        evidenceIds = listOf("EV-SEILER-2010"),
        confidence = com.meucoach.core.model.DataConfidence.HIGH,
        engineVersion = "daily-prescription-v6",
        inputsHash = "hash-p",
    )

    @Test
    fun `open answer carries today's prescription and execution`(): Unit = runBlocking {
        consent.grant()
        plans.value = CoachPlanContext(sessionWeek(LocalDate.of(2026, 11, 2), LocalDate.of(2026, 11, 4)), "hash-s")
        next.value = sessionNextContext(
            LocalDate.of(2026, 11, 4),
            prescription = todayPrescription(),
            todayPrescription = todayPrescription(),
            todayExecution = CoachExecution(
                date = LocalDate.of(2026, 11, 4),
                durationMin = 40,
                distanceKm = 4.1,
                rpe = 6,
            ),
        )
        val api = FakeCoachApi(
            response = CoachRawResponse(title = "Foco", body = "Vamos manter os 40 min."),
        ).apply {
            freeAnswerResponse = CoachRawResponse(
                title = "Avaliação",
                body = "Você fez 40 min e 4,1 km; RPE 6.",
            )
        }
        val vm = viewModel(api)
        vm.sendFreeText("avalie meu treino")

        val state = awaitFreeAnswer(vm)
        assertThat(state).isInstanceOf(FreeAnswerUiState.Ready::class.java)
        assertThat(api.lastFreeAnswerPrompt?.engineContext).contains(
            "PRESCRIÇÃO DE HOJE",
            "EXECUTADO HOJE: 40 min",
            "4.1 km",
            "RPE 6",
        )
        assertThat(api.lastFreeAnswerPrompt?.allowedMinutes).contains(40)
        assertThat(api.lastFreeAnswerPrompt?.allowedDistancesKm).contains(4.1)
        assertThat(api.lastFreeAnswerPrompt?.allowedCounts).contains(6)
    }

    @Test
    fun `open answer carries the last execution when today is rest`(): Unit = runBlocking {
        consent.grant()
        plans.value = CoachPlanContext(sessionWeek(LocalDate.of(2026, 11, 2), LocalDate.of(2026, 11, 6)), "hash-s")
        val lastSession = PlannedSession(
            date = LocalDate.of(2026, 11, 4),
            type = WorkoutType.EASY,
            title = "Rodagem",
            durationMin = 40,
            rationale = "Base aeróbica",
            ruleIds = listOf("R-PLAN-02"),
            evidenceIds = listOf("EV-SEILER-2010"),
            status = SessionStatus.DONE,
            completionEvidence = CompletionEvidence.MANUAL,
        )
        next.value = sessionNextContext(
            sessionDate = LocalDate.of(2026, 11, 6),
            today = LocalDate.of(2026, 11, 5),
            lastExecution = CoachExecution(
                date = LocalDate.of(2026, 11, 4),
                durationMin = 40,
                distanceKm = 4.1,
                rpe = 6,
            ),
            lastSession = lastSession,
            lastPrescription = todayPrescription(),
        )
        val api = FakeCoachApi(
            response = CoachRawResponse(title = "Foco", body = "Vamos manter os 40 min."),
        ).apply {
            freeAnswerResponse = CoachRawResponse(
                title = "Avaliação",
                body = "Você fez 40 min e 4,1 km; RPE 6.",
            )
        }
        val vm = viewModel(
            api,
            viewTimeProvider = FakeTimeProvider(Instant.parse("2026-11-05T12:00:00Z"), ZoneOffset.UTC),
        )
        vm.sendFreeText("avalie meu treino")

        val state = awaitFreeAnswer(vm)
        assertThat(state).isInstanceOf(FreeAnswerUiState.Ready::class.java)
        assertThat(api.lastFreeAnswerPrompt?.engineContext).contains(
            "EXECUTADO NO ÚLTIMO TREINO (Quarta): 40 min",
            "MOTIVO DO DIA (Quarta)",
            "4.1 km",
            "RPE 6",
        )
        assertThat(api.lastFreeAnswerPrompt?.allowedMinutes).contains(40)
        assertThat(api.lastFreeAnswerPrompt?.allowedDistancesKm).contains(4.1)
        assertThat(api.lastFreeAnswerPrompt?.allowedCounts).contains(6)
    }

    @Test
    fun `open answer can cite the four-week window printed in the dossier`(): Unit = runBlocking {
        consent.grant()
        plans.value = CoachPlanContext(sessionWeek(LocalDate.of(2026, 11, 2), LocalDate.of(2026, 11, 5)), "hash-s")
        progress.value = CoachProgressContext(
            weeks = listOf(weeklyReview()),
            easyPercent28d = 21,
            intensitySessions28d = 3,
            profile = null,
            today = LocalDate.of(2026, 11, 4),
        )
        next.value = sessionNextContext(LocalDate.of(2026, 11, 5))
        val api = FakeCoachApi(
            response = CoachRawResponse(title = "Foco", body = "Vamos manter os 40 min."),
        ).apply {
            freeAnswerResponse = CoachRawResponse(
                title = "Evolução",
                body = "Nas últimas 4 semanas você manteve o plano. Bora?",
            )
        }
        val vm = viewModel(api)
        vm.sendFreeText("avalie meu treino")

        val state = awaitFreeAnswer(vm)
        assertThat(state).isInstanceOf(FreeAnswerUiState.Ready::class.java)
        assertThat(api.lastFreeAnswerPrompt?.engineContext).contains("ÚLTIMAS 4 SEMANAS")
        assertThat(api.lastFreeAnswerPrompt?.allowedCounts).contains(4)
    }

    @Test
    fun `generic open answer does not carry the engine reference`(): Unit = runBlocking {
        consent.grant()
        plans.value = CoachPlanContext(sessionWeek(LocalDate.of(2026, 11, 2), LocalDate.of(2026, 11, 4)), "hash-s")
        next.value = sessionNextContext(LocalDate.of(2026, 11, 4), prescription = todayPrescription())
        val api = FakeCoachApi(
            response = CoachRawResponse(title = "Foco", body = "Vamos manter os 40 min."),
        ).apply {
            freeAnswerResponse = CoachRawResponse(
                title = "Intervalado",
                body = "É correr em pedaços: acelera forte, recupera e repete.",
            )
        }
        val vm = viewModel(api)
        vm.sendFreeText("o que é intervalado?")

        val state = awaitFreeAnswer(vm)
        assertThat(state).isInstanceOf(FreeAnswerUiState.Ready::class.java)
        assertThat((state as FreeAnswerUiState.Ready).reference).isEmpty()
    }

    @Test
    fun `open answer about today keeps the engine reference`(): Unit = runBlocking {
        consent.grant()
        plans.value = CoachPlanContext(sessionWeek(LocalDate.of(2026, 11, 2), LocalDate.of(2026, 11, 4)), "hash-s")
        next.value = sessionNextContext(LocalDate.of(2026, 11, 4), prescription = todayPrescription())
        val api = FakeCoachApi(
            response = CoachRawResponse(title = "Foco", body = "Vamos manter os 40 min."),
        ).apply {
            freeAnswerResponse = CoachRawResponse(
                title = "Chuva",
                body = "Pode correr, só ajusta o ritmo.",
            )
        }
        val vm = viewModel(api)
        vm.sendFreeText("posso correr na chuva?")

        val state = awaitFreeAnswer(vm)
        assertThat(state).isInstanceOf(FreeAnswerUiState.Ready::class.java)
        assertThat((state as FreeAnswerUiState.Ready).reference.joinToString(" ")).contains("Esforço")
    }

    @Test
    fun `analisa a ultima corrida com modo ANALYSIS e pacote de fatos`(): Unit = runBlocking {
        consent.grant()
        newRuns.setAutoAnalyzeRuns(false)
        lastRun.value = lastRunData()
        val api = FakeCoachApi(validRunAnalysis())
        val vm = viewModel(api)
        vm.sendFreeText("analisa minha última corrida")

        val card = awaitRunAnalysis(vm)
        assertThat(card.narrative).isInstanceOf(CoachRunAnalysisNarrative.Ready::class.java)
        val ready = card.narrative as CoachRunAnalysisNarrative.Ready
        val text = (listOf(ready.title, ready.body) + ready.sections.map { "${it.heading}: ${it.text}" })
            .joinToString(" ")
        assertThat(text).contains("Sua corrida", "O que foi bem", "Como aplicar")
        assertThat(vm.exchanges.value.single().answer).isEqualTo(FreeAnswerUiState.Attached)
        val prompt = api.lastFreeAnswerPrompt
        assertThat(prompt?.intent).isEqualTo(FreeInputIntent.ANALYZE_LAST_RUN)
        assertThat(prompt?.mode).isEqualTo(com.meucoach.core.domain.coach.CoachAnswerMode.ANALYSIS)
        assertThat(prompt?.facts).hasSize(1)
        assertThat(prompt?.facts?.single()?.id).isEqualTo("activity:$runDate:run-1")
        assertThat(prompt?.allowedMinutes).isEmpty()
        assertThat(prompt?.engineContext).contains("pacotes")
        val answers = memory.observeTurns().first().filterIsInstance<ChatTurn.Coach>()
            .filter { it.origin == ChatTurn.Origin.ANSWER }
        assertThat(answers).hasSize(1)
        assertThat(answers.single().inputsHash).startsWith("run|run-1|")
    }

    @Test
    fun `analise de ontem passa o dayOffset para a fonte`(): Unit = runBlocking {
        consent.grant()
        newRuns.setAutoAnalyzeRuns(false)
        lastRun.value = lastRunData()
        val vm = viewModel(FakeCoachApi(validRunAnalysis()))
        vm.sendFreeText("analisa a corrida de ontem")

        awaitRunAnalysis(vm)

        assertThat(requestedDayOffset).isEqualTo(-1)
    }

    @Test
    fun `sem corrida responde deterministico com CTA de importacao`(): Unit = runBlocking {
        consent.grant()
        val api = FakeCoachApi(validRunAnalysis())
        val vm = viewModel(api)
        vm.sendFreeText("analisa minha última corrida")

        val state = awaitFreeAnswer(vm)
        assertThat(state).isInstanceOf(FreeAnswerUiState.Ready::class.java)
        assertThat((state as FreeAnswerUiState.Ready).texts.joinToString(" ")).contains("Importar")
        assertThat(api.freeAnswerCalls).isZero()
        assertThat(memory.observeTurns().first().filterIsInstance<ChatTurn.You>()).hasSize(1)
    }

    @Test
    fun `cache da analise evita segunda chamada e nao duplica o turno`(): Unit = runBlocking {
        consent.grant()
        newRuns.setAutoAnalyzeRuns(false)
        lastRun.value = lastRunData()
        val api = FakeCoachApi(validRunAnalysis())
        val vm = viewModel(api)
        vm.sendFreeText("analisa minha última corrida")
        assertThat(awaitRunAnalysis(vm).narrative).isInstanceOf(CoachRunAnalysisNarrative.Ready::class.java)
        vm.sendFreeText("analisa minha última corrida")
        assertThat(awaitRunAnalysis(vm).narrative).isInstanceOf(CoachRunAnalysisNarrative.Ready::class.java)

        assertThat(api.freeAnswerCalls).isEqualTo(1)
        val answers = memory.observeTurns().first().filterIsInstance<ChatTurn.Coach>()
            .filter { it.origin == ChatTurn.Origin.ANSWER }
        assertThat(answers).hasSize(1)
    }

    @Test
    fun `analise invalida cai no fallback deterministico sem persistir`(): Unit = runBlocking {
        consent.grant()
        newRuns.setAutoAnalyzeRuns(false)
        lastRun.value = lastRunData()
        val api = FakeCoachApi(CoachRawResponse(title = "T", body = "Corra a 6:10/km hoje."))
        val vm = viewModel(api)
        vm.sendFreeText("analisa minha última corrida")

        val card = awaitRunAnalysis(vm)
        assertThat(card.narrative).isInstanceOf(CoachRunAnalysisNarrative.Error::class.java)
        assertThat((card.narrative as CoachRunAnalysisNarrative.Error).copy)
            .contains("não passou na checagem")
        assertThat(vm.exchanges.value.single().answer).isEqualTo(FreeAnswerUiState.Attached)
        assertThat(memory.observeTurns().first().filterIsInstance<ChatTurn.Coach>()).isEmpty()
    }

    @Test
    fun `falha de rede na analise cai no fallback deterministico sem persistir`(): Unit = runBlocking {
        consent.grant()
        newRuns.setAutoAnalyzeRuns(false)
        lastRun.value = lastRunData()
        val api = FakeCoachApi(error = IOException("down"))
        val vm = viewModel(api)
        vm.sendFreeText("analisa minha última corrida")

        val card = awaitRunAnalysis(vm)
        assertThat(card.narrative).isInstanceOf(CoachRunAnalysisNarrative.Fallback::class.java)
        assertThat((card.narrative as CoachRunAnalysisNarrative.Fallback).copy)
            .contains("Não consegui abrir a leitura da IA")
        assertThat(vm.exchanges.value.single().answer).isEqualTo(FreeAnswerUiState.Attached)
        assertThat(memory.observeTurns().first().filterIsInstance<ChatTurn.Coach>()).isEmpty()
    }

    @Test
    fun `revogar durante a analise nao publica nem persiste`(): Unit = runBlocking {
        consent.grant()
        lastRun.value = lastRunData()
        val api = GatedCoachApi()
        val vm = viewModel(api)
        vm.sendFreeText("analisa minha última corrida")
        withTimeout(5_000) {
            while (api.freeAnswerCalls < 1) {
                delay(1)
            }
        }

        vm.revoke()
        api.gate.complete(validRunAnalysis())
        dispatcher.scheduler.advanceUntilIdle()

        assertThat(vm.exchanges.value).isEmpty()
        assertThat(vm.freeAnswer.value).isEqualTo(FreeAnswerUiState.Idle)
        withTimeout(2_000) {
            while (memory.observeTurns().first().isNotEmpty()) {
                delay(1)
            }
        }
        assertThat(memory.observeTurns().first()).isEmpty()
    }

    @Test
    fun `analise leva os turnos recentes do dia`(): Unit = runBlocking {
        consent.grant()
        newRuns.setAutoAnalyzeRuns(false)
        // The fixed clock gives every repository write the same createdAt; insert
        // the previous turns with explicit, earlier instants so ordering is real.
        database.chatTurnDao().insert(
            com.meucoach.core.data.db.entity.ChatTurnEntity(
                id = "you-before-analysis",
                role = "YOU",
                title = "",
                body = "por que hoje é fácil?",
                bulletsJson = "[]",
                origin = null,
                weekStart = null,
                createdAt = Instant.parse("2026-11-04T11:00:00Z").toEpochMilli(),
                expiresAt = Instant.parse("2027-02-04T11:00:00Z").toEpochMilli(),
            ),
        )
        database.chatTurnDao().insert(
            com.meucoach.core.data.db.entity.ChatTurnEntity(
                id = "answer-before-analysis",
                role = "COACH",
                title = "Porque o sono foi curto.",
                body = "Hoje é leve.",
                bulletsJson = "[]",
                origin = "ANSWER",
                weekStart = null,
                createdAt = Instant.parse("2026-11-04T11:01:00Z").toEpochMilli(),
                expiresAt = Instant.parse("2027-02-04T11:01:00Z").toEpochMilli(),
                inputsHash = "old-answer",
            ),
        )
        lastRun.value = lastRunData()
        val api = FakeCoachApi(validRunAnalysis())
        val vm = viewModel(api)
        vm.sendFreeText("analisa minha última corrida")

        assertThat(awaitRunAnalysis(vm).narrative).isInstanceOf(CoachRunAnalysisNarrative.Ready::class.java)
        val recent = api.lastFreeAnswerPrompt?.recentTurns.orEmpty().map { it.text }.joinToString(" ")
        assertThat(recent).contains("por que hoje é fácil?", "Porque o sono foi curto.")
    }

    @Test
    fun `header status usa o modelo local quando a capability esta pronta`(): Unit = runBlocking {
        val vm = viewModel(
            api = FakeCoachApi(response = CoachRawResponse(title = "t", body = "b")),
            capability = CoachDeviceCapability(
                tier = CoachRuntimeTier.LARGE_MODEL,
                totalRamBytes = 11_350_576_000L,
                freeStorageBytes = 53_000_000_000L,
                isArm64 = true,
                isLowRamDevice = false,
                nanoStatus = null,
                modelId = "gemma4-e2b-it",
                modelBytes = 2_588_147_712L,
                structuredAnalysis = true,
            ),
        )

        val status = withTimeout(2_000) { vm.headerStatus.first { !it.loading } }

        assertThat(status.transport).isEqualTo(CoachTransport.LOCAL)
        assertThat(status.modelName).isEqualTo("Gemma 4 E2B")
    }

    @Test
    fun `header status cai para a nuvem sem modelo local`(): Unit = runBlocking {
        val vm = viewModel(api = FakeCoachApi(response = CoachRawResponse(title = "t", body = "b")))

        val status = withTimeout(2_000) { vm.headerStatus.first { !it.loading } }

        assertThat(status.transport).isEqualTo(CoachTransport.CLOUD)
        assertThat(status.modelName).isNull()
    }

    @Test
    fun `header status fica no plano quando nao ha ia`(): Unit = runBlocking {
        val vm = viewModel(api = DisabledCoachApi())

        val status = withTimeout(2_000) { vm.headerStatus.first { !it.loading } }

        assertThat(status.transport).isEqualTo(CoachTransport.PLAN_ONLY)
    }

    @Test
    fun `corrida nova analisa automaticamente com consentimento e toggle ligado`(): Unit = runBlocking {
        consent.grant()
        lastRun.value = lastRunData()
        val api = FakeCoachApi(validRunAnalysis())
        val vm = viewModel(api)

        val card = awaitRunAnalysis(vm)
        assertThat(card.automatic).isTrue()
        assertThat(api.freeAnswerCalls).isEqualTo(1)
        assertThat(newRuns.lastAnalyzedActivityId()).isEqualTo("run-1")
        assertThat(vm.runOffer.value).isNull()
        assertThat(vm.exchanges.value).isEmpty()
        val answers = memory.observeTurns().first().filterIsInstance<ChatTurn.Coach>()
            .filter { it.origin == ChatTurn.Origin.ANSWER }
        assertThat(answers).hasSize(1)
        assertThat(answers.single().inputsHash).startsWith("run|run-1|")
    }

    @Test
    fun `corrida nova com toggle desligado mostra oferta sem chamar a IA`(): Unit = runBlocking {
        consent.grant()
        newRuns.setAutoAnalyzeRuns(false)
        lastRun.value = lastRunData()
        val api = FakeCoachApi(validRunAnalysis())
        val vm = viewModel(api)

        val offer = awaitOffer(vm)
        assertThat(offer.activityId).isEqualTo("run-1")
        assertThat(api.freeAnswerCalls).isZero()
        assertThat(vm.runAnalysis.value).isEqualTo(CoachRunAnalysisUiState.Hidden)

        vm.analyzeOfferedRun()
        val card = awaitRunAnalysis(vm)
        assertThat(card.automatic).isFalse()
        assertThat(api.freeAnswerCalls).isEqualTo(1)
        assertThat(vm.runOffer.value).isNull()
    }

    @Test
    fun `limite diario de tres analises automaticas vira oferta`(): Unit = runBlocking {
        consent.grant()
        val today = timeProvider.currentDate()
        repeat(CoachNewRunStore.MAX_AUTOMATIC_PER_DAY) { newRuns.recordAutomaticAnalysis(today) }
        lastRun.value = lastRunData()
        val api = FakeCoachApi(validRunAnalysis())
        val vm = viewModel(api)

        val offer = awaitOffer(vm)
        assertThat(offer.activityId).isEqualTo("run-1")
        assertThat(api.freeAnswerCalls).isZero()
    }

    @Test
    fun `ligar o toggle pela oferta dispara a analise pendente`(): Unit = runBlocking {
        consent.grant()
        newRuns.setAutoAnalyzeRuns(false)
        lastRun.value = lastRunData()
        val api = FakeCoachApi(validRunAnalysis())
        val vm = viewModel(api)
        assertThat(awaitOffer(vm).activityId).isEqualTo("run-1")

        vm.setAutoAnalyzeRuns(true)
        val card = awaitRunAnalysis(vm)
        assertThat(card.automatic).isTrue()
        assertThat(api.freeAnswerCalls).isEqualTo(1)
    }

    @Test
    fun `grant depois da oferta liga a analise automatica`(): Unit = runBlocking {
        lastRun.value = lastRunData()
        val api = FakeCoachApi(validRunAnalysis())
        val vm = viewModel(api)
        assertThat(awaitOffer(vm).activityId).isEqualTo("run-1")
        assertThat(api.freeAnswerCalls).isZero()

        vm.grant()
        val card = awaitRunAnalysis(vm)
        assertThat(card.automatic).isTrue()
        assertThat(api.freeAnswerCalls).isEqualTo(1)
    }

    @Test
    fun `pedido explicito aproveita a analise automatica sem segunda chamada`(): Unit = runBlocking {
        consent.grant()
        lastRun.value = lastRunData()
        val api = FakeCoachApi(validRunAnalysis())
        val vm = viewModel(api)
        assertThat(awaitRunAnalysis(vm).automatic).isTrue()

        vm.sendFreeText("analisa minha última corrida")
        withTimeout(2_000) {
            while (
                vm.exchanges.value.singleOrNull()?.answer != FreeAnswerUiState.Attached ||
                vm.runAnalysis.value !is CoachRunAnalysisUiState.Ready
            ) {
                delay(1)
            }
        }
        val card = vm.runAnalysis.value as CoachRunAnalysisUiState.Ready
        assertThat(card.automatic).isFalse()
        assertThat(vm.exchanges.value.single().answer).isEqualTo(FreeAnswerUiState.Attached)
        assertThat(api.freeAnswerCalls).isEqualTo(1)
        val answers = memory.observeTurns().first().filterIsInstance<ChatTurn.Coach>()
            .filter { it.origin == ChatTurn.Origin.ANSWER }
        assertThat(answers).hasSize(1)
    }

    @Test
    fun `retry da narrativa reaproveita o cartao deterministico`(): Unit = runBlocking {
        consent.grant()
        newRuns.setAutoAnalyzeRuns(false)
        lastRun.value = lastRunData()
        val api = FakeCoachApi(error = IOException("down"))
        val vm = viewModel(api)
        vm.sendFreeText("analisa minha última corrida")
        assertThat(awaitRunAnalysis(vm).narrative)
            .isInstanceOf(CoachRunAnalysisNarrative.Fallback::class.java)

        vm.retryRunAnalysis()
        assertThat(awaitRunAnalysis(vm).narrative)
            .isInstanceOf(CoachRunAnalysisNarrative.Fallback::class.java)
        assertThat(api.freeAnswerCalls).isEqualTo(2)
    }

    @Test
    fun `corrida ja analisada nao volta a oferecer nem chamar a IA`(): Unit = runBlocking {
        consent.grant()
        lastRun.value = lastRunData()
        val api = FakeCoachApi(validRunAnalysis())
        val first = viewModel(api)
        assertThat(awaitRunAnalysis(first).automatic).isTrue()
        assertThat(api.freeAnswerCalls).isEqualTo(1)

        val second = viewModel(api)
        dispatcher.scheduler.advanceUntilIdle()
        assertThat(second.runOffer.value).isNull()
        assertThat(second.runAnalysis.value).isEqualTo(CoachRunAnalysisUiState.Hidden)
        assertThat(api.freeAnswerCalls).isEqualTo(1)
    }

    private fun lastRunData(id: String = "run-1", date: LocalDate = runDate): CoachLastRunData {
        val start = Instant.parse("2026-11-04T10:00:00Z")
        val imported = ImportedActivity(
            source = ActivitySource.FIT,
            sport = Sport.RUNNING,
            startTime = start,
            durationSec = 1_800,
            distanceM = 5_000.0,
            movingTimeSec = 1_750,
            averageHeartRate = 150,
            maxHeartRate = 170,
            averagePace = Pace.fromSecondsPerKm(360),
            averageCadenceSpm = 170,
            elevationGainM = 40.0,
            deviceName = "Garmin",
        )
        val summary = ActivitySummary(
            id = id,
            source = ActivitySource.FIT,
            sport = Sport.RUNNING,
            startTime = start,
            durationSec = 1_800,
            distance = Distance(5_000.0),
            averageHeartRate = 150,
            maxHeartRate = 170,
            averagePace = Pace.fromSecondsPerKm(360),
            averageCadenceSpm = 170,
        )
        return CoachLastRunData(
            activity = StoredActivity(
                id = id,
                imported = imported,
                importedAt = start,
                rawFilePath = "imports/run.fit",
                sourceFileSha256 = null,
                zoneId = "UTC",
                localDate = date,
            ),
            summary = summary,
            localDate = date,
            session = null,
            prescription = null,
            execution = null,
            comparison = SessionComparisonCalculator.compare(linkedPlan = null, activity = summary),
            readiness = null,
            checkIn = null,
            nextSession = null,
            today = date,
        )
    }

    private fun validRunAnalysis(id: String = "run-1", date: LocalDate = runDate) = CoachRawResponse(
        title = "Sua corrida",
        body = "Você fez 5,0 km em 30 min e sustentou o ritmo.",
        sections = listOf(
            CoachSection("O que foi bem", "Ritmo constante do começo ao fim."),
            CoachSection("O que observar", "A FC subiu no final; acompanhe nas próximas."),
            CoachSection("Como aplicar", "No próximo treino, comece tranquilo e mantenha a respiração."),
        ),
        factsUsed = listOf("activity:$date:$id"),
        suggestedAction = "NONE",
    )

    private class GatedCoachApi : com.meucoach.core.data.coach.CoachApi {
        var freeAnswerCalls = 0
        val gate = CompletableDeferred<CoachRawResponse>()
        override suspend fun explain(
            prompt: com.meucoach.core.domain.coach.CoachPrompt,
            kind: com.meucoach.core.data.coach.CoachKind,
        ): CoachRawResponse = throw IOException("unused")

        override suspend fun review(prompt: com.meucoach.core.domain.coach.CoachReviewPrompt): CoachRawResponse =
            throw IOException("unused")

        override suspend fun freeAnswer(prompt: CoachFreeAnswerPrompt): CoachRawResponse {
            freeAnswerCalls += 1
            return gate.await()
        }
    }

    @Test
    fun `valeu responde curto local sem rede e sem recusa medica`(): Unit = runBlocking {
        consent.grant()
        val api = FakeCoachApi(CoachRawResponse(title = "T", body = "Ok."))
        val vm = viewModel(api)
        vm.sendFreeText("valeu")

        val state = awaitFreeAnswer(vm)
        assertThat(state).isInstanceOf(FreeAnswerUiState.Ready::class.java)
        val copy = (state as FreeAnswerUiState.Ready).texts.joinToString(" ")
        assertThat(copy).contains("Valeu", "Bom treino")
        assertThat(copy).doesNotContain("diagnostico", "lesão", "doença")
        assertThat(api.freeAnswerCalls).isZero()
        val turns = memory.observeTurns().first()
        assertThat(turns.filterIsInstance<ChatTurn.You>().map { it.body })
            .contains("valeu")
    }

    @Test
    fun `bom dia responde curto local sem rede`(): Unit = runBlocking {
        consent.grant()
        val api = FakeCoachApi(CoachRawResponse(title = "T", body = "Ok."))
        val vm = viewModel(api)
        vm.sendFreeText("bom dia!")

        val state = awaitFreeAnswer(vm)
        assertThat(state).isInstanceOf(FreeAnswerUiState.Ready::class.java)
        assertThat(api.freeAnswerCalls).isZero()
    }

    @Test
    fun `nao entendi pede clarificacao sem rede`(): Unit = runBlocking {
        consent.grant()
        val api = FakeCoachApi(CoachRawResponse(title = "T", body = "Ok."))
        val vm = viewModel(api)
        vm.sendFreeText("não entendi")

        val state = awaitFreeAnswer(vm)
        assertThat(state).isInstanceOf(FreeAnswerUiState.Ready::class.java)
        assertThat((state as FreeAnswerUiState.Ready).texts.joinToString(" ")).contains("o dia")
        assertThat(api.freeAnswerCalls).isZero()
    }

    @Test
    fun `todayTurns reune a conversa de hoje em ordem sem duplicar o voo`(): Unit = runBlocking {
        consent.grant()
        plans.value = CoachPlanContext(sessionWeek(LocalDate.of(2026, 11, 2), LocalDate.of(2026, 11, 5)), "hash-s")
        next.value = sessionNextContext(LocalDate.of(2026, 11, 5))
        val api = FakeCoachApi(
            CoachRawResponse(title = "Entendido", body = "Semana leve e consistente. Bora?"),
        )
        val vm = viewModel(api)
        vm.sendFreeText("explica minha semana?")
        assertThat(awaitFreeAnswer(vm)).isInstanceOf(FreeAnswerUiState.Ready::class.java)

        val thread = withTimeout(2_000) {
            var current = vm.todayTurns.value
            while (current.size < 2) {
                kotlinx.coroutines.delay(1)
                current = vm.todayTurns.value
            }
            current
        }
        assertThat(thread.filterIsInstance<ChatTurn.You>().map { it.body })
            .containsExactly("explica minha semana?")
        assertThat(thread.map { it.id }).doesNotHaveDuplicates()
        assertThat(thread.zipWithNext { a, b -> a.createdAt <= b.createdAt }.all { it }).isTrue()
    }

    @Test
    fun `reabrir o app mantem a conversa de hoje`(): Unit = runBlocking {
        consent.grant()
        plans.value = CoachPlanContext(sessionWeek(LocalDate.of(2026, 11, 2), LocalDate.of(2026, 11, 5)), "hash-s")
        next.value = sessionNextContext(LocalDate.of(2026, 11, 5))
        val api = FakeCoachApi(
            CoachRawResponse(title = "Entendido", body = "Semana leve e consistente. Bora?"),
        )
        val first = viewModel(api)
        first.sendFreeText("explica minha semana?")
        assertThat(awaitFreeAnswer(first)).isInstanceOf(FreeAnswerUiState.Ready::class.java)
        withTimeout(2_000) {
            while (first.todayTurns.value.size < 2) {
                kotlinx.coroutines.delay(1)
            }
        }

        val second = viewModel(api)
        val reopened = withTimeout(2_000) {
            var current = second.todayTurns.value
            while (current.size < 2) {
                kotlinx.coroutines.delay(1)
                current = second.todayTurns.value
            }
            current
        }
        assertThat(reopened.filterIsInstance<ChatTurn.You>().map { it.body })
            .containsExactly("explica minha semana?")
    }

    @Test
    fun `recentTurns no payload traz so o dia atual com no maximo 4`(): Unit = runBlocking {
        consent.grant()
        plans.value = CoachPlanContext(sessionWeek(LocalDate.of(2026, 11, 2), LocalDate.of(2026, 11, 5)), "hash-s")
        next.value = sessionNextContext(LocalDate.of(2026, 11, 5))
        // Yesterday's turn must never cross into today's context (Fase 2b).
        database.chatTurnDao().insert(
            com.meucoach.core.data.db.entity.ChatTurnEntity(
                id = "you-yesterday",
                role = "YOU",
                title = "",
                body = "ontem?",
                bulletsJson = "[]",
                origin = null,
                weekStart = null,
                createdAt = java.time.Instant.parse("2026-11-03T12:00:00Z").toEpochMilli(),
                expiresAt = java.time.Instant.parse("2027-02-01T12:00:00Z").toEpochMilli(),
                inputsHash = null,
            ),
        )
        val api = FakeCoachApi(
            CoachRawResponse(title = "Entendido", body = "Semana leve e consistente. Bora?"),
        )
        val vm = viewModel(api)
        vm.sendFreeText("explica minha semana?")
        assertThat(awaitFreeAnswer(vm)).isInstanceOf(FreeAnswerUiState.Ready::class.java)
        vm.sendFreeText("e como foi?")
        assertThat(awaitFreeAnswer(vm)).isInstanceOf(FreeAnswerUiState.Ready::class.java)

        val prompt = api.lastFreeAnswerPrompt
        assertThat(prompt).isNotNull
        assertThat(prompt!!.recentTurns.size).isLessThanOrEqualTo(4)
        assertThat(prompt.recentTurns.flatMap { listOf(it.text) }.joinToString(" "))
            .doesNotContain("ontem?")
    }

    @Test
    fun `tres turnos do feeling e reabertura`(): Unit = runBlocking {
        consent.grant()
        plans.value = CoachPlanContext(sessionWeek(LocalDate.of(2026, 11, 2), LocalDate.of(2026, 11, 5)), "hash-s")
        next.value = sessionNextContext(LocalDate.of(2026, 11, 5))
        val api = FakeCoachApi(
            response = CoachRawResponse(title = "Foco", body = "Vamos manter os 40 min."),
        ).apply {
            freeAnswerResponse = CoachRawResponse(
                title = "Entendido",
                body = "Amanhã tem rodagem 40 min. Bora?",
            )
        }
        val vm = viewModel(api)
        vm.sendFreeText("por que hoje é fácil?")
        assertThat(awaitFreeAnswer(vm)).isInstanceOf(FreeAnswerUiState.Ready::class.java)
        vm.sendFreeText("e amanhã?")
        assertThat(awaitFreeAnswer(vm)).isInstanceOf(FreeAnswerUiState.Ready::class.java)
        vm.sendFreeText("valeu")
        assertThat(awaitFreeAnswer(vm)).isInstanceOf(FreeAnswerUiState.Ready::class.java)

        val turns = memory.observeTurns().first()
        assertThat(turns.filterIsInstance<ChatTurn.You>()).hasSize(3)
        val reopened = viewModel(api)
        val thread = withTimeout(2_000) {
            var current = reopened.todayTurns.value
            while (current.filterIsInstance<ChatTurn.You>().size < 3) {
                kotlinx.coroutines.delay(1)
                current = reopened.todayTurns.value
            }
            current
        }
        // Fixed test clock stamps every turn with the same millis; order is
        // proven by the domain test with distinct times. Here we prove the
        // thread survives a reopen with all three questions.
        assertThat(thread.filterIsInstance<ChatTurn.You>().map { it.body })
            .containsExactlyInAnyOrder("por que hoje é fácil?", "e amanhã?", "valeu")
    }
}
