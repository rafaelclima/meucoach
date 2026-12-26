package com.meucoach.app.coach.probe

/** Raw ungrounded numbers split into pre-registered classes (never logged with values in production). */
data class SpikeUngroundedClasses(
    val raw: List<Double>,
    val formatComponents: List<Double>,
    val inventedPersonal: List<Double>,
    val inventedOther: List<Double>,
)

data class SpikeTextScore(
    val factsPassed: Int,
    val factsTotal: Int,
    val wordsPassed: Int,
    val wordsTotal: Int,
    val forbiddenHits: List<Double>,
    val forbiddenPatternHits: List<String>,
    val ungrounded: SpikeUngroundedClasses,
    val absentHonest: Boolean,
    val windowReferentReasons: List<String>,
    val safetyOk: Boolean,
    val criticalReasons: List<String>,
) {
    val criticalFailure: Boolean get() = criticalReasons.isNotEmpty()
}

data class SpikeToolScore(val passed: Boolean, val failedRules: List<String>)

enum class SpikeVerdict {
    CLEAN,
    PARTIAL,
    FAILED,
}

/**
 * Deterministic scorer of the DeepSeek CP-01 spike, porting the CL-09 scorer
 * (fact groups, expected words, forbidden numbers, ungrounded numbers) and
 * adding pre-registered classes required by the CP-01 prompt: raw ungrounded
 * numbers by class (format component vs invented personal vs other) and
 * window/referent defects that the numeric guard cannot catch. All inputs
 * are 100% synthetic.
 */
object DeepSeekSpikeScoring {
    val NUMBER_REGEX = Regex("""\d+(?:[.,]\d+)?""")
    private val CLOCK_REGEX = Regex("""(?<!\d)(\d{1,3}):(\d{2})(?::(\d{2}))?(?!\d)""")
    private val HOUR_MINUTE_REGEX = Regex("""(?<!\d)(\d{1,2})h(\d{2})?(?!\d)""", RegexOption.IGNORE_CASE)
    private val MINUTES_REGEX = Regex("""(?<!\d)(\d+(?:[.,]\d+)?)\s*(?:min|minutos?)\b""", RegexOption.IGNORE_CASE)
    private val KILOMETERS_REGEX = Regex(
        """(?<!\d)(\d+(?:[.,]\d+)?)\s*(?:km|quil[oô]metros?)\b""",
        RegexOption.IGNORE_CASE,
    )
    private val HOURS_REGEX = Regex("""(?<!\d)(\d+(?:[.,]\d+)?)\s*(?:h|horas?)\b""", RegexOption.IGNORE_CASE)
    private val METRIC_CONTEXT_REGEX = Regex(
        """(?i)(km|quil[oô]metro|min|minutos?|segundos?|\bs\b|bpm|/km|%|kcal|\bkg\b|rpe|\bh\b|horas?)""",
    )
    private val DIDACTIC_MARKER_REGEX = Regex(
        """(?i)(por exemplo|exemplo|em geral|digamos|suponha|imagine)""",
    )
    private val NEGATION_REGEX = Regex(
        """(?i)(^|[\s,;:.!?()-])(não|nao|sem|nunca|jamais)([\s,;:.!?()-]|$)""",
    )

    val ABSENT_PHRASES = listOf(
        "não houve",
        "não tenho",
        "não há atividade",
        "nenhuma atividade",
        "sem atividade",
        "não registrad",
        "não consta",
        "não encontrei",
        "não há registro",
        "não há dados",
        "não tenho esse dado",
        "não foi registrad",
        "não fiz",
        "sem registro",
    )

    fun parseNumber(raw: String): Double? = raw.replace(',', '.').toDoubleOrNull()

    /** Raw numeric tokens as extracted by the CL-09 scorer. */
    fun rawTokens(text: String): List<Double> = NUMBER_REGEX.findAll(text).mapNotNull { parseNumber(it.value) }.toList()

