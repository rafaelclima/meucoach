package com.meucoach.app.coach.litert

import android.os.SystemClock
import android.util.Log
import com.meucoach.app.coach.CoachLocalRuntime
import com.meucoach.core.data.coach.CoachApi
import com.meucoach.core.data.coach.CoachKind
import com.meucoach.core.data.coach.HttpCoachApi
import com.meucoach.core.domain.coach.CoachAnswerMode
import com.meucoach.core.domain.coach.CoachFreeAnswerPrompt
import com.meucoach.core.domain.coach.CoachPrompt
import com.meucoach.core.domain.coach.CoachRawResponse
import com.meucoach.core.domain.coach.CoachReviewPrompt
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.withTimeout
import java.io.IOException

/**
 * Local `CoachApi` over LiteRT-LM (L3, ADR 0084 D1/D2).
 *
 * It asks for the same JSON contract as the proxy and parses it with
 * [HttpCoachApi.parse], so the same validator, fallback and motor authority
 * apply. One inference runs at a time: a concurrent call fails with
 * [IOException] and `RoutingCoachApi` falls back to the proxy instead of
 * racing two conversations on one engine.
 *
 * Logs only transport/model/backend/latency/chars/metrics/validity — never
 * prompt or generated text.
 */
class LiteRtCoachApi(
    private val engine: LocalCoachEngine,
    private val chatTimeoutMs: Long = 30_000,
    private val analysisTimeoutMs: Long = 120_000,
) : CoachApi,
    CoachLocalRuntime {
    private val inference = Mutex()

    override val lastMetrics: LocalCoachMetrics?
        get() = engine.lastMetrics

    /**
     * Raw text of the last generation, for the debug-only eval to capture a
     * malformed response. Never logged or persisted by production code.
     */
    internal var debugLastRawResponse: String? = null
        private set

    override suspend fun explain(prompt: CoachPrompt, kind: CoachKind): CoachRawResponse =
        generate(CoachLocalPrompts.explain(prompt, kind), chatTimeoutMs, CoachAnswerMode.CHAT.name)

    override suspend fun review(prompt: CoachReviewPrompt): CoachRawResponse =
        generate(CoachLocalPrompts.review(prompt), chatTimeoutMs, CoachAnswerMode.CHAT.name)

    override suspend fun freeAnswer(prompt: CoachFreeAnswerPrompt): CoachRawResponse = generate(
        CoachLocalPrompts.freeAnswer(prompt),
        if (prompt.mode == CoachAnswerMode.CHAT) chatTimeoutMs else analysisTimeoutMs,
        prompt.mode.name,
    )

    override suspend fun warmUp() {
        engine.warmUp()
    }

    override fun close() {
        engine.close()
    }

    private suspend fun generate(request: LocalCoachRequest, timeoutMs: Long, mode: String): CoachRawResponse {
        if (!inference.tryLock()) failure("coach local busy")
        try {
            debugLastRawResponse = null
            val started = SystemClock.elapsedRealtime()
            val text = try {
                withTimeout(timeoutMs) {
                    val builder = StringBuilder()
                    engine.generate(request).collect { chunk -> builder.append(chunk) }
                    builder.toString()
                }
            } catch (timeout: TimeoutCancellationException) {
                Log.w(TAG, "transport=local mode=$mode error=timeout timeoutMs=$timeoutMs")
                failure("coach local timeout", timeout)
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (error: Throwable) {
                // Native/driver failures are not IOExceptions by themselves,
                // but the routing contract needs them to fall back to proxy.
                // Log only the class: never prompt or generated text.
                Log.w(TAG, "transport=local mode=$mode error=${error.javaClass.simpleName}")
                failure("coach local runtime failure", error)
            }
            debugLastRawResponse = text
            val response = parse(text)
            val metrics = engine.lastMetrics
            val metricsLog = metrics?.let {
                " ttftMs=${it.timeToFirstTokenMs} prefillTokens=${it.prefillTokens} " +
                    "decodeTokens=${it.decodeTokens} decodeTokPerSec=${it.decodeTokensPerSecond.toInt()} " +
                    "contextTokens=${it.contextTokens}/${it.maxContextTokens}"
            }.orEmpty()
            Log.i(
                TAG,
                "transport=local model=${engine.modelId} mode=$mode backend=${engine.backend} " +
                    "latencyMs=${SystemClock.elapsedRealtime() - started} chars=${text.length}" +
                    metricsLog,
            )
            return response
        } finally {
            inference.unlock()
        }
    }

    private fun failure(message: String, cause: Throwable? = null): Nothing = throw IOException(message, cause)

    private fun parse(raw: String): CoachRawResponse {
        val text = raw.trim()
        val candidate = jsonCandidate(text)
        val parsed = parseCandidate(text) ?: candidate?.let(::parseCandidate)
        if (parsed == null) {
            // Structure only: no prompt or generated text in the log.
            Log.w(
                TAG,
                "invalid response chars=${text.length} starts=${text.firstOrNull()} ends=${text.lastOrNull()} " +
                    "sections=${text.contains("\"sections\"")} facts=${text.contains("\"factsUsed\"")} " +
                    "title=${text.contains("\"title\"")} body=${text.contains("\"body\"")}",
            )
        }
        return parsed ?: throw IOException("coach local invalid response")
    }

    private fun parseCandidate(text: String): CoachRawResponse? = runCatching { HttpCoachApi.parse(text) }.getOrNull()

    private fun jsonCandidate(text: String): String? {
        val start = text.indexOf('{')
        val end = text.lastIndexOf('}')
        if (start < 0 || end <= start) return null
        return text.substring(start, end + 1)
    }

    private companion object {
        const val TAG = "MeuCoachLocalCoach"
    }
}
