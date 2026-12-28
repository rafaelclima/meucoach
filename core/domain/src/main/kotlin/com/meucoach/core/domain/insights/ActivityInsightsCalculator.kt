package com.meucoach.core.domain.insights

import com.meucoach.core.model.ActivityLap
import com.meucoach.core.model.ActivityModality
import com.meucoach.core.model.ActivitySample
import com.meucoach.core.model.DataConfidence
import com.meucoach.core.model.ImportedActivity
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

enum class ActivityInsightTone {
    POSITIVE,
    NEUTRAL,
    WARNING,
}

/**
 * Explainable observation about a finished activity. Every insight carries the
 * rule that produced it, its evidence and a confidence level so the UI never
 * shows an unsourced claim.
 */
data class ActivityInsight(
    val ruleId: String,
    val evidenceIds: List<String>,
    val confidence: DataConfidence,
    val tone: ActivityInsightTone,
    val message: String,
) {
    init {
        require(ruleId.isNotBlank()) { "Insight rule id must not be blank" }
        require(evidenceIds.isNotEmpty()) { "Insight must cite at least one evidence" }
        require(evidenceIds.none { it.isBlank() }) { "Evidence ids must not be blank" }
        require(message.isNotBlank()) { "Insight message must not be blank" }
    }
}

object ActivityInsightRules {
    const val PACING = "R-ACT-01"
    const val HEART_RATE_DRIFT = "R-ACT-02"
}

/**
 * Deterministic post-run observations from recorded laps, with a sample-based
 * time fallback for activities without usable laps (ADR 0102).
 *
 * Missing data produces no insight; the calculator never fills a gap with a
 * neutral claim. Lap halves are split by accumulated distance (or time when
 * the laps carry no distance — including a mixed list where any lap has
 * distance null, ADR 0101) and both sides need positive volume, so unequal or
 * odd lap counts never masquerade as equal halves. On the treadmill the copy
 * drops the outdoor heat hypothesis (ADR 0085); unknown modality also avoids
 * inventing an environment hypothesis.
 */
class ActivityInsightsCalculator {
    fun calculate(
        laps: List<ActivityLap>,
        modality: ActivityModality = ActivityModality.UNKNOWN,
    ): List<ActivityInsight> {
        val ordered = laps.sortedBy { it.index }
        if (ordered.size < 2) return emptyList()
        val (first, second) = splitHalves(ordered) ?: return emptyList()
        return buildInsights(first, second, modality, pacingConfidence = DataConfidence.MEDIUM)
    }

    /**
     * Unified deterministic entry point for a canonical activity (ADR 0102).
     *
     * Valid laps always win: when [calculate] produces insights they are
     * returned unchanged (MEDIUM pacing confidence). Otherwise — no laps or
     * laps that cannot form honest halves — the activity's [ImportedActivity.samples]
     * are split by time at half of [ImportedActivity.durationSec], reusing the
     * exact same R-ACT-01/R-ACT-02 rules, evidence, thresholds, tones and
     * modality copy. Because this is a fallback without laps, pacing confidence
     * drops to [DataConfidence.LOW] (drift is already LOW). Without enough
     * sample coverage the result is empty; absence never becomes praise or a
     * warning.
     */
    fun calculateForActivity(activity: ImportedActivity): List<ActivityInsight> {
        val fromLaps = calculate(activity.laps, activity.modality)
        if (fromLaps.isNotEmpty()) return fromLaps
        return calculateFromSamples(activity.samples, activity.durationSec, activity.modality)
    }

