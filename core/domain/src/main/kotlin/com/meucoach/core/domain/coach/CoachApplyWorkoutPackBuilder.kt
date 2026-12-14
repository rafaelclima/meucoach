package com.meucoach.core.domain.coach

import com.meucoach.core.domain.briefing.SessionBriefing
import com.meucoach.core.domain.prescription.HeartRateTarget
import com.meucoach.core.domain.prescription.WorkoutType
import com.meucoach.core.model.DataConfidence
import com.meucoach.core.model.Pace
import java.time.DayOfWeek
import java.time.LocalDate
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Last run of the same workout type used as a reference for today's session.
 *
 * The source chooses it; the pack builder only prints it when the type matches
 * the prescription. It is executed data (what the athlete did), never a target
 * invented for the current day.
 */
data class CoachApplyReference(
    val date: LocalDate,
    val workoutType: WorkoutType,
    val distanceKm: Double,
    val durationSec: Int,
    val averagePace: Pace? = null,
    val averageHeartRate: Int? = null,
    val rpe: Int? = null,
) {
    init {
        require(distanceKm.isFinite() && distanceKm >= 0.0) { "Distance must be finite and non-negative" }
        require(durationSec > 0) { "Duration must be positive" }
        require(averageHeartRate == null || averageHeartRate in 30..250) { "Heart rate out of range" }
        require(rpe == null || rpe in 1..10) { "RPE must be between 1 and 10" }
    }
}

/**
 * Pure builder of the `DAILY_PRESCRIPTION` fact pack (ADR 0081 §2).
 *
 * It copies the persisted briefing, never recalculates a target and never adds
 * a block. Every number printed in the text is added to [CoachFactNumbers]; the
 * text uses weekday labels and carries no name, GPS, raw file or exact date.
 */
object CoachApplyWorkoutPackBuilder {
    fun build(
        briefing: SessionBriefing,
        reference: CoachApplyReference? = null,
        stage: CoachStageContext = CoachStageContext.STANDARD,
    ): CoachFactPack {
        val usableReference = reference?.takeIf {
            !briefing.isRest && !stage.isStartToRun && it.workoutType == briefing.workoutType
        }
        val text = facts(briefing, usableReference, stage)
        val stageSuffix = if (stage.isStartToRun) ":start:${stage.startToRunWeek ?: 1}" else ""
        return CoachFactPack(
            id = "prescription:${briefing.date}:${briefing.engineVersion}$stageSuffix",
            kind = CoachFactKind.DAILY_PRESCRIPTION,
            text = text,
            numbers = numbers(briefing, usableReference, text) + CoachStagePackBuilder.allowedNumbers(stage),
            sensitivity = CoachFactSensitivity.TRAINING,
            sourceLabel = sourceLabel(briefing),
        )
    }

    private fun facts(briefing: SessionBriefing, reference: CoachApplyReference?, stage: CoachStageContext): String =
        buildString {
            if (stage.isStartToRun) appendLine(stage.promptLine())
            append(
                "BRIEFING DO DIA: ${weekdayLong(briefing.date.dayOfWeek)} · " +
                    "${kindLabel(briefing.workoutType, stage)}",
            )
            briefing.durationMin?.let { append(" · $it min") }
            appendLine(".")
            appendLine("PRESCRIÇÃO: ${briefing.title}.")
            if (briefing.isRest) {
                appendLine("SEM TREINO: o descanso é a prescrição do dia; não reponha a sessão.")
            } else {
                appendTargets(briefing)
                appendStructure(briefing)
            }
            appendLine("COMO EXECUTAR: ${briefing.howToRun}")
            appendLine("SE APERTAR: ${briefing.ifHard}")
            appendLine("MOTIVO DO DIA: ${briefing.rationale}")
            appendLine("CONFIANÇA: ${confidenceLabel(briefing.confidence)}.")
            if (reference != null) appendReference(reference)
            append("DADOS AUSENTES: ${missingLine(briefing, reference, stage)}.")
        }.trimEnd()

    private fun StringBuilder.appendTargets(briefing: SessionBriefing) {
        val targets = briefing.targets
        val parts = buildList {
            targets.pace?.let { add("ritmo entre ${it.fast.format()} e ${it.slow.format()} por km") }
            targets.heartRate?.let { add(heartRateLine(it)) }
            targets.distanceKm?.let { add("distância ${distance(it)} km") }
            targets.rpe?.let { add("esforço percebido $it/10") }
        }
        if (parts.isEmpty()) {
            appendLine("ALVOS: sem alvo numérico; use o esforço percebido.")
        } else {
            appendLine("ALVOS: ${parts.joinToString(" · ")}.")
        }
    }

    private fun StringBuilder.appendStructure(briefing: SessionBriefing) {
        if (briefing.steps.isEmpty()) {
            appendLine("ESTRUTURA: sem blocos; sessão contínua.")
            return
        }
        appendLine("ESTRUTURA (executar nesta ordem):")
        briefing.steps.forEach { step -> appendLine("- $step") }
    }

