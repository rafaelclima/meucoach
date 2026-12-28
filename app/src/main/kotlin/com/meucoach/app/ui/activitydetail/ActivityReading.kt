package com.meucoach.app.ui.activitydetail

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.meucoach.core.designsystem.component.McCard
import com.meucoach.core.designsystem.component.McCardVariant
import com.meucoach.core.designsystem.theme.McTextStyles
import com.meucoach.core.designsystem.theme.McTheme
import com.meucoach.core.domain.feedback.SessionComparison
import com.meucoach.core.domain.feedback.SessionComparisonKind
import com.meucoach.core.domain.insights.ActivityInsight
import com.meucoach.core.domain.insights.ActivityInsightTone
import com.meucoach.core.model.ActivityLap
import java.time.LocalDate

/** One deterministic line of the unified run reading (ADR 0102). */
internal data class ActivityReadingLine(val text: String, val tone: ActivityInsightTone? = null)

/** Next planned session of the activity week, shown when the reading has room (PRD-05). */
data class NextPlanStep(val date: LocalDate, val title: String, val isRest: Boolean)

private const val MAX_COMPARISON_READING_NOTES = 2
private const val MAX_INSIGHTS_READING = 2
private const val MAX_READING_LINES = 3

/**
 * Builds the single top-of-detail reading from already-computed domain data.
 *
 * Linked runs contribute one comparison line (summary, or the first factual
 * notes when there are differences); free runs contribute nothing — the
 * comparison card already labels them, and the detail never invents praise.
 * Each insight is one observation line. Total lines stay within 1–3.
 */
internal fun activityReadingLines(
    comparison: SessionComparison?,
    insights: List<ActivityInsight>,
    laps: List<ActivityLap> = emptyList(),
    nextPlanStep: NextPlanStep? = null,
): List<ActivityReadingLine> = buildList {
    comparison?.let(::comparisonReadingLine)?.let { line ->
        add(ActivityReadingLine(text = line))
    }
    insights.take(MAX_INSIGHTS_READING).forEach { insight ->
        add(ActivityReadingLine(text = insight.message, tone = insight.tone))
    }
    if (size < MAX_READING_LINES) {
        splitSummary(laps, splitHighlights(laps))?.let { summary ->
            add(ActivityReadingLine(text = summary))
        }
    }
    if (size < MAX_READING_LINES) {
        nextPlanStep?.let { step ->
            val label = if (step.isRest) "Descanso" else step.title
            add(ActivityReadingLine(text = "Próximo do plano: ${formatPlanDate(step.date)} · $label"))
        }
    }
}

/** One short factual line for a linked comparison; null for free runs. */
internal fun comparisonReadingLine(comparison: SessionComparison): String? {
    if (comparison.kind == SessionComparisonKind.FREE_RUN) return null
    comparisonSummary(comparison)?.let { return it }
    val notes = comparisonNotes(comparison)
    if (notes.isEmpty()) return null
    val visible = notes.take(MAX_COMPARISON_READING_NOTES)
    val omitted = if (notes.size > MAX_COMPARISON_READING_NOTES) " · …" else ""
    return visible.joinToString(" · ") + omitted
}

@Composable
internal fun ActivityReadingCard(lines: List<ActivityReadingLine>, modifier: Modifier = Modifier) {
    if (lines.isEmpty()) return
    val colors = McTheme.colors
    McCard(
        variant = McCardVariant.INSET,
        modifier = modifier.testTag("activity-reading"),
    ) {
        Text(
            text = "LEITURA DA CORRIDA",
            style = McTextStyles.overline,
            color = colors.textTertiary,
            modifier = Modifier.semantics { heading() },
        )
        Spacer(modifier = Modifier.height(8.dp))
        lines.forEachIndexed { index, line ->
            if (index > 0) Spacer(modifier = Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.Top) {
                Box(
                    modifier = Modifier
                        .padding(top = 7.dp)
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(readingToneColor(line.tone)),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = line.text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textPrimary,
                )
            }
        }
    }
}

@Composable
private fun readingToneColor(tone: ActivityInsightTone?): Color {
    val colors = McTheme.colors
    return when (tone) {
        ActivityInsightTone.POSITIVE -> colors.success
        ActivityInsightTone.NEUTRAL -> colors.cyan
        ActivityInsightTone.WARNING -> colors.warning
        null -> colors.textTertiary
    }
}
