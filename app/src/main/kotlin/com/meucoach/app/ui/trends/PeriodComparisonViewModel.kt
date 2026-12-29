package com.meucoach.app.ui.trends

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.meucoach.app.time.TimeProvider
import com.meucoach.core.data.repository.ActivityRepository
import com.meucoach.core.data.repository.ProfileRepository
import com.meucoach.core.domain.trends.PeriodComparison
import com.meucoach.core.domain.trends.PeriodComparisonCalculator
import com.meucoach.core.domain.trends.PeriodSummary
import com.meucoach.core.model.ActivitySummary
import com.meucoach.core.model.AthleteProfile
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
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import javax.inject.Inject

/** User-facing comparison load failure; never includes a technical cause or payload. */
private const val PERIOD_COMPARISON_LOAD_ERROR_MESSAGE = "Não foi possível comparar seus períodos. Tente de novo."

/** Quick presets over the same calendar-month comparison; both set A and B explicitly. */
enum class PeriodComparisonPreset { SINCE_START, MONTH_TO_MONTH }

data class PeriodComparisonUiState(
    val isLoading: Boolean = true,
    val profile: AthleteProfile? = null,
    /** Every calendar month from the first running month through the current month, newest first. */
    val availableMonths: List<YearMonth> = emptyList(),
    val periodA: YearMonth? = null,
    val periodB: YearMonth? = null,
    val preset: PeriodComparisonPreset? = null,
    val comparison: PeriodComparison? = null,
    /** Monthly summaries from the chart window, oldest first; current month may be partial. */
    val trajectory: List<PeriodSummary> = emptyList(),
    /** Recorded runs per selectable month, including zero for gap months. */
    val runsByMonth: Map<YearMonth, Int> = emptyMap(),
    /** The older selected month when it falls before the chart window. */
    val outsideTrajectoryMonth: YearMonth? = null,
    /** User-facing load failure; null while the last good state is current. */
    val errorMessage: String? = null,
)

private data class PeriodSelection(val a: YearMonth? = null, val b: YearMonth? = null)

private enum class PeriodSlot { A, B }

