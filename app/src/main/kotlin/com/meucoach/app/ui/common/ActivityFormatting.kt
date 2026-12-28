package com.meucoach.app.ui.common

import com.meucoach.core.model.ActivitySource
import com.meucoach.core.model.ActivitySummary
import com.meucoach.core.model.Distance
import com.meucoach.core.model.Pace
import com.meucoach.core.model.Sport
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val PT_BR = Locale.forLanguageTag("pt-BR")
private val DATE_TIME = DateTimeFormatter.ofPattern("EEE, d MMM · HH:mm", PT_BR)
private val MONTH_YEAR = DateTimeFormatter.ofPattern("MMMM yyyy", PT_BR)
private val DAY_OF_MONTH = DateTimeFormatter.ofPattern("dd", PT_BR)
private val WEEKDAY_SHORT = DateTimeFormatter.ofPattern("EEE", PT_BR)
private val MONTH_SHORT = DateTimeFormatter.ofPattern("MMM", PT_BR)
private val TIME_OF_DAY = DateTimeFormatter.ofPattern("HH:mm", PT_BR)

fun formatDistance(distance: Distance): String = String.format(PT_BR, "%.2f", distance.kilometers)

fun formatDuration(seconds: Int): String {
    require(seconds >= 0) { "Duration must not be negative" }
    val hours = seconds / 3_600
    val minutes = (seconds % 3_600) / 60
    val remaining = seconds % 60
    return if (hours > 0) {
        String.format(Locale.US, "%d:%02d:%02d", hours, minutes, remaining)
    } else {
        String.format(Locale.US, "%d:%02d", minutes, remaining)
    }
}

fun formatTotalDuration(seconds: Int): String {
    require(seconds >= 0) { "Duration must not be negative" }
    val totalMinutes = seconds / 60
    val hours = totalMinutes / 60
    val minutes = totalMinutes % 60
    return if (hours > 0) {
        String.format(Locale.US, "%d h %02d min", hours, minutes)
    } else {
        "$totalMinutes min"
    }
}

fun formatDateTime(instant: Instant, zoneId: ZoneId = ZoneId.systemDefault()): String =
    DATE_TIME.withZone(zoneId).format(instant).replace(".", "")

fun formatDayOfMonth(instant: Instant, zoneId: ZoneId = ZoneId.systemDefault()): String =
    DAY_OF_MONTH.withZone(zoneId).format(instant)

fun formatWeekdayShort(instant: Instant, zoneId: ZoneId = ZoneId.systemDefault()): String =
    WEEKDAY_SHORT.withZone(zoneId).format(instant).removeSuffix(".").uppercase(PT_BR)

fun formatMonthShort(instant: Instant, zoneId: ZoneId = ZoneId.systemDefault()): String =
    MONTH_SHORT.withZone(zoneId).format(instant).removeSuffix(".").uppercase(PT_BR)

fun formatTimeOfDay(instant: Instant, zoneId: ZoneId = ZoneId.systemDefault()): String =
    TIME_OF_DAY.withZone(zoneId).format(instant)

fun formatMonthYear(month: YearMonth): String {
    val label = month.format(MONTH_YEAR)
    return label.replaceFirstChar { if (it.isLowerCase()) it.titlecase(PT_BR) else it.toString() }
}

fun formatMonthDistance(meters: Double): String = String.format(PT_BR, "%.1f", meters / 1_000.0)

fun runCountLabel(count: Int): String = if (count == 1) "1 corrida" else "$count corridas"

fun activityRowTitle(activity: ActivitySummary, zoneId: ZoneId = ZoneId.systemDefault()): String {
    val date = formatDateTime(activity.startTime, zoneId)
    return if (activity.sport == Sport.RUNNING) date else "${sportLabel(activity.sport)} · $date"
}

fun activityMetricsLabel(activity: ActivitySummary): String = buildList {
    add(
        if (activity.hasDistance) {
            "${formatDistance(activity.distance)} km"
        } else {
            "Distância não informada"
        },
    )
    add(formatDuration(activity.durationSec))
    activity.averagePace?.let { add("${paceLabel(it)}/km") }
}.joinToString(" · ")

fun activityRowDescription(
    activity: ActivitySummary,
    zoneId: ZoneId = ZoneId.systemDefault(),
    linked: Boolean = false,
): String = buildString {
    append(activityRowTitle(activity, zoneId))
    append(". ")
    append(activityMetricsLabel(activity))
    append('.')
    if (linked) append(" Corrida vinculada ao plano.")
}

/** Month abbreviation, start time and duration; the sport prefixes non-running rows. */
fun activitySecondaryLabel(activity: ActivitySummary, zoneId: ZoneId = ZoneId.systemDefault()): String = buildList {
    if (activity.sport != Sport.RUNNING) add(sportLabel(activity.sport).uppercase(PT_BR))
    add(formatMonthShort(activity.startTime, zoneId))
    add(formatTimeOfDay(activity.startTime, zoneId))
    add(formatDuration(activity.durationSec))
}.joinToString(" · ")

fun activityPaceValue(activity: ActivitySummary): String = activity.averagePace?.let { "${it.format()} /km" } ?: "—"

fun sportLabel(sport: Sport): String = when (sport) {
    Sport.RUNNING -> "Corrida"
    Sport.TREADMILL -> "Esteira"
    Sport.WALKING -> "Caminhada"
    Sport.OTHER -> "Atividade"
}

fun sourceLabel(source: ActivitySource): String = when (source) {
    ActivitySource.FIT -> "FIT"
    ActivitySource.TCX -> "TCX"
    ActivitySource.GPX -> "GPX"
    ActivitySource.HEALTH_CONNECT -> "Health Connect"
    ActivitySource.MANUAL -> "Manual"
}

fun heartRateLabel(average: Int?, max: Int?): String? = when {
    average != null && max != null -> "$average/$max"
    average != null -> "$average"
    max != null -> "máx $max"
    else -> null
}

fun paceLabel(pace: Pace?): String = pace?.format() ?: "—"

fun sourcesLabel(sources: List<ActivitySource>): String = sources.map { sourceLabel(it) }.joinToString(" · ")
