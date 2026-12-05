package com.meucoach.app.ui.checkin

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.meucoach.app.weather.WeatherOptInStore
import com.meucoach.core.data.db.MeuCoachDatabase
import com.meucoach.core.data.db.entity.WeatherSnapshotEntity
import com.meucoach.core.data.repository.ProfileRepository
import com.meucoach.core.data.weather.WeatherApi
import com.meucoach.core.data.weather.WeatherFetchResult
import com.meucoach.core.data.weather.WeatherRepository
import com.meucoach.core.data.weather.WeatherRequest
import com.meucoach.core.model.AthleteProfile
import com.meucoach.core.model.Sex
import com.meucoach.core.model.WeatherHeat
import com.meucoach.core.model.weatherLocationKey
import kotlinx.coroutines.runBlocking
import org.assertj.core.api.Assertions.assertThat
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class WeatherHeatHintSourceTest {
    private lateinit var database: MeuCoachDatabase
    private lateinit var profiles: ProfileRepository
    private lateinit var settings: WeatherOptInStore
    private lateinit var weather: WeatherRepository
    private lateinit var api: CountingWeatherApi
    private lateinit var source: WeatherHeatHintSource

    private val zone = ZoneId.of("America/Fortaleza")
    private val now = Instant.parse("2026-10-30T12:00:00Z")
    private val locationKey = weatherLocationKey(-5.79, -35.21)
    private val targetHour: Instant = LocalDate.of(2026, 10, 30)
        .atTime(18, 0)
        .atZone(zone)
        .toInstant()

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database =
            Room
                .inMemoryDatabaseBuilder(context, MeuCoachDatabase::class.java)
                .allowMainThreadQueries()
                .build()
        val clock = Clock.fixed(now, ZoneOffset.UTC)
        profiles = ProfileRepository(database, clock)
        settings = WeatherOptInStore(context, prefsName = "heat-hint-${System.nanoTime()}")
        settings.setEnabled(true)
        api = CountingWeatherApi()
        weather = WeatherRepository(
            api = api,
            dao = database.weatherSnapshotDao(),
            settings = settings,
            clock = clock,
        )
        source = WeatherHeatHintSource(profiles, weather)
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun `returns the hot forecast hour with source and caption`(): Unit = runBlocking {
        seedProfile()
        seedHour(temperatureC = 30.0, dewPointC = 22.0, fetchedAt = now.minusSeconds(60 * 60))

        val hint = source.current()

        assertThat(hint?.heat).isEqualTo(WeatherHeat.HOT)
        assertThat(hint?.targetHourLabel).isEqualTo("18h")
        assertThat(hint?.caption)
            .isEqualTo("Calor pré-preenchido pela previsão de 18h (Open-Meteo). Ajuste se necessário.")
        assertThat(api.calls).isZero()
    }

    @Test
    fun `returns a non-hot level so the caller keeps the normal check-in`(): Unit = runBlocking {
        seedProfile()
        seedHour(temperatureC = 20.0, dewPointC = 12.0)

        val hint = source.current()

        assertThat(hint?.heat).isEqualTo(WeatherHeat.NONE)
        assertThat(api.calls).isZero()
    }

    @Test
    fun `returns unknown when neither value can classify the heat`(): Unit = runBlocking {
        seedProfile()
        seedHour(temperatureC = null, dewPointC = null)

        assertThat(source.current()?.heat).isEqualTo(WeatherHeat.UNKNOWN)
    }

    @Test
    fun `ignores a cache older than six hours`(): Unit = runBlocking {
        seedProfile()
        seedHour(temperatureC = 30.0, dewPointC = 22.0, fetchedAt = now.minusSeconds(7 * 60 * 60))

        assertThat(source.current()).isNull()
    }

    @Test
    fun `returns null without the weather opt-in and never calls the api`(): Unit = runBlocking {
        settings.setEnabled(false)
        seedProfile()
        seedHour(temperatureC = 30.0, dewPointC = 22.0)

        assertThat(source.current()).isNull()
        assertThat(api.calls).isZero()
    }

    @Test
    fun `returns null without a profile`(): Unit = runBlocking {
        seedHour(temperatureC = 30.0, dewPointC = 22.0)

        assertThat(source.current()).isNull()
    }

    @Test
    fun `returns null when there is no cached forecast`(): Unit = runBlocking {
        seedProfile()

        assertThat(source.current()).isNull()
        assertThat(api.calls).isZero()
    }

    private suspend fun seedProfile() {
        profiles.saveProfile(
            AthleteProfile(
                id = "athlete-1",
                birthDate = LocalDate.of(1988, 1, 1),
                sex = Sex.MALE,
                timezone = zone.id,
                preferredTrainingTimeMinutes = 18 * 60,
                city = "Natal",
                latitude = -5.79,
                longitude = -35.21,
            ),
        )
    }

    private suspend fun seedHour(
        temperatureC: Double?,
        dewPointC: Double?,
        fetchedAt: Instant = now.minusSeconds(60 * 60),
    ) {
        database.weatherSnapshotDao().replace(
            listOf(
                WeatherSnapshotEntity(
                    locationKey = locationKey,
                    validAtEpochSec = targetHour.epochSecond,
                    fetchedAtEpochSec = fetchedAt.epochSecond,
                    temperatureC = temperatureC,
                    dewPointC = dewPointC,
                    apparentTemperatureC = null,
                    relativeHumidityPct = null,
                    precipitationProbabilityPct = null,
                    weatherCode = null,
                    windSpeedKph = null,
                    source = "OPEN_METEO",
                    timezone = zone.id,
                ),
            ),
        )
    }

    private class CountingWeatherApi : WeatherApi {
        var calls = 0

        override suspend fun forecast(request: WeatherRequest): WeatherFetchResult {
            calls += 1
            return WeatherFetchResult.Unavailable
        }
    }
}
