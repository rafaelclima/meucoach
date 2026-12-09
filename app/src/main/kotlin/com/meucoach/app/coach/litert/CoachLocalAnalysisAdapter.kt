package com.meucoach.app.coach.litert

import com.meucoach.core.coach.contract.CoachAnalysisMode
import com.meucoach.core.coach.contract.CoachLocalAnalysisField
import com.meucoach.core.coach.contract.CoachResponseSchemas
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException

/**
 * Shape failure of the flat local analysis projection. It is not a transport
 * failure: [LiteRtCoachApi] retries the generation once with the repair
 * instruction before giving up and falling back to the proxy.
 */
internal class LocalAnalysisShapeException(message: String) : IOException(message)

/**
 * Maps the flat constrained-decoding shape from `CoachResponseSchemas
 * .localAnalysis` back to the canonical `{title, body, sections[], factsUsed,
 * suggestedAction}` contract. The shared parser and validator are unchanged:
 * they see exactly the same JSON the proxy would return.
 *
 * Pace notation is normalized only when the comma sits between the minutes
 * and seconds of a pace token (`6,15 por quilômetro` → `6:15 por quilômetro`)
 * or when a spelled value exactly matches a typed pace (`6 minutos por
 * quilômetro` → `6:00 por quilômetro`, including the pt-PT "quilómetro"); a
 * decimal distance such as `6,15 km` is left alone. The value itself is not
 * changed, and the validator still rejects any pace absent from the facts.
 */
internal object CoachLocalAnalysisAdapter {
    private val paceComma = Regex(
        """\b(\d{1,2}),(\d{2})(\s*(?:/km|min/km|por\s+km|por\s+quil[oóô]metros?))""",
        RegexOption.IGNORE_CASE,
    )
    private val spelledPace = Regex(
        """\b(\d{1,2})\s*(?:minutos?|mins?)(?:\s*e\s*(\d{1,2})\s*segundos?)?(\s*)""" +
            """((?:por\s+(?:km|quil[oóô]metros?)|/\s*km|min/km))\b""",
        RegexOption.IGNORE_CASE,
    )
    private val paceToken = Regex("""\b(\d{1,2}):(\d{2})\b""")

    fun normalizePaceCommas(text: String): String = paceComma.replace(text) { match ->
        "${match.groupValues[1]}:${match.groupValues[2]}${match.groupValues[3]}"
    }

    /**
     * The model occasionally writes "6 minutos por quilômetro" instead of
     * `6:00/km`. When the spelled value exactly matches a typed pace of the
     * cited facts, rewrite only the notation; otherwise leave it for the
     * repair pass/validator, never inventing or rounding a value.
     */
    fun normalizeSpelledPaces(text: String, allowedPaces: Set<Int>): String {
        if (allowedPaces.isEmpty()) return text
        return spelledPace.replace(text) { match ->
            val minutes = match.groupValues[1].toInt()
            val seconds = match.groupValues[2].ifEmpty { "0" }.toInt()
            if (seconds in 0..59 && minutes * 60 + seconds in allowedPaces) {
                "$minutes:${seconds.toString().padStart(2, '0')}" +
                    "${match.groupValues[3]}${match.groupValues[4]}"
            } else {
                match.value
            }
        }
    }

    fun toCanonical(raw: String, mode: CoachAnalysisMode, allowedPaces: Set<Int> = emptySet()): String {
        val normalized = normalizeSpelledPaces(normalizePaceCommas(raw), allowedPaces)
        if (spelledPace.containsMatchIn(normalized)) invalid("spelled pace")
        val candidate = jsonCandidate(normalized) ?: invalid("missing json object")
        val parsed = runCatching { JSONObject(candidate) }.getOrElse { invalid("invalid json") }
        val fields = CoachResponseSchemas.localAnalysisFields(mode)
        if (fields.all { parsed.opt(it.key) is String }) {
            return flatToCanonical(parsed, fields, allowedPaces)
        }
        if (parsed.has("sections")) {
            validateCanonicalSections(parsed)
            return candidate
        }
        invalid("missing local analysis fields")
    }

    /** First `{` through last `}`; tolerates fences and leading prose. */
    fun jsonCandidate(text: String): String? {
        val start = text.indexOf('{')
        val end = text.lastIndexOf('}')
        if (start < 0 || end <= start) return null
        return text.substring(start, end + 1)
    }

    private fun flatToCanonical(
        parsed: JSONObject,
        fields: List<CoachLocalAnalysisField>,
        allowedPaces: Set<Int>,
    ): String {
        val title = (parsed.opt("title") as? String)?.trim()
        val body = (parsed.opt("body") as? String)?.trim()
        if (title.isNullOrBlank() || body.isNullOrBlank()) invalid("blank title or body")
        val sections = JSONArray()
        val prose = StringBuilder().appendLine(title).appendLine(body)
        fields.forEach { field ->
            val text = (parsed.opt(field.key) as? String)?.trim()
            if (text.isNullOrBlank()) invalid("blank ${field.key}")
            sections.put(JSONObject().put("heading", field.heading).put("text", text))
            prose.appendLine(text)
        }
        validatePaces(prose.toString(), allowedPaces)
        val factUsed = (parsed.opt("factUsed") as? String)?.trim()?.takeIf { it.isNotEmpty() }
            ?: parsed.optJSONArray("factsUsed")?.optString(0)?.trim()?.takeIf { it.isNotEmpty() }
            ?: invalid("missing factUsed")
        val action = (parsed.opt("suggestedAction") as? String)?.takeIf { it.isNotBlank() }
            ?: invalid("missing suggestedAction")
        return JSONObject()
            .put("title", title)
            .put("body", body)
            .put("sections", sections)
            .put("factsUsed", JSONArray().put(factUsed))
            .put("suggestedAction", action)
            .toString()
    }

    /**
     * Same `m:ss` grammar the validator uses. When the model cites a pace
     * outside this turn's typed facts, ask for a repair instead of letting the
     * validator throw the whole narrative away. The value itself is never
     * rewritten.
     */
    private fun validatePaces(text: String, allowedPaces: Set<Int>) {
        if (allowedPaces.isEmpty()) return
        paceToken.findAll(text).forEach { match ->
            val seconds = match.groupValues[1].toInt() * 60 + match.groupValues[2].toInt()
            if (seconds !in allowedPaces) throw LocalAnalysisShapeException("pace not allowed")
        }
    }

    /**
     * A model that ignores the flat instruction may still emit the canonical
     * array. Accept it only when every slot is complete; empty placeholders
     * must trigger the repair pass instead of reaching the parser as a failure.
     */
    private fun validateCanonicalSections(parsed: JSONObject) {
        val sections = parsed.optJSONArray("sections") ?: invalid("invalid sections")
        if (sections.length() !in 3..4) invalid("wrong section count")
        for (index in 0 until sections.length()) {
            val row = sections.optJSONObject(index) ?: invalid("invalid section $index")
            val heading = row.opt("heading") as? String
            val text = row.opt("text") as? String
            if (heading.isNullOrBlank() || text.isNullOrBlank()) invalid("blank section $index")
        }
    }

    private fun invalid(message: String): Nothing = throw LocalAnalysisShapeException(message)
}
