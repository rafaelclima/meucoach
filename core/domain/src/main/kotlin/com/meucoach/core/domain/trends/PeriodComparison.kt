package com.meucoach.core.domain.trends

import com.meucoach.core.model.Pace
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit

/**
 * Inclusive local-date window for a descriptive period comparison. A calendar
 * month keeps its real length; the calculator clips a month in progress at
 * today and marks it partial, so weekly rates use only elapsed days.
 */
data class ComparisonPeriod(val start: LocalDate, val endInclusive: LocalDate) {
    init {
        require(!endInclusive.isBefore(start)) { "Comparison period end must not be before start" }
    }

    val days: Int get() = ChronoUnit.DAYS.between(start, endInclusive).toInt() + 1

    companion object {
        fun ofMonth(month: YearMonth): ComparisonPeriod = ComparisonPeriod(
            start = month.atDay(1),
            endInclusive = month.atEndOfMonth(),
        )

        fun trailingDays(endInclusive: LocalDate, days: Int): ComparisonPeriod {
            require(days > 0) { "Trailing days must be positive" }
            return ComparisonPeriod(endInclusive.minusDays(days - 1L), endInclusive)
        }
    }
}

/**
 * Difference of one metric with B as the newer/compared period and A as the
 * base. Both sides must exist for any delta; a zero base has no percentage.
 */
data class MetricDelta(val a: Double?, val b: Double?) {
    val hasBoth: Boolean get() = a != null && b != null

    val absolute: Double?
        get() = if (a != null && b != null) b - a else null

    val percent: Double?
        get() {
            val base = a ?: return null
            val change = absolute ?: return null
            return if (base > 0.0) change / base * 100.0 else null
        }

    companion object {
        fun of(a: Int?, b: Int?): MetricDelta = MetricDelta(a?.toDouble(), b?.toDouble())
    }
}

/**
 * Running dose recorded in a period. Null means there was no measurement to
 * aggregate (absence is never turned into a zero-volume claim).
 */
data class VolumeSummary(
    val runs: Int,
    val activeDays: Int,
    val runsWithDistance: Int,
    val distanceKm: Double?,
    val totalDurationSec: Int?,
    val longestDistanceKm: Double?,
) {
    init {
        require(runs >= 0) { "Runs must not be negative" }
        require(activeDays in 0..runs) { "Active days must fit the recorded runs" }
        require(runsWithDistance in 0..runs) { "Runs with distance must fit the recorded runs" }
        require((distanceKm == null) == (runsWithDistance == 0)) {
            "Distance exists exactly when at least one run has distance"
        }
        require((longestDistanceKm == null) == (runsWithDistance == 0)) {
            "Longest distance exists exactly when at least one run has distance"
        }
        require(distanceKm == null || distanceKm > 0.0) { "Total distance must be positive when present" }
        require(longestDistanceKm == null || longestDistanceKm > 0.0) {
            "Longest distance must be positive when present"
        }
        require((totalDurationSec == null) == (runs == 0)) {
            "Total duration exists exactly when at least one run was recorded"
        }
        require(totalDurationSec == null || totalDurationSec > 0) {
            "Total duration must be positive when present"
        }
    }
}

/** Mean of the run averages, listed with the contributing sample size. */
data class HeartRateSummary(val runs: Int, val averageBpm: Int?) {
    init {
        require(runs >= 0) { "Heart-rate runs must not be negative" }
        require(averageBpm == null || averageBpm in 30..250) { "Average heart rate out of range" }
        require((averageBpm == null) == (runs == 0)) {
            "Average heart rate exists exactly when a run recorded it"
        }
    }
}

/**
 * Pace and efficiency for one declared modality. Efficiency is the existing
 * meters-per-beat proxy (speed in m/min divided by average heart rate); it is
 * only aggregated for runs that recorded both pace and heart rate.
 */
data class ModalitySummary(
    val runs: Int,
    val paceRuns: Int,
    val averagePace: Pace?,
    val efficiencyRuns: Int,
    val efficiencyMetersPerBeat: Double?,
) {
    init {
        require(runs >= 0) { "Modality runs must not be negative" }
        require(paceRuns in 0..runs) { "Pace runs must fit the modality runs" }
        require(efficiencyRuns in 0..paceRuns) { "Efficiency runs must fit the runs with pace" }
        require((averagePace == null) == (paceRuns == 0)) {
            "Average pace exists exactly when a pace run exists"
        }
        require((efficiencyMetersPerBeat == null) == (efficiencyRuns == 0)) {
            "Efficiency exists exactly when a comparable run exists"
        }
        require(efficiencyMetersPerBeat == null || efficiencyMetersPerBeat > 0.0) {
            "Efficiency must be positive when present"
        }
    }
}

val HeartRateSummary.hasComparableSample: Boolean
    get() = runs >= PeriodComparisonCalculator.MIN_COMPARABLE_RUNS

val ModalitySummary.hasComparablePaceSample: Boolean
    get() = paceRuns >= PeriodComparisonCalculator.MIN_COMPARABLE_RUNS

val ModalitySummary.hasComparableEfficiencySample: Boolean
    get() = efficiencyRuns >= PeriodComparisonCalculator.MIN_COMPARABLE_RUNS

/**
 * One local-date period summarized for comparison. [elapsedDays] counts the
 * calendar days covered (up to today for a period in progress); [exposureDays]
 * counts only the observable window, which starts at the first recorded run
 * when that run falls inside the period ([startedOn]). Weekly rates use the
 * observable window and are suppressed for short observable windows.
 */
