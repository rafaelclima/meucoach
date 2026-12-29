package com.meucoach.app.ui.trends

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.meucoach.app.application.TrainingSignalSource
import com.meucoach.app.application.WeeklyReviewAssembler
import com.meucoach.app.time.FakeTimeProvider
import com.meucoach.app.time.TimeProvider
import com.meucoach.core.data.db.MeuCoachDatabase
import com.meucoach.core.data.repository.ActivityRepository
import com.meucoach.core.data.repository.CheckInRepository
import com.meucoach.core.data.repository.DailyMetricsRepository
import com.meucoach.core.data.repository.DailyPrescriptionRepository
import com.meucoach.core.data.repository.NewRaceEvent
import com.meucoach.core.data.repository.ProfileRepository
import com.meucoach.core.data.repository.RaceEventRepository
import com.meucoach.core.data.repository.SessionExecutionRepository
import com.meucoach.core.data.repository.TrainingPlanRepository
import com.meucoach.core.domain.prescription.DailyPrescription
import com.meucoach.core.domain.prescription.PlannedSession
import com.meucoach.core.domain.prescription.PrescriptionAdjustment
import com.meucoach.core.domain.prescription.PrescriptionTargets
import com.meucoach.core.domain.prescription.QualityBlockReason
import com.meucoach.core.domain.prescription.SessionStatus
import com.meucoach.core.domain.prescription.TargetKind
import com.meucoach.core.domain.prescription.WeeklyPlan
import com.meucoach.core.domain.prescription.WorkoutType
import com.meucoach.core.domain.review.WeeklyReviewObservationKind
import com.meucoach.core.domain.review.WeeklyReviewStatus
import com.meucoach.core.model.ActivitySample
import com.meucoach.core.model.ActivitySource
import com.meucoach.core.model.AthleteProfile
import com.meucoach.core.model.DailyCheckIn
import com.meucoach.core.model.DailyMetrics
import com.meucoach.core.model.DataConfidence
import com.meucoach.core.model.ImportedActivity
import com.meucoach.core.model.Pace
import com.meucoach.core.model.RaceDistance
import com.meucoach.core.model.Sex
import com.meucoach.core.model.Sport
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.first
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
class TrendsViewModelTest {
    private val dispatcher = UnconfinedTestDispatcher()
    private val zone = ZoneId.of("America/Sao_Paulo")
    private lateinit var database: MeuCoachDatabase
    private lateinit var profiles: ProfileRepository
    private lateinit var activities: ActivityRepository
    private lateinit var plans: TrainingPlanRepository
    private lateinit var raceEvents: RaceEventRepository
    private lateinit var prescriptions: DailyPrescriptionRepository
    private lateinit var checkIns: CheckInRepository
    private lateinit var metrics: DailyMetricsRepository
    private lateinit var executionRepository: SessionExecutionRepository
    private lateinit var signals: TrainingSignalSource

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        val context = ApplicationProvider.getApplicationContext<Context>()
        database =
            Room
                .inMemoryDatabaseBuilder(context, MeuCoachDatabase::class.java)
                .allowMainThreadQueries()
                .build()
        val clock = Clock.fixed(Instant.parse("2026-10-30T12:00:00Z"), ZoneOffset.UTC)
        profiles = ProfileRepository(database, clock)
        plans = TrainingPlanRepository(database, clock)
        raceEvents = RaceEventRepository(database, clock)
        prescriptions = DailyPrescriptionRepository(database, clock)
        checkIns = CheckInRepository(database, clock)
        metrics = DailyMetricsRepository(database, clock)
        executionRepository = SessionExecutionRepository(database, clock)
        activities =
            ActivityRepository(
                database = database,
                clock = clock,
                zoneId = zone,
                idGenerator = { "activity-${System.nanoTime()}" },
            )
        signals = TrainingSignalSource(checkIns, metrics, activities, executionRepository)
    }

    @After
    fun tearDown() {
        database.close()
        Dispatchers.resetMain()
    }

    @Test
    fun `builds the load snapshot from activities and profile`(): Unit = runBlocking {
        profiles.saveProfile(profile())
        activities.saveImportedActivity(activity(), "sha")

        val state = viewModel().uiState.first {
            !it.isLoading
        }

        assertThat(state.snapshot).isNotNull
        assertThat(state.snapshot?.hasData).isTrue()
        assertThat(state.snapshot?.ctl).isGreaterThan(0.0)
        assertThat(state.snapshot?.daily).hasSize(42)
        assertThat(state.activityTrends?.totalKilometers).isEqualTo(5.0)
    }

    @Test
    fun `returns no snapshot without a profile`(): Unit = runBlocking {
        val state = viewModel().uiState.first {
            !it.isLoading
        }

        assertThat(state.profile).isNull()
        assertThat(state.snapshot).isNull()
    }

    @Test
    fun `reports missing load without activities`(): Unit = runBlocking {
        profiles.saveProfile(profile())

        val state = viewModel().uiState.first {
            !it.isLoading
        }

        assertThat(state.snapshot?.hasData).isFalse()
        assertThat(state.snapshot?.acwr).isNull()
        assertThat(state.intensity).isNull()
    }

    @Test
    fun `measures the intensity split from stored samples`(): Unit = runBlocking {
        profiles.saveProfile(profile().copy(lactateThresholdHeartRate = 160))
        activities.saveImportedActivity(
            activity().copy(
                samples = listOf(
                    ActivitySample(offsetSec = 0, heartRate = 140),
                    ActivitySample(offsetSec = 600, heartRate = 140),
                ),
            ),
            "sha",
        )

        val state = viewModel().uiState.first {
            !it.isLoading
        }

        assertThat(state.intensity).isNotNull
        assertThat(state.intensity?.easySec).isEqualTo(600)
        assertThat(state.intensity?.sessions).isEqualTo(1)
        assertThat(state.intensity?.confidence).isEqualTo(DataConfidence.LOW)
    }

    @Test
    fun `leaves intensity empty without a calibrated threshold`(): Unit = runBlocking {
        profiles.saveProfile(profile())
        activities.saveImportedActivity(
            activity().copy(
                samples = listOf(
                    ActivitySample(offsetSec = 0, heartRate = 140),
                    ActivitySample(offsetSec = 600, heartRate = 140),
                ),
            ),
            "sha",
        )

        val state = viewModel().uiState.first {
            !it.isLoading
        }

        assertThat(state.intensity).isNull()
    }

    @Test
    fun `summarizes plan completion from stored sessions`(): Unit = runBlocking {
        profiles.saveProfile(profile())
        // Sessions are keyed by (weekStart, date), so a plan cannot hold two on the same
        // day. Anchoring on last week keeps the test independent of the current weekday.
        val today = LocalDate.now()
        val monday = today.with(
            java.time.temporal.TemporalAdjusters.previousOrSame(java.time.DayOfWeek.MONDAY),
        )
        val weekStart = monday.minusWeeks(1)
        plans.saveWeek(
            WeeklyPlan(
                weekStart = weekStart,
                sessions = listOf(
                    session(weekStart, SessionStatus.DONE),
                    session(weekStart.plusDays(2), SessionStatus.CLOSED),
                ),
                weeklyMinutes = 60,
                longRunMinutes = null,
                qualityCount = 0,
                rationale = "Plano.",
                confidence = DataConfidence.MEDIUM,
                ruleIds = listOf("R-ZONE-01"),
                evidenceIds = listOf("EV-SEILER-2010"),
            ),
        )

        val state = viewModel().uiState.first {
            !it.isLoading
        }

        assertThat(state.planCompletion?.planned).isEqualTo(2)
        assertThat(state.planCompletion?.done).isEqualTo(1)
        assertThat(state.planCompletion?.skipped).isEqualTo(1)
        assertThat(state.planCompletion?.completionRatio).isEqualTo(0.5)
    }

    @Test
    fun `event dates leave the adherence denominator`(): Unit = runBlocking {
        profiles.saveProfile(profile())
        val today = LocalDate.now()
        val monday = today.with(
            java.time.temporal.TemporalAdjusters.previousOrSame(java.time.DayOfWeek.MONDAY),
        )
        val weekStart = monday.minusWeeks(1)
        val eventDate = weekStart.plusDays(2)
        plans.saveWeek(
            WeeklyPlan(
                weekStart = weekStart,
                sessions = listOf(
                    session(weekStart, SessionStatus.DONE),
                    session(eventDate, SessionStatus.PLANNED),
                ),
                weeklyMinutes = 60,
                longRunMinutes = null,
                qualityCount = 0,
                rationale = "Plano.",
                confidence = DataConfidence.MEDIUM,
                ruleIds = listOf("R-ZONE-01"),
                evidenceIds = listOf("EV-SEILER-2010"),
            ),
        )
        raceEvents.create(NewRaceEvent(RaceDistance.TEN_K, eventDate))

        val state = viewModel().uiState.first { !it.isLoading }

        assertThat(state.planCompletion?.planned).isEqualTo(1)
        assertThat(state.planCompletion?.done).isEqualTo(1)
        assertThat(state.planCompletion?.completionRatio).isEqualTo(1.0)
    }

    @Test
    fun `reloads activity trends with the selected period`(): Unit = runBlocking {
        profiles.saveProfile(profile())
        val viewModel = viewModel()
        val collector = launch { viewModel.uiState.collect() }
        val initial = withTimeout(TIMEOUT_MILLIS) {
            viewModel.uiState.first { !it.isLoading }
        }

        assertThat(initial.period).isEqualTo(TrendsPeriod.WEEKS_6)
        assertThat(initial.activityTrends?.weeks).hasSize(6)
        assertThat(initial.activityTrends?.heatmap).isNotEmpty()
        assertThat(initial.activityTrends?.consistency?.windowDays).isEqualTo(42)

        viewModel.selectPeriod(TrendsPeriod.WEEKS_26)
        val updated = withTimeout(TIMEOUT_MILLIS) {
            viewModel.uiState.first {
                it.period == TrendsPeriod.WEEKS_26 && it.activityTrends?.weeks?.size == 26
            }
        }

        assertThat(updated.activityTrends?.weeks).hasSize(26)
        assertThat(updated.activityTrends?.consistency?.windowDays).isEqualTo(182)
        assertThat(updated.snapshot).isSameAs(initial.snapshot)
        assertThat(updated.intensity).isSameAs(initial.intensity)
        assertThat(updated.planCompletion).isSameAs(initial.planCompletion)
        assertThat(updated.weeklyReview).isSameAs(initial.weeklyReview)
        assertThat(updated.currentWeekPlan).isSameAs(initial.currentWeekPlan)
        collector.cancel()
    }

    @Test
    fun `reacts to new activity, profile and check-in without recreating the view model`(): Unit = runBlocking {
        val time = fixedTime()
        val initialProfile = profile()
        profiles.saveProfile(initialProfile)
        val viewModel = viewModel(time)
        val collector = launch { viewModel.uiState.collect() }
        try {
            val initial = withTimeout(TIMEOUT_MILLIS) {
                viewModel.uiState.first { !it.isLoading && it.profile != null }
            }
            assertThat(initial.snapshot?.hasData).isFalse()

            val runStart = time.today.value.minusDays(1).atTime(7, 0).atZone(zone).toInstant()
            activities.saveImportedActivity(
                activity().copy(
                    startTime = runStart,
                    samples = listOf(
                        ActivitySample(offsetSec = 0, heartRate = 140),
                        ActivitySample(offsetSec = 600, heartRate = 140),
                    ),
                ),
                "reactive-run",
            )
            val afterRun = withTimeout(TIMEOUT_MILLIS) {
                viewModel.uiState.first { it.snapshot?.hasData == true }
            }
            assertThat(afterRun.snapshot?.ctl).isGreaterThan(0.0)
            assertThat(afterRun.activityTrends?.totalKilometers).isEqualTo(5.0)
            assertThat(afterRun.intensity).isNull()

            profiles.saveProfile(initialProfile.copy(lactateThresholdHeartRate = 160))
            val afterProfile = withTimeout(TIMEOUT_MILLIS) {
                viewModel.uiState.first { it.profile?.lactateThresholdHeartRate == 160 }
            }
            assertThat(afterProfile.intensity?.easySec).isEqualTo(600)

            val reviewDate = time.today.value
                .with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                .minusWeeks(1)
                .plusDays(2)
            checkIns.save(
                DailyCheckIn(
                    date = reviewDate,
                    sleepQuality = 3,
                    fatigue = 3,
                    soreness = 2,
                    stress = 2,
                    illnessOrInjury = true,
                ),
            )
            val afterCheckIn = withTimeout(TIMEOUT_MILLIS) {
                viewModel.uiState.first { state ->
                    state.weeklyReview?.observations?.any {
                        it.kind == WeeklyReviewObservationKind.ILLNESS_SIGNAL
                    } == true
                }
            }
            assertThat(afterCheckIn.weeklyReview?.observations?.map { it.kind })
                .contains(WeeklyReviewObservationKind.ILLNESS_SIGNAL)
        } finally {
            collector.cancel()
        }
    }

    @Test
    fun `plan change refreshes completion without recomputing the heavy base`(): Unit = runBlocking {
        profiles.saveProfile(profile().copy(lactateThresholdHeartRate = 160))
        val time = fixedTime()
        val today = time.today.value
        activities.saveImportedActivity(
            activity().copy(
                startTime = today.atTime(7, 0).atZone(zone).toInstant(),
                samples = listOf(
                    ActivitySample(offsetSec = 0, heartRate = 140),
                    ActivitySample(offsetSec = 600, heartRate = 140),
                ),
            ),
            "base-run",
        )
        val viewModel = viewModel(time)
        val collector = launch { viewModel.uiState.collect() }
        try {
            val initial = withTimeout(TIMEOUT_MILLIS) {
                viewModel.uiState.first { !it.isLoading && it.activityTrends != null }
            }
            val weekStart = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
            plans.saveWeek(
                WeeklyPlan(
                    weekStart = weekStart,
                    sessions = listOf(session(weekStart.plusDays(1), SessionStatus.DONE)),
                    weeklyMinutes = 30,
                    longRunMinutes = null,
                    qualityCount = 0,
                    rationale = "Plano.",
                    confidence = DataConfidence.MEDIUM,
                    ruleIds = listOf("R-ZONE-01"),
                    evidenceIds = listOf("EV-SEILER-2010"),
                ),
            )
            val updated = withTimeout(TIMEOUT_MILLIS) {
                viewModel.uiState.first { it.planCompletion?.planned == 1 }
            }
            assertThat(updated.snapshot).isSameAs(initial.snapshot)
            assertThat(updated.intensity).isSameAs(initial.intensity)
        } finally {
            collector.cancel()
        }
    }

    @Test
    fun `keeps intensity null without a threshold even with sampled runs`(): Unit = runBlocking {
        profiles.saveProfile(profile())
        val samples = listOf(
            ActivitySample(offsetSec = 0, heartRate = 140),
            ActivitySample(offsetSec = 600, heartRate = 140),
        )
        activities.saveImportedActivity(activity().copy(samples = samples), "run-sampled")
        activities.saveImportedActivity(
            activity().copy(sport = Sport.TREADMILL, samples = samples),
            "treadmill-sampled",
        )

        val state = withTimeout(TIMEOUT_MILLIS) {
            viewModel().uiState.first { !it.isLoading }
        }

        assertThat(state.profile).isNotNull
        assertThat(state.activityTrends).isNotNull
        assertThat(state.intensity).isNull()
    }

    @Test
    fun `keeps the selected period without a profile`(): Unit = runBlocking {
        val viewModel = viewModel()
        viewModel.selectPeriod(TrendsPeriod.WEEKS_26)

        val state = withTimeout(TIMEOUT_MILLIS) {
            viewModel.uiState.first { !it.isLoading }
        }

        assertThat(state.profile).isNull()
        assertThat(state.snapshot).isNull()
        assertThat(state.activityTrends).isNull()
        assertThat(state.intensity).isNull()
        assertThat(state.planCompletion).isNull()
        assertThat(state.weeklyReview).isNull()
        assertThat(state.currentWeekPlan).isNull()
        assertThat(state.readinessHistory).isEmpty()
        assertThat(state.period).isEqualTo(TrendsPeriod.WEEKS_26)
    }

    @Test
    fun `exposes check-in history in readiness`(): Unit = runBlocking {
        profiles.saveProfile(profile())
        val time = fixedTime()
        val today = time.today.value
        checkIns.save(DailyCheckIn(today, sleepQuality = 4, fatigue = 2, soreness = 1, stress = 2))

        val state = withTimeout(TIMEOUT_MILLIS) {
            viewModel(time).uiState.first { !it.isLoading && it.readinessHistory.isNotEmpty() }
        }

        assertThat(state.readinessHistory).hasSize(1)
        val day = state.readinessHistory.single()
        assertThat(day.date).isEqualTo(today)
        assertThat(day.hasCheckIn).isTrue()
    }

    @Test
    fun `starts with an empty readiness history`(): Unit = runBlocking {
        profiles.saveProfile(profile())

        val state = withTimeout(TIMEOUT_MILLIS) {
            viewModel(fixedTime()).uiState.first { !it.isLoading }
        }

        assertThat(state.readinessHistory).isEmpty()
    }

    @Test
    fun `ignores readiness metrics older than the history window`(): Unit = runBlocking {
        profiles.saveProfile(profile())
        val time = fixedTime()
        val today = time.today.value
        metrics.saveAll(
            listOf(
                DailyMetrics(
                    date = today.minusDays(14),
                    sleepDurationMin = 420,
                    restingHeartRate = 55.0,
                    hrvRmssdMs = 60.0,
                ),
                DailyMetrics(
                    date = today.minusDays(80),
                    sleepDurationMin = 420,
                    restingHeartRate = 55.0,
                    hrvRmssdMs = 60.0,
                ),
            ),
        )

        val state = withTimeout(TIMEOUT_MILLIS) {
            viewModel(time).uiState.first { !it.isLoading }
        }

        assertThat(state.readinessHistory).isEmpty()
    }

    @Test
    fun `updates readiness history when the current check-in changes`(): Unit = runBlocking {
        profiles.saveProfile(profile())
        val time = fixedTime()
        val today = time.today.value
        val viewModel = viewModel(time)
        val collector = launch { viewModel.uiState.collect() }
        try {
            val initial = withTimeout(TIMEOUT_MILLIS) {
                viewModel.uiState.first { !it.isLoading }
            }
            assertThat(initial.readinessHistory).isEmpty()

            checkIns.save(DailyCheckIn(today, sleepQuality = 1, fatigue = 5, soreness = 5, stress = 5))
            val low = withTimeout(TIMEOUT_MILLIS) {
                viewModel.uiState.first { state ->
                    state.readinessHistory.any { it.date == today && it.hasCheckIn }
                }
            }
            val lowScore = low.readinessHistory.single { it.date == today }.score
            assertThat(lowScore).isZero()

            checkIns.save(DailyCheckIn(today, sleepQuality = 5, fatigue = 1, soreness = 1, stress = 1))
            val recovered = withTimeout(TIMEOUT_MILLIS) {
                viewModel.uiState.first { state ->
                    val day = state.readinessHistory.firstOrNull { it.date == today }
                    day != null && day.score > lowScore
                }
            }
            assertThat(recovered.readinessHistory.single { it.date == today }.score).isEqualTo(100)
        } finally {
            collector.cancel()
        }
    }

    @Test
    fun `shows a non-technical error when the trends pipeline fails`(): Unit = runBlocking {
        val viewModel = viewModel()
        database.close()
        val collector = launch { viewModel.uiState.collect() }
        try {
            val failed = withTimeout(TIMEOUT_MILLIS) {
                viewModel.uiState.first { it.errorMessage != null }
            }
            assertThat(failed.isLoading).isFalse()
            assertThat(failed.profile).isNull()
            assertThat(failed.errorMessage)
                .isEqualTo("Não foi possível carregar suas tendências. Tente de novo.")

            viewModel.retry()
            val afterRetry = withTimeout(TIMEOUT_MILLIS) {
                viewModel.uiState.first { !it.isLoading && it.errorMessage != null }
            }
            assertThat(afterRetry.isLoading).isFalse()
            assertThat(afterRetry.errorMessage).isNotNull()
        } finally {
            collector.cancel()
        }
    }

    @Test
    fun `retry recovers after a transient failure keeping the last good state`(): Unit = runBlocking {
        profiles.saveProfile(profile())
        val time = FlakyNowTimeProvider(fixedTime())
        val today = time.today.value
        val viewModel = viewModel(time)
        val collector = launch { viewModel.uiState.collect() }
        try {
            val initial = withTimeout(TIMEOUT_MILLIS) {
                viewModel.uiState.first { !it.isLoading && it.profile != null }
            }
            assertThat(initial.errorMessage).isNull()

            time.failNow = true
            checkIns.save(DailyCheckIn(today, sleepQuality = 4, fatigue = 2, soreness = 1, stress = 2))
            val failed = withTimeout(TIMEOUT_MILLIS) {
                viewModel.uiState.first { it.errorMessage != null }
            }
            assertThat(failed.isLoading).isFalse()
            assertThat(failed.profile).isNotNull()
            assertThat(failed.snapshot).isSameAs(initial.snapshot)
            assertThat(failed.errorMessage)
                .isEqualTo("Não foi possível carregar suas tendências. Tente de novo.")

            time.failNow = false
            viewModel.retry()
            val recovered = withTimeout(TIMEOUT_MILLIS) {
                viewModel.uiState.first { it.errorMessage == null && it.profile != null }
            }
            assertThat(recovered.isLoading).isFalse()
            assertThat(recovered.readinessHistory.any { it.date == today && it.hasCheckIn }).isTrue()
        } finally {
            collector.cancel()
        }
    }

    @Test
    fun `consolidates the last closed week from stored plan and activities`(): Unit = runBlocking {
        profiles.saveProfile(profile())
        val today = LocalDate.of(2026, 10, 30)
        val weekStart = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).minusWeeks(1)
        plans.saveWeek(
            WeeklyPlan(
                weekStart = weekStart,
                sessions = listOf(
                    session(weekStart.plusDays(1), SessionStatus.DONE),
                    session(weekStart.plusDays(3), SessionStatus.CLOSED),
                ),
                weeklyMinutes = 60,
                longRunMinutes = null,
                qualityCount = 0,
                rationale = "Plano.",
                confidence = DataConfidence.MEDIUM,
                ruleIds = listOf("R-ZONE-01"),
                evidenceIds = listOf("EV-SEILER-2010"),
            ),
        )
        activities.saveImportedActivity(
            activity().copy(
                startTime = weekStart.plusDays(1).atTime(7, 0).atZone(zone).toInstant(),
                durationSec = 2_400,
            ),
            "sha",
        )
        metrics.saveAll(
            (0..4).map { offset ->
                DailyMetrics(date = weekStart.plusDays(offset.toLong()), sleepDurationMin = 420)
            },
        )

        val state = viewModel(fixedTime()).uiState.first { !it.isLoading }

        val review = state.weeklyReview
        assertThat(review).isNotNull
        assertThat(review?.weekStart).isEqualTo(weekStart)
        assertThat(review?.status).isEqualTo(WeeklyReviewStatus.AVAILABLE)
        assertThat(review?.adherence?.planned).isEqualTo(2)
        assertThat(review?.adherence?.done).isEqualTo(1)
        assertThat(review?.adherence?.skipped).isEqualTo(1)
        assertThat(review?.volume?.plannedMin).isEqualTo(60)
        assertThat(review?.volume?.executedMin).isEqualTo(40)
        assertThat(review?.volume?.percentOfPlan).isEqualTo(67)
        assertThat(review?.sleep?.measuredNights).isEqualTo(5)
        assertThat(review?.readiness?.measuredDays).isEqualTo(5)
        assertThat(review?.observations?.map { it.kind })
            .contains(
                WeeklyReviewObservationKind.ADHERENCE_PARTIAL,
                WeeklyReviewObservationKind.VOLUME_BELOW_PLAN,
            )
    }

    @Test
    fun `reviews the last closed week instead of the current one`(): Unit = runBlocking {
        profiles.saveProfile(profile())
        val today = LocalDate.of(2026, 10, 30)
        val monday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

        val state = viewModel(fixedTime()).uiState.first { !it.isLoading }

        assertThat(state.weeklyReview?.weekStart).isEqualTo(monday.minusWeeks(1))
        assertThat(state.weeklyReview?.status).isEqualTo(WeeklyReviewStatus.EMPTY_NO_DATA)
    }

    @Test
    fun `keeps the weekly review honest without a plan`(): Unit = runBlocking {
        profiles.saveProfile(profile())
        val today = LocalDate.of(2026, 10, 30)
        val weekStart = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).minusWeeks(1)
        activities.saveImportedActivity(
            activity().copy(
                startTime = weekStart.plusDays(2).atTime(7, 0).atZone(zone).toInstant(),
                durationSec = 1_800,
            ),
            "sha",
        )

        val state = viewModel(fixedTime()).uiState.first { !it.isLoading }

        val review = state.weeklyReview
        assertThat(review?.status).isEqualTo(WeeklyReviewStatus.EMPTY_NO_PLAN)
        assertThat(review?.adherence).isNull()
        assertThat(review?.volume?.executedMin).isEqualTo(30)
        assertThat(review?.volume?.plannedMin).isNull()
        assertThat(review?.volume?.percentOfPlan).isNull()
    }

    private fun fixedTime() = FakeTimeProvider(Instant.parse("2026-10-30T12:00:00Z"), zone)

    private fun viewModel(time: TimeProvider = FakeTimeProvider()) = TrendsViewModel(
        profileRepository = profiles,
        activityRepository = activities,
        planRepository = plans,
        raceEventRepository = raceEvents,
        signalSource = signals,
        timeProvider = time,
        weeklyReviewAssembler = WeeklyReviewAssembler(prescriptions),
    )

    @Test
    fun `reports a kept quality from the stored day decision`(): Unit = runBlocking {
        profiles.saveProfile(profile())
        val today = LocalDate.of(2026, 10, 30)
        val weekStart = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).minusWeeks(1)
        val qualityDate = weekStart.plusDays(2)
        val linked = savedId(
            activities.saveImportedActivity(
                activity().copy(
                    startTime = qualityDate.atTime(7, 0).atZone(zone).toInstant(),
                    durationSec = 2_400,
                ),
                "quality-sha",
            ),
        )
        plans.saveWeek(
            WeeklyPlan(
                weekStart = weekStart,
                sessions = listOf(qualitySession(qualityDate, SessionStatus.DONE, linked)),
                weeklyMinutes = 40,
                longRunMinutes = null,
                qualityCount = 1,
                rationale = "Plano.",
                confidence = DataConfidence.MEDIUM,
                ruleIds = listOf("R-ZONE-01", "R-PER-03"),
                evidenceIds = listOf("EV-SEILER-2010"),
            ),
        )
        prescriptions.append(keepPrescription(qualityDate))

        val state = viewModel(fixedTime()).uiState.first { !it.isLoading }

        val quality = state.weeklyReview?.quality
        assertThat(quality?.planned).isEqualTo(1)
        assertThat(quality?.kept).isEqualTo(1)
        assertThat(quality?.downgraded).isZero()
    }

    @Test
    fun `reports a downgraded quality with the day reason`(): Unit = runBlocking {
        profiles.saveProfile(profile())
        val today = LocalDate.of(2026, 10, 30)
        val weekStart = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).minusWeeks(1)
        val qualityDate = weekStart.plusDays(2)
        plans.saveWeek(
            WeeklyPlan(
                weekStart = weekStart,
                sessions = listOf(qualitySession(qualityDate, SessionStatus.PLANNED, null)),
                weeklyMinutes = 40,
                longRunMinutes = null,
                qualityCount = 1,
                rationale = "Plano.",
                confidence = DataConfidence.MEDIUM,
                ruleIds = listOf("R-ZONE-01", "R-PER-03"),
                evidenceIds = listOf("EV-SEILER-2010"),
            ),
        )
        prescriptions.append(downgradePrescription(qualityDate))

        val state = viewModel(fixedTime()).uiState.first { !it.isLoading }

        val quality = state.weeklyReview?.quality
        assertThat(quality?.planned).isEqualTo(1)
        assertThat(quality?.kept).isZero()
        assertThat(quality?.downgraded).isEqualTo(1)
        assertThat(quality?.firstDowngradeDetail).isEqualTo("check-in de hoje ausente")
    }

    @Test
    fun `credits unplanned runs as extra training in the volume`(): Unit = runBlocking {
        profiles.saveProfile(profile())
        val today = LocalDate.of(2026, 10, 30)
        val weekStart = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).minusWeeks(1)
        val linked = savedId(
            activities.saveImportedActivity(
                activity().copy(
                    startTime = weekStart.plusDays(1).atTime(7, 0).atZone(zone).toInstant(),
                    durationSec = 2_400,
                ),
                "planned-sha",
            ),
        )
        activities.saveImportedActivity(
            activity().copy(
                startTime = weekStart.plusDays(3).atTime(7, 0).atZone(zone).toInstant(),
                durationSec = 1_680,
            ),
            "extra-sha",
        )
        plans.saveWeek(
            WeeklyPlan(
                weekStart = weekStart,
                sessions = listOf(session(weekStart.plusDays(1), SessionStatus.DONE).copy(activityId = linked)),
                weeklyMinutes = 40,
                longRunMinutes = null,
                qualityCount = 0,
                rationale = "Plano.",
                confidence = DataConfidence.MEDIUM,
                ruleIds = listOf("R-ZONE-01"),
                evidenceIds = listOf("EV-SEILER-2010"),
            ),
        )

        val state = viewModel(fixedTime()).uiState.first { !it.isLoading }

        assertThat(state.weeklyReview?.volume?.executedMin).isEqualTo(68)
        assertThat(state.weeklyReview?.volume?.extraMin).isEqualTo(28)
    }

    private fun qualitySession(date: LocalDate, status: SessionStatus, activityId: String?) = PlannedSession(
        date = date,
        type = WorkoutType.QUALITY,
        title = "Ritmo forte",
        durationMin = 40,
        rationale = "Base.",
        ruleIds = listOf("R-ZONE-01", "R-PER-03"),
        evidenceIds = listOf("EV-SEILER-2010"),
        status = status,
        completionEvidence = if (status == SessionStatus.DONE) {
            com.meucoach.core.model.CompletionEvidence.ACTIVITY
        } else {
            null
        },
        activityId = activityId,
    )

    private fun keepPrescription(date: LocalDate) = DailyPrescription(
        date = date,
        plannedSessionId = "plan-$date",
        plannedType = WorkoutType.QUALITY,
        plannedTitle = "Ritmo forte",
        plannedDurationMin = 40,
        prescribedType = WorkoutType.QUALITY,
        title = "Ritmo forte",
        prescribedDurationMin = 40,
        targets = PrescriptionTargets(zone = "T", rpe = 7, primary = TargetKind.RPE),
        adjustment = PrescriptionAdjustment.KEEP,
        rationale = "Dia verde.",
        ruleIds = listOf("R-PER-03"),
        evidenceIds = listOf("EV-SEILER-2010"),
        confidence = DataConfidence.MEDIUM,
        engineVersion = "daily-prescription-v6",
        inputsHash = "hash-keep",
    )

    private fun downgradePrescription(date: LocalDate) = DailyPrescription(
        date = date,
        plannedSessionId = "plan-$date",
        plannedType = WorkoutType.QUALITY,
        plannedTitle = "Ritmo forte",
        plannedDurationMin = 40,
        prescribedType = WorkoutType.EASY,
        title = "Fácil e conversável",
        prescribedDurationMin = 40,
        targets = PrescriptionTargets(zone = "Z2", rpe = 4, primary = TargetKind.RPE),
        adjustment = PrescriptionAdjustment.DOWNGRADE,
        rationale = "Sem check-in.",
        ruleIds = listOf("R-PER-03", "R-PRESC-02"),
        evidenceIds = listOf("EV-SEILER-2010"),
        confidence = DataConfidence.MEDIUM,
        engineVersion = "daily-prescription-v6",
        inputsHash = "hash-downgrade",
        qualityBlockReason = QualityBlockReason.SUBJECTIVE_MISSING,
        decisionDetail = "check-in de hoje ausente",
        unlockHint = "Faça o check-in de hoje.",
    )

    private fun savedId(result: com.meucoach.core.data.repository.SaveActivityResult): String = when (result) {
        is com.meucoach.core.data.repository.SaveActivityResult.Saved -> result.id
        is com.meucoach.core.data.repository.SaveActivityResult.Duplicate -> result.id
        is com.meucoach.core.data.repository.SaveActivityResult.Replaced -> result.id
        is com.meucoach.core.data.repository.SaveActivityResult.Restored -> result.id
        is com.meucoach.core.data.repository.SaveActivityResult.ConflictingTrash -> result.id
    }

    private fun session(date: LocalDate, status: SessionStatus) = PlannedSession(
        date = date,
        type = WorkoutType.EASY,
        title = "Fácil",
        durationMin = 30,
        rationale = "Base.",
        ruleIds = listOf("R-ZONE-01"),
        evidenceIds = listOf("EV-SEILER-2010"),
        status = status,
        completionEvidence = if (status == SessionStatus.DONE) {
            com.meucoach.core.model.CompletionEvidence.LEGACY_UNVERIFIED
        } else {
            null
        },
        closureReason = if (status == SessionStatus.CLOSED) {
            com.meucoach.core.domain.prescription.SessionClosureReason.USER_SKIPPED
        } else {
            null
        },
        closedAt = if (status == SessionStatus.CLOSED) Instant.EPOCH else null,
    )

    private fun profile() = AthleteProfile(
        id = "athlete-1",
        birthDate = LocalDate.of(1988, 1, 1),
        sex = Sex.MALE,
        restingHeartRate = 58,
        maxHeartRateObserved = 187,
        thresholdPace = Pace.fromSecondsPerKm(360),
        timezone = "America/Sao_Paulo",
    )

    private fun activity() = ImportedActivity(
        source = ActivitySource.FIT,
        sport = Sport.RUNNING,
        startTime = Instant.now().minusSeconds(24 * 3_600),
        durationSec = 1_800,
        distanceM = 5_000.0,
        averageHeartRate = 150,
        averagePace = Pace.fromSecondsPerKm(360),
    )

    private companion object {
        const val TIMEOUT_MILLIS = 5_000L
    }
}

private class FlakyNowTimeProvider(private val delegate: FakeTimeProvider) : TimeProvider {
    @Volatile
    var failNow: Boolean = false

    override val today get() = delegate.today
    override val zoneId get() = delegate.zoneId

    override fun now(): Instant {
        if (failNow) throw IllegalStateException("Simulated clock failure")
        return delegate.now()
    }

    override fun refresh() = delegate.refresh()
}
