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
