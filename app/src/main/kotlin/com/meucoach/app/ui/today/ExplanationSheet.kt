package com.meucoach.app.ui.today

// Folha de explicação ("Por que...?") da tela Hoje, extraída do TodayScreen.kt (W9-2).
// Mesmo pacote e mesma API interna; nenhuma mudança de comportamento.
// Os builders buildExplanation/buildPlanExplanation vivem em TodayExplanation.kt.

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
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
import com.meucoach.core.designsystem.component.McConfidenceBadge
import com.meucoach.core.designsystem.component.McTextButton
import com.meucoach.core.designsystem.theme.McTextStyles
import com.meucoach.core.designsystem.theme.McTheme
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ExplanationSheet(
    title: String,
    explanation: TodayExplanationUi,
    onDismiss: () -> Unit,
    confidenceContext: String? = null,
    planVersion: Int? = null,
    onCheckIn: (() -> Unit)? = null,
    onAdjustDays: (() -> Unit)? = null,
) {
    val colors = McTheme.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var showTechnicalDetails by rememberSaveable { mutableStateOf(true) }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(start = 20.dp, end = 20.dp, bottom = 28.dp)
                .testTag("explanation-content"),
        ) {
            Row(verticalAlignment = Alignment.Top) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineSmall,
                    color = colors.textPrimary,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("explanation-title"),
                )
                McConfidenceBadge(
                    confidence = explanation.confidence,
                    owner = confidenceContext,
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = explanation.rationale,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary,
            )
            explanation.planComparison?.let { comparison ->
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = comparison,
                    style = McTextStyles.caption,
                    color = colors.textTertiary,
                    modifier = Modifier.testTag("explanation-plan-comparison"),
                )
            }
            explanation.qualityBlock?.let { block ->
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = "O QUE ACONTECEU",
                    style = McTextStyles.overline,
                    color = colors.textTertiary,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = block.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.textPrimary,
                    modifier = Modifier.testTag("quality-block-title"),
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = block.detail,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary,
                    modifier = Modifier.testTag("quality-block-detail"),
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Para liberar: ${block.hint}",
                    style = McTextStyles.caption,
                    color = colors.textSecondary,
                    modifier = Modifier.testTag("quality-unlock-hint"),
                )
            }
            explanation.confidenceNote?.let { note ->
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = note,
                    style = McTextStyles.caption,
                    color = colors.textTertiary,
                )
            }
            if (onCheckIn != null) {
                Spacer(modifier = Modifier.height(6.dp))
                McTextButton(
                    text = "Fazer check-in",
                    onClick = onCheckIn,
                    trailingArrow = true,
                    contentColor = colors.textSecondary,
                    modifier = Modifier.heightIn(min = 48.dp).testTag("explanation-checkin"),
                )
            }
            if (onAdjustDays != null) {
                Spacer(modifier = Modifier.height(6.dp))
                McTextButton(
                    text = "Mudar os dias desta semana",
                    onClick = onAdjustDays,
                    trailingArrow = false,
                    contentColor = colors.textSecondary,
                    modifier = Modifier.heightIn(min = 48.dp).testTag("explanation-adjust-days"),
                )
            }
            Spacer(modifier = Modifier.height(18.dp))
            ExplanationList(
                title = "O que usei",
                items = explanation.usedData,
                emptyText = "Nenhum dado de prontidão disponível.",
            )
            ExplanationList(
                title = "O que faltou",
                items = explanation.missingData,
                emptyText = "Nenhum dado essencial ausente.",
            )
            ExplanationList(
                title = "Como decidi",
                items = explanation.rules.map { it.title },
                emptyText = "Nenhuma regra específica para hoje.",
            )
            McTextButton(
                text = if (showTechnicalDetails) {
                    "Ocultar fontes e detalhes técnicos"
                } else {
                    "Ver fontes e detalhes técnicos"
                },
                onClick = { showTechnicalDetails = !showTechnicalDetails },
                trailingArrow = false,
                contentColor = colors.textSecondary,
                modifier = Modifier.heightIn(min = 48.dp).testTag("explanation-technical-toggle"),
            )
            if (showTechnicalDetails) {
                Spacer(modifier = Modifier.height(8.dp))
                ExplanationList(
                    title = "Fontes",
                    items = explanation.evidence.map { item ->
                        if (item.source.isBlank()) item.title else "${item.title} — ${item.source}"
                    },
                    emptyText = "Nenhuma fonte catalogada.",
                )
                val technicalIds = buildList {
                    if (explanation.rules.isNotEmpty()) {
                        add("regras: ${explanation.rules.joinToString { it.id }}")
                    }
                    if (explanation.evidence.isNotEmpty()) {
                        add("evidências: ${explanation.evidence.joinToString { it.id }}")
                    }
                }.joinToString(" · ")
                if (technicalIds.isNotEmpty()) {
                    Text(
                        text = "Para auditoria — $technicalIds.",
                        style = McTextStyles.caption,
                        color = colors.textTertiary,
                    )
                }
                planVersion?.let { version ->
                    Text(
                        text = "Plano atual · versão $version",
                        style = McTextStyles.caption,
                        color = colors.textTertiary,
                        modifier = Modifier.testTag("plan-details-version"),
                    )
                }
                Spacer(modifier = Modifier.height(14.dp))
            }
            Text(
                text = "O app decide por regras fixas, não por IA. Seus dados ficam neste aparelho.",
                style = McTextStyles.caption,
                color = colors.textTertiary,
            )
        }
    }
}

@Composable
private fun ExplanationList(title: String, items: List<String>, emptyText: String) {
    val colors = McTheme.colors
    Column {
        Text(
            text = title.uppercase(Locale.ROOT),
            style = McTextStyles.overline,
            color = colors.textTertiary,
        )
        Spacer(modifier = Modifier.height(6.dp))
        if (items.isEmpty()) {
            Text(
                text = emptyText,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary,
            )
        } else {
            items.forEach { item ->
                Text(
                    text = "• $item",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary,
                )
            }
        }
        Spacer(modifier = Modifier.height(14.dp))
    }
}
