package com.meucoach.core.data.health

import android.content.Context
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.DistanceRecord
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.HeartRateRecord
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
import kotlinx.coroutines.CancellationException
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
    fun `without the exercise permission it does not read sessions`(): Unit = runBlocking {
        profiles.saveProfile(profile())
        val source = FakeExerciseSource(
            candidates = listOf(candidate()),
            granted = FakeExerciseSource.DEFAULT_GRANTED - FakeExerciseSource.EXERCISE_PERMISSION,
        )

        val result = service(source).sync()

        assertThat(result.imported).isZero()
        assertThat(result.missingPermissions).containsExactly(FakeExerciseSource.EXERCISE_PERMISSION)
        assertThat(source.reads).isZero()
        assertThat(activities.listActivitySummaries()).isEmpty()
        assertThat(store.lastExerciseSyncDate()).isNull()
    }

    @Test
    fun `missing heart-rate permission imports without advancing the watermark`(): Unit = runBlocking {
        profiles.saveProfile(profile())
        val source = FakeExerciseSource(
            candidates = listOf(candidate()),
            granted = FakeExerciseSource.DEFAULT_GRANTED - FakeExerciseSource.HEART_RATE_PERMISSION,
        )

        val result = service(source).sync()

        assertThat(result.imported).isEqualTo(1)
        assertThat(result.missingPermissions).containsExactly(FakeExerciseSource.HEART_RATE_PERMISSION)
        assertThat(activities.listActivitySummaries()).hasSize(1)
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
            granted = FakeExerciseSource.DEFAULT_GRANTED + FakeExerciseSource.HISTORY_PERMISSION,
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

    @Test
    fun `incremental sync ninety days out without history is clamped to thirty days`(): Unit = runBlocking {
        profiles.saveProfile(profile())
        store.markExerciseSynced(clock.instant(), today.minusDays(90))
        val source = FakeExerciseSource(candidates = listOf(candidate()))

        val result = service(source).sync()

        assertThat(result.historyGranted).isFalse()
        assertThat(result.from).isEqualTo(today.minusDays(29))
        assertThat(source.windows.first().first).isEqualTo(today.minusDays(29))
        assertThat(result.imported).isEqualTo(1)
        assertThat(store.lastExerciseSyncDate()).isEqualTo(today)
    }

    @Test
    fun `a session arriving three days late falls inside the overlap window`(): Unit = runBlocking {
        profiles.saveProfile(profile())
        store.markExerciseSynced(clock.instant(), today.minusDays(1))
        val late = candidate(start = today.minusDays(3).atTime(10, 0).toInstant(ZoneOffset.UTC))
        val source = FakeExerciseSource(candidates = listOf(late))

        val result = service(source).sync()

        assertThat(result.from).isEqualTo(today.minusDays(8))
        assertThat(result.imported).isEqualTo(1)
    }

    @Test
    fun `epoch rotation after the first chunk does not rewrite the watermark`(): Unit = runBlocking {
        profiles.saveProfile(profile())
        var sourceRef: FakeExerciseSource? = null
        val source = FakeExerciseSource(
            candidates = listOf(
                candidate(start = today.minusDays(350).atTime(10, 0).toInstant(ZoneOffset.UTC)),
            ),
            granted = FakeExerciseSource.DEFAULT_GRANTED + FakeExerciseSource.HISTORY_PERMISSION,
            onRead = { if (sourceRef?.reads == 2) epochStore.rotate() },
        )
        sourceRef = source

        val result = service(source, epochStore = epochStore).sync()

        assertThat(result.cancelledByReset).isTrue()
        assertThat(store.lastExerciseSyncDate()).isNull()
    }

    @Test
    fun `cancellation during a chunk read propagates instead of completing the chunk`(): Unit = runBlocking {
        profiles.saveProfile(profile())
        val source = FakeExerciseSource(candidates = listOf(candidate())).apply {
            failOnReadCall = 1
            readFailure = CancellationException("cancelled")
        }

        var caught: CancellationException? = null
        try {
            service(source).sync()
        } catch (cancellation: CancellationException) {
            caught = cancellation
        }

        assertThat(caught?.message).isEqualTo("cancelled")
        assertThat(store.lastExerciseSyncDate()).isNull()
        assertThat(activities.listActivitySummaries()).isEmpty()
    }

    @Test
    fun `a failed chunk keeps the watermark of the chunks completed before it`(): Unit = runBlocking {
        profiles.saveProfile(profile())
        val firstChunkRun = candidate(start = today.minusDays(350).atTime(10, 0).toInstant(ZoneOffset.UTC))
        val source = FakeExerciseSource(
            candidates = listOf(firstChunkRun),
            granted = FakeExerciseSource.DEFAULT_GRANTED + FakeExerciseSource.HISTORY_PERMISSION,
        ).apply {
            failOnReadCall = 2
            readFailure = IllegalStateException("boom")
        }

        val result = service(source).sync()

        assertThat(result.error).contains("Não foi possível ler as corridas")
        assertThat(result.imported).isEqualTo(1)
        assertThat(activities.listActivitySummaries()).hasSize(1)
        assertThat(store.lastExerciseSyncDate()).isEqualTo(today.minusDays(335))
    }

    @Test
    fun `non-running sessions do not consume the per-sync cap`(): Unit = runBlocking {
        profiles.saveProfile(profile())
        val walkingStart = Instant.parse("2026-10-29T06:00:00Z")
        val walkers = List(1_001) { index ->
            candidate(
                start = walkingStart.plusSeconds(index.toLong()),
                type = ExerciseSessionRecord.EXERCISE_TYPE_WALKING,
            )
        }
        val source = FakeExerciseSource(candidates = walkers + candidate())

        val result = service(source).sync()

        assertThat(result.skippedNonRunning).isEqualTo(1_001)
        assertThat(result.imported).isEqualTo(1)
        assertThat(result.error).isNull()
        assertThat(activities.listActivitySummaries()).hasSize(1)
        assertThat(store.lastExerciseSyncDate()).isEqualTo(today)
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

    private fun candidate(
        start: Instant = Instant.parse("2026-10-29T10:00:00Z"),
        type: Int = ExerciseSessionRecord.EXERCISE_TYPE_RUNNING,
    ) = HealthExerciseCandidate(
        session = ExerciseSessionRecord(
            startTime = start,
            startZoneOffset = ZoneOffset.UTC,
            endTime = start.plusSeconds(1_800),
            endZoneOffset = ZoneOffset.UTC,
            metadata = Metadata.manualEntryWithId("session-1"),
            exerciseType = type,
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
        var failOnReadCall: Int = -1
        var readFailure: Throwable = IllegalStateException("read failed")

        override val requiredPermissions: Set<String> = setOf(
            EXERCISE_PERMISSION,
            DISTANCE_PERMISSION,
            HEART_RATE_PERMISSION,
        )
        override val historyPermission: String = HISTORY_PERMISSION

        override suspend fun status(): HealthConnectStatus = HealthConnectStatus.AVAILABLE

        override suspend fun grantedPermissions(): Set<String> = granted

        override suspend fun read(from: LocalDate, to: LocalDate, zoneId: ZoneId): List<HealthExerciseCandidate> {
            reads++
            windows += from to to
            if (reads == failOnReadCall) throw readFailure
            onRead()
            return candidates.filter { candidate ->
                val day = candidate.session.startTime.atZone(zoneId).toLocalDate()
                !day.isBefore(from) && !day.isAfter(to)
            }
        }

        companion object {
            val EXERCISE_PERMISSION: String =
                HealthPermission.getReadPermission(ExerciseSessionRecord::class)
            val DISTANCE_PERMISSION: String =
                HealthPermission.getReadPermission(DistanceRecord::class)
            val HEART_RATE_PERMISSION: String =
                HealthPermission.getReadPermission(HeartRateRecord::class)
            val HISTORY_PERMISSION: String = HealthPermission.PERMISSION_READ_HEALTH_DATA_HISTORY
            val DEFAULT_GRANTED: Set<String> = setOf(
                EXERCISE_PERMISSION,
                DISTANCE_PERMISSION,
                HEART_RATE_PERMISSION,
            )
        }
    }
}
