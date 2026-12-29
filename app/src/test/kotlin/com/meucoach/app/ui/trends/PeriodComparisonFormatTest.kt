package com.meucoach.app.ui.trends

import com.meucoach.core.domain.trends.ComparisonPeriod
import com.meucoach.core.domain.trends.PeriodComparison
import com.meucoach.core.domain.trends.PeriodComparisonCalculator
import com.meucoach.core.domain.trends.PeriodSummary
import com.meucoach.core.model.ActivityModality
import com.meucoach.core.model.ActivitySource
import com.meucoach.core.model.ActivitySummary
import com.meucoach.core.model.Distance
import com.meucoach.core.model.ModalitySource
import com.meucoach.core.model.Pace
import com.meucoach.core.model.Sport
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.within
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

class PeriodComparisonFormatTest {
    private val calculator = PeriodComparisonCalculator()
    private val zone = ZoneId.of("America/Sao_Paulo")
    private val today = LocalDate.of(2026, 5, 25)
    private val february = YearMonth.of(2026, 2)
    private val may = YearMonth.of(2026, 5)

    @Test
    fun `formats month labels and partial status in pt-BR`() {
        assertThat(PeriodComparisonFormat.monthLabel(february)).isEqualTo("Fevereiro de 2026")
        assertThat(PeriodComparisonFormat.shortMonth(february)).isEqualTo("Fev")
        assertThat(PeriodComparisonFormat.shortMonth(february, includeYear = true)).isEqualTo("Fev/26")

        val comparison = comparison(baseRuns() + mayRuns())
        assertThat(PeriodComparisonFormat.periodStatus(comparison.a))
            .isEqualTo("começou em 3 fev · 26 dias registrados")
        assertThat(PeriodComparisonFormat.periodStatus(comparison.b)).isEqualTo("em andamento · até 25 mai")
        assertThat(PeriodComparisonFormat.partialNote(comparison, february, may))
            .isEqualTo(
                "Fevereiro começou em 03/02 (primeira corrida registrada); " +
                    "as taxas por semana consideram só os dias desde então. " +
                    "Maio está em andamento: entram só os dias até 25/05; " +
                    "os volumes por semana normalizam pelos dias decorridos.",
            )
    }

    @Test
    fun `formats volume rows with deltas, percentages and weekly rates`() {
        val comparison = comparison(baseRuns() + mayRuns())

        val rows = PeriodComparisonFormat.volumeRows(comparison, february, may)

        assertThat(rows.map { it.label }).containsExactly(
            "Distância total",
            "Tempo total",
            "Corridas",
            "Dias ativos",
            "Distância por semana",
            "Maior corrida",
        )
        val distance = rows[0]
        assertThat(distance.aValue).isEqualTo("10,0 km")
        assertThat(distance.bValue).isEqualTo("24,0 km")
        assertThat(distance.delta).isNull()
        assertThat(distance.direction).isEqualTo(TrendDirection.FLAT)
        assertThat(distance.footnote)
            .isEqualTo("Totais de janelas diferentes; a variação está na taxa por semana.")
        assertThat(distance.description).contains(
            "Distância total. Fevereiro de 2026: 10,0 km. Maio de 2026: 24,0 km. " +
                "Diferença não exibida. Totais de janelas diferentes; a variação está na taxa por semana.",
        )

        val duration = rows[1]
        assertThat(duration.aValue).isEqualTo("1h")
        assertThat(duration.bValue).isEqualTo("2h15")
        assertThat(duration.delta).isNull()
        assertThat(duration.direction).isEqualTo(TrendDirection.FLAT)
        assertThat(duration.footnote)
            .isEqualTo("Totais de janelas diferentes; diferença não calculada.")
        assertThat(duration.footnote).doesNotContain("taxa por semana")

        val runs = rows[2]
        assertThat(runs.aValue).isEqualTo("2")
        assertThat(runs.bValue).isEqualTo("3")
        assertThat(runs.delta).isEqualTo("+1 corrida")
        assertThat(runs.footnote).isNull()

        assertThat(rows[3].delta).isEqualTo("+1 dia")
        assertThat(rows[4].aValue).isEqualTo("2,7 km")
        assertThat(rows[4].bValue).isEqualTo("6,7 km")
        assertThat(rows[4].delta).isEqualTo("+4,0 km/semana")
        assertThat(rows[4].direction).isEqualTo(TrendDirection.UP)
        assertThat(rows[4].description).contains("Diferença: +4,0 km/semana.")
        assertThat(rows[5].aValue).isEqualTo("5,0 km")
        assertThat(rows[5].bValue).isEqualTo("8,0 km")
        assertThat(rows[5].delta).isEqualTo("+3,0 km")
    }

    @Test
    fun `keeps missing volume as dash and explains an uncalculated difference`() {
        val comparison = comparison(
            listOf(activity("feb", "2026-02-03T10:00:00Z", distanceM = 0.0, durationSec = 1_800)) +
                mayRuns(),
        )

        val rows = PeriodComparisonFormat.volumeRows(comparison, february, may)

        assertThat(rows[0].aValue).isEqualTo("—")
        assertThat(rows[0].bValue).isEqualTo("24,0 km")
        assertThat(rows[0].delta).isNull()
        assertThat(rows[0].footnote).isEqualTo(
            "Distância registrada em Fev 0 de 1 e Mai 3 de 3 corridas; diferença não calculada.",
        )
        assertThat(rows[0].description).contains("Fevereiro de 2026: sem dado.")
        assertThat(rows[0].direction).isEqualTo(TrendDirection.FLAT)
    }

    @Test
    fun `formats heart rate delta only with at least three runs on both sides`() {
        val smallSample = comparison(baseRuns() + mayRuns())
        val smallRow = PeriodComparisonFormat.heartRateRow(smallSample, february, may)
        assertThat(smallRow.aValue).isEqualTo("155 bpm")
        assertThat(smallRow.bValue).isEqualTo("150 bpm")
        assertThat(smallRow.delta).isNull()
        assertThat(smallRow.footnote).isEqualTo(
            "Amostra pequena (menos de 3 corridas em um período): diferença não exibida.",
        )

        val fullSample = comparison(
            baseRuns() + mayRuns() + listOf(
                outdoor("feb-3", "2026-02-12T10:00:00Z", paceSec = 360, heartRate = 146, durationSec = 1_800),
            ),
        )
        val row = PeriodComparisonFormat.heartRateRow(fullSample, february, may)
        assertThat(row.aValue).isEqualTo("152 bpm")
        assertThat(row.bValue).isEqualTo("150 bpm")
        assertThat(row.delta).isEqualTo("−2 bpm")
        assertThat(row.direction).isEqualTo(TrendDirection.DOWN)
        assertThat(row.footnote).isNull()
        assertThat(row.description).contains("FC média. Fevereiro de 2026: 152 bpm. Maio de 2026: 150 bpm.")
        assertThat(row.description).contains("Diferença: −2 bpm.")
    }

