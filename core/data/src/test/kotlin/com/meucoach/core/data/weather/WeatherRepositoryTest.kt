package com.meucoach.core.data.weather

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.meucoach.core.data.db.MeuCoachDatabase
import com.meucoach.core.model.AthleteProfile
import com.meucoach.core.model.Sex
import com.meucoach.core.model.WeatherSnapshot
import com.meucoach.core.model.WeatherSource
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
class WeatherRepositoryTest {
    private lateinit var database: MeuCoachDatabase
    private lateinit var api: FakeWeatherApi
    private lateinit var repository: WeatherRepository
    private val zone = ZoneId.of("America/Fortaleza")
    private val now = Instant.parse("2027-01-15T21:15:00Z")

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database =
            Room
                .inMemoryDatabaseBuilder(context, MeuCoachDatabase::class.java)
                .allowMainThreadQueries()
                .build()
        api = FakeWeatherApi()
        repository = repository(enabled = true, clock = Clock.fixed(now, ZoneOffset.UTC))
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun `opt-in off returns disabled and never calls the api`(): Unit = runBlocking {
        val disabled = repository(enabled = false, clock = Clock.fixed(now, ZoneOffset.UTC))

        assertThat(disabled.refresh(profile())).isEqualTo(WeatherResult.Disabled)
        assertThat(disabled.cached(profile())).isEqualTo(WeatherResult.Disabled)
        assertThat(api.calls).isZero()
    }

    @Test
    fun `a city without coordinates returns unavailable and never calls the api`(): Unit = runBlocking {
        val legacy = profile(city = "Atlantis", latitude = null, longitude = null)

        assertThat(repository.refresh(legacy)).isEqualTo(WeatherResult.Unavailable)
        assertThat(repository.cached(legacy)).isEqualTo(WeatherResult.Unavailable)
        assertThat(api.calls).isZero()
    }

    @Test
    fun `resolves legacy coordinates from the city catalog`(): Unit = runBlocking {
        val legacy = profile(city = "Natal", latitude = null, longitude = null)
        api.result = WeatherFetchResult.Success(hours(fetchedAt = now))

        val result = available(repository.refresh(legacy))

        assertThat(result.locationKey).isEqualTo("-5.79,-35.21")
        assertThat(api.lastRequest?.coordinates).isEqualTo(com.meucoach.core.model.Coordinates(-5.79, -35.21))
        assertThat(api.calls).isEqualTo(1)
    }

    @Test
    fun `fresh cache is returned without calling the api`(): Unit = runBlocking {
        seed(hours(fetchedAt = now.minusSeconds(60 * 60)))

        val result = available(repository.refresh(profile()))

        assertThat(api.calls).isZero()
        assertThat(result.fromCache).isTrue()
        assertThat(result.freshness).isEqualTo(WeatherFreshness.FRESH)
        assertThat(result.ageSec).isEqualTo(3_600)
        assertThat(result.chosen?.validAtEpochSec).isEqualTo(now.minusSeconds(15 * 60).epochSecond)
        assertThat(result.canPrefill).isTrue()
    }

    @Test
    fun `cache miss fetches the 48 h window and persists it`(): Unit = runBlocking {
        api.result = WeatherFetchResult.Success(hours(fetchedAt = now))

        val result = available(repository.refresh(profile()))

        assertThat(api.calls).isEqualTo(1)
        assertThat(api.lastRequest?.timezone).isEqualTo("America/Fortaleza")
        assertThat(api.lastRequest?.locationKey).isEqualTo("-5.79,-35.21")
        assertThat(result.fromCache).isFalse()
        assertThat(result.ageSec).isZero()
        assertThat(result.freshness).isEqualTo(WeatherFreshness.FRESH)
        assertThat(database.weatherSnapshotDao().getAll()).hasSize(3)
        assertThat(database.weatherSnapshotDao().getAll().map { it.locationKey }.toSet())
            .containsExactly("-5.79,-35.21")
    }

    @Test
    fun `cache exactly at the fresh boundary does not hit the network`(): Unit = runBlocking {
        seed(hours(fetchedAt = now.minusSeconds(WeatherCachePolicy.FRESH_MAX_AGE_SEC)))

        val result = available(repository.refresh(profile()))

        assertThat(api.calls).isZero()
        assertThat(result.freshness).isEqualTo(WeatherFreshness.FRESH)
    }

    @Test
    fun `cache one second past the fresh boundary refreshes`(): Unit = runBlocking {
        seed(hours(fetchedAt = now.minusSeconds(WeatherCachePolicy.FRESH_MAX_AGE_SEC + 1)))
        api.result = WeatherFetchResult.Success(hours(fetchedAt = now))

        val result = available(repository.refresh(profile()))

        assertThat(api.calls).isEqualTo(1)
        assertThat(result.fromCache).isFalse()
    }

    @Test
    fun `network failure keeps a recent cache usable for prefill`(): Unit = runBlocking {
        seed(hours(fetchedAt = now.minusSeconds(4 * 60 * 60)))
        api.result = WeatherFetchResult.Unavailable

        val result = available(repository.refresh(profile()))

        assertThat(api.calls).isEqualTo(1)
        assertThat(result.fromCache).isTrue()
        assertThat(result.freshness).isEqualTo(WeatherFreshness.RECENT)
        assertThat(result.canPrefill).isTrue()
    }

