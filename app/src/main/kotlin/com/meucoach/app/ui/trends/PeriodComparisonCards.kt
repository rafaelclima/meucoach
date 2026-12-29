package com.meucoach.app.ui.trends

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.TrendingDown
import androidx.compose.material.icons.automirrored.outlined.TrendingFlat
import androidx.compose.material.icons.automirrored.outlined.TrendingUp
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.meucoach.core.designsystem.component.McCard
import com.meucoach.core.designsystem.component.McCompactPill
import com.meucoach.core.designsystem.component.McDivider
import com.meucoach.core.designsystem.theme.McCardShape
import com.meucoach.core.designsystem.theme.McColors
import com.meucoach.core.designsystem.theme.McTextStyles
import com.meucoach.core.designsystem.theme.McTheme
import com.meucoach.core.domain.trends.ModalitySummary
import com.meucoach.core.domain.trends.PeriodComparison
import com.meucoach.core.domain.trends.PeriodSummary
import java.time.YearMonth
import java.util.Locale

private val COMPARISON_PT_BR = Locale.forLanguageTag("pt-BR")

/**
 * Hero of the comparison: the current distance value with a neutral delta.
 * No colour says that more volume is good; the delta is data, not a verdict.
 */
@Composable
internal fun ComparisonHeroCard(
    comparison: PeriodComparison,
    monthA: YearMonth,
    monthB: YearMonth,
    modifier: Modifier = Modifier,
) {
    val colors = McTheme.colors
    val distance = comparison.distanceKm
    val aKm = comparison.a.volume.distanceKm
    val bKm = comparison.b.volume.distanceKm
    val largeText = LocalDensity.current.fontScale >= 1.5f
    val samePeriod = monthA == monthB
    val includeYear = PeriodComparisonFormat.includeYear(monthA, monthB)
    val isPartial = comparison.a.isPartial || comparison.b.isPartial
    val weeklyReliable = comparison.a.isWeeklyRateReliable && comparison.b.isWeeklyRateReliable
    val completeCoverage = comparison.a.hasCompleteDistanceCoverage && comparison.b.hasCompleteDistanceCoverage
    val weekly = comparison.distanceKmPerWeek
    val weeklyAbsolute = weekly.absolute
    val caption = when {
        samePeriod -> "Sem outro mês de corridas para comparar por enquanto."

        aKm != null && bKm != null && !completeCoverage ->
            "${PeriodComparisonFormat.monthName(monthA, includeYear)}: " +
                "${PeriodComparisonFormat.formatKm(aKm)} · " +
                "distância incompleta em um dos períodos; diferença não calculada."

        aKm != null && bKm != null && isPartial && weeklyReliable && weeklyAbsolute != null ->
            "${PeriodComparisonFormat.monthName(monthA, includeYear)}: " +
                "${PeriodComparisonFormat.formatKm(aKm)} · " +
                "${PeriodComparisonFormat.monthName(monthB, includeYear)} até dia " +
                "${comparison.b.coveredUntil.dayOfMonth}: " +
                "${PeriodComparisonFormat.formatKm(bKm)} · diferença de " +
                "${PeriodComparisonFormat.signedKmPerWeek(weeklyAbsolute)}."

        aKm != null && bKm != null && isPartial ->
            "${PeriodComparisonFormat.monthName(monthA, includeYear)}: " +
                "${PeriodComparisonFormat.formatKm(aKm)} · " +
                "${PeriodComparisonFormat.monthName(monthB, includeYear)} até dia " +
                "${comparison.b.coveredUntil.dayOfMonth}: " +
                "${PeriodComparisonFormat.formatKm(bKm)} · taxa por semana ainda não exibida."

        aKm != null && bKm != null -> "${PeriodComparisonFormat.monthName(monthA, includeYear)}: " +
            "${PeriodComparisonFormat.formatKm(aKm)} · diferença de " +
            PeriodComparisonFormat.signedKm(distance.absolute ?: 0.0)

        aKm == null && bKm != null ->
            "Sem distância registrada em " +
                "${PeriodComparisonFormat.monthName(monthA, includeYear)} para comparar."

        aKm != null && bKm == null ->
            "Sem distância registrada em " +
                "${PeriodComparisonFormat.monthName(monthB, includeYear)}."

        else -> "Sem distância registrada nos dois períodos."
    }
    val header = if (comparison.b.isPartial) "DISTÂNCIA ATÉ HOJE" else "DISTÂNCIA NO PERÍODO"
    // A partial window never gets a raw-total percent: only the weekly rate compares.
    val rawPercent = distance.percent
    val heroDelta = when {
        samePeriod || aKm == null || bKm == null || !completeCoverage -> null

        isPartial && weeklyReliable ->
            weekly.percent?.let(PeriodComparisonNumberFormat::percentPerWeekDelta)
                ?: weeklyAbsolute?.let(PeriodComparisonNumberFormat::kmPerWeekDelta)

        isPartial -> null

        rawPercent != null -> PeriodComparisonNumberFormat.percentDelta(rawPercent)

        else -> distance.absolute?.let(PeriodComparisonNumberFormat::kmDelta)
    }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(McCardShape)
            .background(Brush.linearGradient(listOf(colors.surfaceElevated, colors.surface)))
            .drawBehind {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(colors.accent.copy(alpha = 0.16f), Color.Transparent),
                        center = Offset(size.width * 0.92f, size.height * 0.05f),
                        radius = size.width * 0.72f,
                    ),
                    radius = size.width * 0.72f,
                    center = Offset(size.width * 0.92f, size.height * 0.05f),
                )
            }
            .border(1.dp, colors.borderSubtle, McCardShape)
            .padding(20.dp)
            .testTag("compare-hero"),
    ) {
        Column {
            if (largeText) {
                Text(
                    text = header,
                    style = McTextStyles.overline,
                    color = colors.textTertiary,
                )
                if (heroDelta != null) {
                    Spacer(modifier = Modifier.height(4.dp))
                    HeroDeltaPill(heroDelta, monthA, monthB, includeYear)
                }
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = header,
                        style = McTextStyles.overline,
                        color = colors.textTertiary,
                        modifier = Modifier.weight(1f),
                    )
                    if (heroDelta != null) {
                        HeroDeltaPill(heroDelta, monthA, monthB, includeYear)
                    }
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = PeriodComparisonFormat.formatKm(bKm),
                style = if (largeText) MaterialTheme.typography.headlineLarge else McTextStyles.metricHero,
                color = colors.textPrimary,
                modifier = Modifier.testTag("compare-hero-value"),
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = caption,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary,
                modifier = Modifier.testTag("compare-hero-caption"),
            )
        }
    }
}

