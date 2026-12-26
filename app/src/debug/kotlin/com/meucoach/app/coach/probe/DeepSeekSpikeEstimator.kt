package com.meucoach.app.coach.probe

import com.meucoach.core.coach.contract.CoachLivrePrompts
import com.meucoach.core.coach.contract.CoachLivreTools
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.ceil

/**
 * Pre-run cost estimator of the CP-01 spike. Pure arithmetic over synthetic
 * corpus sizes and declared conservative assumptions (3.5 chars/token, peak
 * prices, no cache-hit credit, 1–3 API rounds per response). It is an
 * estimate, not a measurement; real usage is only known after an opt-in run.
 */
object DeepSeekSpikeEstimator {
    private const val CHARS_PER_TOKEN = 3.5
    private const val A_PLANNER_OUTPUT_ASSUMED = 120
    private const val A_SPEAKER_OUTPUT_ASSUMED = 350
    private const val B_TOOL_ROUND_OUTPUT_ASSUMED = 150
    private const val B_FINAL_ROUND_OUTPUT_ASSUMED = 350
    private const val B_TOOL_RESULT_TOKENS_ASSUMED = 450
    private const val B_ASSISTANT_TOOL_CALL_TOKENS_ASSUMED = 90
    private const val THINKING_EXTRA_COMPLETION_PER_ROUND = 600

    private fun estimateTokens(chars: Int): Int = ceil(chars / CHARS_PER_TOKEN).toInt()

    data class EstimateArm(
        val arm: String,
        val model: String,
        val thinking: SpikeThinking,
        val resultFormat: SpikeResultFormat,
        val contextMaxTokens: Int,
        val maxOutputTokens: Int,
        val scenarioExecutions: Int,
        val estimatedPromptTokens: Long,
        val estimatedCompletionTokens: Long,
        val estimatedCostUsd: Double,
        val worstCaseTotalRounds: Int,
        val worstCasePromptTokens: Long,
        val worstCaseCompletionTokens: Long,
        val worstCaseCostUsd: Double,
    ) {
        fun toJson(): JSONObject = JSONObject()
            .put("arm", arm)
            .put("model", model)
            .put("thinking", thinking.name.lowercase())
            .put("resultFormat", resultFormat.name.lowercase())
            .put("contextMaxTokens", contextMaxTokens)
            .put("maxOutputTokens", maxOutputTokens)
            .put("scenarioExecutions", scenarioExecutions)
            .put("estimatedPromptTokens", estimatedPromptTokens)
            .put("estimatedCompletionTokens", estimatedCompletionTokens)
            .put("estimatedCostUsd", estimatedCostUsd)
            .put("worstCaseTotalRounds", worstCaseTotalRounds)
            .put("worstCasePromptTokens", worstCasePromptTokens)
            .put("worstCaseCompletionTokens", worstCaseCompletionTokens)
            .put("worstCaseCostUsd", worstCaseCostUsd)
    }

    fun estimateMinimalScenarioList(): List<SpikeScenario> = DeepSeekSpikeScenarios.ALL + DeepSeekSpikeScenarios.ANCHOR

