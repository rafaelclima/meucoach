package com.meucoach.app.coach

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.runBlocking
import org.assertj.core.api.Assertions.assertThat
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLog
import java.io.IOException

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class CoachLivreLocalAvailabilityProbeTest {
    private lateinit var context: Context
    private lateinit var localSettings: CoachLocalSettings
    private lateinit var modelStore: FakeModelStore
    private lateinit var probe: CoachModelLocalAvailabilityProbe

    @Before
    fun setUp() {
        context = RuntimeEnvironment.getApplication()
        localSettings = CoachLocalSettings(context).apply { reset() }
        modelStore = FakeModelStore()
        probe = CoachModelLocalAvailabilityProbe(modelStore, localSettings)
    }

    @Test
    fun `installed model with switch enabled is available`(): Unit = runBlocking {
        modelStore.installedInfo = installedInfo()

        assertThat(probe.check()).isEqualTo(CoachLivreLocalAvailability.AVAILABLE)
        assertThat(probe.check().available).isTrue()
        assertThat(modelStore.installedCalls).isEqualTo(2)
        assertThat(modelStore.refreshCalls).isZero()
        assertThat(modelStore.downloadCalls).isZero()
        assertThat(modelStore.selectedModelCalls).isZero()
    }

    @Test
    fun `disabled switch reports disabled even with an installed model`(): Unit = runBlocking {
        modelStore.installedInfo = installedInfo()
        localSettings.setEnabled(false)

        assertThat(probe.check()).isEqualTo(CoachLivreLocalAvailability.DISABLED)
        assertThat(modelStore.installedCalls).isZero()
    }

    @Test
    fun `missing or unknown model is conservative unavailable`(): Unit = runBlocking {
        assertThat(probe.check()).isEqualTo(CoachLivreLocalAvailability.MODEL_ABSENT)
        assertThat(modelStore.installedCalls).isEqualTo(1)
    }

    @Test
    fun `read failure is typed unknown and stays unavailable for fallback`(): Unit = runBlocking {
        modelStore.installedFailure = IOException("synthetic read failure")

        val result = probe.check()

        assertThat(result).isEqualTo(CoachLivreLocalAvailability.UNKNOWN)
        assertThat(result.available).isFalse()
        assertThat(modelStore.installedCalls).isEqualTo(1)
    }

    @Test
    fun `probe never starts warmup inference or logs model path and hash`(): Unit = runBlocking {
        ShadowLog.clear()
        modelStore.installedInfo = installedInfo()

        probe.check()

        val logs = ShadowLog.getLogs().joinToString("\n") { it.msg.orEmpty() }
        assertThat(logs).doesNotContain("/private/models")
        assertThat(logs).doesNotContain("synthetic-sha256")
        assertThat(logs).doesNotContain("model.litertlm")
        assertThat(modelStore.refreshCalls).isZero()
    }

    private fun installedInfo() = CoachModelInfo(
        id = CoachModelCatalog.default.id,
        version = CoachModelCatalog.default.version,
        sha256 = "synthetic-sha256",
        bytes = CoachModelCatalog.default.bytes,
        path = "/private/models/model.litertlm",
        license = CoachModelCatalog.default.license,
    )

    private class FakeModelStore : CoachModelStore {
        private val mutable = MutableStateFlow<CoachModelState>(CoachModelState.NotInstalled)
        override val state: StateFlow<CoachModelState> = mutable.asStateFlow()
        var installedInfo: CoachModelInfo? = null
        var installedFailure: Throwable? = null
        var installedCalls = 0
        var refreshCalls = 0
        var downloadCalls = 0
        var selectedModelCalls = 0

        override fun selectedModel(): CoachModel {
            selectedModelCalls++
            return CoachModelCatalog.default
        }

        override fun chooseModel(model: CoachModel) = Unit

        override suspend fun installed(): CoachModelInfo? {
            installedCalls++
            installedFailure?.let { throw it }
            return installedInfo
        }

        override suspend fun installed(model: CoachModel): CoachModelInfo? = installed()

        override suspend fun refresh() {
            refreshCalls++
        }

        override suspend fun download(model: CoachModel): Boolean {
            downloadCalls++
            return false
        }

        override suspend fun delete() = Unit

        override suspend fun delete(model: CoachModel) = Unit

        override fun cancelDownload() = Unit

        override fun freeBytes(): Long = 0L
    }
}
