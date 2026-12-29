package com.meucoach.app.ui.trends

import com.meucoach.core.domain.load.AcwrStatus
import com.meucoach.core.domain.prescription.PlanCompletion
import com.meucoach.core.domain.prescription.PlanCompletionWeek
import com.meucoach.core.domain.trends.ActivityTrends
import com.meucoach.core.domain.trends.ConsistencySummary
import com.meucoach.core.domain.trends.PaceHeartRatePoint
import com.meucoach.core.domain.trends.WeeklyVolume
import com.meucoach.core.model.ActivityModality
import com.meucoach.core.model.Pace
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.within
import org.junit.Test
import java.time.LocalDate

class TrendsPresentationTest {
    private val week = LocalDate.of(2026, 10, 19)

    @Test
    fun `summarizes an empty volume list without inventing numbers`() {
        val summary = TrendsPresentation.volumeSummary(emptyList())

        assertThat(summary.totalRuns).isEqualTo(0)
        assertThat(summary.runsWithDistance).isEqualTo(0)
        assertThat(summary.totalKilometers).isNull()
        assertThat(summary.averageKilometers).isNull()
        assertThat(summary.bestWeek).isNull()
        assertThat(summary.hasUnmeasuredWeek).isFalse()
        assertThat(summary.partialCoverage).isFalse()
        assertThat(summary.totalState).isEqualTo(WeeklyVolumeTotalState.MEASURED)
        assertThat(summary.totalText).isEqualTo("—")
        assertThat(summary.totalCaption).isEqualTo("km no período")
        assertThat(summary.averageHint).isEqualTo("semanas fechadas")
        assertThat(summary.averageText).isEqualTo("—")
        assertThat(summary.bestValueText).isEqualTo("—")
        assertThat(summary.bestDateText).isEqualTo("—")
        assertThat(summary.coverageText).isNull()
        assertThat(summary.maxKilometers).isEqualTo(0.0)
        assertThat(summary.yStep).isEqualTo(1.0)
        assertThat(summary.labelSpacing).isEqualTo(1)
    }

    @Test
    fun `keeps total and best unknown when a week has runs without distance`() {
        val weeks = listOf(
            WeeklyVolume(week, null, runs = 2, runsWithDistance = 0),
            WeeklyVolume(week.plusWeeks(1), 13.0, runs = 3, runsWithDistance = 2),
        )

        val summary = TrendsPresentation.volumeSummary(weeks)

        assertThat(summary.hasUnmeasuredWeek).isTrue()
        assertThat(summary.totalKilometers).isNull()
        assertThat(summary.averageKilometers).isNull()
        assertThat(summary.bestWeek).isNull()
        assertThat(summary.partialCoverage).isTrue()
        assertThat(summary.totalRuns).isEqualTo(5)
        assertThat(summary.runsWithDistance).isEqualTo(2)
        assertThat(summary.totalState).isEqualTo(WeeklyVolumeTotalState.UNMEASURED)
        assertThat(summary.totalText).isEqualTo("—")
        assertThat(summary.totalCaption).isEqualTo("sem distância medida")
        assertThat(summary.averageText).isEqualTo("—")
        assertThat(summary.bestValueText).isEqualTo("—")
        assertThat(summary.bestDateText).isEqualTo("—")
        assertThat(summary.coverageText).isEqualTo("2 de 5 corridas com distância")
        assertThat(summary.maxKilometers).isEqualTo(13.0)
        assertThat(summary.yStep).isEqualTo(5.0)
    }

    @Test
    fun `labels partial coverage when only some runs measured distance`() {
        val weeks = listOf(
            WeeklyVolume(week, 10.0, runs = 2, runsWithDistance = 1),
            WeeklyVolume(week.plusWeeks(1), 13.0, runs = 3, runsWithDistance = 2),
        )

        val summary = TrendsPresentation.volumeSummary(weeks)

        assertThat(summary.hasUnmeasuredWeek).isFalse()
        assertThat(summary.partialCoverage).isTrue()
        assertThat(summary.totalKilometers).isEqualTo(23.0)
        assertThat(summary.averageKilometers).isEqualTo(10.0)
        assertThat(summary.bestWeek).isEqualTo(weeks[0])
        assertThat(summary.totalState).isEqualTo(WeeklyVolumeTotalState.PARTIAL)
        assertThat(summary.totalText).isEqualTo("23,0")
        assertThat(summary.totalCaption).isEqualTo("km medidos no período")
        assertThat(summary.averageText).isEqualTo("10,0 km")
        assertThat(summary.bestValueText).isEqualTo("10,0 km")
        assertThat(summary.bestDateText).isEqualTo("19/10")
        assertThat(summary.coverageText).isEqualTo("3 de 5 corridas com distância")
    }