    private fun buildInsights(
        first: HalfAggregate,
        second: HalfAggregate,
        modality: ActivityModality,
        pacingConfidence: DataConfidence,
    ): List<ActivityInsight> {
        val paceChangePercent = (second.paceSecPerKm - first.paceSecPerKm) / first.paceSecPerKm * 100.0
        val insights = mutableListOf(pacingInsight(paceChangePercent, modality, pacingConfidence))

        val firstHeartRate = first.averageHeartRate
        val secondHeartRate = second.averageHeartRate
        if (
            firstHeartRate != null &&
            secondHeartRate != null &&
            abs(paceChangePercent) <= STABLE_PACE_PERCENT
        ) {
            val heartRateChange = (secondHeartRate - firstHeartRate) / firstHeartRate.toDouble() * 100.0
            if (heartRateChange >= DRIFT_THRESHOLD_PERCENT) {
                insights += ActivityInsight(
                    ruleId = ActivityInsightRules.HEART_RATE_DRIFT,
                    evidenceIds = listOf("EV-FRIEL-2018"),
                    confidence = DataConfidence.LOW,
                    tone = ActivityInsightTone.WARNING,
                    message = "A FC subiu ${formatPercent(heartRateChange)} com ritmo estável. " +
                        driftCause(modality),
                )
            }
        }
        return insights
    }

    /**
     * Splits the activity duration into two equal time halves and aggregates
     * consecutive sample intervals ([samples] sorted by offset; the last sample
     * opens no interval), assigning the piece that crosses the midpoint
     * proportionally. Intervals past [durationSec] are clamped.
     *
     * Pace comes only from intervals with `speedMps > 0` (distance = speed ×
     * time; pace = speed-time / distance, converted to s/km), and each half
     * needs at least [MIN_HALF_COVERAGE_RATIO] of its duration covered by
     * positive speed. Heart rate is time-weighted over intervals that carry HR,
     * and drift only appears when both halves also reach the same minimum HR
     * coverage. Less coverage means absent data, not a weaker claim: without a
     * pace for both halves the fallback returns empty (no pacing entry, no drift).
     */
    private fun calculateFromSamples(
        samples: List<ActivitySample>,
        durationSec: Int,
        modality: ActivityModality,
    ): List<ActivityInsight> {
        if (durationSec <= 0 || samples.size < 2) return emptyList()
        val ordered = samples.sortedBy { it.offsetSec }
        val midpoint = durationSec / 2.0
        val firstAccumulator = SampleHalfAccumulator()
        val secondAccumulator = SampleHalfAccumulator()
        for (index in 0 until ordered.lastIndex) {
            val sample = ordered[index]
            val next = ordered[index + 1]
            val start = sample.offsetSec.toDouble()
            val end = minOf(next.offsetSec.toDouble(), durationSec.toDouble())
            if (end <= start) continue
            val firstEnd = minOf(end, midpoint)
            if (firstEnd > start) {
                firstAccumulator.add(sample, firstEnd - start)
            }
            val secondStart = maxOf(start, midpoint)
            if (end > secondStart) {
                secondAccumulator.add(sample, end - secondStart)
            }
        }
        val minCoverageSec = midpoint * MIN_HALF_COVERAGE_RATIO
        val first = firstAccumulator.toAggregate(minCoverageSec) ?: return emptyList()
        val second = secondAccumulator.toAggregate(minCoverageSec) ?: return emptyList()
        return buildInsights(first, second, modality, pacingConfidence = DataConfidence.LOW)
    }

    private fun fadeCause(modality: ActivityModality): String = when (modality) {
        ActivityModality.TREADMILL -> "Pode ser fadiga, largada forte ou troca de velocidade do cinto."
        ActivityModality.OUTDOOR -> "Pode ser fadiga, calor ou largada forte."
        ActivityModality.UNKNOWN -> "Pode ser fadiga ou largada forte."
    }

    private fun driftCause(modality: ActivityModality): String = when (modality) {
        ActivityModality.TREADMILL -> "Fadiga pode explicar; não é diagnóstico."
        ActivityModality.OUTDOOR -> "Calor, desidratação ou fadiga podem explicar; não é diagnóstico."
        ActivityModality.UNKNOWN -> "Fadiga pode explicar; não é diagnóstico."
    }

