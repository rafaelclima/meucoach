package com.meucoach.app.ui.activitydetail

import com.meucoach.app.application.GetSessionComparison
import com.meucoach.app.application.GradeWorkoutUseCase
import com.meucoach.app.application.LinkActivityToSessionRequest
import com.meucoach.app.application.LinkImportedActivityToSession
import com.meucoach.app.application.SessionLinkPreview
import com.meucoach.app.story.StorySessionResolver
import com.meucoach.app.time.TimeProvider
import com.meucoach.app.ui.calibration.toCalibrationLink
import com.meucoach.core.data.repository.StoredActivity
import com.meucoach.core.data.repository.TrainingPlanRepository
import com.meucoach.core.domain.calibration.CalibrationCandidate
import com.meucoach.core.domain.calibration.CalibrationCandidateDetector
import com.meucoach.core.domain.calibration.CalibrationSessionLink
import com.meucoach.core.domain.feedback.SessionComparison
import com.meucoach.core.domain.feedback.SessionComparisonKind
import com.meucoach.core.domain.feedback.WorkoutFeedback
import com.meucoach.core.domain.insights.ActivityInsight
import com.meucoach.core.domain.insights.ActivityInsightsCalculator
import com.meucoach.core.domain.prescription.WorkoutType
import com.meucoach.core.domain.story.RouteData
import com.meucoach.core.domain.story.StoryRecipe
import com.meucoach.core.domain.story.routeData
import com.meucoach.core.domain.zones.HrZoneDistribution
import com.meucoach.core.domain.zones.HrZoneDistributionCalculator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Derived detail payload recomputed on load, refresh and activity edits (ARQ-01). */
internal data class DetailDerived(
    val studioPlan: StoryStudioPlan,
    val comparison: SessionComparison?,
    val insights: List<ActivityInsight>,
    val hrZones: HrZoneDistribution?,
    val calibrationCandidate: CalibrationCandidate?,
    val chartData: ActivityChartData?,
    val routeData: RouteData?,
    val hasHeartRateSamples: Boolean,
    val sessionLinkCandidate: SessionLinkPreview?,
    val nextPlanStep: NextPlanStep?,
    /** Adherence grade (ADR 0110); null when absent, unavailable or failed — never blocks the detail. */
    val workoutFeedback: WorkoutFeedback? = null,
)

/**
 * Computes the deterministic detail projections off Main: studio plan,
 * comparison, insights, zones, chart/route, calibration/link candidates and
 * the next planned session of the same week.
 */
internal class ActivityDetailDeriver(
    private val comparisons: GetSessionComparison,
    private val plans: TrainingPlanRepository,
    private val sessionLinks: LinkImportedActivityToSession,
    private val timeProvider: TimeProvider,
    private val calculateStudioPlan: suspend (StoredActivity?, StoryRecipe, Int?) -> StoryStudioPlan,
    private val gradeWorkout: GradeWorkoutUseCase? = null,
) {
    private val insightsCalculator = ActivityInsightsCalculator()
    private val storySessions = StorySessionResolver(plans)

    suspend fun derive(activity: StoredActivity?, recipe: StoryRecipe, lthr: Int?): DetailDerived =
        withContext(Dispatchers.Default) {
            val studioPlan = calculateStudioPlan(activity, recipe, lthr)
            val comparison = activity?.let { comparisons.forActivity(it) }
            val linkedSession: CalibrationSessionLink? = if (activity != null) {
                plans.getLinkedSessionsByActivityId(listOf(activity.id))[activity.id]?.toCalibrationLink()
            } else {
                null
            }
            val insights = activity?.let { stored ->
                insightsCalculator.calculateForActivity(stored.imported)
            }.orEmpty()
            // ADR 0110: the grade is derived in reading from the insights above;
            // any failure degrades to null and never takes the detail down.
            val workoutFeedback = if (activity != null && gradeWorkout != null) {
                runCatching { gradeWorkout.forActivity(activity.id, insights) }.getOrNull()
            } else {
                null
            }
            val hrZones = activity?.let { stored ->
                lthr?.let { value -> HrZoneDistributionCalculator.calculate(stored.imported.samples, value) }
            }
            val chart = activity?.let { stored ->
                chartData(stored.imported.samples, stored.imported.durationSec)
            }
            val route = activity?.let { stored -> routeData(stored.imported.samples) }
            val hasHeartRate = activity?.imported?.samples?.any { it.heartRate != null } == true
            val candidate = activity?.let { stored ->
                CalibrationCandidateDetector.detect(
                    activity = stored.imported,
                    date = stored.localDate,
                    today = timeProvider.currentDate(),
                    linkedSession = linkedSession,
                )
            }
            val linkCandidate = if (
                activity != null && comparison?.kind == SessionComparisonKind.FREE_RUN
            ) {
                sessionLinks.preview(
                    LinkActivityToSessionRequest(
                        activityId = activity.id,
                        today = timeProvider.currentDate(),
                        zoneId = timeProvider.zoneId.value,
                    ),
                )
            } else {
                null
            }
            val nextStep = activity?.let { stored ->
                storySessions.resolve(stored.id, stored.localDate).next
            }?.let { next ->
                NextPlanStep(
                    date = next.date,
                    title = next.title,
                    isRest = next.type == WorkoutType.REST,
                )
            }
            DetailDerived(
                studioPlan = studioPlan,
                comparison = comparison,
                insights = insights,
                hrZones = hrZones,
                calibrationCandidate = candidate,
                chartData = chart,
                routeData = route,
                hasHeartRateSamples = hasHeartRate,
                sessionLinkCandidate = linkCandidate,
                nextPlanStep = nextStep,
                workoutFeedback = workoutFeedback,
            )
        }
}
