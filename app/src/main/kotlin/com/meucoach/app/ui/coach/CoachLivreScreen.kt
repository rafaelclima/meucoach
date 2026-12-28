package com.meucoach.app.ui.coach

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.meucoach.app.R
import com.meucoach.app.firstrun.FirstRunTipIds
import com.meucoach.app.ui.firstrun.FirstRunTipCard
import com.meucoach.core.designsystem.theme.McTheme
import com.meucoach.core.domain.coach.chat.CoachChatRole
import com.meucoach.core.domain.coach.chat.CoachTraceEntry
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import java.time.LocalDate
import java.time.ZoneId

/**
 * Chat-first surface of the Coach Livre (ADR 0097 §2.4/§2.5/§2.9, plan §7
 * CL-07/UI): one continuous timeline, streaming, tool status, trace
 * "Dados usados" and a multiline composer. Rendered by `CoachScreen` only
 * while the migration flag is on; the legacy feed stays untouched flag-off.
 *
 * Presentation only: no training rule is computed here. Tool names reach the
 * surface only through [CoachLivreLabels]; the partial answer is shown as
 * it streams, and TalkBack announces tool status and conclusion (a polite
 * live region on the finished bubble), never every token.
 */
@Composable
internal fun CoachLivreFeed(
    state: CoachLivreUiState,
    today: LocalDate,
    zoneId: ZoneId,
    onRetry: () -> Unit,
    onClear: () -> Unit,
    onTodayClick: () -> Unit,
    onTrendsClick: () -> Unit,
    modifier: Modifier = Modifier,
    showFirstOpenTip: Boolean = false,
    onRetryAttachment: () -> Unit = {},
    onOpenRun: (String) -> Unit = {},
    onAnalyzeLastRun: () -> Unit = {},
) {
    val rows = computeLivreRows(state.messages, zoneId)
    val live = state.answer
    val showEmpty = state.messages.isEmpty() && live is CoachLivreAnswerState.Idle
    val showClear = state.messages.isNotEmpty()
    val done = live as? CoachLivreAnswerState.Done
    val donePersisted = done != null && state.messages.lastOrNull()?.let { last ->
        last.role == CoachChatRole.ASSISTANT && last.body.trim() == done.text.trim()
    } == true
    val showLive = when (live) {
        CoachLivreAnswerState.Idle -> false
        is CoachLivreAnswerState.Done -> !donePersisted
        else -> true
    }
    val itemCount = (if (showFirstOpenTip) 1 else 0) +
        (if (showEmpty) 1 else 0) +
        (if (showClear) 1 else 0) +
        rows.size +
        (if (showLive) 1 else 0)

    val listState = rememberLazyListState()
    var stickToBottom by rememberSaveable { mutableStateOf(true) }
    LaunchedEffect(listState) {
        snapshotFlow { listState.canScrollForward to listState.isScrollInProgress }
            .distinctUntilChanged()
            .collectLatest { (canForward, inProgress) ->
                when {
                    !canForward -> stickToBottom = true
                    inProgress -> stickToBottom = false
                }
            }
    }
    LaunchedEffect(itemCount, live) {
        if (stickToBottom && itemCount > 0) {
            listState.animateScrollToItem(itemCount - 1)
        }
    }

    var confirmingClear by rememberSaveable { mutableStateOf(false) }

    LazyColumn(
        state = listState,
        modifier = modifier.testTag("coach-livre-feed"),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
    ) {
        if (showFirstOpenTip) {
            item(key = "livre-tip") {
                FirstRunTipCard(
                    tipId = FirstRunTipIds.COACH_FIRST_OPEN,
                    title = stringResource(R.string.tour_tip_coach_first_open_title),
                    body = stringResource(R.string.tour_tip_coach_first_open_body),
                )
            }
        }
        if (showEmpty) {
            item(key = "livre-empty") {
                CoachLivreEmpty(
                    athleteName = state.athleteName,
                    onTodayClick = onTodayClick,
                    onTrendsClick = onTrendsClick,
                )
            }
        }
        if (showClear) {
            item(key = "livre-clear-row") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    TextButton(
                        onClick = { confirmingClear = true },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .semantics { contentDescription = "Apagar conversa do Coach Livre" }
                            .testTag("coach-livre-clear"),
                    ) {
                        Text(text = "Apagar conversa", color = McTheme.colors.danger)
                    }
                }
            }
        }
        // The current exchange's deterministic attachment (CL-06) sits under
        // its answer exactly once: in the live row while streaming, then
        // under the persisted ASSISTANT once `Done` has been saved (the same
        // dedup that suppresses the live `Done` bubble).
        val attachmentTargetId = if (donePersisted) {
            state.messages.lastOrNull()?.takeIf { it.role == CoachChatRole.ASSISTANT }?.id
        } else {
            null
        }
        items(rows.size, key = { index -> rows[index].key }) { index ->
            when (val row = rows[index]) {
                is LivreRow.Divider -> CoachDateDivider(text = CoachLivreLabels.dayLabel(row.date, today))

                is LivreRow.Message -> LivreMessageRow(
                    message = row.message,
                    zoneId = zoneId,
                    announceConclusion = index == rows.size - 1 &&
                        row.message.role == CoachChatRole.ASSISTANT,
                    attachment = state.attachment.takeIf { row.message.id == attachmentTargetId },
                    onRetryAttachment = onRetryAttachment,
                    onOpenRun = onOpenRun,
                    onTodayClick = onTodayClick,
                    onTrendsClick = onTrendsClick,
                    onAnalyzeLastRun = onAnalyzeLastRun,
                )
            }
        }
        if (showLive) {
            item(key = "livre-live") {
                CoachLivreLiveRow(
                    answer = live,
                    onRetry = onRetry,
                    attachment = state.attachment.takeUnless {
                        live is CoachLivreAnswerState.Cancelled || live is CoachLivreAnswerState.Error
                    },
                    onRetryAttachment = onRetryAttachment,
                    onOpenRun = onOpenRun,
                    onTodayClick = onTodayClick,
                    onTrendsClick = onTrendsClick,
                    onAnalyzeLastRun = onAnalyzeLastRun,
                )
            }
        }
    }

    if (confirmingClear) {
        AlertDialog(
            onDismissRequest = { confirmingClear = false },
            modifier = Modifier.testTag("coach-livre-clear-dialog"),
            title = { Text(text = "Apagar a conversa?") },
            text = {
                Text(
                    text = "As mensagens desta conversa serão removidas deste aparelho. " +
                        "Treinos, perfil e check-ins não serão alterados.",
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmingClear = false
                        onClear()
                    },
                    modifier = Modifier.testTag("coach-livre-clear-confirm"),
                ) {
                    Text(text = "Apagar conversa", color = McTheme.colors.danger)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmingClear = false }) {
                    Text(text = "Cancelar", color = McTheme.colors.textPrimary)
                }
            },
            containerColor = McTheme.colors.surface,
            titleContentColor = McTheme.colors.textPrimary,
            textContentColor = McTheme.colors.textSecondary,
        )
    }
}

