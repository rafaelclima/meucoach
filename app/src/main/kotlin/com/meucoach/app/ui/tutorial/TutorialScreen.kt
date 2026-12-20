package com.meucoach.app.ui.tutorial

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.DirectionsRun
import androidx.compose.material.icons.automirrored.outlined.ShowChart
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Favorite
import androidx.compose.material.icons.outlined.HelpOutline
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.MonitorHeart
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.meucoach.app.R
import com.meucoach.core.designsystem.component.McBottomBarItem
import com.meucoach.core.designsystem.component.McCard
import com.meucoach.core.designsystem.component.McCardVariant
import com.meucoach.core.designsystem.component.McDivider
import com.meucoach.core.designsystem.component.McPill
import com.meucoach.core.designsystem.component.McPrimaryButton
import com.meucoach.core.designsystem.component.McSecondaryButton
import com.meucoach.core.designsystem.component.McTextButton
import com.meucoach.core.designsystem.component.TourPhoneFrame
import com.meucoach.core.designsystem.component.TourTabMap
import com.meucoach.core.designsystem.component.TutorialActionCard
import com.meucoach.core.designsystem.component.TutorialProgress
import com.meucoach.core.designsystem.theme.McTextStyles
import com.meucoach.core.designsystem.theme.McTheme
import kotlinx.coroutines.launch

/** Runs the intro walkthrough and reports completion (or dismissal) to the caller. */
@Composable
fun TutorialScreen(
    onDone: () -> Unit,
    onCheckIn: () -> Unit,
    onImport: () -> Unit,
    onHealth: () -> Unit,
    onOpenProfile: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: TutorialViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    TutorialContent(
        state = state,
        initialPage = state.scene,
        onFinish = {
            viewModel.markSeen()
            onDone()
        },
        onDismiss = {
            viewModel.markSkipped()
            onDone()
        },
        // The action screens pop back to the tutorial; only finish/skip closes it.
        onCheckIn = onCheckIn,
        onImport = onImport,
        onHealth = onHealth,
        onOpenProfile = {
            viewModel.markSeen()
            onDone()
            onOpenProfile()
        },
        onRetry = viewModel::retry,
        onSceneChanged = viewModel::onSceneChanged,
        modifier = modifier,
    )
}

@Composable
internal fun TutorialContent(
    state: TutorialUiState,
    onFinish: () -> Unit,
    onDismiss: () -> Unit,
    onCheckIn: () -> Unit,
    onImport: () -> Unit,
    onHealth: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    initialPage: Int = 0,
    onSceneChanged: (Int) -> Unit = {},
    onOpenProfile: () -> Unit = {},
) {
    val colors = McTheme.colors
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val pagerState = rememberPagerState(
        initialPage = initialPage.coerceIn(0, TOUR_PAGE_COUNT - 1),
        pageCount = { TOUR_PAGE_COUNT },
    )
    val currentPage = pagerState.currentPage
    val goNext: () -> Unit = {
        scope.launch {
            pagerState.animateScrollToPage((currentPage + 1).coerceAtMost(TOUR_PAGE_COUNT - 1))
        }
    }
    val goBack: () -> Unit = {
        scope.launch {
            pagerState.animateScrollToPage((currentPage - 1).coerceAtLeast(0))
        }
    }

    LaunchedEffect(currentPage) {
        onSceneChanged(currentPage)
        if (currentPage > 0) {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }

    BackHandler {
        if (currentPage > 0) goBack() else onDismiss()
    }

    val cta = when (currentPage) {
        TOUR_PAGE_COUNT - 1 -> firstActionCta(
            state = state,
            onCheckIn = onCheckIn,
            onImport = onImport,
            onHealth = onHealth,
            onFinish = onFinish,
        )

        else -> TutorialCta(stringResource(R.string.tutorial_continue), goNext)
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 640.dp)
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
        ) {
            TutorialTopBar(
                currentPage = currentPage,
                totalPages = TOUR_PAGE_COUNT,
                onBack = goBack,
                onSkip = onDismiss,
            )
            TutorialProgress(
                currentStep = currentPage,
                totalSteps = TOUR_PAGE_COUNT,
                contentDescription = stringResource(
                    R.string.tutorial_step_a11y,
                    currentPage + 1,
                    TOUR_PAGE_COUNT,
                ),
                modifier = Modifier
                    .padding(horizontal = 20.dp)
                    .testTag("tutorial-progress"),
            )

            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .testTag("tutorial-pager"),
            ) { page ->
                when (page) {
                    0 -> PlanScene(
                        state = state,
                        onRetry = onRetry,
                        onOpenProfile = onOpenProfile,
                    )

                    1 -> CoachScene(state = state)

                    2 -> TabMapScene()

                    3 -> WhoDecidesScene()

                    else -> FirstActionScene(
                        state = state,
                        onCheckIn = onCheckIn,
                        onImport = onImport,
                        onHealth = onHealth,
                        onFinish = onFinish,
                        onDismiss = onDismiss,
                    )
                }
            }

            McPrimaryButton(
                text = cta.label,
                onClick = cta.onClick,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 20.dp)
                    .testTag("tutorial-next"),
            )
        }
    }
}

