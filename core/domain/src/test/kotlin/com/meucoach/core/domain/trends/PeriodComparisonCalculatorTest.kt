package com.meucoach.core.domain.trends

import com.meucoach.core.model.ActivityModality
import com.meucoach.core.model.ActivitySource
import com.meucoach.core.model.ActivitySummary
import com.meucoach.core.model.Distance
import com.meucoach.core.model.ModalitySource
import com.meucoach.core.model.Pace
import com.meucoach.core.model.Sport
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.assertj.core.api.Assertions.within
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

class PeriodComparisonCalculatorTest {
    private val calculator = PeriodComparisonCalculator()
    private val zone = ZoneId.of("America/Sao_Paulo")
    private val today = LocalDate.of(2026, 5, 25)

    @Test
    fun `summarizes a closed month with volume, distance and active days`() {
        val period = ComparisonPeriod.ofMonth(YearMonth.of(2026, 2))
        val runs = listOf(
            activity("feb-1", "2026-02-03T10:00:00Z", distanceM = 5_000.0, durationSec = 1_800),
            activity("feb-2", "2026-02-03T22:00:00Z", distanceM = 3_000.0, durationSec = 1_200),
            activity("feb-3", "2026-02-10T10:00:00Z", distanceM = 0.0, durationSec = 1_500),
        )

        val summary = calculator.summarize(runs, period, zone, today)

        assertThat(summary.isPartial).isFalse()
        assertThat(summary.elapsedDays).isEqualTo(28)
        assertThat(summary.coveredUntil).isEqualTo(LocalDate.of(2026, 2, 28))
        assertThat(summary.volume.runs).isEqualTo(3)
        assertThat(summary.volume.activeDays).isEqualTo(2)
        assertThat(PeriodComparisonCalculator.RULE_ID).isEqualTo("R-TRENDS-01")
        assertThat(summary.volume.runsWithDistance).isEqualTo(2)
        assertThat(summary.volume.distanceKm).isEqualTo(8.0)
        assertThat(summary.volume.totalDurationSec).isEqualTo(4_500)
        assertThat(summary.volume.longestDistanceKm).isEqualTo(5.0)
        assertThat(summary.durationMin).isEqualTo(75.0)
        // Weekly rates use the observable window, which starts at the first recorded run.
        assertThat(summary.startedOn).isEqualTo(LocalDate.of(2026, 2, 3))
        assertThat(summary.exposureDays).isEqualTo(26)
        assertThat(summary.distanceKmPerWeek).isCloseTo(8.0 / (26.0 / 7.0), within(0.0001))
        assertThat(summary.runsPerWeek).isCloseTo(3.0 / (26.0 / 7.0), within(0.0001))
        assertThat(summary.activeDaysPerWeek).isCloseTo(2.0 / (26.0 / 7.0), within(0.0001))
    }

    @Test
    fun `suppresses weekly rates when the observable window is shorter than two weeks`() {
        val period = ComparisonPeriod.ofMonth(YearMonth.of(2026, 2))
        val runs = listOf(
            activity("late-start", "2026-02-20T10:00:00Z", distanceM = 5_000.0, durationSec = 1_800),
        )

        val summary = calculator.summarize(runs, period, zone, today)

        assertThat(summary.startedOn).isEqualTo(LocalDate.of(2026, 2, 20))
        assertThat(summary.exposureDays).isEqualTo(9)
        assertThat(summary.isWeeklyRateReliable).isFalse()
        assertThat(summary.distanceKmPerWeek).isNull()
        assertThat(summary.runsPerWeek).isNull()
        assertThat(summary.activeDaysPerWeek).isNull()
        assertThat(summary.volume.distanceKm).isEqualTo(5.0)
    }

    @Test
    fun `suppresses weekly run and active-day rates for a short partial month`() {
        val period = ComparisonPeriod.ofMonth(YearMonth.of(2026, 5))
        val runs = listOf(
            activity("may-1", "2026-05-02T10:00:00Z", distanceM = 5_000.0, durationSec = 1_800),
            activity("may-2", "2026-05-03T10:00:00Z", distanceM = 4_000.0, durationSec = 1_500),
        )

        val summary = calculator.summarize(runs, period, zone, LocalDate.of(2026, 5, 5))

        assertThat(summary.isPartial).isTrue()
        assertThat(summary.startedOn).isEqualTo(LocalDate.of(2026, 5, 2))
        assertThat(summary.exposureDays).isEqualTo(4)
        assertThat(summary.isWeeklyRateReliable).isFalse()
        assertThat(summary.distanceKmPerWeek).isNull()
        assertThat(summary.durationMinPerWeek).isNull()
        assertThat(summary.runsPerWeek).isNull()
        assertThat(summary.activeDaysPerWeek).isNull()
        assertThat(summary.volume.runs).isEqualTo(2)
        assertThat(summary.volume.activeDays).isEqualTo(2)
    }

