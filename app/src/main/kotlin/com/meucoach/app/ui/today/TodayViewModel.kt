package com.meucoach.app.ui.today

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.meucoach.app.application.CompleteSession
import com.meucoach.app.application.CompleteSessionRequest
import com.meucoach.app.application.CompleteSessionResult
import com.meucoach.app.application.ContextInputs
import com.meucoach.app.application.GetTodayDecision
import com.meucoach.app.application.GradeWorkoutUseCase
import com.meucoach.app.application.LowImpactWalkStore
import com.meucoach.app.application.PlanHistoryWindow
import com.meucoach.app.application.ReplaceManualCompletion
import com.meucoach.app.application.ReplaceManualCompletionRequest
import com.meucoach.app.application.ReplaceManualCompletionResult
import com.meucoach.app.application.ResolvedDay
import com.meucoach.app.application.ResolvedWeek
import com.meucoach.app.application.StartToRunCoordinator
import com.meucoach.app.application.TodayContext
import com.meucoach.app.application.TodayDayAssembler
import com.meucoach.app.application.TodayEffectsInput
import com.meucoach.app.application.TodayUiInput
import com.meucoach.app.application.TodayWeekAssembler
import com.meucoach.app.application.TodayWeekInput
import com.meucoach.app.application.UndoRaceAutoCompletion
import com.meucoach.app.application.UpgradeWeekOnOpening
import com.meucoach.app.application.buildTodayContext
import com.meucoach.app.health.HealthSyncCoordinator
import com.meucoach.app.health.HealthSyncGate
import com.meucoach.app.time.TimeProvider
import com.meucoach.app.time.weekStart
import com.meucoach.app.weather.TreadmillHeatOverrideStore
import com.meucoach.core.data.db.entity.plannedSessionId
import com.meucoach.core.data.repository.ActivityRepository
import com.meucoach.core.data.repository.CheckInRepository
import com.meucoach.core.data.repository.CompletionOutcome
import com.meucoach.core.data.repository.DailyMetricsRepository
import com.meucoach.core.data.repository.DailyPrescriptionRepository
import com.meucoach.core.data.repository.ProfileRepository
import com.meucoach.core.data.repository.RaceEventRepository
import com.meucoach.core.data.repository.SessionExecutionRepository
import com.meucoach.core.data.repository.TrainingPlanRepository
import com.meucoach.core.domain.feedback.WorkoutFeedback
import com.meucoach.core.domain.prescription.DailyPrescription
import com.meucoach.core.domain.prescription.SessionClosureReason
import com.meucoach.core.domain.prescription.SessionStatus
import com.meucoach.core.domain.prescription.SessionSwapper
import com.meucoach.core.domain.prescription.SwapResult
import com.meucoach.core.domain.prescription.WeeklyPlan
import com.meucoach.core.domain.prescription.startToRunWeek
import com.meucoach.core.model.ActivityModality
import com.meucoach.core.model.CompletionEvidence
import com.meucoach.core.model.RaceEvent
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.transformLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

/** User-facing day load failure; never includes a technical cause or payload. */
private const val TODAY_LOAD_ERROR_MESSAGE = "Não foi possível carregar seu dia. Tente de novo."

private data class PlanHistory(
    val previousWeek: WeeklyPlan?,
    val recentWeeks: List<WeeklyPlan>,
    val weekNumberInBlock: Int,
    val isReady: Boolean,
    val weekStart: LocalDate,
)

private data class PlanResolutionInputs(
    val context: TodayContext,
    val plan: WeeklyPlan?,
    val history: PlanHistory,
    val events: List<RaceEvent>,
    val gate: HealthSyncGate,
)

/** Weather and modality inputs that can change the day without a plan reload. */
private data class DayOverrides(
    val resolved: ResolvedDay,
    val weather: TodayWeatherContext,
    val treadmillDate: LocalDate?,
    val lowImpactDate: LocalDate?,
)

