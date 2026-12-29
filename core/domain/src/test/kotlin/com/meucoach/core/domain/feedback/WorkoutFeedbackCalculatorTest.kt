package com.meucoach.core.domain.feedback

import com.meucoach.core.domain.insights.ActivityInsight
import com.meucoach.core.domain.insights.ActivityInsightRules
import com.meucoach.core.domain.insights.ActivityInsightTone
import com.meucoach.core.domain.prescription.HeartRateTarget
import com.meucoach.core.domain.prescription.PaceTarget
import com.meucoach.core.domain.prescription.PrescriptionTargets
import com.meucoach.core.domain.prescription.QualityKind
import com.meucoach.core.domain.prescription.TargetKind
import com.meucoach.core.domain.prescription.WorkoutType
import com.meucoach.core.model.ActivityModality
import com.meucoach.core.model.ActivitySource
import com.meucoach.core.model.ActivitySummary
import com.meucoach.core.model.DataConfidence
import com.meucoach.core.model.Distance
import com.meucoach.core.model.ExecutionSource
import com.meucoach.core.model.ModalitySource
import com.meucoach.core.model.Pace
import com.meucoach.core.model.SessionExecution
import com.meucoach.core.model.Sport
import io.kotest.property.Arb
import io.kotest.property.PropTestConfig
import io.kotest.property.arbitrary.arbitrary
import io.kotest.property.arbitrary.bind
import io.kotest.property.arbitrary.double
import io.kotest.property.arbitrary.int
import io.kotest.property.arbitrary.orNull
import io.kotest.property.checkAll
import kotlinx.coroutines.runBlocking
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.Test
import java.time.Instant
import kotlin.math.roundToInt

class WorkoutFeedbackCalculatorTest {
    @Test
    fun `easy run inside every target earns five stars`() {
        val feedback = grade(
            plan = easyPlan(),
            executed = executed(durationSec = 2_400, distanceM = 6_400.0, heartRate = 148, rpe = 4),
            insights = listOf(pacing(ActivityInsightTone.POSITIVE)),
        )

        assertThat(feedback.stars).isEqualTo(WorkoutStars(5))
        assertThat(feedback.notGradedReason).isNull()
        assertThat(feedback.ruleId).isEqualTo("R-FEEDBACK-02")
        assertThat(feedback.engineVersion).isEqualTo("workout-feedback-v1")
        assertThat(feedback.evidenceIds).contains("EV-DANIELS-2014", "EV-FRIEL-2018")
        assertThat(feedback.confidence).isEqualTo(DataConfidence.HIGH)
        assertThat(feedback.dimensions.map { it.dimension }).containsExactlyElementsOf(WorkoutDimension.entries)
        assertThat(feedback.dimensions.map { it.points }).containsExactly(2, 2, 2, 2)
        assertThat(feedback.reasons).contains(
            WorkoutFeedbackReason.VOLUME_WITHIN_PLAN,
            WorkoutFeedbackReason.TARGET_INTENSITY_WITHIN,
            WorkoutFeedbackReason.PERCEIVED_EFFORT_WITHIN,
            WorkoutFeedbackReason.PACING_STABLE,
        )
    }

    @Test
    fun `long run inside every target earns five stars`() {
        val feedback = grade(
            plan = longPlan(),
            executed = executed(durationSec = 3_600, distanceM = 9_600.0, heartRate = 148, rpe = 4),
            insights = listOf(pacing(ActivityInsightTone.POSITIVE)),
        )

        assertThat(feedback.stars).isEqualTo(WorkoutStars(5))
        assertThat(feedback.dimensions.map { it.points }).containsExactly(2, 2, 2, 2)
    }

    @Test
    fun `intervals judged by the aggregate pace are capped at four stars`() {
        val feedback = grade(
            plan = qualityPlan(),
            executed = executed(
                durationSec = 2_400,
                distanceM = 6_400.0,
                heartRate = 165,
                rpe = 8,
                qualityKind = QualityKind.INTERVALS,
            ),
            insights = listOf(pacing(ActivityInsightTone.POSITIVE)),
        )

        assertThat(feedback.stars).isEqualTo(WorkoutStars(4))
        assertThat(feedback.reasons).contains(WorkoutFeedbackReason.INTERVAL_AGGREGATE_LIMITS_STARS)
        assertThat(dimension(feedback, WorkoutDimension.PACING_STABILITY).status)
            .isEqualTo(DimensionStatus.NOT_MEASURED)
    }

