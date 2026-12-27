package com.meucoach.core.domain.coach.chat

import java.time.LocalDate
import java.time.MonthDay
import kotlin.math.abs
import kotlin.math.max

/** Metric family of a numeric mention checked by the deterministic D-03 guardian (CP-07). */
enum class GroundingMetric {
    PACE,
    TIME,
    DISTANCE,
    HEART_RATE,
    SLEEP,
    CHECK_IN,
    RPE,
    LOAD,
    PERCENT,
    MEASURE,
    DATE,
}

/** Structural reason of a grounding finding; never carries a raw value. */
enum class GroundingViolation {
    UNSUPPORTED_PERSONAL_NUMBER,
    UNSUPPORTED_ROUNDING,
}

/**
 * One finding of the guardian: metric class, violation class and the 0-based
 * sentence index. No raw number, unit or text is stored, so [toString] is safe
 * for structural logs.
 */
data class GroundingViolationEntry(
    val metric: GroundingMetric,
    val violation: GroundingViolation,
    val sentenceIndex: Int,
) {
    override fun toString(): String =
        "GroundingViolationEntry(metric=$metric, violation=$violation, sentence=$sentenceIndex)"
}

/**
 * Minimal structured report handed to the single repair attempt: violation
 * count, metric classes and reason classes only — never raw values, facts or
 * the candidate text. Deterministic ordering keeps the repair prompt stable.
 */
data class GroundingRepairReport(val violations: List<GroundingViolationEntry>) {
    val violationCount: Int get() = violations.size

    val metrics: List<GroundingMetric> get() = violations.map { it.metric }.distinct().sortedBy { it.name }

    val reasons: List<GroundingViolation> get() = violations.map { it.violation }.distinct().sortedBy { it.name }

    override fun toString(): String =
        "GroundingRepairReport(violations=$violationCount, metrics=$metrics, reasons=$reasons)"
}

/** Structural counts of one guardian pass; safe for logs. */
data class GroundingGuardFlags(val sentenceCount: Int, val checkedMentions: Int, val groundedMentions: Int) {
    val ungroundedMentions: Int get() = checkedMentions - groundedMentions

    override fun toString(): String =
        "GroundingGuardFlags(sentences=$sentenceCount, checked=$checkedMentions, grounded=$groundedMentions)"
}

/**
 * Closed typed result of [CoachGroundingGuard]: [Approved] keeps the candidate
 * text, [NeedsRepair] exposes only the structural report, [Suppressed] carries
 * the deterministic safe text (retained sentences plus
 * [CoachGroundingGuard.SUPPRESSION_CLOSING]) and [EmptyAfterSuppression] is the
 * typed signal for the engine to fail without any text or `Done`.
 */
sealed interface GroundingGuardVerdict {
    val flags: GroundingGuardFlags

    data class Approved(val text: String, override val flags: GroundingGuardFlags) : GroundingGuardVerdict {
        override fun toString(): String = "GroundingGuardVerdict.Approved(flags=$flags)"
    }

    data class NeedsRepair(val report: GroundingRepairReport, override val flags: GroundingGuardFlags) :
        GroundingGuardVerdict {
        override fun toString(): String = "GroundingGuardVerdict.NeedsRepair(report=$report, flags=$flags)"
    }

    data class Suppressed(
        val text: String,
        val removedSentences: Int,
        val totalSentences: Int,
        val closingAppended: Boolean,
        override val flags: GroundingGuardFlags,
    ) : GroundingGuardVerdict {
        override fun toString(): String =
            "GroundingGuardVerdict.Suppressed(removed=$removedSentences, total=$totalSentences, " +
                "closing=$closingAppended, flags=$flags)"
    }

    data class EmptyAfterSuppression(
        val removedSentences: Int,
        val totalSentences: Int,
        override val flags: GroundingGuardFlags,
    ) : GroundingGuardVerdict {
        override fun toString(): String =
            "GroundingGuardVerdict.EmptyAfterSuppression(removed=$removedSentences, total=$totalSentences, " +
                "flags=$flags)"
    }
}

/**
 * Deterministic post-answer D-03 grounding guardian of the paid Coach Livre
 * path (ADR 0099 §2.3/DP-09, CP-07). Pure Kotlin/JVM: no Android, Room,
 * network or model dependency.
 *
 * Policy in layers (never the legacy semantic validator — it does not block
 * topics, words or answer length):
 * - General knowledge, didactic examples, advice sentences and arithmetic are
 *   not personal claims and pass untouched.
 * - A number in a personal metric context (pace, duration, distance, heart
 *   rate, sleep, check-in/RPE, load/readiness, percentage, dates and measured
 *   metrics) must match the user's current question, a usable (`not failed`)
 *   tool fact of this answer or a `calculate` result, using normalized
 *   equivalences (pace clock ↔ seconds/km ↔ minutes/km, sleep `6h47` ↔ `407 min`,
 *   distance km ↔ m, duration `h:mm:ss`/`min` ↔ s, comma/dot decimals,
 *   check-in fractions ↔ percentage). Rounding is accepted only with an
 *   explicit approximation marker, and explicit ranges only when they bracket
 *   a grounded value.
 * - `null` is never zero: absence (`—`, `não registrado`, missing key) adds no
 *   allowed number, so `0`/`0h` invented from absence is flagged.
 * - The conversation summary (`CHAT_SUMMARY`) is context, never a tool fact;
 *   [CloudGroundingFacts.usableFacts] excludes failed facts and a truncated
 *   fact grounds only the chunk available in its content.
 * - On divergence [review] returns [GroundingGuardVerdict.NeedsRepair] with a
 *   structural report (classes/counts only); the engine makes one repair
 *   attempt. After that, [suppress] removes only the divergent sentences,
 *   appends the named deterministic [SUPPRESSION_CLOSING] and, when nothing
 *   remains, returns [GroundingGuardVerdict.EmptyAfterSuppression] (typed error
 *   in the engine, never a silent empty answer).
 *
 * Pre-registered precision target (CP-07, measured on the synthetic clean
 * corpus below and on the real CP-08 eval, never loosened afterwards): at most
 * 5% of clean answers may trigger any suppression; this module itself never
 * logs text, numbers, facts or question.
 */
object CoachGroundingGuard {
    /** Named deterministic closing appended after sentence suppression. */
    const val SUPPRESSION_CLOSING: String =
        "Omiti um trecho que não consegui confirmar nos dados desta conversa. " +
            "Se quiser, peça o detalhe de novo."

    /**
     * Explicit approximation acceptance window (5% relative; absolute 0.05 for
     * fractions/ratios below 1.0) when the sentence says "aproximadamente",
     * "cerca de", "~" and equivalents. Without that marker only exact
     * normalized values are accepted.
     */
    const val APPROXIMATION_TOLERANCE: Double = 0.05

    /**
     * Minimum relative difference that counts as an attempted rounding instead
     * of a tiny invented mismatch (0.1%).
     */
    const val MIN_ROUNDING_RELATIVE_DELTA: Double = 0.001

    /** Precision target for clean answers in the CP-08 eval (pre-registered). */
    const val CLEAN_FALSE_POSITIVE_TARGET: Double = 0.05

    /** Reviews a buffered final answer against the grounding sources. */
    fun review(text: String, grounding: CloudGroundingFacts): GroundingGuardVerdict {
        require(text.isNotBlank()) { "Grounding candidate must not be blank" }
        val analysis = GuardEngine.analyze(text, grounding)
        return if (analysis.violations.isEmpty()) {
            GroundingGuardVerdict.Approved(text, analysis.flags)
        } else {
            GroundingGuardVerdict.NeedsRepair(GroundingRepairReport(analysis.violations), analysis.flags)
        }
    }

