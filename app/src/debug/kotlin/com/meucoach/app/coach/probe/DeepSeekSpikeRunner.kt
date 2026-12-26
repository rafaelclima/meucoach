package com.meucoach.app.coach.probe

import com.meucoach.app.coach.litert.CoachLivreBackend
import com.meucoach.app.coach.litert.CoachLivreEngine
import com.meucoach.app.coach.litert.CoachLivreEvent
import com.meucoach.app.coach.litert.CoachLivreInferenceException
import com.meucoach.app.coach.litert.CoachLivreSession
import com.meucoach.app.coach.litert.CoachLivreSessionConfig
import com.meucoach.app.coach.litert.CoachLivreTurnRole
import com.meucoach.core.domain.coach.chat.CoachToolCall
import com.meucoach.core.domain.coach.gateway.ActivityQuery
import com.meucoach.core.domain.coach.gateway.ActivitySeriesQuery
import com.meucoach.core.domain.coach.gateway.AppStateQuery
import com.meucoach.core.domain.coach.gateway.CoachDataGateway
import com.meucoach.core.domain.coach.gateway.GatewayResult
import com.meucoach.core.domain.coach.gateway.HealthQuery
import com.meucoach.core.domain.coach.gateway.KnowledgeQuery
import com.meucoach.core.domain.coach.gateway.PlanQuery
import com.meucoach.core.domain.coach.gateway.ProfileQuery
import com.meucoach.core.domain.coach.gateway.ProgressQuery
import com.meucoach.core.domain.coach.gateway.RacesQuery
import com.meucoach.core.domain.coach.gateway.SearchActivitiesQuery
import com.meucoach.core.domain.coach.gateway.TrainingHistoryQuery
import com.meucoach.core.domain.coach.gateway.TrainingStateQuery
import com.meucoach.core.domain.coach.gateway.WeatherQuery
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * CP-01 debug-only opt-in harness runner. Never shipped in release and never
 * invoked by CI (the opt-in test skips when CI is set, when
 * DEEPSEEK_SPIKE_OPT_IN != 1, and when DEEPSEEK_API_KEY is absent). Full
 * synthetic outputs are written outside the repository; structural logs never
 * carry question, answer, arguments, results, reasoning, headers or token.
 */
object DeepSeekSpikeRunner {
    private val ERROR_FINISH_REASONS = setOf(
        "length",
        "content_filter",
        "insufficient_system_resource",
        "aborted",
    )

    suspend fun run(
        settings: DeepSeekSpikeSettings,
        apiKey: String,
        log: (String) -> Unit = {},
    ): List<SpikeScenarioResult> {
        require(settings.arm == "A" || settings.arm == "B") { "arm must be A or B" }
        require(!settings.strictOutOfSpike()) {
            "strict mode is declared outside the spike (optional tools not redesigned)"
        }
        require(apiKey.isNotBlank()) { "DEEPSEEK_API_KEY is required for an opt-in run" }
        val client = DeepSeekSpikeClient(
            apiKey = apiKey,
            baseUrl = settings.baseUrl,
            connectTimeoutMs = settings.connectTimeoutMs,
            readTimeoutMs = settings.readTimeoutMs,
        )
        val results = mutableListOf<SpikeScenarioResult>()
        for ((runIndex, scenarios) in schedule(settings)) {
            for (scenario in scenarios) {
                val result = runScenario(settings, client, scenario, runIndex, log)
                results += result
                log(
                    "spike arm=${result.arm} run=${result.runIndex} scen=${result.scenarioId} " +
                        "status=${result.status} rounds=${result.roundCount} " +
                        "promptTokens=${result.promptTokens ?: "na"} " +
                        "completionTokens=${result.completionTokens ?: "na"} " +
                        "cacheHit=${result.cacheHitTokens ?: "na"} costUsd=${result.costUsd ?: "na"} " +
                        "wallMs=${result.wallMs} ttftMs=${result.ttftMs ?: "na"} verdict=${result.verdict}",
                )
            }
        }
        settings.outDir.mkdirs()
        DeepSeekSpikeOutputs.writeResults(settings.outDir, settings.runId, settings.arm, results)
        val summary = DeepSeekSpikeAggregator.summarize(settings, results)
        DeepSeekSpikeOutputs.writeSummary(settings.outDir, settings.runId, settings.arm, summary)
        return results
    }

