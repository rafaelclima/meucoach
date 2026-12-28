package com.meucoach.core.domain.trends

import com.meucoach.core.model.ActivityModality
import com.meucoach.core.model.ActivitySummary
import com.meucoach.core.model.Pace
import com.meucoach.core.model.Sport
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import kotlin.math.roundToInt

/**
 * Weekly running dose. [kilometers] is `null` when there were runs but none
 * carried a measured distance (null is not zero, ADR 0101) and `0.0` only
 * when there were no runs; [runsWithDistance] makes partial coverage visible.
 */
data class WeeklyVolume(val weekStart: LocalDate, val kilometers: Double?, val runs: Int, val runsWithDistance: Int)

data class ConsistencySummary(val windowDays: Int, val activeDays: Int, val runs: Int, val daysSinceLastRun: Long?)

/**
 * Heatmap cell. [kilometers] is only a color-intensity weight for the grid,
 * never shown as a total; runs without distance contribute 0.0 there.
 */
data class ConsistencyDay(val date: LocalDate, val kilometers: Double, val runs: Int)

data class PaceHeartRatePoint(
    val date: LocalDate,
    val pace: Pace,
    val heartRate: Int,
    val modality: ActivityModality = ActivityModality.OUTDOOR,
) {
    /**
     * Descriptive running-economy proxy: speed in meters per minute divided by
     * heart rate (meters per heartbeat). Heat/fatigue confound it, so compare
     * under similar conditions rather than treating it as a verdict.
     */
    val efficiencyMetersPerBeat: Double
        get() = (60_000.0 / pace.secondsPerKm) / heartRate
}

/**
 * Descriptive best efforts from imported runs. The best-pace records ignore
 * efforts shorter than [MIN_RECORD_DISTANCE_KM] to avoid strides and partial
 * imports; they are summary records, not race predictions.
 *
 * Pace records are per modality (R-MOD-01, ADR 0085): [outdoorBestPace] is
 * the headline street record and [treadmillBestPace] never disputes it;
 * efforts with UNKNOWN modality set neither. Distance and duration records
 * — like volume and consistency elsewhere in the trends — sum both
 * modalities, because dose counts equally.
 */
data class PersonalRecords(
    val longestDistanceKm: Double? = null,
    val longestDistanceDate: LocalDate? = null,
    val outdoorBestPace: Pace? = null,
    val outdoorBestPaceDate: LocalDate? = null,
    val outdoorBestPaceDistanceKm: Double? = null,
    val treadmillBestPace: Pace? = null,
    val treadmillBestPaceDate: LocalDate? = null,
    val treadmillBestPaceDistanceKm: Double? = null,
    val longestDurationSec: Int? = null,
    val longestDurationDate: LocalDate? = null,
) {
    val hasData: Boolean get() = longestDistanceKm != null || longestDurationSec != null
}

/**
 * Descriptive trends over imported running activities (`RUNNING`/`TREADMILL`).
 * Missing distance stays `null` in [totalKilometers] when the consistency window
 * has runs but none measured distance, with coverage exposed by
 * [runsWithDistance]. Pace averages and the pace/heart-rate series are split by
 * declared modality (ADR 0085); UNKNOWN stays in dose and average heart rate only.
 */
data class ActivityTrends(
    val weeks: List<WeeklyVolume>,
    val consistency: ConsistencySummary,
    val paceHeartRate: List<PaceHeartRatePoint>,
    val totalKilometers: Double?,
    val runsWithDistance: Int,
    val outdoorAveragePace: Pace?,
    val treadmillAveragePace: Pace?,
    val averageHeartRate: Int?,
    val records: PersonalRecords = PersonalRecords(),
    val heatmap: List<ConsistencyDay> = emptyList(),
)

