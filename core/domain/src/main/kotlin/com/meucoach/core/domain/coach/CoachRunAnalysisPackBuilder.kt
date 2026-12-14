package com.meucoach.core.domain.coach

import com.meucoach.core.domain.feedback.ComparisonVerdict
import com.meucoach.core.domain.feedback.SessionComparison
import com.meucoach.core.domain.feedback.SessionComparisonKind
import com.meucoach.core.domain.insights.ActivityInsight
import com.meucoach.core.domain.insights.ActivityInsightRules
import com.meucoach.core.domain.insights.ActivityInsightTone
import com.meucoach.core.domain.prescription.WorkoutType
import com.meucoach.core.domain.readiness.ReadinessFlag
import com.meucoach.core.domain.readiness.ReadinessResult
import com.meucoach.core.model.ReadinessLevel
import com.meucoach.core.model.Sport
import java.time.DayOfWeek
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Pure builder of the `ACTIVITY_DETAIL` fact pack (ADR 0078 §4.4).
 *
 * Every number printed here is added to [CoachFactNumbers], either by direct
 * measurement or by extracting the compact text. The text uses weekday labels,
 * never calendar digits, and never carries name, GPS, raw samples or file data.
 */
object CoachRunAnalysisPackBuilder {
    fun build(analysis: CoachRunAnalysis): CoachFactPack {
        val text = facts(analysis)
        return CoachFactPack(
            id = "activity:${analysis.date}:${analysis.activityId}",
            kind = CoachFactKind.ACTIVITY_DETAIL,
            text = text,
            numbers = numbers(analysis, text),
            sensitivity = CoachFactSensitivity.TRAINING,
            sourceLabel = "Corrida de ${weekdayShort(analysis.date.dayOfWeek)}",
        )
    }

    private fun facts(analysis: CoachRunAnalysis): String = buildString {
        if (analysis.stage.isStartToRun) appendLine(analysis.stage.promptLine())
        appendLine("CORRIDA: ${weekdayLong(analysis.date.dayOfWeek)} · ${sportLabel(analysis.sport)}.")
        appendExecuted(analysis)
        appendRunDetails(analysis)
        appendSplits(analysis)
        analysis.halves?.let { appendHalves(it, analysis) }
        appendInsights(analysis.insights, analysis.stage)
        appendComparison(analysis.comparison, analysis.stage)
        analysis.readiness?.let { appendLine("PRONTIDÃO NAQUELE DIA: ${readinessLine(it)}.") }
        appendLine("CHECK-IN: ${if (analysis.checkIn != null) "feito" else "pendente"}.")
        analysis.nextSession?.let { session ->
            appendLine(
                "PRÓXIMO TREINO: ${weekdayShort(session.date.dayOfWeek)} · " +
                    "${kindLabel(session.type)} · ${sessionDuration(session.durationMin)} · ${session.title}.",
            )
        }
        appendLine("DADOS AUSENTES: ${missingLine(analysis.missing, analysis.stage)}.")
    }.trimEnd()

    private fun StringBuilder.appendExecuted(analysis: CoachRunAnalysis) {
        append("EXECUTADO: ")
        val executed = buildList {
            if (analysis.distanceKm > 0.0) add("${distance(analysis.distanceKm)} km")
            if (analysis.stage.isStartToRun || analysis.movingTimeSec == null) {
                add("tempo total ${duration(analysis.durationSec)} min")
            } else {
                add("${duration(analysis.durationSec)} min")
                analysis.averagePace?.let { add("pace médio ${it.format()}/km") }
                analysis.averageHeartRate?.let { add("FC média $it bpm") }
                analysis.maxHeartRate?.let { add("FC máxima $it bpm") }
            }
            if (!analysis.stage.isStartToRun) {
                analysis.averageCadenceSpm?.let { add("cadência $it spm") }
                analysis.elevationGainM?.let { add("elevação ${it.roundToInt()} m") }
            }
            analysis.comparison?.actualRpe?.let { add("RPE $it") }
        }
        appendLine(executed.joinToString(" · ") + ".")
    }

    private fun StringBuilder.appendRunDetails(analysis: CoachRunAnalysis) {
        if (analysis.stage.isStartToRun) return
        analysis.movingTimeSec?.let { appendLine("TEMPO EM MOVIMENTO: ${duration(it)} min.") }
        if (analysis.movingTimeSec != null) {
            analysis.bestPace?.let { appendLine("MELHOR PARCIAL: ${it.format()}/km.") }
        }
    }

