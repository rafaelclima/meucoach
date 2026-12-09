package com.meucoach.app.ui.data.coach

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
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
    val model: CoachModel = CoachModelCatalog.default,
    val device: CoachDeviceBudget? = null,
    val modelState: CoachModelState = CoachModelState.Checking,
    val enabled: Boolean = true,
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
    private val _uiState = MutableStateFlow(CoachOfflineUiState())
    val uiState: StateFlow<CoachOfflineUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            val budget = deviceProbe.evaluate()
            _uiState.update {
                it.copy(
                    loading = false,
                    device = budget,
                    enabled = settings.isEnabled(),
                    licenseAccepted = settings.isLicenseAccepted(it.model),
                )
            }
            modelStore.refresh()
        }
        viewModelScope.launch {
            modelStore.state.collect { state ->
                _uiState.update { it.copy(modelState = state, loading = false) }
            }
        }
    }

    fun refresh() {
        viewModelScope.launch {
            val budget = deviceProbe.evaluate()
            _uiState.update {
                it.copy(
                    device = budget,
                    enabled = settings.isEnabled(),
                    licenseAccepted = settings.isLicenseAccepted(it.model),
                )
            }
            modelStore.refresh()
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
        viewModelScope.launch {
            localRuntime.close()
            modelStore.delete()
            _uiState.update {
                it.copy(message = "Modelo apagado. O Coach volta a usar a nuvem.")
            }
        }
    }

    fun consumeMessage() {
        _uiState.update { it.copy(message = null, error = null) }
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
