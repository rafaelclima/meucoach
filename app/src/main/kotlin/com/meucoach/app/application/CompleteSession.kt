package com.meucoach.app.application

import com.meucoach.core.data.db.entity.plannedSessionId
import com.meucoach.core.data.repository.ActivityRepository
import com.meucoach.core.data.repository.CompletionOutcome
import com.meucoach.core.data.repository.DailyPrescriptionRepository
import com.meucoach.core.data.repository.RaceEventRepository
import com.meucoach.core.data.repository.SessionExecutionRepository
import com.meucoach.core.data.repository.TrainingPlanRepository
import com.meucoach.core.domain.prescription.DailyPrescription
import com.meucoach.core.domain.prescription.PlannedSession
import com.meucoach.core.domain.prescription.PrescriptionAdjustment
import com.meucoach.core.domain.prescription.SessionClosureReason
import com.meucoach.core.domain.prescription.SessionCompletionDecision
import com.meucoach.core.domain.prescription.SessionCompletionRules
import com.meucoach.core.model.ActivityModality
import com.meucoach.core.model.CompletionEvidence
import com.meucoach.core.model.ExecutionPause
import com.meucoach.core.model.ExecutionSource
import com.meucoach.core.model.SessionExecution
import com.meucoach.core.model.Sport
import java.time.DayOfWeek
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters
import javax.inject.Inject

/**
 * Request to conclude a planned session. Evidence is mandatory (ADR 0024):
 * a linked activity, an explicit manual declaration, or a guided execution
 * (ADR 0100). There is no "complete" without one of them.
 */
data class CompleteSessionRequest(
    val date: LocalDate,
    val today: LocalDate,
    val evidence: CompletionEvidence,
    val activityId: String? = null,
    val durationMin: Int? = null,
    val rpe: Int? = null,
    val prescription: DailyPrescription? = null,
    val illnessOrInjury: Boolean = false,
    /** Declared modality for a MANUAL completion (ADR 0085); ignored for ACTIVITY. */
    val modality: ActivityModality = ActivityModality.UNKNOWN,
    /** Profile timezone used to compare the activity local date. */
    val zoneId: java.time.ZoneId = java.time.ZoneId.systemDefault(),
    /** Start of a GUIDED execution as persisted by the player (ADR 0100); required for GUIDED. */
    val guidedStartedAt: Instant? = null,
    /** End of a GUIDED execution; null infers it from the net duration and the pauses. */
    val guidedEndedAt: Instant? = null,
    /** Pauses inside a GUIDED execution (ADR 0100); persisted as recorded. */
    val guidedPauses: List<ExecutionPause> = emptyList(),
)

sealed interface CompleteSessionResult {
    data class Completed(val execution: SessionExecution, val warning: String? = null) : CompleteSessionResult

    data class Closed(val reason: SessionClosureReason, val message: String) : CompleteSessionResult

    data class Rejected(val message: String) : CompleteSessionResult
}

/**
 * Concludes a planned session only with evidence, or closes a day that cannot
 * be trained. The use case owns date/state validation; the repository owns the
 * transactional 1:1 link and the durable execution row.
 */
