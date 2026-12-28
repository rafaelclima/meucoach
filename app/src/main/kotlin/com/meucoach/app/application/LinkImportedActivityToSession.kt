package com.meucoach.app.application

import com.meucoach.core.data.db.entity.plannedSessionId
import com.meucoach.core.data.repository.ActivityRepository
import com.meucoach.core.data.repository.CompletionOutcome
import com.meucoach.core.data.repository.DailyPrescriptionRepository
import com.meucoach.core.data.repository.RaceEventRepository
import com.meucoach.core.data.repository.SessionExecutionRepository
import com.meucoach.core.data.repository.TrainingPlanRepository
import com.meucoach.core.data.repository.UndoActivityLinkOutcome
import com.meucoach.core.domain.prescription.DailyPrescription
import com.meucoach.core.domain.prescription.PlannedSession
import com.meucoach.core.domain.prescription.SessionStatus
import com.meucoach.core.domain.prescription.WorkoutType
import com.meucoach.core.model.ActivityModality
import com.meucoach.core.model.ActivitySummary
import com.meucoach.core.model.SessionExecution
import com.meucoach.core.model.Sport
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters
import javax.inject.Inject

/** Request to preview, link or undo a historical imported run against a plan session (ADR 0106). */
data class LinkActivityToSessionRequest(val activityId: String, val today: LocalDate, val zoneId: ZoneId)

/** Planned session the imported run would fulfill (same local day). */
data class SessionLinkTarget(
    val sessionDate: LocalDate,
    val title: String,
    val durationMin: Int?,
    val type: WorkoutType,
)

/** What makes this run the evidence of the link: shown before confirmation. */
data class SessionLinkEvidence(
    val activityId: String,
    val startTime: Instant,
    val durationSec: Int,
    val hasDistance: Boolean,
    val distanceM: Double?,
    val averagePaceSecPerKm: Double?,
    val modality: ActivityModality,
)

/** Confirmation preview; [otherSameDayRuns] makes multiple runs of the day explicit. */
data class SessionLinkPreview(
    val target: SessionLinkTarget,
    val evidence: SessionLinkEvidence,
    val otherSameDayRuns: Int,
)

/** Undo token for a link created by [LinkImportedActivityToSession]. */
data class SessionLinkReceipt(
    val plannedSessionId: String,
    val executionId: String,
    val activityId: String,
    val sessionDate: LocalDate,
    val sessionTitle: String,
)

sealed interface LinkActivityToSessionResult {
    data class Linked(
        val receipt: SessionLinkReceipt,
        val preview: SessionLinkPreview,
        val execution: SessionExecution,
    ) : LinkActivityToSessionResult

    data class Rejected(val message: String) : LinkActivityToSessionResult
}

sealed interface UndoActivityLinkResult {
    data class Undone(val sessionDate: LocalDate, val sessionTitle: String, val activityId: String) :
        UndoActivityLinkResult

    data class Rejected(val message: String) : UndoActivityLinkResult
}

/**
 * Links an already imported run to a planned session of the **same local
 * day**, in any historical week of the stored plan (ADR 0106, PRD-04).
 *
 * The use case is the authority: the UI only shows [SessionLinkPreview] and
 * sends the confirmation. Linking uses the same 1:1 molecules as
 * [CompleteSession], with no copying of activity RPE to execution/load
 * (ADR 0107). Cross-day linking is out of scope.
 */
