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
    onAdjust: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    deterministicOnly: Boolean = false,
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
                onAdjust = onAdjust,
                onRetry = onRetry,
                modifier = modifier,
                deterministicOnly = deterministicOnly,
            )
        }
    }
}

@Composable
internal fun CoachRunAnalysisCard(
    state: CoachRunAnalysisUiState.Ready,
    onOpenActivity: (String) -> Unit,
    onToday: () -> Unit,
    onAdjust: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    // Coach Livre (CL-06): the conversation answer beside the card is the
    // narrative; this card shows only the deterministic half, with no legacy
    // narrative block, provenance or fact-pack list.
    deterministicOnly: Boolean = false,
) {
    val analysis = state.analysis
    var showAllSplits by rememberSaveable(state.inputsHash) { mutableStateOf(false) }
    var dataUsedExpanded by rememberSaveable(state.inputsHash) { mutableStateOf(false) }
    var detailsExpanded by rememberSaveable(state.inputsHash) { mutableStateOf(false) }
    val sections = (state.narrative as? CoachRunAnalysisNarrative.Ready)
        ?.sections
        ?.takeIf { it.isNotEmpty() }
        ?: CoachRunAnalysisLabels.deterministicSections(analysis)
    val usedFacts = usedFacts(state)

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

        if (!deterministicOnly) {
            NarrativeBlock(state.narrative, onRetry)
            CoachProvenanceBadge(
                (state.narrative as? CoachRunAnalysisNarrative.Ready)?.provenance,
            )
        }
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

        if (!deterministicOnly) {
            DataUsedBlock(
                facts = usedFacts,
                expanded = dataUsedExpanded,
                onToggle = { dataUsedExpanded = !dataUsedExpanded },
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
        val action = (state.narrative as? CoachRunAnalysisNarrative.Ready)?.suggestedAction
        CoachRunAnalysisLabels.actionLabel(action)?.let { label ->
            McPrimaryButton(
                text = label,
                onClick = onAdjust,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("coach-run-adjust"),
            )
        }
    }
}

@Composable
private fun NarrativeBlock(narrative: CoachRunAnalysisNarrative, onRetry: () -> Unit) {
    when (narrative) {
        CoachRunAnalysisNarrative.Loading -> {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.testTag("coach-run-narrative-loading"),
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    strokeWidth = 2.dp,
                    color = McTheme.colors.accent,
                )
                Text(
                    text = "O Coach está escrevendo a leitura…",
                    style = MaterialTheme.typography.bodySmall,
                    color = McTheme.colors.textSecondary,
                )
            }
        }

        is CoachRunAnalysisNarrative.Ready -> {
            Column(
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.testTag("coach-run-narrative"),
            ) {
                Text(
                    text = narrative.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = McTheme.colors.textPrimary,
                )
                Text(
                    text = narrative.body,
                    style = MaterialTheme.typography.bodyMedium,
                    color = McTheme.colors.textSecondary,
                )
            }
        }

        is CoachRunAnalysisNarrative.Fallback -> {
            Notice(text = narrative.copy, tag = "coach-run-narrative-fallback")
            RetryButton(onRetry)
        }

        is CoachRunAnalysisNarrative.Error -> {
            Notice(text = narrative.copy, tag = "coach-run-narrative-error")
            RetryButton(onRetry)
        }
    }
}

@Composable
private fun Notice(text: String, tag: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = McTheme.colors.textSecondary,
        modifier = Modifier.testTag(tag),
    )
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

private fun usedFacts(state: CoachRunAnalysisUiState.Ready) = (state.narrative as? CoachRunAnalysisNarrative.Ready)
    ?.factsUsed
    ?.takeIf { it.isNotEmpty() }
    ?.let { ids -> state.facts.filter { it.id in ids } }
    ?: state.facts

@Composable
private fun DataUsedBlock(
    facts: List<com.meucoach.core.domain.coach.CoachFactPack>,
    expanded: Boolean,
    onToggle: () -> Unit,
) {
    TextButton(
        onClick = onToggle,
        modifier = Modifier
            .heightIn(min = 48.dp)
            .testTag("coach-run-data-used-toggle"),
    ) {
        Text(
            text = if (expanded) "Ocultar dados usados" else "Dados usados",
            color = McTheme.colors.accentText,
        )
    }
    if (expanded) {
        Column(
            verticalArrangement = Arrangement.spacedBy(2.dp),
            modifier = Modifier.testTag("coach-run-data-used"),
        ) {
            facts.forEach { fact ->
                Text(
                    text = "• ${fact.sourceLabel}",
                    style = MaterialTheme.typography.bodySmall,
                    color = McTheme.colors.textSecondary,
                )
            }
        }
    }
}

/**
 * New-run offer (ADR 0078 §8.2). It appears only while the latest run has no
 * saved narrative and the automatic analysis is off or unavailable.
 */
@Composable
internal fun CoachRunAnalysisOfferCard(
    offer: CoachRunAnalysisOffer,
    onAnalyze: () -> Unit,
    modifier: Modifier = Modifier,
) {
    CoachAttachment(testTag = "coach-run-offer", modifier = modifier) {
        Text(
            text = "Corrida nova",
            style = McTextStyles.overline,
            color = McTheme.colors.textTertiary,
        )
        Text(
            text = "Você tem uma corrida nova. Quer a análise?",
            style = MaterialTheme.typography.titleSmall,
            color = McTheme.colors.textPrimary,
        )
        Text(
            text = CoachRunAnalysisLabels.offerLine(offer),
            style = MaterialTheme.typography.bodySmall,
            color = McTheme.colors.textSecondary,
        )
        McPrimaryButton(
            text = "Analisar minha corrida",
            onClick = onAnalyze,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("coach-run-offer-action"),
        )
    }
}
