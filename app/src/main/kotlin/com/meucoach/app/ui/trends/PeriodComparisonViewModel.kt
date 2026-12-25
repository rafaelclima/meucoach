package com.meucoach.app.ui.trends

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.meucoach.app.time.TimeProvider
import com.meucoach.core.data.repository.ActivityRepository
import com.meucoach.core.data.repository.ProfileRepository
import com.meucoach.core.domain.trends.ComparisonPeriod
import com.meucoach.core.domain.trends.PeriodComparison
import com.meucoach.core.domain.trends.PeriodComparisonCalculator
import com.meucoach.core.domain.trends.PeriodSummary
import com.meucoach.core.model.AthleteProfile
import com.meucoach.core.model.Sport
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import javax.inject.Inject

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
@HiltViewModel
class PeriodComparisonViewModel @Inject constructor(
    private val profileRepository: ProfileRepository,
    private val activityRepository: ActivityRepository,
    private val timeProvider: TimeProvider,
) : ViewModel() {
    private val calculator = PeriodComparisonCalculator()
    private val selection = MutableStateFlow(PeriodSelection())

    val uiState: StateFlow<PeriodComparisonUiState> = combine(
        profileRepository.observeProfile(),
        activityRepository.observeActivitySummaries(),
        timeProvider.today,
        selection,
    ) { profile, activities, today, chosen ->
        buildState(profile, activities, today, chosen)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = PeriodComparisonUiState(),
    )

    fun selectPeriodA(month: YearMonth) = selectMonth(month, PeriodSlot.A)

    fun selectPeriodB(month: YearMonth) = selectMonth(month, PeriodSlot.B)

    fun selectPreset(preset: PeriodComparisonPreset) {
        val state = uiState.value
        if (state.availableMonths.isEmpty()) return
        val latest = state.availableMonths.first()
        val first = state.availableMonths.last()
        val previous = state.availableMonths.getOrNull(1) ?: first
        selection.value = when (preset) {
            PeriodComparisonPreset.SINCE_START -> PeriodSelection(a = first, b = latest)
            PeriodComparisonPreset.MONTH_TO_MONTH -> PeriodSelection(a = previous, b = latest)
        }
    }

    private fun selectMonth(month: YearMonth, slot: PeriodSlot) {
        val state = uiState.value
        if (month !in state.availableMonths) return
        val currentA = state.periodA ?: return
        val currentB = state.periodB ?: return
        selection.value = when (slot) {
            PeriodSlot.A -> if (month == currentB && currentA != month) {
                PeriodSelection(a = month, b = currentA)
            } else {
                PeriodSelection(a = month, b = currentB)
            }

            PeriodSlot.B -> if (month == currentA && currentB != month) {
                PeriodSelection(a = currentB, b = month)
            } else {
                PeriodSelection(a = currentA, b = month)
            }
        }
    }

    private fun buildState(
        profile: AthleteProfile?,
        activities: List<com.meucoach.core.model.ActivitySummary>,
        today: LocalDate,
        chosen: PeriodSelection,
    ): PeriodComparisonUiState {
        if (profile == null) return PeriodComparisonUiState(isLoading = false)
        val zone = runCatching { ZoneId.of(profile.timezone) }.getOrDefault(ZoneId.systemDefault())
        val firstRunDate = activities
            .filter { it.sport == Sport.RUNNING || it.sport == Sport.TREADMILL }
            .map { it.startTime.atZone(zone).toLocalDate() }
            .filter { !it.isAfter(today) }
            .minOrNull()
        if (firstRunDate == null) {
            return PeriodComparisonUiState(isLoading = false, profile = profile)
        }
        val latestMonth = YearMonth.from(today)
        val firstMonth = YearMonth.from(firstRunDate).takeIf { !it.isAfter(latestMonth) } ?: latestMonth
        val monthsAscending = generateSequence(firstMonth) { it.plusMonths(1) }
            .takeWhile { !it.isAfter(latestMonth) }
            .toList()
        val effectiveB = chosen.b?.takeIf { it in monthsAscending } ?: latestMonth
        val requestedA = chosen.a?.takeIf { it in monthsAscending } ?: firstMonth
        val effectiveA = if (requestedA == effectiveB && firstMonth != latestMonth) firstMonth else requestedA
        val comparison = calculator.compare(
            activities = activities,
            periodA = ComparisonPeriod.ofMonth(effectiveA),
            periodB = ComparisonPeriod.ofMonth(effectiveB),
            zoneId = zone,
            today = today,
        )
        val later = if (effectiveA.isAfter(effectiveB)) effectiveA else effectiveB
        val trajectoryStart = maxOf(firstMonth, later.minusMonths(TRAJECTORY_MONTHS - 1L))
        val trajectory = generateSequence(trajectoryStart) { it.plusMonths(1) }
            .takeWhile { !it.isAfter(later) }
            .map { month ->
                calculator.summarize(
                    activities = activities,
                    period = ComparisonPeriod.ofMonth(month),
                    zoneId = zone,
                    today = today,
                )
            }
            .toList()
        val previousMonth = monthsAscending.getOrNull(monthsAscending.lastIndex - 1) ?: firstMonth
        val preset = when {
            effectiveA == firstMonth && effectiveB == latestMonth -> PeriodComparisonPreset.SINCE_START
            effectiveA == previousMonth && effectiveB == latestMonth -> PeriodComparisonPreset.MONTH_TO_MONTH
            else -> null
        }
        return PeriodComparisonUiState(
            isLoading = false,
            profile = profile,
            availableMonths = monthsAscending.asReversed(),
            periodA = effectiveA,
            periodB = effectiveB,
            preset = preset,
            comparison = comparison,
            trajectory = trajectory,
        )
    }

    private companion object {
        const val TRAJECTORY_MONTHS = 8L
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}