    @Test
    fun `treats zero distance in the current week as a legitimate measured total`() {
        val measuredZero = WeeklyVolume(week, 0.0, runs = 0, runsWithDistance = 0)

        val summary = TrendsPresentation.volumeSummary(listOf(measuredZero))

        assertThat(summary.hasUnmeasuredWeek).isFalse()
        assertThat(summary.partialCoverage).isFalse()
        assertThat(summary.totalKilometers).isEqualTo(0.0)
        assertThat(summary.averageKilometers).isNull()
        assertThat(summary.bestWeek).isNull()
        assertThat(summary.totalState).isEqualTo(WeeklyVolumeTotalState.MEASURED)
        assertThat(summary.totalText).isEqualTo("0,0")
        assertThat(summary.totalCaption).isEqualTo("km no período")
        assertThat(summary.averageText).isEqualTo("—")
        assertThat(summary.bestValueText).isEqualTo("—")
        assertThat(summary.bestDateText).isEqualTo("—")
        assertThat(summary.coverageText).isNull()
    }

    @Test
    fun `keeps average and best null when only the current week exists`() {
        val current = WeeklyVolume(week, 10.0, runs = 2, runsWithDistance = 2)

        val summary = TrendsPresentation.volumeSummary(listOf(current))

        assertThat(summary.totalKilometers).isEqualTo(10.0)
        assertThat(summary.totalText).isEqualTo("10,0")
        assertThat(summary.totalCaption).isEqualTo("km no período")
        assertThat(summary.averageKilometers).isNull()
        assertThat(summary.bestWeek).isNull()
        assertThat(summary.averageText).isEqualTo("—")
        assertThat(summary.bestValueText).isEqualTo("—")
        assertThat(summary.bestDateText).isEqualTo("—")
        assertThat(summary.maxKilometers).isEqualTo(10.0)
        assertThat(summary.yStep).isEqualTo(2.0)
    }

    @Test
    fun `excludes partial current week from average and best but keeps it in total and chart scale`() {
        val weeks = listOf(
            WeeklyVolume(week, 8.0, runs = 2, runsWithDistance = 2),
            WeeklyVolume(week.plusWeeks(1), 12.0, runs = 2, runsWithDistance = 2),
            WeeklyVolume(week.plusWeeks(2), 20.0, runs = 3, runsWithDistance = 3),
        )

        val summary = TrendsPresentation.volumeSummary(weeks)

        assertThat(summary.totalKilometers).isEqualTo(40.0)
        assertThat(summary.totalText).isEqualTo("40,0")
        assertThat(summary.totalCaption).isEqualTo("km no período")
        assertThat(summary.averageKilometers).isEqualTo(10.0)
        assertThat(summary.averageText).isEqualTo("10,0 km")
        assertThat(summary.averageHint).isEqualTo("semanas fechadas")
        assertThat(summary.bestWeek).isEqualTo(weeks[1])
        assertThat(summary.bestValueText).isEqualTo("12,0 km")
        assertThat(summary.bestDateText).isEqualTo("26/10")
        assertThat(summary.maxKilometers).isEqualTo(20.0)
        assertThat(summary.yStep).isEqualTo(5.0)
        assertThat(summary.labelSpacing).isEqualTo(1)
    }

