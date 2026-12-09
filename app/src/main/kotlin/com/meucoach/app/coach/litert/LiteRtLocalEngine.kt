package com.meucoach.app.coach.litert

import android.content.Context
import android.util.Log
import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Content
import com.google.ai.edge.litertlm.Contents
import com.google.ai.edge.litertlm.ConversationConfig
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import com.google.ai.edge.litertlm.Message
import com.google.ai.edge.litertlm.ResponseFormat
import com.google.ai.edge.litertlm.SamplerConfig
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
@Singleton
class LiteRtLocalEngine @Inject constructor(
    @ApplicationContext context: Context,
    private val modelStore: CoachModelStore,
) : LocalCoachEngine {
    private val appContext = context.applicationContext
    private val cacheDir = File(appContext.cacheDir, "coach-engine")

    @Volatile
    private var engine: Engine? = null

    @Volatile
    private var loadedPath: String? = null

    @Volatile
    override var backend: String = "cpu"
        private set

    override fun generate(request: LocalCoachRequest): Flow<String> = flow {
        val active = ensureEngine()
        val config = ConversationConfig(
            systemInstruction = Contents.of(request.systemInstruction),
            samplerConfig = SamplerConfig(
                topK = 40,
                topP = 0.95,
                temperature = 0.2,
                seed = 42,
            ),
            maxOutputToken = request.maxOutputTokens,
            enableResponseFormat = request.jsonSchema != null,
        )
        val conversation = active.createConversation(config)
        try {
            val format = request.jsonSchema?.let(ResponseFormat::json)
            conversation.sendMessageAsync(request.userPrompt, responseFormat = format)
                .collect { message -> message.text()?.let { emit(it) } }
        } finally {
            conversation.close()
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

    private suspend fun ensureEngine(): Engine {
        val path = modelStore.installed()?.path
            ?: throw IOException("coach model not installed")
        engine?.takeIf { it.isInitialized() && loadedPath == path }?.let { return it }
        close()
        val created = try {
            initialize(path, Backend.GPU()).also { backend = "gpu" }
        } catch (error: Throwable) {
            // No payload or path in the log: only the backend decision.
            Log.w(TAG, "GPU indisponível (${error.javaClass.simpleName}); usando CPU")
            initialize(path, Backend.CPU(threadCount = CPU_THREADS)).also { backend = "cpu" }
        }
        engine = created
        loadedPath = path
        return created
    }

    private fun initialize(path: String, backend: Backend): Engine {
        cacheDir.mkdirs()
        val config = EngineConfig(
            modelPath = path,
            backend = backend,
            cacheDir = cacheDir.absolutePath,
        )
        val created = Engine(config)
        try {
            created.initialize()
        } catch (error: Throwable) {
            created.close()
            throw error
        }
        return created
    }

    private fun Message.text(): String? {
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
