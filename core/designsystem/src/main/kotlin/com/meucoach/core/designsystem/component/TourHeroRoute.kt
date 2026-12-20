package com.meucoach.core.designsystem.component

import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.meucoach.core.designsystem.theme.McTheme

/**
 * Decorative route drawn once on entry for the first-run welcome hero.
 *
 * The draw-on animation runs for [ANIMATION_MILLIS] (the `motion/slow` token)
 * and is skipped entirely when the system animator scale is 0 (reduced
 * motion): the finished route is shown statically instead.
 */
@Composable
fun TourHeroRoute(modifier: Modifier = Modifier, contentDescription: String? = null) {
    val colors = McTheme.colors
    val context = LocalContext.current
    val reducedMotion = remember(context) {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
    val progress = remember { Animatable(if (reducedMotion) 1f else 0f) }
    LaunchedEffect(reducedMotion) {
        if (!reducedMotion) {
            progress.animateTo(1f, tween(ANIMATION_MILLIS))
        }
    }

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(180.dp)
            .then(
                if (contentDescription != null) {
                    Modifier.semantics { this.contentDescription = contentDescription }
                } else {
                    Modifier
                },
            ),
    ) {
        val path = Path().apply {
            moveTo(size.width * 0.08f, size.height * 0.82f)
            cubicTo(
                size.width * 0.24f,
                size.height * 0.58f,
                size.width * 0.36f,
                size.height * 0.90f,
                size.width * 0.52f,
                size.height * 0.62f,
            )
            cubicTo(
                size.width * 0.66f,
                size.height * 0.36f,
                size.width * 0.78f,
                size.height * 0.52f,
                size.width * 0.92f,
                size.height * 0.20f,
            )
        }
        val measure = PathMeasure().apply { setPath(path, false) }
        val visible = Path()
        measure.getSegment(0f, measure.length * progress.value, visible, true)
        drawPath(
            path = visible,
            color = colors.accent,
            style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round),
        )
        drawCircle(
            color = colors.accent,
            radius = 4.dp.toPx(),
            center = Offset(size.width * 0.08f, size.height * 0.82f),
        )
        if (progress.value > 0.98f) {
            drawCircle(
                color = colors.textPrimary,
                radius = 4.dp.toPx(),
                center = Offset(size.width * 0.92f, size.height * 0.20f),
            )
        }
    }
}

private const val ANIMATION_MILLIS = 320

@Preview(showBackground = true)
@Composable
private fun TourHeroRouteDarkPreview() {
    McTheme(darkTheme = true) {
        TourHeroRoute(modifier = Modifier.fillMaxWidth())
    }
}

@Preview(showBackground = true)
@Composable
private fun TourHeroRouteLightPreview() {
    McTheme(darkTheme = false) {
        TourHeroRoute(modifier = Modifier.fillMaxWidth())
    }
}
