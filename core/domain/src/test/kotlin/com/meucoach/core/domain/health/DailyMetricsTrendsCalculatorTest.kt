package com.meucoach.core.domain.health

import com.meucoach.core.model.DailyMetrics
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.assertj.core.api.Assertions.within
import org.junit.Test
import java.time.LocalDate

class DailyMetricsTrendsCalculatorTest {
    private val calculator = DailyMetricsTrendsCalculator()
    private val today = LocalDate.of(2026, 11, 4)

    @Test
    fun `keeps only the selected window and sorts the days`() {
        val metrics = listOf(
            day(today.minusDays(31), sleep = 300),
            day(today.minusDays(2), sleep = 420),
            day(today, sleep = 480),
        )

        val trends = calculator.calculate(metrics, today, windowDays = 30)

        assertThat(trends.startDate).isEqualTo(today.minusDays(29))
        assertThat(trends.endDate).isEqualTo(today)
        assertThat(trends.days).hasSize(2)
        assertThat(trends.days.first().date).isEqualTo(today.minusDays(2))
        assertThat(trends.days.last().date).isEqualTo(today)
    }

    @Test
    fun `counts coverage from days with any metric`() {
        val metrics = listOf(
            day(today.minusDays(1), sleep = 420, rhr = 58.0),
            day(today, hrv = 60.0),
        )

        val trends = calculator.calculate(metrics, today, windowDays = 30)

        assertThat(trends.daysWithAnyMetric).isEqualTo(2)
        assertThat(trends.coverage).isCloseTo(2.0 / 30.0, within(1e-9))
        assertThat(trends.latestDate).isEqualTo(today)
    }

    @Test
    fun `keeps gaps instead of inventing values`() {
        val metrics = listOf(
            day(today.minusDays(2), sleep = 420),
            day(today, sleep = 480),
        )

        val trends = calculator.calculate(metrics, today, windowDays = 7)

        val sleep = trends.trend(HealthMetric.SLEEP)
        assertThat(sleep).isNotNull
        assertThat(sleep!!.points).hasSize(2)
        assertThat(sleep.points.map { it.value }).containsExactly(420.0, 480.0)
        // One complete day is a point, never a 7-day trend; today is plotted but provisional.
        assertThat(sleep.observationCount7d).isEqualTo(1)
        assertThat(sleep.average7d).isNull()
        assertThat(sleep.change).isNull()
        assertThat(sleep.latest?.date).isEqualTo(today.minusDays(2))
        assertThat(sleep.latest?.value).isCloseTo(420.0, within(1e-9))
        assertThat(sleep.rollingAverage7d).isEmpty()
    }

    @Test
    fun `rolling average uses lookback before the window and stops before today`() {
        val metrics = listOf(
            day(today.minusDays(10), sleep = 300),
            day(today.minusDays(9), sleep = 360),
            day(today.minusDays(8), sleep = 420),
            day(today.minusDays(6), sleep = 480),
            day(today.minusDays(5), sleep = 540),
            day(today, sleep = 600),
        )

        val trends = calculator.calculate(metrics, today, windowDays = 7)

        val sleep = trends.trend(HealthMetric.SLEEP)!!
        // Provisional today is plotted but the pre-window days are not points.
        assertThat(sleep.points.map { it.date })
            .containsExactly(today.minusDays(6), today.minusDays(5), today)
        val byDate = sleep.rollingAverage7d.associate { it.date to it.value }
        // At the left edge the trailing window reaches the pre-window lookback (4 samples,
        // not the artificial ramp of one), and a gap day still carries the trailing mean.
        assertThat(byDate[today.minusDays(6)]).isCloseTo(390.0, within(1e-9))
        assertThat(byDate[today.minusDays(5)]).isCloseTo(420.0, within(1e-9))
        assertThat(byDate[today.minusDays(4)]).isCloseTo(420.0, within(1e-9))
        assertThat(byDate).doesNotContainKey(today)
    }

