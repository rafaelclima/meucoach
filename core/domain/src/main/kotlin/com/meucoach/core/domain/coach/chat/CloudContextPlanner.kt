package com.meucoach.core.domain.coach.chat

import com.meucoach.core.coach.contract.CoachLivrePrompts
import com.meucoach.core.coach.contract.CoachLivreTools
import kotlin.math.ceil

/**
 * Calibratable context budget of the cloud Coach Livre (ADR 0099 DP-08,
 * CP-02). Declared defaults come from the CP-01 candidate and smoke:
 * ~32k context, 3.5 chars/token conservative calibration, 1200 output
 * reserve and 500 margin. The rate is a declared estimate, not an exact
 * tokenizer; CP-06a calibrates it against real `usage` before changing it.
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
 * Builds the initial context of the cloud native loop (CP-02): fixed system
 * prompt and tools first, conversation history chronological (oldest
 * dropped first), and the dynamic snapshot + current question only in the
 * final user message (stable cache prefix). The athlete name stays out of
 * the cloud snapshot — name only via `get_profile` when relevant. Summary
 * turns render as system context labelled "contexto, nunca fato" (D-15).
 * The current question is never cut: when the fixed blocks overflow, the
 * plan reports `fits=false` instead of trimming it.
 */
object CloudContextPlanner {
    private const val SUMMARY_PREFIX: String = "Resumo (contexto, nunca fato): "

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
        val finalUserText = "$snapshotText\nPergunta atual do atleta: $question"
        val fixedTokens = budget.estimateTokens(systemPrompt) +
            budget.estimateTokens(toolsJson) +
            budget.estimateTokens(finalUserText) +
            budget.outputReserveTokens +
            budget.marginTokens
        val fits = fixedTokens <= budget.contextMaxTokens
        val historyBudget = if (fits) budget.contextMaxTokens - fixedTokens else 0
        val selected = mutableListOf<CoachChatMessage>()
        var used = 0
        for (turn in conversation.messages.asReversed()) {
            val cost = budget.messageOverheadTokens + budget.estimateTokens(historyText(turn))
            if (used + cost > historyBudget) break
            selected += turn
            used += cost
        }
        selected.reverse()
        val messages = buildList {
            add(CloudMessage.System(systemPrompt))
            selected.forEach { turn ->
                add(
                    when (turn.role) {
                        CoachChatRole.USER -> CloudMessage.User(turn.body)
                        CoachChatRole.ASSISTANT -> CloudMessage.Assistant(content = turn.body)
                        CoachChatRole.SUMMARY -> CloudMessage.System(SUMMARY_PREFIX + turn.body)
                    },
                )
            }
            add(CloudMessage.User(finalUserText))
        }
        val promptTokens = budget.estimateTokens(systemPrompt) +
            budget.estimateTokens(toolsJson) +
            used +
            budget.estimateTokens(finalUserText)
        return CloudContextPlan(
            messages = messages,
            historyIncluded = selected.size,
            historyDropped = conversation.messages.size - selected.size,
            estimatedPromptTokens = promptTokens,
            estimatedTotalTokens = promptTokens + budget.outputReserveTokens + budget.marginTokens,
            fits = fits,
        )
    }

    private fun historyText(turn: CoachChatMessage): String =
        if (turn.role == CoachChatRole.SUMMARY) SUMMARY_PREFIX + turn.body else turn.body
}
