package com.meucoach.app.ui.coach

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.meucoach.app.R
import com.meucoach.app.firstrun.FirstRunTipIds
import com.meucoach.app.ui.firstrun.FirstRunTipCard
import com.meucoach.app.ui.replan.LessTimeChange
import com.meucoach.app.ui.replan.ReplanChangesSheet
import com.meucoach.app.ui.replan.ReplanMessageCard
import com.meucoach.app.ui.replan.ReplanSuggestionSheet
import com.meucoach.app.ui.replan.ReplanUiState
import com.meucoach.core.designsystem.component.LocalBottomBarClearance
import com.meucoach.core.designsystem.component.McPrimaryButton
import com.meucoach.core.designsystem.component.McSecondaryButton
import com.meucoach.core.designsystem.theme.McTheme
import com.meucoach.core.domain.coach.ChatTurn
import com.meucoach.core.domain.review.WeeklyReview
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun CoachRoute(
    viewModel: CoachViewModel = hiltViewModel(),
    onCheckInClick: () -> Unit = {},
    onTodayClick: () -> Unit = {},
    onTrendsClick: () -> Unit = {},
    onOnboardingProfile: () -> Unit = {},
    onOnboardingCalibration: () -> Unit = {},
    onOnboardingImport: () -> Unit = {},
    onActivityClick: (String) -> Unit = {},
    onSettingsClick: () -> Unit = {},
) {
    val consented by viewModel.consented.collectAsStateWithLifecycle()
    val dismissed by viewModel.dismissed.collectAsStateWithLifecycle()
    val explanation by viewModel.explanation.collectAsStateWithLifecycle()
    val review by viewModel.review.collectAsStateWithLifecycle()
    val reviewState by viewModel.reviewState.collectAsStateWithLifecycle()
    val exchanges by viewModel.exchanges.collectAsStateWithLifecycle()
    val history by viewModel.history.collectAsStateWithLifecycle()
    val next by viewModel.next.collectAsStateWithLifecycle()
    val guards by viewModel.guards.collectAsStateWithLifecycle()
    val progress by viewModel.progress.collectAsStateWithLifecycle()
    val replan by viewModel.replan.collectAsStateWithLifecycle()
    val todayTurns by viewModel.todayTurns.collectAsStateWithLifecycle()
    val today by viewModel.today.collectAsStateWithLifecycle()
    val zoneId by viewModel.zoneId.collectAsStateWithLifecycle()
    val runAnalysis by viewModel.runAnalysis.collectAsStateWithLifecycle()
    val runOffer by viewModel.runOffer.collectAsStateWithLifecycle()
    val autoAnalyzeRuns by viewModel.autoAnalyzeRuns.collectAsStateWithLifecycle()
    val applyWorkout by viewModel.applyWorkout.collectAsStateWithLifecycle()
    val headerStatus by viewModel.headerStatus.collectAsStateWithLifecycle()
    val showFirstOpenTip by viewModel.showFirstOpenTip.collectAsStateWithLifecycle()
    val livreState by viewModel.livreState.collectAsStateWithLifecycle()
    LifecycleResumeEffect(Unit) {
        viewModel.refreshHeaderStatus()
        onPauseOrDispose { }
    }
    CoachScreen(
        consented = consented,
        aiAvailable = viewModel.aiAvailable,
        headerStatus = headerStatus,
        showFirstOpenTip = showFirstOpenTip,
        showConsent = !consented && !dismissed,
        explanation = explanation,
        review = review,
        reviewState = reviewState,
        history = history,
        next = next,
        guards = guards,
        progress = progress,
        replan = replan,
        exchanges = exchanges,
        todayTurns = todayTurns,
        today = today,
        zoneId = zoneId,
        runAnalysis = runAnalysis,
        runOffer = runOffer,
        autoAnalyzeRuns = autoAnalyzeRuns,
        applyWorkout = applyWorkout,
        onApplyWorkout = { viewModel.requestApplyWorkout() },
        onRetryApplyWorkout = { viewModel.retryApplyWorkout() },
        onAnalyzeLastRun = { viewModel.sendFreeText("Analise minha última corrida.") },
        onSendFreeText = {
            viewModel.sendFreeText(it)
        },
        onEchoQuestion = { viewModel.echoQuestion(it) },
        onRetryFreeAnswer = { viewModel.retryFreeAnswer(it) },
        onGrant = { viewModel.grant() },
        onDismiss = { viewModel.dismiss() },
        onRevoke = { viewModel.revoke() },
        onRetry = { viewModel.retryExplanation() },
        onExplain = { viewModel.loadExplanation() },
        onReview = { viewModel.loadReview() },
        onNextRetry = { viewModel.retry() },
        onNextCheckIn = onCheckInClick,
        onNextToday = onTodayClick,
        onOnboardingProfile = onOnboardingProfile,
        onOnboardingCalibration = onOnboardingCalibration,
        onOnboardingImport = onOnboardingImport,
        onGuardsRetry = { viewModel.retry() },
        onProgressRetry = { viewModel.retry() },
        onProgressTrends = onTrendsClick,
        onClearHistory = { viewModel.clearHistory() },
        onRetryHistory = { viewModel.retryHistory() },
        onDeleteHistoryTurn = { viewModel.deleteHistoryTurn(it) },
        onReplanRequest = { viewModel.requestReplan() },
        onReplanRequestMissed = { viewModel.requestMissedSession() },
        onReplanRequestLessTime = { viewModel.requestLessTime() },
        onReplanMissedSelected = { viewModel.replanMissed(it) },
        onReplanLessTimeSelected = { changes -> viewModel.replanLessTime(changes) },
        onReplanDismissIntent = { viewModel.dismissReplanIntent() },
        onReplanAccept = { viewModel.acceptReplan() },
        onReplanDecline = { viewModel.declineReplan() },
        onReplanSuppress = { viewModel.suppressReplan() },
        onReplanUndo = { viewModel.undoReplan() },
        onReplanConsumeMessage = { viewModel.consumeReplanMessage() },
        onReplanCancelAnticipation = { viewModel.cancelAnticipation() },
        onReplanDismiss = { viewModel.dismissReplanSuggestion() },
        onAnalyzeRun = { viewModel.analyzeOfferedRun() },
        onRetryRunAnalysis = { viewModel.retryRunAnalysis() },
        onOpenRun = onActivityClick,
        onAutoAnalyzeChange = { viewModel.setAutoAnalyzeRuns(it) },
        onSettingsClick = onSettingsClick,
        onRetryPersistedTurn = { viewModel.retryPersistedQuestion(it) },
        // Chat-first only while the Coach Livre path is active (flag on with
        // engine/profiles); off keeps the legacy screen and its states.
        livreState = livreState.takeIf { viewModel.livreActive },
        onSendLivreText = { viewModel.sendLivreText(it) },
        onCancelLivreAnswer = { viewModel.cancelLivreAnswer() },
        onRetryLivreAnswer = { viewModel.retryLivreAnswer() },
        onRetryLivreAttachment = { viewModel.retryLivreAttachment() },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CoachScreen(
    consented: Boolean,
    aiAvailable: Boolean = true,
    headerStatus: CoachHeaderStatus? = null,
    showConsent: Boolean,
    explanation: CoachExplanationState,
    onGrant: () -> Unit,
    onDismiss: () -> Unit,
    onRevoke: () -> Unit,
    onRetry: () -> Unit,
    onExplain: () -> Unit = {},
    onReview: () -> Unit = {},
    onSettingsClick: () -> Unit = {},
    review: WeeklyReview? = null,
    reviewState: CoachReviewState = CoachReviewState.Unavailable,
    history: CoachHistoryState = CoachHistoryState.Hidden,
    next: CoachNextUiState = CoachNextUiState.Hidden,
    replan: ReplanUiState = ReplanUiState(),
    onReplanRequest: () -> Unit = {},
    onReplanRequestMissed: () -> Unit = {},
    onReplanRequestLessTime: () -> Unit = {},
    onReplanMissedSelected: (LocalDate) -> Unit = {},
    onReplanLessTimeSelected: (List<LessTimeChange>) -> Unit = {},
    onReplanDismissIntent: () -> Unit = {},
    onReplanAccept: () -> Unit = {},
    onReplanDecline: () -> Unit = {},
    onReplanSuppress: () -> Unit = {},
    onReplanUndo: () -> Unit = {},
    onReplanConsumeMessage: () -> Unit = {},
    onReplanCancelAnticipation: () -> Unit = {},
    onReplanDismiss: () -> Unit = {},
    onClearHistory: () -> Unit = {},
    onRetryHistory: () -> Unit = {},
    onNextRetry: () -> Unit = {},
    onNextCheckIn: () -> Unit = {},
    onNextToday: () -> Unit = {},
    onSendFreeText: (String) -> Unit = {},
    onEchoQuestion: (String) -> Unit = {},
    onRetryFreeAnswer: (String) -> Unit = {},
    onRetryPersistedTurn: (ChatTurn.You) -> Unit = {},
    exchanges: List<FreeExchange> = emptyList(),
    todayTurns: List<ChatTurn> = emptyList(),
    today: LocalDate? = null,
    zoneId: ZoneId = ZoneId.systemDefault(),
    runAnalysis: CoachRunAnalysisUiState = CoachRunAnalysisUiState.Hidden,
    runOffer: CoachRunAnalysisOffer? = null,
    autoAnalyzeRuns: Boolean = true,
    applyWorkout: CoachApplyWorkoutUiState = CoachApplyWorkoutUiState.Hidden,
    onApplyWorkout: () -> Unit = {},
    onRetryApplyWorkout: () -> Unit = {},
    onAnalyzeLastRun: () -> Unit = {},
    onAnalyzeRun: () -> Unit = {},
    onRetryRunAnalysis: () -> Unit = {},
    onOpenRun: (String) -> Unit = {},
    onAutoAnalyzeChange: (Boolean) -> Unit = {},
    onOnboardingProfile: () -> Unit = {},
    onOnboardingCalibration: () -> Unit = {},
    onOnboardingImport: () -> Unit = {},
    guards: CoachGuardsUiState = CoachGuardsUiState.Hidden,
    onGuardsRetry: () -> Unit = {},
    progress: CoachProgressUiState = CoachProgressUiState.Hidden,
    onProgressRetry: () -> Unit = {},
    onProgressTrends: () -> Unit = {},
    onDeleteHistoryTurn: (ChatTurn) -> Unit = {},
    showFirstOpenTip: Boolean = false,
    // Coach Livre chat-first (ADR 0097 §2.9): non-null renders the continuous
    // conversation instead of the legacy report feed. Null keeps legacy.
    livreState: CoachLivreUiState? = null,
    onSendLivreText: (String) -> Unit = {},
    onCancelLivreAnswer: () -> Unit = {},
    onRetryLivreAnswer: () -> Unit = {},
    onRetryLivreAttachment: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    var replanSheetOpen by rememberSaveable { mutableStateOf(false) }
    var replanChangesOpen by rememberSaveable { mutableStateOf(false) }
    var infoOpen by rememberSaveable { mutableStateOf(false) }
    var historyOpen by rememberSaveable { mutableStateOf(false) }
    var adjustOpen by rememberSaveable { mutableStateOf(false) }
    var lookBackOpen by rememberSaveable { mutableStateOf(false) }
    var showReview by rememberSaveable { mutableStateOf(false) }
    var showProgress by rememberSaveable { mutableStateOf(false) }
    var fallbackExpanded by rememberSaveable { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val feedScroll = rememberScrollState()
    var explainY by remember { mutableStateOf<Int?>(null) }
    val reviewBring = remember { BringIntoViewRequester() }
    val progressBring = remember { BringIntoViewRequester() }
    fun scrollTo(y: Int?) {
        if (y == null) return
        scope.launch { feedScroll.animateScrollTo(y.coerceAtLeast(0)) }
    }
    LaunchedEffect(exchanges) {
        if (exchanges.isNotEmpty()) {
            feedScroll.animateScrollTo(feedScroll.maxValue)
        }
    }
    LaunchedEffect(replan.suggestion != null) {
        if (replan.suggestion != null) replanSheetOpen = true
    }
    LaunchedEffect(showReview) {
        if (showReview) reviewBring.bringIntoView()
    }
    LaunchedEffect(showProgress) {
        if (showProgress) progressBring.bringIntoView()
    }
    val onboarding = next is CoachNextUiState.Onboarding
    val hour = remember { LocalTime.now().hour }
    val status = if (livreState != null) {
        "Coach no aparelho"
    } else {
        headerStatus?.label ?: if (consented && aiAvailable) {
            "IA ligada"
        } else {
            "plano no aparelho"
        }
    }
    val reviewAvailable = consented && review != null
    val historyAvailable = consented && history != CoachHistoryState.Hidden
    val progressAvailable = progress != CoachProgressUiState.Hidden
    val historySheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val bottomBarClearance = LocalBottomBarClearance.current

    Column(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .testTag("coach-timeline"),
    ) {
        CoachChatHeader(
            status = status,
            onInfoClick = { infoOpen = true },
            onSettingsClick = onSettingsClick,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
        )
        if (livreState != null) {
            CoachLivreFeed(
                state = livreState,
                today = today ?: LocalDate.now(zoneId),
                zoneId = zoneId,
                onRetry = onRetryLivreAnswer,
                onClear = onClearHistory,
                onTodayClick = onNextToday,
                onTrendsClick = onProgressTrends,
                showFirstOpenTip = showFirstOpenTip,
                onRetryAttachment = onRetryLivreAttachment,
                onOpenRun = onOpenRun,
                onAnalyzeLastRun = { onSendLivreText(RUN_ANALYSIS_QUESTION) },
                modifier = Modifier.weight(1f),
            )
            if (replan.suggestion == null) {
                replan.message?.let { message ->
                    Box(
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
                    ) {
                        ReplanMessageCard(
                            message = message,
                            onDismiss = onReplanConsumeMessage,
                            canUndo = replan.canUndo,
                            canCancelAnticipation = replan.canCancelAnticipation,
                            isUndoing = replan.isUndoing,
                            onUndo = onReplanUndo,
                            onCancelAnticipation = onReplanCancelAnticipation,
                            onShowChanges = replan.lastChange?.let { { replanChangesOpen = true } },
                        )
                    }
                }
            }
            CoachLivreComposerBar(
                state = livreState,
                onSend = onSendLivreText,
                onCancel = onCancelLivreAnswer,
                onAdjustClick = { adjustOpen = true },
                modifier = Modifier
                    .fillMaxWidth()
                    .imePadding()
                    .padding(horizontal = 20.dp, vertical = 8.dp)
                    .padding(bottom = bottomBarClearance),
            )
        } else {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(feedScroll)
                    .padding(horizontal = 20.dp, vertical = 4.dp)
                    .testTag("coach-feed"),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (showFirstOpenTip) {
                    FirstRunTipCard(
                        tipId = FirstRunTipIds.COACH_FIRST_OPEN,
                        title = stringResource(R.string.tour_tip_coach_first_open_title),
                        body = stringResource(R.string.tour_tip_coach_first_open_body),
                    )
                }
                CoachDateDivider(text = "Hoje")
                CoachBubbleSequence(
                    texts = CoachBubbles.split(openingText(next, hour)),
                    testTag = "coach-chat-opening",
                )
                CoachNextCard(
                    state = next,
                    onRetry = onNextRetry,
                    onCheckIn = onNextCheckIn,
                    onToday = onNextToday,
                    onProfile = onOnboardingProfile,
                    onCalibration = onOnboardingCalibration,
                    onImport = onOnboardingImport,
                    onApply = onApplyWorkout,
                    showApply = true,
                )
                if (!onboarding) {
                    // Fase 2a: the main feed is header + plan attachment + today's
                    // timeline. Persisted turns come first (oldest), in-flight
                    // exchanges follow without duplicating what is already stored.
                    if (runOffer != null) {
                        CoachRunAnalysisOfferCard(
                            offer = runOffer,
                            onAnalyze = onAnalyzeRun,
                        )
                    }
                    if (runAnalysis.isAutomaticCard()) {
                        CoachRunAnalysisAttachment(
                            state = runAnalysis,
                            onOpenActivity = onOpenRun,
                            onToday = onNextToday,
                            onAdjust = onReplanRequest,
                            onRetry = onRetryRunAnalysis,
                        )
                    }
                    val inFlightQuestions = exchanges.map { it.question }.toSet()
                    val hiddenHashes = setOfNotNull(
                        (runAnalysis as? CoachRunAnalysisUiState.Ready)?.inputsHash,
                        (applyWorkout as? CoachApplyWorkoutUiState.Ready)?.inputsHash,
                    )
                    val persistedThread = filterPersistedThread(todayTurns, inFlightQuestions, hiddenHashes)
                    val visibleThread = feedTail(persistedThread)
                    val applyExchangeId = applyWorkout.exchangeIdOrNull()
                    val visibleExchanges = feedExchanges(exchanges, applyExchangeId)
                    val historyTurns = (history as? CoachHistoryState.Ready)?.turns.orEmpty()
                    val fullHistoryCount = historyTurns.size
                    val showFullHistory = historyAvailable &&
                        (persistedThread.size > visibleThread.size || fullHistoryCount > visibleThread.size)
                    val applyInline = applyExchangeId != null &&
                        visibleExchanges.any { it.id == applyExchangeId }

                    if (showFullHistory) {
                        TextButton(
                            onClick = { historyOpen = true },
                            modifier = Modifier.testTag("coach-full-history"),
                        ) {
                            Text(
                                text = if (fullHistoryCount > 0) {
                                    "Ver conversa completa ($fullHistoryCount)"
                                } else {
                                    "Ver conversa completa"
                                },
                                color = McTheme.colors.accentText,
                            )
                        }
                    }

                    // Only the latest persisted question can be retried. Historical
                    // orphans stay as archive, not as a column of repeated buttons.
                    val orphanRetryId = (visibleThread.lastOrNull() as? ChatTurn.You)
                        ?.takeIf { it.body !in inFlightQuestions }
                        ?.id
                    visibleThread.forEach { turn ->
                        TodayTurnRow(
                            turn = turn,
                            zoneId = zoneId,
                            isOrphan = turn.id == orphanRetryId,
                            onRetryOrphan = onRetryPersistedTurn,
                        )
                    }
                    visibleExchanges.forEach { exchange ->
                        FreeExchangeRow(
                            exchange = exchange,
                            onRetryFreeAnswer = onRetryFreeAnswer,
                            time = coachTime(exchange.createdAt, zoneId),
                            attachment = if (exchange.id == applyExchangeId) {
                                {
                                    CoachApplyWorkoutAttachment(
                                        state = applyWorkout,
                                        onToday = onNextToday,
                                        onAnalyzeLastRun = onAnalyzeLastRun,
                                        onRetry = onRetryApplyWorkout,
                                    )
                                }
                            } else {
                                null
                            },
                        )
                    }
                    if (!runAnalysis.isAutomaticCard()) {
                        CoachRunAnalysisAttachment(
                            state = runAnalysis,
                            onOpenActivity = onOpenRun,
                            onToday = onNextToday,
                            onAdjust = onReplanRequest,
                            onRetry = onRetryRunAnalysis,
                        )
                    }
                    // Normal path: the apply card already sits under its question.
                    // The fallback keeps a legacy/edge state visible instead of
                    // dropping the deterministic briefing.
                    if (!applyInline && applyWorkout !is CoachApplyWorkoutUiState.Hidden) {
                        CoachApplyWorkoutAttachment(
                            state = applyWorkout,
                            onToday = onNextToday,
                            onAnalyzeLastRun = onAnalyzeLastRun,
                            onRetry = onRetryApplyWorkout,
                        )
                    }
                    if (shouldShowGuards(next, guards)) {
                        CoachGuardsCard(state = guards, onRetry = onGuardsRetry)
                    }
                    if (replan.suggestion == null) {
                        replan.message?.let { message ->
                            ReplanMessageCard(
                                message = message,
                                onDismiss = onReplanConsumeMessage,
                                canUndo = replan.canUndo,
                                canCancelAnticipation = replan.canCancelAnticipation,
                                isUndoing = replan.isUndoing,
                                onUndo = onReplanUndo,
                                onCancelAnticipation = onReplanCancelAnticipation,
                                onShowChanges = replan.lastChange?.let { { replanChangesOpen = true } },
                            )
                        }
                    }
                    if (consented) {
                        Column(
                            modifier = Modifier.onGloballyPositioned {
                                explainY = it.positionInParent().y.roundToInt()
                            },
                        ) {
                            when (explanation) {
                                // The local card covers "no plan"; a consented user without a
                                // plan must not see a second onboarding message here.
                                CoachExplanationState.Unavailable -> Unit

                                CoachExplanationState.Loading -> {
                                    CoachBubble(
                                        text = "Deixa eu olhar sua semana…",
                                        testTag = "coach-explanation-loading",
                                    )
                                }

                                is CoachExplanationState.Ready -> {
                                    CoachExplanationCard(explanation)
                                }

                                is CoachExplanationState.Fallback -> {
                                    val planBubbles = CoachBubbles.split(explanation.planRationale)
                                    val visible = if (fallbackExpanded) planBubbles else planBubbles.take(2)
                                    Column(
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        CoachBubble(
                                            text = CoachFallbackLabels.reasonCopy(explanation.reason),
                                            testTag = "coach-fallback-reason",
                                        )
                                        CoachBubbleSequence(
                                            texts = visible,
                                            testTag = "coach-fallback-plan",
                                        )
                                        if (planBubbles.size > 2) {
                                            TextButton(
                                                onClick = { fallbackExpanded = !fallbackExpanded },
                                                modifier = Modifier.testTag("coach-fallback-plan-toggle"),
                                            ) {
                                                Text(
                                                    text = if (fallbackExpanded) "Mostrar menos" else "Ver detalhes",
                                                    color = McTheme.colors.accentText,
                                                )
                                            }
                                        }
                                    }
                                    TextButton(
                                        onClick = onRetry,
                                        modifier = Modifier.testTag("coach-fallback-retry"),
                                    ) {
                                        Text(text = "Tentar de novo", color = McTheme.colors.accentText)
                                    }
                                }
                            }
                        }
                    } else {
                        if (aiAvailable) {
                            CoachAiInviteCard(
                                expanded = showConsent,
                                onGrant = onGrant,
                                onDismiss = onDismiss,
                            )
                        } else {
                            CoachBubble(
                                text = "A IA não está configurada neste build. Seu plano segue no aparelho.",
                                testTag = "coach-ai-unavailable",
                            )
                        }
                    }
                    if (reviewAvailable && showReview) {
                        Column(modifier = Modifier.bringIntoViewRequester(reviewBring)) {
                            CoachReviewCard(review = review, state = reviewState)
                        }
                    }
                    if (progressAvailable && showProgress) {
                        Column(modifier = Modifier.bringIntoViewRequester(progressBring)) {
                            CoachProgressCard(
                                state = progress,
                                onRetry = onProgressRetry,
                                onTrends = onProgressTrends,
                            )
                        }
                    }
                }
            }
            if (!onboarding) {
                var draft by rememberSaveable { mutableStateOf("") }
                val busy = exchanges.any { it.answer is FreeAnswerUiState.Loading }
                fun sendDraft() {
                    val text = draft.trim()
                    if (text.isEmpty() || busy) return
                    onSendFreeText(text)
                    draft = ""
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .imePadding()
                        .padding(horizontal = 20.dp, vertical = 8.dp)
                        .padding(bottom = bottomBarClearance)
                        .testTag("coach-input-bar"),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val typing = explanation is CoachExplanationState.Loading ||
                        (showReview && reviewState is CoachReviewState.Loading) ||
                        (showProgress && progress is CoachProgressUiState.Loading)
                    if (typing) CoachTyping()
                    val assistantBusy = applyWorkout is CoachApplyWorkoutUiState.Loading ||
                        runAnalysis is CoachRunAnalysisUiState.Loading
                    // Chips only take space while the field is empty and the
                    // conversation is idle. The composer stays the primary action.
                    val idle = draft.isBlank() && !busy && !typing && !assistantBusy
                    if (idle) {
                        CoachQuickReplies(
                            onExplain = {
                                onEchoQuestion("Pode explicar minha semana?")
                                onExplain()
                                scrollTo(explainY)
                            },
                            onAdjust = { adjustOpen = true },
                            onLookBack = { lookBackOpen = true },
                            aiAvailable = consented && aiAvailable,
                            lookBackAvailable = reviewAvailable || progressAvailable || historyAvailable,
                        )
                    }
                    if (consented) {
                        CoachComposer(
                            value = draft,
                            onValueChange = { draft = it },
                            onSend = ::sendDraft,
                            sendEnabled = !busy,
                        )
                    } else {
                        CoachComposerHint()
                    }
                }
            }
        }
    }

    if (infoOpen) {
        if (livreState != null) {
            CoachLivreHowItWorksSheet(
                onDismiss = { infoOpen = false },
                onClearConversation = onClearHistory,
            )
        } else {
            CoachHowItWorksSheet(
                onDismiss = { infoOpen = false },
                onRevoke = onRevoke,
                aiActive = consented && aiAvailable,
                autoAnalyzeRuns = autoAnalyzeRuns,
                onAutoAnalyzeChange = onAutoAnalyzeChange,
            )
        }
    }
    if (historyOpen) {
        ModalBottomSheet(
            onDismissRequest = { historyOpen = false },
            sheetState = historySheetState,
            containerColor = McTheme.colors.surface,
            modifier = Modifier.testTag("coach-history-sheet"),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 8.dp),
            ) {
                CoachHistoryCard(
                    state = history,
                    onClear = onClearHistory,
                    onRetry = onRetryHistory,
                    onDeleteTurn = onDeleteHistoryTurn,
                    today = today,
                    zoneId = zoneId,
                )
            }
        }
    }
    if (adjustOpen) {
        CoachAdjustSheet(
            onPickMissed = {
                adjustOpen = false
                if (livreState == null) onEchoQuestion("Perdi o treino de ontem")
                onReplanRequestMissed()
            },
            onPickLessTime = {
                adjustOpen = false
                if (livreState == null) onEchoQuestion("Tenho menos tempo essa semana")
                onReplanRequestLessTime()
            },
            onPickGeneric = {
                adjustOpen = false
                if (livreState == null) onEchoQuestion("Quero ajustar a semana")
                onReplanRequest()
            },
            onDismiss = { adjustOpen = false },
        )
    }
    if (lookBackOpen) {
        CoachLookBackSheet(
            reviewAvailable = reviewAvailable,
            progressAvailable = progressAvailable,
            historyAvailable = historyAvailable,
            onPickReview = {
                lookBackOpen = false
                onEchoQuestion("Como foi minha semana passada?")
                showReview = true
                showProgress = false
                onReview()
            },
            onPickProgress = {
                lookBackOpen = false
                onEchoQuestion("Como estou evoluindo?")
                showProgress = true
                showReview = false
            },
            onPickHistory = {
                lookBackOpen = false
                historyOpen = true
            },
            onDismiss = { lookBackOpen = false },
        )
    }
    if (replanSheetOpen && replan.suggestion != null) {
        ReplanSuggestionSheet(
            state = replan,
            onAccept = onReplanAccept,
            onDecline = {
                onReplanDecline()
                replanSheetOpen = false
            },
            onSuppress = {
                onReplanSuppress()
                replanSheetOpen = false
            },
            onDismiss = {
                onReplanDismiss()
                replanSheetOpen = false
            },
        )
    }
    if (replanChangesOpen) {
        replan.lastChange?.let { change ->
            ReplanChangesSheet(
                change = change,
                onDismiss = { replanChangesOpen = false },
                canUndo = replan.canUndo,
                isUndoing = replan.isUndoing,
                onUndo = onReplanUndo,
            )
        }
    }
    replan.missedSessions?.let { sessions ->
        MissedSessionPickerSheet(
            sessions = sessions,
            onSelect = onReplanMissedSelected,
            onDismiss = onReplanDismissIntent,
        )
    }
    replan.lessTimeDays?.let { days ->
        LessTimeSheet(
            days = days,
            onReview = onReplanLessTimeSelected,
            onDismiss = onReplanDismissIntent,
        )
    }
}

