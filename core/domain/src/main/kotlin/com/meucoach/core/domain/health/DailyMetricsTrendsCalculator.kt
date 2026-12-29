package com.meucoach.core.domain.health

import com.meucoach.core.model.DailyMetrics
import java.time.LocalDate

/** The four daily signals the coach can read from Health Connect or a CSV. */
enum class HealthMetric {
    SLEEP,
    RESTING_HEART_RATE,
    HRV,
    SPO2,
}

/** Canonical units. The UI decides how to render them; the domain never formats numbers. */
enum class HealthMetricUnit {
    MINUTES,
    BPM,
    MILLISECONDS,
    PERCENT,
}

data class HealthMetricPoint(val date: LocalDate, val value: Double)

/**
 * One metric over the selected window.
 *
 * [points] only contains days with a measurement, today included: the current day is provisional
 * (partial sync) yet still plotted. Every summary statistic excludes today: [latest] is the last
 * point up to yesterday, [average7d] and [rollingAverage7d] use complete days only, and
 * [baseline] is measured outside the evaluated seven days, so [change] can never read zero by
 * construction. [observationCount7d] is the number of complete-day observations behind
 * [average7d]; below the per-metric floor [average7d] and the rolling points stay `null`/absent
 * instead of dressing a single sample up as a trend. [rollingAverage7d] is a true trailing mean
 * computed over the full series (selected-window lookback included) and then sliced to the
 * displayed window, so it can have a value on a day without a measurement when the previous
 * six days do.
 */
data class HealthMetricTrend(
    val metric: HealthMetric,
    val unit: HealthMetricUnit,
    val points: List<HealthMetricPoint>,
    val rollingAverage7d: List<HealthMetricPoint>,
    val latest: HealthMetricPoint?,
    val average7d: Double?,
    /** Observations in the complete 7-day window `[today-6, today-1]`; today never counts. */
    val observationCount7d: Int = 0,
    val baseline: Double?,
    val change: Double?,
    val targetMin: Double? = null,
    val targetMax: Double? = null,
) {
    val hasData: Boolean get() = points.isNotEmpty()
}

data class DailyMetricsTrends(
    val windowDays: Int,
    val startDate: LocalDate,
    val endDate: LocalDate,
    val days: List<DailyMetrics>,
    val trends: List<HealthMetricTrend>,
) {
    fun trend(metric: HealthMetric): HealthMetricTrend? = trends.firstOrNull { it.metric == metric }

    val daysWithAnyMetric: Int get() = days.count { it.hasAnyMetric }

    val coverage: Double
        get() = if (windowDays == 0) 0.0 else daysWithAnyMetric.toDouble() / windowDays

    val latestDate: LocalDate? get() = days.lastOrNull { it.hasAnyMetric }?.date

    val hasData: Boolean get() = trends.any { it.hasData }
}

/**
 * Turns raw daily metrics into chart-ready series with honest gaps, trailing averages and
 * individual baselines. No target is invented when the evidence is person-specific (HRV, RHR).
 *
 * Today is provisional: its points are plotted, but it never feeds [HealthMetricTrend.latest],
 * `average7d`, the rolling mean or the baseline. Baselines are personal and independent of the
 * selected window, measured strictly before the evaluated seven days: resting heart rate over
 * `[today-37, today-7]` (at least 3 observations) and HRV over `[today-67, today-7]` (at least
 * 7), in raw units for display — the log-space HRV baseline belongs to readiness only. Below
 * those floors the baseline (and therefore `change`) is `null`, so the UI suppresses the delta
 * instead of showing a tautological zero. Sleep and SpO2 carry population target bands
 * ([HealthMetricTrend.targetMin]/[HealthMetricTrend.targetMax]) and no personal baseline.
 * Seven-day means require a sample floor (HRV at least 4 complete days, aligned with readiness;
 * the other metrics at least 3): one observation is a point, never a trend.
 */
class DailyMetricsTrendsCalculator {
    fun calculate(
        metrics: List<DailyMetrics>,
        today: LocalDate,
        windowDays: Int = DEFAULT_WINDOW_DAYS,
    ): DailyMetricsTrends {
        require(windowDays > 0) { "Window must be positive" }
        val start = today.minusDays(windowDays - 1L)
        val yesterday = today.minusDays(1)
        // The full deduplicated series (today included, future excluded) backs the baselines,
        // the 7-day means and the rolling lookback; only points/rolling are sliced to the window.
        val allDays = metrics
            .filter { !it.date.isAfter(today) }
            .associateBy { it.date }
            .values
            .sortedBy { it.date }
        val days = allDays.filter { !it.date.isBefore(start) }
        // Complete evaluated window ending yesterday; provisional today never counts.
        val last7Start = today.minusDays(6)
        val trends = HealthMetric.entries.map { metric ->
            val extractor = extractor(metric)
            val allPoints = allDays.mapNotNull { day ->
                extractor(day)?.let { HealthMetricPoint(day.date, it) }
            }
            val points = allPoints.filter { !it.date.isBefore(start) }
            val floor = minObservations7d(metric)
            val last7Values = allPoints
                .filter { !it.date.isBefore(last7Start) && !it.date.isAfter(yesterday) }
                .map { it.value }
            val average7d = last7Values
                .takeIf { it.size >= floor }
                ?.average()
            val baseline = baseline(metric, allPoints, today)
            HealthMetricTrend(
                metric = metric,
                unit = unit(metric),
                points = points,
                rollingAverage7d = rollingAverage(allPoints, start, yesterday, floor),
                latest = points.lastOrNull { !it.date.isAfter(yesterday) },
                average7d = average7d,
                observationCount7d = last7Values.size,
                baseline = baseline,
                change = if (average7d != null && baseline != null) average7d - baseline else null,
                targetMin = target(metric)?.start,
                targetMax = target(metric)?.endInclusive,
            )
        }
        return DailyMetricsTrends(
            windowDays = windowDays,
            startDate = start,
            endDate = today,
            days = days,
            trends = trends,
        )
    }