    @Test
    fun `formats pace and efficiency by modality and withholds small samples`() {
        val comparison = comparison(baseRuns() + mayRuns())

        val outdoor = PeriodComparisonFormat.modalityRows(
            comparison,
            ComparisonModality.OUTDOOR,
            february,
            may,
        )

        assertThat(outdoor.map { it.label }).containsExactly("Ritmo médio", "Economia")
        val pace = outdoor[0]
        assertThat(pace.aValue).isEqualTo("6:00 /km")
        assertThat(pace.bValue).isEqualTo("5:30 /km")
        assertThat(pace.delta).isNull()
        assertThat(pace.footnote).isEqualTo(
            "Amostra pequena (menos de 3 corridas em um período): diferença não exibida.",
        )

        val treadmill = PeriodComparisonFormat.modalityRows(
            comparison,
            ComparisonModality.TREADMILL,
            february,
            may,
        )
        assertThat(treadmill[0].aValue).isEqualTo("—")
        assertThat(treadmill[0].bValue).isEqualTo("—")
        assertThat(treadmill[0].footnote).isEqualTo(
            "Sem corridas de esteira com ritmo nos dois períodos.",
        )
        assertThat(treadmill[0].direction).isEqualTo(TrendDirection.FLAT)
    }

    @Test
    fun `shows pace and economy deltas when both periods have three comparable runs`() {
        val runs = listOf(
            outdoor("f1", "2026-02-03T10:00:00Z", paceSec = 360, heartRate = 150),
            outdoor("f2", "2026-02-04T10:00:00Z", paceSec = 360, heartRate = 150),
            outdoor("f3", "2026-02-05T10:00:00Z", paceSec = 360, heartRate = 150),
            outdoor("m1", "2026-05-03T10:00:00Z", paceSec = 330, heartRate = 150),
            outdoor("m2", "2026-05-04T10:00:00Z", paceSec = 330, heartRate = 150),
            outdoor("m3", "2026-05-05T10:00:00Z", paceSec = 330, heartRate = 150),
        )
        val comparison = comparison(runs)

        val rows = PeriodComparisonFormat.modalityRows(
            comparison,
            ComparisonModality.OUTDOOR,
            february,
            may,
        )

        assertThat(rows[0].delta).isEqualTo("−30 s/km")
        assertThat(rows[0].direction).isEqualTo(TrendDirection.DOWN)
        assertThat(rows[1].aValue).isEqualTo("1,11 m/batimento")
        assertThat(rows[1].bValue).isEqualTo("1,21 m/batimento")
        assertThat(rows[1].delta).isEqualTo("+0,10 m/b")
        assertThat(rows[1].direction).isEqualTo(TrendDirection.UP)
        assertThat(rows[1].footnote).isNull()
    }

    @Test
    fun `notes unknown modality runs and keeps them out of modality series`() {
        val unknown = activity(
            "unknown",
            "2026-05-08T10:00:00Z",
            averagePace = Pace.fromSecondsPerKm(340),
            averageHeartRate = 149,
            modality = ActivityModality.UNKNOWN,
            modalitySource = null,
        )
        val comparison = comparison(baseRuns() + mayRuns() + listOf(unknown))

        val note = PeriodComparisonFormat.unknownModalityNote(comparison, february, may)

        assertThat(note).isEqualTo(
            "Corridas sem modalidade declarada ficam fora de rua e esteira (Fev: 0 · Mai: 1).",
        )
        assertThat(PeriodComparisonFormat.unknownModalityNote(comparison(baseRuns()), february, may))
            .isNull()
    }

    @Test
    fun `formats signed values without inventing a sign for rounded zero`() {
        assertThat(PeriodComparisonFormat.signedKm(32.34)).isEqualTo("+32,3 km")
        assertThat(PeriodComparisonFormat.signedKm(-32.34)).isEqualTo("−32,3 km")
        assertThat(PeriodComparisonFormat.signedKm(0.01)).isEqualTo("0,0 km")
        assertThat(PeriodComparisonFormat.signedDurationMinutes(95.0)).isEqualTo("+1h35")
        assertThat(PeriodComparisonFormat.signedDurationMinutes(-30.0)).isEqualTo("−30 min")
        assertThat(PeriodComparisonFormat.signedDurationMinutes(0.0)).isEqualTo("0 min")
        assertThat(PeriodComparisonFormat.signedPercent(62.4)).isEqualTo("+62%")
        assertThat(PeriodComparisonFormat.signedPercent(-0.2)).isEqualTo("0%")
        assertThat(PeriodComparisonFormat.signedRuns(1.0)).isEqualTo("+1 corrida")
        assertThat(PeriodComparisonFormat.signedRuns(5.0)).isEqualTo("+5 corridas")
        assertThat(PeriodComparisonFormat.formatDuration(3_600)).isEqualTo("1h")
        assertThat(PeriodComparisonFormat.formatDuration(8_100)).isEqualTo("2h15")
        assertThat(PeriodComparisonFormat.formatDuration(1_800)).isEqualTo("30 min")
        assertThat(PeriodComparisonFormat.formatDuration(null)).isEqualTo("—")
    }

    @Test
    fun `formats weekly signed units and derives direction from the rounded value`() {
        assertThat(PeriodComparisonFormat.signedKmPerWeek(4.5)).isEqualTo("+4,5 km/semana")
        assertThat(PeriodComparisonFormat.signedKmPerWeek(-4.5)).isEqualTo("−4,5 km/semana")
        assertThat(PeriodComparisonFormat.signedKmPerWeek(0.01)).isEqualTo("0,0 km/semana")
        assertThat(PeriodComparisonFormat.signedPercentPerWeek(62.4)).isEqualTo("+62% por semana")
        assertThat(PeriodComparisonFormat.signedPercentPerWeek(-0.2)).isEqualTo("0% por semana")

        assertThat(PeriodComparisonNumberFormat.kmDelta(4.5).direction).isEqualTo(TrendDirection.UP)
        assertThat(PeriodComparisonNumberFormat.kmDelta(-4.5).direction).isEqualTo(TrendDirection.DOWN)
        assertThat(PeriodComparisonNumberFormat.kmDelta(0.04).direction).isEqualTo(TrendDirection.FLAT)
        assertThat(PeriodComparisonNumberFormat.kmDelta(-0.04).direction).isEqualTo(TrendDirection.FLAT)
        assertThat(PeriodComparisonNumberFormat.kmDelta(-0.04).text).isEqualTo("0,0 km")
        assertThat(PeriodComparisonNumberFormat.kmDelta(-0.0).direction).isEqualTo(TrendDirection.FLAT)
        assertThat(PeriodComparisonNumberFormat.percentDelta(-0.2).direction).isEqualTo(TrendDirection.FLAT)
        assertThat(PeriodComparisonNumberFormat.percentPerWeekDelta(62.4).direction)
            .isEqualTo(TrendDirection.UP)
        assertThat(PeriodComparisonNumberFormat.percentPerWeekDelta(-62.4).direction)
            .isEqualTo(TrendDirection.DOWN)
        assertThat(PeriodComparisonNumberFormat.kmPerWeekDelta(-4.5).direction)
            .isEqualTo(TrendDirection.DOWN)
        assertThat(PeriodComparisonNumberFormat.directionOf(-0.04, decimals = 1))
            .isEqualTo(TrendDirection.FLAT)
        assertThat(PeriodComparisonNumberFormat.directionOf(0.05, decimals = 1))
            .isEqualTo(TrendDirection.UP)
    }

