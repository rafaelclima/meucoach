package com.meucoach.app.ui.data.coach

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.meucoach.app.coach.CoachLivreCloudConsent
import com.meucoach.app.coach.CoachLivreRoutingPreference
import com.meucoach.app.coach.CoachModel
import com.meucoach.app.coach.CoachModelState
import com.meucoach.app.coach.formatMegabytes
import com.meucoach.core.designsystem.component.McCard
import com.meucoach.core.designsystem.component.McCardVariant
import com.meucoach.core.designsystem.component.McDangerButton
import com.meucoach.core.designsystem.component.McDivider
import com.meucoach.core.designsystem.component.McPrimaryButton
import com.meucoach.core.designsystem.component.McSecondaryButton
import com.meucoach.core.designsystem.component.McTextButton
import com.meucoach.core.designsystem.theme.McTextStyles
import com.meucoach.core.designsystem.theme.McTheme
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun CoachOfflineScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: CoachOfflineViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    androidx.lifecycle.compose.LifecycleResumeEffect(Unit) {
        viewModel.refresh()
        onPauseOrDispose { }
    }
    CoachOfflineContent(
        state = state,
        onBack = onBack,
        onDownload = viewModel::requestDownload,
        onCancelDownload = viewModel::cancelDownload,
        onDelete = viewModel::deleteModel,
        onToggleEnabled = viewModel::setEnabled,
        onSelectModel = viewModel::selectModel,
        onAcceptLicense = viewModel::acceptLicenseAndDownload,
        onDismissLicense = viewModel::dismissLicense,
        onSelectRouting = viewModel::selectRouting,
        onAcceptCloudConsent = viewModel::acceptCloudConsent,
        onDeclineCloudConsent = viewModel::declineCloudConsent,
        onRevokeCloudConsent = viewModel::revokeCloudConsent,
        modifier = modifier,
    )
}

