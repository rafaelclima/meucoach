package com.meucoach.app.ui.activitydetail

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import com.meucoach.app.ui.common.formatDuration
import com.meucoach.app.ui.common.paceLabel
import com.meucoach.core.designsystem.component.McCard
import com.meucoach.core.designsystem.component.McTextButton
import com.meucoach.core.designsystem.theme.McColors
import com.meucoach.core.designsystem.theme.McTextStyles
import com.meucoach.core.designsystem.theme.McTheme
import com.meucoach.core.model.Pace
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
internal fun ActivityChartCard(data: ActivityChartData, modifier: Modifier = Modifier) {
    val colors = McTheme.colors
    val largeText = LocalDensity.current.fontScale >= 1.5f
    val paceRange = data.paceRange
    val heartRateRange = data.heartRateRange
    var showTable by remember(data) { mutableStateOf(false) }

    McCard(modifier = modifier) {
        Text(
            text = "Ritmo × FC × tempo",
            style = MaterialTheme.typography.titleMedium,
            color = colors.textPrimary,
            modifier = Modifier.semantics { heading() },
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "Como o esforço evoluiu ao longo da corrida.",
            style = McTextStyles.caption,
            color = colors.textSecondary,
        )
        Spacer(modifier = Modifier.height(12.dp))
        if (paceRange != null) {
            LegendLine(
                color = colors.accent,
                label = "Ritmo",
                range = paceRangeLabel(paceRange),
            )
        }
        if (heartRateRange != null) {
            if (paceRange != null) Spacer(modifier = Modifier.height(6.dp))
            LegendLine(
                color = colors.coral,
                label = "FC",
                range = heartRateRangeLabel(heartRateRange),
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = chartScaleNote(hasPace = paceRange != null, hasHeartRate = heartRateRange != null),
            style = McTextStyles.caption,
            color = colors.textTertiary,
        )
        Spacer(modifier = Modifier.height(12.dp))
        ActivityChartPlot(data = data)
        Spacer(modifier = Modifier.height(4.dp))
        McTextButton(
            text = if (showTable) "Ocultar tabela" else "Ver tabela",
            onClick = { showTable = !showTable },
            trailingArrow = false,
            modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag("activity-chart-table-toggle"),
        )
        if (showTable) {
            ChartTable(data = data, largeText = largeText)
        }
    }
}

@Composable
private fun ActivityChartPlot(data: ActivityChartData) {
    val colors = McTheme.colors
    val largeText = LocalDensity.current.fontScale >= 1.5f
    val selectedIndex = remember(data) { mutableStateOf<Int?>(null) }
    val selectedPoint = selectedIndex.value?.let(data.points::getOrNull)
    val labelMarkers = remember(data.kmMarkers, largeText) {
        kmLabelMarkers(
            markers = data.kmMarkers,
            maxLabels = if (largeText) KM_LABELS_LARGE_TEXT else KM_LABELS_DEFAULT,
        )
    }

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(CHART_HEIGHT)
            .testTag("activity-chart")
            .pointerInput(data.points, data.durationSec) {
                val touchSlop = viewConfiguration.touchSlop
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val startX = down.position.x
                    val startY = down.position.y
                    var dragging = false

                    fun select(x: Float) {
                        if (size.width <= 0) return
                        selectedIndex.value = nearestChartPointIndex(
                            points = data.points,
                            durationSec = data.durationSec,
                            xFraction = x / size.width,
                        )
                    }

                    var active = true
                    while (active) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id }
                        if (change == null) {
                            active = false
                        } else if (!change.pressed) {
                            if (!dragging) select(change.position.x)
                            change.consume()
                            active = false
                        } else {
                            val dx = change.position.x - startX
                            val dy = change.position.y - startY
                            if (!dragging && dx * dx + dy * dy >= touchSlop * touchSlop) {
                                if (abs(dx) > abs(dy)) {
                                    dragging = true
                                } else {
                                    active = false
                                }
                            }
                            if (active && dragging) {
                                select(change.position.x)
                                change.consume()
                            }
                        }
                    }
                }
            }
            .semantics {
                contentDescription = chartContentDescription(data)
            },
    ) {
        drawChartGrid(colors.borderSubtle)
        data.kmMarkers.forEach { marker ->
            val x = xFor(marker.offsetSec, data.durationSec)
            drawLine(
                color = colors.borderStrong.copy(alpha = 0.5f),
                start = Offset(x, 0f),
                end = Offset(x, size.height),
                strokeWidth = 1f,
            )
        }
        if (data.paceRange != null) {
            drawPaceLine(data, colors.accent)
        }
        if (data.heartRateRange != null) {
            drawHeartRateLine(data, colors.coral)
        }
        selectedPoint?.let { point ->
            val x = xFor(point.offsetSec, data.durationSec)
            drawLine(
                color = colors.textTertiary,
                start = Offset(x, 0f),
                end = Offset(x, size.height),
                strokeWidth = 1.dp.toPx(),
            )
            drawSelectedPoint(point = point, data = data, colors = colors)
        }
    }
    if (labelMarkers.isNotEmpty()) {
        Spacer(modifier = Modifier.height(4.dp))
        KmAxisLabels(markers = labelMarkers, durationSec = data.durationSec)
    }
    Spacer(modifier = Modifier.height(8.dp))
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(text = "0:00", style = McTextStyles.caption, color = colors.textTertiary)
        Text(
            text = formatDuration(data.durationSec),
            style = McTextStyles.caption,
            color = colors.textTertiary,
        )
    }
    Spacer(modifier = Modifier.height(6.dp))
    if (selectedPoint != null) {
        Text(
            text = chartPointDetail(selectedPoint, data.kmMarkers),
            style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
            color = colors.textPrimary,
            modifier = Modifier.testTag("activity-chart-detail"),
        )
    } else {
        Text(
            text = "Toque ou arraste no gráfico para ver um ponto.",
            style = McTextStyles.caption,
            color = colors.textTertiary,
            modifier = Modifier.testTag("activity-chart-hint"),
        )
    }
}

