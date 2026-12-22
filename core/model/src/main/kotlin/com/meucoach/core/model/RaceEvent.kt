package com.meucoach.core.model

import java.time.Instant
import java.time.LocalDate
import kotlin.math.roundToInt

/**
 * Exact event distance in meters, supporting custom road races from 1 to 42.2 km (ADR 0095).
 *
 * Engine rules stay attached to the four canonical classes in [RaceDistanceClass];
 * [ruleClass] rounds custom distances up to the next class, conservative by design.
 * The canonical constants keep their official meters (21,097.5 and 42,195) so existing
 * predictions, splits and hashes stay exact.
 */
@JvmInline
value class RaceDistance(val meters: Double) {
    init {
        require(meters.isFinite()) { "Race distance must be finite" }
        require(meters >= MIN_METERS && meters <= MAX_METERS) {
            "Race distance must be between 1 and 42.2 km"
        }
    }

    val kilometers: Double get() = meters / METERS_PER_KILOMETER

    /** Canonical behavior class; custom distances round up to the next class (ADR 0095). */
    val ruleClass: RaceDistanceClass get() = RaceDistanceClass.forDistance(meters)

    /** Legacy/canonical key used in plan hashes; custom distances stay distinct. */
    val name: String
        get() = when (this) {
            FIVE_K -> "FIVE_K"
            TEN_K -> "TEN_K"
            HALF_MARATHON -> "HALF_MARATHON"
            MARATHON -> "MARATHON"
            else -> "CUSTOM_$meters"
        }

    /** pt-BR display rounded to 0.1 km: "5 km", "21,1 km", "7,5 km". */
    val displayLabel: String
        get() {
            val tenths = (kilometers * 10).roundToInt()
            val whole = tenths / 10
            val fraction = tenths % 10
            return if (fraction == 0) "$whole km" else "$whole,$fraction km"
        }

    companion object {
        const val MIN_METERS = 1_000.0
        const val MAX_METERS = 42_200.0
        const val METERS_PER_KILOMETER = 1_000.0

        val FIVE_K = RaceDistance(5_000.0)
        val TEN_K = RaceDistance(10_000.0)
        val HALF_MARATHON = RaceDistance(21_097.5)
        val MARATHON = RaceDistance(42_195.0)
        val PRESETS = listOf(FIVE_K, TEN_K, HALF_MARATHON, MARATHON)

        /** Restores canonical keys from legacy storage/goldens; custom keys parse after `CUSTOM_`. */
        fun valueOf(raw: String): RaceDistance = when (raw) {
            "FIVE_K" -> FIVE_K

            "TEN_K" -> TEN_K

            "HALF_MARATHON" -> HALF_MARATHON

            "MARATHON" -> MARATHON

            else -> {
                require(raw.startsWith("CUSTOM_")) { "Unknown race distance: $raw" }
                RaceDistance(raw.removePrefix("CUSTOM_").toDouble())
            }
        }
    }
}

/** Behavior bucket for race rules; values match the four canonical distances (ADR 0095). */
enum class RaceDistanceClass(val meters: Double) {
    FIVE_K(5_000.0),
    TEN_K(10_000.0),
    HALF_MARATHON(21_097.5),
    MARATHON(42_195.0),
    ;

    companion object {
        /**
         * Conservative round-up. The half-marathon ceiling accepts typed 21.1 km
         * (21,100 m), the display rounding of the official 21,097.5 m.
         */
        private const val HALF_CLASS_MAX_METERS = 21_100.0

        fun forDistance(meters: Double): RaceDistanceClass = when {
            meters <= FIVE_K.meters -> FIVE_K
            meters <= TEN_K.meters -> TEN_K
            meters <= HALF_CLASS_MAX_METERS -> HALF_MARATHON
            else -> MARATHON
        }
    }
}

/** Explicit lifecycle of a race event; only `PLANNED` is active. */
enum class RaceStatus {
    PLANNED,
    COMPLETED,
    CANCELLED,
    NO_SHOW,
}

/**
 * How a completed event got its `COMPLETED` status (ADR 0032).
 *
 * `USER` is an explicit confirmation. `AUTO_IMPORT` is the conservative
 * inference from an imported run and therefore reversible through
 * `reopenAutoCompleted`. A legacy completed event with `null` is treated as an
 * explicit confirmation, because that was the only path before C3-06.
 */
enum class RaceCompletionSource {
    USER,
    AUTO_IMPORT,
}

/**
 * A competition, separate from `PlannedSession` and `WorkoutType` (ADR 0030).
 *
 * The event is not a training session: it has its own lifecycle, does not enter
 * volume/adherence and never infers completion from the calendar. [targetTimeSec]
 * is a declared goal. It can be shown as an arithmetic reference (pace, range and
 * projected splits, ADR 0032), but it is never a prescribed pace, a training
 * target or a promise of performance.
 */
data class RaceEvent(
    val id: String,
    val distance: RaceDistance,
    val targetDate: LocalDate,
    val targetTimeSec: Int? = null,
    val status: RaceStatus = RaceStatus.PLANNED,
    val activityId: String? = null,
    /** Only a completed event carries a completion source (ADR 0032). */
    val completionSource: RaceCompletionSource? = null,
    val createdAt: Instant,
    val updatedAt: Instant,
    /** Set when the status leaves [RaceStatus.PLANNED]. */
    val resolvedAt: Instant? = null,
) {
    init {
        require(id.isNotBlank()) { "Race event id must not be blank" }
        require(targetTimeSec == null || targetTimeSec > 0) { "Race target time must be positive" }
        require((status == RaceStatus.PLANNED) == (resolvedAt == null)) {
            "Only a planned race event has no resolvedAt"
        }
        require(activityId == null || status == RaceStatus.COMPLETED) {
            "Only a completed race event links an activity"
        }
        require(completionSource == null || status == RaceStatus.COMPLETED) {
            "Only a completed race event has a completion source"
        }
        require(activityId == null || activityId.isNotBlank()) { "Race activity id must not be blank" }
    }
}
