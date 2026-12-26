package com.meucoach.proxy

import com.meucoach.core.coach.contract.CoachLivreCloudErrorCode
import com.meucoach.core.coach.contract.CoachLivreCloudFinishReason
import com.meucoach.core.coach.contract.CoachLivreCloudToolCall
import com.meucoach.core.coach.contract.CoachLivreCloudUsage
import io.ktor.utils.io.ByteReadChannel
import io.ktor.utils.io.readAvailable
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import java.io.ByteArrayOutputStream

internal fun buildLivreUpstreamBody(config: LivreChatConfig, messages: List<LivreMessage>): String = buildJsonObject {
    put("model", config.model)
    put("messages", encodeLivreMessages(messages))
    put("tools", CANONICAL_LIVRE_TOOLS)
    put("tool_choice", "auto")
    putJsonObject("thinking") { put("type", "disabled") }
    put("max_tokens", config.maxOutputTokens)
    put("temperature", config.temperature)
    put("stream", true)
    putJsonObject("stream_options") { put("include_usage", true) }
}.toString()

internal class LivreStreamException(val code: CoachLivreCloudErrorCode, cause: Throwable? = null) :
    Exception(code.wire, cause)

internal sealed interface LivreStreamOutcome {
    val model: String
    val usage: CoachLivreCloudUsage?
    val chunkCount: Int
    val textDeltaCount: Int

    data class Done(
        val finishReason: CoachLivreCloudFinishReason,
        override val model: String,
        override val usage: CoachLivreCloudUsage,
        val toolCalls: List<CoachLivreCloudToolCall>,
        override val chunkCount: Int,
        override val textDeltaCount: Int,
    ) : LivreStreamOutcome

    data class Error(
        val code: CoachLivreCloudErrorCode,
        override val model: String,
        override val usage: CoachLivreCloudUsage?,
        override val chunkCount: Int,
        override val textDeltaCount: Int,
    ) : LivreStreamOutcome
}

/**
 * Accumulates DeepSeek SSE chunks into the closed NDJSON protocol of CP-02.
 * Handles fragmented `delta.content` and fragmented/parallel `delta.tool_calls`
 * (id, name and arguments), keeps `usage` from the last chunk and discards
 * `reasoning_content` entirely (never forwarded, stored or logged).
 */
internal class LivreSseAccumulator(private val defaultModel: String) {
    private class ToolAccumulator {
        var id: String = ""
        var name: String = ""
        val arguments: StringBuilder = StringBuilder()
    }

    private var model: String? = null
    private var finishReasonWire: String? = null
    private var usage: CoachLivreCloudUsage? = null
    private val toolAccumulators = sortedMapOf<Int, ToolAccumulator>()

    var sawDone: Boolean = false
        private set
    var sawReasoning: Boolean = false
        private set
    var chunkCount: Int = 0
        private set
    var textDeltaCount: Int = 0
        private set

    val parsedUsage: CoachLivreCloudUsage? get() = usage
    val modelOrConfig: String get() = model ?: defaultModel

    /**
     * Consumes one SSE line. Returns false when the `[DONE]` sentinel was seen
     * and the stream reader should stop.
     */
    suspend fun feedLine(line: String, emitTextDelta: suspend (String) -> Unit): Boolean {
        val trimmed = line.trimEnd('\r')
        if (trimmed.isEmpty() || trimmed.startsWith(":")) return !sawDone
        if (!trimmed.startsWith("data:")) return !sawDone
        val rawPayload = trimmed.removePrefix("data:")
        val payload = (if (rawPayload.startsWith(" ")) rawPayload.drop(1) else rawPayload).trim()
        if (payload.isEmpty()) return !sawDone
        if (payload == "[DONE]") {
            sawDone = true
            return false
        }
        feedChunk(payload, emitTextDelta)
        return !sawDone
    }

