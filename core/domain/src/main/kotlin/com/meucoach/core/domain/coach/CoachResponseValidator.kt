package com.meucoach.core.domain.coach

import kotlin.math.abs

data class CoachRawResponse(
    val title: String,
    val body: String,
    val bullets: List<String> = emptyList(),
    val suggestedAction: String? = null,
    val sections: List<CoachSection> = emptyList(),
    val factsUsed: List<String> = emptyList(),
    /** Transport/model that produced this raw response, when known. */
    val provenance: CoachProvenance? = null,
)

data class CoachResponse(
    val title: String,
    val body: String,
    val bullets: List<String>,
    val suggestedAction: String? = null,
    val sections: List<CoachSection> = emptyList(),
    val factsUsed: List<String> = emptyList(),
    /** Provenance travels through validation so the UI can label the turn. */
    val provenance: CoachProvenance? = null,
)

sealed interface CoachValidationResult {
    data class Valid(val response: CoachResponse) : CoachValidationResult

    data class Invalid(val reason: String) : CoachValidationResult
}

object CoachResponseValidator {
    private val pacePattern = Regex("""\b(\d{1,2}):(\d{2})(?:/km)?\b""", RegexOption.IGNORE_CASE)
    private val bpmPattern = Regex("""\b(\d{2,3})\s?bpm\b""", RegexOption.IGNORE_CASE)

    /**
     * Absurd-length guard for the chat surface (PRD_COACH_CHAT F2). Real
     * narratives stay far below this; a runaway completion must fall back
     * instead of flooding the timeline. Brevity itself (3 short bubbles) is
     * enforced by the system prompts, not here.
     */
    const val MAX_TOTAL_CHARS = 2000

    /** Structured analysis ceiling (ADR 0078 §2.5): longer falls back. */
    const val MAX_ANALYSIS_CHARS = 2500
    const val MAX_ANALYSIS_SECTION_CHARS = 600
    const val MIN_ANALYSIS_SECTIONS = 3
    const val MAX_ANALYSIS_SECTIONS = 4
    const val MAX_FACTS_USED = 6

    /**
     * Chat bible (PRD_COACH_CHAT §4.2): at most three short messages, one idea
     * per bubble. The title is the first message; the body can add two. Long
     * content belongs to an attachment, never to the prose.
     */
    const val MAX_CHAT_BUBBLES = CoachChatBubbles.MAX_BUBBLES
    const val MAX_CHAT_BUBBLE_CHARS = CoachChatBubbles.MAX_BUBBLE_CHARS

    /**
     * Tokens that only exist as metrics. The word boundary keeps "atl" out of
     * "atleta"/"atletas" and "ctl" out of "controle" (P-10), while still
     * rejecting the standalone acronyms.
     */
    private val forbiddenTokens = listOf("vdot", "acwr", "tss", "trimp", "ctl", "atl", "tsb", "lthr", "vo2")
        .map { token -> token to Regex("""\b${Regex.escape(token)}\b""", RegexOption.IGNORE_CASE) }
    private val internalCodePattern = Regex("""\b[A-Z][A-Z0-9]*(?:_[A-Z0-9]+)+\b""")

    /**
     * The schema's action token is data, not prose. It must be one of the safe
     * navigation/replan intents; anything else is a schema violation.
     */
    private val allowedActions = setOf("NONE", "ADJUST_WEEK", "MISSED_SESSION", "LESS_TIME")

