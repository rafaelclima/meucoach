package com.meucoach.app.ui.activitydetail

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.meucoach.app.application.SessionLinkPreview
import com.meucoach.app.ui.common.formatDateTime
import com.meucoach.app.ui.common.formatDuration
import com.meucoach.app.ui.common.paceLabel
import com.meucoach.core.designsystem.component.McCard
import com.meucoach.core.designsystem.component.McCardVariant
import com.meucoach.core.designsystem.component.McDivider
import com.meucoach.core.designsystem.component.McPrimaryButton
import com.meucoach.core.designsystem.component.McTextButton
import com.meucoach.core.designsystem.theme.McTextStyles
import com.meucoach.core.designsystem.theme.McTheme
import com.meucoach.core.model.Pace
import java.time.ZoneId
import kotlin.math.roundToInt

/**
 * Confirmation of the historical same-day link (ADR 0106): shows the plan
 * target next to the run used as evidence, names other same-day runs and
 * keeps the dialog open with the rejection message when linking fails.
 */
@Composable
internal fun ActivityLinkSessionDialog(
    candidate: SessionLinkPreview,
    zoneId: ZoneId,
    busy: Boolean,
    error: String?,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = McTheme.colors
    val target = candidate.target
    val evidence = candidate.evidence
    val pace = evidence.averagePaceSecPerKm?.let { Pace.fromSecondsPerKm(it.roundToInt()) }
    val distance = evidence.distanceM
        ?.takeIf { evidence.hasDistance }
        ?.let { "${formatDistanceMeters(it)} km" }
        ?: "—"
    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        modifier = Modifier.testTag("activity-link-dialog"),
        title = { Text(text = "Vincular a um treino do plano?") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "TREINO DO PLANO",
                    style = McTextStyles.overline,
                    color = colors.textTertiary,
                    modifier = Modifier.semantics { heading() },
                )
                Text(
                    text = target.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.textPrimary,
                    modifier = Modifier.testTag("activity-link-target"),
                )
                val targetDetails = buildList {
                    add(formatLinkDate(target.sessionDate))
                    target.durationMin?.let { add("$it min") }
                }.joinToString(" · ")
                Text(
                    text = targetDetails,
                    style = McTextStyles.caption,
                    color = colors.textSecondary,
                )
                McDivider()
                Text(
                    text = "CORRIDA COMO EVIDÊNCIA",
                    style = McTextStyles.overline,
                    color = colors.textTertiary,
                    modifier = Modifier.semantics { heading() },
                )
                Text(
                    text = formatDateTime(evidence.startTime, zoneId),
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.textPrimary,
                    modifier = Modifier.testTag("activity-link-evidence"),
                )
                Text(
                    text = "Duração ${formatDuration(evidence.durationSec)} · Distância $distance" +
                        (pace?.let { " · Ritmo ${paceLabel(it)}/km" } ?: ""),
                    style = McTextStyles.caption,
                    color = colors.textSecondary,
                )
                if (candidate.otherSameDayRuns > 0) {
                    val runs = if (candidate.otherSameDayRuns == 1) {
                        "Há mais 1 corrida neste dia"
                    } else {
                        "Há mais ${candidate.otherSameDayRuns} corridas neste dia"
                    }
                    Text(
                        text = "$runs: só esta será vinculada; as outras continuam como treino livre.",
                        style = McTextStyles.caption,
                        color = colors.textSecondary,
                        modifier = Modifier
                            .testTag("activity-link-other-runs")
                            .semantics { liveRegion = LiveRegionMode.Polite },
                    )
                }
                Text(
                    text = "A corrida passa a ser a evidência deste treino na comparação " +
                        "planejado × executado. Dá para desfazer depois.",
                    style = McTextStyles.caption,
                    color = colors.textSecondary,
                )
                if (error != null) {
                    Text(
                        text = error,
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.danger,
                        modifier = Modifier
                            .testTag("activity-link-error")
                            .semantics { liveRegion = LiveRegionMode.Polite },
                    )
                }
            }
        },
        confirmButton = {
            McPrimaryButton(
                text = if (busy) "Vinculando..." else "Vincular",
                onClick = onConfirm,
                enabled = !busy,
                loading = busy,
                minHeight = 48.dp,
                modifier = Modifier.testTag("activity-link-confirm"),
            )
        },
        dismissButton = {
            McTextButton(
                text = "Cancelar",
                onClick = onDismiss,
                enabled = !busy,
                trailingArrow = false,
                contentColor = colors.textSecondary,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("activity-link-cancel"),
            )
        },
        containerColor = colors.surface,
        titleContentColor = colors.textPrimary,
        textContentColor = colors.textSecondary,
    )
}

/** Inline confirmation of a link/undo with the undo action while a receipt is valid. */
@Composable
internal fun SessionLinkNoticeCard(
    feedback: String,
    canUndo: Boolean,
    busy: Boolean,
    onUndo: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = McTheme.colors
    McCard(
        variant = McCardVariant.INSET,
        modifier = modifier.testTag("activity-link-notice"),
    ) {
        Text(
            text = feedback,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.textPrimary,
            modifier = Modifier
                .testTag("activity-link-feedback")
                .semantics { liveRegion = LiveRegionMode.Polite },
        )
        if (canUndo) {
            Spacer(modifier = Modifier.height(6.dp))
            McTextButton(
                text = "Desfazer",
                onClick = onUndo,
                enabled = !busy,
                trailingArrow = false,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("activity-link-undo"),
            )
        }
    }
}

/** Inline failure of an undo (or a link rejected after the dialog closed). */
@Composable
internal fun SessionLinkErrorCard(message: String, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    val colors = McTheme.colors
    McCard(
        variant = McCardVariant.INSET,
        modifier = modifier.testTag("activity-link-error-card"),
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.danger,
            modifier = Modifier
                .testTag("activity-link-error")
                .semantics { liveRegion = LiveRegionMode.Polite },
        )
        Spacer(modifier = Modifier.height(6.dp))
        McTextButton(
            text = "Fechar",
            onClick = onDismiss,
            trailingArrow = false,
            contentColor = colors.textSecondary,
            modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag("activity-link-error-dismiss"),
        )
    }
}
