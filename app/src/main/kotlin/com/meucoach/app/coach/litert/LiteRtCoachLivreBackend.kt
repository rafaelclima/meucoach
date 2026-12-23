package com.meucoach.app.coach.litert

import android.util.Log
import com.google.ai.edge.litertlm.Contents
import com.google.ai.edge.litertlm.Conversation
import com.google.ai.edge.litertlm.ConversationConfig
import com.google.ai.edge.litertlm.ExperimentalApi
import com.google.ai.edge.litertlm.Message
import com.google.ai.edge.litertlm.ResponseFormat
import com.google.ai.edge.litertlm.SamplerConfig
import com.google.ai.edge.litertlm.ThinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext

/**
 * LiteRT-LM 0.20.1 backend of the persistent Coach Livre conversations
 * (CL-04a). It shares the singleton [LiteRtLocalEngine] with the legacy path:
 * same lazy engine creation, same GPU→CPU fallback and the same measured
 * default `EngineConfig.maxNumTokens` (CL-01 §5.4: 8192 is accepted but its
 * KV cost was never isolated, so it is not adopted here). No tool is ever
 * registered and `automaticToolCalling` stays false; the planner pass only
 * gets constrained decoding through its session schema.
 *
 * Nothing here logs prompts, generated text, arguments or tool results.
 */
@OptIn(ExperimentalApi::class)
class LiteRtCoachLivreBackend(private val engine: LiteRtLocalEngine) : CoachLivreBackend {

    override val modelId: String
        get() = engine.modelId

    override val backendName: String
        get() = engine.backend

    override suspend fun openSession(config: CoachLivreSessionConfig): CoachLivreSession {
        val active = try {
            engine.ensureEngine()
        } catch (typed: CoachLivreModelUnavailableException) {
            throw typed
        } catch (error: CancellationException) {
            throw error
        } catch (error: Throwable) {
            throw CoachLivreInferenceException(error)
        }
        val conversation = try {
            active.createConversation(
                ConversationConfig(
                    systemInstruction = Contents.of(config.systemInstruction),
                    initialMessages = config.initialMessages.map { turn ->
                        when (turn.role) {
                            CoachLivreTurnRole.USER -> Message.user(turn.text)
                            CoachLivreTurnRole.ASSISTANT -> Message.model(Contents.of(turn.text))
                        }
                    },
                    tools = emptyList(),
                    automaticToolCalling = false,
                    samplerConfig = SamplerConfig(
                        topK = 40,
                        topP = config.topP.toDouble(),
                        temperature = config.temperature,
                        seed = config.seed,
                    ),
                    maxOutputToken = config.maxOutputTokens,
                    // Thinking stays off, as in the legacy engine: the E2B GPU
                    // backend rejects its logit mask under constrained decoding.
                    thinkingConfig = ThinkingConfig(enableThinking = false),
                    enableResponseFormat = config.jsonSchema != null,
                ),
            )
        } catch (error: CancellationException) {
            throw error
        } catch (error: Throwable) {
            throw CoachLivreInferenceException(error)
        }
        return LiteRtCoachLivreSession(conversation, config.jsonSchema, engine)
    }

    override suspend fun warmUp() {
        engine.warmUp()
    }

    /** The shared engine stays owned by the legacy `LocalCoachEngine` lifecycle. */
    override fun close() = Unit
}

@OptIn(ExperimentalApi::class)
private class LiteRtCoachLivreSession(
    private val conversation: Conversation,
    private val jsonSchema: String?,
    private val engine: LiteRtLocalEngine,
) : CoachLivreSession {

    @Volatile
    private var closed = false

    override suspend fun complete(userPrompt: String): String = try {
        withContext(Dispatchers.IO) {
            val message = conversation.sendMessage(userPrompt, responseFormat = responseFormat())
            with(engine) { message.text() }.orEmpty()
        }
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: Throwable) {
        throw CoachLivreInferenceException(error)
    }

    override fun stream(userPrompt: String): Flow<String> = flow {
        try {
            conversation.sendMessageAsync(userPrompt, responseFormat = responseFormat()).collect { message ->
                val text = with(engine) { message.text() }
                if (!text.isNullOrEmpty()) emit(text)
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Throwable) {
            throw CoachLivreInferenceException(error)
        }
    }.flowOn(Dispatchers.IO)

    override fun cancel() {
        runCatching { conversation.cancelProcess() }
            .onFailure { Log.w(TAG, "coach livre cancel failed (${it.javaClass.simpleName})") }
    }

    override fun close() {
        if (closed) return
        closed = true
        runCatching {
            conversation.getBenchmarkInfo().toMetrics(conversation.getTokenCount())
        }.onSuccess { engine.recordMetrics(it) }
        runCatching { conversation.close() }
            .onFailure { Log.w(TAG, "coach livre conversation close failed (${it.javaClass.simpleName})") }
    }

    private fun responseFormat() = jsonSchema?.let(ResponseFormat::json)

    private companion object {
        const val TAG = "MeuCoachCoachLivre"
    }
}
