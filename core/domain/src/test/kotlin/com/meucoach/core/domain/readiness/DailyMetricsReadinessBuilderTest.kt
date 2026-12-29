package com.meucoach.core.domain.readiness

import com.meucoach.core.model.DailyMetrics
import com.meucoach.core.model.DailyMetricsSource
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.assertj.core.api.Assertions.within
import org.junit.Test
import java.time.LocalDate
import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.sqrt

class DailyMetricsReadinessBuilderTest {
    private val today = LocalDate.of(2026, 10, 30)

    @Test
    fun `builds inputs from the recent windows`() {
        // Days 7..13 ago are the prior baseline: exactly seven HRV nights before the
        // evaluated week, so the HRV component exists without borrowing the week itself.
        val metrics = (0..13).map { daysAgo ->
            daily(
                daysAgo = daysAgo,
                sleep = if (daysAgo == 0) 450 else null,
                hrv = 60.0 + daysAgo,
                rhr = 58.0,
            )
        }

        val inputs = DailyMetricsReadinessBuilder.build(metrics, today)

        assertThat(inputs.sleep?.durationMin).isEqualTo(450)
        assertThat(inputs.hrv).isNotNull
        assertThat(inputs.hrv?.validNights).isEqualTo(7)
        assertThat(inputs.hrv?.rmssd7dMs).isCloseTo(63.0, within(1e-9))
        assertThat(inputs.hrv?.baseline60dMs).isCloseTo(70.0, within(1e-9))
        assertThat(inputs.hrv?.meanLog7d)
            .isCloseTo((60..66).map { ln(it.toDouble()) }.average(), within(1e-9))
        assertThat(inputs.hrv?.meanLog60d)
            .isCloseTo((67..73).map { ln(it.toDouble()) }.average(), within(1e-9))
        assertThat(inputs.restingHeartRate?.average7dBpm).isEqualTo(58.0)
        assertThat(inputs.restingHeartRate?.baseline30dBpm).isEqualTo(58.0)
        assertThat(inputs.signals.restingHeartRateElevatedTwoDays).isFalse()
    }

    @Test
    fun `flags two consecutive elevated resting heart rate days`() {
        val metrics = (0..20).map { daysAgo ->
            daily(
                daysAgo = daysAgo,
                rhr = if (daysAgo <= 1) 66.0 else 50.0,
            )
        }

        val inputs = DailyMetricsReadinessBuilder.build(metrics, today)

        assertThat(inputs.signals.restingHeartRateElevatedTwoDays).isTrue()
    }

    @Test
    fun `does not flag a single elevated day`() {
        val metrics = (0..20).map { daysAgo ->
            daily(
                daysAgo = daysAgo,
                rhr = if (daysAgo == 0) 66.0 else 50.0,
            )
        }

        assertThat(
            DailyMetricsReadinessBuilder.build(metrics, today)
                .signals.restingHeartRateElevatedTwoDays,
        ).isFalse()
    }

    @Test
    fun `computes the log-space z-score from the baseline instead of the raw ratio`() {
        // Two high nights in the evaluated week against a prior baseline (outside
        // those seven days) of mostly low nights with a few raised ones: the
        // arithmetic and geometric baselines differ enough that the raw-ratio
        // formula changes the z-score.
        val last7Values = listOf(200.0, 200.0, 20.0, 20.0, 20.0, 20.0, 20.0)
        val baselineValues = List(7) { 40.0 } + List(46) { 20.0 }
        val metrics = (0 until 60).map { daysAgo ->
            daily(
                daysAgo = daysAgo,
                hrv = if (daysAgo < 7) last7Values[daysAgo] else baselineValues[daysAgo - 7],
            )
        }

        val hrv = requireNotNull(DailyMetricsReadinessBuilder.build(metrics, today).hrv)
        val logs7 = last7Values.map { ln(it) }
        val baselineLogs = baselineValues.map { ln(it) }
        val meanLog7 = logs7.average()
        val meanLog60 = baselineLogs.average()
        val sd = sqrt(baselineLogs.sumOf { (it - meanLog60) * (it - meanLog60) } / baselineLogs.size)

        assertThat(hrv.meanLog7d).isCloseTo(meanLog7, within(1e-9))
        assertThat(hrv.meanLog60d).isCloseTo(meanLog60, within(1e-9))
        assertThat(hrv.sdLnMs).isCloseTo(sd, within(1e-9))
        assertThat(hrv.zScore).isCloseTo((meanLog7 - meanLog60) / sd, within(1e-9))

        val rawRatioZ = ln(hrv.rmssd7dMs / hrv.baseline60dMs) / hrv.sdLnMs
        assertThat(abs(hrv.zScore - rawRatioZ)).isGreaterThan(0.1)
    }

    @Test
    fun `rejects non-finite HRV at the model boundary`() {
        // Fatia Saúde 1: DailyMetrics now requires finite fields, so a non-finite HRV
        // can no longer reach the builder (its defensive filter stays as a safety net).
        assertThatThrownBy { daily(daysAgo = 0, hrv = Double.POSITIVE_INFINITY) }
            .isInstanceOf(IllegalArgumentException::class.java)
    }

    @Test
    fun `a flat baseline has no dispersion so the HRV component is absent`() {
        // SD = 0 in log space: there is no meaningful z-score, and a fabricated
        // neutral zero would dress absent dispersion up as an average night.
        val metrics = (0..30).map { daysAgo ->
            daily(daysAgo = daysAgo, hrv = 60.0)
        }

        assertThat(DailyMetricsReadinessBuilder.build(metrics, today).hrv).isNull()
    }

