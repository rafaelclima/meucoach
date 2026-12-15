package com.meucoach.app.ui.replan

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.meucoach.core.designsystem.component.McTextButton
import com.meucoach.core.designsystem.theme.McTextStyles
import com.meucoach.core.designsystem.theme.McTheme

/**
 * Visual stage of an explicit replan request hosted by a bottom sheet.
 *
 * The engine stays authoritative: [Review] only carries the controller state
 * and the sheet never writes a plan by itself.
 */
sealed interface ReplanFlowStep {
    /** Picker/selection body is visible and can be submitted. */
    data object Choosing : ReplanFlowStep

    /** The explicit request was submitted and waits for the controller outcome. */
    data object Loading : ReplanFlowStep

    /** The controller produced a suggestion; the user reviews and confirms it here. */
    data class Review(val state: ReplanUiState) : ReplanFlowStep

    /** The request ended without a suggestion; the picker stays open with the reason. */
    data class Failed(val message: String) : ReplanFlowStep
}

/**
 * Shared review body for explicit flows (move sheet, week-day sheet and the
 * standalone replan request). It reuses [ReplanSuggestionCard] so copy, diff,
 * confidence and accept/decline stay identical to the inline card, while hiding
 * the automatic-only suppression menu.
 */
@Composable
fun ReplanReviewPanel(
    state: ReplanUiState,
    onAccept: () -> Unit,
    onDecline: () -> Unit,
    modifier: Modifier = Modifier,
    onEditSelection: (() -> Unit)? = null,
) {
    val colors = McTheme.colors
    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(start = 20.dp, end = 20.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = "Sugestão pronta",
            style = MaterialTheme.typography.headlineSmall,
            color = colors.textPrimary,
            modifier = Modifier
                .semantics {
                    heading()
                    liveRegion = LiveRegionMode.Polite
                }
                .testTag("replan-review-title"),
        )
        ReplanSuggestionCard(
            state = state,
            onAccept = onAccept,
            onDecline = onDecline,
            onSuppress = null,
        )
        if (onEditSelection != null) {
            McTextButton(
                text = "Escolher outro dia",
                onClick = onEditSelection,
                trailingArrow = false,
                contentColor = colors.textSecondary,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("replan-edit-selection"),
            )
        }
    }
}

/**
 * Sheet for explicit requests without a picker ("Replanejar semana") or for
 * reopening a result after the user dismissed the picker while it loaded.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReplanRequestSheet(step: ReplanFlowStep, onDismiss: () -> Unit, onAccept: () -> Unit, onDecline: () -> Unit) {
    val colors = McTheme.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surface,
        modifier = Modifier.testTag("replan-request-sheet"),
    ) {
        when (step) {
            ReplanFlowStep.Choosing, ReplanFlowStep.Loading -> ReplanRequestLoading(onDismiss = onDismiss)

            is ReplanFlowStep.Review -> ReplanReviewPanel(
                state = step.state,
                onAccept = onAccept,
                onDecline = onDecline,
            )

            is ReplanFlowStep.Failed -> ReplanRequestFailure(
                message = step.message,
                onDismiss = onDismiss,
            )
        }
    }
}

@Composable
private fun ReplanRequestLoading(onDismiss: () -> Unit) {
    val colors = McTheme.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(start = 20.dp, end = 20.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = "Gerando sugestão…",
            style = MaterialTheme.typography.headlineSmall,
            color = colors.textPrimary,
            modifier = Modifier
                .semantics {
                    heading()
                    liveRegion = LiveRegionMode.Polite
                }
                .testTag("replan-request-loading"),
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            CircularProgressIndicator(
                modifier = Modifier.size(20.dp),
                color = colors.accent,
                strokeWidth = 2.dp,
            )
            Text(
                text = "O app está avaliando os próximos dias desta semana.",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary,
            )
        }
        Spacer(modifier = Modifier.heightIn(min = 4.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            McTextButton(
                text = "Cancelar",
                onClick = onDismiss,
                trailingArrow = false,
                contentColor = colors.textSecondary,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("replan-request-cancel"),
            )
        }
    }
}

@Composable
private fun ReplanRequestFailure(message: String, onDismiss: () -> Unit) {
    val colors = McTheme.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(start = 20.dp, end = 20.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = "Sem sugestão agora",
            style = MaterialTheme.typography.headlineSmall,
            color = colors.textPrimary,
            modifier = Modifier
                .semantics {
                    heading()
                    liveRegion = LiveRegionMode.Polite
                }
                .testTag("replan-request-error-title"),
        )
        ReplanMessageCard(
            message = message,
            onDismiss = onDismiss,
        )
    }
}
