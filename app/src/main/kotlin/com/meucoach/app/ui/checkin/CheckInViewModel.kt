package com.meucoach.app.ui.checkin

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.meucoach.app.firstrun.FirstActionType
import com.meucoach.app.firstrun.FirstRunMetricsStore
import com.meucoach.app.firstrun.FirstRunTipIds
import com.meucoach.app.firstrun.FirstRunTipStore
import com.meucoach.app.time.TimeProvider
import com.meucoach.core.data.repository.CheckInRepository
import com.meucoach.core.model.DailyCheckIn
import com.meucoach.core.model.HeatLevel
import com.meucoach.core.model.WeatherHeat
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

data class CheckInForm(
    val sleepQuality: Int? = null,
    val fatigue: Int? = null,
    val soreness: Int? = null,
    val stress: Int? = null,
    val illnessOrInjury: Boolean = false,
    val heatLevel: HeatLevel = HeatLevel.NONE,
    /**
     * Optional focal-pain report (ADR 0091/R-START-02). `null` is not
     * answered; saving never requires these three, and the 7-day draft never
     * carries them (only today's own check-in reloads them).
     */
    val painLevel0to10: Int? = null,
    val gaitAltered: Boolean? = null,
    val painWorseNextDay: Boolean? = null,
) {
    /** ADR 0049 §2.2: no 3/3/3/3 default; save stays disabled until all four are answered. */
    val isComplete: Boolean
        get() = sleepQuality != null && fatigue != null && soreness != null && stress != null

    fun clearPainReport(): CheckInForm = copy(
        painLevel0to10 = null,
        gaitAltered = null,
        painWorseNextDay = null,
    )

    fun toCheckIn(date: LocalDate) = DailyCheckIn(
        date = date,
        sleepQuality = requireNotNull(sleepQuality) { "Check-in incompleto: responda ao sono" },
        fatigue = requireNotNull(fatigue) { "Check-in incompleto: responda à fadiga" },
        soreness = requireNotNull(soreness) { "Check-in incompleto: responda à dor" },
        stress = requireNotNull(stress) { "Check-in incompleto: responda ao estresse" },
        illnessOrInjury = illnessOrInjury,
        heatLevel = heatLevel,
        painLevel0to10 = painLevel0to10,
        gaitAltered = gaitAltered,
        painWorseNextDay = painWorseNextDay,
    )

    companion object {
        fun from(checkIn: DailyCheckIn) = CheckInForm(
            sleepQuality = checkIn.sleepQuality,
            fatigue = checkIn.fatigue,
            soreness = checkIn.soreness,
            stress = checkIn.stress,
            illnessOrInjury = checkIn.illnessOrInjury,
            heatLevel = checkIn.heatLevel,
            painLevel0to10 = checkIn.painLevel0to10,
            gaitAltered = checkIn.gaitAltered,
            painWorseNextDay = checkIn.painWorseNextDay,
        )
    }
}

data class CheckInUiState(
    val isLoading: Boolean = true,
    val date: LocalDate,
    val form: CheckInForm = CheckInForm(),
    val existing: Boolean = false,
    val isSaving: Boolean = false,
    val isSaved: Boolean = false,
    /** Non-null only while the heat switch still holds the forecast value. */
    val heatPrefill: HeatHint? = null,
    val history: List<DailyCheckIn> = emptyList(),
)

