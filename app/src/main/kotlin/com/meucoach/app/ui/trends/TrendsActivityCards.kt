package com.meucoach.app.ui.trends

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.meucoach.app.ui.common.formatDuration
import com.meucoach.core.designsystem.component.McCard
import com.meucoach.core.designsystem.component.McCardVariant
import com.meucoach.core.designsystem.component.McDivider
import com.meucoach.core.designsystem.component.McStat
import com.meucoach.core.designsystem.theme.McTextStyles
import com.meucoach.core.designsystem.theme.McTheme
import com.meucoach.core.domain.trends.ActivityTrends
import com.meucoach.core.domain.trends.ConsistencyDay
import com.meucoach.core.domain.trends.PersonalRecords
import java.time.DayOfWeek
import java.time.temporal.TemporalAdjusters

@Composable
internal fun ConsistencyCard(trends: ActivityTrends) {
    val consistency = trends.consistency
    val colors = McTheme.colors
    val presentation = TrendsPresentation.consistency(trends)
    McCard(variant = McCardVariant.INSET) {
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            McStat(
                label = "Dias ativos",
                value = consistency.activeDays.toString(),
                modifier = Modifier.weight(1f),
            )
            McStat(
                label = "Corridas",
                value = consistency.runs.toString(),
                modifier = Modifier.weight(1f),
            )
            McStat(
                label = "Última",
                value = consistency.daysSinceLastRun?.let { "há $it d" } ?: "—",
                modifier = Modifier.weight(1f),
            )
        }
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = presentation.summary,
            style = McTextStyles.caption,
            color = colors.textSecondary,
        )
        presentation.coverageText?.let { coverage ->
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = coverage,
                style = McTextStyles.caption,
                color = colors.textTertiary,
                modifier = Modifier.testTag("consistency-distance-coverage"),
            )
        }
        if (trends.heatmap.isNotEmpty()) {
            McDivider(modifier = Modifier.padding(vertical = 10.dp))
            ConsistencyHeatmap(trends.heatmap)
        }
    }
}

@Composable
private fun ConsistencyHeatmap(days: List<ConsistencyDay>) {
    val colors = McTheme.colors
    val anchor = days.first().date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    val columns = ((days.last().date.toEpochDay() - anchor.toEpochDay()) / 7).toInt() + 1
    val maxKm = days.maxOf { it.kilometers }.coerceAtLeast(1.0)
    val activeDays = days.count { it.runs > 0 }
    Column {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "Dias que você correu",
                style = McTextStyles.caption,
                color = colors.textTertiary,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = "$activeDays dias ativos",
                style = McTextStyles.caption,
                color = colors.textSecondary,
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(104.dp)
                .semantics {
                    contentDescription = "Mapa de consistência de ${days.size} dias: " +
                        "$activeDays dias ativos"
                },
        ) {
            val gap = 3.dp.toPx()
            val cell = minOf(
                (size.width - gap * (columns - 1)) / columns,
                (size.height - gap * 6) / 7f,
            )
            val gridWidth = columns * cell + gap * (columns - 1)
            val gridHeight = 7 * cell + gap * 6
            val originX = (size.width - gridWidth) / 2f
            val originY = (size.height - gridHeight) / 2f
            days.forEach { day ->
                val dayMonday = day.date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                val column = ((dayMonday.toEpochDay() - anchor.toEpochDay()) / 7).toInt()
                val row = day.date.dayOfWeek.value - 1
                val fraction = (day.kilometers / maxKm).coerceIn(0.0, 1.0)
                val color = if (day.runs == 0) {
                    colors.borderSubtle.copy(alpha = 0.42f)
                } else {
                    colors.accent.copy(alpha = (0.25 + 0.65 * fraction).toFloat())
                }
                drawRoundRect(
                    color = color,
                    topLeft = Offset(
                        originX + column * (cell + gap),
                        originY + row * (cell + gap),
                    ),
                    size = Size(cell, cell),
                    cornerRadius = CornerRadius(cell * 0.2f),
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(text = "Menos", style = McTextStyles.caption, color = colors.textTertiary)
            Spacer(modifier = Modifier.width(6.dp))
            listOf(0.25f, 0.55f, 0.9f).forEach { alpha ->
                Box(
                    modifier = Modifier
                        .padding(end = 4.dp)
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(colors.accent.copy(alpha = alpha)),
                )
            }
            Spacer(modifier = Modifier.width(2.dp))
            Text(text = "Mais", style = McTextStyles.caption, color = colors.textTertiary)
        }
    }
}

@Composable
internal fun PersonalRecordsCard(records: PersonalRecords) {
    val colors = McTheme.colors
    McCard {
        Text(
            text = "Considera todo o histórico, não só o período escolhido. Não é uma meta.",
            style = McTextStyles.caption,
            color = colors.textSecondary,
        )
        Spacer(modifier = Modifier.height(12.dp))
        records.longestDistanceKm?.let { km ->
            RecordRow(
                label = "Maior distância",
                value = String.format(PT_BR, "%.1f km", km),
                hint = records.longestDistanceDate?.format(DAY_FORMAT),
            )
        }
        records.outdoorBestPace?.let { pace ->
            McDivider(modifier = Modifier.padding(vertical = 8.dp))
            RecordRow(
                label = "Melhor ritmo na rua",
                value = "${pace.format()} /km",
                hint = records.outdoorBestPaceDistanceKm?.let { km ->
                    val date = records.outdoorBestPaceDate?.format(DAY_FORMAT)
                    listOfNotNull(String.format(PT_BR, "%.1f km", km), date).joinToString(" · ")
                },
            )
        }
        records.treadmillBestPace?.let { pace ->
            McDivider(modifier = Modifier.padding(vertical = 8.dp))
            RecordRow(
                label = "Melhor ritmo na esteira",
                value = "${pace.format()} /km",
                hint = records.treadmillBestPaceDistanceKm?.let { km ->
                    val date = records.treadmillBestPaceDate?.format(DAY_FORMAT)
                    listOfNotNull(String.format(PT_BR, "%.1f km", km), date).joinToString(" · ")
                },
            )
        }
        records.longestDurationSec?.let { seconds ->
            McDivider(modifier = Modifier.padding(vertical = 8.dp))
            RecordRow(
                label = "Mais tempo",
                value = formatDuration(seconds),
                hint = records.longestDurationDate?.format(DAY_FORMAT),
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = "O melhor ritmo considera corridas de pelo menos 3 km. Rua e esteira têm " +
                "marcas separadas; treinos sem modalidade declarada não entram nas de ritmo.",
            style = McTextStyles.caption,
            color = colors.textTertiary,
        )
    }
}

@Composable
private fun RecordRow(label: String, value: String, hint: String?) {
    val colors = McTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.textSecondary,
            modifier = Modifier.weight(1f),
        )
        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall,
                color = colors.textPrimary,
            )
            if (hint != null) {
                Text(
                    text = hint,
                    style = McTextStyles.caption,
                    color = colors.textTertiary,
                )
            }
        }
    }
}
