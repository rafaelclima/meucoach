package com.meucoach.app.ui.trends

import com.meucoach.core.domain.load.AcwrStatus
import com.meucoach.core.domain.trends.ActivityTrends
import com.meucoach.core.domain.trends.PaceHeartRatePoint
import com.meucoach.core.domain.trends.WeeklyVolume
import com.meucoach.core.model.ActivityModality
import java.time.format.DateTimeFormatter
import java.util.Locale

internal val PT_BR: Locale = Locale.forLanguageTag("pt-BR")
internal val DAY_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("dd/MM")
internal const val MIN_ECONOMY_RUNS = 3

internal fun formatOneDecimal(value: Double): String = String.format(PT_BR, "%.1f", value)

internal fun formatTwoDecimals(value: Double): String = String.format(PT_BR, "%.2f", value)

/** Estado do total de volume semanal; semana com corrida sem distância nunca vira zero (ADR 0101). */
internal enum class WeeklyVolumeTotalState {
    MEASURED,
    PARTIAL,
    UNMEASURED,
}

/**
 * Resumo numérico e estados do card de volume semanal. A copy fica aqui para o
 * composable só formatar/renderizar e os testes cobrirem a regra honesta.
 */
internal data class WeeklyVolumeSummary(
    val totalRuns: Int,
    val runsWithDistance: Int,
    val totalKilometers: Double?,
    val averageKilometers: Double?,
    val bestWeek: WeeklyVolume?,
    val hasUnmeasuredWeek: Boolean,
    val partialCoverage: Boolean,
    val totalState: WeeklyVolumeTotalState,
    val maxKilometers: Double,
    val yStep: Double,
    val labelSpacing: Int,
) {
    val totalText: String
        get() = totalKilometers?.let { String.format(PT_BR, "%.1f", it) } ?: "—"

    val totalCaption: String
        get() = when (totalState) {
            WeeklyVolumeTotalState.UNMEASURED -> "sem distância medida"
            WeeklyVolumeTotalState.PARTIAL -> "km medidos no total"
            WeeklyVolumeTotalState.MEASURED -> "km no total"
        }

    val averageText: String
        get() = averageKilometers?.let { String.format(PT_BR, "%.1f km", it) } ?: "—"

    val bestValueText: String
        get() = bestWeek?.kilometers?.let { String.format(PT_BR, "%.1f km", it) } ?: "—"

    val bestDateText: String
        get() = bestWeek?.weekStart?.format(DAY_FORMAT) ?: "—"

    val coverageText: String?
        get() = if (partialCoverage) "$runsWithDistance de $totalRuns corridas com distância" else null
}

internal enum class AcwrTone {
    NEUTRAL,
    SUCCESS,
    WARNING,
    DANGER,
}

internal data class AcwrCopy(val title: String, val tone: AcwrTone)

internal data class ConsistencyPresentation(
    val totalKilometersText: String,
    val paces: List<String>,
    val summary: String,
    val coverageText: String?,
)

internal data class EconomyChart(
    val averageEfficiency: Double,
    val latestEfficiency: Double,
    val changeFromFirst: Double?,
    val minEfficiency: Double,
    val maxEfficiency: Double,
    val axisMin: Double,
    val axisMax: Double,
    val labelSpacing: Int,
    val recentPoints: List<PaceHeartRatePoint>,
) {
    val averageText: String
        get() = String.format(PT_BR, "%.2f", averageEfficiency)

    val latestText: String
        get() = String.format(PT_BR, "%.2f", latestEfficiency)

    val changeText: String
        get() = changeFromFirst?.let { String.format(PT_BR, "%+.2f", it) } ?: "—"

    val scaleText: String
        get() = String.format(
            PT_BR,
            "Escala ampliada (%.2f a %.2f m/batimento) para destacar diferenças pequenas entre corridas.",
            axisMin,
            axisMax,
        )

    fun contentDescription(pointCount: Int, place: String): String = String.format(
        PT_BR,
        "Evolução da economia de corrida em %d corridas %s. " +
            "Escala ampliada de %.2f a %.2f metros por batimento.",
        pointCount,
        place,
        axisMin,
        axisMax,
    )
}

/** Grupo por modalidade na ordem fixa Rua → Esteira; abaixo do piso vira mensagem curta. */
internal data class EconomyGroup(val modality: ActivityModality, val points: List<PaceHeartRatePoint>) {
    val title: String
        get() = if (modality == ActivityModality.TREADMILL) "Esteira" else "Rua"

    val place: String
        get() = if (modality == ActivityModality.TREADMILL) "na esteira" else "na rua"

    val hasChart: Boolean
        get() = points.size >= MIN_ECONOMY_RUNS

    val shortMessage: String?
        get() = if (hasChart) {
            null
        } else {
            val runWord = if (points.size == 1) "corrida" else "corridas"
            "${points.size} $runWord $place — mínimo de $MIN_ECONOMY_RUNS para o gráfico"
        }

    val chart: EconomyChart?
        get() = if (hasChart) economyChartFor(points) else null
}

