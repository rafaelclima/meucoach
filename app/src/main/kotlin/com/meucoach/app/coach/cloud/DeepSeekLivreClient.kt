package com.meucoach.app.coach.cloud

import com.meucoach.core.coach.contract.CoachLivreCloudErrorCode
import com.meucoach.core.coach.contract.CoachLivreCloudEvent
import com.meucoach.core.coach.contract.CoachLivreCloudFinishReason
import com.meucoach.core.coach.contract.CoachLivreCloudToolCall
import com.meucoach.core.coach.contract.CoachLivreCloudUsage
import com.meucoach.core.domain.coach.chat.CloudMessage
import com.meucoach.core.domain.coach.chat.CloudMessageJson
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.selects.select
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.IOException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.concurrent.thread

/** Typed failure class of one cloud round; never carries body, headers, token or prompt. */
enum class DeepSeekLivreFailure {
    UNAVAILABLE,
    CANCELLED,
    TIMEOUT,
    HTTP,
    IO,
    PROTOCOL,
    REMOTE,
}

/** Structured outcome of one cloud round (one proxy request, non-streaming to callers). */
sealed interface CoachLivreCloudRoundResult {
    data class Completed(
        val text: String,
        val toolCalls: List<CoachLivreCloudToolCall>,
        val finishReason: CoachLivreCloudFinishReason,
        val model: String,
        val usage: CoachLivreCloudUsage,
    ) : CoachLivreCloudRoundResult

    data class Failed(
        val kind: DeepSeekLivreFailure,
        val httpStatus: Int? = null,
        val errorCode: CoachLivreCloudErrorCode? = null,
    ) : CoachLivreCloudRoundResult
}

/**
 * Transport contract of the cloud Coach Livre engine (ADR 0099 §2.2/§2.3):
 * one call sends the exact passback messages to the proxy and consumes the
 * NDJSON response to completion. [remainingMs] is the shared turn deadline;
 * [cancel] aborts the active stream. Implementations never log payloads.
 */
interface CoachLivreCloudClient {
    suspend fun send(messages: List<CloudMessage>, remainingMs: Long): CoachLivreCloudRoundResult

    fun cancel()
}

/**
 * App HTTP client of the cloud Coach Livre route (CP-04a2): no new
 * dependency (`HttpURLConnection` + `org.json`), request body exactly
 * `{"messages":[...]}` through [CloudMessageJson], NDJSON read line by line
 * with `BufferedReader.readLine()`. The proxy pins model/tools/thinking;
 * this client never sends those fields and never logs or exposes the
 * response body, headers, token, prompt, arguments or results.
 */
