package com.meucoach.app.ui.coach

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.meucoach.app.coach.CoachModelCatalog
import com.meucoach.core.designsystem.theme.McTheme
import com.meucoach.core.domain.coach.CoachProvenance

/**
 * L5 provenance footer (ADR 0084 D13/D15). It only appears on validated turns:
 * `local` means the response was generated on the device, `proxy` means it
 * came from the Coach proxy. Legacy turns without provenance stay unlabeled.
 *
 * The label is deliberately quiet: the header carries the default route and
 * lime is reserved for an action, never for transport metadata.
 */
@Composable
internal fun CoachProvenanceBadge(provenance: CoachProvenance?, modifier: Modifier = Modifier) {
    if (provenance == null) return
    val label = when {
        provenance.isLocal -> provenance.model?.let(CoachModelCatalog::byId)?.displayName
            ?.let { "No aparelho · $it" }
            ?: "No aparelho"

        else -> CoachExternalModelLabels.displayName(provenance.model)
            ?.let { "Na nuvem · $it" }
            ?: "Na nuvem"
    }
    Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = McTheme.colors.textTertiary,
        modifier = modifier
            .padding(top = 2.dp)
            .testTag("coach-provenance"),
    )
}
