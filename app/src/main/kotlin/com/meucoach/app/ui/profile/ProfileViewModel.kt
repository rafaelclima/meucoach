package com.meucoach.app.ui.profile

import android.util.Log
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.meucoach.app.application.EvaluateReplan
import com.meucoach.app.application.EvaluateReplanResult
import com.meucoach.app.application.UndoRaceAutoCompletion
import com.meucoach.app.application.VolumeReferenceProjection
import com.meucoach.app.firstrun.FirstRunMetricsStore
import com.meucoach.app.firstrun.FirstRunTipIds
import com.meucoach.app.firstrun.FirstRunTipStore
import com.meucoach.app.replan.ProfilePlanEvaluationStore
import com.meucoach.app.time.TimeProvider
import com.meucoach.app.ui.common.healthConnectLastSyncLabel
import com.meucoach.app.ui.tutorial.TutorialStore
import com.meucoach.core.data.health.HealthConnectStatus
import com.meucoach.core.data.health.HealthDailySource
import com.meucoach.core.data.health.HealthSyncStore
import com.meucoach.core.data.repository.ActivityRepository
import com.meucoach.core.data.repository.DailyMetricsRepository
import com.meucoach.core.data.repository.DailyMetricsSummary
import com.meucoach.core.data.repository.NewRaceEvent
import com.meucoach.core.data.repository.ProfileRepository
import com.meucoach.core.data.repository.RaceEventOutcome
import com.meucoach.core.data.repository.RaceEventRepository
import com.meucoach.core.data.repository.SessionExecutionRepository
import com.meucoach.core.data.repository.TrainingPlanRepository
import com.meucoach.core.domain.calibration.CalibrationCandidateDetector
import com.meucoach.core.domain.cycle.CycleOverview
import com.meucoach.core.domain.cycle.CycleOverviewCalculator
import com.meucoach.core.domain.cycle.CycleOverviewInput
import com.meucoach.core.domain.prescription.CompletedRace
import com.meucoach.core.domain.prescription.RacePlan
import com.meucoach.core.domain.prescription.RecoveryWindow
import com.meucoach.core.domain.prescription.WeeklyPlan
import com.meucoach.core.domain.profile.MaxHeartRateUpdateOffer
import com.meucoach.core.domain.profile.ProfileSyncCalculator
import com.meucoach.core.domain.profile.RestingHeartRateUpdateOffer
import com.meucoach.core.domain.race.RacePredictionResult
import com.meucoach.core.domain.race.RaceTargetProjection
import com.meucoach.core.domain.race.RaceTargetProjector
import com.meucoach.core.domain.race.RaceTimePredictor
import com.meucoach.core.model.ActivitySummary
import com.meucoach.core.model.AthleteProfile
import com.meucoach.core.model.DailyMetrics
import com.meucoach.core.model.RaceDistance
import com.meucoach.core.model.RaceEvent
import com.meucoach.core.model.RaceStatus
import com.meucoach.core.model.SessionExecution
import com.meucoach.core.model.Sport
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import java.util.Locale
import javax.inject.Inject

data class ProfileGateUiState(
    val isLoading: Boolean = true,
    val profile: AthleteProfile? = null,
    /** Layer 1 of the first-run tour was already shown on this install. */
    val welcomeSeen: Boolean = false,
)

@HiltViewModel
class ProfileGateViewModel @Inject constructor(
    repository: ProfileRepository,
    private val tutorialStore: TutorialStore,
    private val firstRunMetrics: FirstRunMetricsStore,
) : ViewModel() {
    private val welcomeSeenState = MutableStateFlow(tutorialStore.isWelcomeSeen())

    init {
        tutorialStore.setWelcomeSeenListener { seen -> welcomeSeenState.value = seen }
    }

    val uiState: StateFlow<ProfileGateUiState> = combine(
        repository.observeProfile(),
        welcomeSeenState,
    ) { profile, welcomeSeen ->
        ProfileGateUiState(isLoading = false, profile = profile, welcomeSeen = welcomeSeen)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = ProfileGateUiState(welcomeSeen = tutorialStore.isWelcomeSeen()),
    )

    fun markWelcomeSeen() {
        tutorialStore.markWelcomeSeen()
        runCatching { firstRunMetrics.markWelcomeSeen() }
        welcomeSeenState.value = true
    }

    /** Re-reads the store; the reset clears `welcomeSeen` without recreating this gate. */
    fun refreshWelcome() {
        welcomeSeenState.value = tutorialStore.isWelcomeSeen()
    }

    override fun onCleared() {
        tutorialStore.setWelcomeSeenListener(null)
        super.onCleared()
    }

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}

