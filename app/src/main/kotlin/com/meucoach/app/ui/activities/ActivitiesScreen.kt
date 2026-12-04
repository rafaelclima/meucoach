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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.DirectionsRun
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.meucoach.app.ui.firstrun.FirstRunTipCard
import com.meucoach.core.designsystem.component.McEmptyState
import com.meucoach.core.designsystem.component.McPrimaryButton
import com.meucoach.core.designsystem.theme.McTheme
import java.time.ZoneId

@Composable
fun ActivitiesScreen(
    onActivityClick: (String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ActivitiesViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments(),
        onResult = viewModel::import,
    )

    ActivitiesContent(
        state = state,
        onImportClick = { launcher.launch(IMPORT_MIME_TYPES) },
        onMessageShown = viewModel::consumeMessage,
        onActivityClick = onActivityClick,
        modifier = modifier,
    )
}

@Composable
internal fun ActivitiesContent(
    state: ActivitiesUiState,
    onImportClick: () -> Unit,
    onMessageShown: () -> Unit,
    onActivityClick: (String) -> Unit,
    zoneId: ZoneId = ZoneId.systemDefault(),
    modifier: Modifier = Modifier,
) {
    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(state.message) {
        val message = state.message ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        onMessageShown()
    }

    val sections = remember(state.activities, zoneId) {
        activityMonthSections(state.activities, zoneId)
    }
    val latestMonth = sections.firstOrNull()?.month?.toString()
    var expandedMonths by rememberSaveable { mutableStateOf(emptySet<String>()) }
    var fullyExpandedMonths by rememberSaveable { mutableStateOf(emptySet<String>()) }
    var lastAutoExpandedMonth by rememberSaveable { mutableStateOf<String?>(null) }
    var importsExpanded by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(latestMonth) {
        if (latestMonth != null && latestMonth != lastAutoExpandedMonth) {
            expandedMonths = expandedMonths + latestMonth
            lastAutoExpandedMonth = latestMonth
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .testTag("activities-list"),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 28.dp),
        ) {
            item { ActivitiesHeader(state = state, onImportClick = onImportClick) }
            when {
                state.isLoading -> item { LoadingRow() }

                state.activities.isEmpty() -> item { EmptyActivities(onImportClick = onImportClick) }

                else -> {
                    item {
                        FirstRunTipCard(
                            tipId = "first-import",
                            title = "Corrida importada",
                            body = "Toque em uma corrida para ver zonas, trechos por km, o porquê do esforço " +
                                "e o story para compartilhar.",
                            modifier = Modifier.padding(bottom = 4.dp),
                        )
                    }
                    sections.forEachIndexed { sectionIndex, section ->
                        val monthKey = section.month.toString()
                        val expanded = monthKey in expandedMonths
                        item(key = "month-$monthKey") {
                            MonthHeader(
                                section = section,
                                expanded = expanded,
                                onToggle = {
                                    expandedMonths = if (expanded) {
                                        expandedMonths - monthKey
                                    } else {
                                        expandedMonths + monthKey
                                    }
                                },
                                modifier = Modifier.padding(top = if (sectionIndex == 0) 8.dp else 16.dp),
                            )
                        }
                        if (expanded) {
                            val fullyExpanded = monthKey in fullyExpandedMonths
                            val visible = if (fullyExpanded || section.activities.size <= MONTH_PREVIEW_LIMIT) {
                                section.activities
                            } else {
                                section.activities.take(MONTH_PREVIEW_LIMIT)
                            }
                            val remaining = section.activities.size - visible.size
                            itemsIndexed(
                                items = visible,
                                key = { _, activity -> activity.id },
                            ) { index, activity ->
                                ActivityHistoryRow(
                                    activity = activity,
                                    zoneId = zoneId,
                                    showDivider = index < visible.lastIndex || remaining > 0,
                                    onClick = { onActivityClick(activity.id) },
                                )
                            }
                            if (remaining > 0) {
                                item(key = "month-more-$monthKey") {
                                    MonthMoreAction(
                                        month = section.month,
                                        remaining = remaining,
                                        onClick = { fullyExpandedMonths = fullyExpandedMonths + monthKey },
                                    )
                                }
                            }
                        }
                    }
                }
            }
            if (state.recentImports.isNotEmpty()) {
                item(key = "imports") {
                    ImportsSection(
                        jobs = state.recentImports,
                        expanded = importsExpanded,
                        onToggle = { importsExpanded = !importsExpanded },
                        modifier = Modifier.padding(top = 24.dp),
                    )
                }
            }
        }
        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(16.dp),
        )
    }
}

@Composable
private fun ActivitiesHeader(state: ActivitiesUiState, onImportClick: () -> Unit) {
    val colors = McTheme.colors
    Column {
        Text(
            text = "Corridas",
            style = MaterialTheme.typography.headlineLarge,
            color = colors.textPrimary,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "Importe arquivos FIT, TCX ou GPX. Tudo é lido no aparelho, sem enviar dados para a nuvem.",
            style = MaterialTheme.typography.bodyMedium,
            color = colors.textSecondary,
        )
        Spacer(modifier = Modifier.height(16.dp))
        McPrimaryButton(
            text = if (state.isImporting) "Preparando arquivos..." else "Importar arquivo",
            onClick = onImportClick,
            enabled = !state.isImporting,
            leadingIcon = Icons.Outlined.Add,
        )
        Spacer(modifier = Modifier.height(20.dp))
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
            modifier = Modifier.size(24.dp),
            color = McTheme.colors.accent,
            strokeWidth = 2.dp,
        )
    }
}

@Composable
private fun EmptyActivities(onImportClick: () -> Unit) {
    Column {
        McEmptyState(
            icon = Icons.AutoMirrored.Outlined.DirectionsRun,
            title = "Nenhuma corrida importada",
            description = "Selecione um ou mais arquivos para começar. Você também pode compartilhar " +
                "um arquivo FIT, TCX ou GPX direto para o MeuCoach.",
        )
        FirstRunTipCard(
            tipId = "activities-empty",
            title = "Comece pela primeira corrida",
            body = "Compartilhe um FIT, TCX ou GPX com o app. Tudo é lido no aparelho, sem enviar " +
                "seus dados para a nuvem.",
            actionLabel = "Importar arquivo",
            onAction = onImportClick,
        )
    }
}

private const val MONTH_PREVIEW_LIMIT = 10
private val IMPORT_MIME_TYPES = arrayOf("*/*")
