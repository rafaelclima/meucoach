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
import androidx.compose.ui.unit.dp
import com.meucoach.core.designsystem.component.McDivider
import com.meucoach.core.designsystem.component.McSecondaryButton
import com.meucoach.core.designsystem.theme.McTextStyles
import com.meucoach.core.designsystem.theme.McTheme
import com.meucoach.core.domain.coach.CoachFactPack
import com.meucoach.core.domain.coach.CoachSection

/**
 * Deterministic briefing plus the optional model narrative as a chat
 * attachment (ADR 0081 §6).
 *
 * The card is rendered from persisted data before the model answers and stays
 * on screen when the model fails. The AI only replaces the three sections and
 * the summary; it never supplies the targets, the structure or the actions.
 */
@Composable
internal fun CoachApplyWorkoutAttachment(
    state: CoachApplyWorkoutUiState,
    onToday: () -> Unit,
    onAnalyzeLastRun: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    deterministicOnly: Boolean = false,
) {
    when (state) {
        CoachApplyWorkoutUiState.Hidden -> Unit

        is CoachApplyWorkoutUiState.Loading -> {
            CoachAttachment(
                testTag = "coach-apply-loading",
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
                        text = "Lendo o treino de hoje…",
                        style = MaterialTheme.typography.bodyMedium,
                        color = McTheme.colors.textSecondary,
                    )
                }
            }
        }

        is CoachApplyWorkoutUiState.Error -> {
            CoachAttachment(
                testTag = "coach-apply-error",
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

        is CoachApplyWorkoutUiState.Ready -> {
            CoachApplyWorkoutCard(
                state = state,
                onToday = onToday,
                onAnalyzeLastRun = onAnalyzeLastRun,
                onRetry = onRetry,
                modifier = modifier,
                deterministicOnly = deterministicOnly,
            )
        }
    }
}

@Composable
internal fun CoachApplyWorkoutCard(
    state: CoachApplyWorkoutUiState.Ready,
    onToday: () -> Unit,
    onAnalyzeLastRun: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    // Coach Livre (CL-06): the conversation answer beside the card is the
    // narrative; this card shows only the deterministic briefing (targets,
    // structure, motive and reference stay under "Ver detalhes").
    deterministicOnly: Boolean = false,
) {
    val briefing = state.briefing
    var dataUsedExpanded by rememberSaveable(state.inputsHash) { mutableStateOf(false) }
    var detailsExpanded by rememberSaveable(state.inputsHash) { mutableStateOf(false) }
    val sections = (state.narrative as? CoachApplyWorkoutNarrative.Ready)
        ?.sections
        ?.takeIf { it.isNotEmpty() }
        ?: CoachApplyWorkoutLabels.deterministicSections(briefing)
    val usedFacts = usedFacts(state)

    CoachAttachment(
        testTag = "coach-apply-card",
        modifier = modifier,
    ) {
        Text(
            text = "Como aplicar hoje",
            style = MaterialTheme.typography.titleSmall,
            color = McTheme.colors.textPrimary,
            modifier = Modifier.testTag("coach-apply-title"),
        )
        Text(
            text = CoachApplyWorkoutLabels.dateLabel(briefing.date),
            style = MaterialTheme.typography.bodySmall,
            color = McTheme.colors.textTertiary,
            modifier = Modifier.testTag("coach-apply-date"),
        )

        if (!deterministicOnly) {
            CoachProvenanceBadge(
                (state.narrative as? CoachApplyWorkoutNarrative.Ready)?.provenance,
            )
            NarrativeBlock(state.narrative, onRetry)
        }

        TextButton(
            onClick = { detailsExpanded = !detailsExpanded },
            modifier = Modifier.testTag("coach-apply-details-toggle"),
        ) {
            Text(
                text = if (detailsExpanded) "Mostrar menos" else "Ver detalhes",
                color = McTheme.colors.textSecondary,
            )
        }

        if (detailsExpanded) {
            Text(
                text = CoachApplyWorkoutLabels.summaryLine(briefing),
                style = MaterialTheme.typography.bodyMedium,
                color = McTheme.colors.textSecondary,
                modifier = Modifier.testTag("coach-apply-summary"),
            )

            if (!briefing.isRest && !briefing.targets.isEmpty) {
                Text(
                    text = "ALVOS",
                    style = McTextStyles.overline,
                    color = McTheme.colors.textTertiary,
                    modifier = Modifier.padding(top = 4.dp),
                )
                Column(
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                    modifier = Modifier.testTag("coach-apply-targets"),
                ) {
                    CoachApplyWorkoutLabels.targetRows(briefing.targets).forEach { (label, value) ->
                        MetricRow(label = label, value = value)
                    }
                }
                Text(
                    text = CoachApplyWorkoutLabels.primaryNote(briefing.targets),
                    style = MaterialTheme.typography.bodySmall,
                    color = McTheme.colors.textTertiary,
                )
                Text(
                    text = "Números copiados da prescrição de hoje.",
                    style = MaterialTheme.typography.bodySmall,
                    color = McTheme.colors.textTertiary,
                )
            }

            if (briefing.steps.isNotEmpty()) {
                Text(
                    text = "ESTRUTURA",
                    style = McTextStyles.overline,
                    color = McTheme.colors.textTertiary,
                    modifier = Modifier.padding(top = 4.dp),
                )
                Column(
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                    modifier = Modifier.testTag("coach-apply-steps"),
                ) {
                    briefing.steps.forEachIndexed { index, step ->
                        Text(
                            text = "${index + 1}. $step",
                            style = MaterialTheme.typography.bodySmall,
                            color = McTheme.colors.textPrimary,
                            modifier = Modifier.testTag("coach-apply-step-$index"),
                        )
                    }
                }
                Text(
                    text = "Execute nesta ordem, sem tempo extra.",
                    style = MaterialTheme.typography.bodySmall,
                    color = McTheme.colors.textTertiary,
                )
            }

            sections.forEach { section -> SectionBlock(section) }

            Text(
                text = "MOTIVO DO DIA",
                style = McTextStyles.overline,
                color = McTheme.colors.textTertiary,
                modifier = Modifier.padding(top = 4.dp),
            )
            Text(
                text = briefing.rationale,
                style = MaterialTheme.typography.bodyMedium,
                color = McTheme.colors.textSecondary,
                modifier = Modifier.testTag("coach-apply-rationale"),
            )
            Text(
                text = CoachApplyWorkoutLabels.confidenceLine(briefing.confidence),
                style = MaterialTheme.typography.bodySmall,
                color = McTheme.colors.textTertiary,
                modifier = Modifier.testTag("coach-apply-confidence"),
            )

            if (!briefing.isRest && !state.stage.isStartToRun) {
                val reference = state.reference
                Text(
                    text = "REFERÊNCIA",
                    style = McTextStyles.overline,
                    color = McTheme.colors.textTertiary,
                    modifier = Modifier.padding(top = 4.dp),
                )
                if (reference != null) {
                    Text(
                        text = CoachApplyWorkoutLabels.referenceLine(reference),
                        style = MaterialTheme.typography.bodyMedium,
                        color = McTheme.colors.textSecondary,
                        modifier = Modifier.testTag("coach-apply-reference"),
                    )
                    Text(
                        text = "Última corrida do mesmo tipo: executado, não é alvo.",
                        style = MaterialTheme.typography.bodySmall,
                        color = McTheme.colors.textTertiary,
                    )
                } else {
                    Text(
                        text = "Sem referência recente do mesmo tipo.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = McTheme.colors.textSecondary,
                        modifier = Modifier.testTag("coach-apply-no-reference"),
                    )
                }
            }

            if (!deterministicOnly) {
                DataUsedBlock(
                    facts = usedFacts,
                    expanded = dataUsedExpanded,
                    onToggle = { dataUsedExpanded = !dataUsedExpanded },
                )
            }
        }

        McDivider(modifier = Modifier.padding(vertical = 4.dp))
        McSecondaryButton(
            text = "Ver no Hoje",
            onClick = onToday,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("coach-apply-today"),
        )
        McSecondaryButton(
            text = "Analisar última corrida",
            onClick = onAnalyzeLastRun,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("coach-apply-analyze-last"),
        )
    }
}