@Composable
private fun KmAxisLabels(markers: List<ActivityKmMarker>, durationSec: Int) {
    val colors = McTheme.colors
    Layout(
        content = {
            markers.forEach { marker ->
                Text(
                    text = "${marker.km} km",
                    style = McTextStyles.caption.copy(fontFeatureSettings = "tnum"),
                    color = colors.textTertiary,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.testTag("activity-chart-km-${marker.km}"),
                )
            }
        },
        modifier = Modifier
            .fillMaxWidth()
            .testTag("activity-chart-km-labels"),
    ) { measurables, constraints ->
        val gap = KM_LABEL_GAP.roundToPx()
        val placeables = measurables.map { it.measure(Constraints()) }
        val width = constraints.maxWidth
        val height = placeables.maxOfOrNull { it.height } ?: 0
        layout(width, height) {
            var lastRight = -gap
            markers.forEachIndexed { index, marker ->
                val placeable = placeables[index]
                val fraction = if (durationSec > 0) marker.offsetSec.toFloat() / durationSec else 0f
                val center = fraction.coerceIn(0f, 1f) * width
                val maxX = (width - placeable.width).coerceAtLeast(0)
                val x = (center - placeable.width / 2f).roundToInt().coerceIn(0, maxX)
                if (x >= lastRight + gap) {
                    placeable.placeRelative(x, 0)
                    lastRight = x + placeable.width
                }
            }
        }
    }
}