@Composable
private fun TutorialTopBar(currentPage: Int, totalPages: Int, onBack: () -> Unit, onSkip: () -> Unit) {
    val colors = McTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 8.dp, end = 8.dp, top = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (currentPage > 0) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("tutorial-back"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                    contentDescription = stringResource(R.string.tutorial_back),
                    tint = colors.textSecondary,
                )
            }
        } else {
            Spacer(modifier = Modifier.size(48.dp))
        }

        Text(
            text = stringResource(R.string.tutorial_step, currentPage + 1, totalPages),
            style = McTextStyles.overline,
            color = colors.textTertiary,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .weight(1f)
                .testTag("tutorial-step-label"),
        )

        McTextButton(
            text = stringResource(R.string.tutorial_skip),
            onClick = onSkip,
            trailingArrow = false,
            contentColor = colors.textSecondary,
            modifier = Modifier.testTag("tutorial-skip"),
        )
    }
}

@Composable
private fun PlanScene(state: TutorialUiState, onRetry: () -> Unit, onOpenProfile: () -> Unit) {
    val colors = McTheme.colors
    val name = state.name?.takeIf { it.isNotBlank() }
    // The title never claims a ready week while loading, failed or missing,
    // and a race day is named as what it is (BV-04).
    val title = when {
        state.isLoading -> stringResource(R.string.tutorial_scene_1_title_loading)
        state.error != null -> stringResource(R.string.tutorial_scene_1_error_title)
        state.isCompetitionDay -> stringResource(R.string.tutorial_scene_1_title_race)
        state.planPreview == null -> stringResource(R.string.tutorial_scene_1_title_empty)
        name == null -> stringResource(R.string.tutorial_scene_1_title)
        else -> stringResource(R.string.tutorial_scene_1_title_name, name)
    }
    val body = when {
        state.isLoading -> stringResource(R.string.tutorial_scene_1_body_loading)
        state.error != null -> stringResource(R.string.tutorial_scene_1_error_body)
        state.isCompetitionDay -> stringResource(R.string.tutorial_scene_1_body_race)
        state.planPreview == null -> stringResource(R.string.tutorial_scene_1_body_empty)
        else -> stringResource(R.string.tutorial_scene_1_body)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp)
            .semantics { paneTitle = title }
            .testTag("tutorial-page-1"),
    ) {
        TourPhoneFrame(
            modifier = Modifier
                .fillMaxWidth()
                .weight(0.9f)
                .padding(top = 16.dp),
        ) {
            PlanVisual(state = state, onRetry = onRetry, onOpenProfile = onOpenProfile)
        }

        LazyColumn(
            modifier = Modifier
                .weight(1.1f)
                .fillMaxWidth()
                .testTag("tutorial-page-list-1"),
            contentPadding = PaddingValues(top = 16.dp, bottom = 8.dp),
            verticalArrangement = Arrangement.Top,
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = stringResource(R.string.tutorial_scene_1_overline),
                        style = McTextStyles.overline,
                        color = colors.textTertiary,
                    )
                    Text(
                        text = title,
                        style = MaterialTheme.typography.headlineLarge,
                        color = colors.textPrimary,
                        modifier = Modifier.semantics { heading() },
                    )
                    Text(
                        text = body,
                        style = MaterialTheme.typography.bodyLarge,
                        color = colors.textSecondary,
                    )
                }
            }
            item {
                Row(
                    modifier = Modifier.padding(top = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Lock,
                        contentDescription = null,
                        tint = colors.textTertiary,
                        modifier = Modifier.size(13.dp),
                    )
                    Text(
                        text = stringResource(R.string.tutorial_scene_1_trust),
                        style = McTextStyles.caption,
                        color = colors.textTertiary,
                    )
                }
            }
        }
    }
}

