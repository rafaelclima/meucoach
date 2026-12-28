package com.meucoach.app.ui.trends

import com.meucoach.core.domain.trends.MetricDelta
import com.meucoach.core.domain.trends.ModalitySummary
import com.meucoach.core.domain.trends.PeriodComparison
import com.meucoach.core.domain.trends.PeriodComparisonCalculator
import com.meucoach.core.domain.trends.PeriodSummary
import com.meucoach.core.model.Pace
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

internal enum class TrendDirection { UP, DOWN, FLAT }

internal enum class ComparisonModality(val title: String, val phrase: String) {
    OUTDOOR("Rua", "rua"),
    TREADMILL("Esteira", "esteira"),
}

internal data class MetricRowUi(
    val label: String,
    val aValue: String,
    val bValue: String,
    val delta: String?,
    val footnote: String?,
    val direction: TrendDirection,
    val description: String,
)

private data class MonthPair(val a: YearMonth, val b: YearMonth)

private data class SampleCounts(val count: Int, val total: Int)

private data class SamplePair(val a: SampleCounts, val b: SampleCounts)

private data class NounForms(val singular: String, val plural: String)

private data class SampleValues(val aValue: String, val bValue: String, val delta: MetricDelta, val deltaText: String?)

private data class RowSpec(
    val label: String,
    val aValue: String,
    val bValue: String,
    val delta: MetricDelta,
    val deltaText: String?,
    val footnote: String?,
)

/**
 * Copy and number formatting for the descriptive period comparison. The
 * domain owns every aggregate and delta; this object only turns them into
 * pt-BR strings, hides deltas below the three-run sample floor already used
 * by intensity confidence, and never adds a verdict.
 */
internal object PeriodComparisonFormat {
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
                    "Volume por semana: ${formatKm(weeklyVolume.first)} em ${monthName(monthA, withYear)} → " +
                        "${formatKm(weeklyVolume.second)} em ${monthName(monthB, withYear)}$suffix.",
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

    fun volumeRows(comparison: PeriodComparison, monthA: YearMonth, monthB: YearMonth): List<MetricRowUi> {
        val a = comparison.a
        val b = comparison.b
        val months = MonthPair(monthA, monthB)
        val isPartial = a.isPartial || b.isPartial
        val distanceCoverageNote = distanceCoverageNote(comparison, monthA, monthB)
        return listOf(
            row(
                RowSpec(
                    label = "Distância total",
                    aValue = formatKm(a.volume.distanceKm),
                    bValue = formatKm(b.volume.distanceKm),
                    delta = comparison.distanceKm,
                    deltaText = if (distanceCoverageNote == null) {
                        comparison.distanceKm.absolute?.let(::signedKm)
                    } else {
                        null
                    },
                    footnote = distanceCoverageNote ?: volumeFootnote(comparison.distanceKm, monthA, monthB, isPartial),
                ),
                months,
            ),
            row(
                RowSpec(
                    label = "Tempo total",
                    aValue = formatDuration(a.volume.totalDurationSec),
                    bValue = formatDuration(b.volume.totalDurationSec),
                    delta = comparison.durationMin,
                    deltaText = comparison.durationMin.absolute?.let(::signedDurationMinutes),
                    footnote = volumeFootnote(comparison.durationMin, monthA, monthB, isPartial),
                ),
                months,
            ),
            row(
                RowSpec(
                    label = "Corridas",
                    aValue = a.volume.runs.toString(),
                    bValue = b.volume.runs.toString(),
                    delta = comparison.runs,
                    deltaText = comparison.runs.absolute?.let { signedRuns(it) },
                    footnote = missingSideNote(comparison.runs, monthA, monthB),
                ),
                months,
            ),
            row(
                RowSpec(
                    label = "Dias ativos",
                    aValue = a.volume.activeDays.toString(),
                    bValue = b.volume.activeDays.toString(),
                    delta = comparison.activeDays,
                    deltaText = comparison.activeDays.absolute?.let { signedDays(it) },
                    footnote = missingSideNote(comparison.activeDays, monthA, monthB),
                ),
                months,
            ),
            row(
                RowSpec(
                    label = "Distância por semana",
                    aValue = formatKm(a.distanceKmPerWeek),
                    bValue = formatKm(b.distanceKmPerWeek),
                    delta = comparison.distanceKmPerWeek,
                    deltaText = if (distanceCoverageNote == null) {
                        comparison.distanceKmPerWeek.absolute?.let(::signedKm)
                    } else {
                        null
                    },
                    footnote = distanceCoverageNote
                        ?: weeklyShortWindowNote(comparison, monthA, monthB)
                        ?: missingSideNote(comparison.distanceKmPerWeek, monthA, monthB),
                ),
                months,
            ),
            row(
                RowSpec(
                    label = "Maior corrida",
                    aValue = formatKm(a.volume.longestDistanceKm),
                    bValue = formatKm(b.volume.longestDistanceKm),
                    delta = comparison.longestDistanceKm,
                    deltaText = if (distanceCoverageNote == null) {
                        comparison.longestDistanceKm.absolute?.let(::signedKm)
                    } else {
                        null
                    },
                    footnote = distanceCoverageNote ?: missingSideNote(comparison.longestDistanceKm, monthA, monthB),
                ),
                months,
            ),
        )
    }