    /** Trailing 7-day mean per displayed date; absent while the trailing window is below the floor. */
    private fun rollingAverage(
        points: List<HealthMetricPoint>,
        start: LocalDate,
        yesterday: LocalDate,
        floor: Int,
    ): List<HealthMetricPoint> {
        if (points.isEmpty() || start.isAfter(yesterday)) return emptyList()
        val result = mutableListOf<HealthMetricPoint>()
        var date = start
        while (!date.isAfter(yesterday)) {
            val windowStart = date.minusDays(6)
            val values = points
                .filter { !it.date.isBefore(windowStart) && !it.date.isAfter(date) }
                .map { it.value }
            if (values.size >= floor) {
                result += HealthMetricPoint(date, values.average())
            }
            date = date.plusDays(1)
        }
        return result
    }

    /**
     * Personal baseline before the evaluated week, independent of the selected window.
     * Sleep and SpO2 have population target bands instead of a personal baseline (`null`).
     */
    private fun baseline(metric: HealthMetric, points: List<HealthMetricPoint>, today: LocalDate): Double? =
        when (metric) {
            HealthMetric.RESTING_HEART_RATE -> meanInWindow(
                points,
                today.minusDays(RHR_BASELINE_START_DAYS_AGO),
                today.minusDays(BASELINE_END_DAYS_AGO),
                minObservations = RHR_MIN_BASELINE_OBSERVATIONS,
            )

            HealthMetric.HRV -> meanInWindow(
                points,
                today.minusDays(HRV_BASELINE_START_DAYS_AGO),
                today.minusDays(BASELINE_END_DAYS_AGO),
                minObservations = HRV_MIN_BASELINE_OBSERVATIONS,
            )

            HealthMetric.SLEEP,
            HealthMetric.SPO2,
            -> null
        }

    private fun meanInWindow(
        points: List<HealthMetricPoint>,
        from: LocalDate,
        to: LocalDate,
        minObservations: Int,
    ): Double? = points
        .filter { !it.date.isBefore(from) && !it.date.isAfter(to) }
        .map { it.value }
        .takeIf { it.size >= minObservations }
        ?.average()

    /** Seven-day sample floors: HRV aligned with readiness, every other metric at three. */
    private fun minObservations7d(metric: HealthMetric): Int = when (metric) {
        HealthMetric.HRV -> HRV_MIN_OBSERVATIONS_7D

        HealthMetric.SLEEP,
        HealthMetric.RESTING_HEART_RATE,
        HealthMetric.SPO2,
        -> DEFAULT_MIN_OBSERVATIONS_7D
    }

    private fun extractor(metric: HealthMetric): (DailyMetrics) -> Double? = when (metric) {
        HealthMetric.SLEEP -> { day -> day.sleepDurationMin?.toDouble() }
        HealthMetric.RESTING_HEART_RATE -> { day -> day.restingHeartRate }
        HealthMetric.HRV -> { day -> day.hrvRmssdMs }
        HealthMetric.SPO2 -> { day -> day.spo2Avg }
    }

    private fun unit(metric: HealthMetric): HealthMetricUnit = when (metric) {
        HealthMetric.SLEEP -> HealthMetricUnit.MINUTES
        HealthMetric.RESTING_HEART_RATE -> HealthMetricUnit.BPM
        HealthMetric.HRV -> HealthMetricUnit.MILLISECONDS
        HealthMetric.SPO2 -> HealthMetricUnit.PERCENT
    }

    /** Only the two ranges with a widely accepted reference band are exposed. */
    private fun target(metric: HealthMetric): ClosedFloatingPointRange<Double>? = when (metric) {
        HealthMetric.SLEEP -> SLEEP_TARGET_MIN..SLEEP_TARGET_MAX

        HealthMetric.SPO2 -> SPO2_TARGET_MIN..SPO2_TARGET_MAX

        HealthMetric.RESTING_HEART_RATE,
        HealthMetric.HRV,
        -> null
    }

    companion object {
        const val DEFAULT_WINDOW_DAYS = 30
        const val SLEEP_TARGET_MIN = 7.0 * 60
        const val SLEEP_TARGET_MAX = 9.0 * 60
        const val SPO2_TARGET_MIN = 95.0
        const val SPO2_TARGET_MAX = 100.0

        /** Both baselines end on `today-7`, the day before the evaluated week starts. */
        private const val BASELINE_END_DAYS_AGO = 7L
        private const val RHR_BASELINE_START_DAYS_AGO = 37L
        private const val HRV_BASELINE_START_DAYS_AGO = 67L
        private const val RHR_MIN_BASELINE_OBSERVATIONS = 3
        private const val HRV_MIN_BASELINE_OBSERVATIONS = 7
        private const val HRV_MIN_OBSERVATIONS_7D = 4
        private const val DEFAULT_MIN_OBSERVATIONS_7D = 3
    }
}
