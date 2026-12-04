package com.meucoach.app.ui.activities

import com.meucoach.core.model.ActivitySummary
import java.time.YearMonth
import java.time.ZoneId

/** One month of the activity log, newest activity first inside the month. */
internal data class ActivityMonthSection(val month: YearMonth, val activities: List<ActivitySummary>) {
    val count: Int
        get() = activities.size

    val totalDistanceMeters: Double
        get() = activities.sumOf { it.distance.meters }
}

/**
 * Groups the already-loaded activity log by local month. Presentation-only: the
 * totals come from the canonical distances and no training rule is applied here.
 */
internal fun activityMonthSections(activities: List<ActivitySummary>, zoneId: ZoneId): List<ActivityMonthSection> =
    activities
        .sortedByDescending { it.startTime }
        .groupBy { YearMonth.from(it.startTime.atZone(zoneId).toLocalDate()) }
        .map { (month, items) -> ActivityMonthSection(month = month, activities = items) }
        .sortedByDescending { it.month }
