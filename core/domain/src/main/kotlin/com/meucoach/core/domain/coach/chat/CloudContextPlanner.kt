package com.meucoach.core.domain.coach.chat

import com.meucoach.core.coach.contract.CoachLivrePrompts
import com.meucoach.core.coach.contract.CoachLivreTools
import kotlin.math.ceil

/**
 * Calibratable context budget of the cloud Coach Livre (ADR 0099 DP-08,
 * CP-02/CP-06a). Declared defaults come from the CP-01 candidate and smoke:
 * ~32k context, 3.5 chars/token conservative calibration, 1200 output
 * reserve, 500 margin and 8 tokens of per-message overhead.
 *
 * Calibration evidence (CP-06a, 26/12/2026):
 * - Declared estimate used here: [DEFAULT_CHARS_PER_TOKEN] = 3.5 chars/token,
 *   deliberately conservative and aligned with the proxy default.
 * - CP-01 paid smoke (4 synthetic scenarios x A+B, 1 run, aggregate only):
 *   arm A prompt 21,965 / completion 1,410, cache hit 14,336 / miss 7,629
 *   (65.27%); arm B prompt 27,453 / completion 1,492, cache hit 22,016 /
 *   miss 5,437 (80.20%); the 15-tool JSON schema is 7,280 chars today
 *   (7,286 chars in the spike, ~2,082 estimated tokens per tools round at
 *   3.5 chars/token).
 * - Exact per-request chars/token is **NOT VERIFIABLE** (NÃO VERIFICÁVEL)
 *   from the aggregate smoke: the spike did not record per-request rendered
 *   chars alongside `usage`, so no precise rate is invented here. Keep the
 *   conservative declared 3.5 rate until CP-08 measures `usage` plus
 *   chars/request before changing it.
 *
 * The rate is a declared estimate, not an exact tokenizer; `usage` returned
 * by the provider is the cache/token evidence source (never string
 * comparison). Validation rejects non-positive context/rate and negative
 * reserves; `0` is a valid reserve (absence is not confused with zero).
 */
data class CloudContextBudget(
    val contextMaxTokens: Int = DEFAULT_CONTEXT_TOKENS,
    val charsPerToken: Double = DEFAULT_CHARS_PER_TOKEN,
    val outputReserveTokens: Int = DEFAULT_OUTPUT_RESERVE_TOKENS,
    val marginTokens: Int = DEFAULT_MARGIN_TOKENS,
    val messageOverheadTokens: Int = DEFAULT_MESSAGE_OVERHEAD_TOKENS,
) {
    init {
        require(contextMaxTokens > 0) { "contextMaxTokens must be positive" }
        require(charsPerToken > 0.0 && charsPerToken.isFinite()) { "charsPerToken must be positive" }
        require(outputReserveTokens >= 0) { "outputReserveTokens must not be negative" }
        require(marginTokens >= 0) { "marginTokens must not be negative" }
        require(messageOverheadTokens >= 0) { "messageOverheadTokens must not be negative" }
    }

    fun estimateTokens(text: String): Int = if (text.isEmpty()) 0 else ceil(text.length / charsPerToken).toInt()

    companion object {
        const val DEFAULT_CONTEXT_TOKENS: Int = 32_000
        const val DEFAULT_CHARS_PER_TOKEN: Double = 3.5
        const val DEFAULT_OUTPUT_RESERVE_TOKENS: Int = 1200
        const val DEFAULT_MARGIN_TOKENS: Int = 500
        const val DEFAULT_MESSAGE_OVERHEAD_TOKENS: Int = 8
    }
}

/** Planned initial cloud context: stable prefix, cut history, final snapshot+question. */
data class CloudContextPlan(
    val messages: List<CloudMessage>,
    val historyIncluded: Int,
    val historyDropped: Int,
    val estimatedPromptTokens: Int,
    val estimatedTotalTokens: Int,
    val fits: Boolean,
)