class CompleteSession @Inject constructor(
    private val planRepository: TrainingPlanRepository,
    private val activityRepository: ActivityRepository,
    private val executions: SessionExecutionRepository,
    private val raceEvents: RaceEventRepository,
    private val prescriptions: DailyPrescriptionRepository?,
) {
    // Manual constructions without the prescription repository (tests outside this
    // slice); Hilt always injects the real repository through the primary constructor.
    constructor(
        planRepository: TrainingPlanRepository,
        activityRepository: ActivityRepository,
        executions: SessionExecutionRepository,
        raceEvents: RaceEventRepository,
    ) : this(planRepository, activityRepository, executions, raceEvents, null)

    suspend operator fun invoke(request: CompleteSessionRequest): CompleteSessionResult {
        // A race day has its own lifecycle. Completing a legacy overlapping
        // session would create a second execution decision for the same day.
        if (raceEvents.getForDate(request.date) != null) {
            return CompleteSessionResult.Rejected(
                "Este dia tem uma prova. Conclua, cancele ou registre que não compareceu no card da prova.",
            )
        }
        val weekStart = request.date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val plan = planRepository.getWeek(weekStart)
        val plannedSession = plan?.sessions?.firstOrNull { it.date == request.date }
        // NO_PLAN executável (M6): sem sessão no plano, só o registro MANUAL da
        // sugestão do dia é aceito; vincular atividade continua exigindo o plano.
        val session: PlannedSession
        val sessionId: String
        if (plannedSession != null) {
            session = plannedSession
            sessionId = plannedSessionId(weekStart, plannedSession.date)
        } else {
            session = noPlanSession(request) ?: return CompleteSessionResult.Rejected(
                if (plan == null) {
                    "Plano da semana não encontrado."
                } else {
                    "Não há treino planejado para este dia."
                },
            )
            // Órfão de plano por desenho: id determinístico sem linha no WeeklyPlan;
            // a unicidade da execução impede um segundo registro do mesmo dia.
            sessionId = "noplan-${session.date}"
        }

        when (val decision = SessionCompletionRules.checkDate(session.date, weekStart, request.today)) {
            is SessionCompletionDecision.Blocked -> return CompleteSessionResult.Rejected(decision.message)

            is SessionCompletionDecision.Allowed -> {
                val dateWarning = decision.warning
                when (
                    val state = SessionCompletionRules.checkSessionState(
                        status = session.status,
                        prescriptionIsRest = request.prescription?.isRest == true,
                        illnessOrInjury = request.illnessOrInjury,
                    )
                ) {
                    is SessionCompletionDecision.Blocked -> {
                        val reason = state.closureReason
                            ?: return CompleteSessionResult.Rejected(state.message)
                        executions.closeSession(sessionId, reason)
                        return CompleteSessionResult.Closed(reason, state.message)
                    }

                    is SessionCompletionDecision.Allowed -> Unit
                }

                return when (request.evidence) {
                    CompletionEvidence.ACTIVITY -> completeWithActivity(request, sessionId, session.date, dateWarning)

                    CompletionEvidence.MANUAL -> completeManually(request, sessionId, dateWarning)

                    CompletionEvidence.GUIDED -> completeGuided(request, sessionId, session, weekStart, dateWarning)

                    CompletionEvidence.LEGACY_UNVERIFIED -> CompleteSessionResult.Rejected(
                        "Esse tipo de evidência é apenas histórico e não pode ser criado.",
                    )
                }
            }
        }
    }

    /**
     * In-memory session of the day's NO_PLAN suggestion, for the MANUAL path only:
     * it feeds the domain completion decision but is never persisted in the plan.
     * The persisted latest prescription is the authority; the request prescription
     * is only a fallback when no repository was injected.
     */
    private suspend fun noPlanSession(request: CompleteSessionRequest): PlannedSession? {
        if (request.evidence != CompletionEvidence.MANUAL) return null
        val persisted = prescriptions?.getLatest(request.date)
        val candidate = persisted ?: request.prescription?.takeIf { it.date == request.date }
        val prescription = candidate?.takeIf {
            it.adjustment == PrescriptionAdjustment.NO_PLAN && !it.isRest
        } ?: return null
        return PlannedSession(
            date = request.date,
            type = prescription.prescribedType,
            title = prescription.title,
            durationMin = prescription.prescribedDurationMin,
            rationale = prescription.rationale,
            ruleIds = prescription.ruleIds,
            evidenceIds = prescription.evidenceIds,
            targets = prescription.targets,
            structure = prescription.structure,
        )
    }

    private suspend fun completeWithActivity(
        request: CompleteSessionRequest,
        sessionId: String,
        sessionDate: LocalDate,
        dateWarning: String?,
    ): CompleteSessionResult {
        val activityId = request.activityId
            ?: return CompleteSessionResult.Rejected("Escolha a corrida que corresponde ao treino.")
        if (request.rpe != null && request.rpe !in 1..10) {
            return CompleteSessionResult.Rejected("O esforço percebido deve ficar entre 1 e 10.")
        }
        val activity = activityRepository.getActivitySummary(activityId)
            ?: return CompleteSessionResult.Rejected("Corrida não encontrada ou na lixeira.")
        if (activity.sport != Sport.RUNNING && activity.sport != Sport.TREADMILL) {
            return CompleteSessionResult.Rejected("Só corridas podem ser vinculadas a um treino.")
        }
        if (activity.startTime.atZone(request.zoneId).toLocalDate() != sessionDate) {
            return CompleteSessionResult.Rejected("Esta corrida pertence a outro dia.")
        }
        return when (
            val outcome = executions.recordActivityExecution(
                plannedSessionId = sessionId,
                activityId = activity.id,
                startedAt = activity.startTime,
                durationSec = activity.durationSec,
                distanceM = activity.distance.meters.takeIf { activity.hasDistance && it > 0.0 },
                rpe = request.rpe,
                modality = activity.modality,
                lowImpact = request.prescription?.structure?.lowImpact == true,
            )
        ) {
            is CompletionOutcome.Recorded -> CompleteSessionResult.Completed(
                execution = outcome.execution,
                warning = dateWarning,
            )

            is CompletionOutcome.ActivityAlreadyLinked -> CompleteSessionResult.Rejected(outcome.reason)

            is CompletionOutcome.AlreadyCompleted -> CompleteSessionResult.Rejected(outcome.reason)

            is CompletionOutcome.Rejected -> CompleteSessionResult.Rejected(outcome.reason)
        }
    }

    private suspend fun completeManually(
        request: CompleteSessionRequest,
        sessionId: String,
        dateWarning: String?,
    ): CompleteSessionResult {
        when (val decision = SessionCompletionRules.checkManual(request.durationMin, request.rpe)) {
            is SessionCompletionDecision.Blocked -> return CompleteSessionResult.Rejected(decision.message)
            is SessionCompletionDecision.Allowed -> Unit
        }
        val duration = requireNotNull(request.durationMin)
        val rpe = requireNotNull(request.rpe)
        val lowImpact = request.prescription?.structure?.lowImpact == true
        return when (
            val outcome = executions.recordManualExecution(
                sessionId,
                duration,
                rpe,
                modality = request.modality,
                lowImpact = lowImpact,
            )
        ) {
            is CompletionOutcome.Recorded -> CompleteSessionResult.Completed(
                execution = outcome.execution,
                warning = listOfNotNull(
                    dateWarning,
                    if (lowImpact) {
                        "Registrado como caminhada de baixo impacto: conta como sessão cumprida, " +
                            "sem entrar no volume de corrida."
                    } else {
                        "Registrado sem corrida: não entra em volume, carga ou zonas."
                    },
                ).joinToString(" "),
            )

            is CompletionOutcome.ActivityAlreadyLinked -> CompleteSessionResult.Rejected(outcome.reason)

            is CompletionOutcome.AlreadyCompleted -> CompleteSessionResult.Rejected(outcome.reason)

            is CompletionOutcome.Rejected -> CompleteSessionResult.Rejected(outcome.reason)
        }
    }

    /**
     * Guided completion (ADR 0100 §2.5): only for a session in the plan (the
     * NO_PLAN day never reaches this branch — [noPlanSession] is MANUAL-only).
     * The net duration comes from the persisted instants minus pauses when
     * the player supplies the end; otherwise [CompleteSessionRequest.durationMin]
     * is the player's declared net duration and the end is rebuilt from it
     * plus the recorded pauses. RPE is persisted, never turned into load here.
     */
    private suspend fun completeGuided(
        request: CompleteSessionRequest,
        sessionId: String,
        session: PlannedSession,
        weekStart: LocalDate,
        dateWarning: String?,
    ): CompleteSessionResult {
        when (
            val decision = SessionCompletionRules.checkGuided(
                sessionDate = session.date,
                weekStart = weekStart,
                today = request.today,
                status = session.status,
                prescriptionIsRest = request.prescription?.isRest == true,
                illnessOrInjury = request.illnessOrInjury,
                startedAt = request.guidedStartedAt,
                endedAt = request.guidedEndedAt,
                pauses = request.guidedPauses,
                declaredNetDurationMin = request.durationMin,
                rpe = request.rpe,
            )
        ) {
            is SessionCompletionDecision.Blocked -> return CompleteSessionResult.Rejected(decision.message)
            is SessionCompletionDecision.Allowed -> Unit
        }
        val startedAt = requireNotNull(request.guidedStartedAt)
        val rpe = requireNotNull(request.rpe)
        val durationSec = requireNotNull(
            SessionCompletionRules.guidedNetDurationSec(
                startedAt = startedAt,
                endedAt = request.guidedEndedAt,
                pauses = request.guidedPauses,
                declaredNetDurationMin = request.durationMin,
            ),
        )
        val pauseSec = request.guidedPauses.sumOf { Duration.between(it.startedAt, it.endedAt).seconds }
        val endedAt = request.guidedEndedAt ?: startedAt.plusSeconds(durationSec.toLong() + pauseSec)
        return when (
            val outcome = executions.recordGuidedExecution(
                plannedSessionId = sessionId,
                startedAt = startedAt,
                endedAt = endedAt,
                pauses = request.guidedPauses,
                durationSec = durationSec,
                rpe = rpe,
                modality = request.modality,
            )
        ) {
            is CompletionOutcome.Recorded -> CompleteSessionResult.Completed(
                execution = outcome.execution,
                warning = dateWarning,
            )

            is CompletionOutcome.ActivityAlreadyLinked -> CompleteSessionResult.Rejected(outcome.reason)

            is CompletionOutcome.AlreadyCompleted -> CompleteSessionResult.Rejected(outcome.reason)

            is CompletionOutcome.Rejected -> CompleteSessionResult.Rejected(outcome.reason)
        }
    }
}
