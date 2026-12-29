package com.meucoach.core.data.prescription

import com.meucoach.core.domain.prescription.HeartRateTarget
import com.meucoach.core.domain.prescription.PaceTarget
import com.meucoach.core.domain.prescription.PrescriptionTargets
import com.meucoach.core.domain.prescription.TargetKind
import com.meucoach.core.model.Pace
import org.json.JSONArray
import org.json.JSONObject

/** JSON round-trip for prescription targets and ID lists inside Room columns. */
internal object PrescriptionJson {
    fun targetsToJson(targets: PrescriptionTargets): String {
        val root = JSONObject()
        targets.pace?.let { pace ->
            root.put("paceFastSecPerKm", pace.fast.secondsPerKm)
            root.put("paceSlowSecPerKm", pace.slow.secondsPerKm)
        }
        targets.heartRate?.let { heartRate ->
            root.put("heartRateMinBpm", heartRate.minBpm)
            heartRate.maxBpm?.let { root.put("heartRateMaxBpm", it) }
        }
        targets.zone?.let { root.put("zone", it) }
        targets.distanceKm?.let { root.put("distanceKm", it) }
        targets.rpe?.let { root.put("rpe", it) }
        root.put("primary", targets.primary.name)
        targets.warmupPace?.let { putPace(root, "warmupPace", it) }
        targets.cooldownPace?.let { putPace(root, "cooldownPace", it) }
        if (targets.blockPaces.isNotEmpty()) {
            root.put(
                "blockPaces",
                JSONArray().apply {
                    targets.blockPaces.forEach { blockPace ->
                        put(blockPace?.let(::paceToJson) ?: JSONObject.NULL)
                    }
                },
            )
        }
        return root.toString()
    }

    private fun putPace(root: JSONObject, prefix: String, pace: PaceTarget) {
        root.put("${prefix}FastSecPerKm", pace.fast.secondsPerKm)
        root.put("${prefix}SlowSecPerKm", pace.slow.secondsPerKm)
    }

    private fun paceToJson(pace: PaceTarget): JSONObject = JSONObject().apply {
        put("fastSecPerKm", pace.fast.secondsPerKm)
        put("slowSecPerKm", pace.slow.secondsPerKm)
    }

    private fun paceTargetOrNull(fast: Int?, slow: Int?): PaceTarget? =
        if (fast != null && slow != null && fast > 0 && slow >= fast) {
            PaceTarget(
                fast = Pace.fromSecondsPerKm(fast),
                slow = Pace.fromSecondsPerKm(slow),
            )
        } else {
            null
        }

    private fun paceFromJson(root: JSONObject, prefix: String): PaceTarget? = paceTargetOrNull(
        root.optNullableInt("${prefix}FastSecPerKm"),
        root.optNullableInt("${prefix}SlowSecPerKm"),
    )

    fun targetsFromJson(json: String?): PrescriptionTargets {
        if (json.isNullOrBlank()) return PrescriptionTargets(primary = TargetKind.RPE)
        val root = runCatching { JSONObject(json) }.getOrElse {
            return PrescriptionTargets(primary = TargetKind.RPE)
        }
        val pace = paceFromJson(root, "pace")
        val minBpm = root.optNullableInt("heartRateMinBpm")
        val maxBpm = root.optNullableInt("heartRateMaxBpm")
        val heartRate = if (minBpm != null && (maxBpm == null || maxBpm >= minBpm)) {
            HeartRateTarget(minBpm = minBpm, maxBpm = maxBpm)
        } else {
            null
        }
        val distance = if (root.has("distanceKm") && !root.isNull("distanceKm")) {
            root.getDouble("distanceKm")
        } else {
            null
        }
        val rpe = root.optNullableInt("rpe")
        return PrescriptionTargets(
            pace = pace,
            heartRate = heartRate,
            zone = if (root.has("zone") && !root.isNull("zone")) root.getString("zone") else null,
            distanceKm = distance,
            rpe = rpe,
            primary = primaryFrom(root, pace, heartRate, rpe),
            blockPaces = blockPacesFromJson(root),
            warmupPace = paceFromJson(root, "warmupPace"),
            cooldownPace = paceFromJson(root, "cooldownPace"),
        )
    }

    private fun blockPacesFromJson(root: JSONObject): List<PaceTarget?> {
        if (!root.has("blockPaces") || root.isNull("blockPaces")) return emptyList()
        val array = root.optJSONArray("blockPaces") ?: return emptyList()
        return List(array.length()) { index ->
            if (array.isNull(index)) {
                null
            } else {
                array.optJSONObject(index)?.let { entry ->
                    paceTargetOrNull(
                        entry.optNullableInt("fastSecPerKm"),
                        entry.optNullableInt("slowSecPerKm"),
                    )
                }
            }
        }
    }

    /**
     * Rows persisted before the precedence field decode from content (easy and
     * quality share the same blob; HR-first matches the most common easy case
     * and old PLANNED rows are re-evaluated with policy-fresh targets through
     * the prescription inputs hash).
     */
    private fun primaryFrom(root: JSONObject, pace: PaceTarget?, heartRate: HeartRateTarget?, rpe: Int?): TargetKind {
        val stored = if (root.has("primary") && !root.isNull("primary")) root.optString("primary") else null
        if (stored != null) runCatching { TargetKind.valueOf(stored) }.getOrNull()?.let { return it }
        return when {
            heartRate != null -> TargetKind.HEART_RATE
            pace != null -> TargetKind.PACE
            rpe != null -> TargetKind.RPE
            else -> TargetKind.RPE
        }
    }

    fun idsToJson(ids: List<String>): String = JSONArray(ids).toString()

    fun idsFromJson(json: String): List<String> {
        val array = runCatching { JSONArray(json) }.getOrElse { return emptyList() }
        return List(array.length()) { index -> array.getString(index) }
    }

    private fun JSONObject.optNullableInt(name: String): Int? = if (has(name) && !isNull(name)) getInt(name) else null
}
