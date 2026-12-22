package com.meucoach.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.meucoach.core.designsystem.theme.McTheme
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.glass.GlassOptics
import dev.chrisbanes.haze.glass.GlassStyle
import dev.chrisbanes.haze.glass.OpticalSizeValue
import dev.chrisbanes.haze.glass.hazeGlass

/**
 * Liquid glass recipe for the floating bottom bar (ADR 0096).
 *
 * The glass is intentionally opaque-tinted enough to keep labels AA over
 * blurred content and uses only design-system colors: no loose hex, no shadow.
 */
@Composable
internal fun rememberMcLiquidGlassStyle(shape: RoundedCornerShape): GlassStyle {
    val colors = McTheme.colors
    return remember(colors, shape) {
        val outline = colors.borderStrong.copy(alpha = if (colors.isDark) 0.55f else 0.45f)
        val rim = if (colors.isDark) 0.36f else 0.52f
        GlassStyle {
            tint(colors.surfaceElevated.copy(alpha = if (colors.isDark) 0.68f else 0.72f))
            optics(
                GlassOptics.regular.copy(
                    blurRadius = OpticalSizeValue.Fixed(18.dp),
                    refractionStrength = 0.6f,
                    refractionDisplacement = 28.dp,
                ),
            )
            specularIntensity(if (colors.isDark) 0.42f else 0.55f)
            ambientResponse(0.35f)
            edgeSoftness(1.dp)
            edgeOutline(outline, 1.dp, 1f)
            rimHighlight(rim, 1.dp, 0.5f)
            edgeShadow(Color.Transparent)
            chromaticAberrationStrength(0.12f)
            shape(shape)
            fallbackColor(colors.surfaceElevated.copy(alpha = if (colors.isDark) 0.86f else 0.88f))
        }
    }
}

@Composable
internal fun McLiquidGlassSurface(
    hazeState: HazeState?,
    shape: RoundedCornerShape,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val colors = McTheme.colors
    val style = rememberMcLiquidGlassStyle(shape)
    val surfaceModifier = if (hazeState != null) {
        Modifier.hazeGlass(input = HazeInput.Backdrop(hazeState), style = style)
    } else {
        val outline = colors.borderStrong.copy(alpha = if (colors.isDark) 0.55f else 0.45f)
        Modifier
            .clip(shape)
            .background(colors.surfaceElevated.copy(alpha = if (colors.isDark) 0.90f else 0.92f))
            .border(1.dp, outline, shape)
    }
    Box(modifier = modifier.then(surfaceModifier), content = content)
}
