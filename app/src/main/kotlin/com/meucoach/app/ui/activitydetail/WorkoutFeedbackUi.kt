package com.meucoach.app.ui.activitydetail

import com.meucoach.core.domain.feedback.ComparisonPlan
import com.meucoach.core.domain.feedback.ComparisonTarget
import com.meucoach.core.domain.feedback.ComparisonVerdict
import com.meucoach.core.domain.feedback.NotGradedReason
import com.meucoach.core.domain.feedback.SessionComparison
import com.meucoach.core.domain.feedback.WorkoutFeedback
import com.meucoach.core.domain.prescription.TargetKind
import com.meucoach.core.domain.prescription.WorkoutType
import com.meucoach.core.model.DataConfidence

/**
 * Presentation copy of the adherence grade (ADR 0111). Pure formatting of the
 * domain [WorkoutFeedback] over the existing planned × executed
 * [SessionComparison]: numbers only come from that comparison (through
 * [comparisonRows]), absence becomes a confidence caption, never a negative
 * bullet. The overline is fixed by the card ("ADERÊNCIA AO PLANO").
 */
internal data class WorkoutFeedbackUi(
    val stars: Int?,
    val bandLabel: String,
    val headline: String,
    val positives: List<String>,
    val attention: String?,
    val confidence: DataConfidence,
    val confidenceNote: String?,
    val workoutTypeLabel: String,
    /** Carried for the card icon; null when no plan type is known. */
    val workoutType: WorkoutType?,
    val isTreadmill: Boolean,
    val showStarsCard: Boolean,
)

private const val MAX_POSITIVES = 3

internal fun workoutFeedbackUi(
    feedback: WorkoutFeedback,
    comparison: SessionComparison? = null,
    isTreadmill: Boolean = false,
    workoutType: WorkoutType? = null,
): WorkoutFeedbackUi {
    val type = workoutType ?: comparison?.plan?.type
    val paceSuppressed = comparison.paceSuppressedOnTreadmill()
    val treadmill = isTreadmill || paceSuppressed
    val confidenceNote = confidenceNote(comparison, paceSuppressed)
    val stars = feedback.stars?.value
    return when {
        feedback.notGradedReason == NotGradedReason.FREE_RUN_NO_TARGET ->
            WorkoutFeedbackUi(
                stars = null,
                bandLabel = "",
                headline = "",
                positives = emptyList(),
                attention = null,
                confidence = feedback.confidence,
                confidenceNote = null,
                workoutTypeLabel = type.workoutTypeLabel(),
                workoutType = type,
                isTreadmill = treadmill,
                showStarsCard = false,
            )

        feedback.notGradedReason == NotGradedReason.NOT_A_COMPLETED_SESSION ->
            WorkoutFeedbackUi(
                stars = null,
                bandLabel = "",
                headline = "",
                positives = emptyList(),
                attention = null,
                confidence = feedback.confidence,
                confidenceNote = confidenceNote,
                workoutTypeLabel = type.workoutTypeLabel(),
                workoutType = type,
                isTreadmill = treadmill,
                showStarsCard = false,
            )

        feedback.notGradedReason == NotGradedReason.MANUAL_EVIDENCE_V1 ->
            WorkoutFeedbackUi(
                stars = null,
                bandLabel = "",
                headline = "Registrado sem corrida vinculada.",
                positives = manualPositives(comparison),
                attention = null,
                confidence = feedback.confidence,
                confidenceNote = confidenceNote,
                workoutTypeLabel = type.workoutTypeLabel(),
                workoutType = type,
                isTreadmill = treadmill,
                showStarsCard = true,
            )

        feedback.notGradedReason == NotGradedReason.INSUFFICIENT_DIMENSIONS ->
            WorkoutFeedbackUi(
                stars = null,
                bandLabel = "",
                headline = "Não deu para comparar com o plano desta vez.",
                positives = emptyList(),
                attention = null,
                confidence = feedback.confidence,
                confidenceNote = confidenceNote ?: "Sem dados suficientes para comparar com o plano.",
                workoutTypeLabel = type.workoutTypeLabel(),
                workoutType = type,
                isTreadmill = treadmill,
                showStarsCard = true,
            )

        else -> {
            val band = bandFor(stars)
            WorkoutFeedbackUi(
                stars = stars,
                bandLabel = band.first,
                headline = band.second,
                positives = positives(comparison, type),
                attention = attention(comparison, type),
                confidence = feedback.confidence,
                confidenceNote = confidenceNote,
                workoutTypeLabel = type.workoutTypeLabel(),
                workoutType = type,
                isTreadmill = treadmill,
                showStarsCard = true,
            )
        }
    }
}

