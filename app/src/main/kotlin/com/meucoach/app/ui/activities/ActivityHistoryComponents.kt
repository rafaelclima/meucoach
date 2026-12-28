package com.meucoach.app.ui.activities

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.meucoach.core.data.db.entity.ImportJobStatus
import com.meucoach.core.data.repository.ImportJobSummary
import com.meucoach.core.designsystem.component.McCard
import com.meucoach.core.designsystem.component.McCardVariant
import com.meucoach.core.designsystem.component.McCompactPill
import com.meucoach.core.designsystem.component.McDivider
import com.meucoach.core.designsystem.component.McStatusLabel
import com.meucoach.core.designsystem.component.McTextButton
import com.meucoach.core.designsystem.theme.McCardShape
import com.meucoach.core.designsystem.theme.McTextStyles
import com.meucoach.core.designsystem.theme.McTheme
import com.meucoach.core.model.ActivitySummary
import com.meucoach.core.model.Sport
import java.time.YearMonth
import java.time.ZoneId
import java.util.Locale

@Composable
internal fun MonthCardHeader(
    section: ActivityMonthSection,
    expanded: Boolean,
    onToggleMonth: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val monthKey = section.month.toString()
    val toggle = remember(monthKey, onToggleMonth) { { onToggleMonth(monthKey) } }
    MonthCardSegment(
        topRounded = true,
        bottomRounded = !expanded,
        modifier = modifier.testTag("activity-month-card-${section.month}"),
    ) {
        Column(
            modifier = if (expanded) {
                Modifier.padding(start = 20.dp, end = 20.dp, top = 20.dp)
            } else {
                Modifier.padding(20.dp)
            },
        ) {
            MonthHeader(section = section, expanded = expanded, onToggle = toggle)
            if (expanded) {
                Spacer(modifier = Modifier.height(12.dp))
                McDivider()
            }
        }
    }
}

@Composable
internal fun MonthActivityRowCard(
    activity: ActivitySummary,
    linked: Boolean,
    onActivityClick: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val onClick = remember(activity.id, onActivityClick) { { onActivityClick(activity.id) } }
    MonthCardSegment(
        topRounded = false,
        bottomRounded = false,
        modifier = modifier,
    ) {
        Column(modifier = Modifier.padding(horizontal = 20.dp)) {
            ActivityHistoryRow(
                activity = activity,
                linked = linked,
                onClick = onClick,
            )
            McDivider()
        }
    }
}

@Composable
internal fun MonthMoreCard(
    month: YearMonth,
    remaining: Int,
    onShowMore: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val monthKey = month.toString()
    val showMore = remember(monthKey, onShowMore) { { onShowMore(monthKey) } }
    MonthCardSegment(
        topRounded = false,
        bottomRounded = false,
        modifier = modifier,
    ) {
        Column(modifier = Modifier.padding(horizontal = 20.dp)) {
            MonthMoreAction(month = month, remaining = remaining, onClick = showMore)
            McDivider()
        }
    }
}

@Composable
internal fun MonthCompareCard(month: YearMonth, onComparePeriods: () -> Unit, modifier: Modifier = Modifier) {
    val colors = McTheme.colors
    MonthCardSegment(
        topRounded = false,
        bottomRounded = true,
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 20.dp, bottom = 20.dp),
            horizontalArrangement = Arrangement.End,
        ) {
            McTextButton(
                text = "Comparar meses",
                onClick = onComparePeriods,
                trailingArrow = true,
                contentColor = colors.textSecondary,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("activity-compare-months-$month"),
            )
        }
    }
}

@Composable
private fun MonthCardSegment(
    topRounded: Boolean,
    bottomRounded: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = McTheme.colors
    CompositionLocalProvider(LocalContentColor provides colors.textPrimary) {
        Column(
            modifier = modifier
                .fillMaxWidth()
                .monthCardSurface(
                    color = colors.surface,
                    borderColor = colors.borderSubtle,
                    topRounded = topRounded,
                    bottomRounded = bottomRounded,
                ),
            content = content,
        )
    }
}

