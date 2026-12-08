package com.meucoach.app.replan

import com.meucoach.app.application.EvaluateReplanResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * A save-triggered evaluation plus the presentation flag it was produced with.
 *
 * [explicit] is true only when the user changed something that must be offered
 * even if automatic suggestions are suppressed (e.g. day preferences).
 */
data class ProfilePlanEvaluation(val result: EvaluateReplanResult, val explicit: Boolean)

/**
 * Hands the result of a save-triggered plan evaluation to the Profile screen.
 *
 * It is intentionally in-memory: a suggestion can always be rebuilt from the
 * persisted week/checkpoint, while a one-shot `NoChange` notice is not repeated
 * forever. The store carries presentation state, never a training decision.
 */
@Singleton
class ProfilePlanEvaluationStore @Inject constructor() {
    private val mutableResult = MutableStateFlow<ProfilePlanEvaluation?>(null)
    val result: StateFlow<ProfilePlanEvaluation?> = mutableResult.asStateFlow()

    fun publish(result: EvaluateReplanResult, explicit: Boolean) {
        mutableResult.value = ProfilePlanEvaluation(result = result, explicit = explicit)
    }

    /** Returns the pending evaluation once and clears it. */
    fun consume(): ProfilePlanEvaluation? {
        val current = mutableResult.value
        mutableResult.value = null
        return current
    }

    fun clear() {
        mutableResult.value = null
    }
}