    @Test
    fun `missing distance caps stars because a prescribed target stayed unmeasured`() {
        val feedback = grade(
            plan = easyPlan(),
            executed = executed(
                durationSec = 2_400,
                distanceM = 0.0,
                hasDistance = false,
                heartRate = 148,
                averagePace = null,
                rpe = 4,
            ),
        )

        assertThat(feedback.stars).isEqualTo(WorkoutStars(4))
        assertThat(feedback.reasons).contains(WorkoutFeedbackReason.UNMEASURED_TARGET_LIMITS_STARS)
        assertThat(dimension(feedback, WorkoutDimension.VOLUME).points).isEqualTo(2)
    }

    @Test
    fun `missing heart rate renormalizes without losing points but caps at four stars`() {
        val feedback = grade(
            plan = easyPlan(),
            executed = executed(durationSec = 2_400, distanceM = 6_400.0, heartRate = null, rpe = 4),
            insights = listOf(pacing(ActivityInsightTone.POSITIVE)),
        )

        assertThat(feedback.stars).isEqualTo(WorkoutStars(4))
        assertThat(dimension(feedback, WorkoutDimension.TARGET_INTENSITY).status)
            .isEqualTo(DimensionStatus.NOT_MEASURED)
        assertThat(dimension(feedback, WorkoutDimension.VOLUME).points).isEqualTo(2)
        assertThat(dimension(feedback, WorkoutDimension.PERCEIVED_EFFORT).points).isEqualTo(2)
        assertThat(dimension(feedback, WorkoutDimension.PACING_STABILITY).points).isEqualTo(2)
    }

    @Test
    fun `doing far more than prescribed with intensity above target earns at most two stars`() {
        val feedback = grade(
            plan = easyPlan(),
            executed = executed(durationSec = 3_000, distanceM = 8_100.0, heartRate = 165, rpe = 4),
            insights = listOf(pacing(ActivityInsightTone.POSITIVE)),
        )

        assertThat(feedback.stars?.value).isLessThanOrEqualTo(2)
        assertThat(feedback.stars).isEqualTo(WorkoutStars(2))
        assertThat(dimension(feedback, WorkoutDimension.VOLUME).points).isEqualTo(0)
        assertThat(feedback.reasons).contains(
            WorkoutFeedbackReason.VOLUME_OUTSIDE_PLAN,
            WorkoutFeedbackReason.TARGET_INTENSITY_OFF_TARGET,
        )
    }

    @Test
    fun `intensity above target on an easy run caps at three stars`() {
        val feedback = grade(
            plan = easyPlan(),
            executed = executed(durationSec = 2_400, distanceM = 6_400.0, heartRate = 165, rpe = 4),
            insights = listOf(pacing(ActivityInsightTone.POSITIVE)),
        )

        assertThat(feedback.stars).isEqualTo(WorkoutStars(3))
        assertThat(feedback.reasons).contains(WorkoutFeedbackReason.EASY_LONG_INTENSITY_ABOVE_LIMITS_STARS)
    }

    @Test
    fun `volume below half of the plan earns at most three stars`() {
        val feedback = grade(
            plan = easyPlan(),
            executed = executed(durationSec = 960, distanceM = 2_560.0, heartRate = 148, rpe = 4),
            insights = listOf(pacing(ActivityInsightTone.POSITIVE)),
        )

        assertThat(feedback.stars?.value).isLessThanOrEqualTo(3)
        assertThat(feedback.stars).isEqualTo(WorkoutStars(3))
        assertThat(dimension(feedback, WorkoutDimension.VOLUME).points).isEqualTo(0)
    }

