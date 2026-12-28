package com.meucoach.app.ui.activitydetail

import com.meucoach.core.data.repository.StoredActivity
import com.meucoach.core.data.repository.StoredAlternate
import com.meucoach.core.model.ActivityLap
import com.meucoach.core.model.ActivityModality
import com.meucoach.core.model.ActivitySample
import com.meucoach.core.model.ActivitySource
import com.meucoach.core.model.DataConfidence
import com.meucoach.core.model.ImportedActivity
import com.meucoach.core.model.ModalitySource
import com.meucoach.core.model.Pace
import com.meucoach.core.model.Sport
import org.assertj.core.api.Assertions.assertThat
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

class ActivityDetailFormattersTest {
    @Test
    fun `lists canonical source first and removes duplicate formats`() {
        val activity = storedActivity(
            source = ActivitySource.FIT,
            alternates = listOf(ActivitySource.TCX, ActivitySource.GPX, ActivitySource.TCX),
        )

        assertThat(activitySources(activity)).containsExactly(
            ActivitySource.FIT,
            ActivitySource.TCX,
            ActivitySource.GPX,
        )
    }

    @Test
    fun `maps available metrics and omits missing ones`() {
        val metrics = detailMetrics(importedActivity())

        assertThat(metrics).containsExactly(
            ActivityMetricUi("FC", "150/170", "bpm"),
            ActivityMetricUi("Cadência", "170", "spm"),
            ActivityMetricUi("Potência", "250", "W"),
            ActivityMetricUi("Elevação", "40", "m"),
            ActivityMetricUi("Calorias", "320", "kcal"),
            ActivityMetricUi("Movimento", "29:10"),
        )
    }

    @Test
    fun `returns no metrics when the file has only distance and time`() {
        val metrics = detailMetrics(
            importedActivity().copy(
                averageHeartRate = null,
                maxHeartRate = null,
                averageCadenceSpm = null,
                averagePowerW = null,
                elevationGainM = null,
                calories = null,
                movingTimeSec = null,
            ),
        )

        assertThat(metrics).isEmpty()
    }

    @Test
    fun `formats distance with brazilian separator`() {
        assertThat(formatDistanceMeters(5_106.0)).isEqualTo("5,11")
    }

    @Test
    fun `uses the lap pace from the file when present`() {
        val lap = lap(durationSec = 300, distanceM = 1_000.0)
            .copy(averagePace = Pace.fromSecondsPerKm(310))

        assertThat(lapPace(lap)).isEqualTo(Pace.fromSecondsPerKm(310))
    }

    @Test
    fun `derives lap pace from lap time and distance`() {
        val lap = lap(durationSec = 330, distanceM = 1_000.0)

        assertThat(lapPace(lap)).isEqualTo(Pace.fromSecondsPerKm(330))
    }

    @Test
    fun `returns null lap pace without valid distance or duration`() {
        assertThat(lapPace(lap(durationSec = 0, distanceM = 1_000.0))).isNull()
        assertThat(lapPace(lap(durationSec = 300, distanceM = 0.0))).isNull()
        assertThat(lapPace(lap(durationSec = 300, distanceM = null))).isNull()
    }

    @Test
    fun `keeps the file lap pace when the lap has no distance`() {
        val lap = lap(durationSec = 300, distanceM = null)
            .copy(averagePace = Pace.fromSecondsPerKm(310))

        assertThat(lapPace(lap)).isEqualTo(Pace.fromSecondsPerKm(310))
        assertThat(lapDistanceLabel(lap)).isEqualTo("—")
    }

    @Test
    fun `labels lap distance and a dash when missing`() {
        assertThat(lapDistanceLabel(lap(durationSec = 300, distanceM = 1_000.0))).isEqualTo("1,00 km")
        assertThat(lapDistanceLabel(lap(durationSec = 300, distanceM = 600.0))).isEqualTo("0,60 km")
        assertThat(lapDistanceLabel(lap(durationSec = 300, distanceM = null))).isEqualTo("—")
    }

    @Test
    fun `labels chart ranges with units`() {
        assertThat(paceRangeLabel(300..360)).isEqualTo("5:00–6:00/km")
        assertThat(heartRateRangeLabel(140..170)).isEqualTo("140–170 bpm")
        assertThat(paceLabelWithUnit(Pace.fromSecondsPerKm(360))).isEqualTo("6:00 /km")
        assertThat(paceLabelWithUnit(null)).isEqualTo("—")
    }

    @Test
    fun `finds the fastest and slowest paced laps`() {
        val laps = listOf(
            lap(durationSec = 360, distanceM = 1_000.0, index = 0),
            lap(durationSec = 400, distanceM = 1_000.0, index = 1),
            lap(durationSec = 320, distanceM = 1_000.0, index = 2),
        )

        val highlights = splitHighlights(laps)

        assertThat(highlights).isEqualTo(SplitHighlights(fastestIndex = 2, slowestIndex = 1))
        assertThat(splitSummary(laps, highlights))
            .isEqualTo("Mais rápido: trecho 3 · Mais lento: trecho 2")
    }

    @Test
    fun `ignores laps without pace and returns no highlights when fewer than two exist`() {
        val laps = listOf(
            lap(durationSec = 360, distanceM = 1_000.0, index = 0),
            lap(durationSec = 300, distanceM = null, index = 1).copy(averagePace = null),
            lap(durationSec = 60, distanceM = 0.0, index = 2),
        )

        assertThat(splitHighlights(laps)).isNull()
        assertThat(splitSummary(laps, null)).isNull()
    }

