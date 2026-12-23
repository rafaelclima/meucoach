package com.meucoach.app.ui.coach

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.meucoach.core.designsystem.theme.McTheme

/**
 * Deterministic attachment rendered beside the Coach Livre answer (CL-06).
 *
 * Presentation only: every number comes from the motor through the existing
 * deterministic cards/labels — the attachment never becomes a source of
 * speech and the model answer beside it is the only prose. `Empty` is an
 * honest absence (never an empty card pretending data); `Error` offers a
 * 48 dp retry of the deterministic load only.
 */
@Composable
internal fun CoachLivreAttachmentRow(
    attachment: CoachLivreAttachmentState,
    onRetryAttachment: () -> Unit,
    onOpenRun: (String) -> Unit,
    onToday: () -> Unit,
    onTrends: () -> Unit,
    onAnalyzeLastRun: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.padding(top = 6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        when (attachment) {
            is CoachLivreAttachmentState.Loading -> {
                CoachAttachment(testTag = "coach-livre-attachment-loading") {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = McTheme.colors.accent,
                        )
                        Text(
                            text = CoachLivreAttachmentCopy.loadingTitle(attachment.kind),
                            style = MaterialTheme.typography.bodyMedium,
                            color = McTheme.colors.textSecondary,
                        )
                    }
                }
            }

            is CoachLivreAttachmentState.ReadyExplainWeek -> {
                CoachAttachment(testTag = "coach-livre-attachment-explain") {
                    Text(
                        text = "Sua semana",
                        style = MaterialTheme.typography.titleSmall,
                        color = McTheme.colors.textPrimary,
                        modifier = Modifier.semantics { heading() },
                    )
                    CoachBubbles.split(attachment.plan.rationale).forEach { bubble ->
                        Text(
                            text = bubble,
                            style = MaterialTheme.typography.bodyMedium,
                            color = McTheme.colors.textSecondary,
                        )
                    }
                    if (attachment.plan.weeklyMinutes > 0) {
                        Text(
                            text = "${attachment.plan.weeklyMinutes} min planejados na semana.",
                            style = MaterialTheme.typography.bodySmall,
                            color = McTheme.colors.textTertiary,
                        )
                    }
                }
            }

            is CoachLivreAttachmentState.ReadyReviewWeek -> {
                CoachReviewCard(review = attachment.review, state = CoachReviewState.Unavailable)
            }

            is CoachLivreAttachmentState.ReadyLastRun -> {
                CoachRunAnalysisCard(
                    state = attachment.cardState,
                    onOpenActivity = onOpenRun,
                    onToday = onToday,
                    onAdjust = {},
                    onRetry = {},
                    deterministicOnly = true,
                )
            }

            is CoachLivreAttachmentState.ReadyApplyToday -> {
                CoachApplyWorkoutCard(
                    state = attachment.cardState,
                    onToday = onToday,
                    onAnalyzeLastRun = onAnalyzeLastRun,
                    onRetry = {},
                    deterministicOnly = true,
                )
            }

            is CoachLivreAttachmentState.ReadyProgress -> {
                CoachProgressCard(
                    state = attachment.progressState,
                    onRetry = onRetryAttachment,
                    onTrends = onTrends,
                )
            }

            is CoachLivreAttachmentState.Empty -> {
                CoachAttachment(testTag = "coach-livre-attachment-empty") {
                    Text(
                        text = attachment.copy,
                        style = MaterialTheme.typography.bodyMedium,
                        color = McTheme.colors.textSecondary,
                        modifier = Modifier.testTag("coach-livre-attachment-empty-copy"),
                    )
                }
            }

            is CoachLivreAttachmentState.Error -> {
                CoachAttachment(testTag = "coach-livre-attachment-error") {
                    Text(
                        text = attachment.copy,
                        style = MaterialTheme.typography.bodyMedium,
                        color = McTheme.colors.textSecondary,
                    )
                    TextButton(
                        onClick = onRetryAttachment,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("coach-livre-attachment-retry"),
                    ) {
                        Text(text = "Tentar de novo", color = McTheme.colors.accentText)
                    }
                }
            }
        }
    }
}