/**
 * Builds the initial context of the cloud native loop (CP-02/CP-06a): fixed
 * system prompt and tools first, conversation history chronological (oldest
 * dropped first, contiguous newest suffix), and the dynamic snapshot +
 * current question only in the final user message (stable cache prefix).
 * The athlete name stays out of the cloud snapshot — name only via
 * `get_profile` when relevant. Summary turns render as system context
 * labelled "contexto, nunca fato" (D-15) and never become grounding facts.
 * The current question is never cut: when the fixed blocks overflow, the
 * plan reports `fits=false` instead of trimming it.
 *
 * When history is cut (`historyDropped > 0`), the final user message carries
 * a deterministic orientation with the included/dropped turn counts telling
 * the model to consult `get_chat_history` for older turns instead of
 * pretending memory. Old turns are rendered only from their stored role/body
 * (no date, id, snapshot or random order), so the prefix is byte-reproducible
 * across requests and consecutive turns until the new tail. Prefix stability
 * is a prerequisite for provider caching, not proof of a cache hit: the
 * cache evidence is the measured `prompt_cache_hit_tokens` in `usage`
 * (best-effort at the provider, never promised 100%).
 */
object CloudContextPlanner {
    private const val SUMMARY_PREFIX: String = "Resumo (contexto, nunca fato): "
    private const val MAX_ORIENTATION_PASSES: Int = 8

    fun plan(
        conversation: CoachChatConversation,
        snapshot: CoachContextSnapshot,
        question: String,
        systemPrompt: String = CoachLivrePrompts.CLOUD_SYSTEM,
        toolsJson: String = CoachLivreTools.cloudToolsJson(),
        budget: CloudContextBudget = CloudContextBudget(),
    ): CloudContextPlan {
        require(systemPrompt.isNotBlank()) { "Cloud system prompt must not be blank" }
        require(question.isNotBlank()) { "Cloud question must not be blank" }
        val snapshotText = snapshot.copy(athleteName = null).render()
        val baseFinal = finalUserText(snapshotText, question)
        val baseFixed = fixedTokens(systemPrompt, toolsJson, baseFinal, budget)
        val resolved = if (baseFixed > budget.contextMaxTokens) {
            ResolvedHistory(selected = emptyList(), usedTokens = 0, finalUserText = baseFinal)
        } else {
            val initial = selectHistory(
                all = conversation.messages,
                historyBudget = budget.contextMaxTokens - baseFixed,
                budget = budget,
            )
            if (initial.selected.size == conversation.messages.size) {
                ResolvedHistory(initial.selected, initial.usedTokens, baseFinal)
            } else {
                resolveCutHistory(
                    all = conversation.messages,
                    snapshotText = snapshotText,
                    question = question,
                    systemPrompt = systemPrompt,
                    toolsJson = toolsJson,
                    budget = budget,
                    initial = initial,
                )
            }
        }
        val messages = buildList {
            add(CloudMessage.System(systemPrompt))
            resolved.selected.forEach { turn ->
                add(
                    when (turn.role) {
                        CoachChatRole.USER -> CloudMessage.User(turn.body)
                        CoachChatRole.ASSISTANT -> CloudMessage.Assistant(content = turn.body)
                        CoachChatRole.SUMMARY -> CloudMessage.System(SUMMARY_PREFIX + turn.body)
                    },
                )
            }
            add(CloudMessage.User(resolved.finalUserText))
        }
        val promptTokens = budget.estimateTokens(systemPrompt) +
            budget.estimateTokens(toolsJson) +
            resolved.usedTokens +
            budget.estimateTokens(resolved.finalUserText) +
            2 * budget.messageOverheadTokens
        val totalTokens = promptTokens + budget.outputReserveTokens + budget.marginTokens
        return CloudContextPlan(
            messages = messages,
            historyIncluded = resolved.selected.size,
            historyDropped = conversation.messages.size - resolved.selected.size,
            estimatedPromptTokens = promptTokens,
            estimatedTotalTokens = totalTokens,
            fits = totalTokens <= budget.contextMaxTokens,
        )
    }

    /**
     * Conservative prompt-token estimate of a complete request (tools fixed by
     * the proxy + every message, including passback assistant/tool calls and
     * per-message overhead). Used by the cloud engine to enforce the
     * calibrated budget on every loop round, not only on the initial plan.
     */
    fun estimateRequestPromptTokens(
        messages: List<CloudMessage>,
        budget: CloudContextBudget = CloudContextBudget(),
        toolsJson: String = CoachLivreTools.cloudToolsJson(),
    ): Int = budget.estimateTokens(toolsJson) + messages.sumOf { message ->
        budget.messageOverheadTokens + budget.estimateTokens(estimateText(message))
    }

