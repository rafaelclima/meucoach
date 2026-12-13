package com.meucoach.core.domain.replan

import com.meucoach.core.domain.prescription.PlannedSession
import com.meucoach.core.domain.prescription.QualityKind
import com.meucoach.core.domain.prescription.SessionStatus
import com.meucoach.core.domain.prescription.WorkoutType
import com.meucoach.core.domain.readiness.ReadinessFlag
import com.meucoach.core.model.ReadinessLevel
import java.time.DayOfWeek

/**
 * Validation of the exact-duration session move (R-PLAN-13).
 *
 * The destination must hold the same minutes: inside the routine the
 * persisted availability must fit; outside the routine the user confirms the
 * same minutes for this week only. Combining a move with another intent is
 * rejected so one explicit request stays auditable.
 *
 * Since ADR 0086 the destination may be today. The origin is still strictly
 * future, today must not be a trainable planned day (a rest row is replaced),
 * and the day gate (illness/red readiness) plus race/recovery still apply.
 */
internal object SessionMoveValidator {
    fun failure(input: ReplanInput, availability: Map<DayOfWeek, Int>): String? {
        val move = input.intent.sessionMove ?: return null
        return datesFailure(input, move)
            ?: originFailure(input, move)
            ?: todaySafetyFailure(input, move)
            ?: destinationFitFailure(input, move, availability)
            ?: phaseFailure(input, move)
    }

    private fun datesFailure(input: ReplanInput, move: SessionMove): String? {
        val weekStart = input.currentPlan.weekStart
        val weekEnd = weekStart.plusDays(6)
        return when {
            input.intent.temporaryAvailability.isNotEmpty() ||
                input.intent.dayPreferences != null ||
                input.intent.requestedMissedDate != null ->
                "Combine um ajuste por vez: primeiro o treino de dia, depois o outro ajuste."

            move.fromDate !in weekStart..weekEnd || move.toDate !in weekStart..weekEnd ->
                "Só é possível mover dentro da mesma semana."

            !move.fromDate.isAfter(input.today) || move.toDate.isBefore(input.today) ->
                "Só é possível mover treinos futuros para hoje ou para outro dia futuro desta semana."

            else -> null
        }
    }

    /**
     * Anticipating a session to today cannot bypass the day gate. The daily
     * prescription may still downgrade or rest the moved session; this check
     * blocks only the cases where the app would create an unfinishable plan.
     */
    private fun todaySafetyFailure(input: ReplanInput, move: SessionMove): String? {
        if (move.toDate != input.today) return null
        return when {
            input.readiness.level == ReadinessLevel.RED ->
                "Hoje a prontidão pede descanso; o treino não pode ser antecipado."

            ReadinessFlag.ILLNESS_OR_INJURY in input.readiness.flags ->
                "Hoje o check-in indica doença ou lesão; o treino não pode ser antecipado."

            else -> null
        }
    }

    private fun originFailure(input: ReplanInput, move: SessionMove): String? {
        val origin = input.currentPlan.sessions.firstOrNull { it.date == move.fromDate }
        val raceDates = input.eventDates + listOfNotNull(input.race?.targetDate)
        return when {
            origin == null -> "Treino de origem não encontrado nesta semana."

            origin.status != SessionStatus.PLANNED ->
                "Só é possível mover treinos planejados."

            origin.type == WorkoutType.REST -> "Dia de descanso não entra na mudança."

            origin.durationMin == null -> "Treino sem duração não pode ser movido."

            move.fromDate in raceDates || move.toDate in raceDates -> "Dia de prova não entra na troca de treinos."

            else -> null
        }
    }

    private fun destinationFitFailure(
        input: ReplanInput,
        move: SessionMove,
        availability: Map<DayOfWeek, Int>,
    ): String? = availabilityFitFailure(input, move, availability)
        ?: swapFitFailure(input, move, availability)

    private fun availabilityFitFailure(
        input: ReplanInput,
        move: SessionMove,
        availability: Map<DayOfWeek, Int>,
    ): String? {
        val origin = input.currentPlan.sessions.firstOrNull { it.date == move.fromDate }
            ?: return "Treino de origem não encontrado nesta semana."
        val duration = origin.durationMin
            ?: return "Treino sem duração não pode ser movido."
        val destination = input.currentPlan.sessions.firstOrNull { it.date == move.toDate }
        val destAvailable = availability[move.toDate.dayOfWeek]
        return when {
            destination != null && destination.status != SessionStatus.PLANNED ->
                "O dia de destino já foi concluído ou encerrado."

            // ADR 0086 v1: a trainable session already planned for today is not
            // silently replaced. The existing "Trocar" flow inverts both days.
            move.toDate == input.today && destination != null && destination.type != WorkoutType.REST ->
                "Hoje já tem um treino planejado. Use o Trocar para inverter os dois dias."

            destAvailable != null && destAvailable < duration ->
                "Esse dia tem $destAvailable min; o treino precisa dos mesmos $duration min com o mesmo tempo."

            destAvailable != null && move.targetMinutes != null && move.targetMinutes != duration ->
                "O treino mantém os mesmos $duration min; não é preciso informar outro tempo."

            destAvailable == null && (move.targetMinutes == null || move.targetMinutes != duration) ->
                "Fora da rotina, confirme os mesmos $duration min para treinar nesse dia."

            else -> null
        }
    }

    private fun swapFitFailure(input: ReplanInput, move: SessionMove, availability: Map<DayOfWeek, Int>): String? {
        val destination = input.currentPlan.sessions.firstOrNull { it.date == move.toDate }
            ?: return null
        if (destination.type == WorkoutType.REST) return null
        val destDuration = destination.durationMin
            ?: return "Treino sem duração não pode ser movido."
        val originAvailable = availability[move.fromDate.dayOfWeek]
            ?: return "A origem saiu da disponibilidade atual; revise sua semana."
        return when {
            destDuration > originAvailable -> "A troca não cabe no dia de origem com o mesmo tempo."
            else -> null
        }
    }

    private fun phaseFailure(input: ReplanInput, move: SessionMove): String? {
        val origin = input.currentPlan.sessions.firstOrNull { it.date == move.fromDate }
            ?: return "Treino de origem não encontrado nesta semana."
        val duration = origin.durationMin
            ?: return "Treino sem duração não pode ser movido."
        return when {
            origin.type == WorkoutType.QUALITY && move.toDate.dayOfWeek == DayOfWeek.MONDAY &&
                previousSundayLong(input) != null ->
                "Segunda não recebe treino forte após o longão de domingo."

            origin.type == WorkoutType.QUALITY && input.race?.allowsQuality(move.toDate) == false &&
                origin.qualityKind != QualityKind.STRIDES_ONLY ->
                "Sem treino forte na semana da prova nem dentro do corte conservador."

            origin.type == WorkoutType.LONG && input.race != null &&
                !move.toDate.isBefore(input.race.targetDate.minusDays(1)) ->
                "Longão não entra na véspera nem no dia da prova."

            input.recovery != null && input.recovery.blocks(origin.type, move.toDate, duration) ->
                "Recuperação após a prova: sem treino forte, longão ou sessão acima do teto."

            else -> null
        }
    }

    private fun previousSundayLong(input: ReplanInput): PlannedSession? {
        val sunday = input.currentPlan.weekStart.minusDays(1)
        val candidates = listOfNotNull(input.previousWeek) + input.recentWeeks
        return candidates
            .flatMap { it.sessions }
            .firstOrNull { it.date == sunday && it.type == WorkoutType.LONG }
    }
}
