package com.meucoach.core.model

import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.Test

class WeatherTest {
    @Test
    fun `classifies heat with the documented temperature and dew point thresholds`() {
        assertThat(snapshot(temperatureC = 26.0).heat).isEqualTo(WeatherHeat.NONE)
        assertThat(snapshot(temperatureC = 26.1).heat).isEqualTo(WeatherHeat.HOT)
        assertThat(snapshot(dewPointC = 20.0).heat).isEqualTo(WeatherHeat.NONE)
        assertThat(snapshot(dewPointC = 20.1).heat).isEqualTo(WeatherHeat.HOT)
        assertThat(snapshot(temperatureC = 20.0, dewPointC = 20.0).heat).isEqualTo(WeatherHeat.NONE)
    }

    @Test
    fun `uses the available value when the other one is missing`() {
        assertThat(snapshot(temperatureC = 31.0, dewPointC = null).heat).isEqualTo(WeatherHeat.HOT)
        assertThat(snapshot(temperatureC = null, dewPointC = 24.0).heat).isEqualTo(WeatherHeat.HOT)
        assertThat(snapshot(temperatureC = 20.0, dewPointC = null).heat).isEqualTo(WeatherHeat.UNKNOWN)
        assertThat(snapshot(temperatureC = null, dewPointC = null).heat).isEqualTo(WeatherHeat.UNKNOWN)
    }

    @Test
    fun `keeps missing values as null`() {
        val snapshot = snapshot(temperatureC = null, dewPointC = null)

        assertThat(snapshot.temperatureC).isNull()
        assertThat(snapshot.dewPointC).isNull()
        assertThat(snapshot.apparentTemperatureC).isNull()
        assertThat(snapshot.relativeHumidityPct).isNull()
        assertThat(snapshot.precipitationProbabilityPct).isNull()
        assertThat(snapshot.weatherCode).isNull()
        assertThat(snapshot.windSpeedKph).isNull()
    }

    @Test
    fun `finds the closest forecast hour within the tolerance`() {
        val forecast = WeatherForecast(
            locationKey = "natal",
            fetchedAtEpochSec = 1_000,
            hours = listOf(
                snapshot(validAtEpochSec = 3_600),
                snapshot(validAtEpochSec = 7_200),
                snapshot(validAtEpochSec = 10_800),
            ),
        )

        assertThat(forecast.nearestTo(7_000)?.validAtEpochSec).isEqualTo(7_200)
        assertThat(forecast.nearestTo(5_000)?.validAtEpochSec).isEqualTo(3_600)
        assertThat(forecast.nearestTo(20_000)).isNull()
        assertThat(forecast.nearestTo(20_000, maxDistanceSec = 10_000)?.validAtEpochSec).isEqualTo(10_800)
    }

    @Test
    fun `builds the canonical location key with two root-locale decimals`() {
        assertThat(weatherLocationKey(-5.79, -35.21)).isEqualTo("-5.79,-35.21")
        assertThat(Coordinates(-5.791, -35.219).weatherLocationKey()).isEqualTo("-5.79,-35.22")
        assertThat(weatherLocationKey(-0.004, 0.004)).isEqualTo("0.00,0.00")
        assertThat(weatherLocationKey(12.344, -98.764)).isEqualTo("12.34,-98.76")
    }

    @Test
    fun `rejects invalid weather values`() {
        assertThatThrownBy { snapshot(relativeHumidityPct = 101.0) }
            .isInstanceOf(IllegalArgumentException::class.java)
        assertThatThrownBy { snapshot(precipitationProbabilityPct = -1.0) }
            .isInstanceOf(IllegalArgumentException::class.java)
        assertThatThrownBy { snapshot(windSpeedKph = -1.0) }
            .isInstanceOf(IllegalArgumentException::class.java)
        assertThatThrownBy { snapshot(timezone = "Natal") }
            .isInstanceOf(IllegalArgumentException::class.java)
    }

    private fun snapshot(
        validAtEpochSec: Long = 3_600,
        temperatureC: Double? = 25.0,
        dewPointC: Double? = 18.0,
        apparentTemperatureC: Double? = null,
        relativeHumidityPct: Double? = null,
        precipitationProbabilityPct: Double? = null,
        weatherCode: Int? = null,
        windSpeedKph: Double? = null,
        timezone: String = "America/Fortaleza",
    ) = WeatherSnapshot(
        locationKey = "natal",
        validAtEpochSec = validAtEpochSec,
        fetchedAtEpochSec = 1_000,
        temperatureC = temperatureC,
        dewPointC = dewPointC,
        apparentTemperatureC = apparentTemperatureC,
        relativeHumidityPct = relativeHumidityPct,
        precipitationProbabilityPct = precipitationProbabilityPct,
        weatherCode = weatherCode,
        windSpeedKph = windSpeedKph,
        timezone = timezone,
    )
}
