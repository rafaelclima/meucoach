package com.meucoach.app.ui.activities

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.meucoach.core.designsystem.component.McPrimaryButton
import com.meucoach.core.designsystem.component.McSecondaryButton
import com.meucoach.core.designsystem.component.McTextButton
import com.meucoach.core.designsystem.theme.McShapes
import com.meucoach.core.designsystem.theme.McTheme
import java.util.Locale

/**
 * Compact history filter: one search line plus a "Filtros" button that opens a
 * scrollable sheet with the three facet groups. Keeping the facets in a sheet
 * preserves the monthly grouping and the fold even at 200% font scale.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ActivityHistoryFilterBar(
    filter: ActivityHistoryFilter,
    onFilterChange: (ActivityHistoryFilter) -> Unit,
    onClearFilters: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = McTheme.colors
    val focusManager = LocalFocusManager.current
    var showSheet by rememberSaveable { mutableStateOf(false) }
    Column(modifier = modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = filter.query,
            onValueChange = { query -> onFilterChange(filter.copy(query = query)) },
            modifier = Modifier
                .fillMaxWidth()
                .testTag("activities-search"),
            placeholder = { Text(text = SEARCH_PLACEHOLDER) },
            singleLine = true,
            shape = McShapes.small,
            textStyle = MaterialTheme.typography.bodyMedium,
            leadingIcon = {
                Icon(
                    imageVector = Icons.Outlined.Search,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                    tint = colors.textSecondary,
                )
            },
            trailingIcon = if (filter.query.isNotEmpty()) {
                {
                    IconButton(
                        onClick = { onFilterChange(filter.copy(query = "")) },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("activities-search-clear"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = SEARCH_CLEAR_DESCRIPTION,
                            modifier = Modifier.size(20.dp),
                            tint = colors.textSecondary,
                        )
                    }
                }
            } else {
                null
            },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = colors.textPrimary,
                unfocusedTextColor = colors.textPrimary,
                focusedPlaceholderColor = colors.textTertiary,
                unfocusedPlaceholderColor = colors.textTertiary,
                focusedContainerColor = colors.surfaceInset,
                unfocusedContainerColor = colors.surfaceInset,
                focusedBorderColor = colors.accent,
                unfocusedBorderColor = colors.borderStrong,
                cursorColor = colors.accent,
            ),
        )
        FlowRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            McSecondaryButton(
                text = filterButtonLabel(filter.activeFacetCount),
                onClick = { showSheet = true },
                leadingIcon = Icons.Outlined.FilterList,
                minHeight = 48.dp,
                horizontalPadding = 16.dp,
                modifier = Modifier.testTag("activities-filter-open"),
            )
            if (filter.isActive) {
                McTextButton(
                    text = CLEAR_FILTERS_LABEL,
                    onClick = onClearFilters,
                    trailingArrow = false,
                    contentColor = colors.textSecondary,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("activities-clear-filters"),
                )
            }
        }
    }
    if (showSheet) {
        ActivityHistoryFilterSheet(
            filter = filter,
            onApply = { selected ->
                showSheet = false
                onFilterChange(selected)
            },
            onDismiss = { showSheet = false },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun ActivityHistoryFilterSheet(
    filter: ActivityHistoryFilter,
    onApply: (ActivityHistoryFilter) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = McTheme.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var modality by remember { mutableStateOf(filter.modality) }
    var period by remember { mutableStateOf(filter.period) }
    var source by remember { mutableStateOf(filter.source) }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surfaceElevated,
        modifier = Modifier.testTag("activities-filter-sheet"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(start = 20.dp, end = 20.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                text = FILTER_SHEET_TITLE,
                style = MaterialTheme.typography.headlineSmall,
                color = colors.textPrimary,
                modifier = Modifier
                    .semantics { heading() }
                    .testTag("activities-filter-title"),
            )
            FilterGroup(
                title = MODALITY_GROUP_TITLE,
                options = ActivityModalityFilter.entries,
                selected = modality,
                optionLabel = { it.label },
                tagPrefix = "activities-filter-modality",
                groupTag = "activities-filter-group-modality",
                onSelect = { modality = it },
            )
            FilterGroup(
                title = PERIOD_GROUP_TITLE,
                options = ActivityPeriodFilter.entries,
                selected = period,
                optionLabel = { it.label },
                tagPrefix = "activities-filter-period",
                groupTag = "activities-filter-group-period",
                onSelect = { period = it },
            )
            FilterGroup(
                title = SOURCE_GROUP_TITLE,
                options = ActivitySourceFilter.entries,
                selected = source,
                optionLabel = { it.label },
                tagPrefix = "activities-filter-source",
                groupTag = "activities-filter-group-source",
                onSelect = { source = it },
            )
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                McTextButton(
                    text = RESET_FILTERS_LABEL,
                    onClick = {
                        modality = ActivityModalityFilter.ALL
                        period = ActivityPeriodFilter.ALL
                        source = ActivitySourceFilter.ALL
                    },
                    trailingArrow = false,
                    contentColor = colors.textSecondary,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("activities-filter-reset"),
                )
                McPrimaryButton(
                    text = APPLY_FILTERS_LABEL,
                    onClick = {
                        onApply(
                            filter.copy(
                                modality = modality,
                                period = period,
                                source = source,
                            ),
                        )
                    },
                    minHeight = 48.dp,
                    modifier = Modifier.testTag("activities-filter-apply"),
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun <T : Enum<T>> FilterGroup(
    title: String,
    options: List<T>,
    selected: T,
    optionLabel: (T) -> String,
    tagPrefix: String,
    groupTag: String,
    onSelect: (T) -> Unit,
) {
    val colors = McTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = colors.textPrimary,
            modifier = Modifier.semantics { heading() },
        )
        FlowRow(
            modifier = Modifier
                .fillMaxWidth()
                .selectableGroup()
                .testTag(groupTag),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            options.forEach { option ->
                FilterOptionChip(
                    label = optionLabel(option),
                    selected = option == selected,
                    onClick = { onSelect(option) },
                    modifier = Modifier.testTag("$tagPrefix-${option.name.lowercase(Locale.ROOT)}"),
                )
            }
        }
    }
}

@Composable
private fun FilterOptionChip(label: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = McTheme.colors
    val shape = McShapes.small
    Surface(
        shape = shape,
        color = if (selected) colors.accentSoft else colors.surfaceInset,
        contentColor = if (selected) colors.textPrimary else colors.textSecondary,
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) colors.accent else colors.borderSubtle,
        ),
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(shape)
            .selectable(
                selected = selected,
                onClick = onClick,
                role = Role.RadioButton,
            ),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (selected) {
                Icon(
                    imageVector = Icons.Outlined.Check,
                    contentDescription = null,
                    tint = colors.textPrimary,
                    modifier = Modifier.size(16.dp),
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = LocalContentColor.current,
            )
        }
    }
}

private fun filterButtonLabel(activeFacetCount: Int): String =
    if (activeFacetCount > 0) "$FILTER_BUTTON_PREFIX ($activeFacetCount)" else FILTER_BUTTON_PREFIX

private const val SEARCH_PLACEHOLDER = "Buscar corrida"
private const val SEARCH_CLEAR_DESCRIPTION = "Limpar busca"
private const val FILTER_BUTTON_PREFIX = "Filtros"
private const val CLEAR_FILTERS_LABEL = "Limpar filtros"
private const val FILTER_SHEET_TITLE = "Filtrar corridas"
private const val MODALITY_GROUP_TITLE = "Modalidade"
private const val PERIOD_GROUP_TITLE = "Período"
private const val SOURCE_GROUP_TITLE = "Origem"
private const val RESET_FILTERS_LABEL = "Limpar"
private const val APPLY_FILTERS_LABEL = "Aplicar"
