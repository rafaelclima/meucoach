package com.meucoach.app.coach.litert

import android.content.Context
import com.meucoach.app.application.LowImpactWalkStore
import com.meucoach.app.coach.CoachLivreCloudConsentStore
import com.meucoach.app.coach.CoachLivreRoutingPreference
import com.meucoach.app.coach.CoachLocalSettings
import com.meucoach.app.coach.CoachModel
import com.meucoach.app.coach.CoachModelCatalog
import com.meucoach.app.coach.CoachModelInfo
import com.meucoach.app.coach.CoachModelState
import com.meucoach.app.coach.CoachModelStore
import com.meucoach.app.coach.RoutingCoachLivreEngine
import com.meucoach.app.coach.SharedPreferencesCoachLivreCloudConsentStore
import com.meucoach.app.di.CoachModule
import com.meucoach.app.weather.TreadmillHeatOverrideStore
import com.meucoach.core.data.health.HealthSyncStore
import com.meucoach.core.data.start.StartToRunStore
import com.meucoach.core.domain.coach.gateway.ActivityDetailDto
import com.meucoach.core.domain.coach.gateway.ActivityQuery
import com.meucoach.core.domain.coach.gateway.ActivitySeriesBucketDto
import com.meucoach.core.domain.coach.gateway.ActivitySeriesQuery
import com.meucoach.core.domain.coach.gateway.ActivitySummaryDto
import com.meucoach.core.domain.coach.gateway.AppStateDto
import com.meucoach.core.domain.coach.gateway.AppStateQuery
import com.meucoach.core.domain.coach.gateway.CalculateDto
import com.meucoach.core.domain.coach.gateway.CalculateQuery
import com.meucoach.core.domain.coach.gateway.ChatHistoryQuery
import com.meucoach.core.domain.coach.gateway.ChatTurnDto
import com.meucoach.core.domain.coach.gateway.CoachDataGateway
import com.meucoach.core.domain.coach.gateway.DailyHealthDto
import com.meucoach.core.domain.coach.gateway.GatewayResult
import com.meucoach.core.domain.coach.gateway.HealthQuery
import com.meucoach.core.domain.coach.gateway.KnowledgeDto
import com.meucoach.core.domain.coach.gateway.KnowledgeQuery
import com.meucoach.core.domain.coach.gateway.PlanQuery
import com.meucoach.core.domain.coach.gateway.PlanResultDto
import com.meucoach.core.domain.coach.gateway.ProfileDto
import com.meucoach.core.domain.coach.gateway.ProfileQuery
import com.meucoach.core.domain.coach.gateway.ProgressDto
import com.meucoach.core.domain.coach.gateway.ProgressQuery
import com.meucoach.core.domain.coach.gateway.RaceDto
import com.meucoach.core.domain.coach.gateway.RacesQuery
import com.meucoach.core.domain.coach.gateway.SearchActivitiesQuery
import com.meucoach.core.domain.coach.gateway.TrainingHistoryDto
import com.meucoach.core.domain.coach.gateway.TrainingHistoryQuery
import com.meucoach.core.domain.coach.gateway.TrainingStateDto
import com.meucoach.core.domain.coach.gateway.TrainingStateQuery
import com.meucoach.core.domain.coach.gateway.WeatherDto
import com.meucoach.core.domain.coach.gateway.WeatherQuery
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
        context.getSharedPreferences(SharedPreferencesCoachLivreCloudConsentStore.PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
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

    @Test
    fun `livre engine provider delivers the local-first router behind the answer engine interface`() {
        val backend = UnusedBackend("local-model")
        val localEngine = CoachModule.provideCoachLivreLocalEngine(backend, UnusedGateway)
        val routingStore = CoachModule.provideCoachLivreRoutingStore(context)
        val localAvailability = CoachModule.provideCoachLivreLocalAvailability(modelStore, localSettings)
        val consentStore = CoachModule.provideCoachLivreCloudConsentStore(context)
        val cloudActivation = CoachModule.provideCoachLivreCloudActivation(consentStore)

        val engine = CoachModule.provideCoachLivreEngine(
            localEngine,
            UnusedGateway,
            routingStore,
            localAvailability,
            cloudActivation,
        )

        assertThat(engine).isInstanceOf(RoutingCoachLivreEngine::class.java)
        assertThat(engine.modelId).isEqualTo("local-model")
        assertThat(routingStore.current()).isEqualTo(CoachLivreRoutingPreference.LOCAL)
        assertThat(cloudActivation.isActivated()).isFalse()
    }

    @Test
    fun `cloud activation provider follows the versioned consent store`() {
        val consentStore: CoachLivreCloudConsentStore = CoachModule.provideCoachLivreCloudConsentStore(context)
        val activation = CoachModule.provideCoachLivreCloudActivation(consentStore)

        consentStore.accept()
        assertThat(activation.isActivated()).isTrue()
        assertThat(consentStore.activated.value).isTrue()

        consentStore.revoke()
        assertThat(activation.isActivated()).isFalse()
        assertThat(consentStore.activated.value).isFalse()
    }

    private class UnusedBackend(private val id: String) : CoachLivreBackend {
        override val modelId: String = id

        override suspend fun openSession(config: CoachLivreSessionConfig): CoachLivreSession =
            error("unused in provider test")

        override suspend fun warmUp() = Unit

        override fun close() = Unit
    }

    private object UnusedGateway : CoachDataGateway {
        private fun unused(): Nothing = error("unused in provider test")

        override suspend fun getProfile(query: ProfileQuery): GatewayResult<ProfileDto?> = unused()

        override suspend fun getHealth(query: HealthQuery): GatewayResult<List<DailyHealthDto>> = unused()

        override suspend fun getTrainingState(query: TrainingStateQuery): GatewayResult<TrainingStateDto?> = unused()

        override suspend fun getPlan(query: PlanQuery): GatewayResult<PlanResultDto> = unused()

        override suspend fun getTrainingHistory(query: TrainingHistoryQuery): GatewayResult<TrainingHistoryDto> =
            unused()

        override suspend fun getRaces(query: RacesQuery): GatewayResult<List<RaceDto>> = unused()

        override suspend fun getProgress(query: ProgressQuery): GatewayResult<ProgressDto> = unused()

        override suspend fun getWeather(query: WeatherQuery): GatewayResult<List<WeatherDto>> = unused()

        override suspend fun getKnowledge(query: KnowledgeQuery): GatewayResult<KnowledgeDto> = unused()

        override suspend fun calculate(query: CalculateQuery): GatewayResult<CalculateDto> = unused()

        override suspend fun searchActivities(query: SearchActivitiesQuery): GatewayResult<List<ActivitySummaryDto>> =
            unused()

        override suspend fun getActivity(query: ActivityQuery): GatewayResult<ActivityDetailDto?> = unused()

        override suspend fun getActivitySeries(
            query: ActivitySeriesQuery,
        ): GatewayResult<List<ActivitySeriesBucketDto>?> = unused()

        override suspend fun getChatHistory(query: ChatHistoryQuery): GatewayResult<List<ChatTurnDto>> = unused()

        override suspend fun getAppState(query: AppStateQuery): GatewayResult<AppStateDto> = unused()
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
