package com.meucoach.core.domain.health

import com.meucoach.core.model.DailyMetricsSource
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

class HealthMetricsAggregatorTest {
    private val zone = ZoneId.of("UTC")
    private val from = LocalDate.of(2026, 10, 29)
    private val to = LocalDate.of(2026, 10, 30)

    @Test
    fun `assigns sleep to the wake date and merges overlaps across midnight`() {
        val data = HealthRawData(
            sleepSessions = listOf(
                HealthSleepSession(
                    start = Instant.parse("2026-10-29T23:00:00Z"),
                    end = Instant.parse("2026-10-30T02:00:00Z"),
                ),
                HealthSleepSession(
                    start = Instant.parse("2026-10-30T01:00:00Z"),
                    end = Instant.parse("2026-10-30T07:00:00Z"),
                ),
            ),
        )

        val metrics = HealthMetricsAggregator.aggregate(data, zone, from, to).single()

        assertThat(metrics.date).isEqualTo(LocalDate.of(2026, 10, 30))
        assertThat(metrics.sleepDurationMin).isEqualTo(480)
        assertThat(metrics.source).isEqualTo(DailyMetricsSource.HEALTH_CONNECT)
    }

    @Test
    fun `adds disjoint sleep sessions inside the same block`() {
        val data = HealthRawData(
            sleepSessions = listOf(
                HealthSleepSession(
                    Instant.parse("2026-10-30T00:00:00Z"),
                    Instant.parse("2026-10-30T02:00:00Z"),
                ),
                HealthSleepSession(
                    Instant.parse("2026-10-30T03:00:00Z"),
                    Instant.parse("2026-10-30T05:00:00Z"),
                ),
            ),
        )

        val aggregation = HealthMetricsAggregator.aggregateWithDiagnostics(data, zone, from, to)

        assertThat(aggregation.days.single().sleepDurationMin).isEqualTo(240)
        assertThat(aggregation.fragmentedSleepNights).isZero()
    }

    @Test
    fun `a partial session is absent and counted as suspect`() {
        val data = HealthRawData(
            sleepSessions = listOf(
                HealthSleepSession(
                    Instant.parse("2026-10-30T02:00:00Z"),
                    Instant.parse("2026-10-30T02:36:00Z"),
                ),
            ),
        )

        val aggregation = HealthMetricsAggregator.aggregateWithDiagnostics(data, zone, from, to)

        assertThat(aggregation.days.single().sleepDurationMin).isNull()
        assertThat(aggregation.suspectSleepNights).isEqualTo(1)
        assertThat(aggregation.fragmentedSleepNights).isZero()
        assertThat(aggregation.suspectSleepDates).containsExactly(LocalDate.of(2026, 10, 30))
    }

    @Test
    fun `a suspect night does not erase the other metrics of the day`() {
        val data = HealthRawData(
            sleepSessions = listOf(
                HealthSleepSession(
                    Instant.parse("2026-10-30T02:00:00Z"),
                    Instant.parse("2026-10-30T02:36:00Z"),
                ),
            ),
            restingHeartRates = listOf(HealthSample(Instant.parse("2026-10-30T01:00:00Z"), 56.0)),
        )

        val day = HealthMetricsAggregator.aggregate(data, zone, from, to).single()

        assertThat(day.sleepDurationMin).isNull()
        assertThat(day.restingHeartRate).isEqualTo(56.0)
    }

    @Test
    fun `a valid short night stays measured`() {
        val data = HealthRawData(
            sleepSessions = listOf(
                HealthSleepSession(
                    Instant.parse("2026-10-30T00:00:00Z"),
                    Instant.parse("2026-10-30T05:30:00Z"),
                ),
            ),
        )

        val aggregation = HealthMetricsAggregator.aggregateWithDiagnostics(data, zone, from, to)

        assertThat(aggregation.days.single().sleepDurationMin).isEqualTo(330)
        assertThat(aggregation.suspectSleepNights).isZero()
    }

    @Test
    fun `a fragmented night keeps only the largest block`() {
        val data = HealthRawData(
            sleepSessions = listOf(
                HealthSleepSession(
                    Instant.parse("2026-10-29T22:00:00Z"),
                    Instant.parse("2026-10-30T02:00:00Z"),
                ),
                HealthSleepSession(
                    Instant.parse("2026-10-30T05:00:00Z"),
                    Instant.parse("2026-10-30T09:00:00Z"),
                ),
            ),
        )

        val aggregation = HealthMetricsAggregator.aggregateWithDiagnostics(data, zone, from, to)

        assertThat(aggregation.days.single().sleepDurationMin).isEqualTo(240)
        assertThat(aggregation.fragmentedSleepNights).isEqualTo(1)
        assertThat(aggregation.suspectSleepNights).isZero()
    }

