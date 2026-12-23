package com.meucoach.core.domain.coach

import com.meucoach.core.model.TrainingStage
import java.time.DayOfWeek

/**
 * Intent carried by the legacy proxy payload ([CoachFreeAnswerPrompt]).
 * Kept with the DTO until the D-05 soak slice removes the proxy path; the
 * Coach Livre never builds intents.
 */
enum class FreeInputIntent {
    ASK_WEEK,
    ASK_SESSION,
    ASK_HOW_TO_RUN,
    ASK_REVIEW,
    ASK_PROGRESS,
    ANALYZE_LAST_RUN,
    ASK_COACHING,
    REPORT_DONE,
    REQUEST_ADJUST,
    ASK_CAPABILITIES,
    ASK_CLARIFY,
    OUT_OF_SCOPE,
    SMALL_TALK,
    ACK,
}

/**
 * One conversational turn of today sent as chat context (Fase 2b, ADR 0074).
 *
 * Only the sanitized text travels: `YOU` is the parser-capped question,
 * `COACH` is the validated answer (title + body, capped). No name, GPS or
 * exact timestamps; never from another day.
 */
data class CoachRecentTurn(val speaker: Speaker, val text: String) {
    enum class Speaker { YOU, COACH }

    init {
        require(text.isNotBlank()) { "recent turn text must not be blank" }
        require(text.length <= MAX_CHARS) { "recent turn text must fit $MAX_CHARS chars" }
    }

    companion object {
        /** Legacy proxy-payload cap, kept with the DTO until the D-05 soak slice. */
        const val MAX_CHARS = 500

        /** Maps a persisted thread turn to prompt context; non-conversational turns return null. */
        fun fromTurn(turn: ChatTurn): CoachRecentTurn? = when (turn) {
            is ChatTurn.You -> {
                val clean = turn.body.trim().take(MAX_CHARS)
                if (clean.isBlank()) null else CoachRecentTurn(Speaker.YOU, clean)
            }

            is ChatTurn.Coach -> {
                if (turn.origin != ChatTurn.Origin.ANSWER) {
                    null
                } else {
                    val joined = listOf(turn.title, turn.body)
                        .map { it.trim() }
                        .filter { it.isNotBlank() }
                        .joinToString(" ").take(MAX_CHARS)
                        .trim()
                    if (joined.isBlank()) null else CoachRecentTurn(Speaker.COACH, joined)
                }
            }
        }
    }
}

/**
 * Payload the app sends to the `free-answer` proxy kind (ADR 0056/0063).
 *
 * It carries the parser intent with validated slots, the sanitized question
 * the athlete typed and the numbers the motor already decided, so the answer
 * can only cite those. [engineContext] is deterministic engine copy
 * (headline/rationale/facts), never anything the athlete typed. The question
 * is sent only after the local safety gate and only with opt-in; the app never
 * adds name, GPS or exact timestamps (the typed question may contain whatever
 * the athlete wrote).
 *
 * [recentTurns] is the chat context of today (Fase 2b, consent v3): at most
 * the last 4 conversational turns of the current day, sanitized and capped,
 * oldest first. It never crosses days and never carries name, GPS or exact
 * timestamps.
 *
 * [mode] selects the answer contract (ADR 0078/0081). [CHAT] keeps the legacy
 * bubbles and allow-lists; [ANALYSIS] and [APPLY] require at least one [facts]
 * pack and let [engineContext] carry only the short question/instruction,
 * because the packs are the source of every personal number.
 */
data class CoachFreeAnswerPrompt(
    val inputsHash: String,
    val locale: String = "pt-BR",
    val intent: FreeInputIntent,
    val dayOfWeek: DayOfWeek? = null,
    val minutes: Int? = null,
    val allowedMinutes: Set<Int>,
    val allowedPercents: Set<Int>,
    val allowedDistancesKm: Set<Double>,
    /** Bare numbers (counts, days, weeks) the answer may cite. */
    val allowedCounts: Set<Int> = emptySet(),
    /** Sanitized typed question; closed to `null` only for legacy callers. */
    val question: String? = null,
    val engineContext: String,
    val recentTurns: List<CoachRecentTurn> = emptyList(),
    val mode: CoachAnswerMode = CoachAnswerMode.CHAT,
    val facts: List<CoachFactPack> = emptyList(),
    /** Stage context (ADR 0087); standard keeps the existing prompt contract. */
    val trainingStage: TrainingStage = TrainingStage.STANDARD,
    val startToRunWeek: Int? = null,
) {
    init {
        require(inputsHash.isNotBlank()) { "inputsHash must not be blank" }
        require(engineContext.isNotBlank()) { "engineContext must not be blank" }
        require(intent != FreeInputIntent.ASK_COACHING || !question.isNullOrBlank()) {
            "An open answer requires the sanitized question"
        }
        require(recentTurns.size <= ChatTurns.MAX_RECENT_TURNS) {
            "recentTurns must hold at most ${ChatTurns.MAX_RECENT_TURNS} turns"
        }
        require(mode == CoachAnswerMode.CHAT || facts.isNotEmpty()) {
            "A structured answer requires at least one fact pack"
        }
        require(startToRunWeek == null || trainingStage == TrainingStage.START_TO_RUN) {
            "A Start week requires the START_TO_RUN stage"
        }
        require(startToRunWeek == null || startToRunWeek in 1..12) {
            "Start week must be between 1 and 12"
        }
    }
}
