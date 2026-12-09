package com.meucoach.app.coach.litert

import android.os.SystemClock
import android.util.Log
import com.meucoach.app.BuildConfig
import com.meucoach.app.coach.CoachLocalRuntime
import com.meucoach.core.coach.contract.CoachAnalysisMode
import com.meucoach.core.coach.contract.CoachSystemPrompts
import com.meucoach.core.data.coach.CoachApi
import com.meucoach.core.data.coach.CoachKind
import com.meucoach.core.data.coach.CoachModelInfoProvider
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
    CoachLocalRuntime,
    CoachModelInfoProvider {
    private val inference = Mutex()

    override val modelId: String?
        get() = engine.modelId.takeIf { it.isNotBlank() && it != "unknown" }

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

    override suspend fun freeAnswer(prompt: CoachFreeAnswerPrompt): CoachRawResponse {
        val request = CoachLocalPrompts.freeAnswer(prompt)
        if (prompt.mode == CoachAnswerMode.CHAT) {
            return generate(request, chatTimeoutMs, prompt.mode.name)
        }
        val mode = if (prompt.mode == CoachAnswerMode.APPLY) {
            CoachAnalysisMode.APPLY
        } else {
            CoachAnalysisMode.ANALYSIS
        }
        val allowedPaces = prompt.facts.flatMap { it.numbers.paces }.toSet()
        return generate(request, analysisTimeoutMs, prompt.mode.name) { raw ->
            CoachLocalAnalysisAdapter.toCanonical(raw, mode, allowedPaces)
        }
    }

    override suspend fun warmUp() {
        engine.warmUp()
    }

    override fun close() {
        engine.close()
    }

    /**
     * One generation plus an optional shape repair. The first completion is
     * mapped to the canonical contract; a blank local field or malformed JSON
     * triggers a second, explicitly corrected completion within the same
     * deadline. The shared parser/validator sees only the final result.
     */
    private suspend fun generate(
        request: LocalCoachRequest,
        timeoutMs: Long,
        mode: String,
        adapt: ((String) -> String)? = null,
    ): CoachRawResponse {
        if (!inference.tryLock()) failure("coach local busy")
        try {
            val started = SystemClock.elapsedRealtime()
            val deadline = started + timeoutMs
            debugLastRawResponse = null
            val text = complete(request, deadline, mode, adapt)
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

    /**
     * Runs the first pass and, when the flat shape has a blank field, malformed
     * JSON or an unverified pace, one explicitly corrected pass. Both share
     * the same deadline; the shared parser/validator sees only the final text.
     */
    private suspend fun complete(
        request: LocalCoachRequest,
        deadline: Long,
        mode: String,
        adapt: ((String) -> String)?,
    ): String {
        var raw = generateText(request, deadline, mode)
        debugLastRawResponse = raw
        if (adapt == null) return raw
        return try {
            adapt(raw)
        } catch (shape: LocalAnalysisShapeException) {
            if (deadline - SystemClock.elapsedRealtime() <= 0) failure("coach local timeout", shape)
            Log.w(TAG, "transport=local mode=$mode repair=1")
            raw = generateText(repair(request), deadline, mode)
            try {
                adapt(raw)
            } catch (again: LocalAnalysisShapeException) {
                debugLastRawResponse = raw
                logInvalid(raw, mode)
                failure("coach local invalid response", again)
            }
        }
    }

    /**
     * One text pass, retried once with a different seed when the native
     * runtime throws. The first attempt is always seed 42; the retry is only
     * for a native/sampler failure, never for a validator rejection.
     */
    private suspend fun generateText(request: LocalCoachRequest, deadline: Long, mode: String): String {
        val firstRemaining = deadline - SystemClock.elapsedRealtime()
        if (firstRemaining <= 0) failure("coach local timeout")
        return try {
            runGeneration(request, firstRemaining, mode)
        } catch (runtime: LocalRuntimeFailure) {
            val retryRemaining = deadline - SystemClock.elapsedRealtime()
            if (retryRemaining <= 0) throw runtime
            Log.w(TAG, "transport=local mode=$mode retry=seed")
            runGeneration(request.copy(seed = request.seed + 1), retryRemaining, mode)
        }
    }

    private suspend fun runGeneration(request: LocalCoachRequest, timeoutMs: Long, mode: String): String = try {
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
        if (BuildConfig.DEBUG) {
            val causes = generateSequence(error.cause) { it.cause }
                .joinToString(" <- ") { it.javaClass.simpleName }
            Log.w(
                TAG,
                "runtime failure frames=" +
                    error.stackTrace.take(8).joinToString(" <- ") { frame ->
                        "${frame.className}.${frame.methodName}:${frame.lineNumber}"
                    } + " causes=$causes",
            )
        }
        throw LocalRuntimeFailure(error)
    }

    private fun repair(request: LocalCoachRequest): LocalCoachRequest = request.copy(
        systemInstruction = request.systemInstruction + "\n\n" + CoachSystemPrompts.LOCAL_REPAIR,
    )

    private fun failure(message: String, cause: Throwable? = null): Nothing = throw IOException(message, cause)

    private fun parse(raw: String): CoachRawResponse {
        val text = raw.trim()
        val candidate = jsonCandidate(text)
        val parsed = parseCandidate(text) ?: candidate?.let(::parseCandidate)
        if (parsed == null) logInvalid(text, null)
        return parsed ?: throw IOException("coach local invalid response")
    }

    private fun parseCandidate(text: String): CoachRawResponse? = runCatching { HttpCoachApi.parse(text) }.getOrNull()

    private fun jsonCandidate(text: String): String? = CoachLocalAnalysisAdapter.jsonCandidate(text)

    /** Structure only: no prompt or generated text in the log. */
    private fun logInvalid(text: String, mode: String?) {
        Log.w(
            TAG,
            "invalid response mode=$mode chars=${text.length} starts=${text.firstOrNull()} " +
                "ends=${text.lastOrNull()} sections=${text.contains("\"sections\"")} " +
                "facts=${text.contains("\"factsUsed\"")} title=${text.contains("\"title\"")} " +
                "body=${text.contains("\"body\"")}",
        )
    }

    private companion object {
        const val TAG = "MeuCoachLocalCoach"
    }
}

/**
 * Native generation failure that may be worth one seed retry. It stays an
 * [IOException] for the routing fallback once the transport gives up.
 */
private class LocalRuntimeFailure(cause: Throwable) : IOException("coach local runtime failure", cause)
