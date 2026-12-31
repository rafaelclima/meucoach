package com.meucoach.core.domain.prescription

import com.meucoach.core.model.CompletionEvidence
import com.meucoach.core.model.ExecutionPause
import java.time.Duration
import java.time.Instant
import java.time.LocalDate

/**
 * Why a planned session was closed without being done (ADR 0024).
 *
 * Closure is not failure: rest prescribed, illness and a replaced plan are
 * neutral. Only [USER_SKIPPED] and [MISSED] are absence of the planned work.
 */
enum class SessionClosureReason {
    REST_PRESCRIBED,
    ILLNESS_OR_INJURY,
    USER_SKIPPED,
    MISSED,
    PLAN_REPLACED,
    ;

    /** True when the day was not trainable for a reason outside the user's control. */
    val isNonTrainable: Boolean
        get() = this == REST_PRESCRIBED || this == ILLNESS_OR_INJURY || this == PLAN_REPLACED
}

/** Result of a pure completion check. */
sealed interface SessionCompletionDecision {
    /** [warning] is shown to the user but never blocks the save. */
    data class Allowed(val warning: String? = null) : SessionCompletionDecision

    /** [closureReason] is present when the blocked day must be closed instead of left pending. */
    data class Blocked(val message: String, val closureReason: SessionClosureReason? = null) :
        SessionCompletionDecision
}

/**
 * Pure rules for concluding a planned session.
 *
 * The plan is an intention; completion requires evidence (activity, guided
 * execution or explicit manual entry) and can only happen for today or an
 * earlier day of the same week. Future and rest-blocked days are never done.
 */
object SessionCompletionRules {
    fun checkDate(sessionDate: LocalDate, weekStart: LocalDate, today: LocalDate): SessionCompletionDecision {
        if (sessionDate.isAfter(today)) {
            return SessionCompletionDecision.Blocked("Não é possível concluir um treino que ainda não aconteceu.")
        }
        if (sessionDate.isBefore(weekStart)) {
            return SessionCompletionDecision.Blocked("Esta sessão pertence a uma semana anterior.")
        }
        val warning = if (sessionDate.isBefore(today)) {
            "Você está concluindo o treino de ${sessionDate.dayOfMonth}/${sessionDate.monthValue} — " +
                "o registro vale para aquele dia."
        } else {
            null
        }
        return SessionCompletionDecision.Allowed(warning)
    }

    fun checkSessionState(
        status: SessionStatus,
        prescriptionIsRest: Boolean,
        illnessOrInjury: Boolean,
    ): SessionCompletionDecision = when {
        status == SessionStatus.DONE ->
            SessionCompletionDecision.Blocked("Este treino já foi concluído.")

        status == SessionStatus.CLOSED ->
            SessionCompletionDecision.Blocked("Esta sessão já está encerrada.")

        illnessOrInjury -> SessionCompletionDecision.Blocked(
            message = "Você sinalizou doença ou lesão. O dia fica como descanso; " +
                "uma corrida real continua registrada como treino livre.",
            closureReason = SessionClosureReason.ILLNESS_OR_INJURY,
        )

        prescriptionIsRest -> SessionCompletionDecision.Blocked(
            message = "Hoje é descanso prescrito. Concluir o treino não é possível neste dia.",
            closureReason = SessionClosureReason.REST_PRESCRIBED,
        )

        else -> SessionCompletionDecision.Allowed()
    }

    /** A manual declaration needs a positive duration and an explicit effort. */
    fun checkManual(durationMin: Int?, rpe: Int?): SessionCompletionDecision {
        if (durationMin == null || durationMin <= 0) {
            return SessionCompletionDecision.Blocked("Informe a duração em minutos (maior que zero).")
        }
        if (rpe == null || rpe !in 1..10) {
            return SessionCompletionDecision.Blocked("Informe o esforço percebido de 1 a 10.")
        }
        return SessionCompletionDecision.Allowed()
    }

