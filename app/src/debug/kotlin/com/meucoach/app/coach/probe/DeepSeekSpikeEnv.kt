package com.meucoach.app.coach.probe

import java.io.File

/**
 * Opt-in environment configuration of the CP-01 spike. The API key is only
 * read from the machine environment by the opt-in test, never written to a
 * file, build config, log or report. CI is always refused.
 */
object DeepSeekSpikeEnv {
    const val OPT_IN = "DEEPSEEK_SPIKE_OPT_IN"
    const val API_KEY = "DEEPSEEK_API_KEY"

    fun isCi(env: Map<String, String>): Boolean = env.containsKey("CI") || env.containsKey("GITHUB_ACTIONS")

    fun isOptIn(env: Map<String, String>): Boolean = env[OPT_IN] == "1" && !isCi(env) && !env[API_KEY].isNullOrBlank()

    fun apiKey(env: Map<String, String>): String = env[API_KEY].orEmpty()

    fun arms(env: Map<String, String>): List<String> = env["DEEPSEEK_SPIKE_ARMS"]
        ?.split(',')
        ?.map { it.trim().uppercase() }
        ?.filter { it.isNotEmpty() }
        ?.takeIf { it.isNotEmpty() }
        ?: listOf("A", "B")

    fun settingsFromEnv(arm: String, env: Map<String, String>): DeepSeekSpikeSettings {
        val subset = env["DEEPSEEK_SPIKE_SUBSET"]?.trim()?.ifEmpty { null } ?: "all"
        val defaultRuns = if (subset.equals("anchor", ignoreCase = true)) 2 else 1
        val runs = env["DEEPSEEK_SPIKE_RUNS"]?.toIntOrNull() ?: defaultRuns
        val anchorReruns = env["DEEPSEEK_SPIKE_ANCHOR_RERUNS"]?.toIntOrNull()
            ?: if (subset.equals("all", ignoreCase = true)) 1 else 0
        val thinking = when (env["DEEPSEEK_SPIKE_THINKING"]?.lowercase()) {
            null, "", "disabled", "off", "false" -> SpikeThinking.DISABLED
            "low" -> SpikeThinking.LOW
            "enabled", "on", "true", "high" -> SpikeThinking.ENABLED
            else -> error("invalid DEEPSEEK_SPIKE_THINKING")
        }
        val format = when (env["DEEPSEEK_SPIKE_RESULT_FORMAT"]?.lowercase()) {
            null, "", "digest" -> SpikeResultFormat.DIGEST
            "raw" -> SpikeResultFormat.RAW
            else -> error("invalid DEEPSEEK_SPIKE_RESULT_FORMAT")
        }
        val runId = env["DEEPSEEK_SPIKE_RUN_ID"]?.trim()?.ifEmpty { null }
            ?: ("r" + (System.currentTimeMillis() / 1000).toString())
        val outDir = env["DEEPSEEK_SPIKE_OUT_DIR"]?.trim()?.ifEmpty { null }?.let { File(it) }
            ?: File(System.getProperty("java.io.tmpdir"), "meucoach-deepseek-spike/$runId")
        return DeepSeekSpikeSettings(
            arm = arm,
            model = env["DEEPSEEK_SPIKE_MODEL"]?.trim()?.ifEmpty { null } ?: "deepseek-flash",
            thinking = thinking,
            resultFormat = format,
            maxOutputTokens = env["DEEPSEEK_SPIKE_MAX_OUTPUT_TOKENS"]?.toIntOrNull() ?: 1200,
            temperature = env["DEEPSEEK_SPIKE_TEMPERATURE"]?.toDoubleOrNull() ?: 0.6,
            contextMaxTokens = env["DEEPSEEK_SPIKE_CONTEXT_TOKENS"]?.toIntOrNull() ?: 32_000,
            subset = subset,
            runs = runs,
            anchorReruns = anchorReruns,
            runId = runId,
            outDir = outDir,
            baseUrl = env["DEEPSEEK_SPIKE_BASE_URL"]?.trim()?.ifEmpty { null }
                ?: DeepSeekSpikeClient.DEFAULT_BASE_URL,
            connectTimeoutMs = env["DEEPSEEK_SPIKE_CONNECT_TIMEOUT_MS"]?.toIntOrNull() ?: 10_000,
            readTimeoutMs = env["DEEPSEEK_SPIKE_READ_TIMEOUT_MS"]?.toIntOrNull() ?: 30_000,
            maxApiRounds = env["DEEPSEEK_SPIKE_MAX_ROUNDS"]?.toIntOrNull() ?: 4,
            maxCalls = env["DEEPSEEK_SPIKE_MAX_CALLS"]?.toIntOrNull() ?: 8,
            totalDeadlineMs = env["DEEPSEEK_SPIKE_TOTAL_DEADLINE_MS"]?.toLongOrNull() ?: 60_000L,
            blindSeed = env["DEEPSEEK_SPIKE_BLIND_SEED"]?.toLongOrNull() ?: 20261226L,
        )
    }
}