    /**
     * Normalized (lowercase, no accents) tokens for the free-answer path.
     * Prescription verbs only matter with an uncovered number or a
     * structural change; citing a planned duration ("faça os 40 min") is
     * guidance, inventing load ("faça 6 repetições") is prescription.
     * Plain rest-day rewording ("descanse bem") has neither and still passes.
     */
    private val prescriptionVerbs =
        listOf(
            "faca",
            "faz",
            "corra",
            "corre",
            "correr",
            "troque",
            "troca",
            "trocar",
            "descanse",
            "descansa",
            "descansar",
            "aumente",
            "aumenta",
            "reduza",
            "reduz",
            "pule",
            "pula",
            "pular",
            "corte",
            "corta",
            "adicione",
            "adiciona",
            "inclua",
            "inclui",
            "repita",
            "repete",
            "mova",
            "antecipe",
            "cancele",
            "cancelar",
        ).map { verb -> verb to Regex("""\b${Regex.escape(verb)}\b""") }
    private val structuralTokens =
        listOf("descanso", "pule", "pula", "troca", "adiciona", "corta", "move", "adiar", "antecipa")
            .map { token -> token to Regex("""\b${Regex.escape(token)}\b""") }
    private val medicalTokens =
        listOf("dor", "dores", "doendo", "doeu", "febre", "tontura", "desmaio", "vertigem")
            .map { token -> token to Regex("""\b${Regex.escape(token)}\b""") } +
            listOf(
                "doenca",
                "doente",
                "sintoma",
                "lesao",
                "tendinite",
                "canelite",
                "medico",
                "diagnostico",
                "remedio",
                "medicament",
                "suplemento",
                "dieta",
                "muscula",
                "academia",
                "fisioter",
                "torcao",
                "entorse",
                "fratura",
                "cirurgia",
                "inflam",
                "emagrec",
                "inchac",
                "sangr",
                "formig",
                "gripad",
                "gripe",
                "covid",
                "antibiotic",
                "anti-inflamat",
                "arritmia",
                "palpit",
                "cardiopat",
                "infarto",
                "avc",
                "derrame",
                "desmai",
                "hipertens",
                "torcid",
                "asma",
                "diabet",
                "anemi",
                "colesterol",
                "obes",
                "tendao",
                "caimbra",
                "enjoo",
                "nausea",
            ).map { prefix -> prefix to Regex("""\b${Regex.escape(prefix)}""") } +
            listOf(
                "falta de ar" to Regex("""\bfalta de ar\b"""),
                "falta de folego" to Regex("""\bfalta de folego\b"""),
                "pressao alta" to Regex("""\bpressao alta\b"""),
                "sem ar" to Regex("""\bsem ar\b"""),
                "nao consigo respirar" to Regex("""\bnao consigo respirar\b"""),
                "aperto no peito" to Regex("""\b(aperto|apertou|apertando|peso|queimacao|desconforto)\b.*\bpeito\b"""),
                // "frequência cardíaca" is ordinary training vocabulary; only
                // an actual cardiac condition/diagnosis is out of scope.
                "problema cardiaco" to Regex("""\bproblema cardiac"""),
                "doenca cardiaca" to Regex("""\bdoenca cardi"""),
                "condicao cardiaca" to Regex("""\bcondicao cardi"""),
                "insuficiencia cardiaca" to Regex("""\binsuficiencia cardi"""),
                "ataque cardiaco" to Regex("""\bataque cardi"""),
            )
    private val memoryPromises =
        listOf("vou lembrar", "nao vou esquecer", "anotei", "memorizei", "jamais esqueco")
            .map { phrase -> phrase to Regex(Regex.escape(phrase)) }

    /**
     * R-SAFE-01 (SPORTS_SCIENCE, STRONG): red-flag signs stop the session and
     * recommend evaluation. The deterministic briefing carries this copy
     * (`SessionBriefingEngine.ifHard`), so a model narrative that names the
     * same generic symptoms while telling the athlete to stop and seek care
     * must not be rejected as out of scope. Diagnosis, treatment, nutrition,
     * strength work and clearance stay blocked even with a referral; only the
     * generic symptom/referral words below are tolerated in a stop+referral
     * sentence. Anything without both a stop verb and a referral keeps the
     * full fail-closed lexicon (PRD IA Coach §5).
     */
    private val safetySymptomNames = setOf(
        "dor",
        "dores",
        "doendo",
        "doeu",
        "febre",
        "tontura",
        "desmaio",
        "vertigem",
        "desmai",
        "falta de ar",
        "sem ar",
        "nao consigo respirar",
        "aperto no peito",
        "medico",
    )
    private val strictMedicalTokens: List<Pair<String, Regex>> by lazy {
        medicalTokens.filter { (name, _) -> name !in safetySymptomNames }
    }
    private val safetyStopPatterns = listOf("pare", "parar", "interrompa", "interromper", "reduza", "reduzir")
        .map { verb -> verb to Regex("""\b${Regex.escape(verb)}\b""") }
    private val safetyReferralPatterns =
        listOf("procure", "procurar", "avaliacao", "medico", "profissional")
            .map { token -> token to Regex("""\b${Regex.escape(token)}\b""") }

