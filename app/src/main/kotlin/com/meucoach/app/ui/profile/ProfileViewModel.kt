package com.meucoach.app.ui.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.meucoach.app.application.UndoRaceAutoCompletion
import com.meucoach.app.application.VolumeReferenceProjection
import com.meucoach.app.firstrun.FirstRunMetricsStore
import com.meucoach.app.firstrun.FirstRunTipIds
import com.meucoach.app.firstrun.FirstRunTipStore
import com.meucoach.app.time.TimeProvider
import com.meucoach.app.ui.tutorial.TutorialStore
import com.meucoach.core.data.health.HealthConnectStatus
import com.meucoach.core.data.health.HealthDailySource
import com.meucoach.core.data.health.HealthSyncStore
import com.meucoach.core.data.repository.ActivityRepository
import com.meucoach.core.data.repository.DailyMetricsRepository
import com.meucoach.core.data.repository.NewRaceEvent
import com.meucoach.core.data.repository.ProfileRepository
import com.meucoach.core.data.repository.RaceEventOutcome
import com.meucoach.core.data.repository.RaceEventRepository
import com.meucoach.core.data.repository.SessionExecutionRepository
import com.meucoach.core.data.repository.TrainingPlanRepository
import com.meucoach.core.domain.calibration.CalibrationCandidateDetector
import com.meucoach.core.domain.cycle.CycleOverviewCalculator
import com.meucoach.core.domain.cycle.CycleOverviewInput
import com.meucoach.core.domain.prescription.CompletedRace
import com.meucoach.core.domain.prescription.RacePlan
import com.meucoach.core.domain.prescription.RecoveryWindow
import com.meucoach.core.domain.profile.MaxHeartRateUpdateOffer
import com.meucoach.core.domain.profile.ProfileSyncCalculator
import com.meucoach.core.domain.profile.RestingHeartRateUpdateOffer
import com.meucoach.core.model.ActivitySummary
import com.meucoach.core.model.AthleteProfile
import com.meucoach.core.model.RaceDistance
import com.meucoach.core.model.RaceEvent
import com.meucoach.core.model.RaceStatus
import com.meucoach.core.model.SessionExecution
import com.meucoach.core.model.Sport
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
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

data class ProfileUiState(
    val isLoading: Boolean = true,
    val profile: AthleteProfile? = null,
    /** Completed intro was seen before the current content version; never blocks. */
    val tutorialUpdateAvailable: Boolean = false,
    val health: ProfileHealthSummary = ProfileHealthSummary(),
    val today: LocalDate? = null,
    val now: Instant? = null,
    val zone: java.time.ZoneId = java.time.ZoneId.systemDefault(),
    val raceEvents: List<RaceEvent> = emptyList(),
    val raceActivities: List<RaceActivityOption> = emptyList(),
    /** Arithmetic reference of the planned goal; null when there is no target time (ADR 0032). */
    val raceProjection: com.meucoach.core.domain.race.RaceTargetProjection? = null,
    /** VDOT/Riegel prediction of the planned race; never a prescription (ADR 0036). */
    val racePrediction: com.meucoach.core.domain.race.RacePredictionResult? = null,
    val raceMessage: String? = null,
    /** Active post-race recovery window, when today is inside it (ADR 0037). */
    val raceRecovery: RaceRecoveryUi? = null,
    /** Read-only race cycle projection (ADR 0072); null while loading or without a profile. */
    val cycleOverview: com.meucoach.core.domain.cycle.CycleOverview? = null,
    /** True when the projection failed unexpectedly; the race card stays authoritative. */
    val cycleOverviewError: Boolean = false,
    /** Offer to raise the profile max heart rate from an imported activity peak (ADR 0089). */
    val maxHeartRateOffer: MaxHeartRateUpdateOffer? = null,
    /** Offer to align the profile resting heart rate with the recent 7-day average (ADR 0089). */
    val restingHeartRateOffer: RestingHeartRateUpdateOffer? = null,
    /** One-time tip armed by the first calibration-eligible run seen here. */
    val showCalibrationHint: Boolean = false,
)