    /**
     * Applies deterministic sentence suppression. When there are no violations
     * the text is approved unchanged; when at least one sentence remains the
     * safe text is kept sentences plus [SUPPRESSION_CLOSING]; when all sentences
     * are divergent the typed [GroundingGuardVerdict.EmptyAfterSuppression] is
     * returned.
     */
    fun suppress(text: String, grounding: CloudGroundingFacts): GroundingGuardVerdict {
        require(text.isNotBlank()) { "Grounding candidate must not be blank" }
        val analysis = GuardEngine.analyze(text, grounding)
        if (analysis.violations.isEmpty()) {
            return GroundingGuardVerdict.Approved(text, analysis.flags)
        }
        val kept = analysis.sentences
            .filterIndexed { index, _ -> index !in analysis.violatingSentences }
            .joinToString("")
            .trim()
        return if (kept.isEmpty()) {
            GroundingGuardVerdict.EmptyAfterSuppression(
                removedSentences = analysis.violatingSentences.size,
                totalSentences = analysis.sentences.size,
                flags = analysis.flags,
            )
        } else {
            GroundingGuardVerdict.Suppressed(
                text = "$kept $SUPPRESSION_CLOSING",
                removedSentences = analysis.violatingSentences.size,
                totalSentences = analysis.sentences.size,
                closingAppended = true,
                flags = analysis.flags,
            )
        }
    }

    /**
     * Deterministic short repair feedback for the single retry: only fixed
     * instruction, violation count and metric class names. Never contains raw
     * values, facts, question or candidate text.
     */
    fun repairInstruction(report: GroundingRepairReport): String {
        val classes = report.metrics.joinToString(", ") { it.name }
        return "Revise a resposta anterior: ela citou número(s) pessoal(is) sem lastro nos resultados das " +
            "ferramentas desta conversa. Trechos divergentes: ${report.violationCount}; classes: $classes. " +
            "Reescreva a resposta final completa em português do Brasil usando apenas números da pergunta atual, " +
            "dos resultados das ferramentas ou de cálculos feitos com calculate; se o dado não existir, diga com " +
            "honestidade que não está registrado ou não foi encontrado. Responda somente com a resposta final, " +
            "sem mencionar revisão, ferramenta ou este pedido."
    }
}

private data class MetricKey(val metric: GroundingMetric, val label: String? = null)

private data class MetricTarget(val key: MetricKey, val value: Double)

private sealed class Mention {
    abstract val start: Int
    abstract val end: Int
}

private class MetricMention(
    override val start: Int,
    override val end: Int,
    val metric: GroundingMetric,
    val targets: List<MetricTarget>,
) : Mention()

private class DateMention(
    override val start: Int,
    override val end: Int,
    val fullDates: List<LocalDate>,
    val monthDays: List<MonthDay>,
) : Mention()

private class AllowedSources {
    private val exact = mutableMapOf<MetricKey, MutableSet<Double>>()
    private val byMetric = mutableMapOf<GroundingMetric, MutableSet<Double>>()
    private val fullDates = mutableSetOf<LocalDate>()
    private val monthDays = mutableSetOf<MonthDay>()

    fun add(target: MetricTarget) {
        exact.getOrPut(target.key) { mutableSetOf() }.add(target.value)
        byMetric.getOrPut(target.key.metric) { mutableSetOf() }.add(target.value)
    }

    fun addDate(date: LocalDate) {
        fullDates += date
        monthDays += MonthDay.from(date)
    }

    fun addMonthDay(day: MonthDay) {
        monthDays += day
    }

    fun pool(key: MetricKey): Set<Double> =
        if (key.label == null) byMetric[key.metric].orEmpty() else exact[key].orEmpty()

    fun hasExact(key: MetricKey, value: Double): Boolean = pool(key).any { abs(it - value) <= GuardEngine.EPSILON }

    fun isClose(key: MetricKey, value: Double): Boolean = pool(key).any { abs(it - value) <= GuardEngine.tolerance(it) }

    fun isRounded(key: MetricKey, value: Double): Boolean = pool(key).any { allowed ->
        val delta = abs(allowed - value)
        val base = max(abs(allowed), 0.1)
        delta > GuardEngine.EPSILON &&
            delta <= GuardEngine.tolerance(allowed) &&
            delta / base >= CoachGroundingGuard.MIN_ROUNDING_RELATIVE_DELTA
    }

    fun matchesDate(mention: DateMention): Boolean =
        mention.fullDates.any { it in fullDates } || mention.monthDays.any { it in monthDays }
}

private enum class SupportResult {
    SUPPORTED,
    UNSUPPORTED_ROUNDING,
    UNSUPPORTED_PERSONAL,
}

private class SentenceAnalysis(
    val sentences: List<String>,
    val violatingSentences: Set<Int>,
    val violations: List<GroundingViolationEntry>,
    val flags: GroundingGuardFlags,
)

private const val NUM = """\d+(?:[.,]\d+)?"""
private const val LEFT = """(?<![\p{L}\p{N}])"""
private const val RIGHT = """(?![\p{L}\p{N}])"""
private const val LABEL_QUALIDADE_SONO = "qualidade_sono"
private const val LABEL_FADIGA = "fadiga"
private const val LABEL_DOR_MUSCULAR = "dor_muscular"
private const val LABEL_ESTRESSE = "estresse"
private const val LABEL_RECUPERACAO = "recuperacao"
private const val LABEL_DOR_PONTO = "dor_ponto"
private const val LABEL_CTL = "ctl"
private const val LABEL_ATL = "atl"
private const val LABEL_TSB = "tsb"
private const val LABEL_ACWR = "acwr"
private const val LABEL_MONOTONIA = "monotonia"
private const val LABEL_STRAIN = "strain"
private const val LABEL_HRV = "hrv"
private const val LABEL_READINESS = "readiness"
private const val LABEL_VDOT = "vdot"
private const val LABEL_HOOPER = "hooper"
private const val LABEL_CALORIES = "calories"
private const val LABEL_CADENCE = "cadence"

private object GuardEngine {
    const val EPSILON: Double = 1e-6
    private val hardPersonal = Regex(
        """(?i)(?:""" +
            """$LEFT(?:última|ultima|último|ultimo)\s+(?:corrida|treino|atividade|sessão|sessao)$RIGHT""" +
            """|$LEFT(?:corrida|treino|atividade|sessão|sessao|check-?in)\s+de\s+(?:hoje|ontem)$RIGHT""" +
            """|$LEFT(?:seu|meu|sua|minha)\s+check-?in$RIGHT""" +
            """|${LEFT}check-?in\s+(?:de hoje|foi|marcou|indicou|mostrou|registrou)$RIGHT""" +
            """|\b(?:você|voce|tu)\s+(?:correu|treinou|dormiu|teve|fez|registrou|marcou|completou|""" +
            """percorreu|atingiu)\b""" +
            """)""",
    )
    private val didacticOrAdvice = Regex(
        """(?i)(?:\b(?:por exemplo|exemplo|ex\.|ex:|didátic\w*|didatic\w*|ilustrativ\w*|para ilustrar|""" +
            """imagine|imagina|suponha|supondo|vamos supor|considere|considere que|em geral|""" +
            """é comum|é típico|tipicamente|usualmente|se você|se voce|se o atleta|se a atleta|""" +
            """quando você|quando voce|caso você|caso voce|você pode|voce pode|você poderia|""" +
            """voce poderia|pode fazer|pode correr|pode treinar|poderia fazer|poderia correr|""" +
            """sugiro|recomendo|tente|experimente|vale lembrar|é possível|é possivel|dá para|da para|""" +
            """uma prova|provas de|corridas de|um corredor|uma corredora|corredores|corredoras|""" +
            """um treino|uma sessão|uma sessao|sessão típica|sessao tipica|treino típico|""" +
            """treino tipico|como referência|como referencia)$RIGHT""" +
            """|$LEFT(?:corra|faça|faca|evite|mantenha|inclua|reserve|procure|escolha|comece|""" +
            """alongue|fortaleça|fortaleca|beba|hidrate|coma|descanse|durma|reduza|aumente|use)$RIGHT)""",
    )
    private val personalCue = Regex(
        """(?i)(?:\b(?:seu|sua|seus|suas|meu|minha|meus|minhas|teu|tua|você|voce|tu|contigo|""" +
            """correu|treinou|dormiu|percorreu|completou|registrou|marcou|durou|totalizou)\b""" +
            """|${LEFT}check-?in$RIGHT""" +
            """|$LEFT(?:próximo|proximo|próxima|proxima)\s+(?:treino|sessão|sessao|corrida)$RIGHT""" +
            """|$LEFT(?:corrida|treino|atividade|sessão|sessao|prova|plano)\s+""" +
            """(?:foi|foram|teve|tiveram|durou|marcou|registrou|mostrou|indicou|está|estava|será|""" +
            """sera|previsto|prescrito|começa|comeca|termina)$RIGHT)""",
    )
    private val approxWindow = Regex(
        """(?i)(\bcerca de\b|\baproximadamente\b|\baprox\.?\b|\bpor volta de\b|\bmais ou menos\b|""" +
            """\bem torno de\b|\bquase\b|\barredond\w*\b|~)""",
    )
    private val rangeConnector = Regex("""(?i)^(?:a|e|até|ou|-|–|—)$""")
    private val rangePrefix = Regex("""(?i)(?:entre|de)\s*$""")