    fun heartRateRow(comparison: PeriodComparison, monthA: YearMonth, monthB: YearMonth): MetricRowUi {
        val a = comparison.a
        val b = comparison.b
        val months = MonthPair(monthA, monthB)
        val delta = comparison.averageHeartRate
        val comparable = comparison.heartRateComparable
        val samples = SamplePair(
            a = SampleCounts(a.heartRate.runs, a.volume.runs),
            b = SampleCounts(b.heartRate.runs, b.volume.runs),
        )
        val footnote = buildString {
            append(coverageNote("FC", NounForms("corrida", "corridas"), samples, months))
            sampleNote(samples.a.count, samples.b.count, delta.absolute != null)?.let {
                append(" ")
                append(it)
            }
        }
        return row(
            RowSpec(
                label = "FC média",
                aValue = formatBpm(a.heartRate.averageBpm),
                bValue = formatBpm(b.heartRate.averageBpm),
                delta = delta,
                deltaText = if (comparable) delta.absolute?.let(::signedBpm) else null,
                footnote = footnote.ifBlank { null },
            ),
            months,
        )
    }

    fun modalityRows(
        comparison: PeriodComparison,
        modality: ComparisonModality,
        monthA: YearMonth,
        monthB: YearMonth,
    ): List<MetricRowUi> {
        val a = comparison.a.modality(modality)
        val b = comparison.b.modality(modality)
        val paceDelta = comparison.paceDelta(modality)
        val efficiencyDelta = comparison.efficiencyDelta(modality)
        val months = MonthPair(monthA, monthB)
        val runs = SamplePair(
            a = SampleCounts(a.paceRuns, a.runs),
            b = SampleCounts(b.paceRuns, b.runs),
        )
        val efficiencyRuns = SamplePair(
            a = SampleCounts(a.efficiencyRuns, a.runs),
            b = SampleCounts(b.efficiencyRuns, b.runs),
        )
        return listOf(
            modalityRow(
                label = "Ritmo médio",
                modality = modality,
                kind = "ritmo",
                values = SampleValues(
                    aValue = formatPace(a.averagePace),
                    bValue = formatPace(b.averagePace),
                    delta = paceDelta,
                    deltaText = paceDelta.absolute?.let(::signedPaceDelta),
                ),
                samples = runs,
                months = months,
                comparable = when (modality) {
                    ComparisonModality.OUTDOOR -> comparison.outdoorPaceComparable
                    ComparisonModality.TREADMILL -> comparison.treadmillPaceComparable
                },
            ),
            modalityRow(
                label = "Economia",
                modality = modality,
                kind = "pace e FC",
                values = SampleValues(
                    aValue = formatEfficiency(a.efficiencyMetersPerBeat),
                    bValue = formatEfficiency(b.efficiencyMetersPerBeat),
                    delta = efficiencyDelta,
                    deltaText = efficiencyDelta.absolute?.let(::signedEfficiency),
                ),
                samples = efficiencyRuns,
                months = months,
                comparable = when (modality) {
                    ComparisonModality.OUTDOOR -> comparison.outdoorEfficiencyComparable
                    ComparisonModality.TREADMILL -> comparison.treadmillEfficiencyComparable
                },
            ),
        )
    }

    fun formatKm(value: Double?): String = value?.let { String.format(PT_BR, "%.1f km", it) } ?: "—"

    fun formatBpm(value: Int?): String = value?.let { "$it bpm" } ?: "—"

    fun formatPace(value: Pace?): String = value?.let { "${it.format()} /km" } ?: "—"

    fun formatEfficiency(value: Double?): String = value?.let { String.format(PT_BR, "%.2f m/batimento", it) } ?: "—"

    fun formatDuration(seconds: Int?): String {
        if (seconds == null) return "—"
        val totalMinutes = maxOf(1, (seconds / 60.0).roundToInt())
        val hours = totalMinutes / 60
        val minutes = totalMinutes % 60
        return when {
            hours == 0 -> "$minutes min"
            minutes == 0 -> "${hours}h"
            else -> "${hours}h${minutes.toString().padStart(2, '0')}"
        }
    }

