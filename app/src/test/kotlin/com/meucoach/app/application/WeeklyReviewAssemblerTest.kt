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
import com.meucoach.core.data.repository.NewRaceEvent
import com.meucoach.core.data.repository.RaceEventOutcome
import com.meucoach.core.data.repository.RaceEventRepository
import com.meucoach.core.data.repository.SessionExecutionRepository
import com.meucoach.core.data.repository.TrainingPlanRepository
import com.meucoach.core.domain.prescription.PlanCompletionCalculator
import com.meucoach.core.domain.prescription.PlanCompletionWeek
import com.meucoach.core.domain.prescription.PlannedSession
import com.meucoach.core.domain.prescription.SessionClosureReason
import com.meucoach.core.domain.prescription.SessionStatus
import com.meucoach.core.domain.prescription.WeeklyPlan
import com.meucoach.core.domain.prescription.WorkoutType
import com.meucoach.core.domain.review.WeeklyReviewObservationKind
import com.meucoach.core.domain.review.WeeklyReviewStatus
import com.meucoach.core.domain.trends.IntensityDistribution
import com.meucoach.core.domain.trends.WeeklyIntensity
import com.meucoach.core.model.ActivityModality
import com.meucoach.core.model.ActivitySource
import com.meucoach.core.model.ActivitySummary
import com.meucoach.core.model.DailyCheckIn
import com.meucoach.core.model.DailyMetrics
import com.meucoach.core.model.DataConfidence
import com.meucoach.core.model.Distance
import com.meucoach.core.model.ExecutionSource
import com.meucoach.core.model.ImportedActivity
import com.meucoach.core.model.Pace
import com.meucoach.core.model.RaceDistance
import com.meucoach.core.model.SessionExecution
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
    private lateinit var checkIns: CheckInRepository
    private lateinit var metrics: DailyMetricsRepository
    private lateinit var executions: SessionExecutionRepository
    private lateinit var raceEvents: RaceEventRepository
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
        checkIns = CheckInRepository(database, clock)
        metrics = DailyMetricsRepository(database, clock)
        executions = SessionExecutionRepository(database, clock)
        // Fixture: eventos da semana histórica (02–08/11) nascem no início dela.
        raceEvents = RaceEventRepository(database, clock, todayProvider = { monday })
        assembler = WeeklyReviewAssembler(DailyPrescriptionRepository(database, clock))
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
            zone = ZoneOffset.UTC,
            persisted = persistedFromDatabase(),
            plan = checkNotNull(plans.getWeek(monday)),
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
            excludedDates = emptySet(),
        )

        assertThat(review.volume?.executedMin).isEqualTo(40)
        assertThat(review.volume?.extraMin).isNull()
        assertThat(review.volume?.lowImpactMin).isEqualTo(75)
        assertThat(review.volume?.plannedMin).isEqualTo(120)
        assertThat(review.intensitySessions).isZero()
    }

    @Test
    fun `reports measured intensity sessions from the weekly aggregate`(): Unit = runBlocking {
        val intensity = IntensityDistribution(
            windowDays = 28,
            easySec = 1_800,
            moderateSec = 0,
            hardSec = 0,
            sessions = 2,
            weeks = listOf(
                WeeklyIntensity(
                    weekStart = monday,
                    easySec = 1_200,
                    moderateSec = 0,
                    hardSec = 0,
                    sessions = 1,
                ),
            ),
            confidence = DataConfidence.LOW,
        )

        val review = assembler.assemble(
            weekStart = monday,
            today = monday.plusDays(6),
            zone = ZoneOffset.UTC,
            persisted = emptyPersisted(),
            plan = plan(),
            completionWeek = completionWeek(planned = 3),
            intensity = intensity,
            excludedDates = emptySet(),
        )

        assertThat(review.intensitySessions).isEqualTo(1)
        assertThat(review.intensity).isEqualTo(intensity.weeks.single())
    }

    @Test
    fun `planned volume uses the same eligible sessions as adherence`(): Unit = runBlocking {
        val raceDay = monday.plusDays(4)
        val weekPlan = planOf(
            session(monday).copy(durationMin = 30),
            session(monday.plusDays(1)).copy(
                status = SessionStatus.CLOSED,
                closureReason = SessionClosureReason.ILLNESS_OR_INJURY,
                closedAt = Instant.EPOCH,
            ),
            session(monday.plusDays(2)).copy(durationMin = 40),
            session(raceDay).copy(durationMin = 50),
        )
        val saved = raceEvents.create(NewRaceEvent(RaceDistance.FIVE_K, raceDay))
        assertThat(saved).isInstanceOf(RaceEventOutcome.Saved::class.java)
        val excludedDates = raceEvents.getDatesBetween(monday, monday.plusDays(6))
        val completion = PlanCompletionCalculator().calculate(
            plans = listOf(weekPlan),
            today = monday.plusDays(6),
            weeks = 1,
            excludedDates = excludedDates,
        ).weeks.single()
        assertThat(completion.planned).isEqualTo(2)

        val review = assembler.assemble(
            weekStart = monday,
            today = monday.plusDays(6),
            zone = ZoneOffset.UTC,
            persisted = emptyPersisted(),
            plan = weekPlan,
            completionWeek = completion,
            intensity = null,
            excludedDates = excludedDates,
        )

        assertThat(review.volume?.plannedMin).isEqualTo(70)
        assertThat(review.adherence?.planned).isEqualTo(2)
    }

    @Test
    fun `non-trainable closures and future sessions leave planned volume`(): Unit = runBlocking {
        val tuesday = monday.plusDays(1)
        val weekPlan = planOf(
            session(monday).copy(durationMin = 30),
            session(tuesday).copy(
                durationMin = 45,
                status = SessionStatus.CLOSED,
                closureReason = SessionClosureReason.REST_PRESCRIBED,
                closedAt = Instant.EPOCH,
            ),
            session(monday.plusDays(2)).copy(durationMin = 50),
        )
        val completion = PlanCompletionCalculator().calculate(
            plans = listOf(weekPlan),
            today = tuesday,
            weeks = 1,
        ).weeks.single()
        assertThat(completion.planned).isEqualTo(1)

        val review = assembler.assemble(
            weekStart = monday,
            today = tuesday,
            zone = ZoneOffset.UTC,
            persisted = emptyPersisted(),
            plan = weekPlan,
            completionWeek = completion,
            intensity = null,
            excludedDates = emptySet(),
        )

        assertThat(review.volume?.plannedMin).isEqualTo(30)
    }

    @Test
    fun `a plan with no eligible session has no plan in the review`(): Unit = runBlocking {
        val raceDay = monday.plusDays(2)
        val weekPlan = planOf(session(raceDay).copy(durationMin = 50))
        raceEvents.create(NewRaceEvent(RaceDistance.FIVE_K, raceDay))
        val excludedDates = raceEvents.getDatesBetween(monday, monday.plusDays(6))
        val completion = PlanCompletionCalculator().calculate(
            plans = listOf(weekPlan),
            today = monday.plusDays(6),
            weeks = 1,
            excludedDates = excludedDates,
        ).weeks.single()
        assertThat(completion.planned).isZero()

        val review = assembler.assemble(
            weekStart = monday,
            today = monday.plusDays(6),
            zone = ZoneOffset.UTC,
            persisted = emptyPersisted(),
            plan = weekPlan,
            completionWeek = completion,
            intensity = null,
            excludedDates = excludedDates,
        )

        assertThat(review.status).isEqualTo(WeeklyReviewStatus.EMPTY_NO_DATA)
        assertThat(review.adherence).isNull()
        assertThat(review.volume?.plannedMin).isNull()
    }

    @Test
    fun `uses only passed persisted and plan instead of database rows`(): Unit = runBlocking {
        plans.saveWeek(planOf(session(monday).copy(durationMin = 90)))
        activities.saveImportedActivity(
            ImportedActivity(
                source = ActivitySource.FIT,
                sport = Sport.RUNNING,
                startTime = Instant.parse("2026-11-02T10:00:00Z"),
                durationSec = 30 * 60,
                distanceM = 5_000.0,
                averagePace = Pace.fromSecondsPerKm(360),
            ),
        )
        executions.recordManualExecution(
            plannedSessionId = plannedSessionId(monday, monday),
            durationMin = 60,
            rpe = 3,
            modality = ActivityModality.TREADMILL,
            lowImpact = true,
        )
        checkIns.save(
            DailyCheckIn(
                date = monday.plusDays(1),
                sleepQuality = 2,
                fatigue = 5,
                soreness = 5,
                stress = 5,
                illnessOrInjury = true,
            ),
        )
        metrics.saveAll(listOf(DailyMetrics(date = monday.plusDays(6), sleepDurationMin = 420)))

        val review = assembler.assemble(
            weekStart = monday,
            today = monday.plusDays(6),
            zone = ZoneOffset.UTC,
            persisted = emptyPersisted(),
            plan = planOf(session(monday).copy(durationMin = 30)),
            completionWeek = completionWeek(planned = 1),
            intensity = null,
            excludedDates = emptySet(),
        )

        assertThat(review.volume?.plannedMin).isEqualTo(30)
        assertThat(review.volume?.executedMin).isNull()
        assertThat(review.volume?.extraMin).isNull()
        assertThat(review.volume?.lowImpactMin).isNull()
        assertThat(review.readiness).isNull()
        assertThat(review.sleep).isNull()
        assertThat(review.observations.map { it.kind })
            .doesNotContain(WeeklyReviewObservationKind.ILLNESS_SIGNAL)
    }

    @Test
    fun `builds review from passed persisted signals`(): Unit = runBlocking {
        val persisted = PersistedTrainingSignals(
            checkIns = listOf(
                DailyCheckIn(
                    date = monday.plusDays(1),
                    sleepQuality = 4,
                    fatigue = 2,
                    soreness = 2,
                    stress = 2,
                    illnessOrInjury = true,
                ),
            ),
            metrics = listOf(
                DailyMetrics(
                    date = monday.plusDays(6),
                    sleepDurationMin = 420,
                ),
            ),
            activities = listOf(
                ActivitySummary(
                    id = "persisted-activity",
                    source = ActivitySource.FIT,
                    sport = Sport.RUNNING,
                    startTime = Instant.parse("2026-11-02T10:00:00Z"),
                    durationSec = 30 * 60,
                    distance = Distance.ofKilometers(5.0),
                    averagePace = Pace.fromSecondsPerKm(360),
                ),
            ),
            lastImportedAt = null,
            executions = listOf(
                SessionExecution(
                    id = "persisted-execution",
                    plannedSessionId = plannedSessionId(monday, monday),
                    activityId = null,
                    startedAt = Instant.parse("2026-11-02T10:00:00Z"),
                    endedAt = null,
                    durationSec = 20 * 60,
                    rpe = 3,
                    source = ExecutionSource.MANUAL,
                    createdAt = Instant.parse("2026-11-02T10:30:00Z"),
                    modality = ActivityModality.TREADMILL,
                    lowImpact = true,
                ),
            ),
        )

        val review = assembler.assemble(
            weekStart = monday,
            today = monday.plusDays(6),
            zone = ZoneOffset.UTC,
            persisted = persisted,
            plan = planOf(session(monday)),
            completionWeek = completionWeek(planned = 1),
            intensity = null,
            excludedDates = emptySet(),
        )

        assertThat(review.volume?.plannedMin).isEqualTo(40)
        assertThat(review.volume?.executedMin).isEqualTo(30)
        assertThat(review.volume?.extraMin).isEqualTo(30)
        assertThat(review.volume?.lowImpactMin).isEqualTo(20)
        assertThat(review.readiness?.measuredDays).isEqualTo(2)
        assertThat(review.sleep?.measuredNights).isEqualTo(1)
        assertThat(review.sleep?.averageMinutes).isEqualTo(420)
        assertThat(review.observations.map { it.kind })
            .contains(WeeklyReviewObservationKind.ILLNESS_SIGNAL)
    }

    private fun completionWeek(planned: Int) = PlanCompletionWeek(
        weekStart = monday,
        planned = planned,
        done = 0,
        verified = 0,
        manual = 0,
        legacy = 0,
        skipped = 0,
    )

    private fun emptyPersisted() = PersistedTrainingSignals(
        checkIns = emptyList(),
        metrics = emptyList(),
        activities = emptyList(),
        lastImportedAt = null,
        executions = emptyList(),
    )

    private suspend fun persistedFromDatabase() = PersistedTrainingSignals(
        checkIns = checkIns.getAll(),
        metrics = metrics.getAll(),
        activities = activities.listActivitySummaries(),
        lastImportedAt = activities.lastImportedAt(),
        executions = executions.listAll(),
    )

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

    private fun planOf(vararg sessions: PlannedSession, createdOn: LocalDate = monday) = WeeklyPlan(
        weekStart = monday,
        sessions = sessions.toList(),
        weeklyMinutes = sessions.sumOf { it.durationMin ?: 0 },
        longRunMinutes = null,
        qualityCount = sessions.count { it.type == WorkoutType.QUALITY },
        rationale = "Plano.",
        confidence = DataConfidence.MEDIUM,
        ruleIds = listOf("R-ZONE-01"),
        evidenceIds = listOf("EV-SEILER-2010"),
        createdOn = createdOn,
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