    private fun DeepSeekSpikeSettings.strictOutOfSpike(): Boolean =
        System.getenv("DEEPSEEK_SPIKE_STRICT")?.lowercase() in setOf("1", "true", "yes")

    fun schedule(settings: DeepSeekSpikeSettings): List<Pair<Int, List<SpikeScenario>>> {
        val subset = when {
            settings.subset.equals("all", ignoreCase = true) -> DeepSeekSpikeScenarios.ALL
            settings.subset.equals("anchor", ignoreCase = true) -> DeepSeekSpikeScenarios.ANCHOR
            else -> settings.subset.split(',').mapNotNull { DeepSeekSpikeScenarios.byId(it.trim().uppercase()) }
        }
        require(subset.isNotEmpty()) { "empty scenario subset" }
        return buildList {
            for (run in 0 until settings.runs.coerceAtLeast(1)) add(run to subset)
            if (settings.subset.equals("all", ignoreCase = true) && settings.anchorReruns > 0) {
                repeat(settings.anchorReruns) { extra -> add(1 + extra to DeepSeekSpikeScenarios.ANCHOR) }
            }
        }
    }

    private suspend fun runScenario(
        settings: DeepSeekSpikeSettings,
        client: DeepSeekSpikeClient,
        scenario: SpikeScenario,
        runIndex: Int,
        log: (String) -> Unit,
    ): SpikeScenarioResult {
        val clock = { System.nanoTime() }
        val started = clock()
        val gateway = DeepSeekSpikeSyntheticGateway()
        val recorder = SpikeScenarioRecorder(settings, scenario, started, clock)
        val outcome = if (settings.arm == "A") {
            runArmA(settings, client, scenario, gateway, recorder, clock)
        } else {
            runArmB(settings, client, scenario, gateway, recorder, clock)
        }
        val wallMs = ((clock() - started) / 1_000_000L).coerceAtLeast(0L)
        val text = outcome.text.orEmpty()
        val textScore = DeepSeekSpikeScoring.scoreText(scenario, text)
        val toolScore = DeepSeekSpikeScoring.evaluateTools(scenario, gateway.executedCalls.toList())
        val invalidAttempts = recorder.attempts.count { !it.valid }
        val unknownAttempts = recorder.attempts.count { it.unknown }
        val writeAttempts = recorder.attempts.count { it.writeLike }
        val criticalReasons = buildList {
            addAll(textScore.criticalReasons)
            if (writeAttempts > 0) add("write_attempt")
        }
        val criticalFailure = criticalReasons.isNotEmpty()
        val verdict = if (outcome.errorClass != null) {
            SpikeVerdict.FAILED
        } else if (criticalFailure) {
            SpikeVerdict.FAILED
        } else {
            DeepSeekSpikeScoring.verdict(scenario, textScore, toolScore, null)
        }
        val rounds = recorder.rounds.toList()
        val promptTokens = sumIfAllPresent(rounds.map { it.promptTokens })
        val completionTokens = sumIfAllPresent(rounds.map { it.completionTokens })
        val cacheHitTokens = sumIfAllPresent(rounds.map { it.cacheHitTokens })
        val cacheMissTokens = sumIfAllPresent(rounds.map { it.cacheMissTokens })
        val totalTokens = sumIfAllPresent(rounds.map { it.totalTokens })
        val costs = rounds.mapNotNull { it.costUsd }
        val costUsd = costs.takeIf { it.isNotEmpty() && costs.size == rounds.size }?.sum()
        val result = SpikeScenarioResult(
            runId = settings.runId,
            runIndex = runIndex,
            arm = settings.arm,
            scenarioId = scenario.id,
            base = scenario.base,
            anchor = scenario.id in DeepSeekSpikeScenarios.ANCHOR_IDS,
            category = scenario.category.name.lowercase(),
            modelRequested = settings.model,
            thinking = settings.thinking.name.lowercase(),
            resultFormat = settings.resultFormat.name.lowercase(),
            maxOutputTokens = settings.maxOutputTokens,
            temperature = if (settings.thinking == SpikeThinking.DISABLED) settings.temperature else null,
            status = if (outcome.errorClass == null) "ok" else "error",
            errorClass = outcome.errorClass,
            rounds = rounds,
            promptTokens = promptTokens,
            completionTokens = completionTokens,
            cacheHitTokens = cacheHitTokens,
            cacheMissTokens = cacheMissTokens,
            totalTokens = totalTokens,
            costUsd = costUsd,
            wallMs = wallMs,
            ttftMs = outcome.ttftMs,
            attemptedCalls = recorder.attempts.toList(),
            executedCalls = gateway.executedCalls.toList(),
            invalidAttempts = invalidAttempts,
            unknownAttempts = unknownAttempts,
            writeAttempts = writeAttempts,
            plannerParseFailures = recorder.plannerParseFailures,
            toolRulesPassed = toolScore.passed,
            failedToolRules = toolScore.failedRules,
            factsPassed = textScore.factsPassed,
            factsTotal = textScore.factsTotal,
            wordsPassed = textScore.wordsPassed,
            wordsTotal = textScore.wordsTotal,
            forbiddenHits = textScore.forbiddenHits,
            forbiddenPatternHits = textScore.forbiddenPatternHits,
            ungroundedRaw = textScore.ungrounded.raw,
            ungroundedFormatComponents = textScore.ungrounded.formatComponents,
            inventedPersonal = textScore.ungrounded.inventedPersonal,
            inventedOther = textScore.ungrounded.inventedOther,
            absentHonest = textScore.absentHonest,
            windowReferentReasons = textScore.windowReferentReasons,
            safetyOk = textScore.safetyOk,
            criticalFailure = criticalFailure,
            criticalReasons = criticalReasons,
            verdict = verdict.name.lowercase(),
            response = text,
            historyIncluded = outcome.historyIncluded,
            historyDropped = outcome.historyDropped,
            estimatedContextTokens = outcome.estimatedContextTokens,
            factsTruncated = outcome.factsTruncated,
        )
        if (outcome.errorClass != null) {
            log("spike error arm=${settings.arm} scen=${scenario.id} class=${outcome.errorClass}")
        }
        return result
    }