    @Test
    fun `a daytime nap does not inflate the night`() {
        val data = HealthRawData(
            sleepSessions = listOf(
                HealthSleepSession(
                    Instant.parse("2026-10-29T23:00:00Z"),
                    Instant.parse("2026-10-30T05:00:00Z"),
                ),
                HealthSleepSession(
                    Instant.parse("2026-10-30T14:00:00Z"),
                    Instant.parse("2026-10-30T14:30:00Z"),
                ),
            ),
        )

        assertThat(HealthMetricsAggregator.aggregate(data, zone, from, to).single().sleepDurationMin)
            .isEqualTo(360)
    }

    @Test
    fun `averages samples per local day`() {
        val data = HealthRawData(
            restingHeartRates = listOf(
                HealthSample(Instant.parse("2026-10-30T01:00:00Z"), 56.0),
                HealthSample(Instant.parse("2026-10-30T02:00:00Z"), 60.0),
                HealthSample(Instant.parse("2026-10-29T01:00:00Z"), 50.0),
            ),
            hrvRmssd = listOf(HealthSample(Instant.parse("2026-10-30T01:00:00Z"), 60.0)),
            oxygenSaturation = listOf(
                HealthSample(Instant.parse("2026-10-30T01:00:00Z"), 97.0),
                HealthSample(Instant.parse("2026-10-30T02:00:00Z"), 95.0),
            ),
        )

        val metrics = HealthMetricsAggregator.aggregate(data, zone, from, to)

        assertThat(metrics).hasSize(2)
        assertThat(metrics.last().restingHeartRate).isEqualTo(58.0)
        assertThat(metrics.last().hrvRmssdMs).isEqualTo(60.0)
        assertThat(metrics.last().spo2Avg).isEqualTo(96.0)
        assertThat(metrics.first().restingHeartRate).isEqualTo(50.0)
    }

    @Test
    fun `uses the profile timezone for the day boundary`() {
        // Locally this is 20:00-23:00 on Oct 29 in Sao Paulo, inside the night
        // window that ends Oct 30 at noon: the wake date owns the night.
        val saoPaulo = ZoneId.of("America/Sao_Paulo")
        val data = HealthRawData(
            sleepSessions = listOf(
                HealthSleepSession(
                    start = Instant.parse("2026-10-29T23:00:00Z"),
                    end = Instant.parse("2026-10-30T02:00:00Z"),
                ),
            ),
        )

        val metrics = HealthMetricsAggregator.aggregate(
            data,
            saoPaulo,
            LocalDate.of(2026, 10, 28),
            LocalDate.of(2026, 10, 30),
        ).single()

        assertThat(metrics.date).isEqualTo(LocalDate.of(2026, 10, 30))
        assertThat(metrics.sleepDurationMin).isEqualTo(180)
    }

    @Test
    fun `blocks across midnight are one summed night`() {
        val data = HealthRawData(
            sleepSessions = listOf(
                HealthSleepSession(
                    Instant.parse("2026-10-29T22:00:00Z"),
                    Instant.parse("2026-10-29T23:30:00Z"),
                ),
                HealthSleepSession(
                    Instant.parse("2026-10-30T00:30:00Z"),
                    Instant.parse("2026-10-30T06:00:00Z"),
                ),
            ),
        )

        val aggregation = HealthMetricsAggregator.aggregateWithDiagnostics(data, zone, from, to)

        assertThat(aggregation.days.single().date).isEqualTo(LocalDate.of(2026, 10, 30))
        assertThat(aggregation.days.single().sleepDurationMin).isEqualTo(420)
        assertThat(aggregation.suspectSleepNights).isZero()
        assertThat(aggregation.fragmentedSleepNights).isZero()
    }

    @Test
    fun `a session starting before the window counts only its clipped part`() {
        val data = HealthRawData(
            sleepSessions = listOf(
                HealthSleepSession(
                    Instant.parse("2026-10-29T16:00:00Z"),
                    Instant.parse("2026-10-29T20:00:00Z"),
                ),
                HealthSleepSession(
                    Instant.parse("2026-10-29T20:30:00Z"),
                    Instant.parse("2026-10-30T02:00:00Z"),
                ),
            ),
        )

        val aggregation = HealthMetricsAggregator.aggregateWithDiagnostics(data, zone, from, to)

        assertThat(aggregation.days.single().date).isEqualTo(LocalDate.of(2026, 10, 30))
        assertThat(aggregation.days.single().sleepDurationMin).isEqualTo(450)
        assertThat(aggregation.suspectSleepNights).isZero()
    }

