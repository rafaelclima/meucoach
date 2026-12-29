package com.meucoach.app.ui.trends

import com.meucoach.core.model.Pace
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

internal enum class TrendDirection { UP, DOWN, FLAT }

/** Displayed delta text with the direction of the rounded value it shows. */
internal data class FormattedDelta(val text: String, val direction: TrendDirection)

/**
 * Pure pt-BR number and unit formatting for the descriptive period comparison.
 * Direction follows the rounded value that is actually displayed, so deltas
 * that round to "0,0" or "0%" stay flat and negative zero never shows a sign.
 */
internal object PeriodComparisonNumberFormat {
    private val PT_BR = Locale.forLanguageTag("pt-BR")

    fun formatKm(value: Double?): String = value?.let { String.format(PT_BR, "%.1f km", it) } ?: "—"

    fun formatBpm(value: Int?): String = value?.let { "$it bpm" } ?: "—"

    fun formatPace(value: Pace?): String = value?.let { "${it.format()} /km" } ?: "—"

    fun formatEfficiency(value: Double?): String = value?.let { String.format(PT_BR, "%.2f m/batimento", it) } ?: "—"

    fun formatDuration(seconds: Int?): String {
        if (seconds == null) return "—"
        val totalMinutes = maxOf(1, (seconds / 60.0).roundToInt())
        val hours = totalMinutes / 60
        val minutes = totalMinutes % 60
        return when {
            hours == 0 -> "$minutes min"
            minutes == 0 -> "${hours}h"
            else -> "${hours}h${minutes.toString().padStart(2, '0')}"
        }
    }

    fun kmDelta(delta: Double): FormattedDelta = decimalDelta(delta, decimals = 1, suffix = " km")

    fun kmPerWeekDelta(delta: Double): FormattedDelta = decimalDelta(delta, decimals = 1, suffix = " km/semana")

    fun bpmDelta(delta: Double): FormattedDelta = decimalDelta(delta, decimals = 0, suffix = " bpm")

    fun efficiencyDelta(delta: Double): FormattedDelta = decimalDelta(delta, decimals = 2, suffix = " m/b")

    fun paceDelta(delta: Double): FormattedDelta {
        val seconds = delta.roundToInt()
        val direction = directionOf(seconds)
        return FormattedDelta("${signOf(direction)}${abs(seconds)} s/km", direction)
    }

    fun durationDelta(delta: Double): FormattedDelta {
        val totalMinutes = delta.roundToInt()
        val direction = directionOf(totalMinutes)
        if (totalMinutes == 0) return FormattedDelta("0 min", direction)
        val minutes = abs(totalMinutes)
        val hours = minutes / 60
        val rest = minutes % 60
        val body = when {
            hours == 0 -> "$rest min"
            rest == 0 -> "${hours}h"
            else -> "${hours}h${rest.toString().padStart(2, '0')}"
        }
        return FormattedDelta(signOf(direction) + body, direction)
    }

    fun percentDelta(delta: Double): FormattedDelta {
        val rounded = delta.roundToInt()
        val direction = directionOf(rounded)
        return FormattedDelta("${signOf(direction)}${abs(rounded)}%", direction)
    }

    fun percentPerWeekDelta(delta: Double): FormattedDelta {
        val base = percentDelta(delta)
        return FormattedDelta("${base.text} por semana", base.direction)
    }

    fun runsDelta(delta: Double): FormattedDelta {
        val runs = delta.roundToInt()
        val direction = directionOf(runs)
        val count = abs(runs)
        val unit = if (count == 1) "corrida" else "corridas"
        return FormattedDelta("${signOf(direction)}$count $unit", direction)
    }

    fun daysDelta(delta: Double): FormattedDelta {
        val days = delta.roundToInt()
        val direction = directionOf(days)
        val count = abs(days)
        val unit = if (count == 1) "dia" else "dias"
        return FormattedDelta("${signOf(direction)}$count $unit", direction)
    }

    fun signedKm(delta: Double): String = kmDelta(delta).text

    fun signedKmPerWeek(delta: Double): String = kmPerWeekDelta(delta).text

    fun signedBpm(delta: Double): String = bpmDelta(delta).text

    fun signedEfficiency(delta: Double): String = efficiencyDelta(delta).text

    fun signedPaceDelta(delta: Double): String = paceDelta(delta).text

    fun signedDurationMinutes(delta: Double): String = durationDelta(delta).text

    fun signedPercent(delta: Double): String = percentDelta(delta).text

    fun signedPercentPerWeek(delta: Double): String = percentPerWeekDelta(delta).text

    fun signedRuns(delta: Double): String = runsDelta(delta).text

    fun signedDays(delta: Double): String = daysDelta(delta).text

    /** Direction from the value rounded to [decimals] display places; null or rounded zero is flat. */
    fun directionOf(value: Double?, decimals: Int = 0): TrendDirection {
        if (value == null) return TrendDirection.FLAT
        val rounded = displayedMagnitude(value, decimals)
        return when {
            rounded <= 0.0 -> TrendDirection.FLAT
            value > 0.0 -> TrendDirection.UP
            else -> TrendDirection.DOWN
        }
    }

    private fun decimalDelta(value: Double, decimals: Int, suffix: String): FormattedDelta {
        val direction = directionOf(value, decimals)
        val text = "${signOf(direction)}${formatMagnitude(abs(value), decimals)}$suffix"
        return FormattedDelta(text, direction)
    }

    private fun displayedMagnitude(value: Double, decimals: Int): Double =
        formatMagnitude(abs(value), decimals).replace(',', '.').toDoubleOrNull() ?: 0.0

    private fun formatMagnitude(value: Double, decimals: Int): String = String.format(PT_BR, "%.${decimals}f", value)

    private fun directionOf(rounded: Int): TrendDirection = when {
        rounded > 0 -> TrendDirection.UP
        rounded < 0 -> TrendDirection.DOWN
        else -> TrendDirection.FLAT
    }

    private fun signOf(direction: TrendDirection): String = when (direction) {
        TrendDirection.UP -> "+"
        TrendDirection.DOWN -> "−"
        TrendDirection.FLAT -> ""
    }
}
