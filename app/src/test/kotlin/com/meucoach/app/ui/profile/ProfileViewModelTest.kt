package com.meucoach.app.ui.profile

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.meucoach.app.application.UndoRaceAutoCompletion
import com.meucoach.app.firstrun.FirstRunTipIds
import com.meucoach.app.firstrun.FirstRunTipStore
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
import com.meucoach.core.data.repository.NewRaceEvent
import com.meucoach.core.data.repository.ProfileRepository
import com.meucoach.core.data.repository.RaceEventRepository
import com.meucoach.core.data.repository.SaveActivityResult
import com.meucoach.core.data.repository.TrainingPlanRepository
import com.meucoach.core.model.ActivityModality
import com.meucoach.core.model.ActivitySample
import com.meucoach.core.model.ActivitySource
import com.meucoach.core.model.AthleteProfile
import com.meucoach.core.model.DailyMetrics
import com.meucoach.core.model.DailyMetricsSource
import com.meucoach.core.model.ImportedActivity
import com.meucoach.core.model.ModalitySource
import com.meucoach.core.model.Pace
import com.meucoach.core.model.RaceDistance
import com.meucoach.core.model.Sex
import com.meucoach.core.model.Sport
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
    private lateinit var firstRunTips: FirstRunTipStore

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
        firstRunTips = FirstRunTipStore(context, prefsName = "profile-tips-${System.nanoTime()}")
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

    @Test
    fun `imported activity above the profile max heart rate offers an update without changing it`() {
        runBlocking {
            profileRepository.saveProfile(profile(maxHeartRateObserved = 185))
            activities.saveImportedActivity(
                importedRun(maxHeartRate = 186),
                sourceFileSha256 = "sha-peak-186",
            )
            val viewModel = viewModel()

            val offered = awaitState(viewModel) { it.maxHeartRateOffer?.observedBpm == 186 }

            assertThat(offered.profile?.maxHeartRateObserved).isEqualTo(185)
            assertThat(offered.maxHeartRateOffer?.currentBpm).isEqualTo(185)
            assertThat(profileRepository.getProfile()?.maxHeartRateObserved).isEqualTo(185)

            viewModel.confirmMaxHeartRateUpdate()
            val updated = awaitState(viewModel) { it.profile?.maxHeartRateObserved == 186 }
            assertThat(updated.maxHeartRateOffer).isNull()
            assertThat(profileRepository.getProfile()?.maxHeartRateObserved).isEqualTo(186)
        }
    }

    @Test
    fun `dismissing the max heart rate offer keeps the profile untouched`() {
        runBlocking {
            profileRepository.saveProfile(profile(maxHeartRateObserved = 185))
            activities.saveImportedActivity(importedRun(maxHeartRate = 186), sourceFileSha256 = "sha-peak-186")
            val viewModel = viewModel()
            awaitState(viewModel) { it.maxHeartRateOffer?.observedBpm == 186 }

            viewModel.dismissMaxHeartRateOffer()

            val state = awaitState(viewModel) { it.maxHeartRateOffer == null }
            assertThat(state.profile?.maxHeartRateObserved).isEqualTo(185)
            assertThat(profileRepository.getProfile()?.maxHeartRateObserved).isEqualTo(185)
        }
    }

    @Test
    fun `recent resting heart rate divergence offers an update and only saves on confirmation`() {
        runBlocking {
            profileRepository.saveProfile(profile(restingHeartRate = 55))
            metricsRepository.saveAll(
                listOf(50.0, 50.0, 50.0, 50.0, 50.0, 51.0).mapIndexed { index, value ->
                    DailyMetrics(
                        date = today.minusDays((5 - index).toLong()),
                        restingHeartRate = value,
                        source = DailyMetricsSource.HEALTH_CONNECT,
                    )
                },
            )
            val viewModel = viewModel()

            val offered = awaitState(viewModel) { it.restingHeartRateOffer != null }

            assertThat(offered.restingHeartRateOffer?.proposedBpm).isEqualTo(50)
            assertThat(offered.restingHeartRateOffer?.days).isEqualTo(6)
            assertThat(offered.profile?.restingHeartRate).isEqualTo(55)
            assertThat(profileRepository.getProfile()?.restingHeartRate).isEqualTo(55)

            viewModel.confirmRestingHeartRateUpdate()
            val updated = awaitState(viewModel) { it.profile?.restingHeartRate == 50 }
            assertThat(updated.restingHeartRateOffer).isNull()
            assertThat(profileRepository.getProfile()?.restingHeartRate).isEqualTo(50)
        }
    }

    @Test
    fun `dismissing the resting heart rate offer keeps the profile untouched`() {
        runBlocking {
            profileRepository.saveProfile(profile(restingHeartRate = 55))
            metricsRepository.saveAll(
                listOf(50.0, 50.0, 50.0).mapIndexed { index, value ->
                    DailyMetrics(
                        date = today.minusDays((2 - index).toLong()),
                        restingHeartRate = value,
                        source = DailyMetricsSource.HEALTH_CONNECT,
                    )
                },
            )
            val viewModel = viewModel()
            awaitState(viewModel) { it.restingHeartRateOffer != null }

            viewModel.dismissRestingHeartRateOffer()

            val state = awaitState(viewModel) { it.restingHeartRateOffer == null }
            assertThat(state.profile?.restingHeartRate).isEqualTo(55)
            assertThat(profileRepository.getProfile()?.restingHeartRate).isEqualTo(55)
        }
    }

    @Test
    fun `an eligible sustained run arms the calibration hint in the profile`() {
        runBlocking {
            profileRepository.saveProfile(profile())
            activities.saveImportedActivity(sustainedRun(), "sha-sustained")

            val state = awaitState(viewModel()) { it.showCalibrationHint }

            assertThat(state.showCalibrationHint).isTrue()
            assertThat(firstRunTips.isDue(FirstRunTipIds.CALIBRATION_HINT)).isTrue()
        }
    }

    @Test
    fun `a run without heart-rate samples does not arm the calibration hint`() {
        runBlocking {
            profileRepository.saveProfile(profile())
            activities.saveImportedActivity(importedRun(maxHeartRate = 190), "sha-plain")

            val state = awaitLoaded(viewModel())

            assertThat(state.showCalibrationHint).isFalse()
            assertThat(firstRunTips.isPending(FirstRunTipIds.CALIBRATION_HINT)).isFalse()
        }
    }

    @Test
    fun `race activity options skip runs without distance`() {
        runBlocking {
            profileRepository.saveProfile(profile())
            raceEvents.create(
                NewRaceEvent(
                    distance = RaceDistance(5_000.0),
                    targetDate = today,
                ),
            )
            val start = today.atTime(10, 0).atZone(zone).toInstant()
            val noDistance = activities.saveImportedActivity(
                ImportedActivity(
                    source = ActivitySource.FIT,
                    sport = Sport.RUNNING,
                    startTime = start,
                    durationSec = 1_800,
                    distanceM = null,
                ),
                sourceFileSha256 = "sha-no-distance",
            ) as SaveActivityResult.Saved
            val withDistance = activities.saveImportedActivity(
                ImportedActivity(
                    source = ActivitySource.FIT,
                    sport = Sport.RUNNING,
                    startTime = start.plusSeconds(60),
                    durationSec = 1_800,
                    distanceM = 5_000.0,
                    averagePace = Pace.fromSecondsPerKm(360),
                ),
                sourceFileSha256 = "sha-with-distance",
            ) as SaveActivityResult.Saved

            val state = awaitState(viewModel()) { it.raceActivities.size == 1 }

            assertThat(state.raceActivities).hasSize(1)
            assertThat(state.raceActivities.single().title).isEqualTo("Corrida · 5,0 km")
            assertThat(state.raceActivities.single().id).isEqualTo(withDistance.id)
            assertThat(state.raceActivities.single().id).isNotEqualTo(noDistance.id)
        }
    }

    private fun sustainedRun() = ImportedActivity(
        source = ActivitySource.GPX,
        sport = Sport.RUNNING,
        startTime = today.minusDays(1).atTime(10, 0).atZone(zone).toInstant(),
        durationSec = 1_800,
        distanceM = 5_000.0,
        averageHeartRate = 160,
        maxHeartRate = 168,
        averagePace = Pace.fromSecondsPerKm(360),
        modality = ActivityModality.OUTDOOR,
        modalitySource = ModalitySource.PARSER,
        samples = (0..60).map { index ->
            ActivitySample(
                offsetSec = index * 30,
                latitude = -5.790 + index * 0.00003,
                longitude = -35.210,
                heartRate = 160 + (if (index % 3 == 0) 1 else 0),
            )
        },
    )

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
        executions = com.meucoach.core.data.repository.SessionExecutionRepository(database),
        undoRaceAutoCompletion = UndoRaceAutoCompletion(
            raceEvents,
            RaceAutoCompletionStore(context, prefsName = "profile-declines-${System.nanoTime()}"),
        ),
        timeProvider = timeProvider,
        tutorialStore = tutorialStore,
        firstRunTips = firstRunTips,
    )

    private fun profile(restingHeartRate: Int? = 55, maxHeartRateObserved: Int? = 185) = AthleteProfile(
        id = "athlete-1",
        birthDate = LocalDate.of(1988, 1, 1),
        sex = Sex.MALE,
        restingHeartRate = restingHeartRate,
        maxHeartRateObserved = maxHeartRateObserved,
        timezone = zone.id,
    )

    private fun importedRun(maxHeartRate: Int) = ImportedActivity(
        source = ActivitySource.GPX,
        sport = Sport.RUNNING,
        startTime = today.minusDays(1).atTime(10, 0).atZone(zone).toInstant(),
        durationSec = 1_800,
        distanceM = 5_000.0,
        averageHeartRate = 160,
        maxHeartRate = maxHeartRate,
        averagePace = Pace.fromSecondsPerKm(360),
        modality = ActivityModality.OUTDOOR,
        modalitySource = ModalitySource.PARSER,
    )

    private class FakeHealthSource : HealthDailySource {
        override val requiredPermissions: Set<String> = setOf("sleep")

        override suspend fun status(): HealthConnectStatus = HealthConnectStatus.AVAILABLE

        override suspend fun grantedPermissions(): Set<String> = requiredPermissions

        override suspend fun read(from: LocalDate, to: LocalDate, zoneId: ZoneId): HealthConnectReadResult =
            HealthConnectReadResult(days = emptyList(), missingPermissions = emptySet())
    }
}
