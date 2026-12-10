package com.meucoach.app.ui.coach

import com.meucoach.core.domain.coach.ChatTurn

/**
 * Short feed window (P1): the main tab keeps the day opening + plan and only
 * the last [maxExchanges] conversational exchanges. The full thread is never
 * deleted — it stays in `chat_turns` and opens in the history sheet.
 *
 * A question and its answer are grouped together, so the cut never leaves an
 * answer without the question that produced it. A standalone coach turn (for
 * example an automatic run analysis) counts as one exchange on its own.
 */
internal const val MAX_FEED_EXCHANGES = 2

internal fun feedTail(turns: List<ChatTurn>, maxExchanges: Int = MAX_FEED_EXCHANGES): List<ChatTurn> {
    if (turns.isEmpty() || maxExchanges <= 0) return emptyList()
    val exchanges = mutableListOf<MutableList<ChatTurn>>()
    var pendingQuestion: ChatTurn.You? = null
    turns.forEach { turn ->
        when (turn) {
            is ChatTurn.You -> {
                pendingQuestion?.let { exchanges += mutableListOf(it) }
                pendingQuestion = turn
            }

            is ChatTurn.Coach -> {
                val pair = mutableListOf<ChatTurn>()
                pendingQuestion?.let {
                    pair += it
                    pendingQuestion = null
                }
                pair += turn
                exchanges += pair
            }
        }
    }
    pendingQuestion?.let { exchanges += mutableListOf(it) }
    // An older question without an answer is historical noise in the short
    // feed; it stays in the full history sheet. The latest orphan is kept so
    // its "Tentar de novo" remains reachable.
    val complete = exchanges.filterIndexed { index, group ->
        group.any { it is ChatTurn.Coach } || index == exchanges.lastIndex
    }
    return complete.takeLast(maxExchanges).flatten()
}

/**
 * In-flight exchanges follow the same short window, but the exchange that
 * owns the apply attachment is pinned so the card never jumps to the end after
 * the athlete keeps chatting. The pinned item keeps its chronological place.
 */
internal fun feedExchanges(
    exchanges: List<FreeExchange>,
    pinnedId: String?,
    maxExchanges: Int = MAX_FEED_EXCHANGES,
): List<FreeExchange> {
    if (exchanges.size <= maxExchanges || maxExchanges <= 0) return exchanges
    val tail = exchanges.takeLast(maxExchanges)
    if (pinnedId == null || tail.any { it.id == pinnedId }) return tail
    val pinned = exchanges.firstOrNull { it.id == pinnedId } ?: return tail
    val kept = tail.takeLast((maxExchanges - 1).coerceAtLeast(0))
    return (kept + pinned).sortedBy { exchange -> exchanges.indexOf(exchange) }
}