/**
 * Snapshot of what the coach already knows about sleep and recovery. The
 * profile card uses it to prove that Health Connect feeds the engine instead of
 * only describing the feature.
 */
data class ProfileHealthSummary(
    val status: HealthConnectStatus = HealthConnectStatus.UNAVAILABLE,
    val hasPermissions: Boolean = false,
    val storedDays: Int = 0,
    val latestMetricDate: LocalDate? = null,
    val lastSyncedAt: Instant? = null,
)

/** A run that may be explicitly linked when the user completes a race. */
data class RaceActivityOption(val id: String, val title: String, val subtitle: String)

@Immutable
data class ProfileUiState(
    val isLoading: Boolean = true,
    val profile: AthleteProfile? = null,
    /** Completed intro was seen before the current content version; never blocks. */
    val tutorialUpdateAvailable: Boolean = false,
    /** Null until the platform check completes; never a default "unavailable". */
    val health: ProfileHealthSummary? = null,
    /** True when the last platform check failed; the screen stays neutral. */
    val healthCheckFailed: Boolean = false,
    val today: LocalDate? = null,
    /** Pre-computed label so `now` never enters state equality and forces recomposition. */
    val healthLastSyncLabel: String? = null,
    val raceEvents: List<RaceEvent> = emptyList(),
    val raceActivities: List<RaceActivityOption> = emptyList(),
    /** Arithmetic reference of the planned goal; null when there is no target time (ADR 0032). */
    val raceProjection: RaceTargetProjection? = null,
    /** VDOT/Riegel prediction of the planned race; never a prescription (ADR 0036). */
    val racePrediction: RacePredictionResult? = null,
    val raceMessage: String? = null,
    /** True while a race/profile write action is in flight; new taps are ignored. */
    val isRaceActionApplying: Boolean = false,
    /** Active post-race recovery window, when today is inside it (ADR 0037). */
    val raceRecovery: RaceRecoveryUi? = null,
    /** Read-only race cycle projection (ADR 0072); null while loading or without a profile. */
    val cycleOverview: CycleOverview? = null,
    /** True when the projection failed unexpectedly; the race card stays authoritative. */
    val cycleOverviewError: Boolean = false,
    /** Offer to raise the profile max heart rate from an imported activity peak (ADR 0089). */
    val maxHeartRateOffer: MaxHeartRateUpdateOffer? = null,
    /** Offer to align the profile resting heart rate with the recent 7-day average (ADR 0089). */
    val restingHeartRateOffer: RestingHeartRateUpdateOffer? = null,
    /** One-time tip armed by the first calibration-eligible run seen here. */
    val showCalibrationHint: Boolean = false,
    /** Increments after a race-event mutation/plan evaluation so the screen refreshes its replan card. */
    val planEvaluationTick: Long = 0L,
    /** Increments only when a race action is saved; card dialogs close on a newer tick. */
    val raceSuccessTick: Long = 0L,
)

/** Recovery state of the completed race shown in the profile card. */
data class RaceRecoveryUi(val eventId: String, val until: LocalDate)