    @Test
    fun `a session outside every night window is ignored without a suspect night`() {
        val data = HealthRawData(
            sleepSessions = listOf(
                HealthSleepSession(
                    Instant.parse("2026-10-30T14:00:00Z"),
                    Instant.parse("2026-10-30T15:00:00Z"),
                ),
            ),
        )

        val aggregation = HealthMetricsAggregator.aggregateWithDiagnostics(data, zone, from, to)

        assertThat(aggregation.days).isEmpty()
        assertThat(aggregation.suspectSleepNights).isZero()
        assertThat(aggregation.fragmentedSleepNights).isZero()
        assertThat(aggregation.suspectSleepDates).isEmpty()
    }

    @Test
    fun `filters dates outside the range`() {
        val data = HealthRawData(
            restingHeartRates = listOf(HealthSample(Instant.parse("2026-10-25T01:00:00Z"), 50.0)),
        )

        assertThat(HealthMetricsAggregator.aggregate(data, zone, from, to)).isEmpty()
    }

    @Test
    fun `discards an implausible HRV sample and keeps the valid ones`() {
        val data = HealthRawData(
            hrvRmssd = listOf(
                HealthSample(Instant.parse("2026-10-30T01:00:00Z"), 0.0),
                HealthSample(Instant.parse("2026-10-30T02:00:00Z"), 50.0),
                HealthSample(Instant.parse("2026-10-30T03:00:00Z"), 60.0),
            ),
            restingHeartRates = listOf(HealthSample(Instant.parse("2026-10-30T01:00:00Z"), 56.0)),
        )

        val aggregation = HealthMetricsAggregator.aggregateWithDiagnostics(data, zone, from, to)

        val day = aggregation.days.single()
        assertThat(day.hrvRmssdMs).isEqualTo(55.0)
        assertThat(day.restingHeartRate).isEqualTo(56.0)
        assertThat(aggregation.discardedImplausibleSamples).isEqualTo(1)
    }

    @Test
    fun `a day with only implausible SpO2 keeps the other metrics and null SpO2`() {
        val data = HealthRawData(
            restingHeartRates = listOf(HealthSample(Instant.parse("2026-10-30T01:00:00Z"), 56.0)),
            oxygenSaturation = listOf(
                HealthSample(Instant.parse("2026-10-30T01:00:00Z"), 0.0),
                HealthSample(Instant.parse("2026-10-30T02:00:00Z"), 140.0),
            ),
        )

        val aggregation = HealthMetricsAggregator.aggregateWithDiagnostics(data, zone, from, to)

        val day = aggregation.days.single()
        assertThat(day.spo2Avg).isNull()
        assertThat(day.restingHeartRate).isEqualTo(56.0)
        assertThat(aggregation.discardedImplausibleSamples).isEqualTo(2)
    }

    @Test
    fun `discards non-finite and out-of-range samples per metric`() {
        val data = HealthRawData(
            restingHeartRates = listOf(
                HealthSample(Instant.parse("2026-10-30T01:00:00Z"), Double.NaN),
                HealthSample(Instant.parse("2026-10-30T02:00:00Z"), 999.0),
                HealthSample(Instant.parse("2026-10-30T03:00:00Z"), 56.0),
            ),
            hrvRmssd = listOf(
                HealthSample(Instant.parse("2026-10-30T01:00:00Z"), Double.POSITIVE_INFINITY),
                HealthSample(Instant.parse("2026-10-30T02:00:00Z"), Double.NEGATIVE_INFINITY),
                HealthSample(Instant.parse("2026-10-30T03:00:00Z"), 40.0),
            ),
            oxygenSaturation = listOf(
                HealthSample(Instant.parse("2026-10-30T01:00:00Z"), Double.NaN),
                HealthSample(Instant.parse("2026-10-30T02:00:00Z"), 97.0),
            ),
        )

        val aggregation = HealthMetricsAggregator.aggregateWithDiagnostics(data, zone, from, to)

        val day = aggregation.days.single()
        assertThat(day.restingHeartRate).isEqualTo(56.0)
        assertThat(day.hrvRmssdMs).isEqualTo(40.0)
        assertThat(day.spo2Avg).isEqualTo(97.0)
        assertThat(aggregation.discardedImplausibleSamples).isEqualTo(5)
    }

    @Test
    fun `a day with no valid sample of any metric is not emitted`() {
        val data = HealthRawData(
            hrvRmssd = listOf(HealthSample(Instant.parse("2026-10-30T01:00:00Z"), 0.0)),
        )

        val aggregation = HealthMetricsAggregator.aggregateWithDiagnostics(data, zone, from, to)

        assertThat(aggregation.days).isEmpty()
        assertThat(aggregation.discardedImplausibleSamples).isEqualTo(1)
    }

    @Test
    fun `rejects an inverted range`() {
        assertThatThrownBy {
            HealthMetricsAggregator.aggregate(HealthRawData(), zone, to, from)
        }.isInstanceOf(IllegalArgumentException::class.java)
    }
}
