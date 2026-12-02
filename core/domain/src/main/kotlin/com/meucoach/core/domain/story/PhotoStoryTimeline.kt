package com.meucoach.core.domain.story

import kotlin.math.roundToInt

/**
 * Timeline of the foto viva (photo + animated route, ADR 0062 §7). The route
 * draws itself once, linearly, then holds the finished art with the avatar
 * pin: there are no per-km cards and no closing metrics card, because the
 * static art already carries the numbers. Pure so preview and export agree.
 */
object PhotoStoryTimeline {
    /** Still hold of the finished art with the pin at the finish. */
    const val HOLD_SEC = 2f

    /** Shortest and longest draw-on animation, in seconds. */
    const val MIN_ANIMATE_SEC = 5f
    const val MAX_ANIMATE_SEC = 15f

    /** One second of animation per kilometre, clamped to the bounds above. */
    fun animateSecFor(distanceKm: Double): Float =
        distanceKm.roundToInt().toFloat().coerceIn(MIN_ANIMATE_SEC, MAX_ANIMATE_SEC)

    fun totalSecFor(distanceKm: Double): Float = animateSecFor(distanceKm) + HOLD_SEC

    /** Route progress (0..1) at a video timestamp; the hold maps to 1. */
    fun progressAt(timeSec: Float, distanceKm: Double): Float {
        if (timeSec <= 0f) return 0f
        return (timeSec / animateSecFor(distanceKm)).coerceIn(0f, 1f)
    }

    /**
     * Kilometre shown in the minimal HUD at a route progress. Splits own the
     * boundaries; without splits the distance share decides. Progress 0 shows
     * km 1: the runner is on the first kilometre.
     */
    fun currentKmAt(plan: StoryPlan, progress: Float): Int {
        val clamped = progress.coerceIn(0f, 1f)
        val splits = plan.allSplits.ifEmpty { plan.splits }
        if (splits.isEmpty()) {
            if (plan.distanceKm <= 0.0) return 1
            val last = kotlin.math.ceil(plan.distanceKm).toInt().coerceAtLeast(1)
            return ((clamped * plan.distanceKm).toInt() + 1).coerceIn(1, last)
        }
        return splits.firstOrNull { clamped <= it.progress }?.km ?: splits.last().km
    }
}