    /** True when the estimated request plus output reserve and margin fits the budget. */
    fun fitsInBudget(
        messages: List<CloudMessage>,
        budget: CloudContextBudget = CloudContextBudget(),
        toolsJson: String = CoachLivreTools.cloudToolsJson(),
    ): Boolean = estimateRequestPromptTokens(messages, budget, toolsJson) +
        budget.outputReserveTokens + budget.marginTokens <= budget.contextMaxTokens

    private fun resolveCutHistory(
        all: List<CoachChatMessage>,
        snapshotText: String,
        question: String,
        systemPrompt: String,
        toolsJson: String,
        budget: CloudContextBudget,
        initial: HistorySelection,
    ): ResolvedHistory {
        var included = initial.selected.size
        var dropped = all.size - included
        var finalText = cutOrientationText(snapshotText, question, included, dropped)
        var passes = 0
        while (passes < MAX_ORIENTATION_PASSES) {
            val fixed = fixedTokens(systemPrompt, toolsJson, finalText, budget)
            val historyBudget = (budget.contextMaxTokens - fixed).coerceAtLeast(0)
            val next = selectHistory(all, historyBudget, budget)
            val nextIncluded = next.selected.size
            val nextDropped = all.size - nextIncluded
            if (nextIncluded == included && nextDropped == dropped) {
                return ResolvedHistory(next.selected, next.usedTokens, finalText)
            }
            included = nextIncluded
            dropped = nextDropped
            finalText = cutOrientationText(snapshotText, question, included, dropped)
            passes++
        }
        val fallbackText = cutOrientationTextWithoutCounts(snapshotText, question)
        val fixed = fixedTokens(systemPrompt, toolsJson, fallbackText, budget)
        val historyBudget = (budget.contextMaxTokens - fixed).coerceAtLeast(0)
        val fallbackSelection = selectHistory(all, historyBudget, budget)
        return ResolvedHistory(fallbackSelection.selected, fallbackSelection.usedTokens, fallbackText)
    }

    private fun selectHistory(
        all: List<CoachChatMessage>,
        historyBudget: Int,
        budget: CloudContextBudget,
    ): HistorySelection {
        val selected = mutableListOf<CoachChatMessage>()
        var used = 0
        for (turn in all.asReversed()) {
            val cost = budget.messageOverheadTokens + budget.estimateTokens(historyText(turn))
            if (used + cost > historyBudget) break
            selected += turn
            used += cost
        }
        selected.reverse()
        return HistorySelection(selected, used)
    }

    private fun fixedTokens(
        systemPrompt: String,
        toolsJson: String,
        finalUserText: String,
        budget: CloudContextBudget,
    ): Int = budget.estimateTokens(systemPrompt) +
        budget.estimateTokens(toolsJson) +
        budget.estimateTokens(finalUserText) +
        2 * budget.messageOverheadTokens +
        budget.outputReserveTokens +
        budget.marginTokens

    private fun finalUserText(snapshotText: String, question: String): String =
        "$snapshotText\nPergunta atual do atleta: $question"

    private fun cutOrientationText(snapshotText: String, question: String, included: Int, dropped: Int): String =
        finalUserText(snapshotText, question) +
            "\nHistórico: $included turno(s) incluído(s); $dropped turno(s) antigo(s) cortado(s) por orçamento. " +
            "Para fatos de turnos antigos que não aparecem acima, consulte get_chat_history antes de responder; " +
            "não presuma nem invente memória."

    private fun cutOrientationTextWithoutCounts(snapshotText: String, question: String): String =
        finalUserText(snapshotText, question) +
            "\nParte do histórico antigo foi cortada por orçamento. " +
            "Para fatos de turnos antigos que não aparecem acima, consulte get_chat_history antes de responder; " +
            "não presuma nem invente memória."

    private fun historyText(turn: CoachChatMessage): String =
        if (turn.role == CoachChatRole.SUMMARY) SUMMARY_PREFIX + turn.body else turn.body

    private fun estimateText(message: CloudMessage): String = when (message) {
        is CloudMessage.System -> message.content

        is CloudMessage.User -> message.content

        is CloudMessage.Tool -> message.toolCallId + message.content

        is CloudMessage.Assistant -> buildString {
            message.content?.let(::append)
            message.toolCalls.forEach { call ->
                append(call.id)
                append(call.name)
                append(call.argumentsJson)
            }
        }
    }

    private data class HistorySelection(val selected: List<CoachChatMessage>, val usedTokens: Int)

    private data class ResolvedHistory(
        val selected: List<CoachChatMessage>,
        val usedTokens: Int,
        val finalUserText: String,
    )
}