    @Test
    fun `treadmill run under an RPE-led prescription ignores pace and can earn five stars`() {
        val plan = treadmillRpePlan()
        val executed = executed(
            durationSec = 2_400,
            distanceM = 5_000.0,
            heartRate = 165,
            rpe = 8,
            sport = Sport.TREADMILL,
            modality = ActivityModality.TREADMILL,
        )

        assertThat(SessionComparisonCalculator.compare(plan, executed).paceVerdict).isNull()

        val feedback = grade(plan = plan, executed = executed, insights = listOf(pacing(ActivityInsightTone.POSITIVE)))

        assertThat(feedback.stars).isEqualTo(WorkoutStars(5))
        assertThat(dimension(feedback, WorkoutDimension.TARGET_INTENSITY).points).isEqualTo(2)
        assertThat(dimension(feedback, WorkoutDimension.PERCEIVED_EFFORT).status)
            .isEqualTo(DimensionStatus.NOT_MEASURED)
    }

    @Test
    fun `volume falls back to distance when no duration was prescribed`() {
        val plan = ComparisonPlan(
            title = "Fácil por distância",
            type = WorkoutType.EASY,
            durationMin = null,
            targets = easyTargets(),
        )
        val feedback = grade(
            plan = plan,
            executed = executed(durationSec = 2_400, distanceM = 6_500.0, heartRate = 148, rpe = 4),
            insights = listOf(pacing(ActivityInsightTone.POSITIVE)),
        )

        assertThat(feedback.stars).isEqualTo(WorkoutStars(5))
        assertThat(dimension(feedback, WorkoutDimension.VOLUME).points).isEqualTo(2)
    }

    @Test
    fun `free run is not graded`() {
        val feedback = grade(
            plan = null,
            executed = executed(durationSec = 1_800, distanceM = 5_000.0, heartRate = 160, rpe = 7),
        )

        assertThat(feedback.stars).isNull()
        assertThat(feedback.notGradedReason).isEqualTo(NotGradedReason.FREE_RUN_NO_TARGET)
        assertThat(feedback.dimensions).allSatisfy { dimension ->
            assertThat(dimension.status).isEqualTo(DimensionStatus.NOT_MEASURED)
        }
        assertThat(feedback.reasons).contains(WorkoutFeedbackReason.NOT_GRADED_FREE_RUN)
    }

    @Test
    fun `manual evidence is not graded`() {
        val feedback = grade(plan = easyPlan(), executed = ExecutedWorkout.from(manualExecution()))

        assertThat(feedback.stars).isNull()
        assertThat(feedback.notGradedReason).isEqualTo(NotGradedReason.MANUAL_EVIDENCE_V1)
        assertThat(feedback.reasons).contains(WorkoutFeedbackReason.NOT_GRADED_MANUAL_EVIDENCE)
    }

    @Test
    fun `guided evidence inside duration and RPE earns stars capped by the unmeasured heart-rate target`() {
        // Amendment of 29/12/2026 (ADR 0111 §2.5): GUIDED is app-timed with
        // mandatory RPE, so volume and perceived effort are measured; the
        // prescribed heart-rate target stays unmeasured and caps at 4 stars.
        val feedback = grade(plan = easyPlan(), executed = ExecutedWorkout.from(guidedExecution()))

        assertThat(feedback.notGradedReason).isNull()
        assertThat(feedback.stars).isEqualTo(WorkoutStars(4))
        assertThat(feedback.reasons).contains(WorkoutFeedbackReason.UNMEASURED_TARGET_LIMITS_STARS)
        assertThat(dimension(feedback, WorkoutDimension.VOLUME).points).isEqualTo(2)
        assertThat(dimension(feedback, WorkoutDimension.TARGET_INTENSITY).status)
            .isEqualTo(DimensionStatus.NOT_MEASURED)
        assertThat(dimension(feedback, WorkoutDimension.PERCEIVED_EFFORT).points).isEqualTo(2)
    }

    @Test
    fun `guided evidence under an RPE-only prescription can earn five stars`() {
        val plan = ComparisonPlan(
            title = "Fácil guiado 40 min",
            type = WorkoutType.EASY,
            durationMin = 40,
            targets = PrescriptionTargets(rpe = 4, primary = TargetKind.RPE),
        )
        val feedback = grade(plan = plan, executed = ExecutedWorkout.from(guidedExecution()))

        assertThat(feedback.notGradedReason).isNull()
        assertThat(feedback.stars).isEqualTo(WorkoutStars(5))
        assertThat(feedback.reasons).doesNotContain(WorkoutFeedbackReason.UNMEASURED_TARGET_LIMITS_STARS)
        assertThat(dimension(feedback, WorkoutDimension.TARGET_INTENSITY).points).isEqualTo(2)
        assertThat(dimension(feedback, WorkoutDimension.PERCEIVED_EFFORT).status)
            .isEqualTo(DimensionStatus.NOT_MEASURED)
    }

