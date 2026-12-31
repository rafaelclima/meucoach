package com.meucoach.app.ui.data.coach

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.meucoach.app.coach.CoachDeviceBudget
import com.meucoach.app.coach.CoachDeviceBudgetSource
import com.meucoach.app.coach.CoachLivreCloudConfig
import com.meucoach.app.coach.CoachLivreCloudConsent
import com.meucoach.app.coach.CoachLivreRoutingPreference
import com.meucoach.app.coach.CoachLocalRuntime
import com.meucoach.app.coach.CoachLocalSettings
import com.meucoach.app.coach.CoachModel
import com.meucoach.app.coach.CoachModelCatalog
import com.meucoach.app.coach.CoachModelInfo
import com.meucoach.app.coach.CoachModelState
import com.meucoach.app.coach.CoachModelStore
import com.meucoach.app.coach.SharedPreferencesCoachLivreCloudConsentStore
import com.meucoach.app.coach.SharedPreferencesCoachLivreRoutingStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.assertj.core.api.Assertions.assertThat
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class CoachOfflineViewModelTest {
    private lateinit var context: Context
    private val dispatcher = UnconfinedTestDispatcher()
    private lateinit var store: FakeStore
    private lateinit var settings: CoachLocalSettings
    private lateinit var runtime: FakeRuntime
    private lateinit var budget: FakeBudget
    private lateinit var routingStore: SharedPreferencesCoachLivreRoutingStore
    private lateinit var consentStore: SharedPreferencesCoachLivreCloudConsentStore
    private lateinit var viewModel: CoachOfflineViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        context = ApplicationProvider.getApplicationContext<Context>()
        settings = CoachLocalSettings(context).apply { reset() }
        clearCoachPrefs()
        store = FakeStore()
        runtime = FakeRuntime()
        budget = FakeBudget(supported = true)
        routingStore = SharedPreferencesCoachLivreRoutingStore(context)
        consentStore = SharedPreferencesCoachLivreCloudConsentStore(context)
        viewModel = createViewModel(proxyConfigured = true)
    }

    private fun createViewModel(proxyConfigured: Boolean): CoachOfflineViewModel = CoachOfflineViewModel(
        modelStore = store,
        deviceProbe = budget,
        settings = settings,
        localRuntime = runtime,
        routingStore = routingStore,
        cloudConsentStore = consentStore,
        cloudConfig = CoachLivreCloudConfig(proxyConfigured = proxyConfigured),
    )

    private fun clearCoachPrefs() {
        context.getSharedPreferences(SharedPreferencesCoachLivreRoutingStore.PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
        context.getSharedPreferences(SharedPreferencesCoachLivreCloudConsentStore.PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `starts downloadable and asks for the license before downloading`() {
        assertThat(viewModel.uiState.value.modelState).isEqualTo(CoachModelState.NotInstalled)
        assertThat(viewModel.uiState.value.canDownload).isTrue()

        viewModel.requestDownload()

        assertThat(viewModel.uiState.value.showLicense).isTrue()
        assertThat(store.downloads).isZero()
    }

    @Test
    fun `accepting the license starts the download and stores the acceptance`() {
        viewModel.requestDownload()
        viewModel.acceptLicenseAndDownload()

        assertThat(store.downloads).isEqualTo(1)
        assertThat(viewModel.uiState.value.showLicense).isFalse()
        assertThat(settings.isLicenseAccepted(CoachModelCatalog.default)).isTrue()
    }

    @Test
    fun `installed model can be deleted and closes the runtime`() {
        val info = installedInfo()
        store.installedInfo = info
        store.publish(CoachModelState.Installed(info))
        viewModel.requestDownload()

        viewModel.deleteModel()

        assertThat(store.deleted).isEqualTo(1)
        assertThat(store.deletedModel).isEqualTo(CoachModelCatalog.default)
        assertThat(runtime.closed).isTrue()
        assertThat(viewModel.uiState.value.message)
            .contains("${CoachModelCatalog.default.displayName} apagado")
    }

    @Test
    fun `selecting E2B changes the choice and asks for its license`() {
        viewModel.selectModel(CoachModelCatalog.Gemma4_E2B)

        assertThat(viewModel.uiState.value.model.id).isEqualTo(CoachModelCatalog.Gemma4_E2B.id)
        assertThat(store.selectedModel().id).isEqualTo(CoachModelCatalog.Gemma4_E2B.id)
        assertThat(viewModel.uiState.value.licenseAccepted).isFalse()
    }

    @Test
    fun `model cannot be changed during a download`() {
        store.publish(CoachModelState.Downloading(1, 10))
        viewModel.selectModel(CoachModelCatalog.Gemma4_E2B)

        assertThat(viewModel.uiState.value.model.id).isEqualTo(CoachModelCatalog.default.id)
        assertThat(viewModel.uiState.value.message).contains("Termine ou cancele")
    }

    @Test
    fun `toggle stores the opt-out`() {
        viewModel.setEnabled(false)

        assertThat(settings.isEnabled()).isFalse()
        assertThat(viewModel.uiState.value.enabled).isFalse()
    }

    @Test
    fun `unsupported device cannot download`() {
        budget.supported = false
        viewModel.refresh()

        assertThat(viewModel.uiState.value.supported).isFalse()
        assertThat(viewModel.uiState.value.canDownload).isFalse()
        viewModel.requestDownload()
        assertThat(store.downloads).isZero()
    }

    @Test
    fun `default routing is prefer device with cloud off and no consent writes`() {
        val state = viewModel.uiState.value

        assertThat(state.preference).isEqualTo(CoachLivreRoutingPreference.LOCAL)
        assertThat(state.cloudActivated).isFalse()
        assertThat(state.cloudConfigured).isTrue()
        assertThat(state.showCloudConsent).isFalse()
        assertThat(routingStore.current()).isEqualTo(CoachLivreRoutingPreference.LOCAL)
        assertThat(consentStore.isActivated()).isFalse()
    }

    @Test
    fun `selecting AUTO without consent opens dialog and persists neither AUTO nor activation`() {
        viewModel.selectRouting(CoachLivreRoutingPreference.AUTO)

        val state = viewModel.uiState.value
        assertThat(state.showCloudConsent).isTrue()
        assertThat(state.preference).isEqualTo(CoachLivreRoutingPreference.LOCAL)
        assertThat(state.cloudActivated).isFalse()
        assertThat(routingStore.current()).isEqualTo(CoachLivreRoutingPreference.LOCAL)
        assertThat(consentStore.isActivated()).isFalse()
    }

    @Test
    fun `accepting cloud consent writes current version before AUTO`() {
        viewModel.selectRouting(CoachLivreRoutingPreference.AUTO)
        viewModel.acceptCloudConsent()

        val state = viewModel.uiState.value
        assertThat(state.showCloudConsent).isFalse()
        assertThat(state.preference).isEqualTo(CoachLivreRoutingPreference.AUTO)
        assertThat(state.cloudActivated).isTrue()
        assertThat(consentStore.isActivated()).isTrue()
        assertThat(consentStore.activated.value).isTrue()
        assertThat(routingStore.current()).isEqualTo(CoachLivreRoutingPreference.AUTO)
        assertThat(
            context.getSharedPreferences(SharedPreferencesCoachLivreCloudConsentStore.PREFS_NAME, Context.MODE_PRIVATE)
                .getInt(SharedPreferencesCoachLivreCloudConsentStore.KEY_ACCEPTED_TEXT_VERSION, -1),
        ).isEqualTo(CoachLivreCloudConsent.CURRENT_VERSION)
    }

    @Test
    fun `declining cloud consent keeps local preference and activation untouched`() {
        viewModel.selectRouting(CoachLivreRoutingPreference.AUTO)
        viewModel.declineCloudConsent()

        val state = viewModel.uiState.value
        assertThat(state.showCloudConsent).isFalse()
        assertThat(state.preference).isEqualTo(CoachLivreRoutingPreference.LOCAL)
        assertThat(state.cloudActivated).isFalse()
        assertThat(routingStore.current()).isEqualTo(CoachLivreRoutingPreference.LOCAL)
        assertThat(consentStore.isActivated()).isFalse()
    }

    @Test
    fun `existing consent allows selecting AUTO without dialog`() {
        consentStore.accept()

        viewModel.selectRouting(CoachLivreRoutingPreference.AUTO)

        val state = viewModel.uiState.value
        assertThat(state.showCloudConsent).isFalse()
        assertThat(state.preference).isEqualTo(CoachLivreRoutingPreference.AUTO)
        assertThat(state.cloudActivated).isTrue()
        assertThat(routingStore.current()).isEqualTo(CoachLivreRoutingPreference.AUTO)
    }

    @Test
    fun `revoking cloud consent returns to local and disables activation`() {
        viewModel.selectRouting(CoachLivreRoutingPreference.AUTO)
        viewModel.acceptCloudConsent()

        viewModel.revokeCloudConsent()

        val state = viewModel.uiState.value
        assertThat(state.cloudActivated).isFalse()
        assertThat(state.preference).isEqualTo(CoachLivreRoutingPreference.LOCAL)
        assertThat(consentStore.isActivated()).isFalse()
        assertThat(routingStore.current()).isEqualTo(CoachLivreRoutingPreference.LOCAL)
        assertThat(state.message).contains("revogado")
    }

    @Test
    fun `selecting local keeps consent but stores local and sends nothing`() {
        viewModel.selectRouting(CoachLivreRoutingPreference.AUTO)
        viewModel.acceptCloudConsent()

        viewModel.selectRouting(CoachLivreRoutingPreference.LOCAL)

        val state = viewModel.uiState.value
        assertThat(state.preference).isEqualTo(CoachLivreRoutingPreference.LOCAL)
        assertThat(routingStore.current()).isEqualTo(CoachLivreRoutingPreference.LOCAL)
        assertThat(state.cloudActivated).isTrue()
    }

    @Test
    fun `AUTO without configured proxy explains honest state and never asks consent`() {
        val vm = createViewModel(proxyConfigured = false)

        vm.selectRouting(CoachLivreRoutingPreference.AUTO)

        val state = vm.uiState.value
        assertThat(state.cloudConfigured).isFalse()
        assertThat(state.showCloudConsent).isFalse()
        assertThat(state.preference).isEqualTo(CoachLivreRoutingPreference.LOCAL)
        assertThat(state.cloudActivated).isFalse()
        assertThat(state.message).contains("não está configurada")
        assertThat(routingStore.current()).isEqualTo(CoachLivreRoutingPreference.LOCAL)
        assertThat(consentStore.isActivated()).isFalse()
    }

    private fun installedInfo() = CoachModelInfo(
        id = CoachModelCatalog.default.id,
        version = CoachModelCatalog.default.version,
        sha256 = CoachModelCatalog.default.sha256,
        bytes = CoachModelCatalog.default.bytes,
        path = "/tmp/model.litertlm",
        license = CoachModelCatalog.default.license,
    )

    private class FakeStore : CoachModelStore {
        private val mutable = MutableStateFlow<CoachModelState>(CoachModelState.Checking)
        override val state: StateFlow<CoachModelState> = mutable.asStateFlow()
        var installedInfo: CoachModelInfo? = null
        var selected: CoachModel = CoachModelCatalog.default
        var downloads = 0
        var deleted = 0
        var deletedModel: CoachModel? = null

        fun publish(state: CoachModelState) {
            mutable.value = state
        }

        override fun selectedModel(): CoachModel = selected

        override fun chooseModel(model: CoachModel) {
            selected = model
        }

        override suspend fun installed(): CoachModelInfo? = installedInfo?.takeIf { it.id == selected.id }

        override suspend fun installed(model: CoachModel): CoachModelInfo? = installedInfo?.takeIf { it.id == model.id }

        override suspend fun refresh() {
            mutable.value = installedInfo?.takeIf { it.id == selected.id }
                ?.let { CoachModelState.Installed(it) }
                ?: CoachModelState.NotInstalled
        }

        override suspend fun download(model: CoachModel): Boolean {
            downloads += 1
            mutable.value = CoachModelState.Downloading(0, model.bytes)
            return true
        }

        override suspend fun delete() {
            deleted += 1
            deletedModel = null
            installedInfo = null
            mutable.value = CoachModelState.NotInstalled
        }

        override suspend fun delete(model: CoachModel) {
            deleted += 1
            deletedModel = model
            if (installedInfo?.id == model.id) installedInfo = null
            mutable.value = CoachModelState.NotInstalled
        }

        override fun cancelDownload() {
            mutable.value = CoachModelState.NotInstalled
        }

        override fun freeBytes(): Long = Long.MAX_VALUE
    }

    private class FakeRuntime : CoachLocalRuntime {
        var closed = false

        override suspend fun warmUp() = Unit

        override suspend fun close() {
            closed = true
        }
    }

    private class FakeBudget(var supported: Boolean) : CoachDeviceBudgetSource {
        override fun evaluate(): CoachDeviceBudget = CoachDeviceBudget(
            totalRamBytes = 11_350_000_000L,
            freeStorageBytes = if (supported) 53_000_000_000L else 100_000_000L,
            isArm64 = true,
            isLowRamDevice = false,
        )
    }
}
