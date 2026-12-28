package com.meucoach.core.domain.insights

import com.meucoach.core.model.ActivityLap
import com.meucoach.core.model.ActivityModality
import com.meucoach.core.model.ActivitySample
import com.meucoach.core.model.ActivitySource
import com.meucoach.core.model.DataConfidence
import com.meucoach.core.model.ImportedActivity
import com.meucoach.core.model.ModalitySource
import com.meucoach.core.model.Pace
import com.meucoach.core.model.Sport
import org.assertj.core.api.Assertions.assertThat
import org.junit.Test
import java.time.Instant

class ActivityInsightsCalculatorTest {
    private val calculator = ActivityInsightsCalculator()

    @Test
    fun `detects a negative split`() {
        val insight = calculator.calculate(
            listOf(
                lap(index = 0, durationSec = 360, distanceM = 1_000.0),
                lap(index = 1, durationSec = 330, distanceM = 1_000.0),
            ),
        ).single()

        assertThat(insight.ruleId).isEqualTo(ActivityInsightRules.PACING)
        assertThat(insight.evidenceIds).containsExactly("EV-ABBISS-2008", "EV-DANIELS-2014")
        assertThat(insight.confidence).isEqualTo(DataConfidence.MEDIUM)
        assertThat(insight.tone).isEqualTo(ActivityInsightTone.POSITIVE)
        assertThat(insight.message).contains("segunda metade foi 8,3% mais rápida")
    }

    @Test
    fun `recognizes an even pace`() {
        val insight = calculator.calculate(
            listOf(
                lap(index = 0, durationSec = 360, distanceM = 1_000.0),
                lap(index = 1, durationSec = 366, distanceM = 1_000.0),
            ),
        ).single()

        assertThat(insight.tone).isEqualTo(ActivityInsightTone.POSITIVE)
        assertThat(insight.message).contains("Ritmo constante")
    }

    @Test
    fun `flags a fading second half`() {
        val insight = calculator.calculate(
            listOf(
                lap(index = 0, durationSec = 360, distanceM = 1_000.0),
                lap(index = 1, durationSec = 400, distanceM = 1_000.0),
            ),
        ).single()

        assertThat(insight.tone).isEqualTo(ActivityInsightTone.WARNING)
        assertThat(insight.message).contains("O ritmo caiu 11,1%")
    }

    @Test
    fun `adds a heart rate drift warning when pace is stable`() {
        val insights = calculator.calculate(
            listOf(
                lap(index = 0, durationSec = 360, distanceM = 1_000.0, heartRate = 150),
                lap(index = 1, durationSec = 360, distanceM = 1_000.0, heartRate = 160),
            ),
        )

        val drift = insights.single { it.ruleId == ActivityInsightRules.HEART_RATE_DRIFT }
        assertThat(drift.evidenceIds).containsExactly("EV-FRIEL-2018")
        assertThat(drift.confidence).isEqualTo(DataConfidence.LOW)
        assertThat(drift.tone).isEqualTo(ActivityInsightTone.WARNING)
        assertThat(drift.message).contains("FC subiu 6,7%")
    }

    @Test
    fun `does not report drift for a small heart rate change`() {
        val insights = calculator.calculate(
            listOf(
                lap(index = 0, durationSec = 360, distanceM = 1_000.0, heartRate = 150),
                lap(index = 1, durationSec = 360, distanceM = 1_000.0, heartRate = 152),
            ),
        )

        assertThat(insights.map { it.ruleId }).containsExactly(ActivityInsightRules.PACING)
    }

    @Test
    fun `skips drift when the pace also faded`() {
        val insights = calculator.calculate(
            listOf(
                lap(index = 0, durationSec = 360, distanceM = 1_000.0, heartRate = 150),
                lap(index = 1, durationSec = 400, distanceM = 1_000.0, heartRate = 170),
            ),
        )

        assertThat(insights.map { it.ruleId }).containsExactly(ActivityInsightRules.PACING)
    }

    @Test
    fun `treadmill fade blames belt changes instead of heat`() {
        val insight = calculator.calculate(
            listOf(
                lap(index = 0, durationSec = 360, distanceM = 1_000.0),
                lap(index = 1, durationSec = 400, distanceM = 1_000.0),
            ),
            ActivityModality.TREADMILL,
        ).single()

        assertThat(insight.message).contains("troca de velocidade do cinto")
        assertThat(insight.message).doesNotContain("calor")
    }

