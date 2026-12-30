package com.meucoach.app.coach

import com.meucoach.app.coach.litert.CoachLivreAnswerEngine
import com.meucoach.app.coach.litert.CoachLivreErrorKind
import com.meucoach.app.coach.litert.CoachLivreEvent
import com.meucoach.app.coach.litert.CoachLivreTurnRequest
import com.meucoach.core.domain.coach.CoachProvenance
import com.meucoach.core.domain.coach.chat.CoachChatConversation
import com.meucoach.core.domain.coach.chat.CoachContextSnapshot
import com.meucoach.core.domain.coach.chat.CoachToolLoopPolicy
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.FlowCollector
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.assertj.core.api.Assertions.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLog
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class RoutingCoachLivreEngineTest {

    @Test
    fun `LOCAL preference invokes only local and never constructs or calls cloud`() = runTest {
        val local = FakeAnswerEngine("local-model") { collector, _ ->
            collector.emit(CoachLivreEvent.Preparing)
            collector.emit(CoachLivreEvent.Generating)
            collector.emit(CoachLivreEvent.TextDelta("Resposta local."))
            collector.emit(localDone("Resposta local."))
        }
        var cloudProviderCalls = 0
        val probe = FakeProbe(CoachLivreLocalAvailability.AVAILABLE)
        val router = router(
            local = local,
            cloudProvider = {
                cloudProviderCalls++
                error("cloud must not be built for LOCAL")
            },
            store = FakeRoutingStore(CoachLivreRoutingPreference.LOCAL),
            probe = probe,
            activation = CoachLivreCloudActivation { true },
        )

        router.warmUp()
        val events = router.answer(request()).toList()

        assertThat(cloudProviderCalls).isZero()
        assertThat(probe.calls).isEqualTo(1)
        assertThat(local.answerCalls).isEqualTo(1)
        assertThat(local.warmUpCalls).isEqualTo(1)
        assertThat(router.modelId).isEqualTo("local-model")
        assertThat(events.filterIsInstance<CoachLivreEvent.Done>()).hasSize(1)
        assertThat((events.last() as CoachLivreEvent.Done).provenance)
            .isEqualTo(CoachProvenance(CoachProvenance.TRANSPORT_LOCAL, "local-model"))
    }

    @Test
    fun `AUTO without cloud activation behaves as local and never constructs cloud`() = runTest {
        val local = localDoneEngine("Resposta local.")
        var cloudProviderCalls = 0
        val probe = FakeProbe(CoachLivreLocalAvailability.AVAILABLE)
        val router = router(
            local = local,
            cloudProvider = {
                cloudProviderCalls++
                error("cloud must not be built without activation")
            },
            store = FakeRoutingStore(CoachLivreRoutingPreference.AUTO),
            probe = probe,
            activation = CoachLivreCloudActivation.Disabled,
        )

        val events = router.answer(request()).toList()

        assertThat(cloudProviderCalls).isZero()
        assertThat(probe.calls).isEqualTo(1)
        assertThat(local.answerCalls).isEqualTo(1)
        assertThat((events.last() as CoachLivreEvent.Done).provenance.transport)
            .isEqualTo(CoachProvenance.TRANSPORT_LOCAL)
    }

    @Test
    fun `LOCAL with disabled Coach offline never invokes local engine`() = runTest {
        val local = localDoneEngine("não deveria responder")
        val probe = FakeProbe(CoachLivreLocalAvailability.DISABLED)
        var cloudProviderCalls = 0
        val router = router(
            local = local,
            cloudProvider = {
                cloudProviderCalls++
                error("cloud must not be built for LOCAL")
            },
            store = FakeRoutingStore(CoachLivreRoutingPreference.LOCAL),
            probe = probe,
            activation = CoachLivreCloudActivation { true },
        )

        val events = router.answer(request()).toList()

        assertThat(probe.calls).isEqualTo(1)
        assertThat(cloudProviderCalls).isZero()
        assertThat(local.answerCalls).isZero()
        assertThat(events).containsExactly(CoachLivreEvent.Error(CoachLivreErrorKind.MODEL_UNAVAILABLE))
    }

    @Test
    fun `AUTO without activation and missing local model ends in MODEL_UNAVAILABLE`() = runTest {
        val local = localDoneEngine("não deveria responder")
        val probe = FakeProbe(CoachLivreLocalAvailability.MODEL_ABSENT)
        var cloudProviderCalls = 0
        val router = router(
            local = local,
            cloudProvider = {
                cloudProviderCalls++
                error("cloud must not be built without activation")
            },
            store = FakeRoutingStore(CoachLivreRoutingPreference.AUTO),
            probe = probe,
            activation = CoachLivreCloudActivation.Disabled,
        )

        val events = router.answer(request()).toList()

        assertThat(probe.calls).isEqualTo(1)
        assertThat(cloudProviderCalls).isZero()
        assertThat(local.answerCalls).isZero()
        assertThat(events).containsExactly(CoachLivreEvent.Error(CoachLivreErrorKind.MODEL_UNAVAILABLE))
    }

    @Test
    fun `AUTO with activation answers through cloud and forwards proxy provenance once`() = runTest {
        val local = localDoneEngine("não deveria responder")
        val cloud = FakeAnswerEngine("deepseek-flash") { collector, _ ->
            collector.emit(CoachLivreEvent.Preparing)
            collector.emit(CoachLivreEvent.Planning(1))
            collector.emit(CoachLivreEvent.Generating)
            collector.emit(CoachLivreEvent.TextDelta("Resposta da nuvem."))
            collector.emit(
                CoachLivreEvent.Done(
                    text = "Resposta da nuvem.",
                    trace = emptyList(),
                    factsTruncated = false,
                    provenance = CoachProvenance(CoachProvenance.TRANSPORT_PROXY, "deepseek-flash-retornado"),
                ),
            )
        }
        val probe = FakeProbe(CoachLivreLocalAvailability.AVAILABLE)
        val router = router(
            local = local,
            cloudProvider = { cloud },
            store = FakeRoutingStore(CoachLivreRoutingPreference.AUTO),
            probe = probe,
            activation = CoachLivreCloudActivation { true },
        )

        val events = router.answer(request()).toList()

        assertThat(local.answerCalls).isZero()
        assertThat(probe.calls).isZero()
        assertThat(cloud.answerCalls).isEqualTo(1)
        assertThat(events.filterIsInstance<CoachLivreEvent.Done>()).hasSize(1)
        assertThat((events.last() as CoachLivreEvent.Done).provenance).isEqualTo(
            CoachProvenance(CoachProvenance.TRANSPORT_PROXY, "deepseek-flash-retornado"),
        )
    }

    @Test
    fun `AUTO without proxy configuration goes straight to local after checking availability`() = runTest {
        val local = localDoneEngine("Resposta local.")
        val probe = FakeProbe(CoachLivreLocalAvailability.AVAILABLE)
        var cloudProviderCalls = 0
        val router = router(
            local = local,
            cloudProvider = {
                cloudProviderCalls++
                null
            },
            store = FakeRoutingStore(CoachLivreRoutingPreference.AUTO),
            probe = probe,
            activation = CoachLivreCloudActivation { true },
        )

        val events = router.answer(request()).toList()

        assertThat(cloudProviderCalls).isEqualTo(1)
        assertThat(probe.calls).isEqualTo(1)
        assertThat(local.answerCalls).isEqualTo(1)
        assertThat((events.last() as CoachLivreEvent.Done).provenance.transport)
            .isEqualTo(CoachProvenance.TRANSPORT_LOCAL)
    }

    @Test
    fun `AUTO cloud failure before delta falls back to local with local provenance`() = runTest {
        var localStartedAt = -1L
        val local = FakeAnswerEngine("local-model") { collector, _ ->
            localStartedAt = testScheduler.currentTime
            collector.emit(CoachLivreEvent.Preparing)
            collector.emit(CoachLivreEvent.Generating)
            collector.emit(CoachLivreEvent.TextDelta("Resposta local."))
            collector.emit(localDone("Resposta local."))
        }
        val cloud = FakeAnswerEngine("deepseek-flash") { collector, _ ->
            collector.emit(CoachLivreEvent.Preparing)
            collector.emit(CoachLivreEvent.Error(CoachLivreErrorKind.MODEL_UNAVAILABLE))
        }
        val probe = FakeProbe(CoachLivreLocalAvailability.AVAILABLE)
        val router = router(
            local = local,
            cloudProvider = { cloud },
            store = FakeRoutingStore(CoachLivreRoutingPreference.AUTO),
            probe = probe,
            activation = CoachLivreCloudActivation { true },
        )

        val events = router.answer(request()).toList()

        assertThat(cloud.answerCalls).isEqualTo(1)
        assertThat(probe.calls).isEqualTo(1)
        assertThat(local.answerCalls).isEqualTo(1)
        assertThat(localStartedAt).isEqualTo(0L)
        assertThat(events.filterIsInstance<CoachLivreEvent.Error>()).isEmpty()
        assertThat(events.filterIsInstance<CoachLivreEvent.Done>()).hasSize(1)
        assertThat((events.last() as CoachLivreEvent.Done).provenance)
            .isEqualTo(CoachProvenance(CoachProvenance.TRANSPORT_LOCAL, "local-model"))
    }

    @Test
    fun `AUTO cloud failure before delta with local unavailable ends in honest typed error`() = runTest {
        val local = localDoneEngine("não deveria responder")
        val cloud = FakeAnswerEngine("deepseek-flash") { collector, _ ->
            collector.emit(CoachLivreEvent.Preparing)
            collector.emit(CoachLivreEvent.Error(CoachLivreErrorKind.INFERENCE))
        }
        val probe = FakeProbe(CoachLivreLocalAvailability.MODEL_ABSENT)
        val router = router(
            local = local,
            cloudProvider = { cloud },
            store = FakeRoutingStore(CoachLivreRoutingPreference.AUTO),
            probe = probe,
            activation = CoachLivreCloudActivation { true },
        )

        val events = router.answer(request()).toList()

        assertThat(probe.calls).isEqualTo(1)
        assertThat(local.answerCalls).isZero()
        assertThat(events.last()).isEqualTo(CoachLivreEvent.Error(CoachLivreErrorKind.INFERENCE))
        assertThat(events.filterIsInstance<CoachLivreEvent.Done>()).isEmpty()
    }

    @Test
    fun `AUTO cloud probe read failure is conservative and never runs local inference`() = runTest {
        val local = localDoneEngine("não deveria responder")
        val cloud = FakeAnswerEngine("deepseek-flash") { collector, _ ->
            collector.emit(CoachLivreEvent.Error(CoachLivreErrorKind.TIMEOUT))
        }
        val probe = FakeProbe(CoachLivreLocalAvailability.UNKNOWN).apply {
            failure = IOException("synthetic probe failure")
        }
        val router = router(
            local = local,
            cloudProvider = { cloud },
            store = FakeRoutingStore(CoachLivreRoutingPreference.AUTO),
            probe = probe,
            activation = CoachLivreCloudActivation { true },
        )

        val events = router.answer(request()).toList()

        assertThat(probe.calls).isEqualTo(1)
        assertThat(local.answerCalls).isZero()
        assertThat(events.last()).isEqualTo(CoachLivreEvent.Error(CoachLivreErrorKind.TIMEOUT))
    }

    @Test
    fun `AUTO cloud context overflow does not fall back`() = runTest {
        val local = localDoneEngine("não deveria responder")
        val cloud = FakeAnswerEngine("deepseek-flash") { collector, _ ->
            collector.emit(CoachLivreEvent.Error(CoachLivreErrorKind.CONTEXT_OVERFLOW))
        }
        val probe = FakeProbe(CoachLivreLocalAvailability.AVAILABLE)
        val router = router(
            local = local,
            cloudProvider = { cloud },
            store = FakeRoutingStore(CoachLivreRoutingPreference.AUTO),
            probe = probe,
            activation = CoachLivreCloudActivation { true },
        )

        val events = router.answer(request()).toList()

        assertThat(probe.calls).isZero()
        assertThat(local.answerCalls).isZero()
        assertThat(events.last()).isEqualTo(CoachLivreEvent.Error(CoachLivreErrorKind.CONTEXT_OVERFLOW))
    }

    @Test
    fun `AUTO cloud busy does not fall back`() = runTest {
        val local = localDoneEngine("não deveria responder")
        val cloud = FakeAnswerEngine("deepseek-flash") { collector, _ ->
            collector.emit(CoachLivreEvent.Error(CoachLivreErrorKind.BUSY))
        }
        val probe = FakeProbe(CoachLivreLocalAvailability.AVAILABLE)
        val router = router(
            local = local,
            cloudProvider = { cloud },
            store = FakeRoutingStore(CoachLivreRoutingPreference.AUTO),
            probe = probe,
            activation = CoachLivreCloudActivation { true },
        )

        val events = router.answer(request()).toList()

        assertThat(probe.calls).isZero()
        assertThat(local.answerCalls).isZero()
        assertThat(events.last()).isEqualTo(CoachLivreEvent.Error(CoachLivreErrorKind.BUSY))
    }

    @Test
    fun `AUTO cloud failure after first visible delta never switches engine or emits another text`() = runTest {
        val local = localDoneEngine("não deveria responder")
        val cloud = FakeAnswerEngine("deepseek-flash") { collector, _ ->
            collector.emit(CoachLivreEvent.Preparing)
            collector.emit(CoachLivreEvent.Generating)
            collector.emit(CoachLivreEvent.TextDelta("Parcial da nuvem"))
            collector.emit(CoachLivreEvent.Error(CoachLivreErrorKind.INFERENCE))
        }
        val probe = FakeProbe(CoachLivreLocalAvailability.AVAILABLE)
        val router = router(
            local = local,
            cloudProvider = { cloud },
            store = FakeRoutingStore(CoachLivreRoutingPreference.AUTO),
            probe = probe,
            activation = CoachLivreCloudActivation { true },
        )

        val events = router.answer(request()).toList()

        assertThat(probe.calls).isZero()
        assertThat(local.answerCalls).isZero()
        assertThat(events.filterIsInstance<CoachLivreEvent.TextDelta>().map { it.text })
            .containsExactly("Parcial da nuvem")
        assertThat(events.filterIsInstance<CoachLivreEvent.Done>()).isEmpty()
        assertThat(events.last()).isEqualTo(CoachLivreEvent.Error(CoachLivreErrorKind.INFERENCE))
    }

    @Test
    fun `AUTO cloud timeout before delta cancels cloud and falls back at the named slice`() = runTest {
        var localStartedAt = -1L
        val local = FakeAnswerEngine("local-model") { collector, _ ->
            localStartedAt = testScheduler.currentTime
            collector.emit(CoachLivreEvent.Preparing)
            collector.emit(CoachLivreEvent.Generating)
            collector.emit(CoachLivreEvent.TextDelta("Resposta local."))
            collector.emit(localDone("Resposta local."))
        }
        val cloud = FakeAnswerEngine("deepseek-flash") { collector, _ ->
            collector.emit(CoachLivreEvent.Preparing)
            delay(100_000)
        }
        val probe = FakeProbe(CoachLivreLocalAvailability.AVAILABLE)
        val router = router(
            local = local,
            cloudProvider = { cloud },
            store = FakeRoutingStore(CoachLivreRoutingPreference.AUTO),
            probe = probe,
            activation = CoachLivreCloudActivation { true },
        )

        val events = router.answer(request()).toList()

        assertThat(RoutingCoachLivreEngine.CLOUD_ATTEMPT_SLICE_MS)
            .isEqualTo(CoachToolLoopPolicy.TOTAL_DEADLINE_MS / 2)
        assertThat(localStartedAt).isEqualTo(RoutingCoachLivreEngine.CLOUD_ATTEMPT_SLICE_MS)
        assertThat(cloud.cancelCalls).isEqualTo(1)
        assertThat(testScheduler.currentTime).isEqualTo(RoutingCoachLivreEngine.CLOUD_ATTEMPT_SLICE_MS)
        assertThat(probe.calls).isEqualTo(1)
        assertThat((events.last() as CoachLivreEvent.Done).provenance)
            .isEqualTo(CoachProvenance(CoachProvenance.TRANSPORT_LOCAL, "local-model"))
    }

    @Test
    fun `AUTO late cloud failure leaves only the remaining shared deadline to local`() = runTest {
        var localStartedAt = -1L
        val local = FakeAnswerEngine("local-model") { collector, _ ->
            localStartedAt = testScheduler.currentTime
            collector.emit(CoachLivreEvent.Preparing)
            delay(100_000)
        }
        val cloud = FakeAnswerEngine("deepseek-flash") { collector, _ ->
            collector.emit(CoachLivreEvent.Preparing)
            delay(20_000)
            collector.emit(CoachLivreEvent.Error(CoachLivreErrorKind.MODEL_UNAVAILABLE))
        }
        val probe = FakeProbe(CoachLivreLocalAvailability.AVAILABLE)
        val router = router(
            local = local,
            cloudProvider = { cloud },
            store = FakeRoutingStore(CoachLivreRoutingPreference.AUTO),
            probe = probe,
            activation = CoachLivreCloudActivation { true },
        )

        val events = router.answer(request()).toList()

        assertThat(localStartedAt).isEqualTo(20_000L)
        assertThat(testScheduler.currentTime).isEqualTo(CoachToolLoopPolicy.TOTAL_DEADLINE_MS)
        assertThat(local.cancelCalls).isEqualTo(1)
        assertThat(events.last()).isEqualTo(CoachLivreEvent.Error(CoachLivreErrorKind.TIMEOUT))
        assertThat(events.filterIsInstance<CoachLivreEvent.Done>()).isEmpty()
    }

    @Test
    fun `AUTO timeout after first visible delta does not fall back`() = runTest {
        val local = localDoneEngine("não deveria responder")
        val cloud = FakeAnswerEngine("deepseek-flash") { collector, _ ->
            collector.emit(CoachLivreEvent.Generating)
            collector.emit(CoachLivreEvent.TextDelta("Parcial da nuvem"))
            delay(100_000)
        }
        val probe = FakeProbe(CoachLivreLocalAvailability.AVAILABLE)
        val router = router(
            local = local,
            cloudProvider = { cloud },
            store = FakeRoutingStore(CoachLivreRoutingPreference.AUTO),
            probe = probe,
            activation = CoachLivreCloudActivation { true },
        )

        val events = router.answer(request()).toList()

        assertThat(probe.calls).isZero()
        assertThat(local.answerCalls).isZero()
        assertThat(testScheduler.currentTime).isEqualTo(RoutingCoachLivreEngine.CLOUD_ATTEMPT_SLICE_MS)
        assertThat(events.filterIsInstance<CoachLivreEvent.Done>()).isEmpty()
        assertThat(events.last()).isEqualTo(CoachLivreEvent.Error(CoachLivreErrorKind.TIMEOUT))
    }

    @Test
    fun `cancel during cloud forwards to active engine and never falls back`() = runTest {
        val cloud = CancelableEngine("deepseek-flash")
        val local = localDoneEngine("não deveria responder")
        val probe = FakeProbe(CoachLivreLocalAvailability.AVAILABLE)
        val router = router(
            local = local,
            cloudProvider = { cloud },
            store = FakeRoutingStore(CoachLivreRoutingPreference.AUTO),
            probe = probe,
            activation = CoachLivreCloudActivation { true },
        )
        var events: List<CoachLivreEvent> = emptyList()
        val job = launch { events = router.answer(request()).toList() }
        cloud.started.await()

        router.cancel()
        job.join()

        assertThat(cloud.cancelCalls).isEqualTo(1)
        assertThat(local.answerCalls).isZero()
        assertThat(probe.calls).isZero()
        assertThat(events.last()).isEqualTo(CoachLivreEvent.Cancelled)
        assertThat(events.filterIsInstance<CoachLivreEvent.Error>()).isEmpty()
    }

    @Test
    fun `cancel during local preference forwards to local and never builds cloud`() = runTest {
        val local = CancelableEngine("local-model")
        var cloudProviderCalls = 0
        val router = router(
            local = local,
            cloudProvider = {
                cloudProviderCalls++
                error("cloud must not be built for LOCAL")
            },
            store = FakeRoutingStore(CoachLivreRoutingPreference.LOCAL),
            probe = FakeProbe(CoachLivreLocalAvailability.AVAILABLE),
            activation = CoachLivreCloudActivation { true },
        )
        var events: List<CoachLivreEvent> = emptyList()
        val job = launch { events = router.answer(request()).toList() }
        local.started.await()

        router.cancel()
        job.join()

        assertThat(cloudProviderCalls).isZero()
        assertThat(local.cancelCalls).isEqualTo(1)
        assertThat(events.last()).isEqualTo(CoachLivreEvent.Cancelled)
    }

    @Test
    fun `cancel between cloud failure and local fallback emits cancelled without local inference`() = runTest {
        val local = localDoneEngine("não deveria responder")
        val cloud = FakeAnswerEngine("deepseek-flash") { collector, _ ->
            collector.emit(CoachLivreEvent.Error(CoachLivreErrorKind.MODEL_UNAVAILABLE))
        }
        lateinit var router: RoutingCoachLivreEngine
        val probe = FakeProbe(CoachLivreLocalAvailability.AVAILABLE).apply {
            onCheck = { router.cancel() }
        }
        router = router(
            local = local,
            cloudProvider = { cloud },
            store = FakeRoutingStore(CoachLivreRoutingPreference.AUTO),
            probe = probe,
            activation = CoachLivreCloudActivation { true },
        )

        val events = router.answer(request()).toList()

        assertThat(probe.calls).isEqualTo(1)
        assertThat(local.answerCalls).isZero()
        assertThat(events.last()).isEqualTo(CoachLivreEvent.Cancelled)
        assertThat(events.filterIsInstance<CoachLivreEvent.Error>()).isEmpty()
    }

    @Test
    fun `cancel during local fallback forwards to local and never returns to cloud`() = runTest {
        val cloud = FakeAnswerEngine("deepseek-flash") { collector, _ ->
            collector.emit(CoachLivreEvent.Error(CoachLivreErrorKind.MODEL_UNAVAILABLE))
        }
        val local = CancelableEngine("local-model")
        val router = router(
            local = local,
            cloudProvider = { cloud },
            store = FakeRoutingStore(CoachLivreRoutingPreference.AUTO),
            probe = FakeProbe(CoachLivreLocalAvailability.AVAILABLE),
            activation = CoachLivreCloudActivation { true },
        )
        var events: List<CoachLivreEvent> = emptyList()
        val job = launch { events = router.answer(request()).toList() }
        local.started.await()

        router.cancel()
        job.join()

        assertThat(cloud.answerCalls).isEqualTo(1)
        assertThat(local.cancelCalls).isEqualTo(1)
        assertThat(events.last()).isEqualTo(CoachLivreEvent.Cancelled)
        assertThat(events.filterIsInstance<CoachLivreEvent.Error>()).isEmpty()
        assertThat(events.filterIsInstance<CoachLivreEvent.Done>()).isEmpty()
    }

    @Test
    fun `second concurrent answer fails busy without touching another engine`() = runTest {
        val gate = CompletableDeferred<Unit>()
        val started = CompletableDeferred<Unit>()
        val local = FakeAnswerEngine("local-model") { collector, _ ->
            collector.emit(CoachLivreEvent.Preparing)
            started.complete(Unit)
            gate.await()
            collector.emit(localDone("Resposta local."))
        }
        val router = router(
            local = local,
            cloudProvider = { error("unused") },
            store = FakeRoutingStore(CoachLivreRoutingPreference.LOCAL),
            probe = FakeProbe(CoachLivreLocalAvailability.AVAILABLE),
            activation = CoachLivreCloudActivation.Disabled,
        )
        var first: List<CoachLivreEvent> = emptyList()
        val job = launch { first = router.answer(request()).toList() }
        started.await()

        val second = router.answer(request()).toList()

        gate.complete(Unit)
        job.join()

        assertThat(second).containsExactly(CoachLivreEvent.Error(CoachLivreErrorKind.BUSY))
        assertThat(local.answerCalls).isEqualTo(1)
        assertThat((first.last() as CoachLivreEvent.Done).provenance.transport)
            .isEqualTo(CoachProvenance.TRANSPORT_LOCAL)
    }

    @Test
    fun `router logs are structural and never contain question answer or arguments`() = runTest {
        ShadowLog.clear()
        val question = "PERGUNTA-SECRETA-123"
        val answer = "RESPOSTA-SECRETA-456"
        val local = localDoneEngine(answer)
        val router = router(
            local = local,
            cloudProvider = { error("unused") },
            store = FakeRoutingStore(CoachLivreRoutingPreference.LOCAL),
            probe = FakeProbe(CoachLivreLocalAvailability.AVAILABLE),
            activation = CoachLivreCloudActivation.Disabled,
        )

        router.answer(request(question)).toList()

        val logs = ShadowLog.getLogs().joinToString("\n") { it.msg.orEmpty() }
        assertThat(logs).contains("livre route")
        assertThat(logs).contains("engine=local")
        assertThat(logs).contains("status=done")
        assertThat(logs).contains("latencyMs=")
        assertThat(logs).doesNotContain(question)
        assertThat(logs).doesNotContain(answer)
        assertThat(logs).doesNotContain("trace")
    }

    @Test
    fun `empty engine flow ends in typed inference error instead of silent success`() = runTest {
        val local = FakeAnswerEngine("local-model") { _, _ -> }
        val router = router(
            local = local,
            cloudProvider = { error("unused") },
            store = FakeRoutingStore(CoachLivreRoutingPreference.LOCAL),
            probe = FakeProbe(CoachLivreLocalAvailability.AVAILABLE),
            activation = CoachLivreCloudActivation.Disabled,
        )

        val events = router.answer(request()).toList()

        assertThat(events).containsExactly(CoachLivreEvent.Error(CoachLivreErrorKind.INFERENCE))
    }

    private fun TestScope.router(
        local: CoachLivreAnswerEngine,
        cloudProvider: () -> CoachLivreAnswerEngine?,
        store: CoachLivreRoutingStore,
        probe: CoachLivreLocalAvailabilityProbe,
        activation: CoachLivreCloudActivation,
    ): RoutingCoachLivreEngine = RoutingCoachLivreEngine(
        localEngine = local,
        cloudEngineProvider = cloudProvider,
        routingStore = store,
        localAvailability = probe,
        cloudActivation = activation,
        nowMillis = { testScheduler.currentTime },
    )

    private fun localDoneEngine(text: String): FakeAnswerEngine = FakeAnswerEngine("local-model") { collector, _ ->
        collector.emit(CoachLivreEvent.Preparing)
        collector.emit(CoachLivreEvent.Generating)
        collector.emit(CoachLivreEvent.TextDelta(text))
        collector.emit(localDone(text))
    }

    private fun localDone(text: String): CoachLivreEvent.Done = CoachLivreEvent.Done(
        text = text,
        trace = emptyList(),
        factsTruncated = false,
        provenance = CoachProvenance(CoachProvenance.TRANSPORT_LOCAL, "local-model"),
    )

    private fun request(question: String = "Pergunta sintética.") = CoachLivreTurnRequest(
        conversation = CoachChatConversation(id = "c1", timezone = "America/Sao_Paulo", messages = emptyList()),
        snapshot = CoachContextSnapshot(date = "2026-12-23", timezone = "America/Sao_Paulo"),
        question = question,
    )

    private class FakeRoutingStore(initial: CoachLivreRoutingPreference) : CoachLivreRoutingStore {
        private var stored = initial
        private val mutable = MutableStateFlow(initial)
        override val preference: StateFlow<CoachLivreRoutingPreference> = mutable.asStateFlow()

        override fun current(): CoachLivreRoutingPreference = stored

        override fun set(preference: CoachLivreRoutingPreference) {
            stored = preference
            mutable.value = preference
        }

        override fun reset() {
            stored = CoachLivreRoutingPreference.LOCAL
            mutable.value = CoachLivreRoutingPreference.LOCAL
        }
    }

    private class FakeProbe(private val result: CoachLivreLocalAvailability) : CoachLivreLocalAvailabilityProbe {
        var calls = 0
        var failure: Exception? = null
        var onCheck: (() -> Unit)? = null

        override suspend fun check(): CoachLivreLocalAvailability {
            calls++
            onCheck?.invoke()
            failure?.let { throw it }
            return result
        }
    }

    private class FakeAnswerEngine(
        override val modelId: String,
        private val block: suspend (FlowCollector<CoachLivreEvent>, CoachLivreTurnRequest) -> Unit,
    ) : CoachLivreAnswerEngine {
        var answerCalls = 0
        var warmUpCalls = 0
        var cancelCalls = 0

        override suspend fun warmUp() {
            warmUpCalls++
        }

        override fun cancel() {
            cancelCalls++
        }

        override fun answer(request: CoachLivreTurnRequest): Flow<CoachLivreEvent> = flow {
            answerCalls++
            block(this, request)
        }
    }

    private class CancelableEngine(override val modelId: String) : CoachLivreAnswerEngine {
        val started = CompletableDeferred<Unit>()
        private val cancelled = CompletableDeferred<Unit>()
        var cancelCalls = 0
        var answerCalls = 0

        override suspend fun warmUp() = Unit

        override fun cancel() {
            cancelCalls++
            cancelled.complete(Unit)
        }

        override fun answer(request: CoachLivreTurnRequest): Flow<CoachLivreEvent> = flow {
            answerCalls++
            emit(CoachLivreEvent.Preparing)
            started.complete(Unit)
            cancelled.await()
            emit(CoachLivreEvent.Cancelled)
        }
    }
}
