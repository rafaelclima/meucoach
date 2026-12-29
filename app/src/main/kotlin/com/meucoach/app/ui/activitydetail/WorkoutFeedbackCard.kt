package com.meucoach.app.ui.activitydetail

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.DirectionsRun
import androidx.compose.material.icons.automirrored.outlined.DirectionsWalk
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Route
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import com.meucoach.core.designsystem.component.McPrimaryButton
import com.meucoach.core.designsystem.component.McStarRating
import com.meucoach.core.designsystem.theme.McShapes
import com.meucoach.core.designsystem.theme.McTextStyles
import com.meucoach.core.designsystem.theme.McTheme
import com.meucoach.core.domain.prescription.WorkoutType
import com.meucoach.core.model.DataConfidence

private const val ATTENTION_BORDER_ALPHA = 0.35f

/**
 * Adherence card (ADR 0111): fixed overline, the stars always beside their
 * band label, at most three factual positives and one point of attention.
 * The whole card is a single merged TalkBack node; the confidence badge stays
 * visual only because the merged description already carries its label.
 *
 * Layout reads as a result block: compact header (icon capsule + overline/type
 * + confidence), hero with stars and band as title, matched metrics grouped in
 * an inset surface with success checks, the single attention point in its own
 * inset row with a warning icon, and the confidence note as quiet fine print.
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
            FeedbackHeader(feedback = feedback, largeText = largeText)
            Spacer(modifier = Modifier.height(18.dp))
            FeedbackHero(feedback = feedback, celebrating = celebrating)
            val hasPositives = feedback.positives.isNotEmpty()
            if (hasPositives) {
                Spacer(modifier = Modifier.height(16.dp))
                EvidenceSurface(borderColor = colors.borderSubtle) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        feedback.positives.forEach { positive ->
                            EvidenceRow(
                                text = positive,
                                icon = Icons.Outlined.CheckCircle,
                                iconTint = colors.success,
                            )
                        }
                    }
                }
            }
            feedback.attention?.let { attention ->
                Spacer(modifier = Modifier.height(if (hasPositives) 10.dp else 16.dp))
                EvidenceSurface(borderColor = colors.warning.copy(alpha = ATTENTION_BORDER_ALPHA)) {
                    EvidenceRow(
                        text = attention,
                        icon = Icons.Outlined.WarningAmber,
                        iconTint = colors.warning,
                    )
                }
            }
            feedback.confidenceNote?.let { note ->
                Spacer(modifier = Modifier.height(12.dp))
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
private fun FeedbackHeader(feedback: WorkoutFeedbackUi, largeText: Boolean) {
    val colors = McTheme.colors
    Row(verticalAlignment = Alignment.Top) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(McShapes.small)
                .background(colors.accentSoft),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = feedback.workoutType.icon(),
                contentDescription = null,
                tint = colors.accentText,
                modifier = Modifier.size(20.dp),
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "ADERÊNCIA AO PLANO",
                style = McTextStyles.overline,
                color = colors.textTertiary,
            )
            Spacer(modifier = Modifier.height(2.dp))
            if (largeText) {
                Text(
                    text = feedback.workoutTypeLabel,
                    style = McTextStyles.caption,
                    color = colors.textSecondary,
                )
                Spacer(modifier = Modifier.height(6.dp))
                McConfidenceBadge(
                    confidence = feedback.confidence,
                    owner = "Leitura",
                    modifier = Modifier.clearAndSetSemantics {},
                )
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = feedback.workoutTypeLabel,
                        style = McTextStyles.caption,
                        color = colors.textSecondary,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    McConfidenceBadge(
                        confidence = feedback.confidence,
                        owner = "Leitura",
                        modifier = Modifier.clearAndSetSemantics {},
                    )
                }
            }
        }
    }
}

@Composable
private fun FeedbackHero(feedback: WorkoutFeedbackUi, celebrating: Boolean) {
    val colors = McTheme.colors
    val hasBand = feedback.bandLabel.isNotBlank()
    val title = if (hasBand) feedback.bandLabel else feedback.headline
    val supporting = if (
        hasBand &&
        feedback.headline.isNotBlank() &&
        feedback.headline != feedback.bandLabel
    ) {
        feedback.headline
    } else {
        null
    }
    Column {
        if (feedback.stars != null) {
            McStarRating(
                rating = feedback.stars,
                animateFill = celebrating,
                starSize = 36.dp,
            )
            Spacer(modifier = Modifier.height(10.dp))
        }
        if (title.isNotBlank()) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = colors.textPrimary,
                modifier = Modifier.semantics { heading() },
            )
        }
        supporting?.let { line ->
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = line,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary,
            )
        }
    }
}

@Composable
private fun EvidenceSurface(borderColor: Color, content: @Composable () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = McShapes.medium,
        color = McTheme.colors.surfaceInset,
        contentColor = McTheme.colors.textPrimary,
        border = BorderStroke(1.dp, borderColor),
    ) {
        Box(modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp)) {
            content()
        }
    }
}

@Composable
private fun EvidenceRow(text: String, icon: ImageVector, iconTint: Color) {
    Row(verticalAlignment = Alignment.Top) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier
                .padding(top = 1.dp)
                .size(18.dp),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
            color = McTheme.colors.textPrimary,
            modifier = Modifier.weight(1f),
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
