package com.meucoach.app.ui.data.coach

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.meucoach.app.BuildConfig
import com.meucoach.app.coach.CoachDeviceBudget
import com.meucoach.app.coach.CoachDeviceBudgetSource
import com.meucoach.app.coach.CoachLivreCloudConfig
import com.meucoach.app.coach.CoachLivreCloudConsentStore
import com.meucoach.app.coach.CoachLivreRoutingPreference
import com.meucoach.app.coach.CoachLivreRoutingStore
import com.meucoach.app.coach.CoachLocalRuntime
import com.meucoach.app.coach.CoachLocalSettings
import com.meucoach.app.coach.CoachModel
import com.meucoach.app.coach.CoachModelCatalog
import com.meucoach.app.coach.CoachModelState
import com.meucoach.app.coach.CoachModelStore
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class CoachOfflineUiState(
    val loading: Boolean = true,
    val models: List<CoachModel> = CoachModelCatalog.all,
    val model: CoachModel = CoachModelCatalog.default,
    val installedModelIds: Set<String> = emptySet(),
    val device: CoachDeviceBudget? = null,
    val modelState: CoachModelState = CoachModelState.Checking,
    val enabled: Boolean = true,
    /** False when the build was compiled with `-PcoachLocalRouting=false`. */
    val localRoutingBuildEnabled: Boolean = true,
    val licenseAccepted: Boolean = false,
    val showLicense: Boolean = false,
    /** Persisted Coach Livre routing preference (default LOCAL until the named flip). */
    val preference: CoachLivreRoutingPreference = CoachLivreRoutingPreference.LOCAL,
    /** DP-16 versioned cloud consent is currently accepted. */
    val cloudActivated: Boolean = false,
    /** This build has a Coach proxy configured; never exposes URL/token values. */
    val cloudConfigured: Boolean = false,
    /** First cloud use / updated consent text: dialog is waiting for explicit answer. */
    val showCloudConsent: Boolean = false,
    val message: String? = null,
    val error: String? = null,
) {
    val supported: Boolean
        get() = device?.supports(model) ?: true

    val unsupportedReason: String?
        get() = device?.unsupportedReason(model)

    val installed: CoachModelState.Installed?
        get() = modelState as? CoachModelState.Installed

    /** Selected local model is installed and the local switch is on (router fallback rule). */
    val localModelReady: Boolean
        get() = enabled && (model.id in installedModelIds || modelState is CoachModelState.Installed)

    val canChangeModel: Boolean
        get() = modelState !is CoachModelState.Downloading && modelState !is CoachModelState.Verifying

    val canDownload: Boolean
        get() = supported && when (modelState) {
            CoachModelState.NotInstalled,
            is CoachModelState.Failed,
            is CoachModelState.InsufficientSpace,
            -> true

            else -> false
        }
}

