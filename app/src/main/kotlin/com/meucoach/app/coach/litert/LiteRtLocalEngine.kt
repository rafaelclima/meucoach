package com.meucoach.app.coach.litert

import android.content.Context
import android.util.Log
import com.google.ai.edge.litertlm.ActivationDataType
import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.BenchmarkInfo
import com.google.ai.edge.litertlm.Content
import com.google.ai.edge.litertlm.Contents
import com.google.ai.edge.litertlm.ConversationConfig
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import com.google.ai.edge.litertlm.ExperimentalApi
import com.google.ai.edge.litertlm.ExperimentalFlags
import com.google.ai.edge.litertlm.Message
import com.google.ai.edge.litertlm.NoRepeatNgramConfig
import com.google.ai.edge.litertlm.RepetitionPenaltyConfig
import com.google.ai.edge.litertlm.ResponseFormat
import com.google.ai.edge.litertlm.SamplerConfig
import com.google.ai.edge.litertlm.ThinkingConfig
import com.meucoach.app.coach.CoachModelStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

/**
 * LiteRT-LM adapter (L3, ADR 0084 D5).
 *
 * The engine is created lazily on the first generation, on `Dispatchers.IO`,
 * preferring GPU and falling back to CPU when the driver/native library is not
 * usable. One engine lives for the process; [close] releases it after the user
 * deletes the model. Conversations are per request so no chat state leaks
 * between Coach actions. Streaming is the LiteRT `Flow<Message>`.
 */
