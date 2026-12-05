package com.meucoach.core.model

import java.time.ZoneId
import java.util.Locale
import kotlin.math.abs

/** Source of a weather snapshot. The MVP only consumes Open-Meteo. */
enum class WeatherSource {
    OPEN_METEO,
}

/**
 * Heat classification used before the check-in. It is intentionally coarser
 * than the weather values: the engine still receives [HeatLevel], and only
 * `HOT` can pre-fill the self-report.
 */
enum class WeatherHeat {
    NONE,
    HOT,
    UNKNOWN,
}

/**
 * One hourly forecast point for a city centroid.
 *
 * Missing values stay `null`; they never become `0`. The heat rule mirrors
 * `R-PLAN-07`: hot when temperature is above 26 °C **or** dew point is above
 * 20 °C, using whichever value is available. If neither threshold is crossed
 * and one value is missing, the classification is [WeatherHeat.UNKNOWN].
 */
data class WeatherSnapshot(
    val locationKey: String,
    val validAtEpochSec: Long,
    val fetchedAtEpochSec: Long,
    val temperatureC: Double? = null,
    val dewPointC: Double? = null,
    val apparentTemperatureC: Double? = null,
    val relativeHumidityPct: Double? = null,
    val precipitationProbabilityPct: Double? = null,
    val weatherCode: Int? = null,
    val windSpeedKph: Double? = null,
    val source: WeatherSource = WeatherSource.OPEN_METEO,
    val timezone: String,
) {
    init {
        require(locationKey.isNotBlank()) { "Weather location must not be blank" }
        require(validAtEpochSec >= 0) { "Weather valid time must not be negative" }
        require(fetchedAtEpochSec >= 0) { "Weather fetch time must not be negative" }
        require(temperatureC == null || temperatureC.isFinite()) { "Temperature must be finite" }
        require(dewPointC == null || dewPointC.isFinite()) { "Dew point must be finite" }
        require(apparentTemperatureC == null || apparentTemperatureC.isFinite()) {
            "Apparent temperature must be finite"
        }
        require(relativeHumidityPct == null || relativeHumidityPct in 0.0..100.0) {
            "Relative humidity must be between 0 and 100"
        }
        require(precipitationProbabilityPct == null || precipitationProbabilityPct in 0.0..100.0) {
            "Precipitation probability must be between 0 and 100"
        }
        require(weatherCode == null || weatherCode >= 0) { "Weather code must not be negative" }
        require(windSpeedKph == null || windSpeedKph >= 0.0) { "Wind speed must not be negative" }
        require(runCatching { ZoneId.of(timezone) }.isSuccess) { "Timezone must be a valid IANA zone" }
    }

    val heat: WeatherHeat
        get() {
            val hotByTemperature = temperatureC != null && temperatureC > HOT_TEMPERATURE_C
            val hotByDewPoint = dewPointC != null && dewPointC > HOT_DEW_POINT_C
            return when {
                hotByTemperature || hotByDewPoint -> WeatherHeat.HOT
                temperatureC == null || dewPointC == null -> WeatherHeat.UNKNOWN
                else -> WeatherHeat.NONE
            }
        }

    companion object {
        const val HOT_TEMPERATURE_C = 26.0
        const val HOT_DEW_POINT_C = 20.0
    }
}

/**
 * Canonical text for one coordinate: two decimals with [Locale.ROOT].
 *
 * Negative zero is normalized so a rounded coordinate never becomes `-0.00`.
 */
fun weatherCoordinateText(value: Double): String {
    val text = String.format(Locale.ROOT, "%.2f", value)
    return if (text == "-0.00") "0.00" else text
}

/**
 * Cache key and request text for a city centroid.
 *
 * Rounding to two decimals (~1 km) is both the privacy boundary and the cache
 * identity from ADR 0079; changing the city changes the key.
 */
fun weatherLocationKey(latitude: Double, longitude: Double): String =
    "${weatherCoordinateText(latitude)},${weatherCoordinateText(longitude)}"

/** Canonical cache key for these coordinates. */
fun Coordinates.weatherLocationKey(): String = weatherLocationKey(latitude, longitude)

/** One forecast response, kept together with its fetch time and location. */
data class WeatherForecast(val locationKey: String, val fetchedAtEpochSec: Long, val hours: List<WeatherSnapshot>) {
    init {
        require(locationKey.isNotBlank()) { "Weather location must not be blank" }
        require(fetchedAtEpochSec >= 0) { "Weather fetch time must not be negative" }
        require(hours.all { it.locationKey == locationKey }) {
            "Every forecast hour must belong to the same location"
        }
    }

    /** The closest hour to [epochSec], or null when it is too far away. */
    fun nearestTo(epochSec: Long, maxDistanceSec: Long = 90 * 60): WeatherSnapshot? {
        require(maxDistanceSec >= 0) { "Max distance must not be negative" }
        val nearest = hours.minByOrNull { abs(it.validAtEpochSec - epochSec) } ?: return null
        return nearest.takeIf { abs(it.validAtEpochSec - epochSec) <= maxDistanceSec }
    }
}
