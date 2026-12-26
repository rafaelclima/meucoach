package com.meucoach.app.ui.today

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Assignment
import androidx.compose.material.icons.automirrored.outlined.DirectionsRun
import androidx.compose.material.icons.automirrored.outlined.TrendingDown
import androidx.compose.material.icons.automirrored.outlined.TrendingFlat
import androidx.compose.material.icons.automirrored.outlined.TrendingUp
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.meucoach.app.R
import com.meucoach.app.firstrun.FirstRunTipIds
import com.meucoach.app.ui.common.ProfileAvatar
import com.meucoach.app.ui.common.readinessLabel
import com.meucoach.app.ui.firstrun.FirstRunTipCard
import com.meucoach.app.ui.replan.ReplanChangesSheet
import com.meucoach.app.ui.replan.ReplanMessageCard
import com.meucoach.app.ui.replan.ReplanRequestSheet
import com.meucoach.app.ui.replan.ReplanSuggestionCard
import com.meucoach.app.ui.replan.ReplanUiState
import com.meucoach.app.ui.tutorial.TourSpotlightAnchors
import com.meucoach.app.ui.tutorial.TourSpotlightStep
import com.meucoach.core.designsystem.component.LocalBottomBarClearance
import com.meucoach.core.designsystem.component.McCard
import com.meucoach.core.designsystem.component.McCardVariant
import com.meucoach.core.designsystem.component.McCompactPill
import com.meucoach.core.designsystem.component.McConfidenceBadge
import com.meucoach.core.designsystem.component.McDivider
import com.meucoach.core.designsystem.component.McGauge
import com.meucoach.core.designsystem.component.McPill
import com.meucoach.core.designsystem.component.McPrimaryButton
import com.meucoach.core.designsystem.component.McSecondaryButton
import com.meucoach.core.designsystem.component.McSignalDot
import com.meucoach.core.designsystem.component.McStat
import com.meucoach.core.designsystem.component.McStatusLabel
import com.meucoach.core.designsystem.component.McTextButton
import com.meucoach.core.designsystem.theme.McColors
import com.meucoach.core.designsystem.theme.McTextStyles
import com.meucoach.core.designsystem.theme.McTheme
import com.meucoach.core.domain.load.LoadDataState
import com.meucoach.core.domain.load.LoadMetric
import com.meucoach.core.domain.prescription.PrescriptionAdjustment
import com.meucoach.core.domain.prescription.QualityBlockReason
import com.meucoach.core.domain.prescription.SessionStatus
import com.meucoach.core.domain.prescription.SessionSwapper
import com.meucoach.core.domain.prescription.SwapResult
import com.meucoach.core.domain.prescription.WeeklyPlan
import com.meucoach.core.domain.prescription.WorkoutType
import com.meucoach.core.model.DataConfidence
import com.meucoach.core.model.SessionDayPreferences
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.util.Locale
import kotlin.math.round

