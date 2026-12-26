package com.meucoach.proxy

import kotlin.math.ceil
import kotlin.math.floor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class LivreChatConfigTest {
    @Test
    fun `default livre config pins flash non-thinking budget and derived body limit`() {
        val config = LivreChatConfig(apiKey = "test-key")

        assertEquals("deepseek-flash", config.model)
        assertEquals(1200, config.maxOutputTokens)
        assertEquals(0.6, config.temperature)
        assertEquals(32_000, config.contextTokens)
        assertEquals(3.5, config.charsPerToken)
        assertEquals(500, config.marginTokens)
        assertEquals(128, config.maxMessages)
        assertEquals(15_000L, config.inactivityTimeoutMs)
        assertEquals(45_000L, config.totalTimeoutMs)
        assertEquals(120, config.rateLimit)
        assertEquals(60L, config.rateWindowSeconds)
        assertEquals(30_300, config.maxInputTokens)
        assertEquals(ceil(CANONICAL_LIVRE_TOOLS_JSON.length / 3.5).toInt(), config.toolsTokens)
        assertEquals(30_300 - config.toolsTokens, config.maxMessageTokens)
        assertEquals(
            floor(config.maxMessageTokens * 3.5).toInt(),
            config.maxMessageChars,
        )
        assertEquals(
            floor(config.maxMessageTokens * 3.5).toInt() * 4 + 8 * 1024,
            config.maxBodyBytes,
        )
        assertTrue(
            config.maxBodyBytes > DEFAULT_MAX_BODY_BYTES,
            "the livre body cap must be derived from the 32k context, not the legacy 256 KB default",
        )
    }

    @Test
    fun `body cap shrinks with context and grows with output and margin`() {
        val base = defaultLivreMaxBodyBytes()
        val smaller = defaultLivreMaxBodyBytes(contextTokens = 16_000)
        val biggerOutput = defaultLivreMaxBodyBytes(maxOutputTokens = 2_400)
        val biggerMargin = defaultLivreMaxBodyBytes(marginTokens = 1_000)

        assertTrue(smaller < base)
        assertTrue(biggerOutput < base)
        assertTrue(biggerMargin < base)
    }

    @Test
    fun `parse livre config reads env overrides without logging secrets`() {
        val config = parseLivreChatConfig(
            env = mapOf(
                "COACH_LIVRE_MODEL" to "deepseek-v4-pro",
                "COACH_LIVRE_MAX_OUTPUT_TOKENS" to "800",
                "COACH_LIVRE_TEMPERATURE" to "0.2",
                "COACH_LIVRE_CONTEXT_TOKENS" to "16000",
                "COACH_LIVRE_CHARS_PER_TOKEN" to "4.0",
                "COACH_LIVRE_MARGIN_TOKENS" to "200",
                "COACH_LIVRE_MAX_MESSAGES" to "10",
                "COACH_LIVRE_MAX_TOOL_CALLS" to "4",
                "COACH_LIVRE_MAX_BODY_BYTES" to "12345",
                "COACH_LIVRE_INACTIVITY_TIMEOUT_MS" to "100",
                "COACH_LIVRE_TOTAL_TIMEOUT_MS" to "200",
                "COACH_LIVRE_RATE_LIMIT" to "7",
                "COACH_LIVRE_RATE_WINDOW_SECONDS" to "30",
            ),
            deepSeekUrl = "https://example.invalid/chat",
            deepSeekKey = "server-secret",
        )

        assertEquals("https://example.invalid/chat", config.upstreamUrl)
        assertEquals("server-secret", config.apiKey)
        assertEquals("deepseek-v4-pro", config.model)
        assertEquals(800, config.maxOutputTokens)
        assertEquals(0.2, config.temperature)
        assertEquals(16_000, config.contextTokens)
        assertEquals(4.0, config.charsPerToken)
        assertEquals(200, config.marginTokens)
        assertEquals(10, config.maxMessages)
        assertEquals(4, config.maxToolCalls)
        assertEquals(12_345, config.maxBodyBytes)
        assertEquals(100L, config.inactivityTimeoutMs)
        assertEquals(200L, config.totalTimeoutMs)
        assertEquals(7, config.rateLimit)
        assertEquals(30L, config.rateWindowSeconds)
        assertTrue(!config.toString().contains("server-secret"))
    }

    @Test
    fun `parse livre config defaults when optional envs are blank and rejects invalid values`() {
        val config = parseLivreChatConfig(
            env = mapOf(
                "COACH_LIVRE_MODEL" to "  ",
                "COACH_LIVRE_MAX_BODY_BYTES" to "",
                "COACH_LIVRE_TOTAL_TIMEOUT_MS" to "",
            ),
            deepSeekUrl = DEFAULT_DEEPSEEK_URL,
            deepSeekKey = "",
        )
        assertEquals(DEFAULT_LIVRE_MODEL, config.model)
        assertEquals(defaultLivreMaxBodyBytes(), config.maxBodyBytes)
        assertEquals(DEFAULT_LIVRE_TOTAL_TIMEOUT_MS, config.totalTimeoutMs)

        assertFailsWith<IllegalArgumentException> {
            parseLivreChatConfig(
                env = mapOf("COACH_LIVRE_MODEL" to "deepseek-future"),
                deepSeekUrl = DEFAULT_DEEPSEEK_URL,
                deepSeekKey = "",
            )
        }
        assertFailsWith<IllegalArgumentException> {
            parseLivreChatConfig(
                env = mapOf(
                    "COACH_LIVRE_INACTIVITY_TIMEOUT_MS" to "500",
                    "COACH_LIVRE_TOTAL_TIMEOUT_MS" to "100",
                ),
                deepSeekUrl = DEFAULT_DEEPSEEK_URL,
                deepSeekKey = "",
            )
        }
        assertFailsWith<IllegalArgumentException> {
            parseLivreChatConfig(
                env = mapOf("COACH_LIVRE_MAX_OUTPUT_TOKENS" to "999999"),
                deepSeekUrl = DEFAULT_DEEPSEEK_URL,
                deepSeekKey = "",
            )
        }
        assertFailsWith<IllegalArgumentException> {
            parseLivreChatConfig(
                env = mapOf("COACH_LIVRE_TEMPERATURE" to "3"),
                deepSeekUrl = DEFAULT_DEEPSEEK_URL,
                deepSeekKey = "",
            )
        }
        assertFailsWith<IllegalArgumentException> {
            parseLivreChatConfig(
                env = mapOf("COACH_LIVRE_MAX_BODY_BYTES" to "not-a-number"),
                deepSeekUrl = DEFAULT_DEEPSEEK_URL,
                deepSeekKey = "",
            )
        }
    }

    @Test
    fun `pinned price table uses exact model ids and conservative fallback never substring`() {
        val usage = ModelUsage(promptTokens = 1000, completionTokens = 100, cacheHitTokens = 400)
        assertEquals(0.0003024, estimateDeepSeekCostUsd("deepseek-flash", usage), 1e-12)
        val pro = estimateDeepSeekCostUsd("deepseek-v4-pro", usage)
        assertEquals(0.0012056, pro, 1e-12)
        val unknownWithPro = estimateDeepSeekCostUsd("some-model-pro-alias", usage)
        val unknownWithoutPro = estimateDeepSeekCostUsd("some-model-flash-alias", usage)
        assertEquals(pro, unknownWithPro, 1e-12)
        assertEquals(pro, unknownWithoutPro, 1e-12)
        assertTrue(deepSeekPriceTable("deepseek-flash") != null)
        assertTrue(deepSeekPriceTable("deepseek-v4-pro") != null)
        assertEquals(null, deepSeekPriceTable("some-model-pro-alias"))
    }

    @Test
    fun `config rejects unknown models and inconsistent budgets`() {
        assertFailsWith<IllegalArgumentException> { LivreChatConfig(model = "deepseek-unknown") }
        assertFailsWith<IllegalArgumentException> { LivreChatConfig(maxOutputTokens = 0) }
        assertFailsWith<IllegalArgumentException> { LivreChatConfig(maxOutputTokens = 10_000) }
        assertFailsWith<IllegalArgumentException> { LivreChatConfig(temperature = -0.1) }
        assertFailsWith<IllegalArgumentException> { LivreChatConfig(temperature = 2.5) }
        assertFailsWith<IllegalArgumentException> { LivreChatConfig(contextTokens = 1000) }
        assertFailsWith<IllegalArgumentException> {
            LivreChatConfig(inactivityTimeoutMs = 200, totalTimeoutMs = 100)
        }
        assertFailsWith<IllegalArgumentException> { LivreChatConfig(maxBodyBytes = 0) }
    }
}