    @Test
    fun `a session that was not completed is not graded`() {
        val perfect = executed(durationSec = 2_400, distanceM = 6_400.0, heartRate = 148, rpe = 4)
        val feedback = grade(plan = easyPlan(), executed = perfect.copy(completed = false))

        assertThat(feedback.stars).isNull()
        assertThat(feedback.notGradedReason).isEqualTo(NotGradedReason.NOT_A_COMPLETED_SESSION)
    }

    @Test
    fun `fewer than two measured dimensions is not graded`() {
        val plan = ComparisonPlan(
            title = "Só duração",
            type = WorkoutType.EASY,
            durationMin = 40,
            targets = PrescriptionTargets(primary = TargetKind.HEART_RATE),
        )
        val feedback = grade(
            plan = plan,
            executed = executed(durationSec = 2_400, distanceM = 0.0, hasDistance = false, heartRate = null),
        )

        assertThat(feedback.stars).isNull()
        assertThat(feedback.notGradedReason).isEqualTo(NotGradedReason.INSUFFICIENT_DIMENSIONS)
        assertThat(feedback.dimensions.count { it.status == DimensionStatus.MEASURED }).isEqualTo(1)
    }

    @Test
    fun `grading is deterministic for the same inputs`() {
        val input = executed(durationSec = 2_400, distanceM = 6_400.0, heartRate = 165, rpe = 6)
        val insights = listOf(pacing(ActivityInsightTone.NEUTRAL))

        val first = grade(plan = easyPlan(), executed = input, insights = insights)
        val second = grade(plan = easyPlan(), executed = input, insights = insights)

        assertThat(second).isEqualTo(first)
    }

    @Test
    fun `an absent pacing insight never lowers the stars of an otherwise perfect run`() {
        val input = executed(durationSec = 2_400, distanceM = 6_400.0, heartRate = 148, rpe = 4)

        val withPacing = grade(
            plan = easyPlan(),
            executed = input,
            insights = listOf(pacing(ActivityInsightTone.POSITIVE)),
        )
        val withoutPacing = grade(plan = easyPlan(), executed = input)

        assertThat(withPacing.stars).isEqualTo(WorkoutStars(5))
        assertThat(withoutPacing.stars).isEqualTo(WorkoutStars(5))
        assertThat(dimension(withoutPacing, WorkoutDimension.PACING_STABILITY).status)
            .isEqualTo(DimensionStatus.NOT_MEASURED)
    }

    @Test
    fun `stars accept only one to five`() {
        assertThat(WorkoutStars(1).value).isEqualTo(1)
        assertThat(WorkoutStars(5).value).isEqualTo(5)
        assertThatThrownBy { WorkoutStars(0) }.isInstanceOf(IllegalArgumentException::class.java)
        assertThatThrownBy { WorkoutStars(6) }.isInstanceOf(IllegalArgumentException::class.java)
    }

    @Test
    fun `the executed-workout comparison overload matches the activity overload`() {
        val activity = activity(durationSec = 2_400, distanceM = 6_400.0, heartRate = 148)

        assertThat(SessionComparisonCalculator.compare(easyPlan(), ExecutedWorkout.from(activity, rpe = 4)))
            .isEqualTo(SessionComparisonCalculator.compare(easyPlan(), activity, rpe = 4))
        assertThat(SessionComparisonCalculator.compare(null, ExecutedWorkout.from(activity, rpe = 4)))
            .isEqualTo(SessionComparisonCalculator.compare(null, activity, rpe = 4))
    }

    @Test
    fun `stars stay inside one to five or stay ungraded and grading is deterministic`() {
        runBlocking {
            checkAll(PropTestConfig(seed = SEED, iterations = ITERATIONS), fixtureArb) { fixture ->
                val first = WorkoutFeedbackCalculator.grade(fixture.plan, fixture.executed, fixture.insights)
                val second = WorkoutFeedbackCalculator.grade(fixture.plan, fixture.executed, fixture.insights)

                assertThat(second).isEqualTo(first)
                assertThat((first.stars == null) xor (first.notGradedReason == null)).isTrue()
                first.stars?.let { assertThat(it.value).isBetween(1, 5) }
            }
        }
    }

