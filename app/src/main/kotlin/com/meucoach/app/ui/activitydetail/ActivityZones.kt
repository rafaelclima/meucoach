package com.meucoach.app.ui.activitydetail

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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.meucoach.app.ui.common.formatDuration
import com.meucoach.core.designsystem.component.McCard
import com.meucoach.core.designsystem.theme.McTextStyles
import com.meucoach.core.designsystem.theme.McTheme
import com.meucoach.core.domain.zones.HrZoneDistribution
import com.meucoach.core.domain.zones.HrZoneDuration
import com.meucoach.core.model.HeartRateZone
import java.util.Locale

@Composable
internal fun HrZonesCard(distribution: HrZoneDistribution, lthr: Int) {
    val colors = McTheme.colors
    val largeText = LocalDensity.current.fontScale >= 1.5f
    McCard(modifier = Modifier.testTag("activity-zones-card")) {
        Text(
            text = "Zonas de FC",
            style = MaterialTheme.typography.titleMedium,
            color = colors.textPrimary,
            modifier = Modifier.semantics { heading() },
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "Tempo em cada intensidade, a partir do seu limite de esforço ($lthr bpm).",
            style = McTextStyles.caption,
            color = colors.textSecondary,
        )
        if (distribution.totalSec < distribution.elapsedSec) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = zonesCoverageText(distribution),
                style = McTextStyles.caption,
                color = colors.textTertiary,
                modifier = Modifier.testTag("activity-zones-coverage"),
            )
        }
        Spacer(modifier = Modifier.height(14.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(12.dp)
                .clip(RoundedCornerShape(6.dp))
                .testTag("activity-zones-bar")
                .semantics {
                    contentDescription = zonesBarDescription(distribution)
                },
        ) {
            distribution.zones
                .filter { it.durationSec > 0 }
                .forEach { zone ->
                    Box(
                        modifier = Modifier
                            .weight(zone.durationSec.toFloat())
                            .fillMaxHeight()
                            .background(zoneColor(zone.zone)),
                    )
                }
        }
        Spacer(modifier = Modifier.height(14.dp))
        if (largeText) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("activity-zones-large-text"),
            ) {
                distribution.zones.forEach { zone ->
                    LargeZoneRow(zone = zone, distribution = distribution)
                }
            }
        } else {
            distribution.zones.forEach { zone ->
                ZoneRow(zone = zone, distribution = distribution)
            }
        }
    }
}

@Composable
private fun ZoneRow(zone: HrZoneDuration, distribution: HrZoneDistribution) {
    val colors = McTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .testTag("zone-row-${zone.zone.name}")
            .semantics(mergeDescendants = true) {},
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ZoneDot(zone.zone)
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = zoneLine(zone.zone),
            style = MaterialTheme.typography.titleSmall,
            color = colors.textPrimary,
            modifier = Modifier.weight(1f),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = formatDuration(zone.durationSec),
            style = MaterialTheme.typography.bodyMedium,
            color = colors.textSecondary,
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = percentLabel(distribution.percentOf(zone.zone)),
            style = McTextStyles.caption,
            color = colors.textTertiary,
            textAlign = TextAlign.End,
            modifier = Modifier.widthIn(min = 48.dp),
        )
    }
}

@Composable
private fun LargeZoneRow(zone: HrZoneDuration, distribution: HrZoneDistribution) {
    val colors = McTheme.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .testTag("zone-row-${zone.zone.name}")
            .semantics(mergeDescendants = true) {},
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ZoneDot(zone.zone)
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = zoneLine(zone.zone),
                style = MaterialTheme.typography.titleSmall,
                color = colors.textPrimary,
                modifier = Modifier.weight(1f),
            )
        }
        Spacer(modifier = Modifier.height(2.dp))
        Row(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = formatDuration(zone.durationSec),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = percentLabel(distribution.percentOf(zone.zone)),
                style = McTextStyles.caption,
                color = colors.textTertiary,
                textAlign = TextAlign.End,
            )
        }
    }
}

@Composable
private fun ZoneDot(zone: HeartRateZone) {
    Spacer(
        modifier = Modifier
            .size(8.dp)
            .clip(CircleShape)
            .background(zoneColor(zone)),
    )
}

internal fun zonesCoverageText(distribution: HrZoneDistribution): String {
    val percent = if (distribution.elapsedSec > 0) {
        distribution.totalSec * 100.0 / distribution.elapsedSec
    } else {
        0.0
    }
    return "Com FC em ${formatDuration(distribution.totalSec)} de " +
        "${formatDuration(distribution.elapsedSec)} (${String.format(PT_BR, "%.0f%%", percent)}). " +
        "Os percentuais usam só o tempo com FC."
}

internal fun zonesBarDescription(distribution: HrZoneDistribution): String {
    val parts = distribution.zones
        .filter { it.durationSec > 0 }
        .joinToString(", ") { zone ->
            "Z${zone.zone.number} ${percentLabel(distribution.percentOf(zone.zone))}"
        }
    return "Distribuição por zona: $parts."
}

internal fun zoneLabel(zone: HeartRateZone): String = when (zone) {
    HeartRateZone.Z1 -> "Recuperação"
    HeartRateZone.Z2 -> "Base"
    HeartRateZone.Z3 -> "Moderado"
    HeartRateZone.Z4 -> "Limiar"
    HeartRateZone.Z5 -> "VO2max"
}

private fun zoneLine(zone: HeartRateZone): String = "Z${zone.number} · ${zoneLabel(zone)}"

private fun percentLabel(percent: Double): String = String.format(PT_BR, "%.0f%%", percent)

@Composable
private fun zoneColor(zone: HeartRateZone): Color {
    val colors = McTheme.colors
    return when (zone) {
        HeartRateZone.Z1 -> colors.zone1
        HeartRateZone.Z2 -> colors.zone2
        HeartRateZone.Z3 -> colors.zone3
        HeartRateZone.Z4 -> colors.zone4
        HeartRateZone.Z5 -> colors.zone5
    }
}

private val PT_BR = Locale.forLanguageTag("pt-BR")