@Composable
internal fun CoachOfflineContent(
    state: CoachOfflineUiState,
    onBack: () -> Unit,
    onDownload: () -> Unit,
    onCancelDownload: () -> Unit,
    onDelete: () -> Unit,
    onToggleEnabled: (Boolean) -> Unit,
    onAcceptLicense: () -> Unit,
    onDismissLicense: () -> Unit,
    modifier: Modifier = Modifier,
    onSelectModel: (CoachModel) -> Unit = {},
    onSelectRouting: (CoachLivreRoutingPreference) -> Unit = {},
    onAcceptCloudConsent: () -> Unit = {},
    onDeclineCloudConsent: () -> Unit = {},
    onRevokeCloudConsent: () -> Unit = {},
) {
    val colors = McTheme.colors
    val uriHandler = LocalUriHandler.current
    var confirmingDelete by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 8.dp, end = 20.dp, top = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                        contentDescription = "Voltar",
                        tint = colors.textPrimary,
                    )
                }
                Text(text = "DADOS · COACH", style = McTextStyles.overline, color = colors.textTertiary)
            }

            LazyColumn(
                modifier = Modifier.testTag("coach-offline-list"),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Coach",
                            style = MaterialTheme.typography.headlineLarge,
                            color = colors.textPrimary,
                            modifier = Modifier.semantics { heading() },
                        )
                        Text(
                            text = if (state.localRoutingBuildEnabled) {
                                "Escolha onde o Coach responde e gerencie o modelo offline. O modelo local " +
                                    "roda no aparelho; é uma versão beta que usa mais bateria e pode " +
                                    "esquentar nas respostas."
                            } else {
                                "Escolha onde o Coach responde e gerencie o modelo offline. Nesta " +
                                    "versão, o Coach offline fica desligado. A preferência de resposta " +
                                    "vale e a nuvem só entra depois do aceite."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary,
                            modifier = Modifier.testTag("coach-offline-build-mode"),
                        )
                    }
                }
                item {
                    RoutingPreferenceSection(
                        state = state,
                        onSelectRouting = onSelectRouting,
                        onRevokeCloudConsent = onRevokeCloudConsent,
                    )
                }
                item {
                    ModelPicker(
                        state = state,
                        onSelectModel = onSelectModel,
                    )
                }
                item {
                    StatusCard(
                        state = state,
                        onDownload = onDownload,
                        onCancelDownload = onCancelDownload,
                        onDelete = { confirmingDelete = true },
                        onToggleEnabled = onToggleEnabled,
                        onOpenLicense = {
                            uriHandler.openUri(state.model.license.url)
                        },
                    )
                }
                state.message?.let { message ->
                    item {
                        McCard(variant = McCardVariant.INSET) {
                            Text(
                                text = message,
                                style = MaterialTheme.typography.titleSmall,
                                color = colors.success,
                                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                            )
                        }
                    }
                }
                state.error?.let { error ->
                    item {
                        McCard(variant = McCardVariant.INSET) {
                            Text(
                                text = error,
                                style = MaterialTheme.typography.titleSmall,
                                color = colors.danger,
                                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                            )
                        }
                    }
                }
                item {
                    McCard(variant = McCardVariant.INSET) {
                        Text(
                            text = "O que fica no aparelho",
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.textPrimary,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "O modelo escolhido é um arquivo grande, separado dos seus dados. " +
                                "No modo offline, a resposta é gerada no aparelho e nada é enviado. " +
                                "Você pode apagar só esse modelo quando quiser; se outro estiver " +
                                "instalado, ele continua disponível.",
                            style = McTextStyles.caption,
                            color = colors.textSecondary,
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        McTextButton(
                            text = state.model.license.title,
                            onClick = { uriHandler.openUri(state.model.license.url) },
                            modifier = Modifier.testTag("coach-offline-license"),
                        )
                    }
                }
            }
        }
    }

    if (state.showLicense) {
        AlertDialog(
            onDismissRequest = onDismissLicense,
            title = { Text(text = "Baixar o modelo?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Para usar o Coach offline, baixe o ${state.model.displayName} " +
                            "(${formatModelSize(state.model.bytes)}). Ele fica neste aparelho e pode ser " +
                            "apagado em Dados.",
                    )
                    Text(
                        text = "O download usa Wi-Fi por padrão e precisa de cerca de " +
                            "${formatModelSize(state.model.requiredFreeBytes)} livres.",
                    )
                    Text(
                        text = "Ao continuar, você aceita os ${state.model.license.title}.",
                        color = colors.textPrimary,
                    )
                    McTextButton(
                        text = "Ler os termos",
                        onClick = { uriHandler.openUri(state.model.license.url) },
                        trailingArrow = false,
                        modifier = Modifier.testTag("coach-offline-license-dialog"),
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = onAcceptLicense,
                    modifier = Modifier.testTag("coach-offline-license-confirm"),
                ) {
                    Text(text = "Aceitar e baixar", color = colors.accentText)
                }
            },
            dismissButton = {
                TextButton(onClick = onDismissLicense) {
                    Text(text = "Agora não", color = colors.textPrimary)
                }
            },
            containerColor = colors.surface,
            titleContentColor = colors.textPrimary,
            textContentColor = colors.textSecondary,
        )
    }

    if (confirmingDelete) {
        AlertDialog(
            onDismissRequest = { confirmingDelete = false },
            title = { Text(text = "Apagar o modelo?") },
            text = {
                Text(
                    text = "O ${state.model.displayName} será removido deste aparelho. " +
                        "Os outros modelos instalados continuam disponíveis; se nenhum sobrar, " +
                        "o Coach deixa de ter o modelo local e mostra um erro explicando o que faltou quando " +
                        "não houver nuvem ativada. Você pode baixar de novo quando quiser.",
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmingDelete = false
                        onDelete()
                    },
                    modifier = Modifier.testTag("coach-offline-delete-confirm"),
                ) {
                    Text(text = "Apagar modelo", color = colors.danger)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmingDelete = false }) {
                    Text(text = "Cancelar", color = colors.textPrimary)
                }
            },
            containerColor = colors.surface,
            titleContentColor = colors.textPrimary,
            textContentColor = colors.textSecondary,
        )
    }

    if (state.showCloudConsent) {
        CloudConsentDialog(
            onAccept = onAcceptCloudConsent,
            onDecline = onDeclineCloudConsent,
        )
    }
}

