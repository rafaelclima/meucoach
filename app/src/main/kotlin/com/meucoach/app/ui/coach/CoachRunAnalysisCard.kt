package com.meucoach.app.ui.coach

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.meucoach.core.designsystem.component.McDivider
import com.meucoach.core.designsystem.component.McPrimaryButton
import com.meucoach.core.designsystem.component.McSecondaryButton
import com.meucoach.core.designsystem.theme.McTextStyles
import com.meucoach.core.designsystem.theme.McTheme
import com.meucoach.core.domain.coach.CoachRunAnalysis
import com.meucoach.core.domain.coach.CoachSection

private const val MAX_VISIBLE_SPLITS = 6

/**
 * Deterministic run analysis + validated narrative as a chat attachment
 * (ADR 0078 §8.1).
 *
 * The card is rendered from persisted data before the model answers and stays
 * on screen when the model fails. The AI only replaces the three sections and
 * the summary; it never supplies the metrics, the targets or the actions.
 */
@Composable
internal fun CoachRunAnalysisAttachment(
    state: CoachRunAnalysisUiState,
    onOpenActivity: (String) -> Unit,
    onToday: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    when (state) {
        CoachRunAnalysisUiState.Hidden -> Unit

        is CoachRunAnalysisUiState.Loading -> {
            CoachAttachment(
                testTag = "coach-run-analysis-loading",
                modifier = modifier,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = McTheme.colors.accent,
                    )
                    Text(
                        text = "Lendo sua última corrida…",
                        style = MaterialTheme.typography.bodyMedium,
                        color = McTheme.colors.textSecondary,
                    )
                }
            }
        }

        is CoachRunAnalysisUiState.Error -> {
            CoachAttachment(
                testTag = "coach-run-analysis-error",
                modifier = modifier,
            ) {
                Text(
                    text = state.copy,
                    style = MaterialTheme.typography.bodyMedium,
                    color = McTheme.colors.textSecondary,
                )
                RetryButton(onRetry)
            }
        }

        is CoachRunAnalysisUiState.Ready -> {
            CoachRunAnalysisCard(
                state = state,
                onOpenActivity = onOpenActivity,
                onToday = onToday,
                modifier = modifier,
            )
        }
    }
}

