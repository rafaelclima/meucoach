package com.meucoach.app.ui.today

import android.content.Context
import android.os.Looper
import androidx.lifecycle.viewModelScope
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.meucoach.app.application.CompleteSession
import com.meucoach.app.application.GetTodayDecision
import com.meucoach.app.application.GetTodayPrescription
import com.meucoach.app.application.ReplaceManualCompletion
import com.meucoach.app.application.ReplanContextBuilder
import com.meucoach.app.application.StartToRunCoordinator
import com.meucoach.app.application.TodayPreviewGenerator
import com.meucoach.app.application.TodayPreviewInput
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
import com.meucoach.core.data.repository.SessionExecutionRepository
import com.meucoach.core.data.repository.TrainingPlanRepository
import com.meucoach.core.data.start.StartToRunStore
import com.meucoach.core.data.weather.WeatherApi
import com.meucoach.core.data.weather.WeatherFetchResult
import com.meucoach.core.data.weather.WeatherRepository
import com.meucoach.core.data.weather.WeatherRequest
import com.meucoach.core.domain.prescription.PlannedSession
import com.meucoach.core.domain.prescription.WeeklyPlan
import com.meucoach.core.domain.prescription.WorkoutType
import com.meucoach.core.model.ActivitySource
import com.meucoach.core.model.AthleteProfile
import com.meucoach.core.model.DailyCheckIn
import com.meucoach.core.model.DataConfidence
import com.meucoach.core.model.Experience
import com.meucoach.core.model.ImportedActivity
import com.meucoach.core.model.Pace
import com.meucoach.core.model.RaceDistance
import com.meucoach.core.model.Sex
import com.meucoach.core.model.Sport
import com.meucoach.core.model.WeeklyAvailability
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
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
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class TodayPreviewTest {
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
            prefsName = "preview-weather-${System.nanoTime()}",
        )
        runBlocking { StartToRunStore(context).reset() }
        weatherRepository = WeatherRepository(
            api = object : WeatherApi {
                override suspend fun forecast(request: WeatherRequest): WeatherFetchResult =
                    WeatherFetchResult.Unavailable
            },
            dao = database.weatherSnapshotDao(),
            settings = weatherOptIn,
            clock = clock,
        )
        treadmillHeatOverride = TreadmillHeatOverrideStore(
            context,
            prefsName = "preview-treadmill-${System.nanoTime()}",
        )
    }

    @After
    fun tearDown() {
        viewModels.forEach { it.viewModelScope.coroutineContext[Job]?.cancel() }
        runBlocking {
            viewModels.forEach { it.viewModelScope.coroutineContext[Job]?.join() }
        }
        viewModels.clear()
        shadowOf(Looper.getMainLooper()).idle()
        database.close()
        Dispatchers.resetMain()
    }

    @Test
    fun `sunday preview resolves taper baseline anchored at target week`(): Unit = runBlocking {
        val zone = ZoneId.of("America/Sao_Paulo")
        val timeProvider = FakeTimeProvider(
            Instant.parse("2026-12-13T12:00:00Z"),
            zone,
        )
        val sunday = timeProvider.currentDate()
        val weekStart = LocalDate.of(2026, 12, 7)
        val nextWeekStart = LocalDate.of(2026, 12, 14)
        profiles.saveProfile(profile())
        checkIns.save(
            DailyCheckIn(sunday, sleepQuality = 4, fatigue = 2, soreness = 1, stress = 2),
        )
        // Cinco semanas sintéticas calibradas pelo caso auditado: 3 elegíveis
        // (02/11, 09/11, 23/11) só são alcançadas além da janela móvel de 4.
        val history = listOf(
            LocalDate.of(2026, 11, 2) to 98,
            LocalDate.of(2026, 11, 9) to 127,
            LocalDate.of(2026, 11, 16) to 90,
            LocalDate.of(2026, 11, 23) to 100,
            LocalDate.of(2026, 11, 30) to 90,
        )
        history.forEach { (start, minutes) ->
            // Semana 16/11 criada na terça: não elegível pela regra do ADR 0066.
            val createdOn = if (start == LocalDate.of(2026, 11, 16)) {
                LocalDate.of(2026, 11, 17)
            } else {
                start
            }
            plans.saveWeek(historyWeek(start, createdOn))
            seedRun(start.plusDays(1), minutes, zone)
        }
        plans.saveWeek(historyWeek(weekStart))
        raceEvents.create(NewRaceEvent(RaceDistance.FIVE_K, LocalDate.of(2026, 12, 20)))

        val viewModel = createViewModel(timeProvider)
        val state = withTimeout(10_000) {
            viewModel.uiState.first { it.plan.nextWeekPlan?.weekStart == nextWeekStart }
        }

        val preview = state.plan.nextWeekPlan!!
        assertThat(preview.rationale)
            .contains("média das 3 semanas", "108 min")
            .doesNotContain("maior semana forte recente")
    }

    @Test
    fun `preview carries the post-start bridge week`() {
        // ADR 0090/T-38: graduatedOn travels into the Sunday preview, so the
        // next civil week (bridge week 1) opens at a 30 min long run.
        val monday = LocalDate.of(2026, 11, 2)
        val currentPlan = WeeklyPlan(
            weekStart = monday.minusWeeks(1),
            sessions = emptyList(),
            weeklyMinutes = 0,
            longRunMinutes = null,
            qualityCount = 0,
            rationale = "Semana do Começo.",
            confidence = DataConfidence.LOW,
            ruleIds = listOf("R-START-01"),
            evidenceIds = listOf("EV-OOMS-2013"),
            createdOn = monday.minusWeeks(1),
        )
        val graduate = AthleteProfile(
            id = "athlete-bridge",
            birthDate = LocalDate.of(1990, 1, 1),
            sex = Sex.MALE,
            experience = Experience.BEGINNER,
            timezone = "America/Sao_Paulo",
            weeklyAvailability = WeeklyAvailability(
                mapOf(
                    DayOfWeek.MONDAY to 60,
                    DayOfWeek.WEDNESDAY to 60,
                    DayOfWeek.FRIDAY to 60,
                    DayOfWeek.SATURDAY to 60,
                ),
            ),
        )
        val readiness = com.meucoach.core.domain.readiness.ReadinessResult(
            score = 80,
            level = com.meucoach.core.model.ReadinessLevel.GREEN,
            confidence = DataConfidence.HIGH,
            components = mapOf(
                com.meucoach.core.domain.readiness.ReadinessComponent.SUBJECTIVE to 80,
            ),
            missing = emptySet(),
            flags = emptySet(),
        )

        val preview = TodayPreviewGenerator().generate(
            TodayPreviewInput(
                profile = graduate,
                readiness = readiness,
                load = null,
                today = monday.minusDays(1),
                weekStart = monday.plusWeeks(1),
                currentPlan = currentPlan,
                recentWeeks = listOf(currentPlan),
                weekNumberInBlock = 1,
                events = emptyList(),
                activities = emptyList(),
                zoneId = ZoneId.of("America/Sao_Paulo"),
                dataIncomplete = false,
                graduatedOn = monday,
            ),
        )

        // Graduated on Monday 02/11: the previewed week (09/11) is bridge
        // week 2 only if the anchor held; on the anchor Monday itself the
        // following week is week 2 at 35 min. Assert the carried context
        // produced a bridge long run instead of the normal 45 min floor.
        assertThat(preview.longRunMinutes).isEqualTo(35)
        assertThat(preview.rationale).contains("ponte")
        assertThat(preview.ruleIds).doesNotContain("R-PLAN-14")
    }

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

    private fun historyWeek(weekStart: LocalDate, createdOn: LocalDate = weekStart) = WeeklyPlan(
        weekStart = weekStart,
        sessions = listOf(
            PlannedSession(
                date = weekStart.plusDays(2),
                type = WorkoutType.EASY,
                title = "Fácil e conversável",
                durationMin = 30,
                rationale = "Base.",
                ruleIds = listOf("R-ZONE-01"),
                evidenceIds = listOf("EV-SEILER-2010"),
            ),
        ),
        weeklyMinutes = 30,
        longRunMinutes = null,
        qualityCount = 0,
        rationale = "Semana base.",
        confidence = DataConfidence.MEDIUM,
        ruleIds = listOf("R-ZONE-01"),
        evidenceIds = listOf("EV-SEILER-2010"),
        createdOn = createdOn,
    )

    private suspend fun createViewModel(timeProvider: TimeProvider): TodayViewModel {
        val coordinator = syncCoordinator()
        coordinator.syncOnResume()
        withTimeout(10_000) {
            coordinator.gate.first { it is HealthSyncGate.Ready || it is HealthSyncGate.Failed }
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
                    "preview-race-${System.nanoTime()}",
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
                prefsName = "preview-lowimpact-${System.nanoTime()}",
            ),
        ).also { viewModels += it }
    }

    private fun syncCoordinator(): HealthSyncCoordinator {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val source = object : HealthDailySource {
            override val requiredPermissions: Set<String> = setOf("sleep", "hr")

            override suspend fun status(): HealthConnectStatus = HealthConnectStatus.AVAILABLE

            override suspend fun grantedPermissions(): Set<String> = requiredPermissions

            override suspend fun read(from: LocalDate, to: LocalDate, zoneId: ZoneId): HealthConnectReadResult =
                HealthConnectReadResult(
                    days = emptyList(),
                    missingPermissions = emptySet(),
                )
        }
        val store = HealthSyncStore(context, prefsName = "preview-gate-${System.nanoTime()}")
        val service = HealthSyncService(
            source = source,
            metricsRepository = metrics,
            profileRepository = profiles,
            syncStore = store,
            clock = Clock.fixed(Instant.parse("2026-11-02T12:00:00Z"), ZoneOffset.UTC),
        )
        return HealthSyncCoordinator(source, service, store, CoroutineScope(SupervisorJob() + dispatcher))
    }

    private fun profile() = AthleteProfile(
        id = "athlete-1",
        birthDate = LocalDate.of(1988, 1, 1),
        sex = Sex.MALE,
        restingHeartRate = 58,
        maxHeartRateObserved = 187,
        experience = Experience.INTERMEDIATE,
        timezone = "America/Sao_Paulo",
        weeklyAvailability = WeeklyAvailability(
            mapOf(
                DayOfWeek.MONDAY to 30,
                DayOfWeek.TUESDAY to 30,
                DayOfWeek.THURSDAY to 40,
                DayOfWeek.SATURDAY to 60,
                DayOfWeek.SUNDAY to 90,
            ),
        ),
    )
}
