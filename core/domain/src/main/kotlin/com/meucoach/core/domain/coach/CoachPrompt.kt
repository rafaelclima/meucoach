package com.meucoach.core.domain.coach

import com.meucoach.core.model.TrainingStage

/**
 * Payload contracts of the legacy remote Coach path (proxy), kept intact in
 * the CL-08 local slice until the D-05 soak removes proxy/token from the APK.
 * The Coach Livre path never builds these types.
 */
data class CoachSessionSummary(val date: String, val type: String, val durationMin: Int?, val status: String)

data class CoachRawResponse(
    val title: String,
    val body: String,
    val bullets: List<String> = emptyList(),
    val suggestedAction: String? = null,
    val sections: List<CoachSection> = emptyList(),
    val factsUsed: List<String> = emptyList(),
    /** Transport/model that produced this raw response, when known. */
    val provenance: CoachProvenance? = null,
)

data class CoachResponse(
    val title: String,
    val body: String,
    val bullets: List<String>,
    val suggestedAction: String? = null,
    val sections: List<CoachSection> = emptyList(),
    val factsUsed: List<String> = emptyList(),
    /** Provenance travels through validation so the UI can label the turn. */
    val provenance: CoachProvenance? = null,
)

data class CoachPrompt(
    val engineVersion: String,
    val inputsHash: String,
    val locale: String,
    val weeklyMinutes: Int,
    val executedMinutes: Int?,
    val adherenceRatio: Double?,
    val sessions: List<CoachSessionSummary>,
    val rationale: String,
    val ruleIds: List<String>,
    val confidence: String,
    /** Stage context (ADR 0087); standard keeps the existing prompt cache. */
    val trainingStage: TrainingStage = TrainingStage.STANDARD,
    val startToRunWeek: Int? = null,
)

data class CoachReviewAdherence(
    val planned: Int,
    val done: Int,
    val verified: Int,
    val manual: Int,
    val legacy: Int,
    val skipped: Int,
    val percent: Int?,
)

data class CoachReviewVolume(val plannedMin: Int?, val executedMin: Int?, val extraMin: Int?, val percentOfPlan: Int?)

data class CoachReviewQuality(val planned: Int, val kept: Int, val downgraded: Int)

data class CoachReviewReadiness(val measuredDays: Int, val averageScore: Int?, val redDays: Int)

data class CoachReviewSleep(val measuredNights: Int, val averageMinutes: Int?, val shortNights: Int)

data class CoachReviewIntensity(val easyPercent: Int, val sessions: Int)

data class CoachReviewPrompt(
    val inputsHash: String,
    val locale: String,
    val weekStart: String,
    val weekEnd: String,
    val status: String,
    val adherence: CoachReviewAdherence?,
    val volume: CoachReviewVolume?,
    val quality: CoachReviewQuality?,
    val readiness: CoachReviewReadiness?,
    val sleep: CoachReviewSleep?,
    val intensity: CoachReviewIntensity?,
    val observations: List<String>,
    val ruleIds: List<String>,
    val confidence: String,
    /** Stage context (ADR 0087); standard keeps the existing review cache. */
    val trainingStage: TrainingStage = TrainingStage.STANDARD,
    val startToRunWeek: Int? = null,
)
