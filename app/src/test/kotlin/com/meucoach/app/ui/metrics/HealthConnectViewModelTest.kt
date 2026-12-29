package com.meucoach.app.ui.metrics

import android.content.Context
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.metadata.Metadata
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.meucoach.app.firstrun.FirstActionType
import com.meucoach.app.firstrun.FirstRunMetricsStore
import com.meucoach.app.firstrun.FirstRunTipIds
import com.meucoach.app.firstrun.FirstRunTipStore
import com.meucoach.app.health.HealthSyncCoordinator
import com.meucoach.app.time.FakeTimeProvider
import com.meucoach.core.data.db.MeuCoachDatabase
import com.meucoach.core.data.health.HealthConnectExerciseSyncService
import com.meucoach.core.data.health.HealthConnectReadResult
import com.meucoach.core.data.health.HealthConnectStatus
import com.meucoach.core.data.health.HealthDailySource
import com.meucoach.core.data.health.HealthExerciseCandidate
import com.meucoach.core.data.health.HealthExerciseSource
import com.meucoach.core.data.health.HealthSyncService
import com.meucoach.core.data.health.HealthSyncStore
import com.meucoach.core.data.repository.ActivityRepository
import com.meucoach.core.data.repository.DailyMetricsRepository
import com.meucoach.core.data.repository.ProfileRepository
import com.meucoach.core.model.AthleteProfile
import com.meucoach.core.model.DailyMetrics
import com.meucoach.core.model.DailyMetricsSource
import com.meucoach.core.model.Sex
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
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

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class HealthConnectViewModelTest {
    private val dispatcher = UnconfinedTestDispatcher()
    private lateinit var database: MeuCoachDatabase
    private lateinit var metrics: DailyMetricsRepository
    private lateinit var profiles: ProfileRepository
    private lateinit var syncStore: HealthSyncStore
    private lateinit var firstRunMetrics: FirstRunMetricsStore
    private lateinit var firstRunTips: FirstRunTipStore

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        val context = ApplicationProvider.getApplicationContext<Context>()
        database =
            Room
                .inMemoryDatabaseBuilder(context, MeuCoachDatabase::class.java)
                .allowMainThreadQueries()
                .build()
        val clock = Clock.fixed(Instant.parse("2026-10-30T12:00:00Z"), ZoneOffset.UTC)
        metrics = DailyMetricsRepository(database, clock)
        profiles = ProfileRepository(database, clock)
        runBlocking {
            profiles.saveProfile(
                AthleteProfile(
                    id = "athlete-1",
                    birthDate = LocalDate.of(1988, 1, 1),
                    sex = Sex.MALE,
                    timezone = "UTC",
                ),
            )
        }
        syncStore = HealthSyncStore(context, prefsName = "health-view-model-${System.nanoTime()}")
        firstRunMetrics = FirstRunMetricsStore(
            context = context,
            clock = clock,
            prefsName = "health-metrics-${System.nanoTime()}",
        )
        firstRunTips = FirstRunTipStore(context, prefsName = "health-tips-${System.nanoTime()}")
    }

    @After
    fun tearDown() {
        database.close()
        Dispatchers.resetMain()
    }

    @Test
    fun `reports missing permissions after refresh`(): Unit = runBlocking {
        val source = FakeSource(granted = emptySet())
        val state = HealthConnectViewModel(
            source,
            coordinator(source),
            syncStore,
            FakeTimeProvider(),
            firstRunMetrics,
            exerciseSource = FakeExerciseSource(),
            exerciseSyncService = exerciseSyncService(FakeExerciseSource()),
        ).uiState.first {
            !it.isLoading
        }

        assertThat(state.status).isEqualTo(HealthConnectStatus.AVAILABLE)
        assertThat(state.hasPermissions).isFalse()
        assertThat(state.missingPermissions).containsExactly("sleep", "hr")
    }

    @Test
    fun `lastSyncedAt comes from the coordinator state seeded by the store`(): Unit = runBlocking {
        val syncedAt = Instant.parse("2026-10-30T08:00:00Z")
        syncStore.markSynced(syncedAt, LocalDate.of(2026, 10, 30))
        val source = FakeSource(granted = emptySet())
        val state = HealthConnectViewModel(
            source,
            coordinator(source),
            syncStore,
            FakeTimeProvider(),
            firstRunMetrics,
            exerciseSource = FakeExerciseSource(),
            exerciseSyncService = exerciseSyncService(FakeExerciseSource()),
        ).uiState.first { !it.isLoading }

        assertThat(state.lastSyncedAt).isEqualTo(syncedAt)
    }

    @Test
    fun `records the first action when permissions become complete`(): Unit = runBlocking {
        val source = FakeSource(granted = emptySet())
        val viewModel = HealthConnectViewModel(
            source,
            coordinator(source),
            syncStore,
            FakeTimeProvider(),
            firstRunMetrics,
            firstRunTips = firstRunTips,
            exerciseSource = FakeExerciseSource(),
            exerciseSyncService = exerciseSyncService(FakeExerciseSource()),
        )
        viewModel.uiState.first { !it.isLoading }
        assertThat(firstRunMetrics.toJson().isNull(FirstRunMetricsStore.KEY_FIRST_ACTION_TYPE)).isTrue()
        assertThat(firstRunTips.isPending(FirstRunTipIds.HEALTH_CONNECTED)).isFalse()

        source.granted = setOf("sleep", "hr")
        viewModel.onPermissionsResult()
        val state = withTimeout(5_000) { viewModel.uiState.first { it.hasPermissions } }
        assertThat(firstRunTips.isDue(FirstRunTipIds.HEALTH_CONNECTED)).isTrue()
        assertThat(state.showConnectedTip).isTrue()

        val json = firstRunMetrics.toJson()
        assertThat(json.getString(FirstRunMetricsStore.KEY_FIRST_ACTION_TYPE))
            .isEqualTo(FirstActionType.HEALTH.name)
        assertThat(json.getString(FirstRunMetricsStore.KEY_FIRST_ACTION_AT)).isNotBlank()
    }

    @Test
    fun `opening the screen with complete permissions is not a first action`(): Unit = runBlocking {
        val source = FakeSource(granted = setOf("sleep", "hr"))
        val viewModel =
            HealthConnectViewModel(
                source,
                coordinator(source),
                syncStore,
                FakeTimeProvider(),
                firstRunMetrics,
                exerciseSource = FakeExerciseSource(),
                exerciseSyncService = exerciseSyncService(FakeExerciseSource()),
            )
        viewModel.uiState.first { !it.isLoading }

        assertThat(firstRunMetrics.toJson().isNull(FirstRunMetricsStore.KEY_FIRST_ACTION_TYPE)).isTrue()
    }

    @Test
    fun `a partial grant is not a first action`(): Unit = runBlocking {
        val source = FakeSource(granted = emptySet())
        val viewModel =
            HealthConnectViewModel(
                source,
                coordinator(source),
                syncStore,
                FakeTimeProvider(),
                firstRunMetrics,
                exerciseSource = FakeExerciseSource(),
                exerciseSyncService = exerciseSyncService(FakeExerciseSource()),
            )
        viewModel.uiState.first { !it.isLoading }

        source.granted = setOf("sleep")
        viewModel.onPermissionsResult()
        withTimeout(5_000) {
            viewModel.uiState.first { it.missingPermissions == setOf("hr") }
        }

        assertThat(firstRunMetrics.toJson().isNull(FirstRunMetricsStore.KEY_FIRST_ACTION_TYPE)).isTrue()
    }

    @Test
    fun `syncs and saves daily metrics`(): Unit = runBlocking {
        val source = FakeSource(
            result = HealthConnectReadResult(
                days = listOf(
                    metrics(LocalDate.now().minusDays(1)),
                    metrics(LocalDate.now()),
                ),
                missingPermissions = emptySet(),
            ),
        )
        val viewModel =
            HealthConnectViewModel(
                source,
                coordinator(source),
                syncStore,
                FakeTimeProvider(),
                firstRunMetrics,
                exerciseSource = FakeExerciseSource(),
                exerciseSyncService = exerciseSyncService(FakeExerciseSource()),
            )
        viewModel.uiState.first { !it.isLoading }

        viewModel.sync()
        withTimeout(5_000) { viewModel.uiState.first { !it.isSyncing && it.message != null } }

        assertThat(viewModel.uiState.value.importedDays).isEqualTo(2)
        assertThat(viewModel.uiState.value.message).contains("2 dias importados")
        assertThat(metrics.getAll()).hasSize(2)
    }

    @Test
    fun `explains implausible and fragmented sleep without raw values`(): Unit = runBlocking {
        val source = FakeSource(
            result = HealthConnectReadResult(
                days = listOf(metrics(LocalDate.now())),
                missingPermissions = emptySet(),
                suspectSleepNights = 1,
                fragmentedSleepNights = 2,
            ),
        )
        val viewModel =
            HealthConnectViewModel(
                source,
                coordinator(source),
                syncStore,
                FakeTimeProvider(),
                firstRunMetrics,
                exerciseSource = FakeExerciseSource(),
                exerciseSyncService = exerciseSyncService(FakeExerciseSource()),
            )
        viewModel.uiState.first { !it.isLoading }

        viewModel.sync()
        withTimeout(5_000) { viewModel.uiState.first { !it.isSyncing && it.message != null } }

        assertThat(viewModel.uiState.value.message)
            .contains("1 noite ignorada por dados implausíveis de sono")
            .contains("2 noites fragmentadas: usei o maior bloco")
            .doesNotContain("36")
    }

    @Test
    fun `does not sync without permissions`(): Unit = runBlocking {
        val source = FakeSource(
            granted = emptySet(),
            result = HealthConnectReadResult(
                days = emptyList(),
                missingPermissions = setOf("sleep", "hr"),
            ),
        )
        val viewModel =
            HealthConnectViewModel(
                source,
                coordinator(source),
                syncStore,
                FakeTimeProvider(),
                firstRunMetrics,
                exerciseSource = FakeExerciseSource(),
                exerciseSyncService = exerciseSyncService(FakeExerciseSource()),
            )
        viewModel.uiState.first { !it.isLoading }

        viewModel.sync()
        withTimeout(5_000) { viewModel.uiState.first { it.message != null } }

        assertThat(viewModel.uiState.value.message).contains("Autorize")
        assertThat(metrics.getAll()).isEmpty()
    }

    @Test
    fun `partial daily sync saves the days and names only the missing permission`(): Unit = runBlocking {
        val source = FakeSource(
            result = HealthConnectReadResult(
                days = listOf(
                    metrics(LocalDate.now().minusDays(2)),
                    metrics(LocalDate.now().minusDays(1)),
                    metrics(LocalDate.now()),
                ),
                missingPermissions = setOf("spo2"),
                suspectSleepNights = 1,
            ),
        )
        val viewModel =
            HealthConnectViewModel(
                source,
                coordinator(source),
                syncStore,
                FakeTimeProvider(),
                firstRunMetrics,
                exerciseSource = FakeExerciseSource(),
                exerciseSyncService = exerciseSyncService(FakeExerciseSource()),
            )
        viewModel.uiState.first { !it.isLoading }

        viewModel.sync()
        withTimeout(5_000) { viewModel.uiState.first { !it.isSyncing && it.message != null } }

        assertThat(viewModel.uiState.value.importedDays).isEqualTo(3)
        assertThat(viewModel.uiState.value.message).isEqualTo(
            "3 dias importados do Health Connect. Faltando permissão de: Oxigenação (SpO₂). " +
                "1 noite ignorada por dados implausíveis de sono.",
        )
        assertThat(metrics.getAll()).hasSize(3)
    }

    @Test
    fun `partial incremental daily sync uses the singular updated wording`(): Unit = runBlocking {
        syncStore.markSynced(Instant.now(), LocalDate.now().minusDays(1))
        val source = FakeSource(
            result = HealthConnectReadResult(
                days = listOf(metrics(LocalDate.now())),
                missingPermissions = setOf("spo2"),
            ),
        )
        val viewModel =
            HealthConnectViewModel(
                source,
                coordinator(source),
                syncStore,
                FakeTimeProvider(),
                firstRunMetrics,
                exerciseSource = FakeExerciseSource(),
                exerciseSyncService = exerciseSyncService(FakeExerciseSource()),
            )
        viewModel.uiState.first { !it.isLoading }

        viewModel.sync()
        withTimeout(5_000) { viewModel.uiState.first { !it.isSyncing && it.message != null } }

        assertThat(viewModel.uiState.value.message).isEqualTo(
            "1 dia atualizado do Health Connect. Faltando permissão de: Oxigenação (SpO₂).",
        )
        assertThat(metrics.getAll()).hasSize(1)
    }

    @Test
    fun `daily sync with nothing imported and missing permissions only asks for authorization`(): Unit = runBlocking {
        val source = FakeSource(
            result = HealthConnectReadResult(
                days = emptyList(),
                missingPermissions = setOf("spo2", "sleep"),
            ),
        )
        val viewModel =
            HealthConnectViewModel(
                source,
                coordinator(source),
                syncStore,
                FakeTimeProvider(),
                firstRunMetrics,
                exerciseSource = FakeExerciseSource(),
                exerciseSyncService = exerciseSyncService(FakeExerciseSource()),
            )
        viewModel.uiState.first { !it.isLoading }

        viewModel.sync()
        withTimeout(5_000) { viewModel.uiState.first { it.message != null } }

        assertThat(viewModel.uiState.value.message).isEqualTo(
            "Autorize a leitura de: Sono, Oxigenação (SpO₂).",
        )
        assertThat(metrics.getAll()).isEmpty()
    }

    @Test
    fun `reports an unavailable client`(): Unit = runBlocking {
        val source = FakeSource(status = HealthConnectStatus.UNAVAILABLE)
        val viewModel =
            HealthConnectViewModel(
                source,
                coordinator(source),
                syncStore,
                FakeTimeProvider(),
                firstRunMetrics,
                exerciseSource = FakeExerciseSource(),
                exerciseSyncService = exerciseSyncService(FakeExerciseSource()),
            )
        viewModel.uiState.first { !it.isLoading }

        viewModel.sync()
        withTimeout(5_000) { viewModel.uiState.first { it.message != null } }

        assertThat(viewModel.uiState.value.message).contains("indisponível")
    }

    @Test
    fun `reports a source error`(): Unit = runBlocking {
        val source = FakeSource(
            result = HealthConnectReadResult(
                days = emptyList(),
                missingPermissions = emptySet(),
                error = "Falha de leitura.",
            ),
        )
        val viewModel =
            HealthConnectViewModel(
                source,
                coordinator(source),
                syncStore,
                FakeTimeProvider(),
                firstRunMetrics,
                exerciseSource = FakeExerciseSource(),
                exerciseSyncService = exerciseSyncService(FakeExerciseSource()),
            )
        viewModel.uiState.first { !it.isLoading }

        viewModel.sync()
        withTimeout(5_000) { viewModel.uiState.first { it.message != null } }

        assertThat(viewModel.uiState.value.message).isEqualTo("Falha de leitura.")
    }

    @Test
    fun `a failing status check settles loading with a generic error`(): Unit = runBlocking {
        val source = FakeSource()
        source.statusFailure = IllegalStateException("boom-secret-payload")
        val viewModel = HealthConnectViewModel(
            source,
            coordinator(source),
            syncStore,
            FakeTimeProvider(),
            firstRunMetrics,
            exerciseSource = FakeExerciseSource(),
            exerciseSyncService = exerciseSyncService(FakeExerciseSource()),
        )

        val state = withTimeout(5_000) { viewModel.uiState.first { it.loadError != null } }

        assertThat(state.isLoading).isFalse()
        assertThat(state.loadError)
            .isEqualTo("Não foi possível verificar o acesso ao Health Connect.")
            .doesNotContain("boom-secret-payload")
    }

    @Test
    fun `cancellation during sync propagates instead of becoming a message`(): Unit = runBlocking {
        val source = FakeSource()
        source.readFailure = CancellationException("cancelled-secret")
        val viewModel = HealthConnectViewModel(
            source,
            coordinator(source),
            syncStore,
            FakeTimeProvider(),
            firstRunMetrics,
            exerciseSource = FakeExerciseSource(),
            exerciseSyncService = exerciseSyncService(FakeExerciseSource()),
        )
        viewModel.uiState.first { !it.isLoading }

        viewModel.sync()

        val settled = withTimeout(5_000) { viewModel.uiState.first { !it.isSyncing } }
        assertThat(settled.message).isNull()
        assertThat(settled.isSyncing).isFalse()
    }

    @Test
    fun `cancellation during exercise sync propagates and resets the syncing flag`(): Unit = runBlocking {
        val exerciseSource = FakeExerciseSource()
        exerciseSource.readFailure = CancellationException("cancelled-secret")
        val viewModel = HealthConnectViewModel(
            FakeSource(),
            coordinator(FakeSource()),
            syncStore,
            FakeTimeProvider(),
            firstRunMetrics,
            exerciseSource = exerciseSource,
            exerciseSyncService = exerciseSyncService(exerciseSource),
        )
        viewModel.uiState.first { !it.isLoading }

        viewModel.syncExercises()

        val settled = withTimeout(5_000) { viewModel.uiState.first { !it.isSyncingExercises } }
        assertThat(settled.isSyncingExercises).isFalse()
        assertThat(settled.exerciseMessage).isNull()
    }

    @Test
    fun `concurrent refreshes are serialized so a stale result cannot overwrite a newer one`(): Unit =
        runTest(StandardTestDispatcher()) {
            val gate = CompletableDeferred<Unit>()
            val source = FakeSource()
            source.firstStatusGate = gate
            val viewModel = HealthConnectViewModel(
                source,
                coordinator(source),
                syncStore,
                FakeTimeProvider(),
                firstRunMetrics,
                exerciseSource = FakeExerciseSource(),
                exerciseSyncService = exerciseSyncService(FakeExerciseSource()),
            )
            val state = async { viewModel.uiState.first { !it.isLoading } }

            testScheduler.runCurrent()
            assertThat(source.statusCalls).isEqualTo(1)

            viewModel.refresh()
            testScheduler.runCurrent()
            // The second refresh waits on the mutex; it has not read status yet.
            assertThat(source.statusCalls).isEqualTo(1)

            gate.complete(Unit)
            testScheduler.advanceUntilIdle()

            // First refresh settled UNAVAILABLE, then the queued refresh ran
            // and its AVAILABLE result is the one that remains.
            assertThat(state.await().status).isEqualTo(HealthConnectStatus.AVAILABLE)
            assertThat(source.statusCalls).isEqualTo(2)
        }

    private fun service(source: HealthDailySource) = HealthSyncService(
        source = source,
        metricsRepository = metrics,
        profileRepository = profiles,
        syncStore = syncStore,
    )

    private fun coordinator(source: HealthDailySource) = HealthSyncCoordinator(
        source = source,
        service = service(source),
        store = syncStore,
        scope = CoroutineScope(SupervisorJob() + dispatcher),
    )

    private fun metrics(date: LocalDate) = DailyMetrics(
        date = date,
        sleepDurationMin = 450,
        restingHeartRate = 58.0,
        hrvRmssdMs = 60.0,
        spo2Avg = 97.0,
        source = DailyMetricsSource.HEALTH_CONNECT,
    )

    private class FakeSource(
        var status: HealthConnectStatus = HealthConnectStatus.AVAILABLE,
        var granted: Set<String> = setOf("sleep", "hr"),
        var result: HealthConnectReadResult = HealthConnectReadResult(
            days = emptyList(),
            missingPermissions = emptySet(),
        ),
    ) : HealthDailySource {
        var statusFailure: Exception? = null
        var readFailure: Exception? = null
        var statusCalls: Int = 0
        var firstStatusGate: CompletableDeferred<Unit>? = null

        override val requiredPermissions: Set<String> = setOf("sleep", "hr")

        override suspend fun status(): HealthConnectStatus {
            statusFailure?.let { throw it }
            val call = statusCalls++
            val gate = firstStatusGate
            if (gate != null && call == 0) {
                gate.await()
                return HealthConnectStatus.UNAVAILABLE
            }
            return status
        }

        override suspend fun grantedPermissions(): Set<String> = granted

        override suspend fun read(from: LocalDate, to: LocalDate, zoneId: ZoneId): HealthConnectReadResult {
            readFailure?.let { throw it }
            return result
        }
    }

    // ADR 0105: exercise import state and sync through the Saúde view model.

    @Test
    fun `enabling exercise import persists the toggle and syncs granted runs`(): Unit = runBlocking {
        val exerciseSource = FakeExerciseSource(candidates = listOf(exerciseCandidate()))
        val viewModel = HealthConnectViewModel(
            FakeSource(),
            coordinator(FakeSource()),
            syncStore,
            FakeTimeProvider(),
            firstRunMetrics,
            exerciseSource = exerciseSource,
            exerciseSyncService = exerciseSyncService(exerciseSource),
        )
        viewModel.uiState.first { !it.isLoading }

        viewModel.setExerciseImportEnabled(true)
        val state = withTimeout(5_000) { viewModel.uiState.first { it.exerciseMessage != null } }

        assertThat(syncStore.exerciseImportEnabled()).isTrue()
        assertThat(state.exerciseImportEnabled).isTrue()
        assertThat(state.exercisePermissionsGranted).isTrue()
        assertThat(state.exerciseMessage).contains("1 corrida importada")
        assertThat(ActivityRepository(database, clock = fixedClock()).listActivitySummaries()).hasSize(1)
    }

    @Test
    fun `exercise sync without grants asks for the run permissions`(): Unit = runBlocking {
        val exerciseSource = FakeExerciseSource(granted = emptySet())
        val viewModel = HealthConnectViewModel(
            FakeSource(),
            coordinator(FakeSource()),
            syncStore,
            FakeTimeProvider(),
            firstRunMetrics,
            exerciseSource = exerciseSource,
            exerciseSyncService = exerciseSyncService(exerciseSource),
        )
        viewModel.uiState.first { !it.isLoading }

        viewModel.syncExercises()
        val state = withTimeout(5_000) { viewModel.uiState.first { it.exerciseMessage != null } }

        assertThat(state.exercisePermissionsGranted).isFalse()
        assertThat(state.exerciseMessage).contains("Autorize a leitura de corridas")
    }

    @Test
    fun `partial exercise sync imports the runs and names the missing permission`(): Unit = runBlocking {
        val exerciseSource = FakeExerciseSource(
            granted = setOf("exercise", "distance"),
            candidates = listOf(
                exerciseCandidate(),
                exerciseCandidate(id = "session-2", start = Instant.parse("2026-10-30T10:00:00Z")),
            ),
        )
        val viewModel = HealthConnectViewModel(
            FakeSource(),
            coordinator(FakeSource()),
            syncStore,
            FakeTimeProvider(),
            firstRunMetrics,
            exerciseSource = exerciseSource,
            exerciseSyncService = exerciseSyncService(exerciseSource),
        )
        viewModel.uiState.first { !it.isLoading }

        viewModel.syncExercises()
        val state = withTimeout(5_000) { viewModel.uiState.first { it.exerciseMessage != null } }

        assertThat(state.exerciseMessage).isEqualTo(
            "2 corridas importadas do Health Connect. Faltando permissão de: FC das corridas.",
        )
        assertThat(ActivityRepository(database, clock = fixedClock()).listActivitySummaries()).hasSize(2)
    }

    @Test
    fun `partial exercise sync with one run uses the singular wording`(): Unit = runBlocking {
        val exerciseSource = FakeExerciseSource(
            granted = setOf("exercise", "distance"),
            candidates = listOf(exerciseCandidate()),
        )
        val viewModel = HealthConnectViewModel(
            FakeSource(),
            coordinator(FakeSource()),
            syncStore,
            FakeTimeProvider(),
            firstRunMetrics,
            exerciseSource = exerciseSource,
            exerciseSyncService = exerciseSyncService(exerciseSource),
        )
        viewModel.uiState.first { !it.isLoading }

        viewModel.syncExercises()
        val state = withTimeout(5_000) { viewModel.uiState.first { it.exerciseMessage != null } }

        assertThat(state.exerciseMessage).isEqualTo(
            "1 corrida importada do Health Connect. Faltando permissão de: FC das corridas.",
        )
        assertThat(ActivityRepository(database, clock = fixedClock()).listActivitySummaries()).hasSize(1)
    }

    private fun fixedClock(): Clock = Clock.fixed(Instant.parse("2026-10-30T12:00:00Z"), ZoneOffset.UTC)

    private fun exerciseSyncService(exerciseSource: HealthExerciseSource) = HealthConnectExerciseSyncService(
        source = exerciseSource,
        activityRepository = ActivityRepository(database, clock = fixedClock()),
        profileRepository = profiles,
        syncStore = syncStore,
        clock = fixedClock(),
    )

    private fun exerciseCandidate(id: String = "session-1", start: Instant = Instant.parse("2026-10-29T10:00:00Z")) =
        HealthExerciseCandidate(
            session = ExerciseSessionRecord(
                startTime = start,
                startZoneOffset = ZoneOffset.UTC,
                endTime = start.plusSeconds(30 * 60),
                endZoneOffset = ZoneOffset.UTC,
                metadata = Metadata.manualEntryWithId(id),
                exerciseType = ExerciseSessionRecord.EXERCISE_TYPE_RUNNING,
            ),
            distanceM = 5_000.0,
            averageHeartRate = 150,
            maxHeartRate = 170,
            calories = 320,
        )

    private class FakeExerciseSource(
        var granted: Set<String> = DEFAULT_GRANTED,
        var candidates: List<HealthExerciseCandidate> = emptyList(),
    ) : HealthExerciseSource {
        var readFailure: Exception? = null

        override val requiredPermissions: Set<String> = DEFAULT_GRANTED
        override val historyPermission: String = "history"

        override suspend fun status(): HealthConnectStatus = HealthConnectStatus.AVAILABLE

        override suspend fun grantedPermissions(): Set<String> = granted

        override suspend fun read(from: LocalDate, to: LocalDate, zoneId: ZoneId): List<HealthExerciseCandidate> {
            readFailure?.let { throw it }
            return candidates
        }

        companion object {
            val DEFAULT_GRANTED: Set<String> = setOf("exercise", "distance", "heart-rate")
        }
    }
}