class ActivityTrendsCalculator {
    fun calculate(
        activities: List<ActivitySummary>,
        today: LocalDate,
        zoneId: ZoneId,
        weeks: Int = 6,
        consistencyDays: Int = 28,
    ): ActivityTrends {
        require(weeks in 1..26) { "Week window must be between 1 and 26" }
        require(consistencyDays in 7..365) { "Consistency window must be between 7 and 365 days" }
        val runs = activities.filter { it.sport == Sport.RUNNING || it.sport == Sport.TREADMILL }
        val currentWeekStart = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val weekStarts = (weeks - 1 downTo 0).map { currentWeekStart.minusWeeks(it.toLong()) }
        val byLocalDate = runs.groupBy { it.startTime.atZone(zoneId).toLocalDate() }
        val weekly = weekStarts.map { weekStart ->
            val days = (0..6).map { weekStart.plusDays(it.toLong()) }
            val weekRuns = days.flatMap { day -> byLocalDate[day].orEmpty() }
            val withDistance = weekRuns.filter { it.hasDistance }
            val km = when {
                weekRuns.isEmpty() -> 0.0
                withDistance.isEmpty() -> null
                else -> withDistance.sumOf { it.distance.kilometers }
            }
            WeeklyVolume(weekStart, km, weekRuns.size, withDistance.size)
        }
        val consistencyStart = today.minusDays(consistencyDays - 1L)
        val consistencyActivities = runs.filter {
            val date = it.startTime.atZone(zoneId).toLocalDate()
            !date.isBefore(consistencyStart) && !date.isAfter(today)
        }
        val activeDays = consistencyActivities
            .map { it.startTime.atZone(zoneId).toLocalDate() }
            .distinct()
            .size
        val lastRun = consistencyActivities.maxByOrNull { it.startTime }
            ?.startTime
            ?.atZone(zoneId)
            ?.toLocalDate()
        val consistency = ConsistencySummary(
            windowDays = consistencyDays,
            activeDays = activeDays,
            runs = consistencyActivities.size,
            daysSinceLastRun = lastRun?.let { ChronoUnit.DAYS.between(it, today) },
        )
        val heatmap = heatmap(
            byLocalDate = byLocalDate,
            currentWeekStart = currentWeekStart,
            today = today,
            consistencyDays = consistencyDays,
        )
        val pacePoints = consistencyActivities
            .filter { it.modality == ActivityModality.OUTDOOR || it.modality == ActivityModality.TREADMILL }
            .sortedBy { it.startTime }
            .mapNotNull { activity ->
                val pace = activity.averagePace ?: return@mapNotNull null
                val heartRate = activity.averageHeartRate ?: return@mapNotNull null
                PaceHeartRatePoint(
                    date = activity.startTime.atZone(zoneId).toLocalDate(),
                    pace = pace,
                    heartRate = heartRate,
                    modality = activity.modality,
                )
            }
        val records = records(activities = runs, zoneId = zoneId)
        val withDistance = consistencyActivities.filter { it.hasDistance }
        val totalKm = when {
            consistencyActivities.isEmpty() -> 0.0
            withDistance.isEmpty() -> null
            else -> withDistance.sumOf { it.distance.kilometers }
        }
        val outdoorPaceValues = consistencyActivities
            .filter { it.modality == ActivityModality.OUTDOOR }
            .mapNotNull { it.averagePace?.secondsPerKm }
        val treadmillPaceValues = consistencyActivities
            .filter { it.modality == ActivityModality.TREADMILL }
            .mapNotNull { it.averagePace?.secondsPerKm }
        val heartRates = consistencyActivities.mapNotNull { it.averageHeartRate }
        return ActivityTrends(
            weeks = weekly,
            consistency = consistency,
            paceHeartRate = pacePoints,
            totalKilometers = totalKm,
            runsWithDistance = withDistance.size,
            outdoorAveragePace = outdoorPaceValues.takeIf { it.isNotEmpty() }
                ?.average()
                ?.roundToInt()
                ?.let(Pace::fromSecondsPerKm),
            treadmillAveragePace = treadmillPaceValues.takeIf { it.isNotEmpty() }
                ?.average()
                ?.roundToInt()
                ?.let(Pace::fromSecondsPerKm),
            averageHeartRate = heartRates.takeIf { it.isNotEmpty() }?.average()?.roundToInt(),
            records = records,
            heatmap = heatmap,
        )
    }

    /** Full Monday-aligned weeks, ending today, so the grid rows are weekdays. */
    private fun heatmap(
        byLocalDate: Map<LocalDate, List<ActivitySummary>>,
        currentWeekStart: LocalDate,
        today: LocalDate,
        consistencyDays: Int,
    ): List<ConsistencyDay> {
        val weeks = (consistencyDays / 7).coerceAtLeast(1)
        val start = currentWeekStart.minusWeeks((weeks - 1).toLong())
        return generateSequence(start) { it.plusDays(1) }
            .takeWhile { !it.isAfter(today) }
            .map { date ->
                val day = byLocalDate[date].orEmpty()
                ConsistencyDay(
                    date = date,
                    kilometers = day.filter { it.hasDistance }.sumOf { it.distance.kilometers },
                    runs = day.size,
                )
            }
            .toList()
    }

    private fun records(activities: List<ActivitySummary>, zoneId: ZoneId): PersonalRecords {
        val runs = activities.filter { it.sport == Sport.RUNNING || it.sport == Sport.TREADMILL }
        val distanceRuns = runs.filter { it.hasDistance && it.distance.meters > 0.0 }
        val longest = distanceRuns.maxByOrNull { it.distance.meters }
        val longestTime = runs.maxByOrNull { it.durationSec }
        val outdoorBestPace = bestPaceOf(distanceRuns.filter { it.modality == ActivityModality.OUTDOOR })
        val treadmillBestPace = bestPaceOf(distanceRuns.filter { it.modality == ActivityModality.TREADMILL })
        return PersonalRecords(
            longestDistanceKm = longest?.distance?.kilometers,
            longestDistanceDate = longest?.startTime?.atZone(zoneId)?.toLocalDate(),
            outdoorBestPace = outdoorBestPace?.second,
            outdoorBestPaceDate = outdoorBestPace?.first?.startTime?.atZone(zoneId)?.toLocalDate(),
            outdoorBestPaceDistanceKm = outdoorBestPace?.first?.distance?.kilometers,
            treadmillBestPace = treadmillBestPace?.second,
            treadmillBestPaceDate = treadmillBestPace?.first?.startTime?.atZone(zoneId)?.toLocalDate(),
            treadmillBestPaceDistanceKm = treadmillBestPace?.first?.distance?.kilometers,
            longestDurationSec = longestTime?.durationSec,
            longestDurationDate = longestTime?.startTime?.atZone(zoneId)?.toLocalDate(),
        )
    }

    private fun bestPaceOf(distanceRuns: List<ActivitySummary>): Pair<ActivitySummary, Pace>? = distanceRuns
        .filter { it.distance.kilometers >= MIN_RECORD_DISTANCE_KM }
        .mapNotNull { activity ->
            (activity.averagePace ?: activity.calculatedPace)?.let { pace -> activity to pace }
        }
        .minByOrNull { (_, pace) -> pace.secondsPerKm }

    private companion object {
        const val MIN_RECORD_DISTANCE_KM = 3.0
    }
}