    @Test
    fun `keeps closed average and best unknown when a closed week lacks distance`() {
        val weeks = listOf(
            WeeklyVolume(week, 8.0, runs = 2, runsWithDistance = 2),
            WeeklyVolume(week.plusWeeks(1), null, runs = 1, runsWithDistance = 0),
            WeeklyVolume(week.plusWeeks(2), 5.0, runs = 1, runsWithDistance = 1),
        )

        val summary = TrendsPresentation.volumeSummary(weeks)

        assertThat(summary.hasUnmeasuredWeek).isTrue()
        assertThat(summary.totalKilometers).isNull()
        assertThat(summary.totalState).isEqualTo(WeeklyVolumeTotalState.UNMEASURED)
        assertThat(summary.totalCaption).isEqualTo("sem distância medida")
        assertThat(summary.averageKilometers).isNull()
        assertThat(summary.bestWeek).isNull()
        assertThat(summary.averageText).isEqualTo("—")
        assertThat(summary.bestValueText).isEqualTo("—")
        assertThat(summary.bestDateText).isEqualTo("—")
        assertThat(summary.partialCoverage).isTrue()
        assertThat(summary.coverageText).isEqualTo("3 de 4 corridas com distância")
        assertThat(summary.maxKilometers).isEqualTo(8.0)
    }

    @Test
    fun `allows closed average and best when only the current week lacks distance`() {
        val weeks = listOf(
            WeeklyVolume(week, 8.0, runs = 2, runsWithDistance = 2),
            WeeklyVolume(week.plusWeeks(1), 10.0, runs = 2, runsWithDistance = 2),
            WeeklyVolume(week.plusWeeks(2), null, runs = 1, runsWithDistance = 0),
        )

        val summary = TrendsPresentation.volumeSummary(weeks)

        assertThat(summary.hasUnmeasuredWeek).isTrue()
        assertThat(summary.totalKilometers).isNull()
        assertThat(summary.totalState).isEqualTo(WeeklyVolumeTotalState.UNMEASURED)
        assertThat(summary.totalCaption).isEqualTo("sem distância medida")
        assertThat(summary.averageKilometers).isEqualTo(9.0)
        assertThat(summary.averageText).isEqualTo("9,0 km")
        assertThat(summary.bestWeek).isEqualTo(weeks[1])
        assertThat(summary.bestValueText).isEqualTo("10,0 km")
        assertThat(summary.bestDateText).isEqualTo("26/10")
        assertThat(summary.partialCoverage).isTrue()
        assertThat(summary.coverageText).isEqualTo("4 de 5 corridas com distância")
        assertThat(summary.maxKilometers).isEqualTo(10.0)
    }

    @Test
    fun `computes average, best week and chart steps from weekly volume`() {
        val weeks = listOf(
            WeeklyVolume(week, 4.0, runs = 1, runsWithDistance = 1),
            WeeklyVolume(week.plusWeeks(1), 10.0, runs = 2, runsWithDistance = 2),
            WeeklyVolume(week.plusWeeks(2), 6.0, runs = 1, runsWithDistance = 1),
        )

        val summary = TrendsPresentation.volumeSummary(weeks)

        assertThat(summary.totalKilometers).isEqualTo(20.0)
        assertThat(summary.averageKilometers).isEqualTo(7.0)
        assertThat(summary.bestWeek).isEqualTo(weeks[1])
        assertThat(summary.totalText).isEqualTo("20,0")
        assertThat(summary.averageText).isEqualTo("7,0 km")
        assertThat(summary.bestValueText).isEqualTo("10,0 km")
        assertThat(summary.bestDateText).isEqualTo("26/10")
        assertThat(summary.totalState).isEqualTo(WeeklyVolumeTotalState.MEASURED)
        assertThat(summary.totalCaption).isEqualTo("km no período")
        assertThat(summary.coverageText).isNull()
        assertThat(summary.yStep).isEqualTo(2.0)
        assertThat(summary.labelSpacing).isEqualTo(1)
    }

    @Test
    fun `uses volume chart step and label spacing boundaries`() {
        fun summaryFor(maxKm: Double, count: Int) = TrendsPresentation.volumeSummary(
            List(count) { index ->
                WeeklyVolume(week.plusWeeks(index.toLong()), maxKm, runs = 1, runsWithDistance = 1)
            },
        )

        assertThat(summaryFor(6.0, 6).yStep).isEqualTo(1.0)
        assertThat(summaryFor(12.0, 6).yStep).isEqualTo(2.0)
        assertThat(summaryFor(25.0, 6).yStep).isEqualTo(5.0)
        assertThat(summaryFor(25.1, 6).yStep).isEqualTo(10.0)
        assertThat(TrendsPresentation.volumeSummary(emptyList()).yStep).isEqualTo(1.0)
        assertThat(summaryFor(1.0, 6).labelSpacing).isEqualTo(1)
        assertThat(summaryFor(1.0, 7).labelSpacing).isEqualTo(2)
        assertThat(summaryFor(1.0, 12).labelSpacing).isEqualTo(2)
        assertThat(summaryFor(1.0, 13).labelSpacing).isEqualTo(4)
    }

