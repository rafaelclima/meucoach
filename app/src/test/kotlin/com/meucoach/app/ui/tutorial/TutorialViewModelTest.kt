package com.meucoach.app.ui.tutorial

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.meucoach.app.application.TrainingSignalSource
import com.meucoach.app.application.readinessResult
import com.meucoach.app.firstrun.FirstRunMetricsStore
import com.meucoach.app.health.HealthSyncCoordinator
import com.meucoach.app.health.HealthSyncGate
import com.meucoach.app.time.FakeTimeProvider
import com.meucoach.app.time.weekStart
import com.meucoach.core.data.db.MeuCoachDatabase
import com.meucoach.core.data.health.HealthConnectReadResult
import com.meucoach.core.data.health.HealthConnectStatus
import com.meucoach.core.data.health.HealthDailySource
import com.meucoach.core.data.health.HealthSyncService
import com.meucoach.core.data.health.HealthSyncStore
import com.meucoach.core.data.repository.ActivityRepository
import com.meucoach.core.data.repository.CheckInRepository
import com.meucoach.core.data.repository.DailyMetricsRepository
import com.meucoach.core.data.repository.DailyPrescriptionRepository
import com.meucoach.core.data.repository.NewRaceEvent
import com.meucoach.core.data.repository.ProfileRepository
import com.meucoach.core.data.repository.RaceEventOutcome
import com.meucoach.core.data.repository.RaceEventRepository
import com.meucoach.core.data.repository.SessionExecutionRepository
import com.meucoach.core.data.repository.TrainingPlanRepository
import com.meucoach.core.domain.prescription.ColdStartAllowance
import com.meucoach.core.domain.prescription.DailyPrescription
import com.meucoach.core.domain.prescription.DailyPrescriptionEngine
import com.meucoach.core.domain.prescription.DailyPrescriptionInput
import com.meucoach.core.domain.prescription.WeeklyPlan
import com.meucoach.core.domain.prescription.WeeklyPlanGenerator
import com.meucoach.core.domain.prescription.WeeklyPlanInput
import com.meucoach.core.model.AthleteProfile
import com.meucoach.core.model.GoalType
import com.meucoach.core.model.RaceDistance
import com.meucoach.core.model.Sex
import com.meucoach.core.model.TrainingGoal
import com.meucoach.core.model.WeeklyAvailability
import kotlinx.coroutines.CoroutineScope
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
import java.time.Clock
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class TutorialViewModelTest {
    private val dispatcher = UnconfinedTestDispatcher()

    /** Fixed Monday so the weekly plan always has the Mon/Wed/Sat sessions. */
    private val today = LocalDate.of(2026, 11, 2)
    private val zone = ZoneId.of("America/Sao_Paulo")

    // Fixture clock keeps the repository's defensive today aligned with the tutorial day.
    private val clock = Clock.fixed(today.atTime(12, 0).atZone(zone).toInstant(), zone)
    private val timeProvider = FakeTimeProvider(
        instant = today.atTime(12, 0).atZone(zone).toInstant(),
        zone = zone,
    )
    private lateinit var context: Context
    private lateinit var database: MeuCoachDatabase
    private lateinit var store: TutorialStore
    private lateinit var metrics: FirstRunMetricsStore
    private lateinit var profileRepository: ProfileRepository
    private lateinit var checkInRepository: CheckInRepository
    private lateinit var metricsRepository: DailyMetricsRepository
    private lateinit var activityRepository: ActivityRepository
    private lateinit var planRepository: TrainingPlanRepository
    private lateinit var prescriptionRepository: DailyPrescriptionRepository
    private lateinit var raceEventRepository: RaceEventRepository
    private lateinit var executionRepository: SessionExecutionRepository
    private lateinit var coordinator: HealthSyncCoordinator

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences(TutorialStore.PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
        store = TutorialStore(context)
        metrics = FirstRunMetricsStore(context, prefsName = "tutorial-metrics-${System.nanoTime()}")
        database = Room
            .inMemoryDatabaseBuilder(context, MeuCoachDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        profileRepository = ProfileRepository(database)
        checkInRepository = CheckInRepository(database)
        metricsRepository = DailyMetricsRepository(database)
        activityRepository = ActivityRepository(database)
        planRepository = TrainingPlanRepository(database)
        prescriptionRepository = DailyPrescriptionRepository(database)
        raceEventRepository = RaceEventRepository(database, clock)
        executionRepository = SessionExecutionRepository(database)
    }

    @After
    fun tearDown() {
        database.close()
        Dispatchers.resetMain()
    }

    @Test
    fun `starts unseen when the intro was never completed`() {
        val viewModel = viewModel()
        awaitLoaded(viewModel)

        assertThat(viewModel.uiState.value.seen).isFalse()
    }

    @Test
    fun `starts seen when the intro was already completed`() {
        store.markIntroDone()
        val viewModel = viewModel()
        awaitLoaded(viewModel)

        assertThat(viewModel.uiState.value.seen).isTrue()
    }

    @Test
    fun `an older completed intro stays seen without marking the current version`() {
        seedLegacyIntro(version = 2)
        val viewModel = viewModel()
        awaitLoaded(viewModel)

        assertThat(viewModel.uiState.value.seen).isTrue()
        assertThat(store.introVersion()).isEqualTo(2)
        assertThat(store.isIntroUpdateAvailable()).isTrue()
    }

    @Test
    fun `completing the replay records the current intro version`() {
        seedLegacyIntro(version = 2)
        val viewModel = viewModel()
        awaitLoaded(viewModel)

        viewModel.markSeen()

        assertThat(store.introVersion()).isEqualTo(TutorialStore.CURRENT_INTRO_VERSION)
        assertThat(store.isIntroUpdateAvailable()).isFalse()
    }

    @Test
    fun `remembers the current step for the return from an action`() {
        val viewModel = viewModel()
        awaitLoaded(viewModel)

        viewModel.onStepChanged(3)

        assertThat(viewModel.uiState.value.step).isEqualTo(3)
    }

    @Test
    fun `restores the last scene from the store`() {
        store.setTourLastScene(2)
        val viewModel = viewModel()
        awaitLoaded(viewModel)

        assertThat(viewModel.uiState.value.scene).isEqualTo(2)
        assertThat(viewModel.uiState.value.step).isEqualTo(3)
    }

    @Test
    fun `scene changes clamp persist and derive the step`() {
        val viewModel = viewModel()
        awaitLoaded(viewModel)

        viewModel.onSceneChanged(9)

        assertThat(viewModel.uiState.value.scene).isEqualTo(4)
        assertThat(viewModel.uiState.value.step).isEqualTo(5)
        assertThat(store.tourLastScene()).isEqualTo(4)
    }

    @Test
    fun `skipping records the scene in local metrics`() {
        val viewModel = viewModel()
        awaitLoaded(viewModel)
        viewModel.onSceneChanged(2)

        viewModel.markSkipped()

        assertThat(metrics.toJson().getInt(FirstRunMetricsStore.KEY_TOUR_SKIPPED_AT_SCENE)).isEqualTo(2)
    }

    @Test
    fun `marking seen persists the flag`() {
        val viewModel = viewModel()
        awaitLoaded(viewModel)

        viewModel.markSeen()

        assertThat(viewModel.uiState.value.seen).isTrue()
        assertThat(store.isIntroDone()).isTrue()
    }

    @Test
    fun `does not generate or persist a plan`() {
        runBlocking { profileRepository.saveProfile(profile()) }
        val viewModel = viewModel()
        settleGate()

        val state = awaitLoaded(viewModel)

        assertThat(state.planPreview).isNull()
        assertThat(state.workoutPreview).isNull()
        assertThat(state.isCompetitionDay).isFalse()
        assertThat(
            runBlocking {
                planRepository.getWeek(today.weekStart())
            },
        ).isNull()
    }

    @Test
    fun `shows the stored week and the persisted prescription`() {
        val saved = profile()
        runBlocking { profileRepository.saveProfile(saved) }
        val plan = seedWeek(saved)
        val prescription = seedPrescription(saved, plan)
        val viewModel = viewModel()
        settleGate()

        val state = awaitLoaded(viewModel)

        assertThat(state.name).isEqualTo("Rafael")
        assertThat(state.goalLabel).isEqualTo("5 km")
        assertThat(state.planPreview).isNotNull
        assertThat(state.planPreview?.sessions?.map { it.title })
            .isEqualTo(plan.sessions.sortedBy { it.date }.map { it.title })
        assertThat(state.workoutPreview?.title).isEqualTo(prescription.title)
        assertThat(state.readinessPreview).isNotNull
        // No second week was generated: the stored one is untouched.
        assertThat(
            runBlocking {
                planRepository.getWeek(today.weekStart())?.sessions?.map { it.title }
            },
        ).isEqualTo(plan.sessions.sortedBy { it.date }.map { it.title })
    }

    @Test
    fun `race day shows the stored week without a training preview`() {
        val saved = profile()
        runBlocking { profileRepository.saveProfile(saved) }
        seedWeek(saved)
        val outcome = runBlocking {
            raceEventRepository.create(
                NewRaceEvent(distance = RaceDistance.FIVE_K, targetDate = today),
            )
        }
        assertThat(outcome).isInstanceOf(RaceEventOutcome.Saved::class.java)
        val viewModel = viewModel()
        settleGate()

        val state = awaitLoaded(viewModel)

        assertThat(state.planPreview).isNotNull
        assertThat(state.workoutPreview).isNull()
        assertThat(state.isCompetitionDay).isTrue()
    }

    @Test
    fun `stays loading while the sync gate is open and nothing is stored`() {
        runBlocking { profileRepository.saveProfile(profile()) }
        // Fresh coordinator: the gate is still Idle, never settled.
        val viewModel = viewModel()

        val state = runBlocking {
            withTimeout(5_000) {
                viewModel.uiState.first { it.name != null }
            }
        }

        assertThat(state.isLoading).isTrue()
        assertThat(state.planPreview).isNull()
        assertThat(state.workoutPreview).isNull()
        assertThat(
            runBlocking {
                planRepository.getWeek(today.weekStart())
            },
        ).isNull()
    }

    @Test
    fun `loads the health connection state`() {
        runBlocking { profileRepository.saveProfile(profile()) }
        val viewModel = viewModel(healthConnected = true)
        settleGate()

        val state = runBlocking {
            withTimeout(5_000) {
                viewModel.uiState.first { !it.isLoading && it.healthConnected }
            }
        }

        assertThat(state.healthConnected).isTrue()
    }

    @Test
    fun `finishing the pager on a settled day starts the spotlights at the first stop`() {
        val viewModel = eligibleViewModel()

        viewModel.markSeen()

        assertThat(viewModel.uiState.value.spotlightState).isEqualTo(TourSpotlightState.RUNNING)
        assertThat(viewModel.uiState.value.spotlightStep).isEqualTo(0)
        assertThat(store.spotlightStep()).isEqualTo(0)
        assertThat(store.isIntroDone()).isTrue()
    }

    @Test
    fun `advancing walks S1 to S4 in order and completes with the local metric`() {
        val viewModel = eligibleViewModel()
        viewModel.markSeen()

        viewModel.advanceSpotlight()
        assertThat(viewModel.uiState.value.spotlightStep).isEqualTo(1)
        assertThat(store.spotlightStep()).isEqualTo(1)
        viewModel.advanceSpotlight()
        assertThat(viewModel.uiState.value.spotlightStep).isEqualTo(2)
        viewModel.advanceSpotlight()
        assertThat(viewModel.uiState.value.spotlightStep).isEqualTo(3)
        assertThat(viewModel.uiState.value.spotlightState).isEqualTo(TourSpotlightState.RUNNING)
        viewModel.advanceSpotlight()

        assertThat(viewModel.uiState.value.spotlightState).isEqualTo(TourSpotlightState.DONE)
        assertThat(viewModel.uiState.value.spotlightStep).isNull()
        assertThat(store.spotlightStep()).isNull()
        assertThat(metrics.toJson().getString(FirstRunMetricsStore.KEY_SPOTLIGHT_COMPLETED_AT)).isNotNull()
    }

    @Test
    fun `skipping the spotlights records seen and the skipped step`() {
        val viewModel = eligibleViewModel()
        viewModel.markSeen()
        viewModel.advanceSpotlight()
        viewModel.advanceSpotlight()

        viewModel.skipSpotlights()

        assertThat(viewModel.uiState.value.spotlightState).isEqualTo(TourSpotlightState.SKIPPED)
        assertThat(viewModel.uiState.value.spotlightStep).isNull()
        assertThat(store.spotlightStep()).isNull()
        assertThat(store.isIntroDone()).isTrue()
        assertThat(metrics.toJson().getInt(FirstRunMetricsStore.KEY_SPOTLIGHT_SKIPPED_AT_STEP)).isEqualTo(2)
        assertThat(metrics.toJson().getString(FirstRunMetricsStore.KEY_SPOTLIGHT_SKIPPED_AT)).isNotNull()
    }

    @Test
    fun `a stale anchor-missing advance does not skip past the current stop`() {
        val viewModel = eligibleViewModel()
        viewModel.markSeen()
        viewModel.advanceSpotlight()

        viewModel.advanceSpotlight(expectedStep = 0)

        assertThat(viewModel.uiState.value.spotlightStep).isEqualTo(1)
    }

    @Test
    fun `spotlights resume at the persisted step after process death`() {
        val saved = profile()
        runBlocking { profileRepository.saveProfile(saved) }
        seedWeek(saved)
        seedPrescription(saved, planRepositoryWeek())
        store.markIntroDone()
        store.setSpotlightStep(2)
        val viewModel = viewModel()
        settleGate()

        val state = awaitLoaded(viewModel)

        assertThat(state.spotlightState).isEqualTo(TourSpotlightState.RUNNING)
        assertThat(state.spotlightStep).isEqualTo(2)
    }

    @Test
    fun `spotlights stay hidden without a stored plan`() {
        runBlocking { profileRepository.saveProfile(profile()) }
        val viewModel = viewModel()
        settleGate()
        awaitLoaded(viewModel)

        viewModel.markSeen()

        assertThat(viewModel.uiState.value.spotlightState).isEqualTo(TourSpotlightState.NOT_SHOWN)
        assertThat(store.spotlightStep()).isNull()
    }

    @Test
    fun `spotlights stay hidden on race day`() {
        val saved = profile()
        runBlocking { profileRepository.saveProfile(saved) }
        seedWeek(saved)
        val outcome = runBlocking {
            raceEventRepository.create(NewRaceEvent(distance = RaceDistance.FIVE_K, targetDate = today))
        }
        assertThat(outcome).isInstanceOf(RaceEventOutcome.Saved::class.java)
        val viewModel = viewModel()
        settleGate()
        awaitLoaded(viewModel)

        viewModel.markSeen()

        assertThat(viewModel.uiState.value.spotlightState).isEqualTo(TourSpotlightState.NOT_SHOWN)
        assertThat(store.spotlightStep()).isNull()
    }

    @Test
    fun `spotlights stay hidden while the sync gate is open`() {
        val saved = profile()
        runBlocking { profileRepository.saveProfile(saved) }
        val plan = seedWeek(saved)
        seedPrescription(saved, plan)
        // Fresh coordinator: the gate never settles, so the day is not settled.
        val viewModel = viewModel()
        val loaded = awaitLoaded(viewModel)

        assertThat(loaded.isSyncingData).isTrue()
        viewModel.markSeen()

        assertThat(viewModel.uiState.value.spotlightState).isEqualTo(TourSpotlightState.NOT_SHOWN)
        assertThat(store.spotlightStep()).isNull()
    }

    @Test
    fun `spotlights stay hidden while the day decision is not settled`() {
        val saved = profile()
        runBlocking { profileRepository.saveProfile(saved) }
        seedWeek(saved)
        val viewModel = viewModel()
        settleGate()
        val loading = runBlocking {
            withTimeout(5_000) { viewModel.uiState.first { it.name != null } }
        }

        assertThat(loading.isLoading).isTrue()
        viewModel.markSeen()

        assertThat(viewModel.uiState.value.spotlightState).isEqualTo(TourSpotlightState.NOT_SHOWN)
        assertThat(store.spotlightStep()).isNull()
    }

    @Test
    fun `start-to-run spotlights run with the start branch exposed`() {
        val saved = profile()
        runBlocking { profileRepository.saveProfile(saved) }
        val plan = seedStartToRunWeek(saved)
        seedStartToRunPrescription(saved, plan)
        val viewModel = viewModel()
        settleGate()
        val loaded = awaitLoaded(viewModel)

        assertThat(loaded.isStartToRun).isTrue()
        viewModel.markSeen()

        assertThat(viewModel.uiState.value.spotlightState).isEqualTo(TourSpotlightState.RUNNING)
        assertThat(viewModel.uiState.value.isStartToRun).isTrue()
    }

    @Test
    fun `skipping the pager never starts the spotlights`() {
        val viewModel = eligibleViewModel()

        viewModel.markSkipped()

        assertThat(viewModel.uiState.value.spotlightState).isEqualTo(TourSpotlightState.SKIPPED)
        assertThat(store.spotlightStep()).isNull()
        assertThat(store.isIntroDone()).isTrue()
    }

    @Test
    fun `finishing resets the scene so a replay starts at the first scene`() {
        val viewModel = viewModel()
        awaitLoaded(viewModel)
        viewModel.onSceneChanged(4)

        viewModel.markSeen()

        assertThat(viewModel.uiState.value.scene).isEqualTo(0)
        assertThat(viewModel.uiState.value.step).isEqualTo(1)
        assertThat(store.tourLastScene()).isEqualTo(0)
        // A replay finish never reopens the activation checklist.
        assertThat(store.isChecklistStarted()).isFalse()
        assertThat(store.isChecklistReopened()).isFalse()
    }

    @Test
    fun `skipping also resets the scene for the next replay`() {
        val viewModel = viewModel()
        awaitLoaded(viewModel)
        viewModel.onSceneChanged(3)

        viewModel.markSkipped()

        assertThat(viewModel.uiState.value.scene).isEqualTo(0)
    }

    private fun eligibleViewModel(): TutorialViewModel {
        val saved = profile()
        runBlocking { profileRepository.saveProfile(saved) }
        val plan = seedWeek(saved)
        seedPrescription(saved, plan)
        val viewModel = viewModel()
        settleGate()
        awaitLoaded(viewModel)
        return viewModel
    }

    private fun planRepositoryWeek(): WeeklyPlan = runBlocking {
        planRepository.getWeek(today.weekStart())
            ?: error("Seeded week missing")
    }

    private fun seedStartToRunWeek(profile: AthleteProfile): WeeklyPlan {
        val readiness = readinessResult(null, emptyList(), today)
        val plan = WeeklyPlanGenerator().generate(
            WeeklyPlanInput(
                profile = profile,
                readiness = readiness,
                weekStart = today.weekStart(),
                today = today,
                startToRunWeek = 1,
            ),
        )
        runBlocking { planRepository.saveWeek(plan) }
        return plan
    }

    private fun seedStartToRunPrescription(profile: AthleteProfile, plan: WeeklyPlan): DailyPrescription {
        val readiness = readinessResult(null, emptyList(), today)
        val planned = plan.sessions.firstOrNull { it.date == today }
        val prescription = DailyPrescriptionEngine().prescribe(
            DailyPrescriptionInput(
                date = today,
                profile = profile,
                readiness = readiness,
                plannedSession = planned,
                plannedSessionId = planned?.let { "${plan.weekStart}-${it.date}" },
                planConfidence = plan.confidence,
                coldStart = ColdStartAllowance.fromProfile(profile, today),
                startToRunWeek = 1,
            ),
        )
        return runBlocking { prescriptionRepository.append(prescription) }
    }

    private fun awaitLoaded(viewModel: TutorialViewModel): TutorialUiState = runBlocking {
        withTimeout(5_000) {
            viewModel.uiState.first { !it.isLoading }
        }
    }

    private fun settleGate() {
        coordinator.syncOnResume()
        runBlocking {
            withTimeout(5_000) {
                coordinator.gate.first { it is HealthSyncGate.Ready || it is HealthSyncGate.Failed }
            }
        }
    }

    private fun seedLegacyIntro(version: Int) {
        context.getSharedPreferences(TutorialStore.PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean("introDone", true)
            .putInt("introVersion", version)
            .commit()
    }

    private fun seedWeek(profile: AthleteProfile): WeeklyPlan {
        val readiness = readinessResult(null, emptyList(), today)
        val plan = WeeklyPlanGenerator().generate(
            WeeklyPlanInput(
                profile = profile,
                readiness = readiness,
                weekStart = today.weekStart(),
                today = today,
            ),
        )
        runBlocking { planRepository.saveWeek(plan) }
        return plan
    }

    private fun seedPrescription(profile: AthleteProfile, plan: WeeklyPlan): DailyPrescription {
        val readiness = readinessResult(null, emptyList(), today)
        val planned = plan.sessions.firstOrNull { it.date == today }
        val prescription = DailyPrescriptionEngine().prescribe(
            DailyPrescriptionInput(
                date = today,
                profile = profile,
                readiness = readiness,
                plannedSession = planned,
                plannedSessionId = planned?.let { "${plan.weekStart}-${it.date}" },
                planConfidence = plan.confidence,
                coldStart = ColdStartAllowance.fromProfile(profile, today),
            ),
        )
        return runBlocking { prescriptionRepository.append(prescription) }
    }

    private fun viewModel(healthConnected: Boolean = false): TutorialViewModel {
        val source = FakeHealthSource(healthConnected)
        val syncStore = HealthSyncStore(context, prefsName = "tutorial-health-${System.nanoTime()}")
        coordinator = HealthSyncCoordinator(
            source = source,
            service = HealthSyncService(
                source = source,
                metricsRepository = metricsRepository,
                profileRepository = profileRepository,
                syncStore = syncStore,
            ),
            store = syncStore,
            scope = CoroutineScope(dispatcher),
        )
        return TutorialViewModel(
            store = store,
            metrics = metrics,
            profileRepository = profileRepository,
            planRepository = planRepository,
            prescriptionRepository = prescriptionRepository,
            raceEventRepository = raceEventRepository,
            signalSource = TrainingSignalSource(
                checkIns = checkInRepository,
                metrics = metricsRepository,
                activities = activityRepository,
                executions = executionRepository,
            ),
            healthSource = source,
            timeProvider = timeProvider,
            healthSyncCoordinator = coordinator,
        )
    }

    private fun profile() = AthleteProfile(
        id = "athlete-1",
        birthDate = LocalDate.of(1988, 1, 1),
        sex = Sex.MALE,
        heightCm = 174.0,
        weightKg = 97.0,
        restingHeartRate = 58,
        maxHeartRateObserved = 187,
        timezone = "America/Sao_Paulo",
        weeklyAvailability = WeeklyAvailability(
            mapOf(DayOfWeek.MONDAY to 40, DayOfWeek.WEDNESDAY to 50, DayOfWeek.SATURDAY to 90),
        ),
        goal = TrainingGoal(type = GoalType.FIVE_K),
        name = "Rafael",
    )
}

private class FakeHealthSource(private val connected: Boolean) : HealthDailySource {
    override val requiredPermissions: Set<String> = setOf("sleep")

    override suspend fun status(): HealthConnectStatus = HealthConnectStatus.AVAILABLE

    override suspend fun grantedPermissions(): Set<String> = if (connected) requiredPermissions else emptySet()

    override suspend fun read(from: LocalDate, to: LocalDate, zoneId: ZoneId): HealthConnectReadResult =
        HealthConnectReadResult(days = emptyList(), missingPermissions = emptySet())
}
