package com.meucoach.app.ui.trends

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.meucoach.core.designsystem.component.McDivider
import com.meucoach.core.designsystem.theme.McTextStyles
import com.meucoach.core.designsystem.theme.McTheme
import java.time.YearMonth

/** Month chooser for one comparison slot; all months stay visible and selectable. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MonthPickerSheet(
    targetLabel: String,
    selected: YearMonth,
    months: List<YearMonth>,
    onSelect: (YearMonth) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    disabledMonth: YearMonth? = null,
    disabledLabel: String = "",
    runsByMonth: Map<YearMonth, Int> = emptyMap(),
) {
    val colors = McTheme.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surface,
        modifier = modifier.testTag("compare-month-sheet"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 20.dp, bottom = 28.dp),
        ) {
            Text(
                text = "Escolher $targetLabel",
                style = MaterialTheme.typography.headlineSmall,
                color = colors.textPrimary,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Meses desde a sua primeira corrida até o mês atual.",
                style = McTextStyles.caption,
                color = colors.textSecondary,
            )
            Spacer(modifier = Modifier.height(10.dp))
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
                    .testTag("compare-month-list"),
            ) {
                items(months, key = { it.toString() }) { month ->
                    val isSelected = month == selected
                    val isDisabled = month == disabledMonth
                    val hasNoRuns = runsByMonth[month] == 0
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 56.dp)
                            .selectable(
                                selected = isSelected,
                                enabled = !isDisabled,
                                onClick = { onSelect(month) },
                                role = Role.RadioButton,
                            )
                            .testTag("compare-month-$month")
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = PeriodComparisonFormat.monthLabel(month),
                                style = MaterialTheme.typography.titleMedium,
                                color = when {
                                    isDisabled -> colors.textTertiary
                                    isSelected -> colors.accentText
                                    else -> colors.textPrimary
                                },
                            )
                            if (hasNoRuns) {
                                Text(
                                    text = "sem corridas registradas",
                                    style = McTextStyles.caption,
                                    color = colors.textSecondary,
                                )
                            }
                        }
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Outlined.Check,
                                contentDescription = "Selecionado",
                                tint = colors.accent,
                            )
                        } else if (isDisabled) {
                            Text(
                                text = disabledLabel,
                                style = McTextStyles.caption,
                                color = colors.textSecondary,
                            )
                        }
                    }
                    McDivider()
                }
            }
        }
    }
}

/** Short explanation of windows, coverage, sample floor and neutral reading. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ComparisonHelpSheet(onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    val colors = McTheme.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surface,
        modifier = modifier.testTag("compare-help-sheet"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(start = 20.dp, end = 20.dp, bottom = 32.dp)
                .testTag("compare-help-content"),
        ) {
            Text(
                text = "Como ler a comparação",
                style = MaterialTheme.typography.headlineSmall,
                color = colors.textPrimary,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Números descritivos para comparar você com você. Sem nota, meta ou julgamento.",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary,
            )
            Spacer(modifier = Modifier.height(18.dp))
            HelpItem(
                title = "Períodos",
                description = "A é a base e B é comparado a A. O preset 1º mês × atual usa o primeiro " +
                    "mês com corridas × o mês atual (não é um acumulado desde o início); Mês a mês " +
                    "usa o mês anterior × o atual.",
            )
            HelpItem(
                title = "Mês em andamento",
                description = "Um mês em andamento entra só até hoje. Totais de janelas diferentes não " +
                    "têm delta; a taxa por semana considera só os dias observados e pode ficar oculta " +
                    "em janela curta. A janela observável começa na primeira corrida registrada do mês.",
            )
            HelpItem(
                title = "Volume",
                description = "Distância, tempo, corridas e dias ativos vêm das corridas importadas de " +
                    "rua e esteira. Caminhadas e outras atividades ficam fora; corridas sem modalidade " +
                    "declarada ficam fora de rua e esteira.",
            )
            HelpItem(
                title = "Cobertura",
                description = "A cobertura de distância, FC, ritmo e economia só é sinalizada quando " +
                    "está incompleta em um dos períodos.",
            )
            HelpItem(
                title = "FC média",
                description = "Média simples das corridas que registraram FC, sem ponderar pela duração. " +
                    "Calor, sono, duração e terreno mudam a FC; por isso o número não é uma nota de " +
                    "condicionamento.",
            )
            HelpItem(
                title = "Ritmo e economia",
                description = "Ritmo é a média simples das corridas com ritmo, sem ponderar pela duração. " +
                    "Metros por batimento usa ritmo e FC médios por corrida — uma aproximação da economia, não " +
                    "uma medida direta; compare condições parecidas. Rua e esteira ficam separadas.",
            )
            HelpItem(
                title = "Amostra pequena",
                description = "Com menos de 3 corridas comparáveis por período, a diferença de FC, " +
                    "ritmo ou economia não é exibida.",
            )
            HelpItem(
                title = "Gráficos",
                description = "Cada gráfico mostra uma métrica por vez, com eixo e unidade declarados; " +
                    "meses sem dado ficam vazios ou sem ponto. A escala de FC ou economia pode começar " +
                    "acima de zero para destacar diferenças pequenas.",
            )
            HelpItem(
                title = "Sem julgamento",
                description = "As diferenças são fatos descritivos. O app não transforma isso em nota, " +
                    "meta ou prescrição de treino; dado ausente em um dos períodos significa diferença " +
                    "não calculada.",
            )
        }
    }
}

@Composable
private fun HelpItem(title: String, description: String) {
    val colors = McTheme.colors
    Column(modifier = Modifier.padding(bottom = 14.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = colors.textPrimary,
        )
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = description,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.textSecondary,
        )
    }
}