@Suppress("LongParameterList", "LargeClass")
// Today's aggregate ViewModel; grouping dependencies is a separate refactor.
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class TodayViewModel @Inject constructor(
    private val checkInRepository: CheckInRepository,
    metricsRepository: DailyMetricsRepository,
    profileRepository: ProfileRepository,
    private val activityRepository: ActivityRepository,
    private val planRepository: TrainingPlanRepository,
    private val executionRepository: SessionExecutionRepository,
    private val raceEventRepository: RaceEventRepository,
    private val startToRunStore: com.meucoach.core.data.start.StartToRunStore,
    private val completeSession: CompleteSession,
    private val replaceManualCompletion: ReplaceManualCompletion,
    private val undoRaceAutoCompletion: UndoRaceAutoCompletion,
    private val timeProvider: TimeProvider,
    private val getTodayDecision: GetTodayDecision,
    private val healthSyncCoordinator: HealthSyncCoordinator,
    private val upgradeWeekOnOpening: UpgradeWeekOnOpening,
    private val startToRunCoordinator: StartToRunCoordinator,
    private val prescriptionRepository: DailyPrescriptionRepository,
    private val todayWeather: TodayWeatherState,
    private val treadmillHeatOverride: TreadmillHeatOverrideStore,
    private val lowImpactWalkStore: LowImpactWalkStore,
    private val gradeWorkout: GradeWorkoutUseCase? = null,
) : ViewModel() {
    private val weekAssembler = TodayWeekAssembler(
        planRepository,
        checkInRepository,
        upgradeWeekOnOpening,
        executionRepository,
    )
    private val dayAssembler = TodayDayAssembler(
        getTodayDecision = getTodayDecision,
        prescriptionRepository = prescriptionRepository,
        undoRaceAutoCompletion = undoRaceAutoCompletion,
        executionRepository = executionRepository,
        weekAssembler = weekAssembler,
        gradeWorkout = gradeWorkout,
    )
    private val completionMessage = kotlinx.coroutines.flow.MutableStateFlow<String?>(null)

    /** Today's adherence grade (ADR 0110), loaded in reading when the day is done. */
    private val todayGrade = kotlinx.coroutines.flow.MutableStateFlow<WorkoutFeedback?>(null)

    /** One-shot celebration grade armed after a completion in this session (ADR 0110). */
    private val celebrationFeedback = kotlinx.coroutines.flow.MutableStateFlow<WorkoutFeedback?>(null)

    /** Typed `combine` tops out at five flows; the grade pair rides as one. */
    private val feedbackPair = combine(todayGrade, celebrationFeedback) { grade, celebration ->
        grade to celebration
    }

    private var gradeJob: Job? = null
    private var lastGradeKey: Pair<LocalDate, TodayExecutionUi?>? = null

    /**
     * Re-collects the day pipeline (and the weather observe) on [retry]:
     * flatMapLatest cancels the failed attempt and starts a fresh collection
     * of the cold transforms/queries; the outer flow stays alive meanwhile.
     */
    private val retryTick = MutableStateFlow(0)

    init {
        viewModelScope.launch {
            timeProvider.today.collect { today ->
                runCatching { startToRunCoordinator.refresh(today) }
            }
        }
    }

    /** Offers declined in this session; durable refusals live in the race store. */
    private val declinedRaceOffers = kotlinx.coroutines.flow.MutableStateFlow<Set<String>>(emptySet())

    /** Low-impact walk offers declined in this session (ADR 0092); never penalizes. */
    private val declinedLowImpactOffers =
        kotlinx.coroutines.flow.MutableStateFlow<Set<LocalDate>>(emptySet())

    private val planHistory = timeProvider.today
        .map { it.weekStart() }
        .distinctUntilChanged()
        .flatMapLatest { weekStart ->
            flow {
                val recentWeeks = PlanHistoryWindow.load(planRepository, weekStart)
                emit(
                    PlanHistory(
                        previousWeek = recentWeeks.firstOrNull { it.weekStart == weekStart.minusWeeks(1) },
                        recentWeeks = recentWeeks,
                        weekNumberInBlock = planRepository.consecutiveWeeksBefore(weekStart) + 1,
                        isReady = true,
                        weekStart = weekStart,
                    ),
                )
            }
        }

    private val context = timeProvider.today
        .flatMapLatest { today ->
            val checkedAt = timeProvider.now()
            // Hoje só precisa de janela: carga = 42d de exibição + 180d de warmup do
            // EMA (222d), prontidão = baseline de 60d; 240d cobre os dois com margem.
            // O flatMapLatest sobre `today` desliza a janela na virada do dia.
            val sinceDate = today.minusDays(240)
            val since = sinceDate.atStartOfDay(timeProvider.zoneId.value).toInstant()
            val inputs = combine(
                checkInRepository.observe(today),
                metricsRepository.observeSince(sinceDate),
                profileRepository.observeProfile(),
                activityRepository.observeActivitySummariesSince(since),
                activityRepository.observeLastImportedAt(),
            ) { checkIn, metrics, profile, activities, lastImportedAt ->
                ContextInputs(checkIn, metrics, profile, activities, lastImportedAt)
            }
            combine(
                inputs,
                executionRepository.observeLinkedActivityIdsSince(sinceDate),
                executionRepository.observeSince(sinceDate),
                activityRepository.observeLastActivitySummary(),
                activityRepository.observeFirstActivityAt(),
            ) { base, linkedActivityIds, executions, lastActivity, firstActivityAt ->
                buildTodayContext(
                    inputs = base.copy(lastActivity = lastActivity, firstActivityAt = firstActivityAt),
                    linkedActivityIds = linkedActivityIds,
                    executions = executions,
                    today = today,
                    checkedAt = checkedAt,
                    zone = timeProvider.zoneId.value,
                )
            }
        }
        .distinctUntilChanged()
        .flowOn(Dispatchers.Default)

    private val storedPlan = timeProvider.today
        .map { it.weekStart() }
        .distinctUntilChanged()
        .flatMapLatest { weekStart -> planRepository.observeWeek(weekStart) }

    private val events = raceEventRepository.observeAll()

    /** Last good weather context; kept across a failed observe instead of escaping viewModelScope. */
    @Volatile
    private var lastGoodWeatherContext: TodayWeatherContext = TodayWeatherContext(ui = null, forecastHeat = null)

    /**
     * Weather context for the day; opt-in off is represented by `null` (ADR 0079).
     * The catch sits inside each retry attempt, before the stateIn, so a dead
     * observe keeps the last good context and [retry] can restart it.
     */
    private val weatherState = retryTick.flatMapLatest {
        todayWeather.observe(
            profiles = profileRepository.observeProfile(),
            today = timeProvider.today,
        ).onEach { weather -> lastGoodWeatherContext = weather }
            .catch { emit(lastGoodWeatherContext) }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = TodayWeatherContext(ui = null, forecastHeat = null),
    )

    /**
     * The sync outcome the generation waits for. An open gate ([Idle]/[Syncing])
     * emits as-is so the UI can say it is syncing; after [DATA_GATE_TIMEOUT_MS]
     * without settling it degrades to [Failed], generating with the available
     * data and an explicit note instead of blocking the day (ADR 0048 §2.1).
     */
    private val settledGate = healthSyncCoordinator.gate.transformLatest { gate ->
        emit(gate)
        if (gate is HealthSyncGate.Idle || gate is HealthSyncGate.Syncing) {
            delay(DATA_GATE_TIMEOUT_MS)
            emit(HealthSyncGate.Failed("A sincronização demorou mais que o esperado."))
        }
        // Keep the gate timeout on Main: moving it with the day transforms to
        // Default would change its delay/virtual-time semantics for no gain.
    }.flowOn(Dispatchers.Main)

    private val resolvedDay =
        combine(context, storedPlan, planHistory, events, settledGate) { context, plan, history, events, gate ->
            PlanResolutionInputs(context, plan, history, events, gate)
        }.combine(startToRunStore.state) { inputs, startState ->
            val context = inputs.context
            val plan = inputs.plan
            val history = inputs.history
            val events = inputs.events
            val gate = inputs.gate
            val startToRunWeek = startState.week.takeIf { startState.isActive }
            val graduatedOn = startState.graduatedOn.takeIf { startState.graduated }
            val weekStart = context.today.weekStart()
            val historyReady = history.isReady && history.weekStart == weekStart
            // ADR 0048 §2.1: no plan is generated before the sync settles. An
            // open gate keeps the day without a plan (the UI shows it syncing);
            // a failed gate generates with the available data and says so.
            val gateSettled = gate is HealthSyncGate.Ready || gate is HealthSyncGate.Failed
            val assembled = weekAssembler.assemble(
                TodayWeekInput(
                    context = context,
                    storedPlan = plan,
                    previousWeek = history.previousWeek,
                    recentWeeks = history.recentWeeks,
                    weekNumberInBlock = history.weekNumberInBlock,
                    historyReady = historyReady,
                    events = events,
                    gateSettled = gateSettled,
                    dataIncomplete = gate is HealthSyncGate.Failed,
                    fallbackZoneId = timeProvider.zoneId.value,
                    startToRunWeek = startToRunWeek,
                    graduatedOn = graduatedOn,
                ),
            )
            ResolvedDay(
                context = context,
                plan = assembled.weeklyPlan,
                planIsStored = assembled.planIsStored,
                nextWeekPlan = assembled.nextWeekPreview,
                nextWeekIsStored = assembled.nextWeekIsStored,
                events = events,
                recentWeeks = history.recentWeeks,
                raceUpdatedOn = assembled.raceUpdatedOn,
                recovery = assembled.recovery,
                dataGate = gate,
                startToRunWeek = startToRunWeek,
            )
        }.flowOn(Dispatchers.Default)

    /** Last good day state, preserved when a later attempt fails (see [loadErrorState]). */
    @Volatile
    private var lastGoodDayState: TodayUiState? = null

    /**
     * Stage 1 of the day pipeline (God-VM phase 4b): every write for the day,
     * in the order the former single transform ran them — persist/upgrade and
     * the legacy-title repair (via [weekAssembler]), then
     * [TodayDayAssembler.resolveEffects], which resolves readiness/heat, holds
     * the day decision (persisting today's prescription) and closes a blocked
     * session. The treadmill/low-impact override flows are inputs here, not
     * only in the UI stage, because the heat resolve and the decision depend
     * on them: toggling either must re-run this stage. Emits the effects
     * bundle together with the exact snapshot it ran on.
     */
    private val effectsAttempt = combine(
        resolvedDay,
        weatherState,
        treadmillHeatOverride.overriddenDate,
        lowImpactWalkStore.acceptedDate,
    ) { resolved, weather, treadmillDate, lowImpactDate ->
        DayOverrides(resolved, weather, treadmillDate, lowImpactDate)
    }.mapLatest { overrides ->
        val resolved = overrides.resolved
        val context = resolved.context
        val weather = overrides.weather
        // Phases 2a/3: saving the fresh plan, the Sunday preview, the
        // automatic opening upgrade, the legacy-title repair below and the
        // blocked-session closure inside resolveEffects all live in the
        // assemblers now (deduplicated there); this transform only surfaces
        // the upgrade copy and computes the block's inputs.
        val persisted = weekAssembler.persistAndUpgrade(
            ResolvedWeek(
                plan = resolved.plan,
                planIsStored = resolved.planIsStored,
                nextWeekPlan = resolved.nextWeekPlan,
                nextWeekIsStored = resolved.nextWeekIsStored,
                dataGate = resolved.dataGate,
            ),
        )
        persisted.upgradeMessage?.let { completionMessage.value = it }
        val effectivePlan = persisted.effectivePlan
        weekAssembler.retitleLegacySessionsIfNeeded(effectivePlan)
        val zone = context.profile?.timezone
            ?.let { runCatching { java.time.ZoneId.of(it) }.getOrNull() }
            ?: timeProvider.zoneId.value
        // Captured at the same point the former single transform built its
        // input (after persist/retitle, before the decision) so stage 2
        // assembles exactly the snapshot the effects ran on.
        val now = timeProvider.now().atZone(timeProvider.zoneId.value).toLocalTime()
        val declinedOffers = declinedRaceOffers.value
        val deviceZone = timeProvider.zoneId.value
        val effects = dayAssembler.resolveEffects(
            TodayEffectsInput(
                resolved = resolved,
                weather = weather,
                treadmillDate = overrides.treadmillDate,
                lowImpactDate = overrides.lowImpactDate,
                effectivePlan = effectivePlan,
            ),
        )
        TodayUiInput(
            resolved = resolved,
            weather = weather,
            treadmillDate = overrides.treadmillDate,
            lowImpactDate = overrides.lowImpactDate,
            effectivePlan = effectivePlan,
            declinedRaceOffers = declinedOffers,
            zoneId = zone,
            deviceZoneId = deviceZone,
            now = now,
            effects = effects,
        )
    }

    /**
     * Stage 2 of the day pipeline (God-VM phase 4b): read-only assembly of
     * the stage-1 bundle into the day state. The weather/override flows ride
     * along as prescribed triggers, but a pairing whose values no longer
     * match the snapshot the effects ran on is dropped (`null`) instead of
     * assembling a stale bundle — the matching bundle follows as soon as
     * stage 1 re-emits for the new values, so no mismatched intermediate
     * state is ever shown.
     */
    private val dayStateAttempt = combine(
        effectsAttempt,
        weatherState,
        treadmillHeatOverride.overriddenDate,
        lowImpactWalkStore.acceptedDate,
    ) { uiInput, weather, treadmillDate, lowImpactDate ->
        if (weather == uiInput.weather &&
            treadmillDate == uiInput.treadmillDate &&
            lowImpactDate == uiInput.lowImpactDate
        ) {
            uiInput
        } else {
            null
        }
    }.filterNotNull().mapLatest { uiInput ->
        dayAssembler.assembleUiState(uiInput)
    }

    /**
     * One day attempt per [retryTick]: the catch lives inside each attempt so
     * a Room/transform failure emits the last good day (or the loading shell)
     * with a non-technical error copy and ends only that attempt; [retry]
     * recollects the cold pipeline through flatMapLatest.
     */
    private val dayState = retryTick.flatMapLatest {
        dayStateAttempt
            .onEach { good -> lastGoodDayState = good }
            .catch { emit(loadErrorState(lastGoodDayState)) }
    }.flowOn(Dispatchers.Default)

    private fun loadErrorState(lastGood: TodayUiState?): TodayUiState = (
        lastGood ?: loadingTodayUiState(
            today = timeProvider.currentDate(),
            now = timeProvider.now().atZone(timeProvider.zoneId.value).toLocalTime(),
        )
        ).copy(errorMessage = TODAY_LOAD_ERROR_MESSAGE)

    /** Last good uiState; the catch below sits before the stateIn so it is kept on failure. */
    @Volatile
    private var lastGoodUiState: TodayUiState? = null

    val uiState: StateFlow<TodayUiState> = combine(
        dayState,
        completionMessage,
        weatherState,
        declinedRaceOffers,
        declinedLowImpactOffers,
    ) { state, message, weather, declinedOffers, declinedLowImpact ->
        state.copy(
            completionMessage = message,
            weather = weather.ui,
            workout = state.workout.copy(
                raceOffer = state.workout.raceOffer?.takeUnless { it.activityId in declinedOffers },
                lowImpactOfferDate = state.workout.lowImpactOfferDate?.takeUnless {
                    it in declinedLowImpact
                },
            ),
        )
    }.combine(feedbackPair) { state, feedback ->
        state.copy(
            workoutFeedback = feedback.first,
            workoutFeedbackCelebration = feedback.second,
        )
    }.onEach { good -> lastGoodUiState = good }
        .catch { emit(loadErrorState(lastGoodUiState ?: lastGoodDayState)) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = loadingTodayUiState(
                today = timeProvider.currentDate(),
                now = timeProvider.now().atZone(timeProvider.zoneId.value).toLocalTime(),
            ),
        )

    init {
        // ADR 0110: load today's grade in reading alongside the done card.
        // Collecting the shared uiState (not the cold day pipeline) avoids
        // running the day transforms twice; the key dedupes reloads and a
        // failure simply leaves the done line absent.
        viewModelScope.launch {
            uiState.collect { state ->
                val execution = state.workout.todayExecution
                val key = execution?.let { state.today to it }
                if (key == lastGradeKey) return@collect
                lastGradeKey = key
                val grade = gradeWorkout
                if (key == null || grade == null) {
                    gradeJob?.cancel()
                    todayGrade.value = null
                } else {
                    val date = state.today
                    gradeJob?.cancel()
                    gradeJob = viewModelScope.launch {
                        todayGrade.value = gradeFor(date)
                    }
                }
            }
        }
    }

    private suspend fun gradeFor(date: LocalDate): WorkoutFeedback? {
        val grade = gradeWorkout ?: return null
        return runCatching { grade.forSession(date) }.getOrNull()
    }

    /** Arms the one-shot celebration sheet; only graded (starred) completions celebrate. */
    private suspend fun armCelebration(date: LocalDate) {
        val grade = gradeFor(date) ?: return
        if (grade.stars != null) {
            celebrationFeedback.value = grade
        }
    }

    fun consumeWorkoutFeedbackCelebration() {
        celebrationFeedback.value = null
    }

    fun completeWithActivity(date: LocalDate, activityId: String, rpe: Int? = null) {
        val state = uiState.value
        complete(
            date = date,
            evidence = CompletionEvidence.ACTIVITY,
            activityId = activityId,
            rpe = rpe,
            prescription = state.workout.prescription,
            illnessOrInjury = state.workout.illnessOrInjury,
        )
    }

    fun completeManually(
        date: LocalDate,
        durationMin: Int,
        rpe: Int,
        modality: ActivityModality = ActivityModality.UNKNOWN,
    ) {
        val state = uiState.value
        complete(
            date = date,
            evidence = CompletionEvidence.MANUAL,
            durationMin = durationMin,
            rpe = rpe,
            prescription = state.workout.prescription,
            illnessOrInjury = state.workout.illnessOrInjury,
            modality = modality,
        )
    }

    fun replaceManualWithActivity(date: LocalDate, activityId: String) {
        viewModelScope.launch {
            val result = replaceManualCompletion(
                ReplaceManualCompletionRequest(
                    date = date,
                    today = timeProvider.currentDate(),
                    activityId = activityId,
                    zoneId = timeProvider.zoneId.value,
                ),
            )
            completionMessage.value = when (result) {
                is ReplaceManualCompletionResult.Replaced ->
                    if (result.execution.lowImpact) {
                        "Registro manual substituído pela corrida. " +
                            "Como caminhada de baixo impacto, ela fica fora do volume de corrida."
                    } else {
                        "Registro manual substituído pela corrida. " +
                            "O treino agora entra em volume, carga e zonas."
                    }

                is ReplaceManualCompletionResult.Rejected -> result.message
            }
            if (result is ReplaceManualCompletionResult.Replaced) {
                armCelebration(date)
            }
        }
    }

    fun correctNoPlanManual(durationMin: Int, rpe: Int) {
        viewModelScope.launch {
            val execution = executionRepository.getForSession("noplan-${timeProvider.currentDate()}")
            if (execution == null) {
                completionMessage.value = "Este treino não tem um registro manual para corrigir."
                return@launch
            }
            completionMessage.value = when (
                val outcome = executionRepository.correctManualExecution(
                    executionId = execution.id,
                    durationSec = durationMin * 60,
                    rpe = rpe,
                )
            ) {
                is CompletionOutcome.Recorded -> "Registro manual corrigido."
                is CompletionOutcome.Rejected -> outcome.reason
                is CompletionOutcome.AlreadyCompleted -> outcome.reason
                is CompletionOutcome.ActivityAlreadyLinked -> outcome.reason
            }
        }
    }

    private fun complete(
        date: LocalDate,
        evidence: CompletionEvidence,
        activityId: String? = null,
        durationMin: Int? = null,
        rpe: Int? = null,
        prescription: DailyPrescription?,
        illnessOrInjury: Boolean,
        modality: ActivityModality = ActivityModality.UNKNOWN,
    ) {
        viewModelScope.launch {
            val today = timeProvider.currentDate()
            val result = completeSession(
                CompleteSessionRequest(
                    date = date,
                    today = today,
                    evidence = evidence,
                    activityId = activityId,
                    durationMin = durationMin,
                    rpe = rpe,
                    prescription = prescription,
                    illnessOrInjury = illnessOrInjury,
                    modality = modality,
                    zoneId = timeProvider.zoneId.value,
                ),
            )
            completionMessage.value = when (result) {
                is CompleteSessionResult.Completed ->
                    result.warning ?: "Treino concluído com evidência."

                is CompleteSessionResult.Closed -> result.message

                is CompleteSessionResult.Rejected -> result.message
            }
            // The completion is already persisted above; the celebration is a
            // read-only follow-up and never blocks or reverts it (ADR 0110).
            if (result is CompleteSessionResult.Completed) {
                armCelebration(date)
            }
        }
    }

    fun consumeCompletionMessage() {
        completionMessage.value = null
    }

    /** Re-runs the day pipeline after a load failure; a successful attempt clears the error copy. */
    fun retry() {
        retryTick.update { it + 1 }
    }

    /** Day-level treadmill choice; only the outdoor forecast adjustment changes. */
    fun setTreadmillHeatOverride(enabled: Boolean) {
        treadmillHeatOverride.setTreadmill(timeProvider.currentDate(), enabled)
    }

    /** Accepts today's optional low-impact walk (ADR 0092); the day flow re-prescribes. */
    fun acceptLowImpactWalk() {
        lowImpactWalkStore.setAccepted(timeProvider.currentDate(), enabled = true)
    }

    /** Declines today's walk offer for this session only; never penalizes (ADR 0092). */
    fun declineLowImpactWalk() {
        val today = timeProvider.currentDate()
        declinedLowImpactOffers.value = declinedLowImpactOffers.value + today
    }

    /** Undo an accepted walk before completing: today goes back to the prescription. */
    fun undoLowImpactWalk() {
        lowImpactWalkStore.setAccepted(timeProvider.currentDate(), enabled = false)
    }

    /** Explicit race completion; the activity link is optional and never inferred. */
    fun completeRaceEvent(activityId: String? = null) {
        viewModelScope.launch {
            val event = raceEventRepository.getPlanned() ?: return@launch
            completionMessage.value = when (val outcome = raceEventRepository.complete(event.id, activityId)) {
                is com.meucoach.core.data.repository.RaceEventOutcome.Saved ->
                    "Prova registrada como concluída."

                is com.meucoach.core.data.repository.RaceEventOutcome.Rejected -> outcome.message

                is com.meucoach.core.data.repository.RaceEventOutcome.ActiveEventExists ->
                    "Já existe uma prova planejada ativa."

                is com.meucoach.core.data.repository.RaceEventOutcome.ActivityAlreadyLinked -> outcome.message
            }
        }
    }

    fun cancelRaceEvent() = resolveRaceEvent(cancel = true)

    fun noShowRaceEvent() = resolveRaceEvent(cancel = false)

    /** Declines a confirmation offer durably, so the run is never offered again (ADR 0085). */
    fun declineRaceOffer(activityId: String) {
        undoRaceAutoCompletion.decline(activityId)
        declinedRaceOffers.value = declinedRaceOffers.value + activityId
        completionMessage.value = "Entendido. Ela não será oferecida de novo como a prova."
    }

    /** Reverts only an inferred completion and records the refusal (ADR 0032/D3). */
    fun undoAutoCompletedRace(eventId: String) {
        viewModelScope.launch {
            completionMessage.value = when (val outcome = undoRaceAutoCompletion(eventId)) {
                is com.meucoach.core.data.repository.RaceEventOutcome.Saved ->
                    "Conclusão automática desfeita. A prova voltou para planejada."

                is com.meucoach.core.data.repository.RaceEventOutcome.Rejected -> outcome.message

                is com.meucoach.core.data.repository.RaceEventOutcome.ActiveEventExists ->
                    "Já existe outra prova planejada."

                is com.meucoach.core.data.repository.RaceEventOutcome.ActivityAlreadyLinked -> outcome.message
            }
        }
    }

    private fun resolveRaceEvent(cancel: Boolean) {
        viewModelScope.launch {
            val event = raceEventRepository.getPlanned() ?: return@launch
            val outcome = if (cancel) {
                raceEventRepository.cancel(event.id)
            } else {
                raceEventRepository.noShow(event.id)
            }
            completionMessage.value = when (outcome) {
                is com.meucoach.core.data.repository.RaceEventOutcome.Saved ->
                    if (cancel) "Prova cancelada." else "Registrado que você não compareceu."

                is com.meucoach.core.data.repository.RaceEventOutcome.Rejected -> outcome.message

                is com.meucoach.core.data.repository.RaceEventOutcome.ActiveEventExists ->
                    "Já existe uma prova planejada ativa."

                is com.meucoach.core.data.repository.RaceEventOutcome.ActivityAlreadyLinked -> outcome.message
            }
        }
    }

    fun skipSession(date: LocalDate, reason: String) {
        viewModelScope.launch {
            val weekStart = date.weekStart()
            executionRepository.closeSession(
                plannedSessionId = plannedSessionId(weekStart, date),
                reason = SessionClosureReason.USER_SKIPPED,
                note = reason,
            )
        }
    }

    // Returns the swap Job so tests can await completion deterministically
    // instead of sleeping a fixed delay (T-06); the UI ignores the handle.
    fun swapSession(firstDate: LocalDate, secondDate: LocalDate, today: LocalDate): Job = viewModelScope.launch {
        val weekStart = firstDate.weekStart()
        val plan = planRepository.getWeek(weekStart) ?: return@launch
        // Race dates are looked up across both weeks: when the swap
        // crosses a week boundary (Sunday into Monday), the second date
        // falls outside firstDate's week and the race block would never
        // trigger, swapping a session into a race date.
        val otherStart = secondDate.weekStart()
        val raceDates = raceEventRepository.getDatesBetween(
            minOf(weekStart, otherStart),
            maxOf(weekStart, otherStart).plusDays(6),
        )
        val result = SessionSwapper.swap(plan, firstDate, secondDate, today, raceDates)
        if (result is SwapResult.Applied) {
            planRepository.updateSessions(result.plan.weekStart, result.plan.sessions)
        }
    }

    internal companion object {
        const val STOP_TIMEOUT_MILLIS = 5_000L

        /**
         * How long plan generation waits for the Health Connect sync before
         * degrading to a failed gate and generating with the available data
         * (ADR 0048 §2.1, FR-409).
         */
        const val DATA_GATE_TIMEOUT_MS = 3_000L
    }
}