@Composable
private fun HeroDeltaPill(delta: FormattedDelta, monthA: YearMonth, monthB: YearMonth, includeYear: Boolean) {
    DeltaPill(
        text = delta.text,
        direction = delta.direction,
        description = "${PeriodComparisonFormat.monthName(monthB, includeYear)} contra " +
            "${PeriodComparisonFormat.monthName(monthA, includeYear)}: ${delta.text}.",
    )
}

@Composable
internal fun DeltaPill(
    text: String,
    direction: TrendDirection,
    description: String,
    modifier: Modifier = Modifier,
    nested: Boolean = false,
) {
    val colors = McTheme.colors
    val icon = when (direction) {
        TrendDirection.UP -> Icons.AutoMirrored.Outlined.TrendingUp
        TrendDirection.DOWN -> Icons.AutoMirrored.Outlined.TrendingDown
        TrendDirection.FLAT -> Icons.AutoMirrored.Outlined.TrendingFlat
    }
    McCompactPill(
        text = text,
        modifier = modifier,
        containerColor = if (nested) colors.surface else colors.surfaceInset,
        contentColor = colors.textSecondary,
        contentDescription = description,
        leadingIcon = icon,
        textStyle = McTextStyles.caption.copy(fontFeatureSettings = "tnum"),
    )
}

/** Deterministic one-glance summary; only comparable metrics render as structured rows. */
@Composable
internal fun ComparisonSummaryCard(
    comparison: PeriodComparison,
    monthA: YearMonth,
    monthB: YearMonth,
    modifier: Modifier = Modifier,
) {
    val colors = McTheme.colors
    val rows = PeriodComparisonFormat.summaryRows(comparison, monthA, monthB)
    val includeYear = PeriodComparisonFormat.includeYear(monthA, monthB)
    McCard(modifier = modifier.testTag("compare-summary-card")) {
        Text(
            text = "RESUMO",
            style = McTextStyles.overline,
            color = colors.textTertiary,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "O que mudou",
            style = MaterialTheme.typography.titleMedium,
            color = colors.textPrimary,
        )
        Spacer(modifier = Modifier.height(8.dp))
        if (rows.isEmpty()) {
            Text(
                text = "Sem métricas comparáveis nos dois períodos. Os valores, a cobertura e os avisos " +
                    "estão nos cartões abaixo.",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary,
            )
        } else {
            rows.forEachIndexed { index, row ->
                if (index > 0) {
                    McDivider(modifier = Modifier.padding(vertical = 2.dp))
                }
                SummaryMetricRow(
                    row = row,
                    monthA = monthA,
                    monthB = monthB,
                    includeYear = includeYear,
                )
            }
        }
    }
}