@Composable
fun TodayScreen(
    onDemoAction: (String) -> Unit,
    modifier: Modifier = Modifier,
    state: TodayUiState,
    onCheckInClick: () -> Unit = {},
    onTrendsClick: () -> Unit = {},
    onActivityClick: (String) -> Unit = {},
    onProfileClick: () -> Unit = {},
    onImportClick: () -> Unit = {},
    onHealthClick: () -> Unit = {},
    checklistState: FirstRunChecklistState = FirstRunChecklistState(isLoading = false, dismissed = true),
    tourAnchors: TourSpotlightAnchors? = null,
    onChecklistDismiss: () -> Unit = {},
    onCompleteWithActivity: (LocalDate, String, Int?) -> Unit = { _, _, _ -> },
    onCompleteManually: (LocalDate, Int, Int, com.meucoach.core.model.ActivityModality) -> Unit = { _, _, _, _ -> },
    onReplaceWithActivity: (LocalDate, String) -> Unit = { _, _ -> },
    onSkipSession: (LocalDate, String) -> Unit = { _, _ -> },
    onSwapSession: (LocalDate, LocalDate) -> Unit = { _, _ -> },
    onMoveSession: (LocalDate, LocalDate, Int?) -> Unit = { _, _, _ -> },
    onCompleteRace: (String?) -> Unit = {},
    onDeclineRaceOffer: (String) -> Unit = {},
    onCancelRace: () -> Unit = {},
    onNoShowRace: () -> Unit = {},
    onUndoAutoRaceCompletion: (String) -> Unit = {},
    onConsumeCompletionMessage: () -> Unit = {},
    onTreadmillHeatOverride: (Boolean) -> Unit = {},
    onAcceptLowImpactWalk: () -> Unit = {},
    onDeclineLowImpactWalk: () -> Unit = {},
    onUndoLowImpactWalk: () -> Unit = {},
    replan: ReplanUiState = ReplanUiState(),
    onReplanRequest: () -> Unit = {},
    onDayPreferences: (SessionDayPreferences) -> Unit = {},
    onOpenProfileDayPreferences: () -> Unit = {},
    availabilityMinutes: Map<DayOfWeek, Int> = emptyMap(),
    onReplanAccept: () -> Unit = {},
    onReplanDecline: () -> Unit = {},
    onReplanDismissSuggestion: () -> Unit = {},
    onReplanSuppress: () -> Unit = {},
    onReplanConsumeMessage: () -> Unit = {},
    onReplanCancelAnticipation: () -> Unit = {},
) {
    val today = state.today
    var swapOpen by remember { mutableStateOf(false) }
    var startOpen by remember { mutableStateOf(false) }
    var completionOpen by remember { mutableStateOf(false) }
    var correctionOpen by remember { mutableStateOf(false) }
    var changesOpen by remember { mutableStateOf(false) }
    var explanationSource by remember { mutableStateOf<ExplanationSource?>(null) }
    var briefingOpen by remember { mutableStateOf(false) }
    var cycleOpen by remember { mutableStateOf(false) }
    var weatherHourlyOpen by remember { mutableStateOf(false) }
    var explicitFlow by remember { mutableStateOf<TodayReplanFlow?>(null) }
    var pendingDismissed by remember { mutableStateOf<DismissedReplanRequest?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }
    val bottomBarClearance = LocalBottomBarClearance.current
    val scope = rememberCoroutineScope()
    val planExplanation = remember(state.plan) { state.plan?.let(::buildPlanExplanation) }
    val explicitFlowActive = explicitFlow != null

    fun startExplicitFlow(kind: TodayReplanKind, fromDate: LocalDate? = null) {
        explicitFlow = TodayReplanFlow(
            kind = kind,
            fromDate = fromDate,
            baselineResultId = replan.explicitResultId,
            phase = if (kind == TodayReplanKind.REPLAN_WEEK) {
                TodayReplanPhase.LOADING
            } else {
                TodayReplanPhase.CHOOSING
            },
        )
    }

    fun dismissExplicitFlow(flow: TodayReplanFlow) {
        when (flow.phase) {
            TodayReplanPhase.LOADING -> {
                pendingDismissed = DismissedReplanRequest(
                    kind = flow.kind,
                    fromDate = flow.fromDate,
                    baselineResultId = flow.baselineResultId,
                )
                explicitFlow = null
            }

            TodayReplanPhase.REVIEW -> {
                onReplanDismissSuggestion()
                onReplanConsumeMessage()
                explicitFlow = null
            }

            TodayReplanPhase.CHOOSING, TodayReplanPhase.FAILED -> explicitFlow = null
        }
    }

    fun declineExplicitFlow() {
        onReplanDecline()
        explicitFlow = null
    }

    fun editExplicitSelection(flow: TodayReplanFlow) {
        onReplanDismissSuggestion()
        onReplanConsumeMessage()
        explicitFlow = flow.copy(
            phase = TodayReplanPhase.CHOOSING,
            errorMessage = null,
            acceptRequested = false,
        )
    }

    fun clearSelectionError(flow: TodayReplanFlow?) {
        if (flow?.phase == TodayReplanPhase.FAILED) {
            explicitFlow = flow.copy(phase = TodayReplanPhase.CHOOSING, errorMessage = null)
        }
    }

    LaunchedEffect(explicitFlow, replan.explicitResultId) {
        val flow = explicitFlow ?: return@LaunchedEffect
        val next = flow.acceptResult(replan)
        if (next != flow) {
            if (next.phase == TodayReplanPhase.FAILED) onReplanConsumeMessage()
            explicitFlow = next
        }
    }

    LaunchedEffect(explicitFlow, replan.isApplying, replan.suggestion, replan.message) {
        val flow = explicitFlow ?: return@LaunchedEffect
        if (flow.phase != TodayReplanPhase.REVIEW || !flow.acceptRequested || replan.isApplying) {
            return@LaunchedEffect
        }
        // Success clears the proposal and publishes the confirmation message;
        // stale/rejected outcomes keep the proposal and only show a warning in
        // the review card, so the sheet stays open for another decision.
        if (replan.suggestion == null && replan.message != null) {
            val message = replan.message
            explicitFlow = null
            scope.launch { snackbarHostState.showSnackbar(message) }
        }
    }

    LaunchedEffect(state.plan, explicitFlow?.kind) {
        val flow = explicitFlow ?: return@LaunchedEffect
        if (state.plan == null &&
            (flow.kind == TodayReplanKind.MOVE_SESSION || flow.kind == TodayReplanKind.DAY_PREFERENCES)
        ) {
            explicitFlow = null
        }
    }

    LaunchedEffect(pendingDismissed?.baselineResultId, replan.explicitResultId) {
        val pending = pendingDismissed ?: return@LaunchedEffect
        if (replan.explicitResultId <= pending.baselineResultId) return@LaunchedEffect
        val message = replan.message
        if (message != null) {
            pendingDismissed = null
            onReplanConsumeMessage()
            scope.launch { snackbarHostState.showSnackbar(message) }
            return@LaunchedEffect
        }
        if (replan.suggestion != null) {
            val result = snackbarHostState.showSnackbar(
                message = "Sugestão pronta.",
                actionLabel = "Ver",
            )
            pendingDismissed = null
            if (result == SnackbarResult.ActionPerformed) {
                explicitFlow = TodayReplanFlow(
                    kind = pending.kind,
                    fromDate = pending.fromDate,
                    baselineResultId = pending.baselineResultId,
                    phase = TodayReplanPhase.REVIEW,
                )
            } else {
                onReplanDismissSuggestion()
                onReplanConsumeMessage()
            }
        } else {
            pendingDismissed = null
        }
    }

    val openExplanation: (ExplanationSource) -> Unit = { source ->
        val available = when (source) {
            ExplanationSource.READINESS -> state.readinessExplanation
            ExplanationSource.WORKOUT -> state.explanation
            ExplanationSource.PLAN -> planExplanation
        }
        if (available != null) {
            explanationSource = source
        } else {
            onDemoAction("Configure seu perfil para ver a explicação.")
        }
    }
    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(McTheme.colors.background)
                .statusBarsPadding()
                .testTag("today-list"),
            contentPadding = PaddingValues(
                start = 20.dp,
                end = 20.dp,
                top = 20.dp,
                bottom = 28.dp + bottomBarClearance,
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item { Greeting(state = state, onProfileClick = onProfileClick) }
            state.weather?.let { weather ->
                item {
                    TodayWeatherCard(
                        weather = weather,
                        onHourlyClick = { weatherHourlyOpen = true },
                    )
                }
            }
            if (checklistState.shouldShow) {
                item {
                    FirstRunChecklistCard(
                        state = checklistState,
                        onCheckIn = onCheckInClick,
                        onImport = onImportClick,
                        onHealth = onHealthClick,
                        onDismiss = onChecklistDismiss,
                    )
                }
            }
            if (checklistState.showCheckInTip) {
                item {
                    FirstRunTipCard(
                        tipId = FirstRunTipIds.CHECK_IN,
                        title = stringResource(R.string.first_run_tip_checkin_title),
                        body = stringResource(R.string.first_run_tip_checkin_body),
                    )
                }
            }
            if (state.isSyncingData) {
                item {
                    SyncingDataNotice()
                }
            }
            item {
                TourAnchorBox(
                    step = TourSpotlightStep.READINESS,
                    anchors = tourAnchors,
                    modifier = Modifier.testTag("tour-anchor-readiness"),
                ) {
                    ReadinessCard(
                        state = state,
                        onWhyClick = { openExplanation(ExplanationSource.READINESS) },
                        onHealthClick = onHealthClick,
                        onCheckInClick = onCheckInClick,
                    )
                }
            }
            val todaySession = state.plan?.sessions?.firstOrNull { it.date == today }
            val hasPlannedSessionToday = todaySession?.status == SessionStatus.PLANNED
            val canCorrectManual = todaySession?.status == SessionStatus.DONE &&
                todaySession.completionEvidence == com.meucoach.core.model.CompletionEvidence.MANUAL &&
                state.activitySuggestions.isNotEmpty()
            val raceEvent = state.raceEvent
            if (raceEvent != null) {
                item {
                    RaceDayCard(
                        event = raceEvent,
                        projection = state.raceProjection,
                        prediction = state.racePrediction,
                        activityAvailable = state.raceActivityAvailable,
                        suggestions = state.activitySuggestions,
                        completionMessage = state.completionMessage,
                        onComplete = onCompleteRace,
                        confirmationOffer = state.raceOffer,
                        onDeclineConfirmationOffer = onDeclineRaceOffer,
                        onCancel = onCancelRace,
                        onNoShow = onNoShowRace,
                        onUndoAutoCompletion = onUndoAutoRaceCompletion,
                        onConsumeMessage = onConsumeCompletionMessage,
                        onActivityClick = onActivityClick,
                    )
                }
            } else {
                item {
                    TourAnchorBox(
                        step = TourSpotlightStep.WORKOUT,
                        anchors = tourAnchors,
                        modifier = Modifier.testTag("tour-anchor-workout"),
                    ) {
                        NextWorkoutCard(
                            workout = state.workout,
                            prescription = state.prescription,
                            briefing = state.briefing,
                            session = todaySession,
                            execution = state.todayExecution,
                            canComplete = hasPlannedSessionToday,
                            canCorrectManual = canCorrectManual,
                            completionMessage = state.completionMessage,
                            qualityRestored = state.qualityRestored,
                            recovery = state.recovery,
                            onSwapClick = { swapOpen = true },
                            onStartClick = { startOpen = true },
                            onCompleteClick = { completionOpen = true },
                            onCorrectClick = { correctionOpen = true },
                            onConsumeMessage = onConsumeCompletionMessage,
                            onWhyClick = { openExplanation(ExplanationSource.WORKOUT) },
                            onBriefingClick = { briefingOpen = true },
                            onActivityClick = onActivityClick,
                            heatOverrideAvailable = state.treadmillHeatOverrideAvailable,
                            heatOverridden = state.treadmillHeatOverride,
                            heatForecastHourLabel = (state.weather as? TodayWeatherUi.Forecast)
                                ?.targetHourLabel,
                            onTreadmillOverride = onTreadmillHeatOverride,
                            lowImpactOfferDate = state.lowImpactOfferDate,
                            lowImpactAccepted = state.lowImpactAccepted,
                            onAcceptLowImpact = onAcceptLowImpactWalk,
                            onDeclineLowImpact = onDeclineLowImpactWalk,
                            onUndoLowImpact = onUndoLowImpactWalk,
                        )
                    }
                }
            }
            if (!state.hasCheckedIn) {
                // Pendente é ação de hoje: fica logo após o treino, antes do
                // contexto semanal; concluído vira revisão secundária no rodapé.
                item { CheckInCard(done = false, onCheckInClick = onCheckInClick) }
            }
            state.plan?.let { plan ->
                item {
                    TourAnchorBox(
                        step = TourSpotlightStep.PLAN,
                        anchors = tourAnchors,
                        modifier = Modifier.testTag("tour-anchor-plan"),
                    ) {
                        PlanWeekCard(
                            plan = plan,
                            today = today,
                            prescription = state.prescription,
                            prescriptions = state.weekPrescriptions,
                            replan = replan,
                            raceEvent = raceEvent,
                            eventDates = state.eventDates,
                            recovery = state.recovery,
                            onSkip = onSkipSession,
                            onExplain = { openExplanation(ExplanationSource.PLAN) },
                            onReplan = {
                                startExplicitFlow(TodayReplanKind.REPLAN_WEEK)
                                onReplanRequest()
                            },
                            onAdjustDays = { startExplicitFlow(TodayReplanKind.DAY_PREFERENCES) },
                            onMoveRequest = { startExplicitFlow(TodayReplanKind.MOVE_SESSION, it) },
                            onShowChanges = { changesOpen = true },
                            onCancelAnticipation = onReplanCancelAnticipation,
                            cycleOverview = state.cycleOverview,
                            onCycleClick = { cycleOpen = true },
                        )
                    }
                }
                if (!explicitFlowActive) {
                    if (replan.suggestion != null) {
                        item {
                            ReplanSuggestionCard(
                                state = replan,
                                onAccept = onReplanAccept,
                                onDecline = onReplanDecline,
                                onSuppress = onReplanSuppress,
                            )
                        }
                    } else {
                        replan.message?.let { message ->
                            item {
                                ReplanMessageCard(
                                    message = message,
                                    onDismiss = onReplanConsumeMessage,
                                    canCancelAnticipation = replan.canCancelAnticipation,
                                    isUndoing = replan.isUndoing,
                                    onCancelAnticipation = onReplanCancelAnticipation,
                                    onShowChanges = replan.lastChange?.let { { changesOpen = true } },
                                )
                            }
                        }
                    }
                }
            }
            state.nextWeekPlan?.let { nextPlan ->
                item {
                    NextWeekPreviewCard(plan = nextPlan)
                }
            }
            item {
                WeeklyLoadCard(state = state, onTrendsClick = onTrendsClick)
            }
            if (state.hasCheckedIn) {
                item { CheckInCard(done = true, onCheckInClick = onCheckInClick) }
            }
            state.recentActivity?.let { activity ->
                item {
                    RecentActivityCard(
                        activity = activity,
                        onClick = { onActivityClick(activity.id) },
                    )
                }
            }
        }

        if (state.raceEvent == null && swapOpen) {
            SwapSessionDialog(
                plan = state.plan,
                today = today,
                raceDates = state.eventDates,
                onDismiss = { swapOpen = false },
                onSwap = { first, second ->
                    onSwapSession(first, second)
                    swapOpen = false
                },
            )
        }
        if (state.raceEvent == null && startOpen) {
            val hasPlannedSession = state.plan?.sessions?.any {
                it.date == today && it.status == SessionStatus.PLANNED
            } == true
            WorkoutSessionDialog(
                workout = state.workout,
                hasPlannedSession = hasPlannedSession,
                onDismiss = { startOpen = false },
                onFinish = {
                    startOpen = false
                    completionOpen = true
                },
            )
        }
        if (state.raceEvent == null && completionOpen) {
            CompleteSessionDialog(
                date = today,
                suggestions = state.activitySuggestions,
                prescribedDurationMin = state.prescription?.prescribedDurationMin,
                onDismiss = { completionOpen = false },
                onLinkActivity = { activityId, rpe ->
                    onCompleteWithActivity(today, activityId, rpe)
                    completionOpen = false
                },
                initialModality = if (state.treadmillHeatOverride) {
                    com.meucoach.core.model.ActivityModality.TREADMILL
                } else {
                    com.meucoach.core.model.ActivityModality.UNKNOWN
                },
                onManual = { durationMin, rpe, modality ->
                    onCompleteManually(today, durationMin, rpe, modality)
                    completionOpen = false
                },
            )
        }
        if (state.raceEvent == null && correctionOpen) {
            ReplaceSessionDialog(
                suggestions = state.activitySuggestions,
                onDismiss = { correctionOpen = false },
                onReplace = { activityId ->
                    onReplaceWithActivity(today, activityId)
                    correctionOpen = false
                },
            )
        }
        explanationSource?.let { source ->
            val explanation = when (source) {
                ExplanationSource.READINESS -> state.readinessExplanation
                ExplanationSource.WORKOUT -> state.explanation
                ExplanationSource.PLAN -> planExplanation
            }
            explanation?.let {
                val checkInAction = when (source) {
                    ExplanationSource.READINESS -> !state.hasCheckedIn

                    ExplanationSource.WORKOUT ->
                        state.prescription?.qualityBlockReason == QualityBlockReason.SUBJECTIVE_MISSING

                    ExplanationSource.PLAN -> false
                }
                ExplanationSheet(
                    title = when (source) {
                        ExplanationSource.READINESS -> "Por que esta prontidão?"
                        ExplanationSource.WORKOUT -> "Por que este treino?"
                        ExplanationSource.PLAN -> "Por que este plano?"
                    },
                    explanation = it,
                    onDismiss = { explanationSource = null },
                    confidenceContext = if (source == ExplanationSource.PLAN) "Plano" else null,
                    planVersion = if (source == ExplanationSource.PLAN) replan.planVersion else null,
                    onCheckIn = if (checkInAction) {
                        {
                            explanationSource = null
                            onCheckInClick()
                        }
                    } else {
                        null
                    },
                    onAdjustDays = if (source == ExplanationSource.PLAN &&
                        state.plan?.sessions?.any { session -> session.date.isAfter(today) } == true
                    ) {
                        {
                            explanationSource = null
                            startExplicitFlow(TodayReplanKind.DAY_PREFERENCES)
                        }
                    } else {
                        null
                    },
                )
            }
        }
        explicitFlow?.let { flow ->
            when (flow.kind) {
                TodayReplanKind.MOVE_SESSION -> {
                    val fromDate = flow.fromDate
                    val weekPlan = state.plan
                    if (fromDate != null && weekPlan != null) {
                        MoveSessionSheet(
                            plan = weekPlan,
                            fromDate = fromDate,
                            availabilityMinutes = availabilityMinutes,
                            today = today,
                            eventDates = state.eventDates,
                            step = flow.toStep(replan),
                            onDismiss = { dismissExplicitFlow(flow) },
                            onSubmit = { toDate, targetMinutes ->
                                val baseline = replan.explicitResultId
                                explicitFlow = flow.copy(
                                    phase = TodayReplanPhase.LOADING,
                                    baselineResultId = baseline,
                                    errorMessage = null,
                                    acceptRequested = false,
                                )
                                onMoveSession(fromDate, toDate, targetMinutes)
                            },
                            onAccept = {
                                explicitFlow = explicitFlow?.copy(acceptRequested = true)
                                onReplanAccept()
                            },
                            onDecline = { declineExplicitFlow() },
                            onEditSelection = { editExplicitSelection(flow) },
                            onSelectionChanged = { clearSelectionError(explicitFlow) },
                        )
                    }
                }

                TodayReplanKind.DAY_PREFERENCES -> {
                    val weekPlan = state.plan
                    if (weekPlan != null) {
                        WeekDayPreferenceSheet(
                            plan = weekPlan,
                            availabilityMinutes = availabilityMinutes,
                            today = today,
                            initialPreferences = remember(weekPlan) { currentWeekPreferences(weekPlan) },
                            onDismiss = { dismissExplicitFlow(flow) },
                            onSubmit = { prefs ->
                                val baseline = replan.explicitResultId
                                explicitFlow = flow.copy(
                                    phase = TodayReplanPhase.LOADING,
                                    baselineResultId = baseline,
                                    errorMessage = null,
                                    acceptRequested = false,
                                )
                                onDayPreferences(prefs)
                            },
                            onChangeDefault = {
                                explicitFlow = null
                                onOpenProfileDayPreferences()
                            },
                            step = flow.toStep(replan),
                            onAccept = {
                                explicitFlow = explicitFlow?.copy(acceptRequested = true)
                                onReplanAccept()
                            },
                            onDecline = { declineExplicitFlow() },
                            onEditSelection = { editExplicitSelection(flow) },
                            onSelectionChanged = { clearSelectionError(explicitFlow) },
                        )
                    }
                }

                TodayReplanKind.REPLAN_WEEK -> {
                    ReplanRequestSheet(
                        step = flow.toStep(replan),
                        onDismiss = { dismissExplicitFlow(flow) },
                        onAccept = {
                            explicitFlow = explicitFlow?.copy(acceptRequested = true)
                            onReplanAccept()
                        },
                        onDecline = { declineExplicitFlow() },
                    )
                }
            }
        }
        if (changesOpen) {
            replan.lastChange?.let { change ->
                ReplanChangesSheet(change = change, onDismiss = { changesOpen = false })
            }
        }
        if (state.raceEvent == null && briefingOpen) {
            SessionBriefingSheet(
                state = state.briefing
                    ?.let { SessionBriefingSheetState.Ready(it) }
                    ?: SessionBriefingSheetState.Empty,
                onDismiss = { briefingOpen = false },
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
        if (weatherHourlyOpen) {
            val forecast = state.weather as? TodayWeatherUi.Forecast
            if (forecast != null) {
                WeatherHourlySheet(
                    forecast = forecast,
                    onDismiss = { weatherHourlyOpen = false },
                )
            } else {
                weatherHourlyOpen = false
            }
        }
        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 16.dp + bottomBarClearance),
        )
    }
}

