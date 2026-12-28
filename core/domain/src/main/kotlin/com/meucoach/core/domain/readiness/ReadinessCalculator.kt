package com.meucoach.core.domain.readiness

import com.meucoach.core.domain.health.SleepNightValidator
import com.meucoach.core.model.DataConfidence
import com.meucoach.core.model.ReadinessLevel
import kotlin.math.roundToInt

object ReadinessCalculator {
    private const val MIN_HRV_NIGHTS = 4
    private const val SHORT_SLEEP_MINUTES = 360
    private const val HIGH_CONFIDENCE_COVERAGE = 0.8
    private const val MEDIUM_CONFIDENCE_COVERAGE = 0.4

    private val weights =
        mapOf(
            ReadinessComponent.SUBJECTIVE to 0.35,
            ReadinessComponent.SLEEP to 0.25,
            ReadinessComponent.HRV to 0.25,
            ReadinessComponent.RESTING_HEART_RATE to 0.15,
        )

    private val plausibleSleepMinutes =
        SleepNightValidator.MIN_VALID_MINUTES..SleepNightValidator.MAX_VALID_MINUTES

    fun calculate(
        checkIn: SubjectiveCheckIn?,
        sleep: SleepMetrics?,
        hrv: HrvMetrics?,
        restingHeartRate: RestingHeartRateMetrics?,
        signals: ReadinessSignals = ReadinessSignals(),
    ): ReadinessResult {
        val components = linkedMapOf<ReadinessComponent, Int>()

        checkIn?.let { components[ReadinessComponent.SUBJECTIVE] = subjectiveScore(it) }
        val plausibleSleep = sleep?.takeIf { it.durationMin in plausibleSleepMinutes }
        plausibleSleep?.let { components[ReadinessComponent.SLEEP] = sleepScore(it.durationMin) }
        hrvScore(hrv)?.let { components[ReadinessComponent.HRV] = it }
        restingHeartRateScore(restingHeartRate)?.let {
            components[ReadinessComponent.RESTING_HEART_RATE] = it
        }

        val allComponents = ReadinessComponent.entries.toSet()
        if (components.isEmpty()) {
            // Signals still apply with no components: an illness report must
            // land RED even when there is nothing to score (T-19 property).
            val ill = signals.illnessOrInjury
            return ReadinessResult(
                score = if (ill) 29 else 50,
                level = if (ill) ReadinessLevel.RED else ReadinessLevel.AMBER,
                confidence = DataConfidence.LOW,
                components = components,
                missing = allComponents,
                flags = buildSet {
                    add(ReadinessFlag.INSUFFICIENT_DATA)
                    if (checkIn == null) add(ReadinessFlag.SUBJECTIVE_MISSING)
                    if (ill) {
                        add(ReadinessFlag.ILLNESS_OR_INJURY)
                        add(ReadinessFlag.NO_QUALITY)
                    }
                    if (signals.restingHeartRateElevatedTwoDays) {
                        add(ReadinessFlag.RESTING_HEART_RATE_ELEVATED)
                    }
                },
            )
        }

        val totalWeight = components.keys.sumOf { component -> weights.getValue(component) }
        val weightedScore =
            components.entries.sumOf { (component, score) ->
                score * weights.getValue(component)
            } / totalWeight
        var score = weightedScore.roundToInt().coerceIn(0, 100)
        var level = levelFor(score)
        val flags = linkedSetOf<ReadinessFlag>()

        // ADR 0049 §2.1: omission is partial data, not a green light. The score
        // may stay green for display; the quality gate reads the flag.
        if (checkIn == null) flags += ReadinessFlag.SUBJECTIVE_MISSING

        if (plausibleSleep != null && plausibleSleep.durationMin < SHORT_SLEEP_MINUTES) {
            flags += ReadinessFlag.SHORT_SLEEP
            if (level == ReadinessLevel.GREEN) {
                level = ReadinessLevel.AMBER
                score = score.coerceAtMost(69)
            }
        }

        if (signals.illnessOrInjury) {
            flags += ReadinessFlag.ILLNESS_OR_INJURY
            level = ReadinessLevel.RED
            score = score.coerceAtMost(29)
        }

        if (signals.restingHeartRateElevatedTwoDays) {
            flags += ReadinessFlag.RESTING_HEART_RATE_ELEVATED
            if (level == ReadinessLevel.GREEN) {
                level = ReadinessLevel.AMBER
                score = score.coerceAtMost(69)
            }
        }

        if (level != ReadinessLevel.GREEN) {
            flags += ReadinessFlag.NO_QUALITY
        }

        val confidence = confidenceFor(components)

        return ReadinessResult(
            score = score,
            level = level,
            confidence = confidence,
            components = components,
            missing = allComponents - components.keys,
            flags = flags,
        )
    }

    private fun subjectiveScore(checkIn: SubjectiveCheckIn): Int =
        ((20 - checkIn.hooperSum) / 16.0 * 100.0).roundToInt().coerceIn(0, 100)

    // SPORTS_SCIENCE §7.1: 7 h or more is a full score; longer sleep has no
    // undocumented penalty (duration outside 180..840 min is absent earlier).
    private fun sleepScore(durationMin: Int): Int {
        val score =
            when {
                durationMin <= 300 -> 0.0
                durationMin < SHORT_SLEEP_MINUTES -> lerp(0.0, 40.0, (durationMin - 300) / 60.0)
                durationMin < 420 -> lerp(40.0, 100.0, (durationMin - SHORT_SLEEP_MINUTES) / 60.0)
                else -> 100.0
            }
        return score.roundToInt().coerceIn(0, 100)
    }

    private fun hrvScore(hrv: HrvMetrics?): Int? {
        if (hrv == null || hrv.validNights < MIN_HRV_NIGHTS) return null
        return (50.0 + 25.0 * hrv.zScore).roundToInt().coerceIn(0, 100)
    }

    // SPORTS_SCIENCE §7.1: score = 50 - 10*delta, clamped to 0..100, where
    // delta is the 7-day average minus the 30-day baseline. It saturates at
    // -5 bpm (100) and +5 bpm (0); the +7 bpm two-day amber override is the
    // safety flag R-READY-05, not a breakpoint of this curve.
    private fun restingHeartRateScore(metrics: RestingHeartRateMetrics?): Int? {
        if (metrics == null) return null
        val delta = metrics.average7dBpm - metrics.baseline30dBpm
        return (50.0 - 10.0 * delta).roundToInt().coerceIn(0, 100)
    }

    private fun confidenceFor(components: Map<ReadinessComponent, Int>): DataConfidence {
        val objectiveCount = components.keys.count { it != ReadinessComponent.SUBJECTIVE }
        val hasSubjective = ReadinessComponent.SUBJECTIVE in components
        val coverage = components.keys.sumOf { weights.getValue(it) }
        return when {
            objectiveCount >= 3 && hasSubjective && coverage >= HIGH_CONFIDENCE_COVERAGE ->
                DataConfidence.HIGH

            components.size >= 2 || coverage >= MEDIUM_CONFIDENCE_COVERAGE ->
                DataConfidence.MEDIUM

            else -> DataConfidence.LOW
        }
    }

    // Internal so ReadinessResult.componentLevels reuses these exact cuts.
    internal fun levelFor(score: Int): ReadinessLevel = when {
        score >= 70 -> ReadinessLevel.GREEN
        score >= 40 -> ReadinessLevel.AMBER
        else -> ReadinessLevel.RED
    }

    private fun lerp(start: Double, end: Double, fraction: Double): Double =
        start + (end - start) * fraction.coerceIn(0.0, 1.0)
}
