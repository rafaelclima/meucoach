package com.meucoach.app.ui.today

// Card de prontidão da tela Hoje, extraído do TodayScreen.kt (W9-2).
// Mesmo pacote e mesma API interna; nenhuma mudança de comportamento.

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Assignment
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.meucoach.app.ui.common.readinessLabel
import com.meucoach.core.designsystem.component.McCard
import com.meucoach.core.designsystem.component.McCardVariant
import com.meucoach.core.designsystem.component.McCompactPill
import com.meucoach.core.designsystem.component.McConfidenceBadge
import com.meucoach.core.designsystem.component.McDivider
import com.meucoach.core.designsystem.component.McGauge
import com.meucoach.core.designsystem.component.McSecondaryButton
import com.meucoach.core.designsystem.component.McSignalDot
import com.meucoach.core.designsystem.component.McTextButton
import com.meucoach.core.designsystem.theme.McTextStyles
import com.meucoach.core.designsystem.theme.McTheme

@Composable
internal fun ReadinessCard(
    state: TodayUiState,
    onWhyClick: () -> Unit,
    onHealthClick: () -> Unit,
    onCheckInClick: () -> Unit,
) {
    val colors = McTheme.colors
    val largeText = LocalDensity.current.fontScale >= 1.5f
    val pendingCheckIn = !state.readiness.hasCheckedIn
    val hasCheckInCallout = !state.readiness.hasData || pendingCheckIn
    McCard(variant = McCardVariant.ELEVATED) {
        if (largeText) {
            Column(modifier = Modifier.testTag("readiness-large-text")) {
                Text(
                    text = "PRONTIDÃO",
                    style = McTextStyles.overline,
                    color = colors.textTertiary,
                    modifier = Modifier.semantics { heading() },
                )
                Spacer(modifier = Modifier.height(4.dp))
                McConfidenceBadge(confidence = state.readiness.confidence)
                if (pendingCheckIn) {
                    Spacer(modifier = Modifier.height(8.dp))
                    ReadinessCheckInStatus()
                }
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "PRONTIDÃO",
                    style = McTextStyles.overline,
                    color = colors.textTertiary,
                    modifier = Modifier.semantics { heading() },
                )
                McConfidenceBadge(confidence = state.readiness.confidence)
            }
            if (pendingCheckIn) {
                Spacer(modifier = Modifier.height(8.dp))
                ReadinessCheckInStatus()
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        if (state.readiness.hasData) {
            if (largeText) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    McGauge(
                        score = state.readiness.score,
                        level = state.readiness.level,
                        levelLabel = readinessLabel(state.readiness.level),
                        size = 132.dp,
                        strokeWidth = 9.dp,
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        state.readiness.signals.forEach { signal ->
                            ReadinessSignalRow(signal = signal, largeText = true)
                        }
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    McGauge(
                        score = state.readiness.score,
                        level = state.readiness.level,
                        levelLabel = readinessLabel(state.readiness.level),
                        size = 132.dp,
                        strokeWidth = 9.dp,
                    )
                    Spacer(modifier = Modifier.width(16.dp))
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        state.readiness.signals.forEach { signal ->
                            ReadinessSignalRow(signal = signal, largeText = false)
                        }
                    }
                }
            }
            if (pendingCheckIn) {
                Spacer(modifier = Modifier.height(12.dp))
                ReadinessCheckInCallout(
                    title = "Falta o check-in de hoje",
                    body = "Responda 4 perguntas para ajustar o treino.",
                    actionLabel = "Fazer check-in",
                    onAction = onCheckInClick,
                    containerTag = "readiness-checkin-pending",
                    actionTag = "readiness-checkin-action",
                )
            }
        } else {
            ReadinessCheckInCallout(
                title = "Sem dados",
                body = "Ainda não há check-in ou métricas de recuperação hoje.",
                actionLabel = "Fazer check-in",
                onAction = onCheckInClick,
                containerTag = "readiness-no-data",
                actionTag = "readiness-check-in",
            )
        }
        if (hasCheckInCallout) {
            Spacer(modifier = Modifier.height(12.dp))
            McDivider()
            Spacer(modifier = Modifier.height(4.dp))
        } else {
            Spacer(modifier = Modifier.height(4.dp))
        }
        McTextButton(
            text = "Por que esta prontidão?",
            onClick = onWhyClick,
            trailingArrow = true,
            contentColor = colors.textSecondary,
            modifier = Modifier.align(Alignment.Start).heightIn(min = 48.dp).testTag("readiness-why-link"),
        )
        McTextButton(
            text = "Ver recuperação",
            onClick = onHealthClick,
            trailingArrow = true,
            contentColor = colors.textSecondary,
            modifier = Modifier
                .align(Alignment.Start)
                .heightIn(min = 48.dp)
                .testTag("readiness-health-link"),
        )
    }
}