    private suspend fun feedChunk(payload: String, emitTextDelta: suspend (String) -> Unit) {
        val root = try {
            Json.parseToJsonElement(payload)
        } catch (error: Exception) {
            throw LivreStreamException(CoachLivreCloudErrorCode.INVALID_RESPONSE, error)
        }
        val obj = root as? JsonObject
            ?: throw LivreStreamException(CoachLivreCloudErrorCode.INVALID_RESPONSE)
        val errorElement = obj["error"]
        if (errorElement != null && errorElement !is JsonNull) {
            throw LivreStreamException(CoachLivreCloudErrorCode.UPSTREAM_ERROR)
        }
        chunkCount++
        obj["model"]?.let { element ->
            if (element !is JsonNull) {
                val value = element.stringValueOrNull()
                    ?: throw LivreStreamException(CoachLivreCloudErrorCode.INVALID_RESPONSE)
                if (value.isNotBlank()) model = value
            }
        }
        obj["usage"]?.let { element ->
            if (element !is JsonNull) {
                val usageObject = element as? JsonObject
                    ?: throw LivreStreamException(CoachLivreCloudErrorCode.INVALID_RESPONSE)
                usage = parseLivreUsage(usageObject)
            }
        }
        val choicesElement = obj["choices"]
        if (choicesElement == null || choicesElement is JsonNull) return
        val choices = choicesElement as? JsonArray
            ?: throw LivreStreamException(CoachLivreCloudErrorCode.INVALID_RESPONSE)
        if (choices.isEmpty()) return
        val choice = choices.first() as? JsonObject
            ?: throw LivreStreamException(CoachLivreCloudErrorCode.INVALID_RESPONSE)
        choice["finish_reason"]?.let { element ->
            if (element !is JsonNull) {
                val value = element.stringValueOrNull()
                    ?: throw LivreStreamException(CoachLivreCloudErrorCode.INVALID_RESPONSE)
                if (value.isNotBlank()) finishReasonWire = value
            }
        }
        val deltaElement = choice["delta"]
        if (deltaElement == null || deltaElement is JsonNull) return
        val delta = deltaElement as? JsonObject
            ?: throw LivreStreamException(CoachLivreCloudErrorCode.INVALID_RESPONSE)
        if (delta.containsKey("reasoning_content")) {
            val reasoning = delta["reasoning_content"]
            if (reasoning != null && reasoning !is JsonNull) sawReasoning = true
        }
        delta["content"]?.let { element ->
            if (element !is JsonNull) {
                val piece = element.stringValueOrNull()
                    ?: throw LivreStreamException(CoachLivreCloudErrorCode.INVALID_RESPONSE)
                if (piece.isNotEmpty()) {
                    textDeltaCount++
                    emitTextDelta(piece)
                }
            }
        }
        delta["tool_calls"]?.let { element ->
            if (element !is JsonNull) {
                val fragments = element as? JsonArray
                    ?: throw LivreStreamException(CoachLivreCloudErrorCode.INVALID_RESPONSE)
                parseToolCallFragments(fragments)
            }
        }
    }

    private fun parseToolCallFragments(fragments: JsonArray) {
        fragments.forEachIndexed { position, element ->
            val item = element as? JsonObject
                ?: throw LivreStreamException(CoachLivreCloudErrorCode.INVALID_RESPONSE)
            val index = item["index"]?.let { indexElement ->
                if (indexElement is JsonNull) {
                    position
                } else {
                    indexElement.intValueOrNull()
                        ?: throw LivreStreamException(CoachLivreCloudErrorCode.INVALID_RESPONSE)
                }
            } ?: position
            if (index < 0) throw LivreStreamException(CoachLivreCloudErrorCode.INVALID_RESPONSE)
            val accumulator = toolAccumulators.getOrPut(index) { ToolAccumulator() }
            item["id"]?.let { idElement ->
                if (idElement !is JsonNull) {
                    val id = idElement.stringValueOrNull()
                        ?: throw LivreStreamException(CoachLivreCloudErrorCode.INVALID_RESPONSE)
                    accumulator.id = mergeFragment(accumulator.id, id)
                }
            }
            item["function"]?.let { functionElement ->
                if (functionElement !is JsonNull) {
                    val function = functionElement as? JsonObject
                        ?: throw LivreStreamException(CoachLivreCloudErrorCode.INVALID_RESPONSE)
                    function["name"]?.let { nameElement ->
                        if (nameElement !is JsonNull) {
                            val name = nameElement.stringValueOrNull()
                                ?: throw LivreStreamException(CoachLivreCloudErrorCode.INVALID_RESPONSE)
                            accumulator.name = mergeFragment(accumulator.name, name)
                        }
                    }
                    function["arguments"]?.let { argumentsElement ->
                        if (argumentsElement !is JsonNull) {
                            val piece = argumentsElement.stringValueOrNull()
                                ?: throw LivreStreamException(CoachLivreCloudErrorCode.INVALID_RESPONSE)
                            accumulator.arguments.append(piece)
                        }
                    }
                }
            }
        }
    }

