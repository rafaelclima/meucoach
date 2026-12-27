package com.meucoach.core.domain.coach.chat

import com.meucoach.core.coach.contract.CoachLivreTools
import java.time.LocalDate

/**
 * One tool fact of the cloud Coach Livre answer as the D-03 grounding
 * guardian (CP-07) will consume it (CP-02 decision for P0-1): the tool name,
 * the exact rendered result/content sent to the model, whether the call
 * failed (invalid/unknown/limit error -> never grounds a personal number)
 * and whether the result/page was truncated. Values are never logged.
 */
data class CloudFact(
    val tool: String,
    val content: String,
    val failed: Boolean = false,
    val truncated: Boolean = false,
) {
    init {
        require(tool.isNotBlank()) { "Cloud fact tool must not be blank" }
        require(content.isNotBlank()) { "Cloud fact content must not be blank" }
        if (!failed) {
            require(CoachLivreTools.byName(tool) != null) {
                "Successful cloud fact must come from one of the 15 read-only tools"
            }
        }
    }
}

/**
 * Grounding input of the final buffered turn (P0-1): the current question
 * (numbers in the question are allowed), the tool facts collected in this
 * answer and the optional calendar anchors rendered in the dynamic context
 * (today/yesterday/Monday as ISO dates, never a name). Only successful
 * read-only tool results are grounding sources; failed attempts are kept for
 * diagnostics/passback but excluded from [usableFacts]. Didactic examples and
 * the `calculate` tool remain allowed by guardian policy (CP-07), not by
 * widening facts here. [contextDates] are validated ISO dates and default to
 * empty so existing callers keep the exact CP-02 contract.
 */
data class CloudGroundingFacts(
    val question: String,
    val facts: List<CloudFact> = emptyList(),
    val contextDates: Set<String> = emptySet(),
) {
    init {
        require(question.isNotBlank()) { "Grounding question must not be blank" }
        require(contextDates.all { date -> runCatching { LocalDate.parse(date) }.isSuccess }) {
            "Grounding context dates must be ISO yyyy-MM-dd"
        }
    }

    val usableFacts: List<CloudFact> get() = facts.filterNot { it.failed }

    val factsTruncated: Boolean get() = facts.any { it.truncated }

    fun usableText(): String = usableFacts.joinToString("\n") { it.content }
}