internal object TrendsPresentation {
    /**
     * Total/média/melhor só existem quando todas as semanas com corridas têm
     * distância medida; a cobertura parcial é exposta em estado e texto próprios.
     */
    fun volumeSummary(weeks: List<WeeklyVolume>): WeeklyVolumeSummary {
        val totalRuns = weeks.sumOf { it.runs }
        val runsWithDistance = weeks.sumOf { it.runsWithDistance }
        // A week with runs but no measured distance makes the aggregate unknown:
        // summing it as zero would silently under-report the period (ADR 0101).
        val hasUnmeasuredWeek = weeks.any { it.runs > 0 && it.kilometers == null }
        val total = if (weeks.isEmpty() || hasUnmeasuredWeek) {
            null
        } else {
            weeks.sumOf { it.kilometers ?: 0.0 }
        }
        val average = total?.let { it / weeks.size }
        val best = if (hasUnmeasuredWeek) {
            null
        } else {
            weeks.filter { it.kilometers != null }.maxByOrNull { it.kilometers ?: 0.0 }
        }
        val maxKilometers = weeks.mapNotNull { it.kilometers }.maxOrNull() ?: 0.0
        val partialCoverage = runsWithDistance < totalRuns
        val totalState = when {
            total == null && totalRuns > 0 -> WeeklyVolumeTotalState.UNMEASURED
            partialCoverage -> WeeklyVolumeTotalState.PARTIAL
            else -> WeeklyVolumeTotalState.MEASURED
        }
        return WeeklyVolumeSummary(
            totalRuns = totalRuns,
            runsWithDistance = runsWithDistance,
            totalKilometers = total,
            averageKilometers = average,
            bestWeek = best,
            hasUnmeasuredWeek = hasUnmeasuredWeek,
            partialCoverage = partialCoverage,
            totalState = totalState,
            maxKilometers = maxKilometers,
            yStep = when {
                maxKilometers <= 6.0 -> 1.0
                maxKilometers <= 12.0 -> 2.0
                maxKilometers <= 25.0 -> 5.0
                else -> 10.0
            },
            labelSpacing = when {
                weeks.size > 12 -> 4
                weeks.size > 6 -> 2
                else -> 1
            },
        )
    }

    fun economyGroups(points: List<PaceHeartRatePoint>): List<EconomyGroup> =
        listOf(ActivityModality.OUTDOOR, ActivityModality.TREADMILL)
            .map { modality -> modality to points.filter { it.modality == modality } }
            .filter { (_, modalityPoints) -> modalityPoints.isNotEmpty() }
            .map { (modality, modalityPoints) -> EconomyGroup(modality, modalityPoints) }

    fun consistency(trends: ActivityTrends): ConsistencyPresentation {
        val distance = trends.totalKilometers?.let { String.format(PT_BR, "%.1f km", it) } ?: "—"
        val paces = buildList {
            trends.outdoorAveragePace?.let { add("ritmo médio rua ${it.format()} /km") }
            trends.treadmillAveragePace?.let { add("ritmo médio esteira ${it.format()} /km") }
        }
        val summary = if (paces.isEmpty()) {
            "$distance no período"
        } else {
            "$distance no período · ${paces.joinToString(" · ")}"
        }
        val coverageText = if (trends.runsWithDistance < trends.consistency.runs) {
            "Distância registrada em ${trends.runsWithDistance} de ${trends.consistency.runs} corridas"
        } else {
            null
        }
        return ConsistencyPresentation(
            totalKilometersText = distance,
            paces = paces,
            summary = summary,
            coverageText = coverageText,
        )
    }

    fun acwrCopy(status: AcwrStatus): AcwrCopy = when (status) {
        AcwrStatus.INSUFFICIENT_DATA -> AcwrCopy(
            title = "Sem dados suficientes para comparar a carga",
            tone = AcwrTone.NEUTRAL,
        )

        AcwrStatus.STALE -> AcwrCopy(
            title = "Dados de carga desatualizados",
            tone = AcwrTone.NEUTRAL,
        )

        AcwrStatus.CALIBRATING -> AcwrCopy(
            title = "Aumento em calibração: sem alerta de carga",
            tone = AcwrTone.NEUTRAL,
        )

        AcwrStatus.NO_ALERT -> AcwrCopy(
            title = "Sem alerta de carga",
            tone = AcwrTone.SUCCESS,
        )

        AcwrStatus.LOW -> AcwrCopy(
            title = "Carga recente baixa; retome com cautela",
            tone = AcwrTone.WARNING,
        )

        AcwrStatus.ABOVE_RANGE -> AcwrCopy(
            title = "Carga recente acima da faixa; revise a semana",
            tone = AcwrTone.WARNING,
        )

        AcwrStatus.HIGH -> AcwrCopy(
            title = "Carga subindo rápido: não aumente",
            tone = AcwrTone.DANGER,
        )
    }

    fun pmcStep(maxLoad: Double): Double = when {
        maxLoad <= 5.0 -> 1.0
        maxLoad <= 12.0 -> 2.0
        maxLoad <= 30.0 -> 5.0
        else -> 10.0
    }
}

private fun economyChartFor(points: List<PaceHeartRatePoint>): EconomyChart {
    val averageEfficiency = points.map { it.efficiencyMetersPerBeat }.average()
    val latest = points.last().efficiencyMetersPerBeat
    val change = if (points.size > 1) latest - points.first().efficiencyMetersPerBeat else null
    val minEfficiency = points.minOf { it.efficiencyMetersPerBeat }
    val maxEfficiency = points.maxOf { it.efficiencyMetersPerBeat }
    val axisMin = (minEfficiency * 12).toInt() / 12.0 - 0.05
    val axisMax = (maxEfficiency * 12).toInt() / 12.0 + 0.10
    return EconomyChart(
        averageEfficiency = averageEfficiency,
        latestEfficiency = latest,
        changeFromFirst = change,
        minEfficiency = minEfficiency,
        maxEfficiency = maxEfficiency,
        axisMin = axisMin,
        axisMax = axisMax,
        labelSpacing = if (points.size > 8) 2 else 1,
        recentPoints = points.takeLast(8).reversed(),
    )
}
