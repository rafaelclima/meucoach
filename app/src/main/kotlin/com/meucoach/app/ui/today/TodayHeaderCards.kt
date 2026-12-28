package com.meucoach.app.ui.today

// Cabeçalho e avisos da tela Hoje (saudação/avatar, sincronização, dados
// incompletos e última atividade), extraídos do TodayScreen.kt (W9-2).
// Mesmo pacote e mesma API interna; nenhuma mudança de comportamento.

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.DirectionsRun
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.meucoach.app.application.RecentActivityUi
import com.meucoach.app.ui.common.ProfileAvatar
import com.meucoach.core.designsystem.component.McCard
import com.meucoach.core.designsystem.component.McCardVariant
import com.meucoach.core.designsystem.component.McPill
import com.meucoach.core.designsystem.theme.McTextStyles
import com.meucoach.core.designsystem.theme.McTheme

@Composable
internal fun Greeting(state: TodayUiState, onProfileClick: () -> Unit) {
    val colors = McTheme.colors
    val largeText = LocalDensity.current.fontScale >= 1.5f
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = if (state.header.athleteName.isBlank()) {
                    state.header.greeting
                } else {
                    "${state.header.greeting}, ${state.header.athleteName}"
                },
                style = MaterialTheme.typography.headlineLarge,
                color = colors.textPrimary,
                modifier = Modifier.semantics { heading() },
            )
            Spacer(modifier = Modifier.height(4.dp))
            // At 200% the date/city pair gets its own line so the separator never
            // dangles at the end of a wrapped line.
            val subtitle = when {
                state.header.cityLabel.isBlank() -> state.header.dateLine
                largeText -> "${state.header.dateLine}\n${state.header.cityLabel}"
                else -> "${state.header.dateLine} · ${state.header.cityLabel}"
            }
            Text(
                text = subtitle,
                style = McTextStyles.caption,
                color = colors.textSecondary,
            )
            state.habitualTrainingTimeLabel?.takeIf { it.isNotBlank() }?.let { label ->
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Seu horário habitual: $label",
                    style = McTextStyles.caption,
                    color = colors.textSecondary,
                    modifier = Modifier.testTag("today-habitual-time"),
                )
            }
        }
        // Toque de 48dp com miolo visual de 44dp: o ProfileAvatar desenha o
        // círculo; o botão mescla a inicial/foto num único "Abrir perfil".
        Box(
            modifier = Modifier
                .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                .clip(CircleShape)
                .clickable(
                    onClick = onProfileClick,
                    role = Role.Button,
                )
                .semantics(mergeDescendants = true) { contentDescription = "Abrir perfil" },
            contentAlignment = Alignment.Center,
        ) {
            ProfileAvatar(
                name = state.header.athleteName,
                avatarPath = state.header.avatarPath,
                size = 44.dp,
                contentDescription = null,
            )
        }
    }
}

@Composable
internal fun DataIncompleteNotice() {
    val colors = McTheme.colors
    Text(
        text = "Dados incompletos agora — seu plano pode ser provisório.",
        style = McTextStyles.caption,
        color = colors.warning,
        modifier = Modifier
            .testTag("today-data-incomplete")
            .semantics { liveRegion = LiveRegionMode.Polite },
    )
}

@Composable
internal fun SyncingDataNotice() {
    val colors = McTheme.colors
    McCard(
        variant = McCardVariant.INSET,
        modifier = Modifier
            .testTag("today-syncing-data")
            .semantics { liveRegion = LiveRegionMode.Polite },
    ) {
        Text(
            text = "Sincronizando seus dados…",
            style = MaterialTheme.typography.titleSmall,
            color = colors.textPrimary,
        )
        Spacer(modifier = Modifier.size(3.dp))
        Text(
            text = "O plano da semana sai assim que a sincronização terminar.",
            style = MaterialTheme.typography.bodySmall,
            color = colors.textSecondary,
        )
    }
}

@Composable
internal fun RecentActivityCard(activity: RecentActivityUi, onClick: () -> Unit) {
    val colors = McTheme.colors
    McCard(onClick = onClick) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(colors.surfaceInset),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.DirectionsRun,
                    contentDescription = null,
                    modifier = Modifier.size(22.dp),
                    // UX-HOJE-13: ícone decorativo usa textSecondary; lima é ação/seleção/progresso.
                    tint = colors.textSecondary,
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(text = "ÚLTIMA CORRIDA", style = McTextStyles.overline, color = colors.textTertiary)
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = activity.title,
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.textPrimary,
                )
                Text(
                    text = activity.subtitle,
                    style = McTextStyles.caption,
                    color = colors.textSecondary,
                )
            }
            Icon(
                imageVector = Icons.Outlined.ChevronRight,
                contentDescription = null,
                tint = colors.textTertiary,
            )
        }
        Spacer(modifier = Modifier.height(14.dp))
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = activity.distance,
                style = McTextStyles.metricSmall,
                color = colors.textPrimary,
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = activity.duration,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary,
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = activity.pace,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary,
            )
            Spacer(modifier = Modifier.weight(1f))
            activity.zone.takeUnless { it.isBlank() || it == "—" }?.let { zone ->
                McPill(
                    text = zone,
                    containerColor = colors.zone5.copy(alpha = 0.10f),
                    contentColor = colors.zone5,
                )
            }
        }
    }
}