@Composable
private fun computeLivreRows(messages: List<CoachLivreMessage>, zoneId: ZoneId): List<LivreRow> {
    var lastDate: LocalDate? = null
    val rows = mutableListOf<LivreRow>()
    messages.forEach { message ->
        val date = message.createdAt.atZone(zoneId).toLocalDate()
        if (date != lastDate) {
            rows += LivreRow.Divider(date)
            lastDate = date
        }
        rows += LivreRow.Message(message)
    }
    return rows
}

private sealed interface LivreRow {
    val key: String

    data class Divider(val date: LocalDate) : LivreRow {
        override val key: String get() = "livre-day-$date"
    }

    data class Message(val message: CoachLivreMessage) : LivreRow {
        override val key: String get() = "livre-msg-${message.id}"
    }
}

@Composable
private fun CoachLivreEmpty(
    athleteName: String?,
    onTodayClick: () -> Unit,
    onTrendsClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = McTheme.colors
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 24.dp)
            .testTag("coach-livre-empty"),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        CoachBubble(
            text = CoachLivreLabels.greeting(athleteName),
            testTag = "coach-livre-greeting",
        )
        Text(
            text = CoachLivreLabels.EMPTY_HINT,
            style = MaterialTheme.typography.bodySmall,
            color = colors.textSecondary,
            modifier = Modifier.padding(horizontal = 4.dp),
        )
        // Quiet shortcuts only while the conversation is empty; the bottom
        // bar keeps Hoje/Corridas/Tendências/Saúde reachable afterwards.
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(
                onClick = onTodayClick,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("coach-livre-shortcut-today"),
            ) {
                Text(text = "Hoje", color = colors.accentText)
            }
            TextButton(
                onClick = onTrendsClick,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("coach-livre-shortcut-trends"),
            ) {
                Text(text = "Tendências", color = colors.accentText)
            }
        }
    }
}