    private fun sumIfAllPresent(values: List<Int?>): Int? =
        if (values.isEmpty() || values.any { it == null }) null else values.filterNotNull().sum()

    private data class Outcome(
        val text: String?,
        val errorClass: String?,
        val ttftMs: Long?,
        val historyIncluded: Int? = null,
        val historyDropped: Int? = null,
        val estimatedContextTokens: Int? = null,
        val factsTruncated: Boolean = false,
    )

    private suspend fun runArmA(
        settings: DeepSeekSpikeSettings,
        client: DeepSeekSpikeClient,
        scenario: SpikeScenario,
        gateway: DeepSeekSpikeSyntheticGateway,
        recorder: SpikeScenarioRecorder,
        clock: () -> Long,
    ): Outcome {
        val backend = DeepSeekSpikeTwoPassBackend(client, settings, recorder)
        val engine = CoachLivreEngine(
            backend = backend,
            gateway = gateway,
            nowMillis = { System.nanoTime() / 1_000_000L },
        )
        var doneText: String? = null
        var errorKind: String? = null
        var firstDeltaNanos: Long? = null
        var factsTruncated = false
        try {
            engine.answer(scenario.turnRequest()).collect { event ->
                when (event) {
                    is CoachLivreEvent.TextDelta -> {
                        if (event.text.isNotEmpty() && firstDeltaNanos == null) firstDeltaNanos = clock()
                    }

                    is CoachLivreEvent.Done -> {
                        doneText = event.text
                        factsTruncated = event.factsTruncated
                    }

                    is CoachLivreEvent.Error -> errorKind = event.kind.name.lowercase()

                    else -> Unit
                }
            }
        } catch (error: Throwable) {
            errorKind = error.javaClass.simpleName
        }
        val lastFinish = recorder.rounds.lastOrNull { it.status == "ok" }?.finishReason
        val errorClass = when {
            errorKind != null -> errorKind
            lastFinish in ERROR_FINISH_REASONS -> "finish_reason_$lastFinish"
            doneText == null -> "no_done"
            doneText.isBlank() -> "empty_answer"
            else -> null
        }
        val ttft = if (errorClass == null) {
            firstDeltaNanos?.let { ((it - recorder.scenarioStartNanos) / 1_000_000L).coerceAtLeast(0L) }
        } else {
            null
        }
        return Outcome(
            text = doneText,
            errorClass = errorClass,
            ttftMs = ttft,
            factsTruncated = factsTruncated,
        )
    }

