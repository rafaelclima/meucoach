package com.meucoach.core.domain.readiness

import com.meucoach.core.model.ReadinessLevel
import io.kotest.property.Arb
import io.kotest.property.PropTestConfig
import io.kotest.property.arbitrary.arbitrary
import io.kotest.property.arbitrary.bind
import io.kotest.property.arbitrary.boolean
import io.kotest.property.arbitrary.double
import io.kotest.property.arbitrary.int
import io.kotest.property.arbitrary.orNull
import io.kotest.property.checkAll
import kotlinx.coroutines.runBlocking
import org.assertj.core.api.Assertions.assertThat
import org.junit.Test

/**
 * Property invariants of the readiness calculator (SPORTS_SCIENCE §11.3, T-19):
 * score always inside 0..100, level bands consistent with the score after
 * caps, and flag implications the quality gate relies on. Fixed seed.
 */
class ReadinessPropertyTest {

    private data class Fixture(
        val checkIn: SubjectiveCheckIn?,
        val sleep: SleepMetrics?,
        val hrv: HrvMetrics?,
        val restingHeartRate: RestingHeartRateMetrics?,
        val signals: ReadinessSignals,
    )

    @Test
    fun `score and level stay consistent for every input combination`() {
        runBlocking {
            checkAll(PropTestConfig(seed = SEED, iterations = ITERATIONS), fixtureArb) { fixture ->
                val result = ReadinessCalculator.calculate(
                    checkIn = fixture.checkIn,
                    sleep = fixture.sleep,
                    hrv = fixture.hrv,
                    restingHeartRate = fixture.restingHeartRate,
                    signals = fixture.signals,
                )

                assertThat(result.score).isBetween(0, 100)
                assertThat(result.components.values).allSatisfy { component ->
                    assertThat(component).isBetween(0, 100)
                }
                if (result.level == ReadinessLevel.GREEN) {
                    assertThat(result.score).isGreaterThanOrEqualTo(70)
                }
                if (result.level == ReadinessLevel.RED) {
                    assertThat(result.score).isLessThanOrEqualTo(39)
                }
                if (fixture.signals.illnessOrInjury) {
                    assertThat(result.level).isEqualTo(ReadinessLevel.RED)
                    assertThat(result.score).isLessThanOrEqualTo(29)
                }
                if (result.components.isNotEmpty() && result.level != ReadinessLevel.GREEN) {
                    assertThat(result.flags).contains(ReadinessFlag.NO_QUALITY)
                }
                if (ReadinessFlag.SHORT_SLEEP in result.flags) {
                    assertThat(fixture.sleep?.durationMin).isNotNull()
                    assertThat(fixture.sleep!!.durationMin).isLessThan(360)
                }
                assertThat(result.missing).isEqualTo(ReadinessComponent.entries.toSet() - result.components.keys)
            }
        }
    }

    private val checkInArb = Arb.bind(
        Arb.int(1..5),
        Arb.int(1..5),
        Arb.int(1..5),
        Arb.int(1..5),
    ) { sleepQuality, fatigue, soreness, stress ->
        SubjectiveCheckIn(sleepQuality, fatigue, soreness, stress)
    }

    private val sleepArb = arbitrary { SleepMetrics(Arb.int(0..960).bind()) }

    private val hrvArb = arbitrary {
        HrvMetrics(
            rmssd7dMs = Arb.double(10.0..150.0).bind(),
            baseline60dMs = Arb.double(10.0..150.0).bind(),
            meanLog7d = Arb.double(3.0..5.0).bind(),
            meanLog60d = Arb.double(3.0..5.0).bind(),
            sdLnMs = Arb.double(0.05..0.8).bind(),
            validNights = Arb.int(0..14).bind(),
        )
    }

    private val restingHeartRateArb = arbitrary {
        RestingHeartRateMetrics(
            average7dBpm = Arb.int(35..95).bind().toDouble(),
            baseline30dBpm = Arb.int(35..95).bind().toDouble(),
        )
    }

    private val fixtureArb = arbitrary {
        Fixture(
            checkIn = checkInArb.orNull().bind(),
            sleep = sleepArb.orNull().bind(),
            hrv = hrvArb.orNull().bind(),
            restingHeartRate = restingHeartRateArb.orNull().bind(),
            signals = ReadinessSignals(
                illnessOrInjury = Arb.boolean().bind(),
                restingHeartRateElevatedTwoDays = Arb.boolean().bind(),
            ),
        )
    }

    private companion object {
        const val SEED = 20261218L
        const val ITERATIONS = 300
    }
}