@Composable
private fun LivreMessageRow(
    message: CoachLivreMessage,
    zoneId: ZoneId,
    announceConclusion: Boolean,
    modifier: Modifier = Modifier,
    attachment: CoachLivreAttachmentState? = null,
    onRetryAttachment: () -> Unit = {},
    onOpenRun: (String) -> Unit = {},
    onTodayClick: () -> Unit = {},
    onTrendsClick: () -> Unit = {},
    onAnalyzeLastRun: () -> Unit = {},
) {
    val time = CoachLivreLabels.time(message.createdAt, zoneId)
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        when (message.role) {
            CoachChatRole.USER -> UserBubble(
                text = message.body,
                testTag = "coach-livre-user-${message.id}",
                time = time,
            )

            CoachChatRole.ASSISTANT -> {
                CoachLivreBubble(
                    text = message.body,
                    testTag = "coach-livre-assistant-${message.id}",
                    announce = announceConclusion,
                )
                CoachLivreTrace(
                    trace = message.trace,
                    factsTruncated = false,
                    stateKey = message.id,
                )
                CoachProvenanceBadge(message.provenance)
                CoachMessageTimeLine(time)
                attachment?.let { current ->
                    CoachLivreAttachmentRow(
                        attachment = current,
                        onRetryAttachment = onRetryAttachment,
                        onOpenRun = onOpenRun,
                        onToday = onTodayClick,
                        onTrends = onTrendsClick,
                        onAnalyzeLastRun = onAnalyzeLastRun,
                    )
                }
            }

            CoachChatRole.SUMMARY -> Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp)
                    .testTag("coach-livre-summary-${message.id}"),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                // Context of the previous conversation, never a spoken fact.
                Text(
                    text = "Resumo da conversa",
                    style = MaterialTheme.typography.labelSmall,
                    color = McTheme.colors.textTertiary,
                )
                Text(
                    text = message.body,
                    style = MaterialTheme.typography.bodySmall,
                    color = McTheme.colors.textSecondary,
                )
            }
        }
    }
}

@Composable
private fun CoachMessageTimeLine(time: String) {
    Text(
        text = time,
        style = MaterialTheme.typography.labelSmall,
        color = McTheme.colors.textTertiary,
        modifier = Modifier
            .padding(start = 2.dp)
            .testTag("coach-livre-time"),
    )
}

/**
 * One full coach message (no 160-char bubble split): paragraphs and light
 * markdown. [announce] puts a polite live region on the bubble so TalkBack
 * speaks the conclusion once, without announcing streaming tokens.
 */
@Composable
internal fun CoachLivreBubble(
    text: String,
    testTag: String,
    modifier: Modifier = Modifier,
    announce: Boolean = false,
) {
    val colors = McTheme.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(end = 24.dp),
    ) {
        Surface(
            modifier = Modifier
                .weight(1f, fill = false)
                .semantics(mergeDescendants = true) {
                    if (announce) liveRegion = LiveRegionMode.Polite
                }
                .testTag(testTag),
            shape = MaterialTheme.shapes.medium,
            color = colors.surfaceElevated,
        ) {
            Text(
                text = livreMarkdown(text),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textPrimary,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            )
        }
    }
}

/**
 * "Dados usados nesta resposta" (D-11): closed by default; expanded it
 * lists only tool + count + period bucket from the trace, never raw values.
 */