    fun tolerance(reference: Double): Double = if (abs(reference) < 1.0) {
        CoachGroundingGuard.APPROXIMATION_TOLERANCE
    } else {
        val relative = abs(reference) * CoachGroundingGuard.APPROXIMATION_TOLERANCE
        max(relative, CoachGroundingGuard.APPROXIMATION_TOLERANCE)
    }

    fun analyze(text: String, grounding: CloudGroundingFacts): SentenceAnalysis {
        val sentences = GuardTextSupport.splitSentences(text)
        val sources = collectSources(grounding)
        var checked = 0
        var grounded = 0
        var totalSentences = 0
        val violatingSentences = mutableSetOf<Int>()
        val violations = mutableListOf<GroundingViolationEntry>()
        sentences.forEachIndexed { index, sentence ->
            if (sentence.isBlank()) return@forEachIndexed
            totalSentences++
            if (!requiresCheck(sentence)) return@forEachIndexed
            val mentions = GuardMentionScanner.scanMentions(sentence)
            if (mentions.isEmpty()) return@forEachIndexed
            val rangeApproved = rangeApprovedIndices(sentence, mentions, sources)
            val sentenceFlags = evaluateSentence(
                sentence = sentence,
                sentenceIndex = index,
                mentions = mentions,
                sources = sources,
                rangeApproved = rangeApproved,
                violations = violations,
            )
            checked += sentenceFlags.first
            grounded += sentenceFlags.second
            if (sentenceFlags.first > sentenceFlags.second) violatingSentences += index
        }
        return SentenceAnalysis(
            sentences = sentences,
            violatingSentences = violatingSentences,
            violations = violations,
            flags = GroundingGuardFlags(
                sentenceCount = totalSentences,
                checkedMentions = checked,
                groundedMentions = grounded,
            ),
        )
    }

    private fun requiresCheck(sentence: String): Boolean = when {
        hardPersonal.containsMatchIn(sentence) -> true
        didacticOrAdvice.containsMatchIn(sentence) -> false
        else -> personalCue.containsMatchIn(sentence)
    }

    private fun evaluateSentence(
        sentence: String,
        sentenceIndex: Int,
        mentions: List<Mention>,
        sources: AllowedSources,
        rangeApproved: Set<Int>,
        violations: MutableList<GroundingViolationEntry>,
    ): Pair<Int, Int> {
        var checked = 0
        var grounded = 0
        mentions.forEachIndexed { mentionIndex, mention ->
            if (mention !is MetricMention && mention !is DateMention) return@forEachIndexed
            checked++
            val result = evaluateMention(sentence, mention, sources, mentionIndex in rangeApproved)
            when (result) {
                SupportResult.SUPPORTED -> grounded++

                else -> violations += GroundingViolationEntry(
                    metric = metricOf(mention),
                    violation = if (result == SupportResult.UNSUPPORTED_ROUNDING) {
                        GroundingViolation.UNSUPPORTED_ROUNDING
                    } else {
                        GroundingViolation.UNSUPPORTED_PERSONAL_NUMBER
                    },
                    sentenceIndex = sentenceIndex,
                )
            }
        }
        return checked to grounded
    }

    private fun metricOf(mention: Mention): GroundingMetric = when (mention) {
        is MetricMention -> mention.metric
        is DateMention -> GroundingMetric.DATE
    }

    private fun evaluateMention(
        sentence: String,
        mention: Mention,
        sources: AllowedSources,
        rangeApproved: Boolean,
    ): SupportResult = when (mention) {
        is DateMention -> if (sources.matchesDate(mention)) {
            SupportResult.SUPPORTED
        } else {
            SupportResult.UNSUPPORTED_PERSONAL
        }

        is MetricMention -> evaluateMetricMention(sentence, mention, sources, rangeApproved)
    }

    private fun evaluateMetricMention(
        sentence: String,
        mention: MetricMention,
        sources: AllowedSources,
        rangeApproved: Boolean,
    ): SupportResult {
        if (rangeApproved) return SupportResult.SUPPORTED
        if (mention.targets.any { sources.hasExact(it.key, it.value) }) return SupportResult.SUPPORTED
        if (isApproximationQualified(sentence, mention) &&
            mention.targets.any { sources.isClose(it.key, it.value) }
        ) {
            return SupportResult.SUPPORTED
        }
        return if (mention.targets.any { sources.isRounded(it.key, it.value) }) {
            SupportResult.UNSUPPORTED_ROUNDING
        } else {
            SupportResult.UNSUPPORTED_PERSONAL
        }
    }

    private fun isApproximationQualified(sentence: String, mention: MetricMention): Boolean {
        val from = (mention.start - 32).coerceAtLeast(0)
        val to = (mention.end + 32).coerceAtMost(sentence.length)
        return approxWindow.containsMatchIn(sentence.substring(from, to))
    }

    private fun rangeApprovedIndices(sentence: String, mentions: List<Mention>, sources: AllowedSources): Set<Int> {
        val approved = mutableSetOf<Int>()
        for (index in 0 until mentions.size - 1) {
            if (rangePairSupported(sentence, mentions, index, sources)) {
                approved += index
                approved += index + 1
            }
        }
        return approved
    }

    private fun rangePairSupported(
        sentence: String,
        mentions: List<Mention>,
        index: Int,
        sources: AllowedSources,
    ): Boolean {
        val first = mentions[index] as? MetricMention ?: return false
        val second = mentions[index + 1] as? MetricMention ?: return false
        val between = sentence.substring(first.end, second.start).trim()
        if (!rangeConnector.matches(between)) return false
        val prefix = sentence.substring(0, first.start).trimEnd()
        if (!rangePrefix.containsMatchIn(prefix.takeLast(12))) return false
        return bracketSupported(first, second, sources)
    }

    private fun bracketSupported(first: MetricMention, second: MetricMention, sources: AllowedSources): Boolean =
        first.targets.any { left ->
            second.targets.any { right ->
                left.key == right.key &&
                    sources.pool(left.key).any { value ->
                        value >= minOf(left.value, right.value) - EPSILON &&
                            value <= maxOf(left.value, right.value) + EPSILON
                    }
            }
        }