@Composable
private fun ReadinessCheckInStatus(modifier: Modifier = Modifier) {
    val colors = McTheme.colors
    // UX-HOJE-13: accentSoft background is allowed for phase/event pills; text stays
    // textPrimary (never lime/accentText) to keep AA on both brands.
    McCompactPill(
        text = "Check-in pendente",
        containerColor = colors.accentSoft,
        contentColor = colors.textPrimary,
        modifier = modifier.testTag("readiness-checkin-status"),
    )
}

@Composable
private fun ReadinessCheckInCallout(
    title: String,
    body: String,
    actionLabel: String,
    onAction: () -> Unit,
    containerTag: String,
    actionTag: String,
    modifier: Modifier = Modifier,
) {
    val colors = McTheme.colors
    Surface(
        modifier = modifier.fillMaxWidth().testTag(containerTag),
        shape = MaterialTheme.shapes.medium,
        color = colors.accentSoft,
        border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.35f)),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.Assignment,
                    contentDescription = null,
                    tint = colors.textPrimary,
                    modifier = Modifier.padding(top = 1.dp).size(20.dp),
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.textPrimary,
                    modifier = Modifier.semantics { heading() },
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = body,
                style = McTextStyles.caption,
                color = colors.textSecondary,
            )
            Spacer(modifier = Modifier.height(10.dp))
            McSecondaryButton(
                text = actionLabel,
                onClick = onAction,
                minHeight = 48.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag(actionTag),
            )
        }
    }
}

// Valor do sinal em figuras tabulares, no regime do PlanDurationTextStyle.
private val ReadinessSignalValueTextStyle = McTextStyles.caption.copy(fontFeatureSettings = "tnum")

/**
 * Descrição única do sinal: rótulo, valor e hint; quando o tom é WARNING, o
 * hint/valor já carrega o tom em texto ("abaixo de 6 h", "abaixo"), nunca só a cor do ponto.
 */
internal fun readinessSignalAccessibility(signal: ReadinessSignalUi): String = buildString {
    append(signal.label)
    append(": ")
    append(signal.value)
    signal.hint?.takeIf { it.isNotBlank() }?.let { append(", ").append(it) }
}

@Composable
private fun ReadinessSignalRow(signal: ReadinessSignalUi, largeText: Boolean) {
    val colors = McTheme.colors
    val toneColor = when (signal.tone) {
        SignalTone.POSITIVE -> colors.success
        SignalTone.NEUTRAL -> colors.textTertiary
        SignalTone.WARNING -> colors.warning
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {
                contentDescription = readinessSignalAccessibility(signal)
            },
        verticalAlignment = Alignment.Top,
    ) {
        McSignalDot(
            color = toneColor,
            modifier = Modifier.padding(top = 5.dp),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = signal.label,
                style = McTextStyles.caption,
                color = colors.textTertiary,
                maxLines = if (largeText) 2 else 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text = signal.value,
                    style = ReadinessSignalValueTextStyle,
                    color = colors.textPrimary,
                    maxLines = 1,
                    softWrap = false,
                )
                signal.hint?.takeIf { it.isNotBlank() }?.let { hint ->
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "· $hint",
                        style = McTextStyles.caption,
                        color = colors.textTertiary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                }
            }
        }
    }
}