@Composable
private fun SummaryMetricRow(
    row: SummaryRowUi,
    monthA: YearMonth,
    monthB: YearMonth,
    includeYear: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = McTheme.colors
    val highlightA = periodHighlightA(colors)
    val highlightB = periodHighlightB(colors)
    val largeText = LocalDensity.current.fontScale >= 1.5f
    val valueStyle = MaterialTheme.typography.titleSmall.copy(
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        fontFeatureSettings = "tnum",
    )
    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("compare-summary-row")
            .padding(vertical = 6.dp),
    ) {
        if (largeText) {
            Text(
                text = row.label,
                style = MaterialTheme.typography.titleSmall,
                color = colors.textPrimary,
            )
            row.delta?.let { delta ->
                Spacer(modifier = Modifier.height(6.dp))
                SummaryDeltaPill(delta, row.label, monthA, monthB, includeYear)
            }
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = row.label,
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.textPrimary,
                    modifier = Modifier.weight(1f),
                )
                row.delta?.let { delta ->
                    SummaryDeltaPill(delta, row.label, monthA, monthB, includeYear)
                }
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
        if (largeText) {
            SummaryValueLine(
                month = monthA,
                value = row.aValue,
                suffix = null,
                dotColor = highlightA,
                valueColor = colors.textSecondary,
                valueStyle = valueStyle,
                includeYear = includeYear,
            )
            Spacer(modifier = Modifier.height(2.dp))
            SummaryValueLine(
                month = monthB,
                value = row.bValue,
                suffix = row.bSuffix,
                dotColor = highlightB,
                valueColor = colors.textPrimary,
                valueStyle = valueStyle,
                includeYear = includeYear,
            )
        } else {
            Text(
                text = summaryValueText(row, monthA, monthB, includeYear, colors),
                style = valueStyle,
            )
        }
        if (row.note != null) {
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = row.note,
                style = McTextStyles.caption,
                color = colors.textTertiary,
            )
        }
    }
}

@Composable
private fun SummaryDeltaPill(
    delta: FormattedDelta,
    label: String,
    monthA: YearMonth,
    monthB: YearMonth,
    includeYear: Boolean,
) {
    DeltaPill(
        text = delta.text,
        direction = delta.direction,
        description = "$label: ${PeriodComparisonFormat.monthName(monthB, includeYear)} contra " +
            "${PeriodComparisonFormat.monthName(monthA, includeYear)}: ${delta.text}.",
    )
}

private fun summaryValueText(
    row: SummaryRowUi,
    monthA: YearMonth,
    monthB: YearMonth,
    includeYear: Boolean,
    colors: McColors,
): AnnotatedString = buildAnnotatedString {
    withStyle(SpanStyle(color = colors.textSecondary)) {
        append(PeriodComparisonFormat.shortMonth(monthA, includeYear))
        append(" ")
        append(row.aValue)
    }
    withStyle(SpanStyle(color = colors.textTertiary)) {
        append(" → ")
    }
    withStyle(SpanStyle(color = colors.textPrimary)) {
        append(PeriodComparisonFormat.shortMonth(monthB, includeYear))
        append(" ")
        append(row.bValue)
    }
    row.bSuffix?.let { suffix ->
        withStyle(SpanStyle(color = colors.textTertiary, fontSize = 12.sp)) {
            append(" (")
            append(suffix)
            append(")")
        }
    }
}

@Composable
private fun SummaryValueLine(
    month: YearMonth,
    value: String,
    suffix: String?,
    dotColor: Color,
    valueColor: Color,
    valueStyle: TextStyle,
    includeYear: Boolean,
) {
    val colors = McTheme.colors
    Row(verticalAlignment = Alignment.CenterVertically) {
        PeriodDot(color = dotColor)
        Spacer(modifier = Modifier.width(5.dp))
        Text(
            text = buildAnnotatedString {
                append(PeriodComparisonFormat.shortMonth(month, includeYear))
                append(" ")
                append(value)
                if (suffix != null) {
                    withStyle(SpanStyle(color = colors.textTertiary, fontSize = 12.sp)) {
                        append(" (")
                        append(suffix)
                        append(")")
                    }
                }
            },
            style = valueStyle,
            color = valueColor,
        )
    }
}

