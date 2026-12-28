package com.meucoach.app.ui.activitydetail

import com.meucoach.core.model.ActivitySample
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.Test

class ActivityChartDataTest {
    @Test
    fun `derives pace from speed and keeps heart rate`() {
        val data = chartData(
            listOf(
                sample(offset = 0, speed = 2.5, heartRate = 140),
                sample(offset = 10, speed = 3.0, heartRate = 150),
            ),
        )

        assertThat(data).isNotNull
        assertThat(data!!.points).hasSize(2)
        assertThat(data.points[0].paceSecPerKm).isEqualTo(400)
        assertThat(data.points[1].paceSecPerKm).isEqualTo(333)
        assertThat(data.points.map { it.heartRate }).containsExactly(140, 150)
        assertThat(data.paceRange).isEqualTo(333..400)
        assertThat(data.heartRateRange).isEqualTo(140..150)
        assertThat(data.durationSec).isEqualTo(10)
    }

    @Test
    fun `keeps gaps for samples without a usable speed`() {
        val data = chartData(
            listOf(
                sample(offset = 0, speed = 2.5),
                sample(offset = 10, speed = null),
                sample(offset = 20, speed = 0.0),
                sample(offset = 30, speed = 3.0),
            ),
        )

        assertThat(data!!.points.map { it.offsetSec }).containsExactly(0, 10, 20, 30)
        assertThat(data.points.map { it.paceSecPerKm }).containsExactly(400, null, null, 333)
        assertThat(data.paceRange).isEqualTo(333..400)
    }

    @Test
    fun `uses the real activity duration as axis when the tail has no speed`() {
        val data = chartData(
            samples = listOf(
                sample(offset = 0, speed = 2.5, heartRate = 140),
                sample(offset = 10, speed = 3.0, heartRate = 150),
                sample(offset = 20, speed = null, heartRate = null),
                sample(offset = 30, speed = null, heartRate = null),
            ),
            durationSec = 120,
        )!!

        assertThat(data.durationSec).isEqualTo(120)
        assertThat(data.points.last().offsetSec).isEqualTo(30)
        assertThat(data.points.last().paceSecPerKm).isNull()
        assertThat(data.paceRange).isEqualTo(333..400)
    }

    @Test
    fun `falls back to the last sample offset without an explicit duration`() {
        val data = chartData(
            listOf(
                sample(offset = 0, speed = 2.5),
                sample(offset = 10, speed = 2.5),
                sample(offset = 30, speed = null),
            ),
        )!!

        assertThat(data.durationSec).isEqualTo(30)
    }

    @Test
    fun `turns implausible speeds into gaps instead of clamping`() {
        val data = chartData(
            listOf(
                sample(offset = 0, speed = 10.0, heartRate = 120),
                sample(offset = 10, speed = 8.5, heartRate = 130),
                sample(offset = 20, speed = 3.0, heartRate = 150),
                sample(offset = 30, speed = 0.5, heartRate = 160),
                sample(offset = 40, speed = 0.1, heartRate = 165),
            ),
        )!!

        assertThat(data.points.map { it.paceSecPerKm })
            .containsExactly(null, null, 333, null, null)
        assertThat(data.paceRange).isEqualTo(333..333)
        assertThat(data.heartRateRange).isEqualTo(120..165)
    }

    @Test
    fun `plots heart rate even without speed`() {
        val data = chartData(
            samples = listOf(
                sample(offset = 0, speed = null, heartRate = 140),
                sample(offset = 10, speed = null, heartRate = 150),
                sample(offset = 20, speed = null, heartRate = 160),
            ),
            durationSec = 60,
        )!!

        assertThat(data.points).hasSize(3)
        assertThat(data.points.map { it.paceSecPerKm }).containsOnlyNulls()
        assertThat(data.points.map { it.heartRate }).containsExactly(140, 150, 160)
        assertThat(data.paceRange).isNull()
        assertThat(data.heartRateRange).isEqualTo(140..160)
        assertThat(data.durationSec).isEqualTo(60)
    }

    @Test
    fun `returns null when fewer than two usable samples remain`() {
        assertThat(chartData(emptyList())).isNull()
        assertThat(chartData(listOf(sample(offset = 0, speed = 2.5)))).isNull()
        assertThat(chartData(listOf(sample(offset = 0, speed = 0.0), sample(offset = 1, speed = 0.0)))).isNull()
    }

    @Test
    fun `hides the heart rate range when fewer than two values exist`() {
        val data = chartData(
            listOf(
                sample(offset = 0, speed = 2.5, heartRate = 150),
                sample(offset = 10, speed = 3.0),
            ),
        )

        assertThat(data!!.heartRateRange).isNull()
    }

    @Test
    fun `downsamples long series but keeps the last sample`() {
        val samples = List(1_000) { index ->
            sample(offset = index, speed = 2.5 + index % 5 * 0.1)
        }

        val data = chartData(samples, maxPoints = 100)!!

        assertThat(data.points.size).isLessThanOrEqualTo(100)
        assertThat(data.points.first().offsetSec).isZero()
        assertThat(data.points.last().offsetSec).isEqualTo(999)
    }

