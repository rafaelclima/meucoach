package com.meucoach.app.ui.today

import com.meucoach.app.ui.activities.formatDateTime
import com.meucoach.app.ui.activities.formatDistance
import com.meucoach.app.ui.activities.formatDuration
import com.meucoach.app.ui.activities.sportLabel
import com.meucoach.core.domain.prescription.DailyPrescription
import com.meucoach.core.domain.prescription.SessionMatcher
import com.meucoach.core.domain.prescription.SessionStatus
import com.meucoach.core.domain.prescription.WeeklyPlan
import com.meucoach.core.model.CompletionEvidence
import com.meucoach.core.model.Sport
import java.time.ZoneId

/**
 * Imported runs that may complete today's session. Kept outside
 * [TodayViewModel] so the day authority stays focused on resolving state.
 */
internal fun suggestionsFor(
    plan: WeeklyPlan?,
    prescription: DailyPrescription?,
    context: TodayContext,
    zone: ZoneId,
    competition: Boolean = false,
    matcher: SessionMatcher,
): List<ActivitySuggestionUi> {
    if (competition) {
        // On a race day the imported run may be linked to the event, never
        // offered as a training completion.
        return context.activities
            .filter { activity ->
                (activity.sport == Sport.RUNNING || activity.sport == Sport.TREADMILL) &&
                    activity.startTime.atZone(zone).toLocalDate() == context.today &&
                    activity.id !in context.linkedActivityIds
            }
            .map { activity ->
                ActivitySuggestionUi(
                    id = activity.id,
                    title = sportLabel(activity.sport),
                    subtitle = formatDateTime(activity.startTime, zone),
                    distance = "${formatDistance(activity.distance)} km",
                    duration = formatDuration(activity.durationSec),
                )
            }
    }
    val session = plan?.sessions?.firstOrNull {
        it.date == context.today && (
            it.status == SessionStatus.PLANNED ||
                (it.status == SessionStatus.DONE && it.completionEvidence == CompletionEvidence.MANUAL)
            )
    } ?: return emptyList()
    // A manual completion has no matcher baseline to compare against; offer
    // every run of the day so the user can correct the mistake.
    val candidates = if (session.status == SessionStatus.DONE) {
        context.activities.filter { activity ->
            (activity.sport == Sport.RUNNING || activity.sport == Sport.TREADMILL) &&
                activity.startTime.atZone(zone).toLocalDate() == context.today &&
                activity.id !in context.linkedActivityIds
        }
    } else {
        val intended = session.copy(
            durationMin = prescription?.prescribedDurationMin ?: session.durationMin,
        )
        matcher.suggest(
            session = intended,
            activities = context.activities,
            zoneId = zone,
            excludedActivityIds = context.linkedActivityIds,
        )
    }
    return candidates.map { activity ->
        ActivitySuggestionUi(
            id = activity.id,
            title = sportLabel(activity.sport),
            subtitle = formatDateTime(activity.startTime, zone),
            distance = "${formatDistance(activity.distance)} km",
            duration = formatDuration(activity.durationSec),
        )
    }
}
