package com.meucoach.app.ui.common

/** How the user chose to enter a declared race target time. */
enum class TargetTimeUnit {
    MINUTES,
    HOURS,
}

/**
 * Explicit time segments. The UI renders them as a mask (`mm:ss` or `h:mm:ss`)
 * so the athlete never has to type colons or guess the expected format.
 */
data class TargetTimeParts(val hours: String = "", val minutes: String = "", val seconds: String = "") {
    val isBlank: Boolean
        get() = hours.isBlank() && minutes.isBlank() && seconds.isBlank()
}

/** Splits a persisted target into the fields of the selected unit. */
fun targetTimeParts(seconds: Int?, unit: TargetTimeUnit): TargetTimeParts {
    if (seconds == null) return TargetTimeParts()
    return when (unit) {
        TargetTimeUnit.MINUTES -> TargetTimeParts(
            minutes = (seconds / 60).toString(),
            seconds = (seconds % 60).toString().padStart(2, '0'),
        )

        TargetTimeUnit.HOURS -> TargetTimeParts(
            hours = (seconds / 3_600).toString(),
            minutes = ((seconds % 3_600) / 60).toString().padStart(2, '0'),
            seconds = (seconds % 60).toString().padStart(2, '0'),
        )
    }
}

/**
 * Converts the current fields when the athlete switches unit.
 *
 * A valid value converts through the strict [totalSeconds]. An invalid but
 * numeric value (e.g. 70 min 90 s) is normalized: its raw sum is carried into
 * the target unit instead of being erased. A blank value stays blank; a
 * non-numeric or negative relevant field (unreachable through the digit-only
 * field, kept as a defence) preserves `this` instead of erasing/crashing.
 * The strict [totalSeconds] still rejects out-of-range segments on submit.
 */
fun TargetTimeParts.convert(from: TargetTimeUnit, to: TargetTimeUnit): TargetTimeParts {
    if (from == to) return this
    if (isBlank) return TargetTimeParts()
    totalSeconds(from)?.let { return targetTimeParts(it, to) }
    val rawSeconds = rawTotalSeconds(from) ?: return this
    if (rawSeconds > Int.MAX_VALUE) return this
    return targetTimeParts(rawSeconds.toInt(), to)
}

/** Raw sum with out-of-range segments carried over; `null` when a relevant field is not a non-negative number. */
private fun TargetTimeParts.rawTotalSeconds(from: TargetTimeUnit): Long? {
    val parsedHours = if (from == TargetTimeUnit.HOURS) hours.toRawSegment() else 0L
    val parsedMinutes = minutes.toRawSegment()
    val parsedSeconds = seconds.toRawSegment()
    if (parsedHours == null || parsedMinutes == null || parsedSeconds == null) return null
    return when (from) {
        TargetTimeUnit.MINUTES -> {
            if (parsedMinutes > Int.MAX_VALUE / 60L || parsedSeconds > Int.MAX_VALUE) {
                null
            } else {
                parsedMinutes * 60L + parsedSeconds
            }
        }

        TargetTimeUnit.HOURS -> {
            val overflows = parsedHours > Int.MAX_VALUE / 3_600L ||
                parsedMinutes > Int.MAX_VALUE / 60L ||
                parsedSeconds > Int.MAX_VALUE
            if (overflows) null else parsedHours * 3_600L + parsedMinutes * 60L + parsedSeconds
        }
    }
}

private fun String.toRawSegment(): Long? = if (isBlank()) 0L else toLongOrNull()?.takeIf { it >= 0 }

/**
 * Total declared seconds. Returns `null` for blank or impossible segments
 * (minutes/seconds above 59), so the form can distinguish "optional" from
 * "invalid". The caller still rejects a zero total.
 */
fun TargetTimeParts.totalSeconds(unit: TargetTimeUnit): Int? {
    if (isBlank) return null
    val parsedMinutes = minutes.toIntOrNull() ?: if (minutes.isBlank()) 0 else return null
    val parsedSeconds = seconds.toIntOrNull() ?: if (seconds.isBlank()) 0 else return null
    if (parsedSeconds !in 0..59) return null
    return when (unit) {
        TargetTimeUnit.MINUTES -> parsedMinutes * 60 + parsedSeconds

        TargetTimeUnit.HOURS -> {
            val parsedHours = hours.toIntOrNull() ?: if (hours.isBlank()) 0 else return null
            if (parsedMinutes !in 0..59) return null
            parsedHours * 3_600 + parsedMinutes * 60 + parsedSeconds
        }
    }
}

fun TargetTimeUnit.maskLabel(): String = when (this) {
    TargetTimeUnit.MINUTES -> "mm:ss"
    TargetTimeUnit.HOURS -> "h:mm:ss"
}

/** User-facing hint for the selected format (never the technical word "máscara"). */
fun TargetTimeUnit.formatLabel(): String = "Formato ${maskLabel()}"

fun TargetTimeUnit.unitLabel(): String = when (this) {
    TargetTimeUnit.MINUTES -> "Minutos"
    TargetTimeUnit.HOURS -> "Horas"
}

/** Unit a persisted target opens with: hours only when the value needs them. */
fun targetTimeUnitFor(seconds: Int?): TargetTimeUnit =
    if ((seconds ?: 0) >= 3_600) TargetTimeUnit.HOURS else TargetTimeUnit.MINUTES
