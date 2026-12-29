package com.meucoach.app.ui.metrics

import android.content.Context
import android.net.Uri
import androidx.lifecycle.viewModelScope
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.meucoach.app.time.FakeTimeProvider
import com.meucoach.core.data.db.MeuCoachDatabase
import com.meucoach.core.data.epoch.DataEpochStore
import com.meucoach.core.data.epoch.DataWriteMutex
import com.meucoach.core.data.repository.DailyMetricsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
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
import java.util.concurrent.Executors

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class MetricsImportViewModelTest {
    private val dispatcher = UnconfinedTestDispatcher()
    private val databaseExecutor = Executors.newSingleThreadExecutor()
    private lateinit var context: Context
    private lateinit var database: MeuCoachDatabase
    private lateinit var repository: DailyMetricsRepository
    private lateinit var epochStore: DataEpochStore
    private lateinit var writeMutex: DataWriteMutex
    private var currentViewModel: MetricsImportViewModel? = null

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        context = ApplicationProvider.getApplicationContext()
        database =
            Room
                .inMemoryDatabaseBuilder(context, MeuCoachDatabase::class.java)
                .allowMainThreadQueries()
                // A dedicated executor keeps this test isolated from a writer
                // left behind by another class on Room's shared IO pool.
                .setQueryExecutor(databaseExecutor)
                .setTransactionExecutor(databaseExecutor)
                .build()
        repository = DailyMetricsRepository(database)
        epochStore = DataEpochStore(context, prefsName = "metrics-epoch-${System.nanoTime()}")
        writeMutex = DataWriteMutex()
    }

    @After
    fun tearDown() {
        currentViewModel?.viewModelScope?.cancel()
        database.close()
        databaseExecutor.shutdownNow()
        Dispatchers.resetMain()
    }

    @Test
    fun `imports valid rows and reports duplicates`() {
        val viewModel = viewModel()
        viewModel.import(
            file(
                """
                date,sleep_minutes,resting_heart_rate
                2026-10-29,450,58
                2026-10-29,480,59
                2026-10-30,420,57
                """.trimIndent(),
            ),
        )
        val state = awaitIdle(viewModel)

        assertThat(state.importedDays).isEqualTo(2)
        assertThat(state.duplicateDates).isEqualTo(1)
        assertThat(state.message).contains("2 dias importados")
    }

    @Test
    fun `keeps valid rows when some are invalid`() {
        val viewModel = viewModel()
        viewModel.import(
            file(
                """
                date,sleep_minutes
                2026-10-29,450
                bad-date,420
                """.trimIndent(),
            ),
        )
        val state = awaitIdle(viewModel)

        assertThat(state.importedDays).isEqualTo(1)
        assertThat(state.errors).hasSize(1)
        assertThat(state.errors.single().line).isEqualTo(3)
    }

    @Test
    fun `reports a missing date column`() {
        val viewModel = viewModel()
        viewModel.import(file("sleep_minutes\n450"))

        val state = awaitIdle(viewModel)

        assertThat(state.importedDays).isZero()
        assertThat(state.message).contains("data")
    }

    @Test
    fun `reports an unreadable file`() {
        val viewModel = viewModel()
        viewModel.import(Uri.fromFile(File(context.cacheDir, "missing.csv")))

        val state = awaitIdle(viewModel)

        assertThat(state.importedDays).isZero()
        assertThat(state.message).isNotNull
    }

    @Test
    fun `builds health trends and changes the window`() {
        val today = java.time.LocalDate.now()
        kotlinx.coroutines.runBlocking {
            repository.saveAll(
                listOf(
                    // Today is provisional in the trends calculator (out of latest/averages),
                    // so the latest sleep point is the one from two days ago.
                    com.meucoach.core.model.DailyMetrics(
                        date = today.minusDays(2),
                        sleepDurationMin = 480,
                    ),
                    com.meucoach.core.model.DailyMetrics(
                        date = today.minusDays(1),
                        restingHeartRate = 58.0,
                    ),
                ),
            )
        }
        val viewModel = viewModel()
        val state = kotlinx.coroutines.runBlocking {
            withTimeout(5_000) {
                viewModel.uiState.first { it.trends.hasData }
            }
        }

        assertThat(state.storedDays).isEqualTo(2)
        assertThat(state.windowDays).isEqualTo(30)
        assertThat(state.trends.trend(com.meucoach.core.domain.health.HealthMetric.SLEEP)!!.latest!!.value)
            .isEqualTo(480.0)

        viewModel.selectWindow(7)

        val windowed = kotlinx.coroutines.runBlocking {
            withTimeout(5_000) {
                viewModel.uiState.first { it.windowDays == 7 }
            }
        }
        assertThat(windowed.windowDays).isEqualTo(7)
        assertThat(windowed.trends.windowDays).isEqualTo(7)
        assertThat(windowed.trends.hasData).isTrue()
    }

    @Test
    fun `isLoaded starts false and becomes true on the first emission`() {
        val viewModel = viewModel()

        assertThat(viewModel.uiState.value.isLoaded).isFalse()

        val loaded = kotlinx.coroutines.runBlocking {
            withTimeout(5_000) { viewModel.uiState.first { it.isLoaded } }
        }
        assertThat(loaded.isLoaded).isTrue()
    }

    @Test
    fun `storedDays and latestMetricDate come from the valid summary`() {
        val today = java.time.LocalDate.now()
        kotlinx.coroutines.runBlocking {
            repository.saveAll(
                listOf(
                    com.meucoach.core.model.DailyMetrics(date = today.minusDays(2), sleepDurationMin = 480),
                    // Date-only row: persisted, but never counted as a stored day.
                    com.meucoach.core.model.DailyMetrics(date = today.minusDays(1)),
                    // Future row: excluded from the summary's ≤ today bound.
                    com.meucoach.core.model.DailyMetrics(date = today.plusDays(3), sleepDurationMin = 500),
                ),
            )
        }
        val viewModel = viewModel()

        val state = kotlinx.coroutines.runBlocking {
            withTimeout(5_000) { viewModel.uiState.first { it.isLoaded } }
        }

        assertThat(state.storedDays).isEqualTo(1)
        assertThat(state.latestMetricDate).isEqualTo(today.minusDays(2))
    }

    @Test
    fun `importedDays counts only rows with a metric up to today`() {
        val today = java.time.LocalDate.now()
        val viewModel = viewModel()
        viewModel.import(
            file(
                """
                date,sleep_minutes
                ${today.minusDays(2)},450
                ${today.minusDays(1)},
                2999-01-01,500
                """.trimIndent(),
            ),
        )

        val state = awaitIdle(viewModel)

        assertThat(state.importedDays).isEqualTo(1)
        assertThat(state.message).contains("1 dias importados")
    }

    @Test
    fun `an epoch rotation during the read prevents resurrecting deleted metrics`() {
        val ioDispatcher = StandardTestDispatcher()
        val viewModel = viewModel().also { it.ioDispatcher = ioDispatcher }
        viewModel.import(
            file(
                """
                date,sleep_minutes,resting_heart_rate
                2026-10-29,450,58
                """.trimIndent(),
            ),
        )

        // The import captured the epoch and is suspended before reading on the
        // queued IO dispatcher; a reset rotates the epoch in between.
        epochStore.rotate()
        ioDispatcher.scheduler.advanceUntilIdle()

        val state = awaitIdle(viewModel)
        assertThat(state.importedDays).isZero()
        assertThat(state.message).contains("redefinidos")
        assertThat(kotlinx.coroutines.runBlocking { repository.getAll() }).isEmpty()
    }

    @Test
    fun `cancellation during the read propagates without a message`() {
        val ioDispatcher = StandardTestDispatcher()
        val viewModel = viewModel().also { it.ioDispatcher = ioDispatcher }
        viewModel.import(file("date,sleep_minutes\n2026-10-29,450"))

        viewModel.viewModelScope.cancel()
        ioDispatcher.scheduler.advanceUntilIdle()

        assertThat(viewModel.uiState.value.isImporting).isFalse()
        assertThat(viewModel.uiState.value.message).isNull()
    }

    private fun viewModel(): MetricsImportViewModel =
        MetricsImportViewModel(context, repository, FakeTimeProvider(), epochStore, writeMutex)
            .also {
                it.ioDispatcher = dispatcher
                it.cpuDispatcher = dispatcher
            }
            .also { currentViewModel = it }

    private fun awaitIdle(viewModel: MetricsImportViewModel): MetricsImportUiState = kotlinx.coroutines.runBlocking {
        withTimeout(30_000) {
            viewModel.uiState.first { !it.isImporting && it.message != null }
        }
    }

    private fun file(content: String): Uri {
        val file = File(context.cacheDir, "metrics-${System.nanoTime()}.csv")
        file.writeText(content)
        return Uri.fromFile(file)
    }
}
