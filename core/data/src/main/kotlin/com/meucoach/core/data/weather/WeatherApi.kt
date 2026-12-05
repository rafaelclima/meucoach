package com.meucoach.core.data.weather

import com.meucoach.core.model.Coordinates
import com.meucoach.core.model.WeatherSnapshot
import com.meucoach.core.model.weatherCoordinateText
import com.meucoach.core.model.weatherLocationKey
import java.time.ZoneId

/**
 * One Open-Meteo forecast request for a rounded city centroid.
 *
 * Only the centroid and the IANA zone leave the device; there is no GPS,
 * athlete id, activity data or exact timestamp in the request (ADR 0079).
 */
data class WeatherRequest(val coordinates: Coordinates, val timezone: String) {
    init {
        require(runCatching { ZoneId.of(timezone) }.isSuccess) {
            "Weather timezone must be a valid IANA zone"
        }
    }

    val locationKey: String = coordinates.weatherLocationKey()

    internal val latitudeText: String = weatherCoordinateText(coordinates.latitude)

    internal val longitudeText: String = weatherCoordinateText(coordinates.longitude)
}

/** Result of one forecast fetch. Network and parse failures never escape the client. */
sealed interface WeatherFetchResult {
    data class Success(val hours: List<WeatherSnapshot>) : WeatherFetchResult {
        init {
            require(hours.isNotEmpty()) { "A weather forecast needs at least one hour" }
        }
    }

    data object Unavailable : WeatherFetchResult
}

/** Network boundary for the weather adapter; injectable so tests never hit the network. */
interface WeatherApi {
    suspend fun forecast(request: WeatherRequest): WeatherFetchResult
}