    fun finish(): LivreStreamOutcome {
        val modelName = model ?: defaultModel
        val wire = finishReasonWire
            ?: return errorOutcome(CoachLivreCloudErrorCode.INVALID_RESPONSE, modelName)
        val reason = CoachLivreCloudFinishReason.fromWire(wire)
            ?: return errorOutcome(CoachLivreCloudErrorCode.INVALID_RESPONSE, modelName)
        if (!reason.normalStop) {
            return errorOutcome(errorCodeFor(reason), modelName)
        }
        val toolCalls = buildToolCalls()
            ?: return errorOutcome(CoachLivreCloudErrorCode.INVALID_RESPONSE, modelName)
        if (reason == CoachLivreCloudFinishReason.TOOL_CALLS && toolCalls.isEmpty()) {
            return errorOutcome(CoachLivreCloudErrorCode.INVALID_RESPONSE, modelName)
        }
        val finalUsage = usage
            ?: return errorOutcome(CoachLivreCloudErrorCode.INVALID_RESPONSE, modelName)
        return LivreStreamOutcome.Done(
            finishReason = reason,
            model = modelName,
            usage = finalUsage,
            toolCalls = toolCalls,
            chunkCount = chunkCount,
            textDeltaCount = textDeltaCount,
        )
    }

    private fun errorOutcome(code: CoachLivreCloudErrorCode, modelName: String): LivreStreamOutcome.Error =
        LivreStreamOutcome.Error(
            code = code,
            model = modelName,
            usage = usage,
            chunkCount = chunkCount,
            textDeltaCount = textDeltaCount,
        )

    private fun errorCodeFor(reason: CoachLivreCloudFinishReason): CoachLivreCloudErrorCode = when (reason) {
        CoachLivreCloudFinishReason.LENGTH -> CoachLivreCloudErrorCode.LENGTH

        CoachLivreCloudFinishReason.CONTENT_FILTER -> CoachLivreCloudErrorCode.CONTENT_FILTER

        CoachLivreCloudFinishReason.INSUFFICIENT_SYSTEM_RESOURCE ->
            CoachLivreCloudErrorCode.INSUFFICIENT_SYSTEM_RESOURCE

        CoachLivreCloudFinishReason.ABORTED -> CoachLivreCloudErrorCode.ABORTED

        CoachLivreCloudFinishReason.STOP,
        CoachLivreCloudFinishReason.TOOL_CALLS,
        -> CoachLivreCloudErrorCode.INVALID_RESPONSE
    }

    private fun buildToolCalls(): List<CoachLivreCloudToolCall>? {
        val calls = mutableListOf<CoachLivreCloudToolCall>()
        val ids = mutableSetOf<String>()
        for (accumulator in toolAccumulators.values) {
            val id = accumulator.id
            val name = accumulator.name
            if (id.isBlank() || name.isBlank()) return null
            if (!ids.add(id)) return null
            calls += CoachLivreCloudToolCall(
                id = id,
                name = name,
                argumentsJson = accumulator.arguments.toString(),
            )
        }
        return calls
    }

    private fun mergeFragment(existing: String, fragment: String): String = when {
        fragment.isEmpty() -> existing
        existing.isEmpty() -> fragment
        fragment == existing -> existing
        fragment.startsWith(existing) -> fragment
        else -> existing + fragment
    }
}

