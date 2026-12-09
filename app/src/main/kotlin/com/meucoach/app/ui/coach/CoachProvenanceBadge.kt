package com.meucoach.app.ui.coach

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.meucoach.app.coach.CoachModelCatalog
import com.meucoach.core.designsystem.component.McPill
import com.meucoach.core.designsystem.theme.McTheme
import com.meucoach.core.domain.coach.CoachProvenance

/**
 * L5 provenance label (ADR 0084 D13/D15). It only appears on validated turns:
 * `local` means the response was generated on the device, `proxy` means it
 * came from the Coach proxy. Legacy turns without provenance stay unlabeled.
 */
@Composable
internal fun CoachProvenanceBadge(provenance: CoachProvenance?, modifier: Modifier = Modifier) {
    if (provenance == null) return
    val colors = McTheme.colors
    val modelName = provenance.model?.let(CoachModelCatalog::byId)?.displayName
    val label = when {
        provenance.isLocal && modelName != null -> "No aparelho · $modelName"
        provenance.isLocal -> "No aparelho"
        else -> "Na nuvem"
    }
    McPill(
        text = label,
        containerColor = if (provenance.isLocal) colors.accentSoft else colors.surface,
        contentColor = if (provenance.isLocal) colors.accentText else colors.textSecondary,
        modifier = modifier
            .padding(top = 4.dp)
            .testTag("coach-provenance"),
    )
}