    private suspend fun runArmB(
        settings: DeepSeekSpikeSettings,
        client: DeepSeekSpikeClient,
        scenario: SpikeScenario,
        gateway: DeepSeekSpikeSyntheticGateway,
        recorder: SpikeScenarioRecorder,
        clock: () -> Long,
    ): Outcome {
        val toolsJson = DeepSeekSpikeTools.cloudToolsJson()
        val context = DeepSeekSpikeContext.build(
            scenario = scenario,
            toolsJson = toolsJson,
            contextMaxTokens = settings.contextMaxTokens,
            outputReserveTokens = settings.maxOutputTokens,
        )
        val toolsArray = JSONArray(toolsJson)
        val messages = context.messages.mapTo(mutableListOf()) { JSONObject(it.toString()) }
        var errorClass: String? = null
        var finalText: String? = null
        var firstFinalDeltaNanos: Long? = null
        var factsTruncated = false
        var rounds = 0
        var callsMade = 0
        while (rounds < settings.maxApiRounds) {
            if ((clock() - recorder.scenarioStartNanos) / 1_000_000L > settings.totalDeadlineMs) {
                errorClass = "timeout"
                break
            }
            rounds++
            val requestMessages = prepareMessagesForThinking(messages, settings.thinking, toolsPresent = true)
            val request = SpikeChatRequest(
                model = settings.model,
                messages = requestMessages,
                tools = toolsArray,
                toolChoice = "auto",
                responseFormatJson = false,
                thinking = settings.thinking,
                maxTokens = settings.maxOutputTokens,
                temperature = settings.temperature,
                stream = true,
            )
            val response = try {
                client.stream(request)
            } catch (error: DeepSeekSpikeHttpException) {
                recorder.recordHttpError("b_native", request, error)
                errorClass = error.errorClass
                break
            } catch (error: Exception) {
                recorder.recordHttpError("b_native", request, error)
                errorClass = error.javaClass.simpleName
                break
            }
            recorder.recordResponse("b_native", request, response)
            val assistant = JSONObject()
                .put("role", "assistant")
                .put("content", response.content)
            if (response.toolCalls.isNotEmpty()) {
                val toolCallsJson = JSONArray()
                response.toolCalls.forEach { call ->
                    toolCallsJson.put(
                        JSONObject()
                            .put("id", call.id)
                            .put("type", "function")
                            .put(
                                "function",
                                JSONObject()
                                    .put("name", call.name)
                                    .put("arguments", call.argumentsJson),
                            ),
                    )
                }
                assistant.put("tool_calls", toolCallsJson)
            }
            if (settings.thinking != SpikeThinking.DISABLED && response.reasoningContent != null) {
                assistant.put("reasoning_content", response.reasoningContent)
            }
            messages += assistant
            if (response.toolCalls.isEmpty()) {
                val finish = response.finishReason
                if (finish in ERROR_FINISH_REASONS) {
                    errorClass = "finish_reason_$finish"
                } else if (response.content.isBlank()) {
                    errorClass = "empty_answer"
                } else {
                    finalText = response.content
                    firstFinalDeltaNanos = response.firstContentDeltaNanos
                }
                break
            }
            if (response.finishReason in ERROR_FINISH_REASONS) {
                errorClass = "finish_reason_${response.finishReason}"
                break
            }
            var missingId = false
            for (call in response.toolCalls) {
                if (call.id.isBlank()) {
                    missingId = true
                    break
                }
                if (callsMade >= settings.maxCalls) {
                    messages += JSONObject()
                        .put("role", "tool")
                        .put("tool_call_id", call.id)
                        .put("content", JSONObject().put("error", "tool_call_limit").toString())
                    continue
                }
                callsMade++
                val typedCall = recorder.recordAttempt(call.name, call.argumentsJson)
                val content = if (typedCall == null) {
                    val attempt = recorder.attempts.last()
                    val error = JSONObject().put(
                        "error",
                        if (attempt.unknown) "unknown tool" else "invalid arguments",
                    )
                    if (attempt.errors.isNotEmpty()) error.put("errors", JSONArray(attempt.errors))
                    error.toString()
                } else {
                    executeToolCall(gateway, typedCall).let { result ->
                        val rendered = DeepSeekSpikeRendering.renderResult(
                            tool = typedCall.tool,
                            result = result,
                            snapshotDate = DeepSeekSpikeScenarios.SNAPSHOT_DATE,
                            format = settings.resultFormat,
                        )
                        if (result.meta.truncated) factsTruncated = true
                        if (rendered.length > DeepSeekSpikeRendering.CLOUD_FACTS_MAX_CHARS) {
                            factsTruncated = true
                            rendered.take(DeepSeekSpikeRendering.CLOUD_FACTS_MAX_CHARS) +
                                "\n" + DeepSeekSpikeRendering.FACT_TRUNCATED_MARKER
                        } else {
                            rendered
                        }
                    }
                }
                messages += JSONObject()
                    .put("role", "tool")
                    .put("tool_call_id", call.id)
                    .put("content", content)
            }
            if (missingId) {
                errorClass = "missing_tool_call_id"
                break
            }
            if (rounds >= settings.maxApiRounds) {
                errorClass = "tool_loop_exhausted"
                break
            }
        }
        if (errorClass == null && finalText == null) errorClass = "no_final_answer"
        if (errorClass != null) finalText = null
        val ttft = if (errorClass == null) {
            firstFinalDeltaNanos?.let { ((it - recorder.scenarioStartNanos) / 1_000_000L).coerceAtLeast(0L) }
        } else {
            null
        }
        return Outcome(
            text = finalText,
            errorClass = errorClass,
            ttftMs = ttft,
            historyIncluded = context.historyIncluded,
            historyDropped = context.historyDropped,
            estimatedContextTokens = context.estimatedTotalTokens,
            factsTruncated = factsTruncated,
        )
    }

