package com.meucoach.app.ui.data.coach

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.meucoach.app.coach.CoachDeviceBudget
import com.meucoach.app.coach.CoachDeviceBudgetSource
import com.meucoach.app.coach.CoachLocalRuntime
import com.meucoach.app.coach.CoachLocalSettings
import com.meucoach.app.coach.CoachModel
import com.meucoach.app.coach.CoachModelCatalog
import com.meucoach.app.coach.CoachModelInfo
import com.meucoach.app.coach.CoachModelState
import com.meucoach.app.coach.CoachModelStore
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
    private val dispatcher = UnconfinedTestDispatcher()
    private lateinit var store: FakeStore
    private lateinit var settings: CoachLocalSettings
    private lateinit var runtime: FakeRuntime
    private lateinit var budget: FakeBudget
    private lateinit var viewModel: CoachOfflineViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        val context = ApplicationProvider.getApplicationContext<Context>()
        settings = CoachLocalSettings(context).apply { reset() }
        store = FakeStore()
        runtime = FakeRuntime()
        budget = FakeBudget(supported = true)
        viewModel = CoachOfflineViewModel(
            modelStore = store,
            deviceProbe = budget,
            settings = settings,
            localRuntime = runtime,
        )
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

        override fun close() {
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
