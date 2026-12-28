package com.meucoach.app.ui.activities

import com.meucoach.core.data.repository.ImportJobSummary
import com.meucoach.core.model.ActivitySummary

data class ActivitiesUiState(
    val isLoading: Boolean = true,
    /** Friendly failure of the library streams; retry clears it (ARQ-03). */
    val loadError: String? = null,
    /** Filtered list in repository order; the screen groups it by month (PRD-14). */
    val activities: List<ActivitySummary> = emptyList(),
    /** Total activities in the library, before applying [filter]. */
    val totalActivityCount: Int = activities.size,
    /** Search/facet filter applied to the history (PRD-14). */
    val filter: ActivityHistoryFilter = ActivityHistoryFilter(),
    val recentImports: List<ImportJobSummary> = emptyList(),
    val isImporting: Boolean = false,
    val message: String? = null,
    /** One-time tip armed by the first accepted import; consumed on dismiss. */
    val showFirstImportTip: Boolean = false,
    /** Runs linked 1:1 to a planned session or execution (PRD-11). */
    val linkedActivityIds: Set<String> = emptySet(),
) {
    /** Queued/reading jobs and failures the user still has to act on. */
    val hasAttentionImports: Boolean
        get() = recentImports.any { it.status.needsAttention() }

    /** Pending imports stay above the history; finished ones live in the footer. */
    val importsAtTop: Boolean
        get() = hasAttentionImports

    /** Search/filter controls only make sense once the library has content (PRD-14). */
    val showFilterBar: Boolean
        get() = !isLoading && loadError == null && totalActivityCount > 0

    /** Library has runs but the active filter matched none of them. */
    val isFilterEmpty: Boolean
        get() = showFilterBar && activities.isEmpty() && filter.isActive

    /** First-import tip stays out of active filter results/empty state. */
    val showFirstImportTipCard: Boolean
        get() = showFirstImportTip && !filter.isActive && activities.isNotEmpty()
}