    @Test
    fun `keeps weekly run and active-day rates on a reliable window`() {
        val runs = listOf(
            activity("may-1", "2026-05-02T10:00:00Z", distanceM = 5_000.0, durationSec = 1_800),
            activity("may-2", "2026-05-02T22:00:00Z", distanceM = 3_000.0, durationSec = 1_200),
            activity("may-3", "2026-05-10T10:00:00Z", distanceM = 4_000.0, durationSec = 1_500),
        )

        val summary = calculator.summarize(
            runs,
            ComparisonPeriod.trailingDays(today, 28),
            zone,
            today,
        )

        assertThat(summary.isWeeklyRateReliable).isTrue()
        assertThat(summary.exposureDays).isEqualTo(24)
        assertThat(summary.runsPerWeek).isCloseTo(3.0 / (24.0 / 7.0), within(0.0001))
        assertThat(summary.activeDaysPerWeek).isCloseTo(2.0 / (24.0 / 7.0), within(0.0001))
    }

    @Test
    fun `uses the profile timezone to assign a run to its local month`() {
        // 2026-03-01T01:30Z is still 2026-02-28 22:30 in São Paulo.
        val instant = Instant.parse("2026-03-01T01:30:00Z")
        val run = activity("late-feb", instant, distanceM = 4_000.0, durationSec = 1_500)

        val february = calculator.summarize(
            listOf(run),
            ComparisonPeriod.ofMonth(YearMonth.of(2026, 2)),
            zone,
            today,
        )
        val march = calculator.summarize(
            listOf(run),
            ComparisonPeriod.ofMonth(YearMonth.of(2026, 3)),
            zone,
            today,
        )

        assertThat(february.volume.runs).isEqualTo(1)
        assertThat(february.volume.distanceKm).isEqualTo(4.0)
        assertThat(march.volume.runs).isZero()
        assertThat(march.volume.distanceKm).isNull()
    }

    @Test
    fun `marks the current month as partial and normalizes weekly volume by elapsed days`() {
        val may = ComparisonPeriod.ofMonth(YearMonth.of(2026, 5))
        val runs = listOf(
            activity("may-1", "2026-05-02T10:00:00Z", distanceM = 6_000.0, durationSec = 2_100),
            activity("may-2", "2026-05-20T10:00:00Z", distanceM = 5_000.0, durationSec = 1_800),
            activity("future", "2026-05-26T10:00:00Z", distanceM = 9_000.0, durationSec = 3_600),
        )

        val summary = calculator.summarize(runs, may, zone, today)

        assertThat(summary.isPartial).isTrue()
        assertThat(summary.elapsedDays).isEqualTo(25)
        assertThat(summary.period.days).isEqualTo(31)
        assertThat(summary.coveredUntil).isEqualTo(today)
        assertThat(summary.volume.runs).isEqualTo(2)
        assertThat(summary.volume.distanceKm).isEqualTo(11.0)
        // The first recorded run is May 2nd, so the observable window has 24 days.
        assertThat(summary.startedOn).isEqualTo(LocalDate.of(2026, 5, 2))
        assertThat(summary.exposureDays).isEqualTo(24)
        assertThat(summary.distanceKmPerWeek).isCloseTo(11.0 / (24.0 / 7.0), within(0.0001))
        assertThat(summary.runsPerWeek).isCloseTo(2.0 / (24.0 / 7.0), within(0.0001))
    }

    @Test
    fun `a trailing window ending today is not partial`() {
        val period = ComparisonPeriod.trailingDays(today, 28)
        val summary = calculator.summarize(emptyList(), period, zone, today)

        assertThat(period.start).isEqualTo(LocalDate.of(2026, 4, 28))
        assertThat(summary.isPartial).isFalse()
        assertThat(summary.elapsedDays).isEqualTo(28)
    }

