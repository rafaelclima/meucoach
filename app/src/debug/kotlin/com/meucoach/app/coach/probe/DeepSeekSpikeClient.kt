package com.meucoach.app.coach.probe

import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.IOException
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL

enum class SpikeThinking {
    DISABLED,
    LOW,
    ENABLED,
}

data class SpikeToolCall(
    val id: String,
    val name: String,
    /** Raw arguments string exactly as returned; parsed/validated by CoachToolArguments. */
    val argumentsJson: String,
)

data class SpikeUsage(
    val promptTokens: Int?,
    val completionTokens: Int?,
    val cacheHitTokens: Int?,
    val cacheMissTokens: Int?,
    val totalTokens: Int?,
    val reasoningTokens: Int?,
) {
    companion object {
        fun from(json: JSONObject?): SpikeUsage {
            if (json == null) return SpikeUsage(null, null, null, null, null, null)
            val details = json.optJSONObject("completion_tokens_details")
            return SpikeUsage(
                promptTokens = json.optIntOrNull("prompt_tokens"),
                completionTokens = json.optIntOrNull("completion_tokens"),
                cacheHitTokens = json.optIntOrNull("prompt_cache_hit_tokens"),
                cacheMissTokens = json.optIntOrNull("prompt_cache_miss_tokens"),
                totalTokens = json.optIntOrNull("total_tokens"),
                reasoningTokens = details?.optIntOrNull("reasoning_tokens"),
            )
        }

        private fun JSONObject.optIntOrNull(name: String): Int? = if (!has(name) || isNull(name)) null else optInt(name)
    }
}

data class SpikeChatRequest(
    val model: String,
    val messages: List<JSONObject>,
    val tools: JSONArray? = null,
    val toolChoice: String? = null,
    val responseFormatJson: Boolean = false,
    val thinking: SpikeThinking = SpikeThinking.DISABLED,
    val maxTokens: Int,
    val temperature: Double? = null,
    val stream: Boolean = false,
) {
    init {
        require(maxTokens > 0) { "max_tokens must be positive" }
        require(model.isNotBlank()) { "model must not be blank" }
    }
}

data class SpikeChatResponse(
    val content: String,
    val toolCalls: List<SpikeToolCall>,
    val finishReason: String?,
    val usage: SpikeUsage,
    val modelReturned: String?,
    /** In-memory only for thinking passback; never logged, displayed or persisted. */
    val reasoningContent: String?,
    val reasoningSeen: Boolean,
    val chunkCount: Int,
    val toolCallFragments: Int,
    val fragmentedToolCalls: Boolean,
    val startedAtNanos: Long,
    val firstContentDeltaNanos: Long?,
    val endedAtNanos: Long,
    val requestBodyChars: Int,
    val toolsChars: Int,
    val statusCode: Int,
)

/** Typed HTTP/parse failure; carries status/class only, never response body, headers or token. */
class DeepSeekSpikeHttpException(val statusCode: Int?, val errorClass: String, cause: Throwable? = null) :
    IOException(errorClass, cause)

/**
 * Minimal DeepSeek Chat Completions HTTP client for the debug-only spike.
 * No dependency is added: HttpURLConnection + org.json, streaming SSE parser.
 *
 * Request invariants enforced for every call:
 * - `thinking` always explicit (`disabled` or `enabled`; low adds `reasoning_effort: low`);
 * - `max_tokens` always explicit;
 * - `top_p` is never sent alongside `temperature`;
 * - every call is `stream: true` + `stream_options.include_usage` except the
 *   explicit non-streaming planner call of arm A (same production pattern);
 * - the token comes only from the environment and is never logged or stored;
 * - `reasoning_content` is never logged/persisted; it is kept in memory only
 *   to satisfy the thinking-mode passback when the harness explicitly enables it.
 */
