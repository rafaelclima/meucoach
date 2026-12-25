package com.meucoach.app.ui.trends

import com.meucoach.core.domain.trends.PeriodSummary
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
    ComparisonChartMetric.HEART_RATE -> summary.heartRate.averageBpm?.toDouble()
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

    ComparisonChartMetric.HEART_RATE -> summary.heartRate.averageBpm?.let { "$it bpm" } ?: "sem dado"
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
        when (modality) {
            ComparisonModality.OUTDOOR -> summary.outdoor.efficiencyMetersPerBeat
            ComparisonModality.TREADMILL -> summary.treadmill.efficiencyMetersPerBeat
        }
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
        val outdoor = PeriodComparisonFormat.formatEfficiency(
            summary.outdoor.efficiencyMetersPerBeat,
        ).readableDash()
        val treadmill = PeriodComparisonFormat.formatEfficiency(
            summary.treadmill.efficiencyMetersPerBeat,
        ).readableDash()
        "${PeriodComparisonFormat.monthLabel(month)}$marker: rua $outdoor; esteira $treadmill"
    }
    return "Economia em metros por batimento por mês. $months."
}

internal fun List<PeriodSummary>.hasEconomyData(): Boolean = any {
    it.outdoor.efficiencyMetersPerBeat != null || it.treadmill.efficiencyMetersPerBeat != null
}

private fun String.readableDash(): String = if (this == "—") "sem dado" else this