    @Test
    fun `removing a fading pacing insight never lowers the stars`() {
        runBlocking {
            checkAll(PropTestConfig(seed = SEED, iterations = ITERATIONS), fixtureArb) { fixture ->
                val without = WorkoutFeedbackCalculator.grade(fixture.plan, fixture.executed, emptyList())
                val withFade = WorkoutFeedbackCalculator.grade(
                    fixture.plan,
                    fixture.executed,
                    listOf(pacing(ActivityInsightTone.WARNING)),
                )
                val withoutStars = without.stars
                val fadeStars = withFade.stars
                if (withoutStars != null && fadeStars != null) {
                    assertThat(fadeStars.value).isLessThanOrEqualTo(withoutStars.value)
                }
            }
        }
    }

    @Test
    fun `far above plan volume with intensity above target never exceeds two stars`() {
        runBlocking {
            checkAll(PropTestConfig(seed = SEED, iterations = ITERATIONS), fixtureArb) { fixture ->
                val comparison = SessionComparisonCalculator.compare(fixture.plan, fixture.executed)
                val excess = (comparison.durationPercentOfPlan ?: 0) > 120 &&
                    comparison.heartRateVerdict == ComparisonVerdict.ABOVE
                if (excess) {
                    val feedback = WorkoutFeedbackCalculator.grade(fixture.plan, fixture.executed, fixture.insights)
                    assertThat(feedback.stars?.value).isLessThanOrEqualTo(2)
                }
            }
        }
    }

    private data class Fixture(
        val plan: ComparisonPlan,
        val executed: ExecutedWorkout,
        val insights: List<ActivityInsight>,
    )

    private val fixtureArb = arbitrary {
        val durationSec = Arb.int(600..3_600).bind()
        val distanceM = Arb.double(1_000.0..12_000.0).orNull().bind()
        val heartRate = Arb.int(100..190).orNull().bind()
        val rpe = Arb.int(1..10).orNull().bind()
        val tone = when (Arb.int(0..3).bind()) {
            1 -> ActivityInsightTone.POSITIVE
            2 -> ActivityInsightTone.NEUTRAL
            3 -> ActivityInsightTone.WARNING
            else -> null
        }
        Fixture(
            plan = easyPlan(),
            executed = ExecutedWorkout(
                durationSec = durationSec,
                distanceM = distanceM,
                averagePace = distanceM?.let { meters ->
                    Pace.fromSecondsPerKm((durationSec / (meters / 1_000.0)).roundToInt())
                },
                averageHeartRate = heartRate,
                rpe = rpe,
                source = ExecutionSource.ACTIVITY,
                modality = ActivityModality.UNKNOWN,
            ),
            insights = tone?.let { listOf(pacing(it)) } ?: emptyList(),
        )
    }

    private fun grade(
        plan: ComparisonPlan?,
        executed: ExecutedWorkout,
        insights: List<ActivityInsight> = emptyList(),
    ): WorkoutFeedback = WorkoutFeedbackCalculator.grade(plan, executed, insights)

    private fun dimension(feedback: WorkoutFeedback, dimension: WorkoutDimension): WorkoutDimensionScore =
        feedback.dimensions.single { it.dimension == dimension }

    private fun pacing(tone: ActivityInsightTone) = ActivityInsight(
        ruleId = ActivityInsightRules.PACING,
        evidenceIds = listOf("EV-ABBISS-2008", "EV-DANIELS-2014"),
        confidence = DataConfidence.MEDIUM,
        tone = tone,
        message = "Ritmo constante.",
    )

    private fun executed(
        durationSec: Int = 2_400,
        distanceM: Double = 6_400.0,
        hasDistance: Boolean = true,
        heartRate: Int? = 148,
        averagePace: Pace? = if (distanceM > 0.0 && hasDistance) {
            Pace.fromSecondsPerKm((durationSec / (distanceM / 1_000.0)).roundToInt())
        } else {
            null
        },
        rpe: Int? = null,
        sport: Sport = Sport.RUNNING,
        modality: ActivityModality = ActivityModality.UNKNOWN,
        qualityKind: QualityKind? = null,
    ): ExecutedWorkout = ExecutedWorkout.from(
        activity(
            durationSec = durationSec,
            distanceM = distanceM,
            hasDistance = hasDistance,
            heartRate = heartRate,
            averagePace = averagePace,
            sport = sport,
            modality = modality,
        ),
        rpe = rpe,
        qualityKind = qualityKind,
    )

