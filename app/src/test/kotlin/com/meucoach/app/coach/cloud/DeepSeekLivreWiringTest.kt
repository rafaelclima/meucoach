package com.meucoach.app.coach.cloud

import android.content.Context
import com.meucoach.app.BuildConfig
import com.meucoach.app.coach.CoachLivreCloudConsentStore
import com.meucoach.app.coach.CoachLivreLocalAvailability
import com.meucoach.app.coach.CoachLivreLocalAvailabilityProbe
import com.meucoach.app.coach.CoachLivreRoutingPreference
import com.meucoach.app.coach.CoachLivreRoutingStore
import com.meucoach.app.coach.RoutingCoachLivreEngine
import com.meucoach.app.coach.SharedPreferencesCoachLivreCloudConsentStore
import com.meucoach.app.coach.SharedPreferencesCoachLivreRoutingStore
import com.meucoach.app.coach.litert.CoachLivreAnswerEngine
import com.meucoach.app.coach.litert.CoachLivreEvent
import com.meucoach.app.coach.litert.CoachLivreTurnRequest
import com.meucoach.app.di.CoachModule
import com.meucoach.app.ui.coach.CoachLivreChatController
import com.meucoach.app.ui.coach.CoachViewModel
import com.meucoach.app.ui.data.coach.CoachOfflineViewModel
import com.meucoach.core.domain.coach.CoachProvenance
import com.meucoach.core.domain.coach.chat.CoachChatConversation
import com.meucoach.core.domain.coach.chat.CoachContextSnapshot
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import org.assertj.core.api.Assertions.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class DeepSeekLivreWiringTest {

    @Test
    fun `deep seek engine and client stay out of the default controller and view model graph`() {
        val forbidden = setOf(
            "DeepSeekCoachLivreEngine",
            "DeepSeekLivreClient",
            "CoachLivreCloudClient",
            "RoutingCoachLivreEngine",
            "CoachLivreRoutingStore",
            "CoachLivreCloudConsentStore",
            "CoachLivreCloudActivation",
            "CoachLivreCloudConfig",
        )
        val vmParams = CoachViewModel::class.java.constructors.flatMap { it.parameterTypes.toList() }
        val controllerParams = CoachLivreChatController::class.java.constructors.flatMap { it.parameterTypes.toList() }

        assertThat(vmParams.map { it.simpleName }).doesNotContainAnyElementsOf(forbidden)
        assertThat(controllerParams.map { it.simpleName }).doesNotContainAnyElementsOf(forbidden)
    }

    @Test
    fun `offline settings view model only sees local stores and never http deepseek or coach api`() {
        val forbidden = setOf(
            "DeepSeekCoachLivreEngine",
            "DeepSeekLivreClient",
            "CoachLivreCloudClient",
            "CoachApi",
            "HttpCoachApi",
            "CoachLivreCloudActivation",
        )
        val params = CoachOfflineViewModel::class.java.constructors.flatMap { it.parameterTypes.toList() }

        assertThat(params.map { it.simpleName }).doesNotContainAnyElementsOf(forbidden)
    }

    @Test
    fun `build config exposes only proxy url and token never the deepseek api key`() {
        val fields = BuildConfig::class.java.declaredFields.map { it.name }

        assertThat(fields).contains("COACH_PROXY_URL", "COACH_PROXY_TOKEN", "COACH_LOCAL_ROUTING")
        assertThat(fields).doesNotContain("DEEPSEEK_API_KEY")
    }

    @Test
    fun `default local preference and unactivated consent never build or call cloud`() = runBlocking {
        val context = RuntimeEnvironment.getApplication()
        context.getSharedPreferences(SharedPreferencesCoachLivreRoutingStore.PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
        context.getSharedPreferences(SharedPreferencesCoachLivreCloudConsentStore.PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
        val routingStore: CoachLivreRoutingStore = CoachModule.provideCoachLivreRoutingStore(context)
        val consentStore: CoachLivreCloudConsentStore = CoachModule.provideCoachLivreCloudConsentStore(context)
        val activation = CoachModule.provideCoachLivreCloudActivation(consentStore)
        var cloudBuilds = 0
        val router = RoutingCoachLivreEngine(
            localEngine = LocalOnlyEngine("local-model"),
            cloudEngineProvider = {
                cloudBuilds++
                LocalOnlyEngine("deepseek-flash")
            },
            routingStore = routingStore,
            localAvailability = CoachLivreLocalAvailabilityProbe { CoachLivreLocalAvailability.AVAILABLE },
            cloudActivation = activation,
        )
        val request = CoachLivreTurnRequest(
            conversation = CoachChatConversation(id = "c1", timezone = "UTC", messages = emptyList()),
            snapshot = CoachContextSnapshot(date = "2026-12-23", timezone = "UTC"),
            question = "Pergunta sintética.",
        )

        val defaultEvents = router.answer(request).toList()
        assertThat(routingStore.current()).isEqualTo(CoachLivreRoutingPreference.LOCAL)
        assertThat(activation.isActivated()).isFalse()
        assertThat(cloudBuilds).isZero()
        assertThat((defaultEvents.last() as CoachLivreEvent.Done).provenance.transport)
            .isEqualTo(CoachProvenance.TRANSPORT_LOCAL)

        routingStore.set(CoachLivreRoutingPreference.AUTO)
        val withoutConsent = router.answer(request).toList()
        assertThat(cloudBuilds).isZero()
        assertThat((withoutConsent.last() as CoachLivreEvent.Done).provenance.transport)
            .isEqualTo(CoachProvenance.TRANSPORT_LOCAL)
        Unit
    }

    private class LocalOnlyEngine(override val modelId: String) : CoachLivreAnswerEngine {
        override suspend fun warmUp() = Unit

        override fun cancel() = Unit

        override fun answer(request: CoachLivreTurnRequest): Flow<CoachLivreEvent> = flow {
            emit(
                CoachLivreEvent.Done(
                    text = "Resposta local.",
                    trace = emptyList(),
                    factsTruncated = false,
                    provenance = CoachProvenance(CoachProvenance.TRANSPORT_LOCAL, modelId),
                ),
            )
        }
    }
}
