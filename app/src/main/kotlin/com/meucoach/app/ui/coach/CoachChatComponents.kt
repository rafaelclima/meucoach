package com.meucoach.app.ui.coach

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.meucoach.core.designsystem.theme.McTheme
import com.meucoach.core.domain.coach.CoachProvenance
import com.meucoach.core.domain.coach.CoachSessionReference

/**
 * Chat chrome da aba Coach (PRD_COACH_CHAT F1).
 *
 * Só apresentação: bolhas, header e quick-replies. Nenhum número novo,
 * nenhuma decisão de treino — o conteúdo continua vindo dos mesmos
 * sources/cards.
 */
@Composable
internal fun CoachChatHeader(
    status: String,
    onInfoClick: () -> Unit,
    modifier: Modifier = Modifier,
    onSettingsClick: () -> Unit = {},
) {
    val colors = McTheme.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .testTag("coach-chat-header"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(colors.accent),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "C",
                style = MaterialTheme.typography.titleMedium,
                color = colors.onAccent,
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Coach",
                style = MaterialTheme.typography.titleMedium,
                color = colors.textPrimary,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                text = status,
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            IconButton(
                onClick = onInfoClick,
                modifier = Modifier
                    .testTag("coach-chat-info")
                    .semantics { contentDescription = "Como funciona o Coach" },
            ) {
                Icon(
                    imageVector = Icons.Outlined.Info,
                    contentDescription = null,
                    tint = colors.textSecondary,
                )
            }
            IconButton(
                onClick = onSettingsClick,
                modifier = Modifier
                    .testTag("coach-chat-settings")
                    .semantics { contentDescription = "Abrir perfil" },
            ) {
                Icon(
                    imageVector = Icons.Outlined.Settings,
                    contentDescription = null,
                    tint = colors.textSecondary,
                )
            }
        }
    }
}

@Composable
internal fun CoachBubble(
    text: String,
    modifier: Modifier = Modifier,
    testTag: String = "coach-bubble",
    showAvatar: Boolean = false,
) {
    val colors = McTheme.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(end = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (showAvatar) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(colors.accent),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "C",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onAccent,
                )
            }
        }
        Surface(
            modifier = Modifier
                .weight(1f, fill = false)
                .semantics(mergeDescendants = true) {}
                .testTag(testTag),
            shape = MaterialTheme.shapes.medium,
            color = colors.surfaceElevated,
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textPrimary,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            )
        }
    }
}

/**
 * Consecutive coach bubbles share one visual group. Direct chat hides per
 * message avatars (the header already identifies the coach), so bubbles stay
 * close to the edge and the conversation reads cleaner.
 */
@Composable
internal fun CoachBubbleSequence(
    texts: List<String>,
    testTag: String,
    modifier: Modifier = Modifier,
    showAvatar: Boolean = false,
    provenance: CoachProvenance? = null,
    time: String? = null,
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        texts.forEach { text ->
            CoachBubble(
                text = text,
                testTag = testTag,
                showAvatar = showAvatar,
            )
        }
        CoachMessageTime(time)
        CoachProvenanceBadge(provenance)
    }
}

/** Quiet per-message timestamp; the date divider still carries the day. */
@Composable
private fun CoachMessageTime(time: String?) {
    if (time == null) return
    Text(
        text = time,
        style = MaterialTheme.typography.labelSmall,
        color = McTheme.colors.textTertiary,
        modifier = Modifier
            .padding(start = 2.dp)
            .testTag("coach-message-time"),
    )
}

private const val MAX_VISIBLE_BUBBLES = 3

/**
 * One coach answer with progressive disclosure: at most [maxVisible] bubbles
 * stay on screen, the rest (and the optional deterministic attachment) hide
 * behind "Ver detalhes". The provenance footer always stays visible.
 */
@Composable
internal fun CoachCollapsibleAnswer(
    stateKey: String,
    texts: List<String>,
    testTag: String,
    provenance: CoachProvenance?,
    modifier: Modifier = Modifier,
    maxVisible: Int = MAX_VISIBLE_BUBBLES,
    time: String? = null,
    attachment: (@Composable () -> Unit)? = null,
) {
    var expanded by rememberSaveable(stateKey) { mutableStateOf(false) }
    val hasHidden = texts.size > maxVisible
    val visible = if (expanded || !hasHidden) texts else texts.take(maxVisible)
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        CoachBubbleSequence(
            texts = visible,
            testTag = testTag,
            provenance = null,
            time = time,
        )
        if (hasHidden) {
            TextButton(
                onClick = { expanded = !expanded },
                modifier = Modifier.testTag("$testTag-details"),
            ) {
                Text(
                    text = if (expanded) "Mostrar menos" else "Ver detalhes",
                    color = McTheme.colors.textSecondary,
                )
            }
        }
        if (expanded || !hasHidden) {
            attachment?.invoke()
        }
        CoachProvenanceBadge(provenance)
    }
}