    @Test
    fun `excludes walks and other sports from running comparison`() {
        val walk = activity(
            "walk",
            "2026-02-04T10:00:00Z",
            distanceM = 4_000.0,
            durationSec = 2_400,
            sport = Sport.WALKING,
        )
        val other = activity(
            "other",
            "2026-02-05T10:00:00Z",
            distanceM = 10_000.0,
            durationSec = 2_400,
            sport = Sport.OTHER,
        )
        val run = activity("run", "2026-02-06T10:00:00Z", distanceM = 5_000.0, durationSec = 1_800)

        val summary = calculator.summarize(
            listOf(walk, other, run),
            ComparisonPeriod.ofMonth(YearMonth.of(2026, 2)),
            zone,
            today,
        )

        assertThat(summary.volume.runs).isEqualTo(1)
        assertThat(summary.volume.distanceKm).isEqualTo(5.0)
        assertThat(summary.volume.activeDays).isEqualTo(1)
    }

    @Test
    fun `reports missing distance and duration honestly without inventing zeros`() {
        val zeroDistance = activity(
            "no-gps",
            "2026-02-07T10:00:00Z",
            distanceM = 0.0,
            durationSec = 1_800,
        )

        val summary = calculator.summarize(
            listOf(zeroDistance),
            ComparisonPeriod.ofMonth(YearMonth.of(2026, 2)),
            zone,
            today,
        )

        assertThat(summary.volume.runs).isEqualTo(1)
        assertThat(summary.volume.runsWithDistance).isZero()
        assertThat(summary.volume.distanceKm).isNull()
        assertThat(summary.volume.longestDistanceKm).isNull()
        assertThat(summary.distanceKmPerWeek).isNull()
        assertThat(summary.volume.totalDurationSec).isEqualTo(1_800)

        val empty = calculator.summarize(
            emptyList(),
            ComparisonPeriod.ofMonth(YearMonth.of(2026, 2)),
            zone,
            today,
        )
        assertThat(empty.volume.runs).isZero()
        assertThat(empty.volume.distanceKm).isNull()
        assertThat(empty.volume.totalDurationSec).isNull()
        assertThat(empty.durationMin).isNull()
        assertThat(empty.distanceKmPerWeek).isNull()
        assertThat(empty.heartRate.averageBpm).isNull()
        assertThat(empty.outdoor.averagePace).isNull()
        assertThat(empty.treadmill.efficiencyMetersPerBeat).isNull()
    }

    @Test
    fun `activity flagged without distance counts as a run but not as volume`() {
        val noDistance = activity("no-distance", "2026-02-07T10:00:00Z", distanceM = 10_000.0)
            .copy(distance = Distance(0.0), hasDistance = false)
        val measured = activity("measured", "2026-02-08T10:00:00Z", distanceM = 5_000.0)

        val summary = calculator.summarize(
            listOf(noDistance, measured),
            ComparisonPeriod.ofMonth(YearMonth.of(2026, 2)),
            zone,
            today,
        )

        assertThat(summary.volume.runs).isEqualTo(2)
        assertThat(summary.volume.runsWithDistance).isEqualTo(1)
        assertThat(summary.volume.distanceKm).isEqualTo(5.0)
        assertThat(summary.volume.longestDistanceKm).isEqualTo(5.0)
        assertThat(summary.hasCompleteDistanceCoverage).isFalse()
    }

    @Test
    fun `averages heart rate only over runs that recorded it`() {
        val runs = listOf(
            activity("a", "2026-02-03T10:00:00Z", averageHeartRate = 150),
            activity("b", "2026-02-04T10:00:00Z", averageHeartRate = 161),
            activity("c", "2026-02-05T10:00:00Z", averageHeartRate = null),
        )

        val summary = calculator.summarize(
            runs,
            ComparisonPeriod.ofMonth(YearMonth.of(2026, 2)),
            zone,
            today,
        )

        assertThat(summary.heartRate.runs).isEqualTo(2)
        assertThat(summary.heartRate.averageBpm).isEqualTo(156)
    }