    private fun pacingInsight(
        paceChangePercent: Double,
        modality: ActivityModality,
        confidence: DataConfidence,
    ): ActivityInsight = when {
        paceChangePercent <= NEGATIVE_SPLIT_PERCENT -> ActivityInsight(
            ruleId = ActivityInsightRules.PACING,
            evidenceIds = PACING_EVIDENCE,
            confidence = confidence,
            tone = ActivityInsightTone.POSITIVE,
            message = "Você fechou mais rápido: a segunda metade foi " +
                "${formatPercent(-paceChangePercent)} mais rápida.",
        )

        paceChangePercent < FADE_THRESHOLD_PERCENT -> ActivityInsight(
            ruleId = ActivityInsightRules.PACING,
            evidenceIds = PACING_EVIDENCE,
            confidence = confidence,
            tone = ActivityInsightTone.POSITIVE,
            message = "Ritmo constante: a segunda metade ficou dentro de " +
                "${formatPercent(FADE_THRESHOLD_PERCENT)} da primeira.",
        )

        else -> ActivityInsight(
            ruleId = ActivityInsightRules.PACING,
            evidenceIds = PACING_EVIDENCE,
            confidence = confidence,
            tone = ActivityInsightTone.WARNING,
            message = "O ritmo caiu ${formatPercent(paceChangePercent)} na segunda metade. " +
                fadeCause(modality),
        )
    }

    /**
     * Splits ordered laps at half of the total accumulated distance. When any
     * lap has no distance (null) the whole list falls back to the time axis so
     * no lap is silently treated as zero meters (ADR 0101). A lap that crosses
     * the midpoint is split proportionally: its time and heart rate are divided
     * by the same fraction as its distance (or duration), assuming even effort
     * within the lap. Both sides must end with positive duration and a usable
     * pace; otherwise there is no honest half comparison and the result is null.
     */
    private fun splitHalves(laps: List<ActivityLap>): Pair<HalfAggregate, HalfAggregate>? {
        val axis = splitAxis(laps) ?: return null
        val midpoint = axis.total / 2.0
        val firstAccumulator = HalfAccumulator()
        val secondAccumulator = HalfAccumulator()
        var cumulative = 0.0
        laps.forEachIndexed { index, lap ->
            val amount = axis.amounts[index]
            val start = cumulative
            val end = start + amount
            cumulative = end
            val firstAmount = when {
                amount <= 0.0 -> 0.0
                end <= midpoint -> amount
                start >= midpoint -> 0.0
                else -> (midpoint - start).coerceIn(0.0, amount)
            }
            val firstFraction = if (amount > 0.0) firstAmount / amount else 0.0
            firstAccumulator.add(lap, firstFraction, includeDistance = axis.byDistance)
            secondAccumulator.add(lap, 1.0 - firstFraction, includeDistance = axis.byDistance)
        }
        val first = firstAccumulator.toAggregate() ?: return null
        val second = secondAccumulator.toAggregate() ?: return null
        return first to second
    }

    /**
     * Chooses the distance axis only when every lap has a distance; any
     * missing distance (null) switches the whole list to the time axis. A
     * timed lap without distance cannot be placed on the distance axis without
     * inventing movement; negative/non-finite amounts are invalid.
     */
    private fun splitAxis(laps: List<ActivityLap>): SplitAxis? {
        val distances = laps.map { it.distanceM }
        val totalDistance = if (distances.all { it != null }) {
            distances.sumOf { it ?: 0.0 }
        } else {
            null
        }
        val distanceTotal = totalDistance?.takeIf { it.isFinite() && it > 0.0 }
        val byDistance = distanceTotal != null
        val total = distanceTotal ?: laps.sumOf { it.durationSec.toDouble() }
        val amounts = laps.mapIndexed { index, lap ->
            if (byDistance) distances[index] ?: 0.0 else lap.durationSec.toDouble()
        }
        if (!total.isFinite() || total <= 0.0) return null
        if (amounts.any { !it.isFinite() || it < 0.0 }) return null
        if (byDistance && laps.any { (it.distanceM ?: 0.0) <= 0.0 && it.durationSec > 0 }) return null
        return SplitAxis(total = total, amounts = amounts, byDistance = byDistance)
    }

