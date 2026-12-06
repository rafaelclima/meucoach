package com.meucoach.app.ui.today

import com.meucoach.core.data.weather.WeatherFreshness
import com.meucoach.core.data.weather.WeatherResult
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Weather context shown on Hoje (ADR 0079).
 *
 * It never feeds the prescription: the engine keeps reading only the check-in's
 * [com.meucoach.core.model.HeatLevel]. A disabled opt-in is represented by
 * `null` in [TodayUiState.weather], so no line is drawn at all.
 */
sealed interface TodayWeatherUi {
    data object Loading : TodayWeatherUi

    data object Unavailable : TodayWeatherUi

    data class Forecast(
        /** Forecast hour in the profile zone, e.g. "18h". */
        val targetHourLabel: String,
        /** Missing values stay null; the card never renders a made-up zero. */
        val temperatureC: Int?,
        val apparentTemperatureC: Int?,
        /** Collection time in the profile zone, e.g. "15:20". */
        val collectedAtLabel: String,
        /** True after the 3 h freshness window; the card says it may be outdated. */
        val stale: Boolean,
        /**
         * Every cached hour of the target local day, sorted ascending.
         * Read-only context for the hourly sheet; the engine still reads only
         * the chosen hour via `forecastHeat`. Empty when the cache has no day
         * to show.
         */
        val hours: List<WeatherHourUi> = emptyList(),
    ) : TodayWeatherUi {
        val headline: String
            get() = buildString {
                append("Previsão ")
                append(targetHourLabel)
                temperatureC?.let { append(" · ").append(it).append(" °C") }
                apparentTemperatureC?.let { append(" · sensação ").append(it).append(" °C") }
            }

        val sourceLine: String
            get() = buildString {
                append("Open-Meteo · coleta ")
                append(collectedAtLabel)
                if (stale) append(" · pode estar desatualizada")
            }

        override val accessibilityLabel: String
            get() = buildString {
                append("Previsão para ")
                append(targetHourLabel)
                append(". ")
                temperatureC?.let { append(it).append(" graus Celsius. ") }
                apparentTemperatureC?.let { append("Sensação de ").append(it).append(" graus. ") }
                append("Fonte Open-Meteo, coleta às ")
                append(collectedAtLabel)
                append(".")
                if (stale) append(" Dados com mais de 3 horas; podem estar desatualizados.")
            }
    }

    val accessibilityLabel: String
        get() = when (this) {
            Loading -> "Consultando a previsão da sua cidade."
            Unavailable -> "Sem previsão agora. O check-in continua valendo."
            is Forecast -> accessibilityLabel
        }
}

/**
 * One cached hour of the target local day for the hourly sheet.
 *
 * Missing values stay null; the sheet renders "—", never a made-up zero.
 * This is read-only context: tapping another hour never changes the
 * prescription.
 */
data class WeatherHourUi(
    /** Hour in the profile zone, e.g. "16h". */
    val hourLabel: String,
    val temperatureC: Int?,
    val apparentTemperatureC: Int?,
    val humidityPct: Int?,
    val precipitationPct: Int?,
    /** True for the hour the card and the engine use. */
    val isTarget: Boolean,
) {
    val line: String
        get() = buildString {
            append(hourLabel)
            append(" · ")
            append(temperatureC?.let { "$it °C" } ?: "—")
            apparentTemperatureC?.let { append(" · sensação ").append(it).append(" °C") }
            humidityPct?.let { append(" · UR ").append(it).append("%") }
            precipitationPct?.let { append(" · chuva ").append(it).append("%") }
            if (isTarget) append(" · hora do treino")
        }

    val rowAccessibilityLabel: String
        get() = buildString {
            append("Previsão para ")
            append(hourLabel)
            append(". ")
            temperatureC?.let { append(it).append(" graus Celsius. ") }
            apparentTemperatureC?.let { append("Sensação de ").append(it).append(" graus. ") }
            humidityPct?.let { append("Umidade ").append(it).append(" por cento. ") }
            precipitationPct?.let { append("Chance de chuva ").append(it).append(" por cento. ") }
            if (temperatureC == null && apparentTemperatureC == null) append("Sem temperatura. ")
            if (isTarget) append("Hora do treino. ")
        }.trimEnd()
}

/** Maps the repository result to the card; `null` means the opt-in is off. */
internal fun WeatherResult.toTodayWeatherUi(): TodayWeatherUi? = when (this) {
    WeatherResult.Disabled -> null
    WeatherResult.Unavailable -> TodayWeatherUi.Unavailable
    is WeatherResult.Available -> toTodayWeatherUi()
}

internal fun WeatherResult.Available.toTodayWeatherUi(): TodayWeatherUi {
    val hour = chosen ?: return TodayWeatherUi.Unavailable
    val temperature = hour.temperatureC
    val apparent = hour.apparentTemperatureC
    if (temperature == null && apparent == null) return TodayWeatherUi.Unavailable
    val zone = runCatching { ZoneId.of(timezone) }.getOrNull() ?: return TodayWeatherUi.Unavailable
    val targetDate = Instant.ofEpochSecond(hour.validAtEpochSec).atZone(zone).toLocalDate()
    val dayHours = forecast.hours
        .filter { Instant.ofEpochSecond(it.validAtEpochSec).atZone(zone).toLocalDate() == targetDate }
        .sortedBy { it.validAtEpochSec }
        .map { snapshot ->
            WeatherHourUi(
                hourLabel = HOUR_FORMAT.format(Instant.ofEpochSecond(snapshot.validAtEpochSec).atZone(zone)),
                temperatureC = snapshot.temperatureC?.roundToInt(),
                apparentTemperatureC = snapshot.apparentTemperatureC?.roundToInt(),
                humidityPct = snapshot.relativeHumidityPct?.roundToInt(),
                precipitationPct = snapshot.precipitationProbabilityPct?.roundToInt(),
                isTarget = snapshot.validAtEpochSec == hour.validAtEpochSec,
            )
        }
    return TodayWeatherUi.Forecast(
        targetHourLabel = HOUR_FORMAT.format(Instant.ofEpochSecond(hour.validAtEpochSec).atZone(zone)),
        temperatureC = temperature?.roundToInt(),
        apparentTemperatureC = apparent?.roundToInt(),
        collectedAtLabel = TIME_FORMAT.format(
            Instant.ofEpochSecond(forecast.fetchedAtEpochSec).atZone(zone),
        ),
        stale = freshness != WeatherFreshness.FRESH,
        hours = dayHours,
    )
}

private val PT_BR = Locale.forLanguageTag("pt-BR")
private val HOUR_FORMAT = DateTimeFormatter.ofPattern("HH'h'", PT_BR)
private val TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm", PT_BR)