class DeepSeekSpikeClient(
    private val apiKey: String,
    private val baseUrl: String = DEFAULT_BASE_URL,
    private val connectTimeoutMs: Int = 10_000,
    private val readTimeoutMs: Int = 30_000,
    private val clockNanos: () -> Long = { System.nanoTime() },
) {
    fun complete(request: SpikeChatRequest): SpikeChatResponse {
        require(!request.stream) { "complete requires stream=false" }
        return execute(request) { connection, bodyChars ->
            val started = clockNanos()
            val text = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            val ended = clockNanos()
            parseNonStreaming(text, started, ended, bodyChars, request, connection.responseCode)
        }
    }

    fun stream(request: SpikeChatRequest, onTextDelta: (String) -> Unit = {}): SpikeChatResponse {
        require(request.stream) { "stream requires stream=true" }
        return execute(request) { connection, bodyChars ->
            val started = clockNanos()
            var firstContentNanos: Long? = null
            val content = StringBuilder()
            val reasoning = StringBuilder()
            var reasoningSeen = false
            var chunkCount = 0
            var modelReturned: String? = null
            var finishReason: String? = null
            var usage = SpikeUsage(null, null, null, null, null, null)
            val accumulators = linkedMapOf<Int, ToolAccumulator>()
            BufferedReader(InputStreamReader(connection.inputStream, Charsets.UTF_8)).use { reader ->
                while (true) {
                    val rawLine = reader.readLine() ?: break
                    val line = rawLine.trim()
                    if (line.isEmpty() || line.startsWith(":")) continue
                    if (!line.startsWith("data:")) continue
                    val payload = line.removePrefix("data:").trim()
                    if (payload == "[DONE]") break
                    val json = try {
                        JSONObject(payload)
                    } catch (error: Exception) {
                        throw DeepSeekSpikeHttpException(null, "parse_error", error)
                    }
                    chunkCount++
                    if (!json.isNull("model")) {
                        json.optString("model").takeIf { it.isNotBlank() }?.let { modelReturned = it }
                    }
                    if (!json.isNull("usage")) usage = SpikeUsage.from(json.optJSONObject("usage"))
                    val choice = json.optJSONArray("choices")?.optJSONObject(0) ?: continue
                    if (!choice.isNull("finish_reason")) {
                        choice.optString("finish_reason").takeIf { it.isNotBlank() }?.let { finishReason = it }
                    }
                    val delta = choice.optJSONObject("delta") ?: continue
                    if (!delta.isNull("reasoning_content")) {
                        val piece = delta.optString("reasoning_content")
                        if (piece.isNotEmpty()) {
                            reasoningSeen = true
                            if (request.thinking != SpikeThinking.DISABLED) reasoning.append(piece)
                        }
                    }
                    if (!delta.isNull("content")) {
                        val piece = delta.optString("content")
                        if (piece.isNotEmpty()) {
                            if (firstContentNanos == null) firstContentNanos = clockNanos()
                            content.append(piece)
                            onTextDelta(piece)
                        }
                    }
                    val toolCalls = delta.optJSONArray("tool_calls")
                    if (toolCalls != null) {
                        for (position in 0 until toolCalls.length()) {
                            val item = toolCalls.optJSONObject(position) ?: continue
                            val index = if (item.has("index") &&
                                !item.isNull("index")
                            ) {
                                item.optInt("index")
                            } else {
                                position
                            }
                            val accumulator = accumulators.getOrPut(index) { ToolAccumulator() }
                            if (!item.isNull("id")) {
                                val id = item.optString("id")
                                if (id.isNotEmpty() && accumulator.id.isEmpty()) accumulator.id = id
                            }
                            val function = item.optJSONObject("function") ?: continue
                            if (!function.isNull("name")) {
                                val name = function.optString("name")
                                if (name.isNotEmpty() && accumulator.name.isEmpty()) accumulator.name = name
                            }
                            if (!function.isNull("arguments")) {
                                val argumentsPiece = function.optString("arguments")
                                accumulator.arguments.append(argumentsPiece)
                                accumulator.argumentFragments++
                            }
                        }
                    }
                }
            }
            val ended = clockNanos()
            val calls = accumulators.entries.sortedBy { it.key }.map { (_, acc) ->
                SpikeToolCall(id = acc.id, name = acc.name, argumentsJson = acc.arguments.toString())
            }
            SpikeChatResponse(
                content = content.toString(),
                toolCalls = calls,
                finishReason = finishReason,
                usage = usage,
                modelReturned = modelReturned,
                reasoningContent = if (request.thinking == SpikeThinking.DISABLED) null else reasoning.toString(),
                reasoningSeen = reasoningSeen,
                chunkCount = chunkCount,
                toolCallFragments = accumulators.values.sumOf { it.argumentFragments },
                fragmentedToolCalls = accumulators.values.any { it.argumentFragments > 1 },
                startedAtNanos = started,
                firstContentDeltaNanos = firstContentNanos,
                endedAtNanos = ended,
                requestBodyChars = bodyChars,
                toolsChars = request.tools?.toString()?.length ?: 0,
                statusCode = connection.responseCode,
            )
        }
    }

    private fun execute(
        request: SpikeChatRequest,
        read: (HttpURLConnection, Int) -> SpikeChatResponse,
    ): SpikeChatResponse {
        val body = buildBody(request)
        val bodyBytes = body.toString().toByteArray(Charsets.UTF_8)
        val connection = (URL(baseUrl).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            doOutput = true
            setFixedLengthStreamingMode(bodyBytes.size)
            connectTimeout = connectTimeoutMs
            readTimeout = readTimeoutMs
            setRequestProperty("Content-Type", "application/json")
            setRequestProperty("Accept", if (request.stream) "text/event-stream" else "application/json")
            setRequestProperty("Authorization", "Bearer $apiKey")
        }
        try {
            connection.outputStream.use { it.write(bodyBytes) }
            val status = connection.responseCode
            if (status !in 200..299) {
                throw DeepSeekSpikeHttpException(status, "http_$status")
            }
            return read(connection, bodyBytes.size)
        } catch (error: DeepSeekSpikeHttpException) {
            throw error
        } catch (error: SocketTimeoutException) {
            throw DeepSeekSpikeHttpException(null, "timeout", error)
        } catch (error: IOException) {
            throw DeepSeekSpikeHttpException(null, "network_error", error)
        } finally {
            runCatching { connection.disconnect() }
        }
    }

    fun buildBody(request: SpikeChatRequest): JSONObject {
        val body = JSONObject()
            .put("model", request.model)
            .put("messages", JSONArray(request.messages))
            .put("max_tokens", request.maxTokens)
            .put("stream", request.stream)
        when (request.thinking) {
            SpikeThinking.DISABLED -> body.put("thinking", JSONObject().put("type", "disabled"))

            SpikeThinking.LOW ->
                body
                    .put("thinking", JSONObject().put("type", "enabled"))
                    .put("reasoning_effort", "low")

            SpikeThinking.ENABLED ->
                body
                    .put("thinking", JSONObject().put("type", "enabled"))
                    .put("reasoning_effort", "high")
        }
        if (request.thinking == SpikeThinking.DISABLED && request.temperature != null) {
            body.put("temperature", request.temperature)
        }
        if (request.stream) {
            body.put("stream_options", JSONObject().put("include_usage", true))
        }
        request.tools?.let { body.put("tools", it) }
        request.toolChoice?.let { body.put("tool_choice", it) }
        if (request.responseFormatJson) {
            body.put("response_format", JSONObject().put("type", "json_object"))
        }
        return body
    }

    private fun parseNonStreaming(
        text: String,
        started: Long,
        ended: Long,
        bodyChars: Int,
        request: SpikeChatRequest,
        status: Int,
    ): SpikeChatResponse {
        val root = try {
            JSONObject(text)
        } catch (error: Exception) {
            throw DeepSeekSpikeHttpException(null, "parse_error", error)
        }
        val choice = root.optJSONArray("choices")?.optJSONObject(0)
            ?: throw DeepSeekSpikeHttpException(null, "parse_error")
        val message = choice.optJSONObject("message") ?: throw DeepSeekSpikeHttpException(null, "parse_error")
        val content = if (!message.isNull("content")) message.optString("content") else ""
        val calls = mutableListOf<SpikeToolCall>()
        message.optJSONArray("tool_calls")?.let { array ->
            for (position in 0 until array.length()) {
                val item = array.optJSONObject(position) ?: continue
                val function = item.optJSONObject("function") ?: continue
                calls += SpikeToolCall(
                    id = if (!item.isNull("id")) item.optString("id") else "",
                    name = if (!function.isNull("name")) function.optString("name") else "",
                    argumentsJson = if (!function.isNull("arguments")) function.optString("arguments") else "",
                )
            }
        }
        val reasoningSeen = !message.isNull("reasoning_content") && message.optString("reasoning_content").isNotEmpty()
        val reasoning = if (reasoningSeen && request.thinking != SpikeThinking.DISABLED) {
            message.optString("reasoning_content")
        } else {
            null
        }
        return SpikeChatResponse(
            content = content,
            toolCalls = calls,
            finishReason = if (!choice.isNull("finish_reason")) choice.optString("finish_reason") else null,
            usage = SpikeUsage.from(root.optJSONObject("usage")),
            modelReturned = if (!root.isNull("model")) root.optString("model") else null,
            reasoningContent = reasoning,
            reasoningSeen = reasoningSeen,
            chunkCount = 1,
            toolCallFragments = 0,
            fragmentedToolCalls = false,
            startedAtNanos = started,
            firstContentDeltaNanos = null,
            endedAtNanos = ended,
            requestBodyChars = bodyChars,
            toolsChars = request.tools?.toString()?.length ?: 0,
            statusCode = status,
        )
    }

    private class ToolAccumulator {
        var id: String = ""
        var name: String = ""
        val arguments = StringBuilder()
        var argumentFragments: Int = 0
    }

    companion object {
        const val DEFAULT_BASE_URL: String = "https://api.deepseek.com/chat/completions"
    }
}