    private fun StringBuilder.appendSplits(analysis: CoachRunAnalysis) {
        if (analysis.stage.isStartToRun) {
            appendLine("PARCIAIS: no Começo, a análise fica em tempo e esforço.")
            return
        }
        if (analysis.splits.isEmpty()) {
            appendLine("PARCIAIS: sem dados.")
            return
        }
        appendLine("PARCIAIS:")
        analysis.splits.forEach { split ->
            val label = if (split.source == CoachRunSplitSource.LAP && abs(split.distanceKm - 1.0) > 0.01) {
                "volta ${split.index}"
            } else {
                "km ${split.index}"
            }
            val parts = buildList {
                add(label)
                if (split.source == CoachRunSplitSource.LAP || split.isPartial) {
                    add("${distance(split.distanceKm)} km")
                }
                if (analysis.movingTimeSec != null) split.pace?.let { add("${it.format()}/km") }
                split.averageHeartRate?.let { add("FC média $it bpm") }
                split.maxHeartRate?.let { add("FC máxima $it bpm") }
                split.elevationGainM?.let { add("subida ${it.roundToInt()} m") }
                if (split.isPartial) add("parcial")
            }
            appendLine("- ${parts.joinToString(" · ")}")
        }
    }

    private fun StringBuilder.appendHalves(halves: CoachRunHalves, analysis: CoachRunAnalysis) {
        if (analysis.movingTimeSec == null) {
            appendLine("METADES: sem pace confiável porque o arquivo não tem tempo em movimento.")
            return
        }
        val direction = when {
            halves.paceChangePercent > 0 -> "segunda mais lenta"
            halves.paceChangePercent < 0 -> "segunda mais rápida"
            else -> "ritmo estável"
        }
        append(
            "METADES: primeira ${halves.firstPace.format()}/km · " +
                "segunda ${halves.secondPace.format()}/km · " +
                "variação ${signedPercent(halves.paceChangePercent)} ($direction)",
        )
        if (halves.firstAverageHeartRate != null && halves.secondAverageHeartRate != null) {
            append(
                " · FC média ${halves.firstAverageHeartRate} → ${halves.secondAverageHeartRate} bpm",
            )
            halves.heartRateChangePercent?.let { append(" (${signedPercent(it)})") }
        }
        appendLine(".")
    }

    private fun StringBuilder.appendInsights(insights: List<ActivityInsight>, stage: CoachStageContext) {
        if (stage.isStartToRun) return
        val labels = insights.mapNotNull { insight ->
            when (insight.ruleId) {
                ActivityInsightRules.PACING -> if (insight.tone == ActivityInsightTone.POSITIVE) {
                    "ritmo constante ou em negativo"
                } else {
                    "ritmo caiu na segunda metade"
                }

                ActivityInsightRules.HEART_RATE_DRIFT -> "FC subiu com ritmo estável"

                else -> null
            }
        }.distinct()
        if (labels.isNotEmpty()) {
            appendLine("SINAIS: ${labels.joinToString("; ")}.")
        }
    }

    private fun StringBuilder.appendComparison(comparison: SessionComparison?, stage: CoachStageContext) {
        if (stage.isStartToRun) {
            appendStartComparison(comparison)
            return
        }
        if (comparison == null) {
            appendLine("COMPARAÇÃO: sem comparação com prescrição.")
            return
        }
        if (comparison.kind == SessionComparisonKind.FREE_RUN) {
            appendLine("COMPARAÇÃO: corrida livre, sem alvo prescrito.")
            return
        }
        val plan = comparison.plan ?: return
        appendLine("PRESCRIÇÃO (ALVO): ${plan.title}.")
        plan.targets.pace?.let { target ->
            appendLine("ALVO DE RITMO: ${target.fast.format()}–${target.slow.format()}/km.")
        }
        plan.targets.heartRate?.let { target ->
            val range = if (target.maxBpm != null) {
                "${target.minBpm}–${target.maxBpm} bpm"
            } else {
                "a partir de ${target.minBpm} bpm"
            }
            appendLine("ALVO DE FC: $range.")
        }
        plan.targets.distanceKm?.let { appendLine("ALVO DE DISTÂNCIA: ${distance(it)} km.") }
        plan.targets.rpe?.let { appendLine("ESFORÇO ALVO: $it/10.") }
        val verdicts = buildList {
            comparison.durationPercentOfPlan?.let {
                add("duração ${verdict(comparison.durationVerdict)} ($it% do alvo)")
            } ?: add("duração sem alvo comparável")
            comparison.distancePercentOfPlan?.let {
                add("distância ${verdict(comparison.distanceVerdict)} ($it% do alvo)")
            } ?: add("distância sem alvo comparável")
            add("ritmo ${verdict(comparison.paceVerdict)}")
            add("FC ${verdict(comparison.heartRateVerdict)}")
            add("esforço ${verdict(comparison.rpeVerdict)}")
        }
        appendLine("COMPARAÇÃO COM A PRESCRIÇÃO: ${verdicts.joinToString("; ")}.")
    }

