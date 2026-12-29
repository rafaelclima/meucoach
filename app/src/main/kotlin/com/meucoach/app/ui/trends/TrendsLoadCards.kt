package com.meucoach.app.ui.trends

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.automirrored.outlined.ShowChart
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.meucoach.core.designsystem.component.McCard
import com.meucoach.core.designsystem.component.McCardVariant
import com.meucoach.core.designsystem.component.McChartSeries
import com.meucoach.core.designsystem.component.McDivider
import com.meucoach.core.designsystem.component.McLineChart
import com.meucoach.core.designsystem.component.McStat
import com.meucoach.core.designsystem.component.McTextButton
import com.meucoach.core.designsystem.theme.McShapes
import com.meucoach.core.designsystem.theme.McTextStyles
import com.meucoach.core.designsystem.theme.McTheme
import com.meucoach.core.domain.load.LoadSnapshot
import com.meucoach.core.domain.load.acwrStatus
import com.meucoach.core.domain.load.calibrationNote

@Composable
internal fun ComparePeriodsEntryCard(onClick: () -> Unit) {
    val colors = McTheme.colors
    McCard(
        onClick = onClick,
        modifier = Modifier.testTag("trends-compare-entry"),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(McShapes.small)
                    .background(colors.surfaceInset)
                    .border(1.dp, colors.borderSubtle, McShapes.small),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.ShowChart,
                    contentDescription = null,
                    tint = colors.accentText,
                    modifier = Modifier.size(22.dp),
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Compare seus períodos",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.textPrimary,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Veja o que mudou entre meses em volume, ritmo e FC.",
                    style = McTextStyles.caption,
                    color = colors.textSecondary,
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.ArrowForward,
                contentDescription = null,
                tint = colors.textTertiary,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
internal fun LoadEmptyCard() {
    val colors = McTheme.colors
    McCard(modifier = Modifier.testTag("load-empty-card")) {
        Text(
            text = "Sem dados de carga ainda",
            style = MaterialTheme.typography.titleMedium,
            color = colors.textPrimary,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "A carga aparece com corridas que tenham FC ou ritmo. " +
                "Enquanto isso, suas atividades continuam abaixo.",
            style = McTextStyles.caption,
            color = colors.textSecondary,
        )
    }
}

@Composable
internal fun LoadSummaryCard(snapshot: LoadSnapshot, onHelpClick: () -> Unit) {
    val colors = McTheme.colors
    McCard {
        Text(
            text = "Em pontos de esforço",
            style = MaterialTheme.typography.titleMedium,
            color = colors.textPrimary,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "Calculada pela FC ou pelo ritmo. Compare com você mesmo ao longo das semanas — " +
                "não é km, minutos nem calorias.",
            style = McTextStyles.caption,
            color = colors.textSecondary,
        )
        Spacer(modifier = Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            McStat(
                label = "Base",
                hint = "média/dia · 42d",
                value = formatOneDecimal(snapshot.ctl),
                modifier = Modifier.weight(1f),
            )
            McStat(
                label = "Fadiga",
                hint = "média/dia · 7d",
                value = formatOneDecimal(snapshot.atl),
                modifier = Modifier.weight(1f),
            )
            McStat(
                label = "Balanço",
                hint = "base − fadiga",
                value = formatOneDecimal(snapshot.tsb),
                modifier = Modifier.weight(1f),
            )
        }
        Spacer(modifier = Modifier.height(14.dp))
        McDivider()
        Spacer(modifier = Modifier.height(14.dp))
        val localAcwr = snapshot.acwr
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            McStat(
                label = "Carga",
                hint = "soma · 7 dias",
                value = formatOneDecimal(snapshot.daily.takeLast(7).sumOf { it.load }),
                modifier = Modifier.weight(1f),
            )
            McStat(
                label = "Aumento",
                hint = "7d ÷ 28d",
                // ADR 0046 §2.4: an unreliable ratio is "em calibração",
                // never a number that reads as a verdict.
                value = localAcwr?.takeIf { snapshot.acwrReliable }?.let { formatTwoDecimals(it) } ?: "—",
                modifier = Modifier.weight(1f),
            )
            McStat(
                label = "Variedade",
                hint = "menor é melhor",
                value = snapshot.monotony?.let { formatTwoDecimals(it) } ?: "—",
                modifier = Modifier.weight(1f),
            )
        }
        snapshot.calibrationNote()?.let { note ->
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = note,
                style = McTextStyles.caption,
                color = colors.textSecondary,
                modifier = Modifier.testTag("load-calibration-note"),
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        McTextButton(
            text = "Entenda cada número",
            onClick = onHelpClick,
            modifier = Modifier.testTag("load-help-button"),
        )
    }
}

@Composable
internal fun AcwrFlagCard(snapshot: LoadSnapshot) {
    val colors = McTheme.colors
    val flag = TrendsPresentation.acwrCopy(snapshot.acwrStatus())
    val flagColor = when (flag.tone) {
        AcwrTone.NEUTRAL -> colors.textTertiary
        AcwrTone.SUCCESS -> colors.success
        AcwrTone.WARNING -> colors.warning
        AcwrTone.DANGER -> colors.danger
    }
    McCard(variant = McCardVariant.INSET) {
        Text(
            text = flag.title,
            style = MaterialTheme.typography.titleSmall,
            color = flagColor,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "O aumento compara a carga dos últimos 7 dias com a média das últimas " +
                "4 semanas. Entre 0,8 e 1,3 é uma faixa de segurança; acima de 1,5 é sinal " +
                "de subida rápida. É um alerta, nunca uma meta. " +
                "${snapshot.missingDays} dias sem carga no período.",
            style = McTextStyles.caption,
            color = colors.textSecondary,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun LoadHelpSheet(onDismiss: () -> Unit) {
    val colors = McTheme.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(start = 20.dp, end = 20.dp, bottom = 32.dp)
                .testTag("load-help-content"),
        ) {
            Text(
                text = "Como ler a carga",
                style = MaterialTheme.typography.headlineSmall,
                color = colors.textPrimary,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Os números são pontos de esforço. Não existe um valor universal de “bom”: " +
                    "o que importa é a direção ao longo das semanas.",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary,
            )
            Spacer(modifier = Modifier.height(20.dp))
            LoadHelpItem(
                title = "Base · 42 dias",
                description = "Média diária de esforço das últimas 6 semanas. É o seu condicionamento; " +
                    "sobe devagar com treino consistente e cai com pausas longas.",
            )
            LoadHelpItem(
                title = "Fadiga · 7 dias",
                description = "Média diária da última semana. Sobe depois de treinos fortes e cai com descanso.",
            )
            LoadHelpItem(
                title = "Balanço",
                description = "Base menos fadiga. Negativo significa que a fadiga recente está acima da base — " +
                    "normal em semana de treino, não é erro. Positivo significa que você está mais descansado " +
                    "que o normal.",
            )
            LoadHelpItem(
                title = "Carga · 7 dias",
                description = "Soma de todos os pontos dos últimos 7 dias. É o volume de esforço da semana.",
            )
            LoadHelpItem(
                title = "Aumento",
                description = "Carga dos últimos 7 dias dividida pela média das últimas 4 semanas. " +
                    "Entre 0,8 e 1,3 é a faixa de segurança; acima de 1,5 indica subida rápida. " +
                    "Com menos de 28 dias de histórico, o aumento aparece em calibração e não decide treino forte.",
            )
            LoadHelpItem(
                title = "Variedade",
                description = "Mostra se todos os dias têm esforço parecido. Números altos indicam semana " +
                    "monótona, com pouco contraste entre dias leves e fortes.",
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "A carga vem da FC (quando confiável) ou do ritmo. Por isso o número é relativo: " +
                    "compare você com você, nunca com outra pessoa.",
                style = McTextStyles.caption,
                color = colors.textTertiary,
            )
        }
    }
}

@Composable
private fun LoadHelpItem(title: String, description: String) {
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
            style = McTextStyles.caption,
            color = colors.textSecondary,
        )
    }
}

@Composable
internal fun PmcCard(snapshot: LoadSnapshot) {
    val colors = McTheme.colors
    val maxLoad = (snapshot.ctlSeries + snapshot.atlSeries).maxOrNull() ?: 0.0
    val loadStep = TrendsPresentation.pmcStep(maxLoad)
    McCard {
        Row(verticalAlignment = Alignment.Top) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Como a carga acumulou",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.textPrimary,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Base (42 dias), fadiga recente (7 dias) e balanço na mesma unidade.",
                    style = McTextStyles.caption,
                    color = colors.textSecondary,
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = formatOneDecimal(snapshot.tsb),
                    style = McTextStyles.metricSmall,
                    color = colors.textPrimary,
                )
                Text(
                    text = "balanço hoje",
                    style = McTextStyles.caption,
                    color = colors.textTertiary,
                )
            }
        }
        Spacer(modifier = Modifier.height(14.dp))
        McLineChart(
            series = listOf(
                McChartSeries(
                    label = "Base",
                    values = snapshot.ctlSeries,
                    color = colors.accent,
                    area = true,
                ),
                McChartSeries(
                    label = "Fadiga",
                    values = snapshot.atlSeries,
                    color = colors.coral,
                ),
                McChartSeries(
                    label = "Balanço",
                    values = snapshot.tsbSeries,
                    color = colors.lavender,
                    dashed = true,
                ),
            ),
            xLabels = snapshot.daily.map { it.date.format(DAY_FORMAT) },
            ySuffix = " pts",
            yDecimals = 0,
            yStep = loadStep,
            labelSpacing = 7,
            height = 196.dp,
            contentDescription = "Gráfico de carga de base e fadiga recente dos últimos 42 dias",
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "Semana atual à direita. Balanço negativo significa mais fadiga que base — " +
                "normal em semana de treino, não é erro.",
            style = McTextStyles.caption,
            color = colors.textTertiary,
        )
    }
}