@OptIn(ExperimentalCoroutinesApi::class)
@Suppress("LongParameterList")
@HiltViewModel
class ProfileViewModel @Inject constructor(
    private val repository: ProfileRepository,
    private val metricsRepository: DailyMetricsRepository,
    private val healthSource: HealthDailySource,
    private val syncStore: HealthSyncStore,
    private val raceEventRepository: RaceEventRepository,
    private val planRepository: TrainingPlanRepository,
    private val activities: ActivityRepository,
    private val executions: SessionExecutionRepository,
    private val undoRaceAutoCompletion: UndoRaceAutoCompletion,
    private val evaluateReplan: EvaluateReplan,
    private val planEvaluations: ProfilePlanEvaluationStore,
    private val timeProvider: TimeProvider,
    private val tutorialStore: TutorialStore,
    private val firstRunTips: FirstRunTipStore? = null,
) : ViewModel() {
    private data class HealthAccess(
        val status: HealthConnectStatus,
        val hasPermissions: Boolean,
        val lastSyncedAt: Instant?,
    )

    private data class HealthUiInput(val access: HealthAccess?, val checkFailed: Boolean)

    private data class ProfileSyncDismissals(val maxHeartRateBpm: Int? = null, val restingHeartRateBpm: Int? = null)

    private data class MetricsInputs(val summary: DailyMetricsSummary, val recent: List<DailyMetrics>)

    private data class PlanInputs(
        val weekStart: LocalDate,
        val current: WeeklyPlan?,
        val next: WeeklyPlan?,
        val recent: List<WeeklyPlan>,
    )

    private data class RaceInputs(
        val events: List<RaceEvent>,
        val summaries: List<ActivitySummary>,
        val executions: List<SessionExecution>,
    )

    private data class ProfileCore(
        val profile: AthleteProfile?,
        val metrics: DailyMetricsSummary,
        val recentMetrics: List<DailyMetrics>,
        val today: LocalDate,
        val plans: PlanInputs,
        val healthAccess: HealthAccess?,
        val healthCheckFailed: Boolean,
    )

    private data class ProfileAuxBase(
        val race: RaceInputs,
        val message: String?,
        val tutorialUpdate: Boolean,
        val dismissals: ProfileSyncDismissals,
        val planEvaluationTick: Long,
        val raceSuccessTick: Long,
    )

    private data class ProfileAux(
        val race: RaceInputs,
        val message: String?,
        val tutorialUpdate: Boolean,
        val dismissals: ProfileSyncDismissals,
        val planEvaluationTick: Long,
        val raceSuccessTick: Long,
        val showCalibrationHint: Boolean,
        val isRaceActionApplying: Boolean,
    )

    private data class ProfileInputs(val core: ProfileCore, val aux: ProfileAux)

    private data class CalibrationScanInput(
        val candidateIds: List<String>,
        val today: LocalDate,
        val canSuggest: Boolean,
    )

    private val healthAccess = MutableStateFlow<HealthAccess?>(null)
    private val healthCheckFailed = MutableStateFlow(false)
    private val raceMessage = MutableStateFlow<String?>(null)
    private val raceActionApplying = MutableStateFlow(false)
    private val tutorialUpdate = MutableStateFlow(false)
    private val dismissals = MutableStateFlow(ProfileSyncDismissals())
    private val planEvaluationTick = MutableStateFlow(0L)
    private val raceSuccessTick = MutableStateFlow(0L)

    /** Honest stored-days summary plus only the recent window the resting-HR offer reads. */
    private val metricsInputs: Flow<MetricsInputs> = timeProvider.today.flatMapLatest { today ->
        combine(
            metricsRepository.observeSummary(today),
            metricsRepository.observeSince(today.minusDays(ProfileSyncCalculator.RHR_WINDOW_DAYS - 1)),
        ) { summary, recent ->
            MetricsInputs(summary = summary, recent = recent)
        }
    }

    /** Current, next and the last four weeks stay reactive to accepted replans. */
    private val planInputs: Flow<PlanInputs> = timeProvider.today.flatMapLatest { today ->
        val weekStart = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        combine(
            planRepository.observeWeek(weekStart),
            planRepository.observeWeek(weekStart.plusWeeks(1)),
            planRepository.observeWeeks((1L..4L).map { weekStart.minusWeeks(it) }),
        ) { current, next, recent ->
            PlanInputs(weekStart = weekStart, current = current, next = next, recent = recent)
        }
    }

    private val raceInputs: Flow<RaceInputs> = combine(
        raceEventRepository.observeAll(),
        activities.observeActivitySummaries(),
        executions.observeAll(),
    ) { events, summaries, executionList ->
        RaceInputs(events = events, summaries = summaries, executions = executionList)
    }

    /**
     * Candidate pre-filter only; the canonical detector decides eligibility.
     * Collected only while the screen observes `uiState`, and the expensive
     * activity decode runs off the main thread only when the candidate set,
     * day or calibration state changes.
     */
    private val calibrationHintState: StateFlow<Boolean> = calibrationScanInputs()
        .distinctUntilChanged()
        .mapLatest { scan -> evaluateCalibrationScan(scan) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = false,
        )

    private val healthInputs: Flow<HealthUiInput> = combine(healthAccess, healthCheckFailed) { access, failed ->
        HealthUiInput(access = access, checkFailed = failed)
    }

    private val profileCore: Flow<ProfileCore> = combine(
        repository.observeProfile(),
        metricsInputs,
        planInputs,
        timeProvider.today,
        healthInputs,
    ) { profile, metrics, plans, today, health ->
        ProfileCore(
            profile = profile,
            metrics = metrics.summary,
            recentMetrics = metrics.recent,
            today = today,
            plans = plans,
            healthAccess = health.access,
            healthCheckFailed = health.checkFailed,
        )
    }

    private val profileInputs: Flow<ProfileInputs> = combine(
        profileCore,
        combine(
            raceInputs,
            raceMessage,
            tutorialUpdate,
            dismissals,
            combine(planEvaluationTick, raceSuccessTick) { planTick, successTick -> planTick to successTick },
        ) { race, message, tutorial, discarded, ticks ->
            ProfileAuxBase(
                race = race,
                message = message,
                tutorialUpdate = tutorial,
                dismissals = discarded,
                planEvaluationTick = ticks.first,
                raceSuccessTick = ticks.second,
            )
        },
        calibrationHintState,
        raceActionApplying,
    ) { core, aux, hint, applying ->
        ProfileInputs(
            core = core,
            aux = ProfileAux(
                race = aux.race,
                message = aux.message,
                tutorialUpdate = aux.tutorialUpdate,
                dismissals = aux.dismissals,
                planEvaluationTick = aux.planEvaluationTick,
                raceSuccessTick = aux.raceSuccessTick,
                showCalibrationHint = hint,
                isRaceActionApplying = applying,
            ),
        )
    }

    val uiState: StateFlow<ProfileUiState> = profileInputs
        .mapLatest { inputs ->
            withContext(Dispatchers.Default) { buildUiState(inputs) }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = ProfileUiState(),
        )

    init {
        refreshTutorial()
    }

    private fun calibrationScanInputs(): Flow<CalibrationScanInput> = combine(
        activities.observeActivitySummaries(),
        repository.observeProfile(),
        timeProvider.today,
        timeProvider.zoneId,
    ) { summaries, athlete, today, zone ->
        val needsCalibration = athlete != null &&
            athlete.vdot == null &&
            athlete.lactateThresholdHeartRate == null &&
            athlete.thresholdPace == null
        val candidateIds = if (!needsCalibration || firstRunTips == null) {
            emptyList()
        } else {
            summaries.filter { summary ->
                val date = summary.startTime.atZone(zone).toLocalDate()
                summary.durationSec in
                    CalibrationCandidateDetector.MIN_DURATION_SEC..CalibrationCandidateDetector.MAX_DURATION_SEC &&
                    !date.isAfter(today) &&
                    ChronoUnit.DAYS.between(date, today) <= CalibrationCandidateDetector.RECENT_DAYS
            }.map { it.id }
        }
        CalibrationScanInput(
            candidateIds = candidateIds,
            today = today,
            canSuggest = needsCalibration && firstRunTips != null,
        )
    }

    private suspend fun evaluateCalibrationScan(scan: CalibrationScanInput): Boolean {
        if (!scan.canSuggest || scan.candidateIds.isEmpty()) return false
        return try {
            withContext(Dispatchers.Default) { findCalibrationEligible(scan) }
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            Log.w(TAG, "Falha ao avaliar o lembrete de calibração", error)
            false
        }
    }

    private suspend fun findCalibrationEligible(scan: CalibrationScanInput): Boolean {
        val tips = firstRunTips ?: return false
        if (tips.isShown(FirstRunTipIds.CALIBRATION_HINT)) return false
        for (id in scan.candidateIds) {
            val stored = try {
                activities.openActivity(id)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                Log.w(TAG, "Falha ao abrir atividade candidata de calibração", error)
                null
            } ?: continue
            if (CalibrationCandidateDetector.detect(stored.imported, stored.localDate, scan.today) != null) {
                tips.markPending(FirstRunTipIds.CALIBRATION_HINT)
                return tips.isDue(FirstRunTipIds.CALIBRATION_HINT)
            }
        }
        return false
    }

    private fun buildUiState(inputs: ProfileInputs): ProfileUiState {
        val core = inputs.core
        val aux = inputs.aux
        val profile = core.profile
        val today = core.today
        val events = aux.race.events
        val summaries = aux.race.summaries
        val zone = profile?.timezone
            ?.let { runCatching { ZoneId.of(it) }.getOrNull() }
            ?: timeProvider.zoneId.value
        val planned = events.firstOrNull { it.status == RaceStatus.PLANNED }
        val recovery = RecoveryWindow.active(events.mapNotNull(CompletedRace::from), today)
        val cycle = buildCycleOverview(core, aux, planned, zone, recovery)
        val health = core.healthAccess?.let { access ->
            ProfileHealthSummary(
                status = access.status,
                hasPermissions = access.hasPermissions,
                storedDays = core.metrics.storedDays,
                latestMetricDate = core.metrics.latestDate,
                lastSyncedAt = access.lastSyncedAt,
            )
        }
        val now = timeProvider.now()
        return ProfileUiState(
            isLoading = false,
            profile = profile,
            tutorialUpdateAvailable = aux.tutorialUpdate,
            health = health,
            healthCheckFailed = core.healthCheckFailed,
            today = today,
            healthLastSyncLabel = health?.lastSyncedAt?.let { syncedAt ->
                healthConnectLastSyncLabel(syncedAt, now, zone)
            },
            raceEvents = events,
            raceActivities = buildRaceActivities(planned, summaries, zone),
            raceProjection = planned?.let { RaceTargetProjector.project(it.distance, it.targetTimeSec) },
            racePrediction = planned?.let { event ->
                profile?.let { athlete -> RaceTimePredictor.predict(athlete, event.distance, today) }
            },
            raceMessage = aux.message,
            isRaceActionApplying = aux.isRaceActionApplying,
            raceRecovery = recovery?.let { window ->
                RaceRecoveryUi(
                    eventId = window.race.eventId,
                    until = window.race.raceDate.plusDays(window.totalDays.toLong()),
                )
            },
            cycleOverview = cycle?.getOrNull(),
            cycleOverviewError = cycle?.isFailure == true,
            maxHeartRateOffer = profile?.let { athlete ->
                ProfileSyncCalculator.maxHeartRateUpdate(athlete, summaries)
                    ?.takeIf { it.observedBpm != aux.dismissals.maxHeartRateBpm }
            },
            restingHeartRateOffer = profile?.let { athlete ->
                ProfileSyncCalculator.restingHeartRateUpdate(athlete, core.recentMetrics, today)
                    ?.takeIf { it.proposedBpm != aux.dismissals.restingHeartRateBpm }
            },
            showCalibrationHint = aux.showCalibrationHint,
            planEvaluationTick = aux.planEvaluationTick,
            raceSuccessTick = aux.raceSuccessTick,
        )
    }

    private fun buildCycleOverview(
        core: ProfileCore,
        aux: ProfileAux,
        planned: RaceEvent?,
        zone: ZoneId,
        recovery: RecoveryWindow?,
    ): Result<CycleOverview>? {
        val profile = core.profile ?: return null
        val events = aux.race.events
        val cycleRace = planned?.let(RacePlan::from)
            ?: RacePlan.from(profile.goal)?.takeIf { events.isEmpty() }
        val currentWeekStart = core.today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        // On a midnight/zone rollover the plans flow may still carry the
        // previous anchor for a moment; wait for the new week instead of
        // reporting a projection error for an inconsistent pair.
        if (core.plans.weekStart != currentWeekStart) return null
        val references = if (cycleRace == null) {
            emptyList()
        } else {
            VolumeReferenceProjection.build(
                plans = core.plans.recent + listOfNotNull(core.plans.current),
                activities = aux.race.summaries,
                zoneId = zone,
                executions = aux.race.executions,
                anchorWeekStart = currentWeekStart,
            ).references
        }
        return runCatching {
            CycleOverviewCalculator.calculate(
                CycleOverviewInput(
                    today = core.today,
                    experience = profile.experience,
                    race = cycleRace,
                    raceUpdatedOn = planned?.updatedAt?.atZone(zone)?.toLocalDate(),
                    currentPlan = core.plans.current,
                    nextWeekPlan = core.plans.next,
                    references = references,
                    recovery = recovery,
                ),
            )
        }
    }

    private fun buildRaceActivities(
        planned: RaceEvent?,
        summaries: List<ActivitySummary>,
        zone: ZoneId,
    ): List<RaceActivityOption> {
        if (planned == null) return emptyList()
        val locale = Locale.forLanguageTag("pt-BR")
        return summaries
            .filter { summary ->
                summary.hasDistance &&
                    (summary.sport == Sport.RUNNING || summary.sport == Sport.TREADMILL) &&
                    summary.startTime.atZone(zone).toLocalDate() == planned.targetDate
            }
            .map { summary ->
                val sport = if (summary.sport == Sport.TREADMILL) "Esteira" else "Corrida"
                RaceActivityOption(
                    id = summary.id,
                    title = "$sport · ${String.format(locale, "%.1f", summary.distance.kilometers)} km",
                    subtitle = summary.startTime.atZone(zone).toLocalTime().toString(),
                )
            }
    }

    /** Creates the active event or edits it when one is already planned. */
    fun saveRaceEvent(distance: RaceDistance, targetDate: LocalDate, targetTimeSec: Int?) {
        if (!targetDate.isAfter(timeProvider.currentDate())) {
            raceMessage.value = "A prova precisa estar no futuro."
            return
        }
        launchRaceAction("Não foi possível salvar a prova agora.") {
            val planned = raceEventRepository.getPlanned()
            val request = NewRaceEvent(distance, targetDate, targetTimeSec)
            val outcome = if (planned == null) {
                raceEventRepository.create(request)
            } else {
                raceEventRepository.update(planned.id, request)
            }
            raceMessage.value = raceOutcomeMessage(outcome, saved = "Prova salva.")
            if (outcome is RaceEventOutcome.Saved) {
                raceSuccessTick.value += 1
                reevaluatePlanAfterRaceChange()
            }
        }
    }

    /** Completion is always explicit; the activity is optional and never inferred. */
    fun completeRaceEvent(activityId: String?) {
        launchRaceAction("Não foi possível concluir a prova agora.") {
            val planned = raceEventRepository.getPlanned() ?: return@launchRaceAction
            val outcome = raceEventRepository.complete(planned.id, activityId)
            raceMessage.value = raceOutcomeMessage(outcome, saved = "Prova concluída.")
            if (outcome is RaceEventOutcome.Saved) {
                raceSuccessTick.value += 1
                reevaluatePlanAfterRaceChange()
            }
        }
    }

    fun cancelRaceEvent() {
        launchRaceAction("Não foi possível cancelar a prova agora.") {
            val planned = raceEventRepository.getPlanned() ?: return@launchRaceAction
            val outcome = raceEventRepository.cancel(planned.id)
            raceMessage.value = raceOutcomeMessage(outcome, saved = "Prova cancelada.")
            if (outcome is RaceEventOutcome.Saved) {
                raceSuccessTick.value += 1
                reevaluatePlanAfterRaceChange()
            }
        }
    }

    fun noShowRaceEvent() {
        launchRaceAction("Não foi possível registrar o não comparecimento agora.") {
            val planned = raceEventRepository.getPlanned() ?: return@launchRaceAction
            val outcome = raceEventRepository.noShow(planned.id)
            raceMessage.value = raceOutcomeMessage(outcome, saved = "Registrado que você não compareceu.")
            if (outcome is RaceEventOutcome.Saved) {
                raceSuccessTick.value += 1
                reevaluatePlanAfterRaceChange()
            }
        }
    }

    /** Reverts only an inferred completion and records the refusal (ADR 0032/D3). */
    fun undoAutoCompletedRace(eventId: String) {
        launchRaceAction("Não foi possível desfazer a conclusão agora.") {
            val outcome = undoRaceAutoCompletion(eventId)
            raceMessage.value = raceOutcomeMessage(
                outcome,
                saved = "Conclusão automática desfeita. A prova voltou para planejada.",
            )
            if (outcome is RaceEventOutcome.Saved) {
                raceSuccessTick.value += 1
                reevaluatePlanAfterRaceChange()
            }
        }
    }

    fun consumeRaceMessage() {
        raceMessage.value = null
    }

    private fun launchRaceAction(errorMessage: String, block: suspend () -> Unit) {
        if (!raceActionApplying.compareAndSet(false, true)) return
        viewModelScope.launch {
            try {
                block()
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                Log.w(TAG, "Falha em ação de escrita do perfil", error)
                raceMessage.value = errorMessage
            } finally {
                raceActionApplying.value = false
            }
        }
    }

    /**
     * A race-event mutation changes the week's guardrails; evaluate through the
     * shared use case and hand the result to the Profile replan card. Failure
     * never crashes the save flow and logs only a structural message.
     */
    private suspend fun reevaluatePlanAfterRaceChange() {
        try {
            val evaluation = evaluateReplan(explicit = false)
            when (evaluation) {
                is EvaluateReplanResult.Unavailable -> planEvaluations.clear()
                else -> planEvaluations.publish(evaluation, explicit = false)
            }
            planEvaluationTick.value += 1
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            Log.w(TAG, "Falha ao reavaliar o plano após alterar a prova", error)
        }
    }

    /** Explicit user confirmation to raise the profile max heart rate. */
    fun confirmMaxHeartRateUpdate() {
        val offer = uiState.value.maxHeartRateOffer ?: return
        launchRaceAction("Não foi possível atualizar a FC máxima agora.") {
            val updated = repository.updateProfile { it.copy(maxHeartRateObserved = offer.observedBpm) }
            if (updated != null) dismissals.value = dismissals.value.copy(maxHeartRateBpm = null)
        }
    }

    /** Keeps the profile max heart rate as is until a higher peak appears. */
    fun dismissMaxHeartRateOffer() {
        val offer = uiState.value.maxHeartRateOffer ?: return
        dismissals.value = dismissals.value.copy(maxHeartRateBpm = offer.observedBpm)
    }

    /** Explicit user confirmation to align the profile resting heart rate. */
    fun confirmRestingHeartRateUpdate() {
        val offer = uiState.value.restingHeartRateOffer ?: return
        launchRaceAction("Não foi possível atualizar a FC de repouso agora.") {
            val updated = repository.updateProfile { it.copy(restingHeartRate = offer.proposedBpm) }
            if (updated != null) dismissals.value = dismissals.value.copy(restingHeartRateBpm = null)
        }
    }

    /** Keeps the profile resting heart rate as is until the average changes. */
    fun dismissRestingHeartRateOffer() {
        val offer = uiState.value.restingHeartRateOffer ?: return
        dismissals.value = dismissals.value.copy(restingHeartRateBpm = offer.proposedBpm)
    }

    private fun raceOutcomeMessage(outcome: RaceEventOutcome, saved: String): String = when (outcome) {
        is RaceEventOutcome.Saved -> saved
        is RaceEventOutcome.Rejected -> outcome.message
        is RaceEventOutcome.ActiveEventExists -> "Já existe uma prova planejada ativa."
        is RaceEventOutcome.ActivityAlreadyLinked -> outcome.message
    }

    /** Reopens the first-run checklist; milestones stay as memory. */
    fun reopenChecklist() {
        tutorialStore.reopenChecklist()
    }

    /** Re-reads the intro version after the replay; a newer version only adds a hint. */
    fun refreshTutorial() {
        tutorialUpdate.value = tutorialStore.isIntroUpdateAvailable()
    }

    /** Re-reads the platform state when the screen resumes, after a sync or permission change. */
    fun refreshHealth() {
        viewModelScope.launch {
            try {
                val snapshot = healthSource.statusAndGrantedPermissions()
                val hasPermissions = snapshot.status == HealthConnectStatus.AVAILABLE &&
                    (healthSource.requiredPermissions - snapshot.grantedPermissions).isEmpty()
                healthAccess.value = HealthAccess(
                    status = snapshot.status,
                    hasPermissions = hasPermissions,
                    lastSyncedAt = syncStore.lastSyncedAt(),
                )
                healthCheckFailed.value = false
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                Log.w(TAG, "Falha ao verificar a Saúde", error)
                healthAccess.value = null
                healthCheckFailed.value = true
            }
        }
    }

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5_000L
        const val TAG = "Profile"
    }
}
