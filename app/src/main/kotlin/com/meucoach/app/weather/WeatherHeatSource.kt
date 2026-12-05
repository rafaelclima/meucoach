package com.meucoach.app.weather

import com.meucoach.core.data.weather.WeatherRepository
import com.meucoach.core.data.weather.WeatherResult
import com.meucoach.core.domain.prescription.HeatPolicy
import com.meucoach.core.domain.prescription.HeatSignal
import com.meucoach.core.model.AthleteProfile
import com.meucoach.core.model.HeatLevel
import kotlinx.coroutines.CancellationException
import java.time.LocalDate
import javax.inject.Inject

/**
 * Cache-only heat resolution for background refreshes (ADR 0079 §2.3/B4).
 *
 * It never calls the weather network: if a trusted cached forecast exists, it
 * becomes the outdoor signal; the saved check-in still wins and the day-level
 * treadmill override suppresses only the forecast. A failure degrades to the
 * normal check-in path instead of blocking the day.
 */
class WeatherHeatSource @Inject constructor(
    private val weather: WeatherRepository,
    private val treadmillHeatOverride: TreadmillHeatOverrideStore,
) {
    suspend fun resolve(profile: AthleteProfile, date: LocalDate, selfReport: HeatLevel?): HeatSignal {
        val forecast = try {
            (weather.cached(profile) as? WeatherResult.Available)?.toForecastHeatSignal()
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (_: Exception) {
            null
        }
        return HeatPolicy.resolve(
            selfReport = selfReport,
            forecast = forecast,
            treadmill = treadmillHeatOverride.isTreadmill(date),
        )
    }
}
