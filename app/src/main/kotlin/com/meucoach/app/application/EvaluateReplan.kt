package com.meucoach.app.application

import com.meucoach.core.data.repository.TrainingPlanRepository
import com.meucoach.core.domain.prescription.PlannedSession
import com.meucoach.core.domain.prescription.WeeklyPlan
import com.meucoach.core.domain.replan.PlanReplanner
import com.meucoach.core.domain.replan.ReplanIntent
import com.meucoach.core.domain.replan.ReplanResult
import com.meucoach.core.domain.replan.ReplanSuggestion
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject

sealed interface EvaluateReplanResult {
    /** A revision the user may accept; [diff] is only the future that changes. */
    data class Suggestion(val suggestion: ReplanSuggestion, val candidate: WeeklyPlan, val diff: List<ReplanChange>) :
        EvaluateReplanResult

    /** The week is already as it should be, or a guardrail blocks a revision. */
    data class NoChange(val reason: String) : EvaluateReplanResult

    /** There is no persisted week/profile to evaluate yet. */
    data class Unavailable(val reason: String) : EvaluateReplanResult
}

/**
 * App-facing evaluation of the current week. It only gathers the persisted
 * state and delegates the decision to the pure `PlanReplanner`; no training
 * rule is repeated here.
 */
class EvaluateReplan @Inject constructor(
    private val contexts: ReplanContextBuilder,
    private val plans: TrainingPlanRepository,
) {
    private val replanner = PlanReplanner()

    suspend operator fun invoke(explicit: Boolean, intent: ReplanIntent = ReplanIntent()): EvaluateReplanResult {
        val context = contexts.build(explicit, intent)
            ?: return EvaluateReplanResult.Unavailable(
                "Ainda não há uma semana planejada para ajustar.",
            )
        return when (val result = withContext(Dispatchers.Default) { replanner.evaluate(context.input) }) {
            is ReplanResult.Suggest -> EvaluateReplanResult.Suggestion(
                suggestion = result.suggestion,
                candidate = result.candidate,
                diff = withContext(Dispatchers.Default) {
                    replanDiff(context.record.plan, result.candidate, context.today)
                },
            )

            is ReplanResult.NoChange -> {
                // NoChange advances only the evaluated checkpoint; provenance and
                // the plan version remain untouched (ADR 0031).
                plans.captureEvaluationCheckpoint(
                    weekStart = context.record.plan.weekStart,
                    expectedVersion = context.record.version,
                    checkpoint = result.checkpoint,
                )
                EvaluateReplanResult.NoChange(result.reason)
            }
        }
    }

    /**
     * Eligible lost sessions offered by the Coach picker. The eligibility rule is
     * the replanner's own T1 rule; the UI never reimplements it.
     */
    suspend fun missedCandidates(): List<PlannedSession> {
        val context = contexts.build(explicit = false) ?: return emptyList()
        return withContext(Dispatchers.Default) { replanner.eligibleMissedSessions(context.input) }
    }
}