@Composable
fun TodayRoute(
    onMissingProfile: (String) -> Unit,
    onCheckInClick: () -> Unit,
    onTrendsClick: () -> Unit,
    onActivityClick: (String) -> Unit,
    onProfileClick: () -> Unit,
    onImportClick: () -> Unit,
    onHealthClick: () -> Unit,
    onOpenCoach: () -> Unit = {},
    onStartGuided: (com.meucoach.app.ui.guided.GuidedStartArgs) -> Unit = {},
    onOpenProfileDayPreferences: () -> Unit = {},
    tourAnchors: com.meucoach.app.ui.tutorial.TourSpotlightAnchors? = null,
    modifier: Modifier = Modifier,
    viewModel: TodayViewModel = hiltViewModel(),
    checklistViewModel: FirstRunChecklistViewModel = hiltViewModel(),
    replanViewModel: com.meucoach.app.ui.replan.ReplanViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val checklistState by checklistViewModel.uiState.collectAsStateWithLifecycle()
    val replanState by replanViewModel.uiState.collectAsStateWithLifecycle()
    LifecycleResumeEffect(Unit) {
        checklistViewModel.refresh()
        replanViewModel.refresh()
        onPauseOrDispose { }
    }
    TodayScreen(
        onMissingProfile = onMissingProfile,
        modifier = modifier,
        state = state,
        onCheckInClick = onCheckInClick,
        onTrendsClick = onTrendsClick,
        onActivityClick = onActivityClick,
        onProfileClick = onProfileClick,
        onImportClick = onImportClick,
        onHealthClick = onHealthClick,
        onCoachClick = onOpenCoach,
        onStartGuided = {
            // Guided start (ADR 0100 §2.2/§2.4): steps are copied from the
            // day prescription, never invented; empty steps degrade to the
            // prescribed total inside the ViewModel. Same executability
            // condition that enables "Iniciar" in the card.
            val plan = state.plan.plan
            val plannedToday = plan?.sessions?.firstOrNull {
                it.date == state.today && it.status == SessionStatus.PLANNED
            }
            if (plan != null && plannedToday != null && state.workout.workout.canTrain) {
                val steps = state.workout.prescription?.structure?.timedSteps().orEmpty()
                onStartGuided(
                    com.meucoach.app.ui.guided.GuidedStartArgs(
                        plannedSessionId = plannedSessionId(plan.weekStart, state.today),
                        date = state.today,
                        steps = steps,
                        modality = if (state.workout.treadmillHeatOverride) {
                            ActivityModality.TREADMILL
                        } else {
                            ActivityModality.UNKNOWN
                        },
                        totalDurationMin = state.workout.prescription?.prescribedDurationMin
                            ?: steps.sumOf { it.durationSec } / 60,
                    ),
                )
            }
        },
        onCorrectNoPlanManual = viewModel::correctNoPlanManual,
        checklistState = checklistState,
        tourAnchors = tourAnchors,
        onChecklistDismiss = checklistViewModel::dismiss,
        onCompleteWithActivity = viewModel::completeWithActivity,
        onCompleteManually = viewModel::completeManually,
        onReplaceWithActivity = viewModel::replaceManualWithActivity,
        onSkipSession = viewModel::skipSession,
        onSwapSession = { first, second -> viewModel.swapSession(first, second, state.today) },
        onMoveSession = { from, to, targetMinutes ->
            replanViewModel.replanSessionMove(
                com.meucoach.core.domain.replan.SessionMove(
                    fromDate = from,
                    toDate = to,
                    targetMinutes = targetMinutes,
                ),
            )
        },
        onCompleteRace = viewModel::completeRaceEvent,
        onDeclineRaceOffer = viewModel::declineRaceOffer,
        onCancelRace = viewModel::cancelRaceEvent,
        onNoShowRace = viewModel::noShowRaceEvent,
        onUndoAutoRaceCompletion = viewModel::undoAutoCompletedRace,
        onConsumeCompletionMessage = viewModel::consumeCompletionMessage,
        onConsumeWorkoutFeedbackCelebration = viewModel::consumeWorkoutFeedbackCelebration,
        onRetry = viewModel::retry,
        onTreadmillHeatOverride = viewModel::setTreadmillHeatOverride,
        onAcceptLowImpactWalk = viewModel::acceptLowImpactWalk,
        onDeclineLowImpactWalk = viewModel::declineLowImpactWalk,
        onUndoLowImpactWalk = viewModel::undoLowImpactWalk,
        replan = replanState,
        onReplanRequest = replanViewModel::replanNow,
        onDayPreferences = replanViewModel::replanDayPreferences,
        onOpenProfileDayPreferences = onOpenProfileDayPreferences,
        availabilityMinutes = state.plan.availabilityMinutes,
        onReplanAccept = replanViewModel::accept,
        onReplanDecline = replanViewModel::decline,
        onReplanDismissSuggestion = replanViewModel::dismissSuggestion,
        onReplanSuppress = replanViewModel::suppress,
        onReplanConsumeMessage = replanViewModel::consumeMessage,
        onReplanCancelAnticipation = replanViewModel::cancelAnticipation,
        explicitFlow = replanViewModel.explicitFlow,
        explicitFlowSnackbar = replanViewModel.explicitFlowSnackbar,
        onExplicitFlowSnackbarResult = replanViewModel::onExplicitFlowSnackbarResult,
        onBeginReplanFlow = replanViewModel::beginReplanFlow,
        onSubmitReplanFlow = replanViewModel::submitReplanFlow,
        onAcceptReplanFlow = replanViewModel::acceptReplanFlow,
        onDeclineReplanFlow = replanViewModel::declineReplanFlow,
        onDismissReplanFlow = replanViewModel::dismissReplanFlow,
        onEditReplanSelection = replanViewModel::editReplanSelection,
        onClearReplanSelectionError = replanViewModel::clearReplanSelectionError,
        onCloseReplanFlow = replanViewModel::closeReplanFlow,
        onReplanFlowPlanUnavailable = replanViewModel::replanFlowPlanUnavailable,
    )
}
