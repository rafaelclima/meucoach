package com.meucoach.app.ui.trends

import com.meucoach.core.domain.trends.MetricDelta
import com.meucoach.core.domain.trends.ModalitySummary
import com.meucoach.core.domain.trends.PeriodComparison
import com.meucoach.core.domain.trends.PeriodSummary
import com.meucoach.core.model.Pace
import java.time.YearMonth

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

private data class SampleValues(val aValue: String, val bValue: String, val delta: FormattedDelta?)

private data class RowSpec(
    val label: String,
    val aValue: String,
    val bValue: String,
    val delta: FormattedDelta?,
    val footnote: String?,
)

/**
 * Rows and metric copy for the descriptive period comparison. The domain owns
 * every aggregate and delta; this object only turns them into pt-BR strings,
 * hides deltas below the three-run sample floor already used by intensity
 * confidence, and never adds a verdict. Number format lives in
 * [PeriodComparisonNumberFormat]; notes and month labels in [PeriodComparisonNotes].
 */
internal object PeriodComparisonFormat {
    fun monthLabel(month: YearMonth): String = PeriodComparisonNotes.monthLabel(month)

    fun monthName(month: YearMonth, includeYear: Boolean = false): String =
        PeriodComparisonNotes.monthName(month, includeYear)

    fun includeYear(monthA: YearMonth, monthB: YearMonth): Boolean = PeriodComparisonNotes.includeYear(monthA, monthB)

    fun shortMonth(month: YearMonth, includeYear: Boolean = false): String =
        PeriodComparisonNotes.shortMonth(month, includeYear)

    fun periodStatus(summary: PeriodSummary): String = PeriodComparisonNotes.periodStatus(summary)

    fun partialNote(comparison: PeriodComparison, monthA: YearMonth, monthB: YearMonth): String? =
        PeriodComparisonNotes.partialNote(comparison, monthA, monthB)

    fun summaryLines(comparison: PeriodComparison, monthA: YearMonth, monthB: YearMonth): List<String> =
        PeriodComparisonNotes.summaryLines(comparison, monthA, monthB)

    fun unknownModalityNote(comparison: PeriodComparison, monthA: YearMonth, monthB: YearMonth): String? =
        PeriodComparisonNotes.unknownModalityNote(comparison, monthA, monthB)

    fun volumeRows(comparison: PeriodComparison, monthA: YearMonth, monthB: YearMonth): List<MetricRowUi> {
        val a = comparison.a
        val b = comparison.b
        val months = MonthPair(monthA, monthB)
        val isPartial = a.isPartial || b.isPartial
        val distanceCoverageNote = PeriodComparisonNotes.distanceCoverageNote(comparison, monthA, monthB)
        val distanceTotalDelta = if (!isPartial && distanceCoverageNote == null) {
            comparison.distanceKm.absolute?.let(PeriodComparisonNumberFormat::kmDelta)
        } else {
            null
        }
        val durationTotalDelta = if (isPartial) {
            null
        } else {
            comparison.durationMin.absolute?.let(PeriodComparisonNumberFormat::durationDelta)
        }
        return listOf(
            row(
                RowSpec(
                    label = "Distância total",
                    aValue = formatKm(a.volume.distanceKm),
                    bValue = formatKm(b.volume.distanceKm),
                    delta = distanceTotalDelta,
                    footnote = distanceCoverageNote
                        ?: PeriodComparisonNotes.totalsFootnote(
                            delta = comparison.distanceKm,
                            monthA = monthA,
                            monthB = monthB,
                            isPartial = isPartial,
                            partialNote = PeriodComparisonNotes.DISTANCE_PARTIAL_TOTAL_NOTE,
                        ),
                ),
                months,
            ),
            row(
                RowSpec(
                    label = "Tempo total",
                    aValue = formatDuration(a.volume.totalDurationSec),
                    bValue = formatDuration(b.volume.totalDurationSec),
                    delta = durationTotalDelta,
                    footnote = PeriodComparisonNotes.totalsFootnote(
                        delta = comparison.durationMin,
                        monthA = monthA,
                        monthB = monthB,
                        isPartial = isPartial,
                        partialNote = PeriodComparisonNotes.DURATION_PARTIAL_TOTAL_NOTE,
                    ),
                ),
                months,
            ),
            row(
                RowSpec(
                    label = "Corridas",
                    aValue = a.volume.runs.toString(),
                    bValue = b.volume.runs.toString(),
                    delta = comparison.runs.absolute?.let(PeriodComparisonNumberFormat::runsDelta),
                    footnote = PeriodComparisonNotes.missingSideNote(comparison.runs, monthA, monthB),
                ),
                months,
            ),
            row(
                RowSpec(
                    label = "Dias ativos",
                    aValue = a.volume.activeDays.toString(),
                    bValue = b.volume.activeDays.toString(),
                    delta = comparison.activeDays.absolute?.let(PeriodComparisonNumberFormat::daysDelta),
                    footnote = PeriodComparisonNotes.missingSideNote(comparison.activeDays, monthA, monthB),
                ),
                months,
            ),
            row(
                // The label already states "por semana"; values stay in km and the delta names the weekly unit.
                RowSpec(
                    label = "Distância por semana",
                    aValue = formatKm(a.distanceKmPerWeek),
                    bValue = formatKm(b.distanceKmPerWeek),
                    delta = if (distanceCoverageNote == null) {
                        comparison.distanceKmPerWeek.absolute?.let(PeriodComparisonNumberFormat::kmPerWeekDelta)
                    } else {
                        null
                    },
                    footnote = distanceCoverageNote
                        ?: PeriodComparisonNotes.weeklyShortWindowNote(comparison, monthA, monthB)
                        ?: PeriodComparisonNotes.missingSideNote(comparison.distanceKmPerWeek, monthA, monthB),
                ),
                months,
            ),
            row(
                RowSpec(
                    label = "Maior corrida",
                    aValue = formatKm(a.volume.longestDistanceKm),
                    bValue = formatKm(b.volume.longestDistanceKm),
                    delta = if (distanceCoverageNote == null) {
                        comparison.longestDistanceKm.absolute?.let(PeriodComparisonNumberFormat::kmDelta)
                    } else {
                        null
                    },
                    footnote = distanceCoverageNote
                        ?: PeriodComparisonNotes.missingSideNote(comparison.longestDistanceKm, monthA, monthB),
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
            append(
                PeriodComparisonNotes.coverageNote(
                    kind = "FC",
                    singular = "corrida",
                    plural = "corridas",
                    samples = samples,
                    monthA = monthA,
                    monthB = monthB,
                ),
            )
            PeriodComparisonNotes.sampleNote(samples.a.count, samples.b.count, delta.absolute != null)?.let {
                append(" ")
                append(it)
            }
        }
        return row(
            RowSpec(
                label = "FC média",
                aValue = formatBpm(a.heartRate.averageBpm),
                bValue = formatBpm(b.heartRate.averageBpm),
                delta = if (comparable) delta.absolute?.let(PeriodComparisonNumberFormat::bpmDelta) else null,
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
                    delta = paceDelta.absolute?.let(PeriodComparisonNumberFormat::paceDelta),
                ),
                samples = runs,
                monthA = monthA,
                monthB = monthB,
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
                    delta = efficiencyDelta.absolute?.let(PeriodComparisonNumberFormat::efficiencyDelta),
                ),
                samples = efficiencyRuns,
                monthA = monthA,
                monthB = monthB,
                comparable = when (modality) {
                    ComparisonModality.OUTDOOR -> comparison.outdoorEfficiencyComparable
                    ComparisonModality.TREADMILL -> comparison.treadmillEfficiencyComparable
                },
            ),
        )
    }

