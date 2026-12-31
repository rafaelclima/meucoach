package com.meucoach.app.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.meucoach.core.designsystem.theme.McShapes
import com.meucoach.core.designsystem.theme.McTextStyles
import com.meucoach.core.designsystem.theme.McTheme
import com.meucoach.core.model.ActivityModality
import com.meucoach.core.model.ModalitySource

/** pt-BR label for where a workout happened (ADR 0085). */
fun ActivityModality.label(): String = when (this) {
    ActivityModality.OUTDOOR -> "Rua"
    ActivityModality.TREADMILL -> "Esteira"
    ActivityModality.UNKNOWN -> "Não sei"
}

/** What declaring this modality changes (ADR 0085 §2.7: say where it matters). */
fun ActivityModality.consequenceLabel(): String = when (this) {
    ActivityModality.OUTDOOR ->
        "O ritmo da rua calibra e disputa os recordes de rua."

    ActivityModality.TREADMILL ->
        "O ritmo da esteira não calibra o ritmo da rua nem disputa os recordes de rua. " +
            "Volume e carga contam igual."

    ActivityModality.UNKNOWN ->
        "Sem declarar, este treino não calibra ritmo nem entra nos recordes de ritmo."
}

/** Who stated the modality, in user-facing words. */
fun modalityProvenanceLabel(modality: ActivityModality, source: ModalitySource?): String = when {
    modality == ActivityModality.UNKNOWN -> "Não informado — toque para dizer onde foi."
    source == ModalitySource.USER -> "Corrigido por você."
    source == ModalitySource.PARSER -> "Informado pelo arquivo do relógio."
    else -> "Não informado — toque para dizer onde foi."
}

/**
 * Three-way Rua/Esteira/Não sei selector (ADR 0085). Selected is carried by
 * fill, a check icon and semantics — never by color alone; targets are 48 dp.
 */
@Composable
fun ModalitySelector(
    selected: ActivityModality,
    onSelect: (ActivityModality) -> Unit,
    modifier: Modifier = Modifier,
    tagPrefix: String = "modality",
) {
    val colors = McTheme.colors
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        ActivityModality.entries.forEach { option ->
            val isSelected = option == selected
            Box(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("$tagPrefix-${option.name.lowercase()}")
                    .clip(McShapes.small)
                    .background(if (isSelected) colors.accent else colors.surfaceInset)
                    .border(
                        width = if (isSelected) 0.dp else 1.dp,
                        color = colors.borderSubtle,
                        shape = McShapes.small,
                    )
                    .clickable { onSelect(option) }
                    .semantics(mergeDescendants = true) {
                        role = Role.RadioButton
                        this.selected = isSelected
                    },
                contentAlignment = Alignment.Center,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.padding(horizontal = 8.dp),
                ) {
                    if (isSelected) {
                        Icon(
                            imageVector = Icons.Filled.Check,
                            contentDescription = null,
                            tint = colors.onAccent,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    Text(
                        text = option.label(),
                        style = McTextStyles.caption,
                        color = if (isSelected) colors.onAccent else colors.textSecondary,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}