class LinkImportedActivityToSession @Inject constructor(
    private val plans: TrainingPlanRepository,
    private val activities: ActivityRepository,
    private val executions: SessionExecutionRepository,
    private val prescriptions: DailyPrescriptionRepository,
    private val raceEvents: RaceEventRepository,
) {
    /** Returns null when no eligible planned session exists; never throws for an absent candidate. */
    suspend fun preview(request: LinkActivityToSessionRequest): SessionLinkPreview? =
        when (val candidate = resolve(request)) {
            is Candidate.Allowed -> candidate.preview
            is Candidate.Rejected -> null
        }

    suspend fun link(request: LinkActivityToSessionRequest): LinkActivityToSessionResult {
        val candidate =
            when (val resolved = resolve(request)) {
                is Candidate.Allowed -> resolved
                is Candidate.Rejected -> return LinkActivityToSessionResult.Rejected(resolved.message)
            }
        val activity = candidate.activity
        val outcome =
            executions.recordActivityExecution(
                plannedSessionId = candidate.sessionId,
                activityId = activity.id,
                startedAt = activity.startTime,
                durationSec = activity.durationSec,
                distanceM = activity.distance.meters.takeIf { activity.hasDistance && it > 0.0 },
                // ADR 0107: activity feedback is record-only; never copy userRpe into load.
                rpe = null,
                modality = activity.modality,
                lowImpact = candidate.prescription?.structure?.lowImpact == true,
            )
        return when (outcome) {
            is CompletionOutcome.Recorded -> {
                LinkActivityToSessionResult.Linked(
                    receipt =
                    SessionLinkReceipt(
                        plannedSessionId = candidate.sessionId,
                        executionId = outcome.execution.id,
                        activityId = activity.id,
                        sessionDate = candidate.session.date,
                        sessionTitle = candidate.session.title,
                    ),
                    preview = candidate.preview,
                    execution = outcome.execution,
                )
            }

            is CompletionOutcome.ActivityAlreadyLinked -> {
                LinkActivityToSessionResult.Rejected(outcome.reason)
            }

            is CompletionOutcome.AlreadyCompleted -> {
                LinkActivityToSessionResult.Rejected(outcome.reason)
            }

            is CompletionOutcome.Rejected -> {
                LinkActivityToSessionResult.Rejected(outcome.reason)
            }
        }
    }

    suspend fun undo(receipt: SessionLinkReceipt): UndoActivityLinkResult = when (
        val outcome =
            executions.undoActivityLink(
                plannedSessionId = receipt.plannedSessionId,
                executionId = receipt.executionId,
                activityId = receipt.activityId,
            )
    ) {
        UndoActivityLinkOutcome.Undone -> {
            UndoActivityLinkResult.Undone(
                sessionDate = receipt.sessionDate,
                sessionTitle = receipt.sessionTitle,
                activityId = receipt.activityId,
            )
        }

        is UndoActivityLinkOutcome.Rejected -> {
            UndoActivityLinkResult.Rejected(outcome.reason)
        }
    }

    private suspend fun resolve(request: LinkActivityToSessionRequest): Candidate {
        val activity =
            activities.getActivitySummary(request.activityId)
                ?: return Candidate.Rejected("Corrida não encontrada ou na lixeira.")
        val date = activity.startTime.atZone(request.zoneId).toLocalDate()
        return when (val eligibility = checkEligibility(activity, date, request)) {
            is Eligibility.Rejected -> {
                Candidate.Rejected(eligibility.message)
            }

            is Eligibility.Allowed -> {
                Candidate.Allowed(
                    activity = activity,
                    sessionId = eligibility.sessionId,
                    session = eligibility.session,
                    prescription = eligibility.prescription,
                    preview = buildPreview(activity, date, request.zoneId, eligibility),
                )
            }
        }
    }

    private suspend fun checkEligibility(
        activity: ActivitySummary,
        date: LocalDate,
        request: LinkActivityToSessionRequest,
    ): Eligibility {
        val plan = lookupPlan(activity, date, request.today)
        val linkError =
            when (plan) {
                is PlanLookup.Rejected -> plan.message
                is PlanLookup.Allowed -> sessionAndLinksError(activity, plan)
            }
        if (linkError != null) return Eligibility.Rejected(linkError)
        val allowedPlan = plan as PlanLookup.Allowed
        return when (val day = dayEligibility(date, allowedPlan.session)) {
            is DayEligibility.Rejected -> {
                Eligibility.Rejected(day.message)
            }

            is DayEligibility.Allowed -> {
                Eligibility.Allowed(
                    sessionId = allowedPlan.sessionId,
                    session = allowedPlan.session,
                    prescription = day.prescription,
                )
            }
        }
    }

    private suspend fun lookupPlan(activity: ActivitySummary, date: LocalDate, today: LocalDate): PlanLookup {
        if (activity.sport != Sport.RUNNING && activity.sport != Sport.TREADMILL) {
            return PlanLookup.Rejected("Só corridas podem ser vinculadas a um treino.")
        }
        if (date.isAfter(today)) {
            return PlanLookup.Rejected("Não é possível vincular uma corrida de um dia futuro.")
        }
        val weekStart = date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val plan =
            plans.getWeek(weekStart)
                ?: return PlanLookup.Rejected("Plano da semana não encontrado.")
        val session =
            plan.sessions.firstOrNull { it.date == date }
                ?: return PlanLookup.Rejected("Não há treino planejado para este dia.")
        return PlanLookup.Allowed(plannedSessionId(weekStart, date), session)
    }

    private suspend fun sessionAndLinksError(activity: ActivitySummary, plan: PlanLookup.Allowed): String? {
        val statusMessage =
            when (plan.session.status) {
                SessionStatus.PLANNED -> null
                SessionStatus.DONE -> "Este treino já foi concluído."
                SessionStatus.CLOSED -> "Esta sessão já está encerrada."
            }
        return when {
            statusMessage != null -> {
                statusMessage
            }

            plan.session.activityId != null -> {
                "Este treino já está vinculado a uma corrida."
            }

            executions.getForSession(plan.sessionId) != null -> {
                "Este treino já tem uma execução registrada."
            }

            executions.getForActivity(activity.id) != null ||
                plans.getLinkedSessionsByActivityId(listOf(activity.id)).isNotEmpty() -> {
                "Esta corrida já está vinculada a outro treino ou prova."
            }

            else -> {
                null
            }
        }
    }

    private suspend fun dayEligibility(date: LocalDate, session: PlannedSession): DayEligibility {
        if (raceEvents.getForDate(date) != null) {
            return DayEligibility.Rejected(
                "Este dia tem uma prova. Conclua, cancele ou registre que não compareceu no card da prova.",
            )
        }
        val prescription = prescriptions.getLatest(date)
        if (prescription?.isRest == true || session.type == WorkoutType.REST) {
            return DayEligibility.Rejected("Este dia é de descanso.")
        }
        return DayEligibility.Allowed(prescription)
    }

    private suspend fun buildPreview(
        activity: ActivitySummary,
        date: LocalDate,
        zoneId: ZoneId,
        eligibility: Eligibility.Allowed,
    ): SessionLinkPreview = SessionLinkPreview(
        target =
        SessionLinkTarget(
            sessionDate = eligibility.session.date,
            title = eligibility.session.title,
            durationMin = eligibility.session.durationMin,
            type = eligibility.session.type,
        ),
        evidence =
        SessionLinkEvidence(
            activityId = activity.id,
            startTime = activity.startTime,
            durationSec = activity.durationSec,
            hasDistance = activity.hasDistance,
            distanceM = activity.distance.meters.takeIf { activity.hasDistance },
            averagePaceSecPerKm = activity.averagePace?.secondsPerKm?.toDouble(),
            modality = activity.modality,
        ),
        otherSameDayRuns = otherSameDayRuns(activity, date, zoneId),
    )

    private suspend fun otherSameDayRuns(activity: ActivitySummary, date: LocalDate, zoneId: ZoneId): Int {
        val from = date.atStartOfDay(zoneId).toInstant()
        val to = date.plusDays(1).atStartOfDay(zoneId).toInstant()
        return activities.listActivitySummariesBetween(from, to).count { other ->
            other.id != activity.id && (other.sport == Sport.RUNNING || other.sport == Sport.TREADMILL)
        }
    }

    private sealed interface Candidate {
        data class Allowed(
            val activity: ActivitySummary,
            val sessionId: String,
            val session: PlannedSession,
            val prescription: DailyPrescription?,
            val preview: SessionLinkPreview,
        ) : Candidate

        data class Rejected(val message: String) : Candidate
    }

    private sealed interface PlanLookup {
        data class Allowed(val sessionId: String, val session: PlannedSession) : PlanLookup

        data class Rejected(val message: String) : PlanLookup
    }

    private sealed interface Eligibility {
        data class Allowed(val sessionId: String, val session: PlannedSession, val prescription: DailyPrescription?) :
            Eligibility

        data class Rejected(val message: String) : Eligibility
    }

    private sealed interface DayEligibility {
        data class Allowed(val prescription: DailyPrescription?) : DayEligibility

        data class Rejected(val message: String) : DayEligibility
    }
}
