package com.meucoach.app.coach.litert

import com.meucoach.core.coach.contract.CoachAnalysisMode
import com.meucoach.core.coach.contract.CoachResponseSchemas
import com.meucoach.core.coach.contract.CoachSystemPrompts
import com.meucoach.core.data.coach.CoachKind
import com.meucoach.core.domain.coach.CoachAnswerMode
import com.meucoach.core.domain.coach.CoachFactPack
import com.meucoach.core.domain.coach.CoachFreeAnswerPrompt
import com.meucoach.core.domain.coach.CoachPrompt
import com.meucoach.core.domain.coach.CoachReviewPrompt
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

/**
 * Local transport payload built from the shared `core:coach-contract`
 * (ADR 0084 D10). The system instruction and JSON Schema are the same strings
 * the proxy contract uses; only the user payload is compacted (empty arrays
 * and nulls are omitted) to fit the on-device context.
 *
 * The model still receives every fact, its numbers and the motor context, and
 * `factsUsed` remains the gate: [CoachResponseValidator] is the only authority
 * after parsing.
 */
object CoachLocalPrompts {
    const val CHAT_MAX_OUTPUT_TOKENS = 512
    const val ANALYSIS_MAX_OUTPUT_TOKENS = 1_200

    fun explain(prompt: CoachPrompt, kind: CoachKind = CoachKind.EXPLAIN): LocalCoachRequest {
        val system = if (kind == CoachKind.REPLAN_SUGGEST) {
            CoachSystemPrompts.REPLAN
        } else {
            CoachSystemPrompts.explain(prompt.trainingStage == com.meucoach.core.model.TrainingStage.START_TO_RUN)
        }
        return LocalCoachRequest(
            systemInstruction = system,
            userPrompt = explainPayload(prompt).toString(),
            jsonSchema = CoachResponseSchemas.chat(),
            maxOutputTokens = CHAT_MAX_OUTPUT_TOKENS,
        )
    }

    fun review(prompt: CoachReviewPrompt): LocalCoachRequest = LocalCoachRequest(
        systemInstruction = CoachSystemPrompts.review(
            prompt.trainingStage == com.meucoach.core.model.TrainingStage.START_TO_RUN,
        ),
        userPrompt = reviewPayload(prompt).toString(),
        jsonSchema = CoachResponseSchemas.review(),
        maxOutputTokens = CHAT_MAX_OUTPUT_TOKENS,
    )

    fun freeAnswer(prompt: CoachFreeAnswerPrompt): LocalCoachRequest {
        val isChat = prompt.mode == CoachAnswerMode.CHAT
        val analysisMode = if (prompt.mode == CoachAnswerMode.APPLY) {
            CoachAnalysisMode.APPLY
        } else {
            CoachAnalysisMode.ANALYSIS
        }
        val system = if (isChat) {
            CoachSystemPrompts.freeAnswer(prompt.trainingStage == com.meucoach.core.model.TrainingStage.START_TO_RUN)
        } else if (prompt.mode == CoachAnswerMode.APPLY) {
            CoachSystemPrompts.applyWorkout(
                prompt.trainingStage == com.meucoach.core.model.TrainingStage.START_TO_RUN,
            ) +
                "\n\n" + CoachSystemPrompts.localAnalysisFormat(analysisMode)
        } else {
            CoachSystemPrompts.runAnalysis(prompt.trainingStage == com.meucoach.core.model.TrainingStage.START_TO_RUN) +
                "\n\n" + CoachSystemPrompts.localAnalysisFormat(analysisMode)
        }
        return LocalCoachRequest(
            systemInstruction = system,
            userPrompt = freeAnswerPayload(prompt).toString(),
            jsonSchema = if (isChat) {
                CoachResponseSchemas.chat()
            } else {
                CoachResponseSchemas.localAnalysis(
                    mode = analysisMode,
                    factIds = prompt.facts.map { it.id },
                )
            },
            maxOutputTokens = if (isChat) CHAT_MAX_OUTPUT_TOKENS else ANALYSIS_MAX_OUTPUT_TOKENS,
            repetitionPenalty = if (isChat) null else 1.1f,
            noRepeatNgramSize = if (isChat) null else 6,
            temperature = 0.0,
            // The L4 early stop cancelled the decoder after the root object;
            // on the S24U that occasionally surfaced as a native callback
            // error on the next conversation. Constrained decoding already
            // ends at the schema boundary, so let it finish naturally.
            stopWhenJsonComplete = false,
        )
    }

    private fun explainPayload(prompt: CoachPrompt): JSONObject = JSONObject()
        .put("engineVersion", prompt.engineVersion)
        .put("weeklyMinutes", prompt.weeklyMinutes)
        .put("executedMinutes", prompt.executedMinutes ?: JSONObject.NULL)
        .put("adherenceRatio", prompt.adherenceRatio ?: JSONObject.NULL)
        .put(
            "sessions",
            JSONArray().apply {
                prompt.sessions.forEach { session ->
                    put(
                        JSONObject()
                            .put("date", session.date)
                            .put("type", session.type)
                            .put("durationMin", session.durationMin ?: JSONObject.NULL)
                            .put("status", session.status),
                    )
                }
            },
        )
        .put("rationale", prompt.rationale)
        .put("ruleIds", JSONArray(prompt.ruleIds))
        .put("confidence", prompt.confidence)
        .put("trainingStage", prompt.trainingStage.name)
        .put("startToRunWeek", prompt.startToRunWeek ?: JSONObject.NULL)

