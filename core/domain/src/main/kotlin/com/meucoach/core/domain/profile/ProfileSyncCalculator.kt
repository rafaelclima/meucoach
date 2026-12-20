package com.meucoach.core.domain.profile

import com.meucoach.core.model.ActivitySummary
import com.meucoach.core.model.AthleteProfile
import com.meucoach.core.model.DailyMetrics
import java.time.LocalDate
import kotlin.math.abs
import kotlin.math.roundToInt

/** Proposal to raise the profile's observed max heart rate from imported peaks. */
data class MaxHeartRateUpdateOffer(val currentBpm: Int, val observedBpm: Int)

/**
 * Proposal to align the profile's resting heart rate with the recent 7-day
 * average (SPORTS_SCIENCE §4.1). [proposedBpm] is the rounded average.
 */
data class RestingHeartRateUpdateOffer(
    val currentBpm: Int,
    val proposedBpm: Int,
    val recentAverageBpm: Double,
    val days: Int,
)

/**
 * Deterministic profile-sync proposals from observed data (ADR 0089, F-11/N-01).
 *
 * Offers only suggest explicit user updates; nothing here writes the profile.
 * An imported activity peak above the profile max heart rate always offers an
 * update. Resting heart rate only offers when there are at least three valid
 * days in the last seven and the average differs by at least three bpm — both
 * product conventions to avoid noise and tiny fluctuations.
 */
object ProfileSyncCalculator {
    const val RHR_WINDOW_DAYS = 7L
    const val RHR_MIN_DAYS = 3
    const val RHR_MATERIAL_DELTA_BPM = 3.0

    fun maxHeartRateUpdate(profile: AthleteProfile, activities: List<ActivitySummary>): MaxHeartRateUpdateOffer? {
        val current = profile.maxHeartRateObserved ?: return null
        val peak = activities
            .asSequence()
            .mapNotNull { it.maxHeartRate }
            .filter { it in 100..250 }
            .maxOrNull()
            ?: return null
        if (peak <= current) return null
        return MaxHeartRateUpdateOffer(currentBpm = current, observedBpm = peak)
    }

    fun restingHeartRateUpdate(
        profile: AthleteProfile,
        metrics: List<DailyMetrics>,
        today: LocalDate,
    ): RestingHeartRateUpdateOffer? {
        val current = profile.restingHeartRate ?: return null
        val from = today.minusDays(RHR_WINDOW_DAYS - 1)
        val samples = metrics
            .asSequence()
            .filter { !it.date.isBefore(from) && !it.date.isAfter(today) }
            .mapNotNull { it.restingHeartRate }
            .filter { it in 30.0..120.0 }
            .toList()
        if (samples.size < RHR_MIN_DAYS) return null
        val average = samples.average()
        if (abs(average - current) < RHR_MATERIAL_DELTA_BPM) return null
        val proposed = average.roundToInt().coerceIn(30, 120)
        if (proposed == current) return null
        return RestingHeartRateUpdateOffer(
            currentBpm = current,
            proposedBpm = proposed,
            recentAverageBpm = average,
            days = samples.size,
        )
    }
}
