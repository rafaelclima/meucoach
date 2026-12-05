package com.meucoach.app.weather

import com.meucoach.core.data.weather.WeatherFreshness
import com.meucoach.core.data.weather.WeatherResult
import com.meucoach.core.domain.prescription.HeatSource
import com.meucoach.core.model.WeatherForecast
import com.meucoach.core.model.WeatherHeat
import com.meucoach.core.model.WeatherSnapshot
import org.assertj.core.api.Assertions.assertThat
import org.junit.Test
import java.time.Instant

class WeatherHeatSignalTest {
    private val locationKey = "-5.79,-35.21"
    private val zone = "America/Fortaleza"
    private val validAt = Instant.parse("2027-01-15T21:00:00Z").epochSecond
    private val fetchedAt = Instant.parse("2027-01-15T18:00:00Z").epochSecond

    @Test
    fun `a hot hour carries the forecast provenance`() {
        val signal = available(temperatureC = 31.4, dewPointC = 23.0).toForecastHeatSignal()

        assertThat(signal?.level).isEqualTo(WeatherHeat.HOT)
        assertThat(signal?.source).isEqualTo(HeatSource.FORECAST)
        assertThat(signal?.validAtEpochSec).isEqualTo(validAt)
        assertThat(signal?.fetchedAtEpochSec).isEqualTo(fetchedAt)
        assertThat(signal?.temperatureC).isEqualTo(31.4)
        assertThat(signal?.dewPointC).isEqualTo(23.0)
    }

    @Test
    fun `the pre-fill trust window still applies after the fresh window`() {
        val signal = available(
            temperatureC = 31.0,
            dewPointC = 23.0,
            freshness = WeatherFreshness.RECENT,
        ).toForecastHeatSignal()

        assertThat(signal?.level).isEqualTo(WeatherHeat.HOT)
    }

    @Test
    fun `a visual-only cache never changes the day`() {
        val signal = available(
            temperatureC = 31.0,
            dewPointC = 23.0,
            freshness = WeatherFreshness.STALE,
        ).toForecastHeatSignal()

        assertThat(signal).isNull()
    }

    @Test
    fun `unknown heat is normalized to no forecast signal`() {
        val signal = available(temperatureC = null, dewPointC = null).toForecastHeatSignal()

        assertThat(signal).isNull()
    }

    @Test
    fun `a non-hot hour keeps a NONE forecast without applying heat`() {
        val signal = available(temperatureC = 22.0, dewPointC = 12.0).toForecastHeatSignal()

        assertThat(signal?.level).isEqualTo(WeatherHeat.NONE)
        assertThat(signal?.appliesHeat).isFalse()
    }

    @Test
    fun `missing chosen hour has no signal`() {
        val signal = available(chosen = null).toForecastHeatSignal()

        assertThat(signal).isNull()
    }

    private fun available(
        temperatureC: Double? = 31.0,
        dewPointC: Double? = 23.0,
        freshness: WeatherFreshness = WeatherFreshness.FRESH,
        chosen: WeatherSnapshot? = snapshot(temperatureC, dewPointC),
    ): WeatherResult.Available {
        val hour = snapshot(temperatureC, dewPointC)
        return WeatherResult.Available(
            forecast = WeatherForecast(locationKey, fetchedAt, listOf(hour)),
            chosen = chosen,
            ageSec = when (freshness) {
                WeatherFreshness.FRESH -> 0
                WeatherFreshness.RECENT -> 4 * 60 * 60
                WeatherFreshness.STALE -> 7 * 60 * 60
            },
            freshness = freshness,
            fromCache = true,
            timezone = zone,
        )
    }

    private fun snapshot(temperatureC: Double?, dewPointC: Double?) = WeatherSnapshot(
        locationKey = locationKey,
        validAtEpochSec = validAt,
        fetchedAtEpochSec = fetchedAt,
        temperatureC = temperatureC,
        dewPointC = dewPointC,
        timezone = zone,
    )
}
