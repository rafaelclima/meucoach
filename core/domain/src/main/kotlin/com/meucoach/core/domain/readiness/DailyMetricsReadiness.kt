package com.meucoach.core.domain.readiness

import com.meucoach.core.domain.health.SleepNightValidator
import com.meucoach.core.model.DailyMetrics
import java.time.LocalDate
import kotlin.math.ln
import kotlin.math.sqrt

data class ReadinessInputs(
    val sleep: SleepMetrics?,
    val hrv: HrvMetrics?,
    val restingHeartRate: RestingHeartRateMetrics?,
    val signals: ReadinessSignals,
)

/**
 * Aggregates persisted daily metrics into the calculator inputs.
 *
 * Sleep is the night assigned to the local wake date: without a plausible
 * value for `today` the input stays null, never yesterday's night (ADR 0049
 * T-28). Values outside 180..840 minutes are absent (R-DATA-02), never a
 * short night. HRV needs at least 4 valid nights in the last seven days plus
 * a baseline built only from nights before that week (`[today-67, today-7]`,
 * at least 7): a week that is its own baseline would force z = 0 by
 * construction. RHR needs at least 3 days in the last seven against a
 * baseline from `[today-37, today-7]` (at least 3 days). A component whose
 * current window or prior baseline misses its floor is absent (null), never
 * a neutral zero.
 */
object DailyMetricsReadinessBuilder {
    private const val MIN_HRV_NIGHTS = 4
    private const val MIN_HRV_BASELINE_NIGHTS = 7
    private const val MIN_RHR_DAYS_7D = 3
    private const val MIN_RHR_BASELINE_DAYS = 3
    private const val MIN_SD_LN = 1e-9

    /** Both baselines end on `today-7`, the day before the current seven days start. */
    private const val BASELINE_END_DAYS_AGO = 7L
    private const val RHR_BASELINE_START_DAYS_AGO = 37L
    private const val HRV_BASELINE_START_DAYS_AGO = 67L

    fun build(metrics: List<DailyMetrics>, today: LocalDate): ReadinessInputs {
        val ordered = metrics.filter { !it.date.isAfter(today) }.sortedBy { it.date }
        val sleep = ordered
            .lastOrNull { it.date == today }
            ?.sleepDurationMin
            ?.takeIf { it in SleepNightValidator.MIN_VALID_MINUTES..SleepNightValidator.MAX_VALID_MINUTES }
            ?.let(::SleepMetrics)

        val last7 = ordered.filter { it.date.isAfter(today.minusDays(7)) }
        val hrvBaselineDays = ordered.filter {
            !it.date.isBefore(today.minusDays(HRV_BASELINE_START_DAYS_AGO)) &&
                !it.date.isAfter(today.minusDays(BASELINE_END_DAYS_AGO))
        }
        val rhrBaselineDays = ordered.filter {
            !it.date.isBefore(today.minusDays(RHR_BASELINE_START_DAYS_AGO)) &&
                !it.date.isAfter(today.minusDays(BASELINE_END_DAYS_AGO))
        }

        val hrvValues = last7.mapNotNull { it.hrvRmssdMs }.filter { it.isFinite() && it > 0.0 }
        val hrvBaselineValues = hrvBaselineDays.mapNotNull { it.hrvRmssdMs }
            .filter { it.isFinite() && it > 0.0 }
        val hrv = if (hrvValues.size >= MIN_HRV_NIGHTS && hrvBaselineValues.size >= MIN_HRV_BASELINE_NIGHTS) {
            val hrvLogs = hrvValues.map { ln(it) }
            val baselineLogs = hrvBaselineValues.map { ln(it) }
            val meanLog7d = hrvLogs.average()
            val meanLog60d = baselineLogs.average()
            val variance = baselineLogs.sumOf { (it - meanLog60d) * (it - meanLog60d) } / baselineLogs.size
            val sd = sqrt(variance)
            // A flat baseline has sd ~1e-16 from floating-point noise alone, not
            // real dispersion; treat anything below the epsilon as no baseline.
            if (sd > MIN_SD_LN) {
                HrvMetrics(
                    rmssd7dMs = hrvValues.average(),
                    baseline60dMs = hrvBaselineValues.average(),
                    meanLog7d = meanLog7d,
                    meanLog60d = meanLog60d,
                    sdLnMs = sd,
                    validNights = hrvValues.size,
                )
            } else {
                null
            }
        } else {
            null
        }

        val rhr7 = last7.mapNotNull { it.restingHeartRate }
        val rhrBaseline = rhrBaselineDays.mapNotNull { it.restingHeartRate }
        val rhr = if (rhr7.size >= MIN_RHR_DAYS_7D && rhrBaseline.size >= MIN_RHR_BASELINE_DAYS) {
            RestingHeartRateMetrics(
                average7dBpm = rhr7.average(),
                baseline30dBpm = rhrBaseline.average(),
            )
        } else {
            null
        }

        val baseline = rhr?.baseline30dBpm
        val lastTwoElevated = baseline != null && listOf(today, today.minusDays(1)).all { day ->
            ordered.firstOrNull { it.date == day }?.restingHeartRate?.let { it >= baseline + 7.0 } == true
        }

        return ReadinessInputs(
            sleep = sleep,
            hrv = hrv,
            restingHeartRate = rhr,
            signals = ReadinessSignals(restingHeartRateElevatedTwoDays = lastTwoElevated),
        )
    }
}