@Composable
internal fun CoachLivreTrace(
    trace: List<CoachTraceEntry>,
    factsTruncated: Boolean,
    stateKey: String,
    modifier: Modifier = Modifier,
) {
    var expanded by rememberSaveable(stateKey) { mutableStateOf(false) }
    val colors = McTheme.colors
    Column(modifier = modifier.testTag("coach-livre-trace-$stateKey")) {
        TextButton(
            onClick = { expanded = !expanded },
            modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag("coach-livre-trace-toggle-$stateKey"),
        ) {
            Text(
                text = if (expanded) "Ocultar dados usados" else CoachLivreLabels.TRACE_TITLE,
                color = colors.textSecondary,
            )
        }
        if (expanded) {
            Column(
                modifier = Modifier.padding(start = 6.dp, bottom = 4.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                if (trace.isEmpty()) {
                    Text(
                        text = CoachLivreLabels.TRACE_EMPTY,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary,
                        modifier = Modifier.testTag("coach-livre-trace-empty-$stateKey"),
                    )
                } else {
                    val tabular = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum")
                    trace.forEach { entry ->
                        Text(
                            text = CoachLivreLabels.traceLine(entry),
                            style = tabular,
                            color = colors.textSecondary,
                            modifier = Modifier.testTag("coach-livre-trace-entry-$stateKey-${entry.tool}"),
                        )
                    }
                }
                if (factsTruncated) {
                    Text(
                        text = CoachLivreLabels.TRACE_TRUNCATED,
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textTertiary,
                        modifier = Modifier.testTag("coach-livre-trace-truncated-$stateKey"),
                    )
                }
            }
        }
    }
}

@Composable
private fun CoachLivreLiveRow(
    answer: CoachLivreAnswerState,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    attachment: CoachLivreAttachmentState? = null,
    onRetryAttachment: () -> Unit = {},
    onOpenRun: (String) -> Unit = {},
    onTodayClick: () -> Unit = {},
    onTrendsClick: () -> Unit = {},
    onAnalyzeLastRun: () -> Unit = {},
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        when (answer) {
            CoachLivreAnswerState.Idle -> Unit

            CoachLivreAnswerState.Preparing -> CoachLivreStatus(
                text = CoachLivreLabels.PREPARING,
                testTag = "coach-livre-preparing",
            )

            is CoachLivreAnswerState.Planning -> CoachLivreStatus(
                text = CoachLivreLabels.PLANNING,
                testTag = "coach-livre-planning",
            )

            is CoachLivreAnswerState.ConsultingTool -> CoachLivreStatus(
                text = CoachLivreLabels.consulting(answer.tool),
                testTag = "coach-livre-tool",
            )

            is CoachLivreAnswerState.Generating -> {
                if (answer.partialText.isBlank()) {
                    CoachLivreStatus(
                        text = "Escrevendo…",
                        testTag = "coach-livre-generating",
                    )
                } else {
                    CoachLivreBubble(
                        text = answer.partialText,
                        testTag = "coach-livre-streaming",
                    )
                }
            }

            is CoachLivreAnswerState.Done -> {
                CoachLivreBubble(
                    text = answer.text,
                    testTag = "coach-livre-done",
                    announce = true,
                )
                CoachLivreTrace(
                    trace = answer.trace,
                    factsTruncated = answer.factsTruncated,
                    stateKey = "done",
                )
            }

            CoachLivreAnswerState.Cancelled -> Column(
                modifier = Modifier.testTag("coach-livre-cancelled"),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = CoachLivreLabels.CANCELLED,
                    style = MaterialTheme.typography.bodyMedium,
                    color = McTheme.colors.textSecondary,
                )
                CoachLivreRetryButton(onRetry)
            }

            is CoachLivreAnswerState.Error -> Column(
                modifier = Modifier
                    .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }
                    .testTag("coach-livre-error"),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = CoachLivreLabels.errorCopy(answer.kind),
                    style = MaterialTheme.typography.bodyMedium,
                    color = McTheme.colors.textSecondary,
                )
                CoachLivreRetryButton(onRetry)
            }
        }
        attachment?.let { current ->
            CoachLivreAttachmentRow(
                attachment = current,
                onRetryAttachment = onRetryAttachment,
                onOpenRun = onOpenRun,
                onToday = onTodayClick,
                onTrends = onTrendsClick,
                onAnalyzeLastRun = onAnalyzeLastRun,
            )
        }
    }
}