@Composable
private fun CloudConsentDialog(onAccept: () -> Unit, onDecline: () -> Unit) {
    val colors = McTheme.colors
    AlertDialog(
        onDismissRequest = onDecline,
        modifier = Modifier.testTag("coach-cloud-consent-dialog"),
        title = { Text(text = CoachLivreCloudConsent.TITLE) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                CoachLivreCloudConsent.PARAGRAPHS.forEach { paragraph ->
                    Text(text = paragraph, style = MaterialTheme.typography.bodySmall)
                }
                Text(
                    text = CoachLivreCloudConsent.VERSION_LINE,
                    style = McTextStyles.caption,
                    color = colors.textTertiary,
                    modifier = Modifier.testTag("coach-cloud-consent-version"),
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = onAccept,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("coach-cloud-consent-accept"),
            ) {
                Text(text = "Aceitar e usar a nuvem", color = colors.accentText)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDecline,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("coach-cloud-consent-decline"),
            ) {
                Text(text = "Agora não", color = colors.textPrimary)
            }
        },
        containerColor = colors.surface,
        titleContentColor = colors.textPrimary,
        textContentColor = colors.textSecondary,
    )
}

@Composable
private fun RoutingPreferenceSection(
    state: CoachOfflineUiState,
    onSelectRouting: (CoachLivreRoutingPreference) -> Unit,
    onRevokeCloudConsent: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = McTheme.colors
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = "Onde o Coach responde",
            style = MaterialTheme.typography.titleMedium,
            color = colors.textPrimary,
            modifier = Modifier.semantics { heading() },
        )
        Text(
            text = "Esta preferência fica guardada neste aparelho. " +
                "O modelo local continua sendo baixado, ligado e apagado em Coach offline abaixo.",
            style = McTextStyles.caption,
            color = colors.textSecondary,
        )
        Column(
            modifier = Modifier.selectableGroup(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            RoutingOptionCard(
                title = "Automático (DeepSeek quando disponível)",
                description = when {
                    !state.cloudConfigured ->
                        "A nuvem não está configurada nesta versão; o Coach responde no aparelho " +
                            "ou mostra um erro explicando o que faltou, sem chamar a nuvem."

                    state.cloudActivated ->
                        "Tenta a nuvem primeiro. Se a nuvem falhar antes da primeira palavra e " +
                            "o modelo local estiver instalado e ligado, responde no aparelho."

                    else ->
                        "Usa a DeepSeek depois do seu aceite; sem aceite, continua no aparelho. " +
                            "Se a nuvem falhar, tenta o modelo local se estiver instalado e ligado."
                },
                selected = state.preference == CoachLivreRoutingPreference.AUTO,
                enabled = !state.loading && state.cloudConfigured,
                onClick = { onSelectRouting(CoachLivreRoutingPreference.AUTO) },
                testTag = "coach-routing-auto",
            )
            RoutingOptionCard(
                title = "Preferir no aparelho",
                description = "O Coach responde somente neste aparelho, sem enviar seus dados. " +
                    "Precisa do modelo local instalado e ligado.",
                selected = state.preference == CoachLivreRoutingPreference.LOCAL,
                enabled = !state.loading,
                onClick = { onSelectRouting(CoachLivreRoutingPreference.LOCAL) },
                testTag = "coach-routing-local",
            )
        }
        RoutingStatusCopy(
            state = state,
            onAcceptUpdatedConsent = { onSelectRouting(CoachLivreRoutingPreference.AUTO) },
            onRevokeCloudConsent = onRevokeCloudConsent,
        )
    }
}