@Composable
private fun PlanVisual(state: TutorialUiState, onRetry: () -> Unit, onOpenProfile: () -> Unit) {
    val colors = McTheme.colors
    val plan = state.planPreview
    when {
        state.isLoading -> {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    color = colors.accent,
                    strokeWidth = 2.dp,
                )
                Text(
                    text = stringResource(R.string.tutorial_scene_1_loading),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary,
                )
            }
        }

        state.error != null -> {
            Text(
                text = stringResource(R.string.tutorial_scene_1_error_title),
                style = MaterialTheme.typography.titleMedium,
                color = colors.textPrimary,
            )
            Spacer(modifier = Modifier.size(4.dp))
            Text(
                text = stringResource(R.string.tutorial_scene_1_error_body),
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary,
            )
            McTextButton(
                text = "Tentar de novo",
                onClick = onRetry,
                trailingArrow = false,
                contentColor = colors.accentText,
                modifier = Modifier.testTag("tutorial-retry"),
            )
        }

        plan == null || plan.sessions.isEmpty() -> {
            Text(
                text = stringResource(R.string.tutorial_scene_1_empty_title),
                style = MaterialTheme.typography.titleMedium,
                color = colors.textPrimary,
            )
            Spacer(modifier = Modifier.size(4.dp))
            Text(
                text = stringResource(R.string.tutorial_scene_1_empty_body),
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary,
            )
            Spacer(modifier = Modifier.size(8.dp))
            McSecondaryButton(
                text = stringResource(R.string.tutorial_scene_1_action_profile),
                onClick = onOpenProfile,
                modifier = Modifier.testTag("tutorial-open-profile"),
            )
        }

        else -> {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.tutorial_scene_1_week),
                    style = McTextStyles.overline,
                    color = colors.textTertiary,
                    modifier = Modifier.weight(1f),
                )
                McPill(
                    text = pluralStringResource(
                        R.plurals.tutorial_scene_1_week_meta,
                        plan.sessions.size,
                        plan.sessions.size,
                        plan.weeklyMinutes,
                    ),
                    containerColor = colors.accentSoft,
                    contentColor = colors.accentText,
                )
            }
            val goal = state.goalLabel
            val availability = state.availabilityLabel
            if (!goal.isNullOrBlank() || !availability.isNullOrBlank()) {
                Spacer(modifier = Modifier.size(4.dp))
                Text(
                    text = listOfNotNull(goal, availability).joinToString(" · "),
                    style = McTextStyles.caption,
                    color = colors.textTertiary,
                )
            }
            Spacer(modifier = Modifier.size(8.dp))
            plan.sessions.take(3).forEachIndexed { index, session ->
                if (index > 0) McDivider(modifier = Modifier.padding(vertical = 5.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = session.dayLabel.uppercase(),
                        style = McTextStyles.overline,
                        color = colors.textTertiary,
                        modifier = Modifier.widthIn(min = 30.dp),
                    )
                    Text(
                        text = session.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.textPrimary,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = session.durationMin?.let { "$it min" } ?: "—",
                        style = McTextStyles.caption,
                        color = colors.textSecondary,
                    )
                }
            }
            state.workoutPreview?.let { workout ->
                Spacer(modifier = Modifier.size(8.dp))
                Text(
                    text = "PRÓXIMO TREINO",
                    style = McTextStyles.overline,
                    color = colors.textTertiary,
                )
                Text(
                    text = workout.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.textPrimary,
                )
            }
        }
    }
}

