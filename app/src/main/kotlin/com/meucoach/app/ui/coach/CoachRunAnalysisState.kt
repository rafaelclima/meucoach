package com.meucoach.app.ui.coach

import com.meucoach.core.domain.coach.CoachFactPack
import com.meucoach.core.domain.coach.CoachProvenance
import com.meucoach.core.domain.coach.CoachRunAnalysis
import com.meucoach.core.domain.coach.CoachSection
import com.meucoach.core.model.Sport
import java.time.LocalDate

/**
 * Deterministic run card plus the optional model narrative (ADR 0078 §2.4).
 *
 * `Ready.analysis` and `Ready.facts` always exist before any network call, so
 * the numbers stay visible while the narrative loads or when the proxy is
 * offline. `automatic` only decides where the feed places the card and whether
 * the run counts toward the daily automatic ceiling.
 */
sealed interface CoachRunAnalysisUiState {
    data object Hidden : CoachRunAnalysisUiState

    data class Loading(val automatic: Boolean = false) : CoachRunAnalysisUiState

    data class Ready(
        val analysis: CoachRunAnalysis,
        val facts: List<CoachFactPack>,
        val narrative: CoachRunAnalysisNarrative,
        val inputsHash: String,
        val question: String,
        val automatic: Boolean,
        val exchangeId: String? = null,
    ) : CoachRunAnalysisUiState

    data class Error(val copy: String, val automatic: Boolean = false, val exchangeId: String? = null) :
        CoachRunAnalysisUiState
}

/** Narrative half of the card; the deterministic half never depends on it. */
sealed interface CoachRunAnalysisNarrative {
    data object Loading : CoachRunAnalysisNarrative

    data class Ready(
        val title: String,
        val body: String,
        val sections: List<CoachSection>,
        val factsUsed: List<String>,
        val suggestedAction: String?,
        val provenance: CoachProvenance? = null,
    ) : CoachRunAnalysisNarrative

    /** Model unreachable: deterministic sections stay, with an honest notice. */
    data class Fallback(val copy: String) : CoachRunAnalysisNarrative

    /** Model answer rejected by the validator: deterministic sections stay. */
    data class Error(val copy: String) : CoachRunAnalysisNarrative
}

/**
 * Compact new-run offer (ADR 0078 §8.2). It is shown only while the latest run
 * has no saved narrative; the CTA opens the deterministic card immediately,
 * with or without AI consent.
 */
data class CoachRunAnalysisOffer(
    val activityId: String,
    val date: LocalDate,
    val sport: Sport,
    val distanceKm: Double?,
    val durationSec: Int,
)