@Composable
private fun RoutingStatusCopy(
    state: CoachOfflineUiState,
    onAcceptUpdatedConsent: () -> Unit,
    onRevokeCloudConsent: () -> Unit,
) {
    val colors = McTheme.colors
    when {
        !state.cloudConfigured -> Text(
            text = "A nuvem não está configurada nesta versão. O Coach responde no aparelho; " +
                "sem o modelo local instalado e ligado, uma pergunta mostra um erro " +
                "explicando o que faltou em vez de sair do aparelho.",
            style = McTextStyles.caption,
            color = colors.textSecondary,
            modifier = Modifier.testTag("coach-routing-cloud-unavailable"),
        )

        state.preference == CoachLivreRoutingPreference.AUTO && state.cloudActivated -> Column(
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = "Nuvem ativada: pergunta, conversa, contexto do dia sem nome e " +
                    "resultados das 15 ferramentas de leitura vão para a DeepSeek: " +
                    "perfil, treino, plano, saúde, check-in, sono, provas e progresso.",
                style = McTextStyles.caption,
                color = colors.textSecondary,
                modifier = Modifier.testTag("coach-routing-cloud-active"),
            )
            Text(
                text = "A retenção no provedor é desconhecida. No modo Preferir no aparelho, " +
                    "nada é enviado.",
                style = McTextStyles.caption,
                color = colors.textSecondary,
            )
        }

        state.preference == CoachLivreRoutingPreference.AUTO -> Column(
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = "O aviso de nuvem ainda não foi aceito. Até lá, o Coach responde no " +
                    "aparelho. Leia e aceite o aviso para usar a DeepSeek.",
                style = McTextStyles.caption,
                color = colors.warning,
                modifier = Modifier.testTag("coach-routing-cloud-pending"),
            )
            McTextButton(
                text = "Ler aviso de nuvem",
                onClick = onAcceptUpdatedConsent,
                trailingArrow = false,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("coach-routing-review-consent"),
            )
        }

        else -> {
            val localCopy = "Preferir no aparelho: nada do Coach é enviado. O modelo local " +
                "precisa estar instalado e ligado; sem isso, uma pergunta mostra um erro " +
                "explicando o que faltou." +
                if (state.cloudActivated) {
                    " A nuvem está ativada pelo aviso aceito, mas não é usada enquanto você " +
                        "escolher Preferir no aparelho."
                } else {
                    ""
                }
            Text(
                text = localCopy,
                style = McTextStyles.caption,
                color = colors.textSecondary,
                modifier = Modifier.testTag("coach-routing-local-copy"),
            )
        }
    }

    if (!state.localModelReady) {
        Text(
            text = if (!state.enabled) {
                "Coach offline desligado: o Automático não tem o modelo local como reserva; se a " +
                    "nuvem falhar, o Coach mostra um erro explicando o que faltou. Os cards e resumos " +
                    "determinísticos do app continuam vindo do plano."
            } else {
                "Nenhum modelo local instalado: o Automático não tem o modelo local como reserva; se " +
                    "a nuvem falhar, o Coach mostra um erro explicando o que faltou. Os cards e resumos " +
                    "determinísticos do app continuam vindo do plano."
            },
            style = McTextStyles.caption,
            color = colors.textTertiary,
            modifier = Modifier.testTag("coach-routing-local-unavailable"),
        )
    }

    if (state.cloudActivated) {
        Text(
            text = "Revogar desliga o consentimento, bloqueia novas chamadas à nuvem e volta " +
                "a preferência para Preferir no aparelho.",
            style = McTextStyles.caption,
            color = colors.textTertiary,
            modifier = Modifier.testTag("coach-cloud-revoke-copy"),
        )
        McSecondaryButton(
            text = "Revogar uso da nuvem",
            onClick = onRevokeCloudConsent,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("coach-cloud-revoke"),
        )
    }
}