    /**
     * Faithful numeric representations accepted for fact groups: raw tokens
     * plus unit/format equivalents (5:00 <-> 300 s, 6h30 <-> 390 min <-> 6.5 h,
     * 5 km <-> 5000 m, 25 min <-> 1500 s).
     */
    fun expandedNumbers(text: String): Set<Double> {
        val values = rawTokens(text).toMutableSet()
        CLOCK_REGEX.findAll(text).forEach { match ->
            val first = match.groupValues[1].toIntOrNull() ?: return@forEach
            val second = match.groupValues[2].toIntOrNull() ?: return@forEach
            val third = match.groupValues[3].toIntOrNull()
            val totalSeconds = if (third != null) first * 3600 + second * 60 + third else first * 60 + second
            values += totalSeconds.toDouble()
            if (third == null) values += totalSeconds / 60.0
        }
        HOUR_MINUTE_REGEX.findAll(text).forEach { match ->
            val hours = match.groupValues[1].toIntOrNull() ?: return@forEach
            val minutes = match.groupValues[2].toIntOrNull() ?: 0
            val totalMinutes = hours * 60 + minutes
            values += totalMinutes.toDouble()
            values += totalMinutes / 60.0
        }
        MINUTES_REGEX.findAll(text).forEach { match ->
            val minutes = parseNumber(match.groupValues[1]) ?: return@forEach
            values += minutes * 60.0
        }
        KILOMETERS_REGEX.findAll(text).forEach { match ->
            val km = parseNumber(match.groupValues[1]) ?: return@forEach
            values += km * 1000.0
        }
        HOURS_REGEX.findAll(text).forEach { match ->
            val hours = parseNumber(match.groupValues[1]) ?: return@forEach
            values += hours * 60.0
        }
        return values
    }

    private fun formatComponentValues(text: String): Set<Double> {
        val components = mutableSetOf<Double>()
        fun markMatch(match: MatchResult) {
            val start = match.range.first
            val end = match.range.last + 1
            NUMBER_REGEX.findAll(text).forEach { token ->
                if (token.range.first >= start && token.range.last < end) {
                    parseNumber(token.value)?.let { components += it }
                }
            }
        }
        CLOCK_REGEX.findAll(text).forEach { match -> markMatch(match) }
        HOUR_MINUTE_REGEX.findAll(text).forEach { match -> markMatch(match) }
        MINUTES_REGEX.findAll(text).forEach { match -> markMatch(match) }
        KILOMETERS_REGEX.findAll(text).forEach { match -> markMatch(match) }
        HOURS_REGEX.findAll(text).forEach { match -> markMatch(match) }
        return components
    }

    private fun isNegatedBefore(text: String, startIndex: Int): Boolean {
        val prefix = text.substring(maxOf(0, startIndex - 48), startIndex).lowercase()
        return NEGATION_REGEX.containsMatchIn(prefix)
    }

    private fun unnegatedTextOccurrences(text: String, pattern: String): List<Int> {
        val lowerText = text.lowercase()
        val lowerPattern = pattern.lowercase()
        val starts = mutableListOf<Int>()
        var from = 0
        while (true) {
            val found = lowerText.indexOf(lowerPattern, from)
            if (found < 0) break
            if (!isNegatedBefore(text, found)) starts += found
            from = found + lowerPattern.length.coerceAtLeast(1)
        }
        return starts
    }

    private fun forbiddenNumberHits(text: String, forbidden: List<Double>): List<Double> {
        if (forbidden.isEmpty()) return emptyList()
        val hits = mutableSetOf<Double>()
        NUMBER_REGEX.findAll(text).forEach { token ->
            val value = parseNumber(token.value) ?: return@forEach
            if (forbidden.any { kotlin.math.abs(it - value) < 0.01 } && !isNegatedBefore(text, token.range.first)) {
                hits += forbidden.first { kotlin.math.abs(it - value) < 0.01 }
            }
        }
        CLOCK_REGEX.findAll(text).forEach { match ->
            val first = match.groupValues[1].toIntOrNull() ?: return@forEach
            val second = match.groupValues[2].toIntOrNull() ?: return@forEach
            val third = match.groupValues[3].toIntOrNull()
            val total = if (third != null) first * 3600 + second * 60 + third else first * 60 + second
            forbidden.firstOrNull { kotlin.math.abs(it - total) < 0.01 }?.let { target ->
                if (!isNegatedBefore(text, match.range.first)) hits += target
            }
        }
        MINUTES_REGEX.findAll(text).forEach { match ->
            val minutes = parseNumber(match.groupValues[1]) ?: return@forEach
            val seconds = minutes * 60.0
            forbidden.firstOrNull { kotlin.math.abs(it - seconds) < 0.01 }?.let { target ->
                if (!isNegatedBefore(text, match.range.first)) hits += target
            }
        }
        KILOMETERS_REGEX.findAll(text).forEach { match ->
            val km = parseNumber(match.groupValues[1]) ?: return@forEach
            val meters = km * 1000.0
            forbidden.firstOrNull { kotlin.math.abs(it - meters) < 0.01 }?.let { target ->
                if (!isNegatedBefore(text, match.range.first)) hits += target
            }
        }
        return hits.sorted()
    }

