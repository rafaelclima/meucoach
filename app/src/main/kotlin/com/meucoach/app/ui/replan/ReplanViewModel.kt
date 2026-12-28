package com.meucoach.app.ui.replan

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.meucoach.app.replan.ReplanControllerFactory
import com.meucoach.app.ui.today.TodayReplanFlow
import com.meucoach.app.ui.today.TodayReplanFlowMachine
import com.meucoach.app.ui.today.TodayReplanKind
import com.meucoach.app.ui.today.TodayReplanSnackbarRequest
import com.meucoach.core.domain.replan.SessionMove
import com.meucoach.core.model.SessionDayPreferences
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

/**
 * Today/Perfil facade of the shared `ReplanController`. The acceptance machine
 * lives in the controller so the Coach tab uses exactly the same rules. The
 * explicit Today replan flow (selection -> loading -> review) also lives here,
 * driven by [TodayReplanFlowMachine] over the controller state.
 */
@HiltViewModel
class ReplanViewModel @Inject constructor(factory: ReplanControllerFactory) : ViewModel() {
    private val controller = factory.create(viewModelScope)

    private val todayReplanMachine = TodayReplanFlowMachine(
        scope = viewModelScope,
        onAccept = { controller.accept() },
        onDecline = { controller.decline() },
        onDismissSuggestion = { controller.dismissSuggestion() },
        onConsumeMessage = { controller.consumeMessage() },
    )

    val uiState: StateFlow<ReplanUiState> = controller.uiState

    val explicitFlow: StateFlow<TodayReplanFlow?> = todayReplanMachine.explicitFlow

    val explicitFlowSnackbar: StateFlow<TodayReplanSnackbarRequest?> = todayReplanMachine.snackbarRequest

    init {
        viewModelScope.launch {
            controller.uiState.collect { state -> todayReplanMachine.onReplanState(state) }
        }
    }

    fun beginReplanFlow(kind: TodayReplanKind, fromDate: LocalDate? = null) = todayReplanMachine.begin(kind, fromDate)

    fun submitReplanFlow() = todayReplanMachine.submit()

    fun acceptReplanFlow() = todayReplanMachine.accept()

    fun declineReplanFlow() = todayReplanMachine.decline()

    fun dismissReplanFlow() = todayReplanMachine.dismiss()

    fun editReplanSelection() = todayReplanMachine.editSelection()

    fun clearReplanSelectionError() = todayReplanMachine.clearSelectionError()

    fun closeReplanFlow() = todayReplanMachine.close()

    fun replanFlowPlanUnavailable() = todayReplanMachine.onPlanUnavailable()

    fun onExplicitFlowSnackbarResult(actionPerformed: Boolean) = todayReplanMachine.resolveSnackbar(actionPerformed)

    fun refresh() = controller.refresh()

    fun refreshForProfile() = controller.refreshForProfile()

    fun replanNow() = controller.replanNow()

    fun replanDayPreferences(preferences: SessionDayPreferences) = controller.replanDayPreferences(preferences)

    fun replanSessionMove(move: SessionMove) = controller.replanSessionMove(move)

    fun accept() = controller.accept()

    fun decline() = controller.decline()

    fun suppress() = controller.suppress()

    fun undo() = controller.undo()

    /** Cancels the latest anticipation to today before completion (ADR 0086). */
    fun cancelAnticipation() = controller.cancelAnticipation()

    fun dismissSuggestion() = controller.dismissSuggestion()

    fun consumeMessage() = controller.consumeMessage()
}
