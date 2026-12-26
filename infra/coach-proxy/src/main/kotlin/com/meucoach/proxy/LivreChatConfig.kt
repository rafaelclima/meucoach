package com.meucoach.proxy

import com.meucoach.core.coach.contract.CoachLivreTools
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.jsonArray
import kotlin.math.ceil
import kotlin.math.floor

internal const val LIVRE_CHAT_PATH = "/api/v1/coach/livre/chat"
internal const val LIVRE_NDJSON_CONTENT_TYPE = "application/x-ndjson; charset=UTF-8"
internal const val DEFAULT_LIVRE_MODEL = "deepseek-flash"
internal const val DEFAULT_LIVRE_CONTEXT_TOKENS = 32_000
internal const val DEFAULT_LIVRE_CHARS_PER_TOKEN = 3.5
internal const val DEFAULT_LIVRE_OUTPUT_TOKENS = 1_200
internal const val DEFAULT_LIVRE_MARGIN_TOKENS = 500
internal const val DEFAULT_LIVRE_MESSAGE_OVERHEAD_TOKENS = 8
internal const val DEFAULT_LIVRE_MAX_MESSAGES = 128
internal const val DEFAULT_LIVRE_MAX_TOOL_CALLS = 32
internal const val DEFAULT_LIVRE_TEMPERATURE = 0.6
internal const val DEFAULT_LIVRE_INACTIVITY_TIMEOUT_MS = 15_000L
internal const val DEFAULT_LIVRE_TOTAL_TIMEOUT_MS = 45_000L
internal const val DEFAULT_LIVRE_RATE_LIMIT = 120
internal const val DEFAULT_LIVRE_RATE_WINDOW_SECONDS = 60L
internal const val LIVRE_MAX_OUTPUT_TOKENS_HARD_CAP = 8_192
internal const val LIVRE_JSON_ENVELOPE_ALLOWANCE_BYTES = 8 * 1024
internal const val LIVRE_MAX_UTF8_BYTES_PER_CHAR = 4
internal const val LIVRE_MAX_SSE_LINE_BYTES = 1_000_000

internal val CANONICAL_LIVRE_TOOLS_JSON: String by lazy { CoachLivreTools.cloudToolsJson() }

internal val CANONICAL_LIVRE_TOOLS: JsonArray by lazy {
    Json.parseToJsonElement(CANONICAL_LIVRE_TOOLS_JSON).jsonArray
}

internal fun livreToolsTokens(charsPerToken: Double): Int =
    ceil(CANONICAL_LIVRE_TOOLS_JSON.length / charsPerToken).toInt()

/**
 * Body ceiling derived from the calibrated context budget (ADR 0099 DP-20):
 * messages share the context cap with the canonical tools, the explicit output
 * reserve and the safety margin. Worst-case JSON encoding is bounded at four
 * UTF-8 bytes per UTF-16 char plus a small envelope allowance; the legacy
 * 256 KB default is not a premise of this route.
 */
internal fun defaultLivreMaxBodyBytes(
    contextTokens: Int = DEFAULT_LIVRE_CONTEXT_TOKENS,
    charsPerToken: Double = DEFAULT_LIVRE_CHARS_PER_TOKEN,
    maxOutputTokens: Int = DEFAULT_LIVRE_OUTPUT_TOKENS,
    marginTokens: Int = DEFAULT_LIVRE_MARGIN_TOKENS,
): Int {
    require(charsPerToken > 0.0 && charsPerToken.isFinite()) { "charsPerToken must be positive" }
    val messageTokens = contextTokens - maxOutputTokens - marginTokens - livreToolsTokens(charsPerToken)
    require(messageTokens > 0) { "context budget must leave room for messages" }
    val messageChars = floor(messageTokens * charsPerToken).toLong()
    return (
        messageChars * LIVRE_MAX_UTF8_BYTES_PER_CHAR + LIVRE_JSON_ENVELOPE_ALLOWANCE_BYTES
        ).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
}

/**
 * Server-pinned configuration of `POST /api/v1/coach/livre/chat`. The model,
 * tools, thinking mode, max output tokens, temperature and stream flags are
 * fixed by the server; the request from the app carries only `messages`.
 */
