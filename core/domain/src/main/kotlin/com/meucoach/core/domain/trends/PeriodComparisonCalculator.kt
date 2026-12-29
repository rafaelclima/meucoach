package com.meucoach.core.domain.trends

import com.meucoach.core.model.ActivityModality
import com.meucoach.core.model.ActivitySummary
import com.meucoach.core.model.Pace
import com.meucoach.core.model.Sport
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import kotlin.math.roundToInt

/**
 * Descriptive comparison of two local-date windows using only imported running
 * summaries (`RUNNING`/`TREADMILL`). No new physiological rule is created:
 * volume and weekly normalization are arithmetic, heart rate and pace reuse the
 * per-run averages already shown by Trends, and meters per beat is the existing
 * economy proxy (speed in m/min divided by average heart rate).
 *
 * Missing measurements remain `null`. Pace and economy are split by declared
 * modality (ADR 0085); runs without a declared modality stay in volume and
 * average heart rate only, never in an outdoor/treadmill series.
 */
class PeriodComparisonCalculator {
    fun compare(
        activities: List<ActivitySummary>,
        periodA: ComparisonPeriod,
        periodB: ComparisonPeriod,
        zoneId: ZoneId,
        today: LocalDate,
    ): PeriodComparison = PeriodComparison(
        a = summarize(activities, periodA, zoneId, today),
        b = summarize(activities, periodB, zoneId, today),
    )

    fun summarize(
        activities: List<ActivitySummary>,
        period: ComparisonPeriod,
        zoneId: ZoneId,
        today: LocalDate,
    ): PeriodSummary {
        require(!period.start.isAfter(today)) { "Comparison period must start on or before today" }
        val isPartial = period.endInclusive.isAfter(today)
        val coveredUntil = if (isPartial) today else period.endInclusive
        var firstRunDate: LocalDate? = null
        val entries = activities.mapNotNull { activity ->
            val modality = activity.runningModalityOrNull() ?: return@mapNotNull null
            val date = activity.startTime.atZone(zoneId).toLocalDate()
            val first = firstRunDate
            if (!date.isAfter(today) && (first == null || date.isBefore(first))) {
                firstRunDate = date
            }
            val inPeriod = !date.isBefore(period.start) && !date.isAfter(coveredUntil)
            if (inPeriod) RunEntry(activity, date, modality) else null
        }
        return summarizeEntries(
            entries = entries,
            firstRunDate = firstRunDate,
            period = period,
            today = today,
        )
    }

    /**
     * Summarizes several calendar months in one local-date pass. Each requested
     * month returns exactly the same summary as [summarize] for that month.
     */
    fun summarizeMonths(
        activities: List<ActivitySummary>,
        months: Collection<YearMonth>,
        zoneId: ZoneId,
        today: LocalDate,
    ): Map<YearMonth, PeriodSummary> {
        val requested = months.distinct()
        if (requested.isEmpty()) return emptyMap()
        val periods = requested.associateWith { ComparisonPeriod.ofMonth(it) }
        periods.values.forEach { period ->
            require(!period.start.isAfter(today)) { "Comparison period must start on or before today" }
        }
        val requestedMonths = requested.toSet()
        var firstRunDate: LocalDate? = null
        val entriesByMonth = mutableMapOf<YearMonth, MutableList<RunEntry>>()
        activities.forEach { activity ->
            val modality = activity.runningModalityOrNull() ?: return@forEach
            val date = activity.startTime.atZone(zoneId).toLocalDate()
            if (date.isAfter(today)) return@forEach
            val first = firstRunDate
            if (first == null || date.isBefore(first)) {
                firstRunDate = date
            }
            val month = YearMonth.from(date)
            if (month in requestedMonths) {
                entriesByMonth.getOrPut(month) { mutableListOf() }
                    .add(RunEntry(activity, date, modality))
            }
        }
        return requested.associateWith { month ->
            summarizeEntries(
                entries = entriesByMonth[month].orEmpty(),
                firstRunDate = firstRunDate,
                period = periods.getValue(month),
                today = today,
            )
        }
    }

