package com.meucoach.app.ui.coach

import java.util.Locale

/**
 * External/cloud model display names for the provenance badge (ADR 0099 §2.3).
 * Independent of [com.meucoach.app.coach.CoachModelCatalog]: cloud model ids
 * are pinned by the proxy and never depend on the local model catalog.
 */
internal object CoachExternalModelLabels {
    private val labels: Map<String, String> = mapOf(
        "deepseek-flash" to "DeepSeek",
        "deepseek-v4-pro" to "DeepSeek V4 Pro",
    )

    /** Known external display name, or null for unknown/missing ids. */
    fun displayName(modelId: String?): String? = labels[modelId?.trim()?.lowercase(Locale.ROOT) ?: return null]
}
