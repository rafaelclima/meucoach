package com.meucoach.app.ui.today

import android.content.Context
import androidx.lifecycle.viewModelScope
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.meucoach.app.firstrun.FirstRunMetricsStore
import com.meucoach.app.firstrun.FirstRunTipIds
import com.meucoach.app.firstrun.FirstRunTipStore
import com.meucoach.app.ui.tutorial.TutorialStore
import com.meucoach.core.data.db.MeuCoachDatabase
import com.meucoach.core.data.health.HealthConnectReadResult
import com.meucoach.core.data.health.HealthConnectStatus
import com.meucoach.core.data.health.HealthDailySource
import com.meucoach.core.data.repository.ActivityRepository
import com.meucoach.core.data.repository.CheckInRepository
import com.meucoach.core.model.ActivitySource
import com.meucoach.core.model.DailyCheckIn
import com.meucoach.core.model.ImportedActivity
import com.meucoach.core.model.Pace
import com.meucoach.core.model.Sport
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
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
import java.time.LocalDate
import java.time.ZoneId

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class FirstRunChecklistViewModelTest {
    private val dispatcher = UnconfinedTestDispatcher()
    private val today = LocalDate.of(2026, 11, 2)
    private val zone = ZoneId.of("America/Sao_Paulo")
    private lateinit var context: Context
    private lateinit var database: MeuCoachDatabase
    private lateinit var store: TutorialStore
    private lateinit var metrics: FirstRunMetricsStore
    private lateinit var tips: FirstRunTipStore
    private lateinit var checkInRepository: CheckInRepository
    private lateinit var activityRepository: ActivityRepository
    private var currentViewModel: FirstRunChecklistViewModel? = null

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences(TutorialStore.PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
        store = TutorialStore(context)
        metrics = FirstRunMetricsStore(context, prefsName = "checklist-metrics-${System.nanoTime()}")
        tips = FirstRunTipStore(context, prefsName = "checklist-tips-${System.nanoTime()}")
        database = Room
            .inMemoryDatabaseBuilder(context, MeuCoachDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        checkInRepository = CheckInRepository(database)
        activityRepository = ActivityRepository(database)
    }

    @After
    fun tearDown() {
        currentViewModel?.viewModelScope?.cancel()
        database.close()
        Dispatchers.resetMain()
    }

    @Test
    fun `stays hidden before a fresh profile seeds it`() {
        runBlocking {
            checkInRepository.save(checkIn(today))
            activityRepository.saveImportedActivity(activity(), "sha")
        }
        val viewModel = viewModel()

        val state = runBlocking {
            withTimeout(5_000) { viewModel.uiState.first { !it.isLoading } }
        }

        assertThat(state.milestones).isEqualTo(2)
        assertThat(state.shouldShow).isFalse()
    }

    @Test
    fun `shows after seeding and completes on two sticky milestones`() {
        store.startChecklist()
        runBlocking {
            checkInRepository.save(checkIn(today))
            activityRepository.saveImportedActivity(activity(), "sha")
        }
        val viewModel = viewModel()

        val state = runBlocking {
            withTimeout(5_000) {
                viewModel.uiState.first { !it.isLoading && it.completed }
            }
        }

        assertThat(state.milestones).isEqualTo(2)
        assertThat(state.total).isEqualTo(2)
        assertThat(state.shouldShow).isFalse()
        assertThat(store.isChecklistCompleted()).isTrue()
    }

    @Test
    fun `counts a yesterday check-in as a sticky milestone`() {
        store.startChecklist()
        runBlocking { checkInRepository.save(checkIn(today.minusDays(1))) }
        val viewModel = viewModel()

        val state = runBlocking {
            withTimeout(5_000) { viewModel.uiState.first { !it.isLoading && it.hasCheckedIn } }
        }

        assertThat(state.hasCheckedIn).isTrue()
        assertThat(state.showCheckInTip).isFalse()
        assertThat(state.shouldShow).isTrue()
    }

    @Test
    fun `a pending tip survives checklist completion`() {
        store.startChecklist()
        runBlocking {
            activityRepository.saveImportedActivity(activity(), "sha")
            checkInRepository.save(checkIn(today))
        }
        tips.markPending(FirstRunTipIds.CHECK_IN)
        val viewModel = viewModel()

        val state = runBlocking {
            withTimeout(5_000) {
                viewModel.uiState.first { !it.isLoading && it.completed }
            }
        }

        assertThat(state.shouldShow).isFalse()
        assertThat(state.showCheckInTip).isTrue()
    }

    @Test
    fun `refresh picks up a tip armed after the screen opened`() {
        store.startChecklist()
        val viewModel = viewModel()
        runBlocking { withTimeout(5_000) { viewModel.uiState.first { !it.isLoading } } }
        assertThat(viewModel.uiState.value.showCheckInTip).isFalse()

        tips.markPending(FirstRunTipIds.CHECK_IN)
        viewModel.refresh()

        assertThat(viewModel.uiState.value.showCheckInTip).isTrue()
    }

    @Test
    fun `health never blocks completion`() {
        store.startChecklist()
        runBlocking {
            checkInRepository.save(checkIn(today))
            activityRepository.saveImportedActivity(activity(), "sha")
        }
        val viewModel = viewModel(healthConnected = false)

        val state = runBlocking {
            withTimeout(5_000) {
                viewModel.uiState.first { !it.isLoading && it.completed }
            }
        }

        assertThat(state.healthConnected).isFalse()
        assertThat(state.shouldShow).isFalse()
    }

    @Test
    fun `dismiss hides and persists`() {
        store.startChecklist()
        val viewModel = viewModel()
        runBlocking { withTimeout(5_000) { viewModel.uiState.first { !it.isLoading } } }

        viewModel.dismiss()

        assertThat(viewModel.uiState.value.shouldShow).isFalse()
        assertThat(store.isChecklistDismissed()).isTrue()
        val reloaded = viewModel()
        runBlocking { withTimeout(5_000) { reloaded.uiState.first { !it.isLoading } } }
        assertThat(reloaded.uiState.value.shouldShow).isFalse()
    }

    @Test
    fun `completion survives a new instance`() {
        store.startChecklist()
        runBlocking {
            checkInRepository.save(checkIn(today))
            activityRepository.saveImportedActivity(activity(), "sha")
        }
        val viewModel = viewModel()
        runBlocking {
            withTimeout(5_000) {
                viewModel.uiState.first { !it.isLoading && it.completed }
            }
        }

        val reloaded = viewModel()
        val state = runBlocking {
            withTimeout(5_000) { reloaded.uiState.first { !it.isLoading } }
        }

        assertThat(state.completed).isTrue()
        assertThat(state.shouldShow).isFalse()
    }

    @Test
    fun `reopen shows the milestones again`() {
        store.startChecklist()
        runBlocking {
            checkInRepository.save(checkIn(today))
            activityRepository.saveImportedActivity(activity(), "sha")
        }
        val viewModel = viewModel()
        runBlocking {
            withTimeout(5_000) {
                viewModel.uiState.first { !it.isLoading && it.completed }
            }
        }

        store.reopenChecklist()
        val reopened = viewModel()
        val state = runBlocking {
            withTimeout(5_000) { reopened.uiState.first { !it.isLoading } }
        }

        assertThat(state.milestones).isEqualTo(2)
        assertThat(state.shouldShow).isTrue()
    }

    @Test
    fun `manual reopen shows a checklist that was never seeded`() {
        store.reopenChecklist()
        val viewModel = viewModel()

        val state = runBlocking {
            withTimeout(5_000) { viewModel.uiState.first { !it.isLoading } }
        }

        assertThat(state.started).isTrue()
        assertThat(state.shouldShow).isTrue()
    }

    @Test
    fun `reopened checklist with a pending milestone completes on the new success`() {
        store.startChecklist()
        runBlocking { activityRepository.saveImportedActivity(activity(), "sha") }
        store.reopenChecklist()
        val viewModel = viewModel()
        val initial = runBlocking {
            withTimeout(5_000) { viewModel.uiState.first { !it.isLoading } }
        }

        assertThat(initial.milestones).isEqualTo(1)
        assertThat(initial.shouldShow).isTrue()

        runBlocking { checkInRepository.save(checkIn(today)) }
        val completed = runBlocking {
            withTimeout(5_000) { viewModel.uiState.first { it.completed } }
        }

        assertThat(completed.shouldShow).isFalse()
    }

    @Test
    fun `refresh picks up an external reopen`() {
        store.startChecklist()
        val viewModel = viewModel()
        runBlocking { withTimeout(5_000) { viewModel.uiState.first { !it.isLoading } } }
        viewModel.dismiss()
        assertThat(viewModel.uiState.value.shouldShow).isFalse()

        store.reopenChecklist()
        viewModel.refresh()

        assertThat(viewModel.uiState.value.shouldShow).isTrue()
    }

    @Test
    fun `refresh keeps an already complete replay visible`() {
        store.startChecklist()
        runBlocking {
            checkInRepository.save(checkIn(today))
            activityRepository.saveImportedActivity(activity(), "sha")
        }
        val viewModel = viewModel()
        runBlocking {
            withTimeout(5_000) { viewModel.uiState.first { it.completed } }
        }

        store.reopenChecklist()
        viewModel.refresh()

        assertThat(viewModel.uiState.value.shouldShow).isTrue()
        assertThat(viewModel.uiState.value.completed).isFalse()
    }

    private fun viewModel(healthConnected: Boolean = false): FirstRunChecklistViewModel = FirstRunChecklistViewModel(
        checkInRepository = checkInRepository,
        activityRepository = activityRepository,
        healthSource = FakeChecklistHealthSource(healthConnected),
        store = store,
        metrics = metrics,
        tips = tips,
    ).also { currentViewModel = it }

    private fun checkIn(date: LocalDate) = DailyCheckIn(
        date,
        sleepQuality = 4,
        fatigue = 2,
        soreness = 1,
        stress = 2,
    )

    private fun activity() = ImportedActivity(
        source = ActivitySource.FIT,
        sport = Sport.RUNNING,
        startTime = today.atTime(7, 0).atZone(zone).toInstant(),
        durationSec = 1_800,
        distanceM = 5_000.0,
        averageHeartRate = 150,
        averagePace = Pace.fromSecondsPerKm(360),
    )
}

private class FakeChecklistHealthSource(private val connected: Boolean) : HealthDailySource {
    override val requiredPermissions: Set<String> = setOf("sleep")

    override suspend fun status(): HealthConnectStatus = HealthConnectStatus.AVAILABLE

    override suspend fun grantedPermissions(): Set<String> = if (connected) requiredPermissions else emptySet()

    override suspend fun read(from: LocalDate, to: LocalDate, zoneId: ZoneId): HealthConnectReadResult =
        HealthConnectReadResult(days = emptyList(), missingPermissions = emptySet())
}