    @Test
    fun `builds chart values and accessible descriptions for every chart metric`() {
        val trajectory = listOf(february, YearMonth.of(2026, 3), YearMonth.of(2026, 4), may)
            .map { month ->
                calculator.summarize(
                    baseRuns() + mayRuns(),
                    ComparisonPeriod.ofMonth(month),
                    zone,
                    today,
                )
            }

        assertThat(ComparisonChartMetric.DISTANCE.value(trajectory[0])).isEqualTo(10.0)
        assertThat(ComparisonChartMetric.DURATION.value(trajectory[0])).isEqualTo(60.0)
        assertThat(ComparisonChartMetric.RUNS.value(trajectory[3])).isEqualTo(3.0)
        assertThat(ComparisonChartMetric.HEART_RATE.value(trajectory[3])).isEqualTo(150.0)

        val description = chartContentDescription(
            ComparisonChartMetric.DISTANCE,
            trajectory,
            february,
            may,
        )
        assertThat(description).startsWith("Distância por mês, em km.")
        assertThat(description).contains("Fevereiro de 2026 (período A): 10,0 km")
        assertThat(description).contains("Março de 2026: sem dado")
        assertThat(description).contains("Maio de 2026 (período B): 24,0 km")

        val series = economySeries(trajectory, ComparisonModality.OUTDOOR)
        assertThat(series).hasSize(4)
        val februarySummary = trajectory[0]
        // February has only two comparable runs: the value exists but stays out of the line.
        assertThat(februarySummary.outdoor.efficiencyMetersPerBeat).isCloseTo(
            ((60_000.0 / 360.0) / 150.0 + (60_000.0 / 360.0) / 160.0) / 2.0,
            within(0.0001),
        )
        assertThat(series[0]).isNull()
        assertThat(series[1]).isNull()
        assertThat(series[2]).isNull()
        assertThat(series[3]).isNotNull()
        assertThat(trajectory.hasEconomyData()).isTrue()
        assertThat(economyChartDescription(trajectory, february, may))
            .contains(
                "Fevereiro de 2026 (período A): rua 1,08 m/batimento em 2 corridas; " +
                    "ponto omitido por amostra pequena",
            )
            .contains("Maio de 2026 (período B): rua 1,21 m/batimento em 3 corridas; esteira sem dado")
        assertThat(ComparisonChartMetric.HEART_RATE.emptyLabel()).contains("Sem FC")
    }

    @Test
    fun `builds a structured summary only from comparable metrics`() {
        val runs = listOf(
            outdoor("f1", "2026-02-03T10:00:00Z", paceSec = 360, heartRate = 150),
            outdoor("f2", "2026-02-04T10:00:00Z", paceSec = 360, heartRate = 150),
            outdoor("f3", "2026-02-05T10:00:00Z", paceSec = 360, heartRate = 150),
            outdoor("m1", "2026-05-03T10:00:00Z", paceSec = 330, heartRate = 150),
            outdoor("m2", "2026-05-04T10:00:00Z", paceSec = 330, heartRate = 150),
            outdoor("m3", "2026-05-05T10:00:00Z", paceSec = 330, heartRate = 150),
        )

        val rows = PeriodComparisonFormat.summaryRows(comparison(runs), february, may)

        assertThat(rows.map { it.label }).containsExactly(
            "Volume por semana",
            "FC média",
            "Ritmo · Rua",
            "Economia · Rua",
        )
        val volume = rows[0]
        assertThat(volume.aValue).isEqualTo("4,8 km")
        assertThat(volume.bValue).isEqualTo("5,0 km")
        assertThat(volume.delta).isEqualTo(FormattedDelta("+0,2 km/semana", TrendDirection.UP))
        assertThat(volume.bSuffix).isEqualTo("até dia 25")
        assertThat(volume.note).isNull()

        val heartRate = rows[1]
        assertThat(heartRate.aValue).isEqualTo("150 bpm")
        assertThat(heartRate.bValue).isEqualTo("150 bpm")
        assertThat(heartRate.delta).isEqualTo(FormattedDelta("0 bpm", TrendDirection.FLAT))
        assertThat(heartRate.note).isNull()

        val pace = rows[2]
        assertThat(pace.aValue).isEqualTo("6:00 /km")
        assertThat(pace.bValue).isEqualTo("5:30 /km")
        assertThat(pace.delta).isEqualTo(FormattedDelta("−30 s/km", TrendDirection.DOWN))
        assertThat(pace.note).isNull()

        val efficiency = rows[3]
        assertThat(efficiency.aValue).isEqualTo("1,11 m/batimento")
        assertThat(efficiency.bValue).isEqualTo("1,21 m/batimento")
        assertThat(efficiency.delta).isEqualTo(FormattedDelta("+0,10 m/b", TrendDirection.UP))
        assertThat(efficiency.note).isNull()

        assertThat(PeriodComparisonFormat.summaryRows(comparison(baseRuns()), february, may)).isEmpty()
        assertThat(PeriodComparisonFormat.summaryRows(comparison(runs), may, may)).isEmpty()
    }

