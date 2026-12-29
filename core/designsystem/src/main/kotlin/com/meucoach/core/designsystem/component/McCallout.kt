package com.meucoach.core.designsystem.component

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.meucoach.core.designsystem.theme.McShapes
import com.meucoach.core.designsystem.theme.McTheme

/** Tone of [McCallout]; never uses coral (coral is reserved for physiology). */
enum class McCalloutTone {
    ACCENT,
    INFO,
    WARNING,
    SUCCESS,
    DANGER,
}

private data class CalloutColors(val container: Color, val border: Color, val icon: Color)

/**
 * Tonal callout (ADR 0112): 20 dp corners, 1 dp tonal border, optional 20 dp
 * leading icon, `titleMedium` title in `textPrimary`, optional `bodyMedium`
 * body in `textSecondary`, and an optional footer [action] slot (callers pass a
 * 48 dp control). ACCENT uses `accentSoft` with an `accent` border and
 * `accentText` icon; the other tones use `surfaceInset`. INFO stays neutral
 * (`borderSubtle`/`textSecondary`); WARNING, SUCCESS and DANGER tint border and
 * icon with their semantic token. No live region is forced; callers own
 * announcement when the content changes dynamically.
 */
@Composable
fun McCallout(
    title: String,
    body: String? = null,
    modifier: Modifier = Modifier,
    tone: McCalloutTone = McCalloutTone.INFO,
    icon: ImageVector? = null,
    action: (@Composable () -> Unit)? = null,
) {
    val colors = McTheme.colors
    val toneColors = when (tone) {
        McCalloutTone.ACCENT -> CalloutColors(
            container = colors.accentSoft,
            border = colors.accent.copy(alpha = CALLOUT_BORDER_ALPHA),
            icon = colors.accentText,
        )

        McCalloutTone.INFO -> CalloutColors(
            container = colors.surfaceInset,
            border = colors.borderSubtle,
            icon = colors.textSecondary,
        )

        McCalloutTone.WARNING -> CalloutColors(
            container = colors.surfaceInset,
            border = colors.warning.copy(alpha = CALLOUT_BORDER_ALPHA),
            icon = colors.warning,
        )

        McCalloutTone.SUCCESS -> CalloutColors(
            container = colors.surfaceInset,
            border = colors.success.copy(alpha = CALLOUT_BORDER_ALPHA),
            icon = colors.success,
        )

        McCalloutTone.DANGER -> CalloutColors(
            container = colors.surfaceInset,
            border = colors.danger.copy(alpha = CALLOUT_BORDER_ALPHA),
            icon = colors.danger,
        )
    }
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = McShapes.medium,
        color = toneColors.container,
        contentColor = colors.textPrimary,
        border = BorderStroke(1.dp, toneColors.border),
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.Top,
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = toneColors.icon,
                    modifier = Modifier.size(20.dp),
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.textPrimary,
                )
                if (body != null) {
                    Text(
                        text = body,
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary,
                    )
                }
                if (action != null) {
                    Box(modifier = Modifier.padding(top = 8.dp)) {
                        action()
                    }
                }
            }
        }
    }
}

private const val CALLOUT_BORDER_ALPHA = 0.45f
