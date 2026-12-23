package com.meucoach.core.domain.coach.gateway

import com.meucoach.core.domain.prescription.ExplanationCatalog
import kotlin.math.roundToInt

/**
 * Arithmetic exposed by the `calculate` tool. Pure pace/time/distance math
 * only: no physiological rule is created here (CL-02a).
 */
object CoachCalculator {

    fun calculate(query: CalculateQuery): CalculateDto = when (query.kind) {
        CalculateKind.PACE_FROM_TIME_DISTANCE -> {
            val pace = requireNotNull(query.timeSec).toDouble() / (requireNotNull(query.distanceM) / 1_000.0)
            CalculateDto(
                kind = query.kind.name,
                paceSecPerKm = pace.roundToInt(),
                pace = formatPace(pace),
            )
        }

        CalculateKind.TIME_FROM_PACE_DISTANCE -> {
            val time = requireNotNull(query.paceSecPerKm) * (requireNotNull(query.distanceM) / 1_000.0)
            CalculateDto(
                kind = query.kind.name,
                timeSec = time.roundToInt(),
                time = formatTime(time),
            )
        }

        CalculateKind.DISTANCE_FROM_PACE_TIME -> {
            val distance = requireNotNull(query.timeSec).toDouble() / requireNotNull(query.paceSecPerKm) * 1_000.0
            CalculateDto(
                kind = query.kind.name,
                distanceM = distance,
                distanceKm = (distance / 1_000.0 * 100).roundToInt() / 100.0,
            )
        }

        CalculateKind.HALF_TIME -> {
            val half = requireNotNull(query.timeSec) / 2.0
            CalculateDto(
                kind = query.kind.name,
                halfTimeSec = half.roundToInt(),
                halfTime = formatTime(half),
            )
        }
    }

    private fun formatPace(seconds: Double): String {
        val total = seconds.roundToInt()
        return "%d:%02d".format(total / 60, total % 60)
    }

    private fun formatTime(seconds: Double): String {
        val total = seconds.roundToInt()
        return if (total >= 3_600) {
            "%d:%02d:%02d".format(total / 3_600, (total % 3_600) / 60, total % 60)
        } else {
            "%d:%02d".format(total / 60, total % 60)
        }
    }
}

/**
 * `get_knowledge` over the existing [ExplanationCatalog] only. Keyword aliases
 * point at catalogued rule IDs; unknown topics return no matches instead of
 * invented prose.
 */
object CoachKnowledge {

    private val aliases: Map<String, List<String>> = mapOf(
        "acwr" to listOf("R-LOAD-03"),
        "vdot" to listOf("R-CAL-01", "R-RACE-03"),
        "taper" to listOf("R-PLAN-05"),
        "zonas" to listOf("R-ZONE-01"),
        "zones" to listOf("R-ZONE-01"),
        "zone" to listOf("R-ZONE-01"),
        "recuperacao" to listOf("R-READY-01", "R-RACE-04"),
        "recuperação" to listOf("R-READY-01", "R-RACE-04"),
        "recovery" to listOf("R-READY-01", "R-RACE-04"),
        "sono" to listOf("R-READY-04"),
        "sleep" to listOf("R-READY-04"),
        "calor" to listOf("R-PLAN-07"),
        "heat" to listOf("R-PLAN-07"),
        "esteira" to listOf("R-PLAN-08"),
        "treadmill" to listOf("R-PLAN-08"),
        "volume" to listOf("R-PLAN-01"),
        "progressao" to listOf("R-PLAN-01"),
        "progressão" to listOf("R-PLAN-01"),
        "lesao" to listOf("R-SAFE-01"),
        "lesão" to listOf("R-SAFE-01"),
        "dor" to listOf("R-SAFE-04", "R-START-02"),
        "pain" to listOf("R-SAFE-04", "R-START-02"),
        "prontidao" to listOf("R-READY-01"),
        "prontidão" to listOf("R-READY-01"),
    )

    fun lookup(topic: String): KnowledgeDto {
        val normalized = topic.trim()
        val upper = normalized.uppercase()
        val matches = mutableListOf<KnowledgeEntryDto>()
        if (ExplanationCatalog.hasRule(upper)) {
            matches += ruleEntry(upper)
        } else if (ExplanationCatalog.hasEvidence(upper)) {
            matches += evidenceEntry(upper)
        } else {
            val lower = normalized.lowercase()
            val ids = aliases[lower].orEmpty()
                .ifEmpty { aliases.entries.firstOrNull { alias -> alias.key in lower }?.value.orEmpty() }
            ids.forEach { id -> matches += ruleEntry(id) }
        }
        return KnowledgeDto(topic = normalized, matches = matches.distinctBy { it.id })
    }

    private fun ruleEntry(id: String): KnowledgeEntryDto {
        val rule = ExplanationCatalog.rule(id)
        return KnowledgeEntryDto(kind = "RULE", id = rule.id, title = rule.title)
    }

    private fun evidenceEntry(id: String): KnowledgeEntryDto {
        val evidence = ExplanationCatalog.evidence(id)
        return KnowledgeEntryDto(kind = "EVIDENCE", id = evidence.id, title = evidence.title, source = evidence.source)
    }
}
