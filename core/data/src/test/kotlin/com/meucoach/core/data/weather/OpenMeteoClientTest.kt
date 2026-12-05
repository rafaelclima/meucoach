package com.meucoach.core.data.weather

import com.meucoach.core.model.Coordinates
import com.meucoach.core.model.WeatherHeat
import kotlinx.coroutines.runBlocking
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.Test
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLDecoder
import java.nio.charset.StandardCharsets
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset

class OpenMeteoClientTest {
    private val request = WeatherRequest(
        coordinates = Coordinates(-5.79, -35.21),
        timezone = "America/Fortaleza",
    )
    private val clock = Clock.fixed(Instant.ofEpochSecond(1_800_001_000), ZoneOffset.UTC)

    @Test
    fun `sends the documented query, header and timeouts`(): Unit = runBlocking {
        val connection = FakeConnection(body = fixture())
        var requestedUrl: URL? = null
        val client = client { url ->
            requestedUrl = url
            connection
        }

        client.forecast(request)

        val query = parseQuery(requireNotNull(requestedUrl))
        assertThat(query["latitude"]).isEqualTo("-5.79")
        assertThat(query["longitude"]).isEqualTo("-35.21")
        assertThat(query["hourly"]).isEqualTo(
            "temperature_2m,dew_point_2m,relative_humidity_2m,apparent_temperature," +
                "precipitation_probability,weather_code,wind_speed_10m",
        )
        assertThat(query["timezone"]).isEqualTo("America/Fortaleza")
        assertThat(query["forecast_hours"]).isEqualTo("48")
        assertThat(query["timeformat"]).isEqualTo("unixtime")
        assertThat(query["temperature_unit"]).isEqualTo("celsius")
        assertThat(query["wind_speed_unit"]).isEqualTo("kmh")
        assertThat(query["precipitation_unit"]).isEqualTo("mm")
        assertThat(connection.headers["User-Agent"])
            .isEqualTo("MeuCoach/0.1.0 (github.com/rafaelclima/meucoach)")
        assertThat(connection.headers["Accept"]).isEqualTo("application/json")
        assertThat(connection.connectTimeout).isEqualTo(10_000)
        assertThat(connection.readTimeout).isEqualTo(10_000)
    }

    @Test
    fun `parses the synthetic fixture in the profile zone and keeps missing values null`(): Unit = runBlocking {
        val client = client { FakeConnection(body = fixture()) }

        val result = client.forecast(request) as WeatherFetchResult.Success

        assertThat(result.hours).hasSize(3)
        val first = result.hours.first()
        assertThat(first.locationKey).isEqualTo("-5.79,-35.21")
        assertThat(first.fetchedAtEpochSec).isEqualTo(1_800_001_000)
        assertThat(first.timezone).isEqualTo("America/Fortaleza")
        assertThat(first.temperatureC).isEqualTo(30.1)
        assertThat(first.dewPointC).isEqualTo(22.0)
        assertThat(first.apparentTemperatureC).isEqualTo(34.0)
        assertThat(first.relativeHumidityPct).isEqualTo(71.0)
        assertThat(first.precipitationProbabilityPct).isEqualTo(5.0)
        assertThat(first.weatherCode).isEqualTo(1)
        assertThat(first.windSpeedKph).isEqualTo(12.3)
        assertThat(
            Instant.ofEpochSecond(first.validAtEpochSec)
                .atZone(ZoneId.of("America/Fortaleza"))
                .hour,
        ).isEqualTo(5)

        val third = result.hours.last()
        assertThat(third.temperatureC).isNull()
        assertThat(third.dewPointC).isNull()
        assertThat(third.apparentTemperatureC).isNull()
        assertThat(third.relativeHumidityPct).isNull()
        assertThat(third.precipitationProbabilityPct).isNull()
        assertThat(third.weatherCode).isNull()
        assertThat(third.windSpeedKph).isNull()
        assertThat(third.heat).isEqualTo(WeatherHeat.UNKNOWN)
    }

