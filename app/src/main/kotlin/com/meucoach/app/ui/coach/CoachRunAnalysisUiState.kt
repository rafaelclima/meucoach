package com.meucoach.app.ui.coach

import com.meucoach.core.domain.coach.CoachRunAnalysis

/**
 * Deterministic run card (ADR 0078 §2.4; narrative half removed in CL-08:
 * the Coach Livre answer beside the card is the prose).
 */
sealed interface CoachRunAnalysisUiState {
    data object Hidden : CoachRunAnalysisUiState

    data class Loading(val automatic: Boolean = false) : CoachRunAnalysisUiState

    data class Ready(
        val analysis: CoachRunAnalysis,
        val inputsHash: String,
        val question: String,
        val automatic: Boolean,
        val exchangeId: String? = null,
    ) : CoachRunAnalysisUiState

    data class Error(val copy: String, val automatic: Boolean = false, val exchangeId: String? = null) :
        CoachRunAnalysisUiState
}