@OptIn(ExperimentalApi::class)
@Singleton
class LiteRtLocalEngine @Inject constructor(
    @ApplicationContext context: Context,
    private val modelStore: CoachModelStore,
) : LocalCoachEngine {
    private val appContext = context.applicationContext
    private val cacheDir = File(appContext.cacheDir, "coach-engine")

    init {
        // Required for BenchmarkInfo (TTFT, prefill/decode tokens). The numbers
        // contain no prompt or generated text and feed the L4 eval.
        ExperimentalFlags.enableBenchmark = true
    }

    @Volatile
    private var engine: Engine? = null

    @Volatile
    private var loadedPath: String? = null

    @Volatile
    override var modelId: String = "unknown"
        private set

    @Volatile
    override var backend: String = "cpu"
        private set

    @Volatile
    override var lastMetrics: LocalCoachMetrics? = null
        private set

    /** Records the metrics of the last finished Coach Livre session. */
    internal fun recordMetrics(metrics: LocalCoachMetrics) {
        lastMetrics = metrics
    }

    /** Eval-only switch: force CPU to compare constrained decoding backends. */
    @Volatile
    var forceCpuForEval: Boolean = false

    /**
     * Eval-only override: activation data type for engine creation (null =
     * bundle default). CL-09 A/B for the Adreno FP16 digit-scrambling
     * report (LiteRT-LM issue #4001); production stays null unless the
     * spike proves FLOAT32 materially more faithful on device.
     */
    @Volatile
    var activationDataTypeForEval: ActivationDataType? = null

    override fun generate(request: LocalCoachRequest): Flow<String> = flow {
        val active = ensureEngine()
        val config = ConversationConfig(
            systemInstruction = Contents.of(request.systemInstruction),
            samplerConfig = SamplerConfig(
                topK = 40,
                topP = 0.95,
                temperature = request.temperature,
                seed = request.seed,
            ),
            maxOutputToken = request.maxOutputTokens,
            // Thinking defaults to ON in LiteRT 0.20.1; the Coach answers are
            // short narrations, and the E2B GPU backend rejects the thinking
            // logit mask with constrained decoding.
            thinkingConfig = ThinkingConfig(enableThinking = false),
            enableResponseFormat = request.jsonSchema != null,
        )
        val conversation = active.createConversation(config)
        try {
            val format = request.jsonSchema?.let(ResponseFormat::json)
            val penalty = request.repetitionPenalty?.let {
                RepetitionPenaltyConfig(repetitionPenalty = it, windowSize = 128)
            }
            val noRepeat = request.noRepeatNgramSize?.let {
                NoRepeatNgramConfig(noRepeatNgramSize = it, windowSize = 128)
            }
            val builder = StringBuilder()
            try {
                conversation.sendMessageAsync(
                    request.userPrompt,
                    repetitionPenaltyConfig = penalty,
                    noRepeatNgramConfig = noRepeat,
                    responseFormat = format,
                ).collect { message ->
                    val text = message.text() ?: return@collect
                    builder.append(text)
                    emit(text)
                    if (request.stopWhenJsonComplete && jsonRootComplete(builder)) {
                        throw JsonRootComplete
                    }
                }
            } catch (_: JsonRootComplete) {
                // The root object already closed; stop the decoder without
                // letting a native cancel failure discard the complete JSON.
                runCatching { conversation.cancelProcess() }.onFailure {
                    Log.w(TAG, "cancel after complete json failed (${it.javaClass.simpleName})")
                }
            }
        } finally {
            // Metrics/close are diagnostic. A benchmark or close failure after
            // an early stop must not turn a usable completion into a transport
            // failure (the flat local schema triggers the early stop more
            // often than the L4 array shape).
            runCatching {
                conversation.getBenchmarkInfo().toMetrics(conversation.getTokenCount())
            }.onSuccess { lastMetrics = it }
            runCatching { conversation.close() }.onFailure {
                Log.w(TAG, "conversation close failed (${it.javaClass.simpleName})")
            }
        }
    }.flowOn(Dispatchers.IO)

    override suspend fun warmUp() {
        withContext(Dispatchers.IO) {
            val active = ensureEngine()
            active.createConversation().use { }
        }
    }

    override fun close() {
        val current = engine
        engine = null
        loadedPath = null
        runCatching { current?.close() }
    }

    internal suspend fun ensureEngine(): Engine {
        val installed = modelStore.installed()
            ?: throw CoachLivreModelUnavailableException()
        val path = installed.path
        engine?.takeIf { it.isInitialized() && loadedPath == path }?.let { return it }
        close()
        val created = if (forceCpuForEval) {
            initialize(path, Backend.CPU(threadCount = CPU_THREADS)).also { backend = "cpu" }
        } else {
            try {
                initialize(path, Backend.GPU()).also { backend = "gpu" }
            } catch (error: Throwable) {
                // No payload or path in the log: only the backend decision.
                Log.w(TAG, "GPU indisponível (${error.javaClass.simpleName}); usando CPU")
                initialize(path, Backend.CPU(threadCount = CPU_THREADS)).also { backend = "cpu" }
            }
        }
        engine = created
        loadedPath = path
        modelId = installed.id
        return created
    }

    private fun initialize(path: String, backend: Backend): Engine {
        cacheDir.mkdirs()
        val config = EngineConfig(
            modelPath = path,
            backend = backend,
            cacheDir = cacheDir.absolutePath,
            activationDataType = activationDataTypeForEval,
        )
        val created = Engine(config)
        try {
            created.initialize()
        } catch (error: Throwable) {
            // Engine.close() throws "Engine is not initialized" after a failed
            // initialize; never mask the real init failure behind that.
            runCatching { created.close() }
            throw error
        }
        return created
    }

    internal fun Message.text(): String? {
        val joined = contents.contents
            .filterIsInstance<Content.Text>()
            .joinToString("") { it.text }
        return joined.takeIf { it.isNotEmpty() }
    }

    private companion object {
        const val TAG = "MeuCoachLocalModel"
        val CPU_THREADS = Runtime.getRuntime().availableProcessors().coerceIn(2, 4)
    }
}

/** Marks the intentional stop of a generation after a complete root object. */
private object JsonRootComplete : RuntimeException()

/**
 * True once the first JSON object/array closes at depth zero. Tracks strings
 * and escapes so braces inside prose do not end the generation early.
 */
internal fun jsonRootComplete(text: CharSequence): Boolean {
    var depth = 0
    var started = false
    var inString = false
    var escaped = false
    text.forEach { character ->
        if (inString) {
            when {
                escaped -> escaped = false
                character == '\\' -> escaped = true
                character == '"' -> inString = false
            }
            return@forEach
        }
        when (character) {
            '"' -> inString = true

            '{', '[' -> {
                depth += 1
                started = true
            }

            '}', ']' -> {
                depth -= 1
                if (started && depth == 0) return true
            }
        }
    }
    return false
}

internal fun BenchmarkInfo.toMetrics(contextTokens: Int): LocalCoachMetrics = LocalCoachMetrics(
    timeToFirstTokenMs = (timeToFirstTokenInSecond * 1_000).toLong(),
    prefillTokens = lastPrefillTokenCount,
    decodeTokens = lastDecodeTokenCount,
    prefillTokensPerSecond = lastPrefillTokensPerSecond,
    decodeTokensPerSecond = lastDecodeTokensPerSecond,
    contextTokens = contextTokens,
    maxContextTokens = maxNumTokens,
)
