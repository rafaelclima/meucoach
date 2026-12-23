package com.meucoach.app.coach

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.meucoach.app.time.FakeTimeProvider
import com.meucoach.app.ui.coach.CoachApplyWorkoutLabels
import com.meucoach.core.data.db.MeuCoachDatabase
import com.meucoach.core.data.db.entity.plannedSessionId
import com.meucoach.core.data.repository.ActivityRepository
import com.meucoach.core.data.repository.CheckInRepository
import com.meucoach.core.data.repository.DailyMetricsRepository
import com.meucoach.core.data.repository.SessionExecutionRepository
import com.meucoach.core.data.repository.TrainingPlanRepository
import com.meucoach.core.domain.coach.CoachNextSubject
import com.meucoach.core.domain.coach.CoachStageContext
import com.meucoach.core.domain.prescription.BlockKind
import com.meucoach.core.domain.prescription.DailyPrescription
import com.meucoach.core.domain.prescription.HeartRateTarget
import com.meucoach.core.domain.prescription.PaceTarget
import com.meucoach.core.domain.prescription.PlannedSession
import com.meucoach.core.domain.prescription.PrescriptionAdjustment
import com.meucoach.core.domain.prescription.PrescriptionTargets
import com.meucoach.core.domain.prescription.SessionStatus
import com.meucoach.core.domain.prescription.TargetKind
import com.meucoach.core.domain.prescription.WeeklyPlan
import com.meucoach.core.domain.prescription.WorkoutBlock
import com.meucoach.core.domain.prescription.WorkoutStructure
import com.meucoach.core.domain.prescription.WorkoutType
import com.meucoach.core.model.ActivitySource
import com.meucoach.core.model.CompletionEvidence
import com.meucoach.core.model.DataConfidence
import com.meucoach.core.model.ImportedActivity
import com.meucoach.core.model.Pace
import com.meucoach.core.model.Sport
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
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
class RoomCoachTodayWorkoutSourceTest {
    private lateinit var database: MeuCoachDatabase
    private lateinit var activities: ActivityRepository
    private lateinit var executions: SessionExecutionRepository
    private lateinit var plans: TrainingPlanRepository
    private lateinit var next: FakeNextSource
    private lateinit var source: RoomCoachTodayWorkoutSource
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
        next = FakeNextSource()
        source = RoomCoachTodayWorkoutSource(
            next = next,
            plans = plans,
            signals = RoomCoachSignalsSource(
                checkIns = CheckInRepository(database, clock),
                metrics = DailyMetricsRepository(database, clock),
                activities = activities,
                executions = executions,
            ),
            time = time,
        )
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun `loads today's briefing with targets and structure`(): Unit = runBlocking {
        givenToday(prescription = prescription())
        val data = source.load()

        assertThat(data).isNotNull()
        assertThat(data?.today).isEqualTo(today)
        assertThat(data?.briefing?.targets?.pace).isNotNull()
        assertThat(data?.briefing?.steps).isNotEmpty
        assertThat(data?.reference).isNull()
    }

    @Test
    fun `missing today prescription returns null`(): Unit = runBlocking {
        givenToday(prescription = null)

        assertThat(source.load()).isNull()
    }

    @Test
    fun `rest day loads the briefing but never a reference`(): Unit = runBlocking {
        givenToday(prescription = prescription(type = WorkoutType.REST), session = null)

        val data = source.load()

        assertThat(data?.briefing?.isRest).isTrue()
        assertThat(data?.reference).isNull()
    }

    @Test
    fun `completed today session has no retrospective briefing`(): Unit = runBlocking {
        givenToday(
            prescription = prescription(),
            session = todaySession(WorkoutType.EASY, status = SessionStatus.DONE),
        )

        assertThat(source.load()).isNull()
    }