    @Test
    fun `summary rows show coverage notes only when incomplete and list modalities in order`() {
        val april = YearMonth.of(2026, 4)
        val runs = listOf(
            outdoor("f1", "2026-02-03T10:00:00Z", paceSec = 360, heartRate = 150),
            outdoor("f2", "2026-02-04T10:00:00Z", paceSec = 360, heartRate = 150),
            outdoor("f3", "2026-02-05T10:00:00Z", paceSec = 360, heartRate = 150),
            activity("f4", "2026-02-06T10:00:00Z"),
            treadmill("f-t1", "2026-02-07T10:00:00Z", paceSec = 370, heartRate = 150),
            treadmill("f-t2", "2026-02-08T10:00:00Z", paceSec = 370, heartRate = 150),
            treadmill("f-t3", "2026-02-09T10:00:00Z", paceSec = 370, heartRate = 150),
            outdoor("a1", "2026-04-03T10:00:00Z", paceSec = 330, heartRate = 150),
            outdoor("a2", "2026-04-04T10:00:00Z", paceSec = 330, heartRate = 150),
            outdoor("a3", "2026-04-05T10:00:00Z", paceSec = 330, heartRate = 150),
            treadmill("a-t1", "2026-04-07T10:00:00Z", paceSec = 340, heartRate = 150),
            treadmill("a-t2", "2026-04-08T10:00:00Z", paceSec = 340, heartRate = 150),
            treadmill("a-t3", "2026-04-09T10:00:00Z", paceSec = 340, heartRate = 150),
        )
        val comparison = calculator.compare(
            activities = runs,
            periodA = ComparisonPeriod.ofMonth(february),
            periodB = ComparisonPeriod.ofMonth(april),
            zoneId = zone,
            today = today,
        )

        val rows = PeriodComparisonFormat.summaryRows(comparison, february, april)

        assertThat(rows.map { it.label }).containsExactly(
            "Volume por semana",
            "FC média",
            "Ritmo · Rua",
            "Economia · Rua",
            "Ritmo · Esteira",
            "Economia · Esteira",
        )
        assertThat(rows[0].note).isNull()
        assertThat(rows[0].bSuffix).isNull()
        assertThat(rows[1].note).isEqualTo("Com FC: Fev 6/7 · Abr 6/6")
        assertThat(rows[2].note).isEqualTo("Com ritmo: Fev 3/4 · Abr 3/3")
        assertThat(rows[3].note).isEqualTo("Com pace e FC: Fev 3/4 · Abr 3/3")
        assertThat(rows[4].note).isNull()
        assertThat(rows[5].note).isNull()
        assertThat(rows[4].aValue).isEqualTo("6:10 /km")
        assertThat(rows[4].bValue).isEqualTo("5:40 /km")
        assertThat(rows[4].delta).isEqualTo(FormattedDelta("−30 s/km", TrendDirection.DOWN))
        assertThat(rows[5].aValue).isEqualTo("1,08 m/batimento")
        assertThat(rows[5].bValue).isEqualTo("1,18 m/batimento")
        assertThat(rows[5].delta).isEqualTo(FormattedDelta("+0,10 m/b", TrendDirection.UP))
    }

    @Test
    fun `suppresses distance deltas when coverage is incomplete`() {
        val runs = listOf(
            activity("feb-distance", "2026-02-03T10:00:00Z", distanceM = 5_000.0),
            activity("feb-no-distance", "2026-02-05T10:00:00Z", distanceM = 0.0),
            activity("may-1", "2026-05-03T10:00:00Z", distanceM = 5_000.0),
            activity("may-2", "2026-05-05T10:00:00Z", distanceM = 5_000.0),
            activity("may-3", "2026-05-07T10:00:00Z", distanceM = 5_000.0),
        )

        val rows = PeriodComparisonFormat.volumeRows(comparison(runs), february, may)

        assertThat(rows[0].aValue).isEqualTo("5,0 km")
        assertThat(rows[0].delta).isNull()
        assertThat(rows[0].footnote).isEqualTo(
            "Distância registrada em Fev 1 de 2 e Mai 3 de 3 corridas; diferença não calculada.",
        )
        assertThat(rows[4].delta).isNull()
    }

    @Test
    fun `keeps the arrow flat when the displayed delta rounds to zero`() {
        val march = YearMonth.of(2026, 3)
        val april = YearMonth.of(2026, 4)
        val runs = listOf(
            activity("mar", "2026-03-03T10:00:00Z", distanceM = 10_000.0),
            activity("apr", "2026-04-03T10:00:00Z", distanceM = 10_010.0),
        )
        val comparison = calculator.compare(
            activities = runs,
            periodA = ComparisonPeriod.ofMonth(march),
            periodB = ComparisonPeriod.ofMonth(april),
            zoneId = zone,
            today = today,
        )

        val rows = PeriodComparisonFormat.volumeRows(comparison, march, april)

        assertThat(rows[0].delta).isEqualTo("0,0 km")
        assertThat(rows[0].direction).isEqualTo(TrendDirection.FLAT)
    }

    @Test
    fun `includes the year in labels when comparing months from different years`() {
        val january2025 = YearMonth.of(2025, 1)
        val january2026 = YearMonth.of(2026, 1)
        val runs = listOf(
            outdoor("jan25-1", "2025-01-03T10:00:00Z", paceSec = 360, heartRate = 150),
            outdoor("jan25-2", "2025-01-04T10:00:00Z", paceSec = 360, heartRate = 150),
            outdoor("jan25-3", "2025-01-05T10:00:00Z", paceSec = 360, heartRate = 150),
            outdoor("jan26-1", "2026-01-03T10:00:00Z", paceSec = 330, heartRate = 150),
            outdoor("jan26-2", "2026-01-04T10:00:00Z", paceSec = 330, heartRate = 150),
            outdoor("jan26-3", "2026-01-05T10:00:00Z", paceSec = 330, heartRate = 150),
            activity(
                "jan26-unknown",
                "2026-01-08T10:00:00Z",
                averagePace = Pace.fromSecondsPerKm(345),
                averageHeartRate = 149,
                modality = ActivityModality.UNKNOWN,
                modalitySource = null,
            ),
        )
        val comparison = calculator.compare(
            activities = runs,
            periodA = ComparisonPeriod.ofMonth(january2025),
            periodB = ComparisonPeriod.ofMonth(january2026),
            zoneId = zone,
            today = today,
        )

        assertThat(PeriodComparisonFormat.includeYear(january2025, january2026)).isTrue()
        assertThat(PeriodComparisonFormat.includeYear(february, may)).isFalse()
        assertThat(PeriodComparisonFormat.includeYear(may, may)).isTrue()
        assertThat(PeriodComparisonFormat.monthName(january2025, includeYear = true))
            .isEqualTo("Janeiro de 2025")
        assertThat(PeriodComparisonFormat.shortMonth(january2025, includeYear = true)).isEqualTo("Jan/25")

        val rows = PeriodComparisonFormat.volumeRows(comparison, january2025, january2026)
        assertThat(rows[0].description).contains("Janeiro de 2025: 18,0 km. Janeiro de 2026: 23,0 km.")
        assertThat(rows[0].delta).isEqualTo("+5,0 km")
        assertThat(rows[0].direction).isEqualTo(TrendDirection.UP)
        assertThat(rows[0].footnote).isNull()

        val summary = PeriodComparisonFormat.summaryRows(comparison, january2025, january2026)
        assertThat(summary.map { it.label }).containsExactly(
            "Volume por semana",
            "FC média",
            "Ritmo · Rua",
            "Economia · Rua",
        )
        assertThat(summary[0].aValue).isEqualTo("4,3 km")
        assertThat(summary[0].bValue).isEqualTo("5,2 km")
        assertThat(summary[0].delta).isEqualTo(FormattedDelta("+0,8 km/semana", TrendDirection.UP))
        assertThat(summary[0].bSuffix).isNull()
        assertThat(summary[0].note).isNull()
        assertThat(summary[1].aValue).isEqualTo("150 bpm")
        assertThat(summary[1].bValue).isEqualTo("150 bpm")
        assertThat(summary[1].delta).isEqualTo(FormattedDelta("0 bpm", TrendDirection.FLAT))
        assertThat(summary[1].note).isNull()

        val heartRate = PeriodComparisonFormat.heartRateRow(comparison, january2025, january2026)
        assertThat(heartRate.footnote).isNull()
        val pace = PeriodComparisonFormat.modalityRows(
            comparison,
            ComparisonModality.OUTDOOR,
            january2025,
            january2026,
        )[0]
        assertThat(pace.footnote).isNull()
        assertThat(PeriodComparisonFormat.unknownModalityNote(comparison, january2025, january2026)).isEqualTo(
            "Corridas sem modalidade declarada ficam fora de rua e esteira (Jan/25: 0 · Jan/26: 1).",
        )
    }