    @Test
    fun `network failure keeps a stale cache for visual context only`(): Unit = runBlocking {
        seed(hours(fetchedAt = now.minusSeconds(10 * 60 * 60)))
        api.result = WeatherFetchResult.Unavailable

        val result = available(repository.refresh(profile()))

        assertThat(result.fromCache).isTrue()
        assertThat(result.freshness).isEqualTo(WeatherFreshness.STALE)
        assertThat(result.canPrefill).isFalse()
    }

    @Test
    fun `cache older than 24 h is unavailable`(): Unit = runBlocking {
        seed(hours(fetchedAt = now.minusSeconds(25 * 60 * 60)))
        api.result = WeatherFetchResult.Unavailable

        assertThat(repository.refresh(profile())).isEqualTo(WeatherResult.Unavailable)
    }

    @Test
    fun `a throwing api is treated as unavailable and falls back to cache`(): Unit = runBlocking {
        seed(hours(fetchedAt = now.minusSeconds(2 * 60 * 60)))
        api.error = IllegalStateException("boom")

        val result = available(repository.refresh(profile()))

        assertThat(result.fromCache).isTrue()
        assertThat(result.ageSec).isEqualTo(2 * 60 * 60)
    }

    @Test
    fun `changing the city changes the cache key and fetches`(): Unit = runBlocking {
        seed(hours(fetchedAt = now.minusSeconds(60 * 60)))
        val saoPaulo = profile(city = "São Paulo", latitude = -23.55, longitude = -46.63)
        api.result = WeatherFetchResult.Success(
            hours(fetchedAt = now, locationKey = "-23.55,-46.63", temperatureC = 24.0),
        )

        val result = available(repository.refresh(saoPaulo))

        assertThat(api.calls).isEqualTo(1)
        assertThat(api.lastRequest?.locationKey).isEqualTo("-23.55,-46.63")
        assertThat(result.locationKey).isEqualTo("-23.55,-46.63")
        assertThat(database.weatherSnapshotDao().getAll()).hasSize(6)
    }

    @Test
    fun `changing the timezone invalidates rows stored under the same key`(): Unit = runBlocking {
        seed(hours(fetchedAt = now.minusSeconds(60 * 60), timezone = "America/Fortaleza"))
        val saoPauloZone = profile(timezone = "America/Sao_Paulo", preferredTrainingTimeMinutes = null)
        api.result = WeatherFetchResult.Success(
            hours(fetchedAt = now, timezone = "America/Sao_Paulo"),
        )

        val result = available(repository.refresh(saoPauloZone))

        assertThat(api.calls).isEqualTo(1)
        assertThat(result.timezone).isEqualTo("America/Sao_Paulo")
    }

    @Test
    fun `replaces an existing hour instead of duplicating it`(): Unit = runBlocking {
        val clock = MutableClock(now)
        repository = repository(enabled = true, clock = clock)
        api.result = WeatherFetchResult.Success(hours(fetchedAt = now, temperatureC = 30.0))
        repository.refresh(profile())

        val later = now.plusSeconds(4 * 60 * 60)
        clock.current = later
        api.result = WeatherFetchResult.Success(hours(fetchedAt = later, temperatureC = 35.0))
        repository.refresh(profile())

        val rows = database.weatherSnapshotDao().getAll()
        assertThat(rows).hasSize(3)
        assertThat(rows.map { it.temperatureC }).containsOnly(35.0)
    }

    @Test
    fun `uses the usual training hour and falls back to now when it passed`(): Unit = runBlocking {
        val target = Instant.parse("2027-01-15T21:00:00Z").epochSecond
        assertThat(weatherTargetEpochSec(18 * 60, now, zone)).isEqualTo(target)
        assertThat(weatherTargetEpochSec(18 * 60, Instant.parse("2027-01-15T21:45:00Z"), zone))
            .isEqualTo(target)
        assertThat(weatherTargetEpochSec(18 * 60, Instant.parse("2027-01-15T22:05:00Z"), zone))
            .isEqualTo(Instant.parse("2027-01-15T22:05:00Z").epochSecond)
        assertThat(weatherTargetEpochSec(18 * 60, Instant.parse("2027-01-15T12:00:00Z"), zone))
            .isEqualTo(target)
        assertThat(weatherTargetEpochSec(null, now, zone)).isEqualTo(now.epochSecond)
    }

    @Test
    fun `picks the hour nearest the usual training time`(): Unit = runBlocking {
        seed(hours(fetchedAt = now.minusSeconds(60 * 60)))

        val result = available(repository.refresh(profile()))

        assertThat(result.chosen?.validAtEpochSec)
            .isEqualTo(Instant.parse("2027-01-15T21:00:00Z").epochSecond)
    }