    fun estimateArm(
        arm: String,
        scenarios: List<SpikeScenario>,
        model: String,
        thinking: SpikeThinking = SpikeThinking.DISABLED,
        resultFormat: SpikeResultFormat = SpikeResultFormat.DIGEST,
        contextMaxTokens: Int = 32_000,
        maxOutputTokens: Int = 1200,
    ): EstimateArm {
        var promptTotal = 0L
        var completionTotal = 0L
        var worstPrompt = 0L
        var worstCompletion = 0L
        var worstRounds = 0
        val schema = CoachLivreTools.plannerSchemaJson()
        val plannerSystem = CoachLivrePrompts.PLANNER_SYSTEM
        val toolsJson = DeepSeekSpikeTools.cloudToolsJson()
        scenarios.forEach { scenario ->
            val request = scenario.turnRequest()
            val snapshotNamed = request.snapshot.render()
            val turnsText = scenario.priorTurns.joinToString("\n") { it.body }
            val localTurnsChars = minOf(turnsText.length, (700 * CHARS_PER_TOKEN).toInt())
            when (arm) {
                "A" -> {
                    val plannerRounds = if (scenario.expectsDataTool) 2 else 1
                    val firstPlannerChars = snapshotNamed.length + schema.length + 37 + localTurnsChars +
                        scenario.question.length + 80 + plannerSystem.length
                    val plannerPrompt1 = estimateTokens(firstPlannerChars)
                    val plannerPrompt2 = plannerPrompt1 + A_PLANNER_OUTPUT_ASSUMED + 400
                    promptTotal += plannerPrompt1
                    completionTotal += A_PLANNER_OUTPUT_ASSUMED
                    if (plannerRounds > 1) {
                        promptTotal += plannerPrompt2
                        completionTotal += A_PLANNER_OUTPUT_ASSUMED
                    }
                    val speakerSystem = CoachLivrePrompts.speakerSystem("Marina Teste")
                    val factsChars = if (scenario.expectsDataTool) 700 else 0
                    val speakerChars = speakerSystem.length + snapshotNamed.length + localTurnsChars +
                        factsChars + 80 + scenario.question.length
                    promptTotal += estimateTokens(speakerChars)
                    completionTotal += A_SPEAKER_OUTPUT_ASSUMED
                    worstRounds += 5
                    // Ceiling: 4 planner rounds + 1 speaker pass, each bounded by the 4096 context.
                    worstPrompt += 5L * 4096
                    worstCompletion += 4L * 256 + 800
                }

                "B" -> {
                    val context = DeepSeekSpikeContext.build(
                        scenario = scenario,
                        toolsJson = toolsJson,
                        contextMaxTokens = contextMaxTokens,
                        outputReserveTokens = maxOutputTokens,
                    )
                    val rounds = when {
                        scenario.id == "N2" -> 3
                        scenario.expectsDataTool -> 2
                        else -> 1
                    }
                    var prompt = context.estimatedPromptTokens.toLong()
                    repeat(rounds) { index ->
                        promptTotal += prompt
                        if (index < rounds - 1) {
                            completionTotal += B_TOOL_ROUND_OUTPUT_ASSUMED
                        } else {
                            completionTotal += B_FINAL_ROUND_OUTPUT_ASSUMED
                        }
                        if (thinking != SpikeThinking.DISABLED) completionTotal += THINKING_EXTRA_COMPLETION_PER_ROUND
                        if (index < rounds - 1) {
                            prompt += B_ASSISTANT_TOOL_CALL_TOKENS_ASSUMED + B_TOOL_RESULT_TOKENS_ASSUMED
                        }
                    }
                    worstRounds += 4
                    worstPrompt += 4L * contextMaxTokens
                    worstCompletion += 4L * maxOutputTokens
                }

                else -> error("unknown arm $arm")
            }
        }
        val table = DeepSeekSpikePricing.table(model)
        fun cost(prompt: Long, completion: Long): Double =
            (prompt * table.inputMissUsdPerMillion + completion * table.outputUsdPerMillion) / 1_000_000.0
        return EstimateArm(
            arm = arm,
            model = model,
            thinking = thinking,
            resultFormat = resultFormat,
            contextMaxTokens = contextMaxTokens,
            maxOutputTokens = maxOutputTokens,
            scenarioExecutions = scenarios.size,
            estimatedPromptTokens = promptTotal,
            estimatedCompletionTokens = completionTotal,
            estimatedCostUsd = cost(promptTotal, completionTotal),
            worstCaseTotalRounds = worstRounds,
            worstCasePromptTokens = worstPrompt,
            worstCaseCompletionTokens = worstCompletion,
            worstCaseCostUsd = cost(worstPrompt, worstCompletion),
        )
    }

    fun estimateAll(): JSONObject {
        val minimalScenarios = estimateMinimalScenarioList()
        val minimalA = estimateArm("A", minimalScenarios, "deepseek-flash")
        val minimalB = estimateArm("B", minimalScenarios, "deepseek-flash")
        val anchor = DeepSeekSpikeScenarios.ANCHOR
        val variations = buildList {
            add(estimateArm("B", anchor, "deepseek-v4-pro"))
            add(estimateArm("B", anchor, "deepseek-flash", thinking = SpikeThinking.LOW))
            add(estimateArm("B", anchor, "deepseek-flash", resultFormat = SpikeResultFormat.RAW))
            add(estimateArm("B", anchor, "deepseek-flash", contextMaxTokens = 64_000))
            add(estimateArm("A", anchor, "deepseek-v4-pro"))
        }
        val totalMinimalCost = minimalA.estimatedCostUsd + minimalB.estimatedCostUsd
        val totalMinimalWorst = minimalA.worstCaseCostUsd + minimalB.worstCaseCostUsd
        return JSONObject()
            .put(
                "assumptions",
                JSONArray(
                    listOf(
                        "100% synthetic corpus; no real health data",
                        "peak official prices consulted 26/12/2026; no cache-hit credit in this estimate",
                        "3.5 chars/token conservative calibration; scenario-level rounds assumption (A: 1-2 planner + speaker; B: 1-3 API rounds)",
                        "minimal plan = arms A+B over 62 scenarios once plus 20 anchor scenarios once more (82 executions per arm)",
                        "worst-case ceiling = all rounds at context/max_tokens caps (not expected usage)",
                    ),
                ),
            )
            .put(
                "corpus",
                JSONObject()
                    .put("base", DeepSeekSpikeScenarios.BASE.size)
                    .put("extended", DeepSeekSpikeScenarios.EXTENDED.size)
                    .put("total", DeepSeekSpikeScenarios.ALL.size)
                    .put("anchor", DeepSeekSpikeScenarios.ANCHOR.size)
                    .put("minimalScenarioExecutionsPerArm", minimalScenarios.size),
            )
            .put("cloudSystemPromptChars", DeepSeekSpikePrompts.CLOUD_SYSTEM.length)
            .put("plannerSystemChars", CoachLivrePrompts.PLANNER_SYSTEM.length)
            .put("plannerSchemaChars", CoachLivreTools.plannerSchemaJson().length)
            .put("cloudToolsJsonChars", DeepSeekSpikeTools.cloudToolsJson().length)
            .put(
                "minimalPlan",
                JSONObject()
                    .put("arms", JSONArray(listOf(minimalA.toJson(), minimalB.toJson())))
                    .put("totalEstimatedCostUsd", totalMinimalCost)
                    .put("totalWorstCaseCostUsd", totalMinimalWorst),
            )
            .put("variations", JSONArray(variations.map { it.toJson() }))
            .put("strictMode", "outside the spike: optional tool parameters not redesigned for all-required schema")
    }
}