data class PeriodSummary(
    val period: ComparisonPeriod,
    val elapsedDays: Int,
    val isPartial: Boolean,
    val volume: VolumeSummary,
    val heartRate: HeartRateSummary,
    val outdoor: ModalitySummary,
    val treadmill: ModalitySummary,
    val exposureDays: Int = elapsedDays,
    val startedOn: LocalDate? = null,
) {
    init {
        require(elapsedDays in 1..period.days) { "Elapsed days must fit the period" }
        require(isPartial == (elapsedDays < period.days)) {
            "Partial periods must have fewer elapsed days than calendar days"
        }
        require(exposureDays in 1..elapsedDays) { "Exposure days must fit the elapsed days" }
        require(startedOn == null || (startedOn.isAfter(period.start) && !startedOn.isAfter(coveredUntil))) {
            "Started-on date must be the first recorded run inside the period"
        }
        require(outdoor.runs + treadmill.runs <= volume.runs) {
            "Declared modalities cannot exceed recorded runs"
        }
    }

    val coveredUntil: LocalDate get() = period.start.plusDays(elapsedDays - 1L)

    /**
     * Weekly extrapolation from a short observable window (a month in progress
     * or a first month that began mid-month) is not a stable rate.
     */
    val isWeeklyRateReliable: Boolean
        get() = !(
            exposureDays < PeriodComparisonCalculator.MIN_RELIABLE_WEEKLY_DAYS &&
                (isPartial || startedOn != null)
            )

    private val weekFraction: Double get() = exposureDays / 7.0

    val durationMin: Double? get() = volume.totalDurationSec?.let { it / 60.0 }

    val distanceKmPerWeek: Double?
        get() = if (isWeeklyRateReliable) volume.distanceKm?.let { it / weekFraction } else null

    val durationMinPerWeek: Double?
        get() = if (isWeeklyRateReliable) durationMin?.let { it / weekFraction } else null

    val runsPerWeek: Double?
        get() = if (isWeeklyRateReliable) volume.runs / weekFraction else null

    val activeDaysPerWeek: Double?
        get() = if (isWeeklyRateReliable) volume.activeDays / weekFraction else null

    val unknownModalityRuns: Int get() = volume.runs - outdoor.runs - treadmill.runs

    /** Every recorded run has a distance, so distance sums cover the whole period. */
    val hasCompleteDistanceCoverage: Boolean
        get() = volume.runs > 0 && volume.runsWithDistance == volume.runs
}

/**
 * Descriptive A×B comparison, B minus A. No grade, target or prescription is
 * produced; every delta stays null when either period lacks that measurement.
 */
data class PeriodComparison(val a: PeriodSummary, val b: PeriodSummary) {
    val distanceKm = MetricDelta(a.volume.distanceKm, b.volume.distanceKm)
    val durationMin = MetricDelta(a.durationMin, b.durationMin)
    val runs = MetricDelta.of(a.volume.runs, b.volume.runs)
    val activeDays = MetricDelta.of(a.volume.activeDays, b.volume.activeDays)
    val distanceKmPerWeek = MetricDelta(a.distanceKmPerWeek, b.distanceKmPerWeek)
    val runsPerWeek = MetricDelta(a.runsPerWeek, b.runsPerWeek)
    val longestDistanceKm = MetricDelta(a.volume.longestDistanceKm, b.volume.longestDistanceKm)
    val averageHeartRate = MetricDelta.of(a.heartRate.averageBpm, b.heartRate.averageBpm)
    val outdoorAveragePaceSecPerKm = MetricDelta.of(
        a.outdoor.averagePace?.secondsPerKm,
        b.outdoor.averagePace?.secondsPerKm,
    )
    val outdoorEfficiency = MetricDelta(a.outdoor.efficiencyMetersPerBeat, b.outdoor.efficiencyMetersPerBeat)
    val treadmillAveragePaceSecPerKm = MetricDelta.of(
        a.treadmill.averagePace?.secondsPerKm,
        b.treadmill.averagePace?.secondsPerKm,
    )
    val treadmillEfficiency = MetricDelta(
        a.treadmill.efficiencyMetersPerBeat,
        b.treadmill.efficiencyMetersPerBeat,
    )

    /** A delta only becomes comparable with the sample floor met on both sides. */
    val heartRateComparable: Boolean
        get() = averageHeartRate.hasBoth && a.heartRate.hasComparableSample && b.heartRate.hasComparableSample

    val outdoorPaceComparable: Boolean
        get() = outdoorAveragePaceSecPerKm.hasBoth &&
            a.outdoor.hasComparablePaceSample && b.outdoor.hasComparablePaceSample

    val outdoorEfficiencyComparable: Boolean
        get() = outdoorEfficiency.hasBoth &&
            a.outdoor.hasComparableEfficiencySample && b.outdoor.hasComparableEfficiencySample

    val treadmillPaceComparable: Boolean
        get() = treadmillAveragePaceSecPerKm.hasBoth &&
            a.treadmill.hasComparablePaceSample && b.treadmill.hasComparablePaceSample

    val treadmillEfficiencyComparable: Boolean
        get() = treadmillEfficiency.hasBoth &&
            a.treadmill.hasComparableEfficiencySample && b.treadmill.hasComparableEfficiencySample
}