    @Test
    fun `splits pace and efficiency between outdoor and treadmill`() {
        val runs = listOf(
            outdoor("out-1", "2026-02-03T10:00:00Z", paceSec = 360, heartRate = 150),
            outdoor("out-2", "2026-02-04T10:00:00Z", paceSec = 366, heartRate = 152),
            outdoor("out-no-hr", "2026-02-05T10:00:00Z", paceSec = 372, heartRate = null),
            treadmill("tread-1", "2026-02-06T10:00:00Z", paceSec = 330, heartRate = 148),
            activity(
                "unknown-modality",
                "2026-02-07T10:00:00Z",
                averagePace = Pace.fromSecondsPerKm(345),
                averageHeartRate = 149,
                modality = ActivityModality.UNKNOWN,
            ),
        )

        val summary = calculator.summarize(
            runs,
            ComparisonPeriod.ofMonth(YearMonth.of(2026, 2)),
            zone,
            today,
        )

        assertThat(summary.outdoor.runs).isEqualTo(3)
        assertThat(summary.outdoor.paceRuns).isEqualTo(3)
        assertThat(summary.outdoor.averagePace).isEqualTo(Pace.fromSecondsPerKm(366))
        assertThat(summary.outdoor.efficiencyRuns).isEqualTo(2)
        assertThat(summary.outdoor.efficiencyMetersPerBeat).isCloseTo(
            ((60_000.0 / 360.0) / 150.0 + (60_000.0 / 366.0) / 152.0) / 2.0,
            within(0.0001),
        )
        assertThat(summary.treadmill.runs).isEqualTo(1)
        assertThat(summary.treadmill.paceRuns).isEqualTo(1)
        assertThat(summary.treadmill.averagePace).isEqualTo(Pace.fromSecondsPerKm(330))
        assertThat(summary.treadmill.efficiencyRuns).isEqualTo(1)
        assertThat(summary.treadmill.efficiencyMetersPerBeat).isCloseTo(
            (60_000.0 / 330.0) / 148.0,
            within(0.0001),
        )
        assertThat(summary.unknownModalityRuns).isEqualTo(1)
        assertThat(summary.heartRate.runs).isEqualTo(4)
    }

    @Test
    fun `treats a bare treadmill sport as treadmill modality`() {
        val run = activity(
            "bare-treadmill",
            "2026-02-03T10:00:00Z",
            sport = Sport.TREADMILL,
            modality = ActivityModality.UNKNOWN,
        )

        val summary = calculator.summarize(
            listOf(run),
            ComparisonPeriod.ofMonth(YearMonth.of(2026, 2)),
            zone,
            today,
        )

        assertThat(summary.treadmill.runs).isEqualTo(1)
        assertThat(summary.outdoor.runs).isZero()
        assertThat(summary.unknownModalityRuns).isZero()
    }

    @Test
    fun `compares B against A with absolute and percent deltas`() {
        val february = ComparisonPeriod.ofMonth(YearMonth.of(2026, 2))
        val may = ComparisonPeriod.ofMonth(YearMonth.of(2026, 5))
        val runs = listOf(
            activity("feb-1", "2026-02-03T10:00:00Z", distanceM = 5_000.0, durationSec = 1_800, avgHr = 150),
            activity("feb-2", "2026-02-10T10:00:00Z", distanceM = 5_000.0, durationSec = 1_800, avgHr = 160),
            activity("may-1", "2026-05-03T10:00:00Z", distanceM = 8_000.0, durationSec = 2_700, avgHr = 148),
            activity("may-2", "2026-05-10T10:00:00Z", distanceM = 8_000.0, durationSec = 2_700, avgHr = 152),
            activity("may-3", "2026-05-12T10:00:00Z", distanceM = 8_000.0, durationSec = 2_700, avgHr = 151),
        )

        val comparison = calculator.compare(runs, february, may, zone, today)

        assertThat(comparison.a.volume.runs).isEqualTo(2)
        assertThat(comparison.b.volume.runs).isEqualTo(3)
        assertThat(comparison.distanceKm.a).isEqualTo(10.0)
        assertThat(comparison.distanceKm.b).isEqualTo(24.0)
        assertThat(comparison.distanceKm.absolute).isEqualTo(14.0)
        assertThat(comparison.distanceKm.percent).isCloseTo(140.0, within(0.0001))
        assertThat(comparison.runs.absolute).isEqualTo(1.0)
        assertThat(comparison.runs.percent).isCloseTo(50.0, within(0.0001))
        assertThat(comparison.averageHeartRate.a).isEqualTo(155.0)
        assertThat(comparison.averageHeartRate.b).isEqualTo(150.0)
        assertThat(comparison.averageHeartRate.absolute).isEqualTo(-5.0)
        assertThat(comparison.heartRateComparable).isFalse()
        assertThat(comparison.a.hasCompleteDistanceCoverage).isTrue()
    }