@Composable
private fun ChartTable(data: ActivityChartData, largeText: Boolean) {
    val rows = remember(data) { chartTableRows(data) }
    if (rows.isEmpty()) return
    val colors = McTheme.colors
    val hasPace = data.paceRange != null
    val hasHeartRate = data.heartRateRange != null
    val hasKm = data.kmMarkers.isNotEmpty()
    val cellStyle = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum")
    val detailStyle = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum")

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("activity-chart-table"),
    ) {
        Spacer(modifier = Modifier.height(4.dp))
        if (largeText) {
            rows.forEachIndexed { index, row ->
                if (index > 0) Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = chartTableRowDetail(row),
                    style = detailStyle,
                    color = colors.textSecondary,
                    modifier = Modifier.testTag("activity-chart-table-row-$index"),
                )
            }
        } else {
            Row(modifier = Modifier.fillMaxWidth()) {
                TableHeaderCell(text = "TEMPO", weight = 1f, align = TextAlign.Start)
                if (hasPace) TableHeaderCell(text = "RITMO /km", weight = 1.2f, align = TextAlign.End)
                if (hasHeartRate) TableHeaderCell(text = "FC bpm", weight = 1f, align = TextAlign.End)
                if (hasKm) TableHeaderCell(text = "KM", weight = 0.8f, align = TextAlign.End)
            }
            rows.forEachIndexed { index, row ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 3.dp)
                        .testTag("activity-chart-table-row-$index"),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TableCell(
                        text = formatDuration(row.offsetSec),
                        style = cellStyle,
                        weight = 1f,
                        align = TextAlign.Start,
                        color = colors.textPrimary,
                    )
                    if (hasPace) {
                        TableCell(
                            text = paceLabel(row.paceSecPerKm?.let(Pace::fromSecondsPerKm)),
                            style = cellStyle,
                            weight = 1.2f,
                            align = TextAlign.End,
                            color = colors.textSecondary,
                        )
                    }
                    if (hasHeartRate) {
                        TableCell(
                            text = row.heartRate?.toString() ?: "—",
                            style = cellStyle,
                            weight = 1f,
                            align = TextAlign.End,
                            color = colors.textSecondary,
                        )
                    }
                    if (hasKm) {
                        TableCell(
                            text = row.approxKm?.let { "~$it" } ?: "—",
                            style = cellStyle,
                            weight = 0.8f,
                            align = TextAlign.End,
                            color = colors.textSecondary,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RowScope.TableHeaderCell(text: String, weight: Float, align: TextAlign) {
    Text(
        text = text,
        style = McTextStyles.overline,
        color = McTheme.colors.textTertiary,
        textAlign = align,
        modifier = Modifier.weight(weight),
    )
}

@Composable
private fun RowScope.TableCell(text: String, style: TextStyle, weight: Float, align: TextAlign, color: Color) {
    Text(
        text = text,
        style = style,
        color = color,
        textAlign = align,
        modifier = Modifier.weight(weight),
    )
}

internal fun chartContentDescription(data: ActivityChartData): String {
    val hasPace = data.paceRange != null
    val hasHeartRate = data.heartRateRange != null
    val series = when {
        hasPace && hasHeartRate -> "ritmo e frequência cardíaca"
        hasPace -> "ritmo"
        else -> "frequência cardíaca"
    }
    val parts = buildList {
        data.paceRange?.let { range ->
            add("Ritmo de ${paceRangeSpoken(range)}")
        }
        data.heartRateRange?.let { range ->
            add("FC de ${range.first} a ${range.last} bpm")
        }
        add("duração ${formatDuration(data.durationSec)}")
    }
    return "Gráfico de $series ao longo do tempo. ${parts.joinToString("; ")}."
}

internal fun chartScaleNote(hasPace: Boolean, hasHeartRate: Boolean): String = when {
    hasPace && hasHeartRate -> "Ritmo (/km) e FC (bpm) usam escalas independentes."
    hasPace -> "Ritmo em min/km, em escala própria do gráfico."
    else -> "FC em bpm, em escala própria do gráfico."
}

/** Point detail shown after touch/drag; absent values stay as an em dash. */
internal fun chartPointDetail(point: ActivityChartPoint, markers: List<ActivityKmMarker>): String = chartDetailText(
    offsetSec = point.offsetSec,
    paceSecPerKm = point.paceSecPerKm,
    heartRate = point.heartRate,
    approxKm = approxKmAt(point.offsetSec, markers),
)

internal fun chartDetailText(offsetSec: Int, paceSecPerKm: Int?, heartRate: Int?, approxKm: Int?): String {
    val parts = buildList {
        approxKm?.let { add("Km ~$it") }
        add("Tempo ${formatDuration(offsetSec)}")
        add("Ritmo ${paceLabelWithUnit(paceSecPerKm?.let(Pace::fromSecondsPerKm))}")
        add("FC ${heartRate?.let { "$it bpm" } ?: "—"}")
    }
    return parts.joinToString(" · ")
}

internal data class ActivityChartTableRow(
    val offsetSec: Int,
    val paceSecPerKm: Int?,
    val heartRate: Int?,
    val approxKm: Int?,
)

/** Accessible summary rows: at most [maxRows] points spanning the whole chart. */
internal fun chartTableRows(data: ActivityChartData, maxRows: Int = 12): List<ActivityChartTableRow> {
    require(maxRows > 0) { "maxRows must be positive" }
    val points = data.points
    if (points.isEmpty()) return emptyList()
    val indices = when {
        points.size <= maxRows -> points.indices.toList()

        maxRows == 1 -> listOf(0)

        else -> (0 until maxRows)
            .map { slot ->
                ((slot.toDouble() / (maxRows - 1)) * (points.size - 1)).roundToInt()
            }
            .distinct()
    }
    return indices.map { index ->
        val point = points[index]
        ActivityChartTableRow(
            offsetSec = point.offsetSec,
            paceSecPerKm = point.paceSecPerKm,
            heartRate = point.heartRate,
            approxKm = approxKmAt(point.offsetSec, data.kmMarkers),
        )
    }
}

internal fun chartTableRowDetail(row: ActivityChartTableRow): String = chartDetailText(
    offsetSec = row.offsetSec,
    paceSecPerKm = row.paceSecPerKm,
    heartRate = row.heartRate,
    approxKm = row.approxKm,
)

/** Nearest point in the downsampled series for a horizontal touch fraction. */
internal fun nearestChartPointIndex(points: List<ActivityChartPoint>, durationSec: Int, xFraction: Float): Int? {
    if (points.isEmpty()) return null
    val target = xFraction.coerceIn(0f, 1f).toDouble() * durationSec
    return points.indices.minByOrNull { index ->
        abs(points[index].offsetSec - target)
    }
}

/** Evenly spaced subset of km marks for axis labels, always keeping first and last. */
internal fun kmLabelMarkers(markers: List<ActivityKmMarker>, maxLabels: Int = 5): List<ActivityKmMarker> {
    require(maxLabels > 0) { "maxLabels must be positive" }
    if (markers.size <= maxLabels) return markers
    if (maxLabels == 1) return listOf(markers.first())
    val lastIndex = markers.lastIndex
    return (0 until maxLabels)
        .map { slot -> markers[((slot.toDouble() / (maxLabels - 1)) * lastIndex).roundToInt()] }
        .distinctBy { it.km }
}

private fun paceRangeSpoken(range: IntRange): String = "${paceLabel(Pace.fromSecondsPerKm(range.first))} a " +
    "${paceLabel(Pace.fromSecondsPerKm(range.last))} /km"

@Composable
private fun LegendLine(color: Color, label: String, range: String) {
    val colors = McTheme.colors
    Row(verticalAlignment = Alignment.CenterVertically) {
        Spacer(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color),
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = "$label $range",
            style = McTextStyles.caption,
            color = colors.textSecondary,
        )
    }
}

private fun DrawScope.drawChartGrid(gridColor: Color) {
    repeat(GRID_LINES) { index ->
        val y = size.height * index / (GRID_LINES - 1)
        drawLine(
            color = gridColor,
            start = Offset(0f, y),
            end = Offset(size.width, y),
            strokeWidth = 1f,
        )
    }
}

private fun DrawScope.drawPaceLine(data: ActivityChartData, color: Color) {
    val range = data.paceRange ?: return
    val stroke = Stroke(
        width = 2.5.dp.toPx(),
        cap = StrokeCap.Round,
        join = StrokeJoin.Round,
    )
    var path: Path? = null
    data.points.forEach { point ->
        val pace = point.paceSecPerKm
        if (pace == null) {
            path?.let { drawPath(path = it, color = color, style = stroke) }
            path = null
            return@forEach
        }
        val x = xFor(point.offsetSec, data.durationSec)
        val y = yForPace(pace, range)
        val current = path ?: Path().also {
            it.moveTo(x, y)
            path = it
        }
        current.lineTo(x, y)
    }
    path?.let { drawPath(path = it, color = color, style = stroke) }
}

private fun DrawScope.drawHeartRateLine(data: ActivityChartData, color: Color) {
    val range = data.heartRateRange ?: return
    val stroke = Stroke(
        width = 2.dp.toPx(),
        cap = StrokeCap.Round,
        join = StrokeJoin.Round,
    )
    var path: Path? = null
    data.points.forEach { point ->
        val heartRate = point.heartRate
        if (heartRate == null) {
            path?.let { drawPath(path = it, color = color, style = stroke) }
            path = null
            return@forEach
        }
        val x = xFor(point.offsetSec, data.durationSec)
        val y = yForHeartRate(heartRate, range)
        val current = path ?: Path().also {
            it.moveTo(x, y)
            path = it
        }
        current.lineTo(x, y)
    }
    path?.let { drawPath(path = it, color = color, style = stroke) }
}

private fun DrawScope.drawSelectedPoint(point: ActivityChartPoint, data: ActivityChartData, colors: McColors) {
    val x = xFor(point.offsetSec, data.durationSec)
    val outerRadius = 5.5.dp.toPx()
    val innerRadius = 4.dp.toPx()
    point.paceSecPerKm?.let { pace ->
        val range = data.paceRange ?: return@let
        val y = yForPace(pace, range)
        drawCircle(color = colors.surface, radius = outerRadius, center = Offset(x, y))
        drawCircle(color = colors.accent, radius = innerRadius, center = Offset(x, y))
    }
    point.heartRate?.let { heartRate ->
        val range = data.heartRateRange ?: return@let
        val y = yForHeartRate(heartRate, range)
        drawCircle(color = colors.surface, radius = outerRadius, center = Offset(x, y))
        drawCircle(color = colors.coral, radius = innerRadius, center = Offset(x, y))
    }
}

private fun DrawScope.yForPace(paceSecPerKm: Int, range: IntRange): Float {
    val span = (range.last - range.first).coerceAtLeast(1)
    // Faster pace (smaller seconds) sits higher on the chart.
    return (paceSecPerKm - range.first).toFloat() / span * size.height
}

private fun DrawScope.yForHeartRate(heartRate: Int, range: IntRange): Float {
    val span = (range.last - range.first).coerceAtLeast(1)
    // Higher heart rate sits higher on the chart.
    return (1f - (heartRate - range.first).toFloat() / span) * size.height
}

private fun DrawScope.xFor(offsetSec: Int, durationSec: Int): Float =
    if (durationSec <= 0) 0f else offsetSec.toFloat() / durationSec * size.width

private val CHART_HEIGHT = 160.dp
private val KM_LABEL_GAP = 6.dp
private const val GRID_LINES = 4
private const val KM_LABELS_DEFAULT = 5
private const val KM_LABELS_LARGE_TEXT = 3