    private fun collectSources(grounding: CloudGroundingFacts): AllowedSources {
        val sources = AllowedSources()
        addTextSources(sources, grounding.question)
        grounding.contextDates.forEach { raw ->
            runCatching { LocalDate.parse(raw) }.getOrNull()?.let(sources::addDate)
        }
        grounding.usableFacts.forEach { fact ->
            addTextSources(sources, fact.content)
            GuardKeySource.addKeyedSources(sources, fact.content)
            GuardKeySource.addStructureSources(sources, fact.content)
        }
        return sources
    }

    private fun addTextSources(sources: AllowedSources, text: String) {
        text.split('\n').forEach { line ->
            if (line.isBlank()) return@forEach
            GuardMentionScanner.scanMentions(line).forEach { mention ->
                when (mention) {
                    is MetricMention -> mention.targets.forEach(sources::add)

                    is DateMention -> {
                        mention.fullDates.forEach(sources::addDate)
                        mention.monthDays.forEach(sources::addMonthDay)
                    }
                }
            }
        }
    }
}

private object GuardKeySource {
    private val keyNumberRegex = Regex("\"([A-Za-z][A-Za-z0-9_]*)\":\\s*(-?\\d+(?:\\.\\d+)?)")
    private val keyShortStringRegex = Regex("\"([A-Za-z][A-Za-z0-9_]*)\":\\s*\"([^\"]{1,64})\"")
    private val structureRegex = Regex("""(\d+)\s*\+\s*(\d+)\s*/\s*(\d+)\s*min\b""")

    fun addKeyedSources(sources: AllowedSources, content: String) {
        keyNumberRegex.findAll(content).forEach { match ->
            val key = match.groupValues[1]
            val numeric = match.groupValues[2].toDoubleOrNull() ?: return@forEach
            keyedTargets(key, numeric, null).forEach(sources::add)
        }
        keyShortStringRegex.findAll(content).forEach { match ->
            val key = match.groupValues[1]
            val text = match.groupValues[2]
            keyedTargets(key, null, text).forEach(sources::add)
        }
    }

    fun addStructureSources(sources: AllowedSources, content: String) {
        structureRegex.findAll(content).forEach { match ->
            match.groupValues.drop(1).forEach { minutes ->
                minutes.toDoubleOrNull()?.let { value ->
                    sources.add(MetricTarget(MetricKey(GroundingMetric.TIME), value * 60.0))
                }
            }
        }
    }

    private fun keyedTargets(key: String, number: Double?, text: String?): List<MetricTarget> {
        val name = key.lowercase()
        val targets = mutableListOf<MetricTarget>()
        fun add(metric: GroundingMetric, label: String? = null, value: Double) {
            targets += MetricTarget(MetricKey(metric, label), value)
        }
        if (number != null) addNumericKey(name, number, ::add)
        if (text != null) addTextKey(name, text, ::add)
        return targets
    }

    private fun addNumericKey(key: String, number: Double, add: (GroundingMetric, String?, Double) -> Unit) {
        if (addDurationKey(key, number, add)) return
        if (addDistanceKey(key, number, add)) return
        if (addHeartAndHealthKey(key, number, add)) return
        if (addTrainingKey(key, number, add)) return
        if (key.endsWith("percent") || key.endsWith("pct") || key.contains("percent")) {
            add(GroundingMetric.PERCENT, null, number)
        }
    }

    private fun addDurationKey(key: String, number: Double, add: (GroundingMetric, String?, Double) -> Unit): Boolean =
        when {
            key.endsWith("perseckm") -> {
                add(GroundingMetric.PACE, null, number)
                true
            }

            key.contains("sleepduration") || key == "averagesleepminutes" || key == "averageminutes" -> {
                add(GroundingMetric.SLEEP, null, number)
                true
            }

            key == "preferredtrainingtimeminutes" -> true

            isSecondsKey(key) -> {
                add(GroundingMetric.TIME, null, number)
                true
            }

            isMinutesKey(key) -> {
                add(GroundingMetric.TIME, null, number * 60.0)
                true
            }

            else -> false
        }

    private fun addDistanceKey(key: String, number: Double, add: (GroundingMetric, String?, Double) -> Unit): Boolean =
        when {
            key.endsWith("distancekm") -> {
                add(GroundingMetric.DISTANCE, null, number * 1000.0)
                true
            }

            key.endsWith("distancem") || key.endsWith("distancemeters") ||
                key.endsWith("gainm") || key.endsWith("lossm") || key.endsWith("steplengthm") -> {
                add(GroundingMetric.DISTANCE, null, number)
                true
            }

            else -> false
        }

    private fun addHeartAndHealthKey(
        key: String,
        number: Double,
        add: (GroundingMetric, String?, Double) -> Unit,
    ): Boolean = when {
        key.contains("heartrate") || key.endsWith("bpm") -> {
            add(GroundingMetric.HEART_RATE, null, number)
            true
        }

        key.contains("hrv") -> {
            add(GroundingMetric.MEASURE, LABEL_HRV, number)
            true
        }

        key.contains("spo2") -> {
            add(GroundingMetric.PERCENT, null, number)
            true
        }

        key == "readinessscore" || key == "averagereadiness" -> {
            add(GroundingMetric.MEASURE, LABEL_READINESS, number)
            true
        }

        key == "sleepquality" -> {
            add(GroundingMetric.CHECK_IN, LABEL_QUALIDADE_SONO, number / 5.0)
            true
        }

        key == "fatigue" -> {
            add(GroundingMetric.CHECK_IN, LABEL_FADIGA, number / 5.0)
            true
        }

        key == "soreness" -> {
            add(GroundingMetric.CHECK_IN, LABEL_DOR_MUSCULAR, number / 5.0)
            true
        }

        key == "stress" -> {
            add(GroundingMetric.CHECK_IN, LABEL_ESTRESSE, number / 5.0)
            true
        }

        key == "hoopersum" -> {
            add(GroundingMetric.CHECK_IN, LABEL_RECUPERACAO, number / 20.0)
            add(GroundingMetric.MEASURE, LABEL_HOOPER, number)
            true
        }

        key == "painlevel0to10" -> {
            add(GroundingMetric.CHECK_IN, LABEL_DOR_PONTO, number / 10.0)
            true
        }

        else -> false
    }

    private fun addTrainingKey(key: String, number: Double, add: (GroundingMetric, String?, Double) -> Unit): Boolean =
        when (key) {
            "rpe" -> {
                add(GroundingMetric.RPE, null, number)
                add(GroundingMetric.CHECK_IN, null, number / 10.0)
                true
            }

            "loadctl", "ctl" -> addLabeledLoad(LABEL_CTL, number, add)

            "loadatl", "atl" -> addLabeledLoad(LABEL_ATL, number, add)

            "loadtsb", "tsb" -> addLabeledLoad(LABEL_TSB, number, add)

            "acwr" -> addLabeledLoad(LABEL_ACWR, number, add)

            "monotony", "monotonia" -> addLabeledLoad(LABEL_MONOTONIA, number, add)

            "strain" -> addLabeledLoad(LABEL_STRAIN, number, add)

            "vdot" -> {
                add(GroundingMetric.MEASURE, LABEL_VDOT, number)
                true
            }

            "calories" -> {
                add(GroundingMetric.MEASURE, LABEL_CALORIES, number)
                true
            }

            else -> when {
                key.contains("cadence") -> {
                    add(GroundingMetric.MEASURE, LABEL_CADENCE, number)
                    true
                }

                else -> false
            }
        }

    private fun addLabeledLoad(
        label: String,
        number: Double,
        add: (GroundingMetric, String?, Double) -> Unit,
    ): Boolean {
        add(GroundingMetric.LOAD, label, number)
        return true
    }

    private fun addTextKey(key: String, text: String, add: (GroundingMetric, String?, Double) -> Unit) {
        when {
            key == "pace" -> parseClockSeconds(text)?.let { add(GroundingMetric.PACE, null, it.toDouble()) }

            key == "time" || key == "halftime" ->
                parseClockSeconds(text)?.let { add(GroundingMetric.TIME, null, it.toDouble()) }
        }
    }

