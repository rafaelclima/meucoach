package com.meucoach.core.domain.coach.chat

import kotlin.math.ceil

/**
 * Context budget of the Coach Livre two-pass design (ADR 0097 §2.4, plano
 * v0.3 §4.3 as revised in CL-03 with the CL-01 measurements).
 *
 * The original §4.3 table assumed native tool calling (system + 15 tool
 * declarations ≤ 700 tokens). The CL-01 spike measured those declarations
 * at ~1.609 tokens (~3.9 chars/token) and native tool calling failed, so
 * the revised budget is per pass: pass 1 pays for the compact planner
 * schema (PLANNER_FIXED_MAX), pass 2 (the speaker)
 * never receives tool declarations and pays for system + snapshot + summary
 * + recent turns + cumulative tool facts + output. Tool facts are
 * cumulative across rounds, not per round (audit N-02).
 *
 * Token counting before sending does not exist in the LiteRT-LM AAR 0.20.1
 * (CL-01 §5.1): the planner estimates from rendered text with a declared
 * calibration ([CHARS_PER_TOKEN], deliberately below the measured 3.9 so
 * the estimate overstates cost) plus the [MARGIN_TOKENS] reserve. It never
 * claims exact counts.
 */
object CoachContextBudget {
    /** Conservative context of the artifacts measured in CL-01 (§5.4). */
    const val CONTEXT_TOKENS: Int = 4096

    /** Declared calibration: chars/token, below the measured ~3.9 (CL-01). */
    const val CHARS_PER_TOKEN: Double = 3.5

    /**
     * Pass 2 fixed block: speaker system prompt (CL-03 renders ~596 est.).
     * Revised in CL-09 (25/12/2026) from 650 to 680 after the pace-format
     * rule joined the speaker prompt (measured 669 est.), then to 700 after
     * the sleep hours-and-minutes rule (measured 698 est. with a name), then
     * to 820 after the brazilian-humanizer voice clauses (measured 801 est.
     * with a name); [RECENT_TURNS_MAX] drops 700 to 600 in the same revision
     * so the full speaker budget still sums under the 4096 context with the
     * margin intact.
     */
    const val SPEAKER_SYSTEM_MAX: Int = 820

    /** Automatic snapshot block (date, timezone, name, stage). */
    const val SNAPSHOT_MAX: Int = 120

    /** Optional `CHAT_SUMMARY` context block (D-15: context, never a fact). */
    const val SUMMARY_MAX: Int = 250

    /**
     * Recent conversation turns kept in context. Revised 700 to 600 when
     * the speaker ceiling rose to 820 (humanizer voice clauses): oldest
     * turns are cut first, so this is the block that absorbs the rebalance.
     */
    const val RECENT_TURNS_MAX: Int = 600

    /** Tool facts of the current answer, cumulative over all rounds. */
    const val TOOL_FACTS_MAX: Int = 1000

    /** Output reserve of the speaker pass (§4.7: 800 in a 4.096 context). */
    const val OUTPUT_RESERVE: Int = 800

    /** Planner (pass 1) output reserve: a compact JSON plan is far shorter. */
    const val PLANNER_OUTPUT_RESERVE: Int = 256

    /** Tokenizer-uncertainty margin that must always remain (gate G4). */
    const val MARGIN_TOKENS: Int = 500

    /**
     * Pass 1 fixed block ceiling: planner system + compact tool schema.
     * The CL-03 schema renders well under the ~1.609 tokens of the verbose
     * CL-01 declarations; the test suite pins its rendered size. Revised in
     * CL-09 (23/12/2026) from 1400 to 1500 after the schema gained typed
     * numeric bounds and enum values in the grammar (measured 1465 est.),
     * then to 1600 with the anti-restriction planner rule (measured
     * 1541 est.); the runtime planner total still reserves output 256 +
     * margin 500 inside the 4096 context (see [planPlannerContext]).
     */
    const val PLANNER_FIXED_MAX: Int = 1600

    fun estimateTokens(text: String): Int = if (text.isEmpty()) {
        0
    } else {
        ceil(text.length / CHARS_PER_TOKEN).toInt()
    }
}

/**
 * Result of planning one pass context. [fits] is false only when the fixed
 * blocks plus the current question alone exceed the budget: the planner
 * then reports the overflow instead of silently cutting the question.
 */
