package com.meucoach.app.time

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.meucoach.app.application.CompleteSession
import com.meucoach.app.application.GetTodayDecision
import com.meucoach.app.application.GetTodayPrescription
import com.meucoach.app.application.ReplaceManualCompletion
import com.meucoach.app.application.ReplanContextBuilder
import com.meucoach.app.application.StartToRunCoordinator
import com.meucoach.app.application.TrainingSignalSource
import com.meucoach.app.application.UndoRaceAutoCompletion
import com.meucoach.app.application.UpgradeWeekOnOpening
import com.meucoach.app.firstrun.FirstRunMetricsStore
import com.meucoach.app.firstrun.FirstRunTipStore
import com.meucoach.app.health.HealthSyncCoordinator
import com.meucoach.app.health.HealthSyncGate
import com.meucoach.app.importer.RaceAutoCompletionStore
import com.meucoach.app.ui.checkin.CheckInViewModel
import com.meucoach.app.ui.checkin.HeatHint
import com.meucoach.app.ui.checkin.HeatHintSource
import com.meucoach.app.ui.today.TodayViewModel
import com.meucoach.app.ui.today.TodayWeatherState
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
import com.meucoach.core.data.repository.ProfileRepository
import com.meucoach.core.data.repository.RaceEventRepository
import com.meucoach.core.data.repository.SessionExecutionRepository
import com.meucoach.core.data.repository.TrainingPlanRepository
import com.meucoach.core.data.start.StartToRunStore
import com.meucoach.core.data.weather.WeatherApi
import com.meucoach.core.data.weather.WeatherFetchResult
import com.meucoach.core.data.weather.WeatherRepository
import com.meucoach.core.data.weather.WeatherRequest
import com.meucoach.core.model.AthleteProfile
import com.meucoach.core.model.DailyCheckIn
import com.meucoach.core.model.Sex
import com.meucoach.core.model.WeeklyAvailability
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
import java.time.Clock
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.temporal.TemporalAdjusters

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class TimeDrivenStateTest {
    private val dispatcher = UnconfinedTestDispatcher()
    private lateinit var database: MeuCoachDatabase
    private lateinit var firstRunMetrics: FirstRunMetricsStore
    private lateinit var firstRunTips: FirstRunTipStore

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room
            .inMemoryDatabaseBuilder(context, MeuCoachDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        firstRunMetrics = FirstRunMetricsStore(
            context = context,
            prefsName = "time-driven-metrics-${System.nanoTime()}",
        )
        firstRunTips = FirstRunTipStore(
            context = context,
            prefsName = "time-driven-tips-${System.nanoTime()}",
        )
        runBlocking { StartToRunStore(context).reset() }
    }

    @After
    fun tearDown() {
        database.close()
        Dispatchers.resetMain()
    }

    @Test
    fun `check-in at 23 59 stays on the current day and 00 01 shows the new day`(): Unit = runBlocking {
        val zone = ZoneId.of("America/Sao_Paulo")
        val clock = Clock.fixed(Instant.parse("2026-11-07T02:59:00Z"), ZoneOffset.UTC)
        val repository = CheckInRepository(database, clock)
        val time = FakeTimeProvider(Instant.parse("2026-11-07T02:59:00Z"), zone)
        val viewModel = CheckInViewModel(repository, time, firstRunMetrics, firstRunTips, NoHeatHintSource)

        val before = withTimeout(5_000) { viewModel.uiState.first { !it.isLoading } }
        assertThat(before.date).isEqualTo(LocalDate.of(2026, 11, 6))

        viewModel.update { it.copy(sleepQuality = 4, fatigue = 5, soreness = 2, stress = 3) }
        viewModel.save()
        withTimeout(5_000) { viewModel.uiState.first { it.isSaved } }
        assertThat(repository.get(LocalDate.of(2026, 11, 6))).isNotNull
        assertThat(repository.get(LocalDate.of(2026, 11, 7))).isNull()

        time.setNow(Instant.parse("2026-11-07T03:01:00Z"))
        val after = withTimeout(5_000) {
            viewModel.uiState.first { it.date == LocalDate.of(2026, 11, 7) && !it.isLoading }
        }
        assertThat(after.existing).isFalse()
        // ADR 0049 §2.2 option B: the new day suggests yesterday's answers as a draft.
        assertThat(after.form.fatigue).isEqualTo(5)

        viewModel.update { it.copy(fatigue = 2) }
        viewModel.save()
        withTimeout(5_000) { viewModel.uiState.first { it.isSaved } }
        assertThat(repository.get(LocalDate.of(2026, 11, 7))).isNotNull
        assertThat(repository.get(LocalDate.of(2026, 11, 6))?.fatigue).isEqualTo(5)
    }

    @Test
    fun `timezone change recalculates the local check-in date`(): Unit = runBlocking {
        val clock = Clock.fixed(Instant.parse("2026-11-07T03:30:00Z"), ZoneOffset.UTC)
        val repository = CheckInRepository(database, clock)
        val time = FakeTimeProvider(Instant.parse("2026-11-07T03:30:00Z"), ZoneId.of("America/Sao_Paulo"))
        val viewModel = CheckInViewModel(repository, time, firstRunMetrics, firstRunTips, NoHeatHintSource)

        withTimeout(5_000) {
            viewModel.uiState.first { !it.isLoading && it.date == LocalDate.of(2026, 11, 7) }
        }

        time.setZone(ZoneId.of("America/New_York"))
        val state = withTimeout(5_000) {
            viewModel.uiState.first { it.date == LocalDate.of(2026, 11, 6) && !it.isLoading }
        }

        assertThat(state.date).isEqualTo(LocalDate.of(2026, 11, 6))
        assertThat(time.now()).isEqualTo(Instant.parse("2026-11-07T03:30:00Z"))
    }

    @Test
    fun `today reloads the plan when the week rolls over`(): Unit = runBlocking {
        val clock = Clock.fixed(Instant.parse("2026-11-08T12:00:00Z"), ZoneOffset.UTC)
        val checkIns = CheckInRepository(database, clock)
        val metrics = DailyMetricsRepository(database, clock)
        val profiles = ProfileRepository(database, clock)
        val activities = ActivityRepository(
            database = database,
            clock = clock,
            zoneId = ZoneId.of("America/Sao_Paulo"),
        )
        val plans = TrainingPlanRepository(database, clock)
        val prescriptions = DailyPrescriptionRepository(database, clock)
        val sunday = LocalDate.of(2026, 11, 8)
        profiles.saveProfile(profile())
        checkIns.save(DailyCheckIn(sunday, sleepQuality = 4, fatigue = 2, soreness = 1, stress = 2))

        val time = FakeTimeProvider(Instant.parse("2026-11-08T12:00:00Z"), ZoneId.of("America/Sao_Paulo"))
        val executions = SessionExecutionRepository(database, clock)
        val raceEvents = RaceEventRepository(database, clock)
        val coordinator = settledCoordinator()
        val contexts = ReplanContextBuilder(
            plans = plans,
            profiles = profiles,
            checkIns = checkIns,
            signals = TrainingSignalSource(checkIns, metrics, activities, executions),
            raceEvents = raceEvents,
            timeProvider = time,
            startToRunStore = StartToRunStore(ApplicationProvider.getApplicationContext()),
        )
        val weatherOptIn = WeatherOptInStore(
            ApplicationProvider.getApplicationContext(),
            prefsName = "time-weather-${System.nanoTime()}",
        )
        val weather = WeatherRepository(
            api = object : WeatherApi {
                override suspend fun forecast(request: WeatherRequest): WeatherFetchResult =
                    WeatherFetchResult.Unavailable
            },
            dao = database.weatherSnapshotDao(),
            settings = weatherOptIn,
            clock = clock,
        )
        val viewModel = TodayViewModel(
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
                    "time-race-${System.nanoTime()}",
                ),
            ),
            time,
            GetTodayDecision(raceEvents, GetTodayPrescription(prescriptions)),
            coordinator,
            UpgradeWeekOnOpening(contexts, plans),
            StartToRunCoordinator(
                StartToRunStore(ApplicationProvider.getApplicationContext()),
                plans,
                checkIns,
            ),
            prescriptions,
            TodayWeatherState(weather, weatherOptIn),
            TreadmillHeatOverrideStore(
                ApplicationProvider.getApplicationContext(),
                prefsName = "time-treadmill-${System.nanoTime()}",
            ),
            com.meucoach.app.application.LowImpactWalkStore(
                ApplicationProvider.getApplicationContext(),
                prefsName = "time-lowimpact-${System.nanoTime()}",
            ),
        )

        val sundayState = withTimeout(5_000) {
            viewModel.uiState.first { it.today == sunday && it.plan.plan?.sessions?.isNotEmpty() == true }
        }
        assertThat(sundayState.plan.plan?.weekStart).isEqualTo(sunday.weekStart())

        time.setNow(Instant.parse("2026-11-09T12:00:00Z"))
        val monday = LocalDate.of(2026, 11, 9)
        val mondayState = withTimeout(5_000) {
            viewModel.uiState.first { it.today == monday && it.plan.plan?.weekStart == monday }
        }

        assertThat(mondayState.today).isEqualTo(monday)
        assertThat(mondayState.plan.plan?.weekStart).isEqualTo(monday.weekStart())
        assertThat(mondayState.plan.plan?.weekStart?.dayOfWeek).isEqualTo(DayOfWeek.MONDAY)
        assertThat(plans.getWeek(monday)?.weekStart).isEqualTo(monday)
    }

    private fun LocalDate.weekStart(): LocalDate = with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

    private suspend fun settledCoordinator(): HealthSyncCoordinator {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val source = FakeSource()
        val store = HealthSyncStore(context, prefsName = "time-gate-${System.nanoTime()}")
        val clock = Clock.fixed(Instant.parse("2026-11-08T12:00:00Z"), ZoneOffset.UTC)
        val service = HealthSyncService(
            source = source,
            metricsRepository = com.meucoach.core.data.repository.DailyMetricsRepository(database),
            profileRepository = com.meucoach.core.data.repository.ProfileRepository(database, clock),
            syncStore = store,
            clock = clock,
        )
        return HealthSyncCoordinator(
            source,
            service,
            store,
            kotlinx.coroutines.CoroutineScope(
                kotlinx.coroutines.SupervisorJob() + dispatcher,
            ),
        ).also { coordinator ->
            coordinator.syncOnResume()
            withTimeout(5_000) {
                coordinator.gate.first { it is HealthSyncGate.Ready || it is HealthSyncGate.Failed }
            }
        }
    }

    private class FakeSource : HealthDailySource {
        override val requiredPermissions: Set<String> = setOf("sleep", "hr")

        override suspend fun status(): HealthConnectStatus = HealthConnectStatus.AVAILABLE

        override suspend fun grantedPermissions(): Set<String> = requiredPermissions

        override suspend fun read(from: LocalDate, to: LocalDate, zoneId: ZoneId): HealthConnectReadResult =
            HealthConnectReadResult(
                days = emptyList(),
                missingPermissions = emptySet(),
            )
    }

    @Test
    fun `the profile timezone is the single source for the local day`(): Unit = runBlocking {
        val clock = Clock.fixed(Instant.parse("2026-11-07T03:30:00Z"), ZoneOffset.UTC)
        val profiles = ProfileRepository(database, clock)
        val scope = kotlinx.coroutines.CoroutineScope(
            kotlinx.coroutines.Dispatchers.Unconfined + kotlinx.coroutines.SupervisorJob(),
        )
        val provider = ProfileTimeProvider(profiles, clock, scope)
        try {
            profiles.saveProfile(profile(timezone = "America/New_York"))
            withTimeout(5_000) { provider.zoneId.first { it.id == "America/New_York" } }
            assertThat(provider.currentDate()).isEqualTo(LocalDate.of(2026, 11, 6))

            profiles.saveProfile(profile(timezone = "America/Sao_Paulo"))
            withTimeout(5_000) { provider.zoneId.first { it.id == "America/Sao_Paulo" } }

            assertThat(provider.currentDate()).isEqualTo(LocalDate.of(2026, 11, 7))
            assertThat(provider.now()).isEqualTo(Instant.parse("2026-11-07T03:30:00Z"))
        } finally {
            scope.cancel()
        }
    }

    private fun profile(timezone: String = "America/Sao_Paulo") = AthleteProfile(
        id = "athlete-1",
        birthDate = LocalDate.of(1988, 1, 1),
        sex = Sex.MALE,
        restingHeartRate = 58,
        maxHeartRateObserved = 187,
        timezone = timezone,
        weeklyAvailability = WeeklyAvailability(
            mapOf(
                DayOfWeek.MONDAY to 40,
                DayOfWeek.WEDNESDAY to 40,
                DayOfWeek.FRIDAY to 40,
                DayOfWeek.SUNDAY to 90,
            ),
        ),
    )

    private companion object {
        val NoHeatHintSource = object : HeatHintSource {
            override suspend fun current(): HeatHint? = null
        }
    }
}