/** One metric row: label + neutral delta above, A and B values below, optional coverage note. */
@Composable
internal fun MetricComparisonRow(
    row: MetricRowUi,
    monthA: YearMonth,
    monthB: YearMonth,
    modifier: Modifier = Modifier,
    nested: Boolean = false,
) {
    val colors = McTheme.colors
    val highlightA = periodHighlightA(colors)
    val highlightB = periodHighlightB(colors)
    val largeText = LocalDensity.current.fontScale >= 1.5f
    val includeYear = PeriodComparisonFormat.includeYear(monthA, monthB)
    val valueStyle = MaterialTheme.typography.titleSmall.copy(
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        fontFeatureSettings = "tnum",
    )
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clearAndSetSemantics { contentDescription = row.description }
            .padding(vertical = 12.dp),
    ) {
        if (largeText) {
            Text(
                text = row.label,
                style = MaterialTheme.typography.titleSmall,
                color = colors.textPrimary,
            )
            if (row.delta != null) {
                Spacer(modifier = Modifier.height(6.dp))
                DeltaPill(
                    text = row.delta,
                    direction = row.direction,
                    description = row.deltaDescription(monthA, monthB),
                    nested = nested,
                )
            }
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = row.label,
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.textPrimary,
                    modifier = Modifier.weight(1f),
                )
                if (row.delta != null) {
                    DeltaPill(
                        text = row.delta,
                        direction = row.direction,
                        description = row.deltaDescription(monthA, monthB),
                        nested = nested,
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        if (largeText) {
            ValueLine(monthA, row.aValue, highlightA, colors.textSecondary, valueStyle, includeYear)
            Spacer(modifier = Modifier.height(3.dp))
            ValueLine(monthB, row.bValue, highlightB, colors.textPrimary, valueStyle, includeYear)
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ValueColumn(
                    month = monthA,
                    value = row.aValue,
                    dotColor = highlightA,
                    valueColor = colors.textSecondary,
                    valueStyle = valueStyle,
                    alignEnd = false,
                    includeYear = includeYear,
                    modifier = Modifier.weight(1f),
                )
                Spacer(modifier = Modifier.width(12.dp))
                ValueColumn(
                    month = monthB,
                    value = row.bValue,
                    dotColor = highlightB,
                    valueColor = colors.textPrimary,
                    valueStyle = valueStyle,
                    alignEnd = true,
                    includeYear = includeYear,
                    modifier = Modifier.weight(1f),
                )
            }
        }
        if (row.footnote != null) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = row.footnote,
                style = McTextStyles.caption,
                color = colors.textTertiary,
            )
        }
    }
}

@Composable
private fun ValueColumn(
    month: YearMonth,
    value: String,
    dotColor: Color,
    valueColor: Color,
    valueStyle: TextStyle,
    alignEnd: Boolean,
    includeYear: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = McTheme.colors
    Column(
        modifier = modifier,
        horizontalAlignment = if (alignEnd) Alignment.End else Alignment.Start,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            PeriodDot(color = dotColor)
            Text(
                text = PeriodComparisonFormat.shortMonth(month, includeYear).uppercase(COMPARISON_PT_BR),
                style = McTextStyles.overline,
                color = colors.textTertiary,
            )
        }
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = value,
            style = valueStyle,
            color = valueColor,
            textAlign = if (alignEnd) TextAlign.End else TextAlign.Start,
        )
    }
}

@Composable
private fun ValueLine(
    month: YearMonth,
    value: String,
    dotColor: Color,
    valueColor: Color,
    valueStyle: TextStyle,
    includeYear: Boolean,
) {
    val colors = McTheme.colors
    Row(verticalAlignment = Alignment.CenterVertically) {
        PeriodDot(color = dotColor)
        Spacer(modifier = Modifier.width(5.dp))
        Text(
            text = "${PeriodComparisonFormat.shortMonth(month, includeYear)} · $value",
            style = valueStyle,
            color = valueColor,
        )
    }
}

@Composable
internal fun PeriodDot(color: Color) {
    Box(
        modifier = Modifier
            .size(6.dp)
            .clip(CircleShape)
            .background(color),
    )
}

