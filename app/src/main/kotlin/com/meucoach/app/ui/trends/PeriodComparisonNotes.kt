package com.meucoach.app.ui.trends

import com.meucoach.core.domain.trends.MetricDelta
import com.meucoach.core.domain.trends.ModalitySummary
import com.meucoach.core.domain.trends.PeriodComparison
import com.meucoach.core.domain.trends.PeriodComparisonCalculator
import com.meucoach.core.domain.trends.PeriodSummary
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

internal data class SampleCounts(val count: Int, val total: Int)

internal data class SamplePair(val a: SampleCounts, val b: SampleCounts)

internal data class SummaryRowUi(
    val label: String,
    val aValue: String,
    val bValue: String,
    val delta: FormattedDelta?,
    val bSuffix: String? = null,
    val note: String? = null,
)

/**
 * Dates, status, coverage notes and deterministic summary text for the period
 * comparison. Every sentence is descriptive: gaps stay explicit and no verdict
 * or prescription is produced.
 */
internal object PeriodComparisonNotes {
    const val DISTANCE_PARTIAL_TOTAL_NOTE = "Totais de janelas diferentes; a variação está na taxa por semana."
    const val DURATION_PARTIAL_TOTAL_NOTE = "Totais de janelas diferentes; diferença não calculada."

    private val PT_BR = Locale.forLanguageTag("pt-BR")
    private val MONTH_YEAR = DateTimeFormatter.ofPattern("MMMM 'de' yyyy", PT_BR)
    private val MONTH_NAME = DateTimeFormatter.ofPattern("MMMM", PT_BR)
    private val MONTH_SHORT = DateTimeFormatter.ofPattern("MMM", PT_BR)

    fun monthLabel(month: YearMonth): String = capitalize(month.format(MONTH_YEAR))

    fun monthName(month: YearMonth, includeYear: Boolean = false): String =
        capitalize(month.format(if (includeYear) MONTH_YEAR else MONTH_NAME))

    /** Different years always carry the year; a single-month view shows the year of B as well. */
    fun includeYear(monthA: YearMonth, monthB: YearMonth): Boolean = monthA == monthB || monthA.year != monthB.year

    fun shortMonth(month: YearMonth, includeYear: Boolean = false): String {
        val label = month.format(MONTH_SHORT).removeSuffix(".").let(::capitalize)
        return if (includeYear) "$label/${String.format(Locale.US, "%02d", month.year % 100)}" else label
    }

    fun periodStatus(summary: PeriodSummary): String {
        if (summary.volume.runs == 0) {
            return if (summary.isPartial) {
                "em andamento · sem corridas registradas"
            } else {
                "sem corridas registradas"
            }
        }
        val covered = summary.coveredUntil
        val started = summary.startedOn
        return when {
            started != null && summary.isPartial ->
                "começou em ${dayMonthLabel(started)} · em andamento até ${dayMonthLabel(covered)}"

            started != null -> {
                val days = if (summary.exposureDays == 1) {
                    "1 dia registrado"
                } else {
                    "${summary.exposureDays} dias registrados"
                }
                "começou em ${dayMonthLabel(started)} · $days"
            }

            summary.isPartial -> "em andamento · até ${dayMonthLabel(covered)}"

            else -> "mês fechado · ${summary.elapsedDays} dias"
        }
    }

    fun partialNote(comparison: PeriodComparison, monthA: YearMonth, monthB: YearMonth): String? {
        val withYear = includeYear(monthA, monthB)
        val notes = buildList {
            startedSentence(monthName(monthA, withYear), comparison.a)?.let(::add)
            if (monthB != monthA) {
                startedSentence(monthName(monthB, withYear), comparison.b)?.let(::add)
            }
            if (comparison.a.isPartial) {
                add(partialSentence("${monthName(monthA, withYear)} está em andamento", comparison.a))
            }
            if (comparison.b.isPartial && (monthB != monthA || !comparison.a.isPartial)) {
                add(partialSentence("${monthName(monthB, withYear)} está em andamento", comparison.b))
            }
        }
        return notes.takeIf { it.isNotEmpty() }?.joinToString(" ")
    }

