package com.meucoach.app.ui.today

import com.meucoach.app.weather.WeatherOptInStore
import com.meucoach.core.data.weather.WeatherRepository
import com.meucoach.core.data.weather.WeatherResult
import com.meucoach.core.model.AthleteProfile
import com.meucoach.core.model.weatherCoordinates
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import java.time.LocalDate
import javax.inject.Inject

/**
 * Builds the weather context shown on Hoje (ADR 0079).
 *
 * The opt-in and the profile are observed together: disabling the preference
 * hides the card without a request, and a stale cache is emitted immediately
 * while the repository refreshes in the background.
 */
class TodayWeatherState @Inject constructor(
    private val repository: WeatherRepository,
    private val optIn: WeatherOptInStore,
) {
    @OptIn(ExperimentalCoroutinesApi::class)
    fun observe(profiles: Flow<AthleteProfile?>, today: Flow<LocalDate>): Flow<TodayWeatherUi?> =
        combine(profiles, optIn.enabled, today) { profile, enabled, _ ->
            WeatherInput(profile, enabled)
        }.flatMapLatest { input ->
            val profile = input.profile
            if (!input.enabled || profile == null || profile.weatherCoordinates() == null) {
                flow { emit(null) }
            } else {
                weatherFlow(profile)
            }
        }

    private fun weatherFlow(profile: AthleteProfile): Flow<TodayWeatherUi?> = flow {
        when (val cached = repository.cached(profile)) {
            WeatherResult.Disabled -> {
                emit(null)
                return@flow
            }

            WeatherResult.Unavailable -> emit(TodayWeatherUi.Loading)

            is WeatherResult.Available -> {
                val cachedUi = cached.toTodayWeatherUi()
                emit(if (cachedUi == TodayWeatherUi.Unavailable) TodayWeatherUi.Loading else cachedUi)
            }
        }
        emit(repository.refresh(profile).toTodayWeatherUi())
    }

    private data class WeatherInput(val profile: AthleteProfile?, val enabled: Boolean)
}
