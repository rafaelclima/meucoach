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
import com.meucoach.app.coach.CoachGuardsContext
import com.meucoach.app.coach.CoachLastRunData
import com.meucoach.app.coach.CoachLastRunSource
import com.meucoach.app.coach.CoachNextContext
import com.meucoach.app.coach.CoachPlanContext
import com.meucoach.app.coach.CoachPlanSource
import com.meucoach.app.coach.CoachProgressContext
import com.meucoach.app.coach.CoachProgressSource
import com.meucoach.app.coach.CoachReviewSource
import com.meucoach.app.coach.CoachSources
import com.meucoach.app.coach.CoachStageSource
import com.meucoach.app.coach.CoachTodayWorkoutData
import com.meucoach.app.coach.CoachTodayWorkoutSource
import com.meucoach.app.firstrun.FirstRunTipIds
import com.meucoach.app.firstrun.FirstRunTipStore
import com.meucoach.app.replan.ProfilePlanEvaluationStore
import com.meucoach.app.replan.ReplanControllerFactory
import com.meucoach.app.replan.ReplanOperations
import com.meucoach.app.replan.ReplanSuggestionStore
import com.meucoach.app.time.FakeTimeProvider
import com.meucoach.app.ui.replan.LessTimeChange
import com.meucoach.core.data.coach.CoachMemoryRepository
import com.meucoach.core.data.db.MeuCoachDatabase
import com.meucoach.core.data.repository.ActivityRepository
import com.meucoach.core.data.repository.CheckInRepository
import com.meucoach.core.data.repository.DailyMetricsRepository
import com.meucoach.core.data.repository.ProfileRepository
import com.meucoach.core.data.repository.RaceEventRepository
import com.meucoach.core.data.repository.SessionExecutionRepository
import com.meucoach.core.data.repository.TrainingPlanRepository
import com.meucoach.core.data.start.StartToRunStore
import com.meucoach.core.domain.coach.CoachStageContext
import com.meucoach.core.domain.prescription.PlannedSession
import com.meucoach.core.domain.prescription.SessionStatus
import com.meucoach.core.domain.prescription.WeeklyPlan
import com.meucoach.core.domain.prescription.WeeklyPlanGenerator
import com.meucoach.core.domain.prescription.WorkoutType
import com.meucoach.core.domain.replan.PlanReplanner
import com.meucoach.core.model.DataConfidence
import com.meucoach.core.model.WeeklyAvailability
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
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
import java.time.Clock
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/**
 * CL-08 slimming: the legacy suites (consent gate, parser routing, narrative
 * loaders, history/next/guards/progress states) were deleted with the code
 * they exercised; what remains is the first-open tip, history clearing and
 * the deterministic replan machine the Coach Livre still drives.
 */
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

    private lateinit var plans: MutableStateFlow<CoachPlanContext?>
    private lateinit var reviews: MutableStateFlow<com.meucoach.core.domain.review.WeeklyReview?>
    private lateinit var next: MutableStateFlow<CoachNextContext>
    private lateinit var guards: MutableStateFlow<CoachGuardsContext>
    private lateinit var progress: MutableStateFlow<CoachProgressContext>
    private lateinit var lastRun: MutableStateFlow<CoachLastRunData?>
    private lateinit var todayWorkout: MutableStateFlow<CoachTodayWorkoutData?>
    private lateinit var coachStage: MutableStateFlow<CoachStageContext>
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
        appScopes.forEach { it.cancel() }
        appScopes.clear()
        dispatcher.scheduler.advanceUntilIdle()
        shadowOf(Looper.getMainLooper()).idle()
        database.close()
    }

    @Test
    fun `opening the coach arms the first-open tip once`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val tips = FirstRunTipStore(context, prefsName = "coach-tips-${System.nanoTime()}")

        val vm = viewModel(firstRunTips = tips)

        assertThat(tips.isDue(FirstRunTipIds.COACH_FIRST_OPEN)).isTrue()
        assertThat(vm.showFirstOpenTip.value).isTrue()

        tips.markShown(FirstRunTipIds.COACH_FIRST_OPEN)
        val reopened = viewModel(firstRunTips = tips)

        assertThat(reopened.showFirstOpenTip.value).isFalse()
        assertThat(tips.isDue(FirstRunTipIds.COACH_FIRST_OPEN)).isFalse()
    }

    @Test
    fun `apagar historico limpa apenas a memoria do coach`(): Unit = runBlocking {
        planRepository.saveWeek(plan())
        memory.recordChatYouTurn("pergunta livre")
        memory.recordChatCoachTurn("resposta livre", emptyList())

        val vm = viewModel()
        vm.clearHistory()

        withTimeout(2_000) {
            while (database.chatTurnDao().getAll().isNotEmpty()) {
                kotlinx.coroutines.yield()
            }
        }
        assertThat(database.trainingPlanDao().getPlan("2026-11-16")).isNotNull()
    }

    @Test
    fun `acao rapida no Coach mostra a sugestao e o aceite pode ser desfeito`(): Unit = runBlocking {
        seedReplan()
        val vm = viewModel()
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
        val vm = viewModel()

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
        val vm = viewModel()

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
        val vm = viewModel()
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
        val vm = viewModel()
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
        val vm = viewModel()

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

    private fun viewModel(firstRunTips: FirstRunTipStore? = null): CoachViewModel {
        val appScope = CoroutineScope(dispatcher)
        appScopes += appScope
        val vm = CoachViewModel(
            sources = CoachSources(
                plans = object : CoachPlanSource {
                    override fun observeCurrent() = plans
                },
                reviews = object : CoachReviewSource {
                    override fun observeLastClosedWeek() = reviews
                },
                next = object : com.meucoach.app.coach.CoachNextSource {
                    override fun observeNext() = next
                },
                guards = object : com.meucoach.app.coach.CoachGuardsSource {
                    override fun observeGuards() = guards
                },
                progress = object : CoachProgressSource {
                    override fun observeProgress() = progress
                },
                lastRun = object : CoachLastRunSource {
                    override suspend fun load(dayOffset: Int?): CoachLastRunData? = lastRun.value
                },
                todayWorkout = object : CoachTodayWorkoutSource {
                    override suspend fun load() = todayWorkout.value
                },
                stage = object : CoachStageSource {
                    override val stage = coachStage
                },
            ),
            memory = memory,
            timeProvider = timeProvider,
            appScope = appScope,
            replanFactory = replanFactory,
            firstRunTips = firstRunTips,
        )
        viewModels += vm
        return vm
    }

    private fun emptyNextContext(hasPlan: Boolean = true) = CoachNextContext(
        subject = null,
        today = LocalDate.of(2026, 11, 16),
        hasPlan = hasPlan,
        hasProfile = true,
    )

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
}