    /**
     * Structured summary with only comparable metrics. Volume uses the weekly
     * rate (complete distance coverage required); FC, pace and economy follow
     * the domain sample floor. Coverage notes only appear when incomplete; no
     * verdict words are produced.
     */
    fun summaryRows(comparison: PeriodComparison, monthA: YearMonth, monthB: YearMonth): List<SummaryRowUi> {
        if (monthA == monthB) return emptyList()
        return buildList {
            weeklyVolumeSummaryRow(comparison)?.let(::add)
            if (comparison.heartRateComparable) {
                add(heartRateSummaryRow(comparison, monthA, monthB))
            }
            listOf(ComparisonModality.OUTDOOR, ComparisonModality.TREADMILL).forEach { modality ->
                paceSummaryRow(comparison, modality, monthA, monthB)?.let(::add)
                efficiencySummaryRow(comparison, modality, monthA, monthB)?.let(::add)
            }
        }
    }

    /**
     * Short deterministic summary with only comparable metrics. Volume uses the
     * weekly rate (complete distance coverage required); FC, pace and economy
     * follow the domain sample floor. No verdict words are produced.
     */
    fun summaryLines(comparison: PeriodComparison, monthA: YearMonth, monthB: YearMonth): List<String> {
        if (monthA == monthB) return emptyList()
        val a = comparison.a
        val b = comparison.b
        val withYear = includeYear(monthA, monthB)
        val weeklyVolume = weeklyVolumePair(a, b)
        return buildList {
            if (weeklyVolume != null) {
                val suffix = if (b.isPartial) " (até dia ${b.coveredUntil.dayOfMonth})" else ""
                add(
                    "Volume por semana: ${PeriodComparisonNumberFormat.formatKm(weeklyVolume.first)} em " +
                        "${monthName(monthA, withYear)} → " +
                        "${PeriodComparisonNumberFormat.formatKm(weeklyVolume.second)} em " +
                        "${monthName(monthB, withYear)}$suffix.",
                )
            }
            if (comparison.heartRateComparable) {
                add(
                    "FC média: ${a.heartRate.averageBpm} bpm em ${monthName(monthA, withYear)} → " +
                        "${b.heartRate.averageBpm} bpm em ${monthName(monthB, withYear)} " +
                        "(${a.heartRate.runs} de ${a.volume.runs} e ${b.heartRate.runs} de ${b.volume.runs} com FC).",
                )
            }
            listOf(ComparisonModality.OUTDOOR, ComparisonModality.TREADMILL)
                .mapNotNull { modality -> modalityPhrase(comparison, modality) }
                .takeIf { it.isNotEmpty() }
                ?.let { phrases -> add(phrases.joinToString(" ")) }
        }
    }

    fun unknownModalityNote(comparison: PeriodComparison, monthA: YearMonth, monthB: YearMonth): String? {
        val unknownA = comparison.a.unknownModalityRuns
        val unknownB = comparison.b.unknownModalityRuns
        if (unknownA == 0 && unknownB == 0) return null
        val withYear = includeYear(monthA, monthB)
        return "Corridas sem modalidade declarada ficam fora de rua e esteira " +
            "(${shortMonth(monthA, withYear)}: $unknownA · ${shortMonth(monthB, withYear)}: $unknownB)."
    }

    fun totalsFootnote(
        delta: MetricDelta,
        monthA: YearMonth,
        monthB: YearMonth,
        isPartial: Boolean,
        partialNote: String,
    ): String? {
        val missing = missingSideNote(delta, monthA, monthB)
        return missing ?: if (isPartial) partialNote else null
    }

