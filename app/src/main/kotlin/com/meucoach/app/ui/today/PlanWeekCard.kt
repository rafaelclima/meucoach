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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.meucoach.app.ui.replan.ReplanUiState
import com.meucoach.core.designsystem.component.McCard
import com.meucoach.core.designsystem.component.McCardVariant
import com.meucoach.core.designsystem.component.McCompactPill
import com.meucoach.core.designsystem.component.McDivider
import com.meucoach.core.designsystem.component.McPill
import com.meucoach.core.designsystem.component.McSecondaryButton
import com.meucoach.core.designsystem.component.McStarRating
import com.meucoach.core.designsystem.component.McStatusLabel
import com.meucoach.core.designsystem.component.McTextButton
import com.meucoach.core.designsystem.theme.McTextStyles
import com.meucoach.core.designsystem.theme.McTheme
import com.meucoach.core.domain.feedback.WorkoutFeedback
import com.meucoach.core.domain.prescription.PrescriptionAdjustment
import com.meucoach.core.domain.prescription.SessionStatus
import com.meucoach.core.domain.prescription.WorkoutType
import java.time.LocalDate

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PlanWeekCard(
    plan: com.meucoach.core.domain.prescription.WeeklyPlan,
    today: LocalDate,
    prescription: com.meucoach.core.domain.prescription.DailyPrescription?,
    prescriptions: Map<LocalDate, com.meucoach.core.domain.prescription.DailyPrescription> = emptyMap(),
    weekGrades: Map<LocalDate, WorkoutFeedback> = emptyMap(),
    replan: ReplanUiState,
    raceEvent: com.meucoach.core.model.RaceEvent?,
    eventDates: Set<LocalDate>,
    recovery: RecoveryUi? = null,
    onSkip: (LocalDate, String) -> Unit,
    onExplain: () -> Unit,
    onReplan: () -> Unit,
    onAdjustDays: () -> Unit = {},
    onMoveRequest: (LocalDate) -> Unit = {},
    onShowChanges: () -> Unit,
    onCancelAnticipation: () -> Unit = {},
    cycleOverview: com.meucoach.core.domain.cycle.CycleOverview? = null,
    onCycleClick: () -> Unit = {},
) {
    val colors = McTheme.colors
    // A11Y-4: mesmo limiar do NextWorkoutCard — a 200% o título ganha 2 linhas
    // e a duração desce para baixo dele em vez de espremer a linha de 60dp.
    val stackAtLargeFont = LocalDensity.current.fontScale >= 1.5f
    var skipTarget by remember { mutableStateOf<LocalDate?>(null) }
    var skipReason by remember { mutableStateOf("") }
    var rationaleExpanded by remember(plan.rationale) { mutableStateOf(false) }
    var expanded by rememberSaveable(plan.weekStart) { mutableStateOf(false) }
    var moreActionsExpanded by rememberSaveable(plan.weekStart) { mutableStateOf(false) }
    McCard(variant = McCardVariant.INSET) {
        Text(
            text = "PLANO DA SEMANA",
            style = McTextStyles.overline,
            color = colors.textTertiary,
            modifier = Modifier.semantics { heading() },
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = CycleOverviewFormat.weekRange(plan.weekStart),
            style = McTextStyles.caption,
            color = colors.textSecondary,
            modifier = Modifier.testTag("plan-week-range"),
        )
        val hasStatus = recovery != null || prescription?.differsFromPlan == true
        if (hasStatus) {
            Spacer(modifier = Modifier.height(8.dp))
            FlowRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("plan-status-row"),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                if (recovery != null) {
                    McCompactPill(
                        text = "Recuperação",
                        containerColor = colors.surface,
                        contentColor = colors.textSecondary,
                        textStyle = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.testTag("plan-recovery"),
                    )
                }
                if (prescription?.differsFromPlan == true) {
                    McCompactPill(
                        text = "Ajustado",
                        containerColor = colors.warning.copy(alpha = 0.12f),
                        contentColor = colors.warning,
                        textStyle = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.testTag("plan-adjusted"),
                    )
                }
            }
        }
        cycleOverview?.takeIf { overview -> overview.race != null }?.let { overview ->
            Spacer(modifier = Modifier.height(8.dp))
            CycleSummaryRow(overview = overview, onClick = onCycleClick)
        }
        val lowConfidenceNote = planLowConfidenceNote(plan)
        val noRaceDateNote = if ("R-PLAN-11" in plan.ruleIds) {
            "Sua meta é uma prova sem data: a semana não tem redução antes da prova."
        } else {
            null
        }
        val qualityCapNote = if (plan.qualityCount >= 2) {
            "Dois treinos fortes é o máximo desta semana."
        } else {
            null
        }
        val firstWeekNote = if (plan.createdOn.isAfter(plan.weekStart)) {
            "Sua primeira semana começa hoje; a próxima já vem completa."
        } else {
            null
        }
        if (expanded) {
            lowConfidenceNote?.let { PlanAttentionNote(text = it, testTag = "plan-low-confidence-note") }
            noRaceDateNote?.let { PlanAttentionNote(text = it, testTag = "plan-no-race-date-note") }
            qualityCapNote?.let { PlanAttentionNote(text = it, testTag = "plan-quality-cap-note") }
            firstWeekNote?.let { PlanAttentionNote(text = it, testTag = "plan-first-week-note") }
        } else {
            // Onda 4b: colapsado mostra só a atenção de maior precedência; as demais
            // continuam no expandido. Ordem: bloqueio/segurança (baixa confiança) >
            // primeira semana > prova sem data > teto de qualidade.
            val attention = when {
                lowConfidenceNote != null -> lowConfidenceNote to "plan-low-confidence-note"
                firstWeekNote != null -> firstWeekNote to "plan-first-week-note"
                noRaceDateNote != null -> noRaceDateNote to "plan-no-race-date-note"
                qualityCapNote != null -> qualityCapNote to "plan-quality-cap-note"
                else -> null
            }
            attention?.let { (note, tag) -> PlanAttentionNote(text = note, testTag = tag) }
        }
        Spacer(modifier = Modifier.height(10.dp))
        val weekEnd = plan.weekStart.plusDays(6)
        val weekEvents = eventDates.filter { !it.isBefore(plan.weekStart) && !it.isAfter(weekEnd) }
        val visibleSessions = plan.sessions.filter { it.date !in eventDates }
        val raceByDate = raceEvent
            ?.takeIf { it.targetDate in plan.weekStart..weekEnd }
            ?.let { mapOf(it.targetDate to it) }
            .orEmpty()
        val sessionsByDate = visibleSessions.associateBy { it.date }
        val weekDays = (0L..6L).map { plan.weekStart.plusDays(it) }
        weekDays.forEachIndexed { index, date ->
            if (index > 0) {
                McDivider(modifier = Modifier.padding(vertical = 8.dp))
            }
            if (date in weekEvents) {
                val event = raceByDate[date]
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .semantics(mergeDescendants = true) {}
                        .testTag("plan-race-$date"),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = formatPlanDay(date),
                        style = McTextStyles.caption,
                        color = colors.textTertiary,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.width(60.dp),
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = event?.let {
                                "Prova · ${com.meucoach.app.ui.common.raceDistanceLabel(it.distance)}"
                            } ?: "Prova",
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.textPrimary,
                            maxLines = if (stackAtLargeFont) 2 else 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "Sem treino neste dia",
                            style = McTextStyles.caption,
                            color = colors.textSecondary,
                        )
                    }
                    McPill(
                        text = event?.let {
                            com.meucoach.app.ui.common.raceStatusLabel(it.status)
                        } ?: "Evento",
                        containerColor = colors.accentSoft,
                        // UX-HOJE-13: texto de fase/evento nunca em lima; neutro, sem inventar status.
                        contentColor = colors.textPrimary,
                    )
                }
            } else {
                val session = sessionsByDate[date]
                if (session == null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .semantics(mergeDescendants = true) {}
                            .testTag("plan-rest-$date"),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = formatPlanDay(date),
                            style = McTextStyles.caption,
                            color = colors.textTertiary,
                            modifier = Modifier.width(60.dp),
                        )
                        Text(
                            text = "Descanso",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textTertiary,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("plan-rest-title-$date"),
                        )
                    }
                } else {
                    val dayPrescription = if (session.date == today) {
                        prescription
                    } else {
                        prescriptions[session.date]
                    }
                    val adjusted = dayPrescription?.differsFromPlan == true
                    val isRestSession = session.type == WorkoutType.REST ||
                        (adjusted && dayPrescription?.isRest == true)
                    val statusLabel = when {
                        session.status == SessionStatus.DONE && adjusted -> "Feito"

                        session.status == SessionStatus.PLANNED && adjusted -> "Ajustado"

                        session.status == SessionStatus.CLOSED &&
                            session.closureReason ==
                            com.meucoach.core.domain.prescription.SessionClosureReason.REST_PRESCRIBED ->
                            null

                        else -> sessionStatusLabel(session)
                    }
                    val sessionTitleText = if (adjusted) dayPrescription.title else session.title
                    val sessionDurationText = if (adjusted) {
                        dayPrescription.prescribedDurationMin?.let { "$it min" } ?: "—"
                    } else {
                        session.durationMin?.let { "$it min" } ?: "—"
                    }
                    // ADR 0111: a nota só aparece em dia DONE da semana que
                    // tenha estrelas; o modo compacto também mostra as estrelas
                    // para não exigir expandir "Ver semana".
                    val weekGradeStars = if (session.status == SessionStatus.DONE) {
                        weekGrades[session.date]?.stars?.value
                    } else {
                        null
                    }
                    val isFullDay = expanded || date == today || date == today.plusDays(1)
                    if (!isFullDay) {
                        // Onda 4b: dias fora de hoje/amanhã colapsam para uma linha
                        // (dia, título, status) sem duração nem ações; título ajustado
                        // e status em warning mantêm a precedência visual de hoje.
                        // A11Y-4: linha sem cliques vira um nó só (dia + título +
                        // status + "Era …" + nota); o testTag fica no nó mesclado.
                        val compactDayDescription = weekGradeStars?.let { stars ->
                            listOfNotNull(
                                formatPlanDay(session.date),
                                sessionTitleText,
                                statusLabel,
                                if (adjusted && session.status == SessionStatus.DONE) {
                                    "Era ${session.title} · " +
                                        (session.durationMin?.let { "$it min" } ?: "—")
                                } else {
                                    null
                                },
                                "Nota de aderência: $stars de 5 estrelas",
                            ).joinToString(", ")
                        }
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .semantics(mergeDescendants = true) {
                                    compactDayDescription?.let { contentDescription = it }
                                }
                                .testTag("plan-day-${session.date}"),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = formatPlanDay(session.date),
                                    style = McTextStyles.caption,
                                    color = colors.textTertiary,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.width(60.dp),
                                )
                                Text(
                                    text = sessionTitleText,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = colors.textPrimary,
                                    maxLines = if (stackAtLargeFont) 2 else 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(end = 8.dp)
                                        .testTag("plan-session-title-${session.date}"),
                                )
                                if (statusLabel != null) {
                                    // A11Y-4: DONE vale success mesmo ajustado; o
                                    // "Era …" abaixo já carrega o ajuste.
                                    val statusColor = when {
                                        session.status == SessionStatus.DONE -> colors.success
                                        else -> colors.warning
                                    }
                                    McStatusLabel(
                                        text = statusLabel,
                                        color = statusColor,
                                        modifier = Modifier.testTag("plan-session-status-${session.date}"),
                                    )
                                }
                            }
                            weekGradeStars?.let { stars ->
                                McStarRating(
                                    rating = stars,
                                    starSize = 16.dp,
                                    animateFill = false,
                                    modifier = Modifier
                                        .padding(start = 60.dp, top = 2.dp)
                                        .testTag("plan-session-rating-${session.date}"),
                                )
                            }
                            if (adjusted && session.status == SessionStatus.DONE) {
                                Text(
                                    text = "Era ${session.title} · " +
                                        (session.durationMin?.let { "$it min" } ?: "—"),
                                    style = PlanDurationTextStyle,
                                    color = colors.warning,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 60.dp, top = 2.dp),
                                )
                            }
                        }
                        return@forEachIndexed
                    }
                    // A11Y-4: linha expandida só vira nó mesclado quando não tem
                    // nenhuma ação própria (Pular/Mudar de dia); com botão, fica
                    // como está e o botão segue nó alcançável separado.
                    val showSkipAction = session.date == today &&
                        session.status == SessionStatus.PLANNED
                    val showMoveAction = canMoveSession(
                        session.date,
                        session.status,
                        session.type,
                        today,
                        eventDates,
                    )
                    val dayAccessibilityDescription = weekGradeStars?.let { stars ->
                        listOfNotNull(
                            formatPlanDay(session.date),
                            sessionTitleText,
                            sessionDurationText.takeIf { !isRestSession },
                            statusLabel,
                            if (adjusted && session.status == SessionStatus.DONE) {
                                "Era ${session.title} · " +
                                    (session.durationMin?.let { "$it min" } ?: "—")
                            } else {
                                null
                            },
                            "Nota de aderência: $stars de 5 estrelas",
                        ).joinToString(", ")
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(
                                if (!showSkipAction && !showMoveAction) {
                                    Modifier.semantics(mergeDescendants = true) {
                                        dayAccessibilityDescription?.let { description ->
                                            contentDescription = description
                                        }
                                    }
                                } else {
                                    Modifier
                                },
                            )
                            .testTag("plan-day-${session.date}"),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = formatPlanDay(session.date),
                                style = McTextStyles.caption,
                                color = colors.textTertiary,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.width(60.dp),
                            )
                            if (stackAtLargeFont) {
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(end = 8.dp),
                                ) {
                                    Text(
                                        text = sessionTitleText,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = colors.textPrimary,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.testTag("plan-session-title-${session.date}"),
                                    )
                                    if (!isRestSession) {
                                        Text(
                                            text = sessionDurationText,
                                            style = PlanDurationTextStyle,
                                            color = colors.textSecondary,
                                            textAlign = TextAlign.Start,
                                            maxLines = 1,
                                            modifier = Modifier.testTag("plan-session-duration-${session.date}"),
                                        )
                                    }
                                }
                            } else {
                                Text(
                                    text = sessionTitleText,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = colors.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(end = 8.dp)
                                        .testTag("plan-session-title-${session.date}"),
                                )
                                if (!isRestSession) {
                                    Text(
                                        text = sessionDurationText,
                                        style = PlanDurationTextStyle,
                                        color = colors.textSecondary,
                                        textAlign = TextAlign.End,
                                        maxLines = 1,
                                        modifier = Modifier
                                            .widthIn(min = 56.dp)
                                            .testTag("plan-session-duration-${session.date}"),
                                    )
                                }
                            }
                        }
                        if (statusLabel != null) {
                            // A11Y-4: DONE vale success mesmo ajustado (ver compacta).
                            val statusColor = when {
                                session.status == SessionStatus.DONE -> colors.success
                                else -> colors.warning
                            }
                            Row(
                                modifier = Modifier.padding(start = 60.dp, top = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                McStatusLabel(
                                    text = statusLabel,
                                    color = statusColor,
                                    modifier = Modifier
                                        .testTag("plan-session-status-${session.date}"),
                                )
                                weekGradeStars?.let { stars ->
                                    Spacer(modifier = Modifier.width(8.dp))
                                    McStarRating(
                                        rating = stars,
                                        starSize = 16.dp,
                                        animateFill = false,
                                        modifier = Modifier
                                            .testTag("plan-session-rating-${session.date}"),
                                    )
                                }
                            }
                        }
                        session.skipReason?.let { reason ->
                            Text(
                                text = "Motivo: $reason",
                                style = McTextStyles.caption,
                                color = colors.warning,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(start = 60.dp, top = 2.dp),
                            )
                        }
                        val qualityPlanned = session.type == WorkoutType.QUALITY &&
                            session.status == SessionStatus.PLANNED
                        when {
                            qualityPlanned && session.date.isAfter(today) -> {
                                Text(
                                    text = "Condicionado ao check-in",
                                    style = McTextStyles.caption,
                                    color = colors.textTertiary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier
                                        .padding(start = 60.dp, top = 2.dp)
                                        .testTag("plan-quality-conditional-${session.date}"),
                                )
                            }

                            qualityPlanned &&
                                session.date == today &&
                                prescription?.prescribedType == WorkoutType.QUALITY &&
                                prescription?.adjustment == PrescriptionAdjustment.KEEP -> {
                                Text(
                                    text = "Confirmado pelo check-in de hoje",
                                    style = McTextStyles.caption,
                                    color = colors.success,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier
                                        .padding(start = 60.dp, top = 2.dp)
                                        .testTag("plan-quality-confirmed-today"),
                                )
                            }
                        }
                        if (adjusted) {
                            Text(
                                text = "Era ${session.title} · " +
                                    (session.durationMin?.let { "$it min" } ?: "—"),
                                style = PlanDurationTextStyle,
                                color = colors.warning,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 60.dp, top = 2.dp)
                                    .testTag("plan-session-adjusted-${session.date}"),
                            )
                        }
                        if (showSkipAction) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End,
                            ) {
                                McTextButton(
                                    text = "Pular",
                                    onClick = {
                                        skipTarget = session.date
                                        skipReason = ""
                                    },
                                    trailingArrow = false,
                                    enabled = prescription?.isRest != true,
                                    contentColor = colors.textSecondary,
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("plan-skip-${session.date}"),
                                )
                            }
                        }
                        if (showMoveAction) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End,
                            ) {
                                McTextButton(
                                    text = "Mudar de dia",
                                    onClick = { onMoveRequest(session.date) },
                                    trailingArrow = false,
                                    contentColor = colors.textSecondary,
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .semantics {
                                            contentDescription =
                                                "Mudar de dia, ${formatPlanDay(session.date)}"
                                        }
                                        .testTag("plan-move-${session.date}"),
                                )
                            }
                        }
                    }
                }
            }
        }
        val manualToday = visibleSessions.any { session ->
            session.date == today &&
                session.status == SessionStatus.DONE &&
                session.completionEvidence == com.meucoach.core.model.CompletionEvidence.MANUAL
        }
        if (expanded && manualToday) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "“Feito · sem registro”: conta adesão, mas não entra em volume, carga ou zonas.",
                style = McTextStyles.caption,
                color = colors.textTertiary,
                modifier = Modifier.testTag("plan-manual-note"),
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        McTextButton(
            text = if (expanded) "Recolher semana" else "Ver semana",
            onClick = {
                expanded = !expanded
                if (!expanded) moreActionsExpanded = false
            },
            trailingArrow = false,
            contentColor = colors.textSecondary,
            modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag("plan-week-toggle"),
        )
        Spacer(modifier = Modifier.height(10.dp))
        McDivider(modifier = Modifier.testTag("plan-rationale-divider"))
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = "RESUMO DA SEMANA",
            style = McTextStyles.overline,
            color = colors.textTertiary,
            modifier = Modifier.testTag("plan-rationale-label"),
        )
        Spacer(modifier = Modifier.height(6.dp))
        val rationalePreview = remember(plan.rationale) { truncatePlanRationalePreview(plan.rationale) }
        val isRationaleTruncated = rationalePreview != plan.rationale.trim()
        Text(
            text = if (rationaleExpanded) plan.rationale else rationalePreview,
            style = McTextStyles.caption,
            color = colors.textTertiary,
            modifier = Modifier.testTag("plan-rationale"),
        )
        if (isRationaleTruncated || rationaleExpanded) {
            McTextButton(
                text = if (rationaleExpanded) "Ver menos" else "Ver resumo completo",
                onClick = { rationaleExpanded = !rationaleExpanded },
                trailingArrow = false,
                contentColor = colors.textSecondary,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("plan-rationale-toggle"),
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        McTextButton(
            text = "Por que este plano?",
            onClick = onExplain,
            trailingArrow = true,
            contentColor = colors.textSecondary,
            modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag("plan-explanation-link"),
        )
        if (replan.canCancelAnticipation) {
            McTextButton(
                text = if (replan.isUndoing) "Cancelando…" else "Cancelar antecipação",
                onClick = onCancelAnticipation,
                trailingArrow = false,
                enabled = !replan.isUndoing,
                contentColor = colors.textSecondary,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("plan-cancel-anticipation"),
            )
        }
        val hasFutureSessions = plan.sessions.any { it.date.isAfter(today) }
        val hasChanges = replan.lastChange != null
        if (hasFutureSessions) {
            McTextButton(
                text = "Ajustar dias",
                onClick = onAdjustDays,
                trailingArrow = false,
                enabled = !replan.isLoading,
                contentColor = colors.textSecondary,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("plan-adjust-days"),
            )
        }
        // Onda 4b: no rodapé colapsado, "Replanejar semana" e "Ver o que mudou"
        // ficam sob uma única ação "Mais ações"; com a semana expandida (ou o
        // menu aberto) voltam a um toque, como hoje.
        val showSecondaryActions = expanded || moreActionsExpanded
        if (!showSecondaryActions && (hasChanges || hasFutureSessions)) {
            McSecondaryButton(
                text = "Mais ações",
                onClick = { moreActionsExpanded = true },
                minHeight = 48.dp,
                modifier = Modifier.testTag("plan-more-actions"),
            )
        }
        if (showSecondaryActions && hasChanges) {
            McTextButton(
                text = "Ver o que mudou",
                onClick = onShowChanges,
                trailingArrow = true,
                contentColor = colors.textSecondary,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("plan-changes"),
            )
        }
        if (showSecondaryActions && hasFutureSessions) {
            McTextButton(
                text = "Replanejar semana",
                onClick = onReplan,
                trailingArrow = false,
                enabled = !replan.isLoading,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("plan-replan"),
            )
            // UX-HOJE-15: gerar (Replanejar) × aplicar (Ajustar) com descrição clara —
            // o pedido só gera uma sugestão; o plano continua valendo até a confirmação.
            Text(
                text = "Gera uma sugestão; aplicar é opcional.",
                style = McTextStyles.caption,
                color = colors.textTertiary,
                modifier = Modifier.testTag("plan-replan-note"),
            )
        }
    }

    skipTarget?.let { date ->
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { skipTarget = null },
            title = { Text(text = "Pular treino") },
            text = {
                Column {
                    Text(text = "Conte rapidamente o motivo. Isso ajuda o coach a ajustar a semana.")
                    Spacer(modifier = Modifier.height(8.dp))
                    androidx.compose.material3.OutlinedTextField(
                        value = skipReason,
                        onValueChange = { skipReason = it },
                        label = { Text(text = "Motivo (opcional)") },
                        singleLine = true,
                    )
                }
            },
            confirmButton = {
                McTextButton(
                    text = "Pular",
                    onClick = {
                        onSkip(date, skipReason)
                        skipTarget = null
                    },
                    trailingArrow = false,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("skip-confirm"),
                )
            },
            dismissButton = {
                McTextButton(
                    text = "Cancelar",
                    onClick = { skipTarget = null },
                    trailingArrow = false,
                    contentColor = colors.textSecondary,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("skip-cancel"),
                )
            },
        )
    }
}

@Composable
private fun PlanAttentionNote(text: String, testTag: String) {
    val colors = McTheme.colors
    Spacer(modifier = Modifier.height(6.dp))
    Text(
        text = text,
        style = McTextStyles.caption,
        color = colors.textTertiary,
        modifier = Modifier.testTag(testTag),
    )
}

internal fun canMoveSession(
    date: LocalDate,
    status: SessionStatus,
    type: WorkoutType,
    today: LocalDate,
    eventDates: Set<LocalDate>,
): Boolean = date.isAfter(today) && status == SessionStatus.PLANNED &&
    type != WorkoutType.REST && date !in eventDates