/**
 * Draws one vertical slice of the month card: rounded outer corners only at
 * the true top/bottom of the group and a 1 dp border along the outer edges, so
 * splitting rows into LazyColumn items keeps the single-card look.
 */
private fun Modifier.monthCardSurface(
    color: Color,
    borderColor: Color,
    topRounded: Boolean,
    bottomRounded: Boolean,
): Modifier {
    val radius = 28.dp
    val shape = when {
        topRounded && bottomRounded -> McCardShape
        topRounded -> RoundedCornerShape(topStart = radius, topEnd = radius)
        bottomRounded -> RoundedCornerShape(bottomStart = radius, bottomEnd = radius)
        else -> RectangleShape
    }
    return this
        .background(color = color, shape = shape)
        .drawBehind {
            val strokeWidth = 1.dp.toPx()
            val half = strokeWidth / 2f
            val corner = (radius.toPx() - half).coerceAtLeast(0f)
            val extension = size.height + radius.toPx() * 2f
            val top = if (topRounded) half else -extension
            val bottom = if (bottomRounded) size.height - half else size.height + extension
            val path = Path().apply {
                addRoundRect(
                    RoundRect(
                        rect = Rect(left = half, top = top, right = size.width - half, bottom = bottom),
                        cornerRadius = CornerRadius(corner, corner),
                    ),
                )
            }
            clipRect(left = 0f, top = 0f, right = size.width, bottom = size.height) {
                drawPath(
                    path = path,
                    color = borderColor,
                    style = Stroke(width = strokeWidth),
                )
            }
        }
}

@Composable
internal fun MonthHeader(
    section: ActivityMonthSection,
    expanded: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = McTheme.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(role = Role.Button, onClick = onToggle)
            .semantics(mergeDescendants = true) {
                heading()
                stateDescription = if (expanded) EXPANDED else COLLAPSED
            }
            .testTag("activity-month-${section.month}")
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = formatMonthYear(section.month),
                style = MaterialTheme.typography.headlineSmall,
                color = colors.textPrimary,
            )
            Text(
                text = monthSummary(section),
                style = McTextStyles.caption,
                color = colors.textSecondary,
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Icon(
            imageVector = if (expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
            contentDescription = null,
            tint = colors.textTertiary,
        )
    }
}

internal fun monthSummary(section: ActivityMonthSection): String {
    val count = section.count
    val known = section.knownDistanceCount
    val runs = runCountLabel(count)
    val duration = formatTotalDuration(section.totalDurationSec)
    return when {
        count > 0 && known == count ->
            "$runs · ${formatMonthDistance(section.totalDistanceMeters)} km · $duration"

        known == 0 -> "$runs · $duration"

        else ->
            "$runs · ${formatMonthDistance(section.totalDistanceMeters)} km " +
                "($known de $count com distância) · $duration"
    }
}

internal data class ActivityRowTexts(
    val description: String,
    val dayOfMonth: String,
    val weekday: String,
    val distance: String,
    val secondary: String,
    val pace: String,
)

