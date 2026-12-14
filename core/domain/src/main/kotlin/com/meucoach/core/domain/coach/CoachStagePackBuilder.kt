package com.meucoach.core.domain.coach

import com.meucoach.core.domain.prescription.StartToRunLadder

/**
 * Read-only stage fact handed to the structured Coach answers (ADR 0078/0087).
 *
 * The text carries only training context: no triage answers, health data or
 * athlete name. Numbers printed here are added to [CoachFactNumbers] so a
 * model narrative may echo them without inventing a new figure.
 */
object CoachStagePackBuilder {
    fun build(stage: CoachStageContext): CoachFactPack? {
        if (!stage.isStartToRun) return null
        val week = stage.startToRunWeek ?: 1
        val text = "FASE: Começo · semana $week de ${StartToRunLadder.WEEKS}. " +
            "Caminhada-corrida, 3 vezes por semana, 15–35 min, em esforço que permita conversar " +
            "em frases completas. Sem treino forte, longão, acelerações/strides, pace ou FC " +
            "prescritos; a calibração de ${CALIBRATION_MIN} min só entra depois da formatura. " +
            "A escada avança por sessões concluídas (repete se menos de ${ADHERENCE_NEEDED} de " +
            "${SESSIONS_PER_WEEK}). Formatura: ${GRADUATION_RUN_MIN} min contínuos conversáveis " +
            "ou ${StartToRunLadder.WEEKS} semanas."
        return CoachFactPack(
            id = "stage:start:$week",
            kind = CoachFactKind.TRAINING_STAGE,
            text = text,
            numbers = CoachFactNumbers.fromText(text).let { extracted ->
                extracted.copy(
                    minutes = extracted.minutes + setOf(15, 25, CALIBRATION_MIN, 35),
                    counts = extracted.counts + setOf(ADHERENCE_NEEDED, SESSIONS_PER_WEEK, StartToRunLadder.WEEKS),
                )
            },
            sensitivity = CoachFactSensitivity.TRAINING,
            sourceLabel = "Começo",
        )
    }

    /** Numbers the stage fact authorizes, for sources that aggregate allow-lists. */
    fun allowedNumbers(stage: CoachStageContext): CoachFactNumbers = build(stage)?.numbers ?: CoachFactNumbers()

    private const val SESSIONS_PER_WEEK = 3
    private const val ADHERENCE_NEEDED = 2
    private const val GRADUATION_RUN_MIN = 25
    private const val CALIBRATION_MIN = 30
}