    /**
     * A guided execution (ADR 0100 §2.5, gate A4) needs a planned, trainable
     * session, a real start, a positive net duration and an explicit effort.
     * Date/state reuse the common gates without loosening: rest, illness and
     * non-PLANNED sessions block here exactly as for every other evidence.
     */
    @Suppress("LongParameterList") // Guided check mirrors the session/execution fields it validates.
    fun checkGuided(
        sessionDate: LocalDate,
        weekStart: LocalDate,
        today: LocalDate,
        status: SessionStatus,
        prescriptionIsRest: Boolean,
        illnessOrInjury: Boolean,
        startedAt: Instant?,
        endedAt: Instant?,
        pauses: List<ExecutionPause>,
        declaredNetDurationMin: Int?,
        rpe: Int?,
    ): SessionCompletionDecision {
        val date = checkDate(sessionDate, weekStart, today)
        if (date is SessionCompletionDecision.Blocked) return date
        val state = checkSessionState(
            status = status,
            prescriptionIsRest = prescriptionIsRest,
            illnessOrInjury = illnessOrInjury,
        )
        if (state is SessionCompletionDecision.Blocked) return state
        if (startedAt == null) {
            return SessionCompletionDecision.Blocked("Informe o início da sessão guiada.")
        }
        val netSec = guidedNetDurationSec(startedAt, endedAt, pauses, declaredNetDurationMin)
        return when {
            netSec == null || netSec <= 0 ->
                SessionCompletionDecision.Blocked("Informe a duração da sessão guiada (maior que zero).")

            rpe == null || rpe !in 1..10 ->
                SessionCompletionDecision.Blocked("Informe o esforço percebido de 1 a 10.")

            else -> SessionCompletionDecision.Allowed()
        }
    }

    /**
     * Net guided seconds: persisted end minus pauses when both instants are
     * known; otherwise the player's declared net minutes. Null when the
     * instants are incoherent (end before start, or a pause outside the
     * window) — never a guessed duration. Overlapping pauses are summed
     * as recorded, so they can only shrink the net, never inflate it.
     */
    fun guidedNetDurationSec(
        startedAt: Instant,
        endedAt: Instant?,
        pauses: List<ExecutionPause>,
        declaredNetDurationMin: Int?,
    ): Int? {
        if (endedAt == null) {
            return declaredNetDurationMin?.takeIf { it > 0 }?.let { it * SECONDS_PER_MINUTE }
        }
        if (endedAt.isBefore(startedAt)) return null
        if (pauses.any { it.startedAt.isBefore(startedAt) || it.endedAt.isAfter(endedAt) }) return null
        val pauseSec = pauses.sumOf { Duration.between(it.startedAt, it.endedAt).seconds }
        val netSec = Duration.between(startedAt, endedAt).seconds - pauseSec
        return netSec.takeIf { it in 0..Int.MAX_VALUE.toLong() }?.toInt()
    }

    private const val SECONDS_PER_MINUTE = 60

    fun closureForRest(illnessOrInjury: Boolean): SessionClosureReason = if (illnessOrInjury) {
        SessionClosureReason.ILLNESS_OR_INJURY
    } else {
        SessionClosureReason.REST_PRESCRIBED
    }

    /**
     * A `LEGACY_UNVERIFIED` completion may be repaired only on its own day, by
     * a run imported on that same day and after explicit confirmation
     * (ADR 0050 §2.4). Migrated history from older days stays read-only.
     */
    fun checkLegacyRepair(
        session: PlannedSession,
        activityDate: LocalDate,
        today: LocalDate,
        confirmed: Boolean,
    ): SessionCompletionDecision {
        if (session.status != SessionStatus.DONE ||
            session.completionEvidence != CompletionEvidence.LEGACY_UNVERIFIED
        ) {
            return SessionCompletionDecision.Blocked("Esta sessão não tem um registro legado para reparar.")
        }
        if (session.activityId != null || session.executionId != null) {
            return SessionCompletionDecision.Blocked("Esta sessão ainda tem um vínculo e não precisa de reparo.")
        }
        if (session.date.isAfter(today)) {
            return SessionCompletionDecision.Blocked("Não é possível reparar um treino que ainda não aconteceu.")
        }
        if (session.date != today) {
            return SessionCompletionDecision.Blocked(
                "O histórico migrado não é promovido. Só o treino de hoje pode ser reparado.",
            )
        }
        if (activityDate != session.date) {
            return SessionCompletionDecision.Blocked("Esta corrida pertence a outro dia.")
        }
        if (!confirmed) {
            return SessionCompletionDecision.Blocked(
                "Confirme que esta corrida é o treino do dia para reparar o registro.",
            )
        }
        return SessionCompletionDecision.Allowed()
    }
}