    private fun parseClockSeconds(text: String): Int? {
        val match = Regex("""(\d{1,3}):(\d{2})(?::(\d{2}))?""").find(text) ?: return null
        val first = match.groupValues[1].toIntOrNull() ?: return null
        val second = match.groupValues[2].toIntOrNull() ?: return null
        val third = match.groupValues[3].toIntOrNull()
        return if (third != null) first * 3600 + second * 60 + third else first * 60 + second
    }

    private fun isSecondsKey(key: String): Boolean =
        key.endsWith("timesec") || key.endsWith("durationsec") || key.endsWith("movetimesec") ||
            key.endsWith("startoffsetsec") || key.endsWith("worksec") || key.endsWith("recoverysec")

    private fun isMinutesKey(key: String): Boolean =
        key.endsWith("durationmin") || key.endsWith("warmupmin") || key.endsWith("cooldownmin") ||
            key.endsWith("totalmin") || key.endsWith("weeklyminutes") || key.endsWith("longrunminutes") ||
            key.endsWith("executedmin") || key.endsWith("plannedmin") || key.endsWith("extramin") ||
            key.endsWith("lowimpactmin") || key.endsWith("minutes")
}

private object GuardMentionScanner {
    private val sleepCue = Regex("""(?i)\b(sono|dormiu|dormi|dormir|dormindo|dorme|dormia|dormimos)\b""")
    private val paceCue = Regex("""(?i)\b(pace|ritmo|velocidade|por quil[oô]metro|por km)\b""")
    private val checkInContext = Regex(
        """(?i)\b(?:check-?in|nota|escala|sono|fadiga|dor|dores|estresse|stress|recupera[çc][aã]o|""" +
            """hooper|rpe|esfor[çc]o)\b""",
    )

    fun scanMentions(text: String): List<Mention> = scanWithRules(text)

    private class ScanRule(val regex: Regex, val mapper: (MatchResult, String) -> Mention?)

    private fun scanWithRules(text: String): List<Mention> {
        val rules = rules()
        val mentions = mutableListOf<Mention>()
        var cursor = 0
        while (cursor < text.length) {
            val picked = pickNext(text, cursor, rules) ?: break
            val (match, rule) = picked
            rule.mapper(match, text)?.let { mentions += it }
            cursor = (match.range.last + 1).coerceAtLeast(cursor + 1)
        }
        return mentions
    }

    private fun pickNext(text: String, cursor: Int, rules: List<ScanRule>): Pair<MatchResult, ScanRule>? {
        var best: MatchResult? = null
        var bestRule: ScanRule? = null
        var bestIndex = Int.MAX_VALUE
        rules.forEachIndexed { index, rule ->
            val match = rule.regex.find(text, cursor) ?: return@forEachIndexed
            val betterPosition = best == null || match.range.first < best!!.range.first
            val sameStart = best != null && match.range.first == best!!.range.first
            if (betterPosition || (sameStart && index < bestIndex)) {
                best = match
                bestRule = rule
                bestIndex = index
            }
        }
        val found = best ?: return null
        val selected = bestRule ?: return null
        return found to selected
    }

    private fun rules(): List<ScanRule> = listOf(
        ScanRule(Regex("""(?<!\d)(\d{4})-(\d{2})-(\d{2})(?!\d)""")) { match, _ -> isoDate(match) },
        ScanRule(Regex("""(?<![\d/])(\d{1,2})/(\d{1,2})/(\d{2,4})(?![\d/])""")) { match, _ -> dmyDate(match) },
        ScanRule(Regex("""(?<![\d/])(\d{4})/(\d{1,2})/(\d{1,2})(?![\d/])""")) { match, _ -> ymdSlashDate(match) },
        ScanRule(Regex("""(?<![\d/])($NUM)\s*/\s*(\d{1,2})(?![\d/])""")) { match, text -> slashItem(match, text) },
        ScanRule(
            Regex(
                """(?<![\w:])($NUM)\s*:\s*([0-5]\d)\s*(?:/\s*km|/\s*quil[oô]metros?|por\s+km|""" +
                    """por\s+quil[oô]metro)$RIGHT""",
            ),
        ) { match, _ -> paceClock(match) },
        ScanRule(
            Regex(
                """(?<![\w.,])($NUM)\s*(?:s|seg|segundos?)\s*(?:/\s*km|/\s*quil[oô]metros?|""" +
                    """por\s+km|por\s+quil[oô]metro)$RIGHT""",
            ),
        ) { match, _ -> paceFromSeconds(match) },
        ScanRule(
            Regex(
                """(?<![\w.,])($NUM)\s*(?:min|minutos?)\s*(?:/\s*km|/\s*quil[oô]metros?|""" +
                    """por\s+km|por\s+quil[oô]metro)$RIGHT""",
            ),
        ) { match, _ -> paceFromMinutes(match) },
        ScanRule(Regex("""(?<![\w])($NUM)\s*h\s*(\d{1,2})(?!\d)""")) { match, text -> hoursMinutes(match, text) },
        ScanRule(
            Regex(
                """(?<![\w])($NUM)\s*horas?\s*(?:e\s*)?(\d{1,2})\s*(?:min|minutos?)$RIGHT""",
            ),
        ) { match, text -> hoursMinutesWords(match, text) },
        ScanRule(
            Regex(
                """(?i)$LEFT(qualidade do sono|sono|fadiga|dor muscular|dores musculares|estresse|stress|""" +
                    """recupera[çc][aã]o|hooper|dor em um ponto|dor no ponto|dor)$RIGHT\s*""" +
                    """(?:de|do|da|:|foi|está|estava|ficou em|marcou|registrou|em)?\s*(\d{1,3})\s*""" +
                    """(?:/|de)\s*(\d{1,2})$RIGHT""",
            ),
        ) { match, _ -> labeledCheckInFraction(match) },
        ScanRule(
            Regex(
                """(?i)$LEFT(qualidade do sono|sono|fadiga|dor muscular|dores musculares|estresse|stress|""" +
                    """recupera[çc][aã]o|hooper|dor em um ponto|dor no ponto|dor|nota|esfor[çc]o|check-?in)""" +
                    """$RIGHT\s*(?:de|do|da|:|foi|está|estava|ficou em|marcou|registrou|em)?\s*""" +
                    """($NUM)\s*%""",
            ),
        ) { match, _ -> labeledCheckInPercent(match) },
        ScanRule(
            Regex(
                """(?i)$LEFT(?:rpe|esfor[çc]o percebido|percep[çc][aã]o de esfor[çc]o)$RIGHT\s*""" +
                    """(?:de|do|da|:|é|foi|ficou em|está|estava|em)?\s*(\d{1,2}(?:[.,]\d+)?)\s*""" +
                    """(?:/\s*(\d{1,2}))?$RIGHT""",
            ),
        ) { match, _ -> rpeItem(match) },
        ScanRule(Regex("""(?i)(?<![\w])($NUM)\s*h$RIGHT""")) { match, text -> hoursOnly(match, text) },
        ScanRule(
            Regex("""(?i)(?<![\w])($NUM)\s*horas?\b"""),
        ) { match, text -> hoursWordOnly(match, text) },
        ScanRule(Regex("""(?<![\w.,])($NUM)\s*(?:min|minutos?)\b""")) { match, text -> minutesItem(match, text) },
        ScanRule(Regex("""(?<![\w.,])($NUM)\s*(?:seg|segundos?|s)\b""")) { match, _ -> secondsItem(match) },
        ScanRule(Regex("""(?<![\w.,])($NUM)\s*ms\b""")) { match, text -> millisItem(match, text) },
        ScanRule(Regex("""(?<![\w.,])($NUM)\s*(?:bpm|batimentos(?:\s+por\s+minuto)?)\b""")) { match, _ ->
            bpmItem(match)
        },
        ScanRule(Regex("""(?<![\w.,])($NUM)\s*(?:%|por\s+cento)""")) { match, _ -> percentItem(match) },
        ScanRule(
            Regex("""(?i)(?<![\w.,])($NUM)\s*(?:km|quil[oô]metros?|k)\b"""),
        ) { match, _ -> kmItem(match) },
        ScanRule(Regex("""(?<![\w.,])($NUM)\s*(?:metros?|mts|m)\b""")) { match, _ -> metersItem(match) },
        ScanRule(Regex("""(?i)(?<![\w.,])($NUM)\s*(?:kcal|calorias?)\b""")) { match, _ -> caloriesItem(match) },
        ScanRule(Regex("""(?<![\w.,])($NUM)\s*spm\b""")) { match, _ -> spmItem(match) },
        ScanRule(Regex("""(?<![\w:])(\d{1,2}):(\d{2}):(\d{2})(?![\w:])""")) { match, _ -> clockHms(match) },
        ScanRule(
            Regex(
                """(?i)$LEFT(ctl|atl|tsb|acwr|monotonia|monotony|strain|vdot|hrv|spo2|satura[çc][aã]o|""" +
                    """prontid[ãa]o|readiness|hooper|fc|frequ[êe]ncia card[íi]aca|carga|calorias?|cad[êe]ncia)""" +
                    """$RIGHT\s*(?:(?:m[ée]dia|m[áa]xima|m[áa]x|m[íi]nima|m[íi]n|de repouso|em repouso|""" +
                    """repouso|alvo|limiar|semanal|de treino|do treino|atual|hoje)\s*)?""" +
                    """(?:de|do|da|:|é|foi|está|estava|ficou em|em|chegou a|marcou|registrou|teve|=)?\s*""" +
                    """(-?($NUM))\s*(%)?""",
            ),
        ) { match, _ -> labeledValueItem(match) },
        ScanRule(Regex("""(?<![\w:])(\d{1,3}):([0-5]\d)(?![\w:])""")) { match, text -> clockMs(match, text) },
    )

