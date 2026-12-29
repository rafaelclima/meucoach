package com.meucoach.app.ui.trends

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.meucoach.core.designsystem.component.McCard
import com.meucoach.core.designsystem.component.McChartSeries
import com.meucoach.core.designsystem.component.McDivider
import com.meucoach.core.designsystem.component.McLineChart
import com.meucoach.core.designsystem.component.McStat
import com.meucoach.core.designsystem.theme.McTextStyles
import com.meucoach.core.designsystem.theme.McTheme
import com.meucoach.core.domain.trends.PaceHeartRatePoint

@Composable
internal fun PaceHeartRateCard(points: List<PaceHeartRatePoint>) {
    val colors = McTheme.colors
    val groups = TrendsPresentation.economyGroups(points)
    McCard {
        Text(
            text = "Metros por batimento",
            style = MaterialTheme.typography.titleMedium,
            color = colors.textPrimary,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "Quanto você corre por batimento cardíaco. Se sobe com o mesmo esforço, " +
                "você está mais econômico. Compare sob condições semelhantes.",
            style = McTextStyles.caption,
            color = colors.textSecondary,
        )
        groups.forEachIndexed { index, group ->
            if (index > 0) {
                McDivider(modifier = Modifier.padding(vertical = 12.dp))
            } else {
                Spacer(modifier = Modifier.height(14.dp))
            }
            PaceHeartRateGroup(group)
        }
    }
}

@Composable
private fun PaceHeartRateGroup(group: EconomyGroup) {
    val colors = McTheme.colors
    val chart = group.chart
    if (chart == null) {
        Text(
            text = group.title,
            style = MaterialTheme.typography.titleSmall,
            color = colors.textPrimary,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = group.shortMessage.orEmpty(),
            style = MaterialTheme.typography.bodyMedium,
            color = colors.textSecondary,
        )
        return
    }
    Row(verticalAlignment = Alignment.Top) {
        Text(
            text = group.title,
            style = MaterialTheme.typography.titleSmall,
            color = colors.textPrimary,
            modifier = Modifier.weight(1f),
        )
        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = chart.latestText,
                style = McTextStyles.metricSmall,
                color = colors.textPrimary,
            )
            Text(
                text = "m/batimento",
                style = McTextStyles.caption,
                color = colors.textTertiary,
            )
        }
    }
    Spacer(modifier = Modifier.height(14.dp))
    McLineChart(
        series = listOf(
            McChartSeries(
                label = "Metros por batimento",
                values = group.points.map { it.efficiencyMetersPerBeat },
                color = colors.accent,
                area = true,
                showPoints = true,
            ),
        ),
        xLabels = group.points.map { it.date.format(DAY_FORMAT) },
        ySuffix = " m/b",
        yDecimals = 2,
        yStep = 0.05,
        minY = chart.axisMin,
        maxY = chart.axisMax,
        labelSpacing = chart.labelSpacing,
        height = 168.dp,
        showLegend = false,
        contentDescription = chart.contentDescription(group.points.size, group.place),
    )
    Spacer(modifier = Modifier.height(8.dp))
    Text(
        text = chart.scaleText,
        style = McTextStyles.caption,
        color = colors.textTertiary,
    )
    Spacer(modifier = Modifier.height(10.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        McStat(
            label = "Média",
            hint = "m/batimento",
            value = chart.averageText,
            modifier = Modifier.weight(1f),
        )
        McStat(
            label = "Última",
            hint = "m/batimento",
            value = chart.latestText,
            modifier = Modifier.weight(1f),
        )
        McStat(
            label = "Variação",
            hint = "1ª → última",
            value = chart.changeText,
            modifier = Modifier.weight(1f),
        )
    }
    McDivider(modifier = Modifier.padding(vertical = 10.dp))
    Text(
        text = "Últimas corridas",
        style = McTextStyles.caption,
        color = colors.textTertiary,
    )
    chart.recentPoints.forEachIndexed { index, point ->
        if (index > 0) {
            McDivider(modifier = Modifier.padding(vertical = 6.dp))
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = point.date.format(DAY_FORMAT),
                style = McTextStyles.caption,
                color = colors.textTertiary,
                modifier = Modifier.width(52.dp),
            )
            Text(
                text = "${point.pace.format()} /km",
                style = MaterialTheme.typography.titleSmall,
                color = colors.textPrimary,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = "${point.heartRate} bpm",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary,
            )
        }
    }
}