@Composable
private fun CoachScene(state: TutorialUiState) {
    val colors = McTheme.colors
    val title = stringResource(R.string.tutorial_scene_2_title)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp)
            .semantics { paneTitle = title }
            .testTag("tutorial-page-2"),
    ) {
        TourPhoneFrame(
            modifier = Modifier
                .fillMaxWidth()
                .weight(0.9f)
                .padding(top = 16.dp),
        ) {
            LoopVisual(state = state)
        }

        LazyColumn(
            modifier = Modifier
                .weight(1.1f)
                .fillMaxWidth()
                .testTag("tutorial-page-list-2"),
            contentPadding = PaddingValues(top = 16.dp, bottom = 8.dp),
            verticalArrangement = Arrangement.Top,
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = stringResource(R.string.tutorial_scene_2_overline),
                        style = McTextStyles.overline,
                        color = colors.textTertiary,
                    )
                    Text(
                        text = title,
                        style = MaterialTheme.typography.headlineLarge,
                        color = colors.textPrimary,
                        modifier = Modifier.semantics { heading() },
                    )
                    Text(
                        text = stringResource(
                            if (state.isStartToRun) {
                                R.string.tour_scene_2_start_body
                            } else {
                                R.string.tutorial_scene_2_body
                            },
                        ),
                        style = MaterialTheme.typography.bodyLarge,
                        color = colors.textSecondary,
                    )
                }
            }
        }
    }
}

@Composable
private fun LoopVisual(state: TutorialUiState) {
    val colors = McTheme.colors
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = "SEU DIA A DIA",
            style = McTextStyles.overline,
            color = colors.textTertiary,
        )
        Spacer(modifier = Modifier.size(8.dp))
        LoopStep(
            icon = Icons.AutoMirrored.Outlined.DirectionsRun,
            title = stringResource(R.string.tutorial_scene_2_step_1_title),
            body = stringResource(R.string.tutorial_scene_2_step_1_body),
        )
        LoopDivider()
        LoopStep(
            icon = Icons.Outlined.Favorite,
            title = stringResource(R.string.tutorial_scene_2_step_2_title),
            body = stringResource(R.string.tutorial_scene_2_step_2_body),
            pill = state.readinessPreview?.let {
                stringResource(R.string.tutorial_scene_2_readiness, it.label)
            },
        )
        LoopDivider()
        LoopStep(
            icon = Icons.Outlined.CheckCircle,
            title = stringResource(R.string.tutorial_scene_2_step_3_title),
            body = state.workoutPreview?.title ?: stringResource(R.string.tutorial_scene_2_step_3_body),
        )
    }
}

@Composable
private fun LoopStep(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    body: String,
    pill: String? = null,
) {
    val colors = McTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .background(color = colors.accentSoft, shape = CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = colors.accentText,
                modifier = Modifier.size(18.dp),
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = colors.textPrimary,
            )
            Text(
                text = body,
                style = McTextStyles.caption,
                color = colors.textSecondary,
            )
            if (pill != null) {
                Spacer(modifier = Modifier.size(4.dp))
                McPill(
                    text = pill,
                    containerColor = colors.accentSoft,
                    contentColor = colors.accentText,
                )
            }
        }
    }
}

@Composable
private fun LoopDivider() {
    Row(modifier = Modifier.fillMaxWidth()) {
        Spacer(modifier = Modifier.size(34.dp))
        Spacer(modifier = Modifier.size(10.dp))
        Box(
            modifier = Modifier
                .size(width = 1.dp, height = 10.dp)
                .background(McTheme.colors.borderSubtle),
        )
    }
}

