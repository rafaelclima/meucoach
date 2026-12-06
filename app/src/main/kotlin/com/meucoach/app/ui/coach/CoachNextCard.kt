package com.meucoach.app.ui.coach

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.meucoach.core.designsystem.component.McPrimaryButton
import com.meucoach.core.designsystem.component.McSecondaryButton
import com.meucoach.core.designsystem.theme.McTextStyles
import com.meucoach.core.designsystem.theme.McTheme
import com.meucoach.core.domain.coach.CoachNextSubject
import com.meucoach.core.domain.prescription.PrescriptionAdjustment
import com.meucoach.core.domain.prescription.QualityBlockReason
import com.meucoach.core.domain.prescription.WorkoutType

/**
 * Today's plan as a compact chat attachment (PRD_COACH_CHAT v4).
 *
 * The headline follows the persisted prescription when one exists, a race
 * needs no artificial session, and the motive appears only when the day was
 * adjusted or blocked. Readiness scores and the original plan stay in the
 * Hoje screen; the Coach keeps one title, one duration, one motive and one
 * action.
 */
@Composable
internal fun CoachNextCard(
    state: CoachNextUiState,
    onRetry: () -> Unit,
    onCheckIn: () -> Unit = {},
    onToday: () -> Unit = {},
    onProfile: () -> Unit = {},
    onCalibration: () -> Unit = {},
    onImport: () -> Unit = {},
    onApply: () -> Unit = {},
    showApply: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val colors = McTheme.colors
    when (state) {
        CoachNextUiState.Hidden -> Unit

        CoachNextUiState.Loading -> {
            CoachAttachment(testTag = "coach-next-loading", modifier = modifier) {
                Text(
                    text = "Consultando seu plano…",
                    style = McTextStyles.caption,
                    color = colors.textTertiary,
                )
            }
        }

        CoachNextUiState.Onboarding -> {
            CoachAttachment(testTag = "coach-next-onboarding", modifier = modifier) {
                Text(
                    text = "Monte seu plano para começar",
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.textPrimary,
                )
                Text(
                    text = "Complete perfil e disponibilidade, importe um treino ou faça a calibração. " +
                        "O próximo treino aparece aqui.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary,
                )
                McPrimaryButton(
                    text = "Abrir perfil",
                    onClick = onProfile,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("coach-onboarding-profile"),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    McSecondaryButton(
                        text = "Calibrar",
                        onClick = onCalibration,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("coach-onboarding-calibration"),
                    )
                    McSecondaryButton(
                        text = "Importar",
                        onClick = onImport,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("coach-onboarding-import"),
                    )
                }
            }
        }

        CoachNextUiState.Empty -> Unit

        is CoachNextUiState.Error -> {
            CoachAttachment(testTag = "coach-next-error", modifier = modifier) {
                Text(
                    text = state.reason,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary,
                )
                McSecondaryButton(
                    text = "Tentar de novo",
                    onClick = onRetry,
                    modifier = Modifier.testTag("coach-next-retry"),
                )
            }
        }

        is CoachNextUiState.Ready -> {
            ReadyCard(
                state = state,
                onCheckIn = onCheckIn,
                onToday = onToday,
                onApply = onApply,
                showApply = showApply,
                modifier = modifier,
            )
        }
    }
}

@Composable
private fun ReadyCard(
    state: CoachNextUiState.Ready,
    onCheckIn: () -> Unit,
    onToday: () -> Unit,
    onApply: () -> Unit,
    showApply: Boolean,
    modifier: Modifier,
) {
    val colors = McTheme.colors
    val context = state.context
    val restDay = context.todaySession?.type == WorkoutType.REST ||
        context.prescription?.adjustment == PrescriptionAdjustment.REST ||
        context.prescription?.prescribedType == WorkoutType.REST
    val needsCheckIn = context.isToday &&
        context.subject !is CoachNextSubject.Race &&
        !restDay &&
        (
            !context.hasCheckIn ||
                context.prescription?.qualityBlockReason == QualityBlockReason.SUBJECTIVE_MISSING
            )
    val actionLabel = when {
        context.subject is CoachNextSubject.Race -> "Ver no Hoje"
        context.isToday -> "Ver como correr hoje"
        else -> "Ver o plano"
    }
    CoachAttachment(testTag = "coach-next-card", modifier = modifier) {
        Text(
            text = CoachNextLabels.headline(context),
            style = MaterialTheme.typography.titleSmall,
            color = colors.textPrimary,
        )
        CoachNextLabels.motiveLine(context)?.let { motive ->
            Text(
                text = motive,
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary,
                modifier = Modifier.testTag("coach-next-motive"),
            )
        }
        if (needsCheckIn) {
            McPrimaryButton(
                text = "Fazer check-in",
                onClick = onCheckIn,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("coach-next-checkin"),
            )
        }
        if (canApply(showApply, context)) {
            if (needsCheckIn) {
                McSecondaryButton(
                    text = "Como aplicar",
                    onClick = onApply,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("coach-next-apply"),
                )
            } else {
                McPrimaryButton(
                    text = "Como aplicar",
                    onClick = onApply,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("coach-next-apply"),
                )
            }
        }
        if (!needsCheckIn) {
            TextButton(
                onClick = onToday,
                modifier = Modifier.testTag("coach-next-today"),
            ) {
                Text(text = actionLabel, color = colors.accentText)
            }
        }
    }
}

private fun canApply(showApply: Boolean, context: com.meucoach.app.coach.CoachNextContext): Boolean {
    if (!showApply) return false
    if (!context.isToday) return false
    val prescription = context.prescription ?: return false
    if (prescription.isRest) return false
    val status = context.todaySession?.status
    return status != com.meucoach.core.domain.prescription.SessionStatus.DONE &&
        status != com.meucoach.core.domain.prescription.SessionStatus.CLOSED
}
