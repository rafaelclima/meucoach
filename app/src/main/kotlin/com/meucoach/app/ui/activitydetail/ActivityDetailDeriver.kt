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
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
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
    /** Adherence grade (ADR 0111); null when absent, unavailable or failed — never blocks the detail. */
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
            coroutineScope {
                val studioPlan = async { calculateStudioPlan(activity, recipe, lthr) }
                val comparison = async { comparisonFor(activity) }
                val insights = async { insightsFor(activity) }
                val workoutFeedback = async {
                    val activityId = activity?.id
                    if (activityId != null && gradeWorkout != null) {
                        // ADR 0111: derived in reading from the insights above;
                        // any failure degrades to null and never blocks the detail.
                        runCatching { gradeWorkout.forActivity(activityId, insights.await()) }.getOrNull()
                    } else {
                        null
                    }
                }
                val hrZones = async { hrZonesFor(activity, lthr) }
                val chart = async { chartFor(activity) }
                val route = async { routeFor(activity) }
                val hasHeartRate = async { activity?.imported?.samples?.any { it.heartRate != null } == true }
                val calibration = async { calibrationFor(activity) }
                val linkCandidate = async { linkCandidateFor(activity, comparison.await()) }
                val nextStep = async { nextStepFor(activity) }
                DetailDerived(
                    studioPlan = studioPlan.await(),
                    comparison = comparison.await(),
                    insights = insights.await(),
                    hrZones = hrZones.await(),
                    calibrationCandidate = calibration.await(),
                    chartData = chart.await(),
                    routeData = route.await(),
                    hasHeartRateSamples = hasHeartRate.await(),
                    sessionLinkCandidate = linkCandidate.await(),
                    nextPlanStep = nextStep.await(),
                    workoutFeedback = workoutFeedback.await(),
                )
            }
        }

    private suspend fun comparisonFor(activity: StoredActivity?): SessionComparison? =
        activity?.let { comparisons.forActivity(it) }

    private fun insightsFor(activity: StoredActivity?): List<ActivityInsight> =
        activity?.let { insightsCalculator.calculateForActivity(it.imported) }.orEmpty()

    private fun hrZonesFor(activity: StoredActivity?, lthr: Int?): HrZoneDistribution? {
        if (activity == null || lthr == null) return null
        return HrZoneDistributionCalculator.calculate(activity.imported.samples, lthr)
    }

    private fun chartFor(activity: StoredActivity?): ActivityChartData? =
        activity?.let { chartData(it.imported.samples, it.imported.durationSec) }

    private fun routeFor(activity: StoredActivity?): RouteData? = activity?.let { routeData(it.imported.samples) }

    private suspend fun calibrationFor(activity: StoredActivity?): CalibrationCandidate? {
        val stored = activity ?: return null
        val linkedSession: CalibrationSessionLink? = plans
            .getLinkedSessionsByActivityId(listOf(stored.id))[stored.id]
            ?.toCalibrationLink()
        return CalibrationCandidateDetector.detect(
            activity = stored.imported,
            date = stored.localDate,
            today = timeProvider.currentDate(),
            linkedSession = linkedSession,
        )
    }

    private suspend fun linkCandidateFor(
        activity: StoredActivity?,
        comparison: SessionComparison?,
    ): SessionLinkPreview? {
        if (activity == null || comparison?.kind != SessionComparisonKind.FREE_RUN) return null
        return sessionLinks.preview(
            LinkActivityToSessionRequest(
                activityId = activity.id,
                today = timeProvider.currentDate(),
                zoneId = timeProvider.zoneId.value,
            ),
        )
    }

    private suspend fun nextStepFor(activity: StoredActivity?): NextPlanStep? {
        val stored = activity ?: return null
        val next = storySessions.resolve(stored.id, stored.localDate).next ?: return null
        return NextPlanStep(
            date = next.date,
            title = next.title,
            isRest = next.type == WorkoutType.REST,
        )
    }
}
