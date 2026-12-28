package com.meucoach.app.ui.today

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import com.meucoach.app.ui.replan.ReplanFlowStep
import com.meucoach.app.ui.replan.ReplanUiState
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.LocalDate

/** Which Today entry opened the explicit replan flow. */
enum class TodayReplanKind {
    MOVE_SESSION,
    DAY_PREFERENCES,
    REPLAN_WEEK,
}

enum class TodayReplanPhase {
    CHOOSING,
    LOADING,
    REVIEW,
    FAILED,
}

/**
 * State of an explicit request opened from Today. Keeping the flow in one
 * place lets the same bottom sheet show the picker, wait for the engine and
 * present the suggestion (or the reason it was refused) without closing.
 */
data class TodayReplanFlow(
    val kind: TodayReplanKind,
    val fromDate: LocalDate? = null,
    val baselineResultId: Long,
    val phase: TodayReplanPhase,
    val errorMessage: String? = null,
    val acceptRequested: Boolean = false,
) {
    fun acceptResult(state: ReplanUiState): TodayReplanFlow {
        if (phase != TodayReplanPhase.LOADING || state.explicitResultId <= baselineResultId) return this
        return when {
            state.message != null -> copy(
                phase = TodayReplanPhase.FAILED,
                errorMessage = state.message,
                acceptRequested = false,
            )

            state.suggestion != null -> copy(
                phase = TodayReplanPhase.REVIEW,
                errorMessage = null,
                acceptRequested = false,
            )

            else -> copy(
                phase = TodayReplanPhase.FAILED,
                errorMessage = "Não foi possível gerar a sugestão agora.",
                acceptRequested = false,
            )
        }
    }

    fun toStep(state: ReplanUiState): ReplanFlowStep = when (phase) {
        TodayReplanPhase.CHOOSING -> ReplanFlowStep.Choosing

        TodayReplanPhase.LOADING -> ReplanFlowStep.Loading

        TodayReplanPhase.REVIEW -> ReplanFlowStep.Review(state)

        TodayReplanPhase.FAILED -> ReplanFlowStep.Failed(
            errorMessage ?: "Não foi possível gerar a sugestão agora.",
        )
    }
}

/** An explicit request the user dismissed while the engine was still evaluating it. */
data class DismissedReplanRequest(val kind: TodayReplanKind, val fromDate: LocalDate?, val baselineResultId: Long)

/**
 * Snackbar the explicit replan machine asks the UI to show; the result
 * returns via [TodayReplanFlowMachine.resolveSnackbar].
 */
data class TodayReplanSnackbarRequest(val message: String, val actionLabel: String? = null)

/**
 * Owns the explicit Today replan flow (selection -> loading -> review/failure)
 * and its synchronization with [ReplanUiState]. Driven by the ReplanViewModel
 * in production; TodayScreen only drives a fallback instance when no ViewModel
 * flow is supplied (previews/direct tests).
 */
