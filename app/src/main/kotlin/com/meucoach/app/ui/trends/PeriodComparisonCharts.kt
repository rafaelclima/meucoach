package com.meucoach.app.ui.trends

import com.meucoach.core.domain.trends.PeriodSummary
import com.meucoach.core.domain.trends.hasComparableEfficiencySample
import com.meucoach.core.domain.trends.hasComparableSample
import java.time.YearMonth

internal enum class ComparisonChartMetric(val label: String, val ySuffix: String, val yDecimals: Int) {
    DISTANCE("Distância", " km", 1),
    DURATION("Tempo", " min", 0),
    RUNS("Corridas", "", 0),
    HEART_RATE("FC média", " bpm", 0),
}

internal fun ComparisonChartMetric.value(summary: PeriodSummary): Double? = when (this) {
    ComparisonChartMetric.DISTANCE -> summary.volume.distanceKm

    ComparisonChartMetric.DURATION -> summary.durationMin

    ComparisonChartMetric.RUNS -> summary.volume.runs.toDouble()

    // Below the comparable floor the month stays a gap in the chart (value kept in the description).
    ComparisonChartMetric.HEART_RATE ->
        summary.heartRate.averageBpm?.toDouble()?.takeIf { summary.heartRate.hasComparableSample }
}

internal fun ComparisonChartMetric.emptyLabel(): String = when (this) {
    ComparisonChartMetric.DISTANCE -> "Sem distância registrada nesses meses."
    ComparisonChartMetric.DURATION -> "Sem tempo registrado nesses meses."
    ComparisonChartMetric.RUNS -> "Sem corridas registradas nesses meses."
    ComparisonChartMetric.HEART_RATE -> "Sem FC registrada nesses meses."
}

internal fun ComparisonChartMetric.monthValueText(summary: PeriodSummary): String = when (this) {
    ComparisonChartMetric.DISTANCE ->
        PeriodComparisonFormat.formatKm(summary.volume.distanceKm).readableDash()

    ComparisonChartMetric.DURATION ->
        PeriodComparisonFormat.formatDuration(summary.volume.totalDurationSec).readableDash()

    ComparisonChartMetric.RUNS -> {
        val runs = summary.volume.runs
        if (runs == 1) "1 corrida" else "$runs corridas"
    }

    ComparisonChartMetric.HEART_RATE -> {
        val bpm = summary.heartRate.averageBpm
        if (bpm == null) {
            "sem dado"
        } else {
            val runs = summary.heartRate.runs
            val noun = if (runs == 1) "corrida" else "corridas"
            val sample = if (summary.heartRate.hasComparableSample) "" else "; ponto omitido por amostra pequena"
            "$bpm bpm em $runs $noun$sample"
        }
    }
}

internal fun ComparisonChartMetric.axisUnitLabel(): String = when (this) {
    ComparisonChartMetric.DISTANCE -> "km"
    ComparisonChartMetric.DURATION -> "minutos"
    ComparisonChartMetric.RUNS -> "corridas"
    ComparisonChartMetric.HEART_RATE -> "bpm"
}

/** Honest TalkBack description: every month's value is named; gaps are "sem dado". */
internal fun chartContentDescription(
    metric: ComparisonChartMetric,
    trajectory: List<PeriodSummary>,
    monthA: YearMonth,
    monthB: YearMonth,
): String {
    if (trajectory.isEmpty()) return "${metric.label} por mês. Sem dados."
    val months = trajectory.joinToString("; ") { summary ->
        val month = YearMonth.from(summary.period.start)
        val marker = when {
            month == monthA && month == monthB -> " (períodos A e B)"
            month == monthA -> " (período A)"
            month == monthB -> " (período B)"
            else -> ""
        }
        "${PeriodComparisonFormat.monthLabel(month)}$marker: ${metric.monthValueText(summary)}"
    }
    return "${metric.label} por mês, em ${metric.axisUnitLabel()}. $months."
}

internal fun economySeries(trajectory: List<PeriodSummary>, modality: ComparisonModality): List<Double?> =
    trajectory.map { summary ->
        val modalitySummary = when (modality) {
            ComparisonModality.OUTDOOR -> summary.outdoor
            ComparisonModality.TREADMILL -> summary.treadmill
        }
        // Below the comparable floor the month stays a gap in the line.
        modalitySummary.efficiencyMetersPerBeat
            ?.takeIf { modalitySummary.hasComparableEfficiencySample }
    }

internal fun economyChartDescription(trajectory: List<PeriodSummary>, monthA: YearMonth, monthB: YearMonth): String {
    if (trajectory.isEmpty()) return "Economia por mês. Sem dados."
    val months = trajectory.joinToString("; ") { summary ->
        val month = YearMonth.from(summary.period.start)
        val marker = when {
            month == monthA && month == monthB -> " (períodos A e B)"
            month == monthA -> " (período A)"
            month == monthB -> " (período B)"
            else -> ""
        }
        val outdoor = economyValueText(summary, ComparisonModality.OUTDOOR)
        val treadmill = economyValueText(summary, ComparisonModality.TREADMILL)
        "${PeriodComparisonFormat.monthLabel(month)}$marker: rua $outdoor; esteira $treadmill"
    }
    return "Economia em metros por batimento por mês. $months."
}

internal fun List<PeriodSummary>.hasEconomyData(): Boolean = any {
    it.outdoor.efficiencyMetersPerBeat != null || it.treadmill.efficiencyMetersPerBeat != null
}

private fun economyValueText(summary: PeriodSummary, modality: ComparisonModality): String {
    val modalitySummary = when (modality) {
        ComparisonModality.OUTDOOR -> summary.outdoor
        ComparisonModality.TREADMILL -> summary.treadmill
    }
    val value = modalitySummary.efficiencyMetersPerBeat ?: return "sem dado"
    val formatted = PeriodComparisonFormat.formatEfficiency(value)
    val runs = modalitySummary.efficiencyRuns
    val noun = if (runs == 1) "corrida" else "corridas"
    val sample = if (modalitySummary.hasComparableEfficiencySample) "" else "; ponto omitido por amostra pequena"
    return "$formatted em $runs $noun$sample"
}

private fun String.readableDash(): String = if (this == "—") "sem dado" else this