    @Test
    fun `includes the year in partial, short-window and missing notes across years`() {
        val january2025 = YearMonth.of(2025, 1)
        val may2026 = YearMonth.of(2026, 5)
        val runs = listOf(
            activity("jan25", "2025-01-03T10:00:00Z", distanceM = 5_000.0, durationSec = 1_800),
            activity("may26", "2026-05-02T10:00:00Z", distanceM = 4_000.0, durationSec = 1_500),
        )
        val comparison = calculator.compare(
            activities = runs,
            periodA = ComparisonPeriod.ofMonth(january2025),
            periodB = ComparisonPeriod.ofMonth(may2026),
            zoneId = zone,
            today = LocalDate.of(2026, 5, 5),
        )

        assertThat(PeriodComparisonFormat.partialNote(comparison, january2025, may2026))
            .isEqualTo(
                "Janeiro de 2025 começou em 03/01 (primeira corrida registrada); " +
                    "as taxas por semana consideram só os dias desde então. " +
                    "Maio de 2026 está em andamento: entram só os dias até 05/05; " +
                    "por ser uma janela curta, a taxa por semana não é exibida.",
            )
        val rows = PeriodComparisonFormat.volumeRows(comparison, january2025, may2026)
        assertThat(rows[4].footnote)
            .isEqualTo("Taxa por semana não exibida: janela observável curta em Maio de 2026.")

        val missing = calculator.compare(
            activities = listOf(outdoor("jan26", "2026-01-03T10:00:00Z", paceSec = 330, heartRate = 150)),
            periodA = ComparisonPeriod.ofMonth(january2025),
            periodB = ComparisonPeriod.ofMonth(YearMonth.of(2026, 1)),
            zoneId = zone,
            today = today,
        )
        val missingRows = PeriodComparisonFormat.volumeRows(missing, january2025, YearMonth.of(2026, 1))
        assertThat(missingRows[0].footnote).isEqualTo("Janeiro de 2025 sem dado; diferença não calculada.")
    }

    @Test
    fun `includes the year in distance coverage notes across years`() {
        val january2025 = YearMonth.of(2025, 1)
        val january2026 = YearMonth.of(2026, 1)
        val runs = listOf(
            activity("jan25-with-distance", "2025-01-03T10:00:00Z", distanceM = 5_000.0),
            activity("jan25-no-distance", "2025-01-05T10:00:00Z", distanceM = 0.0),
            activity("jan26-1", "2026-01-03T10:00:00Z", distanceM = 5_000.0),
            activity("jan26-2", "2026-01-04T10:00:00Z", distanceM = 5_000.0),
            activity("jan26-3", "2026-01-05T10:00:00Z", distanceM = 5_000.0),
        )
        val comparison = calculator.compare(
            activities = runs,
            periodA = ComparisonPeriod.ofMonth(january2025),
            periodB = ComparisonPeriod.ofMonth(january2026),
            zoneId = zone,
            today = today,
        )

        val rows = PeriodComparisonFormat.volumeRows(comparison, january2025, january2026)

        assertThat(rows[0].footnote).isEqualTo(
            "Distância registrada em Jan/25 1 de 2 e Jan/26 3 de 3 corridas; diferença não calculada.",
        )
    }

    @Test
    fun `keeps same-year labels without a redundant year and includes it on a single month`() {
        val comparison = comparison(baseRuns() + mayRuns())

        assertThat(PeriodComparisonFormat.includeYear(february, may)).isFalse()
        assertThat(PeriodComparisonFormat.monthName(february)).isEqualTo("Fevereiro")
        assertThat(PeriodComparisonFormat.shortMonth(february)).isEqualTo("Fev")
        val summary = PeriodComparisonFormat.summaryRows(comparison, february, may)
        assertThat(summary).hasSize(1)
        assertThat(
            summary.joinToString(" ") { row ->
                listOfNotNull(row.label, row.aValue, row.bValue, row.delta?.text, row.bSuffix, row.note)
                    .joinToString(" ")
            },
        ).doesNotContain("2026")
        assertThat(PeriodComparisonFormat.monthName(may, includeYear = PeriodComparisonFormat.includeYear(may, may)))
            .isEqualTo("Maio de 2026")

        val single = calculator.compare(
            activities = mayRuns(),
            periodA = ComparisonPeriod.ofMonth(may),
            periodB = ComparisonPeriod.ofMonth(may),
            zoneId = zone,
            today = today,
        )
        assertThat(PeriodComparisonFormat.partialNote(single, may, may))
            .contains("Maio de 2026 está em andamento")
        assertThat(PeriodComparisonFormat.summaryRows(single, may, may)).isEmpty()
    }

    @Test
    fun `formats period status across empty, partial and closed windows`() {
        val closedEmpty = calculator.summarize(emptyList(), ComparisonPeriod.ofMonth(february), zone, today)
        val partialEmpty = calculator.summarize(emptyList(), ComparisonPeriod.ofMonth(may), zone, today)
        assertThat(PeriodComparisonFormat.periodStatus(closedEmpty)).isEqualTo("sem corridas registradas")
        assertThat(PeriodComparisonFormat.periodStatus(partialEmpty))
            .isEqualTo("em andamento · sem corridas registradas")

        val partialWithRun = calculator.summarize(
            listOf(outdoor("may-1", "2026-05-10T10:00:00Z", paceSec = 330, heartRate = 150)),
            ComparisonPeriod.ofMonth(may),
            zone,
            today,
        )
        assertThat(PeriodComparisonFormat.periodStatus(partialWithRun))
            .isEqualTo("começou em 10 mai · em andamento até 25 mai")

        val april = YearMonth.of(2026, 4)
        val singleDay = calculator.summarize(
            listOf(outdoor("apr-late", "2026-04-30T10:00:00Z", paceSec = 330, heartRate = 150)),
            ComparisonPeriod.ofMonth(april),
            zone,
            today,
        )
        assertThat(PeriodComparisonFormat.periodStatus(singleDay))
            .isEqualTo("começou em 30 abr · 1 dia registrado")

        val closedWithDays = calculator.summarize(
            listOf(outdoor("apr-first", "2026-04-01T10:00:00Z", paceSec = 330, heartRate = 150)),
            ComparisonPeriod.ofMonth(april),
            zone,
            today,
        )
        assertThat(PeriodComparisonFormat.periodStatus(closedWithDays))
            .isEqualTo("mês fechado · 30 dias")
    }

