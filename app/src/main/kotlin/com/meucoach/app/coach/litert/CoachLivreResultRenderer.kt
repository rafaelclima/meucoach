package com.meucoach.app.coach.litert

import com.meucoach.core.domain.coach.gateway.GatewayMeta
import com.meucoach.core.domain.coach.gateway.GatewayResult
import java.lang.reflect.Modifier

/**
 * Compact rendering of one read-only gateway result as tool facts sent back
 * to the model (extracted from the local engine without behavior change and
 * shared with the cloud engine): digest lines for activity/history lists,
 * plan and health; JSON fallback for the remaining tools. Every result
 * carries a truncation marker when the gateway page was cut. Values are
 * never logged here.
 */
internal object CoachLivreResultRenderer {
    private const val MAX_RENDER_DEPTH = 12
    private const val FACT_TRUNCATED_MARKER = "[resultado truncado: há mais dados; refine a consulta ou use o cursor]"
    private val DIGEST_TOOLS = setOf("search_activities", "get_training_history")

    fun render(tool: String, result: GatewayResult<*>, snapshotDate: String): String {
        val meta = result.meta
        val pageMarker = if (meta.truncated) FACT_TRUNCATED_MARKER + "\n" else ""
        // Activity/history lists render as engine-labeled digest lines
        // (newest first) instead of raw JSON: on device the model kept
        // selecting the second JSON item as "the last one" despite ordering
        // notes and recency markers, so the competing raw list is gone.
        digestListBlock(tool, meta, result.data)?.let { digest ->
            return buildString {
                append(digest)
                append("\n")
                append(pageMarker)
            }.trimEnd()
        }
        // Plan and health results render as labeled digest lines: raw plan
        // JSON overflowed the facts cap and hid later sessions, and the raw
        // nested get_health check-in was ignored by the speaker even when the
        // trace showed the tool ran.
        FactsDigest.block(tool, meta.count, meta.truncated, result.data, snapshotDate)?.let { digest ->
            return buildString {
                append(digest)
                append("\n")
                append(pageMarker)
            }.trimEnd()
        }
        // Other list results carry an explicit recency rule: on-device the
        // speaker repeatedly picked the second item as "the last one"
        // instead of comparing dates. The planner sees the same annotation.
        val isList = result.data is Iterable<*> || result.data?.javaClass?.isArray == true
        val orderNote = if (isList) {
            "[ferramenta $tool: o item mais recente é o de data mais recente na lista; " +
                "compare as datas antes de afirmar qual é a última]\n"
        } else {
            ""
        }
        return buildString {
            append(orderNote)
            append("{\"tool\":")
            appendJsonString(tool)
            append(",\"count\":")
            append(meta.count)
            append(",\"truncated\":")
            append(meta.truncated)
            append(",\"available\":")
            append(meta.available)
            append(",\"nextCursor\":")
            appendValue(meta.nextCursor)
            append(",\"data\":")
            appendValue(result.data)
            append("}")
            append("\n")
            append(pageMarker)
        }.trimEnd()
    }

    /**
     * Digest-only rendering for activity/history lists: one labeled line per
     * item, newest first (ISO dates sort lexicographically), carrying the
     * activity id the planner needs for a follow-up detail call. Returns
     * null for non-digest tools or empty lists (JSON path stays).
     */
    private fun digestListBlock(tool: String, meta: GatewayMeta, data: Any?): String? {
        if (tool !in DIGEST_TOOLS) return null
        val source = if (tool == "get_training_history") {
            data?.let { fieldValue(it, "executions") }
        } else {
            data
        }
        val items = when (source) {
            is Iterable<*> -> source.filterNotNull()
            else -> if (source?.javaClass?.isArray == true) (source as Array<*>).filterNotNull() else return null
        }
        if (items.isEmpty()) return null
        val sorted = items.sortedByDescending { fieldString(it, "date") ?: "" }
        val truncNote = if (meta.truncated) ", há mais itens — refine a consulta ou use o cursor" else ""
        return buildString {
            append(
                "[ferramenta $tool — itens da mais recente para a mais antiga " +
                    "(mais recente primeiro), ${meta.count} no total$truncNote]",
            )
            sorted.forEach { item ->
                append("\n- ${digestLine(tool, item)}")
            }
        }
    }