    private fun HalfAccumulator.add(lap: ActivityLap, fraction: Double, includeDistance: Boolean) {
        if (fraction <= 0.0) return
        val duration = lap.durationSec * fraction
        if (includeDistance) {
            distanceM += (lap.distanceM ?: 0.0) * fraction
        }
        durationSec += duration
        if (duration <= 0.0) return
        lap.averageHeartRate?.let { heartRate ->
            heartRateWeighted += heartRate * duration
            heartRateDuration += duration
        }
        lap.averagePace?.let { pace ->
            paceWeighted += pace.secondsPerKm * duration
            paceDuration += duration
        }
    }

    private fun HalfAccumulator.toAggregate(): HalfAggregate? {
        if (!durationSec.isFinite() || durationSec <= 0.0) return null
        val paceFromDistance = distanceM
            .takeIf { it.isFinite() && it > 0.0 }
            ?.let { distance -> durationSec / (distance / 1_000.0) }
        val pace = paceFromDistance ?: paceWeighted.takeIf { paceDuration > 0.0 }?.div(paceDuration)
        if (pace == null || !pace.isFinite() || pace <= 0.0) return null
        val heartRate = if (heartRateDuration > 0.0) {
            (heartRateWeighted / heartRateDuration).roundToInt()
        } else {
            null
        }
        return HalfAggregate(paceSecPerKm = pace, averageHeartRate = heartRate)
    }

    private fun formatPercent(value: Double): String = String.format(PT_BR, "%.1f%%", value)

    private data class HalfAccumulator(
        var distanceM: Double = 0.0,
        var durationSec: Double = 0.0,
        var heartRateWeighted: Double = 0.0,
        var heartRateDuration: Double = 0.0,
        var paceWeighted: Double = 0.0,
        var paceDuration: Double = 0.0,
    )

    private class SampleHalfAccumulator {
        private var coveredSec: Double = 0.0
        private var speedSec: Double = 0.0
        private var distanceM: Double = 0.0
        private var heartRateSec: Double = 0.0
        private var heartRateWeighted: Double = 0.0

        fun add(sample: ActivitySample, partSec: Double) {
            if (partSec <= 0.0) return
            coveredSec += partSec
            val speed = sample.speedMps
            if (speed != null && speed > 0.0) {
                speedSec += partSec
                distanceM += speed * partSec
            }
            val heartRate = sample.heartRate
            if (heartRate != null) {
                heartRateSec += partSec
                heartRateWeighted += heartRate * partSec
            }
        }

        fun toAggregate(minCoverageSec: Double): HalfAggregate? {
            if (coveredSec <= 0.0 || speedSec < minCoverageSec || distanceM <= 0.0) return null
            val pace = speedSec * 1_000.0 / distanceM
            if (!pace.isFinite() || pace <= 0.0) return null
            val heartRate = if (heartRateSec >= minCoverageSec) {
                (heartRateWeighted / heartRateSec).roundToInt()
            } else {
                null
            }
            return HalfAggregate(paceSecPerKm = pace, averageHeartRate = heartRate)
        }
    }

    private data class HalfAggregate(val paceSecPerKm: Double, val averageHeartRate: Int?)

    private data class SplitAxis(val total: Double, val amounts: List<Double>, val byDistance: Boolean)

    private companion object {
        val PT_BR = Locale.forLanguageTag("pt-BR")
        val PACING_EVIDENCE = listOf("EV-ABBISS-2008", "EV-DANIELS-2014")
        const val NEGATIVE_SPLIT_PERCENT = -2.0
        const val FADE_THRESHOLD_PERCENT = 3.0
        const val STABLE_PACE_PERCENT = 3.0
        const val DRIFT_THRESHOLD_PERCENT = 5.0
        const val MIN_HALF_COVERAGE_RATIO = 0.5
    }
}
