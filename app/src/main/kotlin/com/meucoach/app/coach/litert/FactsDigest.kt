package com.meucoach.app.coach.litert

/**
 * Digest renderers for structured Coach Livre tools (plan and health):
 * labeled lines instead of raw JSON, keeping the speaker focused on the
 * fields that matter. Returns null when no digest applies, so the engine's
 * JSON path stays for the remaining tools.
 */
internal object FactsDigest {

    fun block(tool: String, count: Int, truncated: Boolean, data: Any?, snapshotDate: String): String? =
        PlanDigest.block(tool, count, truncated, data, snapshotDate)
            ?: HealthDigest.block(tool, count, truncated, data)
}
