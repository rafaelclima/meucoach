package com.meucoach.app.ui.tutorial

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.meucoach.app.application.PersistedTrainingSignals
import com.meucoach.app.application.TrainingSignalSource
import com.meucoach.app.application.readinessResult
import com.meucoach.app.application.todayState
import com.meucoach.app.firstrun.FirstRunMetricsStore
import com.meucoach.app.health.HealthSyncCoordinator
import com.meucoach.app.health.HealthSyncGate
import com.meucoach.app.time.TimeProvider
import com.meucoach.app.time.weekStart
import com.meucoach.app.ui.common.readinessLabel
import com.meucoach.app.ui.profile.availabilityLabel
import com.meucoach.app.ui.profile.goalLabel
import com.meucoach.app.ui.today.WorkoutUi
import com.meucoach.core.data.health.HealthConnectStatus
import com.meucoach.core.data.health.HealthDailySource
import com.meucoach.core.data.repository.DailyPrescriptionRepository
import com.meucoach.core.data.repository.ProfileRepository
import com.meucoach.core.data.repository.RaceEventRepository
import com.meucoach.core.data.repository.TrainingPlanRepository
import com.meucoach.core.domain.prescription.DailyPrescription
import com.meucoach.core.domain.prescription.WeeklyPlan
import com.meucoach.core.domain.prescription.WorkoutType
import com.meucoach.core.domain.prescription.isStartToRun
import com.meucoach.core.domain.today.TodayDecision
import com.meucoach.core.domain.today.TodayDecisionResolver
import com.meucoach.core.model.AthleteProfile
import com.meucoach.core.model.DataConfidence
import com.meucoach.core.model.RaceEvent
import com.meucoach.core.model.ReadinessLevel
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale
import javax.inject.Inject

data class TutorialSessionPreview(
    val dayLabel: String,
    val title: String,
    val durationMin: Int?,
    val type: WorkoutType,
)

data class TutorialPlanPreview(
    val sessions: List<TutorialSessionPreview>,
    val weeklyMinutes: Int,
    val qualityCount: Int,
)

data class TutorialWorkoutPreview(val title: String, val zone: String, val durationMin: Int?, val rationale: String)

data class TutorialReadinessPreview(
    val score: Int,
    val level: ReadinessLevel,
    val label: String,
    val confidence: DataConfidence,
)

/** Pager pages of the v4 tour: plan, how it decides, tab map, who decides, first action. */
const val TOUR_PAGE_COUNT = 5

/** Guided stops over the real Hoje after the pager: readiness, workout, plan, tabs. */
const val TOUR_SPOTLIGHT_COUNT = 4

enum class TourSpotlightState { NOT_SHOWN, RUNNING, DONE, SKIPPED }

data class TutorialUiState(
    val seen: Boolean = false,
    /** Derived back-compat view of [scene] (1-based) kept for existing callers/tests. */
    val step: Int = 1,
    /** 0-based pager index into the v4 tour, restored from [TutorialStore]. */
    val scene: Int = 0,
    val isStartToRun: Boolean = false,
    val spotlightState: TourSpotlightState = TourSpotlightState.NOT_SHOWN,
    /** Current guided stop (0-based) while [spotlightState] is RUNNING; null otherwise. */
    val spotlightStep: Int? = null,
    /** True while the Health sync gate has not settled (Idle/Syncing). */
    val isSyncingData: Boolean = false,
    val isLoading: Boolean = true,
    val name: String? = null,
    val goalLabel: String? = null,
    val availabilityLabel: String? = null,
    val planPreview: TutorialPlanPreview? = null,
    val workoutPreview: TutorialWorkoutPreview? = null,
    val readinessPreview: TutorialReadinessPreview? = null,
    val hasCheckedInToday: Boolean = false,
    val healthConnected: Boolean = false,
    val hasActivities: Boolean = false,
    /** A stored race event owns today: the week is context, there is no training preview. */
    val isCompetitionDay: Boolean = false,
    val error: String? = null,
)

/**
 * Read-only view of the first-run intro (BV-01).
 *
 * The tutorial never generates or persists a week, prescription, session or
 * profile: it renders the stored week and the persisted day decision owned by
 * the Hoje path. While the sync gate is open and nothing is stored, it stays
 * loading instead of inventing a second decision.
 */
