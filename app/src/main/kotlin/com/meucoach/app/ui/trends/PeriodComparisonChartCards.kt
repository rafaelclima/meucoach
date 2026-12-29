package com.meucoach.app.ui.trends

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.meucoach.core.designsystem.component.McBarChart
import com.meucoach.core.designsystem.component.McCard
import com.meucoach.core.designsystem.component.McChartSeries
import com.meucoach.core.designsystem.component.McDivider
import com.meucoach.core.designsystem.component.McLineChart
import com.meucoach.core.designsystem.theme.McTextStyles
import com.meucoach.core.designsystem.theme.McTheme
import com.meucoach.core.domain.trends.PeriodSummary
import java.time.YearMonth
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.floor

private val COMPARISON_PT_BR = Locale.forLanguageTag("pt-BR")

/**
 * Monthly trajectory with the two chosen months highlighted. One metric per
 * view: the chips change the question, never mix scales on the same axis.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun EvolutionChartCard(
    trajectory: List<PeriodSummary>,
    monthA: YearMonth,
    monthB: YearMonth,
    selectedMetric: ComparisonChartMetric,
    onMetricSelected: (ComparisonChartMetric) -> Unit,
    modifier: Modifier = Modifier,
    outsideMonth: YearMonth? = null,
) {
    val colors = McTheme.colors
    val months = trajectory.map { YearMonth.from(it.period.start) }
    val values = trajectory.map { selectedMetric.value(it) }
    val includeYear = months.firstOrNull()?.year != months.lastOrNull()?.year
    val labels = months.map { PeriodComparisonFormat.shortMonth(it, includeYear) }
    val highlightA = periodHighlightA(colors)
    val highlightB = periodHighlightB(colors)
    val pointColors = months.map { month ->
        when {
            month == monthA && month == monthB -> highlightB
            month == monthA -> highlightA
            month == monthB -> highlightB
            else -> colors.borderStrong
        }
    }
    val numeric = values.filterNotNull()
    val axis = when {
        selectedMetric == ComparisonChartMetric.HEART_RATE && numeric.isNotEmpty() -> {
            val min = floor((numeric.min() - 10.0) / 10.0).toInt() * 10
            val max = ceil((numeric.max() + 10.0) / 10.0).toInt() * 10
            val minAxis = min.coerceAtLeast(0).toDouble()
            val maxAxis = maxOf(max, minAxis.toInt() + 20).toDouble()
            ChartAxis(minAxis, maxAxis, showNote = minAxis > 0.0)
        }

        else -> ChartAxis(0.0, null, showNote = false)
    }
    val includeYearAB = monthA.year != monthB.year
    val rangeTitle = if (monthA == monthB) {
        PeriodComparisonFormat.shortMonth(monthA, includeYear = true)
    } else {
        "${PeriodComparisonFormat.shortMonth(monthA, includeYearAB)} → " +
            PeriodComparisonFormat.shortMonth(monthB, includeYearAB)
    }

    McCard(modifier = modifier.testTag("compare-evolution-card")) {
        Text(
            text = "EVOLUÇÃO MENSAL",
            style = McTextStyles.overline,
            color = colors.textTertiary,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = rangeTitle,
            style = MaterialTheme.typography.titleMedium,
            color = colors.textPrimary,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = buildString {
                append("Uma métrica por vez. ")
                append(
                    if (selectedMetric == ComparisonChartMetric.HEART_RATE) {
                        "Pontos de meses com menos de 3 corridas com FC são omitidos."
                    } else {
                        "Meses sem dado ficam vazios."
                    },
                )
                outsideMonth?.let {
                    append(" ${PeriodComparisonFormat.monthName(it)} ficou fora desta janela de até 24 meses.")
                }
            },
            style = McTextStyles.caption,
            color = colors.textSecondary,
        )
        Spacer(modifier = Modifier.height(12.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            ComparisonChartMetric.entries.forEach { metric ->
                ComparisonChoiceChip(
                    label = metric.label,
                    selected = metric == selectedMetric,
                    onClick = { onMetricSelected(metric) },
                    modifier = Modifier.testTag("compare-chart-metric-${metric.name.lowercase(Locale.US)}"),
                )
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
        if (months.isNotEmpty() && selectedMetric != ComparisonChartMetric.HEART_RATE) {
            ChartLegend(months = months, monthA = monthA, monthB = monthB)
            Spacer(modifier = Modifier.height(8.dp))
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("compare-evolution-chart"),
        ) {
            if (selectedMetric == ComparisonChartMetric.HEART_RATE) {
                // FC is an interval scale: dots on a declared axis, never truncated bars.
                McLineChart(
                    series = listOf(
                        McChartSeries(
                            label = selectedMetric.label,
                            values = values,
                            color = colors.blue,
                            showPoints = true,
                            legend = false,
                        ),
                    ),
                    xLabels = labels,
                    ySuffix = selectedMetric.ySuffix,
                    yDecimals = selectedMetric.yDecimals,
                    minY = axis.min,
                    maxY = axis.max,
                    labelSpacing = labelSpacing(months.size),
                    height = 176.dp,
                    showLegend = false,
                    contentDescription = chartContentDescription(
                        metric = selectedMetric,
                        trajectory = trajectory,
                        monthA = monthA,
                        monthB = monthB,
                    ),
                    emptyLabel = if (trajectory.any { it.heartRate.averageBpm != null }) {
                        "Sem meses com pelo menos 3 corridas com FC para desenhar o gráfico."
                    } else {
                        selectedMetric.emptyLabel()
                    },
                )
            } else {
                McBarChart(
                    values = values,
                    labels = labels,
                    pointColors = pointColors,
                    ySuffix = selectedMetric.ySuffix,
                    yDecimals = selectedMetric.yDecimals,
                    minY = axis.min,
                    maxY = axis.max,
                    labelSpacing = labelSpacing(months.size),
                    height = 176.dp,
                    contentDescription = chartContentDescription(
                        metric = selectedMetric,
                        trajectory = trajectory,
                        monthA = monthA,
                        monthB = monthB,
                    ),
                    emptyLabel = selectedMetric.emptyLabel(),
                )
            }
        }
        if (axis.showNote) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Eixo de FC começa em ${axis.min.toInt()} bpm para destacar diferenças; " +
                    "os valores completos estão na descrição do gráfico.",
                style = McTextStyles.caption,
                color = colors.textTertiary,
                modifier = Modifier.testTag("compare-chart-axis-note"),
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = if (selectedMetric == ComparisonChartMetric.HEART_RATE) {
                "Meses sem FC comparável ficam sem ponto."
            } else {
                "Meses sem corrida registrada ficam sem barra."
            },
            style = McTextStyles.caption,
            color = colors.textTertiary,
        )
    }
}

/**
 * Monthly meters-per-beat series split by modality. Values are a running
 * economy proxy, never a direct measurement or a verdict; gaps stay gaps.
 */
