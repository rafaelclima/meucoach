package com.meucoach.app.ui.checkin

import com.meucoach.core.data.repository.ProfileRepository
import com.meucoach.core.data.weather.WeatherRepository
import com.meucoach.core.data.weather.WeatherResult
import com.meucoach.core.model.WeatherHeat
import com.meucoach.core.model.WeatherSource
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Forecast-derived heat context for an unsaved check-in (ADR 0079, P2-07a A7).
 *
 * [heat] is kept unrounded so the ViewModel decides whether to pre-fill; only
 * `HOT` changes the form. [caption] names the forecast hour and source so the
 * value is never presented as a self-report.
 */
data class HeatHint(val heat: WeatherHeat, val targetHourLabel: String, val source: WeatherSource) {
    val caption: String
        get() = "Calor pré-preenchido pela previsão de $targetHourLabel (${source.label}). Ajuste se necessário."
}

private val WeatherSource.label: String
    get() = when (this) {
        WeatherSource.OPEN_METEO -> "Open-Meteo"
    }

/** Read-only seam so the check-in ViewModel never reaches the network directly. */
interface HeatHintSource {
    suspend fun current(): HeatHint?
}

/**
 * Builds the check-in hint from the weather cache only.
 *
 * The check-in never triggers a network call: Hoje owns refresh, so opening the
 * check-in offline or with an empty cache keeps the normal self-report path
 * without waiting on a timeout. [WeatherResult.Available.canPrefill] enforces
 * the 6 h age limit and the presence of a chosen hour.
 */
class WeatherHeatHintSource(private val profiles: ProfileRepository, private val weather: WeatherRepository) :
    HeatHintSource {
    override suspend fun current(): HeatHint? {
        val profile = profiles.getProfile() ?: return null
        val available = weather.cached(profile) as? WeatherResult.Available ?: return null
        if (!available.canPrefill) return null
        val hour = available.chosen ?: return null
        val zone = runCatching { ZoneId.of(available.timezone) }.getOrNull() ?: return null
        return HeatHint(
            heat = hour.heat,
            targetHourLabel = HOUR_FORMAT.format(Instant.ofEpochSecond(hour.validAtEpochSec).atZone(zone)),
            source = hour.source,
        )
    }

    private companion object {
        val HOUR_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern(
            "HH'h'",
            Locale.forLanguageTag("pt-BR"),
        )
    }
}
