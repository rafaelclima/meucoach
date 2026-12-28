package com.meucoach.core.data.health

import android.content.Context
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.metadata.Metadata
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.meucoach.core.data.db.MeuCoachDatabase
import com.meucoach.core.data.epoch.DataEpochStore
import com.meucoach.core.data.epoch.DataWriteMutex
import com.meucoach.core.data.repository.ActivityRepository
import com.meucoach.core.data.repository.ProfileRepository
import com.meucoach.core.model.AthleteProfile
import com.meucoach.core.model.Sex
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

/**
 * ADR 0105: the exercise sync service mirrors the daily sync's guards
 * (profile, epoch, permissions, own watermark) with a fake source.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class HealthConnectExerciseSyncServiceTest {
    private lateinit var database: MeuCoachDatabase
    private lateinit var profiles: ProfileRepository
    private lateinit var activities: ActivityRepository
    private lateinit var store: HealthSyncStore
    private lateinit var epochStore: DataEpochStore
    private val clock: Clock = Clock.fixed(Instant.parse("2026-10-30T12:00:00Z"), ZoneOffset.UTC)
    private val today: LocalDate = LocalDate.of(2026, 10, 30)

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database =
            Room
                .inMemoryDatabaseBuilder(context, MeuCoachDatabase::class.java)
                .allowMainThreadQueries()
                .build()
        profiles = ProfileRepository(database, clock)
        activities = ActivityRepository(database = database, clock = clock, zoneId = ZoneOffset.UTC)
        store = HealthSyncStore(context, prefsName = "health-exercise-${System.nanoTime()}")
        epochStore = DataEpochStore(context, clock, prefsName = "health-exercise-epoch-${System.nanoTime()}")
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun `does not read or write without a profile`(): Unit = runBlocking {
        val source = FakeExerciseSource(candidates = listOf(candidate()))

        val result = service(source).sync()

        assertThat(result.skipped).isTrue()
        assertThat(source.reads).isZero()
        assertThat(activities.listActivitySummaries()).isEmpty()
        assertThat(store.lastExerciseSyncDate()).isNull()
    }

    @Test
    fun `missing permissions neither read nor mark the watermark`(): Unit = runBlocking {
        profiles.saveProfile(profile())
        val source = FakeExerciseSource(candidates = listOf(candidate()), granted = emptySet())

        val result = service(source).sync()

        assertThat(result.missingPermissions).isEqualTo(source.requiredPermissions)
        assertThat(source.reads).isZero()
        assertThat(activities.listActivitySummaries()).isEmpty()
        assertThat(store.lastExerciseSyncDate()).isNull()
    }

    @Test
    fun `first sync without history reads thirty days and saves the session`(): Unit = runBlocking {
        profiles.saveProfile(profile())
        val source = FakeExerciseSource(candidates = listOf(candidate()))

        val result = service(source).sync()

        assertThat(result.imported).isEqualTo(1)
        assertThat(result.from).isEqualTo(today.minusDays(29))
        assertThat(result.historyGranted).isFalse()
        assertThat(store.lastExerciseSyncDate()).isEqualTo(today)
        val summaries = activities.listActivitySummaries()
        assertThat(summaries).hasSize(1)
        assertThat(summaries.single().source).isEqualTo(com.meucoach.core.model.ActivitySource.HEALTH_CONNECT)
    }

    @Test
    fun `first sync with history reads a full year in chunks`(): Unit = runBlocking {
        profiles.saveProfile(profile())
        val old = candidate(start = today.minusDays(100).atTime(10, 0).toInstant(ZoneOffset.UTC))
        val source = FakeExerciseSource(
            candidates = listOf(old),
            granted = FakeExerciseSource.DEFAULT_GRANTED + "history",
        )

        val result = service(source).sync()

        assertThat(result.imported).isEqualTo(1)
        assertThat(result.from).isEqualTo(today.minusDays(364))
        assertThat(result.historyGranted).isTrue()
        assertThat(activities.listActivitySummaries()).hasSize(1)
    }

    @Test
    fun `resyncing the same session is a duplicate, not a second activity`(): Unit = runBlocking {
        profiles.saveProfile(profile())
        val source = FakeExerciseSource(candidates = listOf(candidate()))
        val sync = service(source)

        val first = sync.sync()
        val second = sync.sync()

        assertThat(first.imported).isEqualTo(1)
        assertThat(second.imported).isZero()
        assertThat(second.duplicated).isEqualTo(1)
        assertThat(activities.listActivitySummaries()).hasSize(1)
    }

    @Test
    fun `discards the read when the epoch changes during sync`(): Unit = runBlocking {
        profiles.saveProfile(profile())
        val source = FakeExerciseSource(
            candidates = listOf(candidate()),
            onRead = { epochStore.rotate() },
        )

        val result = service(source, epochStore = epochStore).sync()

        assertThat(result.cancelledByReset).isTrue()
        assertThat(activities.listActivitySummaries()).isEmpty()
        assertThat(store.lastExerciseSyncDate()).isNull()
    }

    private fun service(source: HealthExerciseSource, epochStore: DataEpochStore? = null) =
        HealthConnectExerciseSyncService(
            source = source,
            activityRepository = activities,
            profileRepository = profiles,
            syncStore = store,
            clock = clock,
            epochStore = epochStore,
            writeMutex = DataWriteMutex(),
        )

    private fun profile() = AthleteProfile(
        id = "athlete-1",
        birthDate = LocalDate.of(1988, 1, 1),
        sex = Sex.MALE,
        timezone = "UTC",
    )

    private fun candidate(start: Instant = Instant.parse("2026-10-29T10:00:00Z")) = HealthExerciseCandidate(
        session = ExerciseSessionRecord(
            startTime = start,
            startZoneOffset = ZoneOffset.UTC,
            endTime = start.plusSeconds(1_800),
            endZoneOffset = ZoneOffset.UTC,
            metadata = Metadata.manualEntryWithId("session-1"),
            exerciseType = ExerciseSessionRecord.EXERCISE_TYPE_RUNNING,
        ),
        distanceM = 5_000.0,
        averageHeartRate = 150,
        maxHeartRate = 170,
        calories = 320,
    )

    private class FakeExerciseSource(
        var candidates: List<HealthExerciseCandidate> = emptyList(),
        var granted: Set<String> = DEFAULT_GRANTED,
        private val onRead: () -> Unit = {},
    ) : HealthExerciseSource {
        var reads: Int = 0
        var windows: MutableList<Pair<LocalDate, LocalDate>> = mutableListOf()

        override val requiredPermissions: Set<String> = setOf("exercise", "distance", "heart-rate")
        override val historyPermission: String = "history"

        override suspend fun status(): HealthConnectStatus = HealthConnectStatus.AVAILABLE

        override suspend fun grantedPermissions(): Set<String> = granted

        override suspend fun read(from: LocalDate, to: LocalDate, zoneId: ZoneId): List<HealthExerciseCandidate> {
            reads++
            windows += from to to
            onRead()
            return candidates.filter { candidate ->
                val day = candidate.session.startTime.atZone(zoneId).toLocalDate()
                !day.isBefore(from) && !day.isAfter(to)
            }
        }

        companion object {
            val DEFAULT_GRANTED: Set<String> = setOf("exercise", "distance", "heart-rate")
        }
    }
}
