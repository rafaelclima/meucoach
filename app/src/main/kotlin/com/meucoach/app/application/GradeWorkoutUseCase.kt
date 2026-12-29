package com.meucoach.app.application

import com.meucoach.core.data.db.entity.plannedSessionId
import com.meucoach.core.data.repository.ActivityRepository
import com.meucoach.core.data.repository.DailyPrescriptionRepository
import com.meucoach.core.data.repository.SessionExecutionRepository
import com.meucoach.core.data.repository.StoredActivity
import com.meucoach.core.data.repository.TrainingPlanRepository
import com.meucoach.core.domain.feedback.ComparisonPlan
import com.meucoach.core.domain.feedback.ExecutedWorkout
import com.meucoach.core.domain.feedback.WorkoutFeedback
import com.meucoach.core.domain.feedback.WorkoutFeedbackCalculator
import com.meucoach.core.domain.insights.ActivityInsight
import com.meucoach.core.domain.insights.ActivityInsightsCalculator
import com.meucoach.core.domain.prescription.DailyPrescription
import com.meucoach.core.domain.prescription.PlannedSession
import com.meucoach.core.domain.prescription.QualityKind
import com.meucoach.core.domain.prescription.WorkoutType
import com.meucoach.core.model.ActivitySummary
import com.meucoach.core.model.ExecutionSource
import com.meucoach.core.model.SessionExecution
import kotlinx.coroutines.flow.first
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.temporal.TemporalAdjusters
import javax.inject.Inject

/**
 * Read-only adherence grade of one workout (ADR 0111, `R-FEEDBACK-02`).
 *
 * This use case only reads. It never writes a conclusion, an execution or a
 * plan, so a failure here must be handled by the caller and can never block
 * completing a session. Callers that already have the run's insights may pass
 * them to avoid recomputation; otherwise an activity-linked grade loads the
 * stored run's own RPE fallback (ADR 0107) and `R-ACT-01` insight so Today,
 * detail, import and weekly cards derive the same stars from the same evidence.
 *
 * The comparison plan follows [GetSessionComparison]'s precedence: the
 * persisted daily prescription is the authority, a week session is only the
 * fallback for a linked day without prescription, and a REST prescription
 * yields no plan at all (never a fallback). An unlinked run keeps a null
 * plan, which the domain grades as [com.meucoach.core.domain.feedback.NotGradedReason.FREE_RUN_NO_TARGET].
 *
 * The interval cap needs `qualityKind`, which `ComparisonPlan` does not
 * carry. It is read from the day's [PlannedSession] when the effective plan
 * (`prescription` or fallback session) is a `QUALITY` session, and stays
 * `null` otherwise; it is never inferred from title or type (ADR 0111 §2.3).
 */
