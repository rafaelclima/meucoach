package com.meucoach.core.data.weather

import com.meucoach.core.model.WeatherSnapshot
import com.meucoach.core.model.WeatherSource
import org.assertj.core.api.Assertions.assertThat
import org.junit.Test

class WeatherSnapshotMapperTest {
    @Test
    fun `round-trips every weather field through the entity`() {
        val snapshot = WeatherSnapshot(
            locationKey = "-5.79,-35.21",
            validAtEpochSec = 3_600,
            fetchedAtEpochSec = 1_000,
            temperatureC = 31.2,
            dewPointC = 23.4,
            apparentTemperatureC = 35.0,
            relativeHumidityPct = 70.0,
            precipitationProbabilityPct = 10.0,
            weatherCode = 1,
            windSpeedKph = 12.0,
            source = WeatherSource.OPEN_METEO,
            timezone = "America/Fortaleza",
        )

        assertThat(snapshot.toEntity().toModel()).isEqualTo(snapshot)
    }

    @Test
    fun `keeps missing values as null`() {
        val snapshot = WeatherSnapshot(
            locationKey = "-5.79,-35.21",
            validAtEpochSec = 3_600,
            fetchedAtEpochSec = 1_000,
            timezone = "America/Fortaleza",
        )

        val restored = snapshot.toEntity().toModel()

        assertThat(restored.temperatureC).isNull()
        assertThat(restored.dewPointC).isNull()
        assertThat(restored.apparentTemperatureC).isNull()
        assertThat(restored.relativeHumidityPct).isNull()
        assertThat(restored.precipitationProbabilityPct).isNull()
        assertThat(restored.weatherCode).isNull()
        assertThat(restored.windSpeedKph).isNull()
    }
}