/**
 * AI is optional; the deterministic Coach never depends on it (P-03).
 *
 * The invite is a chat bubble, not a card: after "Depois" it keeps a persistent
 * "Ativar IA" so the screen never becomes a dead end.
 */
@Composable
private fun CoachAiInviteCard(
    expanded: Boolean,
    onGrant: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = McTheme.colors
    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("coach-ai-invite"),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        CoachBubble(
            text = if (expanded) {
                "Quer ligar a IA? Ela pode consultar, sob demanda, suas corridas (incluindo pace, " +
                    "FC e parciais), plano, prescrições, check-ins, sono, FC de repouso, HRV, SpO2 " +
                    "e provas para analisar e responder. Nome, mapa, GPS e arquivo original não são " +
                    "enviados. O histórico fica neste aparelho e você pode desligar quando quiser."
            } else {
                "A IA está desligada. Quer ligar?"
            },
            testTag = "coach-ai-invite-bubble",
        )
        if (expanded) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                McPrimaryButton(
                    text = "Ativar IA",
                    onClick = onGrant,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("coach-ai-grant"),
                )
                McSecondaryButton(
                    text = "Depois",
                    onClick = onDismiss,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("coach-ai-later"),
                )
            }
        } else {
            TextButton(
                onClick = onGrant,
                modifier = Modifier.testTag("coach-ai-grant"),
            ) {
                Text(text = "Ativar IA", color = colors.accentText)
            }
        }
    }
}

