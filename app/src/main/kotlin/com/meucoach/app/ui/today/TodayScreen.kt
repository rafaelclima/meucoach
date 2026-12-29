package com.meucoach.app.ui.today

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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.meucoach.app.R
import com.meucoach.app.firstrun.FirstRunTipIds
import com.meucoach.app.ui.activitydetail.workoutFeedbackUi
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
import com.meucoach.core.designsystem.component.McDivider
import com.meucoach.core.designsystem.component.McErrorState
import com.meucoach.core.designsystem.component.McPill
import com.meucoach.core.designsystem.component.McTextButton
import com.meucoach.core.designsystem.theme.McTextStyles
import com.meucoach.core.designsystem.theme.McTheme
import com.meucoach.core.domain.prescription.PrescriptionAdjustment
import com.meucoach.core.domain.prescription.QualityBlockReason
import com.meucoach.core.domain.prescription.SessionStatus
import com.meucoach.core.domain.prescription.WeeklyPlan
import com.meucoach.core.domain.prescription.WorkoutType
import com.meucoach.core.model.SessionDayPreferences
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collect
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.util.Locale

@Composable
fun TodayScreen(
    onMissingProfile: (String) -> Unit,
    modifier: Modifier = Modifier,
    state: TodayUiState,
    onCheckInClick: () -> Unit = {},
    onTrendsClick: () -> Unit = {},
    onActivityClick: (String) -> Unit = {},
    onProfileClick: () -> Unit = {},
    onImportClick: () -> Unit = {},
    onHealthClick: () -> Unit = {},
    onCoachClick: () -> Unit = {},
    onStartGuided: () -> Unit = {},
    onCorrectNoPlanManual: (Int, Int) -> Unit = { _, _ -> },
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
    onConsumeWorkoutFeedbackCelebration: () -> Unit = {},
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
    explicitFlow: StateFlow<TodayReplanFlow?>? = null,
    explicitFlowSnackbar: StateFlow<TodayReplanSnackbarRequest?>? = null,
    onExplicitFlowSnackbarResult: (Boolean) -> Unit = {},
    onBeginReplanFlow: (TodayReplanKind, LocalDate?) -> Unit = { _, _ -> },
    onSubmitReplanFlow: () -> Unit = {},
    onAcceptReplanFlow: () -> Unit = {},
    onDeclineReplanFlow: () -> Unit = {},
    onDismissReplanFlow: () -> Unit = {},
    onEditReplanSelection: () -> Unit = {},
    onClearReplanSelectionError: () -> Unit = {},
    onCloseReplanFlow: () -> Unit = {},
    onReplanFlowPlanUnavailable: () -> Unit = {},
    onRetry: () -> Unit = {},
) {
    val today = state.today
    var swapOpen by remember { mutableStateOf(false) }
    var completionOpen by remember { mutableStateOf(false) }
    var correctionOpen by remember { mutableStateOf(false) }
    var changesOpen by remember { mutableStateOf(false) }
    var explanationSource by remember { mutableStateOf<ExplanationSource?>(null) }
    var briefingOpen by remember { mutableStateOf(false) }
    var cycleOpen by remember { mutableStateOf(false) }
    var weatherHourlyOpen by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }
    val bottomBarClearance = LocalBottomBarClearance.current
    val planExplanation = remember(state.plan.plan) { state.plan.plan?.let(::buildPlanExplanation) }
    val fallbackReplanMachine = rememberFallbackTodayReplanMachine(
        replan = replan,
        hasPlan = state.plan.plan != null,
        enabled = explicitFlow == null,
        onAccept = onReplanAccept,
        onDecline = onReplanDecline,
        onDismissSuggestion = onReplanDismissSuggestion,
        onConsumeMessage = onReplanConsumeMessage,
    )
    val effectiveExplicitFlow by (explicitFlow ?: fallbackReplanMachine.explicitFlow).collectAsState()
    val beginReplanFlow = if (explicitFlow != null) onBeginReplanFlow else fallbackReplanMachine::begin
    val submitReplanFlow = if (explicitFlow != null) onSubmitReplanFlow else fallbackReplanMachine::submit
    val acceptReplanFlow = if (explicitFlow != null) onAcceptReplanFlow else fallbackReplanMachine::accept
    val declineReplanFlow =
        if (explicitFlow != null) onDeclineReplanFlow else fallbackReplanMachine::decline
    val dismissReplanFlow =
        if (explicitFlow != null) onDismissReplanFlow else fallbackReplanMachine::dismiss
    val editReplanSelection =
        if (explicitFlow != null) onEditReplanSelection else fallbackReplanMachine::editSelection
    val clearReplanSelectionError =
        if (explicitFlow != null) onClearReplanSelectionError else fallbackReplanMachine::clearSelectionError
    val closeReplanFlow = if (explicitFlow != null) onCloseReplanFlow else fallbackReplanMachine::close
    val resolveExplicitFlowSnackbar =
        if (explicitFlowSnackbar != null) {
            onExplicitFlowSnackbarResult
        } else {
            fallbackReplanMachine::resolveSnackbar
        }
    val explicitFlowActive = effectiveExplicitFlow != null

    LaunchedEffect(state.plan.plan) {
        if (state.plan.plan == null && explicitFlow != null) onReplanFlowPlanUnavailable()
    }

    // Collect the StateFlow directly: snapshotFlow over StateFlow.value does not
    // reliably re-emit when the machine (another scope) publishes a request.
    LaunchedEffect(Unit) {
        (explicitFlowSnackbar ?: fallbackReplanMachine.snackbarRequest).collect { request ->
            if (request != null) {
                val performed = snackbarHostState.showSnackbar(
                    message = request.message,
                    actionLabel = request.actionLabel,
                ) == SnackbarResult.ActionPerformed
                resolveExplicitFlowSnackbar(performed)
            }
        }
    }

    val openExplanation: (ExplanationSource) -> Unit = { source ->
        val available = when (source) {
            ExplanationSource.READINESS -> state.readiness.explanation
            ExplanationSource.WORKOUT -> state.workout.explanation
            ExplanationSource.PLAN -> planExplanation
        }
        if (available != null) {
            explanationSource = source
        } else {
            onMissingProfile("Configure seu perfil para ver a explicação.")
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
            state.errorMessage?.let { message ->
                item {
                    McErrorState(
                        message = message,
                        modifier = Modifier.testTag("today-error-card"),
                        actionLabel = "Tentar de novo",
                        onAction = onRetry,
                        actionModifier = Modifier.testTag("today-error-retry"),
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
            if (state.dataIncomplete) {
                item { DataIncompleteNotice() }
            }
            val todaySession = state.plan.plan?.sessions?.firstOrNull { it.date == today }
            val hasPlannedSessionToday = todaySession?.status == SessionStatus.PLANNED
            // NO_PLAN executável (M6): a sugestão sem plano pode ser registrada
            // manualmente ("Já corri"); "Iniciar" segue exigindo sessão planejada.
            val isNoPlanPrescription = state.workout.prescription?.adjustment == PrescriptionAdjustment.NO_PLAN
            val canCorrectManual = todaySession?.status == SessionStatus.DONE &&
                todaySession.completionEvidence == com.meucoach.core.model.CompletionEvidence.MANUAL &&
                state.workout.activitySuggestions.isNotEmpty()
            val raceEvent = state.raceEvent
            if (raceEvent != null) {
                item {
                    RaceDayCard(
                        event = raceEvent,
                        projection = state.workout.raceProjection,
                        prediction = state.workout.racePrediction,
                        activityAvailable = state.workout.raceActivityAvailable,
                        suggestions = state.workout.activitySuggestions,
                        completionMessage = state.completionMessage,
                        onComplete = onCompleteRace,
                        confirmationOffer = state.workout.raceOffer,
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
                            workout = state.workout.workout,
                            prescription = state.workout.prescription,
                            briefing = state.workout.briefing,
                            session = todaySession,
                            execution = state.workout.todayExecution,
                            canComplete = hasPlannedSessionToday || isNoPlanPrescription,
                            canCorrectManual = canCorrectManual,
                            completionMessage = state.completionMessage,
                            qualityRestored = state.workout.qualityRestored,
                            recovery = state.plan.recovery,
                            onSwapClick = { swapOpen = true },
                            onStartClick = onStartGuided,
                            onCompleteClick = { completionOpen = true },
                            onCorrectClick = { correctionOpen = true },
                            onConsumeMessage = onConsumeCompletionMessage,
                            onWhyClick = { openExplanation(ExplanationSource.WORKOUT) },
                            onBriefingClick = { briefingOpen = true },
                            onActivityClick = onActivityClick,
                            onCoachClick = onCoachClick,
                            onCorrectNoPlanManual = onCorrectNoPlanManual,
                            readinessLevel = state.readiness.level,
                            readinessScore = state.readiness.score,
                            readinessConfidence = state.readiness.confidence,
                            readinessHasData = state.readiness.hasData,
                            onReadinessClick = { openExplanation(ExplanationSource.READINESS) },
                            weatherForecast = state.weather as? TodayWeatherUi.Forecast,
                            onWeatherHourlyClick = { weatherHourlyOpen = true },
                            heatOverrideAvailable = state.workout.treadmillHeatOverrideAvailable,
                            heatOverridden = state.workout.treadmillHeatOverride,
                            heatForecastHourLabel = (state.weather as? TodayWeatherUi.Forecast)
                                ?.targetHourLabel,
                            onTreadmillOverride = onTreadmillHeatOverride,
                            lowImpactOfferDate = state.workout.lowImpactOfferDate,
                            lowImpactAccepted = state.workout.lowImpactAccepted,
                            onAcceptLowImpact = onAcceptLowImpactWalk,
                            onDeclineLowImpact = onDeclineLowImpactWalk,
                            onUndoLowImpact = onUndoLowImpactWalk,
                            workoutFeedback = state.workoutFeedback,
                        )
                    }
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
            state.plan.plan?.let { plan ->
                item {
                    TourAnchorBox(
                        step = TourSpotlightStep.PLAN,
                        anchors = tourAnchors,
                        modifier = Modifier.testTag("tour-anchor-plan"),
                    ) {
                        PlanWeekCard(
                            plan = plan,
                            today = today,
                            prescription = state.workout.prescription,
                            prescriptions = state.plan.weekPrescriptions,
                            weekGrades = state.plan.weekGrades,
                            replan = replan,
                            raceEvent = raceEvent,
                            eventDates = state.plan.eventDates,
                            recovery = state.plan.recovery,
                            onSkip = onSkipSession,
                            onExplain = { openExplanation(ExplanationSource.PLAN) },
                            onReplan = {
                                beginReplanFlow(TodayReplanKind.REPLAN_WEEK, null)
                                onReplanRequest()
                            },
                            onAdjustDays = { beginReplanFlow(TodayReplanKind.DAY_PREFERENCES, null) },
                            onMoveRequest = { beginReplanFlow(TodayReplanKind.MOVE_SESSION, it) },
                            onShowChanges = { changesOpen = true },
                            onCancelAnticipation = onReplanCancelAnticipation,
                            cycleOverview = state.plan.cycleOverview,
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
            state.plan.nextWeekPlan?.let { nextPlan ->
                item {
                    NextWeekPreviewCard(plan = nextPlan)
                }
            }
            item {
                WeeklyLoadCard(state = state, onTrendsClick = onTrendsClick)
            }
            if (state.readiness.hasCheckedIn) {
                item { CheckInCard(done = true, onCheckInClick = onCheckInClick) }
            }
            state.load.recentActivity?.let { activity ->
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
                plan = state.plan.plan,
                today = today,
                raceDates = state.plan.eventDates,
                onDismiss = { swapOpen = false },
                onSwap = { first, second ->
                    onSwapSession(first, second)
                    swapOpen = false
                },
            )
        }
        if (state.raceEvent == null && completionOpen) {
            CompleteSessionDialog(
                date = today,
                suggestions = state.workout.activitySuggestions,
                prescribedDurationMin = state.workout.prescription?.prescribedDurationMin,
                onDismiss = { completionOpen = false },
                onLinkActivity = { activityId, rpe ->
                    onCompleteWithActivity(today, activityId, rpe)
                    completionOpen = false
                },
                initialModality = if (state.workout.treadmillHeatOverride) {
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
                suggestions = state.workout.activitySuggestions,
                onDismiss = { correctionOpen = false },
                onReplace = { activityId ->
                    onReplaceWithActivity(today, activityId)
                    correctionOpen = false
                },
            )
        }
        explanationSource?.let { source ->
            val explanation = when (source) {
                ExplanationSource.READINESS -> state.readiness.explanation
                ExplanationSource.WORKOUT -> state.workout.explanation
                ExplanationSource.PLAN -> planExplanation
            }
            explanation?.let {
                val checkInAction = when (source) {
                    ExplanationSource.READINESS -> !state.readiness.hasCheckedIn

                    ExplanationSource.WORKOUT ->
                        state.workout.prescription?.qualityBlockReason == QualityBlockReason.SUBJECTIVE_MISSING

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
                        state.plan.plan?.sessions?.any { session -> session.date.isAfter(today) } == true
                    ) {
                        {
                            explanationSource = null
                            beginReplanFlow(TodayReplanKind.DAY_PREFERENCES, null)
                        }
                    } else {
                        null
                    },
                )
            }
        }
        effectiveExplicitFlow?.let { flow ->
            when (flow.kind) {
                TodayReplanKind.MOVE_SESSION -> {
                    val fromDate = flow.fromDate
                    val weekPlan = state.plan.plan
                    if (fromDate != null && weekPlan != null) {
                        MoveSessionSheet(
                            plan = weekPlan,
                            fromDate = fromDate,
                            availabilityMinutes = availabilityMinutes,
                            today = today,
                            eventDates = state.plan.eventDates,
                            step = flow.toStep(replan),
                            onDismiss = { dismissReplanFlow() },
                            onSubmit = { toDate, targetMinutes ->
                                submitReplanFlow()
                                onMoveSession(fromDate, toDate, targetMinutes)
                            },
                            onAccept = { acceptReplanFlow() },
                            onDecline = { declineReplanFlow() },
                            onEditSelection = { editReplanSelection() },
                            onSelectionChanged = { clearReplanSelectionError() },
                        )
                    }
                }

                TodayReplanKind.DAY_PREFERENCES -> {
                    val weekPlan = state.plan.plan
                    if (weekPlan != null) {
                        WeekDayPreferenceSheet(
                            plan = weekPlan,
                            availabilityMinutes = availabilityMinutes,
                            today = today,
                            initialPreferences = remember(weekPlan) { currentWeekPreferences(weekPlan) },
                            onDismiss = { dismissReplanFlow() },
                            onSubmit = { prefs ->
                                submitReplanFlow()
                                onDayPreferences(prefs)
                            },
                            onChangeDefault = {
                                closeReplanFlow()
                                onOpenProfileDayPreferences()
                            },
                            step = flow.toStep(replan),
                            onAccept = { acceptReplanFlow() },
                            onDecline = { declineReplanFlow() },
                            onEditSelection = { editReplanSelection() },
                            onSelectionChanged = { clearReplanSelectionError() },
                        )
                    }
                }

                TodayReplanKind.REPLAN_WEEK -> {
                    ReplanRequestSheet(
                        step = flow.toStep(replan),
                        onDismiss = { dismissReplanFlow() },
                        onAccept = { acceptReplanFlow() },
                        onDecline = { declineReplanFlow() },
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
                state = state.workout.briefing
                    ?.let { SessionBriefingSheetState.Ready(it) }
                    ?: SessionBriefingSheetState.Empty,
                onDismiss = { briefingOpen = false },
            )
        }
        if (cycleOpen) {
            val overview = state.plan.cycleOverview
            val sheetState = when {
                state.plan.cycleOverviewError -> CycleOverviewSheetState.Failed(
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
        state.workoutFeedbackCelebration?.let { celebrationGrade ->
            val celebrationUi = remember(celebrationGrade, today) {
                workoutFeedbackUi(
                    feedback = celebrationGrade,
                    workoutType = state.workout.prescription?.prescribedType
                        ?: state.plan.plan?.sessions?.firstOrNull { it.date == today }?.type,
                )
            }
            if (celebrationUi.showStarsCard) {
                val celebrationActivityId = state.workout.todayExecution?.activityId
                WorkoutFeedbackSheet(
                    feedback = celebrationUi,
                    onDismiss = onConsumeWorkoutFeedbackCelebration,
                    onOpenActivity = celebrationActivityId?.let { activityId ->
                        {
                            onConsumeWorkoutFeedbackCelebration()
                            onActivityClick(activityId)
                        }
                    },
                )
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

/** UX-HOJE-18: plan durations use tabular figures so the duration column aligns. */
internal val PlanDurationTextStyle = McTextStyles.caption.copy(fontFeatureSettings = "tnum")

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
    // Onda 6 (W6-3): a prévia é só intenção não confirmada, então começa recolhida
    // numa linha; tocar nela abre o card completo abaixo e o botão Recolher recolhe.
    // A chave é a semana da prévia (mesmo regime do PlanWeekCard): semana nova
    // sempre começa recolhida, sem persistir preferência como dado de saúde.
    var expanded by rememberSaveable(plan.weekStart) { mutableStateOf(false) }
    val previewSummary =
        if (plan.sessions.isEmpty()) {
            plan.rationale
        } else {
            "${plan.sessions.size} dias, ${plan.weeklyMinutes} min no total."
        }
    if (!expanded) {
        McCard(
            variant = McCardVariant.INSET,
            modifier = Modifier.testTag("today-next-week-preview-line"),
            onClick = { expanded = true },
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Prévia pronta",
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.textPrimary,
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = previewSummary,
                        style = McTextStyles.caption,
                        color = colors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Icon(
                    imageVector = Icons.Outlined.ChevronRight,
                    contentDescription = null,
                    tint = colors.textTertiary,
                )
            }
        }
        return
    }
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
            Spacer(modifier = Modifier.height(4.dp))
            McTextButton(
                text = "Recolher",
                onClick = { expanded = false },
                trailingArrow = false,
                contentColor = colors.textSecondary,
                modifier = Modifier.heightIn(min = 48.dp).testTag("today-next-week-preview-collapse"),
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
            text = previewSummary,
            style = PlanDurationTextStyle,
            color = colors.textTertiary,
            modifier = Modifier.testTag("next-week-preview-total"),
        )
        Spacer(modifier = Modifier.height(4.dp))
        McTextButton(
            text = "Recolher",
            onClick = { expanded = false },
            trailingArrow = false,
            contentColor = colors.textSecondary,
            modifier = Modifier.heightIn(min = 48.dp).testTag("today-next-week-preview-collapse"),
        )
    }
}

internal fun formatPlanDay(date: LocalDate): String {
    val label = date.dayOfWeek.getDisplayName(java.time.format.TextStyle.SHORT, PLAN_LOCALE)
    return label.replaceFirstChar { it.uppercaseChar() }.trimEnd('.')
}

/** Evidence is part of the label; a click from the past is never shown as verified. */
internal fun sessionStatusLabel(session: com.meucoach.core.domain.prescription.PlannedSession): String? =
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

@Preview(name = "Hoje — Dark", showBackground = true, widthDp = 393, heightDp = 852)
@Composable
private fun TodayScreenDarkPreview() {
    McTheme(darkTheme = true) {
        TodayScreen(
            onMissingProfile = {},
            state = demoTodayUiState(LocalDate.of(2026, 10, 27), LocalTime.of(9, 0)),
        )
    }
}

@Preview(name = "Hoje — Light", showBackground = true, widthDp = 393, heightDp = 852)
@Composable
private fun TodayScreenLightPreview() {
    McTheme(darkTheme = false) {
        TodayScreen(
            onMissingProfile = {},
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