@Composable
private fun TabMapScene() {
    val colors = McTheme.colors
    var selectedRoute by rememberSaveable { mutableStateOf("today") }
    val title = stringResource(R.string.tour_scene_3_title)
    val description = stringResource(
        when (selectedRoute) {
            "activities" -> R.string.tour_scene_3_runs
            "coach" -> R.string.tour_scene_3_coach
            "trends" -> R.string.tour_scene_3_trends
            "health" -> R.string.tour_scene_3_health
            else -> R.string.tour_scene_3_today
        },
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp)
            .semantics { paneTitle = title }
            .testTag("tutorial-page-3"),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Column(
            modifier = Modifier.padding(top = 20.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = stringResource(R.string.tour_scene_3_overline),
                style = McTextStyles.overline,
                color = colors.textTertiary,
            )
            Text(
                text = title,
                style = MaterialTheme.typography.headlineLarge,
                color = colors.textPrimary,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                text = stringResource(R.string.tour_scene_3_body),
                style = MaterialTheme.typography.bodyLarge,
                color = colors.textSecondary,
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(0.9f),
            contentAlignment = Alignment.Center,
        ) {
            TourPhoneFrame {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    TourTabMap(
                        items = tourTabItems(),
                        selectedRoute = selectedRoute,
                        onSelect = { selectedRoute = it },
                    )
                    Text(
                        text = description,
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.accentText,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("tour-tab-description")
                            .semantics { liveRegion = LiveRegionMode.Polite },
                    )
                    Text(
                        text = stringResource(R.string.tour_scene_3_profile_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textTertiary,
                    )
                }
            }
        }
        Spacer(modifier = Modifier.weight(1.1f))
    }
}

private fun tourTabItems() = listOf(
    McBottomBarItem("today", "Hoje", Icons.Outlined.WbSunny),
    McBottomBarItem("activities", "Corridas", Icons.AutoMirrored.Outlined.DirectionsRun),
    McBottomBarItem("coach", "Coach", Icons.Outlined.AutoAwesome),
    McBottomBarItem("trends", "Tendências", Icons.AutoMirrored.Outlined.ShowChart),
    McBottomBarItem("health", "Saúde", Icons.Outlined.MonitorHeart),
)

@Composable
private fun WhoDecidesScene() {
    val colors = McTheme.colors
    val title = stringResource(R.string.tour_scene_4_title)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp)
            .semantics { paneTitle = title }
            .testTag("tutorial-page-4"),
    ) {
        TourPhoneFrame(
            modifier = Modifier
                .fillMaxWidth()
                .weight(0.9f)
                .padding(top = 16.dp),
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                LoopStep(
                    icon = Icons.Outlined.HelpOutline,
                    title = stringResource(R.string.tour_scene_4_step_1_title),
                    body = stringResource(R.string.tour_scene_4_step_1_body),
                )
                LoopDivider()
                LoopStep(
                    icon = Icons.Outlined.ChatBubbleOutline,
                    title = stringResource(R.string.tour_scene_4_step_2_title),
                    body = stringResource(R.string.tour_scene_4_step_2_body),
                )
            }
        }
        LazyColumn(
            modifier = Modifier
                .weight(1.1f)
                .fillMaxWidth()
                .testTag("tutorial-page-list-4"),
            contentPadding = PaddingValues(top = 16.dp, bottom = 8.dp),
            verticalArrangement = Arrangement.Top,
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = stringResource(R.string.tour_scene_4_overline),
                        style = McTextStyles.overline,
                        color = colors.textTertiary,
                    )
                    Text(
                        text = title,
                        style = MaterialTheme.typography.headlineLarge,
                        color = colors.textPrimary,
                        modifier = Modifier.semantics { heading() },
                    )
                    Text(
                        text = stringResource(R.string.tour_scene_4_body),
                        style = MaterialTheme.typography.bodyLarge,
                        color = colors.textSecondary,
                    )
                }
            }
        }
    }
}