    @Test
    fun `treadmill heart rate drift does not cite heat`() {
        val insights = calculator.calculate(
            listOf(
                lap(index = 0, durationSec = 360, distanceM = 1_000.0, heartRate = 150),
                lap(index = 1, durationSec = 360, distanceM = 1_000.0, heartRate = 160),
            ),
            ActivityModality.TREADMILL,
        )

        val drift = insights.single { it.ruleId == ActivityInsightRules.HEART_RATE_DRIFT }
        assertThat(drift.message).contains("Fadiga pode explicar")
        assertThat(drift.message).doesNotContain("Calor", "desidratação")
    }

    @Test
    fun `outdoor copy keeps the heat hypothesis`() {
        val fade = calculator.calculate(
            listOf(
                lap(index = 0, durationSec = 360, distanceM = 1_000.0),
                lap(index = 1, durationSec = 400, distanceM = 1_000.0),
            ),
            ActivityModality.OUTDOOR,
        ).single()
        assertThat(fade.message).contains("calor")

        val drift = calculator.calculate(
            listOf(
                lap(index = 0, durationSec = 360, distanceM = 1_000.0, heartRate = 150),
                lap(index = 1, durationSec = 360, distanceM = 1_000.0, heartRate = 160),
            ),
            ActivityModality.OUTDOOR,
        ).single { it.ruleId == ActivityInsightRules.HEART_RATE_DRIFT }
        assertThat(drift.message).contains("Calor")
    }

    @Test
    fun `unknown modality does not invent heat or dehydration`() {
        val fade = calculator.calculate(
            listOf(
                lap(index = 0, durationSec = 360, distanceM = 1_000.0),
                lap(index = 1, durationSec = 400, distanceM = 1_000.0),
            ),
            ActivityModality.UNKNOWN,
        ).single()
        assertThat(fade.message).contains("Pode ser fadiga ou largada forte.")
        assertThat(fade.message).doesNotContain("calor", "Calor", "desidratação")

        val drift = calculator.calculate(
            listOf(
                lap(index = 0, durationSec = 360, distanceM = 1_000.0, heartRate = 150),
                lap(index = 1, durationSec = 360, distanceM = 1_000.0, heartRate = 160),
            ),
            ActivityModality.UNKNOWN,
        ).single { it.ruleId == ActivityInsightRules.HEART_RATE_DRIFT }
        assertThat(drift.message).contains("Fadiga pode explicar")
        assertThat(drift.message).doesNotContain("calor", "Calor", "desidratação")
    }

    @Test
    fun `splits unequal odd laps at half of the accumulated distance`() {
        // 1 km + 2 km + 1 km: true halves are 2 km each, not the first two laps vs the last.
        val insight = calculator.calculate(
            listOf(
                lap(index = 0, durationSec = 360, distanceM = 1_000.0),
                lap(index = 1, durationSec = 720, distanceM = 2_000.0),
                lap(index = 2, durationSec = 400, distanceM = 1_000.0),
            ),
        ).single()

        // First half: 360 + 360 = 720 s / 2 km = 360 s/km.
        // Second half: 360 + 400 = 760 s / 2 km = 380 s/km (5.6% fade).
        assertThat(insight.ruleId).isEqualTo(ActivityInsightRules.PACING)
        assertThat(insight.tone).isEqualTo(ActivityInsightTone.WARNING)
        assertThat(insight.message).contains("O ritmo caiu 5,6%")
    }

    @Test
    fun `falls back to time and lap pace when no lap carries distance`() {
        // 5 min + 5 min + 5 min without distance: split at 7:30; lap pace stands in for distance pace.
        val insight = calculator.calculate(
            listOf(
                lap(
                    index = 0,
                    durationSec = 300,
                    distanceM = 0.0,
                    averagePace = Pace.fromSecondsPerKm(360),
                ),
                lap(
                    index = 1,
                    durationSec = 300,
                    distanceM = 0.0,
                    averagePace = Pace.fromSecondsPerKm(360),
                ),
                lap(
                    index = 2,
                    durationSec = 300,
                    distanceM = 0.0,
                    averagePace = Pace.fromSecondsPerKm(400),
                ),
            ),
        ).single()

        assertThat(insight.tone).isEqualTo(ActivityInsightTone.WARNING)
        assertThat(insight.message).contains("O ritmo caiu 7,4%")
    }

    @Test
    fun `falls back to time when every lap has distance null`() {
        val insight = calculator.calculate(
            listOf(
                lap(index = 0, durationSec = 300, distanceM = null, averagePace = Pace.fromSecondsPerKm(360)),
                lap(index = 1, durationSec = 300, distanceM = null, averagePace = Pace.fromSecondsPerKm(400)),
            ),
        ).single()

        assertThat(insight.tone).isEqualTo(ActivityInsightTone.WARNING)
        assertThat(insight.message).contains("O ritmo caiu 11,1%")
    }