/** Chat date divider: one quiet label, never a report overline. */
@Composable
internal fun CoachDateDivider(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = McTheme.colors.textTertiary,
        textAlign = TextAlign.Center,
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .testTag("coach-date-divider"),
    )
}

/**
 * A rounded attachment that belongs to the conversation (today's session,
 * guards, numbers). It aligns under the coach avatar and never fills the whole
 * width, so the feed still reads as chat instead of a dashboard.
 */
@Composable
internal fun CoachAttachment(
    testTag: String,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        modifier = modifier
            .padding(end = 24.dp)
            .testTag(testTag),
        shape = MaterialTheme.shapes.large,
        color = McTheme.colors.surfaceElevated,
        border = BorderStroke(1.dp, McTheme.colors.borderSubtle),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            content = content,
        )
    }
}

@Composable
internal fun UserBubble(
    text: String,
    modifier: Modifier = Modifier,
    testTag: String = "coach-user-bubble",
    time: String? = null,
) {
    val colors = McTheme.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 48.dp),
        horizontalArrangement = Arrangement.End,
    ) {
        Column(horizontalAlignment = Alignment.End) {
            Surface(
                modifier = Modifier.testTag(testTag),
                shape = MaterialTheme.shapes.medium,
                color = colors.accent,
            ) {
                Text(
                    text = text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onAccent,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                )
            }
            CoachMessageTime(time)
        }
    }
}

/**
 * One free-text round trip in flow order (ADR 0057 item 2): the question
 * bubble immediately followed by its answer, never floating over content.
 */
@Composable
internal fun FreeExchangeRow(
    exchange: FreeExchange,
    onRetryFreeAnswer: (String) -> Unit,
    modifier: Modifier = Modifier,
    time: String? = null,
    attachment: (@Composable () -> Unit)? = null,
) {
    Column(
        modifier = modifier.testTag("coach-exchange-${exchange.id}"),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        UserBubble(
            text = exchange.question,
            testTag = "coach-user-message",
            time = time,
        )
        when (val answer = exchange.answer) {
            is FreeAnswerUiState.Loading -> CoachTyping(
                modifier = Modifier.testTag("coach-free-typing"),
            )

            is FreeAnswerUiState.Ready -> {
                CoachCollapsibleAnswer(
                    stateKey = exchange.id,
                    texts = answer.texts,
                    testTag = "coach-free-answer",
                    provenance = answer.provenance,
                    time = time,
                    attachment = if (answer.reference.isNotEmpty()) {
                        { CoachReferenceCard(lines = answer.reference) }
                    } else {
                        null
                    },
                )
            }

            is FreeAnswerUiState.Fallback -> {
                CoachBubble(
                    text = answer.copy,
                    testTag = "coach-free-fallback",
                )
                TextButton(
                    onClick = { onRetryFreeAnswer(exchange.id) },
                    modifier = Modifier.testTag("coach-free-retry"),
                ) {
                    Text(text = "Tentar de novo", color = McTheme.colors.accentText)
                }
            }

            FreeAnswerUiState.Attached -> attachment?.invoke()

            FreeAnswerUiState.Idle -> Unit
        }
    }
}

/**
 * Motor-decided numbers for a session answer (ADR 0057): pace and heart-rate
 * reference rendered deterministically — the LLM never writes these digits.
 */
@Composable
internal fun CoachReferenceCard(lines: List<String>, modifier: Modifier = Modifier) {
    if (lines.isEmpty()) return
    CoachAttachment(
        testTag = "coach-reference",
        modifier = modifier,
    ) {
        Text(
            text = CoachSessionReference.TITLE,
            style = MaterialTheme.typography.labelSmall,
            color = McTheme.colors.textTertiary,
        )
        lines.forEach { line ->
            Text(
                text = line,
                style = MaterialTheme.typography.bodyMedium,
                color = McTheme.colors.textPrimary,
            )
        }
    }
}

@Composable
internal fun CoachSystemLine(text: String, modifier: Modifier = Modifier, testTag: String = "coach-system-line") {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = McTheme.colors.textTertiary,
        textAlign = TextAlign.Center,
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .testTag(testTag),
    )
}

@Composable
internal fun CoachTyping(modifier: Modifier = Modifier) {
    val colors = McTheme.colors
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(colors.accent),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "C",
                style = MaterialTheme.typography.bodySmall,
                color = colors.onAccent,
            )
        }
        Surface(
            modifier = Modifier.testTag("coach-typing"),
            shape = MaterialTheme.shapes.medium,
            color = colors.surfaceElevated,
        ) {
            Text(
                text = "digitando…",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textTertiary,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            )
        }
    }
}

/**
 * Quick replies of the Coach tab: at most 3 chips (Fase 3). Every tap
 * is a question or opens a sheet — the reply lands inline in the feed,
 * never floating over it. The composer stays the primary action.
 */