private enum class ExplanationSource { READINESS, WORKOUT, PLAN }

@Composable
private fun Greeting(state: TodayUiState, onProfileClick: () -> Unit) {
    val colors = McTheme.colors
    val largeText = LocalDensity.current.fontScale >= 1.5f
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = if (state.athleteName.isBlank()) {
                    state.greeting
                } else {
                    "${state.greeting}, ${state.athleteName}"
                },
                style = MaterialTheme.typography.headlineLarge,
                color = colors.textPrimary,
            )
            Spacer(modifier = Modifier.height(4.dp))
            // At 200% the date/city pair gets its own line so the separator never
            // dangles at the end of a wrapped line.
            val subtitle = when {
                state.cityLabel.isBlank() -> state.dateLine
                largeText -> "${state.dateLine}\n${state.cityLabel}"
                else -> "${state.dateLine} · ${state.cityLabel}"
            }
            Text(
                text = subtitle,
                style = McTextStyles.caption,
                color = colors.textSecondary,
            )
        }
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .clickable(
                    onClick = onProfileClick,
                    role = Role.Button,
                )
                .semantics { contentDescription = "Abrir perfil" }
                .background(colors.surface)
                .border(1.dp, colors.borderSubtle, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            ProfileAvatar(
                name = state.athleteName,
                avatarPath = state.avatarPath,
                size = 44.dp,
            )
        }
    }
}

