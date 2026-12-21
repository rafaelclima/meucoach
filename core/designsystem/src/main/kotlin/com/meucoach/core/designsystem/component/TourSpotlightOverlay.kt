package com.meucoach.core.designsystem.component

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.meucoach.core.designsystem.theme.McTheme
import kotlin.math.roundToInt

/**
 * Guided-tour layer over the real UI: a `bg/base` scrim at 65% with a
 * rounded cutout ringed in accent (2 dp) around [anchorRect] (window
 * coordinates), and a [TourCalloutCard] anchored above or below the cutout,
 * clamped to 20 dp margins. Touches on the scrim are consumed and never
 * advance the tour.
 */
@Composable
fun TourSpotlightOverlay(
    anchorRect: Rect,
    title: String,
    body: String,
    primaryLabel: String,
    onPrimaryClick: () -> Unit,
    modifier: Modifier = Modifier,
    onSkipAll: (() -> Unit)? = null,
    skipAllLabel: String? = null,
) {
    val colors = McTheme.colors
    var windowOrigin by remember { mutableStateOf(Offset.Zero) }
    var calloutWidthPx by remember { mutableIntStateOf(0) }
    var calloutHeightPx by remember { mutableIntStateOf(0) }
    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .onGloballyPositioned { windowOrigin = it.positionInWindow() }
            .testTag("tour-spotlight-overlay"),
    ) {
        val density = LocalDensity.current
        val relative = anchorRect.translate(-windowOrigin.x, -windowOrigin.y)
        val marginPx = with(density) { 20.dp.toPx() }
        val gapPx = with(density) { 12.dp.toPx() }
        val inflatePx = with(density) { 6.dp.toPx() }
        val cornerPx = with(density) { 18.dp.toPx() }
        val containerWidthPx = with(density) { maxWidth.toPx() }
        val containerHeightPx = with(density) { maxHeight.toPx() }
        val hole = Rect(
            left = relative.left - inflatePx,
            top = relative.top - inflatePx,
            right = relative.right + inflatePx,
            bottom = relative.bottom + inflatePx,
        )

        Canvas(modifier = Modifier.fillMaxSize()) {
            val scrimPath = Path().apply {
                fillType = PathFillType.EvenOdd
                addRect(Rect(Offset.Zero, size))
                addRoundRect(RoundRect(hole, CornerRadius(cornerPx)))
            }
            drawPath(path = scrimPath, color = colors.background.copy(alpha = SCRIM_ALPHA))
            drawRoundRect(
                color = colors.accent,
                topLeft = hole.topLeft,
                size = hole.size,
                cornerRadius = CornerRadius(cornerPx),
                style = Stroke(width = 2.dp.toPx()),
            )
        }

        // Consumes every touch outside the callout without advancing.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {},
                ),
        )

        val calloutWidthDp = (maxWidth - 40.dp).coerceAtMost(420.dp)
        val above = relative.top > containerHeightPx / 2f
        val desiredY = if (above) {
            relative.top - gapPx - calloutHeightPx
        } else {
            relative.bottom + gapPx
        }
        val maxY = (containerHeightPx - marginPx - calloutHeightPx).coerceAtLeast(marginPx)
        val calloutY = desiredY.coerceIn(marginPx, maxY)
        val maxX = (containerWidthPx - marginPx - calloutWidthPx).coerceAtLeast(marginPx)
        val calloutX = (relative.center.x - calloutWidthPx / 2f).coerceIn(marginPx, maxX)
        Box(
            modifier = Modifier
                .offset { IntOffset(calloutX.roundToInt(), calloutY.roundToInt()) }
                .width(calloutWidthDp)
                .onSizeChanged { size ->
                    calloutWidthPx = size.width
                    calloutHeightPx = size.height
                },
        ) {
            TourCalloutCard(
                title = title,
                body = body,
                primaryLabel = primaryLabel,
                onPrimaryClick = onPrimaryClick,
                onSkipAll = onSkipAll,
                skipAllLabel = skipAllLabel,
            )
        }
    }
}

private const val SCRIM_ALPHA = 0.65f

@Preview(showBackground = true)
@Composable
private fun TourSpotlightOverlayDarkPreview() {
    McTheme(darkTheme = true) {
        Box(modifier = Modifier.width(393.dp)) {
            TourSpotlightOverlay(
                anchorRect = Rect(60f, 320f, 1100f, 640f),
                title = "Treino de hoje",
                body = "Treino de hoje, com o porquê. Toque em Por quê para auditar a decisão.",
                primaryLabel = "Entendi",
                onPrimaryClick = {},
                onSkipAll = {},
                skipAllLabel = "Pular tudo",
                modifier = Modifier.width(393.dp),
            )
        }
    }
}
