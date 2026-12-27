package com.meucoach.app.coach.cloud

import android.os.SystemClock
import android.util.Log
import com.meucoach.app.coach.litert.CoachLivreAnswerEngine
import com.meucoach.app.coach.litert.CoachLivreErrorKind
import com.meucoach.app.coach.litert.CoachLivreEvent
import com.meucoach.app.coach.litert.CoachLivreResultRenderer
import com.meucoach.app.coach.litert.CoachLivreTurnRequest
import com.meucoach.core.coach.contract.CoachLivreCloudErrorCode
import com.meucoach.core.coach.contract.CoachLivreCloudEvent
import com.meucoach.core.coach.contract.CoachLivreCloudFinishReason
import com.meucoach.core.coach.contract.CoachLivreCloudToolCall
import com.meucoach.core.coach.contract.CoachLivreCloudUsage
import com.meucoach.core.coach.contract.CoachLivreTools
import com.meucoach.core.domain.coach.CoachProvenance
import com.meucoach.core.domain.coach.chat.CloudContextBudget
import com.meucoach.core.domain.coach.chat.CloudContextPlanner
import com.meucoach.core.domain.coach.chat.CloudFact
import com.meucoach.core.domain.coach.chat.CloudGroundingFacts
import com.meucoach.core.domain.coach.chat.CloudMessage
import com.meucoach.core.domain.coach.chat.CloudPassback
import com.meucoach.core.domain.coach.chat.CoachLoopDecision
import com.meucoach.core.domain.coach.chat.CoachToolArguments
import com.meucoach.core.domain.coach.chat.CoachToolCall
import com.meucoach.core.domain.coach.chat.CoachToolLoopPolicy
import com.meucoach.core.domain.coach.chat.CoachToolLoopState
import com.meucoach.core.domain.coach.chat.CoachToolValidation
import com.meucoach.core.domain.coach.chat.CoachTraceEntry
import com.meucoach.core.domain.coach.chat.CoachTracePolicy
import com.meucoach.core.domain.coach.gateway.CoachDataGateway
import com.meucoach.core.domain.coach.gateway.GatewayMeta
import com.meucoach.core.domain.coach.gateway.GatewayResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.FlowCollector
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject

/**
 * Named seam of the buffered final turn (P0-1): it receives only text already
 * reviewed by the deterministic D-03 [CoachGroundingGuard] (or its suppression)
 * and runs before any `Generating`/`TextDelta`/`Done`. Production uses the
 * identity; tests can observe or transform the gated text.
 */
fun interface CoachLivreFinalTurnGate {
    fun gate(text: String, grounding: CloudGroundingFacts): String
}

/**
 * Native function-calling engine of the cloud Coach Livre (ADR 0099 §2.3,
 * CP-04a2/CP-04b): one model call per round through [CoachLivreCloudClient]
 * streaming NDJSON deltas into memory, no separate planner. Each tool call is
 * parsed and validated by [CoachToolArguments] (the authority); invalid/unknown
 * calls never execute and receive a field-named structured error as their
 * paired tool response, counting against [CoachToolLoopPolicy]. Valid calls
 * execute read-only on [CoachDataGateway] in deterministic order, emit only
 * structural events and accumulate [CoachTracePolicy] entries. Every
 * assistant/tool round is passed back through the closed [CloudMessage]
 * schema; tool-round text never becomes a visible `TextDelta`. The final stop
 * turn stays buffered until `done` arrives and passes through
 * [CoachLivreFinalTurnGate], then emits `Generating`, deterministic local
 * `TextDelta` chunks and one `Done` (with the `model` returned in the proxy
 * `done` event as real provenance). CP-06a: the calibrated [CloudContextBudget]
 * plans the stable prefix and is enforced on every loop round as the plan
 * base plus verbatim passback; provider `usage` (prompt/completion, real
 * cache hit/miss counters, latency) is logged structurally as the cache
 * evidence (cache remains best-effort, never proven by string comparison).
 * CP-07: the buffered final turn is reviewed by [CoachGroundingGuard] before
 * any visible event. Divergence triggers at most one repair request over the
 * same closed `messages` protocol (sharing the total deadline, the context
 * budget, the 4-round cap and the accumulated usage; repair never executes
 * tools and counts as one request/round); if it persists, divergent sentences
 * are suppressed with the deterministic closing or the run fails with a typed
 * error when nothing remains. Trace, facts, `factsTruncated` and structural
 * logs are preserved; no payload, argument, result, raw number or token is
 * ever logged.
 */