    private fun summarizeEntries(
        entries: List<RunEntry>,
        firstRunDate: LocalDate?,
        period: ComparisonPeriod,
        today: LocalDate,
    ): PeriodSummary {
        val isPartial = period.endInclusive.isAfter(today)
        val coveredUntil = if (isPartial) today else period.endInclusive
        val elapsedDays = ChronoUnit.DAYS.between(period.start, coveredUntil).toInt() + 1
        val startedOn = firstRunDate?.takeIf {
            it.isAfter(period.start) && !it.isAfter(coveredUntil)
        }
        val exposureStart = startedOn ?: period.start
        val exposureDays = (ChronoUnit.DAYS.between(exposureStart, coveredUntil).toInt() + 1)
            .coerceIn(1, elapsedDays)
        return PeriodSummary(
            period = period,
            elapsedDays = elapsedDays,
            isPartial = isPartial,
            volume = volume(entries),
            heartRate = heartRate(entries),
            outdoor = modality(entries, ActivityModality.OUTDOOR),
            treadmill = modality(entries, ActivityModality.TREADMILL),
            exposureDays = exposureDays,
            startedOn = startedOn,
        )
    }

    private fun volume(entries: List<RunEntry>): VolumeSummary {
        val activities = entries.map { it.activity }
        val withDistance = activities.filter { it.hasDistance && it.distance.meters > 0.0 }
        val distanceKm = if (withDistance.isEmpty()) null else withDistance.sumOf { it.distance.kilometers }
        return VolumeSummary(
            runs = activities.size,
            activeDays = entries.map { it.date }.distinct().size,
            runsWithDistance = withDistance.size,
            distanceKm = distanceKm,
            totalDurationSec = activities.takeIf { it.isNotEmpty() }?.sumOf { it.durationSec },
            longestDistanceKm = withDistance.maxOfOrNull { it.distance.kilometers },
        )
    }

    private fun heartRate(entries: List<RunEntry>): HeartRateSummary {
        val values = entries.mapNotNull { it.activity.averageHeartRate }
        return HeartRateSummary(
            runs = values.size,
            averageBpm = values.takeIf { it.isNotEmpty() }?.average()?.roundToInt(),
        )
    }

    private fun modality(entries: List<RunEntry>, expected: ActivityModality): ModalitySummary {
        val activities = entries.filter { it.modality == expected }.map { it.activity }
        val paceValues = activities.mapNotNull { it.averagePace?.secondsPerKm }
        val averagePace = paceValues.takeIf { it.isNotEmpty() }
            ?.average()
            ?.roundToInt()
            ?.let(Pace::fromSecondsPerKm)
        val efficiencies = entries
            .filter { it.modality == expected }
            .mapNotNull { entry ->
                val pace = entry.activity.averagePace ?: return@mapNotNull null
                val heartRate = entry.activity.averageHeartRate ?: return@mapNotNull null
                PaceHeartRatePoint(entry.date, pace, heartRate).efficiencyMetersPerBeat
            }
        return ModalitySummary(
            runs = activities.size,
            paceRuns = paceValues.size,
            averagePace = averagePace,
            efficiencyRuns = efficiencies.size,
            efficiencyMetersPerBeat = efficiencies.takeIf { it.isNotEmpty() }?.average(),
        )
    }

    private fun ActivitySummary.runningModalityOrNull(): ActivityModality? = when {
        sport != Sport.RUNNING && sport != Sport.TREADMILL -> null
        modality != ActivityModality.UNKNOWN -> modality
        sport == Sport.TREADMILL -> ActivityModality.TREADMILL
        else -> ActivityModality.UNKNOWN
    }

    private data class RunEntry(val activity: ActivitySummary, val date: LocalDate, val modality: ActivityModality)

    companion object {
        /** Descriptive product policy registered in SPORTS_SCIENCE §14 (ADR 0098). */
        const val RULE_ID = "R-TRENDS-01"

        /** Reuses the three-run floor already used by intensity confidence (`R-ZONE-02`). */
        const val MIN_COMPARABLE_RUNS = 3

        /** Observable days needed before a weekly rate is shown for a short window. */
        const val MIN_RELIABLE_WEEKLY_DAYS = 14

        /** Trajectory window shown by the monthly charts. */
        const val TRAJECTORY_MONTHS = 24L
    }
}
