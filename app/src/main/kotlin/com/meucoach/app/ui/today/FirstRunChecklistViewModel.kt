package com.meucoach.app.ui.today

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.meucoach.app.firstrun.FirstRunMetricsStore
import com.meucoach.app.firstrun.FirstRunTipIds
import com.meucoach.app.firstrun.FirstRunTipStore
import com.meucoach.app.ui.tutorial.TutorialStore
import com.meucoach.core.data.health.HealthConnectStatus
import com.meucoach.core.data.health.HealthDailySource
import com.meucoach.core.data.repository.ActivityRepository
import com.meucoach.core.data.repository.CheckInRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class FirstRunChecklistState(
    val isLoading: Boolean = true,
    /** Sticky milestone: a check-in was recorded at least once. */
    val hasCheckedIn: Boolean = false,
    val hasActivities: Boolean = false,
    /** Informative only: Health Connect is an optional invite, never a blocker. */
    val healthConnected: Boolean = false,
    /** One-time success tip armed by the saved check-in, independent of this card. */
    val showCheckInTip: Boolean = false,
    val dismissed: Boolean = false,
    val started: Boolean = false,
    val completed: Boolean = false,
) {
    /** Milestones that close the activation; Health Connect is not one of them. */
    val milestones: Int get() = listOf(hasCheckedIn, hasActivities).count { it }
    val total: Int get() = 2

    val shouldShow: Boolean get() = !isLoading && started && !completed && !dismissed
}

/**
 * One-time activation checklist (BV-02).
 *
 * It only starts for a freshly created profile, completes on two sticky
 * milestones (first check-in, first import) and stays completed or dismissed
 * across midnight and restarts. Health Connect is an optional invite shown
 * alongside; it never blocks completion.
 */
@HiltViewModel
class FirstRunChecklistViewModel @Inject constructor(
    checkInRepository: CheckInRepository,
    activityRepository: ActivityRepository,
    private val healthSource: HealthDailySource,
    private val store: TutorialStore,
    private val metrics: FirstRunMetricsStore,
    private val tips: FirstRunTipStore,
) : ViewModel() {
    private val _uiState = MutableStateFlow(
        FirstRunChecklistState(
            dismissed = store.isChecklistDismissed(),
            started = store.isChecklistStarted(),
            completed = store.isChecklistCompleted(),
            showCheckInTip = tips.isDue(FirstRunTipIds.CHECK_IN),
        ),
    )
    val uiState: StateFlow<FirstRunChecklistState> = _uiState.asStateFlow()
    private var evaluatedInitialMilestones = false

    /** A replay of an already completed checklist stays visible until dismissed. */
    private var suppressAutoCompletion = false

    init {
        viewModelScope.launch {
            combine(
                checkInRepository.observeAny(),
                activityRepository.observeAny(),
            ) { ever, hasActivities ->
                ever to hasActivities
            }.collect { (ever, hasActivities) ->
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        hasCheckedIn = ever,
                        hasActivities = hasActivities,
                        showCheckInTip = tips.isDue(FirstRunTipIds.CHECK_IN),
                    )
                }
                if (!evaluatedInitialMilestones) {
                    evaluatedInitialMilestones = true
                    val state = _uiState.value
                    suppressAutoCompletion = store.isChecklistReopened() && state.milestones == state.total
                }
                markCompletedIfNeeded()
            }
        }
        refreshHealth()
    }

    fun refreshHealth() {
        viewModelScope.launch {
            val connected = runCatching {
                val snapshot = healthSource.statusAndGrantedPermissions()
                snapshot.status == HealthConnectStatus.AVAILABLE &&
                    snapshot.grantedPermissions.containsAll(healthSource.requiredPermissions)
            }.getOrDefault(false)
            _uiState.update { it.copy(healthConnected = connected) }
        }
    }

    /** Re-reads the activation flags, e.g. after a manual reopen from Help. */
    fun refresh() {
        val reopened = store.isChecklistReopened()
        _uiState.update {
            it.copy(
                dismissed = store.isChecklistDismissed(),
                started = store.isChecklistStarted(),
                completed = store.isChecklistCompleted(),
                showCheckInTip = tips.isDue(FirstRunTipIds.CHECK_IN),
            )
        }
        // An existing Today screen must also protect a replay that was already
        // complete when Help reopened it.
        if (reopened && _uiState.value.milestones == _uiState.value.total) {
            suppressAutoCompletion = true
        }
        refreshHealth()
    }

    fun dismiss() {
        store.dismissChecklist()
        metrics.markChecklistDismissed()
        _uiState.update { it.copy(dismissed = true) }
    }

    private fun markCompletedIfNeeded() {
        val state = _uiState.value
        if (suppressAutoCompletion || state.completed || state.milestones < state.total) return
        store.markChecklistCompleted()
        metrics.markChecklistCompleted()
        _uiState.update { it.copy(completed = true) }
    }
}
