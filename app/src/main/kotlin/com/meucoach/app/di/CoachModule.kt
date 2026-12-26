package com.meucoach.app.di

import android.content.Context
import androidx.work.WorkManager
import com.meucoach.app.application.LowImpactWalkStore
import com.meucoach.app.coach.CoachDeviceBudgetSource
import com.meucoach.app.coach.CoachDeviceProbe
import com.meucoach.app.coach.CoachDownloadScheduler
import com.meucoach.app.coach.CoachLocalRuntime
import com.meucoach.app.coach.CoachLocalSettings
import com.meucoach.app.coach.CoachModelDownloader
import com.meucoach.app.coach.CoachModelState
import com.meucoach.app.coach.CoachModelStore
import com.meucoach.app.coach.FileCoachModelStore
import com.meucoach.app.coach.WorkManagerCoachDownloadScheduler
import com.meucoach.app.coach.litert.CoachLivreAnswerEngine
import com.meucoach.app.coach.litert.CoachLivreBackend
import com.meucoach.app.coach.litert.CoachLivreEngine
import com.meucoach.app.coach.litert.LiteRtCoachLivreBackend
import com.meucoach.app.coach.litert.LiteRtLocalEngine
import com.meucoach.app.coach.litert.LocalCoachEngine
import com.meucoach.app.weather.TreadmillHeatOverrideStore
import com.meucoach.core.data.coach.gateway.RoomCoachDataGateway
import com.meucoach.core.data.db.MeuCoachDatabase
import com.meucoach.core.data.health.HealthSyncStore
import com.meucoach.core.data.start.StartToRunStore
import com.meucoach.core.domain.coach.gateway.AppStateInput
import com.meucoach.core.domain.coach.gateway.CoachDataGateway
import com.meucoach.core.domain.coach.gateway.CoachLocalSnapshot
import com.meucoach.core.domain.coach.gateway.CoachModelSnapshot
import com.meucoach.core.domain.coach.gateway.HealthSyncSnapshot
import com.meucoach.core.domain.prescription.StartToRunState
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.flow.first
import java.time.Clock
import javax.inject.Singleton

/**
 * L3 wiring: model download, local engine and the LiteRT `CoachApi`.
 * The routing flag still lives in `AppModule`, so local only answers when
 * `-PcoachLocalRouting=true` and the device has an installed model.
 */
@Module
@InstallIn(SingletonComponent::class)
object CoachModule {
    @Provides
    @Singleton
    fun provideCoachDownloadScheduler(workManager: WorkManager): CoachDownloadScheduler =
        WorkManagerCoachDownloadScheduler(workManager)

    @Provides
    @Singleton
    fun provideFileCoachModelStore(
        @ApplicationContext context: Context,
        scheduler: CoachDownloadScheduler,
    ): FileCoachModelStore = FileCoachModelStore(context, scheduler)

    @Provides
    @Singleton
    fun provideCoachModelStore(store: FileCoachModelStore): CoachModelStore = store

    @Provides
    @Singleton
    fun provideCoachLocalSettings(@ApplicationContext context: Context): CoachLocalSettings =
        CoachLocalSettings(context)

    @Provides
    @Singleton
    fun provideCoachDeviceProbe(@ApplicationContext context: Context): CoachDeviceProbe = CoachDeviceProbe(context)

    @Provides
    @Singleton
    fun provideCoachDeviceBudgetSource(probe: CoachDeviceProbe): CoachDeviceBudgetSource = probe

    @Provides
    @Singleton
    fun provideCoachModelDownloader(): CoachModelDownloader = CoachModelDownloader()

    @Provides
    @Singleton
    fun provideLiteRtLocalEngine(
        @ApplicationContext context: Context,
        modelStore: CoachModelStore,
    ): LiteRtLocalEngine = LiteRtLocalEngine(context, modelStore)

    @Provides
    @Singleton
    fun provideLocalCoachEngine(engine: LiteRtLocalEngine): LocalCoachEngine = engine

