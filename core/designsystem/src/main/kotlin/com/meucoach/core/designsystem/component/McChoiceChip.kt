package com.meucoach.core.designsystem.component

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.meucoach.core.designsystem.theme.McShapes
import com.meucoach.core.designsystem.theme.McTheme

/**
 * Selectable choice chip (ADR 0112), replacing Material `FilterChip` and the
 * one-off `StudioPill` in screens.
 *
 * Visual: 48 dp minimum target, `McShapes.small` corners, `McShapes` language.
 * Selected uses `accentSoft` + `accent` 45% border + `textPrimary` content
 * (never a solid lima fill); unselected uses `surfaceInset` + `borderSubtle` +
 * `textSecondary`; disabled keeps the container honest with `textTertiary` and
 * a subtle border. [showCheck] adds a 16 dp check (never colour alone).
 *
 * Semantics: `selected` plus [role]; the default `Role.RadioButton` is for
 * single-choice groups (wrap in `selectableGroup()`). For multi-select groups
 * pass `Role.Checkbox` and usually `showCheck = true`.
 */
@Composable
fun McChoiceChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    showCheck: Boolean = false,
    role: Role = Role.RadioButton,
) {
    val colors = McTheme.colors
    val shape = McShapes.small
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val reducedMotion = rememberReducedMotion()
    val spec = tween<Color>(durationMillis = if (reducedMotion) 0 else MC_MOTION_FAST_MILLIS)
    val container by animateColorAsState(
        targetValue = if (selected) colors.accentSoft else colors.surfaceInset,
        animationSpec = spec,
        label = "McChoiceChipContainer",
    )
    val content by animateColorAsState(
        targetValue = when {
            !enabled -> colors.textTertiary
            selected -> colors.textPrimary
            else -> colors.textSecondary
        },
        animationSpec = spec,
        label = "McChoiceChipContent",
    )
    val border by animateColorAsState(
        targetValue = if (selected && enabled) {
            colors.accent.copy(alpha = CHIP_ACCENT_BORDER_ALPHA)
        } else {
            colors.borderSubtle
        },
        animationSpec = spec,
        label = "McChoiceChipBorder",
    )
    Row(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(shape)
            .background(container)
            .border(1.dp, border, shape)
            .mcFocusRing(isFocused && enabled, colors.focusRingColor(), shape)
            .selectable(
                selected = selected,
                enabled = enabled,
                role = role,
                interactionSource = interactionSource,
                indication = ripple(),
                onClick = onClick,
            )
            .padding(horizontal = 14.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (showCheck && selected) {
            Icon(
                imageVector = Icons.Outlined.Check,
                contentDescription = null,
                tint = content,
                modifier = Modifier.size(16.dp),
            )
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            color = content,
        )
    }
}

private const val CHIP_ACCENT_BORDER_ALPHA = 0.45f