    @Test
    fun `returns null partial note for closed windows and handles a short observable start`() {
        val april = YearMonth.of(2026, 4)
        val closed = calculator.compare(
            listOf(
                outdoor("feb-first", "2026-02-01T10:00:00Z", paceSec = 360, heartRate = 150),
                outdoor("apr-first", "2026-04-01T10:00:00Z", paceSec = 350, heartRate = 150),
            ),
            ComparisonPeriod.ofMonth(february),
            ComparisonPeriod.ofMonth(april),
            zone,
            today,
        )
        assertThat(PeriodComparisonFormat.partialNote(closed, february, april)).isNull()

        val shortStart = calculator.compare(
            listOf(outdoor("apr-late", "2026-04-29T10:00:00Z", paceSec = 350, heartRate = 150)),
            ComparisonPeriod.ofMonth(april),
            ComparisonPeriod.ofMonth(april),
            zone,
            today,
        )
        assertThat(PeriodComparisonFormat.partialNote(shortStart, april, april)).isEqualTo(
            "Abril de 2026 começou em 29/04 (primeira corrida registrada); " +
                "a taxa por semana não é exibida por a janela observável ser curta.",
        )
    }

    @Test
    fun `notes short weekly windows with one or both months`() {
        val april = YearMonth.of(2026, 4)
        val earlyMay = LocalDate.of(2026, 5, 5)
        val bothShort = calculator.compare(
            listOf(
                activity("apr-late", "2026-04-29T10:00:00Z", distanceM = 5_000.0, durationSec = 1_800),
                activity("may-short", "2026-05-03T10:00:00Z", distanceM = 4_000.0, durationSec = 1_500),
            ),
            ComparisonPeriod.ofMonth(april),
            ComparisonPeriod.ofMonth(may),
            zone,
            earlyMay,
        )
        assertThat(PeriodComparisonNotes.weeklyShortWindowNote(bothShort, april, may))
            .isEqualTo("Taxa por semana não exibida: janela observável curta em Abril e Maio.")

        val onlyMayShort = calculator.compare(
            listOf(
                activity("apr-start", "2026-04-01T10:00:00Z", distanceM = 5_000.0, durationSec = 1_800),
                activity("may-short", "2026-05-03T10:00:00Z", distanceM = 4_000.0, durationSec = 1_500),
            ),
            ComparisonPeriod.ofMonth(april),
            ComparisonPeriod.ofMonth(may),
            zone,
            earlyMay,
        )
        assertThat(PeriodComparisonNotes.weeklyShortWindowNote(onlyMayShort, april, may))
            .isEqualTo("Taxa por semana não exibida: janela observável curta em Maio.")

        val reliable = calculator.compare(
            listOf(
                activity("apr-start", "2026-04-01T10:00:00Z", distanceM = 5_000.0, durationSec = 1_800),
                activity("may-start", "2026-05-01T10:00:00Z", distanceM = 4_000.0, durationSec = 1_500),
            ),
            ComparisonPeriod.ofMonth(april),
            ComparisonPeriod.ofMonth(may),
            zone,
            today,
        )
        assertThat(PeriodComparisonNotes.weeklyShortWindowNote(reliable, april, may)).isNull()
    }

    @Test
    fun `skips short weekly windows without measured distance`() {
        val april = YearMonth.of(2026, 4)
        val earlyMay = LocalDate.of(2026, 5, 5)
        val shortAWithoutDistance = calculator.compare(
            listOf(
                activity("apr-late", "2026-04-29T10:00:00Z", distanceM = 0.0, durationSec = 1_800),
                activity("may-short", "2026-05-03T10:00:00Z", distanceM = 4_000.0, durationSec = 1_500),
            ),
            ComparisonPeriod.ofMonth(april),
            ComparisonPeriod.ofMonth(may),
            zone,
            earlyMay,
        )
        assertThat(PeriodComparisonNotes.weeklyShortWindowNote(shortAWithoutDistance, april, may))
            .isEqualTo("Taxa por semana não exibida: janela observável curta em Maio.")

        val shortBWithoutDistance = calculator.compare(
            listOf(
                activity("apr-start", "2026-04-01T10:00:00Z", distanceM = 5_000.0, durationSec = 1_800),
                activity("may-short", "2026-05-03T10:00:00Z", distanceM = 0.0, durationSec = 1_500),
            ),
            ComparisonPeriod.ofMonth(april),
            ComparisonPeriod.ofMonth(may),
            zone,
            earlyMay,
        )
        assertThat(PeriodComparisonNotes.weeklyShortWindowNote(shortBWithoutDistance, april, may)).isNull()
    }

