package com.meucoach.app.ui.coach

import com.meucoach.app.coach.CoachNextContext
import com.meucoach.core.domain.coach.CoachNextSubject
import com.meucoach.core.domain.prescription.PrescriptionAdjustment
import com.meucoach.core.domain.prescription.SessionStatus
import com.meucoach.core.domain.prescription.WorkoutType

/**
 * Deterministic opening of the Coach day (PRD_COACH_CHAT v4).
 *
 * The first paint is local: greeting with the athlete's name, the check-in
 * state and today's state (training, rest, race or done). The plan itself is
 * carried by the compact attachment next to the bubbles; this object never
 * repeats title/duration and never invents a number. The AI is only called
 * when the athlete asks for something.
 */
object CoachOpeningLabels {
    fun greeting(hour: Int, name: String? = null): String {
        val hello = when (hour) {
            in 5..11 -> "Bom dia"
            in 12..17 -> "Boa tarde"
            else -> "Boa noite"
        }
        val clean = name?.trim()?.takeIf { it.isNotEmpty() }
        return if (clean == null) "$hello!" else "$hello, $clean."
    }

    fun opening(context: CoachNextContext, hour: Int): String {
        val hello = greeting(hour, context.athleteName)
        val raceToday = (context.subject as? CoachNextSubject.Race)?.event?.targetDate == context.today
        val raceTomorrow = (context.subject as? CoachNextSubject.Race)?.event?.targetDate == context.today.plusDays(1)
        val session = context.todaySession
        val dayPrescription = context.todayPrescription ?: context.prescription.takeIf { context.isToday }
        val prescribedRest = dayPrescription?.adjustment == PrescriptionAdjustment.REST ||
            dayPrescription?.prescribedType == WorkoutType.REST
        return when {
            raceToday -> "$hello Hoje é dia de prova. Boa prova!"

            !context.hasProfile || !context.hasPlan -> "$hello Vamos montar seu plano?"

            session?.status == SessionStatus.DONE || session?.status == SessionStatus.CLOSED ->
                "$hello Treino de hoje concluído. Boa."

            session == null || session.type == WorkoutType.REST || prescribedRest -> if (raceTomorrow) {
                "$hello Hoje é descanso. Amanhã é dia de prova — dorme bem."
            } else {
                "$hello Hoje é descanso. Sem treino — dorme bem que conta."
            }

            context.hasCheckIn -> "$hello Check-in feito. Bora ver o treino de hoje?"

            else ->
                "$hello Falta seu check-in de hoje. Ele ajuda a ajustar o treino; " +
                    "sem ele, o treino forte pode ficar mais leve."
        }
    }
}