@Composable
private fun FirstActionScene(
    state: TutorialUiState,
    onCheckIn: () -> Unit,
    onImport: () -> Unit,
    onHealth: () -> Unit,
    onFinish: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = McTheme.colors
    val title = stringResource(R.string.tutorial_scene_3_title)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp)
            .semantics { paneTitle = title }
            .testTag("tutorial-page-5"),
        contentPadding = PaddingValues(top = 20.dp, bottom = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = stringResource(R.string.tutorial_scene_3_overline),
                    style = McTextStyles.overline,
                    color = colors.textTertiary,
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineLarge,
                    color = colors.textPrimary,
                    modifier = Modifier.semantics { heading() },
                )
                Text(
                    text = stringResource(R.string.tutorial_scene_3_body),
                    style = MaterialTheme.typography.bodyLarge,
                    color = colors.textSecondary,
                )
            }
        }
        item {
            TutorialActionCard(
                icon = Icons.Outlined.CheckCircle,
                title = stringResource(R.string.tutorial_scene_3_checkin_title),
                meta = if (state.hasCheckedInToday) {
                    stringResource(R.string.tutorial_scene_3_done_meta)
                } else {
                    stringResource(R.string.tutorial_scene_3_checkin_meta)
                },
                description = if (state.hasCheckedInToday) {
                    stringResource(R.string.tutorial_scene_3_checkin_done_body)
                } else {
                    stringResource(R.string.tutorial_scene_3_checkin_body)
                },
                onClick = if (state.hasCheckedInToday) onFinish else onCheckIn,
                testTag = "tutorial-action-checkin",
            )
        }
        item {
            TutorialActionCard(
                icon = Icons.AutoMirrored.Outlined.DirectionsRun,
                title = stringResource(R.string.tutorial_scene_3_import_title),
                meta = if (state.hasActivities) {
                    stringResource(R.string.tutorial_scene_3_done_meta)
                } else {
                    stringResource(R.string.tutorial_scene_3_import_meta)
                },
                description = if (state.hasActivities) {
                    stringResource(R.string.tutorial_scene_3_import_done_body)
                } else {
                    stringResource(R.string.tutorial_scene_3_import_body)
                },
                onClick = if (state.hasActivities) onFinish else onImport,
                testTag = "tutorial-action-import",
            )
        }
        item {
            TutorialActionCard(
                icon = Icons.Outlined.Favorite,
                title = stringResource(R.string.tutorial_scene_3_health_title),
                meta = if (state.healthConnected) {
                    stringResource(R.string.tutorial_scene_3_health_done_meta)
                } else {
                    stringResource(R.string.tutorial_scene_3_health_meta)
                },
                description = if (state.healthConnected) {
                    stringResource(R.string.tutorial_scene_3_health_done_body)
                } else {
                    stringResource(R.string.tutorial_scene_3_health_body)
                },
                onClick = if (state.healthConnected) onFinish else onHealth,
                testTag = "tutorial-action-health",
            )
        }
        item {
            McSecondaryButton(
                text = stringResource(R.string.tutorial_scene_3_secondary),
                onClick = onDismiss,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("tutorial-secondary-actions"),
            )
        }
        item {
            Text(
                text = stringResource(R.string.tutorial_scene_3_footer),
                style = McTextStyles.caption,
                color = colors.textTertiary,
            )
        }
    }
}

private data class TutorialCta(val label: String, val onClick: () -> Unit)

@Composable
private fun firstActionCta(
    state: TutorialUiState,
    onCheckIn: () -> Unit,
    onImport: () -> Unit,
    onHealth: () -> Unit,
    onFinish: () -> Unit,
): TutorialCta = when {
    !state.hasCheckedInToday -> TutorialCta(
        label = stringResource(R.string.tutorial_scene_3_cta_checkin),
        onClick = onCheckIn,
    )

    !state.hasActivities -> TutorialCta(
        label = stringResource(R.string.tutorial_scene_3_cta_import),
        onClick = onImport,
    )

    !state.healthConnected -> TutorialCta(
        label = stringResource(R.string.tutorial_scene_3_cta_health),
        onClick = onHealth,
    )

    else -> TutorialCta(
        label = stringResource(R.string.tutorial_finish),
        onClick = onFinish,
    )
}
