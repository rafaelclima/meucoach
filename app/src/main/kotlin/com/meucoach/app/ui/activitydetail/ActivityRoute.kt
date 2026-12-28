package com.meucoach.app.ui.activitydetail

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.meucoach.core.designsystem.component.McCard
import com.meucoach.core.designsystem.theme.McTextStyles
import com.meucoach.core.designsystem.theme.McTheme
import com.meucoach.core.domain.story.RouteData
import com.meucoach.core.domain.story.RoutePoint
import kotlin.math.sqrt

@Composable
internal fun ActivityRouteCard(route: RouteData, elevationGainM: Double? = null, modifier: Modifier = Modifier) {
    val colors = McTheme.colors
    val textMeasurer = rememberTextMeasurer()
    val labelStyle = TextStyle(color = colors.textPrimary, fontSize = 10.sp, fontWeight = FontWeight.Medium)
    val showElevation = route.elevationProfile.isNotEmpty() &&
        (elevationGainM == null || elevationGainM > 0.0)

    McCard(modifier = modifier.testTag("activity-route-card")) {
        Text(
            text = "Rota",
            style = MaterialTheme.typography.titleMedium,
            color = colors.textPrimary,
            modifier = Modifier.semantics { heading() },
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "Traçado a partir do GPS; este desenho fica no aparelho.",
            style = McTextStyles.caption,
            color = colors.textSecondary,
        )
        Spacer(modifier = Modifier.height(12.dp))
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(ROUTE_HEIGHT)
                .testTag("activity-route-canvas")
                .semantics { contentDescription = routeAccessibleDescription(route, elevationGainM) },
        ) {
            drawRoundRect(
                color = colors.surfaceInset,
                cornerRadius = CornerRadius(16.dp.toPx()),
            )
            val padding = 16.dp.toPx()
            val availableWidth = size.width - padding * 2
            val availableHeight = size.height - padding * 2
            fun x(point: RoutePoint) = padding + point.x * availableWidth
            fun y(point: RoutePoint) = padding + point.y * availableHeight

            val path = Path()
            route.points.forEachIndexed { index, point ->
                if (index == 0) path.moveTo(x(point), y(point)) else path.lineTo(x(point), y(point))
            }
            drawPath(
                path = path,
                color = colors.accent,
                style = Stroke(
                    width = 2.5.dp.toPx(),
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round,
                ),
            )
            drawDirectionArrow(
                route = route,
                x = { point -> x(point) },
                y = { point -> y(point) },
                color = colors.accent,
            )
            drawKmMarks(
                route = route,
                x = { point -> x(point) },
                y = { point -> y(point) },
                dotColor = colors.textPrimary,
                textMeasurer = textMeasurer,
                labelStyle = labelStyle,
            )
            drawCircle(
                color = colors.success,
                radius = 5.dp.toPx(),
                center = Offset(x(route.start), y(route.start)),
            )
            drawCircle(
                color = colors.coral,
                radius = 5.dp.toPx(),
                center = Offset(x(route.end), y(route.end)),
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            RouteLegend(color = colors.success, label = "Início")
            RouteLegend(color = colors.coral, label = "Fim")
            RouteLegend(color = colors.accent, label = "Sentido")
            if (route.kmMarks.isNotEmpty()) {
                RouteLegend(
                    color = colors.textPrimary,
                    label = "Marcas de km",
                    modifier = Modifier.testTag("activity-route-km-marks"),
                )
            }
        }
        if (showElevation) {
            Spacer(modifier = Modifier.height(16.dp))
            Column(modifier = Modifier.testTag("activity-route-elevation")) {
                Text(
                    text = "Perfil de elevação",
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.textPrimary,
                    modifier = Modifier.semantics { heading() },
                )
                if (elevationGainM != null) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Subida ${formatElevationGainMeters(elevationGainM)} m",
                        style = McTextStyles.caption.copy(fontFeatureSettings = "tnum"),
                        color = colors.textSecondary,
                        modifier = Modifier.testTag("activity-route-elevation-gain"),
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(ELEVATION_HEIGHT)
                        .testTag("activity-route-elevation-canvas")
                        .semantics {
                            contentDescription = elevationAccessibleDescription(elevationGainM)
                        },
                ) {
                    drawRoundRect(
                        color = colors.surfaceInset,
                        cornerRadius = CornerRadius(12.dp.toPx()),
                    )
                    val profile = route.elevationProfile
                    if (profile.isEmpty()) return@Canvas
                    val horizontal = 10.dp.toPx()
                    val vertical = 8.dp.toPx()
                    val left = horizontal
                    val right = size.width - horizontal
                    val top = vertical
                    val bottom = size.height - vertical
                    val xStep = if (profile.size > 1) (right - left) / (profile.size - 1) else 0f
                    val points = profile.mapIndexed { index, raw ->
                        val value = raw.coerceIn(0f, 1f)
                        val pointX = if (profile.size > 1) left + index * xStep else (left + right) / 2f
                        Offset(pointX, bottom - value * (bottom - top))
                    }
                    val line = Path().apply {
                        points.forEachIndexed { index, point ->
                            if (index == 0) moveTo(point.x, point.y) else lineTo(point.x, point.y)
                        }
                    }
                    val area = Path().apply {
                        moveTo(points.first().x, bottom)
                        points.forEach { point -> lineTo(point.x, point.y) }
                        lineTo(points.last().x, bottom)
                        close()
                    }
                    drawPath(area, color = colors.accent.copy(alpha = 0.18f))
                    drawPath(
                        path = line,
                        color = colors.accent,
                        style = Stroke(
                            width = 2.dp.toPx(),
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round,
                        ),
                    )
                }
            }
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawDirectionArrow(
    route: RouteData,
    x: (RoutePoint) -> Float,
    y: (RoutePoint) -> Float,
    color: Color,
) {
    if (route.points.size < 2) return
    val previous = route.points[route.points.size - 2]
    val end = route.points.last()
    val startOffset = Offset(x(previous), y(previous))
    val endOffset = Offset(x(end), y(end))
    val dx = endOffset.x - startOffset.x
    val dy = endOffset.y - startOffset.y
    val length = sqrt(dx * dx + dy * dy)
    if (length <= 0.001f) return
    val ux = dx / length
    val uy = dy / length
    val center = Offset(
        endOffset.x - ux * 14.dp.toPx(),
        endOffset.y - uy * 14.dp.toPx(),
    )
    val halfLength = 6.dp.toPx()
    val halfWidth = 4.5.dp.toPx()
    val tip = Offset(center.x + ux * halfLength, center.y + uy * halfLength)
    val base = Offset(center.x - ux * halfLength, center.y - uy * halfLength)
    val perpendicularX = -uy
    val perpendicularY = ux
    val left = Offset(base.x + perpendicularX * halfWidth, base.y + perpendicularY * halfWidth)
    val right = Offset(base.x - perpendicularX * halfWidth, base.y - perpendicularY * halfWidth)
    val arrow = Path().apply {
        moveTo(tip.x, tip.y)
        lineTo(left.x, left.y)
        lineTo(right.x, right.y)
        close()
    }
    drawPath(arrow, color = color)
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawKmMarks(
    route: RouteData,
    x: (RoutePoint) -> Float,
    y: (RoutePoint) -> Float,
    dotColor: Color,
    textMeasurer: androidx.compose.ui.text.TextMeasurer,
    labelStyle: TextStyle,
) {
    if (route.kmMarks.isEmpty()) return
    val placedLabels = mutableListOf<Rect>()
    val dotRadius = 3.dp.toPx()
    val gap = 3.dp.toPx()
    route.kmMarks.forEach { mark ->
        val center = Offset(x(RoutePoint(mark.x, mark.y)), y(RoutePoint(mark.x, mark.y)))
        drawCircle(color = dotColor, radius = dotRadius, center = center)
        if (mark.km > MAX_KM_LABELS) return@forEach
        val measured = textMeasurer.measure(text = mark.km.toString(), style = labelStyle)
        val width = measured.size.width.toFloat()
        val height = measured.size.height.toFloat()
        val maxLeft = (size.width - width - 2.dp.toPx()).coerceAtLeast(0f)
        val maxTop = (size.height - height - 2.dp.toPx()).coerceAtLeast(0f)
        val left = (center.x - width / 2f).coerceIn(2.dp.toPx(), maxLeft)
        val top = (center.y - dotRadius - height - gap).coerceIn(2.dp.toPx(), maxTop)
        val bounds = Rect(left, top, left + width, top + height)
        val expanded = Rect(bounds.left - gap, bounds.top - gap, bounds.right + gap, bounds.bottom + gap)
        if (placedLabels.any { it.overlaps(expanded) }) return@forEach
        placedLabels += bounds
        drawText(measured, topLeft = Offset(left, top))
    }
}

internal fun routeAccessibleDescription(route: RouteData, elevationGainM: Double?): String = buildString {
    append("Traçado da rota da corrida")
    if (route.kmMarks.isEmpty()) {
        append("; sem marcas de km")
    } else {
        val unit = if (route.kmMarks.size == 1) "marca de km" else "marcas de km"
        append("; ${route.kmMarks.size} $unit")
    }
    append("; início e fim indicados; sentido no fim")
    if (route.elevationProfile.isNotEmpty() && (elevationGainM == null || elevationGainM > 0.0)) {
        append("; perfil de elevação")
        if (elevationGainM != null) {
            append(" com subida de ${formatElevationGainMeters(elevationGainM)} m")
        }
    }
    append(".")
}

internal fun elevationAccessibleDescription(elevationGainM: Double?): String = if (elevationGainM != null) {
    "Perfil de elevação da rota com subida de ${formatElevationGainMeters(elevationGainM)} m."
} else {
    "Perfil de elevação da rota."
}

@Composable
private fun RouteLegend(color: Color, label: String, modifier: Modifier = Modifier) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier,
    ) {
        Spacer(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color),
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(text = label, style = McTextStyles.caption, color = McTheme.colors.textSecondary)
    }
}

private val ROUTE_HEIGHT = 200.dp
private val ELEVATION_HEIGHT = 56.dp
private const val MAX_KM_LABELS = 5
