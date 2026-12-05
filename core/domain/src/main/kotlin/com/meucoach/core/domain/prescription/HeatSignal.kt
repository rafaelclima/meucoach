package com.meucoach.core.domain.prescription

import com.meucoach.core.model.HeatLevel
import com.meucoach.core.model.WeatherHeat

/** Where the heat classification came from. Provenance never changes the adjustment. */
enum class HeatSource {
    SELF_REPORT,
    FORECAST,
    NONE,
}

/**
 * Effective heat signal for one day (ADR 0079 §2.3, P2-07b).
 *
 * [level] keeps the coarser weather classification so an unavailable forecast can
 * be represented as `UNKNOWN`; the engine never applies that value. [source] and
 * the snapshot fields are provenance and are intentionally excluded from the
 * prescription hash: only the effective class (`NONE`/`HOT`) changes a decision.
 */
data class HeatSignal(
    val level: WeatherHeat = WeatherHeat.NONE,
    val source: HeatSource = HeatSource.NONE,
    val validAtEpochSec: Long? = null,
    val fetchedAtEpochSec: Long? = null,
    val temperatureC: Double? = null,
    val dewPointC: Double? = null,
) {
    init {
        require(validAtEpochSec == null || validAtEpochSec >= 0) { "Heat valid time must not be negative" }
        require(fetchedAtEpochSec == null || fetchedAtEpochSec >= 0) { "Heat fetch time must not be negative" }
        require(temperatureC == null || temperatureC.isFinite()) { "Heat temperature must be finite" }
        require(dewPointC == null || dewPointC.isFinite()) { "Heat dew point must be finite" }
        when (source) {
            HeatSource.NONE -> {
                require(level == WeatherHeat.NONE) {
                    "A NONE heat signal cannot carry a classification"
                }
                require(validAtEpochSec == null && fetchedAtEpochSec == null) {
                    "A NONE heat signal has no forecast provenance"
                }
                require(temperatureC == null && dewPointC == null) {
                    "A NONE heat signal has no forecast values"
                }
            }

            HeatSource.SELF_REPORT -> {
                require(level != WeatherHeat.UNKNOWN) { "A self-report cannot be UNKNOWN" }
                require(validAtEpochSec == null && fetchedAtEpochSec == null) {
                    "A self-report has no forecast provenance"
                }
                require(temperatureC == null && dewPointC == null) {
                    "A self-report has no forecast values"
                }
            }

            HeatSource.FORECAST -> {
                require(validAtEpochSec != null && fetchedAtEpochSec != null) {
                    "A forecast heat signal needs valid and fetch times"
                }
            }
        }
    }

    /** True only when the engine should apply `R-PLAN-07`. */
    val appliesHeat: Boolean
        get() = level == WeatherHeat.HOT

    /** Engine-facing classification; `UNKNOWN` never reaches the engine. */
    val effectiveLevel: HeatLevel
        get() = if (appliesHeat) HeatLevel.HOT else HeatLevel.NONE

    companion object {
        /** No signal at all; the day keeps the legacy no-heat path. */
        val NONE = HeatSignal()

        /** Explicit check-in answer; the athlete is the authority. */
        fun selfReport(level: HeatLevel): HeatSignal = HeatSignal(
            level = if (level == HeatLevel.HOT) WeatherHeat.HOT else WeatherHeat.NONE,
            source = HeatSource.SELF_REPORT,
        )

        /** Forecast-derived signal with the hour and values that produced it. */
        fun forecast(
            level: WeatherHeat,
            validAtEpochSec: Long,
            fetchedAtEpochSec: Long,
            temperatureC: Double? = null,
            dewPointC: Double? = null,
        ): HeatSignal = HeatSignal(
            level = level,
            source = HeatSource.FORECAST,
            validAtEpochSec = validAtEpochSec,
            fetchedAtEpochSec = fetchedAtEpochSec,
            temperatureC = temperatureC,
            dewPointC = dewPointC,
        )
    }
}

/**
 * Single precedence rule for the day (ADR 0079 §2.3).
 *
 * A saved check-in is always a self-report, including `NONE`: the athlete is on
 * site and wins over the city forecast. Without a check-in, a `FORECAST` signal
 * is used; `UNKNOWN` is normalized to no signal so the engine never receives it.
 *
 * [treadmill] suppresses only the outdoor forecast. A treadmill session is not
 * exposed to the city heat, so the pace adjustment would be wrong; the saved
 * check-in still wins because it is the athlete's explicit answer. The flag is
 * a day-level override and never changes the forecast classification itself.
 */
object HeatPolicy {
    fun resolve(selfReport: HeatLevel?, forecast: HeatSignal?, treadmill: Boolean = false): HeatSignal {
        if (selfReport != null) return HeatSignal.selfReport(selfReport)
        if (treadmill) return HeatSignal.NONE
        val candidate = forecast?.takeIf { it.source == HeatSource.FORECAST } ?: return HeatSignal.NONE
        return if (candidate.level == WeatherHeat.UNKNOWN) HeatSignal.NONE else candidate
    }
}
