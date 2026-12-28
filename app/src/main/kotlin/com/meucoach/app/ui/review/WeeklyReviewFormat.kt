package com.meucoach.app.ui.review

import com.meucoach.core.domain.review.WeeklyAdherence
import com.meucoach.core.domain.review.WeeklyQuality
import com.meucoach.core.domain.review.WeeklyReadiness
import com.meucoach.core.domain.review.WeeklyReview
import com.meucoach.core.domain.review.WeeklyReviewObservation
import com.meucoach.core.domain.review.WeeklyReviewObservationKind
import com.meucoach.core.domain.review.WeeklySleep
import com.meucoach.core.domain.review.WeeklyVolume
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Copy of the weekly review. The domain returns structure, numbers and IDs; this
 * formatter turns them into short, descriptive pt-BR text without judgements,
 * streaks or technical IDs on the common surface (FR-011 / ADR 0034).
 */
internal object WeeklyReviewFormat {
    private val PT_BR = Locale.forLanguageTag("pt-BR")
    private val DAY_FORMAT = DateTimeFormatter.ofPattern("dd/MM")

    fun dateRange(review: WeeklyReview): String =
        "Semana de ${review.weekStart.format(DAY_FORMAT)} a ${review.weekEnd.format(DAY_FORMAT)}"

    /** Interval of the week shown below the reviewed one, without changing its meaning. */
    fun weekRange(weekStart: LocalDate): String =
        "${weekStart.format(DAY_FORMAT)}–${weekStart.plusDays(6).format(DAY_FORMAT)}"

    fun adherenceHeadline(adherence: WeeklyAdherence): String =
        "${adherence.done} de ${adherence.planned} sessões concluídas"

    fun adherencePercent(adherence: WeeklyAdherence): String? =
        adherence.completionRatio?.let { String.format(PT_BR, "%.0f%%", it * 100) }

    fun adherenceDetail(adherence: WeeklyAdherence): String {
        val parts = buildList {
            add("${adherence.verified} confirmadas por corrida")
            if (adherence.manual > 0) add("${adherence.manual} sem registro")
            if (adherence.legacy > 0) {
                add("${adherence.legacy} ${plural(adherence.legacy, "não verificada", "não verificadas")}")
            }
            if (adherence.skipped > 0) add("${adherence.skipped} ${plural(adherence.skipped, "pulada", "puladas")}")
        }
        return parts.joinToString(" · ")
    }

    fun volume(value: Int?): String = value?.let(::minutes) ?: "—"

    fun volumePercent(volume: WeeklyVolume): String = volume.percentOfPlan?.let { "$it%" } ?: "—"

    /**
     * Quality opportunities versus day decisions (FR-401/FR-408, ADR 0044/0050):
     * "1 planejado, 1 mantida" or "1 planejado, 1 ajustado para fácil (motivo)". Only the
     * stored reason appears; nothing is invented.
     */
    fun qualityLine(quality: WeeklyQuality): String {
        val planned = "Treino forte: ${quality.planned} ${plural(quality.planned, "planejado", "planejados")}"
        val kept = if (quality.kept == 0) {
            null
        } else {
            "${quality.kept} ${plural(quality.kept, "mantida", "mantidas")}"
        }
        val downgraded = if (quality.downgraded == 0) {
            null
        } else {
            "${quality.downgraded} ${plural(quality.downgraded, "ajustado", "ajustados")} para fácil " +
                "(${quality.firstDowngradeDetail})"
        }
        return listOfNotNull(planned, kept, downgraded).joinToString(", ")
    }

    /**
     * Extra training credit (ADR 0050 §2.2): the executed volume already counts
     * runs without a planned session; the review says so out loud. Null when
     * there is nothing extra to credit.
     */
    fun volumeExtra(extraMin: Int?): String? {
        if (extraMin == null || extraMin <= 0) return null
        return "Inclui ${minutes(extraMin)} de treino fora do plano — contou para o volume."
    }

    /**
     * Accepted low-impact walks (ADR 0092): named separately, outside the run
     * volume above. Null when the week had no accepted walk.
     */
    fun volumeLowImpact(lowImpactMin: Int?): String? {
        if (lowImpactMin == null || lowImpactMin <= 0) return null
        return "Inclui ${minutes(lowImpactMin)} de caminhada de baixo impacto — fora do volume de corrida."
    }