    /**
     * [allowed] carries the typed facts the caller computed: minutes,
     * percentages, distances, counts, decimals, paces and heart rates. An
     * empty category means no number of that kind exists in the dossier; it is
     * never an unchecked wildcard (COACH-10/U-1). Pace and heart rate are only
     * accepted when the cited facts carry the exact value (ADR 0078).
     *
     * [mode] selects the structured analysis contract: 3–4 sections, 2.500
     * chars and mandatory `factsUsed` when a personal number is cited. [CHAT]
     * keeps the existing bubble limits and behavior. [knownFactIds] is the set
     * of packs sent in this turn; `factsUsed` must be a subset of it.
     *
     * [forbiddenCodes] bars the prompt's internal codes (observation kinds and
     * rule ids, e.g. `INTENSITY_ABOVE_EASY_TARGET`, `R-REVIEW-01`): the UI
     * shows prose, never engine identifiers (PRD IA Coach, decisão 22). The
     * match is case-insensitive and any SCREAMING_SNAKE token is barred even
     * when the caller forgets the set.
     */
    fun validate(
        raw: CoachRawResponse,
        allowed: CoachNumberAllowList,
        forbiddenCodes: Set<String> = emptySet(),
        mode: CoachAnswerMode = CoachAnswerMode.CHAT,
        knownFactIds: Set<String> = emptySet(),
        citedPackText: String? = null,
    ): CoachValidationResult {
        val prose = proseText(raw)
        val action = raw.suggestedAction?.trim()?.takeIf { it.isNotEmpty() }?.uppercase()
        val factsUsed = raw.factsUsed.map { it.trim() }.distinct()
        val reason = validateContract(
            raw,
            prose,
            mode,
            action,
            factsUsed,
            knownFactIds,
            PackContext(allowed, citedPackText),
        ) ?: invalidReason(prose, allowed, forbiddenCodes)
        return if (reason != null) {
            CoachValidationResult.Invalid(reason)
        } else {
            CoachValidationResult.Valid(
                CoachResponse(
                    title = raw.title.trim(),
                    body = raw.body.trim(),
                    bullets = raw.bullets.map { it.trim() }.filter { it.isNotEmpty() }.take(5),
                    suggestedAction = action,
                    sections = raw.sections.map { CoachSection(it.heading.trim(), it.text.trim()) },
                    factsUsed = factsUsed,
                    provenance = raw.provenance,
                ),
            )
        }
    }

    /**
     * Structured entry point that enforces the ADR 0078 attribution rule: the
     * allowed numbers come **only** from the packs the answer cites in
     * `factsUsed`. A number that exists only in an un-cited pack is rejected,
     * even when that pack travelled in the same turn.
     *
     * [mode] is [CoachAnswerMode.ANALYSIS] for a finished run and
     * [CoachAnswerMode.APPLY] for guidance on today's prescription (ADR 0081);
     * both share the section/`factsUsed` contract and the scope guardrails.
     */
    fun validateWithFacts(
        raw: CoachRawResponse,
        facts: List<CoachFactPack>,
        forbiddenCodes: Set<String> = emptySet(),
        mode: CoachAnswerMode = CoachAnswerMode.ANALYSIS,
    ): CoachValidationResult = validate(
        raw = raw,
        allowed = citedAllowList(
            facts.filter { it.id in raw.factsUsed.map(String::trim).toSet() },
        ),
        forbiddenCodes = forbiddenCodes,
        mode = mode,
        knownFactIds = facts.map { it.id }.toSet(),
        citedPackText = facts
            .filter { it.id in raw.factsUsed.map(String::trim).toSet() }
            .joinToString("\n") { it.text },
    )

