package com.meucoach.core.coach.contract

/** Structured analysis modes with their own canonical schema shape. */
enum class CoachAnalysisMode {
    ANALYSIS,
    APPLY,
}

/**
 * One flat prose field of the local constrained-decoding schema. The local
 * engine writes [key]; the transport maps it to the canonical [heading] before
 * the shared parser/validator run (ADR 0084 D10/D11).
 */
data class CoachLocalAnalysisField(val key: String, val heading: String)

/**
 * JSON Schemas shared by the proxy contract and the LiteRT-LM constrained
 * decoding (ADR 0084 D10/D11). They are dependency-free: the module builds the
 * JSON strings itself so the app does not ship a JSON library and the proxy
 * can compile the same source.
 *
 * Only the schema subset LiteRT-LM 0.20.1 actually enforces is used
 * (`type`, `properties`, `required`, `items`, `minItems`, `maxItems`, `enum`).
 * Keywords such as `maxLength` and `additionalProperties` made the on-device
 * grammar fail in the L4 probe; output length is constrained by the prompt and
 * by the transport's early stop instead.
 */
object CoachResponseSchemas {
    /** `{title, body, bullets[]}` used by chat, explain, review and free answer. */
    fun chat(): String = chatSchema

    /** Review keeps the chat shape (title/body/bullets), as the proxy does. */
    fun review(): String = chatSchema

    /**
     * Canonical 3–4 sections plus mandatory `factsUsed`, kept for the shared
     * wire contract. `factsUsed` is the first property on purpose: the fact
     * gate is decided before the prose, so a truncated completion can never
     * look valid without citing a pack. The enum is built from the fact IDs
     * sent in this turn; constrained decoding cannot cite an ID outside the
     * packs.
     */
    fun analysis(mode: CoachAnalysisMode, factIds: List<String>): String {
        val ids = factIds.map { it.trim() }.distinct()
        require(ids.isNotEmpty()) { "analysis schema needs at least one fact id" }
        require(ids.none { it.isEmpty() }) { "analysis fact ids must not be blank" }
        val maxSections = if (mode == CoachAnalysisMode.APPLY) 3 else 4
        return buildString {
            append("""{"type":"object","properties":{""")
            append(""""factsUsed":{"type":"array","minItems":1,"maxItems":6,"items":{"type":"string","enum":[""")
            append(ids.joinToString(",") { quote(it) })
            append("""]}},""")
            append(""""title":{"type":"string"},""")
            append(""""body":{"type":"string"},""")
            append(
                """"sections":{"type":"array","minItems":3,"maxItems":$maxSections,"items":""" +
                    """{"type":"object","properties":{""" +
                    """"heading":{"type":"string"},""" +
                    """"text":{"type":"string"}},""" +
                    """"required":["heading","text"]}},""",
            )
            append(""""suggestedAction":{"type":"string","enum":["NONE","ADJUST_WEEK"]}},""")
            append(""""required":["factsUsed","title","body","sections","suggestedAction"]}""")
        }
    }

    /**
     * Flat local projection of [analysis]. The E2B fills fixed top-level prose
     * keys instead of an array of section objects: the L4 raw captures showed
     * the array shape producing empty placeholder sections. Headings are not
     * generated, so the model cannot drift into blank or bolded titles; the
     * transport restores the canonical `sections` before parsing.
     */
    fun localAnalysis(mode: CoachAnalysisMode, factIds: List<String>): String {
        val ids = factIds.map { it.trim() }.distinct()
        require(ids.isNotEmpty()) { "local analysis schema needs at least one fact id" }
        require(ids.none { it.isEmpty() }) { "local analysis fact ids must not be blank" }
        val fields = localAnalysisFields(mode)
        return buildString {
            append("""{"type":"object","properties":{""")
            append(""""factUsed":{"type":"string","enum":[""")
            append(ids.joinToString(",") { quote(it) })
            append("""]},""")
            append(""""title":{"type":"string"},""")
            append(""""body":{"type":"string"},""")
            fields.forEach { field ->
                append(""""${field.key}":{"type":"string"},""")
            }
            append(""""suggestedAction":{"type":"string","enum":["NONE","ADJUST_WEEK"]}},""")
            append(""""required":["factUsed","title","body",""")
            append(fields.joinToString(",") { quote(it.key) })
            append(""","suggestedAction"]}""")
        }
    }

    /** Local prose keys and the canonical heading each one becomes. */
    fun localAnalysisFields(mode: CoachAnalysisMode): List<CoachLocalAnalysisField> = when (mode) {
        CoachAnalysisMode.ANALYSIS -> listOf(
            CoachLocalAnalysisField("oQueFoiBem", "O que foi bem"),
            CoachLocalAnalysisField("oQueObservar", "O que observar"),
            CoachLocalAnalysisField("comoAplicar", "Como aplicar"),
        )

        CoachAnalysisMode.APPLY -> listOf(
            CoachLocalAnalysisField("comoExecutar", "Como executar"),
            CoachLocalAnalysisField("oQueObservar", "O que observar"),
            CoachLocalAnalysisField("seApertar", "Se apertar"),
        )
    }

    private val chatSchema: String = buildString {
        append("""{"type":"object","properties":{""")
        append(""""title":{"type":"string"},""")
        append(""""body":{"type":"string"},""")
        append(
            """"bullets":{"type":"array","maxItems":3,"items":""" +
                """{"type":"string"}}},""",
        )
        append(""""required":["title","body"]}""")
    }

    /**
     * Minimal JSON string quoting for schema enums. Fact IDs are generated by
     * the app, but escaping keeps the schema valid even if a future ID carries
     * a quote or backslash.
     */
    private fun quote(value: String): String = buildString {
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
