package com.meucoach.app.di

import android.content.Context
import androidx.work.WorkManager
import com.meucoach.app.coach.CoachDeviceBudgetSource
import com.meucoach.app.coach.CoachDeviceProbe
import com.meucoach.app.coach.CoachDownloadScheduler
import com.meucoach.app.coach.CoachLocalRuntime
import com.meucoach.app.coach.CoachLocalSettings
import com.meucoach.app.coach.CoachModelDownloader
import com.meucoach.app.coach.CoachModelStore
import com.meucoach.app.coach.FileCoachModelStore
import com.meucoach.app.coach.WorkManagerCoachDownloadScheduler
import com.meucoach.app.coach.litert.LiteRtCoachApi
import com.meucoach.app.coach.litert.LiteRtLocalEngine
import com.meucoach.app.coach.litert.LocalCoachEngine
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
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
    fun provideLocalCoachEngine(@ApplicationContext context: Context, modelStore: CoachModelStore): LocalCoachEngine =
        LiteRtLocalEngine(context, modelStore)

    @Provides
    @Singleton
    fun provideLiteRtCoachApi(engine: LocalCoachEngine): LiteRtCoachApi = LiteRtCoachApi(engine)

    @Provides
    @Singleton
    fun provideCoachLocalRuntime(api: LiteRtCoachApi): CoachLocalRuntime = api
}
