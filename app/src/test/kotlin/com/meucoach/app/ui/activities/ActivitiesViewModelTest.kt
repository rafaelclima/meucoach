package com.meucoach.app.ui.activities

import android.content.Context
import android.net.Uri
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.meucoach.app.firstrun.FirstRunTipIds
import com.meucoach.app.firstrun.FirstRunTipStore
import com.meucoach.app.importer.ImportCoordinator
import com.meucoach.app.importer.ImportStaging
import com.meucoach.app.time.FakeTimeProvider
import com.meucoach.core.data.db.MeuCoachDatabase
import com.meucoach.core.data.db.entity.ImportJobEntity
import com.meucoach.core.data.db.entity.ImportJobStatus
import com.meucoach.core.data.db.entity.SessionExecutionEntity
import com.meucoach.core.data.repository.ActivityRepository
import com.meucoach.core.data.repository.ImportJobSummary
import com.meucoach.core.data.repository.SaveActivityResult
import com.meucoach.core.data.repository.SessionExecutionRepository
import com.meucoach.core.model.ActivityModality
import com.meucoach.core.model.ActivitySource
import com.meucoach.core.model.ExecutionSource
import com.meucoach.core.model.ImportedActivity
import com.meucoach.core.model.ModalitySource
import com.meucoach.core.model.Sport
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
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
import java.io.File
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
@OptIn(ExperimentalCoroutinesApi::class)
class ActivitiesViewModelTest {
    private val dispatcher = UnconfinedTestDispatcher()
    private lateinit var context: Context
    private lateinit var database: MeuCoachDatabase
    private lateinit var repository: ActivityRepository
    private lateinit var staging: ImportStaging
    private lateinit var requests: MutableList<androidx.work.OneTimeWorkRequest>
    private lateinit var firstRunTips: FirstRunTipStore
    private lateinit var timeProvider: FakeTimeProvider
    private lateinit var viewModel: ActivitiesViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        context = ApplicationProvider.getApplicationContext()
        File(context.filesDir, ImportStaging.RELATIVE_DIR).deleteRecursively()
        database =
            Room
                .inMemoryDatabaseBuilder(context, MeuCoachDatabase::class.java)
                .allowMainThreadQueries()
                .build()
        repository =
            ActivityRepository(
                database = database,
                clock = Clock.fixed(Instant.parse("2026-10-30T12:00:00Z"), ZoneOffset.UTC),
                zoneId = ZoneId.of("America/Sao_Paulo"),
            )
        staging = ImportStaging(context, ImportStaging.MAX_IMPORT_BYTES, dispatcher)
        requests = mutableListOf()
        val coordinator = ImportCoordinator(staging) { request -> requests += request }
        firstRunTips = FirstRunTipStore(context, prefsName = "activities-tips-${System.nanoTime()}")
        timeProvider = FakeTimeProvider(
            instant = Instant.parse("2026-10-30T12:00:00Z"),
            zone = ZoneId.of("America/Sao_Paulo"),
        )
        viewModel = ActivitiesViewModel(
            repository = repository,
            coordinator = coordinator,
            sessionExecutions = SessionExecutionRepository(database),
            timeProvider = timeProvider,
            firstRunTips = firstRunTips,
        )
    }

    @After
    fun tearDown() {
        database.close()
        File(context.filesDir, ImportStaging.RELATIVE_DIR).deleteRecursively()
        Dispatchers.resetMain()
    }

    @Test
    fun `starts loading and exposes an empty library`() {
        runBlocking {
            val state = withTimeout(TIMEOUT_MILLIS) {
                viewModel.uiState.first { !it.isLoading }
            }

            assertThat(state.activities).isEmpty()
            assertThat(state.totalActivityCount).isZero()
            assertThat(state.filter).isEqualTo(ActivityHistoryFilter())
            assertThat(state.showFilterBar).isFalse()
            assertThat(state.recentImports).isEmpty()
            assertThat(state.message).isNull()
            assertThat(state.linkedActivityIds).isEmpty()
        }
    }

    @Test
    fun `exposes activity ids linked to a planned session or execution`() {
        runBlocking {
            val collector = launch { viewModel.uiState.collect() }
            database.sessionExecutionDao().insert(
                SessionExecutionEntity(
                    id = "exec-1",
                    plannedSessionId = null,
                    activityId = "run-linked",
                    startedAt = null,
                    endedAt = null,
                    pausesJson = "[]",
                    durationSec = 1_800,
                    distanceM = null,
                    rpe = null,
                    source = ExecutionSource.ACTIVITY,
                    createdAt = 1_000L,
                ),
            )

            val state = withTimeout(TIMEOUT_MILLIS) {
                viewModel.uiState.first { "run-linked" in it.linkedActivityIds }
            }

            assertThat(state.linkedActivityIds).containsExactly("run-linked")
            collector.cancel()
        }
    }

    @Test
    fun `dismissing an import job removes only the audit row and keeps the activity`() {
        runBlocking {
            val collector = launch { viewModel.uiState.collect() }
            val saved = repository.saveImportedActivity(importedActivity(), "sha") as SaveActivityResult.Saved
            insertJob("failed", ImportJobStatus.FAILED, activityId = saved.id)
            withTimeout(TIMEOUT_MILLIS) {
                viewModel.uiState.first { it.recentImports.any { job -> job.id == "failed" } }
            }

            viewModel.dismissImportJob("failed")

            val state = withTimeout(TIMEOUT_MILLIS) {
                viewModel.uiState.first { it.recentImports.none { job -> job.id == "failed" } }
            }
            assertThat(state.activities.map { it.id }).contains(saved.id)
            assertThat(database.importJobDao().findById("failed")).isNull()
            collector.cancel()
        }
    }

    @Test
    fun `keeps the five newest jobs plus any older job that still needs attention`() {
        val newest = (1..5).map { index ->
            summary("done-$index", ImportJobStatus.DONE, createdAt = 1_000L - index)
        }
        val olderAttention = listOf(
            summary("failed", ImportJobStatus.FAILED, createdAt = 10L),
            summary("queued", ImportJobStatus.QUEUED, createdAt = 5L),
        )
        val olderDone = summary("old-done", ImportJobStatus.DONE, createdAt = 1L)

        val displayed = recentImportsForDisplay(newest + olderAttention + olderDone)

        assertThat(displayed.map { it.id })
            .containsExactly("done-1", "done-2", "done-3", "done-4", "done-5", "failed", "queued")
    }

    @Test
    fun `caps the extra attention jobs so the section cannot grow without bound`() {
        val newest = (1..5).map { index ->
            summary("done-$index", ImportJobStatus.DONE, createdAt = 1_000L - index)
        }
        val olderAttention = (1..5).map { index ->
            summary("failed-$index", ImportJobStatus.FAILED, createdAt = 100L - index)
        }

        val displayed = recentImportsForDisplay(newest + olderAttention)

        assertThat(displayed).hasSize(8)
        assertThat(displayed.map { it.id }.drop(5)).containsExactly("failed-1", "failed-2", "failed-3")
    }

    @Test
    fun `exposes saved activities and recent import jobs`() {
        runBlocking {
            val collector = launch { viewModel.uiState.collect() }
            repository.saveImportedActivity(importedActivity(), "sha")

            val state = withTimeout(TIMEOUT_MILLIS) {
                viewModel.uiState.first { it.activities.isNotEmpty() }
            }

            assertThat(state.activities).hasSize(1)
            assertThat(state.activities.single().source).isEqualTo(ActivitySource.FIT)
            collector.cancel()
        }
    }

    @Test
    fun `shows the first-import tip only while it is due`() {
        runBlocking {
            val collector = launch { viewModel.uiState.collect() }
            repository.saveImportedActivity(importedActivity(), "sha")

            val hidden = withTimeout(TIMEOUT_MILLIS) {
                viewModel.uiState.first { it.activities.isNotEmpty() }
            }
            assertThat(hidden.showFirstImportTip).isFalse()

            firstRunTips.markPending(FirstRunTipIds.FIRST_IMPORT)
            repository.saveImportedActivity(
                importedActivity().copy(startTime = Instant.parse("2026-10-31T12:00:00Z")),
                "sha2",
            )
            val shown = withTimeout(TIMEOUT_MILLIS) {
                viewModel.uiState.first { it.showFirstImportTip }
            }
            assertThat(shown.showFirstImportTip).isTrue()

            firstRunTips.markShown(FirstRunTipIds.FIRST_IMPORT)
            repository.saveImportedActivity(
                importedActivity().copy(startTime = Instant.parse("2026-11-01T12:00:00Z")),
                "sha3",
            )
            val consumed = withTimeout(TIMEOUT_MILLIS) {
                viewModel.uiState.first { it.activities.size == 3 }
            }
            assertThat(consumed.showFirstImportTip).isFalse()
            collector.cancel()
        }
    }

    @Test
    fun `reports a friendly message when enqueueing fails`() = runBlocking<Unit> {
        val collector = launch { viewModel.uiState.collect() }
        val failing = ActivitiesViewModel(
            repository = repository,
            coordinator = ImportCoordinator(staging) { throw IllegalStateException("sem WorkManager") },
            sessionExecutions = SessionExecutionRepository(database),
            timeProvider = timeProvider,
            firstRunTips = firstRunTips,
        )
        val source = sourceFile("corrida.gpx", gpx())

        failing.import(listOf(Uri.fromFile(source)))

        val state = withTimeout(TIMEOUT_MILLIS) {
            failing.uiState.first { it.message != null }
        }
        assertThat(state.message).isEqualTo("Não foi possível iniciar a importação. Tente de novo.")
        assertThat(state.isImporting).isFalse()
        assertThat(requests).isEmpty()
        collector.cancel()
    }

    @Test
    fun `surfaces a friendly error when the library flow fails and retries`() = runBlocking<Unit> {
        var attempts = 0
        val retry = MutableStateFlow(0)
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            val states = activitiesStateFlow(retry) {
                attempts += 1
                if (attempts == 1) {
                    flow { throw IllegalStateException("boom") }
                } else {
                    flowOf(ActivitiesUiState(isLoading = false, activities = emptyList()))
                }
            }.stateIn(scope, SharingStarted.Eagerly, ActivitiesUiState())
            // Trailing lambda is load(); onFailure keeps its default.

            val failed = withTimeout(TIMEOUT_MILLIS) { states.first { it.loadError != null } }
            assertThat(failed.isLoading).isFalse()
            assertThat(failed.loadError).contains("carregar")

            retry.value += 1
            val recovered = withTimeout(TIMEOUT_MILLIS) {
                states.first { !it.isLoading && it.loadError == null }
            }
            assertThat(attempts).isEqualTo(2)
            assertThat(recovered.loadError).isNull()
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun `stages selected files and publishes a queue message`() {
        runBlocking {
            val collector = launch { viewModel.uiState.collect() }
            val source = sourceFile("corrida.gpx", gpx())

            viewModel.import(listOf(Uri.fromFile(source)))
            val state = withTimeout(TIMEOUT_MILLIS) {
                viewModel.uiState.first { it.message != null }
            }

            assertThat(requests).hasSize(1)
            assertThat(state.message).contains("1 arquivo na fila")
            assertThat(state.isImporting).isFalse()
            collector.cancel()
        }
    }

    @Test
    fun `reports files that could not be staged`() {
        runBlocking {
            val collector = launch { viewModel.uiState.collect() }
            val missing = File(context.cacheDir, "sumiu.fit")

            viewModel.import(listOf(Uri.fromFile(missing)))
            val state = withTimeout(TIMEOUT_MILLIS) {
                viewModel.uiState.first { it.message != null }
            }

            assertThat(requests).isEmpty()
            assertThat(state.message).contains("sumiu.fit")
            collector.cancel()
        }
    }

    @Test
    fun `clears the message after it is shown`() {
        runBlocking {
            val collector = launch { viewModel.uiState.collect() }
            viewModel.import(listOf(Uri.fromFile(sourceFile("corrida.gpx", gpx()))))
            withTimeout(TIMEOUT_MILLIS) { viewModel.uiState.first { it.message != null } }

            viewModel.consumeMessage()

            val state = withTimeout(TIMEOUT_MILLIS) { viewModel.uiState.first { it.message == null } }
            assertThat(state.message).isNull()
            collector.cancel()
        }
    }

    @Test
    fun `ignores an empty selection`() {
        runBlocking {
            viewModel.import(emptyList())
            assertThat(requests).isEmpty()
            assertThat(viewModel.uiState.value.message).isNull()
        }
    }

    @Test
    fun `filters by query modality source and period and reacts to a new day`() = runBlocking {
        val collector = launch { viewModel.uiState.collect() }
        val fitId = saveImported(importedActivity(), "sha-fit")
        val outdoorId = saveImported(
            importedActivity().copy(
                source = ActivitySource.GPX,
                startTime = Instant.parse("2026-10-22T12:00:00Z"),
                modality = ActivityModality.OUTDOOR,
                modalitySource = ModalitySource.PARSER,
            ),
            "sha-gpx",
        )
        val treadmillId = saveImported(
            importedActivity().copy(
                source = ActivitySource.TCX,
                startTime = Instant.parse("2026-09-01T12:00:00Z"),
                modality = ActivityModality.TREADMILL,
                modalitySource = ModalitySource.PARSER,
            ),
            "sha-tcx",
        )
        val loaded = withTimeout(TIMEOUT_MILLIS) {
            viewModel.uiState.first { it.activities.size == 3 && !it.isLoading }
        }
        assertThat(loaded.totalActivityCount).isEqualTo(3)
        assertThat(loaded.filter).isEqualTo(ActivityHistoryFilter())

        viewModel.setFilter(ActivityHistoryFilter(query = "outubro"))
        val byQuery = withTimeout(TIMEOUT_MILLIS) {
            viewModel.uiState.first { it.filter.query == "outubro" && it.activities.size == 2 }
        }
        assertThat(byQuery.activities.map { it.id }).containsExactlyInAnyOrder(fitId, outdoorId)
        assertThat(byQuery.totalActivityCount).isEqualTo(3)

        viewModel.updateFilter { it.copy(query = "", source = ActivitySourceFilter.FIT) }
        val bySource = withTimeout(TIMEOUT_MILLIS) {
            viewModel.uiState.first { it.filter.source == ActivitySourceFilter.FIT && it.activities.size == 1 }
        }
        assertThat(bySource.activities.map { it.id }).containsExactly(fitId)
        assertThat(bySource.totalActivityCount).isEqualTo(3)

        viewModel.setFilter(ActivityHistoryFilter(modality = ActivityModalityFilter.TREADMILL))
        val byModality = withTimeout(TIMEOUT_MILLIS) {
            viewModel.uiState.first {
                it.filter.modality == ActivityModalityFilter.TREADMILL && it.activities.size == 1
            }
        }
        assertThat(byModality.activities.map { it.id }).containsExactly(treadmillId)

        viewModel.setFilter(ActivityHistoryFilter(period = ActivityPeriodFilter.LAST_30_DAYS))
        val last30 = withTimeout(TIMEOUT_MILLIS) {
            viewModel.uiState.first {
                it.filter.period == ActivityPeriodFilter.LAST_30_DAYS && it.activities.size == 2
            }
        }
        assertThat(last30.activities.map { it.id }).containsExactlyInAnyOrder(fitId, outdoorId)

        timeProvider.setNow(Instant.parse("2026-11-30T12:00:00Z"))
        val nextMonth = withTimeout(TIMEOUT_MILLIS) {
            viewModel.uiState.first {
                it.filter.period == ActivityPeriodFilter.LAST_30_DAYS && it.activities.isEmpty()
            }
        }
        assertThat(nextMonth.totalActivityCount).isEqualTo(3)
        assertThat(nextMonth.isFilterEmpty).isTrue()

        viewModel.clearFilters()
        val cleared = withTimeout(TIMEOUT_MILLIS) {
            viewModel.uiState.first { !it.filter.isActive && it.activities.size == 3 }
        }
        assertThat(cleared.filter).isEqualTo(ActivityHistoryFilter())
        assertThat(cleared.totalActivityCount).isEqualTo(3)
        assertThat(cleared.isFilterEmpty).isFalse()
        collector.cancel()
    }

    @Test
    fun `filtered empty state keeps linked ids imports and the first-import flag`() = runBlocking {
        val collector = launch { viewModel.uiState.collect() }
        firstRunTips.markPending(FirstRunTipIds.FIRST_IMPORT)
        val savedId = saveImported(importedActivity(), "sha-linked")
        database.sessionExecutionDao().insert(
            SessionExecutionEntity(
                id = "exec-linked",
                plannedSessionId = null,
                activityId = savedId,
                startedAt = null,
                endedAt = null,
                pausesJson = "[]",
                durationSec = 1_859,
                distanceM = null,
                rpe = null,
                source = ExecutionSource.ACTIVITY,
                createdAt = 1_000L,
            ),
        )
        insertJob("failed", ImportJobStatus.FAILED, activityId = savedId)
        val loaded = withTimeout(TIMEOUT_MILLIS) {
            viewModel.uiState.first {
                it.activities.size == 1 &&
                    savedId in it.linkedActivityIds &&
                    it.recentImports.any { job -> job.id == "failed" } &&
                    it.showFirstImportTip
            }
        }
        assertThat(loaded.showFilterBar).isTrue()
        assertThat(loaded.showFirstImportTipCard).isTrue()

        viewModel.setFilter(ActivityHistoryFilter(query = "corrida-que-nao-existe"))
        val filtered = withTimeout(TIMEOUT_MILLIS) {
            viewModel.uiState.first { it.filter.isActive && it.activities.isEmpty() }
        }
        assertThat(filtered.totalActivityCount).isEqualTo(1)
        assertThat(filtered.isFilterEmpty).isTrue()
        assertThat(filtered.showFilterBar).isTrue()
        assertThat(filtered.linkedActivityIds).containsExactly(savedId)
        assertThat(filtered.recentImports.map { it.id }).contains("failed")
        assertThat(filtered.showFirstImportTip).isTrue()
        assertThat(filtered.showFirstImportTipCard).isFalse()

        viewModel.clearFilters()
        val cleared = withTimeout(TIMEOUT_MILLIS) {
            viewModel.uiState.first { !it.filter.isActive && it.activities.size == 1 }
        }
        assertThat(cleared.isFilterEmpty).isFalse()
        assertThat(cleared.showFirstImportTipCard).isTrue()
        assertThat(cleared.linkedActivityIds).containsExactly(savedId)
        collector.cancel()
    }

    @Test
    fun `a filter with only blank query does not narrow the library`() = runBlocking {
        val collector = launch { viewModel.uiState.collect() }
        saveImported(importedActivity(), "sha-blank")
        withTimeout(TIMEOUT_MILLIS) { viewModel.uiState.first { it.activities.size == 1 } }

        viewModel.setFilter(ActivityHistoryFilter(query = "   "))
        val state = withTimeout(TIMEOUT_MILLIS) {
            viewModel.uiState.first { it.filter.query == "   " }
        }

        assertThat(state.filter.isActive).isFalse()
        assertThat(state.activities).hasSize(1)
        assertThat(state.isFilterEmpty).isFalse()
        collector.cancel()
    }

    private suspend fun saveImported(imported: ImportedActivity, sha: String): String =
        (repository.saveImportedActivity(imported, sha) as SaveActivityResult.Saved).id

    private suspend fun insertJob(id: String, status: ImportJobStatus, activityId: String? = null) {
        database.importJobDao().insert(
            ImportJobEntity(
                id = id,
                fileName = "corrida.fit",
                sha256 = "sha-$id",
                mime = null,
                sizeBytes = 100,
                status = status,
                parserVersion = null,
                activityId = activityId,
                errorCode = null,
                errorMessage = if (status == ImportJobStatus.FAILED) "Arquivo inválido" else null,
                createdAt = 1_000L,
                finishedAt = null,
            ),
        )
    }

    private fun summary(id: String, status: ImportJobStatus, createdAt: Long) = ImportJobSummary(
        id = id,
        fileName = "$id.fit",
        status = status,
        activityId = null,
        errorCode = null,
        errorMessage = null,
        createdAt = Instant.ofEpochMilli(createdAt),
        finishedAt = null,
    )

    private fun importedActivity() = ImportedActivity(
        source = ActivitySource.FIT,
        sport = Sport.RUNNING,
        startTime = Instant.parse("2026-10-24T08:17:10Z"),
        durationSec = 1_859,
        distanceM = 5_106.0,
        averageHeartRate = 150,
        maxHeartRate = 170,
        parserVersion = "1.0.0",
    )

    private fun sourceFile(name: String, bytes: ByteArray): File = File(context.cacheDir, name).apply {
        parentFile?.mkdirs()
        writeBytes(bytes)
    }

    private fun gpx(): ByteArray =
        """
        <?xml version="1.0" encoding="UTF-8"?>
        <gpx version="1.1" creator="meucoach.test" xmlns="http://www.topografix.com/GPX/1/1">
          <trk>
            <type>running</type>
            <trkseg>
              <trkpt lat="-5.79" lon="-35.21"><time>2026-10-24T08:17:10Z</time></trkpt>
              <trkpt lat="-5.79" lon="-35.20"><time>2026-10-24T08:18:10Z</time></trkpt>
            </trkseg>
          </trk>
        </gpx>
        """.trimIndent().toByteArray()

    private companion object {
        const val TIMEOUT_MILLIS = 5_000L
    }
}