    private fun StringBuilder.appendStartComparison(comparison: SessionComparison?) {
        if (comparison == null) {
            appendLine("COMPARAÇÃO NO COMEÇO: sem prescrição vinculada; tempo e esforço são os fatos.")
            return
        }
        if (comparison.kind == SessionComparisonKind.FREE_RUN) {
            appendLine("COMPARAÇÃO NO COMEÇO: corrida livre; tempo e esforço são os fatos.")
            return
        }
        val plan = comparison.plan
        plan?.durationMin?.let { appendLine("DURAÇÃO ALVO: $it min.") }
        plan?.targets?.rpe?.let { appendLine("ESFORÇO ALVO: $it/10.") }
        val verdicts = buildList {
            comparison.durationPercentOfPlan?.let {
                add("duração ${verdict(comparison.durationVerdict)} ($it% do alvo)")
            } ?: add("duração sem alvo comparável")
            add("esforço ${verdict(comparison.rpeVerdict)}")
        }
        appendLine("COMPARAÇÃO NO COMEÇO: ${verdicts.joinToString("; ")}.")
    }

    private fun numbers(analysis: CoachRunAnalysis, text: String): CoachFactNumbers {
        val extracted = CoachFactNumbers.fromText(text)
        val plan = analysis.comparison?.plan
        val targets = plan?.targets
        val minutes = extracted.minutes + listOfNotNull(
            durationMinutes(analysis.durationSec),
            analysis.movingTimeSec?.let(::durationMinutes),
            plan?.durationMin,
            analysis.nextSession?.durationMin,
        )
        val distancesKm = extracted.distancesKm + buildList {
            if (analysis.distanceKm > 0.0) add(roundDistance(analysis.distanceKm))
            analysis.splits.forEach { add(roundDistance(it.distanceKm)) }
            targets?.distanceKm?.let { add(roundDistance(it)) }
        }
        val paces = if (analysis.stage.isStartToRun) {
            emptySet()
        } else {
            extracted.paces + buildList {
                analysis.averagePace?.let { add(it.secondsPerKm) }
                analysis.bestPace?.let { add(it.secondsPerKm) }
                analysis.splits.mapNotNull { it.pace?.secondsPerKm }.forEach(::add)
                targets?.pace?.let {
                    add(it.fast.secondsPerKm)
                    add(it.slow.secondsPerKm)
                }
            }
        }
        val heartRates = if (analysis.stage.isStartToRun) {
            emptySet()
        } else {
            extracted.heartRates + buildList {
                analysis.averageHeartRate?.let(::add)
                analysis.maxHeartRate?.let(::add)
                analysis.splits.forEach { split ->
                    split.averageHeartRate?.let(::add)
                    split.maxHeartRate?.let(::add)
                }
                targets?.heartRate?.let {
                    add(it.minBpm)
                    it.maxBpm?.let(::add)
                }
            }
        }
        val percents = extracted.percents + buildList {
            analysis.comparison?.durationPercentOfPlan?.let(::add)
            analysis.comparison?.distancePercentOfPlan?.let(::add)
            analysis.halves?.paceChangePercent?.let { add(abs(it)) }
            analysis.halves?.heartRateChangePercent?.let { add(abs(it)) }
        }
        val counts = extracted.counts + buildList {
            analysis.averageCadenceSpm?.let(::add)
            analysis.elevationGainM?.let { add(it.roundToInt()) }
            analysis.splits.forEach { split -> split.elevationGainM?.let { add(it.roundToInt()) } }
            analysis.comparison?.actualRpe?.let(::add)
            targets?.rpe?.let(::add)
        }
        return CoachFactNumbers(
            minutes = minutes,
            percents = percents,
            distancesKm = distancesKm,
            counts = counts,
            paces = paces,
            heartRates = heartRates,
        )
    }

    private fun duration(seconds: Int): Int = durationMinutes(seconds)

    private fun durationMinutes(seconds: Int): Int = (seconds / 60.0).roundToInt().coerceAtLeast(1)

    private fun distance(km: Double): String = String.format(PT_BR, "%.1f", km)

    private fun roundDistance(km: Double): Double = (km * 10.0).roundToInt() / 10.0

