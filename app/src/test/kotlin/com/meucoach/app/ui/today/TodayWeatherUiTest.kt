package com.meucoach.app.ui.today

import com.meucoach.core.data.weather.WeatherFreshness
import com.meucoach.core.data.weather.WeatherResult
import com.meucoach.core.model.WeatherForecast
import com.meucoach.core.model.WeatherSnapshot
import org.assertj.core.api.Assertions.assertThat
import org.junit.Test
import java.time.Instant

class TodayWeatherUiTest {
    private val locationKey = "-5.79,-35.21"
    private val zone = "America/Fortaleza"
    private val validAt = Instant.parse("2027-01-15T21:00:00Z").epochSecond
    private val fetchedAt = Instant.parse("2027-01-15T18:00:00Z").epochSecond

    @Test
    fun `disabled opt-in produces no weather line`() {
        assertThat(WeatherResult.Disabled.toTodayWeatherUi()).isNull()
    }

    @Test
    fun `unavailable result produces the explicit unavailable state`() {
        assertThat(WeatherResult.Unavailable.toTodayWeatherUi())
            .isEqualTo(TodayWeatherUi.Unavailable)
    }

    @Test
    fun `fresh forecast formats the chosen hour and the collection time in the profile zone`() {
        val ui = available(temperatureC = 31.4, apparentC = 35.2).toTodayWeatherUi()

        val forecast = ui as TodayWeatherUi.Forecast
        assertThat(forecast.targetHourLabel).isEqualTo("18h")
        assertThat(forecast.temperatureC).isEqualTo(31)
        assertThat(forecast.apparentTemperatureC).isEqualTo(35)
        assertThat(forecast.collectedAtLabel).isEqualTo("15:00")
        assertThat(forecast.stale).isFalse()
        assertThat(forecast.headline).isEqualTo("Previsão 18h · 31 °C · sensação 35 °C")
        assertThat(forecast.sourceLine).isEqualTo("Open-Meteo · coleta 15:00")
    }

    @Test
    fun `stale cache keeps the hour but labels the age`() {
        val ui = available(temperatureC = 31.0, apparentC = 35.0, freshness = WeatherFreshness.STALE)
            .toTodayWeatherUi()

        val forecast = ui as TodayWeatherUi.Forecast
        assertThat(forecast.stale).isTrue()
        assertThat(forecast.sourceLine)
            .isEqualTo("Open-Meteo · coleta 15:00 · pode estar desatualizada")
        assertThat(forecast.accessibilityLabel).contains(
            "Dados com mais de 3 horas; podem estar desatualizados.",
        )
    }

    @Test
    fun `recent cache past the fresh window is already labelled stale`() {
        val ui = available(temperatureC = 27.0, apparentC = 29.0, freshness = WeatherFreshness.RECENT)
            .toTodayWeatherUi()

        assertThat((ui as TodayWeatherUi.Forecast).stale).isTrue()
    }

    @Test
    fun `missing chosen hour never invents a temperature`() {
        val ui = available(temperatureC = null, apparentC = null, chosen = null).toTodayWeatherUi()

        assertThat(ui).isEqualTo(TodayWeatherUi.Unavailable)
    }

    @Test
    fun `a snapshot without temperature and sensation stays unavailable`() {
        val ui = available(temperatureC = null, apparentC = null).toTodayWeatherUi()

        assertThat(ui).isEqualTo(TodayWeatherUi.Unavailable)
    }

    @Test
    fun `sensation alone is shown without a zero temperature`() {
        val ui = available(temperatureC = null, apparentC = 35.2).toTodayWeatherUi()

        val forecast = ui as TodayWeatherUi.Forecast
        assertThat(forecast.temperatureC).isNull()
        assertThat(forecast.headline).isEqualTo("Previsão 18h · sensação 35 °C")
        assertThat(forecast.accessibilityLabel).doesNotContain("graus Celsius")
    }

    @Test
    fun `invalid timezone keeps the unavailable state`() {
        val ui = available(timezone = "Atlantis/Nowhere").toTodayWeatherUi()

        assertThat(ui).isEqualTo(TodayWeatherUi.Unavailable)
    }

    @Test
    fun `accessibility reads hour, temperature, sensation and source`() {
        val forecast = available(temperatureC = 31.4, apparentC = 35.2).toTodayWeatherUi()
            as TodayWeatherUi.Forecast

        assertThat(forecast.accessibilityLabel).isEqualTo(
            "Previsão para 18h. 31 graus Celsius. Sensação de 35 graus. " +
                "Fonte Open-Meteo, coleta às 15:00.",
        )
    }

    @Test
    fun `loading and unavailable states have their own accessibility copy`() {
        assertThat(TodayWeatherUi.Loading.accessibilityLabel)
            .isEqualTo("Consultando a previsão da sua cidade.")
        assertThat(TodayWeatherUi.Unavailable.accessibilityLabel)
            .isEqualTo("Sem previsão agora. O check-in continua valendo.")
    }

    private fun available(
        temperatureC: Double? = 31.0,
        apparentC: Double? = 35.0,
        freshness: WeatherFreshness = WeatherFreshness.FRESH,
        chosen: WeatherSnapshot? = snapshot(temperatureC, apparentC),
        timezone: String = zone,
    ): WeatherResult.Available {
        val hour = snapshot(temperatureC, apparentC)
        return WeatherResult.Available(
            forecast = WeatherForecast(
                locationKey = locationKey,
                fetchedAtEpochSec = fetchedAt,
                hours = listOf(hour),
            ),
            chosen = chosen,
            ageSec = if (freshness == WeatherFreshness.FRESH) 0 else 4 * 60 * 60,
            freshness = freshness,
            fromCache = true,
            timezone = timezone,
        )
    }

    private fun snapshot(temperatureC: Double?, apparentC: Double?) = WeatherSnapshot(
        locationKey = locationKey,
        validAtEpochSec = validAt,
        fetchedAtEpochSec = fetchedAt,
        temperatureC = temperatureC,
        dewPointC = 22.0,
        apparentTemperatureC = apparentC,
        timezone = zone,
    )
}
