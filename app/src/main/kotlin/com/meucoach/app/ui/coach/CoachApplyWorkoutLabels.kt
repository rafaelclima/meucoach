package com.meucoach.app.ui.coach

import com.meucoach.core.domain.briefing.SessionBriefing
import com.meucoach.core.domain.coach.CoachApplyReference
import com.meucoach.core.domain.coach.CoachSection
import com.meucoach.core.domain.prescription.HeartRateTarget
import com.meucoach.core.domain.prescription.PaceTarget
import com.meucoach.core.domain.prescription.PrescriptionTargets
import com.meucoach.core.domain.prescription.TargetKind
import com.meucoach.core.domain.prescription.WorkoutType
import com.meucoach.core.model.DataConfidence
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Copy e formatação do card determinístico de “como aplicar” (ADR 0081 §6).
 *
 * Todo valor vem do [SessionBriefing] persistido ou da referência executada; o
 * objeto nunca calcula alvo, nunca preenche ausência e nunca escreve número
 * que os fatos não produziram.
 */
internal object CoachApplyWorkoutLabels {
    private val PT_BR: Locale = Locale.forLanguageTag("pt-BR")
    private val DATE: DateTimeFormatter = DateTimeFormatter.ofPattern("EEEE, dd/MM", PT_BR)

    fun dateLabel(date: LocalDate): String =
        DATE.format(date).replaceFirstChar { if (it.isLowerCase()) it.titlecase(PT_BR) else it.toString() }

    fun summaryLine(briefing: SessionBriefing): String = buildList {
        add(briefing.title)
        briefing.durationMin?.let { add("$it min") }
    }.joinToString(" · ")

    fun targetRows(targets: PrescriptionTargets): List<Pair<String, String>> {
        val pace = targets.pace?.let { "Ritmo" to it.value() }
        val heartRate = targets.heartRate?.let { "FC-alvo" to it.value() }
        val distance = targets.distanceKm?.let { "Distância" to distanceValue(it) }
        val zone = targets.zone?.let { "Intensidade" to it }
        val rpe = targets.rpe?.let { "Esforço" to "$it/10" }
        val leading = when (targets.primary) {
            TargetKind.HEART_RATE -> listOfNotNull(heartRate, rpe, pace)
            TargetKind.PACE -> listOfNotNull(pace, heartRate, rpe)
            TargetKind.MIXED -> listOfNotNull(heartRate, rpe, pace)
            TargetKind.RPE -> listOfNotNull(rpe, pace, heartRate)
        }
        return leading + listOfNotNull(distance, zone)
    }

    fun primaryNote(targets: PrescriptionTargets): String = when (targets.primary) {
        TargetKind.HEART_RATE -> "Principal: FC e esforço; o ritmo é referência."

        TargetKind.PACE -> "Principal: ritmo do bloco; a FC confirma."

        TargetKind.MIXED -> "Principal: FC como teto; o esforço é o guia."

        TargetKind.RPE -> if (targets.pace != null) {
            "Principal: esforço percebido; o ritmo é referência."
        } else {
            "Principal: esforço percebido."
        }
    }

    fun referenceLine(reference: CoachApplyReference): String = buildList {
        add(weekdayShort(reference.date))
        if (reference.distanceKm > 0.0) add("${distanceValue(reference.distanceKm)}")
        add("${durationMinutes(reference.durationSec)} min")
        reference.averagePace?.let { add("pace médio ${it.format()}/km") }
        reference.averageHeartRate?.let { add("FC média $it bpm") }
        reference.rpe?.let { add("RPE $it") }
    }.joinToString(" · ")

    fun confidenceLine(confidence: DataConfidence): String = when (confidence) {
        DataConfidence.HIGH -> "Confiança: alta."
        DataConfidence.MEDIUM -> "Confiança: média."
        DataConfidence.LOW -> "Confiança: baixa."
    }

    fun deterministicSections(briefing: SessionBriefing): List<CoachSection> = listOf(
        CoachSection(
            heading = "Como executar",
            text = briefing.howToRun,
        ),
        CoachSection(
            heading = "O que observar",
            text = briefing.rationale,
        ),
        CoachSection(
            heading = "Se apertar",
            text = briefing.ifHard,
        ),
    )

    private fun PaceTarget.value(): String = "${fast.format()}–${slow.format()} /km"

    private fun HeartRateTarget.value(): String = maxBpm?.let { "$minBpm–$it bpm" } ?: "$minBpm+ bpm"

    private fun distanceValue(distanceKm: Double): String = "${String.format(PT_BR, "%.1f", distanceKm)} km"

    private fun durationMinutes(seconds: Int): Int = (seconds / 60.0).roundToInt().coerceAtLeast(1)

    private fun weekdayShort(date: LocalDate): String = when (date.dayOfWeek) {
        java.time.DayOfWeek.MONDAY -> "segunda"
        java.time.DayOfWeek.TUESDAY -> "terça"
        java.time.DayOfWeek.WEDNESDAY -> "quarta"
        java.time.DayOfWeek.THURSDAY -> "quinta"
        java.time.DayOfWeek.FRIDAY -> "sexta"
        java.time.DayOfWeek.SATURDAY -> "sábado"
        java.time.DayOfWeek.SUNDAY -> "domingo"
    }

    fun workoutKindLabel(type: WorkoutType): String = when (type) {
        WorkoutType.REST -> "Descanso"
        WorkoutType.EASY -> "Fácil"
        WorkoutType.LONG -> "Longão"
        WorkoutType.QUALITY -> "Treino forte"
    }
}