/**
 * Fase 3: guards only explain an adjusted day. A kept day without a block has
 * no motive line, so a green week never occupies the feed. Loading/error stay
 * visible because they are transient, not a fixed card.
 */
internal fun shouldShowGuards(next: CoachNextUiState, guards: CoachGuardsUiState): Boolean {
    if (guards is CoachGuardsUiState.Loading || guards is CoachGuardsUiState.Error) return true
    val ready = guards as? CoachGuardsUiState.Ready ?: return false
    if (ready.context.guards.isEmpty()) return false
    val context = (next as? CoachNextUiState.Ready)?.context ?: return false
    return CoachNextLabels.motiveLine(context) != null
}

/**
 * Dedupe for the main feed (Fase 2a): persisted turns whose question is
 * already in `_exchanges` stay hidden there, so the same Q&A never appears
 * twice. The in-flight question (and its answer, once it arrives) renders
 * via [FreeExchangeRow]; everything else renders from `chat_turns`.
 *
 * A `YOU` in the in-flight set hides itself plus the next `ANSWER`, which
 * is its reply in the ascending thread. Closing and reopening the app empties
 * `_exchanges`, so the full thread reappears from storage. A run-analysis
 * answer is also hidden by its input hash while the deterministic card that
 * already shows it is on screen.
 */