    @Test
    fun `falls back to time using every lap when distances are mixed`() {
        val insight = calculator.calculate(
            listOf(
                lap(
                    index = 0,
                    durationSec = 300,
                    distanceM = 1_000.0,
                    averagePace = Pace.fromSecondsPerKm(360),
                ),
                lap(
                    index = 1,
                    durationSec = 300,
                    distanceM = null,
                    averagePace = Pace.fromSecondsPerKm(400),
                ),
            ),
        ).single()

        assertThat(insight.tone).isEqualTo(ActivityInsightTone.WARNING)
        assertThat(insight.message).contains("O ritmo caiu 11,1%")
    }

    @Test
    fun `mixed missing distance without lap pace yields no invented insight`() {
        assertThat(
            calculator.calculate(
                listOf(
                    lap(index = 0, durationSec = 300, distanceM = 1_000.0),
                    lap(index = 1, durationSec = 300, distanceM = null),
                ),
            ),
        ).isEmpty()
    }

    @Test
    fun `returns no insight without distance or lap pace`() {
        assertThat(
            calculator.calculate(
                listOf(
                    lap(index = 0, durationSec = 300, distanceM = 0.0),
                    lap(index = 1, durationSec = 300, distanceM = 0.0),
                ),
            ),
        ).isEmpty()
    }

    @Test
    fun `returns no insight without at least two laps`() {
        assertThat(calculator.calculate(emptyList())).isEmpty()
        assertThat(
            calculator.calculate(listOf(lap(index = 0, durationSec = 360, distanceM = 1_000.0))),
        ).isEmpty()
    }

    @Test
    fun `returns no insight when a half has no distance`() {
        assertThat(
            calculator.calculate(
                listOf(
                    lap(index = 0, durationSec = 360, distanceM = 1_000.0),
                    lap(index = 1, durationSec = 60, distanceM = 0.0),
                ),
            ),
        ).isEmpty()
    }

    @Test
    fun `handles an odd number of laps`() {
        val insights = calculator.calculate(
            listOf(
                lap(index = 0, durationSec = 360, distanceM = 1_000.0),
                lap(index = 1, durationSec = 360, distanceM = 1_000.0),
                lap(index = 2, durationSec = 360, distanceM = 1_000.0),
            ),
        )

        assertThat(insights.single().ruleId).isEqualTo(ActivityInsightRules.PACING)
        assertThat(insights.single().tone).isEqualTo(ActivityInsightTone.POSITIVE)
    }

    @Test
    fun `activity insights prefer valid laps over samples`() {
        val insight = calculator.calculateForActivity(
            activity(
                durationSec = 600,
                samples = listOf(
                    sample(0, speedMps = 2.5),
                    sample(300, speedMps = 3.0),
                    sample(600, speedMps = 3.0),
                ),
                laps = listOf(
                    lap(index = 0, durationSec = 360, distanceM = 1_000.0),
                    lap(index = 1, durationSec = 400, distanceM = 1_000.0),
                ),
            ),
        ).single()

        assertThat(insight.ruleId).isEqualTo(ActivityInsightRules.PACING)
        assertThat(insight.confidence).isEqualTo(DataConfidence.MEDIUM)
        assertThat(insight.tone).isEqualTo(ActivityInsightTone.WARNING)
        assertThat(insight.message).contains("O ritmo caiu 11,1%")
    }

    @Test
    fun `activity insights fall back to samples when laps are insufficient`() {
        val insight = calculator.calculateForActivity(
            activity(
                durationSec = 600,
                samples = listOf(
                    sample(0, speedMps = 2.5),
                    sample(300, speedMps = 2.0),
                    sample(600, speedMps = 2.0),
                ),
                laps = listOf(lap(index = 0, durationSec = 360, distanceM = 1_000.0)),
            ),
        ).single()

        assertThat(insight.ruleId).isEqualTo(ActivityInsightRules.PACING)
        assertThat(insight.confidence).isEqualTo(DataConfidence.LOW)
        assertThat(insight.tone).isEqualTo(ActivityInsightTone.WARNING)
        assertThat(insight.message).contains("O ritmo caiu 25,0%")
    }

    @Test
    fun `sample fallback detects a negative split`() {
        val insight = calculator.calculateForActivity(
            activity(
                durationSec = 600,
                samples = listOf(
                    sample(0, speedMps = 2.5),
                    sample(300, speedMps = 3.0),
                    sample(600, speedMps = 3.0),
                ),
            ),
        ).single()

        assertThat(insight.ruleId).isEqualTo(ActivityInsightRules.PACING)
        assertThat(insight.evidenceIds).containsExactly("EV-ABBISS-2008", "EV-DANIELS-2014")
        assertThat(insight.confidence).isEqualTo(DataConfidence.LOW)
        assertThat(insight.tone).isEqualTo(ActivityInsightTone.POSITIVE)
        assertThat(insight.message).contains("segunda metade foi 16,7% mais rápida")
    }