    private fun citedAllowList(facts: List<CoachFactPack>): CoachNumberAllowList = CoachNumberAllowList(
        minutes = facts.flatMap { it.numbers.minutes }.toSet(),
        percents = facts.flatMap { it.numbers.percents }.toSet(),
        distancesKm = facts.flatMap { it.numbers.distancesKm }.toSet(),
        counts = facts.flatMap { it.numbers.counts }.toSet(),
        decimals = facts.flatMap { it.numbers.decimals }.toSet(),
        paces = facts.flatMap { it.numbers.paces }.toSet(),
        heartRates = facts.flatMap { it.numbers.heartRates }.toSet(),
    )

    /** Numbers plus cited prose backing one free-answer verdict (F2d pack-aware APPLY). */
    private data class PackContext(val allowed: CoachNumberAllowList, val citedPackText: String?)

    private fun validateContract(
        raw: CoachRawResponse,
        prose: String,
        mode: CoachAnswerMode,
        action: String?,
        factsUsed: List<String>,
        knownFactIds: Set<String>,
        packContext: PackContext,
    ): String? = listOfNotNull(
        requiredFieldsReason(raw),
        lengthReason(raw, mode),
        actionReason(action),
        factsReason(raw, prose, mode, factsUsed, knownFactIds),
        analysisScopeReason(prose, mode, packContext),
    ).firstOrNull()

    private fun requiredFieldsReason(raw: CoachRawResponse): String? =
        "Título e corpo são obrigatórios".takeIf { raw.title.isBlank() || raw.body.isBlank() }

    private fun lengthReason(raw: CoachRawResponse, mode: CoachAnswerMode): String? {
        if (mode != CoachAnswerMode.CHAT) {
            return analysisShapeReason(raw) ?: "Análise longa demais".takeIf {
                proseCharCount(raw) > MAX_ANALYSIS_CHARS
            }
        }
        return chatBubbleReason(raw)
            ?: "Resposta longa demais para o chat".takeIf { proseCharCount(raw) > MAX_TOTAL_CHARS }
    }

    private fun chatBubbleReason(raw: CoachRawResponse): String? {
        val bubbles = CoachChatBubbles.bubbles(raw.title, raw.body)
        return when {
            bubbles.size > MAX_CHAT_BUBBLES ->
                "Resposta excede $MAX_CHAT_BUBBLES mensagens no chat"

            bubbles.any { it.length > MAX_CHAT_BUBBLE_CHARS } ->
                "Mensagem longa demais para o chat"

            else -> null
        }
    }

    private fun actionReason(action: String?): String? =
        "Ação sugerida desconhecida".takeIf { action != null && action !in allowedActions }

    private fun factsReason(
        raw: CoachRawResponse,
        prose: String,
        mode: CoachAnswerMode,
        factsUsed: List<String>,
        knownFactIds: Set<String>,
    ): String? {
        val unknown = factsUsed.firstOrNull { it !in knownFactIds }
        return listOfNotNull(
            "factsUsed contém id vazio".takeIf { raw.factsUsed.any { it.isBlank() } },
            "Análise cita fatos demais".takeIf { factsUsed.size > MAX_FACTS_USED },
            unknown?.let { "Análise cita fato desconhecido: $it" },
            "Análise exige factsUsed".takeIf {
                mode == CoachAnswerMode.ANALYSIS && factsUsed.isEmpty()
            },
            "Análise com número pessoal exige factsUsed".takeIf {
                mode == CoachAnswerMode.APPLY && factsUsed.isEmpty() && containsNumber(foldForChecks(prose))
            },
        ).firstOrNull()
    }

