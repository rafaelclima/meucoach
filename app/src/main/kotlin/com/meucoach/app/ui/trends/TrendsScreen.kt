package com.meucoach.app.ui.trends

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ShowChart
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.meucoach.app.ui.firstrun.FirstRunTipCard
import com.meucoach.core.designsystem.component.LocalBottomBarClearance
import com.meucoach.core.designsystem.component.McEmptyState
import com.meucoach.core.designsystem.component.McErrorState
import com.meucoach.core.designsystem.component.McSecondaryButton
import com.meucoach.core.designsystem.component.McSectionHeader
import com.meucoach.core.designsystem.theme.McTextStyles
import com.meucoach.core.designsystem.theme.McTheme
import com.meucoach.core.domain.load.LoadSnapshot
import com.meucoach.core.domain.prescription.PlanCompletion
import com.meucoach.core.domain.prescription.WeeklyPlan
import com.meucoach.core.domain.readiness.ReadinessHistoryDay
import com.meucoach.core.domain.review.WeeklyReview
import com.meucoach.core.domain.review.WeeklyReviewStatus
import com.meucoach.core.domain.trends.ActivityTrends
import com.meucoach.core.domain.trends.IntensityDistribution

@Composable
fun TrendsScreen(
    modifier: Modifier = Modifier,
    onCheckInClick: () -> Unit = {},
    onImportClick: () -> Unit = {},
    onComparePeriodsClick: () -> Unit = {},
    viewModel: TrendsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    TrendsContent(
        state = state,
        modifier = modifier,
        onPeriodSelected = viewModel::selectPeriod,
        onCheckInClick = onCheckInClick,
        onImportClick = onImportClick,
        onComparePeriodsClick = onComparePeriodsClick,
        onRetry = viewModel::retry,
    )
}

@Composable
internal fun TrendsContent(
    state: TrendsUiState,
    modifier: Modifier = Modifier,
    onPeriodSelected: (TrendsPeriod) -> Unit = {},
    onCheckInClick: () -> Unit = {},
    onImportClick: () -> Unit = {},
    onComparePeriodsClick: () -> Unit = {},
    onRetry: () -> Unit = {},
) {
    val colors = McTheme.colors
    val errorMessage = state.errorMessage
    val snapshot = state.snapshot
    val profile = state.profile
    val weeklyReview = state.weeklyReview
    val hasLoad = snapshot?.hasData == true
    val hasRuns = state.activityTrends?.consistency?.runs?.let { it > 0 } == true
    val hasRecords = state.activityTrends?.records?.hasData == true
    val hasActivityPoints = state.activityTrends?.paceHeartRate?.isNotEmpty() == true
    val hasReviewData = weeklyReview != null && weeklyReview.status != WeeklyReviewStatus.EMPTY_NO_DATA
    val hasAnyContent = hasLoad ||
        hasRuns ||
        hasRecords ||
        hasActivityPoints ||
        hasReviewData ||
        state.readinessHistory.isNotEmpty()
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
                    .testTag("trends-loading"),
                color = colors.accent,
                strokeWidth = 2.dp,
            )

            errorMessage != null && profile == null -> McErrorState(
                message = errorMessage,
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = 20.dp)
                    .testTag("trends-error-card"),
                actionLabel = "Tentar de novo",
                onAction = onRetry,
                actionModifier = Modifier.testTag("trends-error-retry"),
            )

            profile == null -> McEmptyState(
                icon = Icons.AutoMirrored.Outlined.ShowChart,
                title = "Perfil não configurado",
                description = "Complete o onboarding para calcular carga e tendências.",
                modifier = Modifier.align(Alignment.Center),
            )

            !hasAnyContent -> EmptyTrendsState(
                errorMessage = errorMessage,
                onRetry = onRetry,
                onCheckInClick = onCheckInClick,
                onImportClick = onImportClick,
            )

            else -> LoadDetails(
                snapshot = snapshot,
                hasLoad = hasLoad,
                readinessHistory = state.readinessHistory,
                activityTrends = state.activityTrends,
                intensity = state.intensity,
                planCompletion = state.planCompletion,
                weeklyReview = weeklyReview,
                currentWeekPlan = state.currentWeekPlan,
                period = state.period,
                errorMessage = errorMessage,
                onPeriodSelected = onPeriodSelected,
                lthr = profile.lactateThresholdHeartRate,
                onComparePeriodsClick = onComparePeriodsClick,
                onRetry = onRetry,
            )
        }
    }
}

@Composable
private fun EmptyTrendsState(
    errorMessage: String?,
    onRetry: () -> Unit,
    onCheckInClick: () -> Unit,
    onImportClick: () -> Unit,
) {
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .heightIn(min = maxHeight),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        ) {
            if (errorMessage != null) {
                McErrorState(
                    message = errorMessage,
                    modifier = Modifier.testTag("trends-error-card"),
                    actionLabel = "Tentar de novo",
                    onAction = onRetry,
                    actionModifier = Modifier.testTag("trends-error-retry"),
                )
            }
            McEmptyState(
                icon = Icons.AutoMirrored.Outlined.ShowChart,
                title = "Ainda não há corridas para mostrar",
                description = "Importe uma corrida ou faça o check-in de hoje. " +
                    "Seu volume, hábito e carga aparecem com o tempo.",
            )
            FirstRunTipCard(
                tipId = "trends-empty",
                title = "A evolução aparece com o tempo",
                body = "Importe uma corrida ou faça o check-in de hoje. Com o tempo, " +
                    "volume, hábito e carga ficam mais claros.",
                actionLabel = "Importar corrida",
                onAction = onImportClick,
            )
            McSecondaryButton(
                text = "Fazer check-in",
                onClick = onCheckInClick,
                modifier = Modifier.testTag("trends-empty-checkin"),
            )
        }
    }
}