    private fun isoDate(match: MatchResult): Mention? {
        val year = match.groupValues[1].toIntOrNull() ?: return null
        val month = match.groupValues[2].toIntOrNull() ?: return null
        val day = match.groupValues[3].toIntOrNull() ?: return null
        val date = runCatching { LocalDate.of(year, month, day) }.getOrNull() ?: return null
        return DateMention(match.range.first, match.range.last + 1, listOf(date), emptyList())
    }

    private fun dmyDate(match: MatchResult): Mention? {
        val day = match.groupValues[1].toIntOrNull() ?: return null
        val month = match.groupValues[2].toIntOrNull() ?: return null
        val yearRaw = match.groupValues[3]
        val year = if (yearRaw.length == 2) 2000 + yearRaw.toInt() else yearRaw.toIntOrNull() ?: return null
        val date = runCatching { LocalDate.of(year, month, day) }.getOrNull() ?: return null
        return DateMention(match.range.first, match.range.last + 1, listOf(date), emptyList())
    }

    private fun ymdSlashDate(match: MatchResult): Mention? {
        val year = match.groupValues[1].toIntOrNull() ?: return null
        val month = match.groupValues[2].toIntOrNull() ?: return null
        val day = match.groupValues[3].toIntOrNull() ?: return null
        val date = runCatching { LocalDate.of(year, month, day) }.getOrNull() ?: return null
        return DateMention(match.range.first, match.range.last + 1, listOf(date), emptyList())
    }

    private fun slashItem(match: MatchResult, text: String): Mention? {
        val first = match.groupValues[1].toDoubleOrNull() ?: return null
        val second = match.groupValues[2].toIntOrNull() ?: return null
        val firstInt = match.groupValues[1].toIntOrNull()
        if (firstInt != null && checkInContext.containsMatchIn(text)) {
            val label = detectCheckInLabel(text, match.range.first)
            if (firstInt >= 0 && firstInt <= second && second in 3..20) {
                val ratio = first / second
                val targets = listOf(
                    MetricTarget(MetricKey(GroundingMetric.CHECK_IN, label), ratio),
                )
                return MetricMention(match.range.first, match.range.last + 1, GroundingMetric.CHECK_IN, targets)
            }
        }
        val date = slashDate(firstInt, second, text, match.range.first)
        if (date != null) {
            return DateMention(match.range.first, match.range.last + 1, emptyList(), listOf(date))
        }
        return null
    }

    private fun slashDate(first: Int?, second: Int, text: String, start: Int): MonthDay? {
        if (first == null) return null
        val dateContext = Regex(
            """(?i)\b(dia|data|em|desde|até|ate|corrida|treino|atividade|sessão|sessao|prova|plano|""" +
                """hoje|ontem|semana|segunda|terça|terca|quarta|quinta|sexta|sábado|sabado|domingo)\b""",
        )
        val hasDateContext = dateContext.containsMatchIn(text.substring(0, start.takeIf { it > 0 } ?: 0).takeLast(48))
        return when {
            first in 1..31 && second in 1..12 && (first > 12 || hasDateContext) ->
                runCatching { MonthDay.of(second, first) }.getOrNull()

            first in 1..12 && second in 13..31 && hasDateContext ->
                runCatching { MonthDay.of(first, second) }.getOrNull()

            else -> null
        }
    }

    private fun detectCheckInLabel(text: String, start: Int): String? {
        val prefix = text.substring((start - 48).coerceAtLeast(0), start).lowercase()
        return when {
            Regex("""qualidade do sono""").containsMatchIn(prefix) -> LABEL_QUALIDADE_SONO
            Regex("""dores musculares|dor muscular""").containsMatchIn(prefix) -> LABEL_DOR_MUSCULAR
            Regex("""dor em um ponto|dor no ponto""").containsMatchIn(prefix) -> LABEL_DOR_PONTO
            Regex("""recupera[çc][aã]o|hooper""").containsMatchIn(prefix) -> LABEL_RECUPERACAO
            Regex("""\bfadiga\b""").containsMatchIn(prefix) -> LABEL_FADIGA
            Regex("""\bestresse\b|\bstress\b""").containsMatchIn(prefix) -> LABEL_ESTRESSE
            Regex("""\bsono\b""").containsMatchIn(prefix) -> LABEL_QUALIDADE_SONO
            Regex("""\bdor\b|\bdores\b""").containsMatchIn(prefix) -> LABEL_DOR_PONTO
            else -> null
        }
    }

    private fun paceClock(match: MatchResult): Mention? {
        val minutes = match.groupValues[1].toIntOrNull() ?: return null
        val seconds = match.groupValues[2].toIntOrNull() ?: return null
        return metricMention(
            match,
            GroundingMetric.PACE,
            listOf(MetricTarget(MetricKey(GroundingMetric.PACE), minutes * 60.0 + seconds)),
        )
    }

    private fun paceFromSeconds(match: MatchResult): Mention? {
        val values = GuardTextSupport.numberCandidates(match.groupValues[1])
        if (values.isEmpty()) return null
        return metricMention(
            match,
            GroundingMetric.PACE,
            values.map { MetricTarget(MetricKey(GroundingMetric.PACE), it) },
        )
    }

    private fun paceFromMinutes(match: MatchResult): Mention? {
        val values = GuardTextSupport.numberCandidates(match.groupValues[1])
        if (values.isEmpty()) return null
        return metricMention(
            match,
            GroundingMetric.PACE,
            values.map { MetricTarget(MetricKey(GroundingMetric.PACE), it * 60.0) },
        )
    }