    fun signedKm(delta: Double): String = signed(delta, decimals = 1, suffix = " km")

    fun signedBpm(delta: Double): String = signed(delta, decimals = 0, suffix = " bpm")

    fun signedEfficiency(delta: Double): String = signed(delta, decimals = 2, suffix = " m/b")

    fun signedPaceDelta(delta: Double): String {
        val seconds = delta.roundToInt()
        val sign = when {
            seconds > 0 -> "+"
            seconds < 0 -> "−"
            else -> ""
        }
        return "$sign${abs(seconds)} s/km"
    }

    fun signedDurationMinutes(delta: Double): String {
        val totalMinutes = delta.roundToInt()
        if (totalMinutes == 0) return "0 min"
        val sign = if (totalMinutes > 0) "+" else "−"
        val minutes = abs(totalMinutes)
        val hours = minutes / 60
        val rest = minutes % 60
        val body = when {
            hours == 0 -> "$rest min"
            rest == 0 -> "${hours}h"
            else -> "${hours}h${rest.toString().padStart(2, '0')}"
        }
        return sign + body
    }

    fun signedPercent(delta: Double): String {
        val rounded = delta.roundToInt()
        val sign = when {
            rounded > 0 -> "+"
            rounded < 0 -> "−"
            else -> ""
        }
        return "$sign${abs(rounded)}%"
    }

    fun signedRuns(delta: Double): String {
        val runs = delta.roundToInt()
        val sign = when {
            runs > 0 -> "+"
            runs < 0 -> "−"
            else -> ""
        }
        val count = abs(runs)
        return if (count == 1) "${sign}1 corrida" else "$sign$count corridas"
    }

    fun signedDays(delta: Double): String {
        val days = delta.roundToInt()
        val sign = when {
            days > 0 -> "+"
            days < 0 -> "−"
            else -> ""
        }
        val count = abs(days)
        return if (count == 1) "${sign}1 dia" else "$sign$count dias"
    }

    private fun modalityRow(
        label: String,
        modality: ComparisonModality,
        kind: String,
        values: SampleValues,
        samples: SamplePair,
        months: MonthPair,
        comparable: Boolean,
    ): MetricRowUi {
        val footnote = buildString {
            append(
                coverageNote(
                    kind = kind,
                    nouns = NounForms(
                        singular = "corrida de ${modality.phrase}",
                        plural = "corridas de ${modality.phrase}",
                    ),
                    samples = samples,
                    months = months,
                ),
            )
            sampleNote(samples.a.count, samples.b.count, values.delta.absolute != null)?.let {
                append(" ")
                append(it)
            }
        }
        return row(
            RowSpec(
                label = label,
                aValue = values.aValue,
                bValue = values.bValue,
                delta = values.delta,
                deltaText = if (comparable) values.deltaText else null,
                footnote = footnote.ifBlank { null },
            ),
            months,
        )
    }

    private fun row(spec: RowSpec, months: MonthPair): MetricRowUi {
        // The arrow follows the displayed (rounded) delta, never the suppressed raw value.
        val direction = when {
            spec.deltaText == null -> TrendDirection.FLAT
            spec.deltaText.startsWith("+") -> TrendDirection.UP
            spec.deltaText.startsWith("−") -> TrendDirection.DOWN
            else -> TrendDirection.FLAT
        }
        val description = buildString {
            append(spec.label)
            append(". ")
            append(monthLabel(months.a))
            append(": ")
            append(spec.aValue.readable())
            append(". ")
            append(monthLabel(months.b))
            append(": ")
            append(spec.bValue.readable())
            append(". ")
            if (spec.deltaText != null) {
                append("Diferença: ${spec.deltaText}.")
            } else {
                append("Diferença não exibida.")
            }
            if (spec.footnote != null) {
                append(" ")
                append(spec.footnote)
            }
        }
        return MetricRowUi(
            label = spec.label,
            aValue = spec.aValue,
            bValue = spec.bValue,
            delta = spec.deltaText,
            footnote = spec.footnote,
            direction = direction,
            description = description,
        )
    }

    private fun volumeFootnote(
        delta: MetricDelta,
        monthA: YearMonth,
        monthB: YearMonth,
        isPartial: Boolean = false,
    ): String? {
        val missing = missingSideNote(delta, monthA, monthB)
        if (missing != null) return missing
        if (isPartial) return "Totais de janelas diferentes; a variação está na taxa por semana."
        val percent = delta.percent ?: return null
        return "Variação de ${signedPercent(percent)} sobre ${monthName(monthA, includeYear(monthA, monthB))}."
    }

