package com.meucoach.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.meucoach.core.designsystem.theme.McPillShape
import com.meucoach.core.designsystem.theme.McTextStyles
import com.meucoach.core.designsystem.theme.McTheme

@Composable
fun McPill(
    text: String,
    modifier: Modifier = Modifier,
    containerColor: Color = McTheme.colors.surfaceInset,
    contentColor: Color = McTheme.colors.textSecondary,
    leadingIcon: ImageVector? = null,
) {
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        androidx.compose.material3.Surface(
            shape = McPillShape,
            color = containerColor,
            contentColor = contentColor,
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (leadingIcon != null) {
                    Icon(
                        imageVector = leadingIcon,
                        contentDescription = null,
                        modifier = Modifier.size(13.dp),
                    )
                }
                Text(text = text)
            }
        }
    }
}

/**
 * Explicit compact variant for inline metadata such as a training zone or load delta.
 *
 * Keeps the label on one line and within the chip height budget (28 dp at 100%,
 * up to 36 dp at 200%) so it never competes with surrounding content. The default
 * [McPill] is unchanged for existing screens. `contentDescription` replaces the
 * visible label for TalkBack, `leadingIcon` can carry direction, and `textStyle`
 * lets numeric metadata opt into tabular figures.
 */
@Composable
fun McCompactPill(
    text: String,
    modifier: Modifier = Modifier,
    containerColor: Color = McTheme.colors.surfaceInset,
    contentColor: Color = McTheme.colors.textSecondary,
    contentDescription: String? = null,
    leadingIcon: ImageVector? = null,
    textStyle: TextStyle = McTextStyles.caption,
) {
    val semantics = if (contentDescription == null) {
        Modifier
    } else {
        Modifier.semantics(mergeDescendants = true) {
            this.contentDescription = contentDescription
        }
    }
    androidx.compose.material3.Surface(
        modifier = modifier
            .then(semantics)
            .heightIn(min = 28.dp),
        shape = McPillShape,
        color = containerColor,
        contentColor = contentColor,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (leadingIcon != null) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    modifier = Modifier.size(13.dp),
                )
                Spacer(modifier = Modifier.width(4.dp))
            }
            Text(
                text = text,
                style = textStyle,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * Dot plus label for session status. Status is metadata, not a selectable badge:
 * the dot carries the tone and the label carries the meaning, so colour is never
 * the only signal.
 */
@Composable
fun McStatusLabel(text: String, color: Color, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(color),
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = text,
            style = McTextStyles.caption,
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun McSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    val colors = McTheme.colors
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall,
            color = colors.textPrimary,
        )
        if (actionLabel != null && onAction != null) {
            TextButton(onClick = onAction) {
                Text(text = actionLabel, color = colors.accentText)
            }
        }
    }
}

@Composable
fun McDivider(modifier: Modifier = Modifier) {
    HorizontalDivider(modifier = modifier, color = McTheme.colors.borderSubtle)
}

@Composable
fun McHorizontalGap(width: Int) {
    Spacer(modifier = Modifier.width(width.dp))
}
