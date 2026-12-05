package com.meucoach.core.data.weather

import com.meucoach.core.model.WeatherSnapshot
import com.meucoach.core.model.WeatherSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.time.Clock

/**
 * Open-Meteo forecast adapter (ADR 0079).
 *
 * The provider is free for non-commercial use and needs no key. The request
 * carries only the rounded city centroid, the IANA zone and the hourly fields
 * below. Failures (HTTP, network, JSON, missing arrays) become
 * [WeatherFetchResult.Unavailable]; the UI never sees an exception and no
 * coordinate, body or health data is logged.
 */
class OpenMeteoClient(
    private val userAgent: String,
    private val baseUrl: String = DEFAULT_BASE_URL,
    private val timeoutMs: Int = DEFAULT_TIMEOUT_MS,
    private val clock: Clock = Clock.systemUTC(),
    private val connectionFactory: (URL) -> HttpURLConnection = { it.openConnection() as HttpURLConnection },
) : WeatherApi {
    init {
        require(userAgent.isNotBlank()) { "Weather user agent must not be blank" }
        require(timeoutMs > 0) { "Weather timeout must be positive" }
    }

    override suspend fun forecast(request: WeatherRequest): WeatherFetchResult = withContext(Dispatchers.IO) {
        val connection = try {
            connectionFactory(forecastUrl(request)).apply {
                requestMethod = "GET"
                connectTimeout = timeoutMs
                readTimeout = timeoutMs
                useCaches = false
                setRequestProperty("Accept", "application/json")
                setRequestProperty("User-Agent", userAgent)
            }
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (_: Exception) {
            return@withContext WeatherFetchResult.Unavailable
        }

        try {
            val code = connection.responseCode
            // Never read the upstream error body: it can echo the coordinates.
            if (code !in 200..299) return@withContext WeatherFetchResult.Unavailable
            val body = connection.inputStream.bufferedReader(StandardCharsets.UTF_8).use { it.readText() }
            val hours = parseForecast(body, request, clock.instant().epochSecond)
                ?: return@withContext WeatherFetchResult.Unavailable
            WeatherFetchResult.Success(hours)
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (_: Exception) {
            WeatherFetchResult.Unavailable
        } finally {
            connection.disconnect()
        }
    }

    internal fun forecastUrl(request: WeatherRequest): URL = URL(
        buildString {
            append(baseUrl)
            append("?latitude=").append(encode(request.latitudeText))
            append("&longitude=").append(encode(request.longitudeText))
            append("&hourly=").append(encode(HOURLY_FIELDS))
            append("&timezone=").append(encode(request.timezone))
            append("&forecast_hours=").append(FORECAST_HOURS)
            append("&timeformat=unixtime")
            append("&temperature_unit=celsius")
            append("&wind_speed_unit=kmh")
            append("&precipitation_unit=mm")
        },
    )

    /**
     * Parses the hourly arrays into model snapshots.
     *
     * `time` is the only mandatory array; individual fields become `null` when
     * their array is absent or the value is missing/invalid. An empty `time`
     * array or a response without any field array is unusable and returns null.
     */
    internal fun parseForecast(body: String, request: WeatherRequest, fetchedAtEpochSec: Long): List<WeatherSnapshot>? =
        try {
            parseForecastOrNull(JSONObject(body), request, fetchedAtEpochSec)
        } catch (_: Exception) {
            null
        }

    private fun parseForecastOrNull(
        root: JSONObject,
        request: WeatherRequest,
        fetchedAtEpochSec: Long,
    ): List<WeatherSnapshot>? {
        val hourly = root.optJSONObject("hourly") ?: return null
        val time = hourly.optJSONArray("time") ?: return null
        if (time.length() == 0) return null

        val temperature = hourly.optJSONArray("temperature_2m")
        val dewPoint = hourly.optJSONArray("dew_point_2m")
        val humidity = hourly.optJSONArray("relative_humidity_2m")
        val apparent = hourly.optJSONArray("apparent_temperature")
        val precipitation = hourly.optJSONArray("precipitation_probability")
        val weatherCode = hourly.optJSONArray("weather_code")
        val wind = hourly.optJSONArray("wind_speed_10m")
        if (
            listOf(temperature, dewPoint, humidity, apparent, precipitation, weatherCode, wind)
                .all { it == null }
        ) {
            return null
        }

        val hours = ArrayList<WeatherSnapshot>(time.length())
        for (index in 0 until time.length()) {
            val validAt = time.epochAt(index) ?: return null
            hours += WeatherSnapshot(
                locationKey = request.locationKey,
                validAtEpochSec = validAt,
                fetchedAtEpochSec = fetchedAtEpochSec,
                temperatureC = temperature.finiteAt(index),
                dewPointC = dewPoint.finiteAt(index),
                apparentTemperatureC = apparent.finiteAt(index),
                relativeHumidityPct = humidity.finiteAt(index, 0.0..100.0),
                precipitationProbabilityPct = precipitation.finiteAt(index, 0.0..100.0),
                weatherCode = weatherCode.nonNegativeIntAt(index),
                windSpeedKph = wind.finiteAt(index, 0.0..Double.MAX_VALUE),
                source = WeatherSource.OPEN_METEO,
                timezone = request.timezone,
            )
        }
        return hours
    }

    private fun JSONArray.epochAt(index: Int): Long? {
        if (index >= length() || isNull(index)) return null
        val value = optLong(index, INVALID_TIME)
        return value.takeIf { it >= 0 }
    }

    private fun JSONArray?.finiteAt(index: Int, range: ClosedFloatingPointRange<Double>? = null): Double? {
        if (this == null || index >= length() || isNull(index)) return null
        val value = optDouble(index, Double.NaN)
        if (!value.isFinite()) return null
        if (range != null && value !in range) return null
        return value
    }

    private fun JSONArray?.nonNegativeIntAt(index: Int): Int? {
        if (this == null || index >= length() || isNull(index)) return null
        return optInt(index, INVALID_CODE).takeIf { it >= 0 }
    }

    private fun encode(value: String): String = URLEncoder.encode(value, StandardCharsets.UTF_8.name())

    companion object {
        const val DEFAULT_BASE_URL = "https://api.open-meteo.com/v1/forecast"
        const val DEFAULT_TIMEOUT_MS = 10_000
        const val FORECAST_HOURS = 48
        const val HOURLY_FIELDS =
            "temperature_2m,dew_point_2m,relative_humidity_2m,apparent_temperature," +
                "precipitation_probability,weather_code,wind_speed_10m"

        private const val INVALID_TIME = Long.MIN_VALUE
        private const val INVALID_CODE = Int.MIN_VALUE
    }
}