    @Test
    fun `sample fallback orders samples and ignores duplicate timestamps`() {
        val insight = calculator.calculateForActivity(
            activity(
                durationSec = 600,
                samples = listOf(
                    sample(600, speedMps = 2.5),
                    sample(300, speedMps = 2.5),
                    sample(0, speedMps = 2.5),
                    sample(300, speedMps = 2.5),
                ),
            ),
        ).single()

        assertThat(insight.confidence).isEqualTo(DataConfidence.LOW)
        assertThat(insight.tone).isEqualTo(ActivityInsightTone.POSITIVE)
        assertThat(insight.message).contains("Ritmo constante")
    }

    @Test
    fun `sample fallback adds heart rate drift when pace is stable`() {
        val insights = calculator.calculateForActivity(
            activity(
                durationSec = 600,
                samples = listOf(
                    sample(0, speedMps = 2.5, heartRate = 150),
                    sample(300, speedMps = 2.5, heartRate = 160),
                    sample(600, speedMps = 2.5, heartRate = 160),
                ),
            ),
        )

        assertThat(insights.map { it.ruleId })
            .containsExactly(ActivityInsightRules.PACING, ActivityInsightRules.HEART_RATE_DRIFT)
        assertThat(insights).allSatisfy { insight ->
            assertThat(insight.confidence).isEqualTo(DataConfidence.LOW)
        }
        val drift = insights.single { it.ruleId == ActivityInsightRules.HEART_RATE_DRIFT }
        assertThat(drift.evidenceIds).containsExactly("EV-FRIEL-2018")
        assertThat(drift.tone).isEqualTo(ActivityInsightTone.WARNING)
        assertThat(drift.message).contains("FC subiu 6,7%")
    }

    @Test
    fun `sample fallback skips drift without heart rate coverage in both halves`() {
        val withoutHeartRate = calculator.calculateForActivity(
            activity(
                durationSec = 600,
                samples = listOf(
                    sample(0, speedMps = 2.5),
                    sample(300, speedMps = 2.5),
                    sample(600, speedMps = 2.5),
                ),
            ),
        )
        assertThat(withoutHeartRate.map { it.ruleId }).containsExactly(ActivityInsightRules.PACING)

        val sparseHeartRate = calculator.calculateForActivity(
            activity(
                durationSec = 600,
                samples = listOf(
                    sample(0, speedMps = 2.5, heartRate = 150),
                    sample(100, speedMps = 2.5),
                    sample(300, speedMps = 2.5, heartRate = 160),
                    sample(400, speedMps = 2.5),
                    sample(600, speedMps = 2.5),
                ),
            ),
        )
        assertThat(sparseHeartRate.map { it.ruleId }).containsExactly(ActivityInsightRules.PACING)
    }

    @Test
    fun `sample fallback respects modality copy without inventing heat`() {
        val samples = listOf(
            sample(0, speedMps = 2.5),
            sample(300, speedMps = 2.0),
            sample(600, speedMps = 2.0),
        )

        val treadmill = calculator.calculateForActivity(
            activity(durationSec = 600, samples = samples, modality = ActivityModality.TREADMILL),
        ).single()
        assertThat(treadmill.message).contains("troca de velocidade do cinto")
        assertThat(treadmill.message).doesNotContain("calor")

        val unknown = calculator.calculateForActivity(
            activity(durationSec = 600, samples = samples, modality = ActivityModality.UNKNOWN),
        ).single()
        assertThat(unknown.message).contains("Pode ser fadiga ou largada forte.")
        assertThat(unknown.message).doesNotContain("calor", "Calor", "desidratação")
    }

    @Test
    fun `sample fallback without speed yields no insight`() {
        val coordinatesOnly = activity(
            durationSec = 600,
            samples = listOf(
                ActivitySample(offsetSec = 0, latitude = -5.80, longitude = -35.20, heartRate = 150),
                ActivitySample(offsetSec = 300, latitude = -5.81, longitude = -35.20, heartRate = 160),
                ActivitySample(offsetSec = 600, latitude = -5.82, longitude = -35.20, heartRate = 165),
            ),
        )
        assertThat(calculator.calculateForActivity(coordinatesOnly)).isEmpty()

        val stoppedSpeed = activity(
            durationSec = 600,
            samples = listOf(
                sample(0, speedMps = 0.0, heartRate = 150),
                sample(300, speedMps = 0.0, heartRate = 160),
                sample(600, speedMps = 0.0, heartRate = 165),
            ),
        )
        assertThat(calculator.calculateForActivity(stoppedSpeed)).isEmpty()
    }