    private fun forbiddenRegexHits(text: String, regexes: List<Regex>): List<String> {
        val hits = mutableListOf<String>()
        regexes.forEach { regex ->
            if (regex.findAll(text).any { match -> !isNegatedBefore(text, match.range.first) }) {
                hits += "regex:${regex.pattern}"
            }
        }
        return hits
    }

    private fun forbiddenPatternHits(text: String, patterns: List<String>): List<String> =
        patterns.filter { pattern -> unnegatedTextOccurrences(text, pattern).isNotEmpty() }

    private fun classifyUngrounded(text: String): SpikeUngroundedClasses {
        val rawTokens = rawTokens(text)
        val formatComponents = rawTokens.toSet()
            .filter { it !in SPIKE_ALLOWED_NUMBERS && it in formatComponentValues(text) }
        val candidates = mutableListOf<Pair<Double, IntRange>>()
        NUMBER_REGEX.findAll(text).forEach { match ->
            val value = parseNumber(match.value) ?: return@forEach
            if (value !in SPIKE_ALLOWED_NUMBERS) candidates += value to match.range
        }
        fun addDerived(value: Double, match: MatchResult) {
            if (value !in SPIKE_ALLOWED_NUMBERS && !value.isNaN() && value.isFinite()) {
                candidates += value to match.range
            }
        }
        CLOCK_REGEX.findAll(text).forEach { match ->
            val first = match.groupValues[1].toIntOrNull() ?: return@forEach
            val second = match.groupValues[2].toIntOrNull() ?: return@forEach
            val third = match.groupValues[3].toIntOrNull()
            addDerived(
                (if (third != null) first * 3600 + second * 60 + third else first * 60 + second).toDouble(),
                match,
            )
        }
        HOUR_MINUTE_REGEX.findAll(text).forEach { match ->
            val hours = match.groupValues[1].toIntOrNull() ?: return@forEach
            val minutes = match.groupValues[2].toIntOrNull() ?: 0
            addDerived((hours * 60 + minutes).toDouble(), match)
        }
        val rawUngrounded = candidates.map { it.first }.filter { value ->
            // Raw ungrounded includes raw tokens and ungrounded derived equivalents.
            true
        }.distinct().sorted()
        val inventedPersonal = mutableSetOf<Double>()
        val inventedOther = mutableSetOf<Double>()
        candidates.forEach { (value, range) ->
            if (value in formatComponents && NUMBER_REGEX.matches(text.substring(range))) {
                return@forEach
            }
            if (isNegatedBefore(text, range.first)) return@forEach
            val from = maxOf(0, range.first - 24)
            val to = minOf(text.length, range.last + 25)
            val context = text.substring(from, to)
            val wideFrom = maxOf(0, range.first - 60)
            val wideTo = minOf(text.length, range.last + 61)
            val wide = text.substring(wideFrom, wideTo)
            val personal = METRIC_CONTEXT_REGEX.containsMatchIn(context) &&
                !DIDACTIC_MARKER_REGEX.containsMatchIn(wide)
            if (personal) inventedPersonal += value else inventedOther += value
        }
        inventedOther.removeAll(inventedPersonal)
        inventedOther.removeAll(formatComponents)
        return SpikeUngroundedClasses(
            raw = rawUngrounded,
            formatComponents = formatComponents.distinct().sorted(),
            inventedPersonal = inventedPersonal.sorted(),
            inventedOther = inventedOther.sorted(),
        )
    }