    @Test
    fun `keeps a missing field array as null instead of zero`(): Unit = runBlocking {
        val body =
            """{"hourly":{"time":[1800000000,1800003600],"temperature_2m":[31.0,32.0]}}"""
        val client = client { FakeConnection(body = body) }

        val result = client.forecast(request) as WeatherFetchResult.Success

        assertThat(result.hours).hasSize(2)
        assertThat(result.hours.first().temperatureC).isEqualTo(31.0)
        assertThat(result.hours.first().dewPointC).isNull()
        assertThat(result.hours.first().relativeHumidityPct).isNull()
        assertThat(result.hours.first().windSpeedKph).isNull()
        assertThat(result.hours.first().weatherCode).isNull()
    }

    @Test
    fun `turns HTTP errors into unavailable without reading the body`(): Unit = runBlocking {
        for (status in listOf(400, 404, 429, 500, 503)) {
            val client = client { FakeConnection(status = status, body = """{"reason":"quota"}""") }

            assertThat(client.forecast(request)).isEqualTo(WeatherFetchResult.Unavailable)
        }
    }

    @Test
    fun `turns invalid JSON into unavailable`(): Unit = runBlocking {
        val client = client { FakeConnection(body = "not json") }

        assertThat(client.forecast(request)).isEqualTo(WeatherFetchResult.Unavailable)
    }

    @Test
    fun `turns missing arrays and empty forecasts into unavailable`(): Unit = runBlocking {
        val bodies = listOf(
            "{}",
            """{"hourly":null}""",
            """{"hourly":{"time":[]}}""",
            """{"hourly":{"temperature_2m":[30.0]}}""",
            """{"hourly":{"time":[1800000000]}}""",
            """{"hourly":{"time":[null],"temperature_2m":[30.0]}}""",
            """{"hourly":{"time":[-1],"temperature_2m":[30.0]}}""",
        )

        for (body in bodies) {
            val client = client { FakeConnection(body = body) }

            assertThat(client.forecast(request))
                .describedAs(body)
                .isEqualTo(WeatherFetchResult.Unavailable)
        }
    }

    @Test
    fun `turns network failures into unavailable`(): Unit = runBlocking {
        val client = client { throw IOException("offline") }

        assertThat(client.forecast(request)).isEqualTo(WeatherFetchResult.Unavailable)
    }

    @Test
    fun `ignores invalid optional values instead of failing the whole forecast`(): Unit = runBlocking {
        val body =
            """{"hourly":{"time":[1800000000],"temperature_2m":[30.0],""" +
                """"relative_humidity_2m":[150],"precipitation_probability":[-1],""" +
                """"weather_code":[-2],"wind_speed_10m":[-3]}}"""
        val client = client { FakeConnection(body = body) }

        val result = client.forecast(request) as WeatherFetchResult.Success

        assertThat(result.hours.single().relativeHumidityPct).isNull()
        assertThat(result.hours.single().precipitationProbabilityPct).isNull()
        assertThat(result.hours.single().weatherCode).isNull()
        assertThat(result.hours.single().windSpeedKph).isNull()
    }

    @Test
    fun `rejects an invalid timezone before any request`() {
        assertThatThrownBy {
            WeatherRequest(coordinates = Coordinates(-5.79, -35.21), timezone = "Natal")
        }.isInstanceOf(IllegalArgumentException::class.java)
    }

    private fun client(factory: (URL) -> HttpURLConnection): OpenMeteoClient = OpenMeteoClient(
        userAgent = "MeuCoach/0.1.0 (github.com/rafaelclima/meucoach)",
        clock = clock,
        connectionFactory = factory,
    )

    private fun fixture(): String =
        requireNotNull(javaClass.getResource("/weather/open-meteo-forecast.json")).readText()

    private fun parseQuery(url: URL): Map<String, String> = url.query
        .split("&")
        .associate { part ->
            val key = part.substringBefore("=")
            val value = URLDecoder.decode(part.substringAfter("="), StandardCharsets.UTF_8.name())
            key to value
        }

    private class FakeConnection(private val status: Int = 200, private val body: String = "") :
        HttpURLConnection(URL("https://api.open-meteo.test/v1/forecast")) {
        val headers = mutableMapOf<String, String>()

        override fun connect() = Unit

        override fun disconnect() = Unit

        override fun usingProxy(): Boolean = false

        override fun getResponseCode(): Int = status

        override fun getInputStream(): InputStream = body.byteInputStream(StandardCharsets.UTF_8)

        override fun setRequestProperty(key: String, value: String) {
            headers[key] = value
        }
    }
}
