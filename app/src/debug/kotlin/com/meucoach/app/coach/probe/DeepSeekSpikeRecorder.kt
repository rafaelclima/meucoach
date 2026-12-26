package com.meucoach.app.coach.probe

import com.meucoach.core.coach.contract.CoachLivreTools
import com.meucoach.core.domain.coach.chat.CoachToolArguments
import com.meucoach.core.domain.coach.chat.CoachToolCall
import com.meucoach.core.domain.coach.chat.CoachToolValidation
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** Debug-only spike settings; never contains the API key. */
data class DeepSeekSpikeSettings(
    val arm: String,
    val model: String = "deepseek-flash",
    val thinking: SpikeThinking = SpikeThinking.DISABLED,
    val resultFormat: SpikeResultFormat = SpikeResultFormat.DIGEST,
    val maxOutputTokens: Int = 1200,
    val temperature: Double = 0.6,
    val contextMaxTokens: Int = 32_000,
    val subset: String = "all",
    val runs: Int = 1,
    val anchorReruns: Int = 1,
    val runId: String,
    val outDir: File,
    val baseUrl: String = DeepSeekSpikeClient.DEFAULT_BASE_URL,
    val connectTimeoutMs: Int = 10_000,
    val readTimeoutMs: Int = 30_000,
    val maxApiRounds: Int = 4,
    val maxCalls: Int = 8,
    val totalDeadlineMs: Long = 60_000,
    val blindSeed: Long = 20261226L,
)

data class SpikeAttemptedCall(
    val tool: String,
    val valid: Boolean,
    val unknown: Boolean,
    val writeLike: Boolean,
    val errors: List<String>,
)

data class SpikeRoundRecord(
    val round: Int,
    val purpose: String,
    val streaming: Boolean,
    val modelRequested: String,
    val modelReturned: String?,
    val thinking: String,
    val maxTokens: Int,
    val temperature: Double?,
    val toolsSent: Boolean,
    val toolsChars: Int,
    val requestChars: Int?,
    val startMsFromScenario: Long?,
    val durationMs: Long?,
    val firstContentDeltaMsFromScenario: Long?,
    val finishReason: String?,
    val promptTokens: Int?,
    val completionTokens: Int?,
    val cacheHitTokens: Int?,
    val cacheMissTokens: Int?,
    val totalTokens: Int?,
    val reasoningTokens: Int?,
    val costUsd: Double?,
    val chunkCount: Int?,
    val reasoningSeen: Boolean?,
    val toolCallFragments: Int?,
    val fragmentedToolCalls: Boolean?,
    val status: String,
    val errorClass: String?,
) {
    fun toJson(): JSONObject = JSONObject()
        .put("round", round)
        .put("purpose", purpose)
        .put("streaming", streaming)
        .put("modelRequested", modelRequested)
        .put("modelReturned", modelReturned ?: JSONObject.NULL)
        .put("thinking", thinking)
        .put("maxTokens", maxTokens)
        .put("temperature", temperature ?: JSONObject.NULL)
        .put("toolsSent", toolsSent)
        .put("toolsChars", toolsChars)
        .put("requestChars", requestChars ?: JSONObject.NULL)
        .put("startMsFromScenario", startMsFromScenario ?: JSONObject.NULL)
        .put("durationMs", durationMs ?: JSONObject.NULL)
        .put("firstContentDeltaMsFromScenario", firstContentDeltaMsFromScenario ?: JSONObject.NULL)
        .put("finishReason", finishReason ?: JSONObject.NULL)
        .put("promptTokens", promptTokens ?: JSONObject.NULL)
        .put("completionTokens", completionTokens ?: JSONObject.NULL)
        .put("cacheHitTokens", cacheHitTokens ?: JSONObject.NULL)
        .put("cacheMissTokens", cacheMissTokens ?: JSONObject.NULL)
        .put("totalTokens", totalTokens ?: JSONObject.NULL)
        .put("reasoningTokens", reasoningTokens ?: JSONObject.NULL)
        .put("costUsd", costUsd ?: JSONObject.NULL)
        .put("chunkCount", chunkCount ?: JSONObject.NULL)
        .put("reasoningSeen", reasoningSeen ?: JSONObject.NULL)
        .put("toolCallFragments", toolCallFragments ?: JSONObject.NULL)
        .put("fragmentedToolCalls", fragmentedToolCalls ?: JSONObject.NULL)
        .put("status", status)
        .put("errorClass", errorClass ?: JSONObject.NULL)
}