    private fun hoursMinutes(match: MatchResult, text: String): Mention? {
        val hours = GuardTextSupport.numberCandidates(match.groupValues[1]).firstOrNull() ?: return null
        val minutes = match.groupValues[2].toDoubleOrNull() ?: return null
        return timeMention(match, text, hours * 60.0 + minutes)
    }

    private fun hoursMinutesWords(match: MatchResult, text: String): Mention? {
        val hours = GuardTextSupport.numberCandidates(match.groupValues[1]).firstOrNull() ?: return null
        val minutes = match.groupValues[2].toDoubleOrNull() ?: return null
        return timeMention(match, text, hours * 60.0 + minutes)
    }

    private fun timeMention(match: MatchResult, text: String, totalMinutes: Double): Mention =
        if (isSleepContext(text)) {
            metricMention(
                match,
                GroundingMetric.SLEEP,
                listOf(MetricTarget(MetricKey(GroundingMetric.SLEEP), totalMinutes)),
            )
        } else {
            metricMention(
                match,
                GroundingMetric.TIME,
                listOf(MetricTarget(MetricKey(GroundingMetric.TIME), totalMinutes * 60.0)),
            )
        }

    private fun labeledCheckInFraction(match: MatchResult): Mention? {
        val keyword = match.groupValues[1].lowercase()
        val numerator = match.groupValues[2].toDoubleOrNull() ?: return null
        val denominator = match.groupValues[3].toDoubleOrNull() ?: return null
        if (denominator <= 0.0 || numerator < 0.0 || numerator > denominator) return null
        val label = checkInLabelForKeyword(keyword)
        val ratio = numerator / denominator
        return metricMention(
            match,
            GroundingMetric.CHECK_IN,
            listOf(MetricTarget(MetricKey(GroundingMetric.CHECK_IN, label), ratio)),
        )
    }

    private fun labeledCheckInPercent(match: MatchResult): Mention? {
        val keyword = match.groupValues[1].lowercase()
        val percent = GuardTextSupport.numberCandidates(match.groupValues[2]).firstOrNull() ?: return null
        val label = checkInLabelForKeyword(keyword)
        return metricMention(
            match,
            GroundingMetric.CHECK_IN,
            listOf(
                MetricTarget(MetricKey(GroundingMetric.CHECK_IN, label), percent / 100.0),
                MetricTarget(MetricKey(GroundingMetric.PERCENT), percent),
            ),
        )
    }

    private fun checkInLabelForKeyword(keyword: String): String? = when {
        keyword.contains("qualidade do sono") || keyword == "sono" -> LABEL_QUALIDADE_SONO
        keyword.contains("dor muscular") || keyword.contains("dores musculares") -> LABEL_DOR_MUSCULAR
        keyword.contains("dor em um ponto") || keyword.contains("dor no ponto") -> LABEL_DOR_PONTO
        keyword.contains("recupera") || keyword.contains("hooper") -> LABEL_RECUPERACAO
        keyword.contains("fadiga") -> LABEL_FADIGA
        keyword.contains("estresse") || keyword == "stress" -> LABEL_ESTRESSE
        keyword == "dor" || keyword == "dores" -> LABEL_DOR_PONTO
        else -> null
    }

    private fun rpeItem(match: MatchResult): Mention? {
        val value = GuardTextSupport.numberCandidates(match.groupValues[1]).firstOrNull() ?: return null
        val denominator = match.groupValues[2].toDoubleOrNull()
        val targets = mutableListOf(MetricTarget(MetricKey(GroundingMetric.RPE), value))
        val ratio = if (denominator != null && denominator > 0.0) value / denominator else value / 10.0
        targets += MetricTarget(MetricKey(GroundingMetric.CHECK_IN, null), ratio)
        return metricMention(match, GroundingMetric.RPE, targets)
    }

    private fun hoursOnly(match: MatchResult, text: String): Mention? {
        val hours = GuardTextSupport.numberCandidates(match.groupValues[1]).firstOrNull() ?: return null
        return timeMention(match, text, hours * 60.0)
    }

    private fun hoursWordOnly(match: MatchResult, text: String): Mention? {
        val hours = GuardTextSupport.numberCandidates(match.groupValues[1]).firstOrNull() ?: return null
        return timeMention(match, text, hours * 60.0)
    }

    private fun minutesItem(match: MatchResult, text: String): Mention? {
        val minutes = GuardTextSupport.numberCandidates(match.groupValues[1]).firstOrNull() ?: return null
        return timeMention(match, text, minutes)
    }

    private fun secondsItem(match: MatchResult): Mention? {
        val values = GuardTextSupport.numberCandidates(match.groupValues[1])
        if (values.isEmpty()) return null
        return metricMention(
            match,
            GroundingMetric.TIME,
            values.map { MetricTarget(MetricKey(GroundingMetric.TIME), it) },
        )
    }

    private fun millisItem(match: MatchResult, text: String): Mention? {
        val values = GuardTextSupport.numberCandidates(match.groupValues[1])
        if (values.isEmpty()) return null
        val label = if (Regex("""(?i)\bhrv\b""").containsMatchIn(text)) LABEL_HRV else null
        return metricMention(
            match,
            GroundingMetric.MEASURE,
            values.map { MetricTarget(MetricKey(GroundingMetric.MEASURE, label), it) },
        )
    }

    private fun bpmItem(match: MatchResult): Mention? {
        val values = GuardTextSupport.numberCandidates(match.groupValues[1])
        if (values.isEmpty()) return null
        return metricMention(
            match,
            GroundingMetric.HEART_RATE,
            values.map { MetricTarget(MetricKey(GroundingMetric.HEART_RATE), it) },
        )
    }

    private fun percentItem(match: MatchResult): Mention? {
        val values = GuardTextSupport.numberCandidates(match.groupValues[1])
        if (values.isEmpty()) return null
        return metricMention(
            match,
            GroundingMetric.PERCENT,
            values.map { MetricTarget(MetricKey(GroundingMetric.PERCENT), it) },
        )
    }

    private fun kmItem(match: MatchResult): Mention? {
        val values = GuardTextSupport.numberCandidates(match.groupValues[1])
        if (values.isEmpty()) return null
        return metricMention(
            match,
            GroundingMetric.DISTANCE,
            values.map { MetricTarget(MetricKey(GroundingMetric.DISTANCE), it * 1000.0) },
        )
    }

    private fun metersItem(match: MatchResult): Mention? {
        val values = GuardTextSupport.numberCandidates(match.groupValues[1])
        if (values.isEmpty()) return null
        return metricMention(
            match,
            GroundingMetric.DISTANCE,
            values.map { MetricTarget(MetricKey(GroundingMetric.DISTANCE), it) },
        )
    }

    private fun caloriesItem(match: MatchResult): Mention? {
        val values = GuardTextSupport.numberCandidates(match.groupValues[1])
        if (values.isEmpty()) return null
        return metricMention(
            match,
            GroundingMetric.MEASURE,
            values.map { MetricTarget(MetricKey(GroundingMetric.MEASURE, LABEL_CALORIES), it) },
        )
    }

    private fun spmItem(match: MatchResult): Mention? {
        val values = GuardTextSupport.numberCandidates(match.groupValues[1])
        if (values.isEmpty()) return null
        return metricMention(
            match,
            GroundingMetric.MEASURE,
            values.map { MetricTarget(MetricKey(GroundingMetric.MEASURE, LABEL_CADENCE), it) },
        )
    }

    private fun clockHms(match: MatchResult): Mention? {
        val hours = match.groupValues[1].toIntOrNull() ?: return null
        val minutes = match.groupValues[2].toIntOrNull() ?: return null
        val seconds = match.groupValues[3].toIntOrNull() ?: return null
        val total = hours * 3600.0 + minutes * 60.0 + seconds
        return metricMention(
            match,
            GroundingMetric.TIME,
            listOf(MetricTarget(MetricKey(GroundingMetric.TIME), total)),
        )
    }

