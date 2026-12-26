package com.meucoach.proxy

/**
 * Pinned DeepSeek peak-price table (official pricing consulted 26/12/2026:
 * api-docs.deepseek.com/quick_start/pricing). The proxy quotes conservative
 * peak prices and discounts real cache hits; billing is always upstream.
 * Models are looked up by exact pinned id — never by substring heuristics.
 */
internal data class DeepSeekPriceTable(
    val inputMissUsdPerMillion: Double,
    val inputHitUsdPerMillion: Double,
    val outputUsdPerMillion: Double,
)

internal val DEEPSEEK_PRICE_TABLES: Map<String, DeepSeekPriceTable> = mapOf(
    "deepseek-flash" to DeepSeekPriceTable(
        inputMissUsdPerMillion = 0.30,
        inputHitUsdPerMillion = 0.006,
        outputUsdPerMillion = 1.20,
    ),
    "deepseek-v4-pro" to DeepSeekPriceTable(
        inputMissUsdPerMillion = 1.32,
        inputHitUsdPerMillion = 0.044,
        outputUsdPerMillion = 3.96,
    ),
)

/**
 * Unknown legacy model ids fall back to the highest pinned table so a cost
 * estimate can never undercharge (and never depends on the model name text).
 */
private val FALLBACK_DEEPSEEK_PRICE_TABLE: DeepSeekPriceTable =
    DEEPSEEK_PRICE_TABLES.getValue("deepseek-v4-pro")

internal fun deepSeekPriceTable(model: String): DeepSeekPriceTable? = DEEPSEEK_PRICE_TABLES[model]

/**
 * Conservative peak-price estimate (USD) for DeepSeek usage. The proxy is
 * stateless; the budget tracker is an operational alert, not billing.
 */
internal fun estimateDeepSeekCostUsd(model: String, usage: ModelUsage): Double {
    val table = deepSeekPriceTable(model) ?: FALLBACK_DEEPSEEK_PRICE_TABLE
    val prompt = usage.promptTokens ?: 0
    val hit = (usage.cacheHitTokens ?: 0).coerceIn(0, prompt)
    val miss = (prompt - hit).coerceAtLeast(0)
    val completion = usage.completionTokens ?: 0
    return (
        miss * table.inputMissUsdPerMillion +
            hit * table.inputHitUsdPerMillion +
            completion * table.outputUsdPerMillion
        ) / 1_000_000.0
}
