package com.meucoach.app.ui.trends

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.meucoach.core.designsystem.component.McBarChart
import com.meucoach.core.designsystem.component.McCard
import com.meucoach.core.designsystem.component.McDivider
import com.meucoach.core.designsystem.component.McStat
import com.meucoach.core.designsystem.theme.McTextStyles
import com.meucoach.core.designsystem.theme.McTheme
import com.meucoach.core.domain.prescription.PlanCompletion
import com.meucoach.core.domain.trends.WeeklyVolume

@Composable
internal fun PeriodFilter(period: TrendsPeriod, onSelect: (TrendsPeriod) -> Unit) {
    val colors = McTheme.colors
    Column {
        Text(
            text = "Período",
            style = McTextStyles.caption,
            color = colors.textTertiary,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TrendsPeriod.entries.forEach { option ->
                FilterChip(
                    selected = option == period,
                    onClick = { onSelect(option) },
                    label = { Text(text = option.label) },
                    shape = RoundedCornerShape(10.dp),
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = colors.surfaceInset,
                        labelColor = colors.textSecondary,
                        selectedContainerColor = colors.accentSoft,
                        selectedLabelColor = colors.accentText,
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = option == period,
                        borderColor = colors.borderSubtle,
                        selectedBorderColor = colors.accent.copy(alpha = 0.5f),
                    ),
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "Muda o período de volume, hábito e economia. " +
                "Carga e equilíbrio têm janelas próprias.",
            style = McTextStyles.caption,
            color = colors.textTertiary,
        )
    }
}

@Composable
internal fun WeeklyVolumeCard(weeks: List<WeeklyVolume>) {
    val colors = McTheme.colors
    val summary = TrendsPresentation.volumeSummary(weeks)
    McCard {
        Row(verticalAlignment = Alignment.Top) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Distância por semana",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.textPrimary,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Cada barra é uma semana; a última é a semana atual.",
                    style = McTextStyles.caption,
                    color = colors.textSecondary,
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = summary.totalText,
                    style = McTextStyles.metricSmall,
                    color = colors.textPrimary,
                )
                Text(
                    text = summary.totalCaption,
                    style = McTextStyles.caption,
                    color = colors.textTertiary,
                )
            }
        }
        Spacer(modifier = Modifier.height(16.dp))
        McBarChart(
            values = weeks.map { it.kilometers },
            labels = weeks.map { it.weekStart.format(DAY_FORMAT) },
            highlightIndex = weeks.lastIndex,
            ySuffix = " km",
            yDecimals = 0,
            yStep = summary.yStep,
            labelSpacing = summary.labelSpacing,
            height = 156.dp,
            contentDescription = "Volume semanal em quilômetros",
        )
        Spacer(modifier = Modifier.height(12.dp))
        McDivider()
        Spacer(modifier = Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            McStat(
                label = "Média",
                hint = summary.averageHint,
                value = summary.averageText,
                modifier = Modifier.weight(1f),
            )
            McStat(
                label = "Melhor",
                hint = summary.bestDateText,
                value = summary.bestValueText,
                modifier = Modifier.weight(1f),
            )
            McStat(
                label = "Corridas",
                hint = "no período",
                value = summary.totalRuns.toString(),
                modifier = Modifier.weight(1f),
            )
        }
        summary.coverageText?.let { coverage ->
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = coverage,
                style = McTextStyles.caption,
                color = colors.textTertiary,
                modifier = Modifier.testTag("volume-distance-coverage"),
            )
        }
    }
}

@Composable
internal fun PlanCompletionCard(completion: PlanCompletion) {
    val colors = McTheme.colors
    val presentation = TrendsPresentation.planCompletion(completion)
    McCard {
        Row(verticalAlignment = Alignment.Top) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Sessões concluídas",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.textPrimary,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Sessões passadas marcadas como concluídas.",
                    style = McTextStyles.caption,
                    color = colors.textSecondary,
                )
            }
            completion.completionRatio?.let { ratio ->
                Text(
                    text = String.format(PT_BR, "%.0f%%", ratio * 100),
                    style = McTextStyles.metricSmall,
                    color = colors.textPrimary,
                )
            }
        }
        Spacer(modifier = Modifier.height(14.dp))
        McBarChart(
            values = presentation.chartValues,
            labels = completion.weeks.map { it.weekStart.format(DAY_FORMAT) },
            highlightIndex = completion.weeks.lastIndex,
            ySuffix = "%",
            yDecimals = 0,
            yStep = 25.0,
            minY = 0.0,
            maxY = 100.0,
            labelSpacing = if (completion.weeks.size > 6) 2 else 1,
            height = 132.dp,
            contentDescription = "Conclusão do plano nas últimas " +
                "${completion.windowWeeks} semanas: ${completion.done} de " +
                "${completion.planned} sessões concluídas, ${completion.verified} confirmadas por corrida, " +
                "e ${completion.skipped} puladas",
        )
        Spacer(modifier = Modifier.height(10.dp))
        presentation.zeroWeeksText?.let { zeroWeeks ->
            Text(
                text = zeroWeeks,
                style = McTextStyles.caption,
                color = colors.textSecondary,
                modifier = Modifier.testTag("plan-zero-weeks"),
            )
            Spacer(modifier = Modifier.height(4.dp))
        }
        val skipped = when (completion.skipped) {
            0 -> ""
            1 -> " · 1 pulada"
            else -> " · ${completion.skipped} puladas"
        }
        Text(
            text = "${completion.done} de ${completion.planned} sessões concluídas$skipped",
            style = McTextStyles.caption,
            color = colors.textSecondary,
        )
        val verified = "${completion.verified} confirmadas por corrida"
        val manual = if (completion.manual > 0) " · ${completion.manual} sem registro" else ""
        val legacy = if (completion.legacy > 0) " · ${completion.legacy} não verificadas" else ""
        Text(
            text = "$verified$manual$legacy",
            style = McTextStyles.caption,
            color = colors.textTertiary,
        )
        if (completion.legacy > 0) {
            Text(
                text = "Conclusões antigas não têm comprovação e não contam para aumentar o volume.",
                style = McTextStyles.caption,
                color = colors.textTertiary,
            )
        }
        Text(
            text = "Semanas sem plano ficam vazias; a semana atual conta só até hoje.",
            style = McTextStyles.caption,
            color = colors.textTertiary,
        )
    }
}