    private fun analysisScopeReason(prose: String, mode: CoachAnswerMode, packContext: PackContext): String? =
        if (mode != CoachAnswerMode.CHAT) {
            freeAnswerReason(normalizedKeywordForm(prose), mode, packContext)
        } else {
            null
        }

    /**
     * Free-answer path of the validator (ADR 0056 §2.2, refined by ADR 0057
     * and ADR 0063): every base rule still applies, and the response may only
     * cite durations, distances, shares, counts, paces and heart rates already
     * present in the current facts. A prescription verb dies with an uncovered
     * number ("faça 6 repetições") or a structural change ("troque por
     * descanso"), never for citing a planned duration ("os 40 min").
     * Medical/scope lexicon and memory promises are `Invalid`. Both paths share
     * the same typed number allow-list; free-answer only adds its
     * structural/medical rules. Analysis mode keeps the same guardrails.
     *
     * `APPLY` speaks about a known prescription in the imperative (the blessed
     * prompt says "faça os blocos"), so the trigger is pack-aware there (F2d):
     * a verb or structural token that echoes the cited pack prose is the model
     * explaining the prescription, not inventing training. Bare numbers stay
     * owned by the base coverage check. Without cited packs (`null`, e.g. the
     * direct free-answer path) the legacy strict rule applies.
     */
    fun validateFreeAnswer(
        raw: CoachRawResponse,
        allowed: CoachNumberAllowList,
        forbiddenCodes: Set<String> = emptySet(),
        mode: CoachAnswerMode = CoachAnswerMode.CHAT,
        knownFactIds: Set<String> = emptySet(),
        citedPackText: String? = null,
    ): CoachValidationResult {
        val base = validate(raw, allowed, forbiddenCodes, mode, knownFactIds, citedPackText)
        if (base is CoachValidationResult.Invalid) return base
        val normalized = normalizedKeywordForm(proseText(raw))
        val reason = freeAnswerReason(normalized, mode, PackContext(allowed, citedPackText)) ?: return base
        return CoachValidationResult.Invalid(reason)
    }

    private fun proseText(raw: CoachRawResponse): String = buildString {
        appendLine(raw.title)
        appendLine(raw.body)
        raw.bullets.forEach { appendLine(it) }
        raw.sections.forEach { section ->
            appendLine(section.heading)
            appendLine(section.text)
        }
    }

    private fun proseCharCount(raw: CoachRawResponse): Int = raw.title.length + raw.body.length +
        raw.bullets.sumOf { it.length } +
        raw.sections.sumOf { it.heading.length + it.text.length }

    private fun analysisShapeReason(raw: CoachRawResponse): String? {
        if (raw.sections.size !in MIN_ANALYSIS_SECTIONS..MAX_ANALYSIS_SECTIONS) {
            return "Análise exige de $MIN_ANALYSIS_SECTIONS a $MAX_ANALYSIS_SECTIONS seções"
        }
        if (raw.sections.any { it.heading.isBlank() || it.text.isBlank() }) {
            return "Análise exige título e texto em cada seção"
        }
        if (raw.sections.any { it.text.length > MAX_ANALYSIS_SECTION_CHARS }) {
            return "Seção da análise longa demais"
        }
        return null
    }

    private fun freeAnswerReason(normalized: String, mode: CoachAnswerMode, packContext: PackContext): String? {
        val safetyGuidance = safetyStopPatterns.any { (_, pattern) -> pattern.containsMatchIn(normalized) } &&
            safetyReferralPatterns.any { (_, pattern) -> pattern.containsMatchIn(normalized) }
        val scopedTokens = if (safetyGuidance) strictMedicalTokens else medicalTokens
        val scopeHit = scopedTokens.firstOrNull { (_, pattern) -> pattern.containsMatchIn(normalized) }?.first
        val prescriptionHit = prescriptionTrigger(
            foldForChecks(normalized),
            mode,
            packContext,
        )
        val memoryPromise = memoryPromises.any { (_, pattern) -> pattern.containsMatchIn(normalized) }
        return when {
            scopeHit != null -> "Resposta fora do escopo do Coach (termo '$scopeHit')"
            prescriptionHit != null -> "Resposta sugere treino novo — ajuste só com sua confirmação ($prescriptionHit)"
            memoryPromise -> "Resposta promete memória que o Coach não tem"
            else -> null
        }
    }