    @Test
    fun `formats missing side notes and coverage grammar`() {
        val onlyFebruary = comparison(
            listOf(
                outdoor("feb-1", "2026-02-01T10:00:00Z", paceSec = 360, heartRate = 150),
                outdoor("feb-2", "2026-02-02T10:00:00Z", paceSec = 360, heartRate = 150),
            ),
        )
        val missingB = PeriodComparisonFormat.volumeRows(onlyFebruary, february, may)
        assertThat(missingB[0].footnote).isEqualTo("Maio sem dado; diferença não calculada.")
        assertThat(missingB[1].footnote).isEqualTo("Maio sem dado; diferença não calculada.")
        assertThat(missingB[5].footnote).isEqualTo("Maio sem dado; diferença não calculada.")

        val empty = comparison(emptyList())
        val missingBoth = PeriodComparisonFormat.volumeRows(empty, february, may)
        assertThat(missingBoth[0].footnote).isEqualTo("Sem dado nos dois períodos.")
        assertThat(missingBoth[1].footnote).isEqualTo("Sem dado nos dois períodos.")

        val incompleteB = comparison(
            listOf(activity("may-1", "2026-05-03T10:00:00Z", distanceM = 0.0)),
        )
        assertThat(PeriodComparisonFormat.volumeRows(incompleteB, february, may)[0].footnote).isEqualTo(
            "Distância registrada em Fev sem corridas e Mai 0 de 1 corridas; diferença não calculada.",
        )

        assertThat(
            PeriodComparisonNotes.coverageNote(
                kind = "FC",
                singular = "corrida",
                plural = "corridas",
                samples = SamplePair(SampleCounts(0, 0), SampleCounts(0, 0)),
                monthA = february,
                monthB = may,
            ),
        ).isEqualTo("Sem corridas com FC nos dois períodos.")
        assertThat(
            PeriodComparisonNotes.coverageNote(
                kind = "FC",
                singular = "corrida",
                plural = "corridas",
                samples = SamplePair(SampleCounts(1, 1), SampleCounts(1, 1)),
                monthA = february,
                monthB = may,
            ),
        ).isNull()
        assertThat(
            PeriodComparisonNotes.coverageNote(
                kind = "FC",
                singular = "corrida",
                plural = "corridas",
                samples = SamplePair(SampleCounts(3, 3), SampleCounts(4, 4)),
                monthA = february,
                monthB = may,
            ),
        ).isNull()
        assertThat(
            PeriodComparisonNotes.coverageNote(
                kind = "FC",
                singular = "corrida",
                plural = "corridas",
                samples = SamplePair(SampleCounts(0, 0), SampleCounts(2, 3)),
                monthA = february,
                monthB = may,
            ),
        ).isEqualTo("Cobertura de FC — Fev sem corridas · Mai 2 de 3 corridas.")
        assertThat(
            PeriodComparisonNotes.coverageNote(
                kind = "FC",
                singular = "corrida",
                plural = "corridas",
                samples = SamplePair(SampleCounts(2, 3), SampleCounts(3, 3)),
                monthA = february,
                monthB = may,
            ),
        ).isEqualTo("Cobertura de FC — Fev 2 de 3 · Mai 3 de 3 corridas.")

        val oneEach = comparison(
            listOf(
                outdoor("feb-1", "2026-02-01T10:00:00Z", paceSec = 360, heartRate = 150),
                outdoor("may-1", "2026-05-01T10:00:00Z", paceSec = 330, heartRate = 150),
            ),
        )
        assertThat(PeriodComparisonFormat.heartRateRow(oneEach, february, may).footnote).isEqualTo(
            "Amostra pequena (menos de 3 corridas em um período): diferença não exibida.",
        )
        val paceRow = PeriodComparisonFormat.modalityRows(
            oneEach,
            ComparisonModality.OUTDOOR,
            february,
            may,
        )[0]
        assertThat(paceRow.footnote).isEqualTo(
            "Amostra pequena (menos de 3 corridas em um período): diferença não exibida.",
        )

        val missingHrSide = comparison(
            listOf(outdoor("may-1", "2026-05-01T10:00:00Z", paceSec = 330, heartRate = 150)),
        )
        assertThat(PeriodComparisonFormat.heartRateRow(missingHrSide, february, may).footnote).isEqualTo(
            "Cobertura de FC — Fev sem corridas · Mai 1 de 1 corridas. Sem os dois lados para comparar.",
        )

        assertThat(PeriodComparisonNotes.sampleNote(0, 0, false)).isNull()
        assertThat(PeriodComparisonNotes.sampleNote(0, 2, false)).isEqualTo("Sem os dois lados para comparar.")
        assertThat(PeriodComparisonNotes.sampleNote(2, 2, false)).isEqualTo("Diferença não calculada.")
        assertThat(PeriodComparisonNotes.sampleNote(2, 2, true))
            .isEqualTo("Amostra pequena (menos de 3 corridas em um período): diferença não exibida.")
        assertThat(PeriodComparisonNotes.sampleNote(3, 3, true)).isNull()
    }

    @Test
    fun `formats duration and empty chart descriptions`() {
        val runs = listOf(
            activity("feb-duration", "2026-02-01T10:00:00Z", distanceM = 5_000.0, durationSec = 1_800),
            activity("may-duration", "2026-05-01T10:00:00Z", distanceM = 4_000.0, durationSec = 1_500),
        )
        val march = YearMonth.of(2026, 3)
        val februarySummary = calculator.summarize(runs, ComparisonPeriod.ofMonth(february), zone, today)
        val marchSummary = calculator.summarize(runs, ComparisonPeriod.ofMonth(march), zone, today)
        val maySummary = calculator.summarize(runs, ComparisonPeriod.ofMonth(may), zone, today)

        assertThat(ComparisonChartMetric.DURATION.value(februarySummary)).isEqualTo(30.0)
        assertThat(ComparisonChartMetric.DURATION.monthValueText(februarySummary)).isEqualTo("30 min")
        assertThat(ComparisonChartMetric.DURATION.monthValueText(maySummary)).isEqualTo("25 min")
        assertThat(ComparisonChartMetric.DURATION.monthValueText(marchSummary)).isEqualTo("sem dado")
        assertThat(ComparisonChartMetric.DURATION.axisUnitLabel()).isEqualTo("minutos")
        assertThat(ComparisonChartMetric.DURATION.emptyLabel()).isEqualTo("Sem tempo registrado nesses meses.")
        assertThat(ComparisonChartMetric.DISTANCE.emptyLabel()).isEqualTo("Sem distância registrada nesses meses.")
        assertThat(ComparisonChartMetric.RUNS.emptyLabel()).isEqualTo("Sem corridas registradas nesses meses.")
        assertThat(ComparisonChartMetric.HEART_RATE.emptyLabel()).isEqualTo("Sem FC registrada nesses meses.")
        assertThat(ComparisonChartMetric.DISTANCE.axisUnitLabel()).isEqualTo("km")
        assertThat(ComparisonChartMetric.RUNS.axisUnitLabel()).isEqualTo("corridas")
        assertThat(ComparisonChartMetric.HEART_RATE.axisUnitLabel()).isEqualTo("bpm")

        assertThat(
            chartContentDescription(
                ComparisonChartMetric.DURATION,
                listOf(februarySummary, marchSummary, maySummary),
                february,
                may,
            ),
        ).isEqualTo(
            "Tempo por mês, em minutos. Fevereiro de 2026 (período A): 30 min; " +
                "Março de 2026: sem dado; Maio de 2026 (período B): 25 min.",
        )
        assertThat(chartContentDescription(ComparisonChartMetric.DURATION, emptyList(), february, may))
            .isEqualTo("Tempo por mês. Sem dados.")
    }

