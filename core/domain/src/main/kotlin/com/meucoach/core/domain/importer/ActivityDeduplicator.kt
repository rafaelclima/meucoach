package com.meucoach.core.domain.importer

import com.meucoach.core.model.ActivitySource
import com.meucoach.core.model.ImportedActivity
import com.meucoach.core.model.Sport
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Removes duplicates that arrive from more than one import format.
 *
 * Matching follows the data-model tolerance: start within one second, duration
 * within two seconds and distance within one percent (at least one meter).
 * Distance is only compared when both files state one (ADR 0101): two runs
 * without distance remain compatible, but a missing distance never matches a
 * measured distance because the formats cannot be proven to describe the same
 * session. RUNNING and TREADMILL are compatible sports (ADR 0085): a lossy export that
 * dropped the treadmill marker must still match the canonical treadmill file.
 * When two adapters describe the same run, FIT wins over TCX, which wins over
 * GPX. Within one source the candidate with more samples is kept.
 */
class ActivityDeduplicator {
    fun deduplicate(activities: List<ImportedActivity>): List<ImportedActivity> {
        val groups = mutableListOf<MutableList<ImportedActivity>>()
        for (activity in activities) {
            val matching = groups.firstOrNull { group -> group.any { sameActivity(it, activity) } }
            if (matching == null) {
                groups += mutableListOf(activity)
            } else {
                matching += activity
            }
        }
        return groups
            .map { candidates -> candidates.maxWith(preference) }
            .sortedBy { it.startTime }
    }

    /**
     * True when [candidate] should replace [current] as the canonical activity.
     *
     * [currentSampleCount] lets persistence pass the stored sample count when
     * the current activity was loaded without its samples.
     */
    fun isPreferred(
        candidate: ImportedActivity,
        current: ImportedActivity,
        currentSampleCount: Int = current.samples.size,
    ): Boolean {
        val sourceComparison = sourcePriority(candidate.source).compareTo(sourcePriority(current.source))
        if (sourceComparison != 0) return sourceComparison > 0
        val sampleComparison = candidate.samples.size.compareTo(currentSampleCount)
        if (sampleComparison != 0) return sampleComparison > 0
        return candidate.parserVersion > current.parserVersion
    }

    /** True when both adapters describe the same session within the data-model tolerance. */
    fun matches(first: ImportedActivity, second: ImportedActivity): Boolean = sameActivity(first, second)

    fun keyOf(activity: ImportedActivity): ActivityDeduplicationKey = ActivityDeduplicationKey(
        startEpochSecond = activity.startTime.epochSecond,
        sport = activity.sport,
        durationSec = activity.durationSec,
        distanceM = activity.distanceM?.roundToInt(),
    )

    private fun sameActivity(first: ImportedActivity, second: ImportedActivity): Boolean {
        if (!sportsCompatible(first.sport, second.sport)) return false
        if (abs(first.startTime.epochSecond - second.startTime.epochSecond) > 1) return false
        if (abs(first.durationSec - second.durationSec) > 2) return false
        val firstDistance = first.distanceM
        val secondDistance = second.distanceM
        if (firstDistance == null || secondDistance == null) {
            return firstDistance == null && secondDistance == null
        }
        val distanceTolerance = max(1.0, max(firstDistance, secondDistance) * 0.01)
        return abs(firstDistance - secondDistance) <= distanceTolerance
    }

    /**
     * RUNNING and TREADMILL describe the same run across formats (ADR 0085):
     * a FIT treadmill file and a GPX that lost its type must still match, or
     * the same session imports twice and doubles the dose.
     */
    private fun sportsCompatible(first: Sport, second: Sport): Boolean = first == second ||
        (first in RUNNING_FAMILY && second in RUNNING_FAMILY)

    private fun sourcePriority(source: ActivitySource): Int = when (source) {
        ActivitySource.FIT -> 5
        ActivitySource.TCX -> 4
        ActivitySource.GPX -> 3
        ActivitySource.HEALTH_CONNECT -> 2
        ActivitySource.MANUAL -> 1
    }

    private val preference: Comparator<ImportedActivity> =
        compareBy<ImportedActivity> { sourcePriority(it.source) }
            .thenBy { it.samples.size }
            .thenBy { it.parserVersion }
}

private val RUNNING_FAMILY = setOf(Sport.RUNNING, Sport.TREADMILL)

data class ActivityDeduplicationKey(
    val startEpochSecond: Long,
    val sport: Sport,
    val durationSec: Int,
    val distanceM: Int?,
)
