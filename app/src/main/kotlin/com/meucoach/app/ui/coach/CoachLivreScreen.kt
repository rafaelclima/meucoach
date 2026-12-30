package com.meucoach.app.ui.coach

import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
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
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import java.time.ZoneId

/**
 * Chat-first surface of the Coach Livre (ADR 0097 §2.4/§2.5/§2.9, plan §7
 * CL-07/UI): one continuous timeline, streaming, tool status, trace
 * "Dados usados" and a multiline composer.
 *
 * Presentation only: no training rule is computed here. Tool names reach the
 * surface only through [CoachLivreLabels]; the partial answer is shown as
 * it streams, and TalkBack announces tool status and conclusion (a polite
 * live region on the finished bubble), never every token.
 *
 * Scrolling follows the WhatsApp model: every access starts at the tail of
 * the conversation (instant snap on the first layout, never an animation
 * across the whole history), streaming/layout growth keeps the tail visible
 * while the user is following it, and a manual drag up releases the follow
 * until the user returns to the bottom or sends again.
 */
@Composable
internal fun CoachLivreFeed(
    state: CoachLivreUiState,
    today: LocalDate,
    zoneId: ZoneId,
    onRetry: () -> Unit,
    onRequestClear: () -> Unit,
    onTodayClick: () -> Unit,
    onTrendsClick: () -> Unit,
    modifier: Modifier = Modifier,
    showFirstOpenTip: Boolean = false,
    onRetryAttachment: () -> Unit = {},
    onOpenRun: (String) -> Unit = {},
    onAnalyzeLastRun: () -> Unit = {},
) {
    val loaded = state.historyLoaded
    val rows = remember(state.messages, zoneId) { computeLivreRows(state.messages, zoneId) }
    val live = state.answer
    val showEmpty = loaded && state.messages.isEmpty() && live is CoachLivreAnswerState.Idle
    val showClear = loaded && state.messages.isNotEmpty()
    val showTip = loaded && showFirstOpenTip
    val done = live as? CoachLivreAnswerState.Done
    val donePersisted = loaded && done != null && state.messages.lastOrNull()?.let { last ->
        last.role == CoachChatRole.ASSISTANT && last.body.trim() == done.text.trim()
    } == true
    val showLive = when (live) {
        CoachLivreAnswerState.Idle -> false
        is CoachLivreAnswerState.Done -> !donePersisted
        else -> true
    }
    val itemCount = (if (showTip) 1 else 0) +
        (if (showEmpty) 1 else 0) +
        (if (showClear) 1 else 0) +
        rows.size +
        (if (showLive) 1 else 0)

    // Non-saveable on purpose: re-entering the tab rebuilds the state and
    // starts again at the tail, as the product requires.
    val listState = remember { LazyListState() }
    var anchored by remember { mutableStateOf(false) }
    var followTail by remember { mutableStateOf(true) }
    var programmaticScroll by remember { mutableStateOf(false) }

    suspend fun snapToTail() {
        val count = listState.layoutInfo.totalItemsCount
        if (count == 0) return
        programmaticScroll = true
        try {
            val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()
            if (lastVisible == null || lastVisible.index < count - 1) {
                listState.scrollToItem(count - 1)
            }
            val info = listState.layoutInfo
            val tail = info.visibleItemsInfo.lastOrNull()
            if (tail != null && tail.index == info.totalItemsCount - 1) {
                val overflow = tail.offset + tail.size - info.viewportEndOffset
                if (overflow > 0) listState.scrollBy(overflow.toFloat())
            }
        } finally {
            // Keep the guard through the frame that applies this snap so our
            // own scroll is never mistaken for a user gesture.
            try {
                withFrameNanos { }
            } finally {
                programmaticScroll = false
            }
        }
    }

    // First positioning: runs once when the history (or an initial live row)
    // is available, instantly, at the real end of the last item.
    LaunchedEffect(loaded, itemCount) {
        if (!loaded) return@LaunchedEffect
        if (itemCount == 0) {
            anchored = true
            return@LaunchedEffect
        }
        if (anchored) return@LaunchedEffect
        snapshotFlow { listState.layoutInfo.totalItemsCount }.first { it >= itemCount }
        followTail = true
        snapToTail()
        anchored = true
    }

    // Follower: reacts to layout growth of the tail (new rows, streaming
    // deltas, attachment/trace expansion, IME resize) while following, and
    // releases the follow when a foreign scroll (gesture or semantics) moves
    // the viewport away. Our own programmatic snaps never release it.
    LaunchedEffect(listState, anchored) {
        if (!anchored) return@LaunchedEffect
        var lastFirstVisible = listState.layoutInfo.visibleItemsInfo.firstOrNull()?.index ?: -1
        snapshotFlow {
            val info = listState.layoutInfo
            val first = info.visibleItemsInfo.firstOrNull()
            val last = info.visibleItemsInfo.lastOrNull()
            listOf(
                info.totalItemsCount,
                first?.index ?: -1,
                last?.index ?: -1,
                last?.offset ?: 0,
                last?.size ?: 0,
                info.viewportEndOffset,
            )
        }.distinctUntilChanged().collect { sig ->
            val total = sig[0]
            if (total == 0) return@collect
            val firstIndex = sig[1]
            val lastIndex = sig[2]
            val lastOffset = sig[3]
            val lastSize = sig[4]
            val viewportEnd = sig[5]
            val firstChanged = firstIndex != lastFirstVisible
            val userScrolling = listState.isScrollInProgress && !programmaticScroll
            lastFirstVisible = firstIndex
            if (firstChanged && !programmaticScroll) {
                followTail = !listState.canScrollForward
                return@collect
            }
            if (userScrolling) {
                followTail = false
                return@collect
            }
            if (!followTail) return@collect
            val tailHidden = lastIndex < total - 1
            val overflow = if (tailHidden) 0 else lastOffset + lastSize - viewportEnd
            if (tailHidden || overflow > 0) snapToTail()
        }
    }

    // Drag gestures release the follow; returning to the bottom re-engages it.
    LaunchedEffect(listState) {
        listState.interactionSource.interactions.collect { interaction ->
            if (interaction is DragInteraction.Start) followTail = false
        }
    }
    LaunchedEffect(listState) {
        snapshotFlow { listState.canScrollForward }
            .distinctUntilChanged()
            .collect { canForward ->
                if (!canForward) followTail = true
            }
    }

    val lastMessage = state.messages.lastOrNull()
    LaunchedEffect(lastMessage?.id) {
        if (loaded && anchored && lastMessage?.role == CoachChatRole.USER) {
            followTail = true
            snapToTail()
        }
    }
    LaunchedEffect(state.isAnswering) {
        if (loaded && anchored && state.isAnswering) {
            followTail = true
            snapToTail()
        }
    }

    LazyColumn(
        state = listState,
        modifier = modifier
            .graphicsLayer { alpha = if (anchored) 1f else 0f }
            .testTag("coach-livre-feed"),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
    ) {
        if (showTip) {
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
                        onClick = onRequestClear,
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
        items(
            count = rows.size,
            key = { index -> rows[index].key },
            contentType = { index -> rows[index].contentType },
        ) { index ->
            when (val row = rows[index]) {
                is LivreRow.Divider -> CoachDateDivider(text = CoachLivreLabels.dayLabel(row.date, today))

                is LivreRow.Message -> LivreMessageRow(
                    message = row.message,
                    zoneId = zoneId,
                    modifier = Modifier.testTag("coach-livre-row-${row.message.id}"),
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
}

@Composable
internal fun CoachLivreClearDialog(onConfirm: () -> Unit, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = modifier.testTag("coach-livre-clear-dialog"),
        title = { Text(text = "Apagar a conversa?") },
        text = {
            Text(
                text = "As mensagens desta conversa serão removidas deste aparelho. " +
                    "Treinos, perfil e check-ins não serão alterados.",
            )
        },
        confirmButton = {
            TextButton(
                onClick = onConfirm,
                modifier = Modifier.testTag("coach-livre-clear-confirm"),
            ) {
                Text(text = "Apagar conversa", color = McTheme.colors.danger)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("coach-livre-clear-cancel"),
            ) {
                Text(text = "Cancelar", color = McTheme.colors.textPrimary)
            }
        },
        containerColor = McTheme.colors.surface,
        titleContentColor = McTheme.colors.textPrimary,
        textContentColor = McTheme.colors.textSecondary,
    )
}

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
    val contentType: String

    data class Divider(val date: LocalDate) : LivreRow {
        override val key: String get() = "livre-day-$date"
        override val contentType: String get() = "livre-divider"
    }

    data class Message(val message: CoachLivreMessage) : LivreRow {
        override val key: String get() = "livre-msg-${message.id}"
        override val contentType: String get() = "livre-message-${message.role.name}"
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
    val formatted = remember(text) { livreMarkdown(text) }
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
                text = formatted,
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
        modifier = modifier
            .fillMaxWidth()
            .testTag("coach-livre-live-row"),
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
    answering: Boolean,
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
                        tint = colors.accentText,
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
                        tint = if (draft.isNotBlank()) colors.accentText else colors.textTertiary,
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
    onRequestClear: () -> Unit,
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
                onClick = onRequestClear,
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