@Composable
private fun CoachLivreRetryButton(onRetry: () -> Unit) {
    TextButton(
        onClick = onRetry,
        modifier = Modifier
            .heightIn(min = 48.dp)
            .testTag("coach-livre-retry"),
    ) {
        Text(text = "Tentar de novo", color = McTheme.colors.accentText)
    }
}

/** Quiet status bubble; politely announced once (tool start / conclusion). */
@Composable
private fun CoachLivreStatus(text: String, testTag: String, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {
                liveRegion = LiveRegionMode.Polite
                contentDescription = text
            }
            .testTag(testTag),
    ) {
        CoachBubble(text = text, testTag = "$testTag-bubble")
    }
}

/**
 * Multiline composer of the Coach Livre: send/stop, optional fixed quick
 * prompts and "Ajustar semana" (deterministic replan sheets, never a model
 * write). No parser and no character cap — blank never sends.
 */
@Composable
internal fun CoachLivreComposerBar(
    state: CoachLivreUiState,
    onSend: (String) -> Unit,
    onCancel: () -> Unit,
    onAdjustClick: () -> Unit,
    modifier: Modifier = Modifier,
    initialDraft: String? = null,
    onInitialDraftConsumed: () -> Unit = {},
) {
    var draft by rememberSaveable { mutableStateOf("") }
    // A6 bridge from Hoje: pre-fill only — sending stays an explicit user act.
    LaunchedEffect(initialDraft) {
        if (!initialDraft.isNullOrBlank()) {
            draft = initialDraft
            onInitialDraftConsumed()
        }
    }
    val answering = state.isAnswering
    val colors = McTheme.colors

    fun sendDraft() {
        val text = draft.trim()
        if (text.isEmpty() || answering) return
        onSend(text)
        draft = ""
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("coach-livre-input-bar"),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (!answering) {
            CoachLivreQuickPromptsRow(
                onPrompt = { onSend(it) },
                onAdjustClick = onAdjustClick,
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedTextField(
                value = draft,
                onValueChange = { draft = it },
                modifier = Modifier
                    .weight(1f)
                    .semantics { contentDescription = "Digite sua mensagem para o Coach" }
                    .testTag("coach-livre-input"),
                placeholder = { Text(text = "Digite sua mensagem…") },
                minLines = 1,
                maxLines = 4,
                shape = MaterialTheme.shapes.medium,
            )
            if (answering) {
                IconButton(
                    onClick = onCancel,
                    modifier = Modifier
                        .size(48.dp)
                        .semantics { contentDescription = "Parar resposta" }
                        .testTag("coach-livre-stop"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Stop,
                        contentDescription = null,
                        tint = colors.accent,
                    )
                }
            } else {
                IconButton(
                    onClick = { sendDraft() },
                    enabled = draft.isNotBlank(),
                    modifier = Modifier
                        .size(48.dp)
                        .semantics { contentDescription = "Enviar mensagem" }
                        .testTag("coach-livre-send"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Send,
                        contentDescription = null,
                        tint = colors.accent,
                    )
                }
            }
        }
    }
}

@Composable
private fun CoachLivreQuickPromptsRow(
    onPrompt: (String) -> Unit,
    onAdjustClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .testTag("coach-livre-quick-prompts"),
    ) {
        LivreQuickChip("Minha semana", "coach-livre-quick-explain") {
            onPrompt(CoachLivreQuickPrompts.EXPLAIN_WEEK)
        }
        LivreQuickChip("Semana passada", "coach-livre-quick-review") {
            onPrompt(CoachLivreQuickPrompts.REVIEW_WEEK)
        }
        LivreQuickChip("Última corrida", "coach-livre-quick-last-run") {
            onPrompt(CoachLivreQuickPrompts.LAST_RUN)
        }
        LivreQuickChip("Treino de hoje", "coach-livre-quick-apply-today") {
            onPrompt(CoachLivreQuickPrompts.APPLY_TODAY)
        }
        LivreQuickChip("Minha evolução", "coach-livre-quick-progress") {
            onPrompt(CoachLivreQuickPrompts.PROGRESS)
        }
        LivreQuickChip("Ajustar semana", "coach-livre-quick-adjust") {
            onAdjustClick()
        }
    }
}

