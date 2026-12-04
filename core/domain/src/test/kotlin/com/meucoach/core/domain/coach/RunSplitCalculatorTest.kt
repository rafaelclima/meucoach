package com.meucoach.core.domain.coach

import com.meucoach.core.model.ActivityLap
import com.meucoach.core.model.ActivitySample
import com.meucoach.core.model.Pace
import org.assertj.core.api.Assertions.assertThat
import org.junit.Test

class RunSplitCalculatorTest {
    @Test
    fun `uses laps when they cover the activity`() {
        val laps = listOf(
            ActivityLap(
                index = 0,
                durationSec = 380,
                distanceM = 1_000.0,
                averageHeartRate = 145,
                maxHeartRate = 150,
                elevationGainM = 5.0,
            ),
            ActivityLap(
                index = 1,
                durationSec = 340,
                distanceM = 1_000.0,
                averageHeartRate = 155,
                maxHeartRate = 160,
                elevationGainM = 3.0,
            ),
        )

        val result = RunSplitCalculator.calculate(
            laps = laps,
            samples = emptyList(),
            totalDurationSec = 720,
            totalDistanceM = 2_000.0,
        )

        assertThat(result.missing).isEmpty()
        assertThat(result.splits).hasSize(2)
        assertThat(result.splits[0].source).isEqualTo(CoachRunSplitSource.LAP)
        assertThat(result.splits[0].distanceKm).isEqualTo(1.0)
        assertThat(result.splits[0].durationSec).isEqualTo(380)
        assertThat(result.splits[0].pace).isEqualTo(Pace.fromSecondsPerKm(380))
        assertThat(result.splits[0].averageHeartRate).isEqualTo(145)
        assertThat(result.splits[0].maxHeartRate).isEqualTo(150)
        assertThat(result.splits[0].elevationGainM).isEqualTo(5.0)
        assertThat(result.splits[0].isPartial).isFalse()
        assertThat(result.splits[1].pace).isEqualTo(Pace.fromSecondsPerKm(340))
        assertThat(result.splits[1].isPartial).isFalse()
    }

    @Test
    fun `marks a short final lap as partial`() {
        val laps = listOf(
            ActivityLap(index = 0, durationSec = 360, distanceM = 1_000.0),
            ActivityLap(index = 1, durationSec = 300, distanceM = 800.0),
        )

        val result = RunSplitCalculator.calculate(laps, emptyList(), 660, 1_800.0)

        assertThat(result.splits).hasSize(2)
        assertThat(result.splits[1].distanceKm).isEqualTo(0.8)
        assertThat(result.splits[1].isPartial).isTrue()
    }

    @Test
    fun `derives kilometre splits from treadmill speed without GPS`() {
        val samples = (0..1_800 step 60).map { offset ->
            ActivitySample(
                offsetSec = offset,
                speedMps = 1_000.0 / 360.0,
                heartRate = 140 + offset / 600,
            )
        }

        val result = RunSplitCalculator.calculate(
            laps = emptyList(),
            samples = samples,
            totalDurationSec = 1_800,
            totalDistanceM = 5_000.0,
        )

        assertThat(result.missing).isEmpty()
        assertThat(result.splits).hasSize(5)
        assertThat(result.splits.map { it.source }).containsOnly(CoachRunSplitSource.SAMPLE)
        assertThat(result.splits.map { it.durationSec }).containsOnly(360)
        assertThat(result.splits.map { it.pace }).containsOnly(Pace.fromSecondsPerKm(360))
        assertThat(result.splits.map { it.averageHeartRate }).doesNotContainNull()
        assertThat(result.splits.last().isPartial).isFalse()
    }

    @Test
    fun `marks the final sample split as partial and scales to the recorded distance`() {
        val samples = (0..1_800 step 60).map { offset ->
            ActivitySample(offsetSec = offset, speedMps = 1_000.0 / 360.0)
        }

        val result = RunSplitCalculator.calculate(
            laps = emptyList(),
            samples = samples,
            totalDurationSec = 1_800,
            totalDistanceM = 4_800.0,
        )

        assertThat(result.splits).hasSize(5)
        assertThat(result.splits.dropLast(1).map { it.distanceKm }).containsOnly(1.0)
        assertThat(result.splits.last().distanceKm).isCloseTo(0.8, within(1e-9))
        assertThat(result.splits.last().isPartial).isTrue()
        assertThat(result.splits.last().pace).isEqualTo(Pace.fromSecondsPerKm(375))
        assertThat(result.splits.sumOf { it.distanceKm }).isCloseTo(4.8, within(1e-9))
    }

    @Test
    fun `derives distance from GPS when speed is absent`() {
        val samples = (0..10).map { index ->
            ActivitySample(
                offsetSec = index * 60,
                latitude = -5.7900 + index * 0.00045,
                longitude = -35.2100,
            )
        }

        val result = RunSplitCalculator.calculate(
            laps = emptyList(),
            samples = samples,
            totalDurationSec = 600,
            totalDistanceM = 500.0,
        )

        assertThat(result.splits).hasSize(1)
        assertThat(result.splits.single().isPartial).isTrue()
        assertThat(result.splits.single().distanceKm).isCloseTo(0.5, within(1e-9))
    }

    @Test
    fun `falls back to samples when laps do not cover the activity`() {
        val laps = listOf(ActivityLap(index = 0, durationSec = 360, distanceM = 1_000.0))
        val samples = (0..720 step 60).map { offset ->
            ActivitySample(offsetSec = offset, speedMps = 1_000.0 / 360.0)
        }

        val result = RunSplitCalculator.calculate(
            laps = laps,
            samples = samples,
            totalDurationSec = 720,
            totalDistanceM = 2_000.0,
        )

        assertThat(result.splits).hasSize(2)
        assertThat(result.splits.map { it.source }).containsOnly(CoachRunSplitSource.SAMPLE)
    }

    @Test
    fun `returns empty splits and a missing fact without usable data`() {
        val result = RunSplitCalculator.calculate(
            laps = emptyList(),
            samples = emptyList(),
            totalDurationSec = 1_800,
            totalDistanceM = 5_000.0,
        )

        assertThat(result.splits).isEmpty()
        assertThat(result.missing).containsExactly(CoachMissingFact.SPLITS)
    }

    @Test
    fun `split heart rate and elevation stay absent when the samples lack them`() {
        val samples = (0..360 step 60).map { offset ->
            ActivitySample(offsetSec = offset, speedMps = 1_000.0 / 360.0)
        }

        val result = RunSplitCalculator.calculate(
            laps = emptyList(),
            samples = samples,
            totalDurationSec = 360,
            totalDistanceM = 1_000.0,
        )

        assertThat(result.splits).hasSize(1)
        assertThat(result.splits.single().averageHeartRate).isNull()
        assertThat(result.splits.single().maxHeartRate).isNull()
        assertThat(result.splits.single().elevationGainM).isNull()
    }

    @Test
    fun `sums positive altitude gain per split`() {
        val samples = (0..360 step 60).map { offset ->
            ActivitySample(
                offsetSec = offset,
                speedMps = 1_000.0 / 360.0,
                altitudeM = offset.toDouble(),
            )
        }

        val result = RunSplitCalculator.calculate(
            laps = emptyList(),
            samples = samples,
            totalDurationSec = 360,
            totalDistanceM = 1_000.0,
        )

        assertThat(result.splits.single().elevationGainM).isEqualTo(360.0)
    }

    private fun within(value: Double) = org.assertj.core.data.Offset.offset(value)
}
