package com.meucoach.app.ui.coach

import android.content.Context
import android.os.Looper
import androidx.lifecycle.viewModelScope
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.meucoach.app.application.ApplyReplan
import com.meucoach.app.application.EvaluateReplan
import com.meucoach.app.application.ReplanContextBuilder
import com.meucoach.app.application.TrainingSignalSource
import com.meucoach.app.application.UndoReplan
import com.meucoach.app.application.UndoSessionAnticipation
import com.meucoach.app.coach.CoachGuardsContext
import com.meucoach.app.coach.CoachGuardsSource
import com.meucoach.app.coach.CoachLastRunData
import com.meucoach.app.coach.CoachLastRunSource
import com.meucoach.app.coach.CoachLivreCloudActivation
import com.meucoach.app.coach.CoachLivreLocalAvailability
import com.meucoach.app.coach.CoachLivreLocalAvailabilityProbe
import com.meucoach.app.coach.CoachLivreRoutingPreference
import com.meucoach.app.coach.CoachLivreRoutingStore
import com.meucoach.app.coach.CoachNextContext
import com.meucoach.app.coach.CoachNextSource
import com.meucoach.app.coach.CoachPlanContext
import com.meucoach.app.coach.CoachPlanSource
import com.meucoach.app.coach.CoachProgressContext
import com.meucoach.app.coach.CoachProgressSource
import com.meucoach.app.coach.CoachReviewSource
import com.meucoach.app.coach.CoachSources
import com.meucoach.app.coach.CoachStageSource
import com.meucoach.app.coach.CoachTodayWorkoutData
import com.meucoach.app.coach.CoachTodayWorkoutSource
import com.meucoach.app.coach.RoutingCoachLivreEngine
import com.meucoach.app.coach.litert.CoachLivreAnswerEngine
import com.meucoach.app.coach.litert.CoachLivreBackend
import com.meucoach.app.coach.litert.CoachLivreEngine
import com.meucoach.app.coach.litert.CoachLivreErrorKind
import com.meucoach.app.coach.litert.CoachLivreEvent
import com.meucoach.app.coach.litert.CoachLivreModelUnavailableException
import com.meucoach.app.coach.litert.CoachLivreSession
import com.meucoach.app.coach.litert.CoachLivreSessionConfig
import com.meucoach.app.coach.litert.CoachLivreTurnRequest
import com.meucoach.app.replan.ProfilePlanEvaluationStore
import com.meucoach.app.replan.ReplanControllerFactory
import com.meucoach.app.replan.ReplanOperations
import com.meucoach.app.replan.ReplanSuggestionStore
import com.meucoach.app.time.FakeTimeProvider
import com.meucoach.app.time.TimeProvider
import com.meucoach.core.data.coach.CoachApi
import com.meucoach.core.data.coach.CoachCapabilitySource
import com.meucoach.core.data.coach.CoachDeviceCapability
import com.meucoach.core.data.coach.CoachMemoryRepository
import com.meucoach.core.data.coach.CoachRuntimeTier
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
import com.meucoach.core.domain.coach.CoachMessageKind
import com.meucoach.core.domain.coach.CoachProvenance
import com.meucoach.core.domain.coach.CoachRawResponse
import com.meucoach.core.domain.coach.CoachStageContext
import com.meucoach.core.domain.coach.chat.CoachChatConversation
import com.meucoach.core.domain.coach.chat.CoachChatMessage
import com.meucoach.core.domain.coach.chat.CoachChatRole
import com.meucoach.core.domain.coach.chat.CoachContextSnapshot
import com.meucoach.core.domain.coach.chat.CoachToolLoopPolicy
import com.meucoach.core.domain.coach.chat.CoachTraceEntry
import com.meucoach.core.domain.coach.chat.CoachTracePolicy
import com.meucoach.core.domain.coach.gateway.ActivityDetailDto
import com.meucoach.core.domain.coach.gateway.ActivityQuery
import com.meucoach.core.domain.coach.gateway.ActivitySeriesBucketDto
import com.meucoach.core.domain.coach.gateway.ActivitySeriesQuery
import com.meucoach.core.domain.coach.gateway.ActivitySummaryDto
import com.meucoach.core.domain.coach.gateway.AppStateDto
import com.meucoach.core.domain.coach.gateway.AppStateQuery
import com.meucoach.core.domain.coach.gateway.CalculateDto
import com.meucoach.core.domain.coach.gateway.CalculateQuery
import com.meucoach.core.domain.coach.gateway.ChatHistoryQuery
import com.meucoach.core.domain.coach.gateway.ChatTurnDto
import com.meucoach.core.domain.coach.gateway.CoachDataGateway
import com.meucoach.core.domain.coach.gateway.DailyHealthDto
import com.meucoach.core.domain.coach.gateway.GatewayMeta
import com.meucoach.core.domain.coach.gateway.GatewayResult
import com.meucoach.core.domain.coach.gateway.HealthQuery
import com.meucoach.core.domain.coach.gateway.KnowledgeDto
import com.meucoach.core.domain.coach.gateway.KnowledgeQuery
import com.meucoach.core.domain.coach.gateway.PlanQuery
import com.meucoach.core.domain.coach.gateway.PlanResultDto
import com.meucoach.core.domain.coach.gateway.ProfileDto
import com.meucoach.core.domain.coach.gateway.ProfileQuery
import com.meucoach.core.domain.coach.gateway.ProgressDto
import com.meucoach.core.domain.coach.gateway.ProgressQuery
import com.meucoach.core.domain.coach.gateway.RaceDto
import com.meucoach.core.domain.coach.gateway.RacesQuery
import com.meucoach.core.domain.coach.gateway.SearchActivitiesQuery
import com.meucoach.core.domain.coach.gateway.TrainingHistoryDto
import com.meucoach.core.domain.coach.gateway.TrainingHistoryQuery
import com.meucoach.core.domain.coach.gateway.TrainingStateDto
import com.meucoach.core.domain.coach.gateway.TrainingStateQuery
import com.meucoach.core.domain.coach.gateway.WeatherDto
import com.meucoach.core.domain.coach.gateway.WeatherQuery
import com.meucoach.core.domain.feedback.SessionComparisonCalculator
import com.meucoach.core.domain.prescription.DailyPrescription
import com.meucoach.core.domain.prescription.PlannedSession
import com.meucoach.core.domain.prescription.PrescriptionAdjustment
import com.meucoach.core.domain.prescription.PrescriptionTargets
import com.meucoach.core.domain.prescription.SessionStatus
import com.meucoach.core.domain.prescription.TargetKind
import com.meucoach.core.domain.prescription.WeeklyPlan
import com.meucoach.core.domain.prescription.WorkoutType
import com.meucoach.core.domain.review.WeeklyAdherence
import com.meucoach.core.domain.review.WeeklyReview
import com.meucoach.core.domain.review.WeeklyReviewStatus
import com.meucoach.core.domain.review.WeeklyVolume
import com.meucoach.core.model.ActivitySource
import com.meucoach.core.model.ActivitySummary
import com.meucoach.core.model.AthleteProfile
import com.meucoach.core.model.DataConfidence
import com.meucoach.core.model.Distance
import com.meucoach.core.model.ImportedActivity
import com.meucoach.core.model.Pace
import com.meucoach.core.model.Sex
import com.meucoach.core.model.Sport
import com.meucoach.core.model.TrainingStage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.toList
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
import org.robolectric.shadows.ShadowLog
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class CoachLivreChatViewModelTest {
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
    private lateinit var reviews: MutableStateFlow<WeeklyReview?>
    private lateinit var next: MutableStateFlow<CoachNextContext>
    private lateinit var guards: MutableStateFlow<CoachGuardsContext>
    private lateinit var progress: MutableStateFlow<CoachProgressContext>
    private lateinit var lastRun: MutableStateFlow<CoachLastRunData?>
    private lateinit var todayWorkout: MutableStateFlow<CoachTodayWorkoutData?>
    private lateinit var coachStage: MutableStateFlow<CoachStageContext>
    private lateinit var database: MeuCoachDatabase
    private lateinit var clock: MutableClock
    private lateinit var timeProvider: FakeTimeProvider
    private lateinit var memory: CoachMemoryRepository
    private lateinit var profiles: ProfileRepository
    private lateinit var replanFactory: ReplanControllerFactory
    private val viewModels = mutableListOf<CoachViewModel>()
    private val appScopes = mutableListOf<CoroutineScope>()
    private var idCounter = 0

    @OptIn(ExperimentalCoroutinesApi::class)
    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        plans = MutableStateFlow(null)
        reviews = MutableStateFlow(null)
        next = MutableStateFlow(emptyNextContext())
        guards = MutableStateFlow(CoachGuardsContext(emptyList()))
        progress = MutableStateFlow(CoachProgressContext(emptyList(), null, 0, null, LocalDate.of(2026, 12, 23)))
        lastRun = MutableStateFlow(null)
        todayWorkout = MutableStateFlow(null)
        coachStage = MutableStateFlow(CoachStageContext.STANDARD)
        clock = MutableClock(Instant.parse("2026-12-23T15:00:00Z"))
        timeProvider = FakeTimeProvider(clock.instant(), ZoneId.of("America/Sao_Paulo"))
        database = Room
            .inMemoryDatabaseBuilder(context, MeuCoachDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        memory = CoachMemoryRepository(database, clock) { "id-${++idCounter}" }
        profiles = ProfileRepository(database, clock)
        val checkIns = CheckInRepository(database, clock)
        val planRepository = TrainingPlanRepository(database, clock)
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
            store = ReplanSuggestionStore(context, "livre-replan-${System.nanoTime()}"),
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

    private fun viewModel(
        engine: CoachLivreAnswerEngine?,
        viewTimeProvider: TimeProvider = timeProvider,
    ): CoachViewModel {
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
                next = object : CoachNextSource {
                    override fun observeNext() = next
                },
                guards = object : CoachGuardsSource {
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
            timeProvider = viewTimeProvider,
            appScope = appScope,
            replanFactory = replanFactory,
            livreEngine = engine,
            profiles = profiles,
        )
        viewModels += vm
        return vm
    }

    private suspend fun awaitState(vm: CoachViewModel, predicate: (CoachLivreUiState) -> Boolean): CoachLivreUiState =
        withTimeout(5_000) {
            vm.livreState.first(predicate)
        }

    private suspend fun awaitDone(vm: CoachViewModel): CoachLivreAnswerState.Done =
        awaitState(vm) { it.answer is CoachLivreAnswerState.Done }.answer as CoachLivreAnswerState.Done

    private fun saveProfile(name: String?): Unit = runBlocking {
        profiles.saveProfile(
            AthleteProfile(
                id = "athlete-1",
                birthDate = LocalDate.of(1990, 1, 1),
                sex = Sex.MALE,
                timezone = "America/Sao_Paulo",
                name = name,
            ),
        )
    }

    private fun setNow(instant: Instant) {
        clock.instant = instant
        timeProvider.setNow(instant)
    }

    @Test
    fun `envio livre aceita texto longo sem parser e persiste YOU antes da inferencia`(): Unit = runBlocking {
        saveProfile("Marina")
        val backend = FakeBackend().apply {
            plannerGate = CompletableDeferred()
            plannerEntered = CompletableDeferred()
            plannerResponses += """{"calls":[]}"""
            speakerChunks = listOf("Resposta livre.")
        }
        val gateway = FakeGateway()
        val engine = CoachLivreEngine(backend, gateway, nowMillis = { 0L })
        val vm = viewModel(engine)
        val longText = "estou com dor no joelho e arritmia? " + "x".repeat(620)

        vm.sendFreeText(longText)
        backend.plannerEntered!!.await()
        val persistedBeforeAnswer = memory.observeTurns().first()
        assertThat(persistedBeforeAnswer.filterIsInstance<ChatTurn.You>().map { it.body })
            .containsExactly(longText.trim())
        assertThat(vm.livreState.value.answer).isInstanceOf(CoachLivreAnswerState.Planning::class.java)

        backend.plannerGate!!.complete(Unit)
        val done = awaitDone(vm)

        assertThat(done.text).isEqualTo("Resposta livre.")
        assertThat(backend.sessions.first().completePrompts.single()).contains(longText.trim())
        vm.sendFreeText("   ")
        assertThat(memory.observeTurns().first().filterIsInstance<ChatTurn.You>()).hasSize(1)
    }

    @Test
    fun `Done persiste COACH uma vez com trace e provenance sem duplicar ao reabrir`(): Unit = runBlocking {
        saveProfile("Marina")
        val backend = FakeBackend().apply {
            plannerResponses +=
                """{"calls":[{"tool":"get_health","arguments":{"from":"2026-12-20","to":"2026-12-23"}}]}"""
            speakerChunks = listOf("Você dormiu ", "bem.")
        }
        val gateway = FakeGateway().apply {
            healthItems = listOf(
                DailyHealthDto(date = "2026-12-20", sleepDurationMin = 420),
                DailyHealthDto(date = "2026-12-21", sleepDurationMin = 400),
            )
            healthMeta = GatewayMeta(count = 2)
        }
        val engine = CoachLivreEngine(backend, gateway, nowMillis = { 0L })
        val vm = viewModel(engine)

        vm.sendFreeText("Como foi meu sono?")
        val done = awaitDone(vm)

        assertThat(done.trace).containsExactly(CoachTraceEntry("get_health", 2, "2026-12"))
        val turns = memory.observeTurns().first()
        assertThat(turns.filterIsInstance<ChatTurn.You>().map { it.body }).containsExactly("Como foi meu sono?")
        val coach = turns.filterIsInstance<ChatTurn.Coach>().single()
        assertThat(coach.origin).isEqualTo(ChatTurn.Origin.CHAT)
        assertThat(coach.body).isEqualTo("Você dormiu bem.")
        assertThat(coach.title).isEmpty()
        assertThat(coach.bullets).isEmpty()
        assertThat(coach.inputsHash).isNull()
        assertThat(coach.traceJson).isEqualTo(CoachTracePolicy.toJson(done.trace))
        assertThat(coach.provenance).isEqualTo(
            CoachProvenance(CoachProvenance.TRANSPORT_LOCAL, "fake-model"),
        )

        val reopened = viewModel(engine)
        val reopenedState = awaitState(reopened) { it.messages.size == 2 }
        assertThat(reopenedState.messages.map { it.role })
            .containsExactly(CoachChatRole.USER, CoachChatRole.ASSISTANT)
        val assistant = reopenedState.messages.last()
        assertThat(assistant.body).isEqualTo("Você dormiu bem.")
        assertThat(assistant.trace).containsExactly(CoachTraceEntry("get_health", 2, "2026-12"))
        assertThat(assistant.provenance).isEqualTo(CoachProvenance(CoachProvenance.TRANSPORT_LOCAL, "fake-model"))
        assertThat(memory.observeTurns().first()).hasSize(2)
    }

    @Test
    fun `Done persistido usa a proveniencia do evento e nao deriva fixa do engine`(): Unit = runBlocking {
        saveProfile("Marina")
        val provenance = CoachProvenance(CoachProvenance.TRANSPORT_PROXY, "deepseek-flash")
        val engine = FakeAnswerEngine(
            modelId = "modelo-do-engine-ignorado",
            events = listOf(
                CoachLivreEvent.Preparing,
                CoachLivreEvent.Generating,
                CoachLivreEvent.TextDelta("Resposta da nuvem."),
                CoachLivreEvent.Done(
                    text = "Resposta da nuvem.",
                    trace = emptyList(),
                    factsTruncated = false,
                    provenance = provenance,
                ),
            ),
        )
        val vm = viewModel(engine)

        vm.sendFreeText("Oi")
        val done = awaitDone(vm)

        assertThat(done.text).isEqualTo("Resposta da nuvem.")
        val coach = memory.observeTurns().first().filterIsInstance<ChatTurn.Coach>().single()
        assertThat(coach.origin).isEqualTo(ChatTurn.Origin.CHAT)
        assertThat(coach.provenance).isEqualTo(provenance)
        val state = awaitState(vm) {
            it.messages.any { message -> message.role == CoachChatRole.ASSISTANT }
        }
        assertThat(state.messages.last().provenance).isEqualTo(provenance)
    }

    @Test
    fun `roteador AUTO com nuvem persiste proveniencia proxy e modelo retornado`(): Unit = runBlocking {
        saveProfile("Marina")
        val provenance = CoachProvenance(CoachProvenance.TRANSPORT_PROXY, "deepseek-flash-retornado")
        val cloud = FakeAnswerEngine(
            modelId = "deepseek-flash",
            events = listOf(
                CoachLivreEvent.Preparing,
                CoachLivreEvent.Generating,
                CoachLivreEvent.TextDelta("Resposta da nuvem."),
                CoachLivreEvent.Done(
                    text = "Resposta da nuvem.",
                    trace = emptyList(),
                    factsTruncated = false,
                    provenance = provenance,
                ),
            ),
        )
        val local = FakeAnswerEngine(
            modelId = "local-model",
            events = listOf(
                CoachLivreEvent.Done(
                    text = "Resposta local.",
                    trace = emptyList(),
                    factsTruncated = false,
                    provenance = CoachProvenance(CoachProvenance.TRANSPORT_LOCAL, "local-model"),
                ),
            ),
        )
        val vm = viewModel(
            RoutingCoachLivreEngine(
                localEngine = local,
                cloudEngineProvider = { cloud },
                routingStore = FakeRoutingStore(CoachLivreRoutingPreference.AUTO),
                localAvailability = FakeLocalAvailabilityProbe(CoachLivreLocalAvailability.AVAILABLE),
                cloudActivation = CoachLivreCloudActivation { true },
                nowMillis = { 0L },
            ),
        )

        vm.sendFreeText("Como estou?")
        val done = awaitDone(vm)

        assertThat(done.text).isEqualTo("Resposta da nuvem.")
        val coach = memory.observeTurns().first()
            .filterIsInstance<ChatTurn.Coach>()
            .single { it.origin == ChatTurn.Origin.CHAT }
        assertThat(coach.provenance).isEqualTo(provenance)
        assertThat(coach.body).isEqualTo("Resposta da nuvem.")
    }

    @Test
    fun `roteador AUTO em fallback local persiste proveniencia local sem duplicar YOU`(): Unit = runBlocking {
        saveProfile("Marina")
        val localProvenance = CoachProvenance(CoachProvenance.TRANSPORT_LOCAL, "local-model")
        val local = FakeAnswerEngine(
            modelId = "local-model",
            events = listOf(
                CoachLivreEvent.Preparing,
                CoachLivreEvent.Generating,
                CoachLivreEvent.TextDelta("Resposta local."),
                CoachLivreEvent.Done(
                    text = "Resposta local.",
                    trace = emptyList(),
                    factsTruncated = false,
                    provenance = localProvenance,
                ),
            ),
        )
        val cloud = FakeAnswerEngine(
            modelId = "deepseek-flash",
            events = listOf(
                CoachLivreEvent.Preparing,
                CoachLivreEvent.Error(CoachLivreErrorKind.MODEL_UNAVAILABLE),
            ),
        )
        val vm = viewModel(
            RoutingCoachLivreEngine(
                localEngine = local,
                cloudEngineProvider = { cloud },
                routingStore = FakeRoutingStore(CoachLivreRoutingPreference.AUTO),
                localAvailability = FakeLocalAvailabilityProbe(CoachLivreLocalAvailability.AVAILABLE),
                cloudActivation = CoachLivreCloudActivation { true },
                nowMillis = { 0L },
            ),
        )

        vm.sendFreeText("Como estou?")
        val done = awaitDone(vm)

        assertThat(done.text).isEqualTo("Resposta local.")
        val turns = memory.observeTurns().first()
        assertThat(turns.filterIsInstance<ChatTurn.You>().map { it.body }).containsExactly("Como estou?")
        val coach = turns.filterIsInstance<ChatTurn.Coach>().single { it.origin == ChatTurn.Origin.CHAT }
        assertThat(coach.provenance).isEqualTo(localProvenance)
    }

    @Test
    fun `roteador AUTO com erro apos delta nao persiste COACH nem parcial`(): Unit = runBlocking {
        saveProfile("Marina")
        val local = FakeAnswerEngine(
            modelId = "local-model",
            events = listOf(
                CoachLivreEvent.Done(
                    text = "Resposta local.",
                    trace = emptyList(),
                    factsTruncated = false,
                    provenance = CoachProvenance(CoachProvenance.TRANSPORT_LOCAL, "local-model"),
                ),
            ),
        )
        val cloud = FakeAnswerEngine(
            modelId = "deepseek-flash",
            events = listOf(
                CoachLivreEvent.Preparing,
                CoachLivreEvent.Generating,
                CoachLivreEvent.TextDelta("Parcial da nuvem"),
                CoachLivreEvent.Error(CoachLivreErrorKind.INFERENCE),
            ),
        )
        val vm = viewModel(
            RoutingCoachLivreEngine(
                localEngine = local,
                cloudEngineProvider = { cloud },
                routingStore = FakeRoutingStore(CoachLivreRoutingPreference.AUTO),
                localAvailability = FakeLocalAvailabilityProbe(CoachLivreLocalAvailability.AVAILABLE),
                cloudActivation = CoachLivreCloudActivation { true },
                nowMillis = { 0L },
            ),
        )

        vm.sendFreeText("Como estou?")
        val error = awaitState(vm) { it.answer is CoachLivreAnswerState.Error }

        assertThat((error.answer as CoachLivreAnswerState.Error).kind)
            .isEqualTo(CoachLivreErrorKind.INFERENCE)
        val turns = memory.observeTurns().first()
        assertThat(turns.filterIsInstance<ChatTurn.You>().map { it.body }).containsExactly("Como estou?")
        assertThat(turns.filterIsInstance<ChatTurn.Coach>().filter { it.origin == ChatTurn.Origin.CHAT }).isEmpty()
    }

    @Test
    fun `preparacao do modelo aparece no estado antes de gerar`(): Unit = runBlocking {
        saveProfile("Marina")
        val gate = CompletableDeferred<Unit>()
        val backend = FakeBackend().apply {
            sessionGate = gate
            plannerResponses += """{"calls":[]}"""
            speakerChunks = listOf("Oi.")
        }
        val vm = viewModel(CoachLivreEngine(backend, FakeGateway(), nowMillis = { 0L }))

        vm.sendFreeText("Oi")
        val preparing = awaitState(vm) { it.answer == CoachLivreAnswerState.Preparing }
        assertThat(preparing.isAnswering).isTrue()
        gate.complete(Unit)
        assertThat(awaitDone(vm).text).isEqualTo("Oi.")
    }

    @Test
    fun `ferramenta em execucao vira consultando ferramenta sem payload`(): Unit = runBlocking {
        saveProfile("Marina")
        val gate = CompletableDeferred<Unit>()
        val backend = FakeBackend().apply {
            plannerResponses += """{"calls":[{"tool":"get_health","arguments":{"from":"2026-12-20"}}]}"""
            speakerChunks = listOf("Sono ok.")
        }
        val gateway = FakeGateway().apply {
            healthItems = listOf(DailyHealthDto(date = "2026-12-20", sleepDurationMin = 432))
            healthMeta = GatewayMeta(count = 1)
            healthGate = gate
        }
        val vm = viewModel(CoachLivreEngine(backend, gateway, nowMillis = { 0L }))

        vm.sendFreeText("Meu sono?")
        val consulting = awaitState(vm) { it.answer is CoachLivreAnswerState.ConsultingTool }
        val toolState = consulting.answer as CoachLivreAnswerState.ConsultingTool
        assertThat(toolState.tool).isEqualTo("get_health")
        assertThat(toolState.label).isEqualTo("consultando get_health")
        assertThat(toolState.toString()).doesNotContain("432", "2026-12-20")
        gate.complete(Unit)
        val done = awaitDone(vm)
        assertThat(done.trace).containsExactly(CoachTraceEntry("get_health", 1, "2026-12"))
    }

    @Test
    fun `atalho apply vira prompt natural fixo sem parser no caminho livre`(): Unit = runBlocking {
        saveProfile("Marina")
        val backend = FakeBackend().apply {
            plannerResponses += """{"calls":[]}"""
            speakerChunks = listOf("Ok.")
        }
        val vm = viewModel(CoachLivreEngine(backend, FakeGateway(), nowMillis = { 0L }))

        vm.sendFreeText(CoachLivreQuickPrompts.APPLY_TODAY)
        awaitDone(vm)

        assertThat(backend.sessions.first().completePrompts.single())
            .contains("Pergunta atual do atleta: Como aplico o treino de hoje?")
    }

    @Test
    fun `streaming parcial aparece no estado e cancelar descarta sem persistir COACH`(): Unit = runBlocking {
        saveProfile("Marina")
        val gate = CompletableDeferred<Unit>()
        val backend = FakeBackend().apply {
            plannerResponses += """{"calls":[]}"""
            speakerChunks = listOf("Primeiro ", "segundo.")
            speakerGate = gate
        }
        val engine = CoachLivreEngine(backend, FakeGateway(), nowMillis = { 0L })
        val vm = viewModel(engine)

        vm.sendFreeText("Perguntei algo")
        val partial = awaitState(vm) {
            val answer = it.answer
            answer is CoachLivreAnswerState.Generating && answer.partialText == "Primeiro "
        }
        assertThat((partial.answer as CoachLivreAnswerState.Generating).partialText).isEqualTo("Primeiro ")

        vm.cancelLivreAnswer()
        gate.complete(Unit)
        val cancelled = awaitState(vm) { it.answer is CoachLivreAnswerState.Cancelled }

        assertThat(cancelled.answer).isEqualTo(CoachLivreAnswerState.Cancelled)
        assertThat(cancelled.messages.none { it.body.contains("Primeiro") }).isTrue()
        val turns = memory.observeTurns().first()
        assertThat(turns.filterIsInstance<ChatTurn.You>().map { it.body }).containsExactly("Perguntei algo")
        assertThat(turns.filterIsInstance<ChatTurn.Coach>().filter { it.origin == ChatTurn.Origin.CHAT }).isEmpty()
    }

    @Test
    fun `streaming pos buffer soma deltas no partialText e erro descarta sem persistir COACH nem trace`(): Unit =
        runBlocking {
            saveProfile("Marina")
            val firstGate = CompletableDeferred<Unit>()
            val secondGate = CompletableDeferred<Unit>()
            val engine = GatedAnswerEngine(
                modelId = "deepseek-flash",
                events = listOf(
                    CoachLivreEvent.Preparing,
                    CoachLivreEvent.Planning(1),
                    CoachLivreEvent.Generating,
                    CoachLivreEvent.TextDelta("Primeira "),
                    CoachLivreEvent.TextDelta("segunda."),
                    CoachLivreEvent.Error(CoachLivreErrorKind.INFERENCE),
                ),
                gates = mapOf(3 to firstGate, 4 to secondGate),
            )
            val vm = viewModel(engine)

            vm.sendFreeText("Como estou?")
            val partialOne = awaitState(vm) {
                val answer = it.answer
                answer is CoachLivreAnswerState.Generating && answer.partialText == "Primeira "
            }
            assertThat((partialOne.answer as CoachLivreAnswerState.Generating).partialText).isEqualTo("Primeira ")
            firstGate.complete(Unit)
            val partialTwo = awaitState(vm) {
                val answer = it.answer
                answer is CoachLivreAnswerState.Generating && answer.partialText == "Primeira segunda."
            }
            assertThat((partialTwo.answer as CoachLivreAnswerState.Generating).partialText)
                .isEqualTo("Primeira segunda.")
            secondGate.complete(Unit)
            val failed = awaitState(vm) { it.answer is CoachLivreAnswerState.Error }

            assertThat((failed.answer as CoachLivreAnswerState.Error).kind)
                .isEqualTo(CoachLivreErrorKind.INFERENCE)
            assertThat(failed.messages.none { it.body.contains("Primeira") || it.body.contains("segunda") }).isTrue()
            val turns = memory.observeTurns().first()
            assertThat(turns.filterIsInstance<ChatTurn.You>().map { it.body }).containsExactly("Como estou?")
            assertThat(turns.filterIsInstance<ChatTurn.Coach>()).isEmpty()
        }

    @Test
    fun `cancelamento durante streaming pos buffer descarta partialText e nao persiste COACH parcial`(): Unit =
        runBlocking {
            saveProfile("Marina")
            val gate = CompletableDeferred<Unit>()
            val engine = GatedAnswerEngine(
                modelId = "deepseek-flash",
                events = listOf(
                    CoachLivreEvent.Preparing,
                    CoachLivreEvent.Generating,
                    CoachLivreEvent.TextDelta("Parte 1 "),
                    CoachLivreEvent.TextDelta("Parte 2."),
                    CoachLivreEvent.Done(
                        text = "Parte 1 Parte 2.",
                        trace = listOf(CoachTraceEntry("get_profile", 1, "2026-12")),
                        factsTruncated = false,
                        provenance = CoachProvenance(CoachProvenance.TRANSPORT_PROXY, "deepseek-flash"),
                    ),
                ),
                gates = mapOf(2 to gate),
            )
            val vm = viewModel(engine)

            vm.sendFreeText("Como estou?")
            val partial = awaitState(vm) {
                val answer = it.answer
                answer is CoachLivreAnswerState.Generating && answer.partialText == "Parte 1 "
            }
            assertThat((partial.answer as CoachLivreAnswerState.Generating).partialText).isEqualTo("Parte 1 ")
            vm.cancelLivreAnswer()
            gate.complete(Unit)
            val cancelled = awaitState(vm) { it.answer is CoachLivreAnswerState.Cancelled }

            assertThat(cancelled.answer).isEqualTo(CoachLivreAnswerState.Cancelled)
            assertThat(engine.cancelCalls).isEqualTo(1)
            assertThat(cancelled.messages.none { it.role == CoachChatRole.ASSISTANT }).isTrue()
            val turns = memory.observeTurns().first()
            assertThat(turns.filterIsInstance<ChatTurn.You>().map { it.body }).containsExactly("Como estou?")
            val coaches = turns.filterIsInstance<ChatTurn.Coach>().filter { it.origin == ChatTurn.Origin.CHAT }
            assertThat(coaches).isEmpty()
        }

    @Test
    fun `Done em streaming pos buffer persiste COACH uma vez com trace e proveniencia do evento`(): Unit = runBlocking {
        saveProfile("Marina")
        val gate = CompletableDeferred<Unit>()
        val provenance = CoachProvenance(CoachProvenance.TRANSPORT_PROXY, "deepseek-flash-retornado")
        val trace = listOf(CoachTraceEntry("get_profile", 1, "2026-12"))
        val engine = GatedAnswerEngine(
            modelId = "deepseek-flash",
            events = listOf(
                CoachLivreEvent.Preparing,
                CoachLivreEvent.Planning(1),
                CoachLivreEvent.ToolStarted("get_profile"),
                CoachLivreEvent.ToolFinished("get_profile", 1, false),
                CoachLivreEvent.Generating,
                CoachLivreEvent.TextDelta("Resposta "),
                CoachLivreEvent.TextDelta("completa."),
                CoachLivreEvent.Done(
                    text = "Resposta completa.",
                    trace = trace,
                    factsTruncated = true,
                    provenance = provenance,
                ),
            ),
            gates = mapOf(5 to gate),
        )
        val vm = viewModel(engine)

        vm.sendFreeText("Qual meu perfil?")
        val partial = awaitState(vm) {
            val answer = it.answer
            answer is CoachLivreAnswerState.Generating && answer.partialText == "Resposta "
        }
        assertThat((partial.answer as CoachLivreAnswerState.Generating).partialText).isEqualTo("Resposta ")
        gate.complete(Unit)
        val done = awaitDone(vm)

        assertThat(done.text).isEqualTo("Resposta completa.")
        assertThat(done.trace).isEqualTo(trace)
        assertThat(done.factsTruncated).isTrue()
        awaitState(vm) { it.messages.any { message -> message.role == CoachChatRole.ASSISTANT } }
        val turns = memory.observeTurns().first()
        assertThat(turns.filterIsInstance<ChatTurn.You>().map { it.body }).containsExactly("Qual meu perfil?")
        val coach = turns.filterIsInstance<ChatTurn.Coach>()
            .filter { it.origin == ChatTurn.Origin.CHAT }
            .single()
        assertThat(coach.body).isEqualTo("Resposta completa.")
        assertThat(coach.traceJson).isEqualTo(CoachTracePolicy.toJson(trace))
        assertThat(coach.provenance).isEqualTo(provenance)
    }

    @Test
    fun `retry apos erro em streaming reusa a pergunta sem novo YOU e persiste resposta final`(): Unit = runBlocking {
        saveProfile("Marina")
        val provenance = CoachProvenance(CoachProvenance.TRANSPORT_PROXY, "deepseek-flash")
        val trace = listOf(CoachTraceEntry("get_profile", 1, "2026-12"))
        val engine = SequenceAnswerEngine(
            modelId = "deepseek-flash",
            scripts = listOf(
                listOf(
                    CoachLivreEvent.Preparing,
                    CoachLivreEvent.Generating,
                    CoachLivreEvent.TextDelta("parcial "),
                    CoachLivreEvent.Error(CoachLivreErrorKind.INFERENCE),
                ),
                listOf(
                    CoachLivreEvent.Preparing,
                    CoachLivreEvent.Planning(1),
                    CoachLivreEvent.Generating,
                    CoachLivreEvent.TextDelta("Resposta "),
                    CoachLivreEvent.TextDelta("final."),
                    CoachLivreEvent.Done(
                        text = "Resposta final.",
                        trace = trace,
                        factsTruncated = false,
                        provenance = provenance,
                    ),
                ),
            ),
        )
        val vm = viewModel(engine)

        vm.sendFreeText("Como estou?")
        val error = awaitState(vm) { it.answer is CoachLivreAnswerState.Error }
        assertThat((error.answer as CoachLivreAnswerState.Error).kind)
            .isEqualTo(CoachLivreErrorKind.INFERENCE)
        val afterError = memory.observeTurns().first()
        assertThat(afterError.filterIsInstance<ChatTurn.You>().map { it.body }).containsExactly("Como estou?")
        assertThat(
            afterError.filterIsInstance<ChatTurn.Coach>().filter { it.origin == ChatTurn.Origin.CHAT },
        ).isEmpty()

        vm.retryLivreAnswer()
        val done = awaitDone(vm)

        assertThat(done.text).isEqualTo("Resposta final.")
        val afterRetry = memory.observeTurns().first()
        assertThat(afterRetry.filterIsInstance<ChatTurn.You>().map { it.body }).containsExactly("Como estou?")
        val coaches = afterRetry.filterIsInstance<ChatTurn.Coach>().filter { it.origin == ChatTurn.Origin.CHAT }
        assertThat(coaches).hasSize(1)
        assertThat(coaches.single().body).isEqualTo("Resposta final.")
        assertThat(coaches.single().traceJson).isEqualTo(CoachTracePolicy.toJson(trace))
        assertThat(coaches.single().provenance).isEqualTo(provenance)
    }

    @Test
    fun `retry reenvia a mesma pergunta e cria novo turno sem dedup por hash`(): Unit = runBlocking {
        saveProfile("Marina")
        val backend = FakeBackend().apply {
            plannerResponses += """{"calls":[]}"""
            speakerChunks = listOf("Não deveria.")
            streamFailure = IllegalStateException("falha local")
        }
        val engine = CoachLivreEngine(backend, FakeGateway(), nowMillis = { 0L })
        val vm = viewModel(engine)

        vm.sendFreeText("Como estou?")
        val error = awaitState(vm) { it.answer is CoachLivreAnswerState.Error }
        assertThat((error.answer as CoachLivreAnswerState.Error).kind).isEqualTo(CoachLivreErrorKind.INFERENCE)
        assertThat(memory.observeTurns().first().filterIsInstance<ChatTurn.Coach>()).isEmpty()

        backend.streamFailure = null
        backend.speakerChunks = listOf("Você está bem.")
        vm.retryLivreAnswer()
        val done = awaitDone(vm)
        assertThat(done.text).isEqualTo("Você está bem.")
        val afterRetry = memory.observeTurns().first()
        assertThat(afterRetry.filterIsInstance<ChatTurn.You>().map { it.body }).containsExactly("Como estou?")
        assertThat(afterRetry.filterIsInstance<ChatTurn.Coach>().filter { it.origin == ChatTurn.Origin.CHAT })
            .hasSize(1)
        assertThat(backend.sessions.count { it.streamPrompts.isNotEmpty() }).isEqualTo(2)
        assertThat(backend.sessions.last().streamPrompts.single()).contains("Como estou?")

        backend.speakerChunks = listOf("Outra resposta.")
        vm.sendFreeText("Como estou?")
        awaitState(vm) {
            val answer = it.answer
            answer is CoachLivreAnswerState.Done && answer.text == "Outra resposta."
        }
        val afterRepeat = memory.observeTurns().first()
        val answers = afterRepeat.filterIsInstance<ChatTurn.Coach>().filter { it.origin == ChatTurn.Origin.CHAT }
        assertThat(answers).hasSize(2)
        assertThat(answers.all { it.inputsHash == null }).isTrue()
        assertThat(answers.map { it.body }).containsExactlyInAnyOrder("Você está bem.", "Outra resposta.")
    }

    @Test
    fun `modelo ausente vira erro tipado sem persistir COACH`(): Unit = runBlocking {
        saveProfile("Marina")
        val backend = FakeBackend().apply { unavailable = true }
        val engine = CoachLivreEngine(backend, FakeGateway(), nowMillis = { 0L })
        val vm = viewModel(engine)

        vm.sendFreeText("Oi")
        val state = awaitState(vm) { it.answer is CoachLivreAnswerState.Error }

        assertThat((state.answer as CoachLivreAnswerState.Error).kind)
            .isEqualTo(CoachLivreErrorKind.MODEL_UNAVAILABLE)
        assertThat(backend.sessions).isEmpty()
        val turns = memory.observeTurns().first()
        assertThat(turns.filterIsInstance<ChatTurn.You>()).hasSize(1)
        assertThat(turns.filterIsInstance<ChatTurn.Coach>()).isEmpty()
    }

    @Test
    fun `contexto estourado vira erro tipado sem abrir sessao nem persistir COACH`(): Unit = runBlocking {
        saveProfile("Marina")
        val backend = FakeBackend()
        val engine = CoachLivreEngine(backend, FakeGateway(), nowMillis = { 0L })
        val vm = viewModel(engine)
        val huge = "x".repeat(20_000)

        vm.sendFreeText(huge)
        val state = awaitState(vm) { it.answer is CoachLivreAnswerState.Error }

        assertThat((state.answer as CoachLivreAnswerState.Error).kind)
            .isEqualTo(CoachLivreErrorKind.CONTEXT_OVERFLOW)
        assertThat(backend.sessions).isEmpty()
        val turns = memory.observeTurns().first()
        assertThat(turns.filterIsInstance<ChatTurn.You>().single().body).isEqualTo(huge)
        assertThat(turns.filterIsInstance<ChatTurn.Coach>()).isEmpty()
    }

    @Test
    fun `deadline vira TIMEOUT tipado sem falar nem persistir COACH`(): Unit = runBlocking {
        saveProfile("Marina")
        var now = 0L
        val gateway = FakeGateway().apply {
            onExecute = { now = CoachToolLoopPolicy.TOTAL_DEADLINE_MS + 1 }
        }
        val backend = FakeBackend().apply {
            plannerResponses += """{"calls":[{"tool":"get_health","arguments":{}}]}"""
            speakerChunks = listOf("Não deveria falar.")
        }
        val engine = CoachLivreEngine(backend, gateway, nowMillis = { now })
        val vm = viewModel(engine)

        vm.sendFreeText("Como foi meu sono?")
        val state = awaitState(vm) { it.answer is CoachLivreAnswerState.Error }

        assertThat((state.answer as CoachLivreAnswerState.Error).kind).isEqualTo(CoachLivreErrorKind.TIMEOUT)
        val turns = memory.observeTurns().first()
        assertThat(turns.filterIsInstance<ChatTurn.You>()).hasSize(1)
        assertThat(turns.filterIsInstance<ChatTurn.Coach>()).isEmpty()
        assertThat(backend.sessions).hasSize(1)
    }

    @Test
    fun `BUSY de outra inferencia em andamento vira erro tipado sem segunda inferencia`(): Unit = runBlocking {
        saveProfile("Marina")
        val backend = FakeBackend().apply {
            plannerGate = CompletableDeferred()
            plannerEntered = CompletableDeferred()
            plannerResponses += """{"calls":[]}"""
            speakerChunks = listOf("Um.")
        }
        val engine = CoachLivreEngine(backend, FakeGateway(), nowMillis = { 0L })
        val other = CoachLivreTurnRequest(
            conversation = CoachChatConversation(id = "other", timezone = "America/Sao_Paulo"),
            snapshot = CoachContextSnapshot(date = "2026-12-23", timezone = "America/Sao_Paulo"),
            question = "Outra pergunta",
        )
        val first = async { engine.answer(other).toList() }
        backend.plannerEntered!!.await()
        val vm = viewModel(engine)

        vm.sendFreeText("Pergunta concorrente")
        val state = awaitState(vm) { it.answer is CoachLivreAnswerState.Error }

        assertThat((state.answer as CoachLivreAnswerState.Error).kind).isEqualTo(CoachLivreErrorKind.BUSY)
        assertThat(backend.completeCalls).isEqualTo(1)
        val turns = memory.observeTurns().first()
        assertThat(turns.filterIsInstance<ChatTurn.You>().map { it.body }).containsExactly("Pergunta concorrente")
        assertThat(turns.filterIsInstance<ChatTurn.Coach>()).isEmpty()

        backend.plannerGate!!.complete(Unit)
        assertThat(first.await().filterIsInstance<com.meucoach.app.coach.litert.CoachLivreEvent.Done>()).hasSize(1)
    }

    @Test
    fun `segunda mensagem enquanto responde e ignorada sem apagar a resposta ativa nem chamar engine de novo`(): Unit =
        runBlocking {
            saveProfile("Marina")
            val backend = FakeBackend().apply {
                plannerGate = CompletableDeferred()
                plannerEntered = CompletableDeferred()
                plannerResponses += """{"calls":[]}"""
                speakerChunks = listOf("Um.")
            }
            val engine = CoachLivreEngine(backend, FakeGateway(), nowMillis = { 0L })
            val vm = viewModel(engine)

            vm.sendFreeText("Primeira")
            backend.plannerEntered!!.await()
            vm.sendFreeText("Segunda")
            val current = vm.livreState.value
            assertThat(current.answer).isNotInstanceOf(CoachLivreAnswerState.Error::class.java)
            assertThat(current.isAnswering).isTrue()
            assertThat(backend.completeCalls).isEqualTo(1)
            assertThat(memory.observeTurns().first().filterIsInstance<ChatTurn.You>().map { it.body })
                .containsExactly("Primeira")

            backend.plannerGate!!.complete(Unit)
            val done = awaitDone(vm)
            assertThat(done.text).isEqualTo("Um.")
            val turns = memory.observeTurns().first()
            assertThat(turns.filterIsInstance<ChatTurn.You>()).hasSize(1)
            assertThat(turns.filterIsInstance<ChatTurn.Coach>().filter { it.origin == ChatTurn.Origin.CHAT })
                .hasSize(1)
            assertThat(vm.livreState.value.isAnswering).isFalse()
        }

    @Test
    fun `primeira emissao do historico marca historyLoaded mesmo quando a conversa e vazia`(): Unit = runBlocking {
        saveProfile("Marina")
        val engine = CoachLivreEngine(FakeBackend(), FakeGateway(), nowMillis = { 0L })
        val vm = viewModel(engine)

        val ready = awaitState(vm) { it.historyLoaded }

        assertThat(ready.messages).isEmpty()
        assertThat(ready.answer).isEqualTo(CoachLivreAnswerState.Idle)
    }

    @Test
    fun `historico antigo carrega dias anteriores e legado via repositorio`(): Unit = runBlocking {
        saveProfile("Marina")
        setNow(Instant.parse("2026-12-22T10:00:00Z"))
        memory.recordChatYouTurn("pergunta de ontem")
        setNow(Instant.parse("2026-12-22T10:01:00Z"))
        memory.recordChatCoachTurn(
            body = "resposta de ontem",
            trace = listOf(CoachTraceEntry("get_plan", 1, "2026-12")),
            provenance = CoachProvenance(CoachProvenance.TRANSPORT_LOCAL, "modelo-antigo"),
        )
        setNow(Instant.parse("2026-12-22T10:02:00Z"))
        memory.recordChatSummary("resumo de contexto de ontem")
        setNow(Instant.parse("2026-12-23T10:00:00Z"))
        val legacyNow = Instant.parse("2026-12-23T10:00:00Z").toEpochMilli()
        database.chatTurnDao().insert(
            com.meucoach.core.data.db.entity.ChatTurnEntity(
                id = "legacy-you",
                role = "YOU",
                title = "",
                body = "pergunta legada",
                bulletsJson = "[]",
                origin = null,
                weekStart = null,
                createdAt = legacyNow,
                expiresAt = Long.MAX_VALUE,
                inputsHash = null,
            ),
        )
        database.chatTurnDao().insert(
            com.meucoach.core.data.db.entity.ChatTurnEntity(
                id = "legacy-answer",
                role = "COACH",
                title = "Título legado",
                body = "Resposta legada",
                bulletsJson = "[]",
                origin = "ANSWER",
                weekStart = null,
                createdAt = legacyNow + 1,
                expiresAt = Long.MAX_VALUE,
                inputsHash = "legacy-hash",
            ),
        )
        val vm = viewModel(CoachLivreEngine(FakeBackend(), FakeGateway(), nowMillis = { 0L }))

        val state = awaitState(vm) { it.messages.size >= 4 }
        assertThat(state.messages.map { it.role }).containsExactly(
            CoachChatRole.USER,
            CoachChatRole.ASSISTANT,
            CoachChatRole.SUMMARY,
            CoachChatRole.USER,
        )
        assertThat(state.messages[0].body).isEqualTo("pergunta de ontem")
        val oldAnswer = state.messages[1]
        assertThat(oldAnswer.body).isEqualTo("resposta de ontem")
        assertThat(oldAnswer.trace).containsExactly(CoachTraceEntry("get_plan", 1, "2026-12"))
        assertThat(oldAnswer.provenance).isEqualTo(
            CoachProvenance(CoachProvenance.TRANSPORT_LOCAL, "modelo-antigo"),
        )
        assertThat(state.messages[2].body).isEqualTo("resumo de contexto de ontem")
        assertThat(state.messages[3].body).isEqualTo("pergunta legada")

        // The legacy ANSWER stays out of the Livre timeline but remains
        // readable through the repository (history file/export).
        val legacy = memory.observeTurns().first().filterIsInstance<ChatTurn.Coach>()
            .first { it.origin == ChatTurn.Origin.ANSWER }
        assertThat(legacy.title).isEqualTo("Título legado")
        assertThat(legacy.body).isEqualTo("Resposta legada")
    }

    @Test
    fun `CHAT_SUMMARY entra como contexto do engine e nunca como fato`(): Unit = runBlocking {
        saveProfile("Marina")
        memory.recordChatSummary("Resumo antigo da conversa sobre sono.")
        val backend = FakeBackend().apply {
            plannerResponses += """{"calls":[]}"""
            speakerChunks = listOf("Conversa geral.")
        }
        val engine = CoachLivreEngine(backend, FakeGateway(), nowMillis = { 0L })
        val vm = viewModel(engine)

        vm.sendFreeText("O que acha?")
        val done = awaitDone(vm)

        val speaker = backend.sessions.last { it.streamPrompts.isNotEmpty() }
        assertThat(speaker.streamPrompts.single())
            .contains("Resumo anterior (contexto de conversa, nunca fato):")
            .contains("Resumo antigo da conversa sobre sono.")
        assertThat(done.trace).isEmpty()
        val coach = memory.observeTurns().first().filterIsInstance<ChatTurn.Coach>()
            .single { it.origin == ChatTurn.Origin.CHAT }
        assertThat(coach.traceJson).isEqualTo("[]")
        assertThat(coach.traceJson).doesNotContain("Resumo antigo")
        val state = awaitState(vm) { it.messages.any { message -> message.role == CoachChatRole.SUMMARY } }
        assertThat(state.messages.single { it.role == CoachChatRole.SUMMARY }.body)
            .isEqualTo("Resumo antigo da conversa sobre sono.")
    }

    @Test
    fun `usuario sem nome monta snapshot sem linha de nome e nunca placeholder`(): Unit = runBlocking {
        saveProfile(null)
        val backend = FakeBackend().apply {
            plannerResponses += """{"calls":[]}"""
            speakerChunks = listOf("Oi.")
        }
        val engine = CoachLivreEngine(backend, FakeGateway(), nowMillis = { 0L })
        val vm = viewModel(engine)

        vm.sendFreeText("Oi")
        awaitDone(vm)

        val speaker = backend.sessions.last { it.streamPrompts.isNotEmpty() }
        val prompt = speaker.streamPrompts.single()
        assertThat(prompt)
            .contains("Hoje é 2026-12-23 (America/Sao_Paulo).")
            .doesNotContain("Atleta:")
            .doesNotContain("[")
            .doesNotContain("Rafael")
        assertThat(speaker.config.systemInstruction).doesNotContain("Você é o Coach do atleta")
    }

    @Test
    fun `usuario com nome e estagio começo aparecem no snapshot do engine`(): Unit = runBlocking {
        saveProfile("Marina")
        coachStage.value = CoachStageContext(stage = TrainingStage.START_TO_RUN, startToRunWeek = 3)
        val backend = FakeBackend().apply {
            plannerResponses += """{"calls":[]}"""
            speakerChunks = listOf("Oi.")
        }
        val engine = CoachLivreEngine(backend, FakeGateway(), nowMillis = { 0L })
        val vm = viewModel(engine)

        vm.sendFreeText("Oi")
        awaitDone(vm)

        val speaker = backend.sessions.last { it.streamPrompts.isNotEmpty() }
        val prompt = speaker.streamPrompts.single()
        assertThat(prompt).contains("Atleta: Marina.").contains("Estágio atual: Começo · semana 3.")
        assertThat(speaker.config.systemInstruction).contains("Você é o Coach do atleta Marina")
    }

    @Test
    fun `livreActive so existe com engine e profiles injetados`(): Unit = runBlocking {
        saveProfile("Marina")
        val engine = CoachLivreEngine(FakeBackend(), FakeGateway(), nowMillis = { 0L })

        assertThat(viewModel(engine).livreActive).isTrue()
        assertThat(viewModel(engine = null).livreActive).isFalse()

        // The greeting name reaches the UI state from the profile (CL-06 UI).
        val vm = viewModel(engine)
        val state = awaitState(vm) { it.athleteName == "Marina" }
        assertThat(state.athleteName).isEqualTo("Marina")
    }

    @Test
    fun `quick prompt fixo vai literal ao engine sem parser e replan nao e acionado`(): Unit = runBlocking {
        saveProfile("Marina")
        val backend = FakeBackend().apply {
            plannerResponses += """{"calls":[]}"""
            speakerChunks = listOf("Ok.")
        }
        val engine = CoachLivreEngine(backend, FakeGateway(), nowMillis = { 0L })
        val vm = viewModel(engine)

        assertThat(CoachLivreQuickPrompts.EXPLAIN_WEEK).isEqualTo("Pode explicar minha semana?")
        assertThat(CoachLivreQuickPrompts.APPLY_TODAY).isEqualTo("Como aplico o treino de hoje?")
        vm.sendFreeText("quero ajustar a semana e perdi o treino")
        awaitDone(vm)

        val plannerSeen = backend.sessions.first().completePrompts.single()
        assertThat(plannerSeen).contains("Pergunta atual do atleta: quero ajustar a semana e perdi o treino")
        assertThat(vm.replan.value.suggestion).isNull()
        assertThat(memory.observeTurns().first().filterIsInstance<ChatTurn.Coach>().single().origin)
            .isEqualTo(ChatTurn.Origin.CHAT)
    }

    @Test
    fun `quick prompt de ultima corrida anexa analise deterministica junto da resposta`(): Unit = runBlocking {
        saveProfile("Marina")
        lastRun.value = livreLastRunData()
        val backend = FakeBackend().apply {
            plannerResponses += """{"calls":[]}"""
            speakerChunks = listOf("Foi uma corrida firme.")
        }
        val engine = CoachLivreEngine(backend, FakeGateway(), nowMillis = { 0L })
        val vm = viewModel(engine)

        vm.sendFreeText(CoachLivreQuickPrompts.LAST_RUN)
        val done = awaitDone(vm)
        assertThat(done.text).isEqualTo("Foi uma corrida firme.")
        val state = awaitState(vm) { it.attachment is CoachLivreAttachmentState.ReadyLastRun }
        val attachment = state.attachment as CoachLivreAttachmentState.ReadyLastRun
        // Paridade com o card legado: mesmas métricas do calculador puro e
        // nenhuma narrativa de modelo dentro do anexo.
        assertThat(attachment.cardState.analysis.activityId).isEqualTo("run-1")
        assertThat(attachment.cardState.analysis.distanceKm).isEqualTo(5.0)
        assertThat(attachment.cardState.analysis.durationSec).isEqualTo(1_800)
        assertThat(memory.observeTurns().first().filterIsInstance<ChatTurn.Coach>().single().origin)
            .isEqualTo(ChatTurn.Origin.CHAT)
    }

    @Test
    fun `pergunta livre equivalente anexa o briefing de hoje sem chamar a IA legada`(): Unit = runBlocking {
        saveProfile("Marina")
        val prescription = livreTodayPrescription()
        val briefing = requireNotNull(SessionBriefingEngine().brief(prescription, SessionStatus.PLANNED))
        todayWorkout.value = CoachTodayWorkoutData(
            today = LocalDate.of(2026, 12, 23),
            prescription = prescription,
            briefing = briefing,
            reference = null,
            sessionStatus = SessionStatus.PLANNED,
        )
        val backend = FakeBackend().apply { speakerChunks = listOf("Hoje é rodagem leve.") }
        val engine = CoachLivreEngine(backend, FakeGateway(), nowMillis = { 0L })
        val vm = viewModel(engine)

        vm.sendFreeText("como aplicar o treino de hoje?")
        awaitDone(vm)
        val state = awaitState(vm) { it.attachment is CoachLivreAttachmentState.ReadyApplyToday }
        val attachment = state.attachment as CoachLivreAttachmentState.ReadyApplyToday
        assertThat(attachment.cardState.briefing.title).isEqualTo(briefing.title)
        assertThat(attachment.cardState.briefing.isRest).isFalse()
    }

    @Test
    fun `explicar a semana e revisao anexam plano e semana fechada deterministicos`(): Unit = runBlocking {
        saveProfile("Marina")
        plans.value = CoachPlanContext(livreWeekPlan(), "hash-s")
        reviews.value = livreClosedReview()
        progress.value = CoachProgressContext(
            weeks = listOf(livreClosedReview()),
            easyPercent28d = null,
            intensitySessions28d = 0,
            profile = null,
            today = LocalDate.of(2026, 12, 23),
        )
        val backend = FakeBackend().apply { speakerChunks = listOf("Semana base e consistente.") }
        val engine = CoachLivreEngine(backend, FakeGateway(), nowMillis = { 0L })
        val vm = viewModel(engine)

        vm.sendFreeText(CoachLivreQuickPrompts.EXPLAIN_WEEK)
        awaitState(vm) {
            (it.answer as? CoachLivreAnswerState.Done)?.text == "Semana base e consistente."
        }
        val explain = awaitState(vm) { it.attachment is CoachLivreAttachmentState.ReadyExplainWeek }
        assertThat((explain.attachment as CoachLivreAttachmentState.ReadyExplainWeek).plan.rationale)
            .isEqualTo("Semana base: volume controlado.")
        assertThat((explain.attachment as CoachLivreAttachmentState.ReadyExplainWeek).plan.weeklyMinutes)
            .isEqualTo(120)

        backend.speakerChunks = listOf("Semana passada fechou bem.")
        vm.sendFreeText(CoachLivreQuickPrompts.REVIEW_WEEK)
        awaitState(vm) {
            (it.answer as? CoachLivreAnswerState.Done)?.text == "Semana passada fechou bem."
        }
        val review = awaitState(vm) { it.attachment is CoachLivreAttachmentState.ReadyReviewWeek }
        assertThat((review.attachment as CoachLivreAttachmentState.ReadyReviewWeek).review.adherence?.done)
            .isEqualTo(3)

        backend.speakerChunks = listOf("Você evoluiu bem.")
        vm.sendFreeText(CoachLivreQuickPrompts.PROGRESS)
        awaitState(vm) {
            (it.answer as? CoachLivreAnswerState.Done)?.text == "Você evoluiu bem."
        }
        val progressState = awaitState(vm) { it.attachment is CoachLivreAttachmentState.ReadyProgress }
        val ready = (progressState.attachment as CoachLivreAttachmentState.ReadyProgress).progressState
        assertThat(ready.summary.availableWeeks).isEqualTo(1)
        assertThat(ready.summary.doneSessions).isEqualTo(3)
    }

    @Test
    fun `sem corrida para analisar o anexo e ausencia honesta e a resposta continua`(): Unit = runBlocking {
        saveProfile("Marina")
        val backend = FakeBackend().apply { speakerChunks = listOf("Ainda sem corridas.") }
        val engine = CoachLivreEngine(backend, FakeGateway(), nowMillis = { 0L })
        val vm = viewModel(engine)

        vm.sendFreeText(CoachLivreQuickPrompts.LAST_RUN)
        awaitDone(vm)
        val state = awaitState(vm) { it.attachment is CoachLivreAttachmentState.Empty }
        val empty = state.attachment as CoachLivreAttachmentState.Empty
        assertThat(empty.kind).isEqualTo(CoachLivreAttachmentKind.LAST_RUN)
        assertThat(empty.copy).contains("Nenhuma corrida registrada")
    }

    @Test
    fun `pergunta de outro tema nao ganha anexo nem e recusada`(): Unit = runBlocking {
        saveProfile("Marina")
        lastRun.value = livreLastRunData()
        val backend = FakeBackend().apply { speakerChunks = listOf("Pace é o ritmo por km.") }
        val engine = CoachLivreEngine(backend, FakeGateway(), nowMillis = { 0L })
        val vm = viewModel(engine)

        vm.sendFreeText("o que é pace?")
        val done = awaitDone(vm)
        assertThat(done.text).isEqualTo("Pace é o ritmo por km.")
        assertThat(vm.livreState.value.attachment).isNull()
    }

    @Test
    fun `erro do modelo limpa o anexo e retry recarrega anexo e resposta`(): Unit = runBlocking {
        saveProfile("Marina")
        lastRun.value = livreLastRunData()
        val backend = FakeBackend().apply { unavailable = true }
        val engine = CoachLivreEngine(backend, FakeGateway(), nowMillis = { 0L })
        val vm = viewModel(engine)

        vm.sendFreeText(CoachLivreQuickPrompts.LAST_RUN)
        val failed = awaitState(vm) { it.answer is CoachLivreAnswerState.Error }
        assertThat(failed.attachment).isNull()

        backend.unavailable = false
        backend.speakerChunks = listOf("Analisei sua corrida.")
        vm.retryLivreAnswer()
        awaitDone(vm)
        val retried = awaitState(vm) { it.attachment is CoachLivreAttachmentState.ReadyLastRun }
        assertThat((retried.attachment as CoachLivreAttachmentState.ReadyLastRun).cardState.analysis.distanceKm)
            .isEqualTo(5.0)
        // Retry da resposta não duplica a pergunta persistida.
        assertThat(memory.observeTurns().first().filterIsInstance<ChatTurn.You>()).hasSize(1)
    }

    @Test
    fun `retry do anexo carrega dado que chegou depois do vazio honesto`(): Unit = runBlocking {
        saveProfile("Marina")
        val backend = FakeBackend().apply { speakerChunks = listOf("Sem corrida ainda.") }
        val engine = CoachLivreEngine(backend, FakeGateway(), nowMillis = { 0L })
        val vm = viewModel(engine)

        vm.sendFreeText(CoachLivreQuickPrompts.LAST_RUN)
        awaitDone(vm)
        awaitState(vm) { it.attachment is CoachLivreAttachmentState.Empty }

        lastRun.value = livreLastRunData()
        vm.retryLivreAttachment()
        val loaded = awaitState(vm) { it.attachment is CoachLivreAttachmentState.ReadyLastRun }
        assertThat((loaded.attachment as CoachLivreAttachmentState.ReadyLastRun).cardState.analysis.activityId)
            .isEqualTo("run-1")
    }

    private fun livreWeekPlan(): WeeklyPlan = WeeklyPlan(
        weekStart = LocalDate.of(2026, 12, 21),
        sessions = listOf(
            PlannedSession(
                date = LocalDate.of(2026, 12, 22),
                type = WorkoutType.EASY,
                title = "Fácil",
                durationMin = 120,
                rationale = "Base",
                ruleIds = listOf("R-ZONE-01"),
                evidenceIds = listOf("EV-SEILER-2010"),
            ),
        ),
        weeklyMinutes = 120,
        longRunMinutes = null,
        qualityCount = 0,
        rationale = "Semana base: volume controlado.",
        confidence = DataConfidence.MEDIUM,
        ruleIds = listOf("R-PLAN-02"),
        evidenceIds = listOf("EV-SEILER-2010"),
        createdOn = LocalDate.of(2026, 12, 21),
    )

    private fun livreClosedReview(): WeeklyReview {
        val weekStart = LocalDate.of(2026, 12, 14)
        return WeeklyReview(
            weekStart = weekStart,
            weekEnd = weekStart.plusDays(6),
            status = WeeklyReviewStatus.AVAILABLE,
            adherence = WeeklyAdherence(planned = 4, done = 3, verified = 3, manual = 0, legacy = 0, skipped = 1),
            volume = WeeklyVolume(plannedMin = 120, executedMin = 110, percentOfPlan = 92),
            intensity = null,
            intensitySessions = 0,
            readiness = null,
            sleep = null,
            observations = emptyList(),
            ruleIds = listOf("R-REV-01"),
            evidenceIds = emptyList(),
            confidence = DataConfidence.MEDIUM,
        )
    }

    private fun livreTodayPrescription() = DailyPrescription(
        date = LocalDate.of(2026, 12, 23),
        plannedSessionId = "session-1",
        plannedType = WorkoutType.EASY,
        plannedTitle = "Rodagem",
        plannedDurationMin = 40,
        prescribedType = WorkoutType.EASY,
        title = "Rodagem",
        prescribedDurationMin = 40,
        targets = PrescriptionTargets(primary = TargetKind.RPE, rpe = 4),
        adjustment = PrescriptionAdjustment.KEEP,
        rationale = "Dia verde, mantém a rodagem.",
        ruleIds = listOf("R-PRESC-01"),
        evidenceIds = listOf("EV-SEILER-2010"),
        confidence = DataConfidence.HIGH,
        engineVersion = "daily-prescription-v6",
        inputsHash = "hash-p",
    )

    private fun livreLastRunData(id: String = "run-1", date: LocalDate = LocalDate.of(2026, 11, 4)): CoachLastRunData {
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

    @Test
    fun `nenhum payload de pergunta ou resposta aparece em log nos caminhos novos`(): Unit = runBlocking {
        saveProfile("Marina")
        ShadowLog.clear()
        val secretQuestion = "SEGREDO-PERGUNTA-918273 qual meu pace?"
        val secretAnswer = "SEGREDO-RESPOSTA-564738 pace livre"
        val backend = FakeBackend().apply {
            plannerResponses += """{"calls":[]}"""
            speakerChunks = listOf(secretAnswer)
        }
        val engine = CoachLivreEngine(backend, FakeGateway(), nowMillis = { 0L })
        val vm = viewModel(engine)

        vm.sendFreeText(secretQuestion)
        awaitDone(vm)

        val logs = ShadowLog.getLogs().map { log ->
            log.msg + log.throwable?.stackTraceToString().orEmpty()
        }
        assertThat(logs).noneMatch { it.contains("SEGREDO-PERGUNTA-918273") }
        assertThat(logs).noneMatch { it.contains("SEGREDO-RESPOSTA-564738") }
    }

    @Test
    fun `o caminho livre nao tem CoachApi injetavel nem faz rede no fluxo do Coach`() {
        // Observable no-network gate (CL-08 local slice): the VM graph that
        // drives the Livre conversation cannot reach the proxy transport.
        // HttpCoachApi/RoutingCoachApi still compile in core:data (soak
        // slice), but nothing in the livre path may depend on them.
        val vmParamTypes = CoachViewModel::class.java.constructors.flatMap { it.parameterTypes.toList() }
        assertThat(vmParamTypes.map { it.simpleName })
            .doesNotContain("CoachApi", "HttpCoachApi", "RoutingCoachApi", "DisabledCoachApi")
        val controllerParamTypes =
            CoachLivreChatController::class.java.constructors.flatMap { it.parameterTypes.toList() }
        assertThat(controllerParamTypes.map { it.simpleName })
            .doesNotContain("CoachApi", "HttpCoachApi", "RoutingCoachApi", "DisabledCoachApi")
    }

    private fun emptyNextContext() = CoachNextContext(
        subject = null,
        today = LocalDate.of(2026, 12, 23),
        hasPlan = false,
        hasProfile = false,
        readiness = null,
        prescription = null,
        todayPrescription = null,
        todayExecution = null,
        lastExecution = null,
        lastSession = null,
        lastPrescription = null,
    )

    private class MutableClock(var instant: Instant) : Clock() {
        override fun getZone(): ZoneId = ZoneOffset.UTC

        override fun withZone(zone: ZoneId): Clock = this

        override fun instant(): Instant = instant
    }

    private class FakeSession(val config: CoachLivreSessionConfig, private val backend: FakeBackend) :
        CoachLivreSession {
        val completePrompts = mutableListOf<String>()
        val streamPrompts = mutableListOf<String>()
        var cancelled = false
        var closed = false

        override suspend fun complete(userPrompt: String): String {
            completePrompts += userPrompt
            backend.completeCalls += 1
            backend.plannerEntered?.complete(Unit)
            backend.plannerGate?.await()
            return backend.plannerResponses.removeFirstOrNull() ?: """{"calls":[]}"""
        }

        override fun stream(userPrompt: String): Flow<String> = flow {
            streamPrompts += userPrompt
            backend.streamFailure?.let { throw it }
            backend.speakerChunks.forEachIndexed { index, chunk ->
                if (index > 0) {
                    backend.speakerGate?.await()
                    if (cancelled) throw CancellationException("cancelled by fake")
                }
                emit(chunk)
            }
        }

        override fun cancel() {
            cancelled = true
        }

        override fun close() {
            closed = true
        }
    }

    private class FakeRoutingStore(initial: CoachLivreRoutingPreference) : CoachLivreRoutingStore {
        private var stored = initial
        private val mutable = MutableStateFlow(initial)
        override val preference: StateFlow<CoachLivreRoutingPreference> = mutable.asStateFlow()

        override fun current(): CoachLivreRoutingPreference = stored

        override fun set(preference: CoachLivreRoutingPreference) {
            stored = preference
            mutable.value = preference
        }

        override fun reset() {
            stored = CoachLivreRoutingPreference.LOCAL
            mutable.value = CoachLivreRoutingPreference.LOCAL
        }
    }

    private class FakeLocalAvailabilityProbe(private val result: CoachLivreLocalAvailability) :
        CoachLivreLocalAvailabilityProbe {
        override suspend fun check(): CoachLivreLocalAvailability = result
    }

    private class FakeAnswerEngine(override val modelId: String, private val events: List<CoachLivreEvent>) :
        CoachLivreAnswerEngine {
        override suspend fun warmUp() = Unit

        override fun cancel() = Unit

        override fun answer(request: CoachLivreTurnRequest): Flow<CoachLivreEvent> = flow {
            events.forEach { emit(it) }
        }
    }

    private class GatedAnswerEngine(
        override val modelId: String,
        private val events: List<CoachLivreEvent>,
        private val gates: Map<Int, CompletableDeferred<Unit>> = emptyMap(),
    ) : CoachLivreAnswerEngine {
        @Volatile
        private var cancelled = false
        var cancelCalls = 0
            private set

        override suspend fun warmUp() = Unit

        override fun cancel() {
            cancelled = true
            cancelCalls++
        }

        override fun answer(request: CoachLivreTurnRequest): Flow<CoachLivreEvent> = flow {
            cancelled = false
            events.forEachIndexed { index, event ->
                if (cancelled) {
                    emit(CoachLivreEvent.Cancelled)
                    return@flow
                }
                emit(event)
                gates[index]?.await()
            }
        }
    }

    private class SequenceAnswerEngine(override val modelId: String, scripts: List<List<CoachLivreEvent>>) :
        CoachLivreAnswerEngine {
        private val remaining = scripts.toMutableList()

        override suspend fun warmUp() = Unit

        override fun cancel() = Unit

        override fun answer(request: CoachLivreTurnRequest): Flow<CoachLivreEvent> = flow {
            val script = remaining.removeFirstOrNull() ?: emptyList()
            script.forEach { emit(it) }
        }
    }

    private class FakeBackend : CoachLivreBackend {
        val sessions = mutableListOf<FakeSession>()
        val plannerResponses = mutableListOf<String>()
        var speakerChunks: List<String> = listOf("Resposta.")
        var unavailable = false
        var streamFailure: Throwable? = null
        var completeCalls = 0
        var plannerGate: CompletableDeferred<Unit>? = null
        var plannerEntered: CompletableDeferred<Unit>? = null
        var speakerGate: CompletableDeferred<Unit>? = null
        var sessionGate: CompletableDeferred<Unit>? = null

        override val modelId: String = "fake-model"
        override val backendName: String = "cpu"

        override suspend fun openSession(config: CoachLivreSessionConfig): CoachLivreSession {
            if (unavailable) throw CoachLivreModelUnavailableException()
            sessionGate?.await()
            return FakeSession(config, this).also { sessions += it }
        }

        override suspend fun warmUp() = Unit

        override fun close() = Unit
    }

    private class FakeGateway : CoachDataGateway {
        val executed = mutableListOf<String>()
        var healthItems: List<DailyHealthDto> = emptyList()
        var healthMeta = GatewayMeta(count = 0)
        var healthGate: CompletableDeferred<Unit>? = null
        var onExecute: (() -> Unit)? = null

        private fun <T> result(tool: String, data: T, meta: GatewayMeta): GatewayResult<T> {
            executed += tool
            onExecute?.invoke()
            return GatewayResult(data, meta)
        }

        override suspend fun getProfile(query: ProfileQuery): GatewayResult<ProfileDto?> = result(
            "get_profile",
            ProfileDto(
                birthDate = "1990-01-01",
                sex = "MALE",
                experience = "INTERMEDIATE",
                timezone = "America/Sao_Paulo",
                name = "Marina",
            ),
            GatewayMeta(count = 1),
        )

        override suspend fun getHealth(query: HealthQuery): GatewayResult<List<DailyHealthDto>> {
            healthGate?.await()
            return result("get_health", healthItems, healthMeta)
        }

        override suspend fun getTrainingState(query: TrainingStateQuery): GatewayResult<TrainingStateDto?> =
            result("get_training_state", null, GatewayMeta(count = 0, available = false))

        override suspend fun getPlan(query: PlanQuery): GatewayResult<PlanResultDto> =
            result("get_plan", PlanResultDto(), GatewayMeta(count = 0))

        override suspend fun getTrainingHistory(query: TrainingHistoryQuery): GatewayResult<TrainingHistoryDto> =
            result("get_training_history", TrainingHistoryDto(), GatewayMeta(count = 0))

        override suspend fun getRaces(query: RacesQuery): GatewayResult<List<RaceDto>> =
            result("get_races", emptyList(), GatewayMeta(count = 0))

        override suspend fun getProgress(query: ProgressQuery): GatewayResult<ProgressDto> =
            result("get_progress", ProgressDto(), GatewayMeta(count = 0))

        override suspend fun getWeather(query: WeatherQuery): GatewayResult<List<WeatherDto>> =
            result("get_weather", emptyList(), GatewayMeta(count = 0))

        override suspend fun getKnowledge(query: KnowledgeQuery): GatewayResult<KnowledgeDto> =
            result("get_knowledge", KnowledgeDto(topic = query.topic), GatewayMeta(count = 0))

        override suspend fun calculate(query: CalculateQuery): GatewayResult<CalculateDto> =
            result("calculate", CalculateDto(kind = query.kind.name), GatewayMeta(count = 1))

        override suspend fun searchActivities(query: SearchActivitiesQuery): GatewayResult<List<ActivitySummaryDto>> =
            result("search_activities", emptyList(), GatewayMeta(count = 0))

        override suspend fun getActivity(query: ActivityQuery): GatewayResult<ActivityDetailDto?> =
            result("get_activity", null, GatewayMeta(count = 0, available = false))

        override suspend fun getActivitySeries(
            query: ActivitySeriesQuery,
        ): GatewayResult<List<ActivitySeriesBucketDto>?> =
            result("get_activity_series", emptyList(), GatewayMeta(count = 0))

        override suspend fun getChatHistory(query: ChatHistoryQuery): GatewayResult<List<ChatTurnDto>> =
            result("get_chat_history", emptyList(), GatewayMeta(count = 0))

        override suspend fun getAppState(query: AppStateQuery): GatewayResult<AppStateDto> =
            result("get_app_state", AppStateDto(date = "2026-12-23", timezone = "UTC"), GatewayMeta(count = 1))
    }
}
