package com.meucoach.app.coach.litert

import android.content.Context
import com.meucoach.app.application.LowImpactWalkStore
import com.meucoach.app.coach.CoachLocalSettings
import com.meucoach.app.coach.CoachModel
import com.meucoach.app.coach.CoachModelCatalog
import com.meucoach.app.coach.CoachModelInfo
import com.meucoach.app.coach.CoachModelState
import com.meucoach.app.coach.CoachModelStore
import com.meucoach.app.di.CoachModule
import com.meucoach.app.weather.TreadmillHeatOverrideStore
import com.meucoach.core.data.health.HealthSyncStore
import com.meucoach.core.data.start.StartToRunStore
import com.meucoach.core.model.TrainingStage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.runBlocking
import org.assertj.core.api.Assertions.assertThat
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.time.Instant
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class CoachLivreProvidersTest {

    private lateinit var context: Context
    private lateinit var healthSync: HealthSyncStore
    private lateinit var treadmill: TreadmillHeatOverrideStore
    private lateinit var lowImpact: LowImpactWalkStore
    private lateinit var localSettings: CoachLocalSettings
    private lateinit var modelStore: FakeModelStore

    @Before
    fun setUp() {
        context = RuntimeEnvironment.getApplication()
        healthSync = HealthSyncStore(context, "test-health")
        treadmill = TreadmillHeatOverrideStore(context, "test-treadmill")
        lowImpact = LowImpactWalkStore(context, "test-low-impact")
        localSettings = CoachLocalSettings(context)
        modelStore = FakeModelStore()
        healthSync.reset()
        treadmill.reset()
        lowImpact.reset()
        localSettings.reset()
    }

    @Test
    fun `app state provider maps the real stores into snapshots`() = runBlocking {
        val today = LocalDate.of(2026, 12, 23)
        healthSync.markSynced(Instant.parse("2026-12-23T10:00:00Z"), today)
        treadmill.setTreadmill(today, true)
        lowImpact.setAccepted(today, true)
        localSettings.setEnabled(false)
        localSettings.acceptLicense(modelStore.selectedModel())

        val snapshot = CoachModule.coachAppStateProvider(
            healthSync,
            treadmill,
            lowImpact,
            modelStore,
            localSettings,
        )()

        assertThat(snapshot).isNotNull
        assertThat(snapshot!!.healthSync?.lastSyncedDate).isEqualTo("2026-12-23")
        assertThat(snapshot.healthSync?.lastSyncedAt).isEqualTo("2026-12-23T10:00:00Z")
        assertThat(snapshot.treadmillOverrideDate).isEqualTo("2026-12-23")
        assertThat(snapshot.lowImpactWalkDate).isEqualTo("2026-12-23")
        assertThat(snapshot.coachLocal?.enabled).isFalse()
        assertThat(snapshot.coachLocal?.licenseAccepted).isTrue()
        assertThat(snapshot.coachModel?.installed).isFalse()
        assertThat(snapshot.coachModel?.selectedModelId).isEqualTo(modelStore.selectedModel().id)
        assertThat(snapshot.coachModel?.state).isEqualTo("NOT_INSTALLED")
        Unit
    }

    @Test
    fun `unset stores keep date fields null never false`() = runBlocking {
        val snapshot = CoachModule.coachAppStateProvider(
            healthSync,
            treadmill,
            lowImpact,
            modelStore,
            localSettings,
        )()

        assertThat(snapshot).isNotNull
        assertThat(snapshot!!.treadmillOverrideDate).isNull()
        assertThat(snapshot.lowImpactWalkDate).isNull()
        assertThat(snapshot.healthSync?.lastSyncedDate).isNull()
        assertThat(snapshot.healthSync?.lastSyncedAt).isNull()
        assertThat(snapshot.healthSync?.lastAttemptAt).isNull()
        Unit
    }

    @Test
    fun `start to run provider reads the store state`() = runBlocking {
        val store = StartToRunStore(context)
        store.reset()
        val provider = CoachModule.coachStartToRunProvider(store)

        assertThat(provider()?.stage).isEqualTo(TrainingStage.STANDARD)
        store.start(LocalDate.of(2026, 12, 23))
        val started = provider()
        assertThat(started?.stage).isEqualTo(TrainingStage.START_TO_RUN)
        assertThat(started?.week).isEqualTo(1)
        Unit
    }

    private class FakeModelStore : CoachModelStore {
        private val _state = MutableStateFlow<CoachModelState>(CoachModelState.NotInstalled)
        override val state: StateFlow<CoachModelState> = _state

        override fun selectedModel(): CoachModel = CoachModelCatalog.Gemma4_E2B

        override fun chooseModel(model: CoachModel) = Unit

        override suspend fun installed(): CoachModelInfo? = null

        override suspend fun installed(model: CoachModel): CoachModelInfo? = null

        override suspend fun refresh() = Unit

        override suspend fun download(model: CoachModel): Boolean = false

        override suspend fun delete() = Unit

        override suspend fun delete(model: CoachModel) = Unit

        override fun cancelDownload() = Unit

        override fun freeBytes(): Long = 0L
    }
}