internal fun filterPersistedThread(
    todayTurns: List<ChatTurn>,
    inFlightQuestions: Set<String>,
    hiddenAnswerHashes: Set<String> = emptySet(),
): List<ChatTurn> {
    if (todayTurns.isEmpty()) return todayTurns
    if (inFlightQuestions.isEmpty() && hiddenAnswerHashes.isEmpty()) return todayTurns
    val hidden = mutableSetOf<String>()
    val result = mutableListOf<ChatTurn>()
    var skipNextAnswer = false
    todayTurns.forEach { turn ->
        when {
            turn is ChatTurn.You && turn.body in inFlightQuestions -> {
                hidden.add(turn.id)
                skipNextAnswer = true
            }

            skipNextAnswer && turn is ChatTurn.Coach && turn.origin == ChatTurn.Origin.ANSWER -> {
                hidden.add(turn.id)
                skipNextAnswer = false
            }

            turn is ChatTurn.Coach && turn.inputsHash in hiddenAnswerHashes -> {
                hidden.add(turn.id)
                skipNextAnswer = false
            }

            else -> {
                skipNextAnswer = false
                result.add(turn)
            }
        }
    }
    return result
}

@Composable
internal fun TodayTurnRow(
    turn: ChatTurn,
    modifier: Modifier = Modifier,
    zoneId: ZoneId = ZoneId.systemDefault(),
    isOrphan: Boolean = false,
    onRetryOrphan: (ChatTurn.You) -> Unit = {},
) {
    when (turn) {
        is ChatTurn.You -> {
            Column(
                modifier = modifier,
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                UserBubble(
                    text = turn.body,
                    testTag = "coach-today-you",
                    time = coachTime(turn.createdAt, zoneId),
                )
                if (isOrphan) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        TextButton(
                            onClick = { onRetryOrphan(turn) },
                            modifier = Modifier.testTag("coach-orphan-retry"),
                        ) {
                            Text(text = "Tentar de novo", color = McTheme.colors.accentText)
                        }
                    }
                }
            }
        }

        is ChatTurn.Coach -> {
            val texts = if (turn.body.isBlank() || turn.body == turn.title) {
                listOf(turn.title)
            } else {
                listOf(turn.title) + CoachBubbles.split(turn.body)
            }
            val reference = turn.bullets.filter { bullet ->
                bullet.startsWith("Ritmo:") ||
                    bullet.startsWith("FC:") ||
                    bullet.startsWith("Esforço:") ||
                    bullet.startsWith("Zona ")
            }
            CoachCollapsibleAnswer(
                stateKey = turn.id,
                texts = texts,
                testTag = "coach-today-answer",
                provenance = turn.provenance,
                modifier = modifier,
                time = coachTime(turn.createdAt, zoneId),
                attachment = if (reference.isNotEmpty()) {
                    { CoachReferenceCard(lines = reference) }
                } else {
                    null
                },
            )
        }
    }
}