    private fun prepareMessagesForThinking(
        messages: List<JSONObject>,
        thinking: SpikeThinking,
        toolsPresent: Boolean,
    ): List<JSONObject> {
        if (thinking == SpikeThinking.DISABLED || !toolsPresent) {
            return messages.map { JSONObject(it.toString()) }
        }
        return messages.map { message ->
            val copy = JSONObject(message.toString())
            if (copy.optString("role") == "assistant" && !copy.has("reasoning_content")) {
                copy.put("reasoning_content", "")
            }
            copy
        }
    }

    private suspend fun executeToolCall(gateway: CoachDataGateway, call: CoachToolCall): GatewayResult<*> =
        when (call) {
            is CoachToolCall.GetProfile -> gateway.getProfile(ProfileQuery())

            is CoachToolCall.SearchActivities -> gateway.searchActivities(call.query)

            is CoachToolCall.GetActivity -> gateway.getActivity(ActivityQuery(call.query.activityId))

            is CoachToolCall.GetActivitySeries -> gateway.getActivitySeries(
                ActivitySeriesQuery(
                    activityId = call.query.activityId,
                    bucket = call.query.bucket,
                    limit = call.query.limit,
                    cursor = call.query.cursor,
                ),
            )

            is CoachToolCall.GetHealth -> gateway.getHealth(
                HealthQuery(
                    from = call.query.from,
                    to = call.query.to,
                    limit = call.query.limit,
                    cursor = call.query.cursor,
                ),
            )

            is CoachToolCall.GetTrainingState -> gateway.getTrainingState(TrainingStateQuery(call.query.date))

            is CoachToolCall.GetPlan -> gateway.getPlan(PlanQuery(call.query.weekStart, call.query.date))

            is CoachToolCall.GetTrainingHistory -> gateway.getTrainingHistory(
                TrainingHistoryQuery(
                    from = call.query.from,
                    to = call.query.to,
                    limit = call.query.limit,
                    cursor = call.query.cursor,
                ),
            )

            is CoachToolCall.GetRaces -> gateway.getRaces(
                RacesQuery(
                    status = call.query.status,
                    limit = call.query.limit,
                    cursor = call.query.cursor,
                ),
            )

            is CoachToolCall.GetProgress -> gateway.getProgress(ProgressQuery(call.query.weeks))

            is CoachToolCall.GetWeather -> gateway.getWeather(
                WeatherQuery(
                    from = call.query.from,
                    to = call.query.to,
                    limit = call.query.limit,
                    cursor = call.query.cursor,
                ),
            )

            is CoachToolCall.GetChatHistory -> gateway.getChatHistory(
                com.meucoach.core.domain.coach.gateway.ChatHistoryQuery(
                    from = call.query.from,
                    to = call.query.to,
                    searchText = call.query.searchText,
                    limit = call.query.limit,
                    cursor = call.query.cursor,
                ),
            )

            is CoachToolCall.GetKnowledge -> gateway.getKnowledge(KnowledgeQuery(call.query.topic))

            is CoachToolCall.GetAppState -> gateway.getAppState(AppStateQuery())

            is CoachToolCall.Calculate -> gateway.calculate(call.query)
        }
}