    @Test
    fun `groups economy outdoor before treadmill and ignores unknown modality`() {
        val treadmill = List(3) { index -> point(day = index + 1, modality = ActivityModality.TREADMILL) }
        val outdoor = List(3) { index -> point(day = index + 10, modality = ActivityModality.OUTDOOR) }
        val unknown = point(day = 20, modality = ActivityModality.UNKNOWN)

        val groups = TrendsPresentation.economyGroups(treadmill + unknown + outdoor)

        assertThat(groups.map { it.modality }).containsExactly(
            ActivityModality.OUTDOOR,
            ActivityModality.TREADMILL,
        )
        assertThat(groups.map { it.title }).containsExactly("Rua", "Esteira")
        assertThat(groups.map { it.place }).containsExactly("na rua", "na esteira")
        assertThat(groups).allSatisfy { group ->
            assertThat(group.hasChart).isTrue()
            assertThat(group.shortMessage).isNull()
            assertThat(group.chart).isNotNull()
        }
        assertThat(TrendsPresentation.economyGroups(emptyList())).isEmpty()
    }

    @Test
    fun `refuses economy chart below three runs with singular and plural copy`() {
        val groups = TrendsPresentation.economyGroups(
            listOf(
                point(day = 1, modality = ActivityModality.OUTDOOR),
                point(day = 2, modality = ActivityModality.TREADMILL),
                point(day = 3, modality = ActivityModality.TREADMILL),
            ),
        )

        assertThat(groups).hasSize(2)
        val outdoor = groups[0]
        assertThat(outdoor.hasChart).isFalse()
        assertThat(outdoor.chart).isNull()
        assertThat(outdoor.shortMessage).isEqualTo("1 corrida na rua — mínimo de 3 para o gráfico")

        val treadmill = groups[1]
        assertThat(treadmill.hasChart).isFalse()
        assertThat(treadmill.chart).isNull()
        assertThat(treadmill.shortMessage).isEqualTo("2 corridas na esteira — mínimo de 3 para o gráfico")
    }

    @Test
    fun `computes economy chart stats, axis, recent points and copy`() {
        val points = listOf(
            point(day = 1, paceSec = 360, heartRate = 150),
            point(day = 2, paceSec = 360, heartRate = 144),
            point(day = 3, paceSec = 350, heartRate = 140),
        )

        val group = TrendsPresentation.economyGroups(points).single()
        val chart = requireNotNull(group.chart)

        val first = points[0].efficiencyMetersPerBeat
        val latest = points[2].efficiencyMetersPerBeat
        val average = points.map { it.efficiencyMetersPerBeat }.average()
        assertThat(chart.averageEfficiency).isCloseTo(average, within(1e-9))
        assertThat(chart.latestEfficiency).isCloseTo(latest, within(1e-9))
        assertThat(requireNotNull(chart.changeFromFirst)).isCloseTo(latest - first, within(1e-9))
        assertThat(chart.minEfficiency).isCloseTo(first, within(1e-9))
        assertThat(chart.maxEfficiency).isCloseTo(latest, within(1e-9))
        assertThat(chart.axisMin).isCloseTo(1.0333333333, within(1e-6))
        assertThat(chart.axisMax).isCloseTo(1.2666666667, within(1e-6))
        assertThat(chart.averageText).isEqualTo("1,16")
        assertThat(chart.latestText).isEqualTo("1,22")
        assertThat(chart.changeText).isEqualTo("+0,11")
        assertThat(chart.scaleText).isEqualTo(
            "Escala ampliada (1,03 a 1,27 m/batimento) para destacar diferenças pequenas entre corridas.",
        )
        assertThat(chart.contentDescription(points.size, group.place)).isEqualTo(
            "Evolução da economia de corrida em 3 corridas na rua. " +
                "Escala ampliada de 1,03 a 1,27 metros por batimento.",
        )
        assertThat(chart.recentPoints).containsExactlyElementsOf(points.reversed())
        assertThat(chart.labelSpacing).isEqualTo(1)
    }

