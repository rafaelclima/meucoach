package com.meucoach.app.weather

import com.meucoach.core.data.weather.WeatherCachePolicy
import com.meucoach.core.data.weather.WeatherResult
import com.meucoach.core.domain.prescription.HeatSignal
import com.meucoach.core.model.WeatherHeat

/**
 * Converts a cache-first forecast into the engine's heat signal (ADR 0079
 * §2.3/B4).
 *
 * Only a chosen hour inside the same <= 6 h trust window as the check-in
 * pre-fill may change the day. A visual-only cache (> 6 h) stays context and
 * never slows the pace. `UNKNOWN` is dropped; `NONE` and `HOT` keep their
 * provenance so the rationale and the persisted prescription can cite the hour
 * and the values that were used.
 */
fun WeatherResult.Available.toForecastHeatSignal(): HeatSignal? {
    val hour = chosen ?: return null
    if (ageSec > WeatherCachePolicy.PREFILL_MAX_AGE_SEC) return null
    val heat = hour.heat
    if (heat == WeatherHeat.UNKNOWN) return null
    return HeatSignal.forecast(
        level = heat,
        validAtEpochSec = hour.validAtEpochSec,
        fetchedAtEpochSec = forecast.fetchedAtEpochSec,
        temperatureC = hour.temperatureC,
        dewPointC = hour.dewPointC,
    )
}