data class PlannedContext(
    val recentTurns: List<CoachChatMessage>,
    val summaryIncluded: Boolean,
    val estimatedTokens: Int,
    val fits: Boolean,
)

/**
 * Builds the context of one pass at conversation creation (CL-01 §5.3: a
 * live `Conversation` is never truncated in the middle; older history stays
 * reachable through `get_chat_history`).
 *
 * Cut order (least important first): oldest recent turns, then the summary.
 * The current question is never cut. Tool facts are measured by the caller
 * as rendered text and are trimmed oldest-first by the caller when the
 * cumulative facts block overflows; here they only consume budget.
 */
object ContextWindowPlanner {

    fun planSpeakerContext(
        snapshot: CoachContextSnapshot,
        systemPrompt: String,
        summary: CoachChatMessage?,
        recentTurns: List<CoachChatMessage>,
        currentQuestion: String,
        toolFactsText: String = "",
    ): PlannedContext {
        val budget = CoachContextBudget
        val fixed = budget.estimateTokens(systemPrompt) +
            budget.estimateTokens(snapshot.render()) +
            budget.estimateTokens(currentQuestion) +
            budget.estimateTokens(toolFactsText) +
            budget.OUTPUT_RESERVE +
            budget.MARGIN_TOKENS
        if (fixed > budget.CONTEXT_TOKENS) {
            return PlannedContext(emptyList(), summaryIncluded = false, estimatedTokens = fixed, fits = false)
        }
        var remaining = budget.CONTEXT_TOKENS - fixed
        val turnsBudget = minOf(remaining, budget.RECENT_TURNS_MAX)
        val selected = newestFitting(recentTurns, turnsBudget)
        remaining -= selected.sumOf { TURN_OVERHEAD + CoachContextBudget.estimateTokens(it.body) }
        val summaryTokens = summary?.let { TURN_OVERHEAD + budget.estimateTokens(it.body) } ?: 0
        val includeSummary = summary != null &&
            summaryTokens <= minOf(remaining, budget.SUMMARY_MAX)
        val total = fixed +
            selected.sumOf { TURN_OVERHEAD + budget.estimateTokens(it.body) } +
            if (includeSummary) summaryTokens else 0
        return PlannedContext(
            recentTurns = selected,
            summaryIncluded = includeSummary,
            estimatedTokens = total,
            fits = true,
        )
    }

    fun planPlannerContext(
        plannerPrompt: String,
        plannerSchema: String,
        snapshot: CoachContextSnapshot,
        recentTurns: List<CoachChatMessage>,
        currentQuestion: String,
    ): PlannedContext {
        val budget = CoachContextBudget
        val fixed = budget.estimateTokens(plannerPrompt) +
            budget.estimateTokens(plannerSchema) +
            budget.estimateTokens(snapshot.render()) +
            budget.estimateTokens(currentQuestion) +
            budget.PLANNER_OUTPUT_RESERVE +
            budget.MARGIN_TOKENS
        if (fixed > budget.CONTEXT_TOKENS) {
            return PlannedContext(emptyList(), summaryIncluded = false, estimatedTokens = fixed, fits = false)
        }
        val turnsBudget = minOf(budget.CONTEXT_TOKENS - fixed, budget.RECENT_TURNS_MAX)
        val selected = newestFitting(recentTurns, turnsBudget)
        val total = fixed + selected.sumOf { TURN_OVERHEAD + budget.estimateTokens(it.body) }
        return PlannedContext(selected, summaryIncluded = false, estimatedTokens = total, fits = true)
    }

    /** Newest turns that fit [budgetTokens], returned in chronological order. */
    private fun newestFitting(turns: List<CoachChatMessage>, budgetTokens: Int): List<CoachChatMessage> {
        var remaining = budgetTokens
        val picked = mutableListOf<CoachChatMessage>()
        for (turn in turns.asReversed()) {
            val cost = TURN_OVERHEAD + CoachContextBudget.estimateTokens(turn.body)
            if (cost > remaining) break
            picked += turn
            remaining -= cost
        }
        return picked.asReversed()
    }

    /** Per-turn rendering overhead (role label, separators) in estimated tokens. */
    private const val TURN_OVERHEAD: Int = 8
}
