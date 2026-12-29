package com.meucoach.app.ui.trends

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.meucoach.core.designsystem.component.McChoiceChip
import com.meucoach.core.designsystem.theme.McColors

/**
 * Single-choice comparison chip backed by the source-owned [McChoiceChip]
 * (ADR 0112). Keeps the 48 dp target, selected semantics and caller test tags.
 */
@Composable
internal fun ComparisonChoiceChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    McChoiceChip(
        text = label,
        selected = selected,
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
    )
}

/** Lime is the dark-theme highlight; on light surfaces the darker accent text keeps contrast. */
internal fun periodHighlightB(colors: McColors): Color = if (colors.isDark) colors.accent else colors.accentText

internal fun periodHighlightA(colors: McColors): Color = colors.lavender