    fun readinessValue(readiness: WeeklyReadiness): String = readiness.averageScore?.toString() ?: "—"

    fun readinessHint(readiness: WeeklyReadiness): String = "${readiness.measuredDays} de 7 dias"

    fun sleepValue(sleep: WeeklySleep): String = sleep.averageMinutes?.let(::minutes) ?: "—"

    fun sleepHint(sleep: WeeklySleep): String = if (sleep.shortNights == 0) {
        "${sleep.measuredNights} noites"
    } else {
        "${sleep.measuredNights} noites · ${sleep.shortNights} " +
            plural(sleep.shortNights, "curta", "curtas")
    }

    /** Minutes as `45 min`, `2h` or `7h31`, without inventing a duration. */
    fun minutes(value: Int): String {
        val hours = value / 60
        val rest = value % 60
        return when {
            hours == 0 -> "$rest min"
            rest == 0 -> "${hours}h"
            else -> "${hours}h${rest.toString().padStart(2, '0')}"
        }
    }

    fun observationText(review: WeeklyReview, observation: WeeklyReviewObservation): String = when (observation.kind) {
        WeeklyReviewObservationKind.ILLNESS_SIGNAL ->
            "Um check-in registrou doença ou lesão. O app não inicia recuperação automática; " +
                "procure avaliação se o sinal persistir."

        WeeklyReviewObservationKind.SHORT_SLEEP -> review.sleep?.let { sleep ->
            "Sono curto em ${sleep.shortNights} " +
                plural(sleep.shortNights, "noite", "noites") +
                ", abaixo de 6h30. " +
                "A recomendação é não aumentar o volume até o sono normalizar."
        } ?: "Sono curto, abaixo de 6h30. A recomendação é não aumentar o volume até o sono normalizar."

        WeeklyReviewObservationKind.LOW_READINESS -> review.readiness?.let { readiness ->
            "Prontidão baixa em ${readiness.redDays} " +
                plural(readiness.redDays, "dia", "dias") +
                ". A semana pediu mais recuperação."
        } ?: "Prontidão baixa. A semana pediu mais recuperação."

        WeeklyReviewObservationKind.ADHERENCE_PARTIAL -> review.adherence?.let { adherence ->
            "${adherence.done} de ${adherence.planned} sessões planejadas foram concluídas."
        } ?: "Parte das sessões planejadas foi concluída."

        WeeklyReviewObservationKind.ADHERENCE_NONE -> review.adherence?.takeIf { it.planned > 0 }?.let { adherence ->
            if (adherence.planned == 1) {
                "A única sessão planejada não foi concluída."
            } else {
                "Nenhuma das ${adherence.planned} sessões planejadas foi concluída."
            }
        } ?: "Nenhuma das sessões planejadas foi concluída."

        WeeklyReviewObservationKind.VOLUME_BELOW_PLAN -> review.volume?.percentOfPlan?.let { percent ->
            "O volume ficou ${100 - percent}% abaixo do planejado."
        } ?: "O volume ficou abaixo do planejado."

        WeeklyReviewObservationKind.VOLUME_ABOVE_PLAN -> review.volume?.percentOfPlan?.let { percent ->
            "O volume ficou ${percent - 100}% acima do planejado."
        } ?: "O volume ficou acima do planejado."

        WeeklyReviewObservationKind.INTENSITY_ABOVE_EASY_TARGET -> review.intensity?.let { intensity ->
            val percent = String.format(PT_BR, "%.0f", intensity.easyPercent())
            "O tempo fácil ficou em $percent% do total, abaixo dos 80%."
        } ?: "O tempo fácil ficou abaixo dos 80% do total."

        // The domain only emits NO_ALERTS when adherence, recovery and
        // intensity all have coverage and nothing crossed its thresholds.
        WeeklyReviewObservationKind.NO_ALERTS ->
            "Nenhum alerta de recuperação, adesão ou intensidade nesta semana."
    }

    fun emptyDescription(): String = "Semana sem plano ou registro. Sem relógio, o tempo, as " +
        "sessões concluídas, o maior tempo contínuo e o esforço já contam; ritmo e FC só aparecem " +
        "quando houver uma fonte."

    private fun plural(count: Int, singular: String, plural: String): String = if (count == 1) singular else plural
}
