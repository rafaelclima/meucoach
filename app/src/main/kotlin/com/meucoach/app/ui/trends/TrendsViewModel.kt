package com.meucoach.app.ui.trends

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.meucoach.app.application.PersistedTrainingSignals
import com.meucoach.app.application.TrainingSignalSource
import com.meucoach.app.application.WeeklyReviewAssembler
import com.meucoach.app.time.TimeProvider
import com.meucoach.app.time.weekStart
import com.meucoach.core.data.repository.ActivityRepository
import com.meucoach.core.data.repository.ProfileRepository
import com.meucoach.core.data.repository.RaceEventRepository
import com.meucoach.core.data.repository.TrainingPlanRepository
import com.meucoach.core.domain.load.LoadSnapshot
import com.meucoach.core.domain.prescription.PlanCompletion
import com.meucoach.core.domain.prescription.PlanCompletionCalculator
import com.meucoach.core.domain.prescription.WeeklyPlan
import com.meucoach.core.domain.readiness.ReadinessHistoryCalculator
import com.meucoach.core.domain.readiness.ReadinessHistoryDay
import com.meucoach.core.domain.review.WeeklyReview
import com.meucoach.core.domain.trends.ActivityTrends
import com.meucoach.core.domain.trends.ActivityTrendsCalculator
import com.meucoach.core.domain.trends.IntensityDistribution
import com.meucoach.core.domain.trends.IntensityDistributionCalculator
import com.meucoach.core.domain.trends.IntensitySession
import com.meucoach.core.model.ActivitySummary
import com.meucoach.core.model.AthleteProfile
import com.meucoach.core.model.RaceEvent
import com.meucoach.core.model.Sport
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject

/** User-facing trends load failure; never includes a technical cause or payload. */
private const val TRENDS_LOAD_ERROR_MESSAGE = "Não foi possível carregar suas tendências. Tente de novo."

enum class TrendsPeriod(val weeks: Int, val consistencyDays: Int, val label: String) {
    WEEKS_6(weeks = 6, consistencyDays = 42, label = "6 sem"),
    WEEKS_12(weeks = 12, consistencyDays = 84, label = "12 sem"),
    WEEKS_26(weeks = 26, consistencyDays = 182, label = "26 sem"),
}