class DeepSeekLivreClient(
    private val baseUrl: String,
    private val token: String,
    private val connectTimeoutMs: Int = DEFAULT_CONNECT_TIMEOUT_MS,
    private val readTimeoutMs: Int = DEFAULT_READ_TIMEOUT_MS,
    private val nowMillis: () -> Long = System::currentTimeMillis,
) : CoachLivreCloudClient {
    private val activeLock = Any()

    @Volatile
    private var active: ActiveRequest? = null

    private class ActiveRequest {
        val cancelled = AtomicBoolean(false)
        val cancelSignal = CompletableDeferred<Unit>()

        @Volatile
        var connection: HttpURLConnection? = null

        @Volatile
        var reader: BufferedReader? = null

        @Volatile
        var input: java.io.InputStream? = null

        fun cancelNow() {
            val firstCancel = cancelled.compareAndSet(false, true)
            cancelSignal.complete(Unit)
            if (!firstCancel) return
            thread(start = true, isDaemon = true, name = "coach-livre-cancel") {
                runCatching { connection?.disconnect() }
                runCatching { input?.close() }
                runCatching { reader?.close() }
            }
        }
    }

    override fun cancel() {
        active?.cancelNow()
    }

    override suspend fun send(messages: List<CloudMessage>, remainingMs: Long): CoachLivreCloudRoundResult =
        withContext(Dispatchers.IO) {
            if (baseUrl.isBlank() || token.isBlank()) {
                return@withContext CoachLivreCloudRoundResult.Failed(DeepSeekLivreFailure.UNAVAILABLE)
            }
            if (remainingMs <= 0L) {
                return@withContext CoachLivreCloudRoundResult.Failed(DeepSeekLivreFailure.TIMEOUT)
            }
            val request = ActiveRequest()
            synchronized(activeLock) {
                active?.cancelNow()
                active = request
            }
            try {
                val executed = CoroutineScope(Dispatchers.IO).async {
                    execute(messages, remainingMs, request)
                }
                select<CoachLivreCloudRoundResult> {
                    executed.onAwait { it }
                    request.cancelSignal.onAwait {
                        executed.cancel()
                        CoachLivreCloudRoundResult.Failed(DeepSeekLivreFailure.CANCELLED)
                    }
                }
            } catch (cancelled: CancellationException) {
                request.cancelNow()
                throw cancelled
            } finally {
                synchronized(activeLock) {
                    if (active === request) active = null
                }
            }
        }

    private fun execute(
        messages: List<CloudMessage>,
        remainingMs: Long,
        request: ActiveRequest,
    ): CoachLivreCloudRoundResult {
        val deadlineAt = nowMillis() + remainingMs
        val boundedMs = remainingMs.coerceIn(1L, Int.MAX_VALUE.toLong()).toInt()
        if (request.cancelled.get()) {
            return CoachLivreCloudRoundResult.Failed(DeepSeekLivreFailure.CANCELLED)
        }
        val connection = openConnection(boundedMs, request)
            ?: return CoachLivreCloudRoundResult.Failed(DeepSeekLivreFailure.UNAVAILABLE)
        return try {
            performExchange(connection, messages, deadlineAt, request)
        } catch (cancelled: CancellationException) {
            request.cancelNow()
            throw cancelled
        } catch (error: IOException) {
            failureForIo(error, request, deadlineAt)
        } finally {
            request.reader = null
            request.input = null
            runCatching { connection.disconnect() }
            request.connection = null
        }
    }

    private fun openConnection(boundedMs: Int, request: ActiveRequest): HttpURLConnection? {
        val url = endpointUrlOrNull() ?: return null
        val connection = url.openConnection() as? HttpURLConnection ?: return null
        connection.requestMethod = "POST"
        connection.connectTimeout = minOf(connectTimeoutMs, boundedMs).coerceAtLeast(1)
        connection.readTimeout = minOf(readTimeoutMs, boundedMs).coerceAtLeast(1)
        connection.doOutput = true
        connection.setRequestProperty("Content-Type", "application/json")
        connection.setRequestProperty("X-Coach-Token", token)
        request.connection = connection
        return connection
    }

    private fun performExchange(
        connection: HttpURLConnection,
        messages: List<CloudMessage>,
        deadlineAt: Long,
        request: ActiveRequest,
    ): CoachLivreCloudRoundResult {
        if (request.cancelled.get()) {
            return CoachLivreCloudRoundResult.Failed(DeepSeekLivreFailure.CANCELLED)
        }
        val body = cloudLivreRequestBody(messages).toByteArray(Charsets.UTF_8)
        connection.outputStream.use { it.write(body) }
        val status = connection.responseCode
        if (request.cancelled.get()) {
            return CoachLivreCloudRoundResult.Failed(DeepSeekLivreFailure.CANCELLED)
        }
        if (status !in 200..299) {
            // Never read or expose the upstream/proxy error body.
            return CoachLivreCloudRoundResult.Failed(DeepSeekLivreFailure.HTTP, httpStatus = status)
        }
        val input = connection.inputStream
        request.input = input
        val reader = input.bufferedReader(Charsets.UTF_8)
        request.reader = reader
        return reader.use { parseNdjson(it, deadlineAt, request) }
    }

    private fun endpointUrlOrNull(): URL? {
        val endpoint = baseUrl.trimEnd('/') + LIVRE_CHAT_PATH
        val url = runCatching { URL(endpoint) }.getOrNull() ?: return null
        return if (url.protocol == "http" || url.protocol == "https") url else null
    }

    private fun failureForIo(
        error: IOException,
        request: ActiveRequest,
        deadlineAt: Long,
    ): CoachLivreCloudRoundResult = when {
        request.cancelled.get() -> CoachLivreCloudRoundResult.Failed(DeepSeekLivreFailure.CANCELLED)

        error is SocketTimeoutException -> CoachLivreCloudRoundResult.Failed(DeepSeekLivreFailure.TIMEOUT)

        nowMillis() > deadlineAt -> CoachLivreCloudRoundResult.Failed(DeepSeekLivreFailure.TIMEOUT)

        error is java.net.UnknownHostException -> CoachLivreCloudRoundResult.Failed(
            DeepSeekLivreFailure.UNAVAILABLE,
        )

        else -> CoachLivreCloudRoundResult.Failed(DeepSeekLivreFailure.IO)
    }

    private fun parseNdjson(
        reader: BufferedReader,
        deadlineAt: Long,
        request: ActiveRequest,
    ): CoachLivreCloudRoundResult {
        val text = StringBuilder()
        val calls = mutableListOf<CoachLivreCloudToolCall>()
        val callIds = mutableSetOf<String>()
        var terminal: CoachLivreCloudRoundResult? = null
        while (terminal == null) {
            val streamFailure = streamFailure(request, deadlineAt)
            if (streamFailure != null) {
                terminal = streamFailure
            } else {
                terminal = processLine(reader.readLine(), text, calls, callIds)
            }
        }
        return terminal
    }

    private fun processLine(
        line: String?,
        text: StringBuilder,
        calls: MutableList<CoachLivreCloudToolCall>,
        callIds: MutableSet<String>,
    ): CoachLivreCloudRoundResult? {
        if (line == null) return CoachLivreCloudRoundResult.Failed(DeepSeekLivreFailure.PROTOCOL)
        if (line.isBlank()) return null
        val event = parseEvent(line.trim())
        if (event == null) return CoachLivreCloudRoundResult.Failed(DeepSeekLivreFailure.PROTOCOL)
        return applyEvent(event, text, calls, callIds)
    }

    private fun streamFailure(request: ActiveRequest, deadlineAt: Long): CoachLivreCloudRoundResult.Failed? = when {
        request.cancelled.get() -> CoachLivreCloudRoundResult.Failed(DeepSeekLivreFailure.CANCELLED)
        nowMillis() > deadlineAt -> CoachLivreCloudRoundResult.Failed(DeepSeekLivreFailure.TIMEOUT)
        else -> null
    }

    private fun applyEvent(
        event: CoachLivreCloudEvent,
        text: StringBuilder,
        calls: MutableList<CoachLivreCloudToolCall>,
        callIds: MutableSet<String>,
    ): CoachLivreCloudRoundResult? = when (event) {
        is CoachLivreCloudEvent.TextDelta -> {
            text.append(event.text)
            null
        }

        is CoachLivreCloudEvent.ToolCalls -> {
            if (!appendToolCalls(calls, callIds, event.calls)) {
                CoachLivreCloudRoundResult.Failed(DeepSeekLivreFailure.PROTOCOL)
            } else {
                null
            }
        }

        is CoachLivreCloudEvent.Error -> CoachLivreCloudRoundResult.Failed(
            kind = DeepSeekLivreFailure.REMOTE,
            errorCode = event.code,
        )

        is CoachLivreCloudEvent.Done -> CoachLivreCloudRoundResult.Completed(
            text = text.toString(),
            toolCalls = calls.toList(),
            finishReason = event.finishReason,
            model = event.model,
            usage = event.usage,
        )
    }

    private fun appendToolCalls(
        calls: MutableList<CoachLivreCloudToolCall>,
        callIds: MutableSet<String>,
        incoming: List<CoachLivreCloudToolCall>,
    ): Boolean {
        for (call in incoming) {
            if (!callIds.add(call.id)) return false
            calls += call
        }
        return true
    }

    private fun parseEvent(line: String): CoachLivreCloudEvent? {
        val json = runCatching { JSONObject(line) }.getOrNull() ?: return null
        return when (json.opt("type") as? String) {
            "text_delta" -> parseTextDelta(json)
            "tool_calls" -> parseToolCalls(json)
            "done" -> parseDone(json)
            "error" -> parseError(json)
            else -> null
        }
    }

    private fun parseTextDelta(json: JSONObject): CoachLivreCloudEvent? {
        if (!json.hasExactKeys("type", "text")) return null
        val text = json.opt("text") as? String ?: return null
        return runCatching { CoachLivreCloudEvent.TextDelta(text) }.getOrNull()
    }

    private fun parseToolCalls(json: JSONObject): CoachLivreCloudEvent? {
        if (!json.hasExactKeys("type", "calls")) return null
        val array = json.opt("calls") as? JSONArray ?: return null
        if (array.length() == 0) return null
        val raw = (0 until array.length()).map { parseToolCall(array.opt(it)) }
        val calls = raw.filterNotNull().takeIf { it.size == raw.size }
        return calls
            ?.takeIf { list -> list.map { it.id }.distinct().size == list.size }
            ?.let { CoachLivreCloudEvent.ToolCalls(it) }
    }

    private fun parseToolCall(item: Any?): CoachLivreCloudToolCall? {
        val obj = item as? JSONObject ?: return null
        if (!obj.hasExactKeys("id", "name", "arguments")) return null
        val id = obj.opt("id") as? String ?: return null
        val name = obj.opt("name") as? String ?: return null
        val arguments = obj.opt("arguments") as? String ?: return null
        return runCatching { CoachLivreCloudToolCall(id = id, name = name, argumentsJson = arguments) }.getOrNull()
    }

    private fun parseDone(json: JSONObject): CoachLivreCloudEvent? {
        if (!json.hasExactKeys("type", "finish_reason", "model", "usage")) return null
        val finishWire = json.opt("finish_reason") as? String ?: return null
        val finishReason = CoachLivreCloudFinishReason.fromWire(finishWire) ?: return null
        val model = json.opt("model") as? String ?: return null
        if (model.isBlank()) return null
        val usage = json.opt("usage") as? JSONObject ?: return null
        if (!usage.hasExactKeys(
                "prompt_tokens",
                "completion_tokens",
                "prompt_cache_hit_tokens",
                "prompt_cache_miss_tokens",
                "total_tokens",
            )
        ) {
            return null
        }
        val promptTokens = usage.strictNonNegativeInt("prompt_tokens") ?: return null
        val completionTokens = usage.strictNonNegativeInt("completion_tokens") ?: return null
        val cacheHit = usage.strictNonNegativeInt("prompt_cache_hit_tokens") ?: return null
        val cacheMiss = usage.strictNonNegativeInt("prompt_cache_miss_tokens") ?: return null
        val total = usage.strictNonNegativeInt("total_tokens") ?: return null
        return CoachLivreCloudEvent.Done(
            finishReason = finishReason,
            model = model,
            usage = CoachLivreCloudUsage(
                promptTokens = promptTokens,
                completionTokens = completionTokens,
                promptCacheHitTokens = cacheHit,
                promptCacheMissTokens = cacheMiss,
                totalTokens = total,
            ),
        )
    }

    private fun parseError(json: JSONObject): CoachLivreCloudEvent? {
        if (!json.hasExactKeys("type", "code")) return null
        val wire = json.opt("code") as? String ?: return null
        val code = CoachLivreCloudErrorCode.fromWire(wire) ?: return null
        return CoachLivreCloudEvent.Error(code)
    }

    private fun JSONObject.hasExactKeys(vararg expected: String): Boolean =
        keys().asSequence().toSet() == expected.toSet()

    private fun JSONObject.strictNonNegativeInt(name: String): Int? {
        if (isNull(name)) return null
        val value = opt(name) as? Number ?: return null
        val double = value.toDouble()
        if (!double.isFinite()) return null
        if (double % 1.0 != 0.0) return null
        if (double < 0.0 || double > Int.MAX_VALUE) return null
        return value.toInt()
    }

    private fun cloudLivreRequestBody(messages: List<CloudMessage>): String =
        "{\"messages\":" + CloudMessageJson.encode(messages) + "}"

    companion object {
        const val LIVRE_CHAT_PATH: String = "/api/v1/coach/livre/chat"
        const val DEFAULT_CONNECT_TIMEOUT_MS: Int = 10_000
        const val DEFAULT_READ_TIMEOUT_MS: Int = 30_000
    }
}