internal fun activityRowTexts(activity: ActivitySummary, linked: Boolean): ActivityRowTexts {
    val zoneId = ZoneId.of(activity.zoneId)
    val duration = formatDuration(activity.durationSec)
    val distanceValue = if (activity.hasDistance) formatDistance(activity.distance) else null
    val paceValue = activity.averagePace?.format()
    val metrics = buildList {
        add(distanceValue?.let { "$it km" } ?: "Distância não informada")
        add(duration)
        paceValue?.let { add("$it/km") }
    }.joinToString(" · ")
    val description = buildString {
        append(activityRowTitle(activity, zoneId))
        append(". ")
        append(metrics)
        append('.')
        if (linked) append(" Corrida vinculada ao plano.")
    }
    val secondary = buildList {
        if (activity.sport != Sport.RUNNING) add(sportLabel(activity.sport).uppercase(ROW_LOCALE))
        add(formatMonthShort(activity.startTime, zoneId))
        add(formatTimeOfDay(activity.startTime, zoneId))
        add(duration)
    }.joinToString(" · ")
    return ActivityRowTexts(
        description = description,
        dayOfMonth = formatDayOfMonth(activity.startTime, zoneId),
        weekday = formatWeekdayShort(activity.startTime, zoneId),
        distance = distanceValue?.let { "$it km" } ?: "—",
        secondary = secondary,
        pace = paceValue?.let { "$it /km" } ?: "—",
    )
}

