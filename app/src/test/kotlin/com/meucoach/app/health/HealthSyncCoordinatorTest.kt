package com.meucoach.app.health

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.meucoach.core.data.db.MeuCoachDatabase
import com.meucoach.core.data.epoch.DataEpochStore
import com.meucoach.core.data.epoch.DataWriteMutex
import com.meucoach.core.data.health.HealthConnectReadResult
import com.meucoach.core.data.health.HealthConnectStatus
import com.meucoach.core.data.health.HealthDailySource
import com.meucoach.core.data.health.HealthSyncService
import com.meucoach.core.data.health.HealthSyncStore
import com.meucoach.core.data.repository.DailyMetricsRepository
import com.meucoach.core.data.repository.ProfileRepository
import com.meucoach.core.model.AthleteProfile
import com.meucoach.core.model.DailyMetrics
import com.meucoach.core.model.DailyMetricsSource
import com.meucoach.core.model.Sex
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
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
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class HealthSyncCoordinatorTest {
    private val dispatcher = UnconfinedTestDispatcher()
    private val now = Instant.parse("2026-11-05T12:00:00Z")
    private val clock = Clock.fixed(now, ZoneOffset.UTC)
    private val today = LocalDate.of(2026, 11, 5)
    private lateinit var database: MeuCoachDatabase
    private lateinit var metrics: DailyMetricsRepository
    private lateinit var profiles: ProfileRepository
    private lateinit var store: HealthSyncStore
    private lateinit var epochStore: DataEpochStore
    private lateinit var scope: CoroutineScope

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        val context = ApplicationProvider.getApplicationContext<Context>()
        database =
            Room
                .inMemoryDatabaseBuilder(context, MeuCoachDatabase::class.java)
                .allowMainThreadQueries()
                .build()
        metrics = DailyMetricsRepository(database)
        profiles = ProfileRepository(database)
        store = HealthSyncStore(context, prefsName = "health-coordinator-${System.nanoTime()}")
        epochStore = DataEpochStore(context, prefsName = "health-coordinator-epoch-${System.nanoTime()}")
        scope = CoroutineScope(SupervisorJob() + dispatcher)
    }

    @After
    fun tearDown() {
        scope.cancel()
        database.close()
        Dispatchers.resetMain()
    }

    @Test
    fun `resume syncs when the last success is stale`(): Unit = runBlocking {
        profiles.saveProfile(profile())
        store.markSynced(now.minus(Duration.ofHours(7)), today.minusDays(1))
        val source = FakeSource(
            result = HealthConnectReadResult(
                days = listOf(metrics(today)),
                missingPermissions = emptySet(),
            ),
        )
        val coordinator = coordinator(source)

        coordinator.syncOnResume()
        withTimeout(5_000) { coordinator.state.first { it.lastSyncedAt == now } }

        assertThat(source.reads).isEqualTo(1)
        assertThat(metrics.getAll()).hasSize(1)
        assertThat(coordinator.state.value.isSyncing).isFalse()
    }

    @Test
    fun `resume does not read when the last success is fresh`(): Unit = runBlocking {
        profiles.saveProfile(profile())
        store.markSynced(now.minus(Duration.ofHours(1)), today)
        val source = FakeSource()
        val coordinator = coordinator(source)

        coordinator.syncOnResume()
        withTimeout(5_000) { coordinator.state.first { !it.isSyncing } }

        assertThat(source.reads).isZero()
    }

    @Test
    fun `resume reports missing permission without reading`(): Unit = runBlocking {
        profiles.saveProfile(profile())
        val source = FakeSource(granted = emptySet())
        val coordinator = coordinator(source)

        coordinator.syncOnResume()
        withTimeout(5_000) { coordinator.state.first { it.needsPermission } }

        assertThat(source.reads).isZero()
        assertThat(coordinator.state.value.isSyncing).isFalse()
    }

    @Test
    fun `resume reports an unavailable provider`(): Unit = runBlocking {
        profiles.saveProfile(profile())
        val source = FakeSource(status = HealthConnectStatus.UNAVAILABLE)
        val coordinator = coordinator(source)

        coordinator.syncOnResume()
        withTimeout(5_000) { coordinator.state.first { it.unavailable } }

        assertThat(source.reads).isZero()
    }

    @Test
    fun `resume keeps a read error passive`(): Unit = runBlocking {
        profiles.saveProfile(profile())
        val source = FakeSource(
            result = HealthConnectReadResult(
                days = emptyList(),
                missingPermissions = emptySet(),
                error = "Falha de leitura.",
            ),
        )
        val coordinator = coordinator(source)

        coordinator.syncOnResume()
        withTimeout(5_000) { coordinator.state.first { it.lastError != null } }

        assertThat(coordinator.state.value.lastError).isEqualTo("Falha de leitura.")
    }

    @Test
    fun `manual sync returns the result and updates the state`(): Unit = runBlocking {
        profiles.saveProfile(profile())
        val source = FakeSource(
            result = HealthConnectReadResult(
                days = listOf(metrics(today)),
                missingPermissions = emptySet(),
            ),
        )
        val coordinator = coordinator(source)

        val result = coordinator.syncNow()

        assertThat(result.importedDays).isEqualTo(1)
        assertThat(coordinator.state.value.lastSyncedAt).isEqualTo(now)
        assertThat(coordinator.state.value.isSyncing).isFalse()
    }

    @Test
    fun `manual sync bypasses a fresh success`(): Unit = runBlocking {
        profiles.saveProfile(profile())
        store.markSynced(now, today)
        val source = FakeSource()
        val coordinator = coordinator(source)

        coordinator.syncNow()

        assertThat(source.reads).isEqualTo(1)
    }

    @Test
    fun `gate starts idle before any sync`(): Unit = runBlocking {
        profiles.saveProfile(profile())
        val coordinator = coordinator(FakeSource())

        assertThat(coordinator.gate.value).isEqualTo(HealthSyncGate.Idle)
    }

    @Test
    fun `gate settles ready on a fresh successful resume`(): Unit = runBlocking {
        profiles.saveProfile(profile())
        val source = FakeSource(
            result = HealthConnectReadResult(
                days = listOf(metrics(today)),
                missingPermissions = emptySet(),
            ),
        )
        val coordinator = coordinator(source)

        coordinator.syncOnResume()
        withTimeout(5_000) { coordinator.gate.first { it is HealthSyncGate.Ready } }
    }

    @Test
    fun `gate settles ready without reading when the last success is fresh`(): Unit = runBlocking {
        profiles.saveProfile(profile())
        store.markSynced(now.minus(Duration.ofHours(1)), today)
        val coordinator = coordinator(FakeSource())

        coordinator.syncOnResume()
        val ready = withTimeout(5_000) {
            coordinator.gate.first { it is HealthSyncGate.Ready } as HealthSyncGate.Ready
        }

        // The real stored mark, never a fabricated Instant.now().
        assertThat(ready.at).isEqualTo(now.minus(Duration.ofHours(1)))
    }

    @Test
    fun `gate settles failed without a profile instead of fabricating ready`(): Unit = runBlocking {
        // No profile saved: the service skips the sync (skipped=true).
        val coordinator = coordinator(FakeSource())

        coordinator.syncOnResume()
        val failed = withTimeout(5_000) {
            coordinator.gate.first { it is HealthSyncGate.Failed } as HealthSyncGate.Failed
        }

        assertThat(failed.message).contains("perfil")
        assertThat(coordinator.state.value.isSyncing).isFalse()
    }

    @Test
    fun `gate settles failed when a reset cancels the sync mid-read`(): Unit = runBlocking {
        profiles.saveProfile(profile())
        val source = FakeSource(
            result = HealthConnectReadResult(
                days = listOf(metrics(today)),
                missingPermissions = emptySet(),
            ),
        )
        source.onRead = { epochStore.rotate() }
        val service = HealthSyncService(
            source = source,
            metricsRepository = metrics,
            profileRepository = profiles,
            syncStore = store,
            clock = clock,
            epochStore = epochStore,
            writeMutex = DataWriteMutex(),
        )
        val coordinator = coordinator(source, service)

        coordinator.syncOnResume()
        val failed = withTimeout(5_000) {
            coordinator.gate.first { it is HealthSyncGate.Failed } as HealthSyncGate.Failed
        }

        assertThat(failed.message).contains("redefinição")
        assertThat(metrics.getAll()).isEmpty()
    }

    @Test
    fun `gate settles failed in backoff without any success`(): Unit = runBlocking {
        profiles.saveProfile(profile())
        store.markAttempt(now.minus(Duration.ofMinutes(1)))
        val source = FakeSource()
        val coordinator = coordinator(source)

        coordinator.syncOnResume()
        withTimeout(5_000) { coordinator.gate.first { it is HealthSyncGate.Failed } }

        // syncIfStale returned null for backoff, not freshness: never Ready.
        assertThat(source.reads).isZero()
        assertThat(store.lastSyncedAt()).isNull()
    }

    @Test
    fun `cancellation during resume sync settles the gate instead of leaving it syncing`(): Unit = runBlocking {
        profiles.saveProfile(profile())
        val source = FakeSource()
        source.awaitBeforeRead = CompletableDeferred()
        val coordinator = coordinator(source)

        coordinator.syncOnResume()
        withTimeout(5_000) { coordinator.gate.first { it is HealthSyncGate.Syncing } }

        scope.cancel()

        val failed = withTimeout(5_000) {
            coordinator.gate.first { it is HealthSyncGate.Failed } as HealthSyncGate.Failed
        }
        assertThat(failed.message).isEqualTo("A sincronização foi interrompida.")
        assertThat(coordinator.state.value.isSyncing).isFalse()
    }

    @Test
    fun `gate settles failed when the provider is unavailable`(): Unit = runBlocking {
        profiles.saveProfile(profile())
        val coordinator = coordinator(FakeSource(status = HealthConnectStatus.UNAVAILABLE))

        coordinator.syncOnResume()
        withTimeout(5_000) { coordinator.gate.first { it is HealthSyncGate.Failed } }
    }

    @Test
    fun `gate settles failed when permission is missing`(): Unit = runBlocking {
        profiles.saveProfile(profile())
        val coordinator = coordinator(FakeSource(granted = emptySet()))

        coordinator.syncOnResume()
        withTimeout(5_000) { coordinator.gate.first { it is HealthSyncGate.Failed } }
    }

    @Test
    fun `gate settles failed on a partial sync without losing the imported days`(): Unit = runBlocking {
        profiles.saveProfile(profile())
        val source = FakeSource(
            result = HealthConnectReadResult(
                days = listOf(
                    metrics(today.minusDays(2)),
                    metrics(today.minusDays(1)),
                    metrics(today),
                ),
                missingPermissions = setOf("spo2"),
            ),
        )
        val coordinator = coordinator(source)

        val result = coordinator.syncNow()

        // The partial result itself is a success with days attached, but the
        // gate never settles Ready while a permission is still missing.
        assertThat(result.error).isNull()
        assertThat(result.importedDays).isEqualTo(3)
        assertThat(result.missingPermissions).containsExactly("spo2")
        val failed = coordinator.gate.value as HealthSyncGate.Failed
        assertThat(failed.message).isEqualTo("Permissão do Health Connect pendente.")
        assertThat(coordinator.state.value.needsPermission).isTrue()
        // The imported days stay saved and the watermark does not advance
        // until every permission is granted.
        assertThat(metrics.getAll()).hasSize(3)
        assertThat(store.lastSyncedAt()).isNull()
    }

    @Test
    fun `gate settles failed on a read error`(): Unit = runBlocking {
        profiles.saveProfile(profile())
        val source = FakeSource(
            result = HealthConnectReadResult(
                days = emptyList(),
                missingPermissions = emptySet(),
                error = "Falha de leitura.",
            ),
        )
        val coordinator = coordinator(source)

        coordinator.syncOnResume()
        withTimeout(5_000) { coordinator.gate.first { it is HealthSyncGate.Failed } }

        assertThat((coordinator.gate.value as HealthSyncGate.Failed).message)
            .isEqualTo("Falha de leitura.")
    }

    @Test
    fun `manual sync settles the gate as ready`(): Unit = runBlocking {
        profiles.saveProfile(profile())
        val source = FakeSource(
            result = HealthConnectReadResult(
                days = listOf(metrics(today)),
                missingPermissions = emptySet(),
            ),
        )
        val coordinator = coordinator(source)

        coordinator.syncNow()

        assertThat(coordinator.gate.value).isInstanceOf(HealthSyncGate.Ready::class.java)
    }

    private fun coordinator(source: HealthDailySource): HealthSyncCoordinator = coordinator(
        source,
        HealthSyncService(
            source = source,
            metricsRepository = metrics,
            profileRepository = profiles,
            syncStore = store,
            clock = clock,
        ),
    )

    private fun coordinator(source: HealthDailySource, service: HealthSyncService): HealthSyncCoordinator =
        HealthSyncCoordinator(source, service, store, scope)

    private fun profile() = AthleteProfile(
        id = "athlete-1",
        birthDate = LocalDate.of(1988, 1, 1),
        sex = Sex.MALE,
        timezone = "UTC",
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
        var reads: Int = 0
        var onRead: (() -> Unit)? = null
        var awaitBeforeRead: CompletableDeferred<Unit>? = null

        override val requiredPermissions: Set<String> = setOf("sleep", "hr")

        override suspend fun status(): HealthConnectStatus = status

        override suspend fun grantedPermissions(): Set<String> = granted

        override suspend fun read(from: LocalDate, to: LocalDate, zoneId: ZoneId): HealthConnectReadResult {
            awaitBeforeRead?.await()
            onRead?.invoke()
            reads++
            return result
        }
    }
}
