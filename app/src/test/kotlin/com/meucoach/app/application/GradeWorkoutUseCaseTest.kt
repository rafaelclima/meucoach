package com.meucoach.app.application

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.meucoach.core.data.db.MeuCoachDatabase
import com.meucoach.core.data.db.entity.plannedSessionId
import com.meucoach.core.data.repository.ActivityRepository
import com.meucoach.core.data.repository.CompletionOutcome
import com.meucoach.core.data.repository.DailyPrescriptionRepository
import com.meucoach.core.data.repository.SaveActivityResult
import com.meucoach.core.data.repository.SessionExecutionRepository
import com.meucoach.core.data.repository.TrainingPlanRepository
import com.meucoach.core.domain.feedback.DimensionStatus
import com.meucoach.core.domain.feedback.NotGradedReason
import com.meucoach.core.domain.feedback.WorkoutDimension
import com.meucoach.core.domain.feedback.WorkoutDimensionScore
import com.meucoach.core.domain.feedback.WorkoutFeedback
import com.meucoach.core.domain.feedback.WorkoutFeedbackReason
import com.meucoach.core.domain.feedback.WorkoutStars
import com.meucoach.core.domain.prescription.DailyPrescription
import com.meucoach.core.domain.prescription.HeartRateTarget
import com.meucoach.core.domain.prescription.PaceTarget
import com.meucoach.core.domain.prescription.PlannedSession
import com.meucoach.core.domain.prescription.PrescriptionAdjustment
import com.meucoach.core.domain.prescription.PrescriptionTargets
import com.meucoach.core.domain.prescription.QualityKind
import com.meucoach.core.domain.prescription.TargetKind
import com.meucoach.core.domain.prescription.WeeklyPlan
import com.meucoach.core.domain.prescription.WorkoutType
import com.meucoach.core.model.ActivityLap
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
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.concurrent.atomic.AtomicInteger

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class GradeWorkoutUseCaseTest {
    private lateinit var database: MeuCoachDatabase
    private lateinit var activities: ActivityRepository
    private lateinit var plans: TrainingPlanRepository
    private lateinit var executions: SessionExecutionRepository
    private lateinit var prescriptions: DailyPrescriptionRepository
    private lateinit var useCase: GradeWorkoutUseCase

    private val clock = Clock.fixed(Instant.parse("2026-10-30T12:00:00Z"), ZoneOffset.UTC)
    private val zone = ZoneId.of("America/Sao_Paulo")
    private val activitySeq = AtomicInteger(0)
    private val executionSeq = AtomicInteger(0)
    private val shaSeq = AtomicInteger(0)

    private val monday: LocalDate = LocalDate.parse("2026-10-19")
    private val tuesday: LocalDate = LocalDate.parse("2026-10-20")
    private val wednesday: LocalDate = LocalDate.parse("2026-10-21")
    private val thursday: LocalDate = LocalDate.parse("2026-10-22")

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
            zoneId = zone,
            idGenerator = { "activity-${activitySeq.incrementAndGet()}" },
        )
        plans = TrainingPlanRepository(database = database, clock = clock)
        executions = SessionExecutionRepository(
            database = database,
            clock = clock,
            idGenerator = { "execution-${executionSeq.incrementAndGet()}" },
        )
        prescriptions = DailyPrescriptionRepository(
            database = database,
            clock = clock,
            idGenerator = { "prescription-1" },
        )
        useCase = GradeWorkoutUseCase(activities, executions, prescriptions, plans)
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun `linked easy activity inside the plan earns five stars`() {
        runBlocking {
            val activityId = saveActivity(monday)
            saveWeek(listOf(plannedSession(monday)))
            recordActivity(monday, activityId, rpe = 4)

            val feedback = useCase.forActivity(activityId)!!

            assertThat(feedback.stars).isEqualTo(WorkoutStars(5))
            assertThat(feedback.notGradedReason).isNull()
            assertThat(feedback.ruleId).isEqualTo("R-FEEDBACK-02")
            assertThat(dimension(feedback, WorkoutDimension.PERCEIVED_EFFORT).points).isEqualTo(2)
            // The same linked day graded by session reads the activity summary.
            assertThat(useCase.forSession(monday)?.stars).isEqualTo(WorkoutStars(5))
        }
    }

    @Test
    fun `activity user RPE is the fallback when the execution has none`() {
        runBlocking {
            val activityId = saveActivity(monday)
            saveWeek(listOf(plannedSession(monday)))
            recordActivity(monday, activityId, rpe = null)
            activities.updateUserFeedback(activityId, rpe = 4, note = null)

            val feedback = useCase.forActivity(activityId)!!

            assertThat(feedback.stars).isEqualTo(WorkoutStars(5))
            assertThat(dimension(feedback, WorkoutDimension.PERCEIVED_EFFORT).points).isEqualTo(2)
        }
    }

    @Test
    fun `interval quality kind from the planned session caps the grade at four stars`() {
        runBlocking {
            val activityId = saveActivity(monday, heartRate = 165)
            saveWeek(
                listOf(
                    plannedSession(
                        date = monday,
                        type = WorkoutType.QUALITY,
                        title = "Intervalado 40 min",
                        targets = qualityTargets(),
                        qualityKind = QualityKind.INTERVALS,
                    ),
                ),
            )
            recordActivity(monday, activityId, rpe = 8)

            val feedback = useCase.forActivity(activityId)!!

            assertThat(feedback.stars).isEqualTo(WorkoutStars(4))
            assertThat(feedback.reasons).contains(WorkoutFeedbackReason.INTERVAL_AGGREGATE_LIMITS_STARS)
        }
    }

    @Test
    fun `rest prescription never falls back to the week session`() {
        runBlocking {
            val activityId = saveActivity(monday)
            saveWeek(listOf(plannedSession(monday)))
            recordActivity(monday, activityId, rpe = 4)
            prescriptions.append(prescription(date = monday, type = WorkoutType.REST, title = "Descanso"))

            val feedback = useCase.forActivity(activityId)!!

            assertThat(feedback.stars).isNull()
            assertThat(feedback.notGradedReason).isEqualTo(NotGradedReason.FREE_RUN_NO_TARGET)
        }
    }

    @Test
    fun `activity without a link is a free run even on a planned day`() {
        runBlocking {
            val activityId = saveActivity(monday)
            saveWeek(listOf(plannedSession(monday)))

            val feedback = useCase.forActivity(activityId)!!

            assertThat(feedback.stars).isNull()
            assertThat(feedback.notGradedReason).isEqualTo(NotGradedReason.FREE_RUN_NO_TARGET)
        }
    }

    @Test
    fun `missing activity returns null`() {
        runBlocking {
            assertThat(useCase.forActivity("missing")).isNull()
        }
    }

    @Test
    fun `trashed activity returns null`() {
        runBlocking {
            val activityId = saveActivity(monday)
            assertThat(activities.deleteActivity(activityId)).isTrue()

            assertThat(useCase.forActivity(activityId)).isNull()
        }
    }

    @Test
    fun `manual session of the day is not graded in v1`() {
        runBlocking {
            saveWeek(listOf(plannedSession(monday)))
            executions.recordManualExecution(plannedSessionId(monday, monday), durationMin = 40, rpe = 4)

            val feedback = useCase.forSession(monday)!!

            assertThat(feedback.stars).isNull()
            assertThat(feedback.notGradedReason).isEqualTo(NotGradedReason.MANUAL_EVIDENCE_V1)
        }
    }

    @Test
    fun `day without a resolved execution returns null for the session`() {
        runBlocking {
            saveWeek(listOf(plannedSession(monday)))
            saveActivity(monday)

            assertThat(useCase.forSession(monday)).isNull()
        }
    }

    @Test
    fun `week map holds only the resolved days with their grades`() {
        runBlocking {
            val linkedId = saveActivity(monday)
            saveActivity(wednesday)
            saveWeek(
                listOf(
                    plannedSession(monday),
                    plannedSession(tuesday),
                    plannedSession(wednesday),
                    plannedSession(thursday),
                ),
            )
            recordActivity(monday, linkedId, rpe = 4)
            executions.recordManualExecution(plannedSessionId(monday, tuesday), durationMin = 40, rpe = 4)

            val result = useCase.forWeek(monday)

            assertThat(result).hasSize(3)
            assertThat(result.keys).containsExactlyInAnyOrder(monday, tuesday, wednesday)
            assertThat(result.getValue(monday).stars).isEqualTo(WorkoutStars(5))
            assertThat(result.getValue(tuesday).notGradedReason)
                .isEqualTo(NotGradedReason.MANUAL_EVIDENCE_V1)
            assertThat(result.getValue(wednesday).notGradedReason)
                .isEqualTo(NotGradedReason.FREE_RUN_NO_TARGET)
        }
    }

    @Test
    fun `activity linked grade matches activity, session and week when pacing insight is the second dimension`(): Unit =
        runBlocking {
            val activityId = saveActivity(monday, heartRate = null, laps = steadyLaps())
            saveWeek(listOf(plannedSession(monday, targets = effortTargets())))
            recordActivity(monday, activityId, rpe = null)

            val fromActivity = useCase.forActivity(activityId)!!
            val fromSession = useCase.forSession(monday)!!
            val fromWeek = useCase.forWeek(monday).getValue(monday)

            assertThat(fromActivity.stars).isNotNull()
            assertThat(fromActivity.notGradedReason).isNull()
            assertThat(dimension(fromActivity, WorkoutDimension.PACING_STABILITY).status)
                .isEqualTo(DimensionStatus.MEASURED)
            assertThat(fromSession.stars).isEqualTo(fromActivity.stars)
            assertThat(fromWeek.stars).isEqualTo(fromActivity.stars)
        }

    @Test
    fun `session and week grades use the activity user RPE fallback like the detail`(): Unit = runBlocking {
        val activityId = saveActivity(monday, heartRate = null)
        activities.updateUserFeedback(activityId, rpe = 4, note = null)
        saveWeek(listOf(plannedSession(monday, targets = effortTargets())))
        recordActivity(monday, activityId, rpe = null)

        val fromActivity = useCase.forActivity(activityId)!!
        val fromSession = useCase.forSession(monday)!!
        val fromWeek = useCase.forWeek(monday).getValue(monday)

        assertThat(fromActivity.stars).isNotNull()
        assertThat(dimension(fromActivity, WorkoutDimension.TARGET_INTENSITY).status)
            .isEqualTo(DimensionStatus.MEASURED)
        assertThat(fromSession.stars).isEqualTo(fromActivity.stars)
        assertThat(fromWeek.stars).isEqualTo(fromActivity.stars)
    }

    private fun dimension(feedback: WorkoutFeedback, dimension: WorkoutDimension): WorkoutDimensionScore =
        feedback.dimensions.single { it.dimension == dimension }

    private fun steadyLaps() = listOf(
        ActivityLap(index = 0, durationSec = 1_200, distanceM = 3_200.0),
        ActivityLap(index = 1, durationSec = 1_200, distanceM = 3_200.0),
    )

    private suspend fun saveActivity(
        date: LocalDate,
        heartRate: Int? = 148,
        laps: List<ActivityLap> = emptyList(),
    ): String {
        val saved = activities.saveImportedActivity(
            ImportedActivity(
                source = ActivitySource.FIT,
                sport = Sport.RUNNING,
                startTime = LocalDateTime.of(date, LocalTime.NOON).atZone(zone).toInstant(),
                durationSec = 2_400,
                distanceM = 6_400.0,
                averageHeartRate = heartRate,
                maxHeartRate = 170,
                averagePace = Pace.fromSecondsPerKm(375),
                laps = laps,
            ),
            "sha-${shaSeq.incrementAndGet()}",
        )
        return (saved as SaveActivityResult.Saved).id
    }

    private suspend fun recordActivity(date: LocalDate, activityId: String, rpe: Int?) {
        val summary = checkNotNull(activities.getActivitySummary(activityId))
        val outcome = executions.recordActivityExecution(
            plannedSessionId = plannedSessionId(monday, date),
            activityId = activityId,
            startedAt = summary.startTime,
            durationSec = summary.durationSec,
            distanceM = 6_400.0,
            rpe = rpe,
        )
        assertThat(outcome).isInstanceOf(CompletionOutcome.Recorded::class.java)
    }

    private suspend fun saveWeek(sessions: List<PlannedSession>) {
        plans.saveWeek(
            WeeklyPlan(
                weekStart = monday,
                sessions = sessions,
                weeklyMinutes = sessions.sumOf { it.durationMin ?: 0 },
                longRunMinutes = null,
                qualityCount = sessions.count { it.type == WorkoutType.QUALITY },
                rationale = "Semana de teste.",
                confidence = DataConfidence.HIGH,
                ruleIds = listOf("R-ZONE-01"),
                evidenceIds = listOf("EV-FRIEL-2018"),
            ),
        )
    }

    private fun plannedSession(
        date: LocalDate,
        type: WorkoutType = WorkoutType.EASY,
        title: String = "Fácil 40 min",
        targets: PrescriptionTargets = easyTargets(),
        qualityKind: QualityKind? = null,
    ) = PlannedSession(
        date = date,
        type = type,
        title = title,
        durationMin = 40,
        rationale = "Teste determinístico.",
        ruleIds = listOf("R-ZONE-01"),
        evidenceIds = listOf("EV-FRIEL-2018"),
        targets = targets,
        qualityKind = qualityKind,
    )

    private fun prescription(date: LocalDate, type: WorkoutType, title: String) = DailyPrescription(
        date = date,
        plannedSessionId = plannedSessionId(monday, date),
        plannedType = WorkoutType.EASY,
        plannedTitle = "Fácil 40 min",
        plannedDurationMin = 40,
        prescribedType = type,
        title = title,
        prescribedDurationMin = null,
        targets = PrescriptionTargets(primary = TargetKind.RPE),
        adjustment = PrescriptionAdjustment.REST,
        rationale = "Dia de descanso.",
        ruleIds = listOf("R-PRESC-02"),
        evidenceIds = listOf("EV-FRIEL-2018"),
        confidence = DataConfidence.HIGH,
        engineVersion = "daily-prescription-v2",
        inputsHash = "hash-rest",
    )

    private fun effortTargets() = PrescriptionTargets(
        rpe = 4,
        primary = TargetKind.RPE,
    )

    private fun easyTargets() = PrescriptionTargets(
        pace = PaceTarget(fast = Pace.fromSecondsPerKm(360), slow = Pace.fromSecondsPerKm(390)),
        heartRate = HeartRateTarget(140, 155),
        zone = "Z2",
        distanceKm = 6.5,
        rpe = 4,
        primary = TargetKind.HEART_RATE,
    )

    private fun qualityTargets() = PrescriptionTargets(
        pace = PaceTarget(fast = Pace.fromSecondsPerKm(360), slow = Pace.fromSecondsPerKm(390)),
        heartRate = HeartRateTarget(140, 175),
        zone = "Z5",
        distanceKm = 6.5,
        rpe = 8,
        primary = TargetKind.PACE,
    )
}
