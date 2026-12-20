package com.meucoach.core.domain.profile

import com.meucoach.core.domain.calibration.CalibrationManualCheck
import com.meucoach.core.domain.calibration.CalibrationResult
import com.meucoach.core.domain.calibration.CalibrationTier
import com.meucoach.core.model.ActivitySource
import com.meucoach.core.model.ActivitySummary
import com.meucoach.core.model.AthleteProfile
import com.meucoach.core.model.DailyMetrics
import com.meucoach.core.model.DataConfidence
import com.meucoach.core.model.Distance
import com.meucoach.core.model.Pace
import com.meucoach.core.model.Sex
import com.meucoach.core.model.Sport
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.within
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

class ProfileSyncCalculatorTest {
    private val today = LocalDate.of(2026, 12, 19)

    @Test
    fun `imported activity above the profile max heart rate produces an update offer`() {
        val profile = profile(maxHeartRateObserved = 185)

        val offer = ProfileSyncCalculator.maxHeartRateUpdate(
            profile,
            listOf(
                activity(id = "a-1", maxHeartRate = 186),
                activity(id = "a-2", maxHeartRate = 180),
            ),
        )

        assertThat(offer).isNotNull
        assertThat(offer?.currentBpm).isEqualTo(185)
        assertThat(offer?.observedBpm).isEqualTo(186)
        val equal = ProfileSyncCalculator.maxHeartRateUpdate(
            profile(maxHeartRateObserved = 186),
            listOf(activity("a-1", 186)),
        )
        val missing = ProfileSyncCalculator.maxHeartRateUpdate(
            profile(maxHeartRateObserved = null),
            listOf(activity("a-1", 186)),
        )
        assertThat(equal).isNull()
        assertThat(missing).isNull()
    }

    @Test
    fun `resting heart rate diverges from seven day average`() {
        val profile = profile(restingHeartRate = 55)

        val offer = ProfileSyncCalculator.restingHeartRateUpdate(
            profile,
            metrics(
                today.minusDays(5) to 50.0,
                today.minusDays(4) to 50.0,
                today.minusDays(3) to 50.0,
                today.minusDays(2) to 50.0,
                today.minusDays(1) to 50.0,
                today to 51.0,
            ),
            today,
        )

        assertThat(offer).isNotNull
        assertThat(offer?.proposedBpm).isEqualTo(50)
        assertThat(offer?.currentBpm).isEqualTo(55)
        assertThat(offer?.days).isEqualTo(6)
        assertThat(offer?.recentAverageBpm).isCloseTo(50.1667, within(0.0001))

        assertThat(
            ProfileSyncCalculator.restingHeartRateUpdate(
                profile,
                metrics(today.minusDays(2) to 53.0, today.minusDays(1) to 53.0, today to 53.0),
                today,
            ),
        ).isNull()
        assertThat(
            ProfileSyncCalculator.restingHeartRateUpdate(
                profile,
                metrics(today.minusDays(1) to 50.0, today to 50.0),
                today,
            ),
        ).isNull()
        assertThat(
            ProfileSyncCalculator.restingHeartRateUpdate(
                profile,
                metrics(
                    today.minusDays(8) to 40.0,
                    today.minusDays(7) to 40.0,
                    today.minusDays(6) to 40.0,
                ),
                today,
            ),
        ).isNull()
    }

    @Test
    fun `manual calibration values beyond candidate tolerance are flagged`() {
        val candidate = candidate(lthr = 164, paceSecPerKm = 376)

        val lthrDiverge = CalibrationManualCheck.check(185, Pace.fromSecondsPerKm(376), candidate)
        val paceDiverge = CalibrationManualCheck.check(164, Pace.fromSecondsPerKm(409), candidate)
        val close = CalibrationManualCheck.check(166, Pace.fromSecondsPerKm(380), candidate)

        assertThat(lthrDiverge?.isDivergent).isTrue()
        assertThat(lthrDiverge?.lthrDeltaBpm).isEqualTo(21)
        assertThat(paceDiverge?.isDivergent).isTrue()
        assertThat(paceDiverge?.paceDeltaSecPerKm).isEqualTo(33)
        assertThat(close?.isDivergent).isFalse()
        assertThat(CalibrationManualCheck.check(185, null, null)).isNull()
    }

    private fun profile(restingHeartRate: Int? = 55, maxHeartRateObserved: Int? = 185) = AthleteProfile(
        id = "athlete-1",
        birthDate = LocalDate.of(1988, 1, 1),
        sex = Sex.MALE,
        restingHeartRate = restingHeartRate,
        maxHeartRateObserved = maxHeartRateObserved,
    )

    private fun activity(id: String, maxHeartRate: Int?) = ActivitySummary(
        id = id,
        source = ActivitySource.GPX,
        sport = Sport.RUNNING,
        startTime = Instant.parse("2026-11-08T10:00:00Z"),
        durationSec = 1_800,
        distance = Distance(5_000.0),
        maxHeartRate = maxHeartRate,
    )

    private fun metrics(vararg values: Pair<LocalDate, Double>) = values.map { (date, rhr) ->
        DailyMetrics(date = date, restingHeartRate = rhr)
    }

    private fun candidate(lthr: Int?, paceSecPerKm: Int?) = CalibrationResult(
        tier = CalibrationTier.B,
        vdot = 30.83,
        thresholdPace = paceSecPerKm?.let(Pace::fromSecondsPerKm),
        lthr = lthr,
        confidence = DataConfidence.MEDIUM,
        ruleId = "R-CAL-02",
        evidenceIds = listOf("EV-DANIELS-2014"),
        warnings = emptySet(),
        recommendation = "Sintético.",
    )
}
