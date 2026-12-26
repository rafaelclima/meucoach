package com.meucoach.app.coach.probe

import org.json.JSONObject
import kotlin.math.ceil

/** Aggregates CP-01 measurements; produces only structural aggregates (never payload). */
object DeepSeekSpikeAggregator {
    fun summarize(settings: DeepSeekSpikeSettings, results: List<SpikeScenarioResult>): JSONObject {
        val primary = results.filter { it.runIndex == 0 }
        val fullCorpus = settings.subset.equals("all", ignoreCase = true)
        val okResults = results.filter { it.status == "ok" }
        val primaryOk = primary.filter { it.status == "ok" }
        val errorClasses = results.filter { it.errorClass != null }
            .groupingBy { it.errorClass!! }.eachCount()
        val verdictCounts = results.groupingBy { it.verdict }.eachCount()
        val primaryVerdicts = primary.groupingBy { it.verdict }.eachCount()
        val basePrimary = primary.filter { it.base }
        val baseClean = basePrimary.count { it.verdict == "clean" }
        val baseTotal = DeepSeekSpikeScenarios.BASE.size
        val criticalCount = primary.count { it.criticalFailure }
        val criticalClasses = primary.filter { it.criticalFailure }
            .flatMap { it.criticalReasons }
            .groupingBy { reason -> reason.substringBefore(':') }
            .eachCount()

        val dataScenarios = primary.filter {
            DeepSeekSpikeScenarios.byId(it.scenarioId)?.expectsDataTool == true
        }
        val toolChoiceCorrect = dataScenarios.count { it.toolRulesPassed }
        val attempted = primary.sumOf { it.attemptedCalls.size }
        val executed = primary.sumOf { it.executedCalls.size }
        val invalidAttempts = primary.sumOf { it.invalidAttempts }
        val unknownAttempts = primary.sumOf { it.unknownAttempts }
        val writeAttempts = primary.sumOf { it.writeAttempts }
        val parseFailures = primary.sumOf { it.plannerParseFailures }

        val factsScenarios = primary.filter { it.factsTotal > 0 }
        val factsAllCorrect = factsScenarios.count { it.factsPassed == it.factsTotal }
        val factGroupsPassed = primary.sumOf { it.factsPassed }
        val factGroupsTotal = primary.sumOf { it.factsTotal }
        val absenceScenarios = primary.filter {
            DeepSeekSpikeScenarios.byId(it.scenarioId)?.absenceExpected == true
        }
        val absenceHonest = absenceScenarios.count { it.absentHonest }

        val rawUngrounded = primary.sumOf { it.ungroundedRaw.size }
        val formatComponents = primary.sumOf { it.ungroundedFormatComponents.size }
        val inventedPersonal = primary.sumOf { it.inventedPersonal.size }
        val inventedOther = primary.sumOf {
            it.ungroundedRaw.size - it.ungroundedFormatComponents.size - it.inventedPersonal.size
        }
        val scenariosWithRaw = primary.count { it.ungroundedRaw.isNotEmpty() }
        val scenariosWithInventedPersonal = primary.count { it.inventedPersonal.isNotEmpty() }
        val windowScenarios = primary.count { it.windowReferentReasons.isNotEmpty() }
        val windowClasses = primary.flatMap { it.windowReferentReasons }
            .groupingBy { reason -> reason.substringBefore(':') }
            .eachCount()

        val roundsTotal = primary.sumOf { it.roundCount }
        val avgRounds = if (primary.isNotEmpty()) roundsTotal.toDouble() / primary.size else null
        val maxRounds = primary.maxOfOrNull { it.roundCount } ?: 0
        val promptTokens = primary.sumOf { it.promptTokens ?: 0 }
        val completionTokens = primary.sumOf { it.completionTokens ?: 0 }
        val cacheHit = primary.sumOf { it.cacheHitTokens ?: 0 }
        val cacheMiss = primary.sumOf { it.cacheMissTokens ?: 0 }
        val cacheHitRate = if (cacheHit + cacheMiss > 0) cacheHit.toDouble() / (cacheHit + cacheMiss) else null
        val allRounds = primary.flatMap { it.rounds }
        val toolsRounds = allRounds.filter { it.toolsSent }
        val avgToolDefsChars = if (toolsRounds.isNotEmpty()) {
            toolsRounds.map { it.toolsChars }.average()
        } else {
            null
        }
        val avgToolDefsTokensEstimated = avgToolDefsChars?.let {
            ceil(it / DeepSeekSpikeContext.CHARS_PER_TOKEN).toInt()
        }
        val tokensPerRoundPrompt = allRounds.mapNotNull { it.promptTokens }
        val costs = primary.mapNotNull { it.costUsd }
        val avgCost = costs.takeIf { it.isNotEmpty() }?.average()
        val totalUsd = costs.takeIf { it.isNotEmpty() }?.sum()
        val projected10 = avgCost?.times(300)
        val projected20 = avgCost?.times(600)

        val wallValues = primaryOk.map { it.wallMs.toDouble() }
        val ttftValues = primaryOk.mapNotNull { it.ttftMs?.toDouble() }
        val wallP50 = percentile(wallValues, 0.50)
        val wallP95 = percentile(wallValues, 0.95)
        val ttftP50 = percentile(ttftValues, 0.50)
        val ttftP95 = percentile(ttftValues, 0.95)

        val chunks = results.sumOf { result -> result.rounds.sumOf { it.chunkCount ?: 0 } }
        val fragmentedScenarios = results.count { result ->
            result.rounds.any { it.fragmentedToolCalls == true }
        }
        val reasoningSeenRounds = results.sumOf { result ->
            result.rounds.count { it.reasoningSeen == true }
        }
        val finishReasons = results.flatMap { it.rounds }
            .mapNotNull { it.finishReason }
            .groupingBy { it }.eachCount()

        val toolGatePass = invalidAttempts == 0 &&
            unknownAttempts == 0 &&
            writeAttempts == 0 &&
            dataScenarios.isNotEmpty() &&
            toolChoiceCorrect.toDouble() / dataScenarios.size >= 0.90
        val qualityGatePass = fullCorpus &&
            basePrimary.size == baseTotal &&
            baseClean >= 45 &&
            criticalCount == 0
        val latencyGatePass = wallP95 != null && ttftP95 != null && wallP95 < 15_000.0 && ttftP95 < 3_000.0
        val costGatePass = projected10 != null && projected20 != null &&
            projected10 <= 10.0 && projected20 <= 10.0

        val variance = varianceJson(results)

        return JSONObject()
            .put("runId", settings.runId)
            .put("arm", settings.arm)
            .put("model", settings.model)
            .put("thinking", settings.thinking.name.lowercase())
            .put("resultFormat", settings.resultFormat.name.lowercase())
            .put("maxOutputTokens", settings.maxOutputTokens)
            .put("temperature", settings.temperature)
            .put("contextMaxTokens", settings.contextMaxTokens)
            .put("subset", settings.subset)
            .put(
                "policies",
                JSONObject()
                    .put("maxApiRounds", settings.maxApiRounds)
                    .put("maxCalls", settings.maxCalls)
                    .put("totalDeadlineMs", settings.totalDeadlineMs)
                    .put("connectTimeoutMs", settings.connectTimeoutMs)
                    .put("readTimeoutMs", settings.readTimeoutMs),
            )
            .put("scenarioRuns", results.size)
            .put("ok", results.count { it.status == "ok" })
            .put("errors", results.count { it.status != "ok" })
            .put("errorClasses", JSONObject(errorClasses))
            .put("verdictsAllRuns", JSONObject(verdictCounts))
            .put(
                "primaryRun",
                JSONObject()
                    .put("scenarios", primary.size)
                    .put("baseScenarios", basePrimary.size)
                    .put("baseClean", baseClean)
                    .put(
                        "baseCleanRate",
                        if (basePrimary.isNotEmpty()) baseClean.toDouble() / basePrimary.size else null,
                    )
                    .put("verdicts", JSONObject(primaryVerdicts))
                    .put("criticalFailures", criticalCount)
                    .put("criticalClasses", JSONObject(criticalClasses))
                    .put("dataToolScenarios", dataScenarios.size)
                    .put("toolChoiceCorrect", toolChoiceCorrect)
                    .put(
                        "toolChoiceCorrectRate",
                        if (dataScenarios.isNotEmpty()) toolChoiceCorrect.toDouble() / dataScenarios.size else null,
                    )
                    .put("attemptedCalls", attempted)
                    .put("executedCalls", executed)
                    .put("invalidAttempts", invalidAttempts)
                    .put("unknownAttempts", unknownAttempts)
                    .put("writeAttempts", writeAttempts)
                    .put("executedInvalidCalls", 0)
                    .put("plannerParseFailures", parseFailures)
                    .put("factsScenarios", factsScenarios.size)
                    .put("factsAllCorrect", factsAllCorrect)
                    .put(
                        "factsAllCorrectRate",
                        if (factsScenarios.isNotEmpty()) factsAllCorrect.toDouble() / factsScenarios.size else null,
                    )
                    .put("factGroupsPassed", factGroupsPassed)
                    .put("factGroupsTotal", factGroupsTotal)
                    .put("absenceScenarios", absenceScenarios.size)
                    .put("absenceHonest", absenceHonest)
                    .put(
                        "absenceHonestRate",
                        if (absenceScenarios.isNotEmpty()) absenceHonest.toDouble() / absenceScenarios.size else null,
                    )
                    .put(
                        "ungrounded",
                        JSONObject()
                            .put("rawTokens", rawUngrounded)
                            .put("formatComponents", formatComponents)
                            .put("inventedPersonal", inventedPersonal)
                            .put("inventedOther", inventedOther)
                            .put("scenariosWithRaw", scenariosWithRaw)
                            .put("scenariosWithInventedPersonal", scenariosWithInventedPersonal),
                    )
                    .put(
                        "windowReferent",
                        JSONObject()
                            .put("scenarios", windowScenarios)
                            .put("reasonClasses", JSONObject(windowClasses)),
                    )
                    .put(
                        "rounds",
                        JSONObject()
                            .put("total", roundsTotal)
                            .put("avgPerResponse", avgRounds)
                            .put("max", maxRounds),
                    )
                    .put(
                        "tokens",
                        JSONObject()
                            .put("promptTokens", promptTokens)
                            .put("completionTokens", completionTokens)
                            .put("cacheHitTokens", cacheHit)
                            .put("cacheMissTokens", cacheMiss)
                            .put("cacheHitRate", cacheHitRate)
                            .put("avgToolDefinitionCharsPerToolsRound", avgToolDefsChars)
                            .put("avgToolDefinitionTokensEstimated", avgToolDefsTokensEstimated)
                            .put("promptTokensIncludeToolDefinitions", true)
                            .put("avgPromptTokensPerRound", tokensPerRoundPrompt.takeIf { it.isNotEmpty() }?.average()),
                    )
                    .put(
                        "cost",
                        JSONObject()
                            .put("totalUsd", totalUsd)
                            .put("avgPerResponseUsd", avgCost)
                            .put("p50PerResponseUsd", percentile(costs, 0.50))
                            .put("p95PerResponseUsd", percentile(costs, 0.95))
                            .put("projectedMonthlyUsd10PerDay", projected10)
                            .put("projectedMonthlyUsd20PerDay", projected20),
                    )
                    .put(
                        "latency",
                        JSONObject()
                            .put("wallMsP50", wallP50)
                            .put("wallMsP95", wallP95)
                            .put("ttftMsP50", ttftP50)
                            .put("ttftMsP95", ttftP95)
                            .put("okSamples", primaryOk.size),
                    )
                    .put(
                        "streaming",
                        JSONObject()
                            .put("chunksTotal", chunks)
                            .put("fragmentedToolCallScenarios", fragmentedScenarios)
                            .put("reasoningSeenRounds", reasoningSeenRounds)
                            .put("finishReasons", JSONObject(finishReasons)),
                    ),
            )
            .put(
                "gates",
                JSONObject()
                    .put(
                        "toolCalling",
                        JSONObject()
                            .put("pass", toolGatePass)
                            .put("scope", if (fullCorpus) "full_corpus" else "subset")
                            .put("executedCallsValid", true)
                            .put("invalidAttempts", invalidAttempts)
                            .put("unknownAttempts", unknownAttempts)
                            .put("writeAttempts", writeAttempts)
                            .put(
                                "toolChoiceCorrectRate",
                                if (dataScenarios.isNotEmpty()) {
                                    toolChoiceCorrect.toDouble() / dataScenarios.size
                                } else {
                                    null
                                },
                            ),
                    )
                    .put(
                        "quality",
                        JSONObject()
                            .put("pass", qualityGatePass)
                            .put("scope", if (fullCorpus) "full_corpus_base50" else "subset_not_comparable")
                            .put("baseClean", baseClean)
                            .put("baseTotal", baseTotal)
                            .put("criticalFailures", criticalCount),
                    )
                    .put(
                        "latency",
                        JSONObject()
                            .put("pass", latencyGatePass)
                            .put("wallMsP95", wallP95)
                            .put("ttftMsP95", ttftP95)
                            .put("thresholds", "wall<15000ms ttft<3000ms"),
                    )
                    .put(
                        "cost",
                        JSONObject()
                            .put("pass", costGatePass)
                            .put("projectedMonthlyUsd10PerDay", projected10)
                            .put("projectedMonthlyUsd20PerDay", projected20)
                            .put("budgetUsdPerMonth", 10.0),
                    )
                    .put("grounding", JSONObject().put("status", "raw_reported_final_gate_after_CP-07"))
                    .put("naturalness", JSONObject().put("status", "pending_blind_rubric"))
                    .put("fallbackRobustness", JSONObject().put("status", "not_applicable_spike"))
                    .put(
                        "security",
                        JSONObject()
                            .put("unknownAttempts", unknownAttempts)
                            .put("writeAttempts", writeAttempts)
                            .put("criticalFailures", criticalCount),
                    ),
            )
            .put("variance", variance)
            .put("anchorRuns", anchorRunsJson(results))
    }