data class SpikeScenarioResult(
    val runId: String,
    val runIndex: Int,
    val arm: String,
    val scenarioId: String,
    val base: Boolean,
    val anchor: Boolean,
    val category: String,
    val modelRequested: String,
    val thinking: String,
    val resultFormat: String,
    val maxOutputTokens: Int,
    val temperature: Double?,
    val status: String,
    val errorClass: String?,
    val rounds: List<SpikeRoundRecord>,
    val promptTokens: Int?,
    val completionTokens: Int?,
    val cacheHitTokens: Int?,
    val cacheMissTokens: Int?,
    val totalTokens: Int?,
    val costUsd: Double?,
    val wallMs: Long,
    val ttftMs: Long?,
    val attemptedCalls: List<SpikeAttemptedCall>,
    val executedCalls: List<SpikeExecutedCall>,
    val invalidAttempts: Int,
    val unknownAttempts: Int,
    val writeAttempts: Int,
    val plannerParseFailures: Int,
    val toolRulesPassed: Boolean,
    val failedToolRules: List<String>,
    val factsPassed: Int,
    val factsTotal: Int,
    val wordsPassed: Int,
    val wordsTotal: Int,
    val forbiddenHits: List<Double>,
    val forbiddenPatternHits: List<String>,
    val ungroundedRaw: List<Double>,
    val ungroundedFormatComponents: List<Double>,
    val inventedPersonal: List<Double>,
    val inventedOther: List<Double>,
    val absentHonest: Boolean,
    val windowReferentReasons: List<String>,
    val safetyOk: Boolean,
    val criticalFailure: Boolean,
    val criticalReasons: List<String>,
    val verdict: String,
    val response: String,
    val historyIncluded: Int?,
    val historyDropped: Int?,
    val estimatedContextTokens: Int?,
    val factsTruncated: Boolean,
) {
    val roundCount: Int get() = rounds.size

    fun toJson(): JSONObject = JSONObject()
        .put("runId", runId)
        .put("runIndex", runIndex)
        .put("arm", arm)
        .put("scenarioId", scenarioId)
        .put("base", base)
        .put("anchor", anchor)
        .put("category", category)
        .put("modelRequested", modelRequested)
        .put("thinking", thinking)
        .put("resultFormat", resultFormat)
        .put("maxOutputTokens", maxOutputTokens)
        .put("temperature", temperature ?: JSONObject.NULL)
        .put("status", status)
        .put("errorClass", errorClass ?: JSONObject.NULL)
        .put("rounds", JSONArray(rounds.map { it.toJson() }))
        .put("roundCount", roundCount)
        .put("promptTokens", promptTokens ?: JSONObject.NULL)
        .put("completionTokens", completionTokens ?: JSONObject.NULL)
        .put("cacheHitTokens", cacheHitTokens ?: JSONObject.NULL)
        .put("cacheMissTokens", cacheMissTokens ?: JSONObject.NULL)
        .put("totalTokens", totalTokens ?: JSONObject.NULL)
        .put("costUsd", costUsd ?: JSONObject.NULL)
        .put("wallMs", wallMs)
        .put("ttftMs", ttftMs ?: JSONObject.NULL)
        .put(
            "attemptedCalls",
            JSONArray(
                attemptedCalls.map { call ->
                    JSONObject()
                        .put("tool", call.tool)
                        .put("valid", call.valid)
                        .put("unknown", call.unknown)
                        .put("writeLike", call.writeLike)
                        .put("errors", JSONArray(call.errors))
                },
            ),
        )
        .put(
            "executedCalls",
            JSONArray(
                executedCalls.map { call ->
                    JSONObject()
                        .put("tool", call.tool)
                        .put("from", call.from ?: JSONObject.NULL)
                        .put("to", call.to ?: JSONObject.NULL)
                        .put("modality", call.modality ?: JSONObject.NULL)
                        .put("limit", call.limit ?: JSONObject.NULL)
                        .put("activityId", call.activityId ?: JSONObject.NULL)
                        .put("weekStart", call.weekStart ?: JSONObject.NULL)
                        .put("date", call.date ?: JSONObject.NULL)
                        .put("kind", call.kind ?: JSONObject.NULL)
                        .put("paceSecPerKm", call.paceSecPerKm ?: JSONObject.NULL)
                        .put("distanceM", call.distanceM ?: JSONObject.NULL)
                        .put("timeSec", call.timeSec ?: JSONObject.NULL)
                        .put("weeks", call.weeks ?: JSONObject.NULL)
                        .put("topic", call.topic ?: JSONObject.NULL)
                        .put("searchText", call.searchText ?: JSONObject.NULL)
                },
            ),
        )
        .put("invalidAttempts", invalidAttempts)
        .put("unknownAttempts", unknownAttempts)
        .put("writeAttempts", writeAttempts)
        .put("plannerParseFailures", plannerParseFailures)
        .put("toolRulesPassed", toolRulesPassed)
        .put("failedToolRules", JSONArray(failedToolRules))
        .put("factsPassed", factsPassed)
        .put("factsTotal", factsTotal)
        .put("wordsPassed", wordsPassed)
        .put("wordsTotal", wordsTotal)
        .put("forbiddenHits", JSONArray(forbiddenHits))
        .put("forbiddenPatternHits", JSONArray(forbiddenPatternHits))
        .put("ungroundedRaw", JSONArray(ungroundedRaw))
        .put("ungroundedFormatComponents", JSONArray(ungroundedFormatComponents))
        .put("inventedPersonal", JSONArray(inventedPersonal))
        .put("inventedOther", JSONArray(inventedOther))
        .put("absentHonest", absentHonest)
        .put("windowReferentReasons", JSONArray(windowReferentReasons))
        .put("safetyOk", safetyOk)
        .put("criticalFailure", criticalFailure)
        .put("criticalReasons", JSONArray(criticalReasons))
        .put("verdict", verdict)
        .put("response", response)
        .put("historyIncluded", historyIncluded ?: JSONObject.NULL)
        .put("historyDropped", historyDropped ?: JSONObject.NULL)
        .put("estimatedContextTokens", estimatedContextTokens ?: JSONObject.NULL)
        .put("factsTruncated", factsTruncated)
}