/**
 * Reads running summaries and derives a descriptive month comparison in memory.
 * Nothing is persisted: selecting months only recomputes the domain aggregates,
 * and a new import, edit or deletion updates the state through the repository flow.
 *
 * The default is the whole history (first running month × current month), the
 * case a user returning months later asks for. "Mês a mês" switches to the
 * previous calendar month against the current one atomically.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class PeriodComparisonViewModel @Inject constructor(
    private val profileRepository: ProfileRepository,
    private val activityRepository: ActivityRepository,
    private val timeProvider: TimeProvider,
) : ViewModel() {
    private val calculator = PeriodComparisonCalculator()
    private val selection = MutableStateFlow(PeriodSelection())
    private val retryTick = MutableStateFlow(0)

    /**
     * Months from the latest good state, kept outside `uiState` so selection
     * validation never reads months from a state that lags rapid selections.
     */
    @Volatile
    private var lastAvailableMonths: List<YearMonth> = emptyList()

    /** Last good uiState; the catch below sits before the stateIn so it is kept on failure. */
    @Volatile
    private var lastGoodUiState: PeriodComparisonUiState? = null

    private val comparisonPipeline: Flow<PeriodComparisonUiState> = combine(
        profileRepository.observeProfile(),
        activityRepository.observeActivitySummaries(),
        timeProvider.today,
        timeProvider.zoneId,
        selection,
    ) { profile, activities, today, fallbackZone, chosen ->
        PeriodInputs(
            profile = profile,
            activities = activities,
            today = today,
            fallbackZone = fallbackZone,
            chosen = chosen,
        )
    }
        .mapLatest { inputs ->
            withContext(Dispatchers.Default) {
                buildState(
                    profile = inputs.profile,
                    activities = inputs.activities,
                    today = inputs.today,
                    fallbackZone = inputs.fallbackZone,
                    chosen = inputs.chosen,
                )
            }
        }

    /**
     * One comparison attempt per [retryTick]: a Room/transform failure emits
     * the last good state (or an empty error state) with non-technical copy and
     * ends only that attempt; [retry] recollects the cold pipeline.
     */
    val uiState: StateFlow<PeriodComparisonUiState> = retryTick
        .flatMapLatest {
            comparisonPipeline
                .onEach { good ->
                    lastGoodUiState = good
                    lastAvailableMonths = good.availableMonths
                }
                .catch { emit(loadErrorState(lastGoodUiState)) }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = PeriodComparisonUiState(),
        )

    fun selectPeriodA(month: YearMonth) = selectMonth(month, PeriodSlot.A)

    fun selectPeriodB(month: YearMonth) = selectMonth(month, PeriodSlot.B)

    fun selectPreset(preset: PeriodComparisonPreset) {
        val months = lastAvailableMonths
        if (months.isEmpty()) return
        val latest = months.first()
        val first = months.last()
        val previous = months.getOrNull(1) ?: first
        val chosen = when (preset) {
            PeriodComparisonPreset.SINCE_START -> PeriodSelection(a = first, b = latest)
            PeriodComparisonPreset.MONTH_TO_MONTH -> PeriodSelection(a = previous, b = latest)
        }
        selection.update { chosen }
    }

    private fun selectMonth(month: YearMonth, slot: PeriodSlot) {
        val months = lastAvailableMonths
        if (months.isEmpty() || month !in months) return
        val monthsAscending = months.asReversed()
        val firstMonth = monthsAscending.first()
        val latestMonth = monthsAscending.last()
        selection.update { current ->
            val (currentA, currentB) = orderedPeriods(
                firstMonth = firstMonth,
                latestMonth = latestMonth,
                monthsAscending = monthsAscending,
                chosen = current,
            )
            // The other slot's month stays disabled in the picker; picking it here is a no-op.
            val otherSlotMonth = if (slot == PeriodSlot.A) currentB else currentA
            if (month == otherSlotMonth && currentA != currentB) {
                current
            } else {
                when (slot) {
                    PeriodSlot.A -> PeriodSelection(a = month, b = currentB)
                    PeriodSlot.B -> PeriodSelection(a = currentA, b = month)
                }
            }
        }
    }

    /** Re-runs the comparison pipeline after a load failure; a successful attempt clears the error copy. */
    fun retry() {
        retryTick.update { it + 1 }
    }

    private fun loadErrorState(lastGood: PeriodComparisonUiState?): PeriodComparisonUiState =
        (lastGood ?: PeriodComparisonUiState(isLoading = false))
            .copy(errorMessage = PERIOD_COMPARISON_LOAD_ERROR_MESSAGE)

    private data class PeriodInputs(
        val profile: AthleteProfile?,
        val activities: List<ActivitySummary>,
        val today: LocalDate,
        val fallbackZone: ZoneId,
        val chosen: PeriodSelection,
    )

    private fun buildState(
        profile: AthleteProfile?,
        activities: List<ActivitySummary>,
        today: LocalDate,
        fallbackZone: ZoneId,
        chosen: PeriodSelection,
    ): PeriodComparisonUiState {
        if (profile == null) return PeriodComparisonUiState(isLoading = false)
        val zone = runCatching { ZoneId.of(profile.timezone) }.getOrDefault(fallbackZone)
        val runDates = activities
            .filter { it.sport == Sport.RUNNING || it.sport == Sport.TREADMILL }
            .map { it.startTime.atZone(zone).toLocalDate() }
            .filter { !it.isAfter(today) }
        val firstRunDate = runDates.minOrNull()
        if (firstRunDate == null) {
            return PeriodComparisonUiState(isLoading = false, profile = profile)
        }
        val latestMonth = YearMonth.from(today)
        val firstMonth = YearMonth.from(firstRunDate).takeIf { !it.isAfter(latestMonth) } ?: latestMonth
        val monthsAscending = generateSequence(firstMonth) { it.plusMonths(1) }
            .takeWhile { !it.isAfter(latestMonth) }
            .toList()
        val (effectiveA, effectiveB) = orderedPeriods(firstMonth, latestMonth, monthsAscending, chosen)
        val trajectoryStart = maxOf(
            firstMonth,
            effectiveB.minusMonths(PeriodComparisonCalculator.TRAJECTORY_MONTHS - 1L),
        )
        val trajectoryMonths = generateSequence(trajectoryStart) { it.plusMonths(1) }
            .takeWhile { !it.isAfter(effectiveB) }
            .toList()
        val requiredMonths = (trajectoryMonths + listOf(effectiveA, effectiveB)).distinct()
        val summariesByMonth = calculator.summarizeMonths(
            activities = activities,
            months = requiredMonths,
            zoneId = zone,
            today = today,
        )
        val comparison = PeriodComparison(
            a = summariesByMonth.getValue(effectiveA),
            b = summariesByMonth.getValue(effectiveB),
        )
        val previousMonth = monthsAscending.getOrNull(monthsAscending.lastIndex - 1) ?: firstMonth
        val preset = when {
            effectiveA == firstMonth && effectiveB == latestMonth -> PeriodComparisonPreset.SINCE_START
            effectiveA == previousMonth && effectiveB == latestMonth -> PeriodComparisonPreset.MONTH_TO_MONTH
            else -> null
        }
        val runsPerMonth = runDates.groupingBy { YearMonth.from(it) }.eachCount()
        return PeriodComparisonUiState(
            isLoading = false,
            profile = profile,
            availableMonths = monthsAscending.asReversed(),
            periodA = effectiveA,
            periodB = effectiveB,
            preset = preset,
            comparison = comparison,
            trajectory = trajectoryMonths.map { summariesByMonth.getValue(it) },
            runsByMonth = monthsAscending.associateWith { runsPerMonth[it] ?: 0 },
            outsideTrajectoryMonth = effectiveA.takeIf { it.isBefore(trajectoryStart) },
        )
    }

    private fun orderedPeriods(
        firstMonth: YearMonth,
        latestMonth: YearMonth,
        monthsAscending: List<YearMonth>,
        chosen: PeriodSelection,
    ): Pair<YearMonth, YearMonth> {
        val rawA = chosen.a?.takeIf { it in monthsAscending } ?: firstMonth
        val rawB = chosen.b?.takeIf { it in monthsAscending } ?: latestMonth
        // A is always the older base and B the newer compared period.
        val unordered = if (rawA == rawB && firstMonth != latestMonth) {
            firstMonth to latestMonth
        } else {
            rawA to rawB
        }
        return if (unordered.first.isAfter(unordered.second)) {
            unordered.second to unordered.first
        } else {
            unordered
        }
    }

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}