    @Test
    fun `uses prior personal baselines for recovery metrics and evidence ranges for sleep and spo2`() {
        val metrics = mutableListOf(
            day(today, sleep = 450, rhr = 80.0, hrv = 120.0, spo2 = 96.0),
        )
        (1..3).forEach { daysAgo ->
            metrics += day(today.minusDays(daysAgo.toLong()), rhr = 57.0, hrv = 60.0)
        }
        metrics += day(today.minusDays(4), hrv = 60.0)
        (7..9).forEach { daysAgo ->
            metrics += day(today.minusDays(daysAgo.toLong()), rhr = 60.0, hrv = 50.0)
        }
        (10..13).forEach { daysAgo ->
            metrics += day(today.minusDays(daysAgo.toLong()), hrv = 50.0)
        }

        val trends = calculator.calculate(metrics, today, windowDays = 30)

        val sleep = trends.trend(HealthMetric.SLEEP)!!
        assertThat(sleep.targetMin).isEqualTo(420.0)
        assertThat(sleep.targetMax).isEqualTo(540.0)
        assertThat(sleep.baseline).isNull()
        assertThat(sleep.change).isNull()
        assertThat(sleep.points.single().date).isEqualTo(today)

        val rhr = trends.trend(HealthMetric.RESTING_HEART_RATE)!!
        assertThat(rhr.targetMin).isNull()
        assertThat(rhr.targetMax).isNull()
        assertThat(rhr.baseline).isCloseTo(60.0, within(1e-9))
        assertThat(rhr.observationCount7d).isEqualTo(3)
        assertThat(rhr.average7d).isCloseTo(57.0, within(1e-9))
        assertThat(rhr.change).isCloseTo(-3.0, within(1e-9))
        assertThat(rhr.unit).isEqualTo(HealthMetricUnit.BPM)
        assertThat(rhr.latest?.date).isEqualTo(today.minusDays(1))

        val hrv = trends.trend(HealthMetric.HRV)!!
        assertThat(hrv.unit).isEqualTo(HealthMetricUnit.MILLISECONDS)
        assertThat(hrv.baseline).isCloseTo(50.0, within(1e-9))
        assertThat(hrv.observationCount7d).isEqualTo(4)
        assertThat(hrv.average7d).isCloseTo(60.0, within(1e-9))
        assertThat(hrv.change).isCloseTo(10.0, within(1e-9))
        assertThat(hrv.latest?.date).isEqualTo(today.minusDays(1))

        val spo2 = trends.trend(HealthMetric.SPO2)!!
        assertThat(spo2.targetMin).isEqualTo(95.0)
        assertThat(spo2.targetMax).isEqualTo(100.0)
        assertThat(spo2.baseline).isNull()
        assertThat(spo2.change).isNull()
    }

    @Test
    fun `delta is null without prior history instead of zero by construction`() {
        val metrics = mutableListOf<DailyMetrics>()
        (1..3).forEach { daysAgo ->
            metrics += day(today.minusDays(daysAgo.toLong()), sleep = 420, rhr = 57.0, hrv = 60.0)
        }
        metrics += day(today.minusDays(4), hrv = 60.0)

        val trends = calculator.calculate(metrics, today, windowDays = 7)

        val rhr = trends.trend(HealthMetric.RESTING_HEART_RATE)!!
        assertThat(rhr.average7d).isCloseTo(57.0, within(1e-9))
        assertThat(rhr.baseline).isNull()
        assertThat(rhr.change).isNull()

        val hrv = trends.trend(HealthMetric.HRV)!!
        assertThat(hrv.average7d).isCloseTo(60.0, within(1e-9))
        assertThat(hrv.baseline).isNull()
        assertThat(hrv.change).isNull()
    }

    @Test
    fun `one or two observations and a short HRV week never become a seven day average`() {
        val metrics = mutableListOf<DailyMetrics>()
        (1..2).forEach { daysAgo ->
            metrics += day(today.minusDays(daysAgo.toLong()), sleep = 420, rhr = 57.0, spo2 = 97.0)
        }
        metrics += day(today.minusDays(3), hrv = 60.0, spo2 = 97.0)
        (4..5).forEach { daysAgo -> metrics += day(today.minusDays(daysAgo.toLong()), hrv = 60.0) }

        val trends = calculator.calculate(metrics, today, windowDays = 7)

        val sleep = trends.trend(HealthMetric.SLEEP)!!
        assertThat(sleep.observationCount7d).isEqualTo(2)
        assertThat(sleep.average7d).isNull()
        assertThat(sleep.rollingAverage7d).isEmpty()

        val rhr = trends.trend(HealthMetric.RESTING_HEART_RATE)!!
        assertThat(rhr.observationCount7d).isEqualTo(2)
        assertThat(rhr.average7d).isNull()
        assertThat(rhr.rollingAverage7d).isEmpty()

        // The HRV floor is four complete days, aligned with readiness.
        val hrv = trends.trend(HealthMetric.HRV)!!
        assertThat(hrv.observationCount7d).isEqualTo(3)
        assertThat(hrv.average7d).isNull()
        assertThat(hrv.rollingAverage7d).isEmpty()

        val spo2 = trends.trend(HealthMetric.SPO2)!!
        assertThat(spo2.observationCount7d).isEqualTo(3)
        assertThat(spo2.average7d).isCloseTo(97.0, within(1e-9))
    }

