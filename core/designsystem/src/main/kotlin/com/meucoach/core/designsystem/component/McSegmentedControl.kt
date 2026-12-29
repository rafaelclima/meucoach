package com.meucoach.core.designsystem.component

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.meucoach.core.designsystem.theme.McShapes
import com.meucoach.core.designsystem.theme.McTheme

/**
 * Segmented single-choice control (ADR 0112) for 2–4 mutually exclusive options.
 *
 * The rail sits on `surfaceInset` with a `borderSubtle` outline and `McShapes.small`
 * corners; the selected segment uses `accentSoft` with an `accent` 45% border and
 * `textPrimary` label instead of a solid lima fill. Each segment keeps a 48 dp
 * minimum target, `selectableGroup` semantics and the caller-provided [role]
 * (default `Role.Tab`). At `fontScale >= 1.5` or in containers narrower than
 * 300 dp the segments stack vertically; labels always wrap and are never
 * truncated. Selection color changes respect reduced motion.
 */
@Composable
fun <T> McSegmentedControl(
    options: List<T>,
    selected: T,
    onSelect: (T) -> Unit,
    label: (T) -> String,
    modifier: Modifier = Modifier,
    enabled: (T) -> Boolean = { true },
    optionModifier: (T) -> Modifier = { Modifier },
    role: Role = Role.Tab,
) {
    require(options.size in 2..4) { "McSegmentedControl supports 2 to 4 options" }
    val colors = McTheme.colors
    val fontScale = LocalDensity.current.fontScale
    val forceStack = fontScale >= STACK_FONT_SCALE
    Surface(
        modifier = modifier,
        shape = McShapes.small,
        color = colors.surfaceInset,
        contentColor = colors.textPrimary,
        border = BorderStroke(1.dp, colors.borderSubtle),
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .padding(4.dp)
                .selectableGroup(),
        ) {
            val stacked = forceStack || maxWidth < STACK_BREAKPOINT
            if (stacked) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    options.forEach { option ->
                        McSegment(
                            text = label(option),
                            selected = option == selected,
                            enabled = enabled(option),
                            role = role,
                            onClick = { onSelect(option) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .then(optionModifier(option)),
                        )
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    options.forEach { option ->
                        McSegment(
                            text = label(option),
                            selected = option == selected,
                            enabled = enabled(option),
                            role = role,
                            onClick = { onSelect(option) },
                            modifier = Modifier
                                .weight(1f)
                                .then(optionModifier(option)),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun McSegment(
    text: String,
    selected: Boolean,
    enabled: Boolean,
    role: Role,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = McTheme.colors
    val shape = McShapes.extraSmall
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val reducedMotion = rememberReducedMotion()
    val spec = tween<Color>(durationMillis = if (reducedMotion) 0 else MC_MOTION_FAST_MILLIS)
    val container by animateColorAsState(
        targetValue = if (selected) colors.accentSoft else Color.Transparent,
        animationSpec = spec,
        label = "McSegmentContainer",
    )
    val content by animateColorAsState(
        targetValue = when {
            !enabled -> colors.textTertiary
            selected -> colors.textPrimary
            else -> colors.textSecondary
        },
        animationSpec = spec,
        label = "McSegmentContent",
    )
    val borderColor by animateColorAsState(
        targetValue = when {
            !enabled -> if (selected) colors.borderSubtle else Color.Transparent
            selected -> colors.accent.copy(alpha = ACCENT_BORDER_ALPHA)
            else -> Color.Transparent
        },
        animationSpec = spec,
        label = "McSegmentBorder",
    )
    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(shape)
            .background(container)
            .border(1.dp, borderColor, shape)
            .mcFocusRing(isFocused && enabled, colors.focusRingColor(), shape)
            .selectable(
                selected = selected,
                enabled = enabled,
                role = role,
                interactionSource = interactionSource,
                indication = ripple(),
                onClick = onClick,
            )
            .padding(horizontal = 8.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            color = content,
            textAlign = TextAlign.Center,
        )
    }
}

private val STACK_BREAKPOINT = 300.dp
private const val STACK_FONT_SCALE = 1.5f
private const val ACCENT_BORDER_ALPHA = 0.45f
