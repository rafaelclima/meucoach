package com.meucoach.app.ui.profile

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.meucoach.app.application.EvaluateReplan
import com.meucoach.app.application.EvaluateReplanResult
import com.meucoach.app.application.ReplanContextBuilder
import com.meucoach.app.application.TrainingSignalSource
import com.meucoach.app.application.UndoRaceAutoCompletion
import com.meucoach.app.firstrun.FirstRunTipIds
import com.meucoach.app.firstrun.FirstRunTipStore
import com.meucoach.app.importer.RaceAutoCompletionStore
import com.meucoach.app.replan.ProfilePlanEvaluationStore
import com.meucoach.app.time.FakeTimeProvider
import com.meucoach.app.ui.tutorial.TutorialStore
import com.meucoach.core.data.db.MeuCoachDatabase
import com.meucoach.core.data.health.HealthConnectReadResult
import com.meucoach.core.data.health.HealthConnectStatus
import com.meucoach.core.data.health.HealthDailySource
import com.meucoach.core.data.health.HealthSyncStore
import com.meucoach.core.data.repository.ActivityRepository
import com.meucoach.core.data.repository.CheckInRepository
import com.meucoach.core.data.repository.DailyMetricsRepository
import com.meucoach.core.data.repository.NewRaceEvent
import com.meucoach.core.data.repository.ProfileRepository
import com.meucoach.core.data.repository.RaceEventOutcome
import com.meucoach.core.data.repository.RaceEventRepository
import com.meucoach.core.data.repository.SaveActivityResult
import com.meucoach.core.data.repository.SessionExecutionRepository
import com.meucoach.core.data.repository.TrainingPlanRepository
import com.meucoach.core.data.start.StartToRunStore
import com.meucoach.core.domain.prescription.CompletedRace
import com.meucoach.core.domain.prescription.PlannedSession
import com.meucoach.core.domain.prescription.RacePlan
import com.meucoach.core.domain.prescription.RecoveryWindow
import com.meucoach.core.domain.prescription.WeeklyPlan
import com.meucoach.core.domain.prescription.WorkoutType
import com.meucoach.core.domain.replan.PlanEvaluationCheckpoint
import com.meucoach.core.domain.replan.PlanReplanner
import com.meucoach.core.domain.replan.PlanningFingerprints
import com.meucoach.core.domain.replan.ReplanCause
import com.meucoach.core.domain.replan.ReplanTrigger
import com.meucoach.core.model.ActivityModality
import com.meucoach.core.model.ActivitySample
import com.meucoach.core.model.ActivitySource
import com.meucoach.core.model.DailyCheckIn
import com.meucoach.core.model.DailyMetrics
import com.meucoach.core.model.DailyMetricsSource
import com.meucoach.core.model.DataConfidence
import com.meucoach.core.model.Experience
import com.meucoach.core.model.ImportedActivity
import com.meucoach.core.model.ModalitySource
import com.meucoach.core.model.Pace
import com.meucoach.core.model.RaceCompletionSource
import com.meucoach.core.model.RaceDistance
import com.meucoach.core.model.RaceStatus
import com.meucoach.core.model.Sport
import com.meucoach.core.model.WeeklyAvailability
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
import java.time.temporal.TemporalAdjusters

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ProfileViewModelTest {
    private val dispatcher = UnconfinedTestDispatcher()
    private val today = LocalDate.of(2026, 11, 2)
    private val zone = ZoneId.of("America/Sao_Paulo")

    // Fixture clock keeps the repository's defensive today aligned with the ViewModel day.
    private val clock = Clock.fixed(today.atTime(12, 0).atZone(zone).toInstant(), zone)

    private lateinit var context: Context
    private lateinit var database: MeuCoachDatabase
    private lateinit var tutorialStore: TutorialStore
    private lateinit var profileRepository: ProfileRepository
    private lateinit var metricsRepository: DailyMetricsRepository
    private lateinit var activities: ActivityRepository
    private lateinit var raceEvents: RaceEventRepository
    private lateinit var planRepository: TrainingPlanRepository
    private lateinit var checkIns: CheckInRepository
    private lateinit var evaluateReplan: EvaluateReplan
    private lateinit var planEvaluations: ProfilePlanEvaluationStore
    private lateinit var healthSource: HealthDailySource
    private lateinit var healthSyncStore: HealthSyncStore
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
        raceEvents = RaceEventRepository(database, clock)
        planRepository = TrainingPlanRepository(database)
        checkIns = CheckInRepository(database)
        healthSource = FakeHealthSource()
        healthSyncStore = HealthSyncStore(context, prefsName = "profile-health-${System.nanoTime()}")
        firstRunTips = FirstRunTipStore(context, prefsName = "profile-tips-${System.nanoTime()}")
        timeProvider = FakeTimeProvider(
            instant = today.atTime(12, 0).atZone(zone).toInstant(),
            zone = zone,
        )
        val executions = SessionExecutionRepository(database)
        val contexts = ReplanContextBuilder(
            plans = planRepository,
            profiles = profileRepository,
            checkIns = checkIns,
            signals = TrainingSignalSource(
                checkIns = checkIns,
                metrics = metricsRepository,
                activities = activities,
                executions = executions,
            ),
            raceEvents = raceEvents,
            timeProvider = timeProvider,
            startToRunStore = StartToRunStore(context),
        )
        evaluateReplan = EvaluateReplan(contexts, planRepository)
        planEvaluations = ProfilePlanEvaluationStore()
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
    fun `a calibrated profile does not arm the calibration hint`() {
        runBlocking {
            profileRepository.saveProfile(planningProfile())
            activities.saveImportedActivity(sustainedRun(), "sha-calibrated-profile")

            val state = awaitLoaded(viewModel())

            assertThat(state.showCalibrationHint).isFalse()
            assertThat(firstRunTips.isPending(FirstRunTipIds.CALIBRATION_HINT)).isFalse()
        }
    }

    @Test
    fun `without any candidate activity the calibration hint stays off`() {
        runBlocking {
            profileRepository.saveProfile(profile())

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

    @Test
    fun `saving a race event publishes a RACE_CHANGED suggestion and increments the tick`(): Unit = runBlocking {
        seedPlanningWeek()
        capturePlanningBaseline(emptyRaceContextHash())
        val viewModel = viewModel()
        awaitLoaded(viewModel)

        viewModel.saveRaceEvent(RaceDistance.TEN_K, today.plusDays(5), 3_000)
        val state = awaitState(viewModel) {
            it.planEvaluationTick == 1L &&
                it.raceSuccessTick == 1L &&
                !it.isRaceActionApplying &&
                it.raceMessage == "Prova salva." &&
                it.raceEvents.any { event -> event.status == RaceStatus.PLANNED }
        }

        assertThat(state.raceMessage).isEqualTo("Prova salva.")
        assertThat(state.raceSuccessTick).isEqualTo(1L)
        assertThat(state.isRaceActionApplying).isFalse()
        val published = planEvaluations.result.value
        assertThat(published).isNotNull()
        assertThat(published?.explicit).isFalse()
        val suggestion = published?.result as EvaluateReplanResult.Suggestion
        assertThat(suggestion.suggestion.trigger).isEqualTo(ReplanTrigger.RACE_CHANGED)
        assertThat(suggestion.suggestion.causes).containsExactly(ReplanCause.RACE_CHANGED)
        assertThat(suggestion.diff).isNotEmpty()

        viewModel.saveRaceEvent(RaceDistance.FIVE_K, today.plusDays(6), null)
        val edited = awaitState(viewModel) {
            it.planEvaluationTick == 2L &&
                it.raceSuccessTick == 2L &&
                it.raceEvents.any { event ->
                    event.status == RaceStatus.PLANNED && event.targetDate == today.plusDays(6)
                }
        }

        assertThat(edited.raceMessage).isEqualTo("Prova salva.")
        assertThat(edited.raceSuccessTick).isEqualTo(2L)
        assertThat(planEvaluations.result.value).isNotNull()
    }

    @Test
    fun `cancelling a race event reevaluates and increments the tick`(): Unit = runBlocking {
        seedPlanningWeek()
        val raceDate = today.plusDays(5)
        val created = raceEvents.create(NewRaceEvent(RaceDistance.TEN_K, raceDate, null))
        val event = (created as RaceEventOutcome.Saved).event
        val activeHash = PlanningFingerprints.raceContextHash(RacePlan.from(event), null, setOf(raceDate))
        capturePlanningBaseline(activeHash)
        val viewModel = viewModel()
        awaitState(viewModel) { it.raceEvents.any { it.id == event.id } }

        viewModel.cancelRaceEvent()
        val state = awaitState(viewModel) {
            it.planEvaluationTick == 1L &&
                it.raceSuccessTick == 1L &&
                it.raceEvents.any { it.id == event.id && it.status == RaceStatus.CANCELLED }
        }

        assertThat(state.raceMessage).isEqualTo("Prova cancelada.")
        assertThat(state.raceSuccessTick).isEqualTo(1L)
        assertThat(raceEvents.getById(event.id)?.status).isEqualTo(RaceStatus.CANCELLED)
        assertThat(planEvaluations.result.value).isNotNull()
    }

    @Test
    fun `saving a race event in the past is rejected without writing or ticking`(): Unit = runBlocking {
        profileRepository.saveProfile(planningProfile())
        val viewModel = viewModel()
        awaitLoaded(viewModel)

        viewModel.saveRaceEvent(RaceDistance.TEN_K, today, 3_000)
        val state = awaitState(viewModel) { it.raceMessage == "A prova precisa estar no futuro." }

        assertThat(state.raceSuccessTick).isEqualTo(0L)
        assertThat(state.planEvaluationTick).isEqualTo(0L)
        assertThat(state.isRaceActionApplying).isFalse()
        assertThat(state.raceEvents).isEmpty()
        assertThat(raceEvents.getPlanned()).isNull()
        assertThat(planEvaluations.result.value).isNull()
    }

    @Test
    fun `a race mutation without a persisted week does not crash`(): Unit = runBlocking {
        profileRepository.saveProfile(planningProfile())
        val created = raceEvents.create(NewRaceEvent(RaceDistance.TEN_K, today.plusDays(2), null))
        val event = (created as RaceEventOutcome.Saved).event
        val viewModel = viewModel()
        awaitState(viewModel) { it.raceEvents.any { it.id == event.id } }

        viewModel.noShowRaceEvent()
        val state = awaitState(viewModel) { it.planEvaluationTick == 1L && it.raceSuccessTick == 1L }

        assertThat(state.raceMessage).isEqualTo("Registrado que você não compareceu.")
        assertThat(state.raceSuccessTick).isEqualTo(1L)
        assertThat(raceEvents.getById(event.id)?.status).isEqualTo(RaceStatus.NO_SHOW)
        assertThat(planEvaluations.result.value).isNull()
    }

    @Test
    fun `completing a race event with a linked activity increments the tick and reevaluates`(): Unit = runBlocking {
        profileRepository.saveProfile(planningProfile())
        val created = raceEvents.create(NewRaceEvent(RaceDistance.TEN_K, today.plusDays(2), null))
        val event = (created as RaceEventOutcome.Saved).event
        val savedActivity = activities.saveImportedActivity(
            importedRun(maxHeartRate = 160),
            sourceFileSha256 = "sha-race-linked",
        ) as SaveActivityResult.Saved
        val viewModel = viewModel()
        awaitState(viewModel) { it.raceEvents.any { row -> row.id == event.id } }

        viewModel.completeRaceEvent(savedActivity.id)
        val state = awaitState(viewModel) {
            it.raceSuccessTick == 1L &&
                it.planEvaluationTick == 1L &&
                !it.isRaceActionApplying &&
                it.raceEvents.any { row -> row.id == event.id && row.status == RaceStatus.COMPLETED }
        }

        assertThat(state.raceMessage).isEqualTo("Prova concluída.")
        assertThat(raceEvents.getById(event.id)?.status).isEqualTo(RaceStatus.COMPLETED)
        assertThat(raceEvents.getById(event.id)?.activityId).isEqualTo(savedActivity.id)
    }

    @Test
    fun `completing a race with an unknown activity is rejected without ticking`(): Unit = runBlocking {
        profileRepository.saveProfile(planningProfile())
        val created = raceEvents.create(NewRaceEvent(RaceDistance.TEN_K, today.plusDays(2), null))
        val event = (created as RaceEventOutcome.Saved).event
        val viewModel = viewModel()
        awaitState(viewModel) { it.raceEvents.any { row -> row.id == event.id } }

        viewModel.completeRaceEvent("activity-missing")
        val state = awaitState(viewModel) { it.raceMessage == "Atividade não encontrada ou na lixeira." }

        assertThat(state.raceSuccessTick).isEqualTo(0L)
        assertThat(state.planEvaluationTick).isEqualTo(0L)
        assertThat(state.isRaceActionApplying).isFalse()
        assertThat(raceEvents.getById(event.id)?.status).isEqualTo(RaceStatus.PLANNED)
    }

    @Test
    fun `undoing an auto-completed race triggers evaluation`(): Unit = runBlocking {
        seedPlanningWeek()
        val raceDate = today.plusDays(2)
        val created = raceEvents.create(NewRaceEvent(RaceDistance.TEN_K, raceDate, null))
        val event = (created as RaceEventOutcome.Saved).event
        raceEvents.complete(event.id, source = RaceCompletionSource.AUTO_IMPORT)
        val completedHash = PlanningFingerprints.raceContextHash(
            race = null,
            raceTargetTimeSec = null,
            eventDates = setOf(raceDate),
            recovery = RecoveryWindow(CompletedRace(event.id, event.distance, raceDate)),
        )
        capturePlanningBaseline(completedHash)
        val viewModel = viewModel()
        awaitState(viewModel) {
            it.raceEvents.any { eventRow -> eventRow.id == event.id && eventRow.status == RaceStatus.COMPLETED }
        }

        viewModel.undoAutoCompletedRace(event.id)
        val state = awaitState(viewModel) {
            it.planEvaluationTick == 1L &&
                it.raceSuccessTick == 1L &&
                it.raceEvents.any { eventRow -> eventRow.id == event.id && eventRow.status == RaceStatus.PLANNED }
        }

        assertThat(state.raceMessage).contains("Conclusão automática desfeita")
        assertThat(state.raceSuccessTick).isEqualTo(1L)
        assertThat(planEvaluations.result.value).isNotNull()
    }

    @Test
    fun `a second race action is ignored while the first is in flight`(): Unit = runBlocking {
        profileRepository.saveProfile(planningProfile())
        val viewModel = viewModel()
        awaitLoaded(viewModel)

        viewModel.saveRaceEvent(RaceDistance.TEN_K, today.plusDays(5), 3_000)
        viewModel.saveRaceEvent(RaceDistance.FIVE_K, today.plusDays(6), null)
        val state = awaitState(viewModel) {
            !it.isRaceActionApplying && it.raceEvents.any { event -> event.status == RaceStatus.PLANNED }
        }

        val planned = state.raceEvents.filter { it.status == RaceStatus.PLANNED }
        assertThat(planned).hasSize(1)
        assertThat(planned.single().distance).isEqualTo(RaceDistance.TEN_K)
        assertThat(planned.single().targetDate).isEqualTo(today.plusDays(5))
    }

    @Test
    fun `health stays null until the platform check completes and fills the honest summary`(): Unit = runBlocking {
        profileRepository.saveProfile(profile())
        metricsRepository.saveAll(
            listOf(
                DailyMetrics(
                    date = today.minusDays(1),
                    restingHeartRate = 55.0,
                    source = DailyMetricsSource.HEALTH_CONNECT,
                ),
                DailyMetrics(date = today.minusDays(2), source = DailyMetricsSource.MANUAL),
                DailyMetrics(
                    date = today.plusDays(1),
                    restingHeartRate = 52.0,
                    source = DailyMetricsSource.HEALTH_CONNECT,
                ),
            ),
        )
        healthSyncStore.markSynced(today.atTime(12, 0).atZone(zone).toInstant(), today)
        val viewModel = viewModel()

        val initial = awaitLoaded(viewModel)
        assertThat(initial.health).isNull()
        assertThat(initial.healthCheckFailed).isFalse()
        assertThat(initial.healthLastSyncLabel).isNull()

        viewModel.refreshHealth()
        val loaded = awaitState(viewModel) { it.health != null }

        assertThat(loaded.health?.status).isEqualTo(HealthConnectStatus.AVAILABLE)
        assertThat(loaded.health?.hasPermissions).isTrue()
        assertThat(loaded.health?.storedDays).isEqualTo(1)
        assertThat(loaded.health?.latestMetricDate).isEqualTo(today.minusDays(1))
        assertThat(loaded.healthLastSyncLabel).isEqualTo("Atualizado agora")
    }

    @Test
    fun `health check failure clears the summary and exposes the neutral error state`(): Unit = runBlocking {
        profileRepository.saveProfile(profile())
        val viewModel = viewModel(health = FakeHealthSource(failing = true))
        awaitLoaded(viewModel)

        viewModel.refreshHealth()
        val failed = awaitState(viewModel) { it.healthCheckFailed }

        assertThat(failed.health).isNull()
        assertThat(failed.healthCheckFailed).isTrue()
        assertThat(failed.healthLastSyncLabel).isNull()
    }

    @Test
    fun `refreshHealth checks the platform status exactly once`(): Unit = runBlocking {
        profileRepository.saveProfile(profile())
        val counting = CountingHealthSource()
        val viewModel = viewModel(health = counting)
        awaitLoaded(viewModel)
        val statusBefore = counting.statusCalls
        val grantedBefore = counting.grantedCalls

        viewModel.refreshHealth()
        val loaded = awaitState(viewModel) { it.health != null }

        assertThat(counting.statusCalls - statusBefore).isEqualTo(1)
        assertThat(counting.grantedCalls - grantedBefore).isEqualTo(1)
        assertThat(loaded.health?.status).isEqualTo(HealthConnectStatus.AVAILABLE)
        assertThat(loaded.health?.hasPermissions).isTrue()
    }

    @Test
    fun `plan changes update the cycle overview reactively without refreshHealth`(): Unit = runBlocking {
        seedPlanningWeek()
        raceEvents.create(NewRaceEvent(RaceDistance.TEN_K, today.plusWeeks(4), 3_000))
        val viewModel = viewModel()
        val initial = awaitState(viewModel) { state ->
            state.cycleOverview?.race != null && !state.cycleOverviewError
        }
        assertThat(initial.cycleOverview?.race).isNotNull()

        val nextWeekStart = planningWeekStart().plusWeeks(1)
        planRepository.saveWeek(
            WeeklyPlan(
                weekStart = nextWeekStart,
                sessions = listOf(planned(nextWeekStart.plusDays(1), WorkoutType.QUALITY, 50, "Tempo")),
                weeklyMinutes = 50,
                longRunMinutes = null,
                qualityCount = 1,
                rationale = "Próxima semana.",
                confidence = DataConfidence.MEDIUM,
                ruleIds = listOf("R-PLAN-02"),
                evidenceIds = listOf("EV-SEILER-2010"),
                createdOn = today,
            ),
        )

        val updated = awaitState(viewModel) { state ->
            state.cycleOverview?.weeks?.any { it.isNext && it.plannedMinutes == 50 } == true
        }
        assertThat(updated.health).isNull()
        assertThat(updated.cycleOverviewError).isFalse()
    }

    private suspend fun seedPlanningWeek() {
        profileRepository.saveProfile(planningProfile())
        checkIns.save(DailyCheckIn(date = today, sleepQuality = 4, fatigue = 2, soreness = 1, stress = 2))
        planRepository.saveWeek(
            WeeklyPlan(
                weekStart = planningWeekStart(),
                sessions = listOf(
                    planned(today, WorkoutType.EASY, 40, "Fácil"),
                    planned(today.plusDays(2), WorkoutType.QUALITY, 40, "Tempo"),
                    planned(today.plusDays(5), WorkoutType.LONG, 90, "Longão"),
                ),
                weeklyMinutes = 170,
                longRunMinutes = 90,
                qualityCount = 1,
                rationale = "Semana original.",
                confidence = DataConfidence.MEDIUM,
                ruleIds = listOf("R-PLAN-02", "R-PLAN-03"),
                evidenceIds = listOf("EV-SEILER-2010"),
                createdOn = today,
            ),
        )
    }

    private fun planned(date: LocalDate, type: WorkoutType, durationMin: Int, title: String) = PlannedSession(
        date = date,
        type = type,
        title = title,
        durationMin = durationMin,
        rationale = "Conteúdo.",
        ruleIds = listOf("R-PLAN-02"),
        evidenceIds = listOf("EV-SEILER-2010"),
    )

    private fun planningProfile() = profile().copy(
        experience = Experience.INTERMEDIATE,
        thresholdPace = Pace.fromSecondsPerKm(360),
        lactateThresholdHeartRate = 180,
        weeklyAvailability = WeeklyAvailability(
            mapOf(
                DayOfWeek.MONDAY to 40,
                DayOfWeek.WEDNESDAY to 40,
                DayOfWeek.SATURDAY to 90,
            ),
        ),
    )

    private fun planningWeekStart(): LocalDate = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

    private suspend fun capturePlanningBaseline(raceContextHash: String) {
        val athlete = planningProfile()
        val fingerprint = PlanningFingerprints.of(athlete)
        planRepository.captureEvaluationCheckpoint(
            weekStart = planningWeekStart(),
            expectedVersion = 1,
            checkpoint = PlanEvaluationCheckpoint(
                fingerprintVersion = fingerprint.version,
                fingerprint = fingerprint.hash,
                profileSnapshot = fingerprint.snapshot,
                temporalContextHash = PlanningFingerprints.temporalContextHash(athlete),
                availabilityHash = PlanReplanner.availabilityHash(athlete.weeklyAvailability),
                raceContextHash = raceContextHash,
            ),
        )
    }

    private fun emptyRaceContextHash(): String = PlanningFingerprints.raceContextHash(
        race = null,
        raceTargetTimeSec = null,
        eventDates = emptySet(),
        recovery = null,
    )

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

    private fun viewModel(health: HealthDailySource = healthSource): ProfileViewModel = ProfileViewModel(
        repository = profileRepository,
        metricsRepository = metricsRepository,
        healthSource = health,
        syncStore = healthSyncStore,
        raceEventRepository = raceEvents,
        planRepository = planRepository,
        activities = activities,
        executions = SessionExecutionRepository(database),
        undoRaceAutoCompletion = UndoRaceAutoCompletion(
            raceEvents,
            RaceAutoCompletionStore(context, prefsName = "profile-declines-${System.nanoTime()}"),
        ),
        evaluateReplan = evaluateReplan,
        planEvaluations = planEvaluations,
        timeProvider = timeProvider,
        tutorialStore = tutorialStore,
        firstRunTips = firstRunTips,
    )

    private fun profile(restingHeartRate: Int? = 55, maxHeartRateObserved: Int? = 185) =
        ProfileTestFixtures.profile().copy(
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

    private class CountingHealthSource : HealthDailySource {
        override val requiredPermissions: Set<String> = setOf("sleep")

        var statusCalls = 0
            private set

        var grantedCalls = 0
            private set

        override suspend fun status(): HealthConnectStatus {
            statusCalls++
            return HealthConnectStatus.AVAILABLE
        }

        override suspend fun grantedPermissions(): Set<String> {
            grantedCalls++
            return requiredPermissions
        }

        override suspend fun read(from: LocalDate, to: LocalDate, zoneId: ZoneId): HealthConnectReadResult =
            HealthConnectReadResult(days = emptyList(), missingPermissions = emptySet())
    }

    private class FakeHealthSource(private val failing: Boolean = false) : HealthDailySource {
        override val requiredPermissions: Set<String> = setOf("sleep")

        override suspend fun status(): HealthConnectStatus =
            if (failing) error("health check failed") else HealthConnectStatus.AVAILABLE

        override suspend fun grantedPermissions(): Set<String> = requiredPermissions

        override suspend fun read(from: LocalDate, to: LocalDate, zoneId: ZoneId): HealthConnectReadResult =
            HealthConnectReadResult(days = emptyList(), missingPermissions = emptySet())
    }
}