    @Provides
    @Singleton
    fun provideCoachLocalRuntime(engine: LiteRtLocalEngine): CoachLocalRuntime = object : CoachLocalRuntime {
        override val lastMetrics = engine.lastMetrics

        override suspend fun warmUp() = engine.warmUp()

        override fun close() = engine.close()
    }

    @Provides
    @Singleton
    fun provideCoachLivreBackend(engine: LiteRtLocalEngine): CoachLivreBackend = LiteRtCoachLivreBackend(engine)

    /**
     * CL-02b wiring (CL-04a): the read-only gateway with the app-module stores
     * behind [AppStateInput], so `core:data` never references `:app`. Without
     * a provider the gateway keeps those fields `null`, never `false`.
     */
    @Provides
    @Singleton
    @Suppress("LongParameterList")
    fun provideCoachDataGateway(
        database: MeuCoachDatabase,
        clock: Clock,
        startToRunStore: StartToRunStore,
        healthSyncStore: HealthSyncStore,
        treadmillStore: TreadmillHeatOverrideStore,
        lowImpactStore: LowImpactWalkStore,
        modelStore: CoachModelStore,
        localSettings: CoachLocalSettings,
    ): CoachDataGateway = RoomCoachDataGateway(
        database = database,
        clock = clock,
        startToRunProvider = coachStartToRunProvider(startToRunStore),
        appStateProvider = coachAppStateProvider(
            healthSyncStore,
            treadmillStore,
            lowImpactStore,
            modelStore,
            localSettings,
        ),
    )

    @Provides
    @Singleton
    fun provideCoachLivreEngine(backend: CoachLivreBackend, gateway: CoachDataGateway): CoachLivreAnswerEngine =
        CoachLivreEngine(backend, gateway)

    /** Reads the persisted Start phase for `get_profile`/`get_app_state`. */
    internal fun coachStartToRunProvider(store: StartToRunStore): suspend () -> StartToRunState? = {
        store.state.first()
    }

    /**
     * Maps the app-module stores into the typed `get_app_state` snapshot.
     * Unset values stay `null` (dates before any sync/choice), never `false`;
     * model paths, hashes and failure messages never leave the store.
     */
    internal fun coachAppStateProvider(
        healthSyncStore: HealthSyncStore,
        treadmillStore: TreadmillHeatOverrideStore,
        lowImpactStore: LowImpactWalkStore,
        modelStore: CoachModelStore,
        localSettings: CoachLocalSettings,
    ): suspend () -> AppStateInput? = {
        val selected = modelStore.selectedModel()
        AppStateInput(
            healthSync = HealthSyncSnapshot(
                lastSyncedDate = healthSyncStore.lastSyncedDate()?.toString(),
                lastSyncedAt = healthSyncStore.lastSyncedAt()?.toString(),
                lastAttemptAt = healthSyncStore.lastAttemptAt()?.toString(),
            ),
            treadmillOverrideDate = treadmillStore.overriddenDate.value?.toString(),
            lowImpactWalkDate = lowImpactStore.acceptedDate.value?.toString(),
            coachModel = CoachModelSnapshot(
                installed = modelStore.installed() != null,
                selectedModelId = selected.id,
                state = modelStore.state.value.stateName(),
            ),
            coachLocal = CoachLocalSnapshot(
                enabled = localSettings.isEnabled(),
                licenseAccepted = localSettings.isLicenseAccepted(selected),
            ),
        )
    }

    private fun CoachModelState.stateName(): String = when (this) {
        CoachModelState.Checking -> "CHECKING"
        CoachModelState.NotInstalled -> "NOT_INSTALLED"
        is CoachModelState.Downloading -> "DOWNLOADING"
        CoachModelState.Verifying -> "VERIFYING"
        is CoachModelState.Installed -> "INSTALLED"
        is CoachModelState.InsufficientSpace -> "INSUFFICIENT_SPACE"
        is CoachModelState.Failed -> "FAILED"
    }
}