    private fun activity(
        durationSec: Int = 2_400,
        distanceM: Double = 6_400.0,
        hasDistance: Boolean = true,
        heartRate: Int? = 148,
        averagePace: Pace? = if (distanceM > 0.0) {
            Pace.fromSecondsPerKm((durationSec / (distanceM / 1_000.0)).roundToInt())
        } else {
            null
        },
        sport: Sport = Sport.RUNNING,
        modality: ActivityModality = ActivityModality.UNKNOWN,
    ) = ActivitySummary(
        id = "activity-1",
        source = ActivitySource.FIT,
        sport = sport,
        startTime = Instant.parse("2026-11-10T10:00:00Z"),
        durationSec = durationSec,
        distance = Distance(if (hasDistance) distanceM else 0.0),
        averageHeartRate = heartRate,
        averagePace = averagePace,
        modality = modality,
        modalitySource = if (modality == ActivityModality.UNKNOWN) null else ModalitySource.PARSER,
        hasDistance = hasDistance,
    )

    private fun manualExecution() = SessionExecution(
        id = "execution-manual",
        plannedSessionId = "session-1",
        activityId = null,
        startedAt = null,
        endedAt = null,
        durationSec = 2_400,
        rpe = 4,
        source = ExecutionSource.MANUAL,
        createdAt = Instant.parse("2026-11-10T11:00:00Z"),
    )

    private fun guidedExecution() = SessionExecution(
        id = "execution-guided",
        plannedSessionId = "session-1",
        activityId = null,
        startedAt = Instant.parse("2026-11-10T10:00:00Z"),
        endedAt = Instant.parse("2026-11-10T10:40:00Z"),
        durationSec = 2_400,
        distanceM = 6_400.0,
        rpe = 4,
        source = ExecutionSource.GUIDED,
        createdAt = Instant.parse("2026-11-10T11:00:00Z"),
    )

    private fun easyPlan() = ComparisonPlan(
        title = "Fácil 40 min",
        type = WorkoutType.EASY,
        durationMin = 40,
        targets = easyTargets(),
    )

    private fun easyTargets() = PrescriptionTargets(
        pace = PaceTarget(fast = Pace.fromSecondsPerKm(360), slow = Pace.fromSecondsPerKm(390)),
        heartRate = HeartRateTarget(140, 155),
        zone = "Z2",
        distanceKm = 6.5,
        rpe = 4,
        primary = TargetKind.HEART_RATE,
    )

    private fun longPlan() = ComparisonPlan(
        title = "Longão 60 min",
        type = WorkoutType.LONG,
        durationMin = 60,
        targets = easyTargets().copy(distanceKm = 9.6),
    )

    private fun qualityPlan() = ComparisonPlan(
        title = "Intervalado 40 min",
        type = WorkoutType.QUALITY,
        durationMin = 40,
        targets = PrescriptionTargets(
            pace = PaceTarget(fast = Pace.fromSecondsPerKm(360), slow = Pace.fromSecondsPerKm(390)),
            heartRate = HeartRateTarget(140, 175),
            zone = "Z5",
            distanceKm = 6.5,
            rpe = 8,
            primary = TargetKind.PACE,
        ),
    )

    private fun treadmillRpePlan() = ComparisonPlan(
        title = "Fácil esteira 40 min",
        type = WorkoutType.EASY,
        durationMin = 40,
        targets = PrescriptionTargets(
            pace = PaceTarget(fast = Pace.fromSecondsPerKm(360), slow = Pace.fromSecondsPerKm(390)),
            heartRate = HeartRateTarget(140, 175),
            zone = "Esforço",
            distanceKm = 6.5,
            rpe = 8,
            primary = TargetKind.RPE,
        ),
    )

    private companion object {
        const val SEED = 20261228L
        const val ITERATIONS = 200
    }
}
