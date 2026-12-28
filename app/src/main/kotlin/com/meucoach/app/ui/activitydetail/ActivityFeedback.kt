package com.meucoach.app.ui.activitydetail

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.meucoach.core.data.repository.StoredActivity
import com.meucoach.core.designsystem.component.McCard
import com.meucoach.core.designsystem.component.McSecondaryButton
import com.meucoach.core.designsystem.component.McTextButton
import com.meucoach.core.designsystem.theme.McPillShape
import com.meucoach.core.designsystem.theme.McTextStyles
import com.meucoach.core.designsystem.theme.McTheme
import java.time.ZoneId

private const val MAX_FEEDBACK_NOTE_LENGTH = 200

/**
 * "Como foi?" card (ADR 0107): optional RPE (1–10) and one-line note recorded
 * by the user. It is provenance-labeled as the user's own record and never
 * changes load or the prescribed workout.
 */
@Composable
internal fun ActivityFeedbackCard(
    activity: StoredActivity,
    feedbackSave: FeedbackSaveUiState,
    onSave: (Int?, String?) -> Unit,
    onResetSave: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = McTheme.colors
    val largeText = LocalDensity.current.fontScale >= 1.5f
    val persistedRpe = activity.userRpe
    val persistedNote = activity.userNote.orEmpty()
    var selectedRpe by remember(activity.id) { mutableStateOf(persistedRpe) }
    var note by remember(activity.id) { mutableStateOf(persistedNote) }
    var syncedRpe by remember(activity.id) { mutableStateOf(persistedRpe) }
    var syncedNote by remember(activity.id) { mutableStateOf(persistedNote) }
    LaunchedEffect(persistedRpe, persistedNote) {
        if (persistedRpe != syncedRpe) {
            selectedRpe = persistedRpe
            syncedRpe = persistedRpe
        }
        if (persistedNote != syncedNote) {
            note = persistedNote
            syncedNote = persistedNote
        }
    }

    val normalizedNote = note.trim().takeIf { it.isNotEmpty() }
    val hasChanges = selectedRpe != persistedRpe || normalizedNote != activity.userNote
    val hasPersisted = persistedRpe != null || activity.userNote != null
    val saving = feedbackSave is FeedbackSaveUiState.Saving
    val focusManager = LocalFocusManager.current

    McCard(modifier = modifier.testTag("activity-feedback-card")) {
        Text(
            text = "Como foi?",
            style = MaterialTheme.typography.titleMedium,
            color = colors.textPrimary,
            modifier = Modifier
                .testTag("activity-feedback-title")
                .semantics { heading() },
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "Seu registro nesta corrida: esforço de 1 a 10 e uma nota de uma linha. " +
                "Não altera sua carga nem o treino.",
            style = McTextStyles.caption,
            color = colors.textSecondary,
        )
        activity.userFeedbackAt?.let { recordedAt ->
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Registrado por você em ${formatFeedbackDate(recordedAt, ZoneId.of(activity.zoneId))}",
                style = McTextStyles.caption,
                color = colors.textTertiary,
                modifier = Modifier.testTag("activity-feedback-provenance"),
            )
        }
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = "Esforço (1 a 10)",
            style = McTextStyles.caption,
            color = colors.textSecondary,
        )
        Spacer(modifier = Modifier.height(8.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .selectableGroup(),
        ) {
            for (value in 1..10) {
                val selected = selectedRpe == value
                Surface(
                    shape = McPillShape,
                    color = if (selected) colors.accent else colors.surfaceInset,
                    contentColor = if (selected) colors.onAccent else colors.textPrimary,
                    border = if (selected) null else BorderStroke(1.dp, colors.borderSubtle),
                    modifier = Modifier
                        .testTag("activity-feedback-rpe-$value")
                        .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                        .clip(McPillShape)
                        .selectable(
                            selected = selected,
                            role = Role.RadioButton,
                            onClick = {
                                selectedRpe = if (selected) null else value
                                onResetSave()
                            },
                        )
                        .semantics { contentDescription = "Esforço $value de 10" },
                ) {
                    Box(
                        modifier = Modifier
                            .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                            .padding(horizontal = 10.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = value.toString(),
                            style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                            color = if (selected) colors.onAccent else colors.textPrimary,
                        )
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
        OutlinedTextField(
            value = note,
            onValueChange = { value ->
                if (value.length <= MAX_FEEDBACK_NOTE_LENGTH) {
                    note = value
                    onResetSave()
                }
            },
            label = { Text(text = "Nota (opcional)") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("activity-feedback-note"),
        )
        Spacer(modifier = Modifier.height(12.dp))
        val saveButton: @Composable (Modifier) -> Unit = { buttonModifier ->
            McSecondaryButton(
                text = if (saving) "Salvando..." else "Salvar",
                onClick = {
                    onResetSave()
                    onSave(selectedRpe, normalizedNote)
                },
                enabled = hasChanges && !saving,
                loading = saving,
                minHeight = 48.dp,
                modifier = buttonModifier.testTag("activity-feedback-save"),
            )
        }
        val clearButton: @Composable (Modifier) -> Unit = { buttonModifier ->
            McTextButton(
                text = "Limpar",
                onClick = {
                    onResetSave()
                    onSave(null, null)
                },
                enabled = !saving,
                trailingArrow = false,
                contentColor = colors.textSecondary,
                modifier = buttonModifier
                    .heightIn(min = 48.dp)
                    .testTag("activity-feedback-clear"),
            )
        }
        if (largeText) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                saveButton(Modifier.fillMaxWidth())
                if (hasPersisted) clearButton(Modifier.fillMaxWidth())
            }
        } else {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                saveButton(Modifier.weight(1f))
                if (hasPersisted) clearButton(Modifier)
            }
        }
        when (val save = feedbackSave) {
            FeedbackSaveUiState.Saved -> {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Salvo.",
                    style = McTextStyles.caption,
                    color = colors.success,
                    modifier = Modifier
                        .testTag("activity-feedback-saved")
                        .semantics { liveRegion = LiveRegionMode.Polite },
                )
            }

            is FeedbackSaveUiState.Error -> {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = save.message,
                    style = McTextStyles.caption,
                    color = colors.danger,
                    modifier = Modifier
                        .testTag("activity-feedback-error")
                        .semantics { liveRegion = LiveRegionMode.Polite },
                )
            }

            FeedbackSaveUiState.Idle, FeedbackSaveUiState.Saving -> Unit
        }
    }
}