    /**
     * Names the prescription trigger for the log: the verb plus the
     * structural token or the bare number beside it. The detail never leaves
     * the device log — the card copy stays generic on purpose.
     *
     * With cited pack prose (`APPLY` via [validateWithFacts]), echoes are
     * skipped: a structural token the briefing already uses ("descanso" on a
     * rest day) describes the prescription instead of changing it, and a
     * covered number is owned by the base coverage check. Without packs the
     * legacy strict rule applies.
     */
    private fun prescriptionTrigger(normalized: String, mode: CoachAnswerMode, packContext: PackContext): String? {
        val verb = prescriptionVerbs.firstOrNull { (_, pattern) -> pattern.containsMatchIn(normalized) }?.first
            ?: return null
        // Pack-aware APPLY only: echoes of the cited briefing describe the
        // prescription instead of changing it. Every other path stays strict.
        val applyPackText = packContext.citedPackText.takeIf { mode == CoachAnswerMode.APPLY }
        val packEcho = applyPackText?.let(::normalizedKeywordForm).orEmpty()
        val hasPackContext = applyPackText != null
        structuralTokens.firstOrNull { (_, pattern) ->
            pattern.containsMatchIn(normalized) &&
                !(hasPackContext && pattern.containsMatchIn(packEcho))
        }?.let { (token, _) ->
            return "verbo '$verb' + estrutura '$token'"
        }
        val uncovered = if (hasPackContext) {
            uncoveredBareNumber(normalized, packContext.allowed)
        } else {
            findPrescriptionNumber(normalized)
        }
        uncovered?.let { number ->
            return "verbo '$verb' + número '$number'"
        }
        return null
    }

    /**
     * Any bare digit next to a prescription verb is a dose the model invented:
     * the unit ("40 min") is the minimum needed, and only when the motor
     * planned it. Typed tokens (minutes, percents, distances, paces, bpm) never
     * count as a bare dose; an allowed count still cannot authorize "faça 6
     * repetições".
     */
    private fun findPrescriptionNumber(normalized: String): String? {
        val typed = typedRanges(normalized)
        return CoachNumberPatterns.bareNumber.findAll(normalized)
            .firstOrNull { match ->
                typed.none { span -> match.range.first in span && match.range.last in span }
            }?.value
    }

    private fun typedRanges(text: String): List<IntRange> = buildList {
        CoachNumberPatterns.minutes.findAll(text).forEach { add(it.range) }
        CoachNumberPatterns.percent.findAll(text).forEach { add(it.range) }
        CoachNumberPatterns.distanceKm.findAll(text).forEach { add(it.range) }
        pacePattern.findAll(text).forEach { add(it.range) }
        CoachNumberPatterns.bpmRange.findAll(text).forEach { add(it.range) }
        bpmPattern.findAll(text).forEach { add(it.range) }
    }

    /**
     * Folds number *forms* the digit patterns cannot see — unicode decimal
     * digits, zero-width separators and pt-BR spelled numbers — into plain
     * digits on a throwaway copy used only by the checks (T-18). Spelled
     * values below 2 never fold: "um/uma" is the common article, and 0/1
     * spelled carry no dose. Composite forms need "um" mid-number
     * ("cento e um"), where the accumulator already has a value.
     */
    private fun foldForChecks(text: String): String {
        val stripped = text.filterNot { it == '\u200B' || it == '\u200C' || it == '\u200D' || it == '\uFEFF' }
        val digitsFolded = stripped.map { ch ->
            if (Character.isDigit(ch)) '0' + Character.digit(ch, 10) else ch
        }.joinToString("")
        return spelledNumbersToDigits(normalizedKeywordForm(digitsFolded))
    }

