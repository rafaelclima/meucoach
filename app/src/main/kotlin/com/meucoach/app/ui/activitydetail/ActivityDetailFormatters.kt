package com.meucoach.app.ui.activitydetail

import com.meucoach.app.ui.common.formatDistance
import com.meucoach.app.ui.common.formatDuration
import com.meucoach.app.ui.common.heartRateLabel
import com.meucoach.app.ui.common.label
import com.meucoach.app.ui.common.paceLabel
import com.meucoach.core.data.repository.StoredActivity
import com.meucoach.core.model.ActivityLap
import com.meucoach.core.model.ActivityModality
import com.meucoach.core.model.ActivitySource
import com.meucoach.core.model.DataConfidence
import com.meucoach.core.model.Distance
import com.meucoach.core.model.ImportedActivity
import com.meucoach.core.model.Pace
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

private val PT_BR = Locale.forLanguageTag("pt-BR")
private val DAY_MONTH = DateTimeFormatter.ofPattern("dd/MM", PT_BR)
private val DAY_MONTH_YEAR = DateTimeFormatter.ofPattern("dd/MM/yyyy", PT_BR)

data class ActivityMetricUi(val label: String, val value: String, val unit: String? = null)

/** Canonical source first, then alternates, without repeating a format. */
fun activitySources(activity: StoredActivity): List<ActivitySource> =
    (listOf(activity.imported.source) + activity.alternates.map { it.source }).distinct()

fun formatDistanceMeters(meters: Double): String = formatDistance(Distance(meters))

fun detailMetrics(imported: ImportedActivity): List<ActivityMetricUi> = buildList {
    heartRateLabel(imported.averageHeartRate, imported.maxHeartRate)?.let { value ->
        add(ActivityMetricUi(label = "FC", value = value, unit = "bpm"))
    }
    imported.averageCadenceSpm?.let { cadence ->
        add(ActivityMetricUi(label = "Cadência", value = "$cadence", unit = "spm"))
    }
    imported.averagePowerW?.let { power ->
        add(ActivityMetricUi(label = "Potência", value = "$power", unit = "W"))
    }
    imported.elevationGainM?.let { gain ->
        add(ActivityMetricUi(label = "Elevação", value = String.format(PT_BR, "%.0f", gain), unit = "m"))
    }
    imported.calories?.let { calories ->
        add(ActivityMetricUi(label = "Calorias", value = "$calories", unit = "kcal"))
    }
    imported.movingTimeSec
        ?.takeIf { it != imported.durationSec }
        ?.let { moving -> add(ActivityMetricUi(label = "Movimento", value = formatDuration(moving))) }
}

/** Lap pace from the file when present, otherwise derived from lap time and distance. */
fun lapPace(lap: ActivityLap): Pace? = lap.averagePace ?: run {
    val distanceM = lap.distanceM ?: return@run null
    if (distanceM <= 0.0 || lap.durationSec <= 0) return@run null
    Pace.fromSecondsPerKm((lap.durationSec / (distanceM / 1_000.0)).roundToInt())
}

fun lapDistanceLabel(lap: ActivityLap): String = lap.distanceM?.let { "${formatDistanceMeters(it)} km" } ?: "—"

/** Pace with its unit, or an em dash when the lap has no usable pace. */
fun paceLabelWithUnit(pace: Pace?): String = pace?.let { "${paceLabel(it)} /km" } ?: "—"

data class SplitHighlights(val fastestIndex: Int, val slowestIndex: Int)

/**
 * Fastest and slowest laps among those with a usable pace, using list indices.
 * Requires at least two paced laps with different paces; ties pick the first
 * occurrence and an all-equal set returns null so no lap gets both badges.
 */
fun splitHighlights(laps: List<ActivityLap>): SplitHighlights? {
    val paced = laps.mapIndexedNotNull { index, lap ->
        lapPace(lap)?.let { pace -> index to pace.secondsPerKm }
    }
    if (paced.size < 2) return null
    val fastestSec = paced.minOf { it.second }
    val slowestSec = paced.maxOf { it.second }
    if (fastestSec == slowestSec) return null
    return SplitHighlights(
        fastestIndex = paced.first { it.second == fastestSec }.first,
        slowestIndex = paced.first { it.second == slowestSec }.first,
    )
}

/** One factual line naming the fastest and slowest lap numbers ("trecho N"). */
fun splitSummary(laps: List<ActivityLap>, highlights: SplitHighlights?): String? {
    if (highlights == null) return null
    val fastest = laps.getOrNull(highlights.fastestIndex) ?: return null
    val slowest = laps.getOrNull(highlights.slowestIndex) ?: return null
    return "Mais rápido: trecho ${fastest.index + 1} · Mais lento: trecho ${slowest.index + 1}"
}

fun paceRangeLabel(range: IntRange): String =
    "${paceLabel(Pace.fromSecondsPerKm(range.first))}–${paceLabel(Pace.fromSecondsPerKm(range.last))}/km"

fun heartRateRangeLabel(range: IntRange): String = "${range.first}–${range.last} bpm"

fun confidenceLabel(confidence: DataConfidence): String = when (confidence) {
    DataConfidence.HIGH -> "confiança alta"
    DataConfidence.MEDIUM -> "confiança média"
    DataConfidence.LOW -> "confiança baixa"
}

/** True when the file carries at least one heart-rate sample (zones need the series). */
fun hasHeartRateSamples(activity: StoredActivity): Boolean = activity.imported.samples.any { it.heartRate != null }

/** Passive modality summary used when the card is collapsed (PRD-06). */
fun modalitySummaryLabel(imported: ImportedActivity): String = buildString {
    append("Onde foi: ")
    append(imported.modality.label())
    if (imported.modality == ActivityModality.TREADMILL) {
        imported.inclinePercent?.let { incline ->
            val formatted = String.format(PT_BR, "%.1f", incline).removeSuffix(",0")
            append(" · ")
            append(formatted)
            append("%")
        }
    }
}

/** Plan target/evidence date in the link confirmation dialog (dd/MM/yyyy in pt-BR). */
fun formatLinkDate(date: LocalDate): String = DAY_MONTH_YEAR.format(date)

/** Next planned session date in the unified reading (dd/MM in pt-BR). */
fun formatPlanDate(date: LocalDate): String = DAY_MONTH.format(date)

/** User feedback date ("Registrado por você em ...") in the activity zone (ADR 0107). */
fun formatFeedbackDate(instant: Instant, zoneId: ZoneId): String = DAY_MONTH_YEAR.withZone(zoneId).format(instant)

/** Elevation gain label in metres with pt-BR decimal rules. */
fun formatElevationGainMeters(gain: Double): String = String.format(PT_BR, "%.0f", gain)