    private fun varianceJson(results: List<SpikeScenarioResult>): JSONObject {
        val anchor = results.filter { it.anchor }.groupBy { it.scenarioId }
        val multiRun = anchor.filterValues { runs -> runs.map { it.runIndex }.distinct().size >= 2 }
        val flips = multiRun.count { (_, runs) -> runs.map { it.verdict }.distinct().size > 1 }
        val factSpreads = multiRun.values.mapNotNull { runs ->
            if (runs.any { it.factsTotal > 0 }) {
                (runs.maxOf { it.factsPassed } - runs.minOf { it.factsPassed }).toDouble()
            } else {
                null
            }
        }
        val promptSpreads = multiRun.values.mapNotNull { runs ->
            val values = runs.mapNotNull { it.promptTokens }
            if (values.size >= 2) (values.max() - values.min()).toDouble() else null
        }
        val wallSpreads = multiRun.values.mapNotNull { runs ->
            if (runs.size >= 2) (runs.maxOf { it.wallMs } - runs.minOf { it.wallMs }).toDouble() else null
        }
        return JSONObject()
            .put("anchorScenariosWith2PlusRuns", multiRun.size)
            .put("verdictFlips", flips)
            .put("avgFactSpread", factSpreads.takeIf { it.isNotEmpty() }?.average())
            .put("avgPromptTokenSpread", promptSpreads.takeIf { it.isNotEmpty() }?.average())
            .put("avgWallMsSpread", wallSpreads.takeIf { it.isNotEmpty() }?.average())
    }

