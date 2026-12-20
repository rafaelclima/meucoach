package com.meucoach.app.application

import com.meucoach.core.data.db.entity.plannedSessionId
import com.meucoach.core.domain.prescription.LowImpactRun
import com.meucoach.core.domain.prescription.StrongRun
import com.meucoach.core.domain.prescription.VolumeReference
import com.meucoach.core.domain.prescription.VolumeReferenceBuilder
import com.meucoach.core.domain.prescription.WeeklyPlan
import com.meucoach.core.model.ActivitySource
import com.meucoach.core.model.ActivitySummary
import com.meucoach.core.model.ExecutionSource
import com.meucoach.core.model.SessionExecution
import com.meucoach.core.model.Sport
import java.time.LocalDate
import java.time.ZoneId

/** Real execution projection: weekly references plus the strong runs behind them. */
data class VolumeProjection(
    val references: List<VolumeReference>,
    val strongRuns: List<StrongRun>,
    /** Accepted low-impact walks (ADR 0092), kept out of every strong consumer. */
    val lowImpactRuns: List<LowImpactRun> = emptyList(),
)

/**
 * Builds the volume projection at the edge (ADR 0050 §2.1, ADR 0092 §2.4),
 * where the persisted plans, imported activities and executions meet. The
 * domain stays pure: this object only maps activities to strong runs and
 * delegates the weekly aggregation to [VolumeReferenceBuilder].
 *
 * The input activities are expected to exclude the trash ([ActivitySource] has
 * no deleted flag; the repository already filters it). Only running/treadmill
 * imports are strong volume; a manual entry never is. An activity linked to an
 * accepted low-impact walk execution is a walk, not a strong run: it leaves
 * [VolumeProjection.strongRuns] and is reported in the low-impact list instead.
 * A run shorter than one minute rounds down to zero and is not counted, so
 * volume is never inflated.
 */
object VolumeReferenceProjection {
    fun build(
        plans: List<WeeklyPlan>,
        activities: List<ActivitySummary>,
        zoneId: ZoneId,
        executions: List<SessionExecution> = emptyList(),
    ): VolumeProjection {
        val orderedPlans = plans.distinctBy { it.weekStart }.sortedBy { it.weekStart }
        val linkedSessions = mutableMapOf<String, String>()
        val sessionDates = mutableMapOf<String, LocalDate>()
        orderedPlans.forEach { plan ->
            plan.sessions.forEach { session ->
                val sessionId = plannedSessionId(plan.weekStart, session.date)
                sessionDates[sessionId] = session.date
                session.activityId?.let { activityId -> linkedSessions[activityId] = sessionId }
            }
        }
        val lowImpactActivityIds = executions
            .filter { it.lowImpact }
            .mapNotNull { it.activityId }
            .toSet()
        val strongRuns = mutableListOf<StrongRun>()
        val lowImpactRuns = mutableListOf<LowImpactRun>()
        activities.forEach { activity ->
            if (activity.sport != Sport.RUNNING && activity.sport != Sport.TREADMILL) return@forEach
            val durationMin = activity.durationSec / SECONDS_PER_MINUTE
            if (durationMin <= 0) return@forEach
            val date = activity.startTime.atZone(zoneId).toLocalDate()
            if (activity.source != ActivitySource.MANUAL && activity.id !in lowImpactActivityIds) {
                strongRuns += StrongRun(
                    date = date,
                    durationMin = durationMin,
                    source = activity.source,
                    plannedSessionId = linkedSessions[activity.id],
                )
            } else if (activity.id in lowImpactActivityIds) {
                lowImpactRuns += LowImpactRun(
                    date = date,
                    durationMin = durationMin,
                    source = activity.source,
                    plannedSessionId = linkedSessions[activity.id],
                )
            }
        }
        // Manual low-impact walks have no activity: their planned session date
        // and declared duration are the honest minutes (ADR 0092 §2.4).
        executions
            .filter { it.lowImpact && it.activityId == null && it.source == ExecutionSource.MANUAL }
            .forEach { execution ->
                val date = execution.plannedSessionId?.let(sessionDates::get) ?: return@forEach
                val durationMin = execution.durationSec / SECONDS_PER_MINUTE
                if (durationMin <= 0) return@forEach
                lowImpactRuns += LowImpactRun(
                    date = date,
                    durationMin = durationMin,
                    source = ActivitySource.MANUAL,
                    plannedSessionId = execution.plannedSessionId,
                )
            }
        val sortedStrong = strongRuns.sortedWith(
            compareBy({ it.date }, { it.durationMin }, { it.source.name }, { it.plannedSessionId }),
        )
        val sortedLowImpact = lowImpactRuns.sortedWith(
            compareBy({ it.date }, { it.durationMin }, { it.source.name }, { it.plannedSessionId }),
        )
        val references = orderedPlans.map { plan ->
            VolumeReferenceBuilder.build(plan.weekStart, plan, sortedStrong, sortedLowImpact)
        }
        return VolumeProjection(
            references = references,
            strongRuns = sortedStrong,
            lowImpactRuns = sortedLowImpact,
        )
    }

    private const val SECONDS_PER_MINUTE = 60
}
