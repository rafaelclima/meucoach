package com.meucoach.app.ui.activities

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import com.meucoach.core.designsystem.component.McDivider
import com.meucoach.core.designsystem.component.McPill
import com.meucoach.core.designsystem.component.McTextButton
import com.meucoach.core.designsystem.theme.McTextStyles
import com.meucoach.core.designsystem.theme.McTheme
import com.meucoach.core.model.ActivitySummary
import java.time.YearMonth
import java.time.ZoneId

@Composable
internal fun ActivityMonthCard(
    section: ActivityMonthSection,
    expanded: Boolean,
    fullyExpanded: Boolean,
    onToggle: () -> Unit,
    onShowMore: () -> Unit,
    onActivityClick: (String) -> Unit,
    zoneId: ZoneId,
    modifier: Modifier = Modifier,
) {
    val visible = if (fullyExpanded || section.activities.size <= MONTH_PREVIEW_LIMIT) {
        section.activities
    } else {
        section.activities.take(MONTH_PREVIEW_LIMIT)
    }
    val remaining = section.activities.size - visible.size
    McCard(
        modifier = modifier.testTag("activity-month-card-${section.month}"),
    ) {
        MonthHeader(section = section, expanded = expanded, onToggle = onToggle)
        if (expanded) {
            McDivider(modifier = Modifier.padding(top = 12.dp))
            visible.forEachIndexed { index, activity ->
                ActivityHistoryRow(
                    activity = activity,
                    zoneId = zoneId,
                    onClick = { onActivityClick(activity.id) },
                )
                if (index < visible.lastIndex) {
                    McDivider()
                }
            }
            if (remaining > 0) {
                McDivider()
                MonthMoreAction(
                    month = section.month,
                    remaining = remaining,
                    onClick = onShowMore,
                )
            }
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

private fun monthSummary(section: ActivityMonthSection): String =
    "${runCountLabel(section.count)} · ${formatMonthDistance(section.totalDistanceMeters)} km"

@Composable
internal fun ActivityHistoryRow(activity: ActivitySummary, zoneId: ZoneId, onClick: () -> Unit) {
    val colors = McTheme.colors
    val metricStyle = MaterialTheme.typography.titleLarge.copy(
        fontWeight = FontWeight.SemiBold,
        fontFeatureSettings = "tnum",
    )
    val stacked = LocalDensity.current.fontScale >= LARGE_FONT_SCALE
    val openActivity = onClick
    val description = "${activityRowTitle(activity, zoneId)}. ${activityMetricsLabel(activity)}."
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            // The visual row splits date and metrics into columns; TalkBack gets
            // the same data as one sentence instead of six fragments.
            .clearAndSetSemantics {
                role = Role.Button
                contentDescription = description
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
        ActivityDateBlock(activity = activity, zoneId = zoneId, dayStyle = metricStyle)
        Spacer(modifier = Modifier.width(12.dp))
        if (stacked) {
            Column(modifier = Modifier.weight(1f)) {
                ActivityDistance(activity = activity, style = metricStyle)
                ActivitySecondary(activity = activity, zoneId = zoneId, maxLines = 2)
                Spacer(modifier = Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ActivityPace(activity = activity, style = metricStyle)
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
                ActivityDistance(activity = activity, style = metricStyle)
                ActivitySecondary(activity = activity, zoneId = zoneId, maxLines = 2)
            }
            Spacer(modifier = Modifier.width(8.dp))
            Column(horizontalAlignment = Alignment.End) {
                ActivityPace(activity = activity, style = metricStyle)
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
private fun ActivityDateBlock(activity: ActivitySummary, zoneId: ZoneId, dayStyle: TextStyle) {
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
                text = formatDayOfMonth(activity.startTime, zoneId),
                style = dayStyle,
                color = colors.textPrimary,
                maxLines = 1,
            )
            Text(
                text = formatWeekdayShort(activity.startTime, zoneId),
                style = MaterialTheme.typography.labelSmall,
                color = colors.textTertiary,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun ActivityDistance(activity: ActivitySummary, style: TextStyle) {
    Text(
        text = "${formatDistance(activity.distance)} km",
        style = style,
        color = McTheme.colors.textPrimary,
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
private fun ActivitySecondary(activity: ActivitySummary, zoneId: ZoneId, maxLines: Int) {
    Text(
        text = activitySecondaryLabel(activity, zoneId),
        style = McTextStyles.caption,
        color = McTheme.colors.textSecondary,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
private fun ActivityPace(activity: ActivitySummary, style: TextStyle) {
    Text(
        text = activityPaceValue(activity),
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
) {
    if (jobs.isEmpty()) return
    val attention = jobs.filter { it.status.needsAttention() }
    val done = jobs.filterNot { it.status.needsAttention() }

    Column(modifier = modifier.fillMaxWidth()) {
        attention.forEachIndexed { index, job ->
            if (index > 0) Spacer(modifier = Modifier.height(8.dp))
            ImportJobCard(job)
        }
        if (done.isNotEmpty()) {
            if (attention.isNotEmpty()) Spacer(modifier = Modifier.height(12.dp))
            ImportsSummaryRow(
                count = done.size,
                expanded = expanded,
                onToggle = onToggle,
            )
            if (expanded) {
                Spacer(modifier = Modifier.height(8.dp))
                done.forEachIndexed { index, job ->
                    if (index > 0) Spacer(modifier = Modifier.height(8.dp))
                    ImportJobCard(job)
                }
            }
        }
    }
}

@Composable
private fun ImportsSummaryRow(count: Int, expanded: Boolean, onToggle: () -> Unit) {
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
            text = doneImportsLabel(count),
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

private fun ImportJobStatus.needsAttention(): Boolean = when (this) {
    ImportJobStatus.QUEUED, ImportJobStatus.PARSING, ImportJobStatus.FAILED, ImportJobStatus.TRASH_CONFLICT -> true
    ImportJobStatus.DONE, ImportJobStatus.DUPLICATE -> false
}

private fun doneImportsLabel(count: Int): String = if (count == 1) "1 import concluído" else "$count imports concluídos"

@Composable
private fun ImportJobCard(job: ImportJobSummary) {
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
            McPill(
                text = importStatusLabel(job.status),
                containerColor = tone.copy(alpha = 0.12f),
                contentColor = tone,
            )
        }
    }
}

private const val EXPANDED = "Expandido"
private const val COLLAPSED = "Recolhido"
private const val LARGE_FONT_SCALE = 1.5f
private const val MONTH_PREVIEW_LIMIT = 10
