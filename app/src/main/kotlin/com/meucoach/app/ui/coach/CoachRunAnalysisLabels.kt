package com.meucoach.app.ui.coach

import com.meucoach.core.domain.coach.CoachMissingFact
import com.meucoach.core.domain.coach.CoachRunAnalysis
import com.meucoach.core.domain.coach.CoachRunSplit
import com.meucoach.core.domain.coach.CoachRunSplitSource
import com.meucoach.core.domain.coach.CoachSection
import com.meucoach.core.domain.coach.CoachStageContext
import com.meucoach.core.domain.feedback.ComparisonVerdict
import com.meucoach.core.domain.feedback.SessionComparisonKind
import com.meucoach.core.model.Pace
import com.meucoach.core.model.Sport
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Copy and number formatting of the deterministic run card (ADR 0078 §8.1).
 *
 * Every value comes from [CoachRunAnalysis] or its persisted comparison; the
 * object never calculates a training target, never fills a missing value with
 * zero and never writes a number the facts did not produce.
 */
internal object CoachRunAnalysisLabels {
    private val PT_BR = Locale.forLanguageTag("pt-BR")
    private val DATE: DateTimeFormatter = DateTimeFormatter.ofPattern("EEEE, dd/MM", PT_BR)

    fun dateLabel(date: LocalDate): String =
        DATE.format(date).replaceFirstChar { if (it.isLowerCase()) it.titlecase(PT_BR) else it.toString() }

    fun offerLine(offer: CoachRunAnalysisOffer): String = buildList {
        add(dateLabel(offer.date))
        add(sportLabel(offer.sport))
        distance(offer.distanceKm)?.let(::add)
        add(duration(offer.durationSec))
    }.joinToString(" · ")

    fun summaryLine(analysis: CoachRunAnalysis): String = buildList {
        distance(analysis.distanceKm)?.let(::add)
        if (analysis.stage.isStartToRun || analysis.movingTimeSec == null) {
            add("tempo total ${duration(analysis.durationSec)}")
        } else {
            add(duration(analysis.durationSec))
            pace(analysis.averagePace)?.let(::add)
        }
    }.joinToString(" · ")

    fun executedRows(analysis: CoachRunAnalysis): List<Pair<String, String>> = buildList {
        distance(analysis.distanceKm)?.let { add("Distância" to it) }
        if (analysis.stage.isStartToRun || analysis.movingTimeSec == null) {
            add("Tempo total" to duration(analysis.durationSec))
        } else {
            add("Tempo" to duration(analysis.durationSec))
            analysis.movingTimeSec?.let { add("Em movimento" to duration(it)) }
            pace(analysis.averagePace)?.let { add("Pace médio" to it) }
            pace(analysis.bestPace)?.let { add("Melhor parcial" to it) }
        }
        if (!analysis.stage.isStartToRun) {
            analysis.averageHeartRate?.let { add("FC média" to "$it bpm") }
            analysis.maxHeartRate?.let { add("FC máxima" to "$it bpm") }
            analysis.averageCadenceSpm?.let { add("Cadência" to "$it spm") }
            analysis.elevationGainM?.let { add("Elevação" to "${it.roundToInt()} m") }
        }
    }

    fun targetLines(analysis: CoachRunAnalysis): List<String> {
        val comparison = analysis.comparison ?: return emptyList()
        if (comparison.kind == SessionComparisonKind.FREE_RUN) return emptyList()
        val plan = comparison.plan ?: return emptyList()
        return buildList {
            plan.durationMin?.let { add("Duração alvo: $it min") }
            if (!analysis.stage.isStartToRun) {
                plan.targets.pace?.let { target ->
                    add("Ritmo alvo: ${target.fast.format()}–${target.slow.format()}/km")
                }
                plan.targets.heartRate?.let { target ->
                    add(
                        if (target.maxBpm != null) {
                            "FC alvo: ${target.minBpm}–${target.maxBpm} bpm"
                        } else {
                            "FC alvo: a partir de ${target.minBpm} bpm"
                        },
                    )
                }
            }
            plan.targets.distanceKm?.let { add("Distância alvo: ${decimal(it)} km") }
            plan.targets.rpe?.let { add("Esforço alvo: $it/10") }
            plan.targets.zone?.let { add("Zona alvo: $it") }
        }
    }

    fun comparisonLine(analysis: CoachRunAnalysis): String {
        val comparison = analysis.comparison ?: return "Sem prescrição vinculada a esta corrida."
        if (comparison.kind == SessionComparisonKind.FREE_RUN) return "Corrida livre, sem alvo prescrito."
        val plan = comparison.plan ?: return "Sem prescrição vinculada a esta corrida."
        val parts = buildList {
            comparison.durationPercentOfPlan?.let {
                add("duração ${verdict(comparison.durationVerdict)} ($it% do alvo)")
            }
            comparison.distancePercentOfPlan?.let {
                add("distância ${verdict(comparison.distanceVerdict)} ($it% do alvo)")
            }
            if (!analysis.stage.isStartToRun) {
                add("ritmo ${verdict(comparison.paceVerdict)}")
                add("FC ${verdict(comparison.heartRateVerdict)}")
            }
            add("esforço ${verdict(comparison.rpeVerdict)}")
        }
        return "Prescrição: ${plan.title}. ${parts.joinToString("; ")}."
    }