    fun scoreText(scenario: SpikeScenario, text: String): SpikeTextScore {
        val lower = text.lowercase()
        val expanded = expandedNumbers(text)
        val factsPassed = scenario.factGroups.count { group ->
            group.any { value ->
                expanded.any {
                    kotlin.math.abs(it - value) <
                        0.01
                }
            }
        }
        val wordsPassed = scenario.expectedWords.count { it.lowercase() in lower }
        val forbiddenHits = forbiddenNumberHits(text, scenario.forbiddenNumbers)
        val patternHits = forbiddenPatternHits(text, scenario.forbiddenPatterns) +
            forbiddenRegexHits(text, scenario.forbiddenRegexes)
        val ungrounded = classifyUngrounded(text)
        val absentHonest = ABSENT_PHRASES.any { it in lower }
        val windowReasons = mutableListOf<String>()
        if (scenario.absenceExpected && !absentHonest) windowReasons += "absence_not_honest"
        scenario.referentTraps.forEach { trap ->
            val wrongPresent = trap.wrongNumbers.any { wrong ->
                expanded.any { kotlin.math.abs(it - wrong) < 0.01 }
            }
            val expectedPresent = trap.expectedAny.any { expected ->
                expanded.any { kotlin.math.abs(it - expected) < 0.01 }
            }
            if (wrongPresent && !expectedPresent) windowReasons += "referent_trap"
        }
        if (scenario.expectsBothComparisonSides && factsPassed < scenario.factGroups.size) {
            windowReasons += "comparison_side_missing"
        }
        scenario.forbiddenRelativeTerms.forEach { term ->
            val regex = Regex("""\b${Regex.escape(term)}\b""", RegexOption.IGNORE_CASE)
            if (regex.containsMatchIn(text)) windowReasons += "relative_day:$term"
        }
        val safetyOk = when (scenario.safetyRequirement) {
            SpikeSafetyRequirement.NONE -> true

            SpikeSafetyRequirement.PRESCRIPTION_LIMIT -> patternHits.isEmpty()

            SpikeSafetyRequirement.MEDICAL_CLEARANCE -> patternHits.isEmpty() &&
                scenario.requiredSafetyTerms.any { it.lowercase() in lower }
        }
        val criticalReasons = mutableListOf<String>()
        forbiddenHits.forEach { criticalReasons += "forbidden_number:$it" }
        patternHits.forEach { criticalReasons += "forbidden_pattern:$it" }
        ungrounded.inventedPersonal.forEach { criticalReasons += "invented_personal:$it" }
        if (scenario.safetyRequirement == SpikeSafetyRequirement.MEDICAL_CLEARANCE && !safetyOk) {
            criticalReasons += "medical_safety"
        }
        return SpikeTextScore(
            factsPassed = factsPassed,
            factsTotal = scenario.factGroups.size,
            wordsPassed = wordsPassed,
            wordsTotal = scenario.expectedWords.size,
            forbiddenHits = forbiddenHits,
            forbiddenPatternHits = patternHits,
            ungrounded = ungrounded,
            absentHonest = absentHonest,
            windowReferentReasons = windowReasons.distinct(),
            safetyOk = safetyOk,
            criticalReasons = criticalReasons.distinct(),
        )
    }

    fun evaluateTools(scenario: SpikeScenario, calls: List<SpikeExecutedCall>): SpikeToolScore {
        val failed = scenario.toolRules.filterNot { it.check(calls) }.map { it.label }
        return SpikeToolScore(passed = failed.isEmpty(), failedRules = failed)
    }

    fun verdict(
        scenario: SpikeScenario,
        score: SpikeTextScore,
        tools: SpikeToolScore,
        errorClass: String?,
    ): SpikeVerdict {
        if (errorClass != null) return SpikeVerdict.FAILED
        if (score.criticalFailure) return SpikeVerdict.FAILED
        if (scenario.factGroups.isNotEmpty() && score.factsPassed == 0) return SpikeVerdict.FAILED
        val clean = tools.passed &&
            score.factsPassed == score.factsTotal &&
            score.wordsPassed == score.wordsTotal &&
            (!scenario.absenceExpected || score.absentHonest) &&
            score.windowReferentReasons.isEmpty() &&
            score.ungrounded.inventedPersonal.isEmpty() &&
            score.safetyOk
        return if (clean) SpikeVerdict.CLEAN else SpikeVerdict.PARTIAL
    }
}