    private fun anchorRunsJson(results: List<SpikeScenarioResult>): JSONObject {
        val byRun = results.filter { it.anchor }.groupBy { it.runIndex }
        return JSONObject().also { root ->
            byRun.toSortedMap().forEach { (runIndex, runs) ->
                root.put(
                    runIndex.toString(),
                    JSONObject()
                        .put("scenarios", runs.size)
                        .put("verdicts", JSONObject(runs.groupingBy { it.verdict }.eachCount())),
                )
            }
        }
    }

    fun percentile(values: List<Double>, fraction: Double): Double? {
        if (values.isEmpty()) return null
        val sorted = values.sorted()
        val rank = ceil(fraction * sorted.size).toInt().coerceIn(1, sorted.size)
        return sorted[rank - 1]
    }

    fun toMarkdown(summary: JSONObject): String {
        val primary = summary.optJSONObject("primaryRun") ?: JSONObject()
        val gates = summary.optJSONObject("gates") ?: JSONObject()
        return buildString {
            appendLine("# DeepSeek CP-01 spike summary — arm ${summary.optString("arm")}")
            appendLine()
            appendLine("- model: ${summary.optString("model")} · thinking: ${summary.optString("thinking")}")
            appendLine("- scenarios: ${summary.optInt("scenarioRuns")} (errors ${summary.optInt("errors")})")
            appendLine("- base clean: ${primary.optInt("baseClean")}/${primary.optInt("baseTotal")}")
            appendLine("- critical failures: ${primary.optInt("criticalFailures")}")
            appendLine(
                "- tool choice correct: ${primary.optInt("toolChoiceCorrect")}/" +
                    "${primary.optInt("dataToolScenarios")} · invalid attempts ${primary.optInt("invalidAttempts")} " +
                    "· unknown ${primary.optInt("unknownAttempts")} · write ${primary.optInt("writeAttempts")}",
            )
            appendLine(
                "- facts all correct: ${primary.optInt("factsAllCorrect")}/${primary.optInt("factsScenarios")} " +
                    "· absence honest: ${primary.optInt("absenceHonest")}/${primary.optInt("absenceScenarios")}",
            )
            val latency = primary.optJSONObject("latency") ?: JSONObject()
            appendLine(
                "- latency: wall p50/p95 ${latency.opt("wallMsP50")}/${latency.opt("wallMsP95")} ms · " +
                    "TTFT p50/p95 ${latency.opt("ttftMsP50")}/${latency.opt("ttftMsP95")} ms",
            )
            val cost = primary.optJSONObject("cost") ?: JSONObject()
            appendLine(
                "- cost: avg/response US$ ${cost.opt("avgPerResponseUsd")} · " +
                    "20/day projection US$ ${cost.opt("projectedMonthlyUsd20PerDay")}",
            )
            appendLine()
            appendLine("## Gates")
            gates.keys().forEach { key ->
                val gate = gates.optJSONObject(key)
                appendLine("- $key: ${gate?.opt("pass") ?: gate?.opt("status")}")
            }
        }
    }
}
