package com.meucoach.app.ui.activitydetail

import androidx.compose.foundation.background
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.DirectionsRun
import androidx.compose.material.icons.automirrored.outlined.DirectionsWalk
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Route
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.meucoach.core.designsystem.component.McCard
import com.meucoach.core.designsystem.component.McCardVariant
import com.meucoach.core.designsystem.component.McConfidenceBadge
import com.meucoach.core.designsystem.component.McDivider
import com.meucoach.core.designsystem.component.McPrimaryButton
import com.meucoach.core.designsystem.component.McStarRating
import com.meucoach.core.designsystem.theme.McTextStyles
import com.meucoach.core.designsystem.theme.McTheme
import com.meucoach.core.domain.prescription.WorkoutType
import com.meucoach.core.model.DataConfidence

/**
 * Adherence card (ADR 0110): fixed overline, the stars always beside their
 * band label, at most three factual positives and one point of attention.
 * The whole card is a single merged TalkBack node; the confidence badge stays
 * visual only because the merged description already carries its label.
 */
@Composable
internal fun WorkoutFeedbackCard(
    feedback: WorkoutFeedbackUi,
    modifier: Modifier = Modifier,
    celebrating: Boolean = false,
    onOpenActivity: (() -> Unit)? = null,
) {
    if (!feedback.showStarsCard) return
    val colors = McTheme.colors
    val largeText = LocalDensity.current.fontScale >= 1.5f
    McCard(
        variant = if (celebrating) McCardVariant.ELEVATED else McCardVariant.DEFAULT,
        modifier = modifier.testTag("workout-feedback-card"),
    ) {
        Column(
            modifier = Modifier.semantics(mergeDescendants = true) {
                contentDescription = feedback.accessibilityText()
            },
        ) {
            Row(verticalAlignment = Alignment.Top) {
                Icon(
                    imageVector = feedback.workoutType.icon(),
                    contentDescription = null,
                    tint = colors.accentText,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "ADERÊNCIA AO PLANO",
                        style = McTextStyles.overline,
                        color = colors.textTertiary,
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = feedback.workoutTypeLabel,
                        style = McTextStyles.caption,
                        color = colors.textSecondary,
                    )
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = feedback.headline,
                style = MaterialTheme.typography.titleLarge,
                color = colors.textPrimary,
                modifier = Modifier.semantics { heading() },
            )
            Spacer(modifier = Modifier.height(10.dp))
            if (largeText) {
                Column {
                    McStarRating(
                        rating = feedback.stars,
                        animateFill = celebrating,
                    )
                    if (feedback.bandLabel.isNotBlank()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = feedback.bandLabel,
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary,
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.Start) {
                        McConfidenceBadge(
                            confidence = feedback.confidence,
                            owner = "Leitura",
                            modifier = Modifier.clearAndSetSemantics {},
                        )
                    }
                }
            } else {
                // The badge gets its own line: stars + band + badge on one row
                // squeezed the band label to one character per line.
                Column {
                    if (feedback.stars != null || feedback.bandLabel.isNotBlank()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            McStarRating(
                                rating = feedback.stars,
                                animateFill = celebrating,
                            )
                            if (feedback.bandLabel.isNotBlank()) {
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = feedback.bandLabel,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.textSecondary,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        McConfidenceBadge(
                            confidence = feedback.confidence,
                            owner = "Leitura",
                            modifier = Modifier.clearAndSetSemantics {},
                        )
                    }
                }
            }
            if (feedback.positives.isNotEmpty() || feedback.attention != null) {
                Spacer(modifier = Modifier.height(14.dp))
                McDivider()
                Spacer(modifier = Modifier.height(12.dp))
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    feedback.positives.forEach { positive ->
                        BulletRow(text = positive, dotColor = colors.success)
                    }
                    feedback.attention?.let { attention ->
                        BulletRow(text = attention, dotColor = colors.warning)
                    }
                }
            }
            feedback.confidenceNote?.let { note ->
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = note,
                    style = McTextStyles.caption,
                    color = colors.textTertiary,
                )
            }
            if (celebrating && onOpenActivity != null) {
                Spacer(modifier = Modifier.height(16.dp))
                McPrimaryButton(
                    text = "Ver a corrida",
                    onClick = onOpenActivity,
                    minHeight = 48.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("workout-feedback-open-activity"),
                )
            }
        }
    }
}

@Composable
private fun BulletRow(text: String, dotColor: Color) {
    Row(verticalAlignment = Alignment.Top) {
        Box(
            modifier = Modifier
                .padding(top = 7.dp)
                .size(6.dp)
                .clip(CircleShape)
                .background(dotColor),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
            color = McTheme.colors.textPrimary,
        )
    }
}

private fun WorkoutType?.icon(): ImageVector = when (this) {
    WorkoutType.EASY -> Icons.AutoMirrored.Outlined.DirectionsRun
    WorkoutType.QUALITY -> Icons.Outlined.Bolt
    WorkoutType.LONG -> Icons.Outlined.Route
    WorkoutType.REST -> Icons.AutoMirrored.Outlined.DirectionsWalk
    null -> Icons.AutoMirrored.Outlined.DirectionsRun
}

private fun WorkoutFeedbackUi.accessibilityText(): String {
    val confidenceLabel = when (confidence) {
        DataConfidence.HIGH -> "confiança alta"
        DataConfidence.MEDIUM -> "confiança média"
        DataConfidence.LOW -> "confiança baixa"
    }
    val starsPart = stars?.let { "Nota de aderência: $it de 5 estrelas." }
        ?: "Aderência ao plano: sem estrelas."
    return buildList {
        add(starsPart)
        if (bandLabel.isNotBlank()) add(bandLabel + ".")
        add(headline)
        addAll(positives)
        attention?.let { add("Ponto de atenção: $it") }
        confidenceNote?.let(::add)
        add("Leitura, $confidenceLabel.")
    }.joinToString(" ")
}
