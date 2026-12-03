package com.meucoach.app.ui.profile

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.meucoach.app.application.UndoRaceAutoCompletion
import com.meucoach.app.importer.RaceAutoCompletionStore
import com.meucoach.app.time.FakeTimeProvider
import com.meucoach.app.ui.tutorial.TutorialStore
import com.meucoach.core.data.db.MeuCoachDatabase
import com.meucoach.core.data.health.HealthConnectReadResult
import com.meucoach.core.data.health.HealthConnectStatus
import com.meucoach.core.data.health.HealthDailySource
import com.meucoach.core.data.health.HealthSyncStore
import com.meucoach.core.data.repository.ActivityRepository
import com.meucoach.core.data.repository.DailyMetricsRepository
import com.meucoach.core.data.repository.ProfileRepository
import com.meucoach.core.data.repository.RaceEventRepository
import com.meucoach.core.data.repository.TrainingPlanRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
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
class ProfileViewModelTest {
    private val dispatcher = UnconfinedTestDispatcher()
    private val today = LocalDate.of(2026, 11, 2)
    private val zone = ZoneId.of("America/Sao_Paulo")

    private lateinit var context: Context
    private lateinit var database: MeuCoachDatabase
    private lateinit var tutorialStore: TutorialStore
    private lateinit var profileRepository: ProfileRepository
    private lateinit var metricsRepository: DailyMetricsRepository
    private lateinit var activities: ActivityRepository
    private lateinit var raceEvents: RaceEventRepository
    private lateinit var planRepository: TrainingPlanRepository
    private lateinit var healthSource: HealthDailySource
    private lateinit var timeProvider: FakeTimeProvider

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences(TutorialStore.PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
        tutorialStore = TutorialStore(context)
        database = Room
            .inMemoryDatabaseBuilder(context, MeuCoachDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        profileRepository = ProfileRepository(database)
        metricsRepository = DailyMetricsRepository(database)
        activities = ActivityRepository(database)
        raceEvents = RaceEventRepository(database)
        planRepository = TrainingPlanRepository(database)
        healthSource = FakeHealthSource()
        timeProvider = FakeTimeProvider(
            instant = today.atTime(12, 0).atZone(zone).toInstant(),
            zone = zone,
        )
    }

    @After
    fun tearDown() {
        database.close()
        Dispatchers.resetMain()
    }

    @Test
    fun `an older completed intro offers a non-blocking update`() {
        seedLegacyIntro(version = 2)

        val state = awaitLoaded(viewModel())

        assertThat(state.tutorialUpdateAvailable).isTrue()
        assertThat(tutorialStore.isIntroDone()).isTrue()
        assertThat(tutorialStore.introVersion()).isEqualTo(2)
    }

    @Test
    fun `refreshing clears the update after the current version is seen`() {
        seedLegacyIntro(version = 2)
        val viewModel = viewModel()
        assertThat(awaitLoaded(viewModel).tutorialUpdateAvailable).isTrue()

        tutorialStore.markIntroDone()
        viewModel.refreshTutorial()

        val state = awaitState(viewModel) { !it.tutorialUpdateAvailable }
        assertThat(state.tutorialUpdateAvailable).isFalse()
    }

    private fun awaitLoaded(viewModel: ProfileViewModel): ProfileUiState = awaitState(viewModel)

    private fun awaitState(
        viewModel: ProfileViewModel,
        predicate: (ProfileUiState) -> Boolean = { true },
    ): ProfileUiState = runBlocking {
        withTimeout(5_000) {
            viewModel.uiState.first { !it.isLoading && predicate(it) }
        }
    }

    private fun seedLegacyIntro(version: Int) {
        context.getSharedPreferences(TutorialStore.PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean("introDone", true)
            .putInt("introVersion", version)
            .commit()
    }

    private fun viewModel(): ProfileViewModel = ProfileViewModel(
        repository = profileRepository,
        metricsRepository = metricsRepository,
        healthSource = healthSource,
        syncStore = HealthSyncStore(context, prefsName = "profile-health-${System.nanoTime()}"),
        raceEventRepository = raceEvents,
        planRepository = planRepository,
        activities = activities,
        undoRaceAutoCompletion = UndoRaceAutoCompletion(
            raceEvents,
            RaceAutoCompletionStore(context, prefsName = "profile-declines-${System.nanoTime()}"),
        ),
        timeProvider = timeProvider,
        tutorialStore = tutorialStore,
    )

    private class FakeHealthSource : HealthDailySource {
        override val requiredPermissions: Set<String> = setOf("sleep")

        override suspend fun status(): HealthConnectStatus = HealthConnectStatus.AVAILABLE

        override suspend fun grantedPermissions(): Set<String> = requiredPermissions

        override suspend fun read(from: LocalDate, to: LocalDate, zoneId: ZoneId): HealthConnectReadResult =
            HealthConnectReadResult(days = emptyList(), missingPermissions = emptySet())
    }
}