    @Test
    fun `uses counts as sample sizes and leaves deltas null when either side is missing`() {
        val february = ComparisonPeriod.ofMonth(YearMonth.of(2026, 2))
        val may = ComparisonPeriod.ofMonth(YearMonth.of(2026, 5))
        val runs = listOf(
            activity("feb-1", "2026-02-03T10:00:00Z", distanceM = 5_000.0, durationSec = 1_800),
            activity("may-1", "2026-05-03T10:00:00Z", distanceM = 0.0, durationSec = 2_100),
        )

        val comparison = calculator.compare(runs, february, may, zone, today)

        assertThat(comparison.distanceKm.a).isEqualTo(5.0)
        assertThat(comparison.distanceKm.b).isNull()
        assertThat(comparison.distanceKm.absolute).isNull()
        assertThat(comparison.distanceKm.percent).isNull()
        assertThat(comparison.durationMin.a).isEqualTo(30.0)
        assertThat(comparison.durationMin.b).isEqualTo(35.0)
        assertThat(comparison.durationMin.absolute).isEqualTo(5.0)
        assertThat(comparison.averageHeartRate.a).isNull()
        assertThat(comparison.averageHeartRate.b).isNull()
        assertThat(comparison.outdoorAveragePaceSecPerKm.a).isNull()
    }

    @Test
    fun `never divides percent by a zero baseline`() {
        val delta = MetricDelta(a = 0.0, b = 4.0)

        assertThat(delta.absolute).isEqualTo(4.0)
        assertThat(delta.percent).isNull()
        assertThat(MetricDelta(a = null, b = 4.0).hasBoth).isFalse()
        assertThat(MetricDelta(a = 4.0, b = 2.0).percent).isEqualTo(-50.0)
    }

    @Test
    fun `rejects invalid periods and future starts`() {
        assertThatThrownBy {
            ComparisonPeriod(LocalDate.of(2026, 5, 2), LocalDate.of(2026, 5, 1))
        }.isInstanceOf(IllegalArgumentException::class.java)
        assertThatThrownBy {
            ComparisonPeriod.trailingDays(today, 0)
        }.isInstanceOf(IllegalArgumentException::class.java)
        assertThatThrownBy {
            calculator.summarize(
                emptyList(),
                ComparisonPeriod.ofMonth(YearMonth.of(2026, 6)),
                zone,
                today,
            )
        }.isInstanceOf(IllegalArgumentException::class.java)
    }

    @Test
    fun `month factory spans leap february and handles year boundaries`() {
        assertThat(ComparisonPeriod.ofMonth(YearMonth.of(2028, 2)).days).isEqualTo(29)
        val december = calculator.summarize(
            emptyList(),
            ComparisonPeriod.ofMonth(YearMonth.of(2026, 12)),
            zone,
            LocalDate.of(2027, 1, 2),
        )
        // A closed month in the past stays complete even after the year rolls.
        assertThat(december.isPartial).isFalse()
        assertThat(december.elapsedDays).isEqualTo(31)
    }

    @Test
    fun `summarizeMonths matches individual monthly summaries`() {
        val runs = listOf(
            activity("jan", "2026-01-15T10:00:00Z", distanceM = 4_000.0, durationSec = 1_500),
            outdoor("feb-out", "2026-02-03T10:00:00Z", paceSec = 360, heartRate = 150),
            treadmill("mar-tread", "2026-03-10T10:00:00Z", paceSec = 330, heartRate = 148),
            activity("may-1", "2026-05-02T10:00:00Z", distanceM = 6_000.0, durationSec = 2_100),
            activity("may-future", "2026-05-26T10:00:00Z", distanceM = 9_000.0, durationSec = 3_600),
            // 2026-03-01T01:30Z is still 2026-02-28 22:30 in São Paulo.
            activity("feb-boundary", "2026-03-01T01:30:00Z", distanceM = 3_000.0, durationSec = 1_200),
        )
        val months = listOf(
            YearMonth.of(2026, 2),
            YearMonth.of(2026, 3),
            YearMonth.of(2026, 4),
            YearMonth.of(2026, 5),
        )

        val summaries = calculator.summarizeMonths(runs, months, zone, today)

        assertThat(summaries.keys).containsExactlyInAnyOrderElementsOf(months)
        months.forEach { month ->
            assertThat(summaries[month]).isEqualTo(
                calculator.summarize(runs, ComparisonPeriod.ofMonth(month), zone, today),
            )
        }
        assertThat(summaries.getValue(YearMonth.of(2026, 2)).volume.runs).isEqualTo(2)
        assertThat(summaries.getValue(YearMonth.of(2026, 3)).treadmill.runs).isEqualTo(1)
        assertThat(summaries.getValue(YearMonth.of(2026, 4)).volume.runs).isZero()
        assertThat(summaries.getValue(YearMonth.of(2026, 5)).isPartial).isTrue()
        assertThat(summaries.getValue(YearMonth.of(2026, 5)).volume.runs).isEqualTo(1)

        val withoutEarlierRun = runs.filterNot { it.id == "jan" }
        assertThat(
            calculator.summarizeMonths(withoutEarlierRun, listOf(YearMonth.of(2026, 2)), zone, today)
                .getValue(YearMonth.of(2026, 2)),
        ).isEqualTo(
            calculator.summarize(
                withoutEarlierRun,
                ComparisonPeriod.ofMonth(YearMonth.of(2026, 2)),
                zone,
                today,
            ),
        )
    }