@Composable
internal fun CoachQuickReplies(
    onExplain: () -> Unit,
    onAdjust: () -> Unit,
    onLookBack: () -> Unit,
    aiAvailable: Boolean = true,
    lookBackAvailable: Boolean = false,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier.fillMaxWidth()) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .testTag("coach-quick-replies"),
        ) {
            if (aiAvailable) {
                QuickChip(text = "Por quê?", testTag = "coach-quick-explain", onClick = onExplain)
            }
            QuickChip(text = "Ajustar", testTag = "coach-quick-adjust", onClick = onAdjust)
            if (lookBackAvailable) {
                QuickChip(text = "Olhar pra trás", testTag = "coach-quick-lookback", onClick = onLookBack)
            }
            Spacer(modifier = Modifier.width(40.dp))
        }
        // A fade says "there are more chips" instead of a chip cut off at the edge.
        // It starts at 0.94 so the last chip text stays readable (v3).
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    Brush.horizontalGradient(
                        0f to Color.Transparent,
                        0.94f to Color.Transparent,
                        1f to McTheme.colors.background,
                    ),
                ),
        )
    }
}

@Composable
private fun QuickChip(text: String, testTag: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    FilterChip(
        selected = false,
        onClick = onClick,
        label = { Text(text = text) },
        modifier = modifier.testTag(testTag),
    )
}

@Composable
internal fun CoachHowItWorksSheet(
    onDismiss: () -> Unit,
    onRevoke: () -> Unit = {},
    aiActive: Boolean = false,
    autoAnalyzeRuns: Boolean = true,
    onAutoAnalyzeChange: (Boolean) -> Unit = {},
) {
    val colors = McTheme.colors
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("coach-how-it-works-sheet"),
        title = { Text(text = "Como funciona o Coach") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "As decisões de treino vêm do app; a IA lê e narra, nunca decide. " +
                        "Com o seu consentimento, ela pode consultar sob demanda suas corridas " +
                        "(incluindo pace, FC e parciais), plano, prescrições, check-ins, sono, " +
                        "FC de repouso, HRV, SpO2, provas e o guia do app. Nome, mapa, GPS e arquivo " +
                        "original não são enviados. O proxy não guarda a conversa; o histórico fica " +
                        "neste aparelho e apaga ao desativar a IA.",
                )
                Text(
                    text = if (aiActive) {
                        "IA ativa neste aparelho."
                    } else {
                        "IA desligada neste aparelho — o plano segue igual."
                    },
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Analisar corridas automaticamente",
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.textPrimary,
                        )
                        Text(
                            text = "Usa a IA após cada corrida nova, no máximo uma vez por " +
                                "atividade e três por dia. Pode desligar quando quiser.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary,
                        )
                    }
                    Switch(
                        checked = autoAnalyzeRuns,
                        onCheckedChange = onAutoAnalyzeChange,
                        enabled = aiActive,
                        modifier = Modifier.testTag("coach-auto-analyze-toggle"),
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("coach-how-it-works-close"),
            ) {
                Text(text = "Entendi", color = colors.textPrimary)
            }
        },
        dismissButton = {
            TextButton(
                onClick = {
                    onRevoke()
                    onDismiss()
                },
                modifier = Modifier.testTag("coach-disable"),
            ) {
                Text(text = "Desativar IA", color = colors.danger)
            }
        },
        containerColor = colors.surface,
        titleContentColor = colors.textPrimary,
        textContentColor = colors.textSecondary,
    )
}

@Composable
internal fun CoachComposerHint(modifier: Modifier = Modifier) {
    val colors = McTheme.colors
    Text(
        text = "Ative a IA para digitar e perguntar — ou use as sugestões acima.",
        style = MaterialTheme.typography.bodySmall,
        color = colors.textTertiary,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 4.dp)
            .testTag("coach-composer"),
    )
}

/**
 * Typed input of the Coach tab (ADR 0056/0063).
 *
 * Enabled only with opt-in and a plan context; otherwise the caller keeps
 * the disabled hint. Send target is 48 dp and both nodes expose TalkBack
 * descriptions; the message is parsed and safety-gated on-device, then the
 * sanitized question and engine facts are sent to the model.
 */
@Composable
internal fun CoachComposer(
    value: String,
    onValueChange: (String) -> Unit,
    onSend: () -> Unit,
    modifier: Modifier = Modifier,
    sendEnabled: Boolean = true,
) {
    val colors = McTheme.colors
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier
                .weight(1f)
                .semantics { contentDescription = "Digite sua mensagem para o Coach" }
                .testTag("coach-composer-input"),
            placeholder = { Text(text = "Digite sua mensagem…") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
            keyboardActions = KeyboardActions(onSend = { if (sendEnabled) onSend() }),
            shape = MaterialTheme.shapes.medium,
        )
        IconButton(
            onClick = onSend,
            enabled = sendEnabled,
            modifier = Modifier
                .size(48.dp)
                .semantics { contentDescription = "Enviar mensagem" }
                .testTag("coach-composer-send"),
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.Send,
                contentDescription = null,
                tint = colors.accent,
            )
        }
    }
}
