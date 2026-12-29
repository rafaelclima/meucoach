package com.meucoach.core.designsystem.component

import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.meucoach.core.designsystem.theme.McTheme

/** Fill cadence of [McStarRating] per star when [McStarRating] animates (~70–90 ms/star). */
private const val MILLIS_PER_STAR = 80

/**
 * Read-only star row (ADR 0111): [rating] filled stars in `accentText`, the rest
 * as outlined stars in `textTertiary`. A null [rating] draws nothing at all.
 * Stars are decorative (no touch, no own semantics): callers own the merged
 * TalkBack node, optionally via [contentDescription]. With [animateFill] the
 * fill sweeps left to right and the last filled star pulses once, following the
 * DS spring; reduced motion (`ANIMATOR_DURATION_SCALE == 0`, as in
 * `TourHeroRoute`) renders the finished row statically.
 */
@Composable
fun McStarRating(
    rating: Int?,
    modifier: Modifier = Modifier,
    starSize: Dp = 32.dp,
    animateFill: Boolean = false,
    contentDescription: String? = null,
) {
    if (rating == null) return
    require(rating in 1..5) { "Star rating must be between 1 and 5" }
    val colors = McTheme.colors
    val context = LocalContext.current
    val reducedMotion = remember(context) {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
    val animate = animateFill && !reducedMotion
    val fill = remember(rating, animate) { Animatable(if (animate) 0f else rating.toFloat()) }
    val lastStarScale = remember(rating, animate) { Animatable(1f) }
    LaunchedEffect(rating, animate) {
        if (animate) {
            fill.animateTo(rating.toFloat(), tween(MILLIS_PER_STAR * rating))
            // DS motion/spring token: damping 0.85, stiffness 380.
            lastStarScale.animateTo(1.18f, spring(dampingRatio = 0.85f, stiffness = 380f))
            lastStarScale.animateTo(1f, spring(dampingRatio = 0.85f, stiffness = 380f))
        }
    }
    val rowModifier = if (contentDescription != null) {
        modifier.semantics { this.contentDescription = contentDescription }
    } else {
        modifier
    }
    Row(
        modifier = rowModifier,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        for (index in 0 until 5) {
            val filled = index < fill.value.toInt()
            val isLastFilled = filled && index == rating - 1
            Icon(
                imageVector = if (filled) Icons.Filled.Star else Icons.Outlined.StarBorder,
                contentDescription = null,
                tint = if (filled) colors.accentText else colors.textTertiary,
                modifier = Modifier
                    .size(starSize)
                    .then(
                        if (isLastFilled && animate) {
                            Modifier.graphicsLayer {
                                scaleX = lastStarScale.value
                                scaleY = lastStarScale.value
                            }
                        } else {
                            Modifier
                        },
                    ),
            )
        }
    }
}
