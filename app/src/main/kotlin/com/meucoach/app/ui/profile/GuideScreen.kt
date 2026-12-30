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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.meucoach.app.R
import com.meucoach.core.designsystem.component.LocalBottomBarClearance
import com.meucoach.core.designsystem.component.McCard
import com.meucoach.core.designsystem.component.McCardVariant
import com.meucoach.core.designsystem.component.McSecondaryButton
import com.meucoach.core.designsystem.component.McTextButton
import com.meucoach.core.designsystem.theme.McTextStyles
import com.meucoach.core.designsystem.theme.McTheme

/**
 * Optional map of the app (BV-08). Short chapters explain the real surfaces and
 * link to them; the guide never changes training data or becomes a new tab.
 */
@Composable
fun GuideScreen(
    onBack: () -> Unit,
    onOpenToday: () -> Unit,
    onOpenCoach: () -> Unit,
    onOpenActivities: () -> Unit,
    onOpenHealth: () -> Unit,
    onOpenTrends: () -> Unit,
    onOpenProfile: () -> Unit,
    onCalibrate: () -> Unit,
    onManageData: () -> Unit,
    modifier: Modifier = Modifier,
) {
    GuideContent(
        onBack = onBack,
        onOpenToday = onOpenToday,
        onOpenCoach = onOpenCoach,
        onOpenActivities = onOpenActivities,
        onOpenHealth = onOpenHealth,
        onOpenTrends = onOpenTrends,
        onOpenProfile = onOpenProfile,
        onCalibrate = onCalibrate,
        onManageData = onManageData,
        modifier = modifier,
    )
}

@Composable
internal fun GuideContent(
    onBack: () -> Unit,
    onOpenToday: () -> Unit,
    onOpenCoach: () -> Unit,
    onOpenActivities: () -> Unit,
    onOpenHealth: () -> Unit,
    onOpenTrends: () -> Unit,
    onOpenProfile: () -> Unit,
    onCalibrate: () -> Unit,
    onManageData: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = McTheme.colors
    val bottomBarClearance = LocalBottomBarClearance.current
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 8.dp, end = 20.dp, top = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("guide-back"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                        contentDescription = "Voltar",
                        tint = colors.textPrimary,
                    )
                }
                Text(
                    text = stringResource(R.string.guide_overline),
                    style = McTextStyles.overline,
                    color = colors.textTertiary,
                )
            }

            LazyColumn(
                modifier = Modifier.testTag("guide-list"),
                contentPadding = PaddingValues(
                    start = 20.dp,
                    end = 20.dp,
                    top = 8.dp,
                    bottom = 24.dp + bottomBarClearance,
                ),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = stringResource(R.string.guide_title),
                            style = MaterialTheme.typography.headlineLarge,
                            color = colors.textPrimary,
                        )
                        Text(
                            text = stringResource(R.string.guide_intro),
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary,
                        )
                    }
                }
                item {
                    GuideChapter(
                        title = stringResource(R.string.guide_coach_title),
                        // Same mother copy as tour scene 4 (T20): the chapter
                        // and the scene can never diverge silently.
                        body = stringResource(R.string.tour_scene_4_body),
                        actionLabel = stringResource(R.string.guide_coach_today),
                        onAction = onOpenToday,
                        secondaryActionLabel = stringResource(R.string.guide_coach_coach),
                        onSecondaryAction = onOpenCoach,
                        testTag = "guide-coach",
                    )
                }
                item {
                    GuideChapter(
                        title = stringResource(R.string.guide_runs_title),
                        body = stringResource(R.string.guide_runs_body),
                        actionLabel = stringResource(R.string.guide_runs_action),
                        onAction = onOpenActivities,
                        testTag = "guide-runs",
                    )
                }
                item {
                    GuideChapter(
                        title = stringResource(R.string.guide_health_title),
                        body = stringResource(R.string.guide_health_body),
                        actionLabel = stringResource(R.string.guide_health_action),
                        onAction = onOpenHealth,
                        testTag = "guide-health",
                    )
                }
                item {
                    GuideChapter(
                        title = stringResource(R.string.guide_calibration_title),
                        body = stringResource(R.string.guide_calibration_body),
                        actionLabel = stringResource(R.string.guide_calibration_action),
                        onAction = onCalibrate,
                        testTag = "guide-calibration",
                    )
                }
                item {
                    GuideChapter(
                        title = stringResource(R.string.guide_trends_title),
                        body = stringResource(R.string.guide_trends_body),
                        actionLabel = stringResource(R.string.guide_trends_action),
                        onAction = onOpenTrends,
                        testTag = "guide-trends",
                    )
                }
                item {
                    GuideChapter(
                        title = stringResource(R.string.guide_race_title),
                        body = stringResource(R.string.guide_race_body),
                        actionLabel = stringResource(R.string.guide_race_action),
                        onAction = onOpenProfile,
                        testTag = "guide-race",
                    )
                }
                item {
                    GuideChapter(
                        title = stringResource(R.string.guide_data_title),
                        body = stringResource(R.string.guide_data_body),
                        actionLabel = stringResource(R.string.guide_data_action),
                        onAction = onManageData,
                        testTag = "guide-data",
                    )
                }
                item {
                    GuideChapter(
                        title = stringResource(R.string.guide_story_title),
                        body = stringResource(R.string.guide_story_body),
                        actionLabel = stringResource(R.string.guide_story_action),
                        onAction = onOpenActivities,
                        testTag = "guide-story",
                    )
                }
            }
        }
    }
}

@Composable
private fun GuideChapter(
    title: String,
    body: String,
    actionLabel: String,
    onAction: () -> Unit,
    testTag: String,
    secondaryActionLabel: String? = null,
    onSecondaryAction: (() -> Unit)? = null,
) {
    val colors = McTheme.colors
    McCard(
        variant = McCardVariant.INSET,
        modifier = Modifier.testTag(testTag),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = colors.textPrimary,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = body,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.textSecondary,
        )
        Spacer(modifier = Modifier.height(12.dp))
        McSecondaryButton(
            text = actionLabel,
            onClick = onAction,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("$testTag-action"),
        )
        if (secondaryActionLabel != null && onSecondaryAction != null) {
            McTextButton(
                text = secondaryActionLabel,
                onClick = onSecondaryAction,
                modifier = Modifier.testTag("$testTag-secondary"),
            )
        }
    }
}
