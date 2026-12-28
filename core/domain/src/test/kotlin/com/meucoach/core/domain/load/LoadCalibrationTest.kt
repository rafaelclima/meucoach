package com.meucoach.core.domain.load

import org.assertj.core.api.Assertions.assertThat
import org.junit.Test

/**
 * ACWR status contract (ADR 0046, R-LOAD-03): an unreliable ratio is always
 * informative ("em calibração") and never a verdict, regardless of its raw
 * value. Reliable ratios keep the documented thresholds (1.5 high, 1.3 above
 * range, 0.8 low).
 */
class LoadCalibrationTest {

    private fun snapshot(acwr: Double?, sourceFresh: Boolean = true, daysWithoutData: Int = 0): LoadSnapshot {
        val daysWithLoad = 12
        val daysWithoutActivity = 28 - daysWithLoad - daysWithoutData
        return LoadSnapshot(
            daily = emptyList(),
            ctlSeries = emptyList(),
            atlSeries = emptyList(),
            ctl = 0.0,
            atl = 0.0,
            tsb = 0.0,
            acuteAverage7d = 50.0,
            chronicAverage28d = 50.0,
            acwr = acwr,
            monotony = 1.2,
            missingDays = 0,
            coverage = LoadCoverage(
                daysInWindow = 28,
                daysWithLoad = daysWithLoad,
                daysWithoutActivity = daysWithoutActivity,
                daysWithoutData = daysWithoutData,
                lastActivityAt = null,
                sourceFresh = sourceFresh,
            ),
        )
    }

    @Test
    fun `null acwr with insufficient data is insufficient data`() {
        val s = snapshot(acwr = null)

        assertThat(s.dataState).isEqualTo(LoadDataState.INSUFFICIENT)
        assertThat(s.acwrStatus()).isEqualTo(AcwrStatus.INSUFFICIENT_DATA)
        assertThat(s.acwrStatus().isAlert).isFalse()
        assertThat(s.acwrStatus().isVerdict).isFalse()
    }

    @Test
    fun `null acwr with stale source is stale`() {
        val s = snapshot(acwr = null, sourceFresh = false)

        assertThat(s.dataState).isEqualTo(LoadDataState.STALE)
        assertThat(s.acwrStatus()).isEqualTo(AcwrStatus.STALE)
        assertThat(s.acwrStatus().isAlert).isFalse()
        assertThat(s.acwrStatus().isVerdict).isFalse()
    }

    @Test
    fun `unreliable acwr one point six is calibrating and never high`() {
        val s = snapshot(acwr = 1.6, daysWithoutData = 2)

        assertThat(s.acwrReliable).isFalse()
        assertThat(s.acwrStatus()).isEqualTo(AcwrStatus.CALIBRATING)
        assertThat(s.acwrStatus()).isNotEqualTo(AcwrStatus.HIGH)
        assertThat(s.acwrStatus().isAlert).isFalse()
        assertThat(s.acwrStatus().isVerdict).isFalse()
    }

    @Test
    fun `unreliable acwr one point seven is calibrating and never high`() {
        val s = snapshot(acwr = 1.7, daysWithoutData = 2)

        assertThat(s.acwrReliable).isFalse()
        assertThat(s.acwrStatus()).isEqualTo(AcwrStatus.CALIBRATING)
        assertThat(s.acwrStatus()).isNotEqualTo(AcwrStatus.HIGH)
        assertThat(s.acwrStatus().isAlert).isFalse()
    }

    @Test
    fun `reliable acwr above one point five is high`() {
        val s = snapshot(acwr = 1.51)

        assertThat(s.acwrReliable).isTrue()
        assertThat(s.acwrStatus()).isEqualTo(AcwrStatus.HIGH)
        assertThat(s.acwrStatus().isAlert).isTrue()
        assertThat(s.acwrStatus().isVerdict).isTrue()
    }

    @Test
    fun `reliable acwr exactly one point five is above range`() {
        val s = snapshot(acwr = 1.5)

        assertThat(s.acwrStatus()).isEqualTo(AcwrStatus.ABOVE_RANGE)
        assertThat(s.acwrStatus().isAlert).isTrue()
    }

    @Test
    fun `reliable acwr one point three one is above range`() {
        val s = snapshot(acwr = 1.31)

        assertThat(s.acwrStatus()).isEqualTo(AcwrStatus.ABOVE_RANGE)
        assertThat(s.acwrStatus().isAlert).isTrue()
    }

    @Test
    fun `reliable acwr exactly one point three has no alert`() {
        val s = snapshot(acwr = 1.3)

        assertThat(s.acwrStatus()).isEqualTo(AcwrStatus.NO_ALERT)
        assertThat(s.acwrStatus().isAlert).isFalse()
        assertThat(s.acwrStatus().isVerdict).isTrue()
    }

    @Test
    fun `reliable acwr exactly zero point eight has no alert`() {
        val s = snapshot(acwr = 0.8)

        assertThat(s.acwrStatus()).isEqualTo(AcwrStatus.NO_ALERT)
        assertThat(s.acwrStatus().isAlert).isFalse()
    }

    @Test
    fun `reliable acwr zero point seven nine is low`() {
        val s = snapshot(acwr = 0.79)

        assertThat(s.acwrStatus()).isEqualTo(AcwrStatus.LOW)
        assertThat(s.acwrStatus().isAlert).isTrue()
        assertThat(s.acwrStatus().isVerdict).isTrue()
    }

    @Test
    fun `reliable acwr one point zero has no alert`() {
        val s = snapshot(acwr = 1.0)

        assertThat(s.acwrStatus()).isEqualTo(AcwrStatus.NO_ALERT)
        assertThat(s.acwrStatus().isAlert).isFalse()
    }
}
