package com.meucoach.app.coach

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.meucoach.app.application.GetSessionComparison
import com.meucoach.app.time.FakeTimeProvider
import com.meucoach.app.ui.coach.CoachRunAnalysisLabels
import com.meucoach.core.data.db.MeuCoachDatabase
import com.meucoach.core.data.repository.ActivityRepository
import com.meucoach.core.data.repository.CheckInRepository
import com.meucoach.core.data.repository.DailyMetricsRepository
import com.meucoach.core.data.repository.DailyPrescriptionRepository
import com.meucoach.core.data.repository.SessionExecutionRepository
import com.meucoach.core.data.repository.TrainingPlanRepository
import com.meucoach.core.domain.coach.CoachNextSubject
import com.meucoach.core.domain.coach.CoachRunAnalysisCalculator
import com.meucoach.core.domain.feedback.SessionComparisonKind
import com.meucoach.core.domain.prescription.DailyPrescription
import com.meucoach.core.domain.prescription.PlannedSession
import com.meucoach.core.domain.prescription.PrescriptionAdjustment
import com.meucoach.core.domain.prescription.PrescriptionTargets
import com.meucoach.core.domain.prescription.SessionStatus
import com.meucoach.core.domain.prescription.TargetKind
import com.meucoach.core.domain.prescription.WeeklyPlan
import com.meucoach.core.domain.prescription.WorkoutType
import com.meucoach.core.model.ActivityLap
import com.meucoach.core.model.ActivitySample
import com.meucoach.core.model.ActivitySource
import com.meucoach.core.model.CompletionEvidence
import com.meucoach.core.model.DataConfidence
import com.meucoach.core.model.ImportedActivity
import com.meucoach.core.model.Pace
import com.meucoach.core.model.Sport
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.assertj.core.api.Assertions.assertThat
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class RoomCoachLastRunSourceTest {
    private lateinit var database: MeuCoachDatabase
    private lateinit var activities: ActivityRepository
    private lateinit var executions: SessionExecutionRepository
    private lateinit var plans: TrainingPlanRepository
    private lateinit var prescriptions: DailyPrescriptionRepository
    private lateinit var next: FakeNextSource
    private lateinit var source: RoomCoachLastRunSource
    private var nextId = 0

    private val clock = Clock.fixed(Instant.parse("2026-11-18T12:00:00Z"), ZoneOffset.UTC)
    private val today = LocalDate.of(2026, 11, 18)
    private val time = FakeTimeProvider(clock.instant(), ZoneOffset.UTC)

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room
            .inMemoryDatabaseBuilder(context, MeuCoachDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        activities = ActivityRepository(
            database = database,
            clock = clock,
            zoneId = ZoneOffset.UTC,
            idGenerator = { "run-${++nextId}" },
        )
        executions = SessionExecutionRepository(database, clock)
        plans = TrainingPlanRepository(database, clock)
        prescriptions = DailyPrescriptionRepository(database, clock)
        next = FakeNextSource(today)
        source = RoomCoachLastRunSource(
            activities = activities,
            plans = plans,
            prescriptions = prescriptions,
            comparisons = GetSessionComparison(activities, executions, prescriptions, plans),
            signals = RoomCoachSignalsSource(
                checkIns = CheckInRepository(database, clock),
                metrics = DailyMetricsRepository(database, clock),
                activities = activities,
                executions = executions,
            ),
            next = next,
            time = time,
        )
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun `picks the latest running or treadmill and ignores other sports`(): Unit = runBlocking {
        saveRun(start = "2026-11-17T10:00:00Z", sport = Sport.RUNNING)
        saveRun(start = "2026-11-18T10:00:00Z", sport = Sport.WALKING)
        val treadmill = saveRun(start = "2026-11-18T09:00:00Z", sport = Sport.TREADMILL)

        val data = source.load()

        assertThat(data?.activity?.id).isEqualTo(treadmill)
        assertThat(data?.summary?.sport).isEqualTo(Sport.TREADMILL)
    }

    @Test
    fun `ignores a run in the trash`(): Unit = runBlocking {
        val older = saveRun(start = "2026-11-17T10:00:00Z")
        val newer = saveRun(start = "2026-11-18T10:00:00Z")
        activities.deleteActivity(newer)

        val data = source.load()

        assertThat(data?.activity?.id).isEqualTo(older)
    }

    @Test
    fun `same day prefers the run linked to the session`(): Unit = runBlocking {
        val linked = saveRun(start = "2026-11-17T10:00:00Z")
        saveRun(start = "2026-11-17T12:00:00Z")
        plans.saveWeek(plan(linkedSession(linked)))
        executions.recordActivityExecution(
            plannedSessionId = "2026-11-16-2026-11-17",
            activityId = linked,
            startedAt = Instant.parse("2026-11-17T10:00:00Z"),
            durationSec = 1_800,
            distanceM = 5_000.0,
        )

        val data = source.load()

        assertThat(data?.activity?.id).isEqualTo(linked)
        assertThat(data?.session?.activityId).isEqualTo(linked)
        assertThat(data?.comparison?.kind).isEqualTo(SessionComparisonKind.LINKED)
    }

    @Test
    fun `same day without a link picks the most recent run`(): Unit = runBlocking {
        saveRun(start = "2026-11-17T10:00:00Z")
        val newer = saveRun(start = "2026-11-17T12:00:00Z")

        val data = source.load()

        assertThat(data?.activity?.id).isEqualTo(newer)
    }

    @Test
    fun `honors yesterday offset even when a newer run exists today`(): Unit = runBlocking {
        val yesterday = saveRun(start = "2026-11-17T10:00:00Z")
        saveRun(start = "2026-11-18T10:00:00Z")

        val data = source.load(dayOffset = -1)

        assertThat(data?.activity?.id).isEqualTo(yesterday)
        assertThat(data?.localDate).isEqualTo(LocalDate.of(2026, 11, 17))
    }

    @Test
    fun `a requested day without a run stays missing instead of falling back`(): Unit = runBlocking {
        saveRun(start = "2026-11-18T10:00:00Z")

        assertThat(source.load(dayOffset = -1)).isNull()
    }

    @Test
    fun `a run without a session is a free run`(): Unit = runBlocking {
        saveRun(start = "2026-11-17T10:00:00Z")

        val data = source.load()

        assertThat(data).isNotNull()
        assertThat(data?.session).isNull()
        assertThat(data?.prescription).isNull()
        assertThat(data?.execution).isNull()
        assertThat(data?.comparison?.kind).isEqualTo(SessionComparisonKind.FREE_RUN)
        assertThat(data?.checkIn).isNull()
        assertThat(data?.toRunInput()?.comparison?.kind).isEqualTo(SessionComparisonKind.FREE_RUN)
    }

    @Test
    fun `a run from another week looks up that week and its prescription`(): Unit = runBlocking {
        val run = saveRun(start = "2026-11-10T10:00:00Z")
        val session = linkedSession(run, date = LocalDate.of(2026, 11, 10))
        plans.saveWeek(plan(session, weekStart = LocalDate.of(2026, 11, 9)))
        prescriptions.append(prescription(date = session.date, session = session))

        val data = source.load()

        assertThat(data?.localDate).isEqualTo(session.date)
        assertThat(data?.session?.date).isEqualTo(session.date)
        assertThat(data?.prescription?.id).isNotNull()
        assertThat(data?.comparison?.kind).isEqualTo(SessionComparisonKind.LINKED)
        assertThat(data?.today).isEqualTo(today)
    }

    @Test
    fun `returns null without a running activity`(): Unit = runBlocking {
        saveRun(start = "2026-11-18T10:00:00Z", sport = Sport.WALKING)

        assertThat(source.load()).isNull()
    }

    @Test
    fun `the deterministic analysis card never carries device, raw file or GPS`(): Unit = runBlocking {
        saveRun(start = "2026-11-17T10:00:00Z", withSamples = true)

        val data = source.load()
        val input = data!!.toRunInput()
        val analysis = CoachRunAnalysisCalculator.calculate(input)
        val sections = CoachRunAnalysisLabels.deterministicSections(analysis)
            .joinToString("\n") { "${it.heading} ${it.text}" }

        assertThat(input.laps).isNotEmpty()
        assertThat(input.samples).isNotEmpty()
        assertThat(sections)
            .doesNotContain("Garmin")
            .doesNotContain("imports/run.fit")
            .doesNotContain("-23.5")
            .doesNotContain("-46.6")
            .doesNotContain("2026-11-17T10:00:00Z")
    }

    private suspend fun saveRun(start: String, sport: Sport = Sport.RUNNING, withSamples: Boolean = false): String {
        val instant = Instant.parse(start)
        val samples = if (withSamples) {
            listOf(
                ActivitySample(
                    offsetSec = 0,
                    timestamp = instant,
                    latitude = -23.5,
                    longitude = -46.6,
                    speedMps = 2.7,
                    heartRate = 145,
                ),
                ActivitySample(
                    offsetSec = 900,
                    timestamp = instant.plusSeconds(900),
                    latitude = -23.51,
                    longitude = -46.61,
                    speedMps = 2.8,
                    heartRate = 155,
                ),
            )
        } else {
            emptyList()
        }
        val saved = activities.saveImportedActivity(
            ImportedActivity(
                source = ActivitySource.FIT,
                sport = sport,
                startTime = instant,
                durationSec = 1_800,
                distanceM = 5_000.0,
                movingTimeSec = 1_750,
                averageHeartRate = 150,
                maxHeartRate = 170,
                averagePace = Pace.fromSecondsPerKm(360),
                averageCadenceSpm = 170,
                elevationGainM = 40.0,
                laps = listOf(
                    ActivityLap(index = 0, durationSec = 900, distanceM = 2_500.0),
                    ActivityLap(index = 1, durationSec = 900, distanceM = 2_500.0),
                ),
                samples = samples,
                deviceName = "Garmin",
            ),
            rawFilePath = "imports/run.fit",
        )
        return (saved as com.meucoach.core.data.repository.SaveActivityResult.Saved).id
    }

    private fun linkedSession(activityId: String, date: LocalDate = LocalDate.of(2026, 11, 17)) = PlannedSession(
        date = date,
        type = WorkoutType.EASY,
        title = "Rodagem",
        durationMin = 30,
        rationale = "Base aeróbica.",
        ruleIds = listOf("R-PLAN-02"),
        evidenceIds = listOf("EV-SEILER-2010"),
        status = SessionStatus.DONE,
        completionEvidence = CompletionEvidence.ACTIVITY,
        activityId = activityId,
    )

    private fun plan(session: PlannedSession, weekStart: LocalDate = LocalDate.of(2026, 11, 16)) = WeeklyPlan(
        weekStart = weekStart,
        sessions = listOf(session),
        weeklyMinutes = 30,
        longRunMinutes = null,
        qualityCount = 0,
        rationale = "Semana base.",
        confidence = DataConfidence.MEDIUM,
        ruleIds = listOf("R-PLAN-02"),
        evidenceIds = listOf("EV-SEILER-2010"),
        createdOn = weekStart,
    )

    private fun prescription(date: LocalDate, session: PlannedSession) = DailyPrescription(
        date = date,
        plannedSessionId = "2026-11-09-$date",
        plannedType = session.type,
        plannedTitle = session.title,
        plannedDurationMin = session.durationMin,
        prescribedType = session.type,
        title = session.title,
        prescribedDurationMin = session.durationMin,
        targets = PrescriptionTargets(primary = TargetKind.RPE),
        adjustment = PrescriptionAdjustment.KEEP,
        rationale = "Mantido.",
        ruleIds = listOf("R-PRESC-01"),
        evidenceIds = listOf("EV-SEILER-2010"),
        confidence = DataConfidence.MEDIUM,
        engineVersion = "daily-prescription-test",
        inputsHash = "prescription-hash",
    )

    private class FakeNextSource(private val today: LocalDate) : CoachNextSource {
        var session: PlannedSession? = null

        override fun observeNext(): Flow<CoachNextContext> = flowOf(
            CoachNextContext(
                subject = session?.let { CoachNextSubject.Training(it) },
                today = today,
                hasPlan = true,
                hasProfile = true,
            ),
        )
    }
}
