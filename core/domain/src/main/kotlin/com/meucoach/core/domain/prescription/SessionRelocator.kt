package com.meucoach.core.domain.prescription

import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

/**
 * Pure move of one session inside the same week (R-PLAN-13).
 *
 * The move preserves the exact training: type, title, duration, targets,
 * quality kind, plan decision and structure travel with the session. The dose
 * never changes; the origin day becomes rest (no row) and the destination
 * receives the same minutes.
 *
 * When the destination already has a planned session, the contents are swapped
 * so both trainings keep their exact duration on the new dates. The caller
 * ([PlanReplanner][com.meucoach.core.domain.replan.PlanReplanner]) owns the
 * week-level validation (spacing, volume ceiling, race/recovery) and the
 * availability fit; this object only rewrites the content.
 */
object SessionRelocator {
    sealed interface RelocateResult {
        data class Applied(val sessions: List<PlannedSession>) : RelocateResult
        data class Rejected(val reason: String) : RelocateResult
    }

    fun relocate(current: WeeklyPlan, fromDate: LocalDate, toDate: LocalDate): RelocateResult {
        validateRelocate(current, fromDate, toDate)?.let { reason ->
            return RelocateResult.Rejected(reason)
        }
        val origin = requireNotNull(current.sessions.firstOrNull { it.date == fromDate }) {
            "Origin validated before relocation"
        }
        val destination = current.sessions.firstOrNull { it.date == toDate }
        return if (destination == null || destination.type == WorkoutType.REST) {
            moveToEmpty(current, origin, toDate)
        } else {
            swapContents(current, origin, destination)
        }
    }

    private fun validateRelocate(current: WeeklyPlan, fromDate: LocalDate, toDate: LocalDate): String? {
        val weekStart = current.weekStart
        val weekEnd = weekStart.plusDays(6)
        val origin = current.sessions.firstOrNull { it.date == fromDate }
        val destination = current.sessions.firstOrNull { it.date == toDate }
        return when {
            fromDate == toDate -> "Escolha outro dia."

            fromDate !in weekStart..weekEnd || toDate !in weekStart..weekEnd ->
                "Só é possível mover dentro da mesma semana."

            origin == null -> "Treino de origem não encontrado nesta semana."

            origin.status != SessionStatus.PLANNED -> "Só é possível mover treinos planejados."

            origin.type == WorkoutType.REST -> "Dia de descanso não entra na mudança."

            origin.durationMin == null -> "Treino sem duração não pode ser movido."

            destination != null && destination.status != SessionStatus.PLANNED ->
                "O dia de destino já foi concluído ou encerrado."

            else -> null
        }
    }

    private fun moveToEmpty(current: WeeklyPlan, origin: PlannedSession, toDate: LocalDate): RelocateResult {
        val moved = origin.copy(
            date = toDate,
            rationale = moveNote(origin.date, toDate) + origin.rationale,
            ruleIds = (origin.ruleIds + MOVE_RULE_ID).distinct(),
        )
        // A REST destination is replaced by the moved session, never kept
        // alongside it. The origin day becomes rest (no row).
        val sessions = current.sessions.filterNot { it.date == origin.date || it.date == toDate } + moved
        return RelocateResult.Applied(sessions.sortedBy { it.date })
    }

    private fun swapContents(
        current: WeeklyPlan,
        origin: PlannedSession,
        destination: PlannedSession,
    ): RelocateResult {
        val originContent = origin.content()
        val destinationContent = destination.content()
        val newOrigin = origin.copy(content = destinationContent).copy(
            rationale = moveNote(destination.date, origin.date) + destination.rationale,
            ruleIds = (destination.ruleIds + MOVE_RULE_ID).distinct(),
        )
        val newDestination = destination.copy(content = originContent).copy(
            rationale = moveNote(origin.date, destination.date) + origin.rationale,
            ruleIds = (origin.ruleIds + MOVE_RULE_ID).distinct(),
        )
        val sessions = current.sessions.map { session ->
            when (session.date) {
                origin.date -> newOrigin
                destination.date -> newDestination
                else -> session
            }
        }
        return RelocateResult.Applied(sessions.sortedBy { it.date })
    }

    private fun moveNote(from: LocalDate, to: LocalDate): String =
        "Movido de ${dayName(from)} para ${dayName(to)} com o mesmo tempo. "

    private fun dayName(date: LocalDate): String {
        val locale = Locale.forLanguageTag("pt-BR")
        return date.dayOfWeek.getDisplayName(TextStyle.FULL, locale).lowercase(locale)
    }

    const val MOVE_RULE_ID = "R-PLAN-13"
}

private data class RelocatedSessionContent(
    val type: WorkoutType,
    val title: String,
    val durationMin: Int?,
    val rationale: String,
    val ruleIds: List<String>,
    val evidenceIds: List<String>,
    val targets: PrescriptionTargets,
    val qualityKind: QualityKind?,
    val planDecision: PlanDecision?,
    val structure: WorkoutStructure?,
)

private fun PlannedSession.content(): RelocatedSessionContent = RelocatedSessionContent(
    type = type,
    title = title,
    durationMin = durationMin,
    rationale = rationale,
    ruleIds = ruleIds,
    evidenceIds = evidenceIds,
    targets = targets,
    qualityKind = qualityKind,
    planDecision = planDecision,
    structure = structure,
)

private fun PlannedSession.copy(content: RelocatedSessionContent): PlannedSession = copy(
    type = content.type,
    title = content.title,
    durationMin = content.durationMin,
    rationale = content.rationale,
    ruleIds = content.ruleIds,
    evidenceIds = content.evidenceIds,
    targets = content.targets,
    qualityKind = content.qualityKind,
    planDecision = content.planDecision,
    structure = content.structure,
)