@Composable
private fun RoutingOptionCard(
    title: String,
    description: String,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
) {
    val colors = McTheme.colors
    McCard(
        variant = if (selected) McCardVariant.ACCENT else McCardVariant.INSET,
        modifier = modifier
            .selectable(
                selected = selected,
                enabled = enabled,
                role = Role.RadioButton,
                onClick = onClick,
            )
            .testTag(testTag),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (enabled) colors.textPrimary else colors.textTertiary,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = description,
                    style = McTextStyles.caption,
                    color = if (enabled) colors.textSecondary else colors.textTertiary,
                )
            }
            RadioButton(
                selected = selected,
                onClick = null,
                enabled = enabled,
            )
        }
    }
}

private fun formatModelSize(bytes: Long): String {
    val gb = bytes / 1_000_000_000.0
    return if (gb >= 1.0) {
        String.format(Locale.forLanguageTag("pt-BR"), "%.1f GB", gb)
    } else {
        formatMegabytes(bytes)
    }
}

@Composable
private fun ModelPicker(state: CoachOfflineUiState, onSelectModel: (CoachModel) -> Unit) {
    val colors = McTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = "Escolha o modelo",
            style = MaterialTheme.typography.titleMedium,
            color = colors.textPrimary,
            modifier = Modifier.semantics { heading() },
        )
        Text(
            text = "O modelo escolhido define o que o Coach faz no aparelho. " +
                "Você pode trocar quando quiser; cada download fica separado.",
            style = McTextStyles.caption,
            color = colors.textSecondary,
        )
        Column(
            modifier = Modifier.selectableGroup(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            state.models.forEach { model ->
                ModelOptionCard(
                    model = model,
                    selected = model.id == state.model.id,
                    installed = model.id in state.installedModelIds,
                    supported = state.device?.supports(model) ?: true,
                    enabled = state.canChangeModel,
                    onSelect = { onSelectModel(model) },
                )
            }
        }
    }
}

@Composable
private fun ModelOptionCard(
    model: CoachModel,
    selected: Boolean,
    installed: Boolean,
    supported: Boolean,
    enabled: Boolean,
    onSelect: () -> Unit,
) {
    val colors = McTheme.colors
    val analysis = model.structuredAnalysis
    McCard(
        variant = if (selected) McCardVariant.ACCENT else McCardVariant.INSET,
        onClick = if (enabled) onSelect else null,
        modifier = Modifier.testTag("coach-model-${model.id}"),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = model.displayName,
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.textPrimary,
                    )
                    if (installed) {
                        Text(
                            text = "Instalado",
                            style = McTextStyles.caption,
                            color = colors.success,
                        )
                    }
                }
                Text(
                    text = if (analysis) "Análise completa" else "Leve e rápido",
                    style = McTextStyles.caption,
                    color = if (selected) colors.accentText else colors.textSecondary,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = if (analysis) {
                        "Também analisa corridas e monta o “como aplicar” no aparelho."
                    } else {
                        "Conversa, explicações e revisões no aparelho."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textPrimary,
                )
                if (analysis) {
                    Text(
                        text = "Análise local em aparelhos com 10 GB ou mais de RAM.",
                        style = McTextStyles.caption,
                        color = colors.textTertiary,
                    )
                    Text(
                        text = "Usa mais espaço, bateria e memória.",
                        style = McTextStyles.caption,
                        color = colors.textTertiary,
                    )
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "${formatModelSize(model.bytes)} · ${model.license.title}",
                    style = McTextStyles.caption,
                    color = colors.textTertiary,
                )
                if (!supported) {
                    Text(
                        text = "Não compatível com este aparelho",
                        style = McTextStyles.caption,
                        color = colors.danger,
                    )
                }
            }
            RadioButton(
                selected = selected,
                onClick = null,
            )
        }
    }
}

