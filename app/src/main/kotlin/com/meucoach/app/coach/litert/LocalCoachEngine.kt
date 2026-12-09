package com.meucoach.app.coach.litert

import kotlinx.coroutines.flow.Flow

/** One local generation request; prompt text never enters a log. */
data class LocalCoachRequest(
    val systemInstruction: String,
    val userPrompt: String,
    /** JSON Schema for constrained decoding; null keeps free-form text. */
    val jsonSchema: String?,
    val maxOutputTokens: Int,
    /** Optional anti-loop sampling for the small model. */
    val repetitionPenalty: Float? = null,
    val noRepeatNgramSize: Int? = null,
    /** Greedy by default for reproducible local evaluation. */
    val temperature: Double = 0.0,
    /**
     * Stop as soon as the root JSON object closes. Structured analysis used to
     * run to the token cap emitting trailing whitespace after a complete
     * object; the validator decides whether the stopped object is usable.
     */
    val stopWhenJsonComplete: Boolean = false,
)

/**
 * Runtime numbers of the last generation, from `BenchmarkInfo`. They carry no
 * prompt or generated text, so they are safe to log and to report in an eval.
 */
data class LocalCoachMetrics(
    val timeToFirstTokenMs: Long,
    val prefillTokens: Int,
    val decodeTokens: Int,
    val prefillTokensPerSecond: Double,
    val decodeTokensPerSecond: Double,
    val contextTokens: Int,
    val maxContextTokens: Int,
)

/**
 * Boundary around LiteRT-LM so the Coach contract (prompt building, parsing,
 * fallback and serialization) is testable on the JVM without loading JNI.
 */
interface LocalCoachEngine {
    /** Installed model id, for transport logs (never a path or payload). */
    val modelId: String
        get() = "unknown"

    /** `gpu` or `cpu`, after the initialization fallback. */
    val backend: String

    /** Metrics of the last completed generation; null before the first one. */
    val lastMetrics: LocalCoachMetrics?
        get() = null

    fun generate(request: LocalCoachRequest): Flow<String>

    suspend fun warmUp()

    fun close()
}