    @Test
    fun `limits economy recent list to eight and widens label spacing above eight`() {
        val points = List(9) { index ->
            point(day = index + 1, paceSec = 360, heartRate = 150 - index)
        }

        val chart = requireNotNull(TrendsPresentation.economyGroups(points).single().chart)

        assertThat(chart.recentPoints).hasSize(8)
        assertThat(chart.recentPoints.first()).isEqualTo(points.last())
        assertThat(chart.recentPoints.last()).isEqualTo(points[1])
        assertThat(chart.labelSpacing).isEqualTo(2)
    }

    @Test
    fun `maps every acwr status to the exact title and tone`() {
        val expected = mapOf(
            AcwrStatus.INSUFFICIENT_DATA to AcwrCopy(
                title = "Sem dados suficientes para comparar a carga",
                tone = AcwrTone.NEUTRAL,
            ),
            AcwrStatus.STALE to AcwrCopy(
                title = "Dados de carga desatualizados",
                tone = AcwrTone.NEUTRAL,
            ),
            AcwrStatus.CALIBRATING to AcwrCopy(
                title = "Aumento em calibração: sem alerta de carga",
                tone = AcwrTone.NEUTRAL,
            ),
            AcwrStatus.NO_ALERT to AcwrCopy(
                title = "Sem alerta de carga",
                tone = AcwrTone.SUCCESS,
            ),
            AcwrStatus.LOW to AcwrCopy(
                title = "Carga recente baixa; retome com cautela",
                tone = AcwrTone.WARNING,
            ),
            AcwrStatus.ABOVE_RANGE to AcwrCopy(
                title = "Carga recente acima da faixa; revise a semana",
                tone = AcwrTone.WARNING,
            ),
            AcwrStatus.HIGH to AcwrCopy(
                title = "Carga subindo rápido: não aumente",
                tone = AcwrTone.DANGER,
            ),
        )

        assertThat(AcwrStatus.entries).allSatisfy { status ->
            assertThat(TrendsPresentation.acwrCopy(status)).isEqualTo(expected[status])
        }
        assertThat(expected).hasSize(AcwrStatus.entries.size)
    }

    @Test
    fun `chooses pmc chart step at exact load boundaries`() {
        assertThat(TrendsPresentation.pmcStep(-1.0)).isEqualTo(1.0)
        assertThat(TrendsPresentation.pmcStep(0.0)).isEqualTo(1.0)
        assertThat(TrendsPresentation.pmcStep(5.0)).isEqualTo(1.0)
        assertThat(TrendsPresentation.pmcStep(5.0001)).isEqualTo(2.0)
        assertThat(TrendsPresentation.pmcStep(12.0)).isEqualTo(2.0)
        assertThat(TrendsPresentation.pmcStep(12.0001)).isEqualTo(5.0)
        assertThat(TrendsPresentation.pmcStep(30.0)).isEqualTo(5.0)
        assertThat(TrendsPresentation.pmcStep(30.0001)).isEqualTo(10.0)
    }

    @Test
    fun `formats consistency summary with missing distance, zero and paces by modality`() {
        val missing = TrendsPresentation.consistency(trends())
        assertThat(missing.totalKilometersText).isEqualTo("—")
        assertThat(missing.paces).isEmpty()
        assertThat(missing.summary).isEqualTo("— no período")
        assertThat(missing.coverageText).isNull()

        val zero = TrendsPresentation.consistency(trends(totalKilometers = 0.0, runs = 0, runsWithDistance = 0))
        assertThat(zero.summary).isEqualTo("0,0 km no período")
        assertThat(zero.coverageText).isNull()

        val paces = TrendsPresentation.consistency(
            trends(
                totalKilometers = 23.0,
                runs = 5,
                runsWithDistance = 3,
                outdoorPace = Pace.fromSecondsPerKm(360),
                treadmillPace = Pace.fromSecondsPerKm(330),
            ),
        )
        assertThat(paces.totalKilometersText).isEqualTo("23,0 km")
        assertThat(paces.paces).containsExactly(
            "ritmo médio rua 6:00 /km",
            "ritmo médio esteira 5:30 /km",
        )
        assertThat(paces.summary).isEqualTo(
            "23,0 km no período · ritmo médio rua 6:00 /km · ritmo médio esteira 5:30 /km",
        )
        assertThat(paces.coverageText).isEqualTo("Distância registrada em 3 de 5 corridas")

        val fullCoverage = TrendsPresentation.consistency(
            trends(
                totalKilometers = 23.0,
                runs = 5,
                runsWithDistance = 5,
                outdoorPace = Pace.fromSecondsPerKm(360),
            ),
        )
        assertThat(fullCoverage.summary).isEqualTo("23,0 km no período · ritmo médio rua 6:00 /km")
        assertThat(fullCoverage.coverageText).isNull()
    }