    private fun digestLine(tool: String, item: Any): String {
        val date = fieldString(item, "date") ?: "?"
        val modality = fieldString(item, "modality") ?: "?"
        val distance = fieldString(item, "distanceM")?.let { "$it m" } ?: "—"
        val duration = fieldString(item, "durationSec") ?: "—"
        return if (tool == "get_training_history") {
            val activityId = fieldString(item, "activityId") ?: "—"
            "$date | $modality | $distance | ${duration}s | activityId $activityId"
        } else {
            val pace = paceText(item)
            val heartRate = fieldString(item, "averageHeartRate") ?: "—"
            val maxHeartRate = fieldString(item, "maxHeartRate") ?: "—"
            val id = fieldString(item, "id") ?: "?"
            "$date | $modality | $distance | ${duration}s | pace $pace | FC $heartRate bpm | " +
                "FC máx $maxHeartRate bpm | id $id"
        }
    }

    /**
     * Pace in clock form only ("5:00/km"): the form runners actually use.
     * Precomputing it removes the conversion the speaker kept getting wrong
     * on device ("3 minutos por km" for 300 s/km, r32–r37), and the raw
     * seconds equivalence is kept out of the facts entirely — useless to
     * runners and a waste of prompt; the planner converts from the user's
     * own numbers when it needs seconds for calculate.
     */
    private fun paceText(item: Any): String {
        val pace = fieldString(item, "averagePaceSecPerKm")?.toIntOrNull() ?: return "—"
        return PlanDigest.clockPace(pace)
    }

    private fun fieldString(target: Any, name: String): String? = fieldValue(target, name)?.toString()

    private fun fieldValue(target: Any, name: String): Any? = runCatching {
        val field = target.javaClass.getDeclaredField(name)
        field.isAccessible = true
        field.get(target)
    }.getOrNull()

    private fun StringBuilder.appendValue(value: Any?, depth: Int = 0) {
        when {
            value == null -> append("null")

            value is String -> appendJsonString(value)

            value is Boolean || value is Number -> append(value.toString())

            value is Enum<*> -> appendJsonString(value.name)

            depth >= MAX_RENDER_DEPTH -> appendJsonString("…")

            value is Map<*, *> -> {
                append("{")
                value.entries.joinToString(",") { (key, entryValue) ->
                    buildString {
                        appendJsonString(key.toString())
                        append(":")
                        appendValue(entryValue, depth + 1)
                    }
                }.also { append(it) }
                append("}")
            }

            value is Iterable<*> -> append(
                value.joinToString(",", "[", "]") { item ->
                    buildString { appendValue(item, depth + 1) }
                },
            )

            value.javaClass.isArray -> {
                val items = (value as Array<*>).toList()
                append(
                    items.joinToString(",", "[", "]") { item ->
                        buildString { appendValue(item, depth + 1) }
                    },
                )
            }

            else -> {
                val fields = value.javaClass.declaredFields
                    .filter { !it.isSynthetic && !Modifier.isStatic(it.modifiers) }
                append(
                    fields.joinToString(",", "{", "}") { field ->
                        field.isAccessible = true
                        buildString {
                            appendJsonString(field.name)
                            append(":")
                            appendValue(field.get(value), depth + 1)
                        }
                    },
                )
            }
        }
    }

    private fun StringBuilder.appendJsonString(value: String) {
        append('"')
        value.forEach { character ->
            when (character) {
                '"' -> append("\\\"")

                '\\' -> append("\\\\")

                '\n' -> append("\\n")

                '\r' -> append("\\r")

                '\t' -> append("\\t")

                else -> {
                    if (character < ' ') {
                        append("\\u")
                        append(character.code.toString(16).padStart(4, '0'))
                    } else {
                        append(character)
                    }
                }
            }
        }
        append('"')
    }
}