    @Test
    fun `start stage never returns a pace or heart-rate reference`() {
        val older = runBlocking { saveRun("2026-11-08T10:00:00Z") }
        runBlocking { recordRun(date = LocalDate.of(2026, 11, 8), activityId = older, rpe = 4) }
        val start = CoachStageContext(
            com.meucoach.core.model.TrainingStage.START_TO_RUN,
            startToRunWeek = 1,
        )
        givenToday(prescription = prescription(type = WorkoutType.EASY), stage = start)

        val data = runBlocking { source.load() }

        assertThat(data?.stage).isEqualTo(start)
        assertThat(data?.reference).isNull()
    }

    @Test
    fun `uses the latest linked run of the same workout type`(): Unit = runBlocking {
        val older = saveRun("2026-11-08T10:00:00Z")
        val newer = saveRun("2026-11-15T10:00:00Z")
        recordRun(date = LocalDate.of(2026, 11, 8), activityId = older, rpe = 4)
        recordRun(date = LocalDate.of(2026, 11, 15), activityId = newer, rpe = 5)
        givenToday(prescription = prescription(type = WorkoutType.EASY))

        val reference = source.load()?.reference

        assertThat(reference?.date).isEqualTo(LocalDate.of(2026, 11, 15))
        assertThat(reference?.rpe).isEqualTo(5)
    }

    @Test
    fun `ignores a run of another workout type`(): Unit = runBlocking {
        val run = saveRun("2026-11-15T10:00:00Z")
        recordRun(date = LocalDate.of(2026, 11, 15), activityId = run, type = WorkoutType.QUALITY)
        givenToday(prescription = prescription(type = WorkoutType.EASY))

        assertThat(source.load()?.reference).isNull()
    }

    @Test
    fun `ignores a run outside the twenty-eight day window`(): Unit = runBlocking {
        val run = saveRun("2026-10-10T10:00:00Z")
        recordRun(date = LocalDate.of(2026, 10, 10), activityId = run)
        givenToday(prescription = prescription(type = WorkoutType.EASY))

        assertThat(source.load()?.reference).isNull()
    }

    @Test
    fun `ignores a run without a linked session`(): Unit = runBlocking {
        saveRun("2026-11-15T10:00:00Z")
        givenToday(prescription = prescription(type = WorkoutType.EASY))

        assertThat(source.load()?.reference).isNull()
    }

    @Test
    fun `the deterministic apply card never carries device, raw file or GPS`(): Unit = runBlocking {
        val run = saveRun("2026-11-15T10:00:00Z")
        recordRun(date = LocalDate.of(2026, 11, 15), activityId = run)
        givenToday(prescription = prescription(type = WorkoutType.EASY))

        val data = requireNotNull(source.load())
        val sections = CoachApplyWorkoutLabels.deterministicSections(data.briefing)
            .joinToString("\n") { "${it.heading} ${it.text}" }
        val reference = data.reference?.let { CoachApplyWorkoutLabels.referenceLine(it) } ?: ""

        assertThat(sections).doesNotContain("Garmin")
        assertThat(sections).doesNotContain("imports/run.fit")
        assertThat(sections).doesNotContain("-23.5")
        assertThat(sections).doesNotContain("-46.6")
        assertThat(sections).doesNotContain("2026-11-15T10:00:00Z")
        assertThat(reference).doesNotContain("Garmin", "imports/run.fit", "-23.5", "-46.6")
    }

    private fun givenToday(
        prescription: DailyPrescription?,
        session: PlannedSession? = prescription?.let { todaySession(it.prescribedType) },
        stage: CoachStageContext = CoachStageContext.STANDARD,
    ) {
        next.context.value = CoachNextContext(
            subject = session?.let { CoachNextSubject.Training(it) },
            today = today,
            hasPlan = true,
            hasProfile = true,
            todayPrescription = prescription,
            todaySession = session,
            stage = stage,
        )
    }

    private fun todaySession(type: WorkoutType, status: SessionStatus = SessionStatus.PLANNED) = PlannedSession(
        date = today,
        type = type,
        title = if (type == WorkoutType.REST) "Descanso" else "Rodagem",
        durationMin = if (type == WorkoutType.REST) null else 30,
        rationale = "Base aeróbica.",
        ruleIds = listOf("R-PLAN-02"),
        evidenceIds = listOf("EV-SEILER-2010"),
        status = status,
        completionEvidence = if (status == SessionStatus.DONE) CompletionEvidence.ACTIVITY else null,
        activityId = if (status == SessionStatus.DONE) "done-run" else null,
    )

