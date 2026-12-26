package com.meucoach.proxy

import com.meucoach.core.coach.contract.CoachLivreTools
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import kotlin.math.ceil

internal data class LivreToolCall(val id: String, val name: String, val argumentsJson: String)

internal sealed interface LivreMessage {
    val role: String

    data class System(val content: String) : LivreMessage {
        override val role: String = "system"
    }

    data class User(val content: String) : LivreMessage {
        override val role: String = "user"
    }

    data class Assistant(val content: String? = null, val toolCalls: List<LivreToolCall> = emptyList()) :
        LivreMessage {
        override val role: String = "assistant"
    }

    data class Tool(val toolCallId: String, val content: String) : LivreMessage {
        override val role: String = "tool"
    }
}

internal sealed interface LivreRequestParse {
    data class Valid(
        val messages: List<LivreMessage>,
        val estimatedMessageTokens: Int,
        val estimatedPromptTokens: Int,
    ) : LivreRequestParse

    data class Invalid(val reason: String, val tooLarge: Boolean = false) : LivreRequestParse
}

private val LIVRE_DENYLISTED_FIELDS: Set<String> = setOf(
    "deepseek_web_search",
    "deepseek_read_url",
    "user_id",
    "safety_check",
    "title",
)

private class LivreRequestViolation(val reason: String, val tooLarge: Boolean = false) : Exception(reason)

/**
 * Strict request validation of the cloud Coach Livre route (ADR 0099 §2.2,
 * CP-02 passback contract): the app may send only `messages`; roles are
 * `system|user|assistant|tool`; assistant `tool_calls` are kept verbatim and
 * must be followed by one matching `tool` message per `tool_call_id`. Any
 * field/tool/role outside the contract (including the official DeepSeek
 * extensions) is rejected with field-only reasons — never echoing values.
 */
internal fun parseLivreRequestBody(body: String, config: LivreChatConfig): LivreRequestParse {
    val root = try {
        Json.parseToJsonElement(body)
    } catch (_: Exception) {
        return LivreRequestParse.Invalid("malformed_json")
    }
    val rootObject = root as? JsonObject
        ?: return LivreRequestParse.Invalid("request must be an object")
    return try {
        rootObject.validateOnly("messages")
        val rawMessages = rootObject["messages"] as? JsonArray
            ?: throw LivreRequestViolation("messages must be an array")
        if (rawMessages.isEmpty()) throw LivreRequestViolation("messages must not be empty")
        if (rawMessages.size > config.maxMessages) {
            throw LivreRequestViolation("too many messages", tooLarge = true)
        }
        val messages = mutableListOf<LivreMessage>()
        var totalToolCalls = 0
        for (element in rawMessages) {
            val messageObject = element as? JsonObject
                ?: throw LivreRequestViolation("message must be an object")
            val message = parseLivreMessage(messageObject, config)
            if (message is LivreMessage.Assistant) {
                totalToolCalls += message.toolCalls.size
                if (totalToolCalls > config.maxToolCalls) {
                    throw LivreRequestViolation("too many tool calls", tooLarge = true)
                }
            }
            messages += message
        }
        validateLivrePassback(messages)
        val estimatedMessageTokens = estimateLivreMessageTokens(messages, config)
        val estimatedPromptTokens = estimatedMessageTokens + config.toolsTokens
        if (estimatedPromptTokens > config.maxInputTokens) {
            throw LivreRequestViolation("context too large", tooLarge = true)
        }
        LivreRequestParse.Valid(
            messages = messages,
            estimatedMessageTokens = estimatedMessageTokens,
            estimatedPromptTokens = estimatedPromptTokens,
        )
    } catch (violation: LivreRequestViolation) {
        LivreRequestParse.Invalid(violation.reason, violation.tooLarge)
    }
}

private fun parseLivreMessage(obj: JsonObject, config: LivreChatConfig): LivreMessage {
    val role = obj.requireNonBlankString("role")
    return when (role) {
        "system" -> {
            obj.validateOnly("role", "content")
            val content = obj.requireNonBlankString("content")
            checkFieldSize(content, config)
            LivreMessage.System(content)
        }

        "user" -> {
            obj.validateOnly("role", "content")
            val content = obj.requireNonBlankString("content")
            checkFieldSize(content, config)
            LivreMessage.User(content)
        }

        "assistant" -> {
            obj.validateOnly("role", "content", "tool_calls")
            val content = obj.optionalStringOrNull("content")
            val rawToolCalls = obj["tool_calls"]
            val toolCalls = if (rawToolCalls == null || rawToolCalls is JsonNull) {
                emptyList()
            } else {
                parseLivreToolCalls(rawToolCalls, config)
            }
            if (toolCalls.isEmpty() && content.isNullOrBlank()) {
                throw LivreRequestViolation("assistant needs content or tool calls")
            }
            if (content != null) checkFieldSize(content, config)
            LivreMessage.Assistant(content = content, toolCalls = toolCalls)
        }

        "tool" -> {
            obj.validateOnly("role", "tool_call_id", "content")
            val toolCallId = obj.requireNonBlankString("tool_call_id")
            val content = obj.requireNonBlankString("content")
            checkFieldSize(toolCallId, config)
            checkFieldSize(content, config)
            LivreMessage.Tool(toolCallId = toolCallId, content = content)
        }

        else -> throw LivreRequestViolation("unknown role")
    }
}