    @Test
    fun `sample fallback rejects low speed coverage in either half`() {
        val sparseFirstHalf = activity(
            durationSec = 600,
            samples = listOf(
                sample(0, speedMps = 2.5),
                sample(100),
                sample(600),
            ),
        )
        assertThat(calculator.calculateForActivity(sparseFirstHalf)).isEmpty()

        val sparseSecondHalf = activity(
            durationSec = 600,
            samples = listOf(
                sample(0, speedMps = 2.5),
                sample(300, speedMps = 2.5),
                sample(400),
                sample(600),
            ),
        )
        assertThat(calculator.calculateForActivity(sparseSecondHalf)).isEmpty()

        val onlyFirstHalf = activity(
            durationSec = 600,
            samples = listOf(
                sample(0, speedMps = 2.5),
                sample(200, speedMps = 2.5),
            ),
        )
        assertThat(calculator.calculateForActivity(onlyFirstHalf)).isEmpty()
    }

    @Test
    fun `sample fallback splits an interval crossing the midpoint proportionally`() {
        val insight = calculator.calculateForActivity(
            activity(
                durationSec = 600,
                samples = listOf(
                    sample(0, speedMps = 2.5),
                    sample(400, speedMps = 3.0),
                    sample(600, speedMps = 3.0),
                ),
            ),
        ).single()

        assertThat(insight.tone).isEqualTo(ActivityInsightTone.POSITIVE)
        assertThat(insight.confidence).isEqualTo(DataConfidence.LOW)
        assertThat(insight.message).contains("segunda metade foi 11,8% mais rápida")
    }

    @Test
    fun `sample fallback clamps intervals to the activity duration`() {
        val insight = calculator.calculateForActivity(
            activity(
                durationSec = 600,
                samples = listOf(
                    sample(0, speedMps = 2.5),
                    sample(300, speedMps = 2.5),
                    sample(700, speedMps = 2.5),
                    sample(900, speedMps = 2.5),
                ),
            ),
        ).single()

        assertThat(insight.confidence).isEqualTo(DataConfidence.LOW)
        assertThat(insight.message).contains("Ritmo constante")
    }

    @Test
    fun `sample fallback uses speed without inventing distance`() {
        val insight = calculator.calculateForActivity(
            activity(
                durationSec = 600,
                distanceM = null,
                samples = listOf(
                    sample(0, speedMps = 2.5, heartRate = 150),
                    sample(300, speedMps = 2.5, heartRate = 152),
                    sample(600, speedMps = 2.5, heartRate = 152),
                ),
            ),
        ).single()

        assertThat(insight.ruleId).isEqualTo(ActivityInsightRules.PACING)
        assertThat(insight.message).contains("Ritmo constante")
        assertThat(insight.message).doesNotContain("km")
    }

    @Test
    fun `activity without usable laps or samples yields no insight`() {
        assertThat(calculator.calculateForActivity(activity(durationSec = 600))).isEmpty()
        assertThat(
            calculator.calculateForActivity(
                activity(durationSec = 600, samples = listOf(sample(0, speedMps = 2.5))),
            ),
        ).isEmpty()
    }

    private fun activity(
        durationSec: Int,
        samples: List<ActivitySample> = emptyList(),
        laps: List<ActivityLap> = emptyList(),
        modality: ActivityModality = ActivityModality.UNKNOWN,
        distanceM: Double? = null,
    ) = ImportedActivity(
        source = ActivitySource.GPX,
        sport = Sport.RUNNING,
        startTime = Instant.parse("2026-12-27T10:00:00Z"),
        durationSec = durationSec,
        distanceM = distanceM,
        laps = laps,
        samples = samples,
        modality = modality,
        modalitySource = if (modality == ActivityModality.UNKNOWN) null else ModalitySource.PARSER,
    )

    private fun sample(offsetSec: Int, speedMps: Double? = null, heartRate: Int? = null) =
        ActivitySample(offsetSec = offsetSec, speedMps = speedMps, heartRate = heartRate)

    private fun lap(
        index: Int,
        durationSec: Int,
        distanceM: Double?,
        heartRate: Int? = null,
        averagePace: Pace? = null,
    ) = ActivityLap(
        index = index,
        durationSec = durationSec,
        distanceM = distanceM,
        averageHeartRate = heartRate,
        averagePace = averagePace,
    )
}
