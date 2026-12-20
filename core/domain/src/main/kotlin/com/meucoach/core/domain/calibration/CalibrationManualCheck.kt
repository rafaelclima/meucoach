package com.meucoach.core.domain.calibration

import com.meucoach.core.model.Pace
import kotlin.math.abs

/**
 * Divergence between a manual threshold edit and the deterministic candidate
 * estimate from recent training efforts (ADR 0089, F-11/N-01).
 *
 * The thresholds are product conventions: at least 5 bpm for LTHR and 10 s/km
 * for threshold pace. Below them the manual value is treated as the same
 * intent as the estimate; at or above them the user has to confirm the manual
 * override explicitly before saving.
 */
data class ManualCalibrationDivergence(
    val candidateLthr: Int?,
    val candidateThresholdPace: Pace?,
    val lthrDeltaBpm: Int?,
    val paceDeltaSecPerKm: Int?,
) {
    val isDivergent: Boolean
        get() = (lthrDeltaBpm != null && lthrDeltaBpm >= CalibrationManualCheck.LTHR_TOLERANCE_BPM) ||
            (paceDeltaSecPerKm != null && paceDeltaSecPerKm >= CalibrationManualCheck.PACE_TOLERANCE_SEC_PER_KM)
}

object CalibrationManualCheck {
    const val LTHR_TOLERANCE_BPM = 5
    const val PACE_TOLERANCE_SEC_PER_KM = 10

    /**
     * Compares the manually edited LTHR/threshold pace with the candidate
     * estimate. Returns `null` when there is no candidate with threshold
     * numbers (nothing to compare against).
     */
    fun check(manualLthr: Int?, manualPace: Pace?, candidate: CalibrationResult?): ManualCalibrationDivergence? {
        if (candidate == null) return null
        val candidateLthr = candidate.lthr
        val candidatePace = candidate.thresholdPace
        if (candidateLthr == null && candidatePace == null) return null
        val lthrDelta = if (manualLthr != null && candidateLthr != null) {
            abs(manualLthr - candidateLthr)
        } else {
            null
        }
        val paceDelta = if (manualPace != null && candidatePace != null) {
            abs(manualPace.secondsPerKm - candidatePace.secondsPerKm)
        } else {
            null
        }
        return ManualCalibrationDivergence(
            candidateLthr = candidateLthr,
            candidateThresholdPace = candidatePace,
            lthrDeltaBpm = lthrDelta,
            paceDeltaSecPerKm = paceDelta,
        )
    }
}