    fun distanceCoverageNote(comparison: PeriodComparison, monthA: YearMonth, monthB: YearMonth): String? {
        val a = comparison.a
        val b = comparison.b
        val completeA = a.volume.runs == 0 || a.hasCompleteDistanceCoverage
        val completeB = b.volume.runs == 0 || b.hasCompleteDistanceCoverage
        if (completeA && completeB) return null
        val withYear = includeYear(monthA, monthB)
        fun side(month: YearMonth, summary: PeriodSummary): String = if (summary.volume.runs == 0) {
            "${shortMonth(month, withYear)} sem corridas"
        } else {
            "${shortMonth(month, withYear)} ${summary.volume.runsWithDistance} de ${summary.volume.runs}"
        }
        return "Distância registrada em ${side(monthA, a)} e ${side(monthB, b)} corridas; " +
            "diferença não calculada."
    }

    fun weeklyShortWindowNote(comparison: PeriodComparison, monthA: YearMonth, monthB: YearMonth): String? {
        val withYear = includeYear(monthA, monthB)
        val shortMonths = buildList {
            if (!comparison.a.isWeeklyRateReliable && comparison.a.volume.distanceKm != null) {
                add(monthName(monthA, withYear))
            }
            if (!comparison.b.isWeeklyRateReliable && comparison.b.volume.distanceKm != null) {
                add(monthName(monthB, withYear))
            }
        }
        if (shortMonths.isEmpty()) return null
        return "Taxa por semana não exibida: janela observável curta em ${shortMonths.joinToString(" e ")}."
    }

    fun missingSideNote(delta: MetricDelta, monthA: YearMonth, monthB: YearMonth): String? {
        val withYear = includeYear(monthA, monthB)
        return when {
            delta.a == null && delta.b == null -> "Sem dado nos dois períodos."
            delta.a == null -> "${monthName(monthA, withYear)} sem dado; diferença não calculada."
            delta.b == null -> "${monthName(monthB, withYear)} sem dado; diferença não calculada."
            else -> null
        }
    }

    fun coverageNote(
        kind: String,
        singular: String,
        plural: String,
        samples: SamplePair,
        monthA: YearMonth,
        monthB: YearMonth,
    ): String? {
        val a = samples.a
        val b = samples.b
        if (a.total == 0 && b.total == 0) {
            return "Sem $plural com $kind nos dois períodos."
        }
        if (samples.bothComplete) return null
        val noun = if (a.total == 1 && b.total == 1) singular else plural
        val withYear = includeYear(monthA, monthB)
        fun side(month: YearMonth, sample: SampleCounts): String = if (sample.total == 0) {
            "${shortMonth(month, withYear)} sem $plural"
        } else {
            "${shortMonth(month, withYear)} ${sample.count} de ${sample.total}"
        }
        return "Cobertura de $kind — ${side(monthA, a)} · ${side(monthB, b)} $noun."
    }

    fun sampleNote(aCount: Int, bCount: Int, hasDelta: Boolean): String? = when {
        aCount == 0 && bCount == 0 -> null

        aCount == 0 || bCount == 0 -> "Sem os dois lados para comparar."

        !hasDelta -> "Diferença não calculada."

        aCount < PeriodComparisonCalculator.MIN_COMPARABLE_RUNS ||
            bCount < PeriodComparisonCalculator.MIN_COMPARABLE_RUNS ->
            "Amostra pequena (menos de ${PeriodComparisonCalculator.MIN_COMPARABLE_RUNS} corridas em um " +
                "período): diferença não exibida."

        else -> null
    }

    private fun startedSentence(month: String, summary: PeriodSummary): String? {
        val started = summary.startedOn ?: return null
        val date = "${started.dayOfMonth.toString().padStart(2, '0')}/" +
            "${started.monthValue.toString().padStart(2, '0')}"
        val weekly = if (summary.isWeeklyRateReliable) {
            "as taxas por semana consideram só os dias desde então"
        } else {
            "a taxa por semana não é exibida por a janela observável ser curta"
        }
        return "$month começou em $date (primeira corrida registrada); $weekly."
    }

    private fun dayMonthLabel(date: LocalDate): String =
        "${date.dayOfMonth} ${shortMonth(YearMonth.from(date)).lowercase(PT_BR)}"

