package com.meucoach.core.domain.coach

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * One persisted turn of the Coach conversation (ADR 0054, Room v20; single table since v21/ADR 0055).
 *
 * The table holds validated Coach prose plus the athlete's own typed turns
 * (`You`, Room v22/ADR 0056): the question next to the answer keeps the file
 * a conversation instead of an archive. `System` (adjustment events) stays
 * ephemeral — those events already have canonical sources.
 */
sealed interface ChatTurn {
    val id: String
    val createdAt: Instant

    data class Coach(
        override val id: String,
        val title: String,
        val body: String,
        val bullets: List<String>,
        override val createdAt: Instant,
        val origin: Origin,
        /** Only set for `SUMMARY` turns; the week the narrative covers. */
        val weekStart: LocalDate? = null,
        /**
         * Motor context that produced the validated text. `null` means the
         * context is unknown (legacy row the migration could not match); a
         * missing hash never hides a turn, it only skips the dedupe filters.
         */
        val inputsHash: String? = null,
        /** Transport/model that produced the validated turn; null on legacy rows. */
        val provenance: CoachProvenance? = null,
        /**
         * Closed D-11 trace JSON (`CoachTracePolicy.toJson`) of a Coach Livre
         * `CHAT` answer; `null` on legacy turns, which predate Room v34.
         * Never a gateway DTO field: the trace lives only in DB/export.
         */
        val traceJson: String? = null,
    ) : ChatTurn

    /**
     * A typed question or report from the athlete (ADR 0056).
     *
     * The persisted body is the parser-sanitized text (trimmed, capped),
     * never the raw keystrokes, and it never travels to the proxy: only
     * `intent + slots` leave the device. Visibility rules never hide it.
     */
    data class You(override val id: String, val body: String, override val createdAt: Instant) : ChatTurn

    /**
     * `CHAT`/`CHAT_SUMMARY` are the Coach Livre origins (Room v34, ADR 0097):
     * free-conversation answers and the single conversation-context summary
     * (context only, never a fact — D-15). Both are written with
     * `weekStart = null` and `inputsHash = null`, so they never take part in
     * the legacy unique indexes `(origin, weekStart)`/`(origin, inputsHash)`.
     */
    enum class Origin { EXPLAIN, REVIEW, SUMMARY, ANSWER, CHAT, CHAT_SUMMARY }
}

/**
 * Visibility rules of the Coach history (PRD decisions 17/25), applied to the
 * persisted turns.
 *
 * The current explanation and the closed week shown in the review card are
 * already on screen; repeating them in the archive adds noise. The `REVIEW`
 * turn is also the same narrative as its summary, so the summary hides the
 * turn with the same `inputsHash`. Newest first; ties keep summaries before
 * messages, as the archive did before the single table.
 */
object ChatTurns {
    fun visibleTurns(
        turns: List<ChatTurn>,
        currentExplainHash: String? = null,
        currentReviewWeek: LocalDate? = null,
    ): List<ChatTurn> {
        val summarizedHashes = turns
            .filterIsInstance<ChatTurn.Coach>()
            .filter { it.origin == ChatTurn.Origin.SUMMARY }
            .mapNotNull { it.inputsHash }
            .toSet()
        return turns
            .filterNot { turn ->
                turn is ChatTurn.Coach && hides(turn, summarizedHashes, currentExplainHash, currentReviewWeek)
            }
            .sortedWith(
                compareByDescending<ChatTurn> { it.createdAt }
                    .thenBy { if (it is ChatTurn.Coach && it.origin == ChatTurn.Origin.SUMMARY) 0 else 1 },
            )
    }

    /**
     * Today's thread for the main feed (Fase 2a).
     *
     * Only the conversational turns (`You` + `ANSWER`) of [today] in the
     * profile zone, oldest first. Explanations, reviews and summaries keep
     * their own cards/sheets and never join the thread, so the feed does not
     * duplicate what is already on screen.
     */
    fun todayTurns(turns: List<ChatTurn>, today: LocalDate, zone: ZoneId): List<ChatTurn> = turns
        .filter { it.dateInZone(zone) == today && it.isConversational() }
        .sortedBy { it.createdAt }

    /** One day of history, oldest turn first so it reads as a thread. */
    data class DayGroup(val date: LocalDate, val turns: List<ChatTurn>)

    /**
     * History grouped by day for "Conversas anteriores" (Fase 2a).
     *
     * Days newest first; turns inside each day oldest first. The copy never
     * promises model memory: it is a local file, not a brain.
     */
    fun groupByDay(turns: List<ChatTurn>, zone: ZoneId): List<DayGroup> = turns
        .groupBy { it.dateInZone(zone) }
        .map { (date, dayTurns) -> DayGroup(date, dayTurns.sortedBy { it.createdAt }) }
        .sortedByDescending { it.date }

    /**
     * Last conversational turns of today for the prompt context (Fase 2b).
     * Never crosses days: only [today] in [zone], oldest first, capped.
     */
    fun recentOfDay(
        turns: List<ChatTurn>,
        today: LocalDate,
        zone: ZoneId,
        max: Int = MAX_RECENT_TURNS,
    ): List<ChatTurn> = todayTurns(turns, today, zone).takeLast(max.coerceAtLeast(0))

    private fun ChatTurn.dateInZone(zone: ZoneId): LocalDate = createdAt.atZone(zone).toLocalDate()

    // Legacy feed scope only: `CHAT` joins the conversational thread in the
    // Coach Livre UI (CL-05); until then the deterministic feed/prompt keep
    // reading `ANSWER` turns, while `CHAT` stays reachable via the archive
    // (`visibleTurns`/`groupByDay`) and `get_chat_history`.
    private fun ChatTurn.isConversational(): Boolean = when (this) {
        is ChatTurn.You -> true
        is ChatTurn.Coach -> origin == ChatTurn.Origin.ANSWER
    }

    const val MAX_RECENT_TURNS = 4

    private fun hides(
        turn: ChatTurn.Coach,
        summarizedHashes: Set<String>,
        currentExplainHash: String?,
        currentReviewWeek: LocalDate?,
    ): Boolean = when (turn.origin) {
        ChatTurn.Origin.EXPLAIN ->
            currentExplainHash != null && turn.inputsHash == currentExplainHash

        ChatTurn.Origin.REVIEW ->
            turn.inputsHash != null && turn.inputsHash in summarizedHashes

        ChatTurn.Origin.SUMMARY ->
            currentReviewWeek != null && turn.weekStart == currentReviewWeek

        ChatTurn.Origin.ANSWER -> false

        // Coach Livre turns are the continuous conversation itself: never
        // hidden by the legacy "already on screen" rules. The summary is
        // context (D-15), shown in the archive like a legacy SUMMARY.
        ChatTurn.Origin.CHAT, ChatTurn.Origin.CHAT_SUMMARY -> false
    }
}
