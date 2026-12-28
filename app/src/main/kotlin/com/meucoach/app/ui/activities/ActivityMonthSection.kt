package com.meucoach.app.ui.activities

import com.meucoach.core.model.ActivitySummary
import java.time.YearMonth
import java.time.ZoneId

/** One month of the activity log, newest activity first inside the month. */
internal data class ActivityMonthSection(val month: YearMonth, val activities: List<ActivitySummary>) {
    val count: Int
        get() = activities.size

    /** Runs whose file actually carried a distance; placeholder zeros never count. */
    val knownDistanceCount: Int
        get() = activities.count { it.hasDistance }

    /** Sum of the known distances only; zero when no run in the month measured one. */
    val totalDistanceMeters: Double
        get() = activities.filter { it.hasDistance }.sumOf { it.distance.meters }

    /** Sum of every run duration in the month, in seconds. */
    val totalDurationSec: Int
        get() = activities.sumOf { it.durationSec }
}

/** Runs emitted for a month: all of them when fully expanded, else the preview cap. */
internal fun ActivityMonthSection.visibleActivities(fullyExpanded: Boolean): List<ActivitySummary> =
    if (fullyExpanded || activities.size <= MONTH_PREVIEW_LIMIT) {
        activities
    } else {
        activities.take(MONTH_PREVIEW_LIMIT)
    }

internal fun ActivityMonthSection.remainingCount(fullyExpanded: Boolean): Int =
    activities.size - visibleActivities(fullyExpanded).size

internal const val MONTH_PREVIEW_LIMIT = 10

/**
 * Groups the already-loaded activity log by local month in each activity's own
 * zone, matching the detail screen. Presentation-only: the totals come from the
 * canonical distances and no training rule is applied here.
 */
internal fun activityMonthSections(activities: List<ActivitySummary>): List<ActivityMonthSection> = activities
    .sortedByDescending { it.startTime }
    .groupBy { YearMonth.from(it.startTime.atZone(ZoneId.of(it.zoneId)).toLocalDate()) }
    .map { (month, items) -> ActivityMonthSection(month = month, activities = items) }
    .sortedByDescending { it.month }
