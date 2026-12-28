package com.meucoach.core.designsystem.component

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.meucoach.core.designsystem.theme.McPillShape
import com.meucoach.core.designsystem.theme.McTheme

/**
 * Visible 2dp focus ring (DESIGN_SYSTEM §10). Draws inside the bounds, so the unfocused layout
 * is unchanged. Callers pass `borderStrong` in dark and `accentText` in light: `borderStrong`
 * in light is too faint on light surfaces, and `accentText` in dark is the lima fill itself.
 */
internal fun Modifier.mcFocusRing(focused: Boolean, color: Color, shape: Shape): Modifier =
    if (focused) border(width = 2.dp, color = color, shape = shape) else this

@Composable
fun McPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leadingIcon: ImageVector? = null,
    minHeight: Dp = 56.dp,
    horizontalPadding: Dp = 24.dp,
    loading: Boolean = false,
    loadingTag: String? = null,
) {
    val colors = McTheme.colors
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val focusRingColor = if (colors.isDark) colors.borderStrong else colors.accentText
    Button(
        onClick = onClick,
        modifier = modifier.heightIn(min = minHeight).mcFocusRing(isFocused, focusRingColor, McPillShape),
        enabled = enabled,
        shape = McPillShape,
        colors = ButtonDefaults.buttonColors(
            containerColor = colors.accent,
            contentColor = colors.onAccent,
            disabledContainerColor = colors.surfaceInset,
            disabledContentColor = colors.textTertiary,
        ),
        interactionSource = interactionSource,
        contentPadding = PaddingValues(horizontal = horizontalPadding, vertical = 0.dp),
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ButtonProgressOrIcon(loading = loading, leadingIcon = leadingIcon, loadingTag = loadingTag)
            Text(text = text)
        }
    }
}

@Composable
fun McSecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leadingIcon: ImageVector? = null,
    minHeight: Dp = 56.dp,
    horizontalPadding: Dp = 24.dp,
    loading: Boolean = false,
    loadingTag: String? = null,
) {
    val colors = McTheme.colors
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val focusRingColor = if (colors.isDark) colors.borderStrong else colors.accentText
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.heightIn(min = minHeight).mcFocusRing(isFocused, focusRingColor, McPillShape),
        enabled = enabled,
        shape = McPillShape,
        border = BorderStroke(1.dp, colors.borderStrong),
        colors = ButtonDefaults.outlinedButtonColors(
            contentColor = colors.textPrimary,
            disabledContentColor = colors.textTertiary,
        ),
        interactionSource = interactionSource,
        contentPadding = PaddingValues(horizontal = horizontalPadding, vertical = 0.dp),
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ButtonProgressOrIcon(loading = loading, leadingIcon = leadingIcon, loadingTag = loadingTag)
            Text(text = text)
        }
    }
}

/**
 * Spinner or leading icon of a button; keeps the label stable while loading. The spinner inherits
 * [LocalContentColor] (onAccent/textPrimary), never raw `accent`: lima on a light surface is 1.15:1.
 */
@Composable
private fun ButtonProgressOrIcon(loading: Boolean, leadingIcon: ImageVector?, loadingTag: String?) {
    when {
        loading -> CircularProgressIndicator(
            color = LocalContentColor.current,
            strokeWidth = 2.dp,
            modifier = Modifier
                .size(18.dp)
                .then(if (loadingTag != null) Modifier.testTag(loadingTag) else Modifier),
        )

        leadingIcon != null -> Icon(
            imageVector = leadingIcon,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
        )
    }
}

@Composable
fun McDangerButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leadingIcon: ImageVector? = null,
) {
    val colors = McTheme.colors
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val focusRingColor = if (colors.isDark) colors.borderStrong else colors.accentText
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.heightIn(min = 56.dp).mcFocusRing(isFocused, focusRingColor, McPillShape),
        enabled = enabled,
        shape = McPillShape,
        border = BorderStroke(1.dp, if (enabled) colors.danger else colors.borderSubtle),
        colors = ButtonDefaults.outlinedButtonColors(
            contentColor = colors.danger,
            disabledContentColor = colors.textTertiary,
        ),
        interactionSource = interactionSource,
        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 0.dp),
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (leadingIcon != null) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
            }
            Text(text = text)
        }
    }
}

/**
 * Tertiary text action following UX-HOJE-10.
 *
 * Policy: navigation shows a trailing arrow and uses [McColors.textSecondary];
 * in-place actions hide the arrow and use [McColors.accentText] for affirmative
 * actions or [McColors.textSecondary] for neutral dismissals. Callers in the
 * Hoje tab must also enforce `heightIn(min = 48.dp)` and a consistent alignment
 * per card type (single footer End, multiple footer Start, paired SpaceBetween).
 */
@Composable
fun McTextButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    trailingArrow: Boolean = true,
    enabled: Boolean = true,
    contentColor: Color = McTheme.colors.accentText,
) {
    val colors = McTheme.colors
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val focusRingColor = if (colors.isDark) colors.borderStrong else colors.accentText
    TextButton(
        onClick = onClick,
        modifier = modifier.mcFocusRing(isFocused, focusRingColor, McPillShape),
        enabled = enabled,
        colors = ButtonDefaults.textButtonColors(
            contentColor = contentColor,
            disabledContentColor = colors.textTertiary,
        ),
        interactionSource = interactionSource,
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(text = text)
            if (trailingArrow) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.ArrowForward,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp).testTag("mc-link-arrow"),
                )
            }
        }
    }
}