/** Recovery state of the completed race shown in the profile card. */
data class RaceRecoveryUi(val eventId: String, val until: LocalDate)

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
    private val timeProvider: TimeProvider,
    private val tutorialStore: TutorialStore,
    private val firstRunTips: FirstRunTipStore? = null,
) : ViewModel() {
    private data class HealthAccess(
        val status: HealthConnectStatus = HealthConnectStatus.UNAVAILABLE,
        val hasPermissions: Boolean = false,
        val lastSyncedAt: Instant? = null,
    )

    private val access = MutableStateFlow(HealthAccess())
    private val raceMessage = MutableStateFlow<String?>(null)
    private val tutorialUpdate = MutableStateFlow(false)
    private val calibrationHint = MutableStateFlow(false)

    private data class ProfileSyncDismissals(val maxHeartRateBpm: Int? = null, val restingHeartRateBpm: Int? = null)

    private data class ProfileAuxState(
        val events: List<RaceEvent>,
        val summaries: List<ActivitySummary>,
        val executions: List<SessionExecution>,
        val message: String?,
        val tutorialUpdate: Boolean,
        val dismissals: ProfileSyncDismissals,
        val showCalibrationHint: Boolean = false,
    )

    private val dismissals = MutableStateFlow(ProfileSyncDismissals())

    /** Re-reads the persisted plans when the screen resumes or a replan is accepted. */
    private val cycleRefresh = MutableStateFlow(0)
    private val raceInputs = combine(
        raceEventRepository.observeAll(),
        activities.observeActivitySummaries(),
        executions.observeAll(),
    ) { events, summaries, executions -> Triple(events, summaries, executions) }

    val uiState: StateFlow<ProfileUiState> = combine(
        repository.observeProfile(),
        metricsRepository.observeAll(),
        access,
        timeProvider.today,
        combine(
            combine(raceInputs, raceMessage, cycleRefresh, tutorialUpdate, dismissals) {
                    inputs,
                    message,
                    _,
                    update,
                    dismissed,
                ->
                ProfileAuxState(
                    events = inputs.first,
                    summaries = inputs.second,
                    executions = inputs.third,
                    message = message,
                    tutorialUpdate = update,
                    dismissals = dismissed,
                )
            },
            calibrationHint,
        ) { aux, hint -> aux.copy(showCalibrationHint = hint) },
    ) { profile, metrics, access, today, race ->
        val events = race.events
        val summaries = race.summaries
        val zone = profile?.timezone
            ?.let { runCatching { ZoneId.of(it) }.getOrNull() }
            ?: timeProvider.zoneId.value
        val planned = events.firstOrNull { it.status == RaceStatus.PLANNED }
        val raceActivities = if (planned == null) {
            emptyList()
        } else {
            summaries
                .filter { summary ->
                    summary.hasDistance &&
                        (summary.sport == Sport.RUNNING || summary.sport == Sport.TREADMILL) &&
                        summary.startTime.atZone(zone).toLocalDate() == planned.targetDate
                }
                .map { summary ->
                    val sport = if (summary.sport == Sport.TREADMILL) "Esteira" else "Corrida"
                    RaceActivityOption(
                        id = summary.id,
                        title = "$sport · ${String.format(
                            java.util.Locale.forLanguageTag("pt-BR"),
                            "%.1f",
                            summary.distance.kilometers,
                        )} km",
                        subtitle = summary.startTime.atZone(zone).toLocalTime().toString(),
                    )
                }
        }
        val currentWeekStart = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val currentPlan = planRepository.getWeek(currentWeekStart)
        val nextWeekPlan = planRepository.getWeek(currentWeekStart.plusWeeks(1))
        val recentWeeks = planRepository.getWeeks((1L..4L).map { currentWeekStart.minusWeeks(it) })
        val cycleRace = planned?.let(RacePlan::from)
            ?: RacePlan.from(profile?.goal)?.takeIf { events.isEmpty() }
        val cycleReferences = if (profile == null || cycleRace == null) {
            emptyList()
        } else {
            VolumeReferenceProjection.build(
                plans = recentWeeks + listOfNotNull(currentPlan),
                activities = summaries,
                zoneId = zone,
                executions = race.executions,
                anchorWeekStart = currentWeekStart,
            ).references
        }
        val cycleResult = profile?.let { athlete ->
            runCatching {
                CycleOverviewCalculator.calculate(
                    CycleOverviewInput(
                        today = today,
                        experience = athlete.experience,
                        race = cycleRace,
                        raceUpdatedOn = planned?.updatedAt?.atZone(zone)?.toLocalDate(),
                        currentPlan = currentPlan,
                        nextWeekPlan = nextWeekPlan,
                        references = cycleReferences,
                        recovery = RecoveryWindow.active(
                            events.mapNotNull(CompletedRace::from),
                            today,
                        ),
                    ),
                )
            }
        }
        ProfileUiState(
            isLoading = false,
            profile = profile,
            tutorialUpdateAvailable = race.tutorialUpdate,
            health = ProfileHealthSummary(
                status = access.status,
                hasPermissions = access.hasPermissions,
                storedDays = metrics.size,
                latestMetricDate = metrics.lastOrNull()?.date,
                lastSyncedAt = access.lastSyncedAt,
            ),
            today = today,
            now = timeProvider.now(),
            zone = zone,
            raceEvents = events,
            raceActivities = raceActivities,
            raceProjection = planned?.let {
                com.meucoach.core.domain.race.RaceTargetProjector.project(it.distance, it.targetTimeSec)
            },
            racePrediction = planned?.let { event ->
                profile?.let {
                    com.meucoach.core.domain.race.RaceTimePredictor.predict(it, event.distance, today)
                }
            },
            raceMessage = race.message,
            raceRecovery = RecoveryWindow.active(events.mapNotNull(CompletedRace::from), today)
                ?.let {
                    RaceRecoveryUi(
                        eventId = it.race.eventId,
                        until = it.race.raceDate.plusDays(it.totalDays.toLong()),
                    )
                },
            cycleOverview = cycleResult?.getOrNull(),
            cycleOverviewError = cycleResult?.isFailure == true,
            maxHeartRateOffer = profile?.let { athlete ->
                ProfileSyncCalculator.maxHeartRateUpdate(athlete, summaries)
                    ?.takeIf { it.observedBpm != race.dismissals.maxHeartRateBpm }
            },
            restingHeartRateOffer = profile?.let { athlete ->
                ProfileSyncCalculator.restingHeartRateUpdate(athlete, metrics, today)
                    ?.takeIf { it.proposedBpm != race.dismissals.restingHeartRateBpm }
            },
            showCalibrationHint = race.showCalibrationHint,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = ProfileUiState(),
    )

    init {
        refreshHealth()
        refreshTutorial()
        observeCalibrationHint()
    }

    /**
     * The first summary that the canonical calibration detector accepts (full
     * samples, sustained effort) arms the one-time hint shown in the
     * calibration section; summaries only pre-filter by duration/date so the
     * detector stays the single eligibility rule.
     */
    private fun observeCalibrationHint() {
        viewModelScope.launch {
            activities.observeActivitySummaries().collect { summaries ->
                calibrationHint.value =
                    runCatching { computeCalibrationHint(summaries) }.getOrDefault(false)
            }
        }
    }

    private suspend fun computeCalibrationHint(summaries: List<ActivitySummary>): Boolean {
        val tips = firstRunTips ?: return false
        val athlete = repository.getProfile() ?: return false
        if (athlete.vdot != null || athlete.lactateThresholdHeartRate != null ||
            athlete.thresholdPace != null
        ) {
            return false
        }
        val today = timeProvider.currentDate()
        val zone = timeProvider.zoneId.value
        val candidates = summaries.filter { summary ->
            val date = summary.startTime.atZone(zone).toLocalDate()
            summary.durationSec in
                CalibrationCandidateDetector.MIN_DURATION_SEC..CalibrationCandidateDetector.MAX_DURATION_SEC &&
                !date.isAfter(today) &&
                ChronoUnit.DAYS.between(date, today) <= CalibrationCandidateDetector.RECENT_DAYS
        }
        var eligible = false
        for (summary in candidates) {
            if (!eligible) {
                val stored = activities.openActivity(summary.id)
                eligible = stored != null &&
                    CalibrationCandidateDetector.detect(stored.imported, stored.localDate, today) != null
            }
        }
        if (eligible) {
            runCatching { tips.markPending(FirstRunTipIds.CALIBRATION_HINT) }
        }
        return eligible && tips.isDue(FirstRunTipIds.CALIBRATION_HINT)
    }

    /** Creates the active event or edits it when one is already planned. */
    fun saveRaceEvent(distance: RaceDistance, targetDate: LocalDate, targetTimeSec: Int?) {
        viewModelScope.launch {
            val planned = uiState.value.raceEvents.firstOrNull { it.status == RaceStatus.PLANNED }
            val request = NewRaceEvent(distance, targetDate, targetTimeSec)
            val outcome = if (planned == null) {
                raceEventRepository.create(request)
            } else {
                raceEventRepository.update(planned.id, request)
            }
            raceMessage.value = raceOutcomeMessage(outcome, saved = "Prova salva.")
        }
    }

    /** Completion is always explicit; the activity is optional and never inferred. */
    fun completeRaceEvent(activityId: String?) {
        viewModelScope.launch {
            val planned = uiState.value.raceEvents.firstOrNull { it.status == RaceStatus.PLANNED } ?: return@launch
            raceMessage.value = raceOutcomeMessage(
                raceEventRepository.complete(planned.id, activityId),
                saved = "Prova concluída.",
            )
        }
    }

    fun cancelRaceEvent() {
        viewModelScope.launch {
            val planned = uiState.value.raceEvents.firstOrNull { it.status == RaceStatus.PLANNED } ?: return@launch
            raceMessage.value = raceOutcomeMessage(raceEventRepository.cancel(planned.id), saved = "Prova cancelada.")
        }
    }

    fun noShowRaceEvent() {
        viewModelScope.launch {
            val planned = uiState.value.raceEvents.firstOrNull { it.status == RaceStatus.PLANNED } ?: return@launch
            raceMessage.value = raceOutcomeMessage(
                raceEventRepository.noShow(planned.id),
                saved = "Registrado que você não compareceu.",
            )
        }
    }

    /** Reverts only an inferred completion and records the refusal (ADR 0032/D3). */
    fun undoAutoCompletedRace(eventId: String) {
        viewModelScope.launch {
            raceMessage.value = raceOutcomeMessage(
                undoRaceAutoCompletion(eventId),
                saved = "Conclusão automática desfeita. A prova voltou para planejada.",
            )
        }
    }

    fun consumeRaceMessage() {
        raceMessage.value = null
    }

    /** Explicit user confirmation to raise the profile max heart rate. */
    fun confirmMaxHeartRateUpdate() {
        val offer = uiState.value.maxHeartRateOffer ?: return
        viewModelScope.launch {
            val current = repository.getProfile() ?: return@launch
            repository.saveProfile(current.copy(maxHeartRateObserved = offer.observedBpm))
            dismissals.value = dismissals.value.copy(maxHeartRateBpm = null)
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
        viewModelScope.launch {
            val current = repository.getProfile() ?: return@launch
            repository.saveProfile(current.copy(restingHeartRate = offer.proposedBpm))
            dismissals.value = dismissals.value.copy(restingHeartRateBpm = null)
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
        cycleRefresh.value += 1
        viewModelScope.launch {
            val status = healthSource.status()
            val hasPermissions = status == HealthConnectStatus.AVAILABLE &&
                (healthSource.requiredPermissions - healthSource.grantedPermissions()).isEmpty()
            access.value = HealthAccess(
                status = status,
                hasPermissions = hasPermissions,
                lastSyncedAt = syncStore.lastSyncedAt(),
            )
        }
    }

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}