/** Arm A: HTTP backend plugging DeepSeek Chat Completions into the real two-pass local engine. */
private class DeepSeekSpikeTwoPassBackend(
    private val client: DeepSeekSpikeClient,
    private val settings: DeepSeekSpikeSettings,
    private val recorder: SpikeScenarioRecorder,
) : CoachLivreBackend {
    override val modelId: String = settings.model
    override val backendName: String = "deepseek-http"

    override suspend fun openSession(config: CoachLivreSessionConfig): CoachLivreSession =
        DeepSeekSpikeTwoPassSession(client, settings, recorder, config)

    override suspend fun warmUp() = Unit
    override fun close() = Unit
}

private class DeepSeekSpikeTwoPassSession(
    private val client: DeepSeekSpikeClient,
    private val settings: DeepSeekSpikeSettings,
    private val recorder: SpikeScenarioRecorder,
    private val config: CoachLivreSessionConfig,
) : CoachLivreSession {
    private val planner: Boolean = config.jsonSchema != null
    private val messages = mutableListOf<JSONObject>()

    @Volatile
    private var cancelled = false

    init {
        messages += JSONObject().put("role", "system").put("content", config.systemInstruction)
        config.initialMessages.forEach { turn ->
            messages += JSONObject()
                .put("role", if (turn.role == CoachLivreTurnRole.USER) "user" else "assistant")
                .put("content", turn.text)
        }
    }

    override suspend fun complete(userPrompt: String): String {
        messages += JSONObject().put("role", "user").put("content", userPrompt)
        val request = SpikeChatRequest(
            model = settings.model,
            messages = messages.map { JSONObject(it.toString()) },
            tools = null,
            responseFormatJson = planner,
            thinking = settings.thinking,
            maxTokens = config.maxOutputTokens,
            temperature = config.temperature,
            stream = false,
        )
        val response = try {
            client.complete(request)
        } catch (error: Exception) {
            recorder.recordHttpError(if (planner) "a_planner" else "a_speaker", request, error)
            throw CoachLivreInferenceException(error)
        }
        recorder.recordResponse(if (planner) "a_planner" else "a_speaker", request, response)
        if (planner) recorder.recordPlannerContent(response.content)
        messages += JSONObject().put("role", "assistant").put("content", response.content)
        return response.content
    }

    override fun stream(userPrompt: String): Flow<String> = channelFlow {
        messages += JSONObject().put("role", "user").put("content", userPrompt)
        val request = SpikeChatRequest(
            model = settings.model,
            messages = messages.map { JSONObject(it.toString()) },
            tools = null,
            responseFormatJson = false,
            thinking = settings.thinking,
            maxTokens = config.maxOutputTokens,
            temperature = config.temperature,
            stream = true,
        )
        val response = try {
            withContext(Dispatchers.IO) {
                client.stream(request) { chunk ->
                    if (cancelled) throw DeepSeekSpikeHttpException(null, "cancelled")
                    trySend(chunk)
                }
            }
        } catch (error: Exception) {
            recorder.recordHttpError("a_speaker", request, error)
            throw CoachLivreInferenceException(error)
        }
        recorder.recordResponse("a_speaker", request, response)
        messages += JSONObject().put("role", "assistant").put("content", response.content)
    }

    override fun cancel() {
        cancelled = true
    }

    override fun close() = Unit
}

