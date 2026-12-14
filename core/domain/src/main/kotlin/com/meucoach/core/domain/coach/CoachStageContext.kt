package com.meucoach.core.domain.coach

import com.meucoach.core.domain.prescription.StartToRunLadder
import com.meucoach.core.domain.prescription.StartToRunState
import com.meucoach.core.model.TrainingStage

/**
 * Stage context the Coach is allowed to know (ADR 0087, Coach Começo).
 *
 * It carries only training facts: the stage, the Start week and whether the
 * athlete graduated. The triage answers, health checks and free text never
 * enter this context. [startToRunWeek] is non-null only while [stage] is
 * [TrainingStage.START_TO_RUN].
 */
data class CoachStageContext(
    val stage: TrainingStage = TrainingStage.STANDARD,
    val startToRunWeek: Int? = null,
    val graduated: Boolean = false,
) {
    init {
        require(startToRunWeek == null || stage == TrainingStage.START_TO_RUN) {
            "A Start week requires the START_TO_RUN stage"
        }
        require(startToRunWeek == null || startToRunWeek in 1..StartToRunLadder.WEEKS) {
            "Start week must be between 1 and ${StartToRunLadder.WEEKS}"
        }
    }

    val isStartToRun: Boolean get() = stage == TrainingStage.START_TO_RUN

    /** One-line stage description used in prompts and fact packs; empty for standard. */
    fun promptLine(): String = if (!isStartToRun) {
        ""
    } else {
        "FASE ATUAL: Começo · semana ${startToRunWeek ?: 1} de ${StartToRunLadder.WEEKS}. " +
            "Este é um plano de caminhada-corrida: 3 sessões por semana, 15–35 min, " +
            "esforço que permita conversar em frases completas. Não há treino forte, longão, " +
            "acelerações/strides, pace ou FC prescritos; a calibração de 30 min só vem depois " +
            "da formatura. A escada avança por sessões concluídas (repete a semana se menos " +
            "de 2 de 3) e a formatura acontece com 25 min contínuos conversáveis ou 12 semanas."
    }

    companion object {
        val STANDARD = CoachStageContext()

        fun from(state: StartToRunState): CoachStageContext = CoachStageContext(
            stage = state.stage,
            startToRunWeek = state.week.takeIf { state.isActive },
            graduated = state.graduated,
        )
    }
}