@Composable
private fun StatusCard(
    state: CoachOfflineUiState,
    onDownload: () -> Unit,
    onCancelDownload: () -> Unit,
    onDelete: () -> Unit,
    onToggleEnabled: (Boolean) -> Unit,
    onOpenLicense: () -> Unit,
) {
    val colors = McTheme.colors
    McCard(variant = McCardVariant.DEFAULT) {
        Text(
            text = state.model.displayName,
            style = MaterialTheme.typography.titleMedium,
            color = colors.textPrimary,
        )
        Spacer(modifier = Modifier.height(4.dp))
        when {
            state.loading -> LoadingStatus()

            state.installed != null -> InstalledStatus(
                state = state,
                installedBytes = state.installed?.info?.bytes ?: state.model.bytes,
                onDelete = onDelete,
                onToggleEnabled = onToggleEnabled,
            )

            !state.supported -> UnsupportedStatus(state)

            state.modelState is CoachModelState.Downloading -> DownloadingStatus(
                state = state.modelState,
                onCancel = onCancelDownload,
            )

            state.modelState is CoachModelState.Verifying -> VerifyingStatus()

            state.modelState is CoachModelState.InsufficientSpace ->
                InsufficientSpaceStatus(state.modelState)

            state.modelState is CoachModelState.Failed -> FailedStatus(
                message = state.modelState.message,
                onRetry = onDownload,
            )

            else -> DownloadableStatus(
                state = state,
                onDownload = onDownload,
                onOpenLicense = onOpenLicense,
            )
        }
    }
}

@Composable
private fun LoadingStatus() {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        CircularProgressIndicator(
            modifier = Modifier.size(18.dp),
            color = McTheme.colors.accent,
            strokeWidth = 2.dp,
        )
        Text(
            text = "Verificando o aparelho…",
            style = McTextStyles.caption,
            color = McTheme.colors.textSecondary,
        )
    }
}

@Composable
private fun DownloadableStatus(state: CoachOfflineUiState, onDownload: () -> Unit, onOpenLicense: () -> Unit) {
    val colors = McTheme.colors
    Text(
        text = "${formatModelSize(state.model.bytes)} · precisa de Wi-Fi e cerca de " +
            "${formatModelSize(state.model.requiredFreeBytes)} livres.",
        style = McTextStyles.caption,
        color = colors.textSecondary,
    )
    Spacer(modifier = Modifier.height(12.dp))
    McPrimaryButton(
        text = "Baixar modelo (${formatModelSize(state.model.bytes)})",
        onClick = onDownload,
        enabled = state.canDownload,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("coach-offline-download"),
    )
    Spacer(modifier = Modifier.height(4.dp))
    McTextButton(
        text = "Termos de uso",
        onClick = onOpenLicense,
        trailingArrow = false,
        modifier = Modifier.testTag("coach-offline-license-inline"),
    )
}

@Composable
private fun DownloadingStatus(state: CoachModelState.Downloading, onCancel: () -> Unit) {
    val colors = McTheme.colors
    val percent = (state.progress * 100).roundToInt()
    Text(
        text = "Baixando… $percent%",
        style = MaterialTheme.typography.titleSmall,
        color = colors.textPrimary,
        modifier = Modifier
            .testTag("coach-offline-progress")
            .semantics { contentDescription = "Download do modelo: $percent por cento" },
    )
    Spacer(modifier = Modifier.height(8.dp))
    LinearProgressIndicator(
        progress = { state.progress },
        modifier = Modifier
            .fillMaxWidth()
            .height(6.dp),
        color = colors.accent,
        trackColor = colors.surfaceInset,
    )
    Spacer(modifier = Modifier.height(8.dp))
    Text(
        text = "${formatModelSize(state.downloadedBytes)} de ${formatModelSize(state.totalBytes)} · " +
            "você pode sair desta tela.",
        style = McTextStyles.caption,
        color = colors.textSecondary,
    )
    Spacer(modifier = Modifier.height(10.dp))
    McTextButton(
        text = "Cancelar download",
        onClick = onCancel,
        trailingArrow = false,
        contentColor = colors.textSecondary,
        modifier = Modifier.testTag("coach-offline-cancel"),
    )
}

