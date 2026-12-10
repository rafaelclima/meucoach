package com.meucoach.app.di

import com.meucoach.app.BuildConfig
import com.meucoach.app.coach.CoachDeviceProbe
import com.meucoach.app.coach.CoachLocalSettings
import com.meucoach.app.coach.CoachModelStore
import com.meucoach.app.coach.DeviceCoachCapabilitySource
import com.meucoach.app.coach.L2PendingNanoStatusProvider
import com.meucoach.app.coach.litert.LiteRtCoachApi
import com.meucoach.app.data.DataResetCoordinator
import com.meucoach.app.data.DataResetter
import com.meucoach.app.time.ProfileTimeProvider
import com.meucoach.app.time.TimeProvider
import com.meucoach.core.data.coach.CoachApi
import com.meucoach.core.data.coach.CoachCapabilitySource
import com.meucoach.core.data.coach.CoachNanoStatusProvider
import com.meucoach.core.data.coach.DisabledCoachApi
import com.meucoach.core.data.coach.HttpCoachApi
import com.meucoach.core.data.coach.RoutingCoachApi
import com.meucoach.core.data.repository.ProfileRepository
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import java.time.Clock
import javax.inject.Qualifier
import javax.inject.Singleton

@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class ApplicationScope

@Module
@InstallIn(SingletonComponent::class)
object AppModule {
    @Provides
    @Singleton
    @ApplicationScope
    fun provideApplicationScope(): CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /** One clock for repositories, schedulers and the [TimeProvider]. */
    @Provides
    @Singleton
    fun provideClock(): Clock = Clock.systemUTC()

    @Provides
    @Singleton
    fun provideTimeProvider(
        profileRepository: ProfileRepository,
        clock: Clock,
        @ApplicationScope scope: CoroutineScope,
    ): TimeProvider = ProfileTimeProvider(profileRepository, clock, scope)

    @Provides
    @Singleton
    fun provideDataResetter(coordinator: DataResetCoordinator): DataResetter = coordinator

    @Provides
    @Singleton
    fun provideCoachNanoStatus(): CoachNanoStatusProvider = L2PendingNanoStatusProvider()

    @Provides
    @Singleton
    fun provideCoachCapabilitySource(
        nanoStatus: CoachNanoStatusProvider,
        modelStore: CoachModelStore,
        localSettings: CoachLocalSettings,
        deviceProbe: CoachDeviceProbe,
    ): CoachCapabilitySource = DeviceCoachCapabilitySource(
        nanoStatus = nanoStatus,
        modelStore = modelStore,
        localSettings = localSettings,
        deviceProbe = deviceProbe,
    )

    @Provides
    @Singleton
    fun provideCoachApi(capabilitySource: CoachCapabilitySource, local: LiteRtCoachApi): CoachApi {
        val url = BuildConfig.COACH_PROXY_URL
        val token = BuildConfig.COACH_PROXY_TOKEN
        val remote = if (url.isBlank() || token.isBlank()) {
            DisabledCoachApi()
        } else {
            HttpCoachApi(baseUrl = url, token = token)
        }
        // L5.1: o padrão é local → proxy → determinístico. A decisão real é do
        // runtime (modelo instalado + switch on); `-PcoachLocalRouting=false` é
        // o kill switch de build e entrega o proxy direto.
        if (!BuildConfig.COACH_LOCAL_ROUTING) {
            return remote
        }
        return RoutingCoachApi(capabilitySource, local, remote)
    }
}