    @Test
    fun `plan completion keeps zero percent as zero and null plan as gap`() {
        val weeks = listOf(
            completionWeek(week, planned = 0, done = 0),
            completionWeek(week.plusWeeks(1), planned = 4, done = 0),
            completionWeek(week.plusWeeks(2), planned = 4, done = 2),
            completionWeek(week.plusWeeks(3), planned = 2, done = 2),
        )

        val presentation = TrendsPresentation.planCompletion(
            PlanCompletion(weeks = weeks, windowWeeks = 4),
        )

        assertThat(presentation.chartValues).containsExactly(null, 0.0, 50.0, 100.0)
        assertThat(presentation.zeroWeeksText)
            .isEqualTo("0% em 26/10: 0 de 4 sessões concluídas")
    }

    @Test
    fun `plan completion has no zero weeks text when there are no zero percent weeks`() {
        val weeks = listOf(
            completionWeek(week, planned = 0, done = 0),
            completionWeek(week.plusWeeks(1), planned = 2, done = 1),
            completionWeek(week.plusWeeks(2), planned = 2, done = 2),
        )

        val presentation = TrendsPresentation.planCompletion(
            PlanCompletion(weeks = weeks, windowWeeks = 3),
        )
        val empty = TrendsPresentation.planCompletion(
            PlanCompletion(weeks = emptyList(), windowWeeks = 0),
        )

        assertThat(presentation.chartValues).containsExactly(null, 50.0, 100.0)
        assertThat(presentation.zeroWeeksText).isNull()
        assertThat(empty.chartValues).isEmpty()
        assertThat(empty.zeroWeeksText).isNull()
    }

    @Test
    fun `plan completion summarizes multiple zero percent weeks`() {
        val weeks = listOf(
            completionWeek(week, planned = 3, done = 0),
            completionWeek(week.plusWeeks(1), planned = 2, done = 1),
            completionWeek(week.plusWeeks(2), planned = 1, done = 0),
        )

        val presentation = TrendsPresentation.planCompletion(
            PlanCompletion(weeks = weeks, windowWeeks = 3),
        )

        assertThat(presentation.chartValues).containsExactly(0.0, 50.0, 0.0)
        assertThat(presentation.zeroWeeksText).isEqualTo(
            "0% em 2 semanas: 19/10 (0 de 3 sessões concluídas); " +
                "02/11 (0 de 1 sessão concluída)",
        )
    }

    private fun completionWeek(weekStart: LocalDate, planned: Int, done: Int) = PlanCompletionWeek(
        weekStart = weekStart,
        planned = planned,
        done = done,
        verified = done,
        manual = 0,
        legacy = 0,
        skipped = 0,
    )

    private fun point(
        day: Int,
        paceSec: Int = 360,
        heartRate: Int = 150,
        modality: ActivityModality = ActivityModality.OUTDOOR,
    ) = PaceHeartRatePoint(
        date = week.plusDays(day.toLong()),
        pace = Pace.fromSecondsPerKm(paceSec),
        heartRate = heartRate,
        modality = modality,
    )

    private fun trends(
        totalKilometers: Double? = null,
        runs: Int = 0,
        runsWithDistance: Int = 0,
        outdoorPace: Pace? = null,
        treadmillPace: Pace? = null,
    ) = ActivityTrends(
        weeks = emptyList(),
        consistency = ConsistencySummary(
            windowDays = 28,
            activeDays = 0,
            runs = runs,
            daysSinceLastRun = null,
        ),
        paceHeartRate = emptyList(),
        totalKilometers = totalKilometers,
        runsWithDistance = runsWithDistance,
        outdoorAveragePace = outdoorPace,
        treadmillAveragePace = treadmillPace,
        averageHeartRate = null,
    )
}