    private fun StringBuilder.appendReference(reference: CoachApplyReference) {
        append("REFERÊNCIA (ÚLTIMA CORRIDA DO MESMO TIPO): ${weekdayShort(reference.date.dayOfWeek)}")
        if (reference.distanceKm > 0.0) append(" · ${distance(reference.distanceKm)} km")
        append(" · ${durationMinutes(reference.durationSec)} min")
        reference.averagePace?.let { append(" · pace médio ${it.format()}/km") }
        reference.averageHeartRate?.let { append(" · FC média $it bpm") }
        reference.rpe?.let { append(" · RPE $it") }
        appendLine(".")
    }

    private fun numbers(briefing: SessionBriefing, reference: CoachApplyReference?, text: String): CoachFactNumbers {
        val extracted = CoachFactNumbers.fromText(text)
        val targets = briefing.targets
        return CoachFactNumbers(
            minutes = extracted.minutes + listOfNotNull(
                briefing.durationMin,
                reference?.let { durationMinutes(it.durationSec) },
            ),
            percents = extracted.percents,
            distancesKm = extracted.distancesKm + listOfNotNull(
                targets.distanceKm,
                reference?.distanceKm?.takeIf { it > 0.0 },
            ),
            counts = extracted.counts + listOfNotNull(
                targets.rpe,
                reference?.rpe,
            ),
            decimals = extracted.decimals,
            paces = extracted.paces + listOfNotNull(
                targets.pace?.fast?.secondsPerKm,
                targets.pace?.slow?.secondsPerKm,
                reference?.averagePace?.secondsPerKm,
            ),
            heartRates = extracted.heartRates + listOfNotNull(
                targets.heartRate?.minBpm,
                targets.heartRate?.maxBpm,
                reference?.averageHeartRate,
            ),
        )
    }

    private fun missingLine(
        briefing: SessionBriefing,
        reference: CoachApplyReference?,
        stage: CoachStageContext,
    ): String {
        val missing = buildList {
            if (briefing.isRest) add("sem treino hoje")
            if (!briefing.isRest && briefing.targets.isEmpty) add("sem alvo numérico")
            if (!briefing.isRest && briefing.steps.isEmpty()) add("sem estrutura")
            if (!briefing.isRest && briefing.durationMin == null) add("sem duração")
            if (!briefing.isRest && !stage.isStartToRun && reference == null) {
                add("sem referência recente do mesmo tipo")
            }
            if (!briefing.isRest && stage.isStartToRun) {
                add("sem pace/FC no Começo; use tempo e esforço")
            }
        }
        return missing.ifEmpty { listOf("nenhum dos fatos cobertos") }.joinToString("; ")
    }

    private fun sourceLabel(briefing: SessionBriefing): String {
        val kind = if (briefing.isRest) "Descanso" else "Treino"
        return "$kind de ${weekdayShort(briefing.date.dayOfWeek)}"
    }

    private fun heartRateLine(target: HeartRateTarget): String = target.maxBpm?.let { max ->
        "FC ${target.minBpm}–$max bpm"
    } ?: "FC a partir de ${target.minBpm} bpm"

    private fun durationMinutes(seconds: Int): Int = (seconds / 60.0).roundToInt().coerceAtLeast(1)

    private fun distance(km: Double): String = String.format(PT_BR, "%.1f", km)

    private fun kindLabel(type: WorkoutType, stage: CoachStageContext): String = when (type) {
        WorkoutType.REST -> "descanso"
        WorkoutType.EASY -> if (stage.isStartToRun) "caminhada-corrida" else "fácil"
        WorkoutType.LONG -> "longo"
        WorkoutType.QUALITY -> "forte"
    }

    private fun confidenceLabel(confidence: DataConfidence): String = when (confidence) {
        DataConfidence.HIGH -> "alta"
        DataConfidence.MEDIUM -> "média"
        DataConfidence.LOW -> "baixa"
    }

    private fun weekdayLong(day: DayOfWeek): String = when (day) {
        DayOfWeek.MONDAY -> "segunda-feira"
        DayOfWeek.TUESDAY -> "terça-feira"
        DayOfWeek.WEDNESDAY -> "quarta-feira"
        DayOfWeek.THURSDAY -> "quinta-feira"
        DayOfWeek.FRIDAY -> "sexta-feira"
        DayOfWeek.SATURDAY -> "sábado"
        DayOfWeek.SUNDAY -> "domingo"
    }

    private fun weekdayShort(day: DayOfWeek): String = when (day) {
        DayOfWeek.MONDAY -> "segunda"
        DayOfWeek.TUESDAY -> "terça"
        DayOfWeek.WEDNESDAY -> "quarta"
        DayOfWeek.THURSDAY -> "quinta"
        DayOfWeek.FRIDAY -> "sexta"
        DayOfWeek.SATURDAY -> "sábado"
        DayOfWeek.SUNDAY -> "domingo"
    }

    private val PT_BR: Locale = Locale.forLanguageTag("pt-BR")
}
