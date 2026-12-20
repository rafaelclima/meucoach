package com.meucoach.app.application

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.meucoach.core.data.db.MeuCoachDatabase
import com.meucoach.core.data.db.entity.plannedSessionId
import com.meucoach.core.data.repository.ActivityRepository
import com.meucoach.core.data.repository.CheckInRepository
import com.meucoach.core.data.repository.DailyMetricsRepository
import com.meucoach.core.data.repository.DailyPrescriptionRepository
import com.meucoach.core.data.repository.SessionExecutionRepository
import com.meucoach.core.data.repository.TrainingPlanRepository
import com.meucoach.core.domain.prescription.PlanCompletionWeek
import com.meucoach.core.domain.prescription.PlannedSession
import com.meucoach.core.domain.prescription.SessionStatus
import com.meucoach.core.domain.prescription.WeeklyPlan
import com.meucoach.core.domain.prescription.WorkoutType
import com.meucoach.core.model.ActivityModality
import com.meucoach.core.model.ActivitySource
import com.meucoach.core.model.DataConfidence
import com.meucoach.core.model.ImportedActivity
import com.meucoach.core.model.Pace
import com.meucoach.core.model.Sport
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

/**
 * ADR 0092 §2.4: the weekly review reports accepted low-impact walk minutes
 * separately, outside the executed run volume.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class WeeklyReviewAssemblerTest {
    private lateinit var database: MeuCoachDatabase
    private lateinit var plans: TrainingPlanRepository
    private lateinit var activities: ActivityRepository
    private lateinit var executions: SessionExecutionRepository
    private lateinit var assembler: WeeklyReviewAssembler
    private val clock = Clock.fixed(Instant.parse("2026-11-08T12:00:00Z"), ZoneOffset.UTC)
    private val monday = LocalDate.of(2026, 11, 2)
    private var activityCounter = 0

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database =
            Room
                .inMemoryDatabaseBuilder(context, MeuCoachDatabase::class.java)
                .allowMainThreadQueries()
                .build()
        plans = TrainingPlanRepository(database, clock)
        activities = ActivityRepository(
            database = database,
            clock = clock,
            zoneId = ZoneOffset.UTC,
            idGenerator = { "act-${++activityCounter}" },
        )
        executions = SessionExecutionRepository(database, clock)
        val checkIns = CheckInRepository(database, clock)
        val metrics = DailyMetricsRepository(database, clock)
        assembler = WeeklyReviewAssembler(
            planRepository = plans,
            prescriptionRepository = DailyPrescriptionRepository(database, clock),
            signalSource = TrainingSignalSource(checkIns, metrics, activities, executions),
        )
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun `walk minutes leave the executed run volume and are named separately`(): Unit = runBlocking {
        plans.saveWeek(plan())
        activities.saveImportedActivity(
            ImportedActivity(
                source = ActivitySource.FIT,
                sport = Sport.TREADMILL,
                startTime = Instant.parse("2026-11-02T10:00:00Z"),
                durationSec = 45 * 60,
                distanceM = 4_000.0,
                averagePace = Pace.fromSecondsPerKm(675),
            ),
        )
        activities.saveImportedActivity(
            ImportedActivity(
                source = ActivitySource.FIT,
                sport = Sport.RUNNING,
                startTime = Instant.parse("2026-11-06T10:00:00Z"),
                durationSec = 40 * 60,
                distanceM = 6_000.0,
                averagePace = Pace.fromSecondsPerKm(400),
            ),
        )
        executions.recordActivityExecution(
            plannedSessionId = plannedSessionId(monday, monday),
            activityId = "act-1",
            startedAt = Instant.parse("2026-11-02T10:00:00Z"),
            durationSec = 45 * 60,
            distanceM = 4_000.0,
            modality = ActivityModality.TREADMILL,
            lowImpact = true,
        )
        executions.recordManualExecution(
            plannedSessionId = plannedSessionId(monday, monday.plusDays(2)),
            durationMin = 30,
            rpe = 3,
            modality = ActivityModality.TREADMILL,
            lowImpact = true,
        )
        executions.recordActivityExecution(
            plannedSessionId = plannedSessionId(monday, monday.plusDays(4)),
            activityId = "act-2",
            startedAt = Instant.parse("2026-11-06T10:00:00Z"),
            durationSec = 40 * 60,
            distanceM = 6_000.0,
        )

        val review = assembler.assemble(
            weekStart = monday,
            today = monday.plusDays(6),
            summaries = activities.listActivitySummaries(),
            zone = ZoneOffset.UTC,
            completionWeek = PlanCompletionWeek(
                weekStart = monday,
                planned = 3,
                done = 3,
                verified = 2,
                manual = 1,
                legacy = 0,
                skipped = 0,
            ),
            intensity = null,
            intensitySessions = emptyList(),
        )

        assertThat(review.volume?.executedMin).isEqualTo(40)
        assertThat(review.volume?.extraMin).isNull()
        assertThat(review.volume?.lowImpactMin).isEqualTo(75)
    }

    private fun plan() = WeeklyPlan(
        weekStart = monday,
        sessions = listOf(
            session(monday),
            session(monday.plusDays(2)),
            session(monday.plusDays(4)),
        ),
        weeklyMinutes = 115,
        longRunMinutes = null,
        qualityCount = 0,
        rationale = "Plano.",
        confidence = DataConfidence.MEDIUM,
        ruleIds = listOf("R-ZONE-01"),
        evidenceIds = listOf("EV-SEILER-2010"),
        createdOn = monday,
    )

    private fun session(date: LocalDate) = PlannedSession(
        date = date,
        type = WorkoutType.EASY,
        title = "Rodagem",
        durationMin = 40,
        rationale = "Base.",
        ruleIds = listOf("R-ZONE-01"),
        evidenceIds = listOf("EV-SEILER-2010"),
        status = SessionStatus.PLANNED,
    )
}