    private fun weeklyVolumePair(a: PeriodSummary, b: PeriodSummary): Pair<Double, Double>? {
        if (!a.hasCompleteDistanceCoverage || !b.hasCompleteDistanceCoverage) return null
        val weeklyA = a.distanceKmPerWeek ?: return null
        val weeklyB = b.distanceKmPerWeek ?: return null
        return weeklyA to weeklyB
    }

    private fun weeklyVolumeSummaryRow(comparison: PeriodComparison): SummaryRowUi? {
        weeklyVolumePair(comparison.a, comparison.b) ?: return null
        val b = comparison.b
        return SummaryRowUi(
            label = "Volume por semana",
            aValue = PeriodComparisonNumberFormat.formatKm(comparison.a.distanceKmPerWeek),
            bValue = PeriodComparisonNumberFormat.formatKm(b.distanceKmPerWeek),
            delta = comparison.distanceKmPerWeek.absolute?.let(PeriodComparisonNumberFormat::kmPerWeekDelta),
            bSuffix = if (b.isPartial) "até dia ${b.coveredUntil.dayOfMonth}" else null,
        )
    }

    private fun heartRateSummaryRow(comparison: PeriodComparison, monthA: YearMonth, monthB: YearMonth): SummaryRowUi {
        val a = comparison.a
        val b = comparison.b
        val coverage = SamplePair(
            a = SampleCounts(a.heartRate.runs, a.volume.runs),
            b = SampleCounts(b.heartRate.runs, b.volume.runs),
        )
        return SummaryRowUi(
            label = "FC média",
            aValue = PeriodComparisonNumberFormat.formatBpm(a.heartRate.averageBpm),
            bValue = PeriodComparisonNumberFormat.formatBpm(b.heartRate.averageBpm),
            delta = comparison.averageHeartRate.absolute?.let(PeriodComparisonNumberFormat::bpmDelta),
            note = coverage.summaryNote("Com FC", monthA, monthB),
        )
    }

    private fun paceSummaryRow(
        comparison: PeriodComparison,
        modality: ComparisonModality,
        monthA: YearMonth,
        monthB: YearMonth,
    ): SummaryRowUi? {
        val comparable = when (modality) {
            ComparisonModality.OUTDOOR -> comparison.outdoorPaceComparable
            ComparisonModality.TREADMILL -> comparison.treadmillPaceComparable
        }
        if (!comparable) return null
        val a = comparison.a.modality(modality)
        val b = comparison.b.modality(modality)
        val coverage = SamplePair(
            a = SampleCounts(a.paceRuns, a.runs),
            b = SampleCounts(b.paceRuns, b.runs),
        )
        return SummaryRowUi(
            label = "Ritmo · ${modality.title}",
            aValue = PeriodComparisonNumberFormat.formatPace(a.averagePace),
            bValue = PeriodComparisonNumberFormat.formatPace(b.averagePace),
            delta = comparison.paceDelta(modality).absolute?.let(PeriodComparisonNumberFormat::paceDelta),
            note = coverage.summaryNote("Com ritmo", monthA, monthB),
        )
    }

    private fun efficiencySummaryRow(
        comparison: PeriodComparison,
        modality: ComparisonModality,
        monthA: YearMonth,
        monthB: YearMonth,
    ): SummaryRowUi? {
        val comparable = when (modality) {
            ComparisonModality.OUTDOOR -> comparison.outdoorEfficiencyComparable
            ComparisonModality.TREADMILL -> comparison.treadmillEfficiencyComparable
        }
        if (!comparable) return null
        val a = comparison.a.modality(modality)
        val b = comparison.b.modality(modality)
        val coverage = SamplePair(
            a = SampleCounts(a.efficiencyRuns, a.runs),
            b = SampleCounts(b.efficiencyRuns, b.runs),
        )
        return SummaryRowUi(
            label = "Economia · ${modality.title}",
            aValue = PeriodComparisonNumberFormat.formatEfficiency(a.efficiencyMetersPerBeat),
            bValue = PeriodComparisonNumberFormat.formatEfficiency(b.efficiencyMetersPerBeat),
            delta = comparison.efficiencyDelta(modality).absolute?.let(PeriodComparisonNumberFormat::efficiencyDelta),
            note = coverage.summaryNote("Com pace e FC", monthA, monthB),
        )
    }