internal data class LivreChatConfig(
    val upstreamUrl: String = DEFAULT_DEEPSEEK_URL,
    val apiKey: String = "",
    val model: String = DEFAULT_LIVRE_MODEL,
    val maxOutputTokens: Int = DEFAULT_LIVRE_OUTPUT_TOKENS,
    val temperature: Double = DEFAULT_LIVRE_TEMPERATURE,
    val contextTokens: Int = DEFAULT_LIVRE_CONTEXT_TOKENS,
    val charsPerToken: Double = DEFAULT_LIVRE_CHARS_PER_TOKEN,
    val marginTokens: Int = DEFAULT_LIVRE_MARGIN_TOKENS,
    val messageOverheadTokens: Int = DEFAULT_LIVRE_MESSAGE_OVERHEAD_TOKENS,
    val maxMessages: Int = DEFAULT_LIVRE_MAX_MESSAGES,
    val maxToolCalls: Int = DEFAULT_LIVRE_MAX_TOOL_CALLS,
    val maxBodyBytes: Int = defaultLivreMaxBodyBytes(
        contextTokens = contextTokens,
        charsPerToken = charsPerToken,
        maxOutputTokens = maxOutputTokens,
        marginTokens = marginTokens,
    ),
    val inactivityTimeoutMs: Long = DEFAULT_LIVRE_INACTIVITY_TIMEOUT_MS,
    val totalTimeoutMs: Long = DEFAULT_LIVRE_TOTAL_TIMEOUT_MS,
    val rateLimit: Int = DEFAULT_LIVRE_RATE_LIMIT,
    val rateWindowSeconds: Long = DEFAULT_LIVRE_RATE_WINDOW_SECONDS,
) {
    val toolsTokens: Int get() = livreToolsTokens(charsPerToken)
    val maxInputTokens: Int get() = contextTokens - maxOutputTokens - marginTokens
    val maxMessageTokens: Int get() = maxInputTokens - toolsTokens
    val maxMessageChars: Int get() = floor(maxMessageTokens * charsPerToken).toInt()

    init {
        require(upstreamUrl.isNotBlank()) { "COACH_LIVRE upstream URL must not be blank" }
        require(model in DEEPSEEK_PRICE_TABLES) {
            "COACH_LIVRE_MODEL must be a pinned DeepSeek model (${DEEPSEEK_PRICE_TABLES.keys.joinToString()})"
        }
        require(maxOutputTokens in 1..LIVRE_MAX_OUTPUT_TOKENS_HARD_CAP) {
            "COACH_LIVRE_MAX_OUTPUT_TOKENS must be in 1..$LIVRE_MAX_OUTPUT_TOKENS_HARD_CAP"
        }
        require(temperature.isFinite() && temperature in 0.0..2.0) {
            "COACH_LIVRE_TEMPERATURE must be in 0..2"
        }
        require(contextTokens > 0) { "COACH_LIVRE_CONTEXT_TOKENS must be positive" }
        require(charsPerToken > 0.0 && charsPerToken.isFinite()) {
            "COACH_LIVRE_CHARS_PER_TOKEN must be positive"
        }
        require(marginTokens >= 0) { "COACH_LIVRE_MARGIN_TOKENS must not be negative" }
        require(messageOverheadTokens >= 0) { "message overhead must not be negative" }
        require(maxMessages > 0) { "COACH_LIVRE_MAX_MESSAGES must be positive" }
        require(maxToolCalls > 0) { "COACH_LIVRE_MAX_TOOL_CALLS must be positive" }
        require(maxMessageTokens > 0) {
            "context budget must leave room for messages after tools/output/margin"
        }
        require(maxBodyBytes > 0) { "COACH_LIVRE_MAX_BODY_BYTES must be positive" }
        require(inactivityTimeoutMs > 0) { "COACH_LIVRE_INACTIVITY_TIMEOUT_MS must be positive" }
        require(totalTimeoutMs >= inactivityTimeoutMs) {
            "COACH_LIVRE_TOTAL_TIMEOUT_MS must be >= COACH_LIVRE_INACTIVITY_TIMEOUT_MS"
        }
        require(rateLimit > 0) { "COACH_LIVRE_RATE_LIMIT must be positive" }
        require(rateWindowSeconds > 0) { "COACH_LIVRE_RATE_WINDOW_SECONDS must be positive" }
    }

    /** Redacts the server key so config diagnostics can never leak it. */
    override fun toString(): String = "LivreChatConfig(upstreamUrl=$upstreamUrl, model=$model, apiKey=***, " +
        "maxOutputTokens=$maxOutputTokens, temperature=$temperature, " +
        "contextTokens=$contextTokens, charsPerToken=$charsPerToken, " +
        "marginTokens=$marginTokens, messageOverheadTokens=$messageOverheadTokens, " +
        "maxMessages=$maxMessages, maxToolCalls=$maxToolCalls, maxBodyBytes=$maxBodyBytes, " +
        "inactivityTimeoutMs=$inactivityTimeoutMs, totalTimeoutMs=$totalTimeoutMs, " +
        "rateLimit=$rateLimit, rateWindowSeconds=$rateWindowSeconds)"
}