data class SpikePriceTable(
    val inputMissUsdPerMillion: Double,
    val inputHitUsdPerMillion: Double,
    val outputUsdPerMillion: Double,
)

/**
 * Pinned peak-price table (official DeepSeek pricing consulted 26/12/2026:
 * api-docs.deepseek.com/quick_start/pricing). Unknown models fail instead of
 * guessing by substring (ADR 0099 DP-04/CP-03 requirement).
 */
object DeepSeekSpikePricing {
    private val tables: Map<String, SpikePriceTable> = mapOf(
        "deepseek-flash" to SpikePriceTable(
            inputMissUsdPerMillion = 0.30,
            inputHitUsdPerMillion = 0.006,
            outputUsdPerMillion = 1.20,
        ),
        "deepseek-v4-pro" to SpikePriceTable(
            inputMissUsdPerMillion = 1.32,
            inputHitUsdPerMillion = 0.044,
            outputUsdPerMillion = 3.96,
        ),
    )

    fun table(model: String): SpikePriceTable = tables[model] ?: error("unknown pinned DeepSeek model: $model")

    fun costUsd(model: String, promptTokens: Int?, completionTokens: Int?, cacheHitTokens: Int?): Double? {
        if (promptTokens == null || completionTokens == null) return null
        val table = table(model)
        val hit = (cacheHitTokens ?: 0).coerceIn(0, promptTokens)
        val miss = promptTokens - hit
        return (
            miss * table.inputMissUsdPerMillion +
                hit * table.inputHitUsdPerMillion +
                completionTokens * table.outputUsdPerMillion
            ) / 1_000_000.0
    }
}