    @Test
    fun `requires enough HRV nights`() {
        val metrics = listOf(
            daily(daysAgo = 0, hrv = 60.0),
            daily(daysAgo = 1, hrv = 61.0),
            daily(daysAgo = 2, hrv = 62.0),
        )

        assertThat(DailyMetricsReadinessBuilder.build(metrics, today).hrv).isNull()
    }

    @Test
    fun `seven HRV nights only in the last week leave HRV absent without a prior baseline`() {
        val onlyLastWeek = (0..6).map { daysAgo -> daily(daysAgo = daysAgo, hrv = 60.0 + daysAgo) }

        assertThat(DailyMetricsReadinessBuilder.build(onlyLastWeek, today).hrv).isNull()

        // Six prior nights are still below the seven-night prior-baseline floor.
        val sixPriorNights = onlyLastWeek + (7..12).map { daysAgo ->
            daily(daysAgo = daysAgo, hrv = 55.0)
        }

        assertThat(DailyMetricsReadinessBuilder.build(sixPriorNights, today).hrv).isNull()
    }

    @Test
    fun `a single resting heart rate day is not a seven day average`() {
        val metrics = listOf(daily(daysAgo = 0, rhr = 58.0)) +
            (7..13).map { daysAgo -> daily(daysAgo = daysAgo, rhr = 58.0) }

        val inputs = DailyMetricsReadinessBuilder.build(metrics, today)

        assertThat(inputs.restingHeartRate).isNull()
        assertThat(inputs.signals.restingHeartRateElevatedTwoDays).isFalse()
    }

    @Test
    fun `resting heart rate without three prior baseline days is absent`() {
        val recentWeek = (0..6).map { daysAgo -> daily(daysAgo = daysAgo, rhr = 58.0) }
        val twoPriorDays = (7..8).map { daysAgo -> daily(daysAgo = daysAgo, rhr = 58.0) }

        assertThat(
            DailyMetricsReadinessBuilder.build(recentWeek + twoPriorDays, today).restingHeartRate,
        ).isNull()
    }

    @Test
    fun `returns null inputs without metrics`() {
        val inputs = DailyMetricsReadinessBuilder.build(emptyList(), today)

        assertThat(inputs.sleep).isNull()
        assertThat(inputs.hrv).isNull()
        assertThat(inputs.restingHeartRate).isNull()
        assertThat(inputs.signals).isEqualTo(ReadinessSignals())
    }

    @Test
    fun `ignores stale sleep`() {
        val metrics = listOf(daily(daysAgo = 10, sleep = 450))

        assertThat(DailyMetricsReadinessBuilder.build(metrics, today).sleep).isNull()
    }

    @Test
    fun `missing sleep today is not replaced by yesterday`() {
        val metrics = listOf(
            daily(daysAgo = 1, sleep = 461),
            daily(daysAgo = 0, sleep = null),
        )

        val inputs = DailyMetricsReadinessBuilder.build(metrics, today)
        val result = ReadinessCalculator.calculate(
            checkIn = SubjectiveCheckIn(sleepQuality = 4, fatigue = 2, soreness = 2, stress = 2),
            sleep = inputs.sleep,
            hrv = null,
            restingHeartRate = null,
        )

        assertThat(inputs.sleep).isNull()
        assertThat(result.components).containsOnlyKeys(ReadinessComponent.SUBJECTIVE)
        assertThat(result.score).isEqualTo(75)
        assertThat(result.flags).doesNotContain(ReadinessFlag.SHORT_SLEEP)
    }

    @Test
    fun `stored implausible sleep is ignored by readiness`() {
        val inputs = DailyMetricsReadinessBuilder.build(
            listOf(daily(daysAgo = 0, sleep = 36)),
            today,
        )
        val result = ReadinessCalculator.calculate(
            checkIn = SubjectiveCheckIn(sleepQuality = 4, fatigue = 2, soreness = 2, stress = 2),
            sleep = inputs.sleep,
            hrv = null,
            restingHeartRate = null,
        )

        assertThat(inputs.sleep).isNull()
        assertThat(result.components).doesNotContainKey(ReadinessComponent.SLEEP)
        assertThat(result.flags).doesNotContain(ReadinessFlag.SHORT_SLEEP)
        assertThat(result.score).isEqualTo(75)
        assertThat(
            listOf(179, 841).map { minutes ->
                DailyMetricsReadinessBuilder.build(listOf(daily(daysAgo = 0, sleep = minutes)), today).sleep
            },
        ).containsOnlyNulls()
    }

    @Test
    fun `keeps sleep at plausible boundaries`() {
        val boundaries = listOf(180, 840).map { minutes ->
            DailyMetricsReadinessBuilder.build(listOf(daily(daysAgo = 0, sleep = minutes)), today)
                .sleep?.durationMin
        }

        assertThat(boundaries).containsExactly(180, 840)
    }

    @Test
    fun `ignores future rows`() {
        val metrics = listOf(daily(daysAgo = -1, sleep = 450, hrv = 60.0))

        assertThat(DailyMetricsReadinessBuilder.build(metrics, today).sleep).isNull()
    }

    private fun daily(daysAgo: Int, sleep: Int? = null, hrv: Double? = null, rhr: Double? = null) = DailyMetrics(
        date = today.minusDays(daysAgo.toLong()),
        sleepDurationMin = sleep,
        restingHeartRate = rhr,
        hrvRmssdMs = hrv,
        source = DailyMetricsSource.CSV,
    )
}