/**
 * Compact weather context (ADR 0079). It is context only: no number is shown
 * when the forecast is missing, and the card never changes the day's decision.
 * The treadmill day override lives in the workout card, next to the targets it
 * changes, so this card stays purely informational.
 */
@Composable
private fun TodayWeatherCard(weather: TodayWeatherUi, onHourlyClick: () -> Unit = {}) {
    val colors = McTheme.colors
    Column {
        McCard(
            variant = McCardVariant.INSET,
            modifier = Modifier
                .testTag("today-weather-card")
                .semantics(mergeDescendants = true) {
                    contentDescription = weather.accessibilityLabel
                },
        ) {
            Text(text = "CLIMA", style = McTextStyles.overline, color = colors.textTertiary)
            Spacer(modifier = Modifier.height(6.dp))
            when (weather) {
                TodayWeatherUi.Loading -> Text(
                    text = "Consultando previsão…",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary,
                    modifier = Modifier.testTag("today-weather-loading"),
                )

                TodayWeatherUi.Unavailable -> {
                    Text(
                        text = "Sem previsão agora.",
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.textPrimary,
                        modifier = Modifier.testTag("today-weather-unavailable"),
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "O check-in continua valendo.",
                        style = McTextStyles.caption,
                        color = colors.textSecondary,
                    )
                }

                is TodayWeatherUi.Forecast -> {
                    Text(
                        text = weather.headline,
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.textPrimary,
                        modifier = Modifier.testTag("today-weather-headline"),
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = weather.sourceLine,
                        style = McTextStyles.caption,
                        color = colors.textSecondary,
                        modifier = Modifier.testTag("today-weather-source"),
                    )
                    if (weather.hours.isNotEmpty()) {
                        McTextButton(
                            text = "Ver hora a hora",
                            onClick = onHourlyClick,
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
    }
}

@Composable
private fun ReadinessCard(
    state: TodayUiState,
    onWhyClick: () -> Unit,
    onHealthClick: () -> Unit,
    onCheckInClick: () -> Unit,
) {
    val colors = McTheme.colors
    val largeText = LocalDensity.current.fontScale >= 1.5f
    val pendingCheckIn = !state.hasCheckedIn
    val hasCheckInCallout = !state.readinessHasData || pendingCheckIn
    McCard(variant = McCardVariant.ELEVATED) {
        if (largeText) {
            Column(modifier = Modifier.testTag("readiness-large-text")) {
                Text(
                    text = "PRONTIDÃO",
                    style = McTextStyles.overline,
                    color = colors.textTertiary,
                )
                Spacer(modifier = Modifier.height(4.dp))
                McConfidenceBadge(confidence = state.readinessConfidence)
                if (pendingCheckIn) {
                    Spacer(modifier = Modifier.height(8.dp))
                    ReadinessCheckInStatus()
                }
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "PRONTIDÃO",
                    style = McTextStyles.overline,
                    color = colors.textTertiary,
                )
                McConfidenceBadge(confidence = state.readinessConfidence)
            }
            if (pendingCheckIn) {
                Spacer(modifier = Modifier.height(8.dp))
                ReadinessCheckInStatus()
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        if (state.readinessHasData) {
            if (largeText) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    McGauge(
                        score = state.readinessScore,
                        level = state.readinessLevel,
                        levelLabel = readinessLabel(state.readinessLevel),
                        size = 132.dp,
                        strokeWidth = 9.dp,
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        state.readinessSignals.forEach { signal ->
                            ReadinessSignalRow(signal = signal, largeText = true)
                        }
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    McGauge(
                        score = state.readinessScore,
                        level = state.readinessLevel,
                        levelLabel = readinessLabel(state.readinessLevel),
                        size = 132.dp,
                        strokeWidth = 9.dp,
                    )
                    Spacer(modifier = Modifier.width(16.dp))
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        state.readinessSignals.forEach { signal ->
                            ReadinessSignalRow(signal = signal, largeText = false)
                        }
                    }
                }
            }
            if (pendingCheckIn) {
                Spacer(modifier = Modifier.height(12.dp))
                ReadinessCheckInCallout(
                    title = "Falta o check-in de hoje",
                    body = "Responda 4 perguntas para ajustar o treino.",
                    actionLabel = "Fazer check-in",
                    onAction = onCheckInClick,
                    containerTag = "readiness-checkin-pending",
                    actionTag = "readiness-checkin-action",
                )
            }
        } else {
            ReadinessCheckInCallout(
                title = "Sem dados",
                body = "Ainda não há check-in ou métricas de recuperação hoje.",
                actionLabel = "Fazer check-in",
                onAction = onCheckInClick,
                containerTag = "readiness-no-data",
                actionTag = "readiness-check-in",
            )
        }
        if (hasCheckInCallout) {
            Spacer(modifier = Modifier.height(12.dp))
            McDivider()
            Spacer(modifier = Modifier.height(4.dp))
        } else {
            Spacer(modifier = Modifier.height(4.dp))
        }
        McTextButton(
            text = "Por que esta prontidão?",
            onClick = onWhyClick,
            trailingArrow = true,
            contentColor = colors.textSecondary,
            modifier = Modifier.align(Alignment.Start).heightIn(min = 48.dp).testTag("readiness-why-link"),
        )
        McTextButton(
            text = "Ver recuperação",
            onClick = onHealthClick,
            trailingArrow = true,
            contentColor = colors.textSecondary,
            modifier = Modifier
                .align(Alignment.Start)
                .heightIn(min = 48.dp)
                .testTag("readiness-health-link"),
        )
    }
}

@Composable
private fun ReadinessCheckInStatus(modifier: Modifier = Modifier) {
    val colors = McTheme.colors
    // UX-HOJE-13: accentSoft background is allowed for phase/event pills; text stays
    // textPrimary (never lime/accentText) to keep AA on both brands.
    McCompactPill(
        text = "Check-in pendente",
        containerColor = colors.accentSoft,
        contentColor = colors.textPrimary,
        modifier = modifier.testTag("readiness-checkin-status"),
    )
}

@Composable
private fun ReadinessCheckInCallout(
    title: String,
    body: String,
    actionLabel: String,
    onAction: () -> Unit,
    containerTag: String,
    actionTag: String,
    modifier: Modifier = Modifier,
) {
    val colors = McTheme.colors
    Surface(
        modifier = modifier.fillMaxWidth().testTag(containerTag),
        shape = MaterialTheme.shapes.medium,
        color = colors.accentSoft,
        border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.35f)),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.Assignment,
                    contentDescription = null,
                    tint = colors.textPrimary,
                    modifier = Modifier.padding(top = 1.dp).size(20.dp),
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.textPrimary,
                    modifier = Modifier.semantics { heading() },
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = body,
                style = McTextStyles.caption,
                color = colors.textSecondary,
            )
            Spacer(modifier = Modifier.height(10.dp))
            McSecondaryButton(
                text = actionLabel,
                onClick = onAction,
                minHeight = 48.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag(actionTag),
            )
        }
    }
}