    @Test
    fun `chosen hour is null outside the 90 minute tolerance`(): Unit = runBlocking {
        val earlyOnly = listOf(snapshot(validAt = Instant.parse("2027-01-15T19:00:00Z"), fetchedAt = now))
        api.result = WeatherFetchResult.Success(earlyOnly)

        val result = available(repository.refresh(profile()))

        assertThat(result.chosen).isNull()
        assertThat(result.canPrefill).isFalse()
    }

    @Test
    fun `cached reads only the cache and never the network`(): Unit = runBlocking {
        seed(hours(fetchedAt = now.minusSeconds(60 * 60)))

        val result = available(repository.cached(profile()))

        assertThat(api.calls).isZero()
        assertThat(result.fromCache).isTrue()
    }

    @Test
    fun `prune drops snapshots older than 90 days`(): Unit = runBlocking {
        val old = snapshot(
            validAt = now.minusSeconds(WeatherCachePolicy.RETENTION_SEC + 86_400),
            fetchedAt = now.minusSeconds(WeatherCachePolicy.RETENTION_SEC + 86_400),
        )
        val current = snapshot(validAt = now, fetchedAt = now)
        database.weatherSnapshotDao().replace(listOf(old.toEntity(), current.toEntity()))

        val removed = repository.pruneOld()

        assertThat(removed).isEqualTo(1)
        assertThat(database.weatherSnapshotDao().getAll().map { it.validAtEpochSec })
            .containsExactly(now.epochSecond)
    }

    @Test
    fun `clear removes every cached forecast`(): Unit = runBlocking {
        seed(hours(fetchedAt = now))

        assertThat(repository.clear()).isEqualTo(3)
        assertThat(database.weatherSnapshotDao().getAll()).isEmpty()
    }

    @Test
    fun `network work never runs on the caller thread`(): Unit = runBlocking {
        api.result = WeatherFetchResult.Success(hours(fetchedAt = now))
        val caller = Thread.currentThread().name

        repository.refresh(profile())

        assertThat(api.lastThread).isNotEqualTo(caller)
    }

    private fun repository(enabled: Boolean, clock: Clock): WeatherRepository = WeatherRepository(
        api = api,
        dao = database.weatherSnapshotDao(),
        settings = WeatherSettings { enabled },
        clock = clock,
    )

    private fun profile(
        city: String? = "Natal",
        latitude: Double? = -5.79,
        longitude: Double? = -35.21,
        timezone: String = "America/Fortaleza",
        preferredTrainingTimeMinutes: Int? = 18 * 60,
    ) = AthleteProfile(
        id = "athlete-1",
        birthDate = LocalDate.of(1990, 1, 1),
        sex = Sex.MALE,
        timezone = timezone,
        city = city,
        latitude = latitude,
        longitude = longitude,
        preferredTrainingTimeMinutes = preferredTrainingTimeMinutes,
    )

    private fun hours(
        fetchedAt: Instant,
        locationKey: String = "-5.79,-35.21",
        timezone: String = "America/Fortaleza",
        temperatureC: Double = 30.0,
    ): List<WeatherSnapshot> = listOf(
        snapshot(Instant.parse("2027-01-15T20:00:00Z"), fetchedAt, locationKey, timezone, temperatureC),
        snapshot(Instant.parse("2027-01-15T21:00:00Z"), fetchedAt, locationKey, timezone, temperatureC),
        snapshot(Instant.parse("2027-01-15T22:00:00Z"), fetchedAt, locationKey, timezone, temperatureC),
    )

    private fun snapshot(
        validAt: Instant,
        fetchedAt: Instant,
        locationKey: String = "-5.79,-35.21",
        timezone: String = "America/Fortaleza",
        temperatureC: Double? = 30.0,
    ) = WeatherSnapshot(
        locationKey = locationKey,
        validAtEpochSec = validAt.epochSecond,
        fetchedAtEpochSec = fetchedAt.epochSecond,
        temperatureC = temperatureC,
        dewPointC = 22.0,
        apparentTemperatureC = 34.0,
        relativeHumidityPct = 70.0,
        precipitationProbabilityPct = 10.0,
        weatherCode = 1,
        windSpeedKph = 12.0,
        source = WeatherSource.OPEN_METEO,
        timezone = timezone,
    )

    private suspend fun seed(hours: List<WeatherSnapshot>) {
        database.weatherSnapshotDao().replace(hours.map { it.toEntity() })
    }

    private fun available(result: WeatherResult): WeatherResult.Available {
        assertThat(result).isInstanceOf(WeatherResult.Available::class.java)
        return result as WeatherResult.Available
    }

    private class FakeWeatherApi : WeatherApi {
        var result: WeatherFetchResult = WeatherFetchResult.Unavailable
        var error: Exception? = null
        var calls = 0
            private set
        var lastRequest: WeatherRequest? = null
            private set
        var lastThread: String? = null
            private set

        override suspend fun forecast(request: WeatherRequest): WeatherFetchResult {
            calls += 1
            lastRequest = request
            lastThread = Thread.currentThread().name
            error?.let { throw it }
            return result
        }
    }

    private class MutableClock(var current: Instant) : Clock() {
        override fun getZone(): ZoneId = ZoneOffset.UTC

        override fun withZone(zone: ZoneId?): Clock = this

        override fun instant(): Instant = current
    }
}
