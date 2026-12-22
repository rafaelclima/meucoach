package com.meucoach.app.ui.common

import com.meucoach.core.model.RaceDistance

internal const val RACE_DISTANCE_RANGE_ERROR = "Informe uma distância entre 1 e 42,2 km."
internal const val RACE_DISTANCE_PRECISION_ERROR = "Use até uma casa decimal (ex.: 15 ou 15,5)."

/** Result of reading the distance field of the race form (ADR 0095). */
sealed interface RaceDistanceInputResult {
    data class Valid(val distance: RaceDistance) : RaceDistanceInputResult

    data class Invalid(val message: String) : RaceDistanceInputResult
}

/** Field text for an existing distance: "10", "21,1", "7,5". */
fun raceDistanceInputText(distance: RaceDistance): String = distance.displayLabel.removeSuffix(" km")

/** Keeps digits and a single decimal separator while the athlete types. */
fun sanitizeRaceDistanceInput(input: String): String {
    val out = StringBuilder()
    var hasSeparator = false
    for (char in input) {
        if (out.length >= MAX_INPUT_LENGTH) break
        when {
            char.isDigit() -> out.append(char)

            (char == ',' || char == '.') && !hasSeparator -> {
                hasSeparator = true
                out.append(',')
            }
        }
    }
    return out.toString()
}

/**
 * Parses the numeric field in kilometers, accepting comma or dot and at most
 * one decimal place. Presets 21,1 and 42,2 snap to the official 21,097.5 m and
 * 42,195 m distances so preset and typed input share the same exact value.
 */
fun parseRaceDistanceInput(text: String): RaceDistanceInputResult {
    val normalized = text.trim().replace(',', '.')
    validationError(normalized)?.let { return RaceDistanceInputResult.Invalid(it) }
    val parts = parseParts(normalized) ?: return RaceDistanceInputResult.Invalid(RACE_DISTANCE_RANGE_ERROR)
    val distance = when {
        parts.whole == 21 && parts.fraction == 1 -> RaceDistance.HALF_MARATHON
        parts.whole == 42 && parts.fraction == 2 -> RaceDistance.MARATHON
        else -> RaceDistance(parts.meters)
    }
    return RaceDistanceInputResult.Valid(distance)
}

private fun validationError(normalized: String): String? {
    val parts = normalized.split('.')
    val whole = parts.firstOrNull().orEmpty()
    val fraction = parts.getOrNull(1).orEmpty()
    return when {
        normalized.isEmpty() || parts.size > 2 -> RACE_DISTANCE_RANGE_ERROR
        whole.isEmpty() || !whole.all { it.isDigit() } || !fraction.all { it.isDigit() } -> RACE_DISTANCE_RANGE_ERROR
        fraction.length > 1 -> RACE_DISTANCE_PRECISION_ERROR
        else -> null
    }
}

private fun parseParts(normalized: String): DistanceParts? {
    val parts = normalized.split('.')
    val whole = parts[0].toIntOrNull() ?: return null
    val fraction = parts.getOrNull(1).orEmpty().toIntOrNull() ?: 0
    val meters = whole * 1_000.0 + fraction * 100.0
    if (meters < RaceDistance.MIN_METERS || meters > RaceDistance.MAX_METERS) return null
    return DistanceParts(whole, fraction, meters)
}

private data class DistanceParts(val whole: Int, val fraction: Int, val meters: Double)
private const val MAX_INPUT_LENGTH = 5