internal fun parseLivreChatConfig(
    env: Map<String, String>,
    deepSeekUrl: String,
    deepSeekKey: String,
): LivreChatConfig {
    fun raw(name: String): String? = env[name]?.trim()?.takeIf { it.isNotEmpty() }
    fun int(name: String, default: Int): Int = raw(name)?.let {
        it.toIntOrNull() ?: throw IllegalArgumentException("$name must be an integer")
    } ?: default
    fun long(name: String, default: Long): Long = raw(name)?.let {
        it.toLongOrNull() ?: throw IllegalArgumentException("$name must be an integer")
    } ?: default
    fun double(name: String, default: Double): Double = raw(name)?.let {
        it.toDoubleOrNull() ?: throw IllegalArgumentException("$name must be a number")
    } ?: default

    val contextTokens = int("COACH_LIVRE_CONTEXT_TOKENS", DEFAULT_LIVRE_CONTEXT_TOKENS)
    val charsPerToken = double("COACH_LIVRE_CHARS_PER_TOKEN", DEFAULT_LIVRE_CHARS_PER_TOKEN)
    val maxOutputTokens = int("COACH_LIVRE_MAX_OUTPUT_TOKENS", DEFAULT_LIVRE_OUTPUT_TOKENS)
    val marginTokens = int("COACH_LIVRE_MARGIN_TOKENS", DEFAULT_LIVRE_MARGIN_TOKENS)
    val maxBodyBytes = raw("COACH_LIVRE_MAX_BODY_BYTES")?.let {
        it.toIntOrNull() ?: throw IllegalArgumentException("COACH_LIVRE_MAX_BODY_BYTES must be an integer")
    } ?: defaultLivreMaxBodyBytes(
        contextTokens = contextTokens,
        charsPerToken = charsPerToken,
        maxOutputTokens = maxOutputTokens,
        marginTokens = marginTokens,
    )
    return LivreChatConfig(
        upstreamUrl = deepSeekUrl,
        apiKey = deepSeekKey,
        model = raw("COACH_LIVRE_MODEL") ?: DEFAULT_LIVRE_MODEL,
        maxOutputTokens = maxOutputTokens,
        temperature = double("COACH_LIVRE_TEMPERATURE", DEFAULT_LIVRE_TEMPERATURE),
        contextTokens = contextTokens,
        charsPerToken = charsPerToken,
        marginTokens = marginTokens,
        messageOverheadTokens = int(
            "COACH_LIVRE_MESSAGE_OVERHEAD_TOKENS",
            DEFAULT_LIVRE_MESSAGE_OVERHEAD_TOKENS,
        ),
        maxMessages = int("COACH_LIVRE_MAX_MESSAGES", DEFAULT_LIVRE_MAX_MESSAGES),
        maxToolCalls = int("COACH_LIVRE_MAX_TOOL_CALLS", DEFAULT_LIVRE_MAX_TOOL_CALLS),
        maxBodyBytes = maxBodyBytes,
        inactivityTimeoutMs = long(
            "COACH_LIVRE_INACTIVITY_TIMEOUT_MS",
            DEFAULT_LIVRE_INACTIVITY_TIMEOUT_MS,
        ),
        totalTimeoutMs = long("COACH_LIVRE_TOTAL_TIMEOUT_MS", DEFAULT_LIVRE_TOTAL_TIMEOUT_MS),
        rateLimit = int("COACH_LIVRE_RATE_LIMIT", DEFAULT_LIVRE_RATE_LIMIT),
        rateWindowSeconds = long(
            "COACH_LIVRE_RATE_WINDOW_SECONDS",
            DEFAULT_LIVRE_RATE_WINDOW_SECONDS,
        ),
    )
}
