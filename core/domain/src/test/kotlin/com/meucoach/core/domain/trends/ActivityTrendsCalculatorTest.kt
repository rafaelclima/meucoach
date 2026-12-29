package com.meucoach.core.domain.trends

import com.meucoach.core.model.ActivityModality
import com.meucoach.core.model.ActivitySource
import com.meucoach.core.model.ActivitySummary
import com.meucoach.core.model.Distance
import com.meucoach.core.model.ModalitySource
import com.meucoach.core.model.Pace
import com.meucoach.core.model.Sport
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.assertj.core.api.Assertions.within
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class ActivityTrendsCalculatorTest {
    private val calculator = ActivityTrendsCalculator()
    private val today = LocalDate.of(2026, 10, 30)
    private val zone = ZoneId.of("America/Sao_Paulo")

    @Test
    fun `aggregates weekly volume and consistency`() {
        val activities = listOf(
            activity(today.minusDays(1), km = 5.0, pace = 360, hr = 150),
            activity(today.minusDays(3), km = 8.0, pace = 380, hr = 145),
            activity(today.minusDays(10), km = 6.0, pace = 370, hr = 148),
        )

        val trends = calculator.calculate(activities, today, zone, weeks = 4)

        assertThat(trends.weeks).hasSize(4)
        assertThat(trends.weeks.last().kilometers).isEqualTo(13.0)
        assertThat(trends.weeks.last().runs).isEqualTo(2)
        assertThat(trends.weeks.last().runsWithDistance).isEqualTo(2)
        assertThat(trends.weeks[2].kilometers).isEqualTo(6.0)
        assertThat(trends.weeks[2].runsWithDistance).isEqualTo(1)
        assertThat(trends.consistency.activeDays).isEqualTo(3)
        assertThat(trends.consistency.runs).isEqualTo(3)
        assertThat(trends.consistency.daysSinceLastRun).isEqualTo(1)
        assertThat(trends.totalKilometers).isEqualTo(19.0)
        assertThat(trends.runsWithDistance).isEqualTo(3)
        assertThat(trends.outdoorAveragePace).isEqualTo(Pace.fromSecondsPerKm(370))
        assertThat(trends.treadmillAveragePace).isNull()
        assertThat(trends.averageHeartRate).isEqualTo(148)
        assertThat(trends.paceHeartRate).hasSize(3)
    }

    @Test
    fun `omits pace points without heart rate`() {
        val activities = listOf(
            activity(today.minusDays(1), km = 5.0, pace = 360, hr = null),
            activity(today.minusDays(2), km = 5.0, pace = 360, hr = 150),
        )

        val trends = calculator.calculate(activities, today, zone)

        assertThat(trends.paceHeartRate).hasSize(1)
        assertThat(trends.averageHeartRate).isEqualTo(150)
    }

    @Test
    fun `omits pace points without pace`() {
        val activities = listOf(
            activity(today.minusDays(1), km = 5.0, pace = 360, hr = 150).copy(averagePace = null),
            activity(today.minusDays(2), km = 5.0, pace = 360, hr = 150),
        )

        val trends = calculator.calculate(activities, today, zone)

        assertThat(trends.paceHeartRate).hasSize(1)
        assertThat(trends.paceHeartRate.single().pace).isEqualTo(Pace.fromSecondsPerKm(360))
    }

    @Test
    fun `ignores activities outside the consistency window`() {
        val activities = listOf(
            activity(today.minusDays(60), km = 5.0, pace = 360, hr = 150),
        )

        val trends = calculator.calculate(activities, today, zone, consistencyDays = 28)

        assertThat(trends.consistency.runs).isZero()
        assertThat(trends.consistency.daysSinceLastRun).isEqualTo(60)
        assertThat(trends.totalKilometers).isEqualTo(0.0)
        assertThat(trends.runsWithDistance).isZero()
        assertThat(trends.outdoorAveragePace).isNull()
        assertThat(trends.treadmillAveragePace).isNull()
        assertThat(trends.weeks.sumOf { it.kilometers ?: 0.0 }).isZero()
    }

    @Test
    fun `finds records from runs and ignores short efforts and walking`() {
        val activities = listOf(
            activity(today.minusDays(1), km = 10.0, pace = 300, hr = 100).copy(sport = Sport.WALKING),
            activity(today.minusDays(2), km = 2.0, pace = 300, hr = 150),
            activity(today.minusDays(3), km = 8.0, pace = 380, hr = 145),
            activity(today.minusDays(4), km = 5.0, pace = 360, hr = 150),
        )

        val records = calculator.calculate(activities, today, zone).records

        assertThat(records.longestDistanceKm).isEqualTo(8.0)
        assertThat(records.longestDistanceDate).isEqualTo(today.minusDays(3))
        assertThat(records.outdoorBestPace).isEqualTo(Pace.fromSecondsPerKm(360))
        assertThat(records.outdoorBestPaceDistanceKm).isEqualTo(5.0)
        assertThat(records.outdoorBestPaceDate).isEqualTo(today.minusDays(4))
        assertThat(records.treadmillBestPace).isNull()
        assertThat(records.longestDurationSec).isEqualTo(3_040)
    }

    @Test
    fun `excludes walking and other sports from all trends`() {
        val activities = listOf(
            activity(today.minusDays(1), km = 5.0, pace = 360, hr = 150),
            activity(today.minusDays(2), km = 10.0, pace = 300, hr = 100, sport = Sport.WALKING),
            activity(today.minusDays(3), km = 20.0, pace = 280, hr = 110, sport = Sport.OTHER),
        )

        val trends = calculator.calculate(activities, today, zone, weeks = 2)

        assertThat(trends.weeks.last().kilometers).isEqualTo(5.0)
        assertThat(trends.weeks.last().runs).isEqualTo(1)
        assertThat(trends.weeks.last().runsWithDistance).isEqualTo(1)
        assertThat(trends.consistency.runs).isEqualTo(1)
        assertThat(trends.consistency.activeDays).isEqualTo(1)
        assertThat(trends.totalKilometers).isEqualTo(5.0)
        assertThat(trends.runsWithDistance).isEqualTo(1)
        assertThat(trends.paceHeartRate).hasSize(1)
        assertThat(trends.outdoorAveragePace).isEqualTo(Pace.fromSecondsPerKm(360))
        assertThat(trends.treadmillAveragePace).isNull()
        assertThat(trends.averageHeartRate).isEqualTo(150)
        assertThat(trends.records.longestDistanceKm).isEqualTo(5.0)
        assertThat(trends.records.longestDurationSec).isEqualTo(1_800)
        assertThat(trends.heatmap.first { it.date == today.minusDays(2) }.runs).isZero()
        assertThat(trends.heatmap.first { it.date == today.minusDays(2) }.kilometers).isZero()
        assertThat(trends.heatmap.first { it.date == today.minusDays(3) }.runs).isZero()
        assertThat(trends.heatmap.first { it.date == today.minusDays(3) }.kilometers).isZero()
    }

    @Test
    fun `separates best pace by modality while distance and volume stay summed`() {
        val activities = listOf(
            activity(today.minusDays(1), km = 5.0, pace = 360, hr = 150),
            activity(today.minusDays(5), km = 4.0, pace = 340, hr = 155),
            activity(
                today.minusDays(2),
                km = 10.0,
                pace = 300,
                hr = 160,
                sport = Sport.TREADMILL,
                modality = ActivityModality.TREADMILL,
            ),
            activity(today.minusDays(4), km = 6.0, pace = 320, hr = 158, modality = ActivityModality.UNKNOWN),
        )

        val trends = calculator.calculate(activities, today, zone)
        val records = trends.records

        // Headline de ritmo é só da rua; o 320 sem modalidade não entra em nenhuma.
        assertThat(records.outdoorBestPace).isEqualTo(Pace.fromSecondsPerKm(340))
        assertThat(records.outdoorBestPaceDistanceKm).isEqualTo(4.0)
        assertThat(records.outdoorBestPaceDate).isEqualTo(today.minusDays(5))
        assertThat(records.treadmillBestPace).isEqualTo(Pace.fromSecondsPerKm(300))
        assertThat(records.treadmillBestPaceDistanceKm).isEqualTo(10.0)
        assertThat(records.treadmillBestPaceDate).isEqualTo(today.minusDays(2))
        // Dose continua somada: a maior distância pode vir da esteira.
        assertThat(records.longestDistanceKm).isEqualTo(10.0)
        assertThat(trends.totalKilometers).isEqualTo(25.0)
        assertThat(trends.runsWithDistance).isEqualTo(4)
        assertThat(trends.consistency.runs).isEqualTo(4)
        // Médias de ritmo separadas por modalidade; UNKNOWN fica de fora.
        assertThat(trends.outdoorAveragePace).isEqualTo(Pace.fromSecondsPerKm(350))
        assertThat(trends.treadmillAveragePace).isEqualTo(Pace.fromSecondsPerKm(300))
        assertThat(trends.paceHeartRate).hasSize(3)
        assertThat(trends.paceHeartRate.map { it.modality }).containsExactly(
            ActivityModality.OUTDOOR,
            ActivityModality.TREADMILL,
            ActivityModality.OUTDOOR,
        )
    }

    @Test
    fun `unknown modality sets no pace record`() {
        val activities = listOf(
            activity(today.minusDays(1), km = 5.0, pace = 300, hr = 150, modality = ActivityModality.UNKNOWN),
        )

        val records = calculator.calculate(activities, today, zone).records
        val trends = calculator.calculate(activities, today, zone)

        assertThat(records.longestDistanceKm).isEqualTo(5.0)
        assertThat(records.outdoorBestPace).isNull()
        assertThat(records.treadmillBestPace).isNull()
        assertThat(trends.paceHeartRate).isEmpty()
        assertThat(trends.outdoorAveragePace).isNull()
        assertThat(trends.treadmillAveragePace).isNull()
        assertThat(trends.totalKilometers).isEqualTo(5.0)
        assertThat(trends.averageHeartRate).isEqualTo(150)
    }

    @Test
    fun `separates pace heart rate points and averages by modality`() {
        val activities = listOf(
            activity(today.minusDays(1), km = 5.0, pace = 360, hr = 150),
            activity(today.minusDays(2), km = 5.0, pace = 340, hr = 152),
            activity(
                today.minusDays(3),
                km = 5.0,
                pace = 300,
                hr = 154,
                sport = Sport.TREADMILL,
                modality = ActivityModality.TREADMILL,
            ),
            activity(today.minusDays(4), km = 5.0, pace = 320, hr = 156, modality = ActivityModality.UNKNOWN),
            activity(
                today.minusDays(5),
                km = 10.0,
                pace = 250,
                hr = 120,
                sport = Sport.WALKING,
                modality = ActivityModality.OUTDOOR,
            ),
        )

        val trends = calculator.calculate(activities, today, zone)

        assertThat(trends.outdoorAveragePace).isEqualTo(Pace.fromSecondsPerKm(350))
        assertThat(trends.treadmillAveragePace).isEqualTo(Pace.fromSecondsPerKm(300))
        assertThat(trends.outdoorAveragePace).isNotEqualTo(trends.treadmillAveragePace)
        assertThat(trends.paceHeartRate).hasSize(3)
        assertThat(trends.paceHeartRate.map { it.date }).containsExactly(
            today.minusDays(3),
            today.minusDays(2),
            today.minusDays(1),
        )
        assertThat(trends.paceHeartRate.map { it.modality }).containsExactly(
            ActivityModality.TREADMILL,
            ActivityModality.OUTDOOR,
            ActivityModality.OUTDOOR,
        )
        assertThat(trends.paceHeartRate.first().pace).isEqualTo(Pace.fromSecondsPerKm(300))
        assertThat(trends.paceHeartRate.last().pace).isEqualTo(Pace.fromSecondsPerKm(360))
    }

    @Test
    fun `handles an empty history`() {
        val trends = calculator.calculate(emptyList(), today, zone)

        assertThat(trends.weeks).hasSize(6)
        assertThat(trends.weeks.all { it.kilometers == 0.0 && it.runsWithDistance == 0 }).isTrue()
        assertThat(trends.consistency.activeDays).isZero()
        assertThat(trends.consistency.daysSinceLastRun).isNull()
        assertThat(trends.totalKilometers).isEqualTo(0.0)
        assertThat(trends.runsWithDistance).isZero()
        assertThat(trends.outdoorAveragePace).isNull()
        assertThat(trends.treadmillAveragePace).isNull()
        assertThat(trends.averageHeartRate).isNull()
        assertThat(trends.records.hasData).isFalse()
    }

    @Test
    fun `builds an exact-window consistency heatmap ending today`() {
        val activities = listOf(
            activity(today.minusDays(1), km = 5.0, pace = 360, hr = 150),
            activity(today.minusDays(2), km = 3.0, pace = 360, hr = 150),
            activity(today.minusDays(2), km = 2.0, pace = 380, hr = 150),
        )

        val trends = calculator.calculate(activities, today, zone, weeks = 4, consistencyDays = 28)
        val heatmap = trends.heatmap

        assertThat(heatmap).hasSize(28)
        assertThat(heatmap.first().date).isEqualTo(today.minusDays(27))
        assertThat(heatmap.last().date).isEqualTo(today)
        assertThat(heatmap.count { it.runs > 0 }).isEqualTo(trends.consistency.activeDays)
        assertThat(trends.consistency.activeDays).isEqualTo(2)
        val doubled = heatmap.first { it.date == today.minusDays(2) }
        assertThat(doubled.kilometers).isEqualTo(5.0)
        assertThat(doubled.runs).isEqualTo(2)
        assertThat(heatmap.first { it.date == today }.runs).isZero()
    }

    @Test
    fun `heatmap covers the exact 42 and 182 day windows including the boundary day`() {
        val activities = listOf(
            activity(today.minusDays(41), km = 5.0, pace = 360, hr = 150),
            activity(today.minusDays(42), km = 7.0, pace = 360, hr = 150),
            activity(today.minusDays(181), km = 3.0, pace = 360, hr = 150),
            activity(today.minusDays(182), km = 9.0, pace = 360, hr = 150),
        )

        val trends42 = calculator.calculate(activities, today, zone, weeks = 6, consistencyDays = 42)
        assertThat(trends42.heatmap).hasSize(42)
        assertThat(trends42.heatmap.first().date).isEqualTo(today.minusDays(41))
        assertThat(trends42.heatmap.last().date).isEqualTo(today)
        assertThat(trends42.heatmap.first().runs).isEqualTo(1)
        assertThat(trends42.heatmap.first().kilometers).isEqualTo(5.0)
        assertThat(trends42.heatmap.count { it.runs > 0 })
            .isEqualTo(trends42.consistency.activeDays)
        assertThat(trends42.consistency.activeDays).isEqualTo(1)
        assertThat(trends42.consistency.runs).isEqualTo(1)

        val trends182 = calculator.calculate(activities, today, zone, weeks = 26, consistencyDays = 182)
        assertThat(trends182.heatmap).hasSize(182)
        assertThat(trends182.heatmap.first().date).isEqualTo(today.minusDays(181))
        assertThat(trends182.heatmap.last().date).isEqualTo(today)
        assertThat(trends182.heatmap.first().runs).isEqualTo(1)
        assertThat(trends182.heatmap.first().kilometers).isEqualTo(3.0)
        assertThat(trends182.heatmap.count { it.runs > 0 })
            .isEqualTo(trends182.consistency.activeDays)
        assertThat(trends182.consistency.activeDays).isEqualTo(3)
        assertThat(trends182.consistency.runs).isEqualTo(3)
    }

    @Test
    fun `reports days since last run from full history outside the consistency window`() {
        val activities = listOf(
            activity(today.minusDays(60), km = 5.0, pace = 360, hr = 150),
            activity(today.minusDays(1), km = 10.0, pace = 300, hr = 100, sport = Sport.WALKING),
            activity(today.minusDays(2), km = 20.0, pace = 280, hr = 110, sport = Sport.OTHER),
        )

        val trends = calculator.calculate(activities, today, zone, consistencyDays = 28)

        assertThat(trends.consistency.runs).isZero()
        assertThat(trends.consistency.activeDays).isZero()
        assertThat(trends.consistency.daysSinceLastRun).isEqualTo(60)
    }

    @Test
    fun `activity without distance is counted as a run but not summed as kilometers`() {
        val noDistance = activity(today.minusDays(1), km = 10.0, pace = 300, hr = 150)
            .copy(distance = Distance(0.0), hasDistance = false)
        val measured = activity(today.minusDays(2), km = 4.0, pace = 360, hr = 150)

        val trends = calculator.calculate(listOf(noDistance, measured), today, zone, weeks = 2)

        assertThat(trends.consistency.runs).isEqualTo(2)
        assertThat(trends.consistency.activeDays).isEqualTo(2)
        assertThat(trends.totalKilometers).isEqualTo(4.0)
        assertThat(trends.runsWithDistance).isEqualTo(1)
        assertThat(trends.weeks.last().kilometers).isEqualTo(4.0)
        assertThat(trends.weeks.last().runs).isEqualTo(2)
        assertThat(trends.weeks.last().runsWithDistance).isEqualTo(1)
        assertThat(trends.weeks.sumOf { it.kilometers ?: 0.0 }).isEqualTo(4.0)
        assertThat(trends.heatmap.first { it.date == today.minusDays(1) }.kilometers).isZero()
        assertThat(trends.heatmap.first { it.date == today.minusDays(1) }.runs).isEqualTo(1)
        assertThat(trends.records.longestDistanceKm).isEqualTo(4.0)
        assertThat(trends.records.longestDurationSec).isEqualTo(3_000)
        assertThat(trends.records.outdoorBestPace).isEqualTo(Pace.fromSecondsPerKm(360))
    }

    @Test
    fun `run without measured distance yields null kilometers while still counting as a run`() {
        val noDistance = activity(today.minusDays(1), km = 10.0, pace = 300, hr = 150)
            .copy(distance = Distance(0.0), hasDistance = false)

        val trends = calculator.calculate(listOf(noDistance), today, zone, weeks = 2)

        assertThat(trends.consistency.runs).isEqualTo(1)
        assertThat(trends.consistency.activeDays).isEqualTo(1)
        assertThat(trends.totalKilometers).isNull()
        assertThat(trends.runsWithDistance).isZero()
        assertThat(trends.weeks.last().kilometers).isNull()
        assertThat(trends.weeks.last().runs).isEqualTo(1)
        assertThat(trends.weeks.last().runsWithDistance).isZero()
        assertThat(trends.weeks.first().kilometers).isEqualTo(0.0)
        assertThat(trends.weeks.first().runs).isZero()
        assertThat(trends.weeks.first().runsWithDistance).isZero()
        assertThat(trends.heatmap.first { it.date == today.minusDays(1) }.kilometers).isZero()
        assertThat(trends.heatmap.first { it.date == today.minusDays(1) }.runs).isEqualTo(1)
        assertThat(trends.records.longestDistanceKm).isNull()
    }

    @Test
    fun `computes efficiency in meters per heartbeat`() {
        val point = PaceHeartRatePoint(
            date = today,
            pace = Pace.fromSecondsPerKm(360),
            heartRate = 150,
            modality = ActivityModality.OUTDOOR,
        )

        assertThat(point.efficiencyMetersPerBeat).isCloseTo(1.111, within(0.001))
        assertThat(point.modality).isEqualTo(ActivityModality.OUTDOOR)
    }

    @Test
    fun `accepts a six month activity window`() {
        val trends = calculator.calculate(
            emptyList(),
            today,
            zone,
            weeks = 26,
            consistencyDays = 182,
        )

        assertThat(trends.weeks).hasSize(26)
    }

    @Test
    fun `rejects invalid windows`() {
        assertThatThrownBy { calculator.calculate(emptyList(), today, zone, weeks = 0) }
            .isInstanceOf(IllegalArgumentException::class.java)
        assertThatThrownBy { calculator.calculate(emptyList(), today, zone, consistencyDays = 6) }
            .isInstanceOf(IllegalArgumentException::class.java)
        assertThatThrownBy { calculator.calculate(emptyList(), today, zone, consistencyDays = 366) }
            .isInstanceOf(IllegalArgumentException::class.java)
    }

    private fun activity(
        date: LocalDate,
        km: Double,
        pace: Int,
        hr: Int?,
        sport: Sport = Sport.RUNNING,
        modality: ActivityModality = ActivityModality.OUTDOOR,
    ) = ActivitySummary(
        id = "activity-$date-$pace-$hr-$sport-$modality",
        source = ActivitySource.FIT,
        sport = sport,
        startTime = date.atTime(8, 0).atZone(zone).toInstant(),
        durationSec = (km * pace).toInt(),
        distance = Distance(km * 1_000),
        averageHeartRate = hr,
        averagePace = Pace.fromSecondsPerKm(pace),
        modality = modality,
        modalitySource = if (modality == ActivityModality.UNKNOWN) null else ModalitySource.PARSER,
    )
}
