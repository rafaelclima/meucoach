package com.meucoach.core.coach.contract

/**
 * NDJSON wire protocol between the cloud Coach Livre route in the proxy and
 * the app (ADR 0099 §2.2, CP-02 decision): exactly one JSON object per line,
 * no SSE framing, one of the four events below and nothing else. The proxy
 * never forwards `reasoning_content`, raw prompts, tool arguments/results,
 * auth headers or upstream error bodies; this protocol carries only the
 * final answer text, complete tool calls, typed completion metadata or a
 * typed error code.
 */
enum class CoachLivreCloudFinishReason(val wire: String, val normalStop: Boolean) {
    STOP("stop", true),
    TOOL_CALLS("tool_calls", true),
    LENGTH("length", false),
    CONTENT_FILTER("content_filter", false),
    INSUFFICIENT_SYSTEM_RESOURCE("insufficient_system_resource", false),
    ABORTED("aborted", false),
    ;

    companion object {
        fun fromWire(value: String): CoachLivreCloudFinishReason? = entries.firstOrNull { it.wire == value }
    }
}

/** Typed error codes of the NDJSON `error` event (never a raw upstream body). */
enum class CoachLivreCloudErrorCode(val wire: String) {
    INVALID_REQUEST("invalid_request"),
    UNAUTHORIZED("unauthorized"),
    RATE_LIMITED("rate_limited"),
    BUDGET_EXCEEDED("budget_exceeded"),
    TIMEOUT("timeout"),
    CANCELLED("cancelled"),
    LENGTH("length"),
    CONTENT_FILTER("content_filter"),
    INSUFFICIENT_SYSTEM_RESOURCE("insufficient_system_resource"),
    ABORTED("aborted"),
    INVALID_RESPONSE("invalid_response"),
    UPSTREAM_UNAVAILABLE("upstream_unavailable"),
    UPSTREAM_ERROR("upstream_error"),
    ;

    companion object {
        fun fromWire(value: String): CoachLivreCloudErrorCode? = entries.firstOrNull { it.wire == value }
    }
}

/** One complete tool call as returned by the model; [argumentsJson] is kept verbatim. */
data class CoachLivreCloudToolCall(val id: String, val name: String, val argumentsJson: String) {
    init {
        require(id.isNotBlank()) { "Tool call id must not be blank" }
        require(name.isNotBlank()) { "Tool call name must not be blank" }
    }
}

/** Token usage of one model round, in upstream field names (cache hit/miss real). */
data class CoachLivreCloudUsage(
    val promptTokens: Int,
    val completionTokens: Int,
    val promptCacheHitTokens: Int = 0,
    val promptCacheMissTokens: Int = 0,
    val totalTokens: Int = promptTokens + completionTokens,
) {
    init {
        require(promptTokens >= 0) { "promptTokens must not be negative" }
        require(completionTokens >= 0) { "completionTokens must not be negative" }
        require(promptCacheHitTokens >= 0) { "promptCacheHitTokens must not be negative" }
        require(promptCacheMissTokens >= 0) { "promptCacheMissTokens must not be negative" }
        require(totalTokens >= 0) { "totalTokens must not be negative" }
    }
}

/**
 * One NDJSON line of the cloud Coach Livre stream. [toNdjsonLine] returns a
 * single compact JSON object without a trailing newline; the writer appends
 * `\n`. Text and strings are JSON-escaped, so a line never contains a raw
 * line break.
 */
sealed interface CoachLivreCloudEvent {
    fun toNdjsonLine(): String

    data class TextDelta(val text: String) : CoachLivreCloudEvent {
        init {
            require(text.isNotEmpty()) { "TextDelta must not be empty" }
        }

        override fun toNdjsonLine(): String = buildString {
            append("""{"type":"text_delta","text":""")
            appendJsonString(text)
            append('}')
        }
    }

    data class ToolCalls(val calls: List<CoachLivreCloudToolCall>) : CoachLivreCloudEvent {
        init {
            require(calls.isNotEmpty()) { "ToolCalls must not be empty" }
            require(calls.map { it.id }.distinct().size == calls.size) {
                "ToolCalls ids must be unique"
            }
        }

        override fun toNdjsonLine(): String = buildString {
            append("""{"type":"tool_calls","calls":[""")
            calls.forEachIndexed { index, call ->
                if (index > 0) append(',')
                append("""{"id":""")
                appendJsonString(call.id)
                append(""","name":""")
                appendJsonString(call.name)
                append(""","arguments":""")
                appendJsonString(call.argumentsJson)
                append('}')
            }
            append("]}")
        }
    }

    data class Done(
        val finishReason: CoachLivreCloudFinishReason,
        val model: String,
        val usage: CoachLivreCloudUsage,
    ) : CoachLivreCloudEvent {
        init {
            require(model.isNotBlank()) { "Done model must not be blank" }
        }

        override fun toNdjsonLine(): String = buildString {
            append("""{"type":"done","finish_reason":""")
            appendJsonString(finishReason.wire)
            append(""","model":""")
            appendJsonString(model)
            append(""","usage":{"prompt_tokens":""")
            append(usage.promptTokens)
            append(""","completion_tokens":""")
            append(usage.completionTokens)
            append(""","prompt_cache_hit_tokens":""")
            append(usage.promptCacheHitTokens)
            append(""","prompt_cache_miss_tokens":""")
            append(usage.promptCacheMissTokens)
            append(""","total_tokens":""")
            append(usage.totalTokens)
            append("}}}")
        }
    }

    data class Error(val code: CoachLivreCloudErrorCode) : CoachLivreCloudEvent {
        override fun toNdjsonLine(): String = buildString {
            append("""{"type":"error","code":""")
            appendJsonString(code.wire)
            append('}')
        }
    }
}

private fun StringBuilder.appendJsonString(value: String) {
    append('"')
    value.forEach { character ->
        when (character) {
            '"' -> append("\\\"")

            '\\' -> append("\\\\")

            '\n' -> append("\\n")

            '\r' -> append("\\r")

            '\t' -> append("\\t")

            else -> {
                if (character < ' ') {
                    append("\\u")
                    append(character.code.toString(16).padStart(4, '0'))
                } else {
                    append(character)
                }
            }
        }
    }
    append('"')
}
