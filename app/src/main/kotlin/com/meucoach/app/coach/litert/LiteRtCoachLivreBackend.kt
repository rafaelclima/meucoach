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

    // Engine creation and conversation creation are blocking native calls;
    // keep them off the collector dispatcher (view-model Main) so the first
    // question does not freeze the UI while the GPU delegate initializes.
    override suspend fun openSession(config: CoachLivreSessionConfig): CoachLivreSession = withContext(Dispatchers.IO) {
        val active = try {
            engine.ensureEngine()
        } catch (typed: CoachLivreModelUnavailableException) {
            throw typed
        } catch (error: CancellationException) {
            throw error
        } catch (error: Throwable) {
            logLivreFailure("open-ensure", error)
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
            logLivreFailure("open-create", error)
            throw CoachLivreInferenceException(error)
        }
        LiteRtCoachLivreSession(conversation, config.jsonSchema, engine)
    }

    override suspend fun warmUp() {
        engine.warmUp()
    }

    /** The shared engine stays owned by the legacy `LocalCoachEngine` lifecycle. */
    override fun close() = Unit
}

/**
 * Structural diagnostic for native failures: stage + cause class chain only
 * (never message, prompt, schema or generated text), so an on-device failure
 * can be attributed to ensure/create/send without logging any payload.
 */
private fun logLivreFailure(stage: String, error: Throwable) {
    val chain = generateSequence(error) { it.cause }
        .take(3)
        .joinToString(">") { it.javaClass.simpleName }
    Log.w("MeuCoachCoachLivre", "livre stage=$stage cause=$chain")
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
        logLivreFailure("complete-send", error)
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
            logLivreFailure("stream-send", error)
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
        // Stage markers around the two native calls: on device the benchmark
        // call takes ~6-8 s per session while conversation.close() is
        // instant; keeping the stages attributed guides future hang reports.
        val planner = jsonSchema != null
        Log.i(TAG, "livre close-begin bench planner=$planner")
        runCatching {
            conversation.getBenchmarkInfo().toMetrics(conversation.getTokenCount())
        }.onSuccess { engine.recordMetrics(it) }
        Log.i(TAG, "livre close-end bench planner=$planner")
        Log.i(TAG, "livre close-begin native planner=$planner")
        runCatching { conversation.close() }
            .onFailure { Log.w(TAG, "coach livre conversation close failed (${it.javaClass.simpleName})") }
        Log.i(TAG, "livre close-end native planner=$planner")
    }

    private fun responseFormat() = jsonSchema?.let(ResponseFormat::json)

    private companion object {
        const val TAG = "MeuCoachCoachLivre"
    }
}
