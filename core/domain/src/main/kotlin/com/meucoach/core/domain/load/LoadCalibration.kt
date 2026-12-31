package com.meucoach.core.domain.load

/**
 * Status of the ACWR for display and verdict purposes (ADR 0046, R-LOAD-03).
 *
 * Only [NO_ALERT], [LOW], [ABOVE_RANGE] and [HIGH] are verdicts derived from a
 * reliable ratio. [INSUFFICIENT_DATA], [STALE] and [CALIBRATING] are
 * informational states: an incomplete or stale window never becomes a
 * physiological verdict.
 */
enum class AcwrStatus {
    INSUFFICIENT_DATA,
    STALE,
    CALIBRATING,
    NO_ALERT,
    LOW,
    ABOVE_RANGE,
    HIGH,
    ;

    /** True only for reliable out-of-band ratios that warrant an alert. */
    val isAlert: Boolean
        get() = this == LOW || this == ABOVE_RANGE || this == HIGH

    /** True when a reliable ratio produced a verdict (alerting or not). */
    val isVerdict: Boolean
        get() = isAlert || this == NO_ALERT
}

/**
 * Resolves the ACWR status from the snapshot (ADR 0046, R-LOAD-03).
 *
 * A missing ratio is stale or insufficient depending on [LoadSnapshot.dataState].
 * An unreliable ratio is always [AcwrStatus.CALIBRATING], never an alert, even
 * when its raw value exceeds [LoadSnapshot.ACWR_MAX]. Reliable ratios preserve
 * the documented thresholds: high above 1.5, above range above 1.3, low below
 * 0.8, no alert otherwise.
 */
fun LoadSnapshot.acwrStatus(): AcwrStatus {
    val ratio = acwr
    if (ratio == null) {
        return if (dataState == LoadDataState.STALE) {
            AcwrStatus.STALE
        } else {
            AcwrStatus.INSUFFICIENT_DATA
        }
    }
    if (!acwrReliable) return AcwrStatus.CALIBRATING
    return when {
        ratio > LoadSnapshot.ACWR_MAX -> AcwrStatus.HIGH
        ratio > LoadSnapshot.ACWR_PROGRESSION_MAX -> AcwrStatus.ABOVE_RANGE
        ratio < LoadSnapshot.ACWR_PROGRESSION_MIN -> AcwrStatus.LOW
        else -> AcwrStatus.NO_ALERT
    }
}

/**
 * FR-405 / ADR 0046 §2.4: a ratio computed over an incomplete 28-day window is
 * informative, never a verdict. The UI shows it as "em calibração" with the
 * objective baseline progress ("N de 28 dias de histórico"), never as
 * "carga subiu rápido".
 *
 * Returns null when the ratio is reliable (nothing to declare) or when there
 * is no fresh objective history to report — a stale source says "desatualizado"
 * and an empty one falls back to the existing "insufficient data" copy.
 */
fun LoadSnapshot.calibrationNote(): String? {
    if (acwrReliable) return null
    if (!coverage.sourceFresh || baselineDays <= 0) return null
    return "$baselineDays de ${coverage.daysInWindow} dias de histórico; aumento em calibração"
}
