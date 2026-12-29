package com.meucoach.app.ui.trends

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.meucoach.app.ui.common.formatDuration
import com.meucoach.core.designsystem.component.McCard
import com.meucoach.core.designsystem.component.McConfidenceBadge
import com.meucoach.core.designsystem.component.McDivider
import com.meucoach.core.designsystem.theme.McTextStyles
import com.meucoach.core.designsystem.theme.McTheme
import com.meucoach.core.domain.trends.IntensityDistribution
import com.meucoach.core.domain.trends.WeeklyIntensity

@Composable
internal fun IntensityCard(distribution: IntensityDistribution?, lthr: Int?) {
    val colors = McTheme.colors
    McCard {
        Row(verticalAlignment = Alignment.Top) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Tempo em zonas",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.textPrimary,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = lthr?.let { "FC no limite $it bpm · últimos ${distribution?.windowDays ?: 28} dias" }
                        ?: "Sem limite de esforço calibrado",
                    style = McTextStyles.caption,
                    color = colors.textSecondary,
                )
            }
            distribution?.let { McConfidenceBadge(confidence = it.confidence) }
        }
        Spacer(modifier = Modifier.height(14.dp))
        when {
            distribution != null -> IntensityDetails(distribution)

            lthr == null -> Text(
                text = "Como você distribuiu o tempo entre fácil, moderado e forte, pelas zonas de FC. " +
                    "Calibre seu limite de esforço no perfil para liberá-la.",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary,
            )

            else -> Text(
                text = "Nenhuma corrida com FC suficiente nos últimos 28 dias.",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary,
            )
        }
    }
}

@Composable
private fun IntensityDetails(distribution: IntensityDistribution) {
    val colors = McTheme.colors
    IntensityBar(
        easySec = distribution.easySec,
        moderateSec = distribution.moderateSec,
        hardSec = distribution.hardSec,
        modifier = Modifier
            .fillMaxWidth()
            .height(12.dp)
            .semantics {
                contentDescription = String.format(
                    PT_BR,
                    "Distribuição por tempo: %.0f%% fácil, %.0f%% moderado e %.0f%% forte",
                    distribution.easyPercent(),
                    distribution.moderatePercent(),
                    distribution.hardPercent(),
                )
            },
    )
    Spacer(modifier = Modifier.height(12.dp))
    IntensityLegendRow(
        color = colors.zone2,
        label = "Fácil · Z1–Z2",
        seconds = distribution.easySec,
        percent = distribution.easyPercent(),
    )
    IntensityLegendRow(
        color = colors.zone3,
        label = "Moderado · Z3",
        seconds = distribution.moderateSec,
        percent = distribution.moderatePercent(),
    )
    IntensityLegendRow(
        color = colors.zone4,
        label = "Forte · Z4–Z5",
        seconds = distribution.hardSec,
        percent = distribution.hardPercent(),
    )
    Spacer(modifier = Modifier.height(12.dp))
    Text(
        text = if (distribution.meetsEasyTarget) {
            "80% ou mais do tempo em Z1–Z2."
        } else {
            "Menos de 80% do tempo em Z1–Z2."
        } + " O ideal é passar cerca de 80% do tempo em ritmo fácil.",
        style = McTextStyles.caption,
        color = colors.textTertiary,
    )
    if (distribution.weeks.size > 1) {
        McDivider(modifier = Modifier.padding(vertical = 10.dp))
        Text(
            text = "Por semana",
            style = McTextStyles.caption,
            color = colors.textTertiary,
        )
        distribution.weeks.forEach { week ->
            WeeklyIntensityRow(week)
        }
    }
}

@Composable
private fun WeeklyIntensityRow(week: WeeklyIntensity) {
    val colors = McTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = week.weekStart.format(DAY_FORMAT),
            style = McTextStyles.caption,
            color = colors.textTertiary,
            modifier = Modifier.width(52.dp),
        )
        IntensityBar(
            easySec = week.easySec,
            moderateSec = week.moderateSec,
            hardSec = week.hardSec,
            modifier = Modifier
                .weight(1f)
                .height(8.dp),
        )
        Text(
            text = String.format(PT_BR, "%.0f%% fácil", week.easyPercent()),
            style = McTextStyles.caption,
            color = colors.textSecondary,
            textAlign = TextAlign.End,
            modifier = Modifier.width(76.dp),
        )
    }
}

@Composable
private fun IntensityLegendRow(color: Color, label: String, seconds: Int, percent: Double) {
    val colors = McTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Spacer(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.titleSmall,
            color = colors.textPrimary,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = formatDuration(seconds),
            style = MaterialTheme.typography.bodyMedium,
            color = colors.textSecondary,
        )
        Text(
            text = String.format(PT_BR, "%.0f%%", percent),
            style = McTextStyles.caption,
            color = colors.textTertiary,
            textAlign = TextAlign.End,
            modifier = Modifier.width(48.dp),
        )
    }
}

@Composable
internal fun IntensityBar(easySec: Int, moderateSec: Int, hardSec: Int, modifier: Modifier = Modifier) {
    val colors = McTheme.colors
    Row(modifier = modifier.clip(RoundedCornerShape(6.dp))) {
        if (easySec > 0) {
            Box(
                modifier = Modifier
                    .weight(easySec.toFloat())
                    .fillMaxHeight()
                    .background(colors.zone2),
            )
        }
        if (moderateSec > 0) {
            Box(
                modifier = Modifier
                    .weight(moderateSec.toFloat())
                    .fillMaxHeight()
                    .background(colors.zone3),
            )
        }
        if (hardSec > 0) {
            Box(
                modifier = Modifier
                    .weight(hardSec.toFloat())
                    .fillMaxHeight()
                    .background(colors.zone4),
            )
        }
    }
}
