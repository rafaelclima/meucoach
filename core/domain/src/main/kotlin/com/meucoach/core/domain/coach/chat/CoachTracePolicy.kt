package com.meucoach.core.domain.coach.chat

import com.meucoach.core.domain.coach.gateway.GatewayMeta

/**
 * Closed trace policy of the Coach Livre (D-11, CL-03): "Dados usados nesta
 * resposta" records only tool name + result count + period bucket
 * (`yyyy-MM` in the profile timezone). Raw values, results and free search
 * text never enter the trace — an activity id, a knowledge topic or a chat
 * search term cannot appear here by construction.
 */
object CoachTracePolicy {

    fun entry(call: CoachToolCall, meta: GatewayMeta): CoachTraceEntry = CoachTraceEntry(
        tool = call.tool,
        count = meta.count,
        periodBucket = periodBucketOf(call),
    )

    fun entries(calls: List<Pair<CoachToolCall, GatewayMeta>>): List<CoachTraceEntry> =
        calls.map { (call, meta) -> entry(call, meta) }

    /**
     * Derived bucket of the query's own dates (already validated ISO local
     * dates): the month of `from`, else `weekStart`, else `date`. Queries
     * without any date trace a `null` bucket. Search text is never read.
     */
    fun periodBucketOf(call: CoachToolCall): String? {
        val from = when (call) {
            is CoachToolCall.SearchActivities -> call.query.from
            is CoachToolCall.GetHealth -> call.query.from
            is CoachToolCall.GetTrainingHistory -> call.query.from
            is CoachToolCall.GetWeather -> call.query.from
            is CoachToolCall.GetChatHistory -> call.query.from
            is CoachToolCall.GetPlan -> call.query.weekStart
            is CoachToolCall.GetTrainingState -> call.query.date
            else -> null
        }
        return from?.takeIf { it.length >= 7 }?.substring(0, 7)
    }

    /**
     * Minimal dependency-free JSON for `traceJson` (CL-04 persists it):
     * tool names come from the closed tool set and buckets are `yyyy-MM`,
     * so no escaping surface exists. Shape:
     * `[{"tool":"get_health","count":3,"period":"2026-12"}]`.
     */
    fun toJson(entries: List<CoachTraceEntry>): String = entries.joinToString(
        separator = ",",
        prefix = "[",
        postfix = "]",
    ) { entry ->
        buildString {
            append("{\"tool\":\"")
            append(entry.tool)
            append("\",\"count\":")
            append(entry.count)
            append(",\"period\":")
            if (entry.periodBucket == null) {
                append("null")
            } else {
                append("\"")
                append(entry.periodBucket)
                append("\"")
            }
            append("}")
        }
    }
}
