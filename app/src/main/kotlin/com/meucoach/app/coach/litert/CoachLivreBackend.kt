package com.meucoach.app.coach.litert

import kotlinx.coroutines.flow.Flow
import java.io.IOException

/** Role of one seeded turn in a persistent Coach Livre conversation. */
enum class CoachLivreTurnRole {
    USER,
    ASSISTANT,
}

/** One seeded turn; summary turns are seeded as USER with an explicit label. */
data class CoachLivreTurn(val role: CoachLivreTurnRole, val text: String) {
    init {
        require(text.isNotBlank()) { "Seeded turn text must not be blank" }
    }
}

/**
 * Configuration of one persistent LiteRT conversation (CL-04a). Tool calling
 * stays off structurally: no tools are registered and automatic tool calling
 * is disabled in the real backend, so the speaker can never emit tool calls.
 * [jsonSchema] is the constrained-decoding schema of the planner pass; the
 * speaker session always carries `null` (free pt-BR text).
 */
data class CoachLivreSessionConfig(
    val systemInstruction: String,
    val initialMessages: List<CoachLivreTurn> = emptyList(),
    val jsonSchema: String? = null,
    val maxOutputTokens: Int,
    /** Conversation sampling of the CL-01 spike (0.6/topP 0.95; planner uses 0.0). */
    val temperature: Double,
    val topP: Float = 0.95f,
    val seed: Int = 42,
) {
    init {
        require(systemInstruction.isNotBlank()) { "Session system instruction must not be blank" }
        require(maxOutputTokens > 0) { "Session max output tokens must be positive" }
        require(temperature >= 0.0) { "Session temperature must not be negative" }
    }
}

/**
 * One persistent local conversation. Implementations keep a single live
 * LiteRT `Conversation` per session: the planner rounds of one answer reuse
 * its KV instead of rebuilding per round (CL-01 §5.3), and the planner cuts
 * context only at session creation, never mid-conversation.
 */
interface CoachLivreSession {
    /** Synchronous pass (the planner); returns the complete generated text. */
    suspend fun complete(userPrompt: String): String

    /** Streaming pass (the speaker); emits generated text chunks. */
    fun stream(userPrompt: String): Flow<String>

    /** Cooperative stop of the current generation (`Conversation.cancelProcess`). */
    fun cancel()

    /** Releases the underlying conversation; safe to call more than once. */
    fun close()
}

/** Factory of persistent Coach Livre sessions over the installed model. */
interface CoachLivreBackend {
    /** Installed model id for structural logs; never a path or payload. */
    val modelId: String
        get() = "unknown"

    /** `gpu` or `cpu`, after the initialization fallback. */
    val backendName: String
        get() = "cpu"

    suspend fun openSession(config: CoachLivreSessionConfig): CoachLivreSession

    suspend fun warmUp()

    fun close()
}

/** No model is installed; the caller surfaces the typed unavailable state. */
class CoachLivreModelUnavailableException(cause: Throwable? = null) : IOException("coach model not installed", cause)

/** Native/local inference failure; never carries prompt or generated text. */
class CoachLivreInferenceException(cause: Throwable? = null) : IOException("coach local inference failure", cause)
