package com.meucoach.core.domain.health

import com.meucoach.core.model.DailyMetrics
import com.meucoach.core.model.DailyMetricsSource
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

data class HealthSleepSession(val start: Instant, val end: Instant) {
    init {
        require(!end.isBefore(start)) { "Sleep session must not end before it starts" }
    }
}

/**
 * Raw sample as read from the source. No plausibility check here: an
 * implausible value (non-finite or outside the metric range) must reach
 * [HealthMetricsAggregator], which discards that sample instead of failing
 * the whole day or sync.
 */
data class HealthSample(val time: Instant, val value: Double)

data class HealthRawData(
    val sleepSessions: List<HealthSleepSession> = emptyList(),
    val restingHeartRates: List<HealthSample> = emptyList(),
    val hrvRmssd: List<HealthSample> = emptyList(),
    val oxygenSaturation: List<HealthSample> = emptyList(),
)

/** Aggregated days plus the sleep diagnostics the sync UI may report. */
data class HealthAggregation(
    val days: List<DailyMetrics>,
    val suspectSleepNights: Int = 0,
    val fragmentedSleepNights: Int = 0,
    /** Dates whose stored sleep must be cleared, not kept from an older sync. */
    val suspectSleepDates: Set<LocalDate> = emptySet(),
    /** In-range samples dropped as implausible (non-finite or outside the metric range). */
    val discardedImplausibleSamples: Int = 0,
) {
    init {
        require(suspectSleepNights >= 0) { "Suspect nights must not be negative" }
        require(fragmentedSleepNights >= 0) { "Fragmented nights must not be negative" }
        require(discardedImplausibleSamples >= 0) { "Discarded samples must not be negative" }
    }
}

/**
 * Merges Health Connect records into one row per local day.
 *
 * Sleep sessions are assigned to the wake date whose night window
 * `[date-1 18:00, date 12:00]` local they overlap — a session crossing midnight
 * is one night, not two calendar days — and validated by
 * [SleepNightValidator], which clips each session to that window: an implausible
 * night becomes `null` (absent), never a short night, and is counted in
 * [HealthAggregation.suspectSleepNights]. A session overlapping no night window
 * (e.g. a daytime nap in the 12:00–18:00 gap) is ignored entirely: it creates
 * no day and never marks a night suspect.
 * Metric samples are checked for plausibility one by one (finite and inside
 * the [DailyMetrics] range for that metric): an implausible sample is
 * discarded and counted, the remaining samples still average normally, and a
 * metric with no valid sample stays `null`. Metrics are averaged per day;
 * days without data are not emitted.
 */
object HealthMetricsAggregator {
    fun aggregate(data: HealthRawData, zoneId: ZoneId, from: LocalDate, to: LocalDate): List<DailyMetrics> =
        aggregateWithDiagnostics(data, zoneId, from, to).days

    fun aggregateWithDiagnostics(
        data: HealthRawData,
        zoneId: ZoneId,
        from: LocalDate,
        to: LocalDate,
    ): HealthAggregation {
        require(!to.isBefore(from)) { "End date must not be before start date" }
        val sleep = sleepByDate(data.sleepSessions, zoneId, from, to)
        val rhr = averagesByDate(data.restingHeartRates, zoneId, from, to) { value ->
            value.isFinite() && value in 30.0..120.0
        }
        val hrv = averagesByDate(data.hrvRmssd, zoneId, from, to) { value ->
            value.isFinite() && value > 0.0
        }
        val spo2 = averagesByDate(data.oxygenSaturation, zoneId, from, to) { value ->
            value.isFinite() && value in 50.0..100.0
        }

        val days = (sleep.byDate.keys + rhr.byDate.keys + hrv.byDate.keys + spo2.byDate.keys)
            .sorted()
            .map { date ->
                DailyMetrics(
                    date = date,
                    sleepDurationMin = sleep.byDate[date],
                    restingHeartRate = rhr.byDate[date],
                    hrvRmssdMs = hrv.byDate[date],
                    spo2Avg = spo2.byDate[date],
                    source = DailyMetricsSource.HEALTH_CONNECT,
                )
            }
        return HealthAggregation(
            days = days,
            suspectSleepNights = sleep.suspectDates.size,
            fragmentedSleepNights = sleep.fragmentedNights,
            suspectSleepDates = sleep.suspectDates,
            discardedImplausibleSamples = rhr.discardedSamples + hrv.discardedSamples + spo2.discardedSamples,
        )
    }