@Composable
private fun ReadinessSignalRow(signal: ReadinessSignalUi, largeText: Boolean) {
    val colors = McTheme.colors
    val toneColor = when (signal.tone) {
        SignalTone.POSITIVE -> colors.success
        SignalTone.NEUTRAL -> colors.textTertiary
        SignalTone.WARNING -> colors.warning
    }
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
        McSignalDot(
            color = toneColor,
            modifier = Modifier.padding(top = 5.dp),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = signal.label,
                style = McTextStyles.caption,
                color = colors.textTertiary,
                maxLines = if (largeText) 2 else 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text = signal.value,
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.textPrimary,
                    maxLines = 1,
                    softWrap = false,
                )
                signal.hint?.takeIf { it.isNotBlank() }?.let { hint ->
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "· $hint",
                        style = McTextStyles.caption,
                        color = colors.textTertiary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                }
            }
        }
    }
}

@Composable
private fun NextWorkoutCard(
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
    heatOverrideAvailable: Boolean = false,
    heatOverridden: Boolean = false,
    heatForecastHourLabel: String? = null,
    onTreadmillOverride: (Boolean) -> Unit = {},
    lowImpactOfferDate: java.time.LocalDate? = null,
    lowImpactAccepted: Boolean = false,
    onAcceptLowImpact: () -> Unit = {},
    onDeclineLowImpact: () -> Unit = {},
    onUndoLowImpact: () -> Unit = {},
) {
    val colors = McTheme.colors
    val stackAtLargeFont = LocalDensity.current.fontScale >= 1.5f
    val done = session?.status == SessionStatus.DONE
    val closed = session?.status == SessionStatus.CLOSED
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

        else -> null
    }
    val zone = workout.zone.takeUnless { it.isBlank() || it == "—" }
    McCard(modifier = Modifier.testTag("today-workout-card")) {
        Text(text = "TREINO DE HOJE", style = McTextStyles.overline, color = colors.textTertiary)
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
                    text = todayDoneNote(session),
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
            modifier = Modifier.testTag("today-workout-title"),
        )
        status?.let {
            Spacer(modifier = Modifier.height(6.dp))
            McStatusLabel(
                text = it.label,
                color = it.color,
                modifier = Modifier.testTag(it.tag),
            )
        }
        // UX-HOJE-14: o treino real é o primeiro texto grande do card; o planejado
        // vira contexto secundário ("No lugar de …") abaixo do título e do badge.
        // A mesma linha não se repete na prévia do POR QUÊ (ver rationalePreview).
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
        Spacer(modifier = Modifier.height(16.dp))
        zone?.let {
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
            Spacer(modifier = Modifier.height(14.dp))
            Text(text = "PLANEJADO", style = McTextStyles.overline, color = colors.textTertiary)
            Spacer(modifier = Modifier.height(8.dp))
        }
        if (stackAtLargeFont) {
            Column(
                modifier = Modifier.testTag("today-workout-metrics"),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                WorkoutMetric(label = "DURAÇÃO", value = workout.duration, unit = "min")
                WorkoutMetric(label = "DISTÂNCIA", value = workout.distance, unit = "km")
                if (workout.rpe != null) {
                    WorkoutMetric(label = "ESFORÇO", value = workout.rpe.toString(), unit = "/10")
                    WorkoutMetric(
                        label = "INTENSIDADE",
                        value = workout.zone.substringBefore(" ·"),
                        unit = "Fácil",
                    )
                } else {
                    WorkoutMetric(label = "RITMO", value = workout.pace, unit = "/km")
                    WorkoutMetric(label = "FC-ALVO", value = workout.heartRate, unit = "bpm")
                }
            }
        } else {
            Row(
                modifier = Modifier.testTag("today-workout-metrics"),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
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
            Spacer(modifier = Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (workout.rpe != null) {
                    WorkoutMetric(
                        label = "ESFORÇO",
                        value = workout.rpe.toString(),
                        unit = "/10",
                        modifier = Modifier.weight(1f),
                    )
                    WorkoutMetric(
                        label = "INTENSIDADE",
                        value = workout.zone.substringBefore(" ·"),
                        unit = "Fácil",
                        modifier = Modifier.weight(1f),
                    )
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
        // UX-HOJE-05 (D1 A+B): uma primária (Iniciar), Trocar secundária,
        // Como executar terciária e Já corri com confirmação. CTA acima da rationale.
        if (!done && !closed) {
            Spacer(modifier = Modifier.height(16.dp))
            if (stackAtLargeFont) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("today-workout-actions"),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    McSecondaryButton(
                        text = "Trocar",
                        onClick = onSwapClick,
                        enabled = workout.canTrain,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    McPrimaryButton(
                        text = "Iniciar",
                        onClick = onStartClick,
                        enabled = workout.canTrain && canComplete,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("today-start-cta"),
                        leadingIcon = Icons.Outlined.PlayArrow,
                    )
                }
                Column(modifier = Modifier.fillMaxWidth()) {
                    if (briefing != null) {
                        McTextButton(
                            text = "Como executar",
                            onClick = onBriefingClick,
                            trailingArrow = true,
                            contentColor = colors.textSecondary,
                            modifier = Modifier.heightIn(min = 48.dp).testTag("today-briefing-cta"),
                        )
                    }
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
                    modifier = Modifier.testTag("today-workout-actions"),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    McSecondaryButton(
                        text = "Trocar",
                        onClick = onSwapClick,
                        enabled = workout.canTrain,
                        modifier = Modifier.weight(1f),
                    )
                    McPrimaryButton(
                        text = "Iniciar",
                        onClick = onStartClick,
                        enabled = workout.canTrain && canComplete,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("today-start-cta"),
                        leadingIcon = Icons.Outlined.PlayArrow,
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (briefing != null) {
                        McTextButton(
                            text = "Como executar",
                            onClick = onBriefingClick,
                            trailingArrow = true,
                            contentColor = colors.textSecondary,
                            modifier = Modifier.heightIn(min = 48.dp).testTag("today-briefing-cta"),
                        )
                    } else {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                    McTextButton(
                        text = "Já corri",
                        onClick = onCompleteClick,
                        trailingArrow = false,
                        contentColor = colors.textSecondary,
                        enabled = workout.canTrain && canComplete,
                        modifier = Modifier.heightIn(min = 48.dp).testTag("complete-today"),
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(16.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
                .clip(RoundedCornerShape(12.dp))
                .clickable(role = Role.Button, onClick = onWhyClick)
                .testTag("today-why-open"),
            verticalAlignment = Alignment.Top,
        ) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(2.dp))
                    .background(colors.accent)
                    .testTag("today-why-bar"),
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                // UX-HOJE-13: o rótulo nunca usa lima decorativa (textSecondary); a barra lima
                // ao lado é identidade preservada (§0.4) e a altura fixa é da UX-HOJE-20.
                Text(text = "POR QUÊ", style = McTextStyles.overline, color = colors.textSecondary)
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = rationalePreview(workout.rationale, prescription, adjusted),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary,
                    modifier = Modifier.testTag("today-why-preview"),
                )
            }
        }
        if (!done && !closed && canComplete) {
            if (lowImpactOfferDate != null) {
                Spacer(modifier = Modifier.height(14.dp))
                McDivider()
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "OPÇÃO DE MENOR IMPACTO",
                    style = McTextStyles.overline,
                    color = colors.textTertiary,
                    modifier = Modifier.testTag("today-low-impact-offer"),
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Mesma duração, outro jeito de fazer: caminhada em ritmo leve — " +
                        "esteira inclinada se você preferir.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary,
                    modifier = Modifier.testTag("today-low-impact-rationale"),
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Ela não conta como corrida no volume de corrida. " +
                        "Correr como prescrito continua valendo.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary,
                    modifier = Modifier.testTag("today-low-impact-autonomy"),
                )
                Spacer(modifier = Modifier.height(12.dp))
                McSecondaryButton(
                    text = "Caminhar hoje",
                    onClick = onAcceptLowImpact,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("today-low-impact-accept"),
                )
                Spacer(modifier = Modifier.height(4.dp))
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
            } else if (lowImpactAccepted) {
                Spacer(modifier = Modifier.height(12.dp))
                McDivider()
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Caminhada de baixo impacto hoje — mesma duração, fora do volume de corrida.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary,
                    modifier = Modifier.testTag("today-low-impact-active"),
                )
                McTextButton(
                    text = "Voltar ao prescrito",
                    onClick = onUndoLowImpact,
                    trailingArrow = false,
                    contentColor = colors.textSecondary,
                    modifier = Modifier.heightIn(min = 48.dp).testTag("today-low-impact-undo"),
                )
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
        }
        completionMessage?.let { message ->
            Spacer(modifier = Modifier.height(12.dp))
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics { liveRegion = LiveRegionMode.Polite }
                    .testTag("completion-notice"),
                shape = RoundedCornerShape(16.dp),
                color = colors.surfaceInset,
                border = BorderStroke(1.dp, colors.borderSubtle),
            ) {
                Column(
                    modifier = Modifier.padding(start = 14.dp, end = 8.dp, top = 12.dp, bottom = 4.dp),
                ) {
                    Row(verticalAlignment = Alignment.Top) {
                        Icon(
                            imageVector = Icons.Outlined.Info,
                            contentDescription = null,
                            tint = colors.textSecondary,
                            modifier = Modifier.padding(top = 2.dp).size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("completion-message"),
                        )
                    }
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
 * UX-HOJE-14: a prévia do POR QUÊ omite a primeira frase ("Planejado: …") quando o
 * card já mostra o contexto ("No lugar de …") abaixo do título. Só apresentação: o
 * dado não muda — a rationale integral e o planComparison continuam no sheet.
 */
internal fun rationalePreview(
    rationale: String,
    prescription: com.meucoach.core.domain.prescription.DailyPrescription?,
    adjusted: Boolean,
): String {
    if (!adjusted) return rationale
    val plannedTitle = prescription?.plannedTitle
    if (plannedTitle.isNullOrBlank()) return rationale
    val duration = prescription?.plannedDurationMin?.let { "$it min" } ?: "— min"
    val sentence = "Planejado: $plannedTitle ($duration)."
    val stripped = when {
        rationale.startsWith("$sentence ") -> rationale.removePrefix("$sentence ")
        rationale == sentence -> ""
        else -> return rationale
    }
    return stripped.ifBlank { rationale }
}

/** Evidence is part of the note; a completed session never pretends to have run data. */
private fun todayDoneNote(session: com.meucoach.core.domain.prescription.PlannedSession?): String =
    when (session?.completionEvidence) {
        com.meucoach.core.model.CompletionEvidence.ACTIVITY ->
            "Você já concluiu este treino com uma corrida vinculada."

        com.meucoach.core.model.CompletionEvidence.GUIDED ->
            "Você já concluiu este treino com uma sessão guiada registrada."

        com.meucoach.core.model.CompletionEvidence.MANUAL ->
            "Você já concluiu este treino sem vincular uma corrida. Conta adesão; " +
                "sem volume, carga ou zonas."

        com.meucoach.core.model.CompletionEvidence.LEGACY_UNVERIFIED, null ->
            "Você já concluiu este treino, mas a evidência não foi verificada."
    }

private fun executionSummary(execution: TodayExecutionUi): String = listOfNotNull(
    execution.duration,
    execution.distance,
    execution.pace,
    execution.rpe?.let { "RPE $it" },
).joinToString(" · ").ifBlank { "Sessão concluída." }

private data class WorkoutStatusUi(val label: String, val color: Color, val tag: String)

private val WORKOUT_ZONE_PATTERN = Regex("""Z(\d)""")

/** UX-HOJE-18: plan durations use tabular figures so the duration column aligns. */
internal val PlanDurationTextStyle = McTextStyles.caption.copy(fontFeatureSettings = "tnum")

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

@Composable
private fun WorkoutMetric(label: String, value: String, unit: String, modifier: Modifier = Modifier) {
    val colors = McTheme.colors
    Column(modifier = modifier) {
        Text(text = label, style = McTextStyles.overline, color = colors.textTertiary)
        Spacer(modifier = Modifier.height(3.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Text(text = value, style = McTextStyles.metricSmall, color = colors.textPrimary)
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

@Composable
private fun CheckInCard(done: Boolean, onCheckInClick: () -> Unit) {
    val colors = McTheme.colors
    // UX-HOJE-16: concluído usa superfície inset neutra + ícone de sucesso com
    // tinta sutil; o card não é clicável — o único alvo é o link ("Revisar"/"Fazer").
    McCard(
        variant = if (done) McCardVariant.INSET else McCardVariant.ACCENT,
        modifier = Modifier.testTag(if (done) "checkin-card-done" else "checkin-card-pending"),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (done) {
                        Icon(
                            imageVector = Icons.Outlined.CheckCircle,
                            contentDescription = null,
                            tint = colors.success,
                            modifier = Modifier.size(20.dp).testTag("checkin-done-icon"),
                        )
                    }
                    Text(
                        text = "Check-in de hoje",
                        style = MaterialTheme.typography.titleLarge,
                        color = colors.textPrimary,
                    )
                }
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = if (done) {
                        "Sono, fadiga, dor e estresse registrados."
                    } else {
                        "Calibre sono, fadiga, dor e estresse."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary,
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            McTextButton(
                text = if (done) "Revisar" else "Fazer",
                onClick = onCheckInClick,
                trailingArrow = true,
                // UX-HOJE-13 (lacuna da P1-10): navegação com seta usa textSecondary, nunca lima.
                contentColor = colors.textSecondary,
                modifier = Modifier.widthIn(min = 72.dp).heightIn(min = 48.dp).testTag("checkin-action"),
            )
        }
    }
}

@Composable
private fun NextWeekPreviewCard(plan: WeeklyPlan) {
    val colors = McTheme.colors
    McCard(
        variant = McCardVariant.INSET,
        modifier = Modifier.testTag("next-week-preview"),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "PRÓXIMA SEMANA",
                style = McTextStyles.overline,
                color = colors.textTertiary,
            )
            McPill(
                text = "Prévia",
                containerColor = colors.accentSoft,
                // UX-HOJE-13: fundo accentSoft permitido para fase; texto nunca em lima.
                contentColor = colors.textPrimary,
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "Pode mudar até segunda. O check-in confirma os treinos fortes.",
            style = MaterialTheme.typography.bodyMedium,
            color = colors.textSecondary,
            modifier = Modifier.testTag("next-week-preview-note"),
        )
        Spacer(modifier = Modifier.height(10.dp))
        if (plan.sessions.isEmpty()) {
            Text(
                text = plan.rationale,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary,
                modifier = Modifier.testTag("next-week-preview-empty"),
            )
            return@McCard
        }
        plan.sessions.sortedBy { it.date }.forEachIndexed { index, session ->
            if (index > 0) {
                McDivider(modifier = Modifier.padding(vertical = 8.dp))
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("next-week-session-${session.date}"),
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
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = session.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (session.type == WorkoutType.QUALITY) {
                        Text(
                            text = "Treino forte · condicionado ao check-in",
                            style = McTextStyles.caption,
                            color = colors.textTertiary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Text(
                    text = session.durationMin?.let { "$it min" } ?: "—",
                    style = PlanDurationTextStyle,
                    color = colors.textSecondary,
                )
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = "${plan.sessions.size} dias, ${plan.weeklyMinutes} min no total.",
            style = PlanDurationTextStyle,
            color = colors.textTertiary,
            modifier = Modifier.testTag("next-week-preview-total"),
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PlanWeekCard(
    plan: com.meucoach.core.domain.prescription.WeeklyPlan,
    today: LocalDate,
    prescription: com.meucoach.core.domain.prescription.DailyPrescription?,
    prescriptions: Map<LocalDate, com.meucoach.core.domain.prescription.DailyPrescription> = emptyMap(),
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
    var skipTarget by remember { mutableStateOf<LocalDate?>(null) }
    var skipReason by remember { mutableStateOf("") }
    var rationaleExpanded by remember(plan.rationale) { mutableStateOf(false) }
    McCard(variant = McCardVariant.INSET) {
        Text(
            text = "PLANO DA SEMANA",
            style = McTextStyles.overline,
            color = colors.textTertiary,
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
        planLowConfidenceNote(plan)?.let { note ->
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = note,
                style = McTextStyles.caption,
                color = colors.textTertiary,
                modifier = Modifier.testTag("plan-low-confidence-note"),
            )
        }
        if ("R-PLAN-11" in plan.ruleIds) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Sua meta é uma prova sem data: a semana não tem redução antes da prova.",
                style = McTextStyles.caption,
                color = colors.textTertiary,
                modifier = Modifier.testTag("plan-no-race-date-note"),
            )
        }
        if (plan.qualityCount >= 2) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Dois treinos fortes é o máximo desta semana.",
                style = McTextStyles.caption,
                color = colors.textTertiary,
                modifier = Modifier.testTag("plan-quality-cap-note"),
            )
        }
        if (plan.createdOn.isAfter(plan.weekStart)) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Sua primeira semana começa hoje; a próxima já vem completa.",
                style = McTextStyles.caption,
                color = colors.textTertiary,
                modifier = Modifier.testTag("plan-first-week-note"),
            )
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
                            maxLines = 1,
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
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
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
                                text = if (adjusted) dayPrescription.title else session.title,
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
                                    text = if (adjusted) {
                                        dayPrescription.prescribedDurationMin?.let { "$it min" } ?: "—"
                                    } else {
                                        session.durationMin?.let { "$it min" } ?: "—"
                                    },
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
                        if (statusLabel != null) {
                            val statusColor = when {
                                adjusted -> colors.warning
                                session.status == SessionStatus.DONE -> colors.success
                                else -> colors.warning
                            }
                            McStatusLabel(
                                text = statusLabel,
                                color = statusColor,
                                modifier = Modifier
                                    .padding(start = 60.dp, top = 4.dp)
                                    .testTag("plan-session-status-${session.date}"),
                            )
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
                        if (session.date == today &&
                            session.status == SessionStatus.PLANNED
                        ) {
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
                        if (canMoveSession(session.date, session.status, session.type, today, eventDates)) {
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
        if (manualToday) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "“Feito · sem registro”: conta adesão, mas não entra em volume, carga ou zonas.",
                style = McTextStyles.caption,
                color = colors.textTertiary,
                modifier = Modifier.testTag("plan-manual-note"),
            )
        }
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
        if (replan.lastChange != null) {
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
        if (plan.sessions.any { it.date.isAfter(today) }) {
            McTextButton(
                text = "Replanejar semana",
                onClick = onReplan,
                trailingArrow = false,
                enabled = !replan.isLoading,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("plan-replan"),
            )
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ExplanationSheet(
    title: String,
    explanation: TodayExplanationUi,
    onDismiss: () -> Unit,
    confidenceContext: String? = null,
    planVersion: Int? = null,
    onCheckIn: (() -> Unit)? = null,
    onAdjustDays: (() -> Unit)? = null,
) {
    val colors = McTheme.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var showTechnicalDetails by remember { mutableStateOf(false) }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(start = 20.dp, end = 20.dp, bottom = 28.dp)
                .testTag("explanation-content"),
        ) {
            Row(verticalAlignment = Alignment.Top) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineSmall,
                    color = colors.textPrimary,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("explanation-title"),
                )
                McConfidenceBadge(
                    confidence = explanation.confidence,
                    owner = confidenceContext,
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = explanation.rationale,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary,
            )
            explanation.planComparison?.let { comparison ->
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = comparison,
                    style = McTextStyles.caption,
                    color = colors.textTertiary,
                    modifier = Modifier.testTag("explanation-plan-comparison"),
                )
            }
            explanation.qualityBlock?.let { block ->
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = "O QUE ACONTECEU",
                    style = McTextStyles.overline,
                    color = colors.textTertiary,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = block.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.textPrimary,
                    modifier = Modifier.testTag("quality-block-title"),
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = block.detail,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary,
                    modifier = Modifier.testTag("quality-block-detail"),
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Para liberar: ${block.hint}",
                    style = McTextStyles.caption,
                    color = colors.textSecondary,
                    modifier = Modifier.testTag("quality-unlock-hint"),
                )
            }
            explanation.confidenceNote?.let { note ->
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = note,
                    style = McTextStyles.caption,
                    color = colors.textTertiary,
                )
            }
            if (onCheckIn != null) {
                Spacer(modifier = Modifier.height(6.dp))
                McTextButton(
                    text = "Fazer check-in",
                    onClick = onCheckIn,
                    trailingArrow = true,
                    contentColor = colors.textSecondary,
                    modifier = Modifier.heightIn(min = 48.dp).testTag("explanation-checkin"),
                )
            }
            if (onAdjustDays != null) {
                Spacer(modifier = Modifier.height(6.dp))
                McTextButton(
                    text = "Mudar os dias desta semana",
                    onClick = onAdjustDays,
                    trailingArrow = false,
                    contentColor = colors.textSecondary,
                    modifier = Modifier.heightIn(min = 48.dp).testTag("explanation-adjust-days"),
                )
            }
            Spacer(modifier = Modifier.height(18.dp))
            ExplanationList(
                title = "O que usei",
                items = explanation.usedData,
                emptyText = "Nenhum dado de prontidão disponível.",
            )
            ExplanationList(
                title = "O que faltou",
                items = explanation.missingData,
                emptyText = "Nenhum dado essencial ausente.",
            )
            ExplanationList(
                title = "Como decidi",
                items = explanation.rules.map { it.title },
                emptyText = "Nenhuma regra específica para hoje.",
            )
            McTextButton(
                text = if (showTechnicalDetails) {
                    "Ocultar fontes e detalhes técnicos"
                } else {
                    "Ver fontes e detalhes técnicos"
                },
                onClick = { showTechnicalDetails = !showTechnicalDetails },
                trailingArrow = false,
                contentColor = colors.textSecondary,
                modifier = Modifier.heightIn(min = 48.dp).testTag("explanation-technical-toggle"),
            )
            if (showTechnicalDetails) {
                Spacer(modifier = Modifier.height(8.dp))
                ExplanationList(
                    title = "Fontes",
                    items = explanation.evidence.map { item ->
                        if (item.source.isBlank()) item.title else "${item.title} — ${item.source}"
                    },
                    emptyText = "Nenhuma fonte catalogada.",
                )
                val technicalIds = buildList {
                    if (explanation.rules.isNotEmpty()) {
                        add("regras: ${explanation.rules.joinToString { it.id }}")
                    }
                    if (explanation.evidence.isNotEmpty()) {
                        add("evidências: ${explanation.evidence.joinToString { it.id }}")
                    }
                }.joinToString(" · ")
                if (technicalIds.isNotEmpty()) {
                    Text(
                        text = "Para auditoria — $technicalIds.",
                        style = McTextStyles.caption,
                        color = colors.textTertiary,
                    )
                }
                planVersion?.let { version ->
                    Text(
                        text = "Plano atual · versão $version",
                        style = McTextStyles.caption,
                        color = colors.textTertiary,
                        modifier = Modifier.testTag("plan-details-version"),
                    )
                }
                Spacer(modifier = Modifier.height(14.dp))
            }
            Text(
                text = "O app decide por regras fixas, não por IA. Seus dados ficam neste aparelho.",
                style = McTextStyles.caption,
                color = colors.textTertiary,
            )
        }
    }
}

@Composable
private fun ExplanationList(title: String, items: List<String>, emptyText: String) {
    val colors = McTheme.colors
    Column {
        Text(
            text = title.uppercase(Locale.ROOT),
            style = McTextStyles.overline,
            color = colors.textTertiary,
        )
        Spacer(modifier = Modifier.height(6.dp))
        if (items.isEmpty()) {
            Text(
                text = emptyText,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary,
            )
        } else {
            items.forEach { item ->
                Text(
                    text = "• $item",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary,
                )
            }
        }
        Spacer(modifier = Modifier.height(14.dp))
    }
}

internal fun formatPlanDay(date: LocalDate): String {
    val label = date.dayOfWeek.getDisplayName(java.time.format.TextStyle.SHORT, PLAN_LOCALE)
    return label.replaceFirstChar { it.uppercaseChar() }.trimEnd('.')
}

internal fun canMoveSession(
    date: LocalDate,
    status: SessionStatus,
    type: WorkoutType,
    today: LocalDate,
    eventDates: Set<LocalDate>,
): Boolean = date.isAfter(today) && status == SessionStatus.PLANNED &&
    type != WorkoutType.REST && date !in eventDates

private val RECOVERY_DATE: java.time.format.DateTimeFormatter =
    java.time.format.DateTimeFormatter.ofPattern("dd/MM")

/** Evidence is part of the label; a click from the past is never shown as verified. */
private fun sessionStatusLabel(session: com.meucoach.core.domain.prescription.PlannedSession): String? =
    when (session.status) {
        SessionStatus.DONE -> when (session.completionEvidence) {
            com.meucoach.core.model.CompletionEvidence.ACTIVITY,
            com.meucoach.core.model.CompletionEvidence.GUIDED,
            -> "Feito · verificado"

            com.meucoach.core.model.CompletionEvidence.MANUAL -> "Feito · sem registro"

            com.meucoach.core.model.CompletionEvidence.LEGACY_UNVERIFIED -> "Feito · não verificado"

            null -> "Feito · não verificado"
        }

        SessionStatus.CLOSED -> when (session.closureReason) {
            com.meucoach.core.domain.prescription.SessionClosureReason.REST_PRESCRIBED -> "Descanso prescrito"
            com.meucoach.core.domain.prescription.SessionClosureReason.ILLNESS_OR_INJURY -> "Doença/lesão"
            com.meucoach.core.domain.prescription.SessionClosureReason.USER_SKIPPED -> "Pulado"
            com.meucoach.core.domain.prescription.SessionClosureReason.MISSED -> "Não feito"
            com.meucoach.core.domain.prescription.SessionClosureReason.PLAN_REPLACED -> "Substituído"
            null -> "Encerrado"
        }

        SessionStatus.PLANNED -> null
    }

@Composable
private fun SyncingDataNotice() {
    val colors = McTheme.colors
    McCard(
        variant = McCardVariant.INSET,
        modifier = Modifier.testTag("today-syncing-data"),
    ) {
        Text(
            text = "Sincronizando seus dados…",
            style = MaterialTheme.typography.titleSmall,
            color = colors.textPrimary,
        )
        Spacer(modifier = Modifier.size(3.dp))
        Text(
            text = "O plano da semana sai assim que a sincronização terminar.",
            style = MaterialTheme.typography.bodySmall,
            color = colors.textSecondary,
        )
    }
}

@Composable
private fun RecentActivityCard(activity: RecentActivityUi, onClick: () -> Unit) {
    val colors = McTheme.colors
    McCard(onClick = onClick) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(colors.surfaceInset),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.DirectionsRun,
                    contentDescription = null,
                    modifier = Modifier.size(22.dp),
                    // UX-HOJE-13: ícone decorativo usa textSecondary; lima é ação/seleção/progresso.
                    tint = colors.textSecondary,
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(text = "ÚLTIMA CORRIDA", style = McTextStyles.overline, color = colors.textTertiary)
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = activity.title,
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.textPrimary,
                )
                Text(
                    text = activity.subtitle,
                    style = McTextStyles.caption,
                    color = colors.textSecondary,
                )
            }
            Icon(
                imageVector = Icons.Outlined.ChevronRight,
                contentDescription = null,
                tint = colors.textTertiary,
            )
        }
        Spacer(modifier = Modifier.height(14.dp))
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = activity.distance,
                style = McTextStyles.metricSmall,
                color = colors.textPrimary,
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = activity.duration,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary,
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = activity.pace,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary,
            )
            Spacer(modifier = Modifier.weight(1f))
            McPill(
                text = activity.zone,
                containerColor = colors.zone5.copy(alpha = 0.10f),
                contentColor = colors.zone5,
            )
        }
    }
}

@Preview(name = "Hoje — Dark", showBackground = true, widthDp = 393, heightDp = 852)
@Composable
private fun TodayScreenDarkPreview() {
    McTheme(darkTheme = true) {
        TodayScreen(
            onDemoAction = {},
            state = demoTodayUiState(LocalDate.of(2026, 10, 27), LocalTime.of(9, 0)),
        )
    }
}

@Preview(name = "Hoje — Light", showBackground = true, widthDp = 393, heightDp = 852)
@Composable
private fun TodayScreenLightPreview() {
    McTheme(darkTheme = false) {
        TodayScreen(
            onDemoAction = {},
            state = demoTodayUiState(LocalDate.of(2026, 10, 27), LocalTime.of(9, 0)),
        )
    }
}

private val PLAN_LOCALE = Locale.forLanguageTag("pt-BR")

/**
 * UX-HOJE-13: a cor do balanço segue a matriz — `warning` só para atenção (balanço negativo
 * pede descanso, não força); valor ausente, zero ou positivo usa a cor neutra.
 */
internal fun loadBalanceColor(tsb: Int?, normal: Color, alert: Color): Color =
    if (tsb != null && tsb < 0) alert else normal

/**
 * Registers this block as a guided-tour anchor while composed and clears the
 * rect on disposal, so a LazyColumn item scrolled out of the viewport reads
 * as missing and the spotlight advances by itself instead of trapping.
 */
@Composable
private fun TourAnchorBox(
    step: TourSpotlightStep,
    anchors: TourSpotlightAnchors?,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .onGloballyPositioned { coordinates -> anchors?.set(step, coordinates) },
    ) {
        content()
    }
    DisposableEffect(step, anchors) {
        onDispose { anchors?.clear(step) }
    }
}