@Composable
private fun LoadDetails(
    snapshot: LoadSnapshot?,
    hasLoad: Boolean,
    readinessHistory: List<ReadinessHistoryDay>,
    activityTrends: ActivityTrends?,
    intensity: IntensityDistribution?,
    planCompletion: PlanCompletion?,
    weeklyReview: WeeklyReview?,
    currentWeekPlan: WeeklyPlan?,
    period: TrendsPeriod,
    errorMessage: String?,
    onPeriodSelected: (TrendsPeriod) -> Unit,
    lthr: Int?,
    onComparePeriodsClick: () -> Unit,
    onRetry: () -> Unit,
) {
    val colors = McTheme.colors
    val bottomBarClearance = LocalBottomBarClearance.current
    var loadHelpOpen by remember { mutableStateOf(false) }
    val hasRuns = activityTrends?.consistency?.runs?.let { it > 0 } == true
    val hasRecords = activityTrends?.records?.hasData == true
    val hasActivityPoints = activityTrends?.paceHeartRate?.isNotEmpty() == true
    val showActivityBlock = activityTrends != null &&
        (hasLoad || hasRuns || hasRecords || hasActivityPoints)
    val showReview = weeklyReview != null &&
        (hasLoad || weeklyReview.status != WeeklyReviewStatus.EMPTY_NO_DATA)
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .testTag("trends-list"),
        contentPadding = PaddingValues(
            start = 20.dp,
            end = 20.dp,
            top = 20.dp,
            bottom = 28.dp + bottomBarClearance,
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        if (errorMessage != null) {
            item {
                McErrorState(
                    message = errorMessage,
                    modifier = Modifier.testTag("trends-error-card"),
                    actionLabel = "Tentar de novo",
                    onAction = onRetry,
                    actionModifier = Modifier.testTag("trends-error-retry"),
                )
            }
        }
        item {
            Column {
                Text(text = "TENDÊNCIAS", style = McTextStyles.overline, color = colors.textTertiary)
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Sua evolução",
                    style = MaterialTheme.typography.headlineLarge,
                    color = colors.textPrimary,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Como seu treino evoluiu ao longo das semanas. " +
                        "É tendência, não prescrição.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary,
                )
            }
        }
        item {
            ComparePeriodsEntryCard(onClick = onComparePeriodsClick)
        }
        item { McSectionHeader(title = "Carga de treino") }
        if (hasLoad && snapshot != null) {
            item {
                LoadSummaryCard(snapshot = snapshot, onHelpClick = { loadHelpOpen = true })
            }
            item { AcwrFlagCard(snapshot = snapshot) }
            item { PmcCard(snapshot = snapshot) }
        } else {
            item { LoadEmptyCard() }
        }
        if (showReview && weeklyReview != null) {
            item { McSectionHeader(title = "Revisão da semana") }
            item { WeeklyReviewCard(review = weeklyReview, currentWeekPlan = currentWeekPlan) }
        }
        if (showActivityBlock && activityTrends != null) {
            item { McSectionHeader(title = "Atividades") }
            item { PeriodFilter(period = period, onSelect = onPeriodSelected) }
            item { McSectionHeader(title = "Volume · ${activityTrends.weeks.size} semanas") }
            item { WeeklyVolumeCard(activityTrends.weeks) }
            if (planCompletion != null && planCompletion.planned > 0) {
                item { McSectionHeader(title = "Conclusão · ${planCompletion.windowWeeks} semanas") }
                item { PlanCompletionCard(planCompletion) }
            }
            item { McSectionHeader(title = "Hábito · Dias ativos") }
            item { ConsistencyCard(activityTrends) }
            if (activityTrends.records.hasData) {
                item { McSectionHeader(title = "Suas melhores marcas · até hoje") }
                item { PersonalRecordsCard(activityTrends.records) }
            }
            if (activityTrends.paceHeartRate.isNotEmpty()) {
                item { McSectionHeader(title = "Economia · Ritmo vs FC") }
                item { PaceHeartRateCard(activityTrends.paceHeartRate) }
            }
            item { McSectionHeader(title = "Equilíbrio · Fácil vs Forte") }
            item { IntensityCard(distribution = intensity, lthr = lthr) }
        }
        if (readinessHistory.isNotEmpty()) {
            item { McSectionHeader(title = "Prontidão · 14 dias") }
            item { ReadinessHistoryCard(readinessHistory) }
        }
    }
    if (loadHelpOpen) {
        LoadHelpSheet(onDismiss = { loadHelpOpen = false })
    }
}