    fun splitLines(analysis: CoachRunAnalysis): List<String> = analysis.splits.map { split ->
        val label = splitLabel(split)
        buildList {
            add(label)
            if (split.source == CoachRunSplitSource.LAP || split.isPartial) {
                add("${decimal(split.distanceKm)} km")
            }
            if (!analysis.stage.isStartToRun && analysis.movingTimeSec != null) {
                split.pace?.let { add("${it.format()}/km") }
            }
            if (!analysis.stage.isStartToRun) {
                split.averageHeartRate?.let { add("FC $it bpm") }
            }
            split.elevationGainM?.let { add("subida ${it.roundToInt()} m") }
            if (split.isPartial) add("parcial")
        }.joinToString(" · ")
    }

    fun missingLine(missing: Set<CoachMissingFact>, stage: CoachStageContext = CoachStageContext.STANDARD): String? {
        if (stage.isStartToRun) return null
        if (missing.isEmpty()) return null
        val labels = buildList {
            if (CoachMissingFact.DISTANCE in missing) add("distância")
            if (CoachMissingFact.AVERAGE_PACE in missing) add("pace")
            if (CoachMissingFact.SPLITS in missing) add("parciais")
            if (CoachMissingFact.HALVES in missing) add("metades")
            if (CoachMissingFact.HEART_RATE in missing) add("FC")
            if (CoachMissingFact.CADENCE in missing) add("cadência")
            if (CoachMissingFact.ELEVATION in missing) add("elevação")
            if (CoachMissingFact.MOVING_TIME in missing) add("tempo em movimento")
            if (CoachMissingFact.COMPARISON in missing) add("prescrição")
            if (CoachMissingFact.READINESS in missing) add("prontidão")
            if (CoachMissingFact.CHECK_IN in missing) add("check-in")
            if (CoachMissingFact.NEXT_SESSION in missing) add("próximo treino")
        }
        return "Sem dados: ${labels.joinToString(", ")}."
    }

    fun deterministicSections(analysis: CoachRunAnalysis): List<CoachSection> = listOf(
        CoachSection(
            heading = "O que foi bem",
            text = analysis.wentWell.joinToString(" ").ifBlank {
                "Os dados disponíveis não destacam um ponto forte específico."
            },
        ),
        CoachSection(
            heading = "O que observar",
            text = analysis.watch.joinToString(" ").ifBlank {
                "Os dados disponíveis não mostram um ponto de atenção."
            },
        ),
        CoachSection(
            heading = "Como aplicar",
            text = analysis.applyNext.joinToString(" ").ifBlank {
                "Sem próximo treino definido no plano."
            },
        ),
    )

    fun actionLabel(action: String?): String? = when (action) {
        "ADJUST_WEEK", "MISSED_SESSION", "LESS_TIME" -> "Ajustar a semana"
        else -> null
    }

    private fun splitLabel(split: CoachRunSplit): String =
        if (split.source == CoachRunSplitSource.LAP && abs(split.distanceKm - 1.0) > 0.01) {
            "volta ${split.index}"
        } else {
            "km ${split.index}"
        }

    private fun verdict(verdict: ComparisonVerdict?): String = when (verdict) {
        ComparisonVerdict.WITHIN -> "dentro do alvo"
        ComparisonVerdict.ABOVE -> "acima do alvo"
        ComparisonVerdict.BELOW -> "abaixo do alvo"
        null -> "sem alvo comparável"
    }

    private fun distance(km: Double?): String? = km?.takeIf { it > 0.0 && it.isFinite() }?.let { "${decimal(it)} km" }

    private fun decimal(value: Double): String = String.format(PT_BR, "%.1f", value)

    private fun pace(pace: Pace?): String? = pace?.let { "${it.format()}/km" }

    private fun duration(seconds: Int): String {
        val hours = seconds / 3_600
        val minutes = (seconds % 3_600) / 60
        val remaining = seconds % 60
        return if (hours > 0) {
            String.format(Locale.US, "%d:%02d:%02d", hours, minutes, remaining)
        } else {
            String.format(Locale.US, "%d:%02d", minutes, remaining)
        }
    }

    private fun sportLabel(sport: Sport): String = when (sport) {
        Sport.RUNNING -> "Corrida"
        Sport.TREADMILL -> "Esteira"
        Sport.WALKING -> "Caminhada"
        Sport.OTHER -> "Atividade"
    }
}