    fun formatKm(value: Double?): String = PeriodComparisonNumberFormat.formatKm(value)

    fun formatBpm(value: Int?): String = PeriodComparisonNumberFormat.formatBpm(value)

    fun formatPace(value: Pace?): String = PeriodComparisonNumberFormat.formatPace(value)

    fun formatEfficiency(value: Double?): String = PeriodComparisonNumberFormat.formatEfficiency(value)

    fun formatDuration(seconds: Int?): String = PeriodComparisonNumberFormat.formatDuration(seconds)

    fun signedKm(delta: Double): String = PeriodComparisonNumberFormat.signedKm(delta)

    fun signedKmPerWeek(delta: Double): String = PeriodComparisonNumberFormat.signedKmPerWeek(delta)

    fun signedBpm(delta: Double): String = PeriodComparisonNumberFormat.signedBpm(delta)

    fun signedEfficiency(delta: Double): String = PeriodComparisonNumberFormat.signedEfficiency(delta)

    fun signedPaceDelta(delta: Double): String = PeriodComparisonNumberFormat.signedPaceDelta(delta)

    fun signedDurationMinutes(delta: Double): String = PeriodComparisonNumberFormat.signedDurationMinutes(delta)

    fun signedPercent(delta: Double): String = PeriodComparisonNumberFormat.signedPercent(delta)

    fun signedPercentPerWeek(delta: Double): String = PeriodComparisonNumberFormat.signedPercentPerWeek(delta)

    fun signedRuns(delta: Double): String = PeriodComparisonNumberFormat.signedRuns(delta)

    fun signedDays(delta: Double): String = PeriodComparisonNumberFormat.signedDays(delta)

    // Row data is already bundled (SampleValues/SamplePair/MonthPair at the
    // call sites); the remaining scalars are this row's own label/kind/flags.
    @Suppress("LongParameterList")
    private fun modalityRow(
        label: String,
        modality: ComparisonModality,
        kind: String,
        values: SampleValues,
        samples: SamplePair,
        monthA: YearMonth,
        monthB: YearMonth,
        comparable: Boolean,
    ): MetricRowUi {
        val footnote = buildString {
            append(
                PeriodComparisonNotes.coverageNote(
                    kind = kind,
                    singular = "corrida de ${modality.phrase}",
                    plural = "corridas de ${modality.phrase}",
                    samples = samples,
                    monthA = monthA,
                    monthB = monthB,
                ),
            )
            PeriodComparisonNotes.sampleNote(samples.a.count, samples.b.count, values.delta != null)?.let {
                append(" ")
                append(it)
            }
        }
        return row(
            RowSpec(
                label = label,
                aValue = values.aValue,
                bValue = values.bValue,
                delta = if (comparable) values.delta else null,
                footnote = footnote.ifBlank { null },
            ),
            MonthPair(monthA, monthB),
        )
    }

    private fun row(spec: RowSpec, months: MonthPair): MetricRowUi {
        val delta = spec.delta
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
            if (delta != null) {
                append("Diferença: ${delta.text}.")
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
            delta = delta?.text,
            footnote = spec.footnote,
            direction = delta?.direction ?: TrendDirection.FLAT,
            description = description,
        )
    }

    private fun String.readable(): String = replace("—", "sem dado")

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
