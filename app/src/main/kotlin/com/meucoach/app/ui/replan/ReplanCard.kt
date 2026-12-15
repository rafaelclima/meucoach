package com.meucoach.app.ui.replan

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.meucoach.app.application.ReplanChangeKind
import com.meucoach.core.designsystem.component.McCard
import com.meucoach.core.designsystem.component.McCardVariant
import com.meucoach.core.designsystem.component.McConfidenceBadge
import com.meucoach.core.designsystem.component.McDivider
import com.meucoach.core.designsystem.component.McPrimaryButton
import com.meucoach.core.designsystem.component.McSecondaryButton
import com.meucoach.core.designsystem.component.McTextButton
import com.meucoach.core.designsystem.theme.McTextStyles
import com.meucoach.core.designsystem.theme.McTheme
import java.time.LocalDate

/** Invitation card shown after the weekly plan when a revision is available. */
@Composable
fun ReplanSuggestionCard(
    state: ReplanUiState,
    onAccept: () -> Unit,
    onDecline: () -> Unit,
    onSuppress: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val suggestion = state.suggestion ?: return
    val colors = McTheme.colors
    val suppress = onSuppress
    var menuOpen by rememberSaveable { mutableStateOf(false) }
    var showSuppressDialog by rememberSaveable { mutableStateOf(false) }
    McCard(modifier = modifier.testTag("replan-card")) {
        Text(
            text = "AJUSTE DA SEMANA",
            style = McTextStyles.overline,
            color = colors.textTertiary,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = suggestion.headline,
            style = MaterialTheme.typography.titleMedium,
            color = colors.textPrimary,
        )
        Spacer(modifier = Modifier.height(8.dp))
        McConfidenceBadge(
            confidence = suggestion.confidence,
            owner = "Ajuste",
            modifier = Modifier.testTag("replan-confidence"),
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = suggestion.body,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.textSecondary,
        )
        suggestion.requestNote?.let { note ->
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = note,
                style = McTextStyles.caption,
                color = colors.textPrimary,
                modifier = Modifier.testTag("replan-request-note"),
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            // Anticipation (ADR 0086) deliberately moves a future session to today;
            // the fixed note must not claim today is untouched in that case.
            text = if (suggestion.anticipatesToday) {
                "O dia de origem vira descanso. Sessões já feitas ficam intactas."
            } else {
                "O treino de hoje não muda. Sessões já feitas também ficam intactas."
            },
            style = McTextStyles.caption,
            color = colors.textTertiary,
        )
        if (suggestion.changes.isNotEmpty()) {
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = "O QUE MUDA",
                style = McTextStyles.overline,
                color = colors.textTertiary,
            )
            Spacer(modifier = Modifier.height(4.dp))
            suggestion.changes.take(MAX_PREVIEW_CHANGES).forEach { change ->
                ReplanChangeRow(change = change)
            }
            val hidden = suggestion.changes.size - MAX_PREVIEW_CHANGES
            if (hidden > 0) {
                Text(
                    text = "e mais $hidden ${if (hidden == 1) "dia" else "dias"}",
                    style = McTextStyles.caption,
                    color = colors.textTertiary,
                    modifier = Modifier.testTag("replan-more-changes"),
                )
            }
        }
        state.message?.let { message ->
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = message,
                style = McTextStyles.caption,
                color = colors.warning,
                modifier = Modifier.testTag("replan-message"),
            )
        }
        Spacer(modifier = Modifier.height(14.dp))
        McPrimaryButton(
            text = if (state.isApplying) "Ajustando…" else "Ajustar a semana",
            onClick = onAccept,
            enabled = !state.isApplying,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("replan-accept"),
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = if (suppress != null) {
                Arrangement.SpaceBetween
            } else {
                Arrangement.Start
            },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            McTextButton(
                text = "Agora não",
                onClick = onDecline,
                trailingArrow = false,
                enabled = !state.isApplying,
                modifier = Modifier.heightIn(min = 48.dp).testTag("replan-decline"),
            )
            if (suppress != null) {
                Box {
                    IconButton(
                        onClick = { menuOpen = true },
                        enabled = !state.isApplying,
                        modifier = Modifier
                            .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                            .testTag("replan-suppress"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.MoreVert,
                            contentDescription = "Mais opções",
                            tint = colors.textSecondary,
                        )
                    }
                    DropdownMenu(
                        expanded = menuOpen,
                        onDismissRequest = { menuOpen = false },
                        containerColor = colors.surface,
                    ) {
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = "Não mostrar este ajuste hoje",
                                    color = colors.textPrimary,
                                )
                            },
                            onClick = {
                                menuOpen = false
                                showSuppressDialog = true
                            },
                            modifier = Modifier.testTag("replan-suppress-option"),
                        )
                    }
                }
            }
        }
        if (suppress != null && showSuppressDialog) {
            AlertDialog(
                onDismissRequest = { showSuppressDialog = false },
                modifier = Modifier.testTag("replan-suppress-dialog"),
                title = { Text(text = "Não mostrar este ajuste hoje?") },
                text = {
                    Text(
                        text = "Este ajuste some pelo resto do dia. O plano atual continua valendo.",
                    )
                },
                confirmButton = {
                    McTextButton(
                        text = "Não mostrar hoje",
                        onClick = {
                            showSuppressDialog = false
                            suppress()
                        },
                        trailingArrow = false,
                        modifier = Modifier.heightIn(min = 48.dp).testTag("replan-suppress-confirm"),
                    )
                },
                dismissButton = {
                    McTextButton(
                        text = "Voltar",
                        onClick = { showSuppressDialog = false },
                        trailingArrow = false,
                        contentColor = colors.textSecondary,
                        modifier = Modifier.heightIn(min = 48.dp).testTag("replan-suppress-cancel"),
                    )
                },
            )
        }
    }
}