@Composable
internal fun VolumeComparisonCard(
    comparison: PeriodComparison,
    monthA: YearMonth,
    monthB: YearMonth,
    modifier: Modifier = Modifier,
) {
    val colors = McTheme.colors
    val rows = PeriodComparisonFormat.volumeRows(comparison, monthA, monthB)
    McCard(modifier = modifier.testTag("compare-volume-card")) {
        Text(
            text = "VOLUME E ROTINA",
            style = McTextStyles.overline,
            color = colors.textTertiary,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "Quanto você correu",
            style = MaterialTheme.typography.titleMedium,
            color = colors.textPrimary,
        )
        Spacer(modifier = Modifier.height(8.dp))
        if (monthA == monthB) {
            val distanceText = comparison.a.volume.distanceKm?.let {
                " e ${PeriodComparisonFormat.formatKm(it)} registrados"
            }.orEmpty()
            Text(
                text = "Um só mês com corridas por enquanto. Em " +
                    "${PeriodComparisonFormat.monthName(monthB, includeYear = true)}: " +
                    "${comparison.a.volume.runs} corridas$distanceText.",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary,
            )
        } else {
            rows.forEachIndexed { index, row ->
                if (index > 0) McDivider()
                MetricComparisonRow(row = row, monthA = monthA, monthB = monthB)
            }
        }
    }
}

@Composable
internal fun IntensityComparisonCard(
    comparison: PeriodComparison,
    monthA: YearMonth,
    monthB: YearMonth,
    modifier: Modifier = Modifier,
) {
    val colors = McTheme.colors
    val heartRateRow = PeriodComparisonFormat.heartRateRow(comparison, monthA, monthB)
    McCard(modifier = modifier.testTag("compare-intensity-card")) {
        Text(
            text = "RITMO, FC E ECONOMIA",
            style = McTextStyles.overline,
            color = colors.textTertiary,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "Como foi o esforço",
            style = MaterialTheme.typography.titleMedium,
            color = colors.textPrimary,
        )
        Spacer(modifier = Modifier.height(8.dp))
        if (monthA == monthB) {
            Text(
                text = "Sem outro mês para comparar ritmo, FC e economia.",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary,
            )
            return@McCard
        }
        MetricComparisonRow(row = heartRateRow, monthA = monthA, monthB = monthB)
        ComparisonModality.entries.forEach { modality ->
            val a = comparison.a.modality(modality)
            val b = comparison.b.modality(modality)
            McDivider(modifier = Modifier.padding(vertical = 8.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(colors.surfaceInset)
                    .border(1.dp, colors.borderSubtle, RoundedCornerShape(18.dp))
                    .padding(horizontal = 14.dp)
                    .testTag("compare-modality-${modality.name.lowercase(Locale.US)}"),
            ) {
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = modality.title.uppercase(COMPARISON_PT_BR),
                    style = McTextStyles.overline,
                    color = colors.textTertiary,
                )
                if (a.runs == 0 && b.runs == 0) {
                    Text(
                        text = "Sem corridas de ${modality.phrase} nesses meses.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary,
                        modifier = Modifier.padding(vertical = 12.dp),
                    )
                } else {
                    val rows = PeriodComparisonFormat.modalityRows(
                        comparison = comparison,
                        modality = modality,
                        monthA = monthA,
                        monthB = monthB,
                    )
                    rows.forEachIndexed { index, row ->
                        if (index > 0) McDivider()
                        MetricComparisonRow(row = row, monthA = monthA, monthB = monthB, nested = true)
                    }
                }
            }
        }
        PeriodComparisonFormat.unknownModalityNote(comparison, monthA, monthB)?.let { note ->
            Spacer(modifier = Modifier.height(10.dp))
            Row(modifier = Modifier.testTag("compare-unknown-modality-note")) {
                Icon(
                    imageVector = Icons.Outlined.Info,
                    contentDescription = null,
                    tint = colors.textTertiary,
                    modifier = Modifier
                        .padding(top = 1.dp)
                        .size(15.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = note,
                    style = McTextStyles.caption,
                    color = colors.textTertiary,
                )
            }
        }
    }
}

private fun MetricRowUi.deltaDescription(monthA: YearMonth, monthB: YearMonth): String {
    val delta = delta ?: return label
    val includeYear = PeriodComparisonFormat.includeYear(monthA, monthB)
    return "$label: ${PeriodComparisonFormat.monthName(monthB, includeYear)} contra " +
        "${PeriodComparisonFormat.monthName(monthA, includeYear)}: $delta."
}

private fun PeriodSummary.modality(modality: ComparisonModality): ModalitySummary = when (modality) {
    ComparisonModality.OUTDOOR -> outdoor
    ComparisonModality.TREADMILL -> treadmill
}
