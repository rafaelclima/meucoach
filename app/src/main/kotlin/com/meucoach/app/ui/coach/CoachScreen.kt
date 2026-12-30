package com.meucoach.app.ui.coach

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.meucoach.app.ui.replan.LessTimeChange
import com.meucoach.app.ui.replan.ReplanChangesSheet
import com.meucoach.app.ui.replan.ReplanMessageCard
import com.meucoach.app.ui.replan.ReplanSuggestionSheet
import com.meucoach.app.ui.replan.ReplanUiState
import com.meucoach.core.designsystem.component.LocalBottomBarClearance
import java.time.LocalDate
import java.time.ZoneId

@Composable
fun CoachRoute(
    viewModel: CoachViewModel = hiltViewModel(),
    onTodayClick: () -> Unit = {},
    onTrendsClick: () -> Unit = {},
    onActivityClick: (String) -> Unit = {},
    onSettingsClick: () -> Unit = {},
    initialDraft: String? = null,
    onInitialDraftConsumed: () -> Unit = {},
) {
    val replan by viewModel.replan.collectAsStateWithLifecycle()
    val today by viewModel.today.collectAsStateWithLifecycle()
    val zoneId by viewModel.zoneId.collectAsStateWithLifecycle()
    val showFirstOpenTip by viewModel.showFirstOpenTip.collectAsStateWithLifecycle()
    val livreState by viewModel.livreState.collectAsStateWithLifecycle()
    // Chat-first is the single Coach path after the CL-08 local cleanup; the
    // legacy feed/composer and their states are gone (rollback = APK downgrade).
    CoachScreen(
        showFirstOpenTip = showFirstOpenTip,
        replan = replan,
        today = today,
        zoneId = zoneId,
        onNextToday = onTodayClick,
        onProgressTrends = onTrendsClick,
        onClearHistory = { viewModel.clearHistory() },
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
        onOpenRun = onActivityClick,
        onSettingsClick = onSettingsClick,
        livreState = livreState,
        onSendLivreText = { viewModel.sendLivreText(it) },
        onCancelLivreAnswer = { viewModel.cancelLivreAnswer() },
        onRetryLivreAnswer = { viewModel.retryLivreAnswer() },
        onRetryLivreAttachment = { viewModel.retryLivreAttachment() },
        initialDraft = initialDraft,
        onInitialDraftConsumed = onInitialDraftConsumed,
    )
}

@Composable
fun CoachScreen(
    livreState: CoachLivreUiState = CoachLivreUiState(),
    replan: ReplanUiState = ReplanUiState(),
    today: LocalDate? = null,
    zoneId: ZoneId = ZoneId.systemDefault(),
    showFirstOpenTip: Boolean = false,
    onNextToday: () -> Unit = {},
    onProgressTrends: () -> Unit = {},
    onClearHistory: () -> Unit = {},
    onOpenRun: (String) -> Unit = {},
    onSettingsClick: () -> Unit = {},
    onSendLivreText: (String) -> Unit = {},
    onCancelLivreAnswer: () -> Unit = {},
    onRetryLivreAnswer: () -> Unit = {},
    onRetryLivreAttachment: () -> Unit = {},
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
    initialDraft: String? = null,
    onInitialDraftConsumed: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    var replanSheetOpen by rememberSaveable { mutableStateOf(false) }
    var replanChangesOpen by rememberSaveable { mutableStateOf(false) }
    var infoOpen by rememberSaveable { mutableStateOf(false) }
    var adjustOpen by rememberSaveable { mutableStateOf(false) }
    var confirmingClear by rememberSaveable { mutableStateOf(false) }
    val bottomBarClearance = LocalBottomBarClearance.current

    LaunchedEffect(replan.suggestion != null) {
        if (replan.suggestion != null) replanSheetOpen = true
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .testTag("coach-timeline"),
    ) {
        CoachChatHeader(
            status = "Conversa livre",
            onInfoClick = { infoOpen = true },
            onSettingsClick = onSettingsClick,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
        )
        CoachLivreFeed(
            state = livreState,
            today = today ?: LocalDate.now(zoneId),
            zoneId = zoneId,
            onRetry = onRetryLivreAnswer,
            onRequestClear = { confirmingClear = true },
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
            answering = livreState.isAnswering,
            onSend = onSendLivreText,
            onCancel = onCancelLivreAnswer,
            onAdjustClick = { adjustOpen = true },
            initialDraft = initialDraft,
            onInitialDraftConsumed = onInitialDraftConsumed,
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .padding(horizontal = 20.dp, vertical = 8.dp)
                .padding(bottom = bottomBarClearance),
        )
    }

    if (infoOpen) {
        CoachLivreHowItWorksSheet(
            onDismiss = { infoOpen = false },
            onRequestClear = {
                infoOpen = false
                confirmingClear = true
            },
        )
    }
    if (confirmingClear) {
        CoachLivreClearDialog(
            onConfirm = {
                confirmingClear = false
                onClearHistory()
            },
            onDismiss = { confirmingClear = false },
        )
    }
    if (adjustOpen) {
        CoachAdjustSheet(
            onPickMissed = {
                adjustOpen = false
                onReplanRequestMissed()
            },
            onPickLessTime = {
                adjustOpen = false
                onReplanRequestLessTime()
            },
            onPickGeneric = {
                adjustOpen = false
                onReplanRequest()
            },
            onDismiss = { adjustOpen = false },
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
