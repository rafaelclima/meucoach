package com.meucoach.app.ui.trends

import com.meucoach.core.domain.trends.MetricDelta
import com.meucoach.core.domain.trends.ModalitySummary
import com.meucoach.core.domain.trends.PeriodComparison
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

    private const val MIN_COMPARABLE_RUNS = 3

    fun monthLabel(month: YearMonth): String = capitalize(month.format(MONTH_YEAR))

    fun monthName(month: YearMonth): String = capitalize(month.format(MONTH_NAME))

    fun shortMonth(month: YearMonth, includeYear: Boolean = false): String {
        val label = month.format(MONTH_SHORT).removeSuffix(".").let(::capitalize)
        return if (includeYear) "$label/${String.format(Locale.US, "%02d", month.year % 100)}" else label
    }

    fun periodStatus(summary: PeriodSummary): String {
        val covered = summary.coveredUntil
        return if (summary.isPartial) {
            "em andamento · até ${covered.dayOfMonth} ${shortMonth(YearMonth.from(covered)).lowercase(PT_BR)}"
        } else {
            "mês fechado · ${summary.elapsedDays} dias"
        }
    }

    fun partialNote(comparison: PeriodComparison, monthA: YearMonth, monthB: YearMonth): String? {
        val notes = buildList {
            if (comparison.a.isPartial) {
                add(partialSentence("${monthName(monthA)} está em andamento", comparison.a))
            }
            if (comparison.b.isPartial && (monthB != monthA || !comparison.a.isPartial)) {
                add(partialSentence("${monthName(monthB)} está em andamento", comparison.b))
            }
        }
        return notes.takeIf { it.isNotEmpty() }?.joinToString(" ")
    }

    fun unknownModalityNote(comparison: PeriodComparison, monthA: YearMonth, monthB: YearMonth): String? {
        val unknownA = comparison.a.unknownModalityRuns
        val unknownB = comparison.b.unknownModalityRuns
        if (unknownA == 0 && unknownB == 0) return null
        return "Corridas sem modalidade declarada ficam fora de rua e esteira " +
            "(${shortMonth(monthA)}: $unknownA · ${shortMonth(monthB)}: $unknownB)."
    }

    fun volumeRows(comparison: PeriodComparison, monthA: YearMonth, monthB: YearMonth): List<MetricRowUi> {
        val a = comparison.a
        val b = comparison.b
        val months = MonthPair(monthA, monthB)
        return listOf(
            row(
                RowSpec(
                    label = "Distância total",
                    aValue = formatKm(a.volume.distanceKm),
                    bValue = formatKm(b.volume.distanceKm),
                    delta = comparison.distanceKm,
                    deltaText = comparison.distanceKm.absolute?.let(::signedKm),
                    footnote = volumeFootnote(comparison.distanceKm, monthA, monthB),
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
                    footnote = volumeFootnote(comparison.durationMin, monthA, monthB),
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
                    deltaText = comparison.distanceKmPerWeek.absolute?.let(::signedKm),
                    footnote = missingSideNote(comparison.distanceKmPerWeek, monthA, monthB),
                ),
                months,
            ),
            row(
                RowSpec(
                    label = "Maior corrida",
                    aValue = formatKm(a.volume.longestDistanceKm),
                    bValue = formatKm(b.volume.longestDistanceKm),
                    delta = comparison.longestDistanceKm,
                    deltaText = comparison.longestDistanceKm.absolute?.let(::signedKm),
                    footnote = missingSideNote(comparison.longestDistanceKm, monthA, monthB),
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
        val comparable = delta.absolute != null &&
            a.heartRate.runs >= MIN_COMPARABLE_RUNS &&
            b.heartRate.runs >= MIN_COMPARABLE_RUNS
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
    ): MetricRowUi {
        val comparable = values.delta.absolute != null &&
            samples.a.count >= MIN_COMPARABLE_RUNS &&
            samples.b.count >= MIN_COMPARABLE_RUNS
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
        val absolute = spec.delta.absolute
        val direction = when {
            absolute == null || absolute == 0.0 -> TrendDirection.FLAT
            absolute > 0.0 -> TrendDirection.UP
            else -> TrendDirection.DOWN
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

    private fun volumeFootnote(delta: MetricDelta, monthA: YearMonth, monthB: YearMonth): String? {
        val missing = missingSideNote(delta, monthA, monthB)
        if (missing != null) return missing
        val percent = delta.percent ?: return null
        return "Variação de ${signedPercent(percent)} sobre ${monthName(monthA)}."
    }

    private fun missingSideNote(delta: MetricDelta, monthA: YearMonth, monthB: YearMonth): String? = when {
        delta.a == null && delta.b == null -> "Sem dado nos dois períodos."
        delta.a == null -> "${monthName(monthA)} sem dado; diferença não calculada."
        delta.b == null -> "${monthName(monthB)} sem dado; diferença não calculada."
        else -> null
    }

    private fun coverageNote(kind: String, nouns: NounForms, samples: SamplePair, months: MonthPair): String {
        val a = samples.a
        val b = samples.b
        if (a.total == 0 && b.total == 0) {
            return "Sem ${nouns.plural} com $kind nos dois períodos."
        }
        val noun = if (a.total == 1 && b.total == 1) nouns.singular else nouns.plural
        fun side(month: YearMonth, sample: SampleCounts): String = if (sample.total == 0) {
            "${shortMonth(month)} sem ${nouns.plural}"
        } else {
            "${shortMonth(month)} ${sample.count} de ${sample.total}"
        }
        return "Cobertura de $kind — ${side(months.a, a)} · ${side(months.b, b)} $noun."
    }

    private fun sampleNote(aCount: Int, bCount: Int, hasDelta: Boolean): String? = when {
        aCount == 0 && bCount == 0 -> null

        aCount == 0 || bCount == 0 -> "Sem os dois lados para comparar."

        !hasDelta -> "Diferença não calculada."

        aCount < MIN_COMPARABLE_RUNS || bCount < MIN_COMPARABLE_RUNS ->
            "Amostra pequena (menos de $MIN_COMPARABLE_RUNS corridas em um período): diferença não exibida."

        else -> null
    }

    private fun partialSentence(prefix: String, summary: PeriodSummary): String {
        val covered = summary.coveredUntil
        val day = covered.dayOfMonth.toString().padStart(2, '0')
        val month = covered.monthValue.toString().padStart(2, '0')
        return "$prefix: entram só os dias até $day/$month; os volumes por semana normalizam pelos dias decorridos."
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
