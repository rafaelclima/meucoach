package com.meucoach.app.ui.trends

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.meucoach.app.ui.common.readinessLabel
import com.meucoach.core.designsystem.component.McBarChart
import com.meucoach.core.designsystem.component.McCard
import com.meucoach.core.designsystem.component.McDivider
import com.meucoach.core.designsystem.component.McPill
import com.meucoach.core.designsystem.theme.McTextStyles
import com.meucoach.core.designsystem.theme.McTheme
import com.meucoach.core.domain.readiness.ReadinessHistoryDay
import com.meucoach.core.model.ReadinessLevel

@Composable
internal fun ReadinessHistoryCard(days: List<ReadinessHistoryDay>) {
    val colors = McTheme.colors
    McCard {
        McBarChart(
            values = days.map { it.score.toDouble() },
            labels = days.map { it.date.format(DAY_FORMAT) },
            pointColors = days.map { day ->
                when (day.level) {
                    ReadinessLevel.GREEN -> colors.success.copy(alpha = 0.88f)
                    ReadinessLevel.AMBER -> colors.warning.copy(alpha = 0.88f)
                    ReadinessLevel.RED -> colors.danger.copy(alpha = 0.88f)
                }
            },
            highlightIndex = days.lastIndex,
            ySuffix = "",
            yDecimals = 0,
            yStep = 25.0,
            minY = 0.0,
            maxY = 100.0,
            labelSpacing = if (days.size > 7) 3 else 2,
            height = 128.dp,
            contentDescription = "Prontidão dos últimos ${days.size} dias",
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "Quanto mais alto, mais pronto para treinar. A cor reforça o nível; o texto explica.",
            style = McTextStyles.caption,
            color = colors.textTertiary,
        )
        McDivider(modifier = Modifier.padding(vertical = 10.dp))
        days.forEachIndexed { index, day ->
            if (index > 0) {
                McDivider(modifier = Modifier.padding(vertical = 8.dp))
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = day.date.format(DAY_FORMAT),
                    style = McTextStyles.caption,
                    color = colors.textTertiary,
                    modifier = Modifier.width(52.dp),
                )
                Text(
                    text = day.score.toString(),
                    style = McTextStyles.metricSmall,
                    color = colors.textPrimary,
                    modifier = Modifier.weight(1f),
                )
                McPill(
                    text = readinessLabel(day.level),
                    containerColor = when (day.level) {
                        ReadinessLevel.GREEN -> colors.success.copy(alpha = 0.12f)
                        ReadinessLevel.AMBER -> colors.warning.copy(alpha = 0.12f)
                        ReadinessLevel.RED -> colors.danger.copy(alpha = 0.12f)
                    },
                    contentColor = when (day.level) {
                        ReadinessLevel.GREEN -> colors.success
                        ReadinessLevel.AMBER -> colors.warning
                        ReadinessLevel.RED -> colors.danger
                    },
                )
            }
        }
    }
}