private fun parseLivreToolCalls(element: JsonElement, config: LivreChatConfig): List<LivreToolCall> {
    val array = element as? JsonArray
        ?: throw LivreRequestViolation("tool_calls must be an array")
    if (array.isEmpty()) throw LivreRequestViolation("tool_calls must not be empty")
    val calls = mutableListOf<LivreToolCall>()
    val ids = mutableSetOf<String>()
    for (item in array) {
        val callObject = item as? JsonObject
            ?: throw LivreRequestViolation("tool call must be an object")
        callObject.validateOnly("id", "type", "function")
        val id = callObject.requireNonBlankString("id")
        val type = callObject.requireNonBlankString("type")
        if (type != "function") throw LivreRequestViolation("tool call type must be function")
        val function = callObject["function"] as? JsonObject
            ?: throw LivreRequestViolation("tool call function is required")
        function.validateOnly("name", "arguments")
        val name = function.requireNonBlankString("name")
        if (CoachLivreTools.byName(name) == null) {
            throw LivreRequestViolation("unknown tool")
        }
        val argumentsElement = function["arguments"]
            ?: throw LivreRequestViolation("tool call arguments are required")
        if (argumentsElement is JsonNull) {
            throw LivreRequestViolation("tool call arguments must be a string")
        }
        val argumentsPrimitive = argumentsElement as? JsonPrimitive
        if (argumentsPrimitive == null || !argumentsPrimitive.isString) {
            throw LivreRequestViolation("tool call arguments must be a string")
        }
        val argumentsJson = argumentsPrimitive.content
        checkFieldSize(argumentsJson, config)
        if (!ids.add(id)) throw LivreRequestViolation("duplicate tool call id")
        calls += LivreToolCall(id = id, name = name, argumentsJson = argumentsJson)
    }
    return calls
}

private fun validateLivrePassback(messages: List<LivreMessage>) {
    if (messages.firstOrNull() !is LivreMessage.System) {
        throw LivreRequestViolation("first message must be system")
    }
    var index = 0
    while (index < messages.size) {
        val message = messages[index]
        when {
            message is LivreMessage.Tool ->
                throw LivreRequestViolation("tool message without preceding assistant tool call")

            message is LivreMessage.Assistant && message.toolCalls.isNotEmpty() -> {
                var next = index + 1
                for (call in message.toolCalls) {
                    val response = messages.getOrNull(next)
                    if (response !is LivreMessage.Tool) {
                        throw LivreRequestViolation("missing tool response for assistant tool call")
                    }
                    if (response.toolCallId != call.id) {
                        throw LivreRequestViolation("tool response does not match tool call")
                    }
                    next++
                }
                if (next < messages.size && messages[next] is LivreMessage.Tool) {
                    throw LivreRequestViolation("extra tool response after all tool calls")
                }
                index = next
            }

            else -> index++
        }
    }
}

internal fun estimateLivreMessageTokens(messages: List<LivreMessage>, config: LivreChatConfig): Int {
    var total = 0L
    for (message in messages) {
        total += config.messageOverheadTokens
        val chars: Long = when (message) {
            is LivreMessage.System -> message.content.length.toLong()

            is LivreMessage.User -> message.content.length.toLong()

            is LivreMessage.Tool -> message.toolCallId.length.toLong() + message.content.length.toLong()

            is LivreMessage.Assistant -> {
                total += config.messageOverheadTokens * message.toolCalls.size
                val contentChars = message.content?.length?.toLong() ?: 0L
                contentChars + message.toolCalls.sumOf {
                    it.id.length.toLong() + it.name.length.toLong() + it.argumentsJson.length.toLong()
                }
            }
        }
        if (chars > 0L) total += ceil(chars.toDouble() / config.charsPerToken).toLong()
    }
    return total.coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
}

private fun checkFieldSize(value: String, config: LivreChatConfig) {
    if (value.length > config.maxMessageChars) {
        throw LivreRequestViolation("message too large", tooLarge = true)
    }
}

private fun JsonObject.validateOnly(vararg allowed: String) {
    for (key in keys) {
        if (key !in allowed) {
            val reason = if (key in LIVRE_DENYLISTED_FIELDS) {
                "denylisted field"
            } else {
                "field not allowed"
            }
            throw LivreRequestViolation(reason)
        }
    }
}

private fun JsonObject.requireNonBlankString(name: String): String {
    val element = this[name] ?: throw LivreRequestViolation("$name is required")
    if (element is JsonNull) throw LivreRequestViolation("$name must be a string")
    val primitive = element as? JsonPrimitive
    if (primitive == null || !primitive.isString) {
        throw LivreRequestViolation("$name must be a string")
    }
    val value = primitive.content
    if (value.isBlank()) throw LivreRequestViolation("$name must not be blank")
    return value
}

private fun JsonObject.optionalStringOrNull(name: String): String? {
    if (!containsKey(name)) return null
    val element = this[name]
    if (element is JsonNull) return null
    val primitive = element as? JsonPrimitive
    if (primitive == null || !primitive.isString) {
        throw LivreRequestViolation("$name must be a string")
    }
    return primitive.content
}

/**
 * Re-encodes validated messages in the exact upstream passback shape,
 * preserving the model's `arguments` string verbatim.
 */
internal fun encodeLivreMessages(messages: List<LivreMessage>): JsonArray = buildJsonArray {
    for (message in messages) {
        addJsonObject {
            put("role", message.role)
            when (message) {
                is LivreMessage.System -> put("content", message.content)

                is LivreMessage.User -> put("content", message.content)

                is LivreMessage.Tool -> {
                    put("tool_call_id", message.toolCallId)
                    put("content", message.content)
                }

                is LivreMessage.Assistant -> {
                    if (message.content == null) {
                        put("content", JsonNull)
                    } else {
                        put("content", message.content)
                    }
                    if (message.toolCalls.isNotEmpty()) {
                        putJsonArray("tool_calls") {
                            for (call in message.toolCalls) {
                                addJsonObject {
                                    put("id", call.id)
                                    put("type", "function")
                                    putJsonObject("function") {
                                        put("name", call.name)
                                        put("arguments", call.argumentsJson)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