class GradeWorkoutUseCase @Inject constructor(
    private val activities: ActivityRepository,
    private val executions: SessionExecutionRepository,
    private val prescriptions: DailyPrescriptionRepository,
    private val plans: TrainingPlanRepository,
) {
    private val insightsCalculator = ActivityInsightsCalculator()

    /**
     * Grades one imported activity. A missing or trashed activity returns
     * `null`; any other activity returns a grade, including a free run with
     * no target. The executed input is the activity summary, with the
     * execution RPE preferred and the activity's own `userRpe` as fallback
     * (ADR 0107). Opening the stored activity here costs the sample decode
     * of a single activity, already paid by the detail caller.
     */
    suspend fun forActivity(activityId: String, insights: List<ActivityInsight> = emptyList()): WorkoutFeedback? {
        // `getActivitySummary` already excludes the trash (ADR 0107 reads).
        val summary = activities.getActivitySummary(activityId) ?: return null
        val stored = activities.openActivity(activityId) ?: return null
        val date = stored.localDate
        val planned = planSession(date)
        val execution = executions.getForActivity(activityId)
            ?.takeIf { it.source == ExecutionSource.ACTIVITY }
        val linked = execution != null || planned?.activityId == activityId
        val prescription = if (linked) prescriptions.getLatest(date) else null
        return gradeActivity(
            summary = summary,
            execution = execution,
            planned = planned,
            prescription = prescription,
            userRpeFallback = stored.userRpe,
            insights = resolvedInsights(insights, stored),
        )
    }

    /**
     * Grades the execution recorded for [date], of any source. Manual and
     * guided executions are returned with the domain's not-graded verdict.
     * Without a resolved execution there is nothing to grade and the result
     * is `null`; a free activity on the day does not create an execution.
     * An activity-linked execution loads the stored run for its RPE fallback
     * and pacing insight, matching [forActivity]; guided and manual paths
     * never read activity samples.
     */
    suspend fun forSession(date: LocalDate, insights: List<ActivityInsight> = emptyList()): WorkoutFeedback? {
        val planned = planSession(date)
        val execution = resolveExecution(date, planned)
        if (execution == null) {
            // Legacy DONE sessions can carry the activity link without an
            // execution row; that link resolves the session like an execution.
            val activityId = planned?.activityId ?: return null
            val legacySummary = activities.getActivitySummary(activityId) ?: return null
            val stored = activities.openActivity(activityId)
            return gradeActivity(
                summary = legacySummary,
                execution = null,
                planned = planned,
                prescription = prescriptions.getLatest(date),
                userRpeFallback = stored?.userRpe,
                insights = resolvedInsights(insights, stored),
            )
        }
        val activityId = execution.activityId?.takeIf { execution.source == ExecutionSource.ACTIVITY }
        val summary = activityId?.let { activities.getActivitySummary(it) }
        val stored = activityId?.let { activities.openActivity(it) }
        return gradeExecution(
            execution = execution,
            planned = planned,
            prescription = prescriptions.getLatest(date),
            summary = summary,
            userRpeFallback = stored?.userRpe,
            insights = if (activityId != null) resolvedInsights(insights, stored) else insights,
        )
    }

    /**
     * Grades the seven days from the Monday of [weekStart] in one batch.
     * Only days with a resolved execution or activity enter the map; empty
     * days are absent. A free activity resolves to the domain's free-run
     * verdict. Linked activities load their stored laps/samples, user RPE
     * fallback and pacing insight so week chips match the day and detail;
     * guided and manual executions carry their own recorded RPE.
     */
    suspend fun forWeek(weekStart: LocalDate): Map<LocalDate, WorkoutFeedback> {
        val start = weekStartOf(weekStart)
        val days = (0..6).map { start.plusDays(it.toLong()) }
        val plannedByDate = plans.getWeek(start)?.sessions.orEmpty().associateBy { it.date }
        val prescriptionsByDate = prescriptions.getLatestForWeek(start)
        val weekExecutions = executions.observeSince(start).first()
        val sessionIdToDate = plannedByDate.values.associate { plannedSessionId(start, it.date) to it.date }
        val executionByDate = weekExecutions.mapNotNull { execution ->
            val date = execution.plannedSessionId?.let { sessionId ->
                sessionIdToDate[sessionId] ?: noPlanDate(sessionId)
            }
            date?.takeIf { it in days }?.let { resolved -> resolved to execution }
        }.toMap()
        val executionByActivityId = weekExecutions.mapNotNull { execution ->
            execution.activityId?.let { activityId -> activityId to execution }
        }.toMap()
        // A two-day buffer on both sides absorbs every zone offset when the
        // summaries are grouped by their own recorded zone below.
        val summaries = activities.listActivitySummariesBetween(
            from = start.minusDays(2).atStartOfDay(ZoneOffset.UTC).toInstant(),
            to = start.plusDays(9).atStartOfDay(ZoneOffset.UTC).toInstant(),
        )
        val summariesById = summaries.associateBy { it.id }
        val summariesByDate = summaries.groupBy { localDateOf(it) }
        val activityIdsForGrade = buildSet {
            plannedByDate.values.mapNotNullTo(this) { it.activityId }
            weekExecutions.forEach { execution ->
                if (execution.source == ExecutionSource.ACTIVITY) execution.activityId?.let(::add)
            }
        }.filterTo(mutableSetOf()) { it in summariesById }
        val storedByActivityId = activityIdsForGrade.associateWith { activities.openActivity(it) }
        return buildMap {
            for (date in days) {
                val planned = plannedByDate[date]
                val prescription = prescriptionsByDate[date]
                val execution = executionByDate[date]
                val legacySummary = planned?.activityId?.let { summariesById[it] }
                val feedback = when {
                    execution != null -> {
                        val summary = execution.activityId?.let { summariesById[it] }
                        val stored = summary?.id?.let { storedByActivityId[it] }
                        gradeExecution(
                            execution = execution,
                            planned = planned,
                            prescription = prescription,
                            summary = summary,
                            userRpeFallback = stored?.userRpe,
                            insights = if (execution.source == ExecutionSource.ACTIVITY) {
                                resolvedInsights(emptyList(), stored)
                            } else {
                                emptyList()
                            },
                        )
                    }

                    legacySummary != null -> {
                        val stored = storedByActivityId[legacySummary.id]
                        gradeActivity(
                            summary = legacySummary,
                            execution = null,
                            planned = planned,
                            prescription = prescription,
                            userRpeFallback = stored?.userRpe,
                            insights = resolvedInsights(emptyList(), stored),
                        )
                    }

                    else -> summariesByDate[date]?.firstOrNull()?.let { summary ->
                        val stored = storedByActivityId[summary.id]
                        gradeActivity(
                            summary = summary,
                            execution = executionByActivityId[summary.id],
                            planned = planned,
                            prescription = prescription,
                            userRpeFallback = stored?.userRpe,
                            insights = resolvedInsights(emptyList(), stored),
                        )
                    }
                }
                if (feedback != null) put(date, feedback)
            }
        }
    }

    private fun gradeActivity(
        summary: ActivitySummary,
        execution: SessionExecution?,
        planned: PlannedSession?,
        prescription: DailyPrescription?,
        userRpeFallback: Int?,
        insights: List<ActivityInsight>,
    ): WorkoutFeedback {
        val linked = execution != null || planned?.activityId == summary.id
        val plan = comparisonPlan(linked = linked, prescription = prescription, planned = planned)
        val executed = ExecutedWorkout.from(
            activity = summary,
            rpe = execution?.rpe ?: userRpeFallback,
            qualityKind = qualityKindFor(plan, planned),
        )
        return WorkoutFeedbackCalculator.grade(plan, executed, insights)
    }

    private fun gradeExecution(
        execution: SessionExecution,
        planned: PlannedSession?,
        prescription: DailyPrescription?,
        summary: ActivitySummary?,
        userRpeFallback: Int?,
        insights: List<ActivityInsight>,
    ): WorkoutFeedback {
        // An existing execution is the link: the day was fulfilled by it.
        val plan = comparisonPlan(linked = true, prescription = prescription, planned = planned)
        val qualityKind = qualityKindFor(plan, planned)
        val executed = if (execution.source == ExecutionSource.ACTIVITY && summary != null) {
            ExecutedWorkout.from(
                activity = summary,
                rpe = execution.rpe ?: userRpeFallback,
                qualityKind = qualityKind,
            )
        } else {
            ExecutedWorkout.from(execution = execution, qualityKind = qualityKind)
        }
        return WorkoutFeedbackCalculator.grade(plan, executed, insights)
    }

    private fun resolvedInsights(insights: List<ActivityInsight>, stored: StoredActivity?): List<ActivityInsight> =
        if (insights.isNotEmpty() || stored == null) {
            insights
        } else {
            insightsCalculator.calculateForActivity(stored.imported)
        }

    /**
     * Mirrors [GetSessionComparison]: a persisted prescription wins, and a
     * REST prescription converts to a null plan with no week fallback.
     */
    private fun comparisonPlan(
        linked: Boolean,
        prescription: DailyPrescription?,
        planned: PlannedSession?,
    ): ComparisonPlan? = when {
        !linked -> null
        prescription != null -> ComparisonPlan.from(prescription)
        else -> planned?.let { ComparisonPlan.from(it) }
    }

    private fun qualityKindFor(plan: ComparisonPlan?, planned: PlannedSession?): QualityKind? =
        planned?.qualityKind?.takeIf { plan?.type == WorkoutType.QUALITY }

    private suspend fun resolveExecution(date: LocalDate, planned: PlannedSession?): SessionExecution? =
        executions.getForSession(plannedSessionId(weekStartOf(date), date))
            ?: planned?.executionId?.let { executions.getExecution(it) }
            ?: executions.getForSession("noplan-$date")

    private suspend fun planSession(date: LocalDate): PlannedSession? =
        plans.getWeek(weekStartOf(date))?.sessions?.firstOrNull { it.date == date }

    private fun weekStartOf(date: LocalDate): LocalDate = date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

    private fun noPlanDate(plannedSessionId: String): LocalDate? {
        if (!plannedSessionId.startsWith("noplan-")) return null
        return runCatching { LocalDate.parse(plannedSessionId.removePrefix("noplan-")) }.getOrNull()
    }

    private fun localDateOf(summary: ActivitySummary): LocalDate =
        runCatching { summary.startTime.atZone(ZoneId.of(summary.zoneId)).toLocalDate() }
            .getOrElse { summary.startTime.atZone(ZoneOffset.UTC).toLocalDate() }
}