    private fun SamplePair.summaryNote(prefix: String, monthA: YearMonth, monthB: YearMonth): String? {
        if (bothComplete) return null
        val withYear = includeYear(monthA, monthB)
        return "$prefix: ${shortMonth(monthA, withYear)} ${a.count}/${a.total} · " +
            "${shortMonth(monthB, withYear)} ${b.count}/${b.total}"
    }

    private val SampleCounts.isComplete: Boolean
        get() = total > 0 && count == total

    private val SamplePair.bothComplete: Boolean
        get() = a.isComplete && b.isComplete

    private fun PeriodComparison.paceDelta(modality: ComparisonModality): MetricDelta = when (modality) {
        ComparisonModality.OUTDOOR -> outdoorAveragePaceSecPerKm
        ComparisonModality.TREADMILL -> treadmillAveragePaceSecPerKm
    }

    private fun PeriodComparison.efficiencyDelta(modality: ComparisonModality): MetricDelta = when (modality) {
        ComparisonModality.OUTDOOR -> outdoorEfficiency
        ComparisonModality.TREADMILL -> treadmillEfficiency
    }

    private fun modalityPhrase(comparison: PeriodComparison, modality: ComparisonModality): String? {
        val a = comparison.a.modality(modality)
        val b = comparison.b.modality(modality)
        val paceComparable = when (modality) {
            ComparisonModality.OUTDOOR -> comparison.outdoorPaceComparable
            ComparisonModality.TREADMILL -> comparison.treadmillPaceComparable
        }
        val efficiencyComparable = when (modality) {
            ComparisonModality.OUTDOOR -> comparison.outdoorEfficiencyComparable
            ComparisonModality.TREADMILL -> comparison.treadmillEfficiencyComparable
        }
        if (!paceComparable && !efficiencyComparable) return null
        val parts = buildList {
            if (paceComparable) {
                add(
                    "ritmo ${PeriodComparisonNumberFormat.formatPace(a.averagePace)} → " +
                        PeriodComparisonNumberFormat.formatPace(b.averagePace),
                )
            }
            if (efficiencyComparable) {
                add(
                    "economia ${PeriodComparisonNumberFormat.formatEfficiency(a.efficiencyMetersPerBeat)} → " +
                        PeriodComparisonNumberFormat.formatEfficiency(b.efficiencyMetersPerBeat),
                )
            }
        }
        val coverageRuns = if (efficiencyComparable) a.efficiencyRuns to b.efficiencyRuns else a.paceRuns to b.paceRuns
        val noun = if (efficiencyComparable) "com pace e FC" else "com ritmo"
        return "${modality.title}: ${parts.joinToString(" e ")} " +
            "(${coverageRuns.first} de ${a.runs} e ${coverageRuns.second} de ${b.runs} corridas $noun)."
    }

    private fun partialSentence(prefix: String, summary: PeriodSummary): String {
        val covered = summary.coveredUntil
        val day = covered.dayOfMonth.toString().padStart(2, '0')
        val month = covered.monthValue.toString().padStart(2, '0')
        return if (summary.isWeeklyRateReliable) {
            "$prefix: entram só os dias até $day/$month; os volumes por semana normalizam pelos dias decorridos."
        } else {
            "$prefix: entram só os dias até $day/$month; por ser uma janela curta, a taxa por semana não é exibida."
        }
    }

    private fun capitalize(text: String): String =
        text.replaceFirstChar { if (it.isLowerCase()) it.titlecase(PT_BR) else it.toString() }

    private fun PeriodSummary.modality(modality: ComparisonModality): ModalitySummary = when (modality) {
        ComparisonModality.OUTDOOR -> outdoor
        ComparisonModality.TREADMILL -> treadmill
    }
}
