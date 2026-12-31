package com.meucoach.app.ui.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.meucoach.app.R
import com.meucoach.app.firstrun.FirstRunTipIds
import com.meucoach.app.ui.common.ProfileAvatar
import com.meucoach.app.ui.common.healthConnectStatusLabel
import com.meucoach.app.ui.common.isHealthConnectConnected
import com.meucoach.app.ui.common.timezoneLabel
import com.meucoach.app.ui.firstrun.FirstRunTipCard
import com.meucoach.app.ui.level.LevelGraduationSection
import com.meucoach.app.ui.level.LevelGraduationUiState
import com.meucoach.app.ui.level.LevelGraduationViewModel
import com.meucoach.app.ui.replan.ReplanMessageCard
import com.meucoach.app.ui.replan.ReplanSuggestionCard
import com.meucoach.app.ui.replan.ReplanUiState
import com.meucoach.app.ui.replan.ReplanViewModel
import com.meucoach.app.ui.start.StartToRunCard
import com.meucoach.app.ui.today.CycleOverviewSheet
import com.meucoach.app.ui.today.CycleOverviewSheetState
import com.meucoach.core.designsystem.component.LocalBottomBarClearance
import com.meucoach.core.designsystem.component.McCard
import com.meucoach.core.designsystem.component.McCardVariant
import com.meucoach.core.designsystem.component.McEmptyState
import com.meucoach.core.designsystem.component.McPill
import com.meucoach.core.designsystem.component.McSecondaryButton
import com.meucoach.core.designsystem.component.McSectionHeader
import com.meucoach.core.designsystem.component.McTextButton
import com.meucoach.core.designsystem.theme.McTextStyles
import com.meucoach.core.designsystem.theme.McTheme
import com.meucoach.core.domain.profile.MaxHeartRateUpdateOffer
import com.meucoach.core.domain.profile.RestingHeartRateUpdateOffer
import com.meucoach.core.model.AthleteProfile
import com.meucoach.core.model.RaceDistance
import com.meucoach.core.model.RaceStatus
import com.meucoach.core.model.isRace
import java.time.LocalDate
import java.util.Locale

@Composable
fun ProfileScreen(
    onEdit: () -> Unit,
    onCalibrate: () -> Unit,
    onOpenHealth: () -> Unit,
    onManageData: () -> Unit,
    onShowTutorial: () -> Unit,
    onShowChecklist: () -> Unit,
    onShowGuide: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ProfileViewModel = hiltViewModel(),
    replanViewModel: ReplanViewModel = hiltViewModel(),
    levelGraduationViewModel: LevelGraduationViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val replan by replanViewModel.uiState.collectAsStateWithLifecycle()
    val levelGraduation by levelGraduationViewModel.uiState.collectAsStateWithLifecycle()
    LifecycleResumeEffect(Unit) {
        viewModel.refreshHealth()
        viewModel.refreshTutorial()
        replanViewModel.refreshForProfile()
        levelGraduationViewModel.refresh()
        onPauseOrDispose { }
    }
    // A race mutation evaluates in the ViewModel and advances this tick; the
    // resume refresh above already covers returning to the screen, so only new
    // ticks trigger a refresh here (never the initial composition).
    var handledPlanEvaluationTick by remember { mutableStateOf(state.planEvaluationTick) }
    LaunchedEffect(state.planEvaluationTick) {
        if (state.planEvaluationTick > handledPlanEvaluationTick) {
            handledPlanEvaluationTick = state.planEvaluationTick
            replanViewModel.refreshForProfile()
        }
    }
    val onShowChecklistClick = remember(onShowChecklist) {
        {
            viewModel.reopenChecklist()
            onShowChecklist()
        }
    }

    ProfileContent(
        state = state,
        replan = replan,
        levelGraduation = levelGraduation,
        onEdit = onEdit,
        onCalibrate = onCalibrate,
        onOpenHealth = onOpenHealth,
        onManageData = onManageData,
        onShowTutorial = onShowTutorial,
        onShowChecklist = onShowChecklistClick,
        onShowGuide = onShowGuide,
        onReplanAccept = replanViewModel::accept,
        onReplanDecline = replanViewModel::decline,
        onReplanSuppress = replanViewModel::suppress,
        onReplanConsumeMessage = replanViewModel::consumeMessage,
        onReplanCancelAnticipation = replanViewModel::cancelAnticipation,
        onLevelAccept = levelGraduationViewModel::accept,
        onLevelDecline = levelGraduationViewModel::decline,
        onLevelSuppress = levelGraduationViewModel::suppress,
        onLevelConsumeMessage = levelGraduationViewModel::consumeMessage,
        onRaceSave = viewModel::saveRaceEvent,
        onRaceComplete = viewModel::completeRaceEvent,
        onRaceCancel = viewModel::cancelRaceEvent,
        onRaceNoShow = viewModel::noShowRaceEvent,
        onRaceUndoAutoCompletion = viewModel::undoAutoCompletedRace,
        onRaceConsumeMessage = viewModel::consumeRaceMessage,
        onMaxHeartRateUpdate = viewModel::confirmMaxHeartRateUpdate,
        onMaxHeartRateDismiss = viewModel::dismissMaxHeartRateOffer,
        onRestingHeartRateUpdate = viewModel::confirmRestingHeartRateUpdate,
        onRestingHeartRateDismiss = viewModel::dismissRestingHeartRateOffer,
        startToRunContent = { StartToRunCard() },
        modifier = modifier,
    )
}