internal fun parseLivreUsage(obj: JsonObject): CoachLivreCloudUsage {
    fun requiredInt(name: String): Int = obj[name]?.intValueOrNull()
        ?: throw LivreStreamException(CoachLivreCloudErrorCode.INVALID_RESPONSE)

    fun optionalInt(name: String): Int? = obj[name]?.let { element ->
        if (element is JsonNull) {
            null
        } else {
            element.intValueOrNull()
                ?: throw LivreStreamException(CoachLivreCloudErrorCode.INVALID_RESPONSE)
        }
    }

    val promptTokens = requiredInt("prompt_tokens")
    val completionTokens = requiredInt("completion_tokens")
    val cacheHitTokens = optionalInt("prompt_cache_hit_tokens") ?: 0
    val cacheMissTokens = optionalInt("prompt_cache_miss_tokens")
        ?: (promptTokens - cacheHitTokens).coerceAtLeast(0)
    val totalTokens = optionalInt("total_tokens") ?: (promptTokens + completionTokens)
    if (promptTokens < 0 || completionTokens < 0 || cacheHitTokens < 0 ||
        cacheMissTokens < 0 || totalTokens < 0
    ) {
        throw LivreStreamException(CoachLivreCloudErrorCode.INVALID_RESPONSE)
    }
    return CoachLivreCloudUsage(
        promptTokens = promptTokens,
        completionTokens = completionTokens,
        promptCacheHitTokens = cacheHitTokens,
        promptCacheMissTokens = cacheMissTokens,
        totalTokens = totalTokens,
    )
}

private fun JsonElement.stringValueOrNull(): String? {
    if (this is JsonNull) return null
    val primitive = this as? JsonPrimitive ?: return null
    return if (primitive.isString) primitive.content else null
}

private fun JsonElement.intValueOrNull(): Int? {
    if (this is JsonNull) return null
    val primitive = this as? JsonPrimitive ?: return null
    if (primitive.isString) return null
    return primitive.content.toIntOrNull()
}

/**
 * Reads SSE lines from [channel] with a per-chunk inactivity timeout and an
 * optional absolute deadline (total request timeout). Timeouts map to the
 * typed TIMEOUT code; malformed/oversized lines abort without leaking bytes.
 */
internal suspend fun readLivreSseLines(
    channel: ByteReadChannel,
    inactivityTimeoutMs: Long,
    deadlineMs: Long? = null,
    nowMs: () -> Long = System::currentTimeMillis,
    onLine: suspend (String) -> Boolean,
) {
    val buffer = ByteArray(8192)
    val lineBytes = ByteArrayOutputStream(256)
    var lineTooLong = false
    while (true) {
        val remainingMs = deadlineMs?.let { it - nowMs() }
        if (remainingMs != null && remainingMs <= 0) {
            throw LivreStreamException(CoachLivreCloudErrorCode.TIMEOUT)
        }
        val waitMs = if (remainingMs != null) {
            minOf(inactivityTimeoutMs, remainingMs)
        } else {
            inactivityTimeoutMs
        }
        val read = withTimeoutOrNull(waitMs) {
            channel.readAvailable(buffer)
        } ?: throw LivreStreamException(CoachLivreCloudErrorCode.TIMEOUT)
        if (read == -1) break
        if (read == 0) continue
        for (index in 0 until read) {
            val byte = buffer[index]
            if (byte == '\n'.code.toByte()) {
                if (lineTooLong) {
                    throw LivreStreamException(CoachLivreCloudErrorCode.INVALID_RESPONSE)
                }
                val raw = lineBytes.toString(Charsets.UTF_8.name()).removeSuffix("\r")
                lineBytes.reset()
                if (!onLine(raw)) return
            } else {
                if (lineBytes.size() >= LIVRE_MAX_SSE_LINE_BYTES) {
                    lineTooLong = true
                } else if (!lineTooLong) {
                    lineBytes.write(byte.toInt())
                }
            }
        }
    }
    if (lineTooLong) throw LivreStreamException(CoachLivreCloudErrorCode.INVALID_RESPONSE)
    if (lineBytes.size() > 0) {
        val raw = lineBytes.toString(Charsets.UTF_8.name()).removeSuffix("\r")
        onLine(raw)
    }
}
