package com.meucoach.core.data.db.dao

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.meucoach.core.data.db.MeuCoachDatabase
import com.meucoach.core.data.db.entity.WeatherSnapshotEntity
import kotlinx.coroutines.runBlocking
import org.assertj.core.api.Assertions.assertThat
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class WeatherSnapshotDaoTest {
    private lateinit var database: MeuCoachDatabase

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database =
            Room
                .inMemoryDatabaseBuilder(context, MeuCoachDatabase::class.java)
                .allowMainThreadQueries()
                .build()
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun `stores and filters hourly weather by location and time`(): Unit = runBlocking {
        val dao = database.weatherSnapshotDao()
        dao.replace(
            listOf(
                snapshot("natal", validAt = 1_000, fetchedAt = 100, temperatureC = 30.0),
                snapshot("natal", validAt = 2_000, fetchedAt = 100, temperatureC = 31.0),
                snapshot("recife", validAt = 1_000, fetchedAt = 100, temperatureC = 29.0),
            ),
        )

        assertThat(dao.range("natal", 1_000, 2_000)).hasSize(2)
        assertThat(dao.range("natal", 1_500, 2_000).single().temperatureC).isEqualTo(31.0)
        assertThat(dao.get("natal", 1_000)?.temperatureC).isEqualTo(30.0)
        assertThat(dao.get("natal", 9_999)).isNull()
        assertThat(dao.getAll()).hasSize(3)
    }

    @Test
    fun `prunes old snapshots and clears all`(): Unit = runBlocking {
        val dao = database.weatherSnapshotDao()
        dao.replace(
            listOf(
                snapshot("natal", validAt = 1_000, fetchedAt = 100, temperatureC = 30.0),
                snapshot("natal", validAt = 2_000, fetchedAt = 2_000, temperatureC = 31.0),
            ),
        )

        assertThat(dao.pruneBefore(1_000)).isEqualTo(1)
        assertThat(dao.getAll().single().validAtEpochSec).isEqualTo(2_000)
        assertThat(dao.deleteAll()).isEqualTo(1)
        assertThat(dao.getAll()).isEmpty()
    }

    private fun snapshot(locationKey: String, validAt: Long, fetchedAt: Long, temperatureC: Double) =
        WeatherSnapshotEntity(
            locationKey = locationKey,
            validAtEpochSec = validAt,
            fetchedAtEpochSec = fetchedAt,
            temperatureC = temperatureC,
            dewPointC = 20.0,
            apparentTemperatureC = null,
            relativeHumidityPct = null,
            precipitationProbabilityPct = null,
            weatherCode = null,
            windSpeedKph = null,
            source = "OPEN_METEO",
            timezone = "America/Fortaleza",
        )
}
