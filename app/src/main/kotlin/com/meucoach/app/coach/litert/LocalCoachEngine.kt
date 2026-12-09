package com.meucoach.app.coach.litert

import kotlinx.coroutines.flow.Flow

/** One local generation request; prompt text never enters a log. */
data class LocalCoachRequest(
    val systemInstruction: String,
    val userPrompt: String,
    /** JSON Schema for constrained decoding; null keeps free-form text. */
    val jsonSchema: String?,
    val maxOutputTokens: Int,
)

/**
 * Boundary around LiteRT-LM so the Coach contract (prompt building, parsing,
 * fallback and serialization) is testable on the JVM without loading JNI.
 */
interface LocalCoachEngine {
    /** `gpu` or `cpu`, after the initialization fallback. */
    val backend: String

    fun generate(request: LocalCoachRequest): Flow<String>

    suspend fun warmUp()

    fun close()
}
