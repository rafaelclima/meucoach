package com.meucoach.app.ui.coach

import com.meucoach.core.domain.briefing.SessionBriefing
import com.meucoach.core.domain.coach.CoachApplyReference
import com.meucoach.core.domain.coach.CoachFactPack
import com.meucoach.core.domain.coach.CoachProvenance
import com.meucoach.core.domain.coach.CoachSection
import com.meucoach.core.domain.coach.CoachStageContext

/**
 * Deterministic briefing card plus the optional model narrative (ADR 0081).
 *
 * `Ready` always carries the persisted briefing and the fact pack before any
 * network call; the narrative only adds the explanation. A rest day or a
 * missing consent keeps the deterministic half and never calls the model.
 */
sealed interface CoachApplyWorkoutUiState {
    data object Hidden : CoachApplyWorkoutUiState

    /** `exchangeId` lets the card render under the question that asked for it. */
    data class Loading(val exchangeId: String? = null) : CoachApplyWorkoutUiState

    data class Ready(
        val briefing: SessionBriefing,
        val reference: CoachApplyReference?,
        val facts: List<CoachFactPack>,
        val narrative: CoachApplyWorkoutNarrative,
        val inputsHash: String,
        val question: String,
        val exchangeId: String? = null,
        val stage: CoachStageContext = CoachStageContext.STANDARD,
    ) : CoachApplyWorkoutUiState

    data class Error(val copy: String, val exchangeId: String? = null) : CoachApplyWorkoutUiState
}

/** Narrative half of the apply card; the briefing half never depends on it. */
sealed interface CoachApplyWorkoutNarrative {
    data object Loading : CoachApplyWorkoutNarrative

    data class Ready(
        val title: String,
        val body: String,
        val sections: List<CoachSection>,
        val factsUsed: List<String>,
        val suggestedAction: String?,
        val provenance: CoachProvenance? = null,
    ) : CoachApplyWorkoutNarrative

    /** Model unreachable: deterministic briefing stays with an honest notice. */
    data class Fallback(val copy: String) : CoachApplyWorkoutNarrative

    /** Model answer rejected by the validator: deterministic briefing stays. */
    data class Error(val copy: String) : CoachApplyWorkoutNarrative
}
