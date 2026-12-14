package com.meucoach.core.model

/**
 * Which planning engine owns the athlete's current phase (ADR 0087).
 *
 * [START_TO_RUN] is the beginner walk-run phase and never receives quality,
 * long runs or strides. [STANDARD] keeps every existing rule of the engine.
 * In Phase A the stage is persisted in DataStore; Room v29 only arrives in
 * Phase B.
 */
enum class TrainingStage {
    STANDARD,
    START_TO_RUN,
}

/**
 * Result of the short pre-Start triage (O-8).
 *
 * The answer is informational: a [POSITIVE] result shows the medical guidance
 * and is persisted with its date/version, but it never blocks the athlete's
 * opt-in. The app does not diagnose and the athlete can answer again after an
 * evaluation.
 */
enum class TriageResult {
    NOT_ANSWERED,
    CLEAR,
    POSITIVE,
}