    private fun sleepByDate(
        sessions: List<HealthSleepSession>,
        zoneId: ZoneId,
        from: LocalDate,
        to: LocalDate,
    ): SleepAggregation {
        val sessionsByDate = mutableMapOf<LocalDate, MutableList<HealthSleepSession>>()
        sessions.forEach { session ->
            // Wake date of the night window with the largest overlap; a session
            // overlapping no window (e.g. a daytime nap) is ignored, never suspect.
            var date = session.start.atZone(zoneId).toLocalDate().minusDays(1)
            val lastCandidate = session.end.atZone(zoneId).toLocalDate().plusDays(1)
            var wakeDate: LocalDate? = null
            var largestOverlapMillis = 0L
            while (!date.isAfter(lastCandidate)) {
                val windowStart = SleepNightValidator.nightWindowStart(date, zoneId)
                val windowEnd = SleepNightValidator.nightWindowEnd(date, zoneId)
                val overlapMillis = minOf(session.end, windowEnd).toEpochMilli() -
                    maxOf(session.start, windowStart).toEpochMilli()
                if (overlapMillis > largestOverlapMillis) {
                    largestOverlapMillis = overlapMillis
                    wakeDate = date
                }
                date = date.plusDays(1)
            }
            val assigned = wakeDate
            if (assigned != null && !assigned.isBefore(from) && !assigned.isAfter(to)) {
                sessionsByDate.getOrPut(assigned) { mutableListOf() } += session
            }
        }
        val byDate = mutableMapOf<LocalDate, Int?>()
        val suspectDates = mutableSetOf<LocalDate>()
        var fragmentedNights = 0
        sessionsByDate.toSortedMap().forEach { (date, daySessions) ->
            val night = SleepNightValidator.validate(date, daySessions, zoneId)
            byDate[date] = night.minutes
            if (night.suspect) suspectDates += date
            if (!night.suspect && night.fragmented) fragmentedNights++
        }
        return SleepAggregation(byDate, suspectDates, fragmentedNights)
    }

    private data class SleepAggregation(
        val byDate: Map<LocalDate, Int?>,
        val suspectDates: Set<LocalDate>,
        val fragmentedNights: Int,
    )

    private data class MetricAverages(val byDate: Map<LocalDate, Double>, val discardedSamples: Int)

    private fun averagesByDate(
        samples: List<HealthSample>,
        zoneId: ZoneId,
        from: LocalDate,
        to: LocalDate,
        plausible: (Double) -> Boolean,
    ): MetricAverages {
        var discarded = 0
        val grouped = mutableMapOf<LocalDate, MutableList<Double>>()
        samples.forEach { sample ->
            val date = sample.time.atZone(zoneId).toLocalDate()
            if (date.isBefore(from) || date.isAfter(to)) return@forEach
            if (!plausible(sample.value)) {
                discarded++
                return@forEach
            }
            grouped.getOrPut(date) { mutableListOf() } += sample.value
        }
        val byDate = mutableMapOf<LocalDate, Double>()
        grouped.forEach { (date, values) ->
            val average = values.average()
            // Finite samples can still overflow the sum (e.g. two huge HRVs);
            // a non-finite average is absent data, never a stored value.
            if (average.isFinite()) byDate[date] = average else discarded += values.size
        }
        return MetricAverages(byDate, discarded)
    }
}