/** Passive result of an explicit request (no change, stale, applied). */
@Composable
fun ReplanMessageCard(
    message: String,
    onDismiss: () -> Unit,
    canUndo: Boolean = false,
    canCancelAnticipation: Boolean = false,
    isUndoing: Boolean = false,
    onUndo: (() -> Unit)? = null,
    onCancelAnticipation: (() -> Unit)? = null,
    onShowChanges: (() -> Unit)? = null,
) {
    val colors = McTheme.colors
    McCard(
        variant = McCardVariant.INSET,
        modifier = Modifier.testTag("replan-message-card"),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary,
                modifier = Modifier
                    .weight(1f)
                    .testTag("replan-message"),
            )
            McTextButton(
                text = "Entendi",
                onClick = onDismiss,
                trailingArrow = false,
                contentColor = colors.textSecondary,
                modifier = Modifier.heightIn(min = 48.dp).testTag("replan-dismiss-message"),
            )
        }
        val cancel = onCancelAnticipation?.takeIf { canCancelAnticipation }
        val undo = onUndo?.takeIf { canUndo }
        val changes = onShowChanges
        if (cancel != null || undo != null || changes != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (cancel != null) {
                    McTextButton(
                        text = if (isUndoing) "Cancelando…" else "Cancelar antecipação",
                        onClick = cancel,
                        trailingArrow = false,
                        enabled = !isUndoing,
                        modifier = Modifier.heightIn(min = 48.dp).testTag("replan-cancel-anticipation"),
                    )
                }
                if (undo != null) {
                    McTextButton(
                        text = if (isUndoing) "Desfazendo…" else "Desfazer",
                        onClick = undo,
                        trailingArrow = false,
                        enabled = !isUndoing,
                        modifier = Modifier.heightIn(min = 48.dp).testTag("replan-undo"),
                    )
                }
                if (changes != null) {
                    McTextButton(
                        text = "Ver o que mudou",
                        onClick = changes,
                        trailingArrow = true,
                        contentColor = colors.textSecondary,
                        modifier = Modifier.heightIn(min = 48.dp).testTag("replan-show-changes"),
                    )
                }
            }
        }
    }
}

