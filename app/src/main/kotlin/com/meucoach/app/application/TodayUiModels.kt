package com.meucoach.app.application

import androidx.compose.runtime.Immutable
import com.meucoach.core.model.ActivityModality

@Immutable
data class RecentActivityUi(
    val id: String,
    val title: String,
    val subtitle: String,
    val distance: String,
    val duration: String,
    val pace: String,
    val zone: String,
)

/**
 * A treadmill or UNKNOWN-modality run that matches today's planned race and
 * may only complete it after an explicit acceptance (ADR 0085, R-RACE-01).
 */
@Immutable
data class RaceConfirmationOfferUi(val activityId: String, val modality: ActivityModality)

/** An imported run that may correspond to today's planned session. */
@Immutable
data class ActivitySuggestionUi(
    val id: String,
    val title: String,
    val subtitle: String,
    val distance: String,
    val duration: String,
)