@Suppress("LongParameterList")
@HiltViewModel
class TutorialViewModel @Inject constructor(
    private val store: TutorialStore,
    private val metrics: FirstRunMetricsStore,
    private val profileRepository: ProfileRepository,
    private val planRepository: TrainingPlanRepository,
    private val prescriptionRepository: DailyPrescriptionRepository,
    private val raceEventRepository: RaceEventRepository,
    private val signalSource: TrainingSignalSource,
    private val healthSource: HealthDailySource,
    private val timeProvider: TimeProvider,
    private val healthSyncCoordinator: HealthSyncCoordinator,
) : ViewModel() {
    private val _uiState = MutableStateFlow(
        TutorialUiState(
            seen = store.isIntroDone(),
            scene = store.tourLastScene().coerceIn(0, TOUR_PAGE_COUNT - 1),
            step = store.tourLastScene().coerceIn(0, TOUR_PAGE_COUNT - 1) + 1,
        ),
    )
    val uiState: StateFlow<TutorialUiState> = _uiState.asStateFlow()

    init {
        if (!store.isIntroDone()) metrics.markTutorialStarted()
        metrics.markTourVersionReached(TutorialStore.CURRENT_INTRO_VERSION)
        observeDay()
        refreshHealth()
    }

    fun markSeen() {
        store.markIntroDone()
        metrics.markTutorialCompleted()
        metrics.markTourVersionReached(TutorialStore.CURRENT_INTRO_VERSION)
        // Finishing the pager hands over to the guided stops on the real
        // Hoje, but only on a settled day with a stored plan and decision.
        if (_uiState.value.isSpotlightEligible()) {
            store.setSpotlightStep(0)
            _uiState.update {
                it.copy(
                    seen = true,
                    scene = 0,
                    step = 1,
                    spotlightState = TourSpotlightState.RUNNING,
                    spotlightStep = 0,
                )
            }
        } else {
            store.setSpotlightStep(null)
            _uiState.update { it.copy(seen = true, scene = 0, step = 1) }
        }
    }

    fun markSkipped() {
        metrics.markTourSkippedAtScene(_uiState.value.scene)
        store.markIntroDone()
        metrics.markTutorialSkipped()
        metrics.markTourVersionReached(TutorialStore.CURRENT_INTRO_VERSION)
        _uiState.update {
            it.copy(
                seen = true,
                scene = 0,
                step = 1,
                spotlightState = TourSpotlightState.SKIPPED,
                spotlightStep = null,
            )
        }
    }

    /**
     * Moves to the next guided stop, or completes the run after the last one.
     * [expectedStep] guards the anchor-missing auto-advance against a stop the
     * user already left by tapping "Entendi".
     */
    fun advanceSpotlight(expectedStep: Int? = null) {
        val current = _uiState.value
        if (current.spotlightState != TourSpotlightState.RUNNING) return
        val step = current.spotlightStep ?: return
        if (expectedStep != null && expectedStep != step) return
        val next = step + 1
        if (next >= TOUR_SPOTLIGHT_COUNT) {
            completeSpotlights()
        } else {
            store.setSpotlightStep(next)
            _uiState.update { it.copy(spotlightStep = next) }
        }
    }

    /** "Pular tudo" on a callout: records seen and the stop where the user bailed. */
    fun skipSpotlights() {
        val current = _uiState.value
        if (current.spotlightState == TourSpotlightState.RUNNING) {
            metrics.markSpotlightSkippedAt(current.spotlightStep ?: 0)
        }
        store.setSpotlightStep(null)
        store.markIntroDone()
        metrics.markTourVersionReached(TutorialStore.CURRENT_INTRO_VERSION)
        _uiState.update {
            it.copy(seen = true, spotlightState = TourSpotlightState.SKIPPED, spotlightStep = null)
        }
    }

    private fun completeSpotlights() {
        metrics.markSpotlightCompleted()
        store.setSpotlightStep(null)
        _uiState.update {
            it.copy(spotlightState = TourSpotlightState.DONE, spotlightStep = null)
        }
    }

    /**
     * A settled Hoje with a stored plan and day decision is the only surface
     * the guided stops may anchor to: no plan, a race day, an open sync gate
     * or an unsettled decision suppress the whole layer silently.
     */
    private fun TutorialUiState.isSpotlightEligible(): Boolean =
        !isLoading && error == null && planPreview != null && workoutPreview != null &&
            !isCompetitionDay && !isSyncingData

    /**
     * Reconciles the rendered day with a persisted guided run: resumes at the
     * saved stop once the day settles, and hides (without losing) the run
     * while the day is not eligible.
     */
    private fun TutorialUiState.syncedWithSpotlights(): TutorialUiState {
        val persisted = store.spotlightStep()
        return when {
            seen && isSpotlightEligible() && persisted != null -> copy(
                spotlightState = TourSpotlightState.RUNNING,
                spotlightStep = persisted.coerceIn(0, TOUR_SPOTLIGHT_COUNT - 1),
            )

            !isSpotlightEligible() && spotlightState == TourSpotlightState.RUNNING -> copy(
                spotlightState = TourSpotlightState.NOT_SHOWN,
                spotlightStep = persisted,
            )

            else -> this
        }
    }

    fun onSceneChanged(scene: Int) {
        val clamped = scene.coerceIn(0, TOUR_PAGE_COUNT - 1)
        store.setTourLastScene(clamped)
        metrics.markTutorialStep(clamped + 1)
        metrics.markTourVersionReached(TutorialStore.CURRENT_INTRO_VERSION)
        _uiState.update { it.copy(scene = clamped, step = clamped + 1) }
    }

    fun onStepChanged(step: Int) {
        onSceneChanged(step - 1)
    }

    fun retry() {
        _uiState.update { it.copy(error = null) }
        refreshHealth()
    }

    private fun refreshHealth() {
        viewModelScope.launch {
            val connected = runCatching {
                val snapshot = healthSource.statusAndGrantedPermissions()
                snapshot.status == HealthConnectStatus.AVAILABLE &&
                    snapshot.grantedPermissions.containsAll(healthSource.requiredPermissions)
            }.getOrDefault(false)
            _uiState.update { it.copy(healthConnected = connected) }
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun observeDay() {
        viewModelScope.launch {
            timeProvider.today.flatMapLatest { today ->
                val weekStart = today.weekStart()
                combine(
                    profileRepository.observeProfile(),
                    signalSource.observeSignals(),
                    planRepository.observeWeek(weekStart),
                    prescriptionRepository.observeLatest(today),
                    raceEventRepository.observeAll(),
                ) { profile, signals, plan, prescription, events ->
                    DayData(
                        today = today,
                        profile = profile,
                        signals = signals,
                        plan = plan,
                        prescription = prescription,
                        events = events,
                    )
                }.combine(healthSyncCoordinator.gate) { data, gate ->
                    DaySnapshot(
                        today = data.today,
                        profile = data.profile,
                        signals = data.signals,
                        plan = data.plan,
                        prescription = data.prescription,
                        events = data.events,
                        gate = gate,
                    )
                }
            }.collect(::render)
        }
    }

    private fun render(snapshot: DaySnapshot) {
        val profile = snapshot.profile
        if (profile == null) {
            _uiState.update {
                it.copy(
                    isLoading = false,
                    error = "Perfil não encontrado.",
                    isSyncingData = snapshot.gate is HealthSyncGate.Idle ||
                        snapshot.gate is HealthSyncGate.Syncing,
                ).syncedWithSpotlights()
            }
            return
        }
        val plan = snapshot.plan
        if (plan == null) {
            renderWithoutPlan(snapshot, profile)
            return
        }
        // Same inputs the production day saw: a stored event wins and the
        // persisted prescription is the training branch. Nothing is resolved
        // or written here.
        val isCompetitionDay = snapshot.events.any { it.targetDate == snapshot.today }
        val event = snapshot.events.firstOrNull { it.targetDate == snapshot.today }
        val decision = TodayDecisionResolver.resolve(snapshot.today, event, snapshot.prescription)
        if (decision == null) {
            _uiState.update {
                it.withLabels(profile, snapshot)
                    .copy(
                        isLoading = true,
                        error = null,
                        planPreview = plan.toPreview(),
                        workoutPreview = null,
                        readinessPreview = null,
                        isCompetitionDay = isCompetitionDay,
                        isStartToRun = plan.isStartToRun,
                        isSyncingData = snapshot.gate is HealthSyncGate.Idle ||
                            snapshot.gate is HealthSyncGate.Syncing,
                    )
                    .syncedWithSpotlights()
            }
            return
        }
        val training = decision as? TodayDecision.Training
        val todayUi = todayState(
            checkIn = snapshot.signals.checkInOn(snapshot.today),
            metrics = snapshot.signals.metrics,
            profile = profile,
            activities = snapshot.signals.activities,
            today = snapshot.today,
            now = timeProvider.now().atZone(timeProvider.zoneId.value).toLocalTime(),
            plan = plan,
            prescription = training?.prescription,
            decision = decision,
            eventDates = snapshot.events.map { it.targetDate }.toSet(),
            isSyncingData = snapshot.gate is HealthSyncGate.Idle || snapshot.gate is HealthSyncGate.Syncing,
        )
        _uiState.update {
            it.withLabels(profile, snapshot).copy(
                isLoading = false,
                planPreview = plan.toPreview(),
                // On a race day there is no training prescription to preview.
                workoutPreview = training?.let { todayUi.workout.workout.toPreview() },
                readinessPreview = TutorialReadinessPreview(
                    score = todayUi.readiness.score,
                    level = todayUi.readiness.level,
                    label = readinessLabel(todayUi.readiness.level),
                    confidence = todayUi.readiness.confidence,
                ),
                isCompetitionDay = isCompetitionDay,
                isStartToRun = plan.isStartToRun,
                isSyncingData = snapshot.gate is HealthSyncGate.Idle ||
                    snapshot.gate is HealthSyncGate.Syncing,
                error = null,
            ).syncedWithSpotlights()
        }
    }

    private fun renderWithoutPlan(snapshot: DaySnapshot, profile: AthleteProfile) {
        if (snapshot.gate is HealthSyncGate.Idle || snapshot.gate is HealthSyncGate.Syncing) {
            _uiState.update {
                it.withLabels(profile, snapshot).copy(
                    isLoading = true,
                    error = null,
                    planPreview = null,
                    workoutPreview = null,
                    readinessPreview = null,
                    isCompetitionDay = false,
                    isStartToRun = false,
                    isSyncingData = true,
                ).syncedWithSpotlights()
            }
            return
        }
        // Settled gate and nothing stored: an honest empty week. Readiness
        // still comes from the persisted signals; no session is invented.
        val readiness = readinessResult(
            snapshot.signals.checkInOn(snapshot.today),
            snapshot.signals.metrics,
            snapshot.today,
        )
        _uiState.update {
            it.withLabels(profile, snapshot).copy(
                isLoading = false,
                planPreview = null,
                workoutPreview = null,
                readinessPreview = TutorialReadinessPreview(
                    score = readiness.score,
                    level = readiness.level,
                    label = readinessLabel(readiness.level),
                    confidence = readiness.confidence,
                ),
                isCompetitionDay = false,
                isStartToRun = false,
                isSyncingData = snapshot.gate is HealthSyncGate.Idle ||
                    snapshot.gate is HealthSyncGate.Syncing,
                error = null,
            ).syncedWithSpotlights()
        }
    }

    private fun TutorialUiState.withLabels(profile: AthleteProfile, snapshot: DaySnapshot): TutorialUiState = copy(
        name = profile.name,
        goalLabel = goalLabel(profile),
        availabilityLabel = availabilityLabel(profile),
        hasCheckedInToday = snapshot.signals.checkInOn(snapshot.today) != null,
        hasActivities = snapshot.signals.activities.isNotEmpty(),
    )

    private data class DayData(
        val today: LocalDate,
        val profile: AthleteProfile?,
        val signals: PersistedTrainingSignals,
        val plan: WeeklyPlan?,
        val prescription: DailyPrescription?,
        val events: List<RaceEvent>,
    )

    private data class DaySnapshot(
        val today: LocalDate,
        val profile: AthleteProfile?,
        val signals: PersistedTrainingSignals,
        val plan: WeeklyPlan?,
        val prescription: DailyPrescription?,
        val events: List<RaceEvent>,
        val gate: HealthSyncGate,
    )
}

private val PT_BR: Locale = Locale.forLanguageTag("pt-BR")

private fun WeeklyPlan.toPreview(): TutorialPlanPreview = TutorialPlanPreview(
    sessions = sessions
        .sortedBy { it.date }
        .map { session ->
            TutorialSessionPreview(
                dayLabel = session.date.dayOfWeek
                    .getDisplayName(TextStyle.SHORT, PT_BR)
                    .trimEnd('.'),
                title = session.title,
                durationMin = session.durationMin,
                type = session.type,
            )
        },
    weeklyMinutes = weeklyMinutes,
    qualityCount = qualityCount,
)

private fun WorkoutUi.toPreview(): TutorialWorkoutPreview = TutorialWorkoutPreview(
    title = title,
    zone = zone,
    durationMin = duration.toIntOrNull(),
    rationale = rationale,
)