private fun CoachRunAnalysisUiState.isAutomaticCard(): Boolean = when (this) {
    is CoachRunAnalysisUiState.Loading -> automatic
    is CoachRunAnalysisUiState.Ready -> automatic
    is CoachRunAnalysisUiState.Error -> automatic
    CoachRunAnalysisUiState.Hidden -> false
}

private fun CoachApplyWorkoutUiState.exchangeIdOrNull(): String? = when (this) {
    is CoachApplyWorkoutUiState.Loading -> exchangeId
    is CoachApplyWorkoutUiState.Ready -> exchangeId
    is CoachApplyWorkoutUiState.Error -> exchangeId
    CoachApplyWorkoutUiState.Hidden -> null
}

private val COACH_TIME_FORMAT: DateTimeFormatter =
    DateTimeFormatter.ofPattern("HH:mm", Locale.forLanguageTag("pt-BR"))

private fun coachTime(instant: Instant?, zoneId: ZoneId): String? = instant?.atZone(zoneId)?.format(COACH_TIME_FORMAT)

private fun openingText(next: CoachNextUiState, hour: Int): String = when (next) {
    CoachNextUiState.Empty -> "Fechamos a semana. Descansa que segunda eu trago a próxima."
    is CoachNextUiState.Onboarding -> "Oi! Vamos montar seu plano?"
    is CoachNextUiState.Error -> "Não consegui carregar seu dia agora. Tenta de novo?"
    is CoachNextUiState.Ready -> CoachOpeningLabels.opening(next.context, hour)
    CoachNextUiState.Loading -> "Só um instante…"
    CoachNextUiState.Hidden -> "Oi!"
}