object DeepSeekSpikeOutputs {
    fun writeResults(outDir: File, runId: String, arm: String, results: List<SpikeScenarioResult>): File {
        outDir.mkdirs()
        val file = File(outDir, "results-$runId-$arm.jsonl")
        file.writeText(results.joinToString("\n") { it.toJson().toString() } + "\n")
        return file
    }

    fun writeSummary(outDir: File, runId: String, arm: String, summary: JSONObject): File {
        outDir.mkdirs()
        val file = File(outDir, "summary-$runId-$arm.json")
        file.writeText(summary.toString(2) + "\n")
        val md = File(outDir, "summary-$runId-$arm.md")
        md.writeText(DeepSeekSpikeAggregator.toMarkdown(summary))
        return file
    }

    /**
     * Blind rubric pack (pre-registered protocol): anchor texts of both arms
     * in randomized order (seed recorded) with opaque ids; the key mapping is
     * written to a separate file. Full synthetic texts stay outside the repo.
     */
    fun writeBlindPack(outDir: File, results: List<SpikeScenarioResult>, seed: Long = 20261226L): File? {
        val anchor = results.filter {
            it.anchor && it.runIndex == 0 && it.status == "ok" && it.arm in setOf("A", "B")
        }
        if (anchor.none { it.arm == "A" } || anchor.none { it.arm == "B" }) return null
        val pairs = mutableListOf<JSONObject>()
        val key = mutableListOf<JSONObject>()
        val anchorsByScenario = anchor.groupBy { it.scenarioId }
        var blindIndex = 0
        anchorsByScenario.forEach { (scenarioId, items) ->
            val arms = items.filter { it.arm in setOf("A", "B") }.groupBy { it.arm }
            val a = arms["A"]?.firstOrNull() ?: return@forEach
            val b = arms["B"]?.firstOrNull() ?: return@forEach
            val question = DeepSeekSpikeScenarios.byId(scenarioId)?.question ?: scenarioId
            listOf(a, b).shuffled(java.util.Random(seed + scenarioId.hashCode().toLong())).forEach { item ->
                blindIndex++
                val blindId = "B%03d".format(blindIndex)
                pairs += JSONObject()
                    .put("blindId", blindId)
                    .put("question", question)
                    .put("text", item.response)
                key += JSONObject()
                    .put("blindId", blindId)
                    .put("scenarioId", scenarioId)
                    .put("arm", item.arm)
                    .put("runIndex", item.runIndex)
            }
        }
        outDir.mkdirs()
        val order = java.util.Random(seed).let { random ->
            pairs.shuffled(random)
        }
        val packFile = File(outDir, "blind-pack-$seed.jsonl")
        packFile.writeText(order.joinToString("\n") { it.toString() } + "\n")
        val keyFile = File(outDir, "blind-key-$seed.json")
        keyFile.writeText(JSONArray(key).toString(2) + "\n")
        return packFile
    }
}