    @Test
    fun `returns no highlights when every paced lap is equal`() {
        val laps = listOf(
            lap(durationSec = 360, distanceM = 1_000.0, index = 0),
            lap(durationSec = 360, distanceM = 1_000.0, index = 1),
        )

        assertThat(splitHighlights(laps)).isNull()
        assertThat(splitSummary(laps, splitHighlights(laps))).isNull()
    }

    @Test
    fun `uses the first lap on partial ties without giving both badges to the same lap`() {
        val laps = listOf(
            lap(durationSec = 360, distanceM = 1_000.0, index = 0),
            lap(durationSec = 360, distanceM = 1_000.0, index = 1),
            lap(durationSec = 400, distanceM = 1_000.0, index = 2),
        )

        val highlights = splitHighlights(laps)

        assertThat(highlights).isEqualTo(SplitHighlights(fastestIndex = 0, slowestIndex = 2))
        assertThat(splitSummary(laps, highlights))
            .isEqualTo("Mais rápido: trecho 1 · Mais lento: trecho 3")
    }

    @Test
    fun `labels confidence levels`() {
        assertThat(confidenceLabel(DataConfidence.HIGH)).isEqualTo("confiança alta")
        assertThat(confidenceLabel(DataConfidence.MEDIUM)).isEqualTo("confiança média")
        assertThat(confidenceLabel(DataConfidence.LOW)).isEqualTo("confiança baixa")
    }

    @Test
    fun `summarises modality passively in the collapsed state`() {
        val imported = importedActivity()
        assertThat(
            modalitySummaryLabel(
                imported.copy(
                    modality = ActivityModality.OUTDOOR,
                    modalitySource = ModalitySource.PARSER,
                ),
            ),
        ).isEqualTo("Onde foi: Rua")
        assertThat(
            modalitySummaryLabel(imported.copy(modality = ActivityModality.UNKNOWN)),
        ).isEqualTo("Onde foi: Não sei")
        assertThat(
            modalitySummaryLabel(
                imported.copy(
                    modality = ActivityModality.TREADMILL,
                    modalitySource = ModalitySource.PARSER,
                ),
            ),
        ).isEqualTo("Onde foi: Esteira")
        assertThat(
            modalitySummaryLabel(
                imported.copy(
                    modality = ActivityModality.TREADMILL,
                    modalitySource = ModalitySource.PARSER,
                    inclinePercent = 1.5,
                ),
            ),
        ).isEqualTo("Onde foi: Esteira · 1,5%")
    }

    @Test
    fun `formats link dates and feedback provenance dates in the activity zone`() {
        val instant = Instant.parse("2026-10-30T02:30:00Z")

        assertThat(formatLinkDate(LocalDate.parse("2026-10-24"))).isEqualTo("24/10/2026")
        assertThat(formatFeedbackDate(instant, ZoneId.of("America/Sao_Paulo"))).isEqualTo("29/10/2026")
        assertThat(formatFeedbackDate(instant, ZoneId.of("UTC"))).isEqualTo("30/10/2026")
        assertThat(formatPlanDate(LocalDate.parse("2026-12-29"))).isEqualTo("29/12")
        assertThat(formatPlanDate(LocalDate.parse("2026-01-05"))).isEqualTo("05/01")
    }

    @Test
    fun `formats elevation gain in meters with brazilian rules`() {
        assertThat(formatElevationGainMeters(40.0)).isEqualTo("40")
        assertThat(formatElevationGainMeters(1_234.6)).isEqualTo("1235")
    }

    @Test
    fun `detects heart-rate samples for the zones availability`() {
        val activity = storedActivity(ActivitySource.FIT, emptyList())
        assertThat(hasHeartRateSamples(activity)).isFalse()
        val withSamples = activity.copy(
            imported = activity.imported.copy(
                samples = listOf(
                    ActivitySample(offsetSec = 0, heartRate = 145),
                    ActivitySample(offsetSec = 60, heartRate = 150),
                ),
            ),
        )
        assertThat(hasHeartRateSamples(withSamples)).isTrue()
    }

    private fun lap(durationSec: Int, distanceM: Double?, index: Int = 0) = ActivityLap(
        index = index,
        durationSec = durationSec,
        distanceM = distanceM,
    )

    private fun storedActivity(source: ActivitySource, alternates: List<ActivitySource>) = StoredActivity(
        id = "activity-1",
        imported = importedActivity().copy(source = source),
        importedAt = Instant.parse("2026-10-30T12:00:00Z"),
        rawFilePath = null,
        sourceFileSha256 = null,
        zoneId = "America/Sao_Paulo",
        localDate = LocalDate.parse("2026-10-24"),
        alternates = alternates.map { alternate ->
            StoredAlternate(
                source = alternate,
                sourceFileSha256 = null,
                rawFilePath = null,
                parserVersion = "1.0.0",
                importedAt = Instant.parse("2026-10-30T12:00:00Z"),
                sampleCount = 10,
            )
        },
    )

    private fun importedActivity() = ImportedActivity(
        source = ActivitySource.FIT,
        sport = Sport.RUNNING,
        startTime = Instant.parse("2026-10-24T08:17:10Z"),
        durationSec = 1_800,
        distanceM = 5_000.0,
        averageHeartRate = 150,
        maxHeartRate = 170,
        averagePace = Pace.fromSecondsPerKm(360),
        averageCadenceSpm = 170,
        averagePowerW = 250,
        elevationGainM = 40.0,
        calories = 320,
        movingTimeSec = 1_750,
        parserVersion = "1.0.0",
    )
}