    @Test
    fun `baselines need their minimum prior observations`() {
        val rhrMetrics = mutableListOf<DailyMetrics>()
        (1..3).forEach { daysAgo -> rhrMetrics += day(today.minusDays(daysAgo.toLong()), rhr = 57.0) }
        (7..8).forEach { daysAgo -> rhrMetrics += day(today.minusDays(daysAgo.toLong()), rhr = 60.0) }

        val rhrTrends = calculator.calculate(rhrMetrics, today, windowDays = 30)
        val rhr = rhrTrends.trend(HealthMetric.RESTING_HEART_RATE)!!
        assertThat(rhr.baseline).isNull()
        assertThat(rhr.change).isNull()

        val hrvMetrics = mutableListOf<DailyMetrics>()
        (1..4).forEach { daysAgo -> hrvMetrics += day(today.minusDays(daysAgo.toLong()), hrv = 60.0) }
        (7..12).forEach { daysAgo -> hrvMetrics += day(today.minusDays(daysAgo.toLong()), hrv = 50.0) }

        val hrvTrends = calculator.calculate(hrvMetrics, today, windowDays = 30)
        val hrv = hrvTrends.trend(HealthMetric.HRV)!!
        assertThat(hrv.baseline).isNull()
        assertThat(hrv.change).isNull()
    }

    @Test
    fun `today alone is plotted but leaves latest and every average null`() {
        val trends = calculator.calculate(listOf(day(today, hrv = 60.0)), today, windowDays = 7)

        val hrv = trends.trend(HealthMetric.HRV)!!
        assertThat(hrv.points).hasSize(1)
        assertThat(hrv.points.single().value).isCloseTo(60.0, within(1e-9))
        assertThat(hrv.latest).isNull()
        assertThat(hrv.observationCount7d).isZero()
        assertThat(hrv.average7d).isNull()
        assertThat(hrv.baseline).isNull()
        assertThat(hrv.change).isNull()
        assertThat(hrv.rollingAverage7d).isEmpty()
    }

    @Test
    fun `keeps the last row when the same date appears twice`() {
        val metrics = listOf(
            day(today, sleep = 420),
            day(today, sleep = 480),
        )

        val trends = calculator.calculate(metrics, today, windowDays = 7)

        assertThat(trends.days).hasSize(1)
        assertThat(trends.trend(HealthMetric.SLEEP)!!.points.single().value).isEqualTo(480.0)
        assertThat(trends.trend(HealthMetric.SLEEP)!!.latest).isNull()
    }

    @Test
    fun `returns no series when every value is absent`() {
        val trends = calculator.calculate(emptyList(), today, windowDays = 30)

        assertThat(trends.hasData).isFalse()
        assertThat(trends.daysWithAnyMetric).isZero()
        assertThat(trends.trends).hasSize(4)
        assertThat(trends.trends).allSatisfy { trend ->
            assertThat(trend.hasData).isFalse()
            assertThat(trend.observationCount7d).isZero()
            assertThat(trend.average7d).isNull()
            assertThat(trend.baseline).isNull()
            assertThat(trend.change).isNull()
            assertThat(trend.latest).isNull()
        }
    }

    @Test
    fun `rejects a non positive window`() {
        assertThatThrownBy { calculator.calculate(emptyList(), today, windowDays = 0) }
            .isInstanceOf(IllegalArgumentException::class.java)
    }

    private fun day(
        date: LocalDate,
        sleep: Int? = null,
        rhr: Double? = null,
        hrv: Double? = null,
        spo2: Double? = null,
    ) = DailyMetrics(
        date = date,
        sleepDurationMin = sleep,
        restingHeartRate = rhr,
        hrvRmssdMs = hrv,
        spo2Avg = spo2,
    )
}
