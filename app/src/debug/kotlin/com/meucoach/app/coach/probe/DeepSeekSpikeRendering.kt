package com.meucoach.app.coach.probe

import com.meucoach.app.coach.litert.FactsDigest
import com.meucoach.app.coach.litert.PlanDigest
import com.meucoach.core.domain.coach.gateway.GatewayMeta
import com.meucoach.core.domain.coach.gateway.GatewayResult
import org.json.JSONArray
import org.json.JSONObject
import java.lang.reflect.Modifier

enum class SpikeResultFormat {
    DIGEST,
    RAW,
}

/**
 * Tool-result rendering for the spike's native arm: DIGEST mirrors the
 * production rendering (activity/history digest lines, plan/health labeled
 * digests, JSON envelope with order note for the rest); RAW always uses the
 * JSON envelope so the conditional JSON-bruto vs digest variation can be
 * measured. Only synthetic data is ever rendered here.
 */
object DeepSeekSpikeRendering {
    const val CLOUD_FACTS_MAX_CHARS: Int = 16_000
    const val FACT_TRUNCATED_MARKER = "[resultado truncado: há mais dados; refine a consulta ou use o cursor]"
    const val FACT_CAP_MARKER = "[resultados anteriores truncados por limite de contexto]"
    const val MAX_RENDER_DEPTH: Int = 12

    fun renderResult(tool: String, result: GatewayResult<*>, snapshotDate: String, format: SpikeResultFormat): String {
        if (format == SpikeResultFormat.DIGEST) {
            digestResult(tool, result, snapshotDate)?.let { return it }
        }
        return rawResult(tool, result)
    }

    private fun digestResult(tool: String, result: GatewayResult<*>, snapshotDate: String): String? {
        val meta = result.meta
        val pageMarker = if (meta.truncated) FACT_TRUNCATED_MARKER else ""
        listDigestBlock(tool, meta, result.data)?.let { digest ->
            return listOf(digest, pageMarker).filter { it.isNotEmpty() }.joinToString("\n")
        }
        FactsDigest.block(tool, meta.count, meta.truncated, result.data, snapshotDate)?.let { digest ->
            return listOf(digest, pageMarker).filter { it.isNotEmpty() }.joinToString("\n")
        }
        return null
    }

    private fun listDigestBlock(tool: String, meta: GatewayMeta, data: Any?): String? {
        if (tool !in setOf("search_activities", "get_training_history")) return null
        val source = if (tool == "get_training_history") fieldValue(data, "executions") else data
        val items = when (source) {
            is Iterable<*> -> source.filterNotNull()

            else -> if (source?.javaClass?.isArray == true) {
                (source as Array<*>).filterNotNull()
            } else {
                return null
            }
        }
        if (items.isEmpty()) return null
        val sorted = items.sortedByDescending { fieldString(it, "date") ?: "" }
        val truncNote = if (meta.truncated) ", há mais itens — refine a consulta ou use o cursor" else ""
        return buildString {
            append(
                "[ferramenta $tool — itens da mais recente para a mais antiga (mais recente primeiro), " +
                    "${meta.count} no total$truncNote]",
            )
            sorted.forEach { item ->
                append("\n- ${digestLine(tool, item)}")
            }
        }
    }

    private fun digestLine(tool: String, item: Any): String {
        val date = fieldString(item, "date") ?: "?"
        val modality = fieldString(item, "modality") ?: "?"
        val distance = fieldString(item, "distanceM") ?: "—"
        val duration = fieldString(item, "durationSec") ?: "—"
        return if (tool == "get_training_history") {
            val activityId = fieldString(item, "activityId") ?: "—"
            "$date | $modality | $distance m | ${duration}s | activityId $activityId"
        } else {
            val pace = fieldString(item, "averagePaceSecPerKm")?.toIntOrNull()?.let { PlanDigest.clockPace(it) } ?: "—"
            val heartRate = fieldString(item, "averageHeartRate") ?: "—"
            val maxHeartRate = fieldString(item, "maxHeartRate") ?: "—"
            val id = fieldString(item, "id") ?: "?"
            "$date | $modality | $distance m | ${duration}s | pace $pace | FC $heartRate bpm | " +
                "FC máx $maxHeartRate bpm | id $id"
        }
    }

    private fun rawResult(tool: String, result: GatewayResult<*>): String {
        val meta = result.meta
        val isList = result.data is Iterable<*> || result.data?.javaClass?.isArray == true
        val orderNote = if (isList) {
            "[ferramenta $tool: o item mais recente é o de data mais recente na lista; " +
                "compare as datas antes de afirmar qual é a última]\n"
        } else {
            ""
        }
        val pageMarker = if (meta.truncated) "\n$FACT_TRUNCATED_MARKER" else ""
        return orderNote + JSONObject()
            .put("tool", tool)
            .put("count", meta.count)
            .put("truncated", meta.truncated)
            .put("available", meta.available)
            .put("nextCursor", meta.nextCursor ?: JSONObject.NULL)
            .put("data", toJsonValue(result.data))
            .toString() + pageMarker
    }

    fun toJsonValue(value: Any?, depth: Int = 0): Any? = when {
        value == null -> JSONObject.NULL

        value is String || value is Boolean || value is Number -> value

        value is Enum<*> -> value.name

        depth >= MAX_RENDER_DEPTH -> value.toString()

        value is Map<*, *> -> JSONObject().apply {
            value.forEach { (key, entryValue) -> put(key.toString(), toJsonValue(entryValue, depth + 1)) }
        }

        value is Iterable<*> -> JSONArray(value.map { toJsonValue(it, depth + 1) })

        value.javaClass.isArray -> JSONArray((value as Array<*>).map { toJsonValue(it, depth + 1) })

        else -> JSONObject().apply {
            value.javaClass.declaredFields
                .filter { !it.isSynthetic && !Modifier.isStatic(it.modifiers) }
                .forEach { field ->
                    field.isAccessible = true
                    put(field.name, toJsonValue(field.get(value), depth + 1))
                }
        }
    }

    private fun fieldString(target: Any, name: String): String? = fieldValue(target, name)?.toString()

    private fun fieldValue(target: Any?, name: String): Any? {
        if (target == null) return null
        return runCatching {
            val field = target.javaClass.getDeclaredField(name)
            field.isAccessible = true
            field.get(target)
        }.getOrNull()
    }
}
