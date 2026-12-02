package com.meucoach.core.domain.story

import kotlin.math.roundToInt

/**
 * Elapsed activity time at a route progress for the foto viva HUD (km atual +
 * tempo decorrido). Each split contributes its segment duration
 * ([StorySplit.pace], seconds spent on that kilometre or partial final
 * kilometre); progress inside a split interpolates linearly. Falls back to a
 * proportional share of the total duration when the plan has no splits, so a
 * missing split never becomes zero time. Pure: the HUD never computes.
 */
object StoryElapsedCalculator {
    fun elapsedSecAt(plan: StoryPlan, progress: Float): Int {
        val clamped = progress.coerceIn(0f, 1f)
        if (clamped <= 0f) return 0
        val splits = plan.allSplits.ifEmpty { plan.splits }
        if (splits.isEmpty()) return (plan.durationTotalSec * clamped).roundToInt()
        var elapsed = 0.0
        var previous = 0f
        splits.forEach { split ->
            val end = split.progress.coerceIn(0f, 1f)
            if (clamped <= previous) return elapsed.roundToInt()
            if (end <= previous) return@forEach
            val segmentSec = split.pace.secondsPerKm.coerceAtLeast(0).toDouble()
            elapsed += if (clamped >= end) {
                segmentSec
            } else {
                val fraction = ((clamped - previous) / (end - previous)).toDouble().coerceIn(0.0, 1.0)
                segmentSec * fraction
            }
            previous = end
        }
        return elapsed.roundToInt()
    }
}