@Composable
private fun VerifyingStatus() {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        CircularProgressIndicator(
            modifier = Modifier.size(18.dp),
            color = McTheme.colors.accent,
            strokeWidth = 2.dp,
        )
        Text(
            text = "Conferindo o arquivo baixado…",
            style = McTextStyles.caption,
            color = McTheme.colors.textSecondary,
        )
    }
}

@Composable
private fun InsufficientSpaceStatus(state: CoachModelState.InsufficientSpace) {
    val colors = McTheme.colors
    Text(
        text = "Faltam ${formatModelSize(state.requiredBytes - state.freeBytes)} livres. " +
            "Libere espaço no aparelho e tente de novo.",
        style = McTextStyles.caption,
        color = colors.danger,
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
    )
}

@Composable
private fun FailedStatus(message: String, onRetry: () -> Unit) {
    val colors = McTheme.colors
    Text(
        text = message,
        style = McTextStyles.caption,
        color = colors.danger,
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
    )
    Spacer(modifier = Modifier.height(12.dp))
    McPrimaryButton(
        text = "Tentar de novo",
        onClick = onRetry,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("coach-offline-retry"),
    )
}

@Composable
private fun InstalledStatus(
    state: CoachOfflineUiState,
    installedBytes: Long,
    onDelete: () -> Unit,
    onToggleEnabled: (Boolean) -> Unit,
) {
    val colors = McTheme.colors
    val routingBuildEnabled = state.localRoutingBuildEnabled
    Text(
        text = "Modelo instalado · ${formatModelSize(installedBytes)}",
        style = McTextStyles.caption,
        color = colors.success,
    )
    Spacer(modifier = Modifier.height(8.dp))
    Text(
        text = if (routingBuildEnabled) {
            "Com o Coach offline ligado, o modelo local pode responder no aparelho sem " +
                "enviar seus treinos."
        } else {
            "Nesta versão, o Coach offline fica desligado; o modelo fica instalado, " +
                "mas não é usado."
        },
        style = McTextStyles.caption,
        color = colors.textSecondary,
    )
    Spacer(modifier = Modifier.height(10.dp))
    McDivider()
    Spacer(modifier = Modifier.height(10.dp))
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Usar o Coach offline",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textPrimary,
            )
            Text(
                text = when {
                    !routingBuildEnabled -> "Desligado nesta versão: o modelo local não é ligado."
                    state.enabled -> "Ligado: o modelo local pode ser usado no aparelho."
                    else -> "Desligado: o modelo local não é usado nem como reserva."
                },
                style = McTextStyles.caption,
                color = colors.textTertiary,
            )
        }
        Switch(
            checked = state.enabled && routingBuildEnabled,
            onCheckedChange = onToggleEnabled,
            enabled = routingBuildEnabled,
            modifier = Modifier
                .testTag("coach-offline-enable")
                .semantics {
                    contentDescription = if (routingBuildEnabled) {
                        "Usar o Coach offline"
                    } else {
                        "Coach offline desligado nesta versão"
                    }
                },
        )
    }
    Spacer(modifier = Modifier.height(12.dp))
    McDangerButton(
        text = "Apagar modelo (libera ${formatModelSize(installedBytes)})",
        onClick = onDelete,
        leadingIcon = Icons.Outlined.DeleteOutline,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("coach-offline-delete"),
    )
}

@Composable
private fun UnsupportedStatus(state: CoachOfflineUiState) {
    val colors = McTheme.colors
    Text(
        text = "Seu aparelho não comporta o Coach offline. O Coach responde no aparelho com " +
            "um erro explicando o que faltou ou usa a nuvem apenas no modo Automático ativado e configurado.",
        style = McTextStyles.caption,
        color = colors.textSecondary,
    )
    state.unsupportedReason?.let { reason ->
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = reason,
            style = McTextStyles.caption,
            color = colors.textTertiary,
        )
    }
}
