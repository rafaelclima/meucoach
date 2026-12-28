package com.meucoach.app.ui.activitydetail

import org.assertj.core.api.Assertions.assertThat
import org.junit.Test

class ActivityChartTest {
    @Test
    fun `describes both series with ranges and the real duration`() {
        val data = ActivityChartData(
            points = emptyList(),
            paceRange = 330..430,
            heartRateRange = 140..165,
            durationSec = 1_930,
        )

        assertThat(chartContentDescription(data)).isEqualTo(
            "Gráfico de ritmo e frequência cardíaca ao longo do tempo. " +
                "Ritmo de 5:30 a 7:10 /km; FC de 140 a 165 bpm; duração 32:10.",
        )
        assertThat(chartScaleNote(hasPace = true, hasHeartRate = true))
            .isEqualTo("Ritmo (/km) e FC (bpm) usam escalas independentes.")
    }

    @Test
    fun `omits the heart-rate part when there is only pace`() {
        val data = ActivityChartData(
            points = emptyList(),
            paceRange = 300..360,
            heartRateRange = null,
            durationSec = 600,
        )

        assertThat(chartContentDescription(data)).isEqualTo(
            "Gráfico de ritmo ao longo do tempo. Ritmo de 5:00 a 6:00 /km; duração 10:00.",
        )
        assertThat(chartScaleNote(hasPace = true, hasHeartRate = false))
            .isEqualTo("Ritmo em min/km, em escala própria do gráfico.")
    }

    @Test
    fun `omits the pace part when there is only heart rate`() {
        val data = ActivityChartData(
            points = emptyList(),
            paceRange = null,
            heartRateRange = 140..165,
            durationSec = 1_800,
        )

        assertThat(chartContentDescription(data)).isEqualTo(
            "Gráfico de frequência cardíaca ao longo do tempo. " +
                "FC de 140 a 165 bpm; duração 30:00.",
        )
        assertThat(chartScaleNote(hasPace = false, hasHeartRate = true))
            .isEqualTo("FC em bpm, em escala própria do gráfico.")
    }

    @Test
    fun `formats the selected point detail with pace, heart rate and derived km`() {
        val point = ActivityChartPoint(offsetSec = 600, paceSecPerKm = 360, heartRate = 150)
        val markers = listOf(ActivityKmMarker(km = 1, offsetSec = 580))

        assertThat(chartPointDetail(point, markers))
            .isEqualTo("Km ~1 · Tempo 10:00 · Ritmo 6:00 /km · FC 150 bpm")
    }

    @Test
    fun `uses dashes for missing values and omits km without reliable markers`() {
        val point = ActivityChartPoint(offsetSec = 90, paceSecPerKm = null, heartRate = null)

        assertThat(chartPointDetail(point, emptyList()))
            .isEqualTo("Tempo 1:30 · Ritmo — · FC —")
    }

    @Test
    fun `finds the nearest point for a touch fraction`() {
        val points = listOf(
            ActivityChartPoint(offsetSec = 0, paceSecPerKm = 360, heartRate = null),
            ActivityChartPoint(offsetSec = 600, paceSecPerKm = 360, heartRate = null),
            ActivityChartPoint(offsetSec = 1_200, paceSecPerKm = 360, heartRate = null),
        )

        assertThat(nearestChartPointIndex(points, durationSec = 1_200, xFraction = 0f)).isEqualTo(0)
        assertThat(nearestChartPointIndex(points, durationSec = 1_200, xFraction = 0.2f)).isEqualTo(0)
        assertThat(nearestChartPointIndex(points, durationSec = 1_200, xFraction = 0.5f)).isEqualTo(1)
        assertThat(nearestChartPointIndex(points, durationSec = 1_200, xFraction = 0.9f)).isEqualTo(2)
        assertThat(nearestChartPointIndex(points, durationSec = 1_200, xFraction = 2f)).isEqualTo(2)
        assertThat(nearestChartPointIndex(emptyList(), durationSec = 1_200, xFraction = 0.5f)).isNull()
    }

    @Test
    fun `keeps axis km labels spaced and within a small limit`() {
        val markers = (1..10).map { km -> ActivityKmMarker(km = km, offsetSec = km * 60) }

        val labels = kmLabelMarkers(markers, maxLabels = 5)

        assertThat(labels).hasSize(5)
        assertThat(labels.first().km).isEqualTo(1)
        assertThat(labels.last().km).isEqualTo(10)
        assertThat(labels.map { it.km }).isSorted()
        assertThat(kmLabelMarkers(markers.take(3), maxLabels = 5)).hasSize(3)
        assertThat(kmLabelMarkers(emptyList(), maxLabels = 5)).isEmpty()
    }

    @Test
    fun `builds an accessible table with at most twelve points including first and last`() {
        val points = (0..49).map { index ->
            ActivityChartPoint(
                offsetSec = index * 30,
                paceSecPerKm = if (index == 0) null else 360,
                heartRate = if (index % 2 == 0) 150 else null,
            )
        }
        val data = ActivityChartData(
            points = points,
            paceRange = 360..360,
            heartRateRange = 150..150,
            durationSec = 1_500,
            kmMarkers = listOf(ActivityKmMarker(km = 1, offsetSec = 100)),
        )

        val rows = chartTableRows(data)

        assertThat(rows).hasSize(12)
        assertThat(rows.first().offsetSec).isZero()
        assertThat(rows[0].paceSecPerKm).isNull()
        assertThat(rows.first().approxKm).isNull()
        assertThat(rows.last().offsetSec).isEqualTo(1_470)
        assertThat(rows.last().approxKm).isEqualTo(1)
        assertThat(chartTableRows(data, maxRows = 1)).hasSize(1)
        assertThat(chartTableRows(data.copy(points = emptyList()))).isEmpty()
        assertThat(chartTableRowDetail(rows[1]))
            .isEqualTo("Km ~1 · Tempo 2:00 · Ritmo 6:00 /km · FC 150 bpm")
    }
}
