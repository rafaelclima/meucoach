package com.meucoach.app.di

import com.meucoach.app.coach.CoachDeviceProbe
import com.meucoach.app.coach.CoachLocalSettings
import com.meucoach.app.coach.CoachModelStore
import com.meucoach.app.coach.DeviceCoachCapabilitySource
import com.meucoach.app.coach.L2PendingNanoStatusProvider
import com.meucoach.app.data.DataResetCoordinator
import com.meucoach.app.data.DataResetter
import com.meucoach.app.time.ProfileTimeProvider
import com.meucoach.app.time.TimeProvider
import com.meucoach.core.data.coach.CoachCapabilitySource
import com.meucoach.core.data.coach.CoachNanoStatusProvider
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

    // CL-08 (fatia local): no CoachApi binding in the app graph — the Coach
    // Livre engine is the only path. HttpCoachApi/RoutingCoachApi/
    // DisabledCoachApi stay untouched in core:data until the D-05 soak slice
    // removes the proxy/token from the APK.
}
