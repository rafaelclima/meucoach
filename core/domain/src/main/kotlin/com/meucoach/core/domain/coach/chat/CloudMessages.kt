package com.meucoach.core.domain.coach.chat

import com.meucoach.core.coach.contract.CoachLivreCloudToolCall

/**
 * Exact message schema of the cloud Coach Livre passback (ADR 0099 §2.2/§7,
 * CP-02): only the four upstream roles `system|user|assistant|tool`. An
 * assistant message with tool calls keeps the model's [CoachLivreCloudToolCall]
 * verbatim (id, name and the raw `arguments` JSON string byte-for-byte);
 * every call is answered by exactly one `tool` message with the same
 * `tool_call_id`. Nothing here logs or reserializes tool arguments.
 */
sealed interface CloudMessage {
    val role: String

    data class System(val content: String) : CloudMessage {
        init {
            require(content.isNotBlank()) { "System message content must not be blank" }
        }

        override val role: String = "system"
    }

    data class User(val content: String) : CloudMessage {
        init {
            require(content.isNotBlank()) { "User message content must not be blank" }
        }

        override val role: String = "user"
    }

    data class Assistant(val content: String? = null, val toolCalls: List<CoachLivreCloudToolCall> = emptyList()) :
        CloudMessage {
        init {
            require(content != null || toolCalls.isNotEmpty()) {
                "Assistant message needs content or tool calls"
            }
            require(toolCalls.map { it.id }.distinct().size == toolCalls.size) {
                "Assistant tool call ids must be unique"
            }
        }

        override val role: String = "assistant"
    }

    data class Tool(val toolCallId: String, val content: String) : CloudMessage {
        init {
            require(toolCallId.isNotBlank()) { "Tool message tool_call_id must not be blank" }
            require(content.isNotBlank()) { "Tool message content must not be blank" }
        }

        override val role: String = "tool"
    }
}

/** Dependency-free JSON encoding of the closed passback message schema. */
object CloudMessageJson {
    fun encode(messages: List<CloudMessage>): String =
        messages.joinToString(separator = ",", prefix = "[", postfix = "]") {
            encodeMessage(it)
        }

    private fun encodeMessage(message: CloudMessage): String = buildString {
        append("{\"role\":")
        appendJsonString(message.role)
        when (message) {
            is CloudMessage.System -> appendContent(message.content)

            is CloudMessage.User -> appendContent(message.content)

            is CloudMessage.Tool -> {
                append(",\"tool_call_id\":")
                appendJsonString(message.toolCallId)
                appendContent(message.content)
            }

            is CloudMessage.Assistant -> {
                if (message.content == null) {
                    append(",\"content\":null")
                } else {
                    appendContent(message.content)
                }
                if (message.toolCalls.isNotEmpty()) {
                    append(",\"tool_calls\":[")
                    message.toolCalls.forEachIndexed { index, call ->
                        if (index > 0) append(',')
                        append("{\"id\":")
                        appendJsonString(call.id)
                        append(",\"type\":\"function\",\"function\":{\"name\":")
                        appendJsonString(call.name)
                        append(",\"arguments\":")
                        appendJsonString(call.argumentsJson)
                        append("}}")
                    }
                    append(']')
                }
            }
        }
        append('}')
    }

    private fun StringBuilder.appendContent(content: String) {
        append(",\"content\":")
        appendJsonString(content)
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
}

/**
 * Passback pairing rules of the native loop (auditoria P1-1, CP-02): an
 * assistant message with `tool_calls` must be followed immediately by
 * exactly one `tool` message per call, in call order, each with the matching
 * `tool_call_id`; a `tool` message never appears without that preceding
 * assistant. [validate] returns field-only errors (no argument/content
 * values); [pairToolResults] builds the exact ordered tool messages for a
 * round and rejects missing or extra ids.
 */
object CloudPassback {
    fun validate(messages: List<CloudMessage>): List<String> {
        if (messages.isEmpty()) return listOf("messages must not be empty")
        val errors = mutableListOf<String>()
        if (messages.first() !is CloudMessage.System) {
            errors += "first message must be system"
        }
        var index = 0
        while (index < messages.size) {
            val message = messages[index]
            index = when {
                message is CloudMessage.Tool -> {
                    errors += "tool message without preceding assistant tool call"
                    index + 1
                }

                message is CloudMessage.Assistant && message.toolCalls.isNotEmpty() ->
                    validateToolRound(messages, index, message, errors)

                else -> index + 1
            }
        }
        return errors
    }

    private fun validateToolRound(
        messages: List<CloudMessage>,
        start: Int,
        assistant: CloudMessage.Assistant,
        errors: MutableList<String>,
    ): Int {
        var next = start + 1
        for ((callIndex, call) in assistant.toolCalls.withIndex()) {
            val response = messages.getOrNull(next)
            if (response !is CloudMessage.Tool) {
                errors += "missing tool response #${callIndex + 1} for assistant tool call"
                return next
            }
            if (response.toolCallId != call.id) {
                errors += "tool response #${callIndex + 1} does not match tool call"
            }
            next++
        }
        if (next < messages.size && messages[next] is CloudMessage.Tool) {
            errors += "extra tool response after all tool calls"
            next = skipTools(messages, next)
        }
        return next
    }

    private fun skipTools(messages: List<CloudMessage>, start: Int): Int {
        var index = start
        while (index < messages.size && messages[index] is CloudMessage.Tool) index++
        return index
    }

    fun pairToolResults(
        assistant: CloudMessage.Assistant,
        resultsByCallId: Map<String, String>,
    ): List<CloudMessage.Tool> {
        require(assistant.toolCalls.isNotEmpty()) { "Assistant has no tool calls to pair" }
        val expectedIds = assistant.toolCalls.map { it.id }
        require(resultsByCallId.keys == expectedIds.toSet()) {
            "Tool results must match every tool call id exactly"
        }
        return assistant.toolCalls.map { call ->
            val content = requireNotNull(resultsByCallId[call.id]) { "Missing tool result for call" }
            CloudMessage.Tool(toolCallId = call.id, content = content)
        }
    }
}
