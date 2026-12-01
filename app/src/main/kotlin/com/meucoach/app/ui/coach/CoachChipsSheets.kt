package com.meucoach.app.ui.coach

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.meucoach.core.designsystem.component.McSecondaryButton
import com.meucoach.core.designsystem.component.McTextButton
import com.meucoach.core.designsystem.theme.McTextStyles
import com.meucoach.core.designsystem.theme.McTheme

/**
 * Fase 3: chips enxutos (Por quê? / Ajustar / Olhar pra trás).
 *
 * O feed padrão tem no máximo 3 chips; o composer continua sendo a ação
 * principal. "Ajustar" e "Olhar pra trás" abrem sheets com as opções
 * específicas, sem eco-órfão: só a escolha interna emite a pergunta.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CoachAdjustSheet(
    onPickMissed: () -> Unit,
    onPickLessTime: () -> Unit,
    onPickGeneric: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = McTheme.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surface,
        modifier = modifier.testTag("coach-adjust-sheet"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(start = 20.dp, end = 20.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = "AJUSTAR A SEMANA",
                style = McTextStyles.overline,
                color = colors.textTertiary,
                modifier = Modifier
                    .semantics { heading() }
                    .testTag("coach-adjust-title"),
            )
            Text(
                text = "Escolha como ajustar. Nada muda sem você confirmar.",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary,
            )
            McSecondaryButton(
                text = "Perdi um treino",
                onClick = onPickMissed,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("coach-adjust-missed"),
            )
            McSecondaryButton(
                text = "Tenho menos tempo",
                onClick = onPickLessTime,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("coach-adjust-less-time"),
            )
            McSecondaryButton(
                text = "Ajustar semana",
                onClick = onPickGeneric,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("coach-adjust-generic"),
            )
            McTextButton(
                text = "Fechar",
                onClick = onDismiss,
                trailingArrow = false,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("coach-adjust-close"),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CoachLookBackSheet(
    reviewAvailable: Boolean,
    progressAvailable: Boolean,
    historyAvailable: Boolean,
    onPickReview: () -> Unit,
    onPickProgress: () -> Unit,
    onPickHistory: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = McTheme.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surface,
        modifier = modifier.testTag("coach-lookback-sheet"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(start = 20.dp, end = 20.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = "OLHAR PRA TRÁS",
                style = McTextStyles.overline,
                color = colors.textTertiary,
                modifier = Modifier
                    .semantics { heading() }
                    .testTag("coach-lookback-title"),
            )
            Text(
                text = "Revisão e evolução aparecem só quando você pede. " +
                    "O histórico fica neste aparelho.",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary,
            )
            if (reviewAvailable) {
                McSecondaryButton(
                    text = "Semana passada",
                    onClick = onPickReview,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("coach-lookback-review"),
                )
            }
            if (progressAvailable) {
                McSecondaryButton(
                    text = "Evolução",
                    onClick = onPickProgress,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("coach-lookback-progress"),
                )
            }
            if (historyAvailable) {
                McSecondaryButton(
                    text = "Conversas anteriores",
                    onClick = onPickHistory,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("coach-lookback-history"),
                )
            }
            McTextButton(
                text = "Fechar",
                onClick = onDismiss,
                trailingArrow = false,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("coach-lookback-close"),
            )
        }
    }
}