/**
 * Bottom-sheet form of the suggestion card used by the Coach tab. It reuses the
 * exact same confirmation/decline/suppress actions as Today.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReplanSuggestionSheet(
    state: ReplanUiState,
    onAccept: () -> Unit,
    onDecline: () -> Unit,
    onSuppress: () -> Unit,
    onDismiss: () -> Unit,
) {
    if (state.suggestion == null) return
    val colors = McTheme.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surface,
        modifier = Modifier.testTag("replan-suggestion-sheet"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(start = 20.dp, end = 20.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ReplanSuggestionCard(
                state = state,
                onAccept = onAccept,
                onDecline = onDecline,
                onSuppress = onSuppress,
            )
            McTextButton(
                text = "Fechar",
                onClick = onDismiss,
                trailingArrow = false,
                contentColor = colors.textSecondary,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("replan-suggestion-close"),
            )
        }
    }
}

/** Persistent explanation of the latest accepted revision. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReplanChangesSheet(
    change: ReplanVersionChangeUi,
    onDismiss: () -> Unit,
    canUndo: Boolean = false,
    isUndoing: Boolean = false,
    onUndo: (() -> Unit)? = null,
) {
    val colors = McTheme.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surface,
        modifier = Modifier.testTag("replan-changes-sheet"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(start = 20.dp, end = 20.dp, bottom = 24.dp),
        ) {
            Text(
                text = "O QUE MUDOU",
                style = McTextStyles.overline,
                color = colors.textTertiary,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Nova versão",
                style = MaterialTheme.typography.titleMedium,
                color = colors.textPrimary,
                modifier = Modifier.testTag("replan-changes-title"),
            )
            Text(
                text = "Versão ${change.fromVersion} → ${change.toVersion}",
                style = McTextStyles.caption,
                color = colors.textTertiary,
                modifier = Modifier.testTag("replan-changes-version"),
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = change.reason,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary,
            )
            Spacer(modifier = Modifier.height(12.dp))
            change.changes.forEachIndexed { index, item ->
                if (index > 0) McDivider(modifier = Modifier.padding(vertical = 8.dp))
                ReplanChangeRow(change = item)
            }
            Spacer(modifier = Modifier.height(16.dp))
            if (canUndo && onUndo != null) {
                McSecondaryButton(
                    text = if (isUndoing) "Desfazendo…" else "Desfazer ajuste",
                    onClick = onUndo,
                    enabled = !isUndoing,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("replan-sheet-undo"),
                )
                Spacer(modifier = Modifier.height(8.dp))
            }
            McPrimaryButton(
                text = "Fechar",
                onClick = onDismiss,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("replan-changes-close"),
            )
        }
    }
}

@Composable
private fun ReplanChangeRow(change: ReplanChangeUi) {
    val colors = McTheme.colors
    val kindColor = when (change.kind) {
        ReplanChangeKind.ADDED -> colors.success
        ReplanChangeKind.REMOVED -> colors.textTertiary
        ReplanChangeKind.MODIFIED -> colors.textSecondary
    }
    Row(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = formatDay(change.date),
            style = McTextStyles.caption,
            color = colors.textTertiary,
            modifier = Modifier.width(48.dp),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = change.kindLabel,
                style = McTextStyles.caption,
                color = kindColor,
            )
            Text(
                text = change.mainLabel(),
                style = MaterialTheme.typography.bodySmall,
                color = colors.textPrimary,
            )
            if (change.hasTargetChange()) {
                Text(
                    text = listOfNotNull(
                        change.previousTargetLabel,
                        change.nextTargetLabel,
                    ).joinToString(" → "),
                    style = McTextStyles.caption,
                    color = colors.textSecondary,
                )
            }
        }
    }
}

private fun ReplanChangeUi.mainLabel(): String = when (kind) {
    ReplanChangeKind.ADDED -> nextLabel.orEmpty()

    ReplanChangeKind.REMOVED -> previousLabel.orEmpty()

    ReplanChangeKind.MODIFIED ->
        if (previousLabel != null && previousLabel == nextLabel) {
            previousLabel
        } else {
            listOfNotNull(previousLabel, nextLabel).joinToString(" → ")
        }
}

private fun ReplanChangeUi.hasTargetChange(): Boolean {
    if (kind != ReplanChangeKind.MODIFIED) return false
    if (previousTargetLabel == nextTargetLabel) return false
    return previousTargetLabel != null || nextTargetLabel != null
}

private const val MAX_PREVIEW_CHANGES = 3