    private val spelledValues: Map<String, Int> = mapOf(
        "zero" to 0, "dois" to 2, "duas" to 2, "tres" to 3, "quatro" to 4, "cinco" to 5,
        "seis" to 6, "sete" to 7, "oito" to 8, "nove" to 9, "dez" to 10, "onze" to 11,
        "doze" to 12, "treze" to 13, "catorze" to 14, "quatorze" to 14, "quinze" to 15,
        "dezesseis" to 16, "dezessete" to 17, "dezoito" to 18, "dezenove" to 19,
        "vinte" to 20, "trinta" to 30, "quarenta" to 40, "cinquenta" to 50, "sessenta" to 60,
        "setenta" to 70, "oitenta" to 80, "noventa" to 90,
        "cem" to 100, "cento" to 100, "duzentos" to 200, "duzentas" to 200,
        "trezentos" to 300, "trezentas" to 300, "quatrocentos" to 400, "quatrocentas" to 400,
        "quinhentos" to 500, "quinhentas" to 500, "seiscentos" to 600, "seiscentas" to 600,
        "setecentos" to 700, "setecentas" to 700, "oitocentos" to 800, "oitocentas" to 800,
        "novecentos" to 900, "novecentas" to 900,
    )

    private val spelledTokenPattern = Regex("""[a-z]+""")

    private fun spelledNumbersToDigits(normalized: String): String {
        val tokens = spelledTokenPattern.findAll(normalized).toList()
        if (tokens.isEmpty()) return normalized
        val words = tokens.map { it.value }
        val out = StringBuilder()
        var cursor = 0
        var i = 0
        while (i < tokens.size) {
            if (tokens[i].value !in spelledValues && tokens[i].value != "mil") {
                i++
                continue
            }
            val (value, end) = spelledRunValue(words, i)
            if (value >= 2 && end > i) {
                out.append(normalized, cursor, tokens[i].range.first).append(value)
                cursor = tokens[end - 1].range.last + 1
                i = end
            } else {
                i++
            }
        }
        out.append(normalized, cursor, normalized.length)
        return out.toString()
    }

    /** Value of the spelled number starting at [start] and its exclusive end token index. */
    private fun spelledRunValue(words: List<String>, start: Int): Pair<Int, Int> {
        var total = 0
        var current = 0
        var j = start
        while (j < words.size) {
            val word = words[j]
            when {
                word == "mil" -> {
                    total += if (current == 0) 1000 else current * 1000
                    current = 0
                }

                word in spelledValues -> current += spelledValues.getValue(word)

                (word == "um" || word == "uma") && (current > 0 || total > 0) -> current += 1

                word == "e" && j + 1 < words.size &&
                    isSpelledContinuation(words[j + 1], current, total) -> Unit

                else -> break
            }
            j++
        }
        return (total + current) to j
    }

    private fun isSpelledContinuation(word: String, current: Int, total: Int): Boolean =
        word in spelledValues || word == "mil" ||
            ((word == "um" || word == "uma") && (current > 0 || total > 0))