    private fun signedPercent(value: Int): String = if (value > 0) "+$value%" else "$value%"

    private fun sessionDuration(minutes: Int?): String = minutes?.let { "$it min" } ?: "sem duração fixa"

    private fun verdict(verdict: ComparisonVerdict?): String = when (verdict) {
        ComparisonVerdict.WITHIN -> "dentro do alvo"
        ComparisonVerdict.ABOVE -> "acima do alvo"
        ComparisonVerdict.BELOW -> "abaixo do alvo"
        null -> "sem alvo comparável"
    }

    private fun readinessLine(readiness: ReadinessResult): String {
        val level = when (readiness.level) {
            ReadinessLevel.GREEN -> "verde"
            ReadinessLevel.AMBER -> "moderada"
            ReadinessLevel.RED -> "vermelha"
        }
        val flags = buildList {
            if (ReadinessFlag.SHORT_SLEEP in readiness.flags) add("sono curto")
            if (ReadinessFlag.SUBJECTIVE_MISSING in readiness.flags) add("check-in subjetivo pendente")
            if (ReadinessFlag.RESTING_HEART_RATE_ELEVATED in readiness.flags) {
                add("FC de repouso elevada")
            }
            if (ReadinessFlag.INSUFFICIENT_DATA in readiness.flags) add("dados insuficientes")
            if (ReadinessFlag.NO_QUALITY in readiness.flags) add("sem qualidade liberada")
            if (ReadinessFlag.ILLNESS_OR_INJURY in readiness.flags) add("sinal de alerta no check-in")
        }
        return if (flags.isEmpty()) level else "$level; ${flags.joinToString(", ")}"
    }

    private fun missingLine(missing: Set<CoachMissingFact>, stage: CoachStageContext): String {
        if (stage.isStartToRun) {
            return "no Começo não há pace/FC como alvo; tempo e esforço bastam"
        }
        if (missing.isEmpty()) return "nenhum dos fatos cobertos"
        val labels = buildList {
            if (CoachMissingFact.DISTANCE in missing) add("sem distância")
            if (CoachMissingFact.AVERAGE_PACE in missing) add("sem pace médio")
            if (CoachMissingFact.SPLITS in missing) add("sem parciais")
            if (CoachMissingFact.HALVES in missing) add("sem metades")
            if (CoachMissingFact.HEART_RATE in missing) add("sem FC")
            if (CoachMissingFact.CADENCE in missing) add("sem cadência")
            if (CoachMissingFact.ELEVATION in missing) add("sem elevação")
            if (CoachMissingFact.MOVING_TIME in missing) add("sem tempo em movimento")
            if (CoachMissingFact.COMPARISON in missing) add("sem comparação")
            if (CoachMissingFact.READINESS in missing) add("sem prontidão")
            if (CoachMissingFact.CHECK_IN in missing) add("sem check-in")
            if (CoachMissingFact.NEXT_SESSION in missing) add("sem próximo treino")
        }
        return labels.joinToString("; ")
    }

    private fun sportLabel(sport: Sport): String = when (sport) {
        Sport.RUNNING -> "corrida"
        Sport.TREADMILL -> "esteira"
        Sport.WALKING -> "caminhada"
        Sport.OTHER -> "atividade"
    }

    private fun kindLabel(type: WorkoutType): String = when (type) {
        WorkoutType.REST -> "descanso"
        WorkoutType.EASY -> "fácil"
        WorkoutType.LONG -> "longo"
        WorkoutType.QUALITY -> "forte"
    }

    private fun weekdayLong(day: DayOfWeek): String = when (day) {
        DayOfWeek.MONDAY -> "segunda-feira"
        DayOfWeek.TUESDAY -> "terça-feira"
        DayOfWeek.WEDNESDAY -> "quarta-feira"
        DayOfWeek.THURSDAY -> "quinta-feira"
        DayOfWeek.FRIDAY -> "sexta-feira"
        DayOfWeek.SATURDAY -> "sábado"
        DayOfWeek.SUNDAY -> "domingo"
    }

    private fun weekdayShort(day: DayOfWeek): String = when (day) {
        DayOfWeek.MONDAY -> "segunda"
        DayOfWeek.TUESDAY -> "terça"
        DayOfWeek.WEDNESDAY -> "quarta"
        DayOfWeek.THURSDAY -> "quinta"
        DayOfWeek.FRIDAY -> "sexta"
        DayOfWeek.SATURDAY -> "sábado"
        DayOfWeek.SUNDAY -> "domingo"
    }

    private val PT_BR: Locale = Locale.forLanguageTag("pt-BR")
}
