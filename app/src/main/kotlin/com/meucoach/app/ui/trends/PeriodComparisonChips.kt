package com.meucoach.app.ui.trends

import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.meucoach.core.designsystem.theme.McColors
import com.meucoach.core.designsystem.theme.McTheme

/**
 * Brand pill for presets and chart metrics. Keeps a 48 dp touch target and the
 * same selected palette already used by the Trends period filter.
 */
@Composable
internal fun ComparisonChoiceChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val colors = McTheme.colors
    FilterChip(
        selected = selected,
        enabled = enabled,
        onClick = onClick,
        label = { Text(text = label) },
        modifier = modifier.heightIn(min = 48.dp),
        shape = RoundedCornerShape(12.dp),
        colors = FilterChipDefaults.filterChipColors(
            containerColor = colors.surfaceInset,
            labelColor = colors.textSecondary,
            selectedContainerColor = colors.accentSoft,
            selectedLabelColor = colors.accentText,
        ),
        border = FilterChipDefaults.filterChipBorder(
            enabled = true,
            selected = selected,
            borderColor = colors.borderSubtle,
            selectedBorderColor = colors.accent.copy(alpha = 0.5f),
        ),
    )
}

/** Lime is the dark-theme highlight; on light surfaces the darker accent text keeps contrast. */
internal fun periodHighlightB(colors: McColors): Color = if (colors.isDark) colors.accent else colors.accentText

internal fun periodHighlightA(colors: McColors): Color = colors.lavender
