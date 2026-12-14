package com.meucoach.core.domain.coach

import com.meucoach.core.domain.prescription.PlannedSession
import com.meucoach.core.domain.prescription.WeeklyPlan
import com.meucoach.core.model.TrainingStage
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

data class CoachSessionSummary(val date: String, val type: String, val durationMin: Int?, val status: String)

data class CoachPrompt(
    val engineVersion: String,
    val inputsHash: String,
    val locale: String,
    val weeklyMinutes: Int,
    val executedMinutes: Int?,
    val adherenceRatio: Double?,
    val sessions: List<CoachSessionSummary>,
    val rationale: String,
    val ruleIds: List<String>,
    val confidence: String,
    /** Stage context (ADR 0087); standard keeps the existing prompt cache. */
    val trainingStage: TrainingStage = TrainingStage.STANDARD,
    val startToRunWeek: Int? = null,
)

object CoachPromptBuilder {
    private val dateFormat: DateTimeFormatter = DateTimeFormatter.ISO_LOCAL_DATE

    fun build(
        plan: WeeklyPlan,
        inputsHash: String,
        executedMinutes: Int? = null,
        adherenceRatio: Double? = null,
        locale: String = "pt-BR",
        stage: CoachStageContext = CoachStageContext.STANDARD,
    ): CoachPrompt {
        require(inputsHash.isNotBlank()) { "inputsHash must not be blank" }
        val stagedInputsHash = if (stage.isStartToRun) {
            "$inputsHash|stage=start:${stage.startToRunWeek ?: 1}"
        } else {
            inputsHash
        }
        return CoachPrompt(
            engineVersion = plan.engineVersion,
            inputsHash = stagedInputsHash,
            locale = locale,
            weeklyMinutes = plan.weeklyMinutes,
            executedMinutes = executedMinutes,
            adherenceRatio = adherenceRatio,
            sessions = plan.sessions.map { it.toSummary() },
            rationale = plan.rationale,
            ruleIds = plan.ruleIds,
            confidence = plan.confidence.name,
            trainingStage = stage.stage,
            startToRunWeek = stage.startToRunWeek,
        )
    }

    /**
     * Counts the explain narrative may quote: total sessions, per-type and
     * per-status counts, plus every number printed in the rationale the model
     * was asked to rewrite. Without the rationale numbers, the model echoes
     * "2 semanas" or "127 min" from its own context and the validator rejects
     * an honest answer (DeepSeek is especially literal).
     */
    fun allowedCounts(prompt: CoachPrompt): Set<Int> = buildSet {
        add(prompt.sessions.size)
        prompt.sessions.groupingBy { it.type }.eachCount().values.forEach(::add)
        prompt.sessions.groupingBy { it.status }.eachCount().values.forEach(::add)
        addAll(rationaleNumbers(prompt.rationale).counts)
        addAll(stageNumbers(prompt).counts)
    }

    /** Minutes the narrative may quote, including every minute in the rationale. */
    fun allowedMinutes(prompt: CoachPrompt): Set<Int> = buildSet {
        addAll(prompt.sessions.mapNotNull { it.durationMin })
        add(prompt.weeklyMinutes)
        prompt.executedMinutes?.let(::add)
        addAll(rationaleNumbers(prompt.rationale).minutes)
        addAll(stageNumbers(prompt).minutes)
    }

    /** Share the explain narrative may quote, only when the prompt carries it. */
    fun allowedPercents(prompt: CoachPrompt): Set<Int> = buildSet {
        prompt.adherenceRatio?.let { ratio -> add((ratio * 100).roundToInt()) }
        addAll(rationaleNumbers(prompt.rationale).percents)
    }

    private fun stageNumbers(prompt: CoachPrompt): CoachFactNumbers = CoachStagePackBuilder.allowedNumbers(
        CoachStageContext(prompt.trainingStage, prompt.startToRunWeek),
    )

    private data class RationaleNumbers(
        val minutes: Set<Int> = emptySet(),
        val percents: Set<Int> = emptySet(),
        val counts: Set<Int> = emptySet(),
    )

    private fun rationaleNumbers(text: String): RationaleNumbers = RationaleNumbers(
        minutes = CoachNumberPatterns.minutes.findAll(text)
            .mapNotNull { it.groupValues[1].toIntOrNull() }
            .toSet(),
        percents = CoachNumberPatterns.percent.findAll(text)
            .mapNotNull { it.groupValues[1].toIntOrNull() }
            .toSet(),
        counts = CoachNumberPatterns.bareNumber.findAll(text)
            .mapNotNull { match ->
                val raw = match.value.replace(',', '.')
                raw.toDoubleOrNull()?.takeIf { it == it.toInt().toDouble() }?.toInt()
            }
            .toSet(),
    )

    private fun PlannedSession.toSummary(): CoachSessionSummary = CoachSessionSummary(
        date = date.format(dateFormat),
        type = type.name,
        durationMin = durationMin,
        status = status.name,
    )
}