@Composable
internal fun ProfileContent(
    state: ProfileUiState,
    onEdit: () -> Unit,
    onCalibrate: () -> Unit,
    onOpenHealth: () -> Unit,
    onManageData: () -> Unit,
    onShowTutorial: () -> Unit,
    onShowChecklist: () -> Unit = {},
    onShowGuide: () -> Unit = {},
    replan: ReplanUiState = ReplanUiState(),
    onReplanAccept: () -> Unit = {},
    onReplanDecline: () -> Unit = {},
    onReplanSuppress: () -> Unit = {},
    onReplanConsumeMessage: () -> Unit = {},
    onReplanCancelAnticipation: () -> Unit = {},
    levelGraduation: LevelGraduationUiState = LevelGraduationUiState(),
    onLevelAccept: () -> Unit = {},
    onLevelDecline: () -> Unit = {},
    onLevelSuppress: () -> Unit = {},
    onLevelConsumeMessage: () -> Unit = {},
    onRaceSave: (RaceDistance, LocalDate, Int?) -> Unit = { _, _, _ -> },
    onRaceComplete: (String?) -> Unit = {},
    onRaceCancel: () -> Unit = {},
    onRaceNoShow: () -> Unit = {},
    onRaceUndoAutoCompletion: (String) -> Unit = {},
    onRaceConsumeMessage: () -> Unit = {},
    onMaxHeartRateUpdate: () -> Unit = {},
    onMaxHeartRateDismiss: () -> Unit = {},
    onRestingHeartRateUpdate: () -> Unit = {},
    onRestingHeartRateDismiss: () -> Unit = {},
    startToRunContent: @Composable () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val colors = McTheme.colors
    var cycleOpen by remember { mutableStateOf(false) }
    val onCycleClick: () -> Unit = remember { { cycleOpen = true } }
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background),
    ) {
        when {
            state.isLoading -> CircularProgressIndicator(
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(24.dp)
                    .testTag("profile-loading"),
                color = colors.accent,
                strokeWidth = 2.dp,
            )

            state.profile == null -> McEmptyState(
                icon = Icons.Outlined.Person,
                title = "Perfil ainda não configurado",
                description = "Preencha seus dados para que o app ajuste seu treino " +
                    "(ritmo, carga e metas). Os dados do perfil ficam no aparelho.",
                actionLabel = "Configurar perfil",
                onAction = onEdit,
                modifier = Modifier.align(Alignment.Center),
            )

            else -> ProfileDetails(
                profile = state.profile,
                tutorialUpdateAvailable = state.tutorialUpdateAvailable,
                health = state.health,
                healthCheckFailed = state.healthCheckFailed,
                today = state.today,
                healthLastSyncLabel = state.healthLastSyncLabel,
                replan = replan,
                levelGraduation = levelGraduation,
                raceEvents = state.raceEvents,
                raceRecovery = state.raceRecovery,
                raceActivities = state.raceActivities,
                raceProjection = state.raceProjection,
                racePrediction = state.racePrediction,
                raceMessage = state.raceMessage,
                raceSuccessTick = state.raceSuccessTick,
                isRaceActionApplying = state.isRaceActionApplying,
                cycleOverview = state.cycleOverview,
                cycleOverviewError = state.cycleOverviewError,
                maxHeartRateOffer = state.maxHeartRateOffer,
                restingHeartRateOffer = state.restingHeartRateOffer,
                showCalibrationHint = state.showCalibrationHint,
                onCycleClick = onCycleClick,
                onEdit = onEdit,
                onCalibrate = onCalibrate,
                onOpenHealth = onOpenHealth,
                onManageData = onManageData,
                onShowTutorial = onShowTutorial,
                onShowChecklist = onShowChecklist,
                onShowGuide = onShowGuide,
                onReplanAccept = onReplanAccept,
                onReplanDecline = onReplanDecline,
                onReplanSuppress = onReplanSuppress,
                onReplanConsumeMessage = onReplanConsumeMessage,
                onReplanCancelAnticipation = onReplanCancelAnticipation,
                onLevelAccept = onLevelAccept,
                onLevelDecline = onLevelDecline,
                onLevelSuppress = onLevelSuppress,
                onLevelConsumeMessage = onLevelConsumeMessage,
                onRaceSave = onRaceSave,
                onRaceComplete = onRaceComplete,
                onRaceCancel = onRaceCancel,
                onRaceNoShow = onRaceNoShow,
                onRaceUndoAutoCompletion = onRaceUndoAutoCompletion,
                onRaceConsumeMessage = onRaceConsumeMessage,
                onMaxHeartRateUpdate = onMaxHeartRateUpdate,
                onMaxHeartRateDismiss = onMaxHeartRateDismiss,
                onRestingHeartRateUpdate = onRestingHeartRateUpdate,
                onRestingHeartRateDismiss = onRestingHeartRateDismiss,
                startToRunContent = startToRunContent,
            )
        }
        if (cycleOpen) {
            val overview = state.cycleOverview
            val sheetState = when {
                state.cycleOverviewError -> CycleOverviewSheetState.Failed(
                    "Não foi possível calcular o caminho.",
                )

                overview?.race != null || overview?.startToRunWeek != null ->
                    CycleOverviewSheetState.Ready(overview)

                overview != null -> CycleOverviewSheetState.Empty(overview.recoveryUntil)

                else -> CycleOverviewSheetState.Loading
            }
            CycleOverviewSheet(
                state = sheetState,
                onDismiss = { cycleOpen = false },
            )
        }
    }
}

