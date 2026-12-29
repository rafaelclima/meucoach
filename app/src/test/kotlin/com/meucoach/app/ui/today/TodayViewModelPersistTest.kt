package com.meucoach.app.ui.today

import android.content.Context
import android.os.Looper
import androidx.lifecycle.viewModelScope
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.meucoach.app.application.CompleteSession
import com.meucoach.app.application.GetTodayDecision
import com.meucoach.app.application.GetTodayPrescription
import com.meucoach.app.application.GradeWorkoutUseCase
import com.meucoach.app.application.ReplaceManualCompletion
import com.meucoach.app.application.ReplanContextBuilder
import com.meucoach.app.application.StartToRunCoordinator
import com.meucoach.app.application.TrainingSignalSource
import com.meucoach.app.application.UndoRaceAutoCompletion
import com.meucoach.app.application.UpgradeWeekOnOpening
import com.meucoach.app.health.HealthSyncCoordinator
import com.meucoach.app.health.HealthSyncGate
import com.meucoach.app.importer.RaceAutoCompletionStore
import com.meucoach.app.time.FakeTimeProvider
import com.meucoach.app.time.TimeProvider
import com.meucoach.app.weather.TreadmillHeatOverrideStore
import com.meucoach.app.weather.WeatherOptInStore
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
import com.meucoach.core.data.repository.RaceEventRepository
import com.meucoach.core.data.repository.SaveActivityResult
import com.meucoach.core.data.repository.SessionExecutionRepository
import com.meucoach.core.data.repository.TrainingPlanRepository
import com.meucoach.core.data.start.StartToRunStore
import com.meucoach.core.data.weather.WeatherApi
import com.meucoach.core.data.weather.WeatherFetchResult
import com.meucoach.core.data.weather.WeatherRepository
import com.meucoach.core.data.weather.WeatherRequest
import com.meucoach.core.domain.feedback.WorkoutStars
import com.meucoach.core.domain.prescription.HeatSource
import com.meucoach.core.model.ActivityModality
import com.meucoach.core.model.ActivitySource
import com.meucoach.core.model.AthleteProfile
import com.meucoach.core.model.DailyCheckIn
import com.meucoach.core.model.ImportedActivity
import com.meucoach.core.model.ModalitySource
import com.meucoach.core.model.Pace
import com.meucoach.core.model.RaceDistance
import com.meucoach.core.model.Sex
import com.meucoach.core.model.Sport
import com.meucoach.core.model.WeatherSnapshot
import com.meucoach.core.model.WeatherSource
import com.meucoach.core.model.WeeklyAvailability
import com.meucoach.core.model.weatherLocationKey
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.TestDispatcher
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
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class TodayViewModelPersistTest {
    // Fresh dispatcher (and scheduler) per test: a shared scheduler leaked
    // advanced virtual time and pending gate timeouts between tests, which
    // surfaced as the intermittent StateFlow timeout under load (T-06).
    private lateinit var dispatcher: TestDispatcher
    private lateinit var database: MeuCoachDatabase
    private lateinit var checkIns: CheckInRepository
    private lateinit var metrics: DailyMetricsRepository
    private lateinit var profiles: ProfileRepository
    private lateinit var activities: ActivityRepository
    private lateinit var plans: TrainingPlanRepository
    private lateinit var prescriptions: DailyPrescriptionRepository
    private lateinit var raceEvents: RaceEventRepository
    private lateinit var weatherOptIn: WeatherOptInStore
    private lateinit var weatherRepository: WeatherRepository
    private lateinit var weatherApi: FakeWeatherApi
    private lateinit var treadmillHeatOverride: TreadmillHeatOverrideStore
    private var nextActivityId = 0
    private val viewModels = mutableListOf<TodayViewModel>()

    @Before
    fun setUp() {
        dispatcher = UnconfinedTestDispatcher()
        Dispatchers.setMain(dispatcher)
        shadowOf(Looper.getMainLooper()).idle()
        val context = ApplicationProvider.getApplicationContext<Context>()
        database =
            Room
                .inMemoryDatabaseBuilder(context, MeuCoachDatabase::class.java)
                .allowMainThreadQueries()
                .build()
        val clock = Clock.fixed(Instant.parse("2026-10-30T12:00:00Z"), ZoneOffset.UTC)
        checkIns = CheckInRepository(database, clock)
        metrics = DailyMetricsRepository(database, clock)
        profiles = ProfileRepository(database, clock)
        activities =
            ActivityRepository(
                database = database,
                clock = clock,
                zoneId = ZoneId.of("America/Sao_Paulo"),
                idGenerator = { "activity-${++nextActivityId}" },
            )
        plans = TrainingPlanRepository(database, clock)
        prescriptions = DailyPrescriptionRepository(database, clock)
        raceEvents = RaceEventRepository(database, clock)
        weatherOptIn = WeatherOptInStore(
            context,
            prefsName = "today-weather-${System.nanoTime()}",
        )
        runBlocking { StartToRunStore(context).reset() }
        weatherApi = FakeWeatherApi()
        weatherRepository = WeatherRepository(
            api = weatherApi,
            dao = database.weatherSnapshotDao(),
            settings = weatherOptIn,
            clock = clock,
        )
        treadmillHeatOverride = TreadmillHeatOverrideStore(
            context,
            prefsName = "today-treadmill-${System.nanoTime()}",
        )
    }

    @After
    fun tearDown() {
        // Cancel the ViewModel scopes before closing the in-memory database: a
        // collection still subscribed to the plan can leave a Room transaction
        // in flight and leak "no current transaction" into the next test.
        viewModels.forEach { it.viewModelScope.cancel() }
        // flowOn(Default) keeps cancelled children resuming on other threads;
        // join them before resetMain/close or they race the dispatcher swap.
        runBlocking {
            viewModels.forEach { it.viewModelScope.coroutineContext[Job]?.children?.toList()?.joinAll() }
        }
        viewModels.clear()
        shadowOf(Looper.getMainLooper()).idle()
        database.close()
        Dispatchers.resetMain()
    }

    @Test
    fun `does not generate a plan while the sync gate is open`(): Unit = runBlocking {
        val coordinator = syncCoordinator()
        val timeProvider = FakeTimeProvider(
            Instant.parse("2026-11-02T12:00:00Z"),
            ZoneId.of("America/Sao_Paulo"),
        )
        val today = timeProvider.currentDate()
        profiles.saveProfile(profile(today))
        checkIns.save(
            DailyCheckIn(today, sleepQuality = 4, fatigue = 2, soreness = 1, stress = 2),
        )

        val viewModel = createViewModel(timeProvider, coordinator, settleGate = false)
        val state = withTimeout(10_000) { viewModel.uiState.first { it.isSyncingData } }

        try {
            assertThat(state.plan.plan).isNull()
            assertThat(database.trainingPlanDao().getAllPlans()).isEmpty()
        } finally {
            coordinator.syncOnResume()
            withTimeout(10_000) {
                coordinator.gate.first { it is HealthSyncGate.Ready || it is HealthSyncGate.Failed }
            }
        }
    }

    @Test
    fun `persists a Sunday preview and reuses it on Monday morning`(): Unit = runBlocking {
        val sundayProvider = FakeTimeProvider(
            Instant.parse("2026-11-01T12:00:00Z"),
            ZoneId.of("America/Sao_Paulo"),
        )
        val sunday = sundayProvider.currentDate()
        val nextMonday = LocalDate.of(2026, 11, 2)
        profiles.saveProfile(profile(sunday))
        checkIns.save(
            DailyCheckIn(sunday, sleepQuality = 4, fatigue = 2, soreness = 1, stress = 2),
        )
        val coordinator = syncCoordinator()
        coordinator.syncOnResume()
        withTimeout(10_000) { coordinator.gate.first { it is HealthSyncGate.Ready } }

        val sundayViewModel = createViewModel(sundayProvider, coordinator, settleGate = false)
        val sundayState = withTimeout(10_000) {
            sundayViewModel.uiState.first { it.plan.nextWeekPlan != null }
        }

        assertThat(sundayState.plan.nextWeekPlan?.weekStart).isEqualTo(nextMonday)
        assertThat(sundayState.plan.nextWeekPlan?.createdOn).isEqualTo(sunday)
        assertThat(plans.getWeek(nextMonday)).isNotNull

        val mondayProvider = FakeTimeProvider(
            Instant.parse("2026-11-02T07:00:00Z"),
            ZoneId.of("America/Sao_Paulo"),
        )
        val mondayViewModel = createViewModel(mondayProvider, coordinator, settleGate = false)
        val mondayState = withTimeout(10_000) {
            mondayViewModel.uiState.first { it.plan.plan?.weekStart == nextMonday }
        }

        assertThat(mondayState.plan.plan?.createdOn).isEqualTo(sunday)
        assertThat(mondayState.plan.nextWeekPlan).isNull()
    }

    @Test
    fun `generates the plan once the sync gate settles ready`(): Unit = runBlocking {
        val coordinator = syncCoordinator()
        val timeProvider = FakeTimeProvider(
            Instant.parse("2026-11-02T12:00:00Z"),
            ZoneId.of("America/Sao_Paulo"),
        )
        val today = timeProvider.currentDate()
        profiles.saveProfile(profile(today))
        checkIns.save(
            DailyCheckIn(today, sleepQuality = 4, fatigue = 2, soreness = 1, stress = 2),
        )
        coordinator.syncOnResume()
        withTimeout(10_000) { coordinator.gate.first { it is HealthSyncGate.Ready } }

        val viewModel = createViewModel(timeProvider, coordinator)
        val state = withTimeout(10_000) {
            viewModel.uiState.first { it.plan.plan != null && it.plan.plan.sessions.isNotEmpty() }
        }

        assertThat(state.isSyncingData).isFalse()
        assertThat(plans.getWeek(state.plan.plan!!.weekStart)).isNotNull
        assertThat(state.plan.plan!!.rationale).doesNotContain("sincronização")
    }

    @Test
    fun `failed gate generates with an explicit incomplete note`(): Unit = runBlocking {
        val coordinator = syncCoordinator(status = HealthConnectStatus.UNAVAILABLE)
        val timeProvider = FakeTimeProvider(
            Instant.parse("2026-11-02T12:00:00Z"),
            ZoneId.of("America/Sao_Paulo"),
        )
        val today = timeProvider.currentDate()
        profiles.saveProfile(profile(today))
        checkIns.save(
            DailyCheckIn(today, sleepQuality = 4, fatigue = 2, soreness = 1, stress = 2),
        )
        coordinator.syncOnResume()
        withTimeout(10_000) { coordinator.gate.first { it is HealthSyncGate.Failed } }

        val viewModel = createViewModel(timeProvider, coordinator)
        val state = withTimeout(10_000) {
            viewModel.uiState.first { it.plan.plan != null && it.plan.plan.sessions.isNotEmpty() }
        }

        assertThat(state.isSyncingData).isFalse()
        assertThat(state.plan.plan!!.rationale).contains("sincronização")
        assertThat(state.plan.plan!!.ruleIds).contains("R-DATA-01")
        assertThat(state.plan.plan!!.evidenceIds).contains("EV-IMPELLIZZERI-2020")
    }

    @Test
    fun `upgrades a stale stored week on opening`(): Unit = runBlocking {
        val coordinator = syncCoordinator()
        val timeProvider = FakeTimeProvider(
            Instant.parse("2026-11-04T12:00:00Z"),
            ZoneId.of("America/Sao_Paulo"),
        )
        val today = timeProvider.currentDate()
        val weekStart = LocalDate.of(2026, 11, 2)
        val friday = weekStart.plusDays(4)
        val sunday = weekStart.plusDays(6)
        profiles.saveProfile(profile(today))
        checkIns.save(
            DailyCheckIn(today, sleepQuality = 4, fatigue = 2, soreness = 1, stress = 2),
        )
        plans.saveWeek(
            com.meucoach.core.domain.prescription.WeeklyPlan(
                weekStart = weekStart,
                sessions = listOf(
                    com.meucoach.core.domain.prescription.PlannedSession(
                        date = today,
                        type = com.meucoach.core.domain.prescription.WorkoutType.EASY,
                        title = "Fácil e conversável",
                        durationMin = 40,
                        rationale = "Base.",
                        ruleIds = listOf("R-PLAN-03"),
                        evidenceIds = listOf("EV-SEILER-2010"),
                    ),
                    com.meucoach.core.domain.prescription.PlannedSession(
                        date = friday,
                        type = com.meucoach.core.domain.prescription.WorkoutType.EASY,
                        title = "Fácil de sexta",
                        durationMin = 60,
                        rationale = "Base.",
                        ruleIds = listOf("R-PLAN-03"),
                        evidenceIds = listOf("EV-SEILER-2010"),
                    ),
                    com.meucoach.core.domain.prescription.PlannedSession(
                        date = sunday,
                        type = com.meucoach.core.domain.prescription.WorkoutType.LONG,
                        title = "Longão",
                        durationMin = 90,
                        rationale = "Base.",
                        ruleIds = listOf("R-PLAN-03"),
                        evidenceIds = listOf("EV-PFITZINGER-2008"),
                    ),
                ),
                weeklyMinutes = 190,
                longRunMinutes = 90,
                qualityCount = 0,
                rationale = "Semana antiga.",
                confidence = com.meucoach.core.model.DataConfidence.MEDIUM,
                ruleIds = listOf("R-PLAN-03"),
                evidenceIds = listOf("EV-PFITZINGER-2008"),
                createdOn = weekStart,
                engineVersion = "weekly-plan-v6",
            ),
        )
        coordinator.syncOnResume()
        withTimeout(10_000) { coordinator.gate.first { it is HealthSyncGate.Ready } }

        val viewModel = createViewModel(timeProvider, coordinator)
        val state = withTimeout(30_000) {
            viewModel.uiState.first {
                it.plan.plan != null && it.plan.plan.sessions.isNotEmpty() && it.completionMessage != null
            }
        }

        assertThat(state.plan.plan!!.sessions.first { it.date == friday }.durationMin).isEqualTo(40)
        val record = plans.getWeekRecord(weekStart)!!
        assertThat(record.version).isEqualTo(2)
        assertThat(record.generatorVersion).isEqualTo(
            com.meucoach.core.domain.prescription.WeeklyPlanGenerator.ENGINE_VERSION,
        )
        assertThat(plans.getLatestRevision(weekStart)!!.trigger)
            .isEqualTo(com.meucoach.core.domain.replan.PlanUpgrade.ENGINE_UPGRADE_TRIGGER)
        assertThat(state.completionMessage).contains("nova versão do coach")
    }

    @Test
    fun `restores the planned quality after the check-in arrives`(): Unit = runBlocking {
        val coordinator = syncCoordinator()
        val timeProvider = FakeTimeProvider(
            Instant.parse("2026-11-03T12:00:00Z"),
            ZoneId.of("America/Sao_Paulo"),
        )
        val today = timeProvider.currentDate()
        val weekStart = LocalDate.of(2026, 11, 2)
        profiles.saveProfile(profile(today, com.meucoach.core.model.Experience.INTERMEDIATE))
        seedReliableLoad(today)
        plans.saveWeek(qualityWeek(today, weekStart))
        coordinator.syncOnResume()
        withTimeout(10_000) { coordinator.gate.first { it is HealthSyncGate.Ready } }

        val viewModel = createViewModel(timeProvider, coordinator)
        // C4-31 (ADR 0044 §2.5): without the check-in the day downgrades the
        // planned quality and shows no "Atualizado" note.
        val downgraded = withTimeout(10_000) {
            viewModel.uiState.first {
                it.workout.prescription?.adjustment ==
                    com.meucoach.core.domain.prescription.PrescriptionAdjustment.DOWNGRADE
            }
        }
        assertThat(downgraded.workout.prescription?.prescribedType)
            .isEqualTo(com.meucoach.core.domain.prescription.WorkoutType.EASY)
        assertThat(downgraded.workout.qualityRestored).isFalse()

        // The check-in arrives before the session is done: the day restores the
        // planned quality in a new version and signals it to the UI.
        checkIns.save(
            DailyCheckIn(today, sleepQuality = 4, fatigue = 2, soreness = 1, stress = 2),
        )
        val restored = withTimeout(10_000) {
            viewModel.uiState.first {
                it.workout.prescription?.adjustment ==
                    com.meucoach.core.domain.prescription.PrescriptionAdjustment.KEEP &&
                    it.workout.prescription?.prescribedType ==
                    com.meucoach.core.domain.prescription.WorkoutType.QUALITY &&
                    it.workout.qualityRestored
            }
        }

        assertThat(restored.workout.qualityRestored).isTrue()
        val versions = prescriptions.getVersions(today)
        assertThat(versions).hasSize(2)
        assertThat(versions.last().adjustment)
            .isEqualTo(com.meucoach.core.domain.prescription.PrescriptionAdjustment.KEEP)
    }

    @Test
    fun `keeps the restored flag off while the quality stays downgraded`(): Unit = runBlocking {
        val coordinator = syncCoordinator()
        val timeProvider = FakeTimeProvider(
            Instant.parse("2026-11-03T12:00:00Z"),
            ZoneId.of("America/Sao_Paulo"),
        )
        val today = timeProvider.currentDate()
        val weekStart = LocalDate.of(2026, 11, 2)
        profiles.saveProfile(profile(today, com.meucoach.core.model.Experience.INTERMEDIATE))
        plans.saveWeek(qualityWeek(today, weekStart))
        coordinator.syncOnResume()
        withTimeout(10_000) { coordinator.gate.first { it is HealthSyncGate.Ready } }

        val viewModel = createViewModel(timeProvider, coordinator)
        val state = withTimeout(10_000) {
            viewModel.uiState.first { it.workout.prescription != null }
        }

        assertThat(state.workout.prescription?.adjustment)
            .isEqualTo(com.meucoach.core.domain.prescription.PrescriptionAdjustment.DOWNGRADE)
        assertThat(state.workout.qualityRestored).isFalse()
    }

    @Test
    fun `leaves a current week untouched on opening`(): Unit = runBlocking {
        val coordinator = syncCoordinator()
        val timeProvider = FakeTimeProvider(
            Instant.parse("2026-11-04T12:00:00Z"),
            ZoneId.of("America/Sao_Paulo"),
        )
        val today = timeProvider.currentDate()
        val weekStart = LocalDate.of(2026, 11, 2)
        val friday = weekStart.plusDays(4)
        profiles.saveProfile(profile(today))
        checkIns.save(
            DailyCheckIn(today, sleepQuality = 4, fatigue = 2, soreness = 1, stress = 2),
        )
        plans.saveWeek(weekWith(today, weekStart))
        coordinator.syncOnResume()
        withTimeout(10_000) { coordinator.gate.first { it is HealthSyncGate.Ready } }

        val viewModel = createViewModel(timeProvider, coordinator)
        val state = withTimeout(10_000) {
            viewModel.uiState.first { it.plan.plan != null && it.plan.plan.sessions.isNotEmpty() }
        }

        assertThat(state.plan.plan!!.sessions.first { it.date == today }.durationMin).isEqualTo(40)
        assertThat(plans.getWeekRecord(weekStart)!!.version).isEqualTo(1)
        assertThat(database.weeklyPlanRevisionDao().getAll()).isEmpty()
        assertThat(state.completionMessage).isNull()
    }

    @Test
    fun `open gate degrades to a noted plan after the timeout`(): Unit = runBlocking {
        val coordinator = syncCoordinator()
        val timeProvider = FakeTimeProvider(
            Instant.parse("2026-11-02T12:00:00Z"),
            ZoneId.of("America/Sao_Paulo"),
        )
        val today = timeProvider.currentDate()
        profiles.saveProfile(profile(today))
        checkIns.save(
            DailyCheckIn(today, sleepQuality = 4, fatigue = 2, soreness = 1, stress = 2),
        )

        val viewModel = createViewModel(timeProvider, coordinator, settleGate = false)
        withTimeout(10_000) { viewModel.uiState.first { it.isSyncingData } }
        dispatcher.scheduler.advanceTimeBy(TodayViewModel.DATA_GATE_TIMEOUT_MS + 1)

        val state = withTimeout(10_000) {
            viewModel.uiState.first { it.plan.plan != null && it.plan.plan.sessions.isNotEmpty() }
        }

        assertThat(state.isSyncingData).isFalse()
        assertThat(state.plan.plan!!.rationale).contains("sincronização")
        assertThat(state.plan.plan!!.ruleIds).contains("R-DATA-01")
    }

    @Test
    fun `generates and persists the current week once`(): Unit = runBlocking {
        val timeProvider = FakeTimeProvider(
            instant = Instant.parse("2026-11-02T12:00:00Z"),
            zone = ZoneId.of("America/Sao_Paulo"),
        )
        val today = timeProvider.currentDate()
        profiles.saveProfile(profile(today))
        checkIns.save(
            DailyCheckIn(today, sleepQuality = 4, fatigue = 2, soreness = 1, stress = 2),
        )

        val viewModel = createViewModel(timeProvider)
        val state = withTimeout(10_000) {
            viewModel.uiState.first { it.plan.plan != null && it.plan.plan.sessions.isNotEmpty() }
        }

        val stored = plans.getWeek(state.plan.plan!!.weekStart)
        assertThat(stored).isNotNull
        assertThat(stored?.sessions).hasSameSizeAs(state.plan.plan.sessions)
        val prescription = prescriptions.getLatest(today)
        assertThat(prescription).isNotNull
        assertThat(prescription?.date).isEqualTo(today)
        assertThat(prescription?.plannedType).isNotNull
        assertThat(state.workout.prescription?.id).isEqualTo(prescription?.id)
    }

    @Test
    fun `uses completed previous week to add a second quality`(): Unit = runBlocking {
        val timeProvider = FakeTimeProvider(
            instant = Instant.parse("2026-10-26T12:00:00Z"),
            zone = ZoneId.of("America/Sao_Paulo"),
        )
        val today = timeProvider.currentDate()
        val weekStart = today.with(
            java.time.temporal.TemporalAdjusters.previousOrSame(java.time.DayOfWeek.MONDAY),
        )
        profiles.saveProfile(profile(today, experience = com.meucoach.core.model.Experience.INTERMEDIATE))
        checkIns.save(
            DailyCheckIn(today, sleepQuality = 4, fatigue = 2, soreness = 1, stress = 2),
        )
        // ADR 0047: the first half of BASE has no quality. Four demonstrated
        // load weeks put the plan in BUILD, where progression can add the
        // second quality.
        (1L..4L).forEach { weeksAgo ->
            plans.saveWeek(previousWeek(weekStart.minusWeeks(weeksAgo)))
        }
        seedLoad(today)

        val viewModel = createViewModel(timeProvider)
        val state = withTimeout(10_000) {
            viewModel.uiState.first { it.plan.plan?.qualityCount == 2 }
        }

        assertThat(state.plan.plan?.qualityCount).isEqualTo(2)
        assertThat(state.plan.plan?.rationale).contains("concluiu pelo menos 80%")
    }

    @Test
    fun `uses the completed volume as the week base`(): Unit = runBlocking {
        val timeProvider = FakeTimeProvider(
            instant = Instant.parse("2026-10-26T12:00:00Z"),
            zone = ZoneId.of("America/Sao_Paulo"),
        )
        val today = timeProvider.currentDate()
        val weekStart = today.with(
            java.time.temporal.TemporalAdjusters.previousOrSame(java.time.DayOfWeek.MONDAY),
        )
        profiles.saveProfile(profile(today, experience = com.meucoach.core.model.Experience.INTERMEDIATE))
        checkIns.save(
            DailyCheckIn(today, sleepQuality = 4, fatigue = 2, soreness = 1, stress = 2),
        )
        plans.saveWeek(previousWeek(weekStart.minusWeeks(1)))
        val zone = ZoneId.of("America/Sao_Paulo")
        val previous = weekStart.minusWeeks(1)
        (0L..3L).forEach { offset ->
            seedRun(previous.plusDays(offset), minutes = 30, zone = zone)
        }
        listOf(8L, 10L, 12L, 14L, 16L, 18L, 20L, 22L, 24L, 27L).forEach { daysAgo ->
            seedRun(today.minusDays(daysAgo), minutes = 30, zone = zone)
        }

        val viewModel = createViewModel(timeProvider)
        val state = withTimeout(10_000) {
            viewModel.uiState.first { it.plan.plan?.rationale?.contains("você fez 120 min") == true }
        }

        // O piso de 45 do longão ancora o corte do alvo de 127; com o strides de
        // segunda (C4-18), o restante cabe em 82 min (20 + 31 + 31),
        // totalizando 127.
        assertThat(state.plan.plan?.weeklyMinutes).isEqualTo(127)
        assertThat(state.plan.plan?.ruleIds).contains("R-PLAN-01")
    }

    @Test
    fun `deloads after three consecutive load weeks from history`(): Unit = runBlocking {
        val timeProvider = FakeTimeProvider(
            instant = Instant.parse("2026-11-02T12:00:00Z"),
            zone = ZoneId.of("America/Sao_Paulo"),
        )
        val today = timeProvider.currentDate()
        val weekStart = today.with(
            java.time.temporal.TemporalAdjusters.previousOrSame(java.time.DayOfWeek.MONDAY),
        )
        profiles.saveProfile(profile(today))
        checkIns.save(
            DailyCheckIn(today, sleepQuality = 4, fatigue = 2, soreness = 1, stress = 2),
        )
        (1L..3L).forEach { weeksAgo ->
            plans.saveWeek(previousWeek(weekStart.minusWeeks(weeksAgo)))
            seedRun(
                weekStart.minusWeeks(weeksAgo).plusDays(1),
                minutes = 30,
                zone = ZoneId.of("America/Sao_Paulo"),
            )
        }

        val viewModel = createViewModel(timeProvider)
        val state = withTimeout(10_000) {
            viewModel.uiState.first { it.plan.plan?.rationale?.contains("Semana de descarga") == true }
        }

        assertThat(state.plan.plan?.ruleIds).contains("R-PLAN-04")
        assertThat(state.plan.plan?.evidenceIds).contains("EV-ISSURIN-2010")
        assertThat(state.plan.plan?.rationale).contains("após 3 semanas", "Etapa: Base")
    }

    @Test
    fun `persists a session swap`(): Unit = runBlocking {
        val today = LocalDate.now()
        val weekStart = today.with(
            java.time.temporal.TemporalAdjusters.previousOrSame(java.time.DayOfWeek.MONDAY),
        )
        profiles.saveProfile(profile(today))
        checkIns.save(
            DailyCheckIn(today, sleepQuality = 4, fatigue = 2, soreness = 1, stress = 2),
        )
        plans.saveWeek(
            previousWeek(weekStart).copy(
                sessions = listOf(
                    com.meucoach.core.domain.prescription.PlannedSession(
                        date = weekStart,
                        type = com.meucoach.core.domain.prescription.WorkoutType.EASY,
                        title = "Fácil",
                        durationMin = 30,
                        rationale = "Base.",
                        ruleIds = listOf("R-ZONE-01"),
                        evidenceIds = listOf("EV-SEILER-2010"),
                    ),
                    com.meucoach.core.domain.prescription.PlannedSession(
                        date = weekStart.plusDays(1),
                        type = com.meucoach.core.domain.prescription.WorkoutType.QUALITY,
                        title = "Tempo",
                        durationMin = 30,
                        rationale = "Qualidade.",
                        ruleIds = listOf("R-PLAN-02"),
                        evidenceIds = listOf("EV-SEILER-2010"),
                    ),
                ),
                weeklyMinutes = 60,
                qualityCount = 1,
            ),
        )

        val viewModel = createViewModel()
        viewModel.swapSession(weekStart, weekStart.plusDays(1), today = weekStart)
        // Event-driven wait on the repository flow instead of polling the
        // database with a real delay (T-06).
        withTimeout(10_000) {
            plans.observeWeek(weekStart).first { week ->
                week?.sessions?.firstOrNull { it.date == weekStart }?.type ==
                    com.meucoach.core.domain.prescription.WorkoutType.QUALITY
            }
        }

        val stored = plans.getWeek(weekStart)!!
        assertThat(stored.sessions.first { it.date == weekStart }.type)
            .isEqualTo(com.meucoach.core.domain.prescription.WorkoutType.QUALITY)
        assertThat(stored.sessions.first { it.date == weekStart.plusDays(1) }.type)
            .isEqualTo(com.meucoach.core.domain.prescription.WorkoutType.EASY)
    }

    @Test
    fun `summarizes a completed session with its linked run`(): Unit = runBlocking {
        val today = LocalDate.now()
        val weekStart = today.with(
            java.time.temporal.TemporalAdjusters.previousOrSame(java.time.DayOfWeek.MONDAY),
        )
        profiles.saveProfile(profile(today))
        checkIns.save(
            DailyCheckIn(today, sleepQuality = 4, fatigue = 2, soreness = 1, stress = 2),
        )
        plans.saveWeek(weekWith(today, weekStart))
        val zone = ZoneId.of("America/Sao_Paulo")
        val saved = activities.saveImportedActivity(
            ImportedActivity(
                source = ActivitySource.FIT,
                sport = Sport.RUNNING,
                startTime = today.atTime(7, 0).atZone(zone).toInstant(),
                durationSec = 2_400,
                distanceM = 6_000.0,
                averagePace = Pace.fromSecondsPerKm(400),
            ),
        ) as com.meucoach.core.data.repository.SaveActivityResult.Saved
        val executions = SessionExecutionRepository(database)
        executions.recordActivityExecution(
            plannedSessionId = com.meucoach.core.data.db.entity.plannedSessionId(weekStart, today),
            activityId = saved.id,
            startedAt = today.atTime(7, 0).atZone(zone).toInstant(),
            durationSec = 2_400,
            distanceM = 6_000.0,
        )

        val viewModel = createViewModel()
        val state = withTimeout(10_000) {
            viewModel.uiState.first { it.workout.todayExecution != null }
        }

        val execution = state.workout.todayExecution!!
        assertThat(execution.duration).isEqualTo("40:00")
        assertThat(execution.distance).isEqualTo("6,00 km")
        assertThat(execution.pace).isEqualTo("6:40 /km")
        assertThat(execution.activityId).isEqualTo(saved.id)
        assertThat(execution.withoutRunData).isFalse()
    }

    @Test
    fun `week grades carry the done monday grade into the plan state`(): Unit = runBlocking {
        val today = LocalDate.now()
        val weekStart = today.with(
            java.time.temporal.TemporalAdjusters.previousOrSame(java.time.DayOfWeek.MONDAY),
        )
        val doneDate = weekStart
        profiles.saveProfile(profile(today))
        checkIns.save(
            DailyCheckIn(today, sleepQuality = 4, fatigue = 2, soreness = 1, stress = 2),
        )
        plans.saveWeek(
            com.meucoach.core.domain.prescription.WeeklyPlan(
                weekStart = weekStart,
                sessions = listOf(
                    com.meucoach.core.domain.prescription.PlannedSession(
                        date = doneDate,
                        type = com.meucoach.core.domain.prescription.WorkoutType.EASY,
                        title = "Fácil 40 min",
                        durationMin = 40,
                        rationale = "Base.",
                        ruleIds = listOf("R-ZONE-01"),
                        evidenceIds = listOf("EV-SEILER-2010"),
                        targets = com.meucoach.core.domain.prescription.PrescriptionTargets(
                            pace = com.meucoach.core.domain.prescription.PaceTarget(
                                fast = Pace.fromSecondsPerKm(360),
                                slow = Pace.fromSecondsPerKm(390),
                            ),
                            heartRate = com.meucoach.core.domain.prescription.HeartRateTarget(140, 155),
                            zone = "Z2",
                            distanceKm = 6.5,
                            rpe = 4,
                            primary = com.meucoach.core.domain.prescription.TargetKind.HEART_RATE,
                        ),
                    ),
                ),
                weeklyMinutes = 40,
                longRunMinutes = null,
                qualityCount = 0,
                rationale = "Sem progressão.",
                confidence = com.meucoach.core.model.DataConfidence.MEDIUM,
                ruleIds = listOf("R-ZONE-01"),
                evidenceIds = listOf("EV-SEILER-2010"),
            ),
        )
        val activityId = (
            activities.saveImportedActivity(
                ImportedActivity(
                    source = ActivitySource.FIT,
                    sport = Sport.RUNNING,
                    startTime = doneDate.atTime(7, 0).atZone(ZoneId.of("America/Sao_Paulo")).toInstant(),
                    durationSec = 2_400,
                    distanceM = 6_400.0,
                    averageHeartRate = 148,
                    maxHeartRate = 170,
                    averagePace = Pace.fromSecondsPerKm(375),
                ),
            ) as SaveActivityResult.Saved
            ).id
        val summary = checkNotNull(activities.getActivitySummary(activityId))
        val executions = SessionExecutionRepository(database)
        executions.recordActivityExecution(
            plannedSessionId = com.meucoach.core.data.db.entity.plannedSessionId(weekStart, doneDate),
            activityId = activityId,
            startedAt = summary.startTime,
            durationSec = summary.durationSec,
            distanceM = 6_400.0,
            rpe = 4,
        )

        val viewModel = createViewModel(
            gradeWorkout = GradeWorkoutUseCase(activities, executions, prescriptions, plans),
        )
        val state = withTimeout(10_000) {
            viewModel.uiState.first { it.plan.weekGrades.containsKey(doneDate) }
        }

        assertThat(state.plan.weekGrades.getValue(doneDate).stars)
            .isEqualTo(WorkoutStars(5))
    }

    @Test
    fun `broken week grader degrades to empty grades without breaking the day`(): Unit = runBlocking {
        val today = LocalDate.now()
        val weekStart = today.with(
            java.time.temporal.TemporalAdjusters.previousOrSame(java.time.DayOfWeek.MONDAY),
        )
        profiles.saveProfile(profile(today))
        checkIns.save(
            DailyCheckIn(today, sleepQuality = 4, fatigue = 2, soreness = 1, stress = 2),
        )
        plans.saveWeek(weekWith(today, weekStart))
        val context = ApplicationProvider.getApplicationContext<Context>()
        val brokenDb = Room
            .inMemoryDatabaseBuilder(context, MeuCoachDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val brokenClock = Clock.fixed(Instant.parse("2026-10-30T12:00:00Z"), ZoneOffset.UTC)
        val brokenGrader = GradeWorkoutUseCase(
            ActivityRepository(
                database = brokenDb,
                clock = brokenClock,
                zoneId = ZoneId.of("America/Sao_Paulo"),
                idGenerator = { "broken-activity" },
            ),
            SessionExecutionRepository(brokenDb),
            DailyPrescriptionRepository(brokenDb, brokenClock),
            TrainingPlanRepository(brokenDb, brokenClock),
        )
        brokenDb.close()

        val viewModel = createViewModel(gradeWorkout = brokenGrader)
        val state = withTimeout(10_000) {
            viewModel.uiState.first { it.plan.plan != null && it.errorMessage == null }
        }

        assertThat(state.plan.weekGrades).isEmpty()
    }

    @Test
    fun `summarizes a manual completion without inventing run data`(): Unit = runBlocking {
        val today = LocalDate.now()
        val weekStart = today.with(
            java.time.temporal.TemporalAdjusters.previousOrSame(java.time.DayOfWeek.MONDAY),
        )
        profiles.saveProfile(profile(today))
        checkIns.save(
            DailyCheckIn(today, sleepQuality = 4, fatigue = 2, soreness = 1, stress = 2),
        )
        plans.saveWeek(weekWith(today, weekStart))
        SessionExecutionRepository(database).recordManualExecution(
            plannedSessionId = com.meucoach.core.data.db.entity.plannedSessionId(weekStart, today),
            durationMin = 40,
            rpe = 6,
        )

        val viewModel = createViewModel()
        val state = withTimeout(10_000) {
            viewModel.uiState.first { it.workout.todayExecution != null }
        }

        val execution = state.workout.todayExecution!!
        assertThat(execution.duration).isEqualTo("40:00")
        assertThat(execution.distance).isNull()
        assertThat(execution.pace).isNull()
        assertThat(execution.rpe).isEqualTo(6)
        assertThat(execution.activityId).isNull()
        assertThat(execution.withoutRunData).isTrue()
    }

    @Test
    fun `replaces a manual completion with today's imported run`(): Unit = runBlocking {
        val today = LocalDate.now()
        val weekStart = today.with(
            java.time.temporal.TemporalAdjusters.previousOrSame(java.time.DayOfWeek.MONDAY),
        )
        profiles.saveProfile(profile(today))
        checkIns.save(
            DailyCheckIn(today, sleepQuality = 4, fatigue = 2, soreness = 1, stress = 2),
        )
        plans.saveWeek(weekWith(today, weekStart))
        val executionRepository = SessionExecutionRepository(database)
        executionRepository.recordManualExecution(
            plannedSessionId = com.meucoach.core.data.db.entity.plannedSessionId(weekStart, today),
            durationMin = 40,
            rpe = 6,
        )
        val zone = ZoneId.of("America/Sao_Paulo")
        val saved = activities.saveImportedActivity(
            ImportedActivity(
                source = ActivitySource.FIT,
                sport = Sport.RUNNING,
                startTime = today.atTime(7, 0).atZone(zone).toInstant(),
                durationSec = 2_400,
                distanceM = 6_000.0,
                averagePace = Pace.fromSecondsPerKm(400),
            ),
        ) as com.meucoach.core.data.repository.SaveActivityResult.Saved

        val viewModel = createViewModel()
        val state = withTimeout(10_000) {
            viewModel.uiState.first { it.workout.todayExecution?.withoutRunData == true }
        }
        assertThat(state.workout.activitySuggestions.map { it.id }).contains(saved.id)

        viewModel.replaceManualWithActivity(today, saved.id)

        val updated = withTimeout(10_000) {
            viewModel.uiState.first {
                it.plan.plan?.sessions?.single()?.completionEvidence ==
                    com.meucoach.core.model.CompletionEvidence.ACTIVITY
            }
        }
        assertThat(updated.workout.todayExecution?.activityId).isEqualTo(saved.id)
        assertThat(updated.completionMessage).contains("substituído")
    }

    @Test
    fun `race day suppresses the training prescription and briefing`(): Unit = runBlocking {
        val today = LocalDate.now()
        val weekStart = today.with(
            java.time.temporal.TemporalAdjusters.previousOrSame(java.time.DayOfWeek.MONDAY),
        )
        profiles.saveProfile(profile(today))
        checkIns.save(
            DailyCheckIn(today, sleepQuality = 4, fatigue = 2, soreness = 1, stress = 2),
        )
        plans.saveWeek(weekWith(today, weekStart))
        raceEvents.create(NewRaceEvent(RaceDistance.TEN_K, today))

        val viewModel = createViewModel()
        val state = withTimeout(10_000) {
            viewModel.uiState.first { it.raceEvent != null }
        }

        assertThat(state.workout.decision)
            .isInstanceOf(com.meucoach.core.domain.today.TodayDecision.Competition::class.java)
        assertThat(state.workout.prescription).isNull()
        assertThat(state.workout.briefing).isNull()
        assertThat(state.workout.explanation).isNull()
        assertThat(state.workout.todayExecution).isNull()
        assertThat(state.workout.activitySuggestions).isEmpty()
        assertThat(prescriptions.getLatest(today)).isNull()
    }

    @Test
    fun `offers a treadmill race candidate and hides it after decline`(): Unit = runBlocking {
        val zone = ZoneId.of("America/Sao_Paulo")
        val timeProvider = FakeTimeProvider(
            instant = Instant.parse("2026-11-02T12:00:00Z"),
            zone = zone,
        )
        val today = timeProvider.currentDate()
        profiles.saveProfile(profile(today))
        checkIns.save(
            DailyCheckIn(today, sleepQuality = 4, fatigue = 2, soreness = 1, stress = 2),
        )
        raceEvents.create(NewRaceEvent(RaceDistance.TEN_K, today))
        val saved = activities.saveImportedActivity(
            ImportedActivity(
                source = ActivitySource.FIT,
                sport = Sport.TREADMILL,
                startTime = today.atTime(7, 0).atZone(zone).toInstant(),
                durationSec = 3_000,
                distanceM = 10_000.0,
                modality = ActivityModality.TREADMILL,
                modalitySource = ModalitySource.PARSER,
            ),
        ) as SaveActivityResult.Saved

        val viewModel = createViewModel(timeProvider)
        val state = withTimeout(10_000) {
            viewModel.uiState.first { it.workout.raceOffer != null }
        }

        assertThat(state.workout.raceOffer?.activityId).isEqualTo(saved.id)
        assertThat(state.workout.raceOffer?.modality).isEqualTo(ActivityModality.TREADMILL)
        assertThat(raceEvents.getPlanned()).isNotNull

        viewModel.declineRaceOffer(saved.id)

        val after = withTimeout(10_000) {
            viewModel.uiState.first { it.workout.raceOffer == null && it.completionMessage != null }
        }
        assertThat(after.completionMessage).contains("não será oferecida de novo")
        assertThat(raceEvents.getPlanned()).isNotNull
    }

    @Test
    fun `does not generate an ordinary session on a future race day`(): Unit = runBlocking {
        val timeProvider = FakeTimeProvider(
            instant = Instant.parse("2026-11-02T12:00:00Z"),
            zone = ZoneId.of("America/Sao_Paulo"),
        )
        val today = timeProvider.currentDate()
        val weekStart = today.with(
            java.time.temporal.TemporalAdjusters.previousOrSame(java.time.DayOfWeek.MONDAY),
        )
        val raceDate = weekStart.plusDays(4)
        profiles.saveProfile(profile(today))
        checkIns.save(
            DailyCheckIn(today, sleepQuality = 4, fatigue = 2, soreness = 1, stress = 2),
        )
        raceEvents.create(NewRaceEvent(RaceDistance.TEN_K, raceDate))

        val viewModel = createViewModel(timeProvider)
        val state = withTimeout(10_000) {
            viewModel.uiState.first { it.plan.plan?.sessions?.isNotEmpty() == true }
        }

        assertThat(state.plan.plan!!.sessions.map { it.date }).doesNotContain(raceDate)
        assertThat(state.plan.eventDates).contains(raceDate)
    }

    @Test
    fun `cycle overview reads the current plan without writing a new version`(): Unit = runBlocking {
        val timeProvider = FakeTimeProvider(
            instant = Instant.parse("2026-11-02T12:00:00Z"),
            zone = ZoneId.of("America/Sao_Paulo"),
        )
        val today = timeProvider.currentDate()
        val week = weekWith(today, today).copy(
            sessions = listOf(
                com.meucoach.core.domain.prescription.PlannedSession(
                    date = today,
                    type = com.meucoach.core.domain.prescription.WorkoutType.EASY,
                    title = "Rodagem",
                    durationMin = 40,
                    rationale = "Base.",
                    ruleIds = listOf("R-ZONE-01"),
                    evidenceIds = listOf("EV-SEILER-2010"),
                ),
            ),
        )
        profiles.saveProfile(profile(today))
        checkIns.save(
            DailyCheckIn(today, sleepQuality = 4, fatigue = 2, soreness = 1, stress = 2),
        )
        plans.saveWeek(week)
        raceEvents.create(NewRaceEvent(RaceDistance.FIVE_K, today.plusWeeks(4)))
        val before = plans.getWeekRecord(today)

        val viewModel = createViewModel(timeProvider)
        val state = withTimeout(10_000) {
            viewModel.uiState.first { it.plan.cycleOverview != null }
        }

        assertThat(state.plan.cycleOverview?.race?.weeksToRace).isEqualTo(4)
        assertThat(state.plan.cycleOverview?.weeks?.first()?.isCurrent).isTrue()
        assertThat(state.plan.cycleOverview?.weeks?.first()?.plannedMinutes).isEqualTo(40)
        val after = plans.getWeekRecord(today)
        assertThat(after?.version).isEqualTo(before?.version)
        assertThat(after?.plan?.weeklyMinutes).isEqualTo(before?.plan?.weeklyMinutes)
        assertThat(after?.revisedAt).isNull()
    }

    @Test
    fun `blocks swapping into a race date across a week boundary`(): Unit = runBlocking {
        // Regression: on Sunday `tomorrow` lands in the next week, outside the
        // firstDate week range the race lookup used to cover. Fixed dates keep
        // this failing on any weekday while the range stays single-week.
        val today = LocalDate.parse("2026-11-15") // a Sunday
        val weekStart = today.with(
            java.time.temporal.TemporalAdjusters.previousOrSame(java.time.DayOfWeek.MONDAY),
        )
        profiles.saveProfile(profile(today))
        checkIns.save(
            DailyCheckIn(today, sleepQuality = 4, fatigue = 2, soreness = 1, stress = 2),
        )
        val tomorrow = today.plusDays(1)
        val week = weekWith(today, weekStart).copy(
            sessions = listOf(
                com.meucoach.core.domain.prescription.PlannedSession(
                    date = today,
                    type = com.meucoach.core.domain.prescription.WorkoutType.EASY,
                    title = "Fácil",
                    durationMin = 30,
                    rationale = "Base.",
                    ruleIds = listOf("R-ZONE-01"),
                    evidenceIds = listOf("EV-SEILER-2010"),
                ),
                com.meucoach.core.domain.prescription.PlannedSession(
                    date = tomorrow,
                    type = com.meucoach.core.domain.prescription.WorkoutType.QUALITY,
                    title = "Tempo",
                    durationMin = 30,
                    rationale = "Qualidade.",
                    ruleIds = listOf("R-PLAN-02"),
                    evidenceIds = listOf("EV-SEILER-2010"),
                ),
            ),
        )
        plans.saveWeek(week)
        raceEvents.create(NewRaceEvent(RaceDistance.TEN_K, tomorrow))

        val viewModel = createViewModel()
        withTimeout(10_000) { viewModel.uiState.first { it.plan.plan != null } }
        withTimeout(10_000) { viewModel.swapSession(today, tomorrow, today).join() }

        val stored = plans.getWeek(weekStart)!!
        assertThat(stored.sessions.first { it.date == today }.type)
            .isEqualTo(com.meucoach.core.domain.prescription.WorkoutType.EASY)
        assertThat(stored.sessions.first { it.date == tomorrow }.type)
            .isEqualTo(com.meucoach.core.domain.prescription.WorkoutType.QUALITY)
    }

    @Test
    fun `blocks swapping a session into a race date`(): Unit = runBlocking {
        val today = LocalDate.now()
        val weekStart = today.with(
            java.time.temporal.TemporalAdjusters.previousOrSame(java.time.DayOfWeek.MONDAY),
        )
        profiles.saveProfile(profile(today))
        checkIns.save(
            DailyCheckIn(today, sleepQuality = 4, fatigue = 2, soreness = 1, stress = 2),
        )
        val tomorrow = today.plusDays(1)
        val week = weekWith(today, weekStart).copy(
            sessions = listOf(
                com.meucoach.core.domain.prescription.PlannedSession(
                    date = today,
                    type = com.meucoach.core.domain.prescription.WorkoutType.EASY,
                    title = "Fácil",
                    durationMin = 30,
                    rationale = "Base.",
                    ruleIds = listOf("R-ZONE-01"),
                    evidenceIds = listOf("EV-SEILER-2010"),
                ),
                com.meucoach.core.domain.prescription.PlannedSession(
                    date = tomorrow,
                    type = com.meucoach.core.domain.prescription.WorkoutType.QUALITY,
                    title = "Tempo",
                    durationMin = 30,
                    rationale = "Qualidade.",
                    ruleIds = listOf("R-PLAN-02"),
                    evidenceIds = listOf("EV-SEILER-2010"),
                ),
            ),
        )
        plans.saveWeek(week)
        raceEvents.create(NewRaceEvent(RaceDistance.TEN_K, tomorrow))

        val viewModel = createViewModel()
        withTimeout(10_000) { viewModel.uiState.first { it.plan.plan != null } }
        withTimeout(10_000) { viewModel.swapSession(today, tomorrow, today).join() }

        val stored = plans.getWeek(weekStart)!!
        assertThat(stored.sessions.first { it.date == today }.type)
            .isEqualTo(com.meucoach.core.domain.prescription.WorkoutType.EASY)
        assertThat(stored.sessions.first { it.date == tomorrow }.type)
            .isEqualTo(com.meucoach.core.domain.prescription.WorkoutType.QUALITY)
    }

    /**
     * C4-31: a stored week with a planned quality today, so the day gate (not
     * the generation) decides between DOWNGRADE and KEEP.
     */
    private fun qualityWeek(today: LocalDate, weekStart: LocalDate) = com.meucoach.core.domain.prescription.WeeklyPlan(
        weekStart = weekStart,
        sessions = listOf(
            com.meucoach.core.domain.prescription.PlannedSession(
                date = today,
                type = com.meucoach.core.domain.prescription.WorkoutType.QUALITY,
                title = "Fartlek leve",
                durationMin = 40,
                rationale = "Oportunidade estrutural; o dia confirma.",
                ruleIds = listOf("R-PLAN-02", "R-PER-03"),
                evidenceIds = listOf("EV-SEILER-2010", "EV-DANIELS-2014"),
            ),
            com.meucoach.core.domain.prescription.PlannedSession(
                date = today.plusDays(2),
                type = com.meucoach.core.domain.prescription.WorkoutType.EASY,
                title = "Fácil e conversável",
                durationMin = 40,
                rationale = "Base.",
                ruleIds = listOf("R-ZONE-01"),
                evidenceIds = listOf("EV-SEILER-2010"),
            ),
        ),
        weeklyMinutes = 80,
        longRunMinutes = null,
        qualityCount = 1,
        rationale = "Qualidade planejada; o dia confirma.",
        confidence = com.meucoach.core.model.DataConfidence.MEDIUM,
        ruleIds = listOf("R-PLAN-02", "R-PER-03"),
        evidenceIds = listOf("EV-SEILER-2010", "EV-DANIELS-2014"),
    )

    /**
     * C4-31: nine objective runs spread over the 28-day window (plus one
     * older run so the whole window counts as known history). Fresh source,
     * enough objective days, no subjective-only day: the ACWR is reliable and
     * near 1.0, so the day gate can keep a planned quality.
     */
    private suspend fun seedReliableLoad(today: LocalDate) {
        val zone = ZoneId.of("America/Sao_Paulo")
        val offsets = listOf(30L, 24L, 21L, 18L, 15L, 12L, 9L, 6L, 3L, 1L)
        offsets.forEachIndexed { index, daysAgo ->
            activities.saveImportedActivity(
                ImportedActivity(
                    source = ActivitySource.FIT,
                    sport = Sport.RUNNING,
                    startTime = today.minusDays(daysAgo).atTime(7, 0).atZone(zone).toInstant(),
                    durationSec = 1800,
                    distanceM = 5000.0,
                    sourceId = "seed-$index",
                    averageHeartRate = 150,
                    averagePace = Pace.fromSecondsPerKm(360),
                ),
            )
        }
    }

    private fun weekWith(today: LocalDate, weekStart: LocalDate) = com.meucoach.core.domain.prescription.WeeklyPlan(
        weekStart = weekStart,
        sessions = listOf(
            com.meucoach.core.domain.prescription.PlannedSession(
                date = today,
                type = com.meucoach.core.domain.prescription.WorkoutType.EASY,
                title = "Fácil e conversável",
                durationMin = 40,
                rationale = "Base.",
                ruleIds = listOf("R-ZONE-01"),
                evidenceIds = listOf("EV-SEILER-2010"),
            ),
        ),
        weeklyMinutes = 40,
        longRunMinutes = null,
        qualityCount = 0,
        rationale = "Sem progressão.",
        confidence = com.meucoach.core.model.DataConfidence.MEDIUM,
        ruleIds = listOf("R-ZONE-01"),
        evidenceIds = listOf("EV-SEILER-2010"),
    )

    private suspend fun createViewModel(
        timeProvider: TimeProvider = FakeTimeProvider(),
        coordinator: HealthSyncCoordinator = syncCoordinator(),
        settleGate: Boolean = true,
        gradeWorkout: GradeWorkoutUseCase? = null,
    ): TodayViewModel {
        if (settleGate) {
            coordinator.syncOnResume()
            withTimeout(10_000) {
                coordinator.gate.first { it is HealthSyncGate.Ready || it is HealthSyncGate.Failed }
            }
        }
        val executions = SessionExecutionRepository(database)
        val contexts = ReplanContextBuilder(
            plans = plans,
            profiles = profiles,
            checkIns = checkIns,
            signals = TrainingSignalSource(checkIns, metrics, activities, executions),
            raceEvents = raceEvents,
            timeProvider = timeProvider,
            startToRunStore = StartToRunStore(ApplicationProvider.getApplicationContext()),
        )
        return TodayViewModel(
            checkIns,
            metrics,
            profiles,
            activities,
            plans,
            executions,
            raceEvents,
            StartToRunStore(ApplicationProvider.getApplicationContext()),
            CompleteSession(plans, activities, executions, raceEvents),
            ReplaceManualCompletion(plans, activities, executions),
            UndoRaceAutoCompletion(
                raceEvents,
                RaceAutoCompletionStore(
                    ApplicationProvider.getApplicationContext(),
                    "persist-race-${System.nanoTime()}",
                ),
            ),
            timeProvider,
            GetTodayDecision(raceEvents, GetTodayPrescription(prescriptions)),
            coordinator,
            UpgradeWeekOnOpening(contexts, plans),
            StartToRunCoordinator(
                StartToRunStore(ApplicationProvider.getApplicationContext()),
                plans,
                checkIns,
            ),
            prescriptions,
            TodayWeatherState(weatherRepository, weatherOptIn),
            treadmillHeatOverride,
            com.meucoach.app.application.LowImpactWalkStore(
                ApplicationProvider.getApplicationContext(),
                prefsName = "persist-lowimpact-${System.nanoTime()}",
            ),
            gradeWorkout = gradeWorkout,
        ).also { viewModels += it }
    }

    private fun syncCoordinator(status: HealthConnectStatus = HealthConnectStatus.AVAILABLE): HealthSyncCoordinator {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val source = FakeSource(status = status)
        val store = HealthSyncStore(context, prefsName = "today-gate-${System.nanoTime()}")
        val service = HealthSyncService(
            source = source,
            metricsRepository = metrics,
            profileRepository = profiles,
            syncStore = store,
            clock = Clock.fixed(Instant.parse("2026-11-02T12:00:00Z"), ZoneOffset.UTC),
        )
        return HealthSyncCoordinator(source, service, store, CoroutineScope(SupervisorJob() + dispatcher))
    }

    private class FakeSource(var status: HealthConnectStatus = HealthConnectStatus.AVAILABLE) : HealthDailySource {
        override val requiredPermissions: Set<String> = setOf("sleep", "hr")

        override suspend fun status(): HealthConnectStatus = status

        override suspend fun grantedPermissions(): Set<String> = requiredPermissions

        override suspend fun read(from: LocalDate, to: LocalDate, zoneId: java.time.ZoneId): HealthConnectReadResult =
            HealthConnectReadResult(
                days = emptyList(),
                missingPermissions = emptySet(),
            )
    }

    private fun previousWeek(weekStart: LocalDate) = com.meucoach.core.domain.prescription.WeeklyPlan(
        weekStart = weekStart,
        sessions = listOf(
            com.meucoach.core.domain.prescription.PlannedSession(
                date = weekStart,
                type = com.meucoach.core.domain.prescription.WorkoutType.EASY,
                title = "Fácil",
                durationMin = 30,
                rationale = "Base.",
                ruleIds = listOf("R-ZONE-01"),
                evidenceIds = listOf("EV-SEILER-2010"),
                status = com.meucoach.core.domain.prescription.SessionStatus.DONE,
                completionEvidence = com.meucoach.core.model.CompletionEvidence.ACTIVITY,
                activityId = "previous-$weekStart-0",
            ),
            com.meucoach.core.domain.prescription.PlannedSession(
                date = weekStart.plusDays(1),
                type = com.meucoach.core.domain.prescription.WorkoutType.EASY,
                title = "Fácil",
                durationMin = 30,
                rationale = "Base.",
                ruleIds = listOf("R-ZONE-01"),
                evidenceIds = listOf("EV-SEILER-2010"),
                status = com.meucoach.core.domain.prescription.SessionStatus.DONE,
                completionEvidence = com.meucoach.core.model.CompletionEvidence.ACTIVITY,
                activityId = "previous-$weekStart-1",
            ),
            com.meucoach.core.domain.prescription.PlannedSession(
                date = weekStart.plusDays(2),
                type = com.meucoach.core.domain.prescription.WorkoutType.EASY,
                title = "Fácil",
                durationMin = 30,
                rationale = "Base.",
                ruleIds = listOf("R-ZONE-01"),
                evidenceIds = listOf("EV-SEILER-2010"),
                status = com.meucoach.core.domain.prescription.SessionStatus.DONE,
                completionEvidence = com.meucoach.core.model.CompletionEvidence.ACTIVITY,
                activityId = "previous-$weekStart-2",
            ),
            com.meucoach.core.domain.prescription.PlannedSession(
                date = weekStart.plusDays(3),
                type = com.meucoach.core.domain.prescription.WorkoutType.EASY,
                title = "Fácil",
                durationMin = 30,
                rationale = "Base.",
                ruleIds = listOf("R-ZONE-01"),
                evidenceIds = listOf("EV-SEILER-2010"),
                status = com.meucoach.core.domain.prescription.SessionStatus.DONE,
                completionEvidence = com.meucoach.core.model.CompletionEvidence.ACTIVITY,
                activityId = "previous-$weekStart-3",
            ),
        ),
        weeklyMinutes = 120,
        longRunMinutes = null,
        qualityCount = 0,
        rationale = "Semana anterior.",
        confidence = com.meucoach.core.model.DataConfidence.MEDIUM,
        ruleIds = listOf("R-ZONE-01"),
        evidenceIds = listOf("EV-SEILER-2010"),
    )

    private suspend fun seedRun(date: LocalDate, minutes: Int, zone: ZoneId) {
        activities.saveImportedActivity(
            ImportedActivity(
                source = ActivitySource.FIT,
                sport = Sport.RUNNING,
                startTime = date.atTime(12, 0).atZone(zone).toInstant(),
                durationSec = minutes * 60,
                distanceM = minutes * 150.0,
                averageHeartRate = 150,
                averagePace = Pace.fromSecondsPerKm(400),
            ),
        )
    }

    private suspend fun seedLoad(today: LocalDate) {
        val zone = ZoneId.of("America/Sao_Paulo")
        listOf(1L, 4L, 6L, 8L, 11L, 15L, 18L, 22L, 25L, 27L).forEach { daysAgo ->
            activities.saveImportedActivity(
                ImportedActivity(
                    source = ActivitySource.FIT,
                    sport = Sport.RUNNING,
                    startTime = today
                        .minusDays(daysAgo)
                        .atStartOfDay(zone)
                        .toInstant()
                        .plusSeconds(12 * 3_600),
                    durationSec = 1_800 + daysAgo.toInt() * 30,
                    distanceM = 5_000.0,
                    averageHeartRate = 150,
                    averagePace = Pace.fromSecondsPerKm(360 + daysAgo.toInt() * 10),
                ),
            )
        }
    }

    @Test
    fun `weather stays hidden while the opt-in is off`(): Unit = runBlocking {
        val time = weatherTimeProvider()
        profiles.saveProfile(weatherProfile(time.currentDate()))
        val viewModel = createViewModel(time)

        val state = withTimeout(10_000) {
            viewModel.uiState.first { it.today == time.currentDate() && it.plan.plan != null }
        }

        assertThat(state.weather).isNull()
        assertThat(weatherApi.calls).isZero()
    }

    @Test
    fun `enabled weather shows the fresh forecast without a fake number`(): Unit = runBlocking {
        val time = weatherTimeProvider()
        profiles.saveProfile(weatherProfile(time.currentDate()))
        weatherApi.result = WeatherFetchResult.Success(listOf(weatherSnapshot(31.4, 35.2)))
        weatherOptIn.setEnabled(true)
        val viewModel = createViewModel(time)

        val state = withTimeout(10_000) {
            viewModel.uiState.first { it.weather is TodayWeatherUi.Forecast }
        }
        val forecast = state.weather as TodayWeatherUi.Forecast

        assertThat(forecast.headline).isEqualTo("Previsão 09h · 31 °C · sensação 35 °C")
        assertThat(forecast.sourceLine).isEqualTo("Open-Meteo · coleta 09:00")
        assertThat(forecast.stale).isFalse()
        assertThat(weatherApi.calls).isEqualTo(1)
    }

    @Test
    fun `turning the opt-in on updates the card without reopening the screen`(): Unit = runBlocking {
        val time = weatherTimeProvider()
        profiles.saveProfile(weatherProfile(time.currentDate()))
        weatherApi.result = WeatherFetchResult.Success(listOf(weatherSnapshot(31.0, 34.0)))
        val viewModel = createViewModel(time)
        withTimeout(10_000) {
            viewModel.uiState.first { it.today == time.currentDate() && it.plan.plan != null }
        }
        assertThat(viewModel.uiState.value.weather).isNull()

        weatherOptIn.setEnabled(true)

        val state = withTimeout(10_000) {
            viewModel.uiState.first { it.weather is TodayWeatherUi.Forecast }
        }
        assertThat((state.weather as TodayWeatherUi.Forecast).headline).contains("31 °C")
        assertThat(weatherApi.calls).isEqualTo(1)
    }

    @Test
    fun `failed weather fetch shows unavailable instead of a temperature`(): Unit = runBlocking {
        val time = weatherTimeProvider()
        profiles.saveProfile(weatherProfile(time.currentDate()))
        weatherApi.result = WeatherFetchResult.Unavailable
        weatherOptIn.setEnabled(true)
        val viewModel = createViewModel(time)

        val state = withTimeout(10_000) {
            viewModel.uiState.first { it.weather == TodayWeatherUi.Unavailable }
        }

        assertThat(state.weather).isEqualTo(TodayWeatherUi.Unavailable)
    }

    @Test
    fun `weather without resolved coordinates stays hidden`(): Unit = runBlocking {
        val time = weatherTimeProvider()
        profiles.saveProfile(
            weatherProfile(time.currentDate()).copy(
                city = "Atlantis",
                latitude = null,
                longitude = null,
            ),
        )
        weatherOptIn.setEnabled(true)
        val viewModel = createViewModel(time)

        val state = withTimeout(10_000) {
            viewModel.uiState.first { it.today == time.currentDate() && it.plan.plan != null }
        }

        assertThat(state.weather).isNull()
        assertThat(weatherApi.calls).isZero()
    }

    @Test
    fun `forecast heat slows the day and records its provenance`(): Unit = runBlocking {
        val time = weatherTimeProvider()
        profiles.saveProfile(weatherProfile(time.currentDate()))
        weatherApi.result = WeatherFetchResult.Success(listOf(weatherSnapshot(31.4, 35.2)))
        weatherOptIn.setEnabled(true)
        val viewModel = createViewModel(time)

        val state = withTimeout(10_000) {
            viewModel.uiState.first { it.workout.prescription?.appliedHeat?.source == HeatSource.FORECAST }
        }

        assertThat(state.workout.prescription?.ruleIds).contains("R-PLAN-07")
        assertThat(state.workout.prescription?.appliedHeat?.temperatureC).isEqualTo(31.4)
        assertThat(state.workout.prescription?.appliedHeat?.dewPointC).isEqualTo(22.0)
        assertThat(state.workout.prescription?.rationale).contains("Calor previsto", "Open-Meteo")
        assertThat(state.weather).isInstanceOf(TodayWeatherUi.Forecast::class.java)
    }

    @Test
    fun `a saved check-in none wins over the forecast heat`(): Unit = runBlocking {
        val time = weatherTimeProvider()
        profiles.saveProfile(weatherProfile(time.currentDate()))
        checkIns.save(
            DailyCheckIn(time.currentDate(), sleepQuality = 4, fatigue = 2, soreness = 1, stress = 2),
        )
        weatherApi.result = WeatherFetchResult.Success(listOf(weatherSnapshot(31.4, 35.2)))
        weatherOptIn.setEnabled(true)
        val viewModel = createViewModel(time)

        val state = withTimeout(10_000) {
            viewModel.uiState.first { it.weather is TodayWeatherUi.Forecast && it.workout.prescription != null }
        }

        assertThat(state.workout.prescription?.ruleIds).doesNotContain("R-PLAN-07")
        assertThat(state.workout.prescription?.appliedHeat).isNull()
    }

    @Test
    fun `treadmill override removes the forecast heat and can be undone`(): Unit = runBlocking {
        val time = weatherTimeProvider()
        profiles.saveProfile(weatherProfile(time.currentDate()).copy(treadmillAccess = true))
        weatherApi.result = WeatherFetchResult.Success(listOf(weatherSnapshot(31.4, 35.2)))
        weatherOptIn.setEnabled(true)
        val viewModel = createViewModel(time)

        val hot = withTimeout(10_000) {
            viewModel.uiState.first { it.workout.prescription?.appliedHeat?.source == HeatSource.FORECAST }
        }
        assertThat(hot.workout.treadmillHeatOverrideAvailable).isTrue()
        assertThat(hot.workout.treadmillHeatOverride).isFalse()

        viewModel.setTreadmillHeatOverride(true)

        val treadmill = withTimeout(10_000) {
            viewModel.uiState.first {
                it.workout.treadmillHeatOverride && it.workout.prescription?.ruleIds?.contains("R-PLAN-07") == false
            }
        }
        assertThat(treadmill.workout.prescription?.appliedHeat).isNull()

        viewModel.setTreadmillHeatOverride(false)

        withTimeout(10_000) {
            viewModel.uiState.first {
                !it.workout.treadmillHeatOverride && it.workout.prescription?.ruleIds?.contains("R-PLAN-07") == true
            }
        }
    }

    @Test
    fun `low-impact walk is offered on an open easy day and accept undo round-trips`(): Unit = runBlocking {
        val coordinator = syncCoordinator()
        val timeProvider = FakeTimeProvider(
            Instant.parse("2026-11-02T12:00:00Z"),
            ZoneId.of("America/Sao_Paulo"),
        )
        val today = timeProvider.currentDate()
        profiles.saveProfile(profile(today))
        checkIns.save(
            DailyCheckIn(today, sleepQuality = 4, fatigue = 2, soreness = 1, stress = 2),
        )
        coordinator.syncOnResume()
        withTimeout(10_000) { coordinator.gate.first { it is HealthSyncGate.Ready } }

        val viewModel = createViewModel(timeProvider, coordinator)
        val offered = withTimeout(10_000) {
            viewModel.uiState.first { it.workout.lowImpactOfferDate == today && it.workout.prescription != null }
        }
        assertThat(offered.workout.lowImpactAccepted).isFalse()
        assertThat(offered.workout.prescription?.structure?.lowImpact).isNotEqualTo(true)
        val plannedDuration = offered.workout.prescription?.prescribedDurationMin

        viewModel.declineLowImpactWalk()
        withTimeout(10_000) {
            viewModel.uiState.first { it.workout.lowImpactOfferDate == null && !it.workout.lowImpactAccepted }
        }

        viewModel.acceptLowImpactWalk()
        val accepted = withTimeout(10_000) {
            viewModel.uiState.first {
                it.workout.lowImpactAccepted && it.workout.prescription?.structure?.lowImpact == true
            }
        }
        assertThat(accepted.workout.prescription?.title).isEqualTo("Caminhada inclinada")
        assertThat(accepted.workout.prescription?.prescribedDurationMin).isEqualTo(plannedDuration)
        assertThat(accepted.workout.prescription?.ruleIds).contains("R-PLAN-16")
        assertThat(accepted.workout.lowImpactOfferDate).isNull()

        viewModel.undoLowImpactWalk()
        withTimeout(10_000) {
            viewModel.uiState.first {
                !it.workout.lowImpactAccepted && it.workout.prescription?.structure?.lowImpact != true
            }
        }
    }

    private fun weatherTimeProvider() = FakeTimeProvider(
        Instant.parse("2026-10-30T12:00:00Z"),
        ZoneId.of("America/Fortaleza"),
    )

    private fun weatherProfile(today: LocalDate) = profile(today).copy(
        city = "Natal",
        latitude = -5.79,
        longitude = -35.21,
        timezone = "America/Fortaleza",
        preferredTrainingTimeMinutes = 9 * 60,
    )

    private fun weatherSnapshot(temperatureC: Double, apparentTemperatureC: Double) = WeatherSnapshot(
        locationKey = weatherLocationKey(-5.79, -35.21),
        validAtEpochSec = Instant.parse("2026-10-30T12:00:00Z").epochSecond,
        fetchedAtEpochSec = Instant.parse("2026-10-30T12:00:00Z").epochSecond,
        temperatureC = temperatureC,
        dewPointC = 22.0,
        apparentTemperatureC = apparentTemperatureC,
        timezone = "America/Fortaleza",
        source = WeatherSource.OPEN_METEO,
    )

    private class FakeWeatherApi(var result: WeatherFetchResult = WeatherFetchResult.Unavailable) : WeatherApi {
        var calls = 0

        override suspend fun forecast(request: WeatherRequest): WeatherFetchResult {
            calls += 1
            return result
        }
    }

    private fun profile(
        today: LocalDate,
        experience: com.meucoach.core.model.Experience = com.meucoach.core.model.Experience.BEGINNER,
    ) = AthleteProfile(
        id = "athlete-1",
        birthDate = LocalDate.of(1988, 1, 1),
        sex = Sex.MALE,
        restingHeartRate = 58,
        maxHeartRateObserved = 187,
        experience = experience,
        timezone = "America/Sao_Paulo",
        weeklyAvailability = WeeklyAvailability(
            mapOf(
                java.time.DayOfWeek.MONDAY to 40,
                java.time.DayOfWeek.WEDNESDAY to 40,
                java.time.DayOfWeek.FRIDAY to 40,
                java.time.DayOfWeek.SUNDAY to 90,
            ),
        ),
    )
}
