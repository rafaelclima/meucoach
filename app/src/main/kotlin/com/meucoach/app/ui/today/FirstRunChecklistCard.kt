package com.meucoach.app.ui.today

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.meucoach.app.R
import com.meucoach.core.designsystem.component.McCard
import com.meucoach.core.designsystem.component.McCardVariant
import com.meucoach.core.designsystem.component.McCompactPill
import com.meucoach.core.designsystem.component.McDivider
import com.meucoach.core.designsystem.component.McTextButton
import com.meucoach.core.designsystem.theme.McTextStyles
import com.meucoach.core.designsystem.theme.McTheme

@Composable
internal fun FirstRunChecklistCard(
    state: FirstRunChecklistState,
    onCheckIn: () -> Unit,
    onImport: () -> Unit,
    onHealth: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (!state.shouldShow) return
    val colors = McTheme.colors

    McCard(
        variant = McCardVariant.DEFAULT,
        modifier = modifier.testTag("first-run-checklist"),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.checklist_title),
                style = McTextStyles.overline,
                color = colors.textTertiary,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = stringResource(R.string.checklist_progress, state.milestones, state.total),
                style = McTextStyles.caption,
                color = colors.textSecondary,
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        ChecklistProgress(completed = state.milestones, total = state.total)
        Spacer(modifier = Modifier.height(6.dp))
        ChecklistRow(
            title = stringResource(R.string.checklist_checkin),
            done = state.hasCheckedIn,
            onClick = onCheckIn,
            testTag = "checklist-checkin",
        )
        ChecklistRow(
            title = stringResource(R.string.checklist_import),
            done = state.hasActivities,
            onClick = onImport,
            testTag = "checklist-import",
        )
        // Health Connect stays visually apart: it is an optional invite, never
        // one of the two milestones that complete the setup.
        Spacer(modifier = Modifier.height(8.dp))
        McDivider()
        Spacer(modifier = Modifier.height(4.dp))
        ChecklistRow(
            title = stringResource(R.string.checklist_health),
            badge = stringResource(R.string.checklist_health_optional),
            done = state.healthConnected,
            onClick = onHealth,
            testTag = "checklist-health",
        )
        if (state.milestones == state.total) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.checklist_done_line),
                style = McTextStyles.caption,
                color = colors.accentText,
                modifier = Modifier.testTag("checklist-done-line"),
            )
        }
        McTextButton(
            text = stringResource(R.string.checklist_dismiss),
            onClick = onDismiss,
            trailingArrow = false,
            contentColor = colors.textSecondary,
            modifier = Modifier.heightIn(min = 48.dp).testTag("checklist-dismiss"),
        )
    }
}

@Composable
private fun ChecklistProgress(completed: Int, total: Int) {
    val colors = McTheme.colors
    val description = stringResource(R.string.checklist_a11y, completed, total)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {
                progressBarRangeInfo = ProgressBarRangeInfo(
                    current = completed.toFloat(),
                    range = 0f..total.toFloat(),
                    steps = total,
                )
                contentDescription = description
            },
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        repeat(total) { index ->
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(4.dp)
                    .background(
                        color = if (index < completed) colors.accent else colors.surfaceInset,
                        shape = RoundedCornerShape(2.dp),
                    ),
            )
        }
    }
}

@Composable
private fun ChecklistRow(title: String, done: Boolean, onClick: () -> Unit, testTag: String, badge: String? = null) {
    val colors = McTheme.colors
    // A11Y-4: alvo de toque mínimo de 48dp; o miolo visual (ícone 20dp +
    // padding 9dp) fica centrado pela altura mínima no container clicável.
    Surface(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .testTag(testTag),
        color = Color.Transparent,
        contentColor = colors.textPrimary,
    ) {
        Row(
            modifier = Modifier
                .heightIn(min = 48.dp)
                .padding(vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = if (done) {
                    Icons.Outlined.CheckCircle
                } else {
                    Icons.Outlined.RadioButtonUnchecked
                },
                contentDescription = null,
                tint = if (done) colors.success else colors.textTertiary,
                modifier = Modifier.size(20.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (done) colors.textSecondary else colors.textPrimary,
                    )
                    if (badge != null) {
                        McCompactPill(
                            text = badge,
                            containerColor = colors.surfaceInset,
                            contentColor = colors.textSecondary,
                        )
                    }
                }
            }
            if (done) {
                Text(
                    text = stringResource(R.string.checklist_done),
                    style = McTextStyles.caption,
                    color = colors.textTertiary,
                )
            } else {
                Icon(
                    imageVector = Icons.Outlined.ChevronRight,
                    contentDescription = null,
                    tint = colors.textTertiary,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}
