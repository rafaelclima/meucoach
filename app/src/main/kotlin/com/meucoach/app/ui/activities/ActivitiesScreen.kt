package com.meucoach.app.ui.activities

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.DirectionsRun
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.meucoach.app.R
import com.meucoach.app.firstrun.FirstRunTipIds
import com.meucoach.app.ui.firstrun.FirstRunTipCard
import com.meucoach.core.designsystem.component.LocalBottomBarClearance
import com.meucoach.core.designsystem.component.McEmptyState
import com.meucoach.core.designsystem.component.McPrimaryButton
import com.meucoach.core.designsystem.theme.McTheme

@Composable
fun ActivitiesScreen(
    onActivityClick: (String) -> Unit,
    modifier: Modifier = Modifier,
    onOpenData: () -> Unit = {},
    onComparePeriods: () -> Unit = {},
    viewModel: ActivitiesViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments(),
        onResult = viewModel::import,
    )
    val onImportClick = remember(launcher) { { launcher.launch(IMPORT_MIME_TYPES) } }

    ActivitiesContent(
        state = state,
        onImportClick = onImportClick,
        onMessageShown = viewModel::consumeMessage,
        onActivityClick = onActivityClick,
        onDismissImport = viewModel::dismissImportJob,
        onOpenData = onOpenData,
        onComparePeriods = onComparePeriods,
        onRetryLoad = viewModel::retryLoad,
        onFilterChange = viewModel::setFilter,
        onClearFilters = viewModel::clearFilters,
        modifier = modifier,
    )
}

