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

    @Test
    fun `hourly sheet keeps only the target local day and marks the target`() {
        val dayOne = Instant.parse("2027-01-15T20:00:00Z").epochSecond
        val dayOneLate = Instant.parse("2027-01-15T23:00:00Z").epochSecond
        val dayTwo = Instant.parse("2027-01-16T04:00:00Z").epochSecond
        val hours = listOf(
            hourAt(dayOne, temperatureC = 30.0, apparentC = 33.0, humidity = 70.0, precipitation = 10.0),
            hourAt(dayOneLate, temperatureC = 28.0, apparentC = 30.0, humidity = 80.0, precipitation = 20.0),
            hourAt(dayTwo, temperatureC = 27.0, apparentC = 29.0, humidity = 85.0, precipitation = 40.0),
        )
        val chosen = hours[1]
        val result = WeatherResult.Available(
            forecast = WeatherForecast(
                locationKey = locationKey,
                fetchedAtEpochSec = fetchedAt,
                hours = hours,
            ),
            chosen = chosen,
            ageSec = 0,
            freshness = WeatherFreshness.FRESH,
            fromCache = true,
            timezone = zone,
        )

        val ui = result.toTodayWeatherUi() as TodayWeatherUi.Forecast

        assertThat(ui.hours).hasSize(2)
        assertThat(ui.hours.map { it.hourLabel }).containsExactly("17h", "20h")
        assertThat(ui.hours.first { it.isTarget }.hourLabel).isEqualTo("20h")
        assertThat(ui.hours.first().temperatureC).isEqualTo(30)
        assertThat(ui.hours.first().humidityPct).isEqualTo(70)
        assertThat(ui.hours.first().precipitationPct).isEqualTo(10)
        assertThat(ui.hours.first().line).contains("17h")
    }

    @Test
    fun `hourly rows never invent a zero and label the target for TalkBack`() {
        val at = Instant.parse("2027-01-15T21:00:00Z").epochSecond
        val hours = listOf(hourAt(at, temperatureC = null, apparentC = null, humidity = null, precipitation = null))
        val result = WeatherResult.Available(
            forecast = WeatherForecast(
                locationKey = locationKey,
                fetchedAtEpochSec = fetchedAt,
                hours = hours,
            ),
            chosen = WeatherSnapshot(
                locationKey = locationKey,
                validAtEpochSec = at,
                fetchedAtEpochSec = fetchedAt,
                temperatureC = 31.0,
                dewPointC = 22.0,
                apparentTemperatureC = 35.0,
                timezone = zone,
            ),
            ageSec = 0,
            freshness = WeatherFreshness.FRESH,
            fromCache = true,
            timezone = zone,
        )

        val ui = result.toTodayWeatherUi() as TodayWeatherUi.Forecast
        val row = ui.hours.single()

        assertThat(row.temperatureC).isNull()
        assertThat(row.line).contains("—")
        assertThat(row.line).doesNotContain("0 °C")
        assertThat(row.rowAccessibilityLabel).contains("Hora do treino.")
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

    private fun hourAt(
        validAtEpochSec: Long,
        temperatureC: Double?,
        apparentC: Double?,
        humidity: Double?,
        precipitation: Double?,
    ) = WeatherSnapshot(
        locationKey = locationKey,
        validAtEpochSec = validAtEpochSec,
        fetchedAtEpochSec = fetchedAt,
        temperatureC = temperatureC,
        dewPointC = 22.0,
        apparentTemperatureC = apparentC,
        relativeHumidityPct = humidity,
        precipitationProbabilityPct = precipitation,
        timezone = zone,
    )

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
