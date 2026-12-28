package com.meucoach.core.designsystem.component

import android.provider.Settings
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.meucoach.core.designsystem.theme.McTextStyles
import com.meucoach.core.designsystem.theme.McTheme
import com.meucoach.core.model.ReadinessLevel

@Composable
fun McGauge(
    score: Int,
    level: ReadinessLevel,
    levelLabel: String,
    modifier: Modifier = Modifier,
    size: Dp = 148.dp,
    strokeWidth: Dp = 10.dp,
) {
    val colors = McTheme.colors
    val clampedScore = score.coerceIn(0, 100)
    val color = when (level) {
        ReadinessLevel.GREEN -> colors.success
        ReadinessLevel.AMBER -> colors.warning
        ReadinessLevel.RED -> colors.danger
    }
    val context = LocalContext.current
    // Same reduced-motion check as TourHeroRoute (DESIGN_SYSTEM §9): 0ms goes straight to the target.
    val reducedMotion = remember(context) {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
    val animatedProgress by animateFloatAsState(
        targetValue = clampedScore / 100f,
        animationSpec = tween(
            durationMillis = if (reducedMotion) 0 else GAUGE_ANIMATION_MILLIS,
            easing = FastOutSlowInEasing,
        ),
        label = "readinessGauge",
    )
    // Remembered outside the Canvas: the draw block re-runs on every animation frame.
    val glowColor = remember(color) { color.copy(alpha = 0.14f) }
    val density = LocalDensity.current
    val strokePx = remember(strokeWidth, density) { with(density) { strokeWidth.toPx() } }
    val glowStrokePx = remember(strokeWidth, density) { with(density) { strokeWidth.toPx() + 7.dp.toPx() } }
    val trackStroke = remember(strokePx) { Stroke(width = strokePx, cap = StrokeCap.Round) }
    val glowStroke = remember(glowStrokePx) { Stroke(width = glowStrokePx, cap = StrokeCap.Round) }
    var canvasSize by remember { mutableStateOf(IntSize.Zero) }
    val diameterPx = minOf(canvasSize.width, canvasSize.height).toFloat() - strokePx
    val topLeft = remember(canvasSize, strokePx) {
        Offset(
            x = (canvasSize.width - diameterPx) / 2f,
            y = (canvasSize.height - diameterPx) / 2f,
        )
    }
    val arcSize = remember(diameterPx) { Size(diameterPx, diameterPx) }
    val accessibilityLabel = "Prontidão $clampedScore de 100, $levelLabel"

    Box(
        modifier = modifier
            .size(size)
            .semantics(mergeDescendants = true) {
                contentDescription = accessibilityLabel
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize().onSizeChanged { canvasSize = it }) {
            if (diameterPx > 0f) {
                val startAngle = 140f
                val maxSweep = 260f

                drawArc(
                    color = colors.borderSubtle,
                    startAngle = startAngle,
                    sweepAngle = maxSweep,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = trackStroke,
                )
                drawArc(
                    color = glowColor,
                    startAngle = startAngle,
                    sweepAngle = maxSweep * animatedProgress,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = glowStroke,
                )
                drawArc(
                    color = color,
                    startAngle = startAngle,
                    sweepAngle = maxSweep * animatedProgress,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = trackStroke,
                )
            }
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = clampedScore.toString(),
                style = McTextStyles.metricHero.copy(fontSize = 40.sp, lineHeight = 40.sp),
                color = colors.textPrimary,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(text = levelLabel, style = McTextStyles.caption, color = color)
        }
    }
}

/** Token `motion/slow` (320 ms, DESIGN_SYSTEM §9); the DS has no Kotlin accessor for motion yet. */
private const val GAUGE_ANIMATION_MILLIS = 320