@Composable
internal fun ActivitiesContent(
    state: ActivitiesUiState,
    onImportClick: () -> Unit,
    onMessageShown: () -> Unit,
    onActivityClick: (String) -> Unit,
    onDismissImport: (String) -> Unit = {},
    onOpenData: () -> Unit = {},
    onComparePeriods: () -> Unit = {},
    onRetryLoad: () -> Unit = {},
    onFilterChange: (ActivityHistoryFilter) -> Unit = {},
    onClearFilters: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()
    val snackbarHostState = remember { SnackbarHostState() }
    val bottomBarClearance = LocalBottomBarClearance.current
    val sections = remember(state.activities) {
        activityMonthSections(state.activities)
    }
    val latestSection = sections.firstOrNull()
    val latestMonth = latestSection?.month?.toString()
    var expandedMonths by rememberSaveable { mutableStateOf(emptySet<String>()) }
    var fullyExpandedMonths by rememberSaveable { mutableStateOf(emptySet<String>()) }
    var lastAutoExpandedMonth by rememberSaveable { mutableStateOf<String?>(null) }
    var previousFilter by remember { mutableStateOf(state.filter) }
    var importsExpanded by rememberSaveable { mutableStateOf(false) }
    val onToggleMonth: (String) -> Unit = remember {
        { monthKey ->
            expandedMonths = if (monthKey in expandedMonths) {
                expandedMonths - monthKey
            } else {
                expandedMonths + monthKey
            }
        }
    }
    val onShowMoreMonth: (String) -> Unit = remember {
        { monthKey -> fullyExpandedMonths = fullyExpandedMonths + monthKey }
    }
    val onToggleImports: () -> Unit = remember { { importsExpanded = !importsExpanded } }

    val importsAtTop = state.importsAtTop
    val showFilterBar = state.showFilterBar
    val showFirstImportTip = state.showFirstImportTipCard
    val contentItemCount = when {
        state.isLoading -> 1

        state.loadError != null -> 1

        state.activities.isEmpty() -> (if (showFilterBar) 1 else 0) + 1

        else -> (if (showFilterBar) 1 else 0) + (if (showFirstImportTip) 1 else 0) +
            sections.sumOf { section ->
                val monthKey = section.month.toString()
                monthItemCount(
                    section = section,
                    expanded = monthKey in expandedMonths,
                    fullyExpanded = monthKey in fullyExpandedMonths,
                )
            }
    }
    val importsIndex = when {
        state.recentImports.isEmpty() -> null
        importsAtTop -> IMPORTS_TOP_INDEX
        else -> 1 + contentItemCount
    }

    val currentImportsIndex by rememberUpdatedState(importsIndex)
    LaunchedEffect(state.message, importsIndex != null) {
        val message = state.message ?: return@LaunchedEffect
        // Material defaults a snackbar with an action to Indefinite; the
        // enqueue notice must clear on its own after the import proceeds.
        val result = if (importsIndex != null) {
            snackbarHostState.showSnackbar(
                message = message,
                actionLabel = FOLLOW_IMPORTS_ACTION,
                duration = SnackbarDuration.Long,
            )
        } else {
            snackbarHostState.showSnackbar(message, duration = SnackbarDuration.Short)
        }
        val targetIndex = currentImportsIndex
        if (result == SnackbarResult.ActionPerformed && targetIndex != null) {
            listState.animateScrollToItem(targetIndex)
        }
        onMessageShown()
    }

    LaunchedEffect(latestMonth, state.filter) {
        val filterChanged = state.filter != previousFilter
        previousFilter = state.filter
        val section = latestSection ?: return@LaunchedEffect
        val month = latestMonth ?: return@LaunchedEffect
        if (month != lastAutoExpandedMonth || filterChanged) {
            val expanded = buildSet {
                add(month)
                // A sparse current month would leave the screen almost empty;
                // open the previous month too so the first scroll shows history.
                if (section.activities.size < SPARSE_LATEST_MONTH_THRESHOLD) {
                    sections.getOrNull(1)?.let { add(it.month.toString()) }
                }
            }
            expandedMonths = expandedMonths + expanded
            lastAutoExpandedMonth = month
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .testTag("activities-list"),
            contentPadding = PaddingValues(
                start = 20.dp,
                end = 20.dp,
                top = 20.dp,
                bottom = 28.dp + bottomBarClearance,
            ),
        ) {
            item {
                ActivitiesHeader(
                    state = state,
                    showImportButton = !state.isLoading && state.loadError == null &&
                        state.totalActivityCount > 0,
                    onImportClick = onImportClick,
                )
            }
            if (importsAtTop) {
                item(key = "imports") {
                    ImportsSection(
                        jobs = state.recentImports,
                        expanded = importsExpanded,
                        onToggle = onToggleImports,
                        onActivityClick = onActivityClick,
                        onRetryImport = onImportClick,
                        onDismissImport = onDismissImport,
                        onOpenData = onOpenData,
                        modifier = Modifier
                            .padding(top = 16.dp)
                            .testTag("imports-top"),
                    )
                }
            }
            if (showFilterBar) {
                item(key = "filters", contentType = FILTER_BAR_CONTENT_TYPE) {
                    ActivityHistoryFilterBar(
                        filter = state.filter,
                        onFilterChange = onFilterChange,
                        onClearFilters = onClearFilters,
                        modifier = Modifier.padding(
                            top = if (importsAtTop) 12.dp else 0.dp,
                            bottom = 8.dp,
                        ),
                    )
                }
            }
            when {
                state.isLoading -> item { LoadingRow() }

                state.loadError != null -> item { LoadErrorState(state.loadError, onRetryLoad) }

                state.isFilterEmpty -> item(key = "filter-empty", contentType = FILTER_EMPTY_CONTENT_TYPE) {
                    FilterEmptyState(onClearFilters = onClearFilters)
                }

                state.activities.isEmpty() -> item { EmptyActivities(onImportClick = onImportClick) }

                else -> {
                    if (showFirstImportTip) {
                        item {
                            FirstRunTipCard(
                                tipId = FirstRunTipIds.FIRST_IMPORT,
                                title = stringResource(R.string.tour_tip_first_import_title),
                                body = stringResource(R.string.tour_tip_first_import_body),
                                modifier = Modifier.padding(bottom = 8.dp),
                            )
                        }
                    }
                    val linkedActivityIds = state.linkedActivityIds
                    sections.forEachIndexed { sectionIndex, section ->
                        val monthKey = section.month.toString()
                        val expanded = monthKey in expandedMonths
                        val fullyExpanded = monthKey in fullyExpandedMonths
                        item(key = "month-$monthKey", contentType = MONTH_HEADER_CONTENT_TYPE) {
                            MonthCardHeader(
                                section = section,
                                expanded = expanded,
                                onToggleMonth = onToggleMonth,
                                modifier = Modifier.padding(top = if (sectionIndex == 0) 8.dp else 12.dp),
                            )
                        }
                        if (expanded) {
                            val visible = section.visibleActivities(fullyExpanded)
                            val remaining = section.remainingCount(fullyExpanded)
                            items(
                                items = visible,
                                key = { activity -> activity.id },
                                contentType = { ACTIVITY_ROW_CONTENT_TYPE },
                            ) { activity ->
                                MonthActivityRowCard(
                                    activity = activity,
                                    linked = activity.id in linkedActivityIds,
                                    onActivityClick = onActivityClick,
                                )
                            }
                            if (remaining > 0) {
                                item(key = "month-more-$monthKey", contentType = MONTH_MORE_CONTENT_TYPE) {
                                    MonthMoreCard(
                                        month = section.month,
                                        remaining = remaining,
                                        onShowMore = onShowMoreMonth,
                                    )
                                }
                            }
                            item(key = "month-compare-$monthKey", contentType = MONTH_COMPARE_CONTENT_TYPE) {
                                MonthCompareCard(
                                    month = section.month,
                                    onComparePeriods = onComparePeriods,
                                )
                            }
                        }
                    }
                }
            }
            if (!importsAtTop && state.recentImports.isNotEmpty()) {
                item(key = "imports") {
                    ImportsSection(
                        jobs = state.recentImports,
                        expanded = importsExpanded,
                        onToggle = onToggleImports,
                        onActivityClick = onActivityClick,
                        onRetryImport = onImportClick,
                        onDismissImport = onDismissImport,
                        onOpenData = onOpenData,
                        modifier = Modifier
                            .padding(top = 20.dp)
                            .testTag("imports-footer"),
                    )
                }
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

@Composable
private fun ActivitiesHeader(state: ActivitiesUiState, showImportButton: Boolean, onImportClick: () -> Unit) {
    val colors = McTheme.colors
    Column {
        Text(
            text = "Corridas",
            style = MaterialTheme.typography.headlineLarge,
            color = colors.textPrimary,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "Importe a corrida exportada pelo seu relógio ou app (FIT, TCX ou GPX). " +
                "Tudo é lido no aparelho, sem enviar dados para a nuvem.",
            style = MaterialTheme.typography.bodyMedium,
            color = colors.textSecondary,
        )
        if (showImportButton) {
            Spacer(modifier = Modifier.height(16.dp))
            McPrimaryButton(
                text = if (state.isImporting) "Preparando arquivos..." else "Importar",
                onClick = onImportClick,
                enabled = !state.isImporting,
                leadingIcon = Icons.Outlined.Add,
                minHeight = 48.dp,
                modifier = Modifier.testTag("activities-import"),
            )
            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}

@Composable
private fun LoadingRow() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 32.dp),
        contentAlignment = Alignment.Center,
    ) {
        CircularProgressIndicator(
            modifier = Modifier
                .size(24.dp)
                .semantics { contentDescription = LOADING_DESCRIPTION }
                .testTag("activities-loading"),
            color = McTheme.colors.accent,
            strokeWidth = 2.dp,
        )
    }
}

@Composable
private fun EmptyActivities(onImportClick: () -> Unit) {
    McEmptyState(
        icon = Icons.AutoMirrored.Outlined.DirectionsRun,
        title = "Nenhuma corrida importada",
        description = "Selecione um ou mais arquivos FIT, TCX ou GPX do relógio ou app. " +
            "Você também pode compartilhar um arquivo direto para o MeuCoach.",
        actionLabel = "Importar arquivo",
        onAction = onImportClick,
    )
}

@Composable
private fun FilterEmptyState(onClearFilters: () -> Unit) {
    McEmptyState(
        icon = Icons.Outlined.Search,
        title = "Nenhuma corrida encontrada",
        description = "Ajuste a busca ou limpe os filtros para ver todas as corridas.",
        actionLabel = "Limpar filtros",
        onAction = onClearFilters,
        modifier = Modifier.testTag("activities-filter-empty"),
    )
}

@Composable
private fun LoadErrorState(message: String, onRetryLoad: () -> Unit) {
    McEmptyState(
        icon = Icons.Outlined.WarningAmber,
        title = "Não foi possível carregar",
        description = message,
        actionLabel = "Tentar novamente",
        onAction = onRetryLoad,
        modifier = Modifier.testTag("activities-error"),
    )
}

private fun monthItemCount(section: ActivityMonthSection, expanded: Boolean, fullyExpanded: Boolean): Int {
    if (!expanded) return 1
    val remaining = section.remainingCount(fullyExpanded)
    val moreItem = if (remaining > 0) 1 else 0
    return 1 + section.visibleActivities(fullyExpanded).size + moreItem + 1
}

private const val SPARSE_LATEST_MONTH_THRESHOLD = 3
private const val IMPORTS_TOP_INDEX = 1
private const val FOLLOW_IMPORTS_ACTION = "Acompanhar"
private const val LOADING_DESCRIPTION = "Carregando corridas"
private const val FILTER_BAR_CONTENT_TYPE = "filter-bar"
private const val FILTER_EMPTY_CONTENT_TYPE = "filter-empty"
private const val MONTH_HEADER_CONTENT_TYPE = "month-header"
private const val ACTIVITY_ROW_CONTENT_TYPE = "activity-row"
private const val MONTH_MORE_CONTENT_TYPE = "month-more"
private const val MONTH_COMPARE_CONTENT_TYPE = "month-compare"
private val IMPORT_MIME_TYPES = arrayOf("*/*")