    private fun reviewPayload(prompt: CoachReviewPrompt): JSONObject = JSONObject()
        .put("weekStart", prompt.weekStart)
        .put("weekEnd", prompt.weekEnd)
        .put("status", prompt.status)
        .put("adherence", prompt.adherence?.let(::adherenceJson) ?: JSONObject.NULL)
        .put("volume", prompt.volume?.let(::volumeJson) ?: JSONObject.NULL)
        .put("quality", prompt.quality?.let(::qualityJson) ?: JSONObject.NULL)
        .put("readiness", prompt.readiness?.let(::readinessJson) ?: JSONObject.NULL)
        .put("sleep", prompt.sleep?.let(::sleepJson) ?: JSONObject.NULL)
        .put("intensity", prompt.intensity?.let(::intensityJson) ?: JSONObject.NULL)
        .put("observations", JSONArray(prompt.observations))
        .put("ruleIds", JSONArray(prompt.ruleIds))
        .put("confidence", prompt.confidence)
        .put("trainingStage", prompt.trainingStage.name)
        .put("startToRunWeek", prompt.startToRunWeek ?: JSONObject.NULL)

    private fun freeAnswerPayload(prompt: CoachFreeAnswerPrompt): JSONObject {
        val payload = JSONObject()
            .put("intent", prompt.intent.name)
            .put("mode", prompt.mode.name)
            .put("question", prompt.question ?: "")
            .put("engineContext", prompt.engineContext)
            .put("trainingStage", prompt.trainingStage.name)
            .put("startToRunWeek", prompt.startToRunWeek ?: JSONObject.NULL)
        if (prompt.mode == CoachAnswerMode.CHAT) {
            prompt.dayOfWeek?.let { payload.put("dayOfWeek", it.name) }
            prompt.minutes?.let { payload.put("minutes", it) }
            payload
                .put("allowedMinutes", JSONArray(prompt.allowedMinutes.sorted()))
                .put("allowedPercents", JSONArray(prompt.allowedPercents.sorted()))
                .put("allowedDistancesKm", JSONArray(prompt.allowedDistancesKm.sorted()))
                .put("allowedCounts", JSONArray(prompt.allowedCounts.sorted()))
        }
        if (prompt.facts.isNotEmpty()) {
            payload.put(
                "facts",
                JSONArray().apply {
                    prompt.facts.forEach { fact -> put(fact.toJson()) }
                },
            )
        }
        if (prompt.mode != CoachAnswerMode.CHAT) {
            val paces = prompt.facts.flatMap { it.numbers.paces }.distinct().sorted()
            if (paces.isNotEmpty()) {
                payload.put("allowedPaces", JSONArray(paces.map(::formatPace)))
            }
        }
        if (prompt.recentTurns.isNotEmpty()) {
            payload.put(
                "recentTurns",
                JSONArray().apply {
                    prompt.recentTurns.forEach { turn ->
                        put(
                            JSONObject()
                                .put(
                                    "role",
                                    if (turn.speaker == com.meucoach.core.domain.coach.CoachRecentTurn.Speaker.YOU) {
                                        "you"
                                    } else {
                                        "coach"
                                    },
                                )
                                .put("text", turn.text),
                        )
                    }
                },
            )
        }
        return payload
    }

    /**
     * Compact pack for the local model: the text already carries every number,
     * so the redundant `numbers` arrays and source labels stay out. The full
     * pack (with the typed numbers) remains the validator's authority.
     */
    private fun CoachFactPack.toJson(): JSONObject = JSONObject()
        .put("id", id)
        .put("kind", kind.name)
        .put("text", text)

    /**
     * The model copies a pace far more reliably than it computes or rounds one;
     * the whitelist is built from the same typed facts the validator uses, so
     * it cannot introduce a value the fact gate would reject.
     */
    private fun formatPace(secondsPerKm: Int): String =
        String.format(Locale.US, "%d:%02d", secondsPerKm / 60, secondsPerKm % 60)

    private fun adherenceJson(adherence: com.meucoach.core.domain.coach.CoachReviewAdherence): JSONObject = JSONObject()
        .put("planned", adherence.planned)
        .put("done", adherence.done)
        .put("verified", adherence.verified)
        .put("manual", adherence.manual)
        .put("legacy", adherence.legacy)
        .put("skipped", adherence.skipped)
        .put("percent", adherence.percent ?: JSONObject.NULL)

    private fun volumeJson(volume: com.meucoach.core.domain.coach.CoachReviewVolume): JSONObject = JSONObject()
        .put("plannedMin", volume.plannedMin ?: JSONObject.NULL)
        .put("executedMin", volume.executedMin ?: JSONObject.NULL)
        .put("extraMin", volume.extraMin ?: JSONObject.NULL)
        .put("percentOfPlan", volume.percentOfPlan ?: JSONObject.NULL)

    private fun qualityJson(quality: com.meucoach.core.domain.coach.CoachReviewQuality): JSONObject = JSONObject()
        .put("planned", quality.planned)
        .put("kept", quality.kept)
        .put("downgraded", quality.downgraded)

    private fun readinessJson(readiness: com.meucoach.core.domain.coach.CoachReviewReadiness): JSONObject = JSONObject()
        .put("measuredDays", readiness.measuredDays)
        .put("averageScore", readiness.averageScore ?: JSONObject.NULL)
        .put("redDays", readiness.redDays)

    private fun sleepJson(sleep: com.meucoach.core.domain.coach.CoachReviewSleep): JSONObject = JSONObject()
        .put("measuredNights", sleep.measuredNights)
        .put("averageMinutes", sleep.averageMinutes ?: JSONObject.NULL)
        .put("shortNights", sleep.shortNights)

    private fun intensityJson(intensity: com.meucoach.core.domain.coach.CoachReviewIntensity): JSONObject = JSONObject()
        .put("easyPercent", intensity.easyPercent)
        .put("sessions", intensity.sessions)
}