@Composable
private fun ProfileDetails(
    profile: AthleteProfile,
    tutorialUpdateAvailable: Boolean,
    health: ProfileHealthSummary?,
    healthCheckFailed: Boolean,
    today: LocalDate?,
    healthLastSyncLabel: String?,
    replan: ReplanUiState,
    raceEvents: List<com.meucoach.core.model.RaceEvent>,
    raceRecovery: RaceRecoveryUi?,
    raceActivities: List<RaceActivityOption>,
    raceProjection: com.meucoach.core.domain.race.RaceTargetProjection?,
    racePrediction: com.meucoach.core.domain.race.RacePredictionResult?,
    raceMessage: String?,
    raceSuccessTick: Long,
    isRaceActionApplying: Boolean,
    cycleOverview: com.meucoach.core.domain.cycle.CycleOverview?,
    cycleOverviewError: Boolean = false,
    maxHeartRateOffer: MaxHeartRateUpdateOffer?,
    restingHeartRateOffer: RestingHeartRateUpdateOffer?,
    showCalibrationHint: Boolean = false,
    onCycleClick: () -> Unit,
    onEdit: () -> Unit,
    onCalibrate: () -> Unit,
    onOpenHealth: () -> Unit,
    onManageData: () -> Unit,
    onShowTutorial: () -> Unit,
    onShowChecklist: () -> Unit = {},
    onShowGuide: () -> Unit = {},
    onReplanAccept: () -> Unit,
    onReplanDecline: () -> Unit,
    onReplanSuppress: () -> Unit,
    onReplanConsumeMessage: () -> Unit,
    onReplanCancelAnticipation: () -> Unit,
    levelGraduation: LevelGraduationUiState,
    onLevelAccept: () -> Unit,
    onLevelDecline: () -> Unit,
    onLevelSuppress: () -> Unit,
    onLevelConsumeMessage: () -> Unit,
    onRaceSave: (RaceDistance, LocalDate, Int?) -> Unit,
    onRaceComplete: (String?) -> Unit,
    onRaceCancel: () -> Unit,
    onRaceNoShow: () -> Unit,
    onRaceUndoAutoCompletion: (String) -> Unit,
    onRaceConsumeMessage: () -> Unit,
    onMaxHeartRateUpdate: () -> Unit,
    onMaxHeartRateDismiss: () -> Unit,
    onRestingHeartRateUpdate: () -> Unit,
    onRestingHeartRateDismiss: () -> Unit,
    startToRunContent: @Composable () -> Unit = {},
) {
    val colors = McTheme.colors
    val bottomBarClearance = LocalBottomBarClearance.current
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("profile-list"),
        contentPadding = PaddingValues(
            start = 20.dp,
            end = 20.dp,
            top = 20.dp,
            bottom = 28.dp + bottomBarClearance,
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item(key = "profile-header") {
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(text = "PERFIL", style = McTextStyles.overline, color = colors.textTertiary)
                    McTextButton(
                        text = "Editar perfil",
                        onClick = onEdit,
                        trailingArrow = true,
                        contentColor = colors.textSecondary,
                        modifier = Modifier.testTag("profile-edit-button"),
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ProfileAvatar(
                        name = profile.name,
                        avatarPath = profile.avatarPath,
                        size = 72.dp,
                    )
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = profile.name?.takeIf { it.isNotBlank() } ?: "Seu perfil",
                            style = MaterialTheme.typography.headlineLarge,
                            color = colors.textPrimary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "Esses dados ajustam suas zonas, sua carga e suas metas.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary,
                        )
                    }
                }
            }
        }
        item(key = "start-to-run") { startToRunContent() }
        if (replan.suggestion != null) {
            item(key = "replan") {
                ReplanSuggestionCard(
                    state = replan,
                    onAccept = onReplanAccept,
                    onDecline = onReplanDecline,
                    onSuppress = onReplanSuppress,
                )
            }
        } else {
            replan.message?.let { message ->
                item(key = "replan") {
                    ReplanMessageCard(
                        message = message,
                        onDismiss = onReplanConsumeMessage,
                        canCancelAnticipation = replan.canCancelAnticipation,
                        isUndoing = replan.isUndoing,
                        onCancelAnticipation = onReplanCancelAnticipation,
                    )
                }
            }
        }
        val showLevelGraduation = levelGraduation.suggestion != null ||
            levelGraduation.message != null ||
            levelGraduation.nextLevel != null ||
            levelGraduation.isLoading
        if (showLevelGraduation) {
            item(key = "level") {
                LevelGraduationSection(
                    state = levelGraduation,
                    onAccept = onLevelAccept,
                    onDecline = onLevelDecline,
                    onSuppress = onLevelSuppress,
                    onDismissMessage = onLevelConsumeMessage,
                )
            }
        }
        item(key = "summary") {
            McCard {
                SummaryRow("Idade", today?.let { ageLabel(profile, it) } ?: "—")
                SummaryRow("Sexo", sexLabel(profile.sex))
                SummaryRow("Experiência", experienceLabel(profile.experience))
                profile.heightCm?.let { SummaryRow("Altura", formatMeasure(it, "cm")) }
                profile.weightKg?.let { SummaryRow("Peso", formatMeasure(it, "kg")) }
                recentRunningProblemLabel(profile)?.let {
                    SummaryRow("Problema recente de corrida", it)
                }
                Text(
                    text = "Peso e altura ficam só no perfil: o app não usa peso ou IMC para " +
                        "prescrever, não celebra perda de peso e não prescreve dieta.",
                    style = McTextStyles.caption,
                    color = McTheme.colors.textTertiary,
                    modifier = Modifier
                        .padding(top = 10.dp)
                        .testTag("profile-weight-note"),
                )
            }
        }
        item(key = "goal-header") { McSectionHeader(title = "Objetivo") }
        item(key = "goal") {
            McCard(variant = McCardVariant.INSET) {
                val plannedRace = raceEvents.any { it.status == RaceStatus.PLANNED }
                SummaryRow("Tipo de meta", goalLabel(profile))
                if (profile.goal != null) {
                    SummaryRow(
                        if (plannedRace) "Data da meta (registro)" else "Data da meta",
                        targetDateLabel(profile),
                    )
                    SummaryRow("Tempo alvo", targetTimeLabel(profile.goal?.targetTimeSec))
                }
                SummaryRow("Tempo disponível (teto)", availabilityLabel(profile))
                SummaryRow("Longão preferido", longRunPreferenceLabel(profile))
                SummaryRow("Treino forte preferido", qualityPreferenceLabel(profile))
                when {
                    plannedRace -> {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "A prova abaixo é a que vale para o plano: ela define o dia e a " +
                                "redução de volume nas semanas anteriores. Sua meta anterior fica " +
                                "só como registro.",
                            style = McTextStyles.caption,
                            color = colors.textTertiary,
                            modifier = Modifier.testTag("legacy-goal-note"),
                        )
                    }

                    profile.goal?.targetDate == null && profile.goal?.type?.isRace == true -> {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Sua meta é uma prova, mas está sem data. Sem a data, o app não " +
                                "sabe quando reduzir o volume antes da prova — adicione a prova abaixo.",
                            style = McTextStyles.caption,
                            color = colors.textTertiary,
                            modifier = Modifier.testTag("goal-missing-date-note"),
                        )
                    }
                }
            }
        }
        item(key = "race") {
            RaceEventCard(
                events = raceEvents,
                activities = raceActivities,
                projection = raceProjection,
                prediction = racePrediction,
                recovery = raceRecovery,
                message = raceMessage,
                today = today,
                hasLegacyRaceGoal = profile.goal?.let { goal ->
                    goal.type.isRace && goal.targetDate != null
                } == true,
                isApplying = isRaceActionApplying,
                raceSuccessTick = raceSuccessTick,
                cycleOverview = cycleOverview,
                cycleOverviewError = cycleOverviewError,
                onCycleClick = onCycleClick,
                onSave = onRaceSave,
                onComplete = onRaceComplete,
                onCancel = onRaceCancel,
                onNoShow = onRaceNoShow,
                onUndoAutoCompletion = onRaceUndoAutoCompletion,
                onConsumeMessage = onRaceConsumeMessage,
            )
        }
        item(key = "calibration-header") { McSectionHeader(title = "Seu limite de esforço") }
        if (showCalibrationHint) {
            item(key = "calibration-hint") {
                FirstRunTipCard(
                    tipId = FirstRunTipIds.CALIBRATION_HINT,
                    title = stringResource(R.string.tour_tip_calibration_hint_title),
                    body = stringResource(R.string.tour_tip_calibration_hint_body),
                    actionLabel = stringResource(R.string.guide_calibration_action),
                    onAction = onCalibrate,
                )
            }
        }
        item(key = "calibration") {
            val hasCalibration =
                profile.vdot != null ||
                    profile.lactateThresholdHeartRate != null ||
                    profile.thresholdPace != null
            McCard(variant = McCardVariant.INSET) {
                if (hasCalibration) {
                    profile.vdot?.let {
                        SummaryRow(
                            "Índice de aptidão",
                            String.format(Locale.forLanguageTag("pt-BR"), "%.1f", it),
                        )
                    }
                    profile.lactateThresholdHeartRate?.let { SummaryRow("FC no limite", "$it bpm") }
                    profile.thresholdPace?.let { SummaryRow("Ritmo no limite", "${it.format()} /km") }
                } else {
                    Text(
                        text = "Se você já sabe sua FC no limite, informe em Editar perfil. " +
                            "Ou calibre com uma prova recente ou um treino de 30 min.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary,
                    )
                }
                profile.vdotCalibratedAt?.let {
                    SummaryRow("Última calibração", calibrationDateLabel(it))
                }
                profile.vdotSource?.let {
                    SummaryRow("Origem da calibração", calibrationSourceLabel(it))
                }
                Spacer(modifier = Modifier.height(12.dp))
                McSecondaryButton(
                    text = if (hasCalibration) "Recalibrar" else "Calibrar agora",
                    onClick = onCalibrate,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("profile-calibrate-button"),
                )
            }
        }
        item(key = "routine-header") { McSectionHeader(title = "Rotina") }
        item(key = "routine") {
            McCard(variant = McCardVariant.INSET) {
                profile.restingHeartRate?.let { SummaryRow("FC de repouso", "$it bpm") }
                profile.maxHeartRateObserved?.let { SummaryRow("FC máxima vista", "$it bpm") }
                restingHeartRateOffer?.let { offer ->
                    ProfileUpdateOffer(
                        title = "Atualizar FC de repouso?",
                        body = "Média dos últimos 7 dias: ${offer.proposedBpm} bpm " +
                            "(${offer.days} ${if (offer.days == 1) "dia" else "dias"}). " +
                            "Seu perfil está com ${offer.currentBpm} bpm. Atualizar é uma escolha sua; " +
                            "seus dados de saúde não mudam.",
                        confirmLabel = "Atualizar para ${offer.proposedBpm} bpm",
                        dismissLabel = "Manter ${offer.currentBpm} bpm",
                        tagPrefix = "profile-rhr",
                        onConfirm = onRestingHeartRateUpdate,
                        onDismiss = onRestingHeartRateDismiss,
                    )
                }
                maxHeartRateOffer?.let { offer ->
                    ProfileUpdateOffer(
                        title = "Atualizar FC máxima?",
                        body = "Uma corrida registrada teve pico de ${offer.observedBpm} bpm, acima dos " +
                            "${offer.currentBpm} bpm do perfil. Atualizar troca só a FC máxima vista; " +
                            "as zonas continuam pela FC no limite.",
                        confirmLabel = "Atualizar para ${offer.observedBpm} bpm",
                        dismissLabel = "Manter ${offer.currentBpm} bpm",
                        tagPrefix = "profile-max-hr",
                        onConfirm = onMaxHeartRateUpdate,
                        onDismiss = onMaxHeartRateDismiss,
                    )
                }
                SummaryRow("Horário habitual", preferredTrainingTimeLabel(profile))
                SummaryRow("Fuso horário", timezoneLabel(profile.timezone))
                profile.city?.let { SummaryRow("Cidade", it) }
            }
        }
        item(key = "health-header") { McSectionHeader(title = "Saúde e dados") }
        item(key = "health") {
            McCard(variant = McCardVariant.INSET) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = "Sono, recuperação e oxigenação",
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.textPrimary,
                        )
                        Text(
                            text = "Seu painel de recuperação, com o que o Coach usa na prontidão.",
                            style = McTextStyles.caption,
                            color = colors.textSecondary,
                        )
                    }
                    McTextButton(
                        text = "Abrir",
                        onClick = onOpenHealth,
                        contentColor = colors.textSecondary,
                        modifier = Modifier.testTag("profile-open-health"),
                    )
                }
                val summary = health
                if (summary != null) {
                    val connected = isHealthConnectConnected(summary.status, summary.hasPermissions)
                    Spacer(modifier = Modifier.height(10.dp))
                    McPill(
                        text = healthConnectStatusLabel(
                            status = summary.status,
                            hasPermissions = summary.hasPermissions,
                            storedDays = summary.storedDays,
                        ),
                        containerColor = if (connected) colors.accentSoft else colors.surface,
                        contentColor = if (connected) colors.textPrimary else colors.textSecondary,
                        modifier = Modifier.testTag("profile-health-status"),
                    )
                    healthLastSyncLabel?.let { label ->
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = label,
                            style = McTextStyles.caption,
                            color = colors.textTertiary,
                        )
                    }
                } else if (healthCheckFailed) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Não foi possível verificar a Saúde agora.",
                        style = McTextStyles.caption,
                        color = colors.textSecondary,
                        modifier = Modifier.testTag("profile-health-error"),
                    )
                }
            }
        }
        item(key = "data") {
            McCard(variant = McCardVariant.INSET) {
                Text(
                    text = "Dados, clima e Coach",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.textPrimary,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Exporte ou apague seus dados, ligue a previsão do tempo e escolha onde o " +
                        "Coach responde e qual modelo usar. Nada sai deste aparelho sem uma ação sua.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary,
                )
                Spacer(modifier = Modifier.height(12.dp))
                McSecondaryButton(
                    text = "Gerenciar dados e serviços",
                    onClick = onManageData,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("profile-manage-data"),
                )
            }
        }
        item(key = "reminders-header") { McSectionHeader(title = "Lembretes") }
        item(key = "reminders") {
            NotificationReminderCard(
                preferredTrainingTimeMinutes = profile.preferredTrainingTimeMinutes,
            )
        }
        item(key = "help-header") { McSectionHeader(title = "Ajuda") }
        item(key = "guide") {
            McCard(variant = McCardVariant.INSET) {
                Text(
                    text = stringResource(R.string.profile_guide_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.textPrimary,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.profile_guide_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary,
                )
                Spacer(modifier = Modifier.height(12.dp))
                McSecondaryButton(
                    text = stringResource(R.string.profile_guide_action),
                    onClick = onShowGuide,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("profile-show-guide"),
                )
            }
        }
        item(key = "tutorial") {
            McCard(variant = McCardVariant.INSET) {
                Text(
                    text = "Rever o tutorial de boas-vindas",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.textPrimary,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Uma passada rápida pelas telas e cards do app e pelo que você " +
                        "mantém em dia para o coach acertar sempre.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary,
                )
                if (tutorialUpdateAvailable) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = stringResource(R.string.profile_tutorial_update),
                        style = McTextStyles.caption,
                        color = colors.accentText,
                        modifier = Modifier.testTag("profile-tutorial-update"),
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
                McSecondaryButton(
                    text = "Rever tutorial",
                    onClick = onShowTutorial,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("profile-show-tutorial"),
                )
                Spacer(modifier = Modifier.height(8.dp))
                McSecondaryButton(
                    text = "Rever passos iniciais",
                    onClick = onShowChecklist,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("profile-show-checklist"),
                )
            }
        }
    }
}

