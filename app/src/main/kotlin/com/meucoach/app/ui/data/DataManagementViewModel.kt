package com.meucoach.app.ui.data

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.meucoach.app.coach.CoachConsentStore
import com.meucoach.app.data.DataResetResult
import com.meucoach.app.data.DataResetter
import com.meucoach.app.firstrun.FirstRunMetricsStore
import com.meucoach.app.importer.ImportStaging
import com.meucoach.app.time.TimeProvider
import com.meucoach.app.ui.activities.formatDateTime
import com.meucoach.app.ui.activities.formatDistance
import com.meucoach.app.ui.activities.formatDuration
import com.meucoach.app.ui.activities.sportLabel
import com.meucoach.app.ui.tutorial.TutorialStore
import com.meucoach.app.weather.WeatherOptInStore
import com.meucoach.core.data.repository.ActivityRepository
import com.meucoach.core.data.repository.ProfileRepository
import com.meucoach.core.data.repository.TrashedActivity
import com.meucoach.core.data.repository.UserDataDeletion
import com.meucoach.core.data.repository.UserDataRepository
import com.meucoach.core.data.start.StartToRunStore
import com.meucoach.core.data.weather.WeatherRepository
import com.meucoach.core.domain.retention.TrashPolicy
import com.meucoach.core.model.weatherCoordinates
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import javax.inject.Inject

data class TrashItemUi(val id: String, val title: String, val detail: String, val daysRemaining: Int)

data class DataManagementUiState(
    val isExporting: Boolean = false,
    val isDeleting: Boolean = false,
    val isWeatherBusy: Boolean = false,
    val includeTrash: Boolean = false,
    val weatherEnabled: Boolean = false,
    val weatherCity: String? = null,
    val weatherCanEnable: Boolean = false,
    val trash: List<TrashItemUi> = emptyList(),
    val message: String? = null,
    val error: String? = null,
) {
    val isBusy: Boolean get() = isExporting || isDeleting || isWeatherBusy
}

private data class WeatherOptInUi(val enabled: Boolean, val city: String?, val canEnable: Boolean)

