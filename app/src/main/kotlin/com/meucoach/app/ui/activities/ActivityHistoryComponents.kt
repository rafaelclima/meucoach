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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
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
                style = MaterialTheme.typography.titleMedium,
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
internal fun ActivityHistoryRow(activity: ActivitySummary, zoneId: ZoneId, showDivider: Boolean, onClick: () -> Unit) {
    val colors = McTheme.colors
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clickable(role = Role.Button, onClick = onClick)
                .semantics(mergeDescendants = true) {}
                .testTag("activity-row-${activity.id}")
                .padding(vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = activityRowTitle(activity, zoneId),
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.textPrimary,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = activityMetricsLabel(activity),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary,
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Icon(
                imageVector = Icons.Outlined.ChevronRight,
                contentDescription = null,
                tint = colors.textTertiary,
            )
        }
        if (showDivider) {
            McDivider()
        }
    }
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
    val colors = McTheme.colors
    val attention = jobs.filter { it.status.needsAttention() }
    val done = jobs.filterNot { it.status.needsAttention() }

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Últimos imports",
                style = MaterialTheme.typography.headlineSmall,
                color = colors.textPrimary,
                modifier = Modifier.weight(1f),
            )
            if (done.isNotEmpty()) {
                Spacer(modifier = Modifier.width(8.dp))
                McTextButton(
                    text = if (expanded) "Recolher" else "Ver",
                    onClick = onToggle,
                    trailingArrow = false,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("imports-toggle"),
                )
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        if (expanded) {
            jobs.forEachIndexed { index, job ->
                if (index > 0) Spacer(modifier = Modifier.height(8.dp))
                ImportJobCard(job)
            }
        } else {
            attention.forEachIndexed { index, job ->
                if (index > 0) Spacer(modifier = Modifier.height(8.dp))
                ImportJobCard(job)
            }
            if (done.isNotEmpty()) {
                if (attention.isNotEmpty()) Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = doneImportsLabel(done.size),
                    style = McTextStyles.caption,
                    color = colors.textTertiary,
                    modifier = Modifier.testTag("imports-summary"),
                )
            }
        }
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