class DeepSeekCoachLivreEngine(
    private val client: CoachLivreCloudClient,
    private val gateway: CoachDataGateway,
    private val nowMillis: () -> Long = { SystemClock.elapsedRealtime() },
    private val budget: CloudContextBudget = CloudContextBudget(),
    private val finalTurnGate: CoachLivreFinalTurnGate = CoachLivreFinalTurnGate { text, _ -> text },
    override val modelId: String = DEFAULT_MODEL_ID,
) : CoachLivreAnswerEngine {
    private val inference = Mutex()

    @Volatile
    private var cancelRequested = false

    override suspend fun warmUp() = Unit

    override fun cancel() {
        cancelRequested = true
        client.cancel()
    }

    override fun answer(request: CoachLivreTurnRequest): Flow<CoachLivreEvent> = flow {
        if (!inference.tryLock()) {
            emit(CoachLivreEvent.Error(CoachLivreErrorKind.BUSY))
            return@flow
        }
        try {
            runAnswer(request)
        } finally {
            inference.unlock()
        }
    }

    private suspend fun FlowCollector<CoachLivreEvent>.runAnswer(request: CoachLivreTurnRequest) {
        cancelRequested = false
        emit(CoachLivreEvent.Preparing)
        val plan = CloudContextPlanner.plan(
            conversation = request.conversation,
            snapshot = request.snapshot,
            question = request.question,
            budget = budget,
        )
        Log.i(
            TAG,
            "livre cloud context historyIncluded=${plan.historyIncluded} historyDropped=${plan.historyDropped} " +
                "promptTokens=${plan.estimatedPromptTokens} totalTokens=${plan.estimatedTotalTokens} " +
                "fits=${plan.fits}",
        )
        if (!plan.fits) {
            emit(CoachLivreEvent.Error(CoachLivreErrorKind.CONTEXT_OVERFLOW))
            return
        }
        val run = CloudAnswerRun(request, plan.messages, nowMillis())
        try {
            runLoop(run)
        } catch (cancelled: CancellationException) {
            if (cancelRequested) emit(CoachLivreEvent.Cancelled) else throw cancelled
        } catch (error: Exception) {
            Log.w(TAG, "livre cloud error=${error.javaClass.simpleName}")
            if (cancelRequested) emit(CoachLivreEvent.Cancelled) else emitFailureKind(CoachLivreErrorKind.INFERENCE)
        }
    }

    private suspend fun FlowCollector<CoachLivreEvent>.runLoop(run: CloudAnswerRun) {
        while (true) {
            if (stopForCancellationOrDeadline(run)) return
            val roundNumber = run.requestIndex + 1
            emit(CoachLivreEvent.Planning(roundNumber))
            val messages = run.messagesForRound()
            if (!CloudContextPlanner.fitsInBudget(messages, budget)) {
                Log.w(TAG, "livre cloud error=CONTEXT_OVERFLOW round=$roundNumber")
                emitFailureKind(CoachLivreErrorKind.CONTEXT_OVERFLOW)
                break
            }
            val exchange = sendRound(run, roundNumber, messages)
            if (stopForCancellationOrDeadline(run)) return
            when (val result = exchange.result) {
                is CoachLivreCloudRoundResult.Failed -> {
                    emitFailure(result)
                    return
                }

                is CoachLivreCloudRoundResult.Completed -> {
                    if (handleCompleted(run, result, exchange.streamedText)) return
                }
            }
        }
    }

    private suspend fun FlowCollector<CoachLivreEvent>.handleCompleted(
        run: CloudAnswerRun,
        result: CoachLivreCloudRoundResult.Completed,
        streamedText: String,
    ): Boolean = when (result.finishReason) {
        CoachLivreCloudFinishReason.STOP -> {
            emitFinalAnswer(run, result, streamedText)
            true
        }

        CoachLivreCloudFinishReason.TOOL_CALLS -> when {
            result.toolCalls.isEmpty() -> {
                Log.w(TAG, "livre cloud error=protocol")
                emitFailureKind(CoachLivreErrorKind.INFERENCE)
                true
            }

            !canProcessToolRound(run) -> true

            else -> !processToolRound(run, result, streamedText)
        }

        else -> {
            Log.w(TAG, "livre cloud finishReason=${result.finishReason.wire}")
            emitFailureKind(CoachLivreErrorKind.INFERENCE)
            true
        }
    }

    private suspend fun FlowCollector<CoachLivreEvent>.sendRound(
        run: CloudAnswerRun,
        roundNumber: Int,
        messages: List<CloudMessage>,
    ): RoundExchange {
        val remaining = remainingMillis(run)
        if (remaining <= 0L) {
            return RoundExchange(CoachLivreCloudRoundResult.Failed(DeepSeekLivreFailure.TIMEOUT), "")
        }
        run.requestIndex = roundNumber
        val startedAt = nowMillis()
        val streamed = StringBuilder()
        val deferred = CoroutineScope(Dispatchers.IO).async {
            client.send(messages, remaining) { event ->
                if (event is CoachLivreCloudEvent.TextDelta) streamed.append(event.text)
            }
        }
        val outcome = withTimeoutOrNull(remaining) { deferred.await() }
        if (outcome == null) {
            client.cancel()
            deferred.cancel()
            return RoundExchange(
                CoachLivreCloudRoundResult.Failed(
                    kind = if (cancelRequested) DeepSeekLivreFailure.CANCELLED else DeepSeekLivreFailure.TIMEOUT,
                ),
                "",
            )
        }
        val elapsedMs = (nowMillis() - startedAt).coerceAtLeast(0L)
        logRound(roundNumber, outcome, elapsedMs)
        if (outcome is CoachLivreCloudRoundResult.Completed) run.addUsage(outcome.usage)
        val collected = if (outcome is CoachLivreCloudRoundResult.Completed) {
            streamed.toString().ifEmpty { outcome.text }
        } else {
            ""
        }
        return RoundExchange(outcome, collected)
    }

    private suspend fun FlowCollector<CoachLivreEvent>.processToolRound(
        run: CloudAnswerRun,
        result: CoachLivreCloudRoundResult.Completed,
        streamedText: String,
    ): Boolean {
        val assistant = buildAssistant(streamedText, result.toolCalls) ?: return protocolFailure()
        run.passback += assistant
        val results = linkedMapOf<String, String>()
        for (call in result.toolCalls) {
            val content = processToolCall(run, call) ?: return false
            results[call.id] = content
        }
        val tools = runCatching { CloudPassback.pairToolResults(assistant, results) }.getOrNull()
        if (tools == null) return protocolFailure()
        run.passback += tools
        return afterToolRound(run)
    }

    private suspend fun FlowCollector<CoachLivreEvent>.afterToolRound(run: CloudAnswerRun): Boolean {
        if (cancelRequested) {
            emit(CoachLivreEvent.Cancelled)
            return false
        }
        run.loopState = CoachToolLoopPolicy.registerRound(run.loopState)
        val decision = CoachToolLoopPolicy.afterRound(
            run.loopState.copy(cancelled = cancelRequested),
            nowMillis(),
        )
        return when (decision) {
            CoachLoopDecision.CONTINUE, CoachLoopDecision.SPEAK -> true

            CoachLoopDecision.STOP_CANCELLED -> {
                emit(CoachLivreEvent.Cancelled)
                false
            }

            CoachLoopDecision.STOP_DEADLINE -> {
                Log.w(TAG, "livre cloud error=TIMEOUT")
                emitFailureKind(CoachLivreErrorKind.TIMEOUT)
                false
            }

            CoachLoopDecision.STOP_MAX_CALLS,
            CoachLoopDecision.STOP_MAX_ROUNDS,
            -> {
                Log.w(TAG, "livre cloud limit=$decision")
                emitFailureKind(CoachLivreErrorKind.INFERENCE)
                false
            }
        }
    }

    private suspend fun FlowCollector<CoachLivreEvent>.protocolFailure(): Boolean {
        Log.w(TAG, "livre cloud error=protocol")
        emitFailureKind(CoachLivreErrorKind.INFERENCE)
        return false
    }

    private suspend fun FlowCollector<CoachLivreEvent>.processToolCall(
        run: CloudAnswerRun,
        call: CoachLivreCloudToolCall,
    ): String? {
        if (cancelRequested) {
            emit(CoachLivreEvent.Cancelled)
            return null
        }
        val decision = CoachToolLoopPolicy.canCall(run.loopState, nowMillis())
        if (decision != CoachLoopDecision.CONTINUE) return handleCallDecision(run, call.name, decision)
        val arguments = parseArguments(call.argumentsJson)
        if (arguments == null) {
            logInvalidTool(call.name)
            return recordFailedCall(
                run = run,
                toolName = call.name,
                content = invalidToolContent(call.name, listOf(ARGUMENTS_FIELD_ERROR)),
                countCall = true,
            )
        }
        return when (val validation = CoachToolArguments.validate(call.name, arguments)) {
            is CoachToolValidation.Invalid -> {
                logInvalidTool(call.name)
                val errors = validation.errors.ifEmpty { listOf(DEFAULT_INVALID_ERROR) }
                recordFailedCall(
                    run = run,
                    toolName = call.name,
                    content = invalidToolContent(call.name, errors),
                    countCall = true,
                )
            }

            is CoachToolValidation.Valid -> executeValidCall(run, validation.call)
        }
    }

    private suspend fun FlowCollector<CoachLivreEvent>.handleCallDecision(
        run: CloudAnswerRun,
        toolName: String,
        decision: CoachLoopDecision,
    ): String? = when (decision) {
        CoachLoopDecision.STOP_CANCELLED -> {
            emit(CoachLivreEvent.Cancelled)
            null
        }

        CoachLoopDecision.STOP_DEADLINE -> {
            Log.w(TAG, "livre cloud error=TIMEOUT")
            emitFailureKind(CoachLivreErrorKind.TIMEOUT)
            null
        }

        CoachLoopDecision.STOP_MAX_CALLS,
        CoachLoopDecision.STOP_MAX_ROUNDS,
        CoachLoopDecision.SPEAK,
        -> recordFailedCall(run, toolName, limitToolContent(toolName), countCall = false)

        CoachLoopDecision.CONTINUE -> recordFailedCall(
            run,
            toolName,
            invalidToolContent(toolName, listOf(DEFAULT_INVALID_ERROR)),
            countCall = false,
        )
    }

    private fun recordFailedCall(run: CloudAnswerRun, toolName: String, content: String, countCall: Boolean): String {
        if (countCall) run.loopState = CoachToolLoopPolicy.registerCall(run.loopState)
        run.facts += CloudFact(tool = toolName, content = content, failed = true)
        return content
    }

    private suspend fun FlowCollector<CoachLivreEvent>.executeValidCall(
        run: CloudAnswerRun,
        call: CoachToolCall,
    ): String? {
        emit(CoachLivreEvent.ToolStarted(call.tool))
        val startedAt = nowMillis()
        val result: GatewayResult<*> = try {
            executeGateway(call)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            Log.w(TAG, "livre cloud tool=${call.tool} error=${error.javaClass.simpleName}")
            GatewayResult<Any?>(null, GatewayMeta(count = 0, available = false)) as GatewayResult<*>
        }
        run.loopState = CoachToolLoopPolicy.registerCall(run.loopState)
        run.trace += CoachTracePolicy.entry(call, result.meta)
        if (result.meta.truncated) run.factsTruncated = true
        val rendered = CoachLivreResultRenderer.render(call.tool, result, run.request.snapshot.date)
        val capped = capFactContent(run, rendered)
        if (capped.truncated) run.factsTruncated = true
        emit(CoachLivreEvent.ToolFinished(call.tool, result.meta.count, result.meta.truncated))
        run.facts += CloudFact(
            tool = call.tool,
            content = capped.content,
            failed = !result.meta.available,
            truncated = result.meta.truncated || capped.truncated,
        )
        Log.i(
            TAG,
            "livre cloud tool=${call.tool} count=${result.meta.count} truncated=${result.meta.truncated} " +
                "latencyMs=${(nowMillis() - startedAt).coerceAtLeast(0L)}",
        )
        return capped.content
    }

    private suspend fun FlowCollector<CoachLivreEvent>.emitFinalAnswer(
        run: CloudAnswerRun,
        result: CoachLivreCloudRoundResult.Completed,
        streamedText: String,
    ) {
        if (result.toolCalls.isNotEmpty()) {
            Log.w(TAG, "livre cloud error=protocol")
            emitFailureKind(CoachLivreErrorKind.INFERENCE)
            return
        }
        if (streamedText.isBlank()) {
            Log.w(TAG, "livre cloud error=empty")
            emitFailureKind(CoachLivreErrorKind.INFERENCE)
            return
        }
        val grounding = CloudGroundingFacts(
            question = run.request.question,
            facts = run.facts.toList(),
            contextDates = CoachLivreGroundingTurn.contextAnchorDates(run.request.snapshot.date),
        )
        when (val guarded = guardFinalTurn(run, streamedText, result.model, grounding)) {
            is GuardedFinal.Cancelled -> emit(CoachLivreEvent.Cancelled)
            is GuardedFinal.Failure -> emitFailureKind(guarded.kind)
            is GuardedFinal.Text -> emitGuardedText(run, guarded, grounding)
        }
    }

    private suspend fun FlowCollector<CoachLivreEvent>.emitGuardedText(
        run: CloudAnswerRun,
        guarded: GuardedFinal.Text,
        grounding: CloudGroundingFacts,
    ) {
        val gated = finalTurnGate.gate(guarded.text, grounding)
        if (gated.isBlank()) {
            Log.w(TAG, "livre cloud error=suppressed")
            emitFailureKind(CoachLivreErrorKind.INFERENCE)
            return
        }
        if (cancelRequested) {
            emit(CoachLivreEvent.Cancelled)
            return
        }
        emit(CoachLivreEvent.Generating)
        for (chunk in splitFinalText(gated)) {
            if (cancelRequested) {
                emit(CoachLivreEvent.Cancelled)
                return
            }
            emit(CoachLivreEvent.TextDelta(chunk))
        }
        if (cancelRequested) {
            emit(CoachLivreEvent.Cancelled)
            return
        }
        val provenance = CoachProvenance(CoachProvenance.TRANSPORT_PROXY, guarded.model)
        emit(
            CoachLivreEvent.Done(
                text = gated,
                trace = run.trace.toList(),
                factsTruncated = run.factsTruncated,
                provenance = provenance,
            ),
        )
        Log.i(
            TAG,
            "livre cloud done requests=${run.requestIndex} rounds=${run.loopState.rounds} " +
                "chars=${gated.length} trace=${run.trace.size} factsTruncated=${run.factsTruncated} " +
                "promptTokens=${run.promptTokens} completionTokens=${run.completionTokens} " +
                "cacheHitTokens=${run.cacheHitTokens} cacheMissTokens=${run.cacheMissTokens} " +
                "totalTokens=${run.totalTokens}",
        )
    }

    private suspend fun FlowCollector<CoachLivreEvent>.guardFinalTurn(
        run: CloudAnswerRun,
        originalText: String,
        originalModel: String,
        grounding: CloudGroundingFacts,
    ): GuardedFinal = CoachLivreGroundingTurn.guardFinalTurn(
        originalText = originalText,
        originalModel = originalModel,
        grounding = grounding,
        context = GroundingTurnContext(
            rounds = run.loopState.rounds,
            requestIndex = run.requestIndex,
            remainingMs = remainingMillis(run),
            budget = budget,
            baseMessages = run.messagesForRound(),
            onRepairRound = { run.loopState = CoachToolLoopPolicy.registerRound(run.loopState) },
            sendRepair = { messages, roundNumber ->
                repairOutcome(sendRound(run, roundNumber, messages))
            },
        ),
    )

    private fun repairOutcome(exchange: RoundExchange): CloudRepairOutcome {
        if (cancelRequested) return CloudRepairOutcome.Cancelled
        return when (val result = exchange.result) {
            is CoachLivreCloudRoundResult.Failed -> {
                val kind = failureKind(result)
                if (kind == null) CloudRepairOutcome.Cancelled else CloudRepairOutcome.Failed(kind)
            }

            is CoachLivreCloudRoundResult.Completed -> when {
                result.finishReason != CoachLivreCloudFinishReason.STOP ||
                    result.toolCalls.isNotEmpty() ||
                    exchange.streamedText.isBlank() -> CloudRepairOutcome.Failed(CoachLivreErrorKind.INFERENCE)

                else -> CloudRepairOutcome.Completed(exchange.streamedText, result.model)
            }
        }
    }

    private fun splitFinalText(text: String): List<String> {
        if (text.length <= FINAL_DELTA_CHARS) return listOf(text)
        val chunks = mutableListOf<String>()
        var start = 0
        while (start < text.length) {
            var end = minOf(start + FINAL_DELTA_CHARS, text.length)
            if (end < text.length) {
                val space = text.lastIndexOf(' ', end - 1)
                if (space > start) end = space + 1
            }
            while (end < text.length && end > start + 1 && splitsSurrogatePair(text, end)) {
                end -= 1
            }
            chunks += text.substring(start, end)
            start = end
        }
        return chunks
    }

    private fun splitsSurrogatePair(text: String, end: Int): Boolean =
        Character.isHighSurrogate(text[end - 1]) && Character.isLowSurrogate(text[end])

    private suspend fun FlowCollector<CoachLivreEvent>.canProcessToolRound(run: CloudAnswerRun): Boolean {
        val decision = CoachToolLoopPolicy.canCall(
            run.loopState.copy(cancelled = cancelRequested),
            nowMillis(),
        )
        return when (decision) {
            CoachLoopDecision.CONTINUE -> true

            CoachLoopDecision.STOP_CANCELLED -> {
                emit(CoachLivreEvent.Cancelled)
                false
            }

            CoachLoopDecision.STOP_DEADLINE -> {
                Log.w(TAG, "livre cloud error=TIMEOUT")
                emitFailureKind(CoachLivreErrorKind.TIMEOUT)
                false
            }

            CoachLoopDecision.STOP_MAX_CALLS,
            CoachLoopDecision.STOP_MAX_ROUNDS,
            CoachLoopDecision.SPEAK,
            -> {
                Log.w(TAG, "livre cloud limit=$decision")
                emitFailureKind(CoachLivreErrorKind.INFERENCE)
                false
            }
        }
    }

    private suspend fun FlowCollector<CoachLivreEvent>.stopForCancellationOrDeadline(run: CloudAnswerRun): Boolean {
        if (cancelRequested) {
            emit(CoachLivreEvent.Cancelled)
            return true
        }
        if (remainingMillis(run) <= 0L) {
            Log.w(TAG, "livre cloud error=TIMEOUT")
            emitFailureKind(CoachLivreErrorKind.TIMEOUT)
            return true
        }
        return false
    }

    private suspend fun FlowCollector<CoachLivreEvent>.emitFailure(failed: CoachLivreCloudRoundResult.Failed) {
        val kind = failureKind(failed)
        if (kind == null) {
            emit(CoachLivreEvent.Cancelled)
        } else {
            emitFailureKind(kind)
        }
    }

    private suspend fun FlowCollector<CoachLivreEvent>.emitFailureKind(kind: CoachLivreErrorKind) {
        emit(CoachLivreEvent.Error(kind))
    }

    private fun failureKind(failed: CoachLivreCloudRoundResult.Failed): CoachLivreErrorKind? = when {
        cancelRequested -> null

        failed.kind == DeepSeekLivreFailure.CANCELLED -> null

        failed.errorCode == CoachLivreCloudErrorCode.CANCELLED -> null

        failed.kind == DeepSeekLivreFailure.TIMEOUT -> CoachLivreErrorKind.TIMEOUT

        failed.errorCode == CoachLivreCloudErrorCode.TIMEOUT -> CoachLivreErrorKind.TIMEOUT

        failed.kind == DeepSeekLivreFailure.HTTP &&
            (failed.httpStatus == 408 || failed.httpStatus == 504) -> CoachLivreErrorKind.TIMEOUT

        failed.kind == DeepSeekLivreFailure.UNAVAILABLE -> CoachLivreErrorKind.MODEL_UNAVAILABLE

        else -> CoachLivreErrorKind.INFERENCE
    }

    private fun buildAssistant(text: String, calls: List<CoachLivreCloudToolCall>): CloudMessage.Assistant? =
        runCatching {
            val content = text.takeIf { it.isNotEmpty() }
            CloudMessage.Assistant(content = content, toolCalls = calls)
        }.getOrNull()

    private fun remainingMillis(run: CloudAnswerRun): Long =
        CoachToolLoopPolicy.TOTAL_DEADLINE_MS - (nowMillis() - run.startedAtMillis)

    private fun parseArguments(raw: String): Map<String, Any?>? {
        val root = runCatching { JSONObject(raw) }.getOrNull() ?: return null
        return root.toValueMap()
    }

    private fun JSONObject.toValueMap(): Map<String, Any?> {
        val result = linkedMapOf<String, Any?>()
        keys().forEach { key -> result[key] = opt(key).toPlainValue() }
        return result
    }

    private fun Any?.toPlainValue(): Any? = when (this) {
        null, JSONObject.NULL -> null
        is JSONObject -> toValueMap()
        is JSONArray -> (0 until length()).map { opt(it).toPlainValue() }
        else -> this
    }

    private fun invalidToolContent(tool: String, errors: List<String>): String = JSONObject()
        .put("error", "invalid_tool_call")
        .put("tool", tool)
        .put("issues", JSONArray(errors))
        .toString()

    private fun limitToolContent(tool: String): String = JSONObject()
        .put("error", "tool_call_limit_reached")
        .put("tool", tool)
        .put("issues", JSONArray(listOf(LIMIT_CALLS_ERROR)))
        .toString()

    private fun capFactContent(run: CloudAnswerRun, content: String): CappedContent {
        val remaining = (CLOUD_FACT_MAX_CHARS - run.factCharsUsed).coerceAtLeast(0)
        if (content.length <= remaining) {
            run.factCharsUsed += content.length
            return CappedContent(content, truncated = false)
        }
        val keep = (remaining - FACT_CUT_MARKER.length - 1).coerceAtLeast(0)
        val capped = if (keep > 0) content.take(keep) + "\n" + FACT_CUT_MARKER else FACT_CUT_MARKER
        run.factCharsUsed = CLOUD_FACT_MAX_CHARS
        return CappedContent(capped, truncated = true)
    }

    private fun logRound(roundNumber: Int, result: CoachLivreCloudRoundResult, elapsedMs: Long) {
        when (result) {
            is CoachLivreCloudRoundResult.Completed -> Log.i(
                TAG,
                "livre cloud round=$roundNumber status=ok finishReason=${result.finishReason.wire} " +
                    "chars=${result.text.length} toolCalls=${result.toolCalls.size} " +
                    "promptTokens=${result.usage.promptTokens} " +
                    "completionTokens=${result.usage.completionTokens} " +
                    "cacheHitTokens=${result.usage.promptCacheHitTokens} " +
                    "cacheMissTokens=${result.usage.promptCacheMissTokens} " +
                    "totalTokens=${result.usage.totalTokens} latencyMs=$elapsedMs",
            )

            is CoachLivreCloudRoundResult.Failed -> Log.w(
                TAG,
                "livre cloud round=$roundNumber status=${result.kind.name.lowercase()} " +
                    "httpStatus=${result.httpStatus ?: "-"} errorCode=${result.errorCode?.wire ?: "-"} " +
                    "latencyMs=$elapsedMs",
            )
        }
    }

    private fun logInvalidTool(toolName: String) {
        val safe = if (CoachLivreTools.byName(toolName) != null) toolName else "unknown"
        Log.w(TAG, "livre cloud invalid tool=$safe")
    }

    private suspend fun executeGateway(call: CoachToolCall): GatewayResult<*> = when (call) {
        is CoachToolCall.GetProfile -> gateway.getProfile(call.query)
        is CoachToolCall.SearchActivities -> gateway.searchActivities(call.query)
        is CoachToolCall.GetActivity -> gateway.getActivity(call.query)
        is CoachToolCall.GetActivitySeries -> gateway.getActivitySeries(call.query)
        is CoachToolCall.GetHealth -> gateway.getHealth(call.query)
        is CoachToolCall.GetTrainingState -> gateway.getTrainingState(call.query)
        is CoachToolCall.GetPlan -> gateway.getPlan(call.query)
        is CoachToolCall.GetTrainingHistory -> gateway.getTrainingHistory(call.query)
        is CoachToolCall.GetRaces -> gateway.getRaces(call.query)
        is CoachToolCall.GetProgress -> gateway.getProgress(call.query)
        is CoachToolCall.GetWeather -> gateway.getWeather(call.query)
        is CoachToolCall.GetChatHistory -> gateway.getChatHistory(call.query)
        is CoachToolCall.GetKnowledge -> gateway.getKnowledge(call.query)
        is CoachToolCall.GetAppState -> gateway.getAppState(call.query)
        is CoachToolCall.Calculate -> gateway.calculate(call.query)
    }

    private class CloudAnswerRun(
        val request: CoachLivreTurnRequest,
        private val baseMessages: List<CloudMessage>,
        val startedAtMillis: Long,
    ) {
        val passback: MutableList<CloudMessage> = mutableListOf()
        val trace: MutableList<CoachTraceEntry> = mutableListOf()
        val facts: MutableList<CloudFact> = mutableListOf()
        var loopState: CoachToolLoopState = CoachToolLoopPolicy.start(startedAtMillis)
        var factsTruncated: Boolean = false
        var factCharsUsed: Int = 0
        var requestIndex: Int = 0
        var promptTokens: Int = 0
        var completionTokens: Int = 0
        var cacheHitTokens: Int = 0
        var cacheMissTokens: Int = 0
        var totalTokens: Int = 0

        fun messagesForRound(): List<CloudMessage> = baseMessages + passback

        fun addUsage(usage: CoachLivreCloudUsage) {
            promptTokens += usage.promptTokens
            completionTokens += usage.completionTokens
            cacheHitTokens += usage.promptCacheHitTokens
            cacheMissTokens += usage.promptCacheMissTokens
            totalTokens += usage.totalTokens
        }
    }

    private data class RoundExchange(val result: CoachLivreCloudRoundResult, val streamedText: String)

    private data class CappedContent(val content: String, val truncated: Boolean)

    companion object {
        const val DEFAULT_MODEL_ID: String = "deepseek-flash"

        private const val TAG = "MeuCoachCoachLivre"
        private const val FINAL_DELTA_CHARS = 12

        /**
         * Declared initial cumulative fact cap of the cloud loop (CP-04a2):
         * `CoachContextBudget`-style conservative 3.5 chars/token applied to
         * 1000 tokens; CP-06a/CP-08 calibrate it from measured usage.
         */
        private const val CLOUD_FACT_MAX_CHARS = 3_500
        private const val FACT_CUT_MARKER = "[resultado truncado por limite de contexto; refine a consulta]"
        private const val ARGUMENTS_FIELD_ERROR = "arguments must be a JSON object"
        private const val DEFAULT_INVALID_ERROR = "invalid arguments"
        private const val LIMIT_CALLS_ERROR = "limite de chamadas atingido nesta resposta"
    }
}
