package com.meucoach.app.coach

import android.content.Context
import com.meucoach.app.coach.litert.CoachLivreAnswerEngine
import com.meucoach.app.coach.litert.CoachLivreEvent
import com.meucoach.app.coach.litert.CoachLivreTurnRequest
import com.meucoach.app.di.CoachModule
import com.meucoach.core.domain.coach.CoachProvenance
import com.meucoach.core.domain.coach.chat.CoachChatConversation
import com.meucoach.core.domain.coach.chat.CoachContextSnapshot
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.FlowCollector
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import org.assertj.core.api.Assertions.assertThat
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class CoachLivreRoutingWiringTest {
    private lateinit var context: Context

    @Before
    fun setUp() {
        context = RuntimeEnvironment.getApplication()
        context.getSharedPreferences(SharedPreferencesCoachLivreRoutingStore.PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
        context.getSharedPreferences(SharedPreferencesCoachLivreCloudConsentStore.PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
    }

    @Test
    fun `default routing wiring is local and cloud activation starts disabled`() {
        val store = CoachModule.provideCoachLivreRoutingStore(context)
        val consentStore = CoachModule.provideCoachLivreCloudConsentStore(context)
        val activation = CoachModule.provideCoachLivreCloudActivation(consentStore)

        assertThat(store.current()).isEqualTo(CoachLivreRoutingPreference.LOCAL)
        assertThat(store.preference.value).isEqualTo(CoachLivreRoutingPreference.LOCAL)
        assertThat(consentStore.isActivated()).isFalse()
        assertThat(consentStore.activated.value).isFalse()
        assertThat(activation.isActivated()).isFalse()
        assertThat(CoachModule.provideCoachLivreCloudConfig().proxyConfigured).isFalse()
    }

    @Test
    fun `real consent wiring gates AUTO cloud and revocation blocks new calls`() = runBlocking {
        val routingStore = CoachModule.provideCoachLivreRoutingStore(context)
        val consentStore = CoachModule.provideCoachLivreCloudConsentStore(context)
        val activation = CoachModule.provideCoachLivreCloudActivation(consentStore)
        val local = RecordingEngine("local-model") { events ->
            events.emit(
                CoachLivreEvent.Done(
                    text = "Resposta local.",
                    trace = emptyList(),
                    factsTruncated = false,
                    provenance = CoachProvenance(CoachProvenance.TRANSPORT_LOCAL, "local-model"),
                ),
            )
        }
        val cloud = RecordingEngine("deepseek-flash") { events ->
            events.emit(
                CoachLivreEvent.Done(
                    text = "Resposta da nuvem.",
                    trace = emptyList(),
                    factsTruncated = false,
                    provenance = CoachProvenance(CoachProvenance.TRANSPORT_PROXY, "deepseek-flash"),
                ),
            )
        }
        var cloudBuilds = 0
        val router = RoutingCoachLivreEngine(
            localEngine = local,
            cloudEngineProvider = {
                cloudBuilds++
                cloud
            },
            routingStore = routingStore,
            localAvailability = CoachLivreLocalAvailabilityProbe { CoachLivreLocalAvailability.AVAILABLE },
            cloudActivation = activation,
        )

        val defaultEvents = router.answer(request()).toList()
        assertThat(local.calls).isEqualTo(1)
        assertThat(cloud.calls).isZero()
        assertThat(cloudBuilds).isZero()
        assertThat((defaultEvents.last() as CoachLivreEvent.Done).provenance.transport)
            .isEqualTo(CoachProvenance.TRANSPORT_LOCAL)

        routingStore.set(CoachLivreRoutingPreference.AUTO)
        val withoutConsent = router.answer(request()).toList()
        assertThat(local.calls).isEqualTo(2)
        assertThat(cloud.calls).isZero()
        assertThat(cloudBuilds).isZero()
        assertThat((withoutConsent.last() as CoachLivreEvent.Done).provenance.transport)
            .isEqualTo(CoachProvenance.TRANSPORT_LOCAL)

        consentStore.accept()
        val withConsent = router.answer(request()).toList()
        assertThat(cloud.calls).isEqualTo(1)
        assertThat(cloudBuilds).isEqualTo(1)
        assertThat((withConsent.last() as CoachLivreEvent.Done).provenance)
            .isEqualTo(CoachProvenance(CoachProvenance.TRANSPORT_PROXY, "deepseek-flash"))

        consentStore.revoke()
        val afterRevoke = router.answer(request()).toList()
        assertThat(cloud.calls).isEqualTo(1)
        assertThat(cloudBuilds).isEqualTo(1)
        assertThat(local.calls).isEqualTo(3)
        assertThat((afterRevoke.last() as CoachLivreEvent.Done).provenance.transport)
            .isEqualTo(CoachProvenance.TRANSPORT_LOCAL)
        Unit
    }

    private fun request() = CoachLivreTurnRequest(
        conversation = CoachChatConversation(id = "c1", timezone = "America/Sao_Paulo", messages = emptyList()),
        snapshot = CoachContextSnapshot(date = "2026-12-23", timezone = "America/Sao_Paulo"),
        question = "Pergunta sintética.",
    )

    private class RecordingEngine(
        override val modelId: String,
        private val block: suspend (FlowCollector<CoachLivreEvent>) -> Unit,
    ) : CoachLivreAnswerEngine {
        var calls = 0

        override suspend fun warmUp() = Unit

        override fun cancel() = Unit

        override fun answer(request: CoachLivreTurnRequest): Flow<CoachLivreEvent> = flow {
            calls++
            block(this)
        }
    }
}
