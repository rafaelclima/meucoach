package com.meucoach.app.ui.data.coach

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.meucoach.app.BuildConfig
import com.meucoach.app.coach.CoachDeviceBudget
import com.meucoach.app.coach.CoachDeviceBudgetSource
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
    val message: String? = null,
    val error: String? = null,
) {
    val supported: Boolean
        get() = device?.supports(model) ?: true

    val unsupportedReason: String?
        get() = device?.unsupportedReason(model)

    val installed: CoachModelState.Installed?
        get() = modelState as? CoachModelState.Installed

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
) : ViewModel() {
    private val _uiState = MutableStateFlow(
        CoachOfflineUiState(localRoutingBuildEnabled = BuildConfig.COACH_LOCAL_ROUTING),
    )
    val uiState: StateFlow<CoachOfflineUiState> = _uiState.asStateFlow()

    init {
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
                )
            }
            modelStore.refresh()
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
                    "Coach offline ligado. O Coach pode responder no aparelho."
                } else {
                    "Coach offline desligado. O Coach volta a usar a nuvem."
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