/** The data screen owns several independent boundaries; grouping them would hide ownership. */
@Suppress("LongParameterList")
@HiltViewModel
class DataManagementViewModel @Inject constructor(
    private val userData: UserDataRepository,
    private val activities: ActivityRepository,
    private val profiles: ProfileRepository,
    private val weather: WeatherRepository,
    private val weatherOptIn: WeatherOptInStore,
    private val staging: ImportStaging,
    private val resetCoordinator: DataResetter,
    private val firstRunMetrics: FirstRunMetricsStore,
    private val startToRun: StartToRunStore,
    private val coachConsent: CoachConsentStore,
    private val tutorial: TutorialStore,
    @ApplicationContext private val context: Context,
    private val timeProvider: TimeProvider,
) : ViewModel() {
    private val _uiState = MutableStateFlow(DataManagementUiState())
    val uiState: StateFlow<DataManagementUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            combine(
                activities.observeTrash(),
                timeProvider.today,
                profiles.observeProfile(),
                weatherOptIn.enabled,
            ) { items, _, profile, weatherEnabled ->
                WeatherOptInUi(
                    enabled = weatherEnabled,
                    city = profile?.city?.takeIf { it.isNotBlank() },
                    canEnable = profile?.weatherCoordinates() != null,
                ) to items
            }.collect { (weatherState, items) ->
                _uiState.update { state ->
                    state.copy(
                        trash = items.map { it.toUi() },
                        weatherEnabled = weatherState.enabled,
                        weatherCity = weatherState.city,
                        weatherCanEnable = weatherState.canEnable,
                    )
                }
            }
        }
    }

    fun currentDate(): java.time.LocalDate = timeProvider.currentDate()

    fun toggleIncludeTrash() {
        _uiState.update { it.copy(includeTrash = !it.includeTrash) }
    }

    /**
     * App-layer local state that Room does not hold (T-08): Start phase,
     * coach consent, weather opt-in and tutorial progress. The weather city
     * already travels inside the exported profile. No secrets live here:
     * the proxy token is build config, never a stored preference. Export is
     * still not a restore (MVP decision D10) — this only stops the reset
     * from silently covering more than the backup.
     */
    private suspend fun localStateJson(): JSONObject {
        val start = startToRun.state.first()
        return JSONObject()
            .put(
                "startToRun",
                JSONObject()
                    .put("stage", start.stage.name)
                    .put("week", start.week)
                    .put("weekStartedOn", start.weekStartedOn?.toString() ?: JSONObject.NULL)
                    .put("triageResult", start.triageResult.name)
                    .put("triageAnsweredOn", start.triageAnsweredOn?.toString() ?: JSONObject.NULL)
                    .put("triageVersion", start.triageVersion)
                    .put("graduated", start.graduated)
                    .put("graduatedOn", start.graduatedOn?.toString() ?: JSONObject.NULL),
            )
            .put(
                "coachConsent",
                JSONObject()
                    .put("consented", coachConsent.isConsented())
                    .put("version", coachConsent.consentVersion()),
            )
            .put("weather", JSONObject().put("enabled", weatherOptIn.isEnabled()))
            .put(
                "tutorial",
                JSONObject()
                    .put("introDone", tutorial.isIntroDone())
                    .put("introVersion", tutorial.introVersion()),
            )
    }

    /**
     * Turns the weather opt-in on/off. Enabling only stores the preference;
     * the first forecast belongs to the Today card (A6). Disabling stops the
     * network path and clears the local cache immediately.
     */
    fun setWeatherEnabled(enabled: Boolean) {
        val state = _uiState.value
        if (state.isBusy) return
        if (enabled && !state.weatherCanEnable) return
        if (enabled == weatherOptIn.isEnabled()) return
        weatherOptIn.setEnabled(enabled)
        if (enabled) {
            _uiState.update { it.copy(weatherEnabled = true, error = null) }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(weatherEnabled = false, isWeatherBusy = true, error = null) }
            val cleared = runCatching { weather.clear() }
            _uiState.update {
                it.copy(
                    isWeatherBusy = false,
                    error = cleared.exceptionOrNull()?.let {
                        "Não foi possível limpar o cache de clima."
                    },
                )
            }
        }
    }

    fun export(uri: Uri) {
        val state = _uiState.value
        if (state.isBusy) return
        viewModelScope.launch {
            _uiState.update { it.copy(isExporting = true, message = null, error = null) }
            val result = runCatching {
                val json = userData.exportJson(
                    firstRun = firstRunMetrics.toJson(),
                    includeTrash = state.includeTrash,
                    localState = localStateJson(),
                )
                withContext(Dispatchers.IO) {
                    val stream = context.contentResolver.openOutputStream(uri)
                        ?: error("Não foi possível abrir o arquivo escolhido.")
                    stream.use { output -> output.write(json.toByteArray(Charsets.UTF_8)) }
                }
            }
            _uiState.update { current ->
                result.fold(
                    onSuccess = {
                        current.copy(
                            isExporting = false,
                            message = if (state.includeTrash) {
                                "Backup exportado, incluindo os itens da lixeira."
                            } else {
                                "Backup exportado. Guarde o arquivo em um lugar seguro."
                            },
                        )
                    },
                    onFailure = { error ->
                        current.copy(
                            isExporting = false,
                            error = error.message ?: "Não foi possível exportar agora.",
                        )
                    },
                )
            }
        }
    }

    fun restoreActivity(id: String) {
        viewModelScope.launch {
            val restored = runCatching { activities.restoreActivity(id) }.getOrDefault(false)
            _uiState.update {
                if (restored) {
                    it.copy(message = "Atividade restaurada.", error = null)
                } else {
                    it.copy(error = "Não foi possível restaurar a atividade.")
                }
            }
        }
    }

    fun deletePermanently(id: String) {
        viewModelScope.launch {
            val purged = runCatching { activities.purgeActivity(id) }.getOrNull()
            if (purged != null) {
                purged.rawFilePath?.let { path -> runCatching { staging.delete(path) } }
                _uiState.update { it.copy(message = "Atividade apagada definitivamente.", error = null) }
            } else {
                _uiState.update { it.copy(error = "Não foi possível apagar a atividade.") }
            }
        }
    }

    fun deleteAllData() {
        if (_uiState.value.isBusy) return
        viewModelScope.launch {
            _uiState.update { it.copy(isDeleting = true, message = null, error = null) }
            val result = try {
                Result.success(resetCoordinator.reset())
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (error: Exception) {
                Result.failure(error)
            }
            _uiState.update { state ->
                result.fold(
                    onSuccess = { reset -> state.copy(isDeleting = false, message = reset.message()) },
                    onFailure = { error ->
                        state.copy(
                            isDeleting = false,
                            error = error.message ?: "Não foi possível apagar os dados agora.",
                        )
                    },
                )
            }
        }
    }

    fun consumeMessage() {
        _uiState.update { it.copy(message = null, error = null) }
    }

    private fun TrashedActivity.toUi(): TrashItemUi {
        val zone = timeProvider.zoneId.value
        return TrashItemUi(
            id = id,
            title = sportLabel(sport),
            detail = "${formatDistance(distance)} km · ${formatDuration(durationSec)} · " +
                "apagada em ${formatDateTime(deletedAt, zone)}",
            daysRemaining = TrashPolicy.daysRemaining(deletedAt, timeProvider.now()),
        )
    }

    private fun DataResetResult.message(): String {
        val base = deletion.message()
        if (failedCleanups.isEmpty()) return base
        return "$base Alguns arquivos não puderam ser removidos: ${failedCleanups.joinToString("; ")}."
    }

    private fun UserDataDeletion.message(): String {
        if (!removedAnything) return "Não havia dados para apagar."
        val base = "Dados apagados deste aparelho: " +
            "$activities ${plural(activities, "corrida", "corridas")}, " +
            "$checkIns ${plural(checkIns, "check-in", "check-ins")}, " +
            "$metrics ${plural(metrics, "dia", "dias")} de métricas e " +
            "$plans ${plural(plans, "plano", "planos")}."
        return "$base${coachMemoryNote()} O app volta para a configuração inicial."
    }

    private fun UserDataDeletion.coachMemoryNote(): String {
        if (coachTurns == 0) return ""
        return " O histórico do Coach também foi apagado " +
            "($coachTurns ${if (coachTurns == 1) "turno" else "turnos"})."
    }

    private fun plural(count: Int, singular: String, plural: String): String = if (count == 1) singular else plural
}