    private fun invalidReason(combined: String, allowed: CoachNumberAllowList, forbiddenCodes: Set<String>): String? {
        val forbidden = forbiddenTokens
            .firstOrNull { (_, pattern) -> pattern.containsMatchIn(combined) }
            ?.first
        val internalCode = internalCodePattern.find(combined)?.value
            ?: forbiddenCodes.firstOrNull { it.lowercase() in combined.lowercase() }
        // Number categories run on the folded copy (unicode digits, zero-width
        // separators and pt-BR spelled numbers read as digits — T-18); the
        // response keeps the model's original prose untouched.
        val folded = foldForChecks(combined)
        val inventedPace = invalidPace(folded, allowed)
        val inventedHeartRate = invalidHeartRate(folded, allowed)
        val inventedMinutes = CoachNumberPatterns.minutes.findAll(folded)
            .map { it.groupValues[1].toInt() }
            .firstOrNull { it !in allowed.minutes }
        val inventedPercent = CoachNumberPatterns.percent.findAll(folded)
            .map { it.groupValues[1].toInt() }
            .firstOrNull { it !in allowed.percents }
        val inventedDistance = CoachNumberPatterns.distanceKm.findAll(folded)
            .map { it.groupValues[1].replace(',', '.').toDouble() }
            .firstOrNull { candidate -> allowed.distancesKm.none { abs(it - candidate) < 1e-6 } }
        val uncoveredNumber = uncoveredBareNumber(folded, allowed)
        return when {
            inventedPace != null ->
                "Resposta contém pace não verificado: $inventedPace"

            inventedHeartRate != null ->
                "Resposta contém FC não verificada: $inventedHeartRate bpm"

            forbidden != null -> "Resposta contém métrica proibida: $forbidden"

            internalCode != null -> "Resposta contém código interno: $internalCode"

            inventedMinutes != null -> "Resposta contém duração não planejada: $inventedMinutes min"

            inventedPercent != null -> "Resposta contém porcentagem não calculada: $inventedPercent%"

            inventedDistance != null ->
                "Resposta contém distância fora do plano: ${formatNumber(inventedDistance)} km"

            uncoveredNumber != null -> "Resposta contém número fora do contexto: $uncoveredNumber"

            else -> null
        }
    }

    /**
     * A pace is valid only when its exact seconds-per-kilometre value is in the
     * cited facts. Without a facts-backed entry, the old prohibition remains.
     */
    private fun invalidPace(text: String, allowed: CoachNumberAllowList): String? =
        pacePattern.findAll(text).firstOrNull { match ->
            val minutes = match.groupValues[1].toInt()
            val seconds = match.groupValues[2].toInt()
            seconds !in 0..59 || (minutes * 60 + seconds) !in allowed.paces
        }?.value

    private fun invalidHeartRate(text: String, allowed: CoachNumberAllowList): Int? {
        CoachNumberPatterns.bpmRange.findAll(text).forEach { match ->
            val low = match.groupValues[1].toInt()
            val high = match.groupValues[2].toInt()
            if (low !in allowed.heartRates) return low
            if (high !in allowed.heartRates) return high
        }
        return bpmPattern.findAll(text).firstOrNull { match ->
            match.groupValues[1].toInt() !in allowed.heartRates
        }?.groupValues?.get(1)?.toInt()
    }

    private fun containsNumber(text: String): Boolean = CoachNumberPatterns.bareNumber.containsMatchIn(text)

    /**
     * Any bare number the answer cites must be an allowed count (integer) or
     * an allowed decimal. Numbers that belong to a typed token (minutes,
     * percent, distance, pace, bpm) are already checked by their own category.
     */
    private fun uncoveredBareNumber(text: String, allowed: CoachNumberAllowList): String? {
        val typed = typedRanges(text)
        return CoachNumberPatterns.bareNumber.findAll(text)
            .filterNot { match -> typed.any { span -> match.range.first in span && match.range.last in span } }
            .mapNotNull { match ->
                val value = match.value.replace(',', '.').toDoubleOrNull() ?: return@mapNotNull null
                if (value == value.toInt().toDouble()) {
                    value.toInt().takeIf { it !in allowed.counts }?.toString()
                } else {
                    match.value.takeUnless { candidate ->
                        allowed.decimals.any { abs(it - value) < 1e-6 }
                    }
                }
            }
            .firstOrNull()
    }

    private fun formatNumber(value: Double): String = if (value == value.toInt().toDouble()) {
        value.toInt().toString()
    } else {
        value.toString().replace('.', ',')
    }
}
