package com.meucoach.app.smoke

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.meucoach.core.data.db.MeuCoachDatabase
import com.meucoach.core.data.health.HealthSyncStore
import com.meucoach.core.data.repository.ActivityRepository
import com.meucoach.core.data.repository.ProfileRepository
import com.meucoach.core.data.repository.SaveActivityResult
import com.meucoach.core.data.repository.UserDataRepository
import com.meucoach.core.model.ActivitySource
import com.meucoach.core.model.AthleteProfile
import com.meucoach.core.model.ImportedActivity
import com.meucoach.core.model.Pace
import com.meucoach.core.model.Sex
import com.meucoach.core.model.Sport
import kotlinx.coroutines.runBlocking
import org.assertj.core.api.Assertions.assertThat
import org.json.JSONObject
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

/**
 * T-09 smoke on the real SQLite/Room runtime (the JVM suite runs the same
 * repositories over Robolectric's shadow SQLite): save a profile and an
 * imported run, export them, then delete everything and export again.
 */
@RunWith(AndroidJUnit4::class)
class RealRoomExportTest {
    private lateinit var database: MeuCoachDatabase
    private lateinit var profiles: ProfileRepository
    private lateinit var activities: ActivityRepository
    private lateinit var userData: UserDataRepository
    private val clock: Clock = Clock.fixed(Instant.parse("2026-11-03T12:00:00Z"), ZoneOffset.UTC)

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, MeuCoachDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        profiles = ProfileRepository(database, clock)
        activities = ActivityRepository(
            database = database,
            clock = clock,
            zoneId = ZoneId.of("America/Sao_Paulo"),
            idGenerator = { "smoke-activity-1" },
        )
        userData = UserDataRepository(
            database,
            HealthSyncStore(context, prefsName = "smoke-${System.nanoTime()}"),
            clock,
        )
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun saveExportDeleteRoundTripOnRealRoom(): Unit = runBlocking {
        profiles.saveProfile(
            AthleteProfile(
                id = "athlete-1",
                birthDate = LocalDate.of(1988, 1, 1),
                sex = Sex.MALE,
                timezone = "America/Sao_Paulo",
                city = "Natal",
            ),
        )
        val saved = activities.saveImportedActivity(
            ImportedActivity(
                source = ActivitySource.FIT,
                sport = Sport.RUNNING,
                startTime = Instant.parse("2026-11-02T10:00:00Z"),
                durationSec = 1_800,
                distanceM = 5_000.0,
                averagePace = Pace.fromSecondsPerKm(360),
            ),
        )
        assertThat(saved).isEqualTo(SaveActivityResult.Saved("smoke-activity-1"))

        val exported = JSONObject(userData.exportJson())
        assertThat(exported.getJSONArray("activities").length()).isEqualTo(1)
        assertThat(exported.getJSONObject("profile").getString("id")).isEqualTo("athlete-1")

        userData.deleteAllData()

        val afterDelete = JSONObject(userData.exportJson())
        assertThat(afterDelete.getJSONArray("activities").length()).isZero()
        assertThat(afterDelete.isNull("profile")).isTrue()
        assertThat(activities.listActivitySummaries()).isEmpty()
    }
}
