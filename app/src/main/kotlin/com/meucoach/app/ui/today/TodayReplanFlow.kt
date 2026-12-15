package com.meucoach.app.ui.today

import com.meucoach.app.ui.replan.ReplanFlowStep
import com.meucoach.app.ui.replan.ReplanUiState
import java.time.LocalDate

/** Which Today entry opened the explicit replan flow. */
internal enum class TodayReplanKind {
    MOVE_SESSION,
    DAY_PREFERENCES,
    REPLAN_WEEK,
}

internal enum class TodayReplanPhase {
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
internal data class TodayReplanFlow(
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
internal data class DismissedReplanRequest(
    val kind: TodayReplanKind,
    val fromDate: LocalDate?,
    val baselineResultId: Long,
)