@Composable
internal fun EconomyTrendCard(
    trajectory: List<PeriodSummary>,
    monthA: YearMonth,
    monthB: YearMonth,
    modifier: Modifier = Modifier,
    outsideMonth: YearMonth? = null,
) {
    val colors = McTheme.colors
    val months = trajectory.map { YearMonth.from(it.period.start) }
    val includeYear = months.firstOrNull()?.year != months.lastOrNull()?.year
    val labels = months.map { PeriodComparisonFormat.shortMonth(it, includeYear) }
    // Modality owns its own colours here; lavanda/lima stay reserved for periods A/B.
    val outdoorSeries = economySeries(trajectory, ComparisonModality.OUTDOOR)
    val treadmillSeries = economySeries(trajectory, ComparisonModality.TREADMILL)
    val series = buildList {
        if (outdoorSeries.any { it != null }) {
            add(
                McChartSeries(
                    label = "Rua",
                    values = outdoorSeries,
                    color = colors.blue,
                    showPoints = true,
                ),
            )
        }
        if (treadmillSeries.any { it != null }) {
            add(
                McChartSeries(
                    label = "Esteira",
                    values = treadmillSeries,
                    color = colors.cyan,
                    showPoints = true,
                ),
            )
        }
    }
    val allValues = series.flatMap { item -> item.values.filterNotNull() }
    val axisMin = allValues.minOrNull()?.minus(0.05)?.coerceAtLeast(0.0)
    val axisMax = allValues.maxOrNull()?.plus(0.05)

    McCard(modifier = modifier.testTag("compare-economy-card")) {
        Text(
            text = "ECONOMIA",
            style = McTextStyles.overline,
            color = colors.textTertiary,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "Metros por batimento",
            style = MaterialTheme.typography.titleMedium,
            color = colors.textPrimary,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "Pace e FC médios por corrida, separados entre rua e esteira. " +
                "É um proxy: compare condições parecidas.",
            style = McTextStyles.caption,
            color = colors.textSecondary,
        )
        Spacer(modifier = Modifier.height(12.dp))
        if (series.isEmpty()) {
            Text(
                text = if (trajectory.hasEconomyData()) {
                    "Sem meses com pelo menos 3 corridas com pace e FC para desenhar a economia."
                } else {
                    "Sem corridas com pace e FC nos meses do gráfico."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary,
                modifier = Modifier.testTag("compare-economy-empty"),
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("compare-economy-chart"),
            ) {
                McLineChart(
                    series = series,
                    xLabels = labels,
                    ySuffix = " m/b",
                    yDecimals = 2,
                    minY = axisMin,
                    maxY = axisMax,
                    labelSpacing = labelSpacing(months.size),
                    height = 184.dp,
                    showLegend = true,
                    contentDescription = economyChartDescription(trajectory, monthA, monthB),
                    emptyLabel = "Sem corridas com pace e FC nesses meses.",
                )
            }
            if (axisMin != null && axisMax != null) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = String.format(
                        COMPARISON_PT_BR,
                        "Escala ampliada (%.2f a %.2f m/batimento) para destacar diferenças pequenas; " +
                            "não é uma nota de condicionamento.",
                        axisMin,
                        axisMax,
                    ),
                    style = McTextStyles.caption,
                    color = colors.textTertiary,
                    modifier = Modifier.testTag("compare-economy-axis-note"),
                )
            }
        }
        outsideMonth?.let { outside ->
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "${PeriodComparisonFormat.monthName(outside)} ficou fora da janela de até 24 meses " +
                    "deste gráfico.",
                style = McTextStyles.caption,
                color = colors.textTertiary,
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "Meses com menos de 3 corridas com pace e FC ficam sem ponto; " +
                "a diferença nos cartões segue o mesmo piso.",
            style = McTextStyles.caption,
            color = colors.textTertiary,
        )
    }
}

@Composable
private fun ChartLegend(months: List<YearMonth>, monthA: YearMonth, monthB: YearMonth) {
    val colors = McTheme.colors
    val hasA = monthA in months
    val hasB = monthB in months
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("compare-chart-legend"),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (hasA && hasB && monthA == monthB) {
            LegendItem(
                color = periodHighlightB(colors),
                label = "A e B · ${PeriodComparisonFormat.shortMonth(monthA)}",
            )
        } else {
            if (hasA) {
                LegendItem(
                    color = periodHighlightA(colors),
                    label = "A · ${PeriodComparisonFormat.shortMonth(monthA)}",
                )
            }
            if (hasB) {
                LegendItem(
                    color = periodHighlightB(colors),
                    label = "B · ${PeriodComparisonFormat.shortMonth(monthB)}",
                )
            }
        }
    }
}

@Composable
private fun LegendItem(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        PeriodDot(color = color)
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            style = McTextStyles.caption,
            color = McTheme.colors.textSecondary,
        )
    }
}

private data class ChartAxis(val min: Double, val max: Double?, val showNote: Boolean)

private fun labelSpacing(count: Int): Int = when {
    count > 12 -> 4
    count > 6 -> 2
    else -> 1
}