    @Test
    fun `formats shared period markers and economy descriptions with treadmill samples`() {
        val april = YearMonth.of(2026, 4)
        val runs = buildList {
            add(
                activity(
                    "feb-out",
                    "2026-02-01T10:00:00Z",
                    distanceM = 5_000.0,
                    durationSec = 1_800,
                    averagePace = Pace.fromSecondsPerKm(360),
                    averageHeartRate = 150,
                ),
            )
            repeat(3) { index ->
                add(
                    activity(
                        "apr-tread-$index",
                        "2026-04-0${index + 1}T10:00:00Z",
                        distanceM = 5_000.0,
                        durationSec = 1_800,
                        averagePace = Pace.fromSecondsPerKm(330),
                        averageHeartRate = 150,
                        modality = ActivityModality.TREADMILL,
                    ),
                )
            }
            add(
                activity(
                    "may-tread",
                    "2026-05-03T10:00:00Z",
                    distanceM = 4_000.0,
                    durationSec = 1_500,
                    averagePace = Pace.fromSecondsPerKm(330),
                    averageHeartRate = 150,
                    modality = ActivityModality.TREADMILL,
                ),
            )
        }
        val februarySummary = calculator.summarize(runs, ComparisonPeriod.ofMonth(february), zone, today)
        val aprilSummary = calculator.summarize(runs, ComparisonPeriod.ofMonth(april), zone, today)
        val maySummary = calculator.summarize(runs, ComparisonPeriod.ofMonth(may), zone, today)
        val emptySummary = calculator.summarize(
            emptyList(),
            ComparisonPeriod.ofMonth(YearMonth.of(2026, 3)),
            zone,
            today,
        )

        assertThat(chartContentDescription(ComparisonChartMetric.DISTANCE, listOf(februarySummary), february, february))
            .isEqualTo("Distância por mês, em km. Fevereiro de 2026 (períodos A e B): 5,0 km.")
        assertThat(economyChartDescription(listOf(februarySummary), february, february)).isEqualTo(
            "Economia em metros por batimento por mês. Fevereiro de 2026 (períodos A e B): " +
                "rua 1,11 m/batimento em 1 corrida; ponto omitido por amostra pequena; esteira sem dado.",
        )

        val summaryList = listOf(februarySummary, aprilSummary, maySummary)
        val treadmillSeries = economySeries(summaryList, ComparisonModality.TREADMILL)
        assertThat(treadmillSeries[0]).isNull()
        assertThat(treadmillSeries[1]).isNotNull()
        assertThat(treadmillSeries[2]).isNull()
        val noEconomy = listOf(
            calculator.summarize(
                listOf(outdoor("feb-1", "2026-02-01T10:00:00Z", paceSec = 360, heartRate = null)),
                ComparisonPeriod.ofMonth(february),
                zone,
                today,
            ),
        )
        assertThat(noEconomy.hasEconomyData()).isFalse()
        assertThat(summaryList.hasEconomyData()).isTrue()
        assertThat(economySeries(emptyList(), ComparisonModality.OUTDOOR)).isEmpty()
        assertThat(economyChartDescription(emptyList(), april, may)).isEqualTo("Economia por mês. Sem dados.")
        assertThat(economyChartDescription(listOf(emptySummary), february, may))
            .contains("Março de 2026: rua sem dado; esteira sem dado")

        assertThat(economyChartDescription(listOf(aprilSummary, maySummary), april, may)).isEqualTo(
            "Economia em metros por batimento por mês. Abril de 2026 (período A): " +
                "rua sem dado; esteira 1,21 m/batimento em 3 corridas; Maio de 2026 (período B): " +
                "rua sem dado; esteira 1,21 m/batimento em 1 corrida; ponto omitido por amostra pequena.",
        )

        assertThat(ComparisonChartMetric.HEART_RATE.value(aprilSummary)).isEqualTo(150.0)
        assertThat(ComparisonChartMetric.HEART_RATE.value(maySummary)).isNull()
        assertThat(ComparisonChartMetric.HEART_RATE.monthValueText(februarySummary))
            .isEqualTo("150 bpm em 1 corrida; ponto omitido por amostra pequena")
        assertThat(ComparisonChartMetric.HEART_RATE.monthValueText(aprilSummary))
            .isEqualTo("150 bpm em 3 corridas")
        assertThat(ComparisonChartMetric.HEART_RATE.monthValueText(emptySummary)).isEqualTo("sem dado")
        assertThat(ComparisonChartMetric.RUNS.monthValueText(februarySummary)).isEqualTo("1 corrida")
        assertThat(ComparisonChartMetric.RUNS.monthValueText(aprilSummary)).isEqualTo("3 corridas")
        assertThat(ComparisonChartMetric.RUNS.monthValueText(emptySummary)).isEqualTo("0 corridas")
    }

    private fun comparison(runs: List<ActivitySummary>): PeriodComparison = calculator.compare(
        activities = runs,
        periodA = ComparisonPeriod.ofMonth(february),
        periodB = ComparisonPeriod.ofMonth(may),
        zoneId = zone,
        today = today,
    )

    private fun baseRuns(): List<ActivitySummary> = listOf(
        outdoor(
            "feb-1",
            "2026-02-03T10:00:00Z",
            paceSec = 360,
            heartRate = 150,
            distanceM = 5_000.0,
            durationSec = 1_800,
        ),
        outdoor(
            "feb-2",
            "2026-02-05T10:00:00Z",
            paceSec = 360,
            heartRate = 160,
            distanceM = 5_000.0,
            durationSec = 1_800,
        ),
    )

    private fun mayRuns(): List<ActivitySummary> = listOf(
        outdoor("may-1", "2026-05-03T10:00:00Z", paceSec = 330, heartRate = 148, distanceM = 8_000.0),
        outdoor("may-2", "2026-05-05T10:00:00Z", paceSec = 330, heartRate = 152, distanceM = 8_000.0),
        outdoor("may-3", "2026-05-07T10:00:00Z", paceSec = 330, heartRate = 151, distanceM = 8_000.0),
    )

    private fun outdoor(
        id: String,
        start: String,
        paceSec: Int,
        heartRate: Int?,
        distanceM: Double = 6_000.0,
        durationSec: Int = 2_700,
    ): ActivitySummary = activity(
        id = id,
        start = start,
        distanceM = distanceM,
        durationSec = durationSec,
        averagePace = Pace.fromSecondsPerKm(paceSec),
        averageHeartRate = heartRate,
    )

    private fun treadmill(
        id: String,
        start: String,
        paceSec: Int,
        heartRate: Int?,
        distanceM: Double = 6_000.0,
        durationSec: Int = 2_700,
    ): ActivitySummary = activity(
        id = id,
        start = start,
        distanceM = distanceM,
        durationSec = durationSec,
        averagePace = Pace.fromSecondsPerKm(paceSec),
        averageHeartRate = heartRate,
        modality = ActivityModality.TREADMILL,
    )

    private fun activity(
        id: String,
        start: String,
        distanceM: Double = 5_000.0,
        durationSec: Int = 1_800,
        averagePace: Pace? = null,
        averageHeartRate: Int? = null,
        modality: ActivityModality = ActivityModality.OUTDOOR,
        modalitySource: ModalitySource? = ModalitySource.PARSER,
    ): ActivitySummary = ActivitySummary(
        id = id,
        source = ActivitySource.FIT,
        sport = Sport.RUNNING,
        startTime = Instant.parse(start),
        durationSec = durationSec,
        distance = Distance(distanceM),
        averageHeartRate = averageHeartRate,
        averagePace = averagePace,
        modality = modality,
        modalitySource = if (modality == ActivityModality.UNKNOWN) null else modalitySource,
    )
}
