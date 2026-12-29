package com.meucoach.app.ui.today

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.meucoach.app.ui.activitydetail.workoutFeedbackUi
import com.meucoach.core.designsystem.component.McCallout
import com.meucoach.core.designsystem.component.McCalloutTone
import com.meucoach.core.designsystem.component.McCard
import com.meucoach.core.designsystem.component.McCompactPill
import com.meucoach.core.designsystem.component.McConfidenceBadge
import com.meucoach.core.designsystem.component.McDivider
import com.meucoach.core.designsystem.component.McPrimaryButton
import com.meucoach.core.designsystem.component.McSecondaryButton
import com.meucoach.core.designsystem.component.McStarRating
import com.meucoach.core.designsystem.component.McStatusLabel
import com.meucoach.core.designsystem.component.McTextButton
import com.meucoach.core.designsystem.theme.McColors
import com.meucoach.core.designsystem.theme.McTextStyles
import com.meucoach.core.designsystem.theme.McTheme
import com.meucoach.core.domain.feedback.WorkoutFeedback
import com.meucoach.core.domain.prescription.PrescriptionAdjustment
import com.meucoach.core.domain.prescription.SessionStatus
import com.meucoach.core.model.CompletionEvidence
import java.util.Locale

@Composable
internal fun NextWorkoutCard(
    workout: WorkoutUi,
    prescription: com.meucoach.core.domain.prescription.DailyPrescription?,
    briefing: com.meucoach.core.domain.briefing.SessionBriefing?,
    session: com.meucoach.core.domain.prescription.PlannedSession?,
    execution: TodayExecutionUi?,
    canComplete: Boolean,
    canCorrectManual: Boolean,
    completionMessage: String?,
    /** A downgraded quality restored before done (ADR 0044 §2.5); shows the "Atualizado" note. */
    qualityRestored: Boolean = false,
    recovery: RecoveryUi? = null,
    onSwapClick: () -> Unit,
    onStartClick: () -> Unit,
    onCompleteClick: () -> Unit,
    onCorrectClick: () -> Unit,
    onConsumeMessage: () -> Unit,
    onWhyClick: () -> Unit,
    onBriefingClick: () -> Unit,
    onActivityClick: (String) -> Unit,
    onCoachClick: () -> Unit = {},
    heatOverrideAvailable: Boolean = false,
    heatOverridden: Boolean = false,
    heatForecastHourLabel: String? = null,
    onTreadmillOverride: (Boolean) -> Unit = {},
    lowImpactOfferDate: java.time.LocalDate? = null,
    lowImpactAccepted: Boolean = false,
    onAcceptLowImpact: () -> Unit = {},
    onDeclineLowImpact: () -> Unit = {},
    onUndoLowImpact: () -> Unit = {},
    weatherForecast: TodayWeatherUi.Forecast? = null,
    onWeatherHourlyClick: () -> Unit = {},
    onCorrectNoPlanManual: (Int, Int) -> Unit = { _, _ -> },
    /** Adherence grade of today's done session (ADR 0111); the done line shows only with stars. */
    workoutFeedback: WorkoutFeedback? = null,
) {
    val colors = McTheme.colors
    val stackAtLargeFont = LocalDensity.current.fontScale >= 1.5f
    val doneByPlannedSession = session?.status == SessionStatus.DONE
    // NO_PLAN concluído manualmente (Onda 4b): sem sessão no plano, o VM monta
    // `execution` da órfã `noplan-<hoje>`; o done vale só com a tríade prescrição
    // NO_PLAN + execução presente + nenhuma sessão hoje. Reuso sem campo novo no
    // UiState: a proveniência já está nesses três valores que o card recebe.
    val noPlanDone = session == null &&
        prescription?.adjustment == PrescriptionAdjustment.NO_PLAN &&
        execution != null
    val done = doneByPlannedSession || noPlanDone
    val closed = session?.status == SessionStatus.CLOSED
    val hasPlannedSession = session?.status == SessionStatus.PLANNED
    val adjusted = prescription?.differsFromPlan == true && !done && !closed
    // C4-31 (ADR 0044 §2.5): the day confirms again only before done/closed;
    // history never shows the "Atualizado" note.
    val restored = qualityRestored && !done && !closed
    val status = when {
        done -> WorkoutStatusUi("Concluído", colors.success, "today-done-badge")

        closed -> WorkoutStatusUi(
            session?.let(::sessionStatusLabel) ?: "Encerrado",
            colors.warning,
            "today-closed-badge",
        )

        adjusted -> WorkoutStatusUi("Ajustado", colors.warning, "prescription-adjusted")

        prescription?.adjustment == PrescriptionAdjustment.NO_PLAN ->
            WorkoutStatusUi("Sugestão sem plano", colors.textSecondary, "today-noplan-badge")

        else -> null
    }
    var correctNoPlanOpen by remember { mutableStateOf(false) }
    val zone = workout.zone.takeUnless { it.isBlank() || it == "—" }
    val zoneChip = zone?.let { zoneChipText(it, workout.rpe) }
    McCard(modifier = Modifier.testTag("today-workout-card")) {
        Text(
            text = "TREINO DE HOJE",
            style = McTextStyles.overline,
            color = colors.textTertiary,
            modifier = Modifier.semantics { heading() },
        )
        recovery?.let { info ->
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Recuperação após a prova · dia ${info.dayOfWindow} de ${info.totalDays} " +
                    "· até ${RECOVERY_DATE.format(info.until)}",
                style = McTextStyles.caption,
                color = colors.textSecondary,
                modifier = Modifier.testTag("today-recovery"),
            )
        }
        when {
            done -> {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = todayDoneNote(
                        if (noPlanDone) CompletionEvidence.MANUAL else session?.completionEvidence,
                    ),
                    style = McTextStyles.caption,
                    color = colors.textSecondary,
                    modifier = Modifier.testTag("today-done-note"),
                )
            }

            closed -> {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Este dia foi encerrado. O card fica como registro do que estava planejado.",
                    style = McTextStyles.caption,
                    color = colors.textSecondary,
                    modifier = Modifier.testTag("today-closed-note"),
                )
            }
        }
        if (restored) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Atualizado: com o check-in, a qualidade foi liberada.",
                style = McTextStyles.caption,
                color = colors.success,
                modifier = Modifier.testTag("quality-restored-note"),
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = workout.title,
            style = MaterialTheme.typography.headlineMedium,
            color = colors.textPrimary,
            modifier = Modifier
                .testTag("today-workout-title")
                .semantics { heading() },
        )
        // Confiança visível da prescrição do dia (M3), ao lado do selo de status;
        // sem prescrição não há badge.
        val prescriptionConfidence = prescription?.confidence
        if (status != null || prescriptionConfidence != null) {
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                status?.let {
                    McStatusLabel(
                        text = it.label,
                        color = it.color,
                        modifier = Modifier.testTag(it.tag),
                    )
                }
                prescriptionConfidence?.let { confidence ->
                    McConfidenceBadge(
                        confidence = confidence,
                        modifier = Modifier.testTag("today-prescription-confidence-badge"),
                    )
                }
            }
        }
        // UX-HOJE-14: o treino real é o primeiro texto grande do card; o planejado
        // vira contexto secundário ("No lugar de …") abaixo do título e do badge.
        if (adjusted) {
            prescription?.plannedTitle?.let { planned ->
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "No lugar de $planned · ${prescription.plannedDurationMin?.let { "$it min" } ?: "—"}",
                    style = McTextStyles.caption,
                    color = colors.textTertiary,
                    modifier = Modifier.testTag("planned-intent"),
                )
            }
        }
        Spacer(modifier = Modifier.height(14.dp))
        zoneChip?.let {
            val zoneColor = workoutZoneColor(it, colors)
            McCompactPill(
                text = it,
                containerColor = zoneColor.copy(alpha = 0.10f),
                contentColor = zoneColor,
                contentDescription = workoutZoneDescription(it),
                modifier = Modifier.testTag("today-zone-chip"),
            )
            Spacer(modifier = Modifier.height(12.dp))
        }
        if (done) {
            Text(text = "FEITO", style = McTextStyles.overline, color = colors.success)
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = execution?.let(::executionSummary) ?: "Sessão concluída.",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textPrimary,
                modifier = Modifier.testTag("today-execution-summary"),
            )
            // ADR 0111: one summary line with the day's adherence grade; absent
            // or ungraded (no stars) the line simply does not appear.
            workoutFeedback?.stars?.let { starValue ->
                val feedbackUi = workoutFeedbackUi(
                    feedback = workoutFeedback,
                    workoutType = session?.type ?: prescription?.prescribedType,
                )
                if (feedbackUi.showStarsCard) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .testTag("today-done-rating")
                            .semantics(mergeDescendants = true) {
                                contentDescription =
                                    "Nota de aderência: ${starValue.value} de 5 estrelas. ${feedbackUi.bandLabel}."
                            },
                    ) {
                        McStarRating(rating = starValue.value, starSize = 18.dp)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = feedbackUi.bandLabel,
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary,
                        )
                    }
                }
            }
            // Sem sessão planejada (NO_PLAN órfão) não há "planejado" a mostrar:
            // o resumo FEITO e a nota manual bastam; as métricas abaixo são a sugestão.
            if (session != null) {
                Spacer(modifier = Modifier.height(14.dp))
                Text(text = "PLANEJADO", style = McTextStyles.overline, color = colors.textTertiary)
                Spacer(modifier = Modifier.height(8.dp))
            }
        }
        WorkoutMetrics(workout = workout, stackAtLargeFont = stackAtLargeFont)
        if (!done && !closed) {
            Spacer(modifier = Modifier.height(16.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("today-workout-actions"),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                McPrimaryButton(
                    text = "Iniciar",
                    onClick = onStartClick,
                    enabled = workout.canTrain && canComplete && hasPlannedSession,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("today-start-cta"),
                    leadingIcon = Icons.Outlined.PlayArrow,
                )
                if (stackAtLargeFont) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        McSecondaryButton(
                            text = "Trocar",
                            onClick = onSwapClick,
                            enabled = workout.canTrain,
                            minHeight = 48.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("today-swap-cta"),
                        )
                        McTextButton(
                            text = "Já corri",
                            onClick = onCompleteClick,
                            trailingArrow = false,
                            contentColor = colors.textSecondary,
                            enabled = workout.canTrain && canComplete,
                            modifier = Modifier.heightIn(min = 48.dp).testTag("complete-today"),
                        )
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        McSecondaryButton(
                            text = "Trocar",
                            onClick = onSwapClick,
                            enabled = workout.canTrain,
                            minHeight = 48.dp,
                            horizontalPadding = 16.dp,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("today-swap-cta"),
                        )
                        McTextButton(
                            text = "Já corri",
                            onClick = onCompleteClick,
                            trailingArrow = false,
                            contentColor = colors.textSecondary,
                            enabled = workout.canTrain && canComplete,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("complete-today"),
                        )
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        DisclosureLinks(
            done = done,
            closed = closed,
            hasBriefing = briefing != null,
            stackAtLargeFont = stackAtLargeFont,
            onWhyClick = onWhyClick,
            onBriefingClick = onBriefingClick,
        )
        if (!done && !closed && canComplete) {
            if (lowImpactOfferDate != null) {
                Spacer(modifier = Modifier.height(12.dp))
                McCallout(
                    title = "Opção de menor impacto",
                    body = "Mesma duração, ritmo leve ou esteira inclinada. " +
                        "Não conta no volume de corrida — correr como prescrito continua valendo.",
                    tone = McCalloutTone.INFO,
                    modifier = Modifier.testTag("today-low-impact-offer"),
                    action = {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            McSecondaryButton(
                                text = "Caminhar hoje",
                                onClick = onAcceptLowImpact,
                                minHeight = 48.dp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("today-low-impact-accept"),
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End,
                            ) {
                                McTextButton(
                                    text = "Manter corrida",
                                    onClick = onDeclineLowImpact,
                                    trailingArrow = false,
                                    contentColor = colors.textSecondary,
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("today-low-impact-decline"),
                                )
                            }
                        }
                    },
                )
            } else if (lowImpactAccepted) {
                Spacer(modifier = Modifier.height(12.dp))
                McCallout(
                    title = "Caminhada de baixo impacto hoje",
                    body = "Mesma duração, fora do volume de corrida.",
                    tone = McCalloutTone.INFO,
                    modifier = Modifier.testTag("today-low-impact-active"),
                    action = {
                        McTextButton(
                            text = "Voltar ao prescrito",
                            onClick = onUndoLowImpact,
                            trailingArrow = false,
                            contentColor = colors.textSecondary,
                            modifier = Modifier.heightIn(min = 48.dp).testTag("today-low-impact-undo"),
                        )
                    },
                )
            }
        }
        weatherForecast?.let { forecast ->
            Spacer(modifier = Modifier.height(12.dp))
            McDivider()
            Spacer(modifier = Modifier.height(10.dp))
            if (stackAtLargeFont) {
                Column(
                    modifier = Modifier.fillMaxWidth().testTag("today-weather-line"),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    WeatherForecastSummary(forecast = forecast)
                    if (forecast.hours.isNotEmpty()) {
                        McTextButton(
                            text = "Ver hora a hora",
                            onClick = onWeatherHourlyClick,
                            trailingArrow = true,
                            contentColor = colors.textSecondary,
                            modifier = Modifier
                                .align(Alignment.Start)
                                .heightIn(min = 48.dp)
                                .testTag("today-weather-hourly-open"),
                        )
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth().testTag("today-weather-line"),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    WeatherForecastSummary(forecast = forecast, modifier = Modifier.weight(1f))
                    if (forecast.hours.isNotEmpty()) {
                        McTextButton(
                            text = "Ver hora a hora",
                            onClick = onWeatherHourlyClick,
                            trailingArrow = true,
                            contentColor = colors.textSecondary,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("today-weather-hourly-open"),
                        )
                    }
                }
            }
        }
        if (heatOverrideAvailable && !done && !closed) {
            Spacer(modifier = Modifier.height(12.dp))
            McDivider()
            TreadmillHeatToggle(
                checked = heatOverridden,
                forecastHourLabel = heatForecastHourLabel,
                onCheckedChange = onTreadmillOverride,
            )
        }
        if (!done && !closed) {
            Spacer(modifier = Modifier.height(4.dp))
            // A6: ponte terciária para conversar sobre o treino; apenas
            // preenche o rascunho no Coach — nunca envia nem decide nada.
            McTextButton(
                text = "Conversar sobre este treino",
                onClick = onCoachClick,
                trailingArrow = !stackAtLargeFont,
                contentColor = colors.textSecondary,
                modifier = Modifier
                    .align(Alignment.Start)
                    .heightIn(min = 48.dp)
                    .testTag("today-coach-link"),
            )
        }
        if (done) {
            execution?.activityId?.let { activityId ->
                Spacer(modifier = Modifier.height(4.dp))
                McTextButton(
                    text = "Ver corrida",
                    onClick = { onActivityClick(activityId) },
                    trailingArrow = true,
                    contentColor = colors.textSecondary,
                    modifier = Modifier.heightIn(min = 48.dp).testTag("today-open-activity"),
                )
            }
            if (canCorrectManual) {
                Spacer(modifier = Modifier.height(4.dp))
                McTextButton(
                    text = "Corrigir registro",
                    onClick = onCorrectClick,
                    trailingArrow = false,
                    modifier = Modifier.heightIn(min = 48.dp).testTag("correct-manual"),
                )
            }
            if (noPlanDone) {
                Spacer(modifier = Modifier.height(4.dp))
                McTextButton(
                    text = "Corrigir registro",
                    onClick = { correctNoPlanOpen = true },
                    trailingArrow = false,
                    modifier = Modifier.heightIn(min = 48.dp).testTag("today-correct-noplan"),
                )
            }
        }
        completionMessage?.let { message ->
            Spacer(modifier = Modifier.height(12.dp))
            McCallout(
                title = message,
                tone = McCalloutTone.INFO,
                icon = Icons.Outlined.Info,
                modifier = Modifier
                    .testTag("completion-notice")
                    .semantics { liveRegion = LiveRegionMode.Polite },
                action = {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        McTextButton(
                            text = "Entendi",
                            onClick = onConsumeMessage,
                            trailingArrow = false,
                            contentColor = colors.textSecondary,
                            enabled = true,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("today-consume-message"),
                        )
                    }
                },
            )
        }
    }
    if (correctNoPlanOpen && noPlanDone) {
        CorrectNoPlanManualDialog(
            initialDurationMin = executionDurationMin(execution?.duration),
            initialRpe = execution?.rpe,
            onDismiss = { correctNoPlanOpen = false },
            onConfirm = { durationMin, rpe ->
                onCorrectNoPlanManual(durationMin, rpe)
                correctNoPlanOpen = false
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DisclosureLinks(
    done: Boolean,
    closed: Boolean,
    hasBriefing: Boolean,
    stackAtLargeFont: Boolean,
    onWhyClick: () -> Unit,
    onBriefingClick: () -> Unit,
) {
    val colors = McTheme.colors
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        McTextButton(
            text = "Por que este treino?",
            onClick = onWhyClick,
            trailingArrow = !stackAtLargeFont,
            contentColor = colors.textSecondary,
            modifier = Modifier.heightIn(min = 48.dp).testTag("today-why-open"),
        )
        if (!done && !closed && hasBriefing) {
            McTextButton(
                text = "Como executar",
                onClick = onBriefingClick,
                trailingArrow = !stackAtLargeFont,
                contentColor = colors.textSecondary,
                modifier = Modifier.heightIn(min = 48.dp).testTag("today-briefing-cta"),
            )
        }
    }
}

@Composable
private fun WeatherForecastSummary(forecast: TodayWeatherUi.Forecast, modifier: Modifier = Modifier) {
    val colors = McTheme.colors
    Column(
        modifier = modifier.semantics(mergeDescendants = true) {
            contentDescription = forecast.accessibilityLabel
        },
    ) {
        Text(
            text = forecast.headline,
            style = MaterialTheme.typography.titleSmall,
            color = colors.textPrimary,
            modifier = Modifier.testTag("today-weather-headline"),
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = forecast.sourceLine,
            style = McTextStyles.caption,
            color = colors.textSecondary,
            modifier = Modifier.testTag("today-weather-source"),
        )
    }
}

@Composable
private fun WorkoutMetrics(workout: WorkoutUi, stackAtLargeFont: Boolean) {
    val hasPace = workout.pace.isNotBlank() && workout.pace != "—"
    val hasHeartRate = workout.heartRate.isNotBlank() && workout.heartRate != "—"
    val showEffort = workout.rpe != null && !hasPace && !hasHeartRate
    if (stackAtLargeFont) {
        Column(
            modifier = Modifier.fillMaxWidth().testTag("today-workout-metrics"),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            WorkoutMetric(label = "DURAÇÃO", value = workout.duration, unit = "min")
            WorkoutMetric(label = "DISTÂNCIA", value = workout.distance, unit = "km")
            if (showEffort) {
                WorkoutMetric(label = "ESFORÇO", value = workout.rpe.toString(), unit = "/10")
            } else {
                WorkoutMetric(label = "RITMO", value = workout.pace, unit = "/km")
                WorkoutMetric(label = "FC-ALVO", value = workout.heartRate, unit = "bpm")
            }
        }
    } else {
        Column(
            modifier = Modifier.fillMaxWidth().testTag("today-workout-metrics"),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                WorkoutMetric(
                    label = "DURAÇÃO",
                    value = workout.duration,
                    unit = "min",
                    modifier = Modifier.weight(1f),
                )
                WorkoutMetric(
                    label = "DISTÂNCIA",
                    value = workout.distance,
                    unit = "km",
                    modifier = Modifier.weight(1f),
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (showEffort) {
                    WorkoutMetric(
                        label = "ESFORÇO",
                        value = workout.rpe.toString(),
                        unit = "/10",
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(modifier = Modifier.weight(1f))
                } else {
                    WorkoutMetric(
                        label = "RITMO",
                        value = workout.pace,
                        unit = "/km",
                        modifier = Modifier.weight(1f),
                    )
                    WorkoutMetric(
                        label = "FC-ALVO",
                        value = workout.heartRate,
                        unit = "bpm",
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

/**
 * Day-level treadmill choice next to the targets it changes. The switch has
 * explicit on/off state and explains, on first appearance, why it exists and
 * what stays true (the check-in keeps its authority).
 */
@Composable
private fun TreadmillHeatToggle(checked: Boolean, forecastHourLabel: String?, onCheckedChange: (Boolean) -> Unit) {
    val colors = McTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(12.dp))
            .toggleable(
                value = checked,
                role = Role.Switch,
                onValueChange = onCheckedChange,
            )
            .semantics(mergeDescendants = true) {}
            .testTag("today-treadmill-toggle")
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Correr na esteira hoje",
                style = MaterialTheme.typography.titleSmall,
                color = colors.textPrimary,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = treadmillHeatHelperCopy(checked, forecastHourLabel),
                style = McTextStyles.caption,
                color = colors.textSecondary,
                modifier = Modifier.testTag("today-treadmill-helper"),
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = null,
            colors = SwitchDefaults.colors(
                checkedThumbColor = colors.onAccent,
                checkedTrackColor = colors.accent,
                uncheckedThumbColor = colors.textTertiary,
                uncheckedTrackColor = colors.surfaceInset,
            ),
        )
    }
}

internal fun treadmillHeatHelperCopy(checked: Boolean, forecastHourLabel: String?): String = if (checked) {
    "Ajuste de calor da previsão não aplicado ao treino de hoje. Seu check-in continua valendo."
} else {
    val timing = forecastHourLabel
        ?.takeIf { it.isNotBlank() }
        ?.let { " às $it" }
        .orEmpty()
    "Calor previsto$timing: o ajuste de calor será aplicado ao treino de hoje. " +
        "Ative se for correr na esteira."
}

/**
 * Evidence is part of the note; a completed session never pretends to have run data.
 * The orphan NO_PLAN day has no session, so the caller passes MANUAL for it.
 */
private fun todayDoneNote(evidence: CompletionEvidence?): String = when (evidence) {
    CompletionEvidence.ACTIVITY ->
        "Você já concluiu este treino com uma corrida vinculada."

    CompletionEvidence.GUIDED ->
        "Você já concluiu este treino com uma sessão guiada registrada."

    CompletionEvidence.MANUAL ->
        "Você já concluiu este treino sem vincular uma corrida. " +
            "Treino manual entra como esforço percebido (fadiga estimada), sem distância, ritmo ou zonas."

    CompletionEvidence.LEGACY_UNVERIFIED, null ->
        "Você já concluiu este treino, mas a evidência não foi verificada."
}

private fun executionSummary(execution: TodayExecutionUi): String = listOfNotNull(
    execution.duration,
    execution.distance,
    execution.pace,
    execution.rpe?.let { "RPE $it" },
).joinToString(" · ").ifBlank { "Sessão concluída." }

/** Formatada por `formatDuration` ("30:00"/"1:00:00") de volta para minutos inteiros. */
private fun executionDurationMin(duration: String?): Int? {
    val parts = duration?.split(":") ?: return null
    val numbers = parts.mapNotNull { it.toIntOrNull() }
    if (numbers.size != parts.size) return null
    return when (numbers.size) {
        2 -> numbers[0]
        3 -> numbers[0] * 60 + numbers[1]
        else -> null
    }
}

private data class WorkoutStatusUi(val label: String, val color: Color, val tag: String)

private val WORKOUT_ZONE_PATTERN = Regex("""Z(\d)""")

/** Zone colour follows the zone itself; the label remains the source of meaning. */
private fun workoutZoneColor(zone: String, colors: McColors): Color =
    when (WORKOUT_ZONE_PATTERN.find(zone)?.groupValues?.get(1)) {
        "1" -> colors.zone1
        "2" -> colors.zone2
        "3" -> colors.zone3
        "4" -> colors.zone4
        "5" -> colors.zone5
        else -> colors.textTertiary
    }

/** "Z2 · leve" reads as "Zona 2, leve"; "Forte · Z4" as "Zona 4, forte". */
private fun workoutZoneDescription(zone: String): String {
    val number = WORKOUT_ZONE_PATTERN.find(zone)?.groupValues?.get(1) ?: return zone
    val descriptor = zone.split("·")
        .map { it.trim() }
        .firstOrNull { it.isNotEmpty() && !WORKOUT_ZONE_PATTERN.matches(it) }
        .orEmpty()
    return if (descriptor.isEmpty()) {
        "Zona $number"
    } else {
        "Zona $number, ${descriptor.lowercase(Locale.ROOT)}"
    }
}

/**
 * The zone chip carries the session essence; when it repeats the RPE suffix
 * already shown as the ESFORÇO metric, the suffix is dropped so the effort is
 * never announced twice (zone chip + RPE metric duplication).
 */
internal fun zoneChipText(zone: String, rpe: Int?): String {
    val trimmed = zone.trim()
    if (rpe == null) return trimmed
    val suffix = "RPE $rpe"
    if (!trimmed.endsWith(suffix)) return trimmed
    return trimmed.removeSuffix(suffix).trimEnd('·', ' ', '-').trim().ifBlank { trimmed }
}

@Composable
private fun WorkoutMetric(label: String, value: String, unit: String, modifier: Modifier = Modifier) {
    val colors = McTheme.colors
    val showUnit = unit.isNotBlank() && value != "—"
    Column(modifier = modifier.semantics(mergeDescendants = true) {}) {
        Text(text = label, style = McTextStyles.overline, color = colors.textTertiary)
        Spacer(modifier = Modifier.height(3.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Text(text = value, style = McTextStyles.metricSmall, color = colors.textPrimary)
            if (showUnit) {
                Spacer(modifier = Modifier.width(3.dp))
                Text(
                    text = unit,
                    style = McTextStyles.caption,
                    color = colors.textSecondary,
                    modifier = Modifier.padding(bottom = 2.dp),
                )
            }
        }
    }
}

private val RECOVERY_DATE: java.time.format.DateTimeFormatter =
    java.time.format.DateTimeFormatter.ofPattern("dd/MM")
