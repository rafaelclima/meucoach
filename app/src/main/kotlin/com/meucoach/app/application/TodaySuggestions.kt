package com.meucoach.app.application

import com.meucoach.app.ui.activities.formatDateTime
import com.meucoach.app.ui.activities.formatDistance
import com.meucoach.app.ui.activities.formatDuration
import com.meucoach.app.ui.activities.sportLabel
import com.meucoach.core.domain.prescription.DailyPrescription
import com.meucoach.core.domain.prescription.SessionMatcher
import com.meucoach.core.domain.prescription.SessionStatus
import com.meucoach.core.domain.prescription.WeeklyPlan
import com.meucoach.core.domain.race.RaceAutoCompletionDecision
import com.meucoach.core.domain.race.RaceAutoCompletionInput
import com.meucoach.core.domain.race.RaceAutoCompletionRule
import com.meucoach.core.domain.today.TodayDecision
import com.meucoach.core.model.ActivitySummary
import com.meucoach.core.model.CompletionEvidence
import com.meucoach.core.model.RaceEvent
import com.meucoach.core.model.Sport
import java.time.LocalDate
import java.time.ZoneId

/** The confirmation offer for a competition day, or null on any other day. */
internal fun raceOfferForToday(
    decision: TodayDecision?,
    context: TodayContext,
    zone: ZoneId,
    raceLinkedActivityIds: Set<String>,
    declinedActivityIds: Set<String>,
): RaceConfirmationOfferUi? {
    val event = (decision as? TodayDecision.Competition)?.event ?: return null
    return raceConfirmationOffer(
        event = event,
        activities = context.activities,
        today = context.today,
        zone = zone,
        sessionLinkedActivityIds = context.linkedActivityIds,
        raceLinkedActivityIds = raceLinkedActivityIds,
        declinedActivityIds = declinedActivityIds,
    )
}

/**
 * The treadmill/UNKNOWN candidate that may only complete today's race after
 * an explicit acceptance (ADR 0085, R-RACE-01). The pure domain rule owns the
 * decision; this only adapts the day's activities to its input.
 */
internal fun raceConfirmationOffer(
    event: RaceEvent,
    activities: List<ActivitySummary>,
    today: LocalDate,
    zone: ZoneId,
    sessionLinkedActivityIds: Set<String>,
    raceLinkedActivityIds: Set<String>,
    declinedActivityIds: Set<String>,
): RaceConfirmationOfferUi? {
    val activitiesOnDate = activities.filter {
        it.startTime.atZone(zone).toLocalDate() == today
    }
    return activitiesOnDate.firstNotNullOfOrNull { activity ->
        val offerDecision = RaceAutoCompletionRule.evaluate(
            RaceAutoCompletionInput(
                event = event,
                activityId = activity.id,
                activitiesOnDate = activitiesOnDate,
                zoneId = zone,
                sessionLinkedActivityIds = sessionLinkedActivityIds,
                raceLinkedActivityIds = raceLinkedActivityIds,
                declinedActivityIds = declinedActivityIds,
            ),
        )
        (offerDecision as? RaceAutoCompletionDecision.RequiresConfirmation)?.let { offer ->
            RaceConfirmationOfferUi(activityId = offer.activityId, modality = offer.modality)
        }
    }
}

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
        // On a reduced/downgraded day the prescription already carries the
        // fitted targets (DailyPrescription.targets); matching against the
        // planned distance would reject the run actually done. A REST
        // prescription has no duration and keeps the planned session.
        val prescribedDurationMin = prescription?.prescribedDurationMin
        val intended = if (prescription != null && prescribedDurationMin != null) {
            session.copy(
                durationMin = prescribedDurationMin,
                targets = prescription.targets,
            )
        } else {
            session
        }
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