    @Test
    fun `downsampling preserves pace gaps and the last sample`() {
        val samples = List(300) { index ->
            sample(
                offset = index,
                speed = if (index in 120..139 || index == 299) null else 3.0,
                heartRate = 150,
            )
        }

        val data = chartData(samples, durationSec = 400, maxPoints = 20)!!

        assertThat(data.points.size).isLessThanOrEqualTo(20)
        assertThat(data.points.first().offsetSec).isZero()
        assertThat(data.points.last().offsetSec).isEqualTo(299)
        assertThat(data.points.last().paceSecPerKm).isNull()
        assertThat(data.points.any { it.offsetSec in 120..139 && it.paceSecPerKm == null }).isTrue()
        assertThat(data.durationSec).isEqualTo(400)
    }

    @Test
    fun `requires a valid point limit`() {
        assertThatThrownBy {
            chartData(listOf(sample(offset = 0, speed = 2.5), sample(offset = 1, speed = 2.5)), maxPoints = 1)
        }.isInstanceOf(IllegalArgumentException::class.java)
    }

    @Test
    fun `derives kilometre markers for three kilometres in thirty minutes`() {
        val speed = 3_000.0 / 1_800.0
        val samples = listOf(
            sample(offset = 0, speed = speed),
            sample(offset = 600, speed = speed),
            sample(offset = 1_200, speed = speed),
            sample(offset = 1_800, speed = speed),
        )

        val markers = kmMarkers(samples, durationSec = 1_800)

        assertThat(markers.map { it.km }).containsExactly(1, 2, 3)
        assertThat(markers[0].offsetSec).isBetween(599, 601)
        assertThat(markers[1].offsetSec).isBetween(1_199, 1_201)
        assertThat(markers[2].offsetSec).isBetween(1_799, 1_801)
        val data = chartData(samples, durationSec = 1_800)!!
        assertThat(data.kmMarkers).isEqualTo(markers)
    }

    @Test
    fun `does not invent kilometres during speed gaps`() {
        val samples = listOf(
            sample(offset = 0, speed = 2.5),
            sample(offset = 300, speed = 2.5),
            sample(offset = 450, speed = null),
            sample(offset = 600, speed = 2.5),
            sample(offset = 1_200, speed = 2.5),
        )

        val markers = kmMarkers(samples, durationSec = 1_200)

        assertThat(markers.map { it.km }).containsExactly(1, 2)
        assertThat(markers[0].offsetSec).isEqualTo(700)
        assertThat(markers[1].offsetSec).isEqualTo(1_100)
        assertThat(markers.none { it.offsetSec in 300..600 }).isTrue()
    }

    @Test
    fun `returns no kilometre markers without usable speed`() {
        val heartRateOnly = listOf(
            sample(offset = 0, speed = null, heartRate = 140),
            sample(offset = 600, speed = null, heartRate = 150),
            sample(offset = 1_200, speed = 0.0, heartRate = 160),
        )

        assertThat(kmMarkers(heartRateOnly, durationSec = 1_200)).isEmpty()
        val data = chartData(heartRateOnly, durationSec = 1_200)!!
        assertThat(data.kmMarkers).isEmpty()
        assertThat(kmMarkers(emptyList(), durationSec = 1_200)).isEmpty()
        assertThat(kmMarkers(heartRateOnly, durationSec = 0)).isEmpty()
    }

    @Test
    fun `returns no kilometre markers when speed coverage is under half the duration`() {
        val samples = listOf(
            sample(offset = 0, speed = 4.0),
            sample(offset = 300, speed = 4.0),
        )

        assertThat(kmMarkers(samples, durationSec = 1_000)).isEmpty()
        val data = chartData(samples, durationSec = 1_000)!!
        assertThat(data.kmMarkers).isEmpty()
    }

    @Test
    fun `accepts exactly half coverage and stops at the activity duration`() {
        val samples = listOf(
            sample(offset = 0, speed = 4.0),
            sample(offset = 300, speed = 4.0),
        )

        val markers = kmMarkers(samples, durationSec = 600)

        assertThat(markers.map { it.km }).containsExactly(1)
        assertThat(markers.single().offsetSec).isEqualTo(250)
    }

    @Test
    fun `cuts kilometre integration at the duration and caps markers at reached kms`() {
        val samples = listOf(
            sample(offset = 0, speed = 2.0),
            sample(offset = 2_000, speed = 2.0),
        )

        val markers = kmMarkers(samples, durationSec = 600)

        assertThat(markers.map { it.km }).containsExactly(1)
        assertThat(markers.single().offsetSec).isEqualTo(500)
        assertThat(approxKmAt(250, markers)).isNull()
        assertThat(approxKmAt(500, markers)).isEqualTo(1)
        assertThat(approxKmAt(600, markers)).isEqualTo(1)
    }

    private fun sample(offset: Int, speed: Double?, heartRate: Int? = null) = ActivitySample(
        offsetSec = offset,
        speedMps = speed,
        heartRate = heartRate,
    )
}