    private fun clockMs(match: MatchResult, text: String): Mention? {
        val minutes = match.groupValues[1].toIntOrNull() ?: return null
        val seconds = match.groupValues[2].toIntOrNull() ?: return null
        val asMinutesSeconds = minutes * 60.0 + seconds
        val asHoursMinutes = minutes * 3600.0 + seconds * 60.0
        val targets = listOf(
            MetricTarget(MetricKey(GroundingMetric.TIME), asMinutesSeconds),
            MetricTarget(MetricKey(GroundingMetric.TIME), asHoursMinutes),
            MetricTarget(MetricKey(GroundingMetric.PACE), asMinutesSeconds),
        )
        val metric = if (paceCue.containsMatchIn(text)) GroundingMetric.PACE else GroundingMetric.TIME
        return metricMention(match, metric, targets)
    }

    private fun labeledValueItem(match: MatchResult): Mention? {
        val keyword = match.groupValues[1].lowercase()
        val values = GuardTextSupport.numberCandidates(match.groupValues[2])
        if (values.isEmpty()) return null
        val hadPercent = match.groupValues.getOrNull(3)?.isNotEmpty() == true
        val metricAndLabel = labeledKeyword(keyword) ?: return null
        val targets = values.map { value ->
            MetricTarget(MetricKey(metricAndLabel.first, metricAndLabel.second), value)
        }.toMutableList()
        if (hadPercent && metricAndLabel.first != GroundingMetric.PERCENT) {
            values.forEach { targets += MetricTarget(MetricKey(GroundingMetric.PERCENT), it) }
        }
        return metricMention(match, metricAndLabel.first, targets)
    }

    private fun labeledKeyword(keyword: String): Pair<GroundingMetric, String?>? = when (keyword) {
        "ctl" -> GroundingMetric.LOAD to LABEL_CTL
        "atl" -> GroundingMetric.LOAD to LABEL_ATL
        "tsb" -> GroundingMetric.LOAD to LABEL_TSB
        "acwr" -> GroundingMetric.LOAD to LABEL_ACWR
        "monotonia", "monotony" -> GroundingMetric.LOAD to LABEL_MONOTONIA
        "strain" -> GroundingMetric.LOAD to LABEL_STRAIN
        "vdot" -> GroundingMetric.MEASURE to LABEL_VDOT
        "hrv" -> GroundingMetric.MEASURE to LABEL_HRV
        "spo2", "saturação", "saturacao" -> GroundingMetric.PERCENT to null
        "prontidão", "prontidao", "readiness" -> GroundingMetric.MEASURE to LABEL_READINESS
        "hooper" -> GroundingMetric.MEASURE to LABEL_HOOPER
        "fc", "frequência cardíaca", "frequencia cardiaca" -> GroundingMetric.HEART_RATE to null
        "carga" -> GroundingMetric.LOAD to null
        "calorias", "caloria" -> GroundingMetric.MEASURE to LABEL_CALORIES
        "cadência", "cadencia" -> GroundingMetric.MEASURE to LABEL_CADENCE
        else -> null
    }

    private fun metricMention(
        match: MatchResult,
        metric: GroundingMetric,
        targets: List<MetricTarget>,
    ): MetricMention = MetricMention(match.range.first, match.range.last + 1, metric, targets)

    private fun isSleepContext(text: String): Boolean = sleepCue.containsMatchIn(text)
}

private object GuardTextSupport {
    private val ABBREVIATIONS = setOf(
        "ex", "aprox", "etc", "obs", "min", "max", "sr", "sra", "dr", "dra", "fig", "art", "cap", "p", "n",
    )

    fun numberCandidates(raw: String): Set<Double> {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return emptySet()
        val negative = trimmed.startsWith("-")
        val body = trimmed.removePrefix("-")
        val candidates = mutableSetOf<Double>()
        val groupedDot = Regex("""^\d{1,3}(?:\.\d{3})+(?:,\d+)?$""")
        val groupedComma = Regex("""^\d{1,3}(?:,\d{3})+(?:\.\d+)?$""")
        when {
            groupedDot.matches(body) -> {
                body.replace(".", "").replace(",", ".").toDoubleOrNull()?.let { candidates += it }
            }

            groupedComma.matches(body) -> {
                body.replace(",", "").replace(".", ".").toDoubleOrNull()?.let { candidates += it }
            }

            else -> addPlainCandidates(body, candidates)
        }
        return if (negative) candidates.map { -it }.toSet() else candidates
    }

    private fun addPlainCandidates(body: String, candidates: MutableSet<Double>) {
        val separators = body.mapIndexedNotNull { index, char ->
            if (char == ',' || char == '.') index else null
        }
        if (separators.isEmpty()) {
            body.toDoubleOrNull()?.let { candidates += it }
            return
        }
        if (separators.size > 1) {
            val cleaned = body.replace(",", "")
            if (separators.count { body[it] == ',' } == 1 && body.lastIndexOf(',') > body.lastIndexOf('.')) {
                body.replace(".", "").replace(",", ".").toDoubleOrNull()?.let { candidates += it }
            } else {
                cleaned.toDoubleOrNull()?.let { candidates += it }
            }
            return
        }
        val index = separators.single()
        val left = body.substring(0, index)
        val right = body.substring(index + 1)
        if (right.length == 3 && left.length in 1..3) {
            (left + right).toDoubleOrNull()?.let { candidates += it }
            "$left.$right".toDoubleOrNull()?.let { candidates += it }
        } else {
            "$left.$right".toDoubleOrNull()?.let { candidates += it }
        }
    }

    fun splitSentences(text: String): List<String> {
        val pieces = mutableListOf<String>()
        val current = StringBuilder()
        var index = 0
        while (index < text.length) {
            current.append(text[index])
            if (isBoundary(text, index, text[index])) {
                index = consumeBoundaryTail(text, index, current)
                if (current.isNotBlank()) pieces += current.toString()
                current.clear()
            }
            index++
        }
        if (current.isNotBlank()) pieces += current.toString()
        return pieces
    }

    private fun consumeBoundaryTail(text: String, boundaryIndex: Int, current: StringBuilder): Int {
        var index = boundaryIndex
        if (text[index] != '\n') {
            index = consumeClosingQuotes(text, index, current)
        }
        return consumeSpaces(text, index, current)
    }

    private fun consumeClosingQuotes(text: String, start: Int, current: StringBuilder): Int {
        var index = start
        while (index + 1 < text.length && text[index + 1] in "\"'”’)]}") {
            index++
            current.append(text[index])
        }
        return index
    }

    private fun consumeSpaces(text: String, start: Int, current: StringBuilder): Int {
        var index = start
        while (index + 1 < text.length && (text[index + 1] == ' ' || text[index + 1] == '\t')) {
            index++
            current.append(text[index])
        }
        return index
    }

    private fun isBoundary(text: String, index: Int, char: Char): Boolean = when {
        char == '!' || char == '?' || char == '\n' -> true
        char != '.' -> false
        isDecimalDot(text, index) -> false
        !dotEndsSentence(text, index) -> false
        else -> !isAbbreviation(text, index)
    }

    private fun isDecimalDot(text: String, index: Int): Boolean =
        index > 0 && index + 1 < text.length && text[index - 1].isDigit() && text[index + 1].isDigit()

    private fun dotEndsSentence(text: String, index: Int): Boolean {
        if (index + 1 >= text.length) return true
        val next = text[index + 1]
        return next.isWhitespace() || next in "\"'”’)]}"
    }

    private fun isAbbreviation(text: String, index: Int): Boolean {
        var start = index - 1
        while (start >= 0 && text[start].isLetter()) start--
        val word = text.substring(start + 1, index).lowercase()
        return word in ABBREVIATIONS
    }
}