@Composable
private fun LivreQuickChip(text: String, testTag: String, onClick: () -> Unit) {
    FilterChip(
        selected = false,
        onClick = onClick,
        label = { Text(text = text) },
        modifier = Modifier.testTag(testTag),
    )
}

/**
 * How-it-works sheet of the Coach Livre: read-only consultations, no writes,
 * conversation kept until deleted, and the engine/cloud-send choice from
 * Dados e serviços (neutral: never claims local-only when cloud is active).
 */
@Composable
internal fun CoachLivreHowItWorksSheet(
    onDismiss: () -> Unit,
    onClearConversation: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = McTheme.colors
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = modifier.testTag("coach-livre-how-it-works-sheet"),
        title = { Text(text = "Como funciona o Coach") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "O Coach lê seus dados locais (corridas, plano, check-ins, sono e " +
                        "provas) por consultas somente leitura e responde em texto livre. Ele " +
                        "nunca altera seu plano — ajustes passam pelas telas de confirmação, " +
                        "com desfazer.",
                )
                Text(
                    text = "No modo Preferir no aparelho, nada sai do aparelho. No modo " +
                        "Automático com a nuvem ativada em Dados e serviços, a pergunta, a " +
                        "conversa, o contexto do dia sem seu nome e os resultados dessas " +
                        "consultas são enviados à DeepSeek via proxy; a retenção no provedor " +
                        "é desconhecida.",
                )
                Text(
                    text = "A conversa fica guardada neste aparelho até você apagar. O Coach " +
                        "é uma IA: pode errar e não substitui um profissional de saúde.",
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("coach-livre-info-close"),
            ) {
                Text(text = "Entendi", color = colors.textPrimary)
            }
        },
        dismissButton = {
            TextButton(
                onClick = {
                    onClearConversation()
                    onDismiss()
                },
                modifier = Modifier.testTag("coach-livre-info-clear"),
            ) {
                Text(text = "Apagar conversa", color = colors.danger)
            }
        },
        containerColor = colors.surface,
        titleContentColor = colors.textPrimary,
        textContentColor = colors.textSecondary,
    )
}

/**
 * Light markdown for Coach Livre answers: paragraphs, `**bold**`, inline
 * code, `#` headings (shown bold without the marker) and `-`/`*` bullets
 * normalized to `•`. Unclosed markers stay literal; no HTML, no links.
 */
internal fun livreMarkdown(text: String): AnnotatedString = buildAnnotatedString {
    val lines = text.replace("\r\n", "\n").split("\n")
    lines.forEachIndexed { index, rawLine ->
        if (index > 0) append("\n")
        val line = rawLine.trimEnd()
        when {
            line.startsWith("## ") -> withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                appendInline(line.drop(3))
            }

            line.startsWith("# ") -> withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                appendInline(line.drop(2))
            }

            line.startsWith("- ") -> {
                append("• ")
                appendInline(line.drop(2))
            }

            line.startsWith("* ") -> {
                append("• ")
                appendInline(line.drop(2))
            }

            else -> appendInline(line)
        }
    }
}

private fun AnnotatedString.Builder.appendInline(text: String) {
    var index = 0
    while (index < text.length) {
        when {
            text.startsWith("**", index) -> {
                val end = text.indexOf("**", index + 2)
                if (end > index + 2) {
                    withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                        append(text.substring(index + 2, end))
                    }
                    index = end + 2
                } else {
                    append("**")
                    index += 2
                }
            }

            text[index] == '`' -> {
                val end = text.indexOf('`', index + 1)
                if (end > index + 1) {
                    withStyle(SpanStyle(fontFamily = FontFamily.Monospace)) {
                        append(text.substring(index + 1, end))
                    }
                    index = end + 1
                } else {
                    append('`')
                    index += 1
                }
            }

            else -> {
                append(text[index])
                index += 1
            }
        }
    }
}