@Composable
private fun NarrativeBlock(narrative: CoachApplyWorkoutNarrative, onRetry: () -> Unit) {
    when (narrative) {
        CoachApplyWorkoutNarrative.Loading -> {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.testTag("coach-apply-narrative-loading"),
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    strokeWidth = 2.dp,
                    color = McTheme.colors.accent,
                )
                Text(
                    text = "O Coach está preparando a explicação…",
                    style = MaterialTheme.typography.bodySmall,
                    color = McTheme.colors.textSecondary,
                )
            }
        }

        is CoachApplyWorkoutNarrative.Ready -> {
            Column(
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.testTag("coach-apply-narrative"),
            ) {
                // The card already has its own heading ("Como aplicar hoje");
                // the model's title would repeat a report-style line. Show the
                // body as the actual answer and leave targets/structure under
                // "Ver detalhes".
                Text(
                    text = narrative.body.ifBlank { narrative.title },
                    style = MaterialTheme.typography.bodyMedium,
                    color = McTheme.colors.textSecondary,
                )
            }
        }

        is CoachApplyWorkoutNarrative.Fallback -> {
            Notice(text = narrative.copy, tag = "coach-apply-narrative-fallback")
            RetryButton(onRetry)
        }

        is CoachApplyWorkoutNarrative.Error -> {
            Notice(text = narrative.copy, tag = "coach-apply-narrative-error")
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
            .testTag("coach-apply-retry"),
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
            modifier = Modifier.testTag("coach-apply-section-${section.heading}"),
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
            modifier = Modifier.weight(1f),
        )
    }
}

private fun usedFacts(state: CoachApplyWorkoutUiState.Ready) = (state.narrative as? CoachApplyWorkoutNarrative.Ready)
    ?.factsUsed
    ?.takeIf { it.isNotEmpty() }
    ?.let { ids -> state.facts.filter { it.id in ids } }
    ?: state.facts

@Composable
private fun DataUsedBlock(facts: List<CoachFactPack>, expanded: Boolean, onToggle: () -> Unit) {
    TextButton(
        onClick = onToggle,
        modifier = Modifier
            .heightIn(min = 48.dp)
            .testTag("coach-apply-data-used-toggle"),
    ) {
        Text(
            text = if (expanded) "Ocultar dados usados" else "Dados usados",
            color = McTheme.colors.accentText,
        )
    }
    if (expanded) {
        Column(
            verticalArrangement = Arrangement.spacedBy(2.dp),
            modifier = Modifier.testTag("coach-apply-data-used"),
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
