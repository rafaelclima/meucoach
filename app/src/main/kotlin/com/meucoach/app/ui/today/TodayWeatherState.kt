package com.meucoach.app.ui.today

import com.meucoach.app.weather.WeatherOptInStore
import com.meucoach.app.weather.toForecastHeatSignal
import com.meucoach.core.data.weather.WeatherRepository
import com.meucoach.core.data.weather.WeatherResult
import com.meucoach.core.domain.prescription.HeatSignal
import com.meucoach.core.model.AthleteProfile
import com.meucoach.core.model.weatherCoordinates
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import java.time.LocalDate
import javax.inject.Inject

/** Weather card and engine-facing forecast from the same cache-first read. */
data class TodayWeatherContext(
    /** Null when the opt-in is off; no card is drawn. */
    val ui: TodayWeatherUi?,
    /** Forecast signal for the engine; null without a trusted hour. */
    val forecastHeat: HeatSignal?,
)

/**
 * Builds the weather context shown on Hoje (ADR 0079).
 *
 * The opt-in and the profile are observed together: disabling the preference
 * hides the card without a request, and a stale cache is emitted immediately
 * while the repository refreshes in the background. The same selection feeds
 * the engine so the card and the prescription never disagree on the hour.
 */
class TodayWeatherState @Inject constructor(
    private val repository: WeatherRepository,
    private val optIn: WeatherOptInStore,
) {
    @OptIn(ExperimentalCoroutinesApi::class)
    fun observe(profiles: Flow<AthleteProfile?>, today: Flow<LocalDate>): Flow<TodayWeatherContext> =
        combine(profiles, optIn.enabled, today) { profile, enabled, _ ->
            WeatherInput(profile, enabled)
        }.flatMapLatest { input ->
            val profile = input.profile
            if (!input.enabled || profile == null || profile.weatherCoordinates() == null) {
                flow { emit(TodayWeatherContext(ui = null, forecastHeat = null)) }
            } else {
                weatherFlow(profile)
            }
        }

    private fun weatherFlow(profile: AthleteProfile): Flow<TodayWeatherContext> = flow {
        when (val cached = repository.cached(profile)) {
            WeatherResult.Disabled -> {
                emit(TodayWeatherContext(ui = null, forecastHeat = null))
                return@flow
            }

            WeatherResult.Unavailable -> emit(
                TodayWeatherContext(ui = TodayWeatherUi.Loading, forecastHeat = null),
            )

            is WeatherResult.Available -> {
                val cachedUi = cached.toTodayWeatherUi()
                emit(
                    TodayWeatherContext(
                        ui = if (cachedUi == TodayWeatherUi.Unavailable) TodayWeatherUi.Loading else cachedUi,
                        forecastHeat = cached.toForecastHeatSignal(),
                    ),
                )
            }
        }
        emit(repository.refresh(profile).toContext())
    }

    private fun WeatherResult.toContext(): TodayWeatherContext = when (this) {
        WeatherResult.Disabled -> TodayWeatherContext(ui = null, forecastHeat = null)

        WeatherResult.Unavailable -> TodayWeatherContext(ui = TodayWeatherUi.Unavailable, forecastHeat = null)

        is WeatherResult.Available -> TodayWeatherContext(
            ui = toTodayWeatherUi(),
            forecastHeat = toForecastHeatSignal(),
        )
    }

    private data class WeatherInput(val profile: AthleteProfile?, val enabled: Boolean)
}