@Composable
private fun ProfileUpdateOffer(
    title: String,
    body: String,
    confirmLabel: String,
    dismissLabel: String,
    tagPrefix: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = McTheme.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("$tagPrefix-offer"),
    ) {
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = colors.textPrimary,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = body,
            style = McTextStyles.caption,
            color = colors.textSecondary,
        )
        Spacer(modifier = Modifier.height(8.dp))
        McSecondaryButton(
            text = confirmLabel,
            onClick = onConfirm,
            minHeight = 48.dp,
            horizontalPadding = 16.dp,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("$tagPrefix-update"),
        )
        McTextButton(
            text = dismissLabel,
            onClick = onDismiss,
            trailingArrow = false,
            contentColor = colors.textSecondary,
            modifier = Modifier.testTag("$tagPrefix-dismiss"),
        )
    }
}

@Composable
internal fun SummaryRow(label: String, value: String) {
    val colors = McTheme.colors
    val modifier = Modifier
        .fillMaxWidth()
        .padding(vertical = 6.dp)
    if (LocalDensity.current.fontScale >= LARGE_TEXT_SCALE) {
        Column(modifier = modifier) {
            Text(text = label, style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
            Spacer(modifier = Modifier.size(2.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall,
                color = colors.textPrimary,
                textAlign = TextAlign.End,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    } else {
        Row(
            modifier = modifier,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(text = label, style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall,
                color = colors.textPrimary,
                textAlign = TextAlign.End,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

private const val LARGE_TEXT_SCALE = 1.5f

private fun formatMeasure(value: Double, unit: String): String {
    val text = if (value % 1.0 == 0.0) {
        value.toInt().toString()
    } else {
        String.format(Locale.forLanguageTag("pt-BR"), "%.1f", value)
    }
    return "$text $unit"
}