    private suspend fun recordRun(
        date: LocalDate,
        activityId: String,
        type: WorkoutType = WorkoutType.EASY,
        rpe: Int? = null,
    ) {
        val weekStart = date.minusDays((date.dayOfWeek.value - 1).toLong())
        val planned = PlannedSession(
            date = date,
            type = type,
            title = "Rodagem",
            durationMin = 30,
            rationale = "Base aeróbica.",
            ruleIds = listOf("R-PLAN-02"),
            evidenceIds = listOf("EV-SEILER-2010"),
            status = SessionStatus.PLANNED,
        )
        plans.saveWeek(plan(weekStart, planned))
        executions.recordActivityExecution(
            plannedSessionId = plannedSessionId(weekStart, date),
            activityId = activityId,
            startedAt = Instant.parse("${date}T10:00:00Z"),
            durationSec = 1_800,
            distanceM = 5_000.0,
            rpe = rpe,
        )
    }

    private suspend fun saveRun(start: String): String {
        val instant = Instant.parse(start)
        val saved = activities.saveImportedActivity(
            ImportedActivity(
                source = ActivitySource.FIT,
                sport = Sport.RUNNING,
                startTime = instant,
                durationSec = 1_800,
                distanceM = 5_000.0,
                movingTimeSec = 1_750,
                averageHeartRate = 150,
                maxHeartRate = 170,
                averagePace = Pace.fromSecondsPerKm(360),
                averageCadenceSpm = 170,
                elevationGainM = 40.0,
                deviceName = "Garmin",
            ),
            rawFilePath = "imports/run.fit",
        )
        return (saved as com.meucoach.core.data.repository.SaveActivityResult.Saved).id
    }

    private fun plan(weekStart: LocalDate, session: PlannedSession) = WeeklyPlan(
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

    private fun prescription(type: WorkoutType = WorkoutType.EASY) = DailyPrescription(
        date = today,
        plannedSessionId = "2026-11-16-$today",
        plannedType = type,
        plannedTitle = if (type == WorkoutType.REST) "Descanso" else "Rodagem",
        plannedDurationMin = if (type == WorkoutType.REST) null else 30,
        prescribedType = type,
        title = if (type == WorkoutType.REST) "Descanso" else "Rodagem",
        prescribedDurationMin = if (type == WorkoutType.REST) null else 30,
        targets = if (type == WorkoutType.REST) {
            PrescriptionTargets(primary = TargetKind.RPE)
        } else {
            PrescriptionTargets(
                pace = PaceTarget(
                    fast = Pace.fromSecondsPerKm(360),
                    slow = Pace.fromSecondsPerKm(390),
                ),
                heartRate = HeartRateTarget(minBpm = 140, maxBpm = 160),
                distanceKm = 5.0,
                primary = TargetKind.PACE,
            )
        },
        adjustment = PrescriptionAdjustment.KEEP,
        rationale = "Plano mantido para o dia.",
        ruleIds = listOf("R-PRESC-01"),
        evidenceIds = listOf("EV-SEILER-2010"),
        confidence = DataConfidence.HIGH,
        engineVersion = "daily-prescription-v10",
        inputsHash = "hash-today",
        structure = if (type == WorkoutType.REST) {
            null
        } else {
            WorkoutStructure(
                warmupMin = 5,
                blocks = listOf(
                    WorkoutBlock(
                        kind = BlockKind.WORK,
                        workSec = 1_200,
                        target = "E",
                    ),
                ),
                cooldownMin = 5,
                totalMin = 30,
            )
        },
    )

    private class FakeNextSource : CoachNextSource {
        val context = MutableStateFlow<CoachNextContext?>(null)

        override fun observeNext(): Flow<CoachNextContext> = context.map {
            requireNotNull(it) { "next context not set" }
        }
    }
}
