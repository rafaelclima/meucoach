package com.meucoach.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.DirectionsRun
import androidx.compose.material.icons.automirrored.outlined.ShowChart
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.MonitorHeart
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.meucoach.core.designsystem.theme.McTheme

/**
 * Interactive mock of the real bottom bar for the first-run tab map scene.
 *
 * Mirrors [McBottomBar] floating glass pill and selection treatment so what
 * the user learns here is exactly what they will touch later; selecting an
 * item only changes the local highlight, never navigates.
 */
@Composable
fun TourTabMap(
    items: List<McBottomBarItem>,
    selectedRoute: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = McTheme.colors
    val pillShape = remember { RoundedCornerShape(percent = 50) }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        McLiquidGlassSurface(
            hazeState = null,
            shape = pillShape,
            modifier = Modifier
                .widthIn(max = 480.dp)
                .fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 72.dp)
                    .testTag("tour-tab-map")
                    .selectableGroup(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                items.forEachIndexed { index, item ->
                    val selected = item.route == selectedRoute
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 72.dp)
                            .testTag("tour-tab-${item.route}")
                            .semantics {
                                contentDescription = "${item.label}, aba ${index + 1} de ${items.size}"
                            }
                            .selectable(
                                selected = selected,
                                onClick = { onSelect(item.route) },
                                role = Role.Tab,
                            )
                            .padding(horizontal = 2.dp)
                            .padding(top = 8.dp, bottom = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .width(48.dp)
                                .heightIn(min = 30.dp)
                                .background(
                                    color = if (selected) colors.accent else Color.Transparent,
                                    shape = RoundedCornerShape(15.dp),
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = item.icon,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp),
                                tint = if (selected) colors.onAccent else colors.textSecondary,
                            )
                        }
                        Text(
                            text = item.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (selected) colors.textPrimary else colors.textSecondary,
                            maxLines = 2,
                            textAlign = TextAlign.Center,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun TourTabMapDarkPreview() {
    McTheme(darkTheme = true) {
        TourTabMap(
            items = previewItems(),
            selectedRoute = "today",
            onSelect = {},
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun TourTabMapLightPreview() {
    McTheme(darkTheme = false) {
        TourTabMap(
            items = previewItems(),
            selectedRoute = "today",
            onSelect = {},
        )
    }
}

private fun previewItems() = listOf(
    McBottomBarItem("today", "Hoje", Icons.Outlined.WbSunny),
    McBottomBarItem("activities", "Corridas", Icons.AutoMirrored.Outlined.DirectionsRun),
    McBottomBarItem("coach", "Coach", Icons.Outlined.AutoAwesome),
    McBottomBarItem("trends", "Tendências", Icons.AutoMirrored.Outlined.ShowChart),
    McBottomBarItem("health", "Saúde", Icons.Outlined.MonitorHeart),
)
