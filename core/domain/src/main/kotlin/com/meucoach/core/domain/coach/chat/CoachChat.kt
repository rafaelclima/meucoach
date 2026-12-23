package com.meucoach.core.domain.coach.chat

import java.time.Instant

/**
 * Pure conversation types of the Coach Livre (ADR 0097 §2.4/§2.5, CL-03).
 *
 * These are contract shapes only: persistence (Room v34, `traceJson`,
 * `CHAT`/`CHAT_SUMMARY` origins) is CL-04. A summary message is conversation
 * context, never a fact (D-15); absence is `null`, never zero.
 */
enum class CoachChatRole {
    USER,
    ASSISTANT,
    SUMMARY,
}

/** One turn of the continuous conversation. [body] is free pt-BR text. */
data class CoachChatMessage(val id: String, val role: CoachChatRole, val body: String, val createdAt: Instant) {
    init {
        require(id.isNotBlank()) { "Message id must not be blank" }
        require(body.isNotBlank()) { "Message body must not be blank" }
    }
}

/**
 * One closed trace entry of "Dados usados nesta resposta" (D-11): tool name,
 * result count and a period bucket only — never raw values, results or free
 * search text. [periodBucket] is `yyyy-MM` in the profile timezone, or
 * `null` when the query carried no date.
 */
data class CoachTraceEntry(val tool: String, val count: Int, val periodBucket: String? = null) {
    init {
        require(tool.isNotBlank()) { "Trace tool must not be blank" }
        require(count >= 0) { "Trace count must not be negative" }
        require(periodBucket == null || PERIOD_BUCKET.matches(periodBucket)) {
            "Trace period bucket must be yyyy-MM"
        }
    }

    companion object {
        private val PERIOD_BUCKET = Regex("""\d{4}-\d{2}""")
    }
}

/**
 * Minimal conversation state the planner works over: a stable id, the
 * profile timezone (all local dates are read in it) and the turns in
 * chronological order. Older turns stay reachable via `get_chat_history`;
 * the in-context window is decided by [ContextWindowPlanner] at creation.
 */
data class CoachChatConversation(
    val id: String,
    val timezone: String,
    val messages: List<CoachChatMessage> = emptyList(),
) {
    init {
        require(id.isNotBlank()) { "Conversation id must not be blank" }
        require(timezone.isNotBlank()) { "Conversation timezone must not be blank" }
    }

    /** The optional `CHAT_SUMMARY` context, when one exists (D-15). */
    val summary: CoachChatMessage? = messages.lastOrNull { it.role == CoachChatRole.SUMMARY }
}

/**
 * Automatic snapshot block of the prompt (date, timezone, optional athlete
 * name and stage). A profile without a name renders no name line at all —
 * never an empty placeholder (CL-03). This is context, not a personal fact:
 * personal numbers still come only from tool results (D-03).
 */
data class CoachContextSnapshot(
    val date: String,
    val timezone: String,
    val athleteName: String? = null,
    val stage: String? = null,
) {
    init {
        require(date.isNotBlank()) { "Snapshot date must not be blank" }
        require(timezone.isNotBlank()) { "Snapshot timezone must not be blank" }
    }

    fun render(): String = buildString {
        append("Hoje é $date ($timezone).")
        val name = athleteName?.trim().orEmpty()
        if (name.isNotEmpty()) append(" Atleta: $name.")
        val stageLine = stage?.trim().orEmpty()
        if (stageLine.isNotEmpty()) append(" Estágio atual: $stageLine.")
    }
}
