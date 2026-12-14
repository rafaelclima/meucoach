package com.meucoach.core.domain.coach

/** Shape of the answer the model is asked to produce (ADR 0078 §2.5). */
enum class CoachAnswerMode {
    /** Conversational bubbles, capped by the existing chat limit. */
    CHAT,

    /** Structured run analysis with sections and `factsUsed`. */
    ANALYSIS,

    /** Guidance on how to apply today's prescription (ADR 0081). */
    APPLY,
}

/** Catalogue of read-only facts the app can hand to the Coach (ADR 0078 §2.2). */
enum class CoachFactKind {
    ACTIVITY_DETAIL,
    ACTIVITY_LIST,
    WEEK_PLAN,
    DAILY_PRESCRIPTION,
    EXECUTION,
    READINESS,
    CHECK_IN,
    PROGRESS,
    WEEKLY_REVIEW,
    RACE,
    CYCLE,
    RULE_EXPLANATION,
    APP_GUIDE,

    /** Current training stage (ADR 0087); only training context, never triage answers. */
    TRAINING_STAGE,
}

/** Data class used by consent and by the UI to say where a fact came from. */
enum class CoachFactSensitivity {
    TRAINING,
    HEALTH,
    APP,
}

/**
 * Typed numbers a fact pack may be quoted with. A set only authorizes the
 * token it represents: minutes never authorize a bare count, paces are seconds
 * per kilometre and heart rates are bpm. An empty set means the pack has no
 * number of that kind, never "anything goes" (ADR 0078 §2.5).
 */
data class CoachFactNumbers(
    val minutes: Set<Int> = emptySet(),
    val percents: Set<Int> = emptySet(),
    val distancesKm: Set<Double> = emptySet(),
    val counts: Set<Int> = emptySet(),
    val decimals: Set<Double> = emptySet(),
    val paces: Set<Int> = emptySet(),
    val heartRates: Set<Int> = emptySet(),
) {
    operator fun plus(other: CoachFactNumbers): CoachFactNumbers = CoachFactNumbers(
        minutes = minutes + other.minutes,
        percents = percents + other.percents,
        distancesKm = distancesKm + other.distancesKm,
        counts = counts + other.counts,
        decimals = decimals + other.decimals,
        paces = paces + other.paces,
        heartRates = heartRates + other.heartRates,
    )

    fun toAllowList(): CoachNumberAllowList = CoachNumberAllowList(
        minutes = minutes,
        percents = percents,
        distancesKm = distancesKm,
        counts = counts,
        decimals = decimals,
        paces = paces,
        heartRates = heartRates,
    )

    companion object {
        /**
         * Extracts every numeric token the pack text prints. Counts also cover
         * bare integers inside typed tokens (a pace "6:15" contributes 6 and
         * 15), matching how [CoachOpenAnswer] keeps the dossier echoable.
         */
        fun fromText(text: String): CoachFactNumbers = CoachFactNumbers(
            minutes = CoachNumberPatterns.minutes.findAll(text)
                .mapNotNull { it.groupValues[1].toIntOrNull() }
                .toSet(),
            percents = CoachNumberPatterns.percent.findAll(text)
                .mapNotNull { it.groupValues[1].toIntOrNull() }
                .toSet(),
            distancesKm = CoachNumberPatterns.distanceKm.findAll(text)
                .mapNotNull { it.groupValues[1].replace(',', '.').toDoubleOrNull() }
                .toSet(),
            counts = CoachNumberPatterns.bareNumber.findAll(text)
                .mapNotNull { match ->
                    match.value.replace(',', '.').toDoubleOrNull()
                        ?.takeIf { it == it.toInt().toDouble() }
                        ?.toInt()
                }
                .toSet(),
            decimals = CoachNumberPatterns.bareNumber.findAll(text)
                .mapNotNull { it.value.replace(',', '.').toDoubleOrNull() }
                .filter { it != it.toInt().toDouble() }
                .toSet(),
            paces = CoachNumberPatterns.pace.findAll(text)
                .mapNotNull { match ->
                    val minutes = match.groupValues[1].toIntOrNull() ?: return@mapNotNull null
                    val seconds = match.groupValues[2].toIntOrNull() ?: return@mapNotNull null
                    (minutes * 60 + seconds).takeIf { seconds in 0..59 && it > 0 }
                }
                .toSet(),
            heartRates = buildSet {
                CoachNumberPatterns.bpm.findAll(text).forEach { match ->
                    match.groupValues[1].toIntOrNull()?.let(::add)
                }
                CoachNumberPatterns.bpmRange.findAll(text).forEach { match ->
                    match.groupValues[1].toIntOrNull()?.let(::add)
                    match.groupValues[2].toIntOrNull()?.let(::add)
                }
            },
        )
    }
}

/**
 * One auditable, read-only bundle of facts (ADR 0078 §2.2).
 *
 * The text is what the model reads; [numbers] is what the validator allows;
 * [sourceLabel] is the human label the card shows under "Dados usados". The ID
 * is stable for the same fact so `factsUsed` can be checked and previews cached.
 */
data class CoachFactPack(
    val id: String,
    val kind: CoachFactKind,
    val text: String,
    val numbers: CoachFactNumbers,
    val sensitivity: CoachFactSensitivity,
    val sourceLabel: String,
) {
    init {
        require(id.isNotBlank()) { "Fact pack id must not be blank" }
        require(text.isNotBlank()) { "Fact pack text must not be blank" }
        require(sourceLabel.isNotBlank()) { "Fact pack source label must not be blank" }
    }
}

/** One structured section of an analysis answer. */
data class CoachSection(val heading: String, val text: String)
