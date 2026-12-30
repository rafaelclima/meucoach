package com.meucoach.app.di

import android.content.Context
import com.meucoach.app.BuildConfig
import com.meucoach.app.application.GetSessionComparison
import com.meucoach.app.application.LowImpactWalkStore
import com.meucoach.app.application.TrainingSignalSource
import com.meucoach.app.application.WeeklyReviewAssembler
import com.meucoach.app.coach.CoachGuardsSource
import com.meucoach.app.coach.CoachLastRunSource
import com.meucoach.app.coach.CoachNextSource
import com.meucoach.app.coach.CoachPlanSource
import com.meucoach.app.coach.CoachProgressSource
import com.meucoach.app.coach.CoachReviewSource
import com.meucoach.app.coach.CoachSignalsSource
import com.meucoach.app.coach.CoachStageSource
import com.meucoach.app.coach.CoachTodayWorkoutSource
import com.meucoach.app.coach.RoomCoachGuardsSource
import com.meucoach.app.coach.RoomCoachLastRunSource
import com.meucoach.app.coach.RoomCoachNextSource
import com.meucoach.app.coach.RoomCoachPlanSource
import com.meucoach.app.coach.RoomCoachProgressSource
import com.meucoach.app.coach.RoomCoachReviewSource
import com.meucoach.app.coach.RoomCoachSignalsSource
import com.meucoach.app.coach.RoomCoachStageSource
import com.meucoach.app.coach.RoomCoachTodayWorkoutSource
import com.meucoach.app.firstrun.FirstRunMetricsStore
import com.meucoach.app.firstrun.FirstRunTipStore
import com.meucoach.app.importer.ImportedRunPromptStore
import com.meucoach.app.importer.RaceAutoCompletionStore
import com.meucoach.app.level.LevelGraduationSuggestionStore
import com.meucoach.app.replan.ReplanSuggestionStore
import com.meucoach.app.time.TimeProvider
import com.meucoach.app.ui.checkin.HeatHintSource
import com.meucoach.app.ui.checkin.WeatherHeatHintSource
import com.meucoach.app.ui.tutorial.TutorialStore
import com.meucoach.app.weather.TreadmillHeatOverrideStore
import com.meucoach.app.weather.WeatherOptInStore
import com.meucoach.core.data.coach.CoachMemoryRepository
import com.meucoach.core.data.db.MeuCoachDatabase
import com.meucoach.core.data.epoch.DataEpochStore
import com.meucoach.core.data.epoch.DataWriteMutex
import com.meucoach.core.data.guided.DataStoreGuidedSessionStore
import com.meucoach.core.data.guided.GuidedSessionStore
import com.meucoach.core.data.health.HealthConnectDailySource
import com.meucoach.core.data.health.HealthConnectExerciseSource
import com.meucoach.core.data.health.HealthConnectExerciseSyncService
import com.meucoach.core.data.health.HealthDailySource
import com.meucoach.core.data.health.HealthExerciseSource
import com.meucoach.core.data.health.HealthSyncService
import com.meucoach.core.data.health.HealthSyncStore
import com.meucoach.core.data.importer.ImportService
import com.meucoach.core.data.repository.ActivityRepository
import com.meucoach.core.data.repository.CheckInRepository
import com.meucoach.core.data.repository.DailyMetricsRepository
import com.meucoach.core.data.repository.DailyPrescriptionRepository
import com.meucoach.core.data.repository.ProfileRepository
import com.meucoach.core.data.repository.RaceEventRepository
import com.meucoach.core.data.repository.SessionExecutionRepository
import com.meucoach.core.data.repository.TrainingPlanRepository
import com.meucoach.core.data.repository.UserDataRepository
import com.meucoach.core.data.start.StartToRunStore
import com.meucoach.core.data.weather.OpenMeteoClient
import com.meucoach.core.data.weather.WeatherApi
import com.meucoach.core.data.weather.WeatherRepository
import com.meucoach.core.data.weather.WeatherSettings
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import java.time.Clock
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DataModule {
    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): MeuCoachDatabase = MeuCoachDatabase.create(context)

    @Provides
    @Singleton
    fun provideActivityRepository(
        database: MeuCoachDatabase,
        clock: Clock,
        timeProvider: TimeProvider,
    ): ActivityRepository = ActivityRepository(
        database = database,
        clock = clock,
        currentZone = { timeProvider.zoneId.value },
    )

    @Provides
    @Singleton
    fun provideProfileRepository(database: MeuCoachDatabase, clock: Clock): ProfileRepository =
        ProfileRepository(database, clock)

    @Provides
    @Singleton
    fun provideCheckInRepository(database: MeuCoachDatabase, clock: Clock): CheckInRepository =
        CheckInRepository(database, clock)

    @Provides
    @Singleton
    fun provideDailyMetricsRepository(database: MeuCoachDatabase, clock: Clock): DailyMetricsRepository =
        DailyMetricsRepository(database, clock)

    @Provides
    @Singleton
    fun provideHealthDailySource(@ApplicationContext context: Context): HealthDailySource =
        HealthConnectDailySource(context)

    @Provides
    @Singleton
    fun provideHealthSyncStore(@ApplicationContext context: Context): HealthSyncStore = HealthSyncStore(context)

    @Provides
    @Singleton
    fun provideHealthExerciseSource(@ApplicationContext context: Context): HealthExerciseSource =
        HealthConnectExerciseSource(context)

    @Provides
    @Singleton
    fun provideHealthConnectExerciseSyncService(
        source: HealthExerciseSource,
        activityRepository: ActivityRepository,
        profileRepository: ProfileRepository,
        syncStore: HealthSyncStore,
        clock: Clock,
        epochStore: DataEpochStore,
        writeMutex: DataWriteMutex,
    ): HealthConnectExerciseSyncService = HealthConnectExerciseSyncService(
        source = source,
        activityRepository = activityRepository,
        profileRepository = profileRepository,
        syncStore = syncStore,
        clock = clock,
        epochStore = epochStore,
        writeMutex = writeMutex,
    )

    @Provides
    @Singleton
    fun provideDataEpochStore(@ApplicationContext context: Context, clock: Clock): DataEpochStore =
        DataEpochStore(context, clock)

    @Provides
    @Singleton
    fun provideStartToRunStore(@ApplicationContext context: Context): StartToRunStore = StartToRunStore(context)

    @Provides
    @Singleton
    fun provideGuidedSessionStore(@ApplicationContext context: Context): GuidedSessionStore =
        DataStoreGuidedSessionStore(context)

    @Provides
    @Singleton
    fun provideDataWriteMutex(): DataWriteMutex = DataWriteMutex()

    @Provides
    @Singleton
    fun provideHealthSyncService(
        source: HealthDailySource,
        metricsRepository: DailyMetricsRepository,
        profileRepository: ProfileRepository,
        syncStore: HealthSyncStore,
        clock: Clock,
        epochStore: DataEpochStore,
        writeMutex: DataWriteMutex,
    ): HealthSyncService = HealthSyncService(
        source = source,
        metricsRepository = metricsRepository,
        profileRepository = profileRepository,
        syncStore = syncStore,
        clock = clock,
        epochStore = epochStore,
        writeMutex = writeMutex,
    )

    @Provides
    @Singleton
    fun provideTrainingPlanRepository(database: MeuCoachDatabase, clock: Clock): TrainingPlanRepository =
        TrainingPlanRepository(database, clock)

    @Provides
    @Singleton
    fun provideDailyPrescriptionRepository(database: MeuCoachDatabase, clock: Clock): DailyPrescriptionRepository =
        DailyPrescriptionRepository(database, clock)

    @Provides
    @Singleton
    fun provideSessionExecutionRepository(database: MeuCoachDatabase, clock: Clock): SessionExecutionRepository =
        SessionExecutionRepository(database, clock)

    @Provides
    @Singleton
    fun provideRaceEventRepository(
        database: MeuCoachDatabase,
        clock: Clock,
        timeProvider: TimeProvider,
    ): RaceEventRepository = RaceEventRepository(
        database = database,
        clock = clock,
        todayProvider = { timeProvider.currentDate() },
    )

    @Provides
    @Singleton
    fun provideUserDataRepository(
        database: MeuCoachDatabase,
        healthSyncStore: HealthSyncStore,
        clock: Clock,
    ): UserDataRepository = UserDataRepository(database, healthSyncStore, clock)

    @Provides
    @Singleton
    fun provideTutorialStore(@ApplicationContext context: Context, clock: Clock): TutorialStore =
        TutorialStore(context, clock = clock)

    @Provides
    @Singleton
    fun provideFirstRunMetricsStore(@ApplicationContext context: Context, clock: Clock): FirstRunMetricsStore =
        FirstRunMetricsStore(context, clock)

    @Provides
    @Singleton
    fun provideFirstRunTipStore(@ApplicationContext context: Context): FirstRunTipStore = FirstRunTipStore(context)

    @Provides
    @Singleton
    fun provideImportedRunPromptStore(@ApplicationContext context: Context): ImportedRunPromptStore =
        ImportedRunPromptStore(context)

    @Provides
    @Singleton
    fun provideRaceAutoCompletionStore(@ApplicationContext context: Context): RaceAutoCompletionStore =
        RaceAutoCompletionStore(context)

    @Provides
    @Singleton
    fun provideReplanSuggestionStore(@ApplicationContext context: Context): ReplanSuggestionStore =
        ReplanSuggestionStore(context)

    @Provides
    @Singleton
    fun provideCoachMemoryRepository(database: MeuCoachDatabase, clock: Clock): CoachMemoryRepository =
        CoachMemoryRepository(database, clock)

    @Provides
    @Singleton
    fun provideCoachPlanSource(plans: TrainingPlanRepository, time: TimeProvider): CoachPlanSource =
        RoomCoachPlanSource(plans, time)

    @Provides
    @Singleton
    fun provideCoachSignalsSource(
        checkIns: CheckInRepository,
        metrics: DailyMetricsRepository,
        activities: ActivityRepository,
        executions: SessionExecutionRepository,
    ): CoachSignalsSource = RoomCoachSignalsSource(
        checkIns = checkIns,
        metrics = metrics,
        activities = activities,
        executions = executions,
    )

    @Provides
    @Singleton
    fun provideCoachStageSource(startToRunStore: StartToRunStore): CoachStageSource =
        RoomCoachStageSource(startToRunStore)

    @Provides
    @Singleton
    fun provideCoachReviewSource(
        profiles: ProfileRepository,
        activities: ActivityRepository,
        plans: TrainingPlanRepository,
        raceEvents: RaceEventRepository,
        assembler: WeeklyReviewAssembler,
        coachSignals: CoachSignalsSource,
        time: TimeProvider,
    ): CoachReviewSource = RoomCoachReviewSource(
        profiles = profiles,
        activities = activities,
        plans = plans,
        raceEvents = raceEvents,
        assembler = assembler,
        coachSignals = coachSignals,
        time = time,
    )

    @Provides
    @Singleton
    fun provideCoachNextSource(
        plans: TrainingPlanRepository,
        prescriptions: DailyPrescriptionRepository,
        raceEvents: RaceEventRepository,
        profiles: ProfileRepository,
        coachSignals: CoachSignalsSource,
        time: TimeProvider,
        stageSource: CoachStageSource,
    ): CoachNextSource = RoomCoachNextSource(
        plans = plans,
        prescriptions = prescriptions,
        raceEvents = raceEvents,
        profiles = profiles,
        signals = coachSignals,
        time = time,
        stageSource = stageSource,
    )

    @Provides
    @Singleton
    fun provideCoachLastRunSource(
        activities: ActivityRepository,
        plans: TrainingPlanRepository,
        prescriptions: DailyPrescriptionRepository,
        comparison: GetSessionComparison,
        signals: CoachSignalsSource,
        next: CoachNextSource,
        time: TimeProvider,
    ): CoachLastRunSource = RoomCoachLastRunSource(
        activities = activities,
        plans = plans,
        prescriptions = prescriptions,
        comparisons = comparison,
        signals = signals,
        next = next,
        time = time,
    )

    @Provides
    @Singleton
    fun provideCoachTodayWorkoutSource(
        next: CoachNextSource,
        plans: TrainingPlanRepository,
        signals: CoachSignalsSource,
        time: TimeProvider,
    ): CoachTodayWorkoutSource = RoomCoachTodayWorkoutSource(
        next = next,
        plans = plans,
        signals = signals,
        time = time,
    )

    @Provides
    @Singleton
    @Suppress("LongParameterList")
    fun provideCoachGuardsSource(
        profiles: ProfileRepository,
        plans: TrainingPlanRepository,
        raceEvents: RaceEventRepository,
        signals: TrainingSignalSource,
        coachSignals: CoachSignalsSource,
        time: TimeProvider,
        clock: Clock,
        stageSource: CoachStageSource,
    ): CoachGuardsSource = RoomCoachGuardsSource(
        profiles = profiles,
        plans = plans,
        raceEvents = raceEvents,
        signals = signals,
        coachSignals = coachSignals,
        time = time,
        clock = clock,
        stageSource = stageSource,
    )

    @Provides
    @Singleton
    @Suppress("LongParameterList")
    fun provideCoachProgressSource(
        profiles: ProfileRepository,
        plans: TrainingPlanRepository,
        activities: ActivityRepository,
        raceEvents: RaceEventRepository,
        assembler: WeeklyReviewAssembler,
        coachSignals: CoachSignalsSource,
        time: TimeProvider,
        stageSource: CoachStageSource,
    ): CoachProgressSource = RoomCoachProgressSource(
        profiles = profiles,
        plans = plans,
        activities = activities,
        raceEvents = raceEvents,
        assembler = assembler,
        coachSignals = coachSignals,
        time = time,
        stageSource = stageSource,
    )

    @Provides
    @Singleton
    fun provideLevelGraduationSuggestionStore(@ApplicationContext context: Context): LevelGraduationSuggestionStore =
        LevelGraduationSuggestionStore(context)

    @Provides
    @Singleton
    fun provideWeatherApi(): WeatherApi = OpenMeteoClient(
        userAgent = "MeuCoach/${BuildConfig.VERSION_NAME} (github.com/rafaelclima/meucoach)",
    )

    @Provides
    @Singleton
    fun provideWeatherOptInStore(@ApplicationContext context: Context): WeatherOptInStore = WeatherOptInStore(context)

    @Provides
    @Singleton
    fun provideTreadmillHeatOverrideStore(@ApplicationContext context: Context): TreadmillHeatOverrideStore =
        TreadmillHeatOverrideStore(context)

    @Provides
    @Singleton
    fun provideLowImpactWalkStore(@ApplicationContext context: Context): LowImpactWalkStore =
        LowImpactWalkStore(context)

    @Provides
    @Singleton
    fun provideWeatherSettings(store: WeatherOptInStore): WeatherSettings = store

    @Provides
    @Singleton
    fun provideWeatherRepository(
        database: MeuCoachDatabase,
        api: WeatherApi,
        settings: WeatherSettings,
        clock: Clock,
    ): WeatherRepository = WeatherRepository(api, database.weatherSnapshotDao(), settings, clock)

    @Provides
    @Singleton
    fun provideHeatHintSource(profiles: ProfileRepository, weather: WeatherRepository): HeatHintSource =
        WeatherHeatHintSource(profiles, weather)

    @Provides
    @Singleton
    fun provideImportService(
        database: MeuCoachDatabase,
        repository: ActivityRepository,
        clock: Clock,
        profileRepository: ProfileRepository,
        epochStore: DataEpochStore,
        writeMutex: DataWriteMutex,
    ): ImportService = ImportService(
        database = database,
        repository = repository,
        clock = clock,
        profileRepository = profileRepository,
        epochStore = epochStore,
        writeMutex = writeMutex,
    )
}
