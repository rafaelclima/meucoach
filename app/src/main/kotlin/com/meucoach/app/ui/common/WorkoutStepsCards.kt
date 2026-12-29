package com.meucoach.app.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.DirectionsRun
import androidx.compose.material.icons.automirrored.outlined.DirectionsWalk
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.Thermostat
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.meucoach.core.designsystem.component.McCard
import com.meucoach.core.designsystem.component.McCardVariant
import com.meucoach.core.designsystem.theme.McTextStyles
import com.meucoach.core.designsystem.theme.McTheme
import com.meucoach.core.domain.prescription.WorkoutStepDescriptor
import com.meucoach.core.domain.prescription.WorkoutStepKind

/**
 * The workout steps as one reading card per stage, in prescription order.
 *
 * Pure presentation of the domain [WorkoutStepDescriptor] projection: a
 * repetition block is a single card showing one work/recovery cycle
 * ("3a/3b"), never N×2 lines, and scrolling/starting a session stays with
 * the caller (cards are not clickable). An empty list renders nothing,
 * mirroring a briefing without a shape.
 */
@Composable
internal fun WorkoutStepsCards(
    steps: List<WorkoutStepDescriptor>,
    modifier: Modifier = Modifier,
    testTagPrefix: String = "workout-step",
) {
    if (steps.isEmpty()) return
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        steps.forEachIndexed { index, step ->
            WorkoutStepCard(
                step = step,
                number = index + 1,
                total = steps.size,
                modifier = Modifier.testTag("$testTagPrefix-$index"),
            )
        }
    }
}

@Composable
private fun WorkoutStepCard(step: WorkoutStepDescriptor, number: Int, total: Int, modifier: Modifier = Modifier) {
    val colors = McTheme.colors
    McCard(
        variant = McCardVariant.INSET,
        modifier = modifier.semantics(mergeDescendants = true) {
            heading()
            contentDescription = stepAccessibilityText(step, number, total)
        },
    ) {
        Row(
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            StepNumberBadge(number = number)
            Icon(
                imageVector = stepIcon(step),
                contentDescription = null,
                tint = colors.textSecondary,
                modifier = Modifier.size(20.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = step.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.textPrimary,
                )
                Spacer(modifier = Modifier.height(4.dp))
                if (step.repetitions == null) {
                    Text(
                        text = step.detail,
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary,
                    )
                    metadadoLabel(step)?.let { metadado ->
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = metadado,
                            style = McTextStyles.caption,
                            color = colors.textSecondary,
                        )
                    }
                } else {
                    RepetitionCycle(step = step, number = number)
                }
                step.note?.let { note ->
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = note,
                        style = McTextStyles.caption,
                        color = colors.textSecondary,
                    )
                }
            }
            Text(
                text = stepDurationLabel(step.durationSec),
                style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                color = colors.textPrimary,
            )
        }
    }
}

@Composable
private fun RepetitionCycle(step: WorkoutStepDescriptor, number: Int) {
    val colors = McTheme.colors
    val rail = colors.borderStrong
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Column(
            modifier = Modifier
                .drawBehind {
                    drawLine(
                        color = rail,
                        start = Offset(0f, 0f),
                        end = Offset(0f, size.height),
                        strokeWidth = 2.dp.toPx(),
                    )
                }
                .padding(start = 12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            step.children.forEachIndexed { childIndex, child ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = childMarker(number, childIndex),
                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                        color = colors.textSecondary,
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = child.detail,
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textPrimary,
                        )
                        metadadoLabel(child)?.let { metadado ->
                            Text(
                                text = metadado,
                                style = McTextStyles.caption,
                                color = colors.textSecondary,
                            )
                        }
                    }
                }
            }
        }
        Text(
            text = repeatCycleText(step, number),
            style = McTextStyles.caption,
            color = colors.textTertiary,
        )
    }
}

@Composable
private fun StepNumberBadge(number: Int) {
    val colors = McTheme.colors
    Box(
        modifier = Modifier
            .size(28.dp)
            .border(1.dp, colors.borderStrong, CircleShape)
            .background(colors.surface, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = "$number",
            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
            color = colors.textPrimary,
        )
    }
}

private fun stepIcon(step: WorkoutStepDescriptor): ImageVector = if (step.repetitions != null) {
    Icons.Outlined.Repeat
} else {
    when (step.kind) {
        WorkoutStepKind.WARMUP, WorkoutStepKind.COOLDOWN -> Icons.Outlined.Thermostat

        WorkoutStepKind.WORK,
        WorkoutStepKind.RECOVERY,
        WorkoutStepKind.EASY_REMAINING,
        -> Icons.AutoMirrored.Outlined.DirectionsRun

        WorkoutStepKind.STRIDES -> Icons.Outlined.Bolt

        WorkoutStepKind.RACE_PACE -> Icons.Outlined.Flag

        WorkoutStepKind.WALK -> Icons.AutoMirrored.Outlined.DirectionsWalk
    }
}

private fun childMarker(number: Int, childIndex: Int): String = "$number${'a' + childIndex}"

private fun repeatCycleText(step: WorkoutStepDescriptor, number: Int): String {
    val first = childMarker(number, 0)
    val range = if (step.children.size > 1) "$first–${childMarker(number, step.children.lastIndex)}" else first
    return "Repetir o ciclo $range até completar ${step.repetitions}×."
}

private fun stepAccessibilityText(step: WorkoutStepDescriptor, number: Int, total: Int): String = buildString {
    append("Etapa $number de $total: ${step.title}.")
    if (step.repetitions == null) {
        append(" ${step.detail}")
        metadadoLabel(step)?.let { metadado -> append(" $metadado.") }
        append(" Duração: ${stepDurationLabel(step.durationSec)}.")
    } else {
        step.children.forEachIndexed { childIndex, child ->
            append(" ${childMarker(number, childIndex)}: ${child.detail}")
            metadadoLabel(child)?.let { metadado -> append(" $metadado.") }
        }
        append(" ${repeatCycleText(step, number)}")
        append(" Duração total: ${stepDurationLabel(step.durationSec)}.")
    }
    step.note?.let { note -> append(" Nota: $note") }
}

/** Distance/pace line of a step, or null when neither was resolved (ADR 0113). */
private fun metadadoLabel(step: WorkoutStepDescriptor): String? {
    val parts = listOfNotNull(
        step.distanceMeters?.let(::formatStepDistance),
        step.paceLabel?.let { pace -> "ritmo $pace" },
    )
    return parts.takeIf { it.isNotEmpty() }?.joinToString(" · ")
}

/** Same short shape the briefing sentences already use ("800 m", "1,5 km"). */
internal fun formatStepDistance(meters: Int): String {
    if (meters < 1_000) return "$meters m"
    val kmText = String.format(java.util.Locale.US, "%.3f", meters / 1_000.0)
        .trimEnd('0')
        .trimEnd('.')
    return "${kmText.replace('.', ',')} km"
}

/** Same short shape the briefing sentences already use ("10 min", "20 s"). */
private fun stepDurationLabel(seconds: Int): String {
    if (seconds < 60) return "$seconds s"
    val minutes = seconds / 60
    val rest = seconds % 60
    return if (rest == 0) "$minutes min" else "$minutes min ${rest}s"
}