private fun bandFor(stars: Int?): Pair<String, String> = when (stars) {
    5 -> "Dentro do planejado" to "Foto do plano, do começo ao fim."
    4 -> "Quase tudo dentro do planejado" to "Quase tudo como o plano pediu."
    3 -> "Boa parte do planejado entregue" to "Muito do que foi pedido apareceu."
    2 -> "Parte do planejado entregue" to "Você foi — e isso conta."
    1 -> "Pouco do planejado entregue" to "Valeu ter ido."
    else -> "" to ""
}

/** Same short labels the briefing sheet already uses for each planned type. */
private fun WorkoutType?.workoutTypeLabel(): String = when (this) {
    WorkoutType.EASY -> "Fácil"
    WorkoutType.LONG -> "Longão"
    WorkoutType.QUALITY -> "Treino forte"
    WorkoutType.REST -> "Começo"
    null -> "Treino"
}

/**
 * Belt pace under an effort-led prescription is deliberately not compared
 * (ADR 0085, mirrored in the domain ceilings): a pace target exists, an actual
 * pace exists, yet there is no verdict. Missing pace data (no actual pace)
 * stays an unmeasured target instead.
 */
private fun SessionComparison?.paceSuppressedOnTreadmill(): Boolean {
    val plan = this?.plan ?: return false
    return plan.targets.primary == TargetKind.RPE &&
        plan.targets.pace != null &&
        paceVerdict == null &&
        actualAveragePace != null
}

private fun confidenceNote(comparison: SessionComparison?, paceSuppressed: Boolean): String? {
    val parts = buildList {
        if (paceSuppressed) {
            add("Ritmo da esteira não foi comparado ao plano.")
        }
        val unmeasured = comparison?.unmeasuredTargets.orEmpty()
            .filterNot { paceSuppressed && it == ComparisonTarget.PACE }
        if (unmeasured.isNotEmpty()) {
            add("Sem dados para ${joinTargetLabels(unmeasured)} — a leitura considerou só o que foi medido.")
        }
    }
    return parts.takeIf { it.isNotEmpty() }?.joinToString(" ")
}

private fun ComparisonTarget.label(): String = when (this) {
    ComparisonTarget.DURATION -> "duração"
    ComparisonTarget.DISTANCE -> "distância"
    ComparisonTarget.PACE -> "ritmo"
    ComparisonTarget.HEART_RATE -> "FC média"
    ComparisonTarget.RPE -> "esforço"
}

private fun joinTargetLabels(targets: List<ComparisonTarget>): String {
    val labels = targets.map { it.label() }
    return when (labels.size) {
        0 -> ""
        1 -> labels.single()
        2 -> "${labels[0]} e ${labels[1]}"
        else -> labels.dropLast(1).joinToString(", ") + " e " + labels.last()
    }
}

/** Bullets only for metrics within the plan, with unit and both numbers. */
private fun positives(comparison: SessionComparison?, type: WorkoutType?): List<String> {
    if (comparison == null || comparison.plan == null) return emptyList()
    val rows = comparisonRows(comparison)
    val within = rows.filter { row ->
        when (row.label) {
            "Duração" -> comparison.durationVerdict == ComparisonVerdict.WITHIN
            "Distância" -> comparison.distanceVerdict == ComparisonVerdict.WITHIN
            "Ritmo" -> comparison.paceVerdict == ComparisonVerdict.WITHIN
            "FC média" -> comparison.heartRateVerdict == ComparisonVerdict.WITHIN
            "Esforço" -> comparison.rpeVerdict == ComparisonVerdict.WITHIN
            else -> false
        }
    }.map { "${it.label}: ${it.actual} de ${it.planned} planejados." }
    // Mirrors the comparison reading: running faster than the band in a strong
    // workout is the effort the plan asked for; in an easy/long workout it is
    // the single point of attention below, never a positive.
    val qualityPaceAbove = if (
        type == WorkoutType.QUALITY && comparison.paceVerdict == ComparisonVerdict.ABOVE
    ) {
        rows.firstOrNull { it.label == "Ritmo" }?.let {
            "Ritmo mais forte que a faixa do treino: ${it.actual} contra ${it.planned} planejados."
        }
    } else {
        null
    }
    return (within + listOfNotNull(qualityPaceAbove)).take(MAX_POSITIVES)
}