    private fun distanceCoverageNote(comparison: PeriodComparison, monthA: YearMonth, monthB: YearMonth): String? {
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
        return "Distância registrada em ${side(monthA, a)} e ${side(monthB, b)} corridas; diferença não calculada."
    }

    private fun weeklyShortWindowNote(comparison: PeriodComparison, monthA: YearMonth, monthB: YearMonth): String? {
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

    private fun missingSideNote(delta: MetricDelta, monthA: YearMonth, monthB: YearMonth): String? {
        val withYear = includeYear(monthA, monthB)
        return when {
            delta.a == null && delta.b == null -> "Sem dado nos dois períodos."
            delta.a == null -> "${monthName(monthA, withYear)} sem dado; diferença não calculada."
            delta.b == null -> "${monthName(monthB, withYear)} sem dado; diferença não calculada."
            else -> null
        }
    }

    private fun coverageNote(kind: String, nouns: NounForms, samples: SamplePair, months: MonthPair): String {
        val a = samples.a
        val b = samples.b
        if (a.total == 0 && b.total == 0) {
            return "Sem ${nouns.plural} com $kind nos dois períodos."
        }
        val noun = if (a.total == 1 && b.total == 1) nouns.singular else nouns.plural
        val withYear = includeYear(months.a, months.b)
        fun side(month: YearMonth, sample: SampleCounts): String = if (sample.total == 0) {
            "${shortMonth(month, withYear)} sem ${nouns.plural}"
        } else {
            "${shortMonth(month, withYear)} ${sample.count} de ${sample.total}"
        }
        return "Cobertura de $kind — ${side(months.a, a)} · ${side(months.b, b)} $noun."
    }

    private fun sampleNote(aCount: Int, bCount: Int, hasDelta: Boolean): String? = when {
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
        val date = "${started.dayOfMonth.toString().padStart(2, '0')}/${started.monthValue.toString().padStart(2, '0')}"
        val weekly = if (summary.isWeeklyRateReliable) {
            "as taxas por semana consideram só os dias desde então"
        } else {
            "a taxa por semana não é exibida por a janela observável ser curta"
        }
        return "$month começou em $date (primeira corrida registrada); $weekly."
    }

    private fun dayMonthLabel(date: java.time.LocalDate): String =
        "${date.dayOfMonth} ${shortMonth(YearMonth.from(date)).lowercase(PT_BR)}"

    private fun weeklyVolumePair(a: PeriodSummary, b: PeriodSummary): Pair<Double, Double>? {
        if (!a.hasCompleteDistanceCoverage || !b.hasCompleteDistanceCoverage) return null
        val weeklyA = a.distanceKmPerWeek ?: return null
        val weeklyB = b.distanceKmPerWeek ?: return null
        return weeklyA to weeklyB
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
                add("ritmo ${formatPace(a.averagePace)} → ${formatPace(b.averagePace)}")
            }
            if (efficiencyComparable) {
                add(
                    "economia ${formatEfficiency(a.efficiencyMetersPerBeat)} → " +
                        "${formatEfficiency(b.efficiencyMetersPerBeat)}",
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

    private fun signed(value: Double, decimals: Int, suffix: String): String {
        val formattedAbs = String.format(PT_BR, "%.${decimals}f", abs(value))
        val rounded = formattedAbs.replace(',', '.').toDoubleOrNull() ?: 0.0
        val sign = when {
            value > 0.0 && rounded > 0.0 -> "+"
            value < 0.0 && rounded > 0.0 -> "−"
            else -> ""
        }
        return "$sign$formattedAbs$suffix"
    }

    private fun String.readable(): String = replace("—", "sem dado")

    private fun capitalize(text: String): String =
        text.replaceFirstChar { if (it.isLowerCase()) it.titlecase(PT_BR) else it.toString() }

    private fun PeriodSummary.modality(modality: ComparisonModality): ModalitySummary = when (modality) {
        ComparisonModality.OUTDOOR -> outdoor
        ComparisonModality.TREADMILL -> treadmill
    }

    private fun PeriodComparison.paceDelta(modality: ComparisonModality): MetricDelta = when (modality) {
        ComparisonModality.OUTDOOR -> outdoorAveragePaceSecPerKm
        ComparisonModality.TREADMILL -> treadmillAveragePaceSecPerKm
    }

    private fun PeriodComparison.efficiencyDelta(modality: ComparisonModality): MetricDelta = when (modality) {
        ComparisonModality.OUTDOOR -> outdoorEfficiency
        ComparisonModality.TREADMILL -> treadmillEfficiency
    }
}