data class TrendsUiState(
    val isLoading: Boolean = true,
    val profile: AthleteProfile? = null,
    val snapshot: LoadSnapshot? = null,
    val activityTrends: ActivityTrends? = null,
    val intensity: IntensityDistribution? = null,
    val planCompletion: PlanCompletion? = null,
    val weeklyReview: WeeklyReview? = null,
    /** Current week's plan, shown as "next week" after the closed-week review. */
    val currentWeekPlan: WeeklyPlan? = null,
    val period: TrendsPeriod = TrendsPeriod.WEEKS_6,
    /** Last 14 days of readiness, oldest first; days without scorable data are omitted. */
    val readinessHistory: List<ReadinessHistoryDay> = emptyList(),
    /** User-facing load failure; null while the last good state is current. */
    val errorMessage: String? = null,
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class TrendsViewModel @Inject constructor(
    private val profileRepository: ProfileRepository,
    private val activityRepository: ActivityRepository,
    private val planRepository: TrainingPlanRepository,
    private val raceEventRepository: RaceEventRepository,
    private val signalSource: TrainingSignalSource,
    private val timeProvider: TimeProvider,
    private val weeklyReviewAssembler: WeeklyReviewAssembler,
) : ViewModel() {
    private val trendsCalculator = ActivityTrendsCalculator()
    private val intensityCalculator = IntensityDistributionCalculator()
    private val planCompletionCalculator = PlanCompletionCalculator()
    private val readinessHistoryCalculator = ReadinessHistoryCalculator()
    private val selectedPeriod = MutableStateFlow(TrendsPeriod.WEEKS_6)
    private val retryTick = MutableStateFlow(0)

    /** Last good uiState; the catch below sits before the stateIn so it is kept on failure. */
    @Volatile
    private var lastGoodUiState: TrendsUiState? = null

    private val profileFlow = profileRepository.observeProfile().distinctUntilChanged()

    /**
     * Heavy base: only profile, persisted signals, day and zone drive the load
     * snapshot and the decoded intensity samples. Plan or race changes never
     * re-enter this stage, so sample blobs are not decoded again.
     */
    private val baseState: Flow<BaseState> = combine(
        profileFlow,
        signalSource.observeSignals(),
        timeProvider.today,
        timeProvider.zoneId,
    ) { profile, persisted, today, zone ->
        BaseInputs(profile = profile, persisted = persisted, today = today, zone = zone)
    }
        .mapLatest { inputs ->
            val profile = inputs.profile
            if (profile == null) {
                BaseState(
                    profile = null,
                    persisted = null,
                    today = inputs.today,
                    zone = inputs.zone,
                    snapshot = null,
                    intensity = null,
                    readinessHistory = emptyList(),
                )
            } else {
                withContext(Dispatchers.Default) {
                    val snapshot = signalSource.snapshot(
                        persisted = inputs.persisted,
                        profile = profile,
                        today = inputs.today,
                        checkedAt = timeProvider.now(),
                    ).load
                    val intensity = intensityDistribution(
                        profile = profile,
                        summaries = inputs.persisted.activities,
                        today = inputs.today,
                        zone = inputs.zone,
                    )
                    val readinessHistory = readinessHistoryCalculator.calculate(
                        checkIns = inputs.persisted.checkIns,
                        metrics = inputs.persisted.metrics,
                        today = inputs.today,
                        days = READINESS_HISTORY_DAYS,
                    )
                    BaseState(
                        profile = profile,
                        persisted = inputs.persisted,
                        today = inputs.today,
                        zone = inputs.zone,
                        snapshot = snapshot,
                        intensity = intensity,
                        readinessHistory = readinessHistory,
                    )
                }
            }
        }
        .distinctUntilChanged()

    /** Plans/races stage; withheld while there is no profile. */
    private val plansState: Flow<PlansState> = combine(
        timeProvider.today,
        profileFlow.map { it != null }.distinctUntilChanged(),
    ) { today, hasProfile -> today to hasProfile }
        .distinctUntilChanged()
        .flatMapLatest { (today, hasProfile) ->
            val currentMonday = today.weekStart()
            val weekStarts = planWeekStarts(currentMonday)
            if (!hasProfile) {
                flowOf(
                    PlansState(
                        today = today,
                        hasProfile = false,
                        currentMonday = currentMonday,
                        weekStarts = weekStarts,
                        plans = emptyList(),
                        races = emptyList(),
                    ),
                )
            } else {
                combine(
                    planRepository.observeWeeks(weekStarts).distinctUntilChanged(),
                    raceEventRepository.observeAll().distinctUntilChanged(),
                ) { plans, races ->
                    PlansState(
                        today = today,
                        hasProfile = true,
                        currentMonday = currentMonday,
                        weekStarts = weekStarts,
                        plans = plans,
                        races = races,
                    )
                }
            }
        }
        .distinctUntilChanged()

    /** Completion and the closed-week review: depends on plans/races, not on period. */
    private val coreState: Flow<TrendsCore> = combine(
        baseState,
        plansState,
    ) { base, plans ->
        if (base.today != plans.today || (base.profile != null) != plans.hasProfile) {
            null
        } else {
            buildCore(base, plans)
        }
    }
        .filterNotNull()
        .distinctUntilChanged()

    private val trendsPipeline: Flow<TrendsUiState> = combine(
        coreState,
        selectedPeriod,
    ) { core, period -> core to period }
        .mapLatest { (core, period) ->
            val profile = core.profile
            val persisted = core.persisted
            if (profile == null || persisted == null) {
                TrendsUiState(
                    isLoading = false,
                    profile = null,
                    period = period,
                    readinessHistory = core.readinessHistory,
                )
            } else {
                val activityTrends = withContext(Dispatchers.Default) {
                    trendsCalculator.calculate(
                        activities = persisted.activities,
                        today = core.today,
                        zoneId = core.zone,
                        weeks = period.weeks,
                        consistencyDays = period.consistencyDays,
                    )
                }
                TrendsUiState(
                    isLoading = false,
                    profile = profile,
                    snapshot = core.snapshot,
                    activityTrends = activityTrends,
                    intensity = core.intensity,
                    planCompletion = core.planCompletion,
                    weeklyReview = core.weeklyReview,
                    currentWeekPlan = core.currentWeekPlan,
                    period = period,
                    readinessHistory = core.readinessHistory,
                )
            }
        }
        .distinctUntilChanged()

    /**
     * One trends attempt per [retryTick]: the catch lives inside each attempt
     * so a Room/transform failure emits the last good trends state (or an empty
     * error state) with non-technical copy and ends only that attempt; [retry]
     * recollects the cold pipeline through flatMapLatest.
     */
    val uiState: StateFlow<TrendsUiState> = retryTick
        .flatMapLatest {
            trendsPipeline
                .onEach { good -> lastGoodUiState = good }
                .catch { emit(loadErrorState(lastGoodUiState)) }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = TrendsUiState(),
        )

    fun selectPeriod(period: TrendsPeriod) {
        if (selectedPeriod.value == period) return
        selectedPeriod.value = period
    }

    /** Re-runs the trends pipeline after a load failure; a successful attempt clears the error copy. */
    fun retry() {
        retryTick.update { it + 1 }
    }

    private fun loadErrorState(lastGood: TrendsUiState?): TrendsUiState =
        (lastGood ?: TrendsUiState(isLoading = false, period = selectedPeriod.value))
            .copy(errorMessage = TRENDS_LOAD_ERROR_MESSAGE)

    private suspend fun buildCore(base: BaseState, plans: PlansState): TrendsCore {
        val profile = base.profile
        val persisted = base.persisted
        if (profile == null || persisted == null) {
            return TrendsCore(
                profile = null,
                persisted = null,
                today = base.today,
                zone = base.zone,
                snapshot = null,
                intensity = null,
                readinessHistory = emptyList(),
                planCompletion = null,
                weeklyReview = null,
                currentWeekPlan = null,
            )
        }
        return withContext(Dispatchers.Default) {
            // Event days never count as planned/missed sessions, in any state.
            val excludedDates = plans.races
                .filter { it.targetDate in plans.weekStarts.first()..plans.currentMonday.plusDays(6) }
                .map { it.targetDate }
                .toSet()
            val completion = planCompletionCalculator.calculate(
                plans = plans.plans,
                today = base.today,
                weeks = PLAN_COMPLETION_WEEKS,
                excludedDates = excludedDates,
            )
            // The review always covers the last closed week: a partial week would
            // turn a progress snapshot into an adherence judgement (no guilt).
            val reviewWeekStart = plans.currentMonday.minusWeeks(1)
            val weeklyReview = weeklyReviewAssembler.assemble(
                weekStart = reviewWeekStart,
                today = base.today,
                zone = base.zone,
                persisted = persisted,
                plan = plans.plans.firstOrNull { it.weekStart == reviewWeekStart },
                completionWeek = completion.weeks.firstOrNull { it.weekStart == reviewWeekStart },
                intensity = base.intensity,
                excludedDates = excludedDates,
            )
            TrendsCore(
                profile = profile,
                persisted = persisted,
                today = base.today,
                zone = base.zone,
                snapshot = base.snapshot,
                intensity = base.intensity,
                readinessHistory = base.readinessHistory,
                planCompletion = completion,
                weeklyReview = weeklyReview,
                currentWeekPlan = plans.plans.firstOrNull { it.weekStart == plans.currentMonday },
            )
        }
    }

    private suspend fun intensityDistribution(
        profile: AthleteProfile,
        summaries: List<ActivitySummary>,
        today: LocalDate,
        zone: ZoneId,
    ): IntensityDistribution? {
        val lthrBpm = profile.lactateThresholdHeartRate ?: return null
        val start = today.minusDays(INTENSITY_WINDOW_DAYS - 1L)
        val runs = summaries
            .filter { it.sport == Sport.RUNNING || it.sport == Sport.TREADMILL }
            .mapNotNull { summary ->
                val date = summary.startTime.atZone(zone).toLocalDate()
                if (date.isBefore(start) || date.isAfter(today)) {
                    null
                } else {
                    summary.id to date
                }
            }
        if (runs.isEmpty()) return null
        val samplesById = activityRepository.openSamples(runs.map { it.first })
        val sessions = runs.mapNotNull { (id, date) ->
            val samples = samplesById[id].orEmpty()
            if (samples.isEmpty()) null else IntensitySession(date = date, samples = samples)
        }
        if (sessions.isEmpty()) return null
        return withContext(Dispatchers.Default) {
            intensityCalculator.calculate(
                sessions = sessions,
                today = today,
                lthrBpm = lthrBpm,
                windowDays = INTENSITY_WINDOW_DAYS,
            )
        }
    }

    private fun planWeekStarts(currentMonday: LocalDate): List<LocalDate> {
        val completionWeeks = (PLAN_COMPLETION_WEEKS - 1 downTo 0)
            .map { currentMonday.minusWeeks(it.toLong()) }
        return (completionWeeks + currentMonday).distinct()
    }

    private data class BaseInputs(
        val profile: AthleteProfile?,
        val persisted: PersistedTrainingSignals,
        val today: LocalDate,
        val zone: ZoneId,
    )

    private data class BaseState(
        val profile: AthleteProfile?,
        val persisted: PersistedTrainingSignals?,
        val today: LocalDate,
        val zone: ZoneId,
        val snapshot: LoadSnapshot?,
        val intensity: IntensityDistribution?,
        val readinessHistory: List<ReadinessHistoryDay>,
    )

    private data class PlansState(
        val today: LocalDate,
        val hasProfile: Boolean,
        val currentMonday: LocalDate,
        val weekStarts: List<LocalDate>,
        val plans: List<WeeklyPlan>,
        val races: List<RaceEvent>,
    )

    private data class TrendsCore(
        val profile: AthleteProfile?,
        val persisted: PersistedTrainingSignals?,
        val today: LocalDate,
        val zone: ZoneId,
        val snapshot: LoadSnapshot?,
        val intensity: IntensityDistribution?,
        val readinessHistory: List<ReadinessHistoryDay>,
        val planCompletion: PlanCompletion?,
        val weeklyReview: WeeklyReview?,
        val currentWeekPlan: WeeklyPlan?,
    )

    /**
     * Consolidates the last closed week without a second training decision. The
     * calculator only receives values that Trends already computed; it never
     * re-reads a target or invents a section for missing input (FR-011).
     */
    private companion object {
        const val INTENSITY_WINDOW_DAYS = 28
        const val PLAN_COMPLETION_WEEKS = 8
        const val READINESS_HISTORY_DAYS = 14
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}