    @Test
    fun `summarizeMonths handles empty months and empty activities`() {
        val runs = listOf(activity("feb", "2026-02-03T10:00:00Z"))
        assertThat(calculator.summarizeMonths(runs, emptyList(), zone, today)).isEmpty()

        val months = listOf(YearMonth.of(2026, 2), YearMonth.of(2026, 5))
        val empty = calculator.summarizeMonths(emptyList(), months, zone, today)
        months.forEach { month ->
            assertThat(empty[month]).isEqualTo(
                calculator.summarize(emptyList(), ComparisonPeriod.ofMonth(month), zone, today),
            )
        }
        val februaryEmpty = empty.getValue(YearMonth.of(2026, 2))
        assertThat(februaryEmpty.volume.runs).isZero()
        assertThat(februaryEmpty.volume.distanceKm).isNull()
        assertThat(februaryEmpty.startedOn).isNull()
        assertThat(februaryEmpty.exposureDays).isEqualTo(28)
        assertThat(empty.getValue(YearMonth.of(2026, 5)).isPartial).isTrue()

        assertThat(
            calculator.summarizeMonths(runs, listOf(YearMonth.of(2026, 2), YearMonth.of(2026, 2)), zone, today),
        ).containsOnlyKeys(YearMonth.of(2026, 2))

        assertThatThrownBy {
            calculator.summarizeMonths(runs, listOf(YearMonth.of(2026, 6)), zone, today)
        }.isInstanceOf(IllegalArgumentException::class.java)
    }

    private fun outdoor(id: String, start: String, paceSec: Int, heartRate: Int?) = activity(
        id = id,
        start = start,
        averagePace = Pace.fromSecondsPerKm(paceSec),
        averageHeartRate = heartRate,
        modality = ActivityModality.OUTDOOR,
    )

    private fun treadmill(id: String, start: String, paceSec: Int, heartRate: Int?) = activity(
        id = id,
        start = start,
        sport = Sport.TREADMILL,
        averagePace = Pace.fromSecondsPerKm(paceSec),
        averageHeartRate = heartRate,
        modality = ActivityModality.TREADMILL,
    )

    private fun activity(
        id: String,
        start: String,
        distanceM: Double = 5_000.0,
        durationSec: Int = 1_800,
        sport: Sport = Sport.RUNNING,
        averagePace: Pace? = null,
        averageHeartRate: Int? = null,
        avgHr: Int? = null,
        modality: ActivityModality = ActivityModality.OUTDOOR,
    ) = activity(
        id = id,
        start = Instant.parse(start),
        distanceM = distanceM,
        durationSec = durationSec,
        sport = sport,
        averagePace = averagePace,
        averageHeartRate = avgHr ?: averageHeartRate,
        modality = modality,
    )

    private fun activity(
        id: String,
        start: Instant,
        distanceM: Double = 5_000.0,
        durationSec: Int = 1_800,
        sport: Sport = Sport.RUNNING,
        averagePace: Pace? = null,
        averageHeartRate: Int? = null,
        modality: ActivityModality = ActivityModality.OUTDOOR,
    ) = ActivitySummary(
        id = id,
        source = ActivitySource.FIT,
        sport = sport,
        startTime = start,
        durationSec = durationSec,
        distance = Distance(distanceM),
        averageHeartRate = averageHeartRate,
        averagePace = averagePace,
        modality = modality,
        modalitySource = if (modality == ActivityModality.UNKNOWN) null else ModalitySource.PARSER,
    )
}