@HiltViewModel
class CheckInViewModel @Inject constructor(
    private val repository: CheckInRepository,
    private val timeProvider: TimeProvider,
    private val firstRunMetrics: FirstRunMetricsStore,
    private val firstRunTips: FirstRunTipStore,
    private val heatHintSource: HeatHintSource,
) : ViewModel() {
    private val _uiState = MutableStateFlow(CheckInUiState(date = timeProvider.currentDate()))
    val uiState: StateFlow<CheckInUiState> = _uiState.asStateFlow()

    /** A manual switch tap always wins over the forecast, even across reloads. */
    private var heatOverrideDate: LocalDate? = null

    init {
        // Re-loads the form when the local day changes (including while the screen is open).
        viewModelScope.launch {
            timeProvider.today.collect { date ->
                val current = _uiState.value
                if (current.isLoading || current.date != date) {
                    load(date)
                }
            }
        }
        viewModelScope.launch {
            repository.observeAll().collect { all ->
                _uiState.update { state ->
                    state.copy(history = all.sortedByDescending { it.date }.take(HISTORY_LIMIT))
                }
            }
        }
    }

    private suspend fun load(date: LocalDate) {
        val existing = repository.get(date)
        // ADR 0049 §2.2 option B: without a check-in today, suggest the most
        // recent one within 7 days as a draft. Saving stays an explicit
        // confirmation; older history never pre-fills.
        val draft = existing ?: repository.getAll()
            .filter { it.date.isBefore(date) && !it.date.isBefore(date.minusDays(PREFILL_WINDOW_DAYS.toLong())) }
            .maxByOrNull { it.date }
        // ADR 0079 §6.2: only an unsaved day gets the forecast heat, only when
        // the cache is at most 6 h old, and only `HOT` changes the form. A
        // manual override for this date is never overwritten by a reload.
        val heatHint = if (existing == null && heatOverrideDate != date) {
            try {
                heatHintSource.current()
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (_: Exception) {
                // Weather is optional context: a lookup failure never blocks
                // the self-report path or reduces confidence.
                null
            }
        } else {
            null
        }
        val prefill = heatHint?.takeIf { it.heat == WeatherHeat.HOT }
        // ADR 0091 §2.5: the 7-day draft suggests the Hooper answers, but the
        // pain report belongs to its own day — only today's check-in reloads it.
        val baseForm = draft?.let(CheckInForm::from)?.let { form ->
            if (existing == null) form.clearPainReport() else form
        } ?: CheckInForm()
        val form = if (prefill != null) baseForm.copy(heatLevel = HeatLevel.HOT) else baseForm
        _uiState.update {
            it.copy(
                date = date,
                isLoading = false,
                form = form,
                existing = existing != null,
                isSaved = false,
                heatPrefill = prefill,
            )
        }
    }

    fun update(transform: (CheckInForm) -> CheckInForm) {
        val current = _uiState.value
        val next = transform(current.form)
        val heatChanged = next.heatLevel != current.form.heatLevel
        if (heatChanged) heatOverrideDate = current.date
        _uiState.value = current.copy(
            form = next,
            // Once the athlete touches the switch the caption would be a lie;
            // the hint stays applied only while it still describes the value.
            heatPrefill = if (heatChanged) null else current.heatPrefill,
        )
    }

    fun save() {
        val state = _uiState.value
        if (state.isSaving || !state.form.isComplete) return
        val savedDate = state.date
        viewModelScope.launch {
            _uiState.value = state.copy(isSaving = true)
            // Uses the date captured by the screen, never the clock at save time:
            // a check-in confirmed at 23:59 belongs to the day it was confirmed.
            repository.save(state.form.toCheckIn(savedDate))
            // BV-07: the first action is the saved check-in, not the screen or the tap.
            // Metrics are best effort and never turn a saved check-in into an error.
            runCatching { firstRunMetrics.markFirstAction(FirstActionType.CHECK_IN) }
            // BV-10: the tip is armed by the real success, not by the checklist card.
            runCatching { firstRunTips.markPending(FirstRunTipIds.CHECK_IN) }
            _uiState.update { current ->
                current.copy(
                    isSaving = false,
                    isSaved = current.date == savedDate,
                    existing = current.existing || current.date == savedDate,
                    // A saved value is a self-report; the forecast hint no
                    // longer describes it.
                    heatPrefill = if (current.date == savedDate) null else current.heatPrefill,
                )
            }
        }
    }

    fun consumeSaved() {
        _uiState.value = _uiState.value.copy(isSaved = false)
    }

    private companion object {
        const val HISTORY_LIMIT = 7

        /** ADR 0049 §2.2 option B: only a check-in from the last 7 days pre-fills the form. */
        const val PREFILL_WINDOW_DAYS = 7
    }
}