@Composable
internal fun CoachRunAnalysisCard(
    state: CoachRunAnalysisUiState.Ready,
    onOpenActivity: (String) -> Unit,
    onToday: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val analysis = state.analysis
    var showAllSplits by rememberSaveable(state.inputsHash) { mutableStateOf(false) }
    var detailsExpanded by rememberSaveable(state.inputsHash) { mutableStateOf(false) }
    val sections = remember(analysis) { CoachRunAnalysisLabels.deterministicSections(analysis) }

    CoachAttachment(
        testTag = "coach-run-analysis-card",
        modifier = modifier.semantics { isTraversalGroup = true },
    ) {
        Text(
            text = "Análise da corrida",
            style = MaterialTheme.typography.titleSmall,
            color = McTheme.colors.textPrimary,
            modifier = Modifier
                .semantics { heading() }
                .testTag("coach-run-analysis-title"),
        )
        Text(
            text = CoachRunAnalysisLabels.dateLabel(analysis.date),
            style = MaterialTheme.typography.bodySmall,
            color = McTheme.colors.textTertiary,
        )
        Text(
            text = CoachRunAnalysisLabels.summaryLine(analysis),
            style = MaterialTheme.typography.bodyMedium,
            color = McTheme.colors.textSecondary,
            modifier = Modifier.testTag("coach-run-analysis-summary"),
        )

        TextButton(
            onClick = { detailsExpanded = !detailsExpanded },
            modifier = Modifier.testTag("coach-run-analysis-details-toggle"),
        ) {
            Text(
                text = if (detailsExpanded) "Mostrar menos" else "Ver detalhes",
                color = McTheme.colors.textSecondary,
            )
        }
        if (detailsExpanded) {
            sections.forEach { section -> SectionBlock(section) }
        }

        McDivider(modifier = Modifier.padding(vertical = 4.dp))
        Text(
            text = "EXECUTADO",
            style = McTextStyles.overline,
            color = McTheme.colors.textTertiary,
            modifier = Modifier.semantics { heading() },
        )
        CoachRunAnalysisLabels.executedRows(analysis).forEach { (label, value) ->
            MetricRow(label = label, value = value)
        }
        CoachRunAnalysisLabels.missingLine(analysis.missing, analysis.stage)?.let { missing ->
            Text(
                text = missing,
                style = MaterialTheme.typography.bodySmall,
                color = McTheme.colors.textTertiary,
                modifier = Modifier.testTag("coach-run-analysis-missing"),
            )
        }
        SplitsBlock(
            analysis = analysis,
            showAll = showAllSplits,
            onToggle = { showAllSplits = !showAllSplits },
        )

        Text(
            text = "COMPARAÇÃO",
            style = McTextStyles.overline,
            color = McTheme.colors.textTertiary,
            modifier = Modifier
                .padding(top = 4.dp)
                .semantics { heading() },
        )
        Text(
            text = CoachRunAnalysisLabels.comparisonLine(analysis),
            style = MaterialTheme.typography.bodyMedium,
            color = McTheme.colors.textSecondary,
            modifier = Modifier.testTag("coach-run-analysis-comparison"),
        )
        CoachRunAnalysisLabels.targetLines(analysis).forEach { line ->
            Text(
                text = line,
                style = MaterialTheme.typography.bodySmall,
                color = McTheme.colors.textPrimary,
            )
        }

        McDivider(modifier = Modifier.padding(vertical = 4.dp))
        McSecondaryButton(
            text = "Ver corrida",
            onClick = { onOpenActivity(analysis.activityId) },
            modifier = Modifier
                .fillMaxWidth()
                .testTag("coach-run-open"),
        )
        McSecondaryButton(
            text = "Como correr hoje",
            onClick = onToday,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("coach-run-today"),
        )
    }
}

@Composable
private fun RetryButton(onRetry: () -> Unit) {
    TextButton(
        onClick = onRetry,
        modifier = Modifier
            .heightIn(min = 48.dp)
            .testTag("coach-run-retry"),
    ) {
        Text(text = "Tentar de novo", color = McTheme.colors.accentText)
    }
}

@Composable
private fun SectionBlock(section: CoachSection) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = section.heading,
            style = MaterialTheme.typography.titleSmall,
            color = McTheme.colors.textPrimary,
            modifier = Modifier
                .semantics { heading() }
                .testTag("coach-run-section-${section.heading}"),
        )
        Text(
            text = section.text,
            style = MaterialTheme.typography.bodyMedium,
            color = McTheme.colors.textSecondary,
        )
    }
}

@Composable
private fun MetricRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = McTheme.colors.textSecondary,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = McTheme.colors.textPrimary,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun SplitsBlock(analysis: CoachRunAnalysis, showAll: Boolean, onToggle: () -> Unit) {
    val splits = CoachRunAnalysisLabels.splitLines(analysis)
    if (splits.isEmpty()) return
    Text(
        text = "PARCIAIS",
        style = McTextStyles.overline,
        color = McTheme.colors.textTertiary,
        modifier = Modifier
            .padding(top = 4.dp)
            .semantics { heading() },
    )
    Column(
        verticalArrangement = Arrangement.spacedBy(2.dp),
        modifier = Modifier.semantics { contentDescription = "Parciais da corrida" },
    ) {
        (if (showAll) splits else splits.take(MAX_VISIBLE_SPLITS)).forEach { line ->
            Text(
                text = line,
                style = MaterialTheme.typography.bodySmall,
                color = McTheme.colors.textPrimary,
                modifier = Modifier.testTag("coach-run-split"),
            )
        }
    }
    if (splits.size > MAX_VISIBLE_SPLITS) {
        TextButton(onClick = onToggle, modifier = Modifier.testTag("coach-run-splits-toggle")) {
            Text(
                text = if (showAll) "Mostrar menos" else "Ver todas as parciais",
                color = McTheme.colors.accentText,
            )
        }
    }
}