@Composable
internal fun ActivityHistoryRow(activity: ActivitySummary, onClick: () -> Unit, linked: Boolean = false) {
    val colors = McTheme.colors
    val baseStyle = MaterialTheme.typography.titleLarge
    val metricStyle = remember(baseStyle) {
        baseStyle.copy(
            fontWeight = FontWeight.SemiBold,
            fontFeatureSettings = "tnum",
        )
    }
    val stacked = LocalDensity.current.fontScale >= LARGE_FONT_SCALE
    val openActivity = onClick
    val texts = remember(activity, linked) { activityRowTexts(activity, linked) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            // The visual row splits date and metrics into columns; TalkBack gets
            // the same data as one sentence instead of six fragments.
            .clearAndSetSemantics {
                role = Role.Button
                contentDescription = texts.description
                testTag = "activity-row-${activity.id}"
                onClick {
                    openActivity()
                    true
                }
            }
            .heightIn(min = 64.dp)
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ActivityDateBlock(
            day = texts.dayOfMonth,
            weekday = texts.weekday,
            dayStyle = metricStyle,
        )
        Spacer(modifier = Modifier.width(12.dp))
        if (stacked) {
            Column(modifier = Modifier.weight(1f)) {
                ActivityDistance(text = texts.distance, style = metricStyle)
                ActivitySecondary(text = texts.secondary, maxLines = 2)
                ActivityPlanBadge(activityId = activity.id, linked = linked)
                Spacer(modifier = Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ActivityPace(text = texts.pace, style = metricStyle)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "RITMO",
                        style = McTextStyles.overline,
                        color = colors.textTertiary,
                        maxLines = 1,
                    )
                }
            }
        } else {
            Column(modifier = Modifier.weight(1f)) {
                ActivityDistance(text = texts.distance, style = metricStyle)
                ActivitySecondary(text = texts.secondary, maxLines = 2)
                ActivityPlanBadge(activityId = activity.id, linked = linked)
            }
            Spacer(modifier = Modifier.width(8.dp))
            Column(horizontalAlignment = Alignment.End) {
                ActivityPace(text = texts.pace, style = metricStyle)
                Text(
                    text = "RITMO",
                    style = McTextStyles.overline,
                    color = colors.textTertiary,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun ActivityPlanBadge(activityId: String, linked: Boolean) {
    if (!linked) return
    Spacer(modifier = Modifier.height(4.dp))
    McCompactPill(
        text = "Plano",
        containerColor = McTheme.colors.accentSoft,
        contentColor = McTheme.colors.textPrimary,
        contentDescription = "Vinculada ao plano",
        modifier = Modifier.testTag("activity-plan-badge-$activityId"),
    )
}

@Composable
private fun ActivityDateBlock(day: String, weekday: String, dayStyle: TextStyle) {
    val colors = McTheme.colors
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = colors.surfaceInset,
    ) {
        Column(
            modifier = Modifier
                .widthIn(min = 48.dp)
                .padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = day,
                style = dayStyle,
                color = colors.textPrimary,
                maxLines = 1,
            )
            Text(
                text = weekday,
                style = MaterialTheme.typography.labelSmall,
                color = colors.textTertiary,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun ActivityDistance(text: String, style: TextStyle) {
    Text(
        text = text,
        style = style,
        color = McTheme.colors.textPrimary,
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
private fun ActivitySecondary(text: String, maxLines: Int) {
    Text(
        text = text,
        style = McTextStyles.caption,
        color = McTheme.colors.textSecondary,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
private fun ActivityPace(text: String, style: TextStyle) {
    Text(
        text = text,
        style = style,
        color = McTheme.colors.textPrimary,
        maxLines = 1,
        softWrap = false,
    )
}

@Composable
internal fun MonthMoreAction(month: YearMonth, remaining: Int, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.End,
    ) {
        McTextButton(
            text = "Ver mais ${runCountLabel(remaining)}",
            onClick = onClick,
            trailingArrow = false,
            contentColor = McTheme.colors.textSecondary,
            modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag("activity-month-more-$month"),
        )
    }
}

@Composable
internal fun ImportsSection(
    jobs: List<ImportJobSummary>,
    expanded: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    onActivityClick: (String) -> Unit = {},
    onRetryImport: () -> Unit = {},
    onDismissImport: (String) -> Unit = {},
    onOpenData: () -> Unit = {},
) {
    if (jobs.isEmpty()) return
    val attention = jobs.filter { it.status.needsAttention() }
    val done = jobs.filter { it.status == ImportJobStatus.DONE }
    val duplicates = jobs.filter { it.status == ImportJobStatus.DUPLICATE }

    Column(modifier = modifier.fillMaxWidth()) {
        attention.forEachIndexed { index, job ->
            if (index > 0) Spacer(modifier = Modifier.height(8.dp))
            ImportJobCard(
                job = job,
                onActivityClick = onActivityClick,
                onRetryImport = onRetryImport,
                onDismissImport = onDismissImport,
                onOpenData = onOpenData,
            )
        }
        if (done.isNotEmpty() || duplicates.isNotEmpty()) {
            if (attention.isNotEmpty()) Spacer(modifier = Modifier.height(12.dp))
            ImportsSummaryRow(
                doneCount = done.size,
                duplicateCount = duplicates.size,
                expanded = expanded,
                onToggle = onToggle,
            )
            if (expanded) {
                Spacer(modifier = Modifier.height(8.dp))
                if (done.isNotEmpty()) {
                    if (duplicates.isNotEmpty()) ImportGroupLabel("Importadas")
                    done.forEachIndexed { index, job ->
                        if (index > 0) Spacer(modifier = Modifier.height(8.dp))
                        ImportJobCard(
                            job = job,
                            onActivityClick = onActivityClick,
                            onRetryImport = onRetryImport,
                            onDismissImport = onDismissImport,
                            onOpenData = onOpenData,
                        )
                    }
                }
                if (done.isNotEmpty() && duplicates.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(8.dp))
                }
                if (duplicates.isNotEmpty()) {
                    if (done.isNotEmpty()) ImportGroupLabel("Já importadas")
                    duplicates.forEachIndexed { index, job ->
                        if (index > 0) Spacer(modifier = Modifier.height(8.dp))
                        ImportJobCard(
                            job = job,
                            onActivityClick = onActivityClick,
                            onRetryImport = onRetryImport,
                            onDismissImport = onDismissImport,
                            onOpenData = onOpenData,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ImportsSummaryRow(doneCount: Int, duplicateCount: Int, expanded: Boolean, onToggle: () -> Unit) {
    val colors = McTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(role = Role.Button, onClick = onToggle)
            .semantics(mergeDescendants = true) {
                stateDescription = if (expanded) EXPANDED else COLLAPSED
            }
            .testTag("imports-toggle")
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = finishedImportsLabel(doneCount, duplicateCount),
            style = MaterialTheme.typography.bodyMedium,
            color = colors.textSecondary,
            modifier = Modifier.weight(1f),
        )
        Icon(
            imageVector = if (expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
            contentDescription = null,
            tint = colors.textTertiary,
        )
    }
}

@Composable
private fun ImportGroupLabel(text: String) {
    Text(
        text = text,
        style = McTextStyles.overline,
        color = McTheme.colors.textTertiary,
        modifier = Modifier.padding(bottom = 4.dp),
    )
}

@Composable
private fun ImportJobCard(
    job: ImportJobSummary,
    onActivityClick: (String) -> Unit,
    onRetryImport: () -> Unit,
    onDismissImport: (String) -> Unit,
    onOpenData: () -> Unit,
) {
    val colors = McTheme.colors
    val tone = when (job.status) {
        ImportJobStatus.QUEUED, ImportJobStatus.PARSING -> colors.warning
        ImportJobStatus.DONE -> colors.success
        ImportJobStatus.DUPLICATE -> colors.textSecondary
        ImportJobStatus.TRASH_CONFLICT -> colors.warning
        ImportJobStatus.FAILED -> colors.danger
    }
    McCard(
        variant = McCardVariant.INSET,
        modifier = Modifier.testTag("import-job-${job.id}"),
    ) {
        Column {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = job.fileName,
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = importJobDetail(job),
                        style = McTextStyles.caption,
                        color = if (job.status == ImportJobStatus.FAILED) colors.danger else colors.textTertiary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                McStatusLabel(
                    text = importStatusLabel(job.status),
                    color = tone,
                    modifier = Modifier.testTag("import-job-status-${job.id}"),
                )
            }
            ImportJobActions(
                job = job,
                onActivityClick = onActivityClick,
                onRetryImport = onRetryImport,
                onDismissImport = onDismissImport,
                onOpenData = onOpenData,
            )
        }
    }
}

@Composable
private fun ImportJobActions(
    job: ImportJobSummary,
    onActivityClick: (String) -> Unit,
    onRetryImport: () -> Unit,
    onDismissImport: (String) -> Unit,
    onOpenData: () -> Unit,
) {
    val colors = McTheme.colors
    when (job.status) {
        ImportJobStatus.DONE, ImportJobStatus.DUPLICATE -> {
            val activityId = job.activityId ?: return
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                McTextButton(
                    text = "Ver corrida",
                    onClick = { onActivityClick(activityId) },
                    trailingArrow = true,
                    contentColor = colors.textSecondary,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("import-job-open-${job.id}"),
                )
            }
        }

        ImportJobStatus.FAILED -> ImportPairActions {
            McTextButton(
                text = "Dispensar",
                onClick = { onDismissImport(job.id) },
                trailingArrow = false,
                contentColor = colors.textSecondary,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("import-job-dismiss-${job.id}"),
            )
            McTextButton(
                text = "Tentar de novo",
                onClick = {
                    onDismissImport(job.id)
                    onRetryImport()
                },
                trailingArrow = false,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("import-job-retry-${job.id}"),
            )
        }

        ImportJobStatus.TRASH_CONFLICT -> ImportPairActions {
            McTextButton(
                text = "Dispensar",
                onClick = { onDismissImport(job.id) },
                trailingArrow = false,
                contentColor = colors.textSecondary,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("import-job-dismiss-${job.id}"),
            )
            McTextButton(
                text = "Abrir lixeira",
                onClick = onOpenData,
                trailingArrow = true,
                contentColor = colors.textSecondary,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("import-job-trash-${job.id}"),
            )
        }

        ImportJobStatus.QUEUED, ImportJobStatus.PARSING -> Unit
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ImportPairActions(content: @Composable () -> Unit) {
    FlowRow(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        content()
    }
}

private const val EXPANDED = "Expandido"
private const val COLLAPSED = "Recolhido"
private const val LARGE_FONT_SCALE = 1.5f
private val ROW_LOCALE = Locale.forLanguageTag("pt-BR")
