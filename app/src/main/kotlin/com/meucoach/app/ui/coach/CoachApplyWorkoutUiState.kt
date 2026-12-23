package com.meucoach.app.ui.coach

import com.meucoach.core.domain.briefing.SessionBriefing
import com.meucoach.core.domain.coach.CoachApplyReference
import com.meucoach.core.domain.coach.CoachStageContext

/**
 * Deterministic briefing card (ADR 0081; narrative half removed in CL-08:
 * the Coach Livre answer beside the card is the prose).
 */
sealed interface CoachApplyWorkoutUiState {
    data object Hidden : CoachApplyWorkoutUiState

    /** `exchangeId` lets the card render under the question that asked for it. */
    data class Loading(val exchangeId: String? = null) : CoachApplyWorkoutUiState

    data class Ready(
        val briefing: SessionBriefing,
        val reference: CoachApplyReference?,
        val inputsHash: String,
        val question: String,
        val exchangeId: String? = null,
        val stage: CoachStageContext = CoachStageContext.STANDARD,
    ) : CoachApplyWorkoutUiState

    data class Error(val copy: String, val exchangeId: String? = null) : CoachApplyWorkoutUiState
}