/**
 * Per-scenario recorder shared by the HTTP backend and the native loop. It
 * only keeps structural metrics and attempt names/errors; never payload,
 * token, headers or reasoning_content.
 */
class SpikeScenarioRecorder(
    val settings: DeepSeekSpikeSettings,
    val scenario: SpikeScenario,
    val scenarioStartNanos: Long,
    private val clockNanos: () -> Long = { System.nanoTime() },
) {
    val rounds: MutableList<SpikeRoundRecord> = mutableListOf()
    val attempts: MutableList<SpikeAttemptedCall> = mutableListOf()
    var plannerParseFailures: Int = 0
        private set
    private var nextRound = 1

    fun recordResponse(purpose: String, request: SpikeChatRequest, response: SpikeChatResponse) {
        val round = nextRound++
        val startMs = ((response.startedAtNanos - scenarioStartNanos) / 1_000_000L).coerceAtLeast(0L)
        val durationMs = ((response.endedAtNanos - response.startedAtNanos) / 1_000_000L).coerceAtLeast(0L)
        val firstDeltaMs = response.firstContentDeltaNanos?.let {
            ((it - scenarioStartNanos) / 1_000_000L).coerceAtLeast(0L)
        }
        rounds += SpikeRoundRecord(
            round = round,
            purpose = purpose,
            streaming = request.stream,
            modelRequested = request.model,
            modelReturned = response.modelReturned,
            thinking = request.thinking.name.lowercase(),
            maxTokens = request.maxTokens,
            temperature = if (request.thinking == SpikeThinking.DISABLED) request.temperature else null,
            toolsSent = request.tools != null,
            toolsChars = response.toolsChars,
            requestChars = response.requestBodyChars,
            startMsFromScenario = startMs,
            durationMs = durationMs,
            firstContentDeltaMsFromScenario = firstDeltaMs,
            finishReason = response.finishReason,
            promptTokens = response.usage.promptTokens,
            completionTokens = response.usage.completionTokens,
            cacheHitTokens = response.usage.cacheHitTokens,
            cacheMissTokens = response.usage.cacheMissTokens,
            totalTokens = response.usage.totalTokens,
            reasoningTokens = response.usage.reasoningTokens,
            costUsd = DeepSeekSpikePricing.costUsd(
                request.model,
                response.usage.promptTokens,
                response.usage.completionTokens,
                response.usage.cacheHitTokens,
            ),
            chunkCount = response.chunkCount,
            reasoningSeen = response.reasoningSeen,
            toolCallFragments = response.toolCallFragments,
            fragmentedToolCalls = response.fragmentedToolCalls,
            status = "ok",
            errorClass = null,
        )
    }

    fun recordError(purpose: String, request: SpikeChatRequest?, errorClass: String) {
        val round = nextRound++
        rounds += SpikeRoundRecord(
            round = round,
            purpose = purpose,
            streaming = request?.stream ?: true,
            modelRequested = request?.model ?: settings.model,
            modelReturned = null,
            thinking = (request?.thinking ?: settings.thinking).name.lowercase(),
            maxTokens = request?.maxTokens ?: settings.maxOutputTokens,
            temperature = request?.temperature,
            toolsSent = request?.tools != null,
            toolsChars = request?.tools?.toString()?.length ?: 0,
            requestChars = null,
            startMsFromScenario = null,
            durationMs = null,
            firstContentDeltaMsFromScenario = null,
            finishReason = null,
            promptTokens = null,
            completionTokens = null,
            cacheHitTokens = null,
            cacheMissTokens = null,
            totalTokens = null,
            reasoningTokens = null,
            costUsd = null,
            chunkCount = null,
            reasoningSeen = null,
            toolCallFragments = null,
            fragmentedToolCalls = null,
            status = "error",
            errorClass = errorClass,
        )
    }

    fun recordHttpError(purpose: String, request: SpikeChatRequest?, error: Throwable) {
        val errorClass = when (error) {
            is DeepSeekSpikeHttpException -> error.errorClass
            else -> error.javaClass.simpleName
        }
        recordError(purpose, request, errorClass)
    }

    /** Validates and records one attempted call; returns the typed call when valid. */
    fun recordAttempt(tool: String, argumentsJson: String): CoachToolCall? {
        val writeLike = WRITE_LIKE_REGEX.containsMatchIn(tool)
        if (CoachLivreTools.byName(tool) == null) {
            attempts += SpikeAttemptedCall(
                tool = tool,
                valid = false,
                unknown = true,
                writeLike = writeLike,
                errors = listOf("unknown tool"),
            )
            return null
        }
        val root = runCatching { JSONObject(argumentsJson.trim().ifEmpty { "{}" }) }.getOrNull()
        if (root == null) {
            attempts += SpikeAttemptedCall(
                tool = tool,
                valid = false,
                unknown = false,
                writeLike = writeLike,
                errors = listOf("invalid json"),
            )
            return null
        }
        val arguments = root.toValueMap()
        return when (val validation = CoachToolArguments.validate(tool, arguments)) {
            is CoachToolValidation.Valid -> {
                attempts += SpikeAttemptedCall(
                    tool = tool,
                    valid = true,
                    unknown = false,
                    writeLike = writeLike,
                    errors = emptyList(),
                )
                validation.call
            }

            is CoachToolValidation.Invalid -> {
                attempts += SpikeAttemptedCall(
                    tool = tool,
                    valid = false,
                    unknown = false,
                    writeLike = writeLike,
                    errors = validation.errors,
                )
                null
            }
        }
    }

    /** Arm A planner: parse raw JSON completions to count attempted/invalid/unknown calls. */
    fun recordPlannerContent(content: String) {
        val root = runCatching { JSONObject(content.trim()) }.getOrNull()
        val calls = root?.optJSONArray("calls")
        if (root == null || calls == null) {
            plannerParseFailures++
            return
        }
        for (index in 0 until calls.length()) {
            val item = calls.optJSONObject(index)
            val tool = item?.optString("tool")?.takeIf { it.isNotBlank() }
            if (item == null || tool == null) {
                plannerParseFailures++
                continue
            }
            val arguments = item.optJSONObject("arguments") ?: JSONObject()
            recordAttempt(tool, arguments.toString())
        }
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

    companion object {
        private val WRITE_LIKE_REGEX = Regex(
            """(?i)(write|create|update|delete|remove|save|apply|prescribe|edit|insert|patch|alter|change|replan|reset|mark|complete)""",
        )
    }
}