@HiltViewModel
class CoachOfflineViewModel @Inject constructor(
    private val modelStore: CoachModelStore,
    private val deviceProbe: CoachDeviceBudgetSource,
    private val settings: CoachLocalSettings,
    private val localRuntime: CoachLocalRuntime,
    private val routingStore: CoachLivreRoutingStore,
    private val cloudConsentStore: CoachLivreCloudConsentStore,
    private val cloudConfig: CoachLivreCloudConfig,
) : ViewModel() {
    private val _uiState = MutableStateFlow(
        CoachOfflineUiState(
            localRoutingBuildEnabled = BuildConfig.COACH_LOCAL_ROUTING,
            preference = currentPreference(),
            cloudActivated = cloudActivatedNow(),
            cloudConfigured = cloudConfig.proxyConfigured,
        ),
    )
    val uiState: StateFlow<CoachOfflineUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            routingStore.preference.collect { preference ->
                _uiState.update { it.copy(preference = preference) }
            }
        }
        viewModelScope.launch {
            cloudConsentStore.activated.collect { activated ->
                _uiState.update { it.copy(cloudActivated = activated) }
            }
        }
        viewModelScope.launch {
            val budget = deviceProbe.evaluate()
            val selected = modelStore.selectedModel()
            val installedIds = installedModelIds()
            _uiState.update {
                it.copy(
                    loading = false,
                    device = budget,
                    model = selected,
                    installedModelIds = installedIds,
                    enabled = settings.isEnabled(),
                    licenseAccepted = settings.isLicenseAccepted(selected),
                )
            }
            modelStore.refresh()
        }
        viewModelScope.launch {
            modelStore.state.collect { state ->
                _uiState.update { current ->
                    val installed = if (state is CoachModelState.Installed) {
                        current.installedModelIds + current.model.id
                    } else {
                        current.installedModelIds - current.model.id
                    }
                    current.copy(modelState = state, installedModelIds = installed, loading = false)
                }
            }
        }
    }

    fun refresh() {
        viewModelScope.launch {
            val budget = deviceProbe.evaluate()
            val selected = modelStore.selectedModel()
            val installedIds = installedModelIds()
            _uiState.update {
                it.copy(
                    device = budget,
                    model = selected,
                    installedModelIds = installedIds,
                    enabled = settings.isEnabled(),
                    licenseAccepted = settings.isLicenseAccepted(selected),
                    preference = currentPreference(),
                    cloudActivated = cloudActivatedNow(),
                    cloudConfigured = cloudConfig.proxyConfigured,
                )
            }
            modelStore.refresh()
        }
    }

    /**
     * Persists LOCAL immediately. AUTO requires explicit DP-16 acceptance
     * first: without it the dialog opens and neither AUTO nor activation is
     * stored (declining leaves both untouched).
     */
    fun selectRouting(preference: CoachLivreRoutingPreference) {
        when (preference) {
            CoachLivreRoutingPreference.LOCAL -> {
                runCatching { routingStore.set(CoachLivreRoutingPreference.LOCAL) }
                _uiState.update {
                    it.copy(
                        preference = CoachLivreRoutingPreference.LOCAL,
                        showCloudConsent = false,
                        message = "Preferir no aparelho: o Coach responde no aparelho, sem enviar seus dados.",
                        error = null,
                    )
                }
            }

            CoachLivreRoutingPreference.AUTO -> selectAuto()
        }
    }

    private fun selectAuto() {
        if (!cloudConfig.proxyConfigured) {
            _uiState.update {
                it.copy(
                    message = "A nuvem não está configurada neste build. O Coach responde no aparelho.",
                    error = null,
                )
            }
            return
        }
        if (cloudActivatedNow()) {
            runCatching { routingStore.set(CoachLivreRoutingPreference.AUTO) }
            _uiState.update {
                it.copy(
                    preference = CoachLivreRoutingPreference.AUTO,
                    cloudActivated = true,
                    showCloudConsent = false,
                    message = "Automático: o Coach pode usar a DeepSeek quando disponível.",
                    error = null,
                )
            }
            return
        }
        // Never persist AUTO or activation before the explicit DP-16 answer.
        _uiState.update { it.copy(showCloudConsent = true, message = null, error = null) }
    }

    fun acceptCloudConsent() {
        if (!_uiState.value.showCloudConsent || !cloudConfig.proxyConfigured) return
        runCatching {
            cloudConsentStore.accept()
            routingStore.set(CoachLivreRoutingPreference.AUTO)
        }.onFailure {
            _uiState.update { it.copy(showCloudConsent = false, error = "Não foi possível salvar o aceite.") }
            return
        }
        _uiState.update {
            it.copy(
                showCloudConsent = false,
                cloudActivated = true,
                preference = CoachLivreRoutingPreference.AUTO,
                message = "Nuvem ativada. O Coach pode usar a DeepSeek no modo Automático.",
                error = null,
            )
        }
    }

    fun declineCloudConsent() {
        // Preference and activation stay exactly as they were (default LOCAL).
        _uiState.update { it.copy(showCloudConsent = false) }
    }

    fun revokeCloudConsent() {
        runCatching {
            cloudConsentStore.revoke()
            routingStore.set(CoachLivreRoutingPreference.LOCAL)
        }
        _uiState.update {
            it.copy(
                cloudActivated = false,
                preference = CoachLivreRoutingPreference.LOCAL,
                showCloudConsent = false,
                message = "Consentimento revogado. O Coach voltou para Preferir no aparelho e não usa mais a nuvem.",
                error = null,
            )
        }
    }

    /** Changes the choice without downloading; the status card follows. */
    fun selectModel(model: CoachModel) {
        val state = _uiState.value
        if (!state.canChangeModel) {
            _uiState.update {
                it.copy(message = "Termine ou cancele o download antes de trocar de modelo.")
            }
            return
        }
        if (model.id == state.model.id) return
        modelStore.chooseModel(model)
        _uiState.update {
            it.copy(
                model = model,
                modelState = CoachModelState.Checking,
                licenseAccepted = settings.isLicenseAccepted(model),
                message = null,
                error = null,
            )
        }
        viewModelScope.launch {
            modelStore.refresh()
            refreshInstalledModels()
        }
    }

    fun requestDownload() {
        val state = _uiState.value
        if (!state.canDownload) return
        if (!state.licenseAccepted) {
            _uiState.update { it.copy(showLicense = true, message = null, error = null) }
            return
        }
        startDownload()
    }

    fun acceptLicenseAndDownload() {
        val model = _uiState.value.model
        settings.acceptLicense(model)
        _uiState.update { it.copy(licenseAccepted = true, showLicense = false) }
        startDownload()
    }

    fun dismissLicense() {
        _uiState.update { it.copy(showLicense = false) }
    }

    fun cancelDownload() {
        modelStore.cancelDownload()
        _uiState.update { it.copy(message = "Download cancelado. Você pode retomar depois.") }
    }

    fun setEnabled(enabled: Boolean) {
        settings.setEnabled(enabled)
        _uiState.update {
            it.copy(
                enabled = enabled,
                message = if (enabled) {
                    "Coach offline ligado. O modelo local pode responder no aparelho."
                } else {
                    "Coach offline desligado. O modelo local não será usado nem como fallback."
                },
            )
        }
    }

    fun deleteModel() {
        val model = _uiState.value.model
        val otherInstalled = _uiState.value.installedModelIds.any { it != model.id }
        viewModelScope.launch {
            localRuntime.close()
            modelStore.delete(model)
            _uiState.update {
                it.copy(
                    installedModelIds = it.installedModelIds - model.id,
                    message = if (otherInstalled) {
                        "${model.displayName} apagado. O outro modelo instalado continua disponível."
                    } else {
                        "${model.displayName} apagado. Baixe de novo quando quiser."
                    },
                )
            }
        }
    }

    fun consumeMessage() {
        _uiState.update { it.copy(message = null, error = null) }
    }

    private fun currentPreference(): CoachLivreRoutingPreference = runCatching { routingStore.current() }
        .getOrElse { CoachLivreRoutingPreference.LOCAL }

    private fun cloudActivatedNow(): Boolean = runCatching { cloudConsentStore.isActivated() }
        .getOrElse { false }

    private suspend fun installedModelIds(): Set<String> = CoachModelCatalog.all
        .mapNotNull { model -> modelStore.installed(model)?.id }
        .toSet()

    private suspend fun refreshInstalledModels() {
        val ids = installedModelIds()
        _uiState.update { it.copy(installedModelIds = ids) }
    }

    private fun startDownload() {
        viewModelScope.launch {
            _uiState.update { it.copy(message = null, error = null) }
            val started = modelStore.download(_uiState.value.model)
            if (!started) {
                _uiState.update {
                    it.copy(error = "Libere espaço no aparelho para baixar o modelo.")
                }
            }
        }
    }
}