internal class TodayReplanFlowMachine(
    private val scope: CoroutineScope,
    private val onAccept: () -> Unit,
    private val onDecline: () -> Unit,
    private val onDismissSuggestion: () -> Unit,
    private val onConsumeMessage: () -> Unit,
) {
    private val mutableExplicitFlow = MutableStateFlow<TodayReplanFlow?>(null)
    val explicitFlow: StateFlow<TodayReplanFlow?> = mutableExplicitFlow.asStateFlow()

    private val mutableSnackbarRequest = MutableStateFlow<TodayReplanSnackbarRequest?>(null)
    val snackbarRequest: StateFlow<TodayReplanSnackbarRequest?> = mutableSnackbarRequest.asStateFlow()

    private val snackbarMutex = Mutex()
    private var snackbarDeferred: CompletableDeferred<Boolean>? = null
    private var latestExplicitResultId: Long = 0
    private var pendingDismissed: DismissedReplanRequest? = null
    private var handledPendingKey: Pair<Long, Long>? = null

    fun onReplanState(state: ReplanUiState) {
        latestExplicitResultId = state.explicitResultId
        syncExplicitResult(state)
        syncAcceptOutcome(state)
        syncPendingDismissed(state)
    }

    fun begin(kind: TodayReplanKind, fromDate: LocalDate? = null) {
        mutableExplicitFlow.value = TodayReplanFlow(
            kind = kind,
            fromDate = fromDate,
            baselineResultId = latestExplicitResultId,
            phase = if (kind == TodayReplanKind.REPLAN_WEEK) {
                TodayReplanPhase.LOADING
            } else {
                TodayReplanPhase.CHOOSING
            },
        )
    }

    fun submit() {
        val flow = mutableExplicitFlow.value ?: return
        mutableExplicitFlow.value = flow.copy(
            phase = TodayReplanPhase.LOADING,
            baselineResultId = latestExplicitResultId,
            errorMessage = null,
            acceptRequested = false,
        )
    }

    fun accept() {
        mutableExplicitFlow.value = mutableExplicitFlow.value?.copy(acceptRequested = true)
        onAccept()
    }

    fun decline() {
        onDecline()
        mutableExplicitFlow.value = null
    }

    fun dismiss() {
        val flow = mutableExplicitFlow.value ?: return
        when (flow.phase) {
            TodayReplanPhase.LOADING -> {
                pendingDismissed = DismissedReplanRequest(
                    kind = flow.kind,
                    fromDate = flow.fromDate,
                    baselineResultId = flow.baselineResultId,
                )
                handledPendingKey = null
                mutableExplicitFlow.value = null
            }

            TodayReplanPhase.REVIEW -> {
                onDismissSuggestion()
                onConsumeMessage()
                mutableExplicitFlow.value = null
            }

            TodayReplanPhase.CHOOSING, TodayReplanPhase.FAILED -> mutableExplicitFlow.value = null
        }
    }

    fun editSelection() {
        val flow = mutableExplicitFlow.value ?: return
        onDismissSuggestion()
        onConsumeMessage()
        mutableExplicitFlow.value = flow.copy(
            phase = TodayReplanPhase.CHOOSING,
            errorMessage = null,
            acceptRequested = false,
        )
    }

    fun clearSelectionError() {
        val flow = mutableExplicitFlow.value ?: return
        if (flow.phase == TodayReplanPhase.FAILED) {
            mutableExplicitFlow.value = flow.copy(phase = TodayReplanPhase.CHOOSING, errorMessage = null)
        }
    }

    fun close() {
        mutableExplicitFlow.value = null
    }

    fun onPlanUnavailable() {
        val flow = mutableExplicitFlow.value ?: return
        if (flow.kind == TodayReplanKind.MOVE_SESSION || flow.kind == TodayReplanKind.DAY_PREFERENCES) {
            mutableExplicitFlow.value = null
        }
    }

    fun resolveSnackbar(actionPerformed: Boolean) {
        snackbarDeferred?.complete(actionPerformed)
    }

    private fun syncExplicitResult(state: ReplanUiState) {
        val flow = mutableExplicitFlow.value ?: return
        val next = flow.acceptResult(state)
        if (next != flow) {
            if (next.phase == TodayReplanPhase.FAILED) onConsumeMessage()
            mutableExplicitFlow.value = next
        }
    }

    private fun syncAcceptOutcome(state: ReplanUiState) {
        val flow = mutableExplicitFlow.value ?: return
        if (flow.phase != TodayReplanPhase.REVIEW || !flow.acceptRequested || state.isApplying) return
        // Success clears the proposal and publishes the confirmation message;
        // stale/rejected outcomes keep the proposal and only show a warning in
        // the review card, so the sheet stays open for another decision.
        if (state.suggestion == null && state.message != null) {
            val message = state.message
            mutableExplicitFlow.value = null
            scope.launch { showSnackbar(message = message, actionLabel = null) }
        }
    }

    private fun syncPendingDismissed(state: ReplanUiState) {
        val pending = pendingDismissed ?: return
        if (state.explicitResultId <= pending.baselineResultId) return
        val key = pending.baselineResultId to state.explicitResultId
        if (handledPendingKey == key) return
        handledPendingKey = key
        pendingDismissed = null
        val message = state.message
        if (message != null) {
            onConsumeMessage()
            scope.launch { showSnackbar(message = message, actionLabel = null) }
            return
        }
        if (state.suggestion != null) {
            scope.launch {
                val actionPerformed = showSnackbar(message = "Sugestão pronta.", actionLabel = "Ver")
                if (actionPerformed) {
                    mutableExplicitFlow.value = TodayReplanFlow(
                        kind = pending.kind,
                        fromDate = pending.fromDate,
                        baselineResultId = pending.baselineResultId,
                        phase = TodayReplanPhase.REVIEW,
                    )
                } else {
                    onDismissSuggestion()
                    onConsumeMessage()
                }
            }
        }
    }

    private suspend fun showSnackbar(message: String, actionLabel: String?): Boolean = snackbarMutex.withLock {
        val deferred = CompletableDeferred<Boolean>()
        snackbarDeferred = deferred
        mutableSnackbarRequest.value = TodayReplanSnackbarRequest(
            message = message,
            actionLabel = actionLabel,
        )
        try {
            deferred.await()
        } finally {
            if (snackbarDeferred === deferred) {
                snackbarDeferred = null
                mutableSnackbarRequest.value = null
            }
        }
    }
}

/**
 * Fallback machine for direct TodayScreen use (previews/direct tests) when no
 * ViewModel flow is supplied; the production Route always supplies the VM flow.
 */
@Composable
internal fun rememberFallbackTodayReplanMachine(
    replan: ReplanUiState,
    hasPlan: Boolean,
    enabled: Boolean,
    onAccept: () -> Unit,
    onDecline: () -> Unit,
    onDismissSuggestion: () -> Unit,
    onConsumeMessage: () -> Unit,
): TodayReplanFlowMachine {
    val scope = rememberCoroutineScope()
    val currentOnAccept = rememberUpdatedState(onAccept)
    val currentOnDecline = rememberUpdatedState(onDecline)
    val currentOnDismissSuggestion = rememberUpdatedState(onDismissSuggestion)
    val currentOnConsumeMessage = rememberUpdatedState(onConsumeMessage)
    val machine = remember(scope) {
        TodayReplanFlowMachine(
            scope = scope,
            onAccept = { currentOnAccept.value() },
            onDecline = { currentOnDecline.value() },
            onDismissSuggestion = { currentOnDismissSuggestion.value() },
            onConsumeMessage = { currentOnConsumeMessage.value() },
        )
    }
    LaunchedEffect(replan, hasPlan, enabled) {
        if (!enabled) return@LaunchedEffect
        machine.onReplanState(replan)
        if (!hasPlan) machine.onPlanUnavailable()
    }
    return machine
}
