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
    return TodayWeatherUi.Forecast(
        targetHourLabel = HOUR_FORMAT.format(Instant.ofEpochSecond(hour.validAtEpochSec).atZone(zone)),
        temperatureC = temperature?.roundToInt(),
        apparentTemperatureC = apparent?.roundToInt(),
        collectedAtLabel = TIME_FORMAT.format(
            Instant.ofEpochSecond(forecast.fetchedAtEpochSec).atZone(zone),
        ),
        stale = freshness != WeatherFreshness.FRESH,
    )
}

private val PT_BR = Locale.forLanguageTag("pt-BR")
private val HOUR_FORMAT = DateTimeFormatter.ofPattern("HH'h'", PT_BR)
private val TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm", PT_BR)