/** Manual evidence has no grade: only what was actually recorded is shown. */
private fun manualPositives(comparison: SessionComparison?): List<String> {
    if (comparison == null) return emptyList()
    val rows = comparisonRows(comparison).associateBy { it.label }
    return buildList {
        rows["Duração"]?.let { add("Duração registrada: ${it.actual}.") }
        comparison.actualRpe?.let { add("Esforço registrado: $it/10.") }
    }
}

/**
 * At most one relevant deviation, primary target first, stated with context
 * and never as punishment. Direction only, like [comparisonNotes].
 */
private fun attention(comparison: SessionComparison?, type: WorkoutType?): String? {
    val plan = comparison?.plan ?: return null
    val rows = comparisonRows(comparison).associateBy { it.label }
    val primaryText = when (plan.targets.primary) {
        TargetKind.PACE -> comparison.paceDeviation(rows, type)
        TargetKind.HEART_RATE, TargetKind.MIXED -> comparison.heartRateDeviation(rows)
        TargetKind.RPE -> comparison.rpeDeviation(plan)
    }
    return listOfNotNull(
        primaryText,
        comparison.durationDeviation(rows),
        comparison.distanceDeviation(rows),
        comparison.paceDeviation(rows, type),
        comparison.heartRateDeviation(rows),
        comparison.rpeDeviation(plan),
    ).firstOrNull()
}

private fun SessionComparison.paceDeviation(rows: Map<String, ComparisonRowUi>, type: WorkoutType?): String? {
    val row = rows["Ritmo"] ?: return null
    return when (paceVerdict) {
        ComparisonVerdict.ABOVE -> if (type == WorkoutType.QUALITY) {
            null
        } else {
            "Ritmo mais rápido que a faixa do plano: ${row.actual} contra ${row.planned}. " +
                "Num treino leve, segurar o ritmo mantém o resto dentro do pedido."
        }

        ComparisonVerdict.BELOW -> "Ritmo abaixo da faixa do plano: ${row.actual} contra ${row.planned}."

        else -> null
    }
}

private fun SessionComparison.heartRateDeviation(rows: Map<String, ComparisonRowUi>): String? {
    val row = rows["FC média"] ?: return null
    return when (heartRateVerdict) {
        ComparisonVerdict.ABOVE -> "FC média acima da faixa do plano: ${row.actual} contra ${row.planned}."
        ComparisonVerdict.BELOW -> "FC média abaixo da faixa do plano: ${row.actual} contra ${row.planned}."
        else -> null
    }
}

private fun SessionComparison.rpeDeviation(plan: ComparisonPlan): String? {
    val planned = plan.targets.rpe?.let { "$it/10" } ?: return null
    val actual = actualRpe ?: return null
    return when (rpeVerdict) {
        ComparisonVerdict.ABOVE -> "Esforço percebido acima do previsto: $actual/10 contra $planned."
        ComparisonVerdict.BELOW -> "Esforço percebido abaixo do previsto: $actual/10 contra $planned."
        else -> null
    }
}

private fun SessionComparison.durationDeviation(rows: Map<String, ComparisonRowUi>): String? {
    val row = rows["Duração"] ?: return null
    return when (durationVerdict) {
        ComparisonVerdict.ABOVE -> "Duração acima do planejado: ${row.actual} de ${row.planned}."
        ComparisonVerdict.BELOW -> "Duração abaixo do planejado: ${row.actual} de ${row.planned}."
        else -> null
    }
}

private fun SessionComparison.distanceDeviation(rows: Map<String, ComparisonRowUi>): String? {
    val row = rows["Distância"] ?: return null
    return when (distanceVerdict) {
        ComparisonVerdict.ABOVE -> "Distância acima do planejado: ${row.actual} de ${row.planned}."
        ComparisonVerdict.BELOW -> "Distância abaixo do planejado: ${row.actual} de ${row.planned}."
        else -> null
    }
}
