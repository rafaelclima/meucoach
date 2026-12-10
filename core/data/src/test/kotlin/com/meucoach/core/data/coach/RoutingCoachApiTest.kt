package com.meucoach.core.data.coach

import com.meucoach.core.domain.coach.CoachAnswerMode
import com.meucoach.core.domain.coach.CoachFactKind
import com.meucoach.core.domain.coach.CoachFactNumbers
import com.meucoach.core.domain.coach.CoachFactPack
import com.meucoach.core.domain.coach.CoachFactSensitivity
import com.meucoach.core.domain.coach.CoachFreeAnswerPrompt
import com.meucoach.core.domain.coach.CoachPrompt
import com.meucoach.core.domain.coach.CoachProvenance
import com.meucoach.core.domain.coach.CoachRawResponse
import com.meucoach.core.domain.coach.CoachReviewPrompt
import com.meucoach.core.domain.coach.CoachSessionSummary
import com.meucoach.core.domain.coach.FreeInputIntent
import kotlinx.coroutines.runBlocking
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.Test
import java.io.IOException

class RoutingCoachApiTest {

    private fun capability(
        tier: CoachRuntimeTier,
        structuredAnalysis: Boolean = tier == CoachRuntimeTier.LARGE_MODEL,
    ): CoachCapabilitySource = object : CoachCapabilitySource {
        override suspend fun evaluate() = CoachDeviceCapability(
            tier = tier,
            totalRamBytes = 11_350_576_000L,
            freeStorageBytes = 53_000_000_000L,
            isArm64 = true,
            isLowRamDevice = false,
            nanoStatus = null,
            modelId = null,
            modelBytes = null,
            structuredAnalysis = structuredAnalysis,
        )
    }

    private fun api(tier: CoachRuntimeTier, local: CoachApi, remote: CoachApi) =
        RoutingCoachApi(capability(tier), local, remote)

    private fun prompt() = CoachPrompt(
        engineVersion = "weekly-plan-v6",
        inputsHash = "abc",
        locale = "pt-BR",
        weeklyMinutes = 30,
        executedMinutes = null,
        adherenceRatio = null,
        sessions = listOf(
            CoachSessionSummary(date = "2026-11-17", type = "EASY", durationMin = 30, status = "PLANNED"),
        ),
        rationale = "Semana base",
        ruleIds = listOf("R-PLAN-02"),
        confidence = "MEDIUM",
    )

    private fun reviewPrompt() = CoachReviewPrompt(
        inputsHash = "rev",
        locale = "pt-BR",
        weekStart = "2026-12-01",
        weekEnd = "2026-12-07",
        status = "CLOSED",
        adherence = null,
        volume = null,
        quality = null,
        readiness = null,
        sleep = null,
        intensity = null,
        observations = emptyList(),
        ruleIds = emptyList(),
        confidence = "MEDIUM",
    )

    private fun freePrompt(mode: CoachAnswerMode) = CoachFreeAnswerPrompt(
        inputsHash = "free",
        intent = FreeInputIntent.ASK_WEEK,
        allowedMinutes = setOf(30),
        allowedPercents = emptySet(),
        allowedDistancesKm = emptySet(),
        engineContext = "contexto do motor",
        mode = mode,
        facts = if (mode == CoachAnswerMode.CHAT) {
            emptyList()
        } else {
            listOf(
                CoachFactPack(
                    id = "pack-1",
                    kind = CoachFactKind.ACTIVITY_DETAIL,
                    text = "Exemplo: 30 min",
                    numbers = CoachFactNumbers(minutes = setOf(30)),
                    sensitivity = CoachFactSensitivity.TRAINING,
                    sourceLabel = "Exemplo",
                ),
            )
        },
    )

    @Test
    fun `tier OFF roteia tudo ao remoto`(): Unit = runBlocking {
        val local = FakeCoachApi(response = CoachRawResponse(title = "L", body = "local"))
        val remote = FakeCoachApi(response = CoachRawResponse(title = "R", body = "remoto"))
        val routed = api(CoachRuntimeTier.OFF, local, remote)
        assertThat(routed.explain(prompt()).body).isEqualTo("remoto")
        assertThat(routed.freeAnswer(freePrompt(CoachAnswerMode.CHAT)).body).isEqualTo("remoto")
        assertThat(local.calls).isEqualTo(0)
    }

    @Test
    fun `small usa local no chat e remoto na analise`(): Unit = runBlocking {
        val local = FakeCoachApi(response = CoachRawResponse(title = "L", body = "local"))
        val remote = FakeCoachApi(response = CoachRawResponse(title = "R", body = "remoto"))
        val routed = api(CoachRuntimeTier.SMALL_MODEL, local, remote)
        assertThat(routed.explain(prompt()).body).isEqualTo("local")
        assertThat(routed.freeAnswer(freePrompt(CoachAnswerMode.ANALYSIS)).body).isEqualTo("remoto")
    }

    @Test
    fun `large usa local na analise e review`(): Unit = runBlocking {
        val local = FakeCoachApi(response = CoachRawResponse(title = "L", body = "local"))
        val remote = FakeCoachApi(response = CoachRawResponse(title = "R", body = "remoto"))
        val routed = api(CoachRuntimeTier.LARGE_MODEL, local, remote)
        assertThat(routed.freeAnswer(freePrompt(CoachAnswerMode.ANALYSIS)).body).isEqualTo("local")
        assertThat(routed.review(reviewPrompt()).body).isEqualTo("local")
    }

    @Test
    fun `remote availability follows the configured proxy`() {
        val local = FakeCoachApi(response = CoachRawResponse(title = "L", body = "local"))
        val withoutProxy = RoutingCoachApi(capability(CoachRuntimeTier.OFF), local, DisabledCoachApi())
        val withProxy = RoutingCoachApi(
            capability(CoachRuntimeTier.OFF),
            local,
            FakeCoachApi(response = CoachRawResponse(title = "R", body = "remoto")),
        )

        assertThat(withoutProxy.remoteAvailable).isFalse()
        assertThat(withProxy.remoteAvailable).isTrue()
    }

    @Test
    fun `stamps local provenance with the installed model`(): Unit = runBlocking {
        val local = FakeCoachApi(
            response = CoachRawResponse(title = "L", body = "local"),
            modelId = "gemma4-e2b-it",
        )
        val routed = api(
            CoachRuntimeTier.LARGE_MODEL,
            local,
            FakeCoachApi(response = CoachRawResponse(title = "R", body = "remoto")),
        )

        val response = routed.freeAnswer(freePrompt(CoachAnswerMode.ANALYSIS))

        assertThat(response.provenance)
            .isEqualTo(CoachProvenance(CoachProvenance.TRANSPORT_LOCAL, "gemma4-e2b-it"))
    }

    @Test
    fun `stamps proxy provenance when remote answers`(): Unit = runBlocking {
        val routed = api(
            CoachRuntimeTier.OFF,
            FakeCoachApi(response = CoachRawResponse(title = "L", body = "local")),
            FakeCoachApi(response = CoachRawResponse(title = "R", body = "remoto")),
        )

        assertThat(routed.explain(prompt()).provenance)
            .isEqualTo(CoachProvenance(CoachProvenance.TRANSPORT_PROXY))
    }

    @Test
    fun `local failure stamps proxy provenance on the remote answer`(): Unit = runBlocking {
        val routed = api(
            CoachRuntimeTier.SMALL_MODEL,
            FakeCoachApi(error = IOException("local fora")),
            FakeCoachApi(response = CoachRawResponse(title = "R", body = "remoto")),
        )

        assertThat(routed.explain(prompt()).provenance)
            .isEqualTo(CoachProvenance(CoachProvenance.TRANSPORT_PROXY))
    }

    @Test
    fun `large com modelo sem analise estruturada mantem a analise no remoto`(): Unit = runBlocking {
        val local = FakeCoachApi(response = CoachRawResponse(title = "L", body = "local"))
        val remote = FakeCoachApi(response = CoachRawResponse(title = "R", body = "remoto"))
        val routed = RoutingCoachApi(
            capability(CoachRuntimeTier.LARGE_MODEL, structuredAnalysis = false),
            local,
            remote,
        )
        assertThat(routed.freeAnswer(freePrompt(CoachAnswerMode.ANALYSIS)).body).isEqualTo("remoto")
        assertThat(routed.freeAnswer(freePrompt(CoachAnswerMode.CHAT)).body).isEqualTo("local")
    }

    @Test
    fun `replan suggest e sempre remoto`(): Unit = runBlocking {
        val local = FakeCoachApi(response = CoachRawResponse(title = "L", body = "local"))
        val remote = FakeCoachApi(response = CoachRawResponse(title = "R", body = "remoto"))
        val routed = api(CoachRuntimeTier.LARGE_MODEL, local, remote)
        assertThat(routed.explain(prompt(), CoachKind.REPLAN_SUGGEST).body).isEqualTo("remoto")
        assertThat(local.calls).isEqualTo(0)
    }

    @Test
    fun `falha do local cai no remoto`(): Unit = runBlocking {
        val local = FakeCoachApi(error = IOException("local fora"))
        val remote = FakeCoachApi(response = CoachRawResponse(title = "R", body = "remoto"))
        val routed = api(CoachRuntimeTier.SMALL_MODEL, local, remote)
        assertThat(routed.explain(prompt()).body).isEqualTo("remoto")
    }

    @Test
    fun `falha dos dois lanca IOException`() {
        val routed = api(
            CoachRuntimeTier.SMALL_MODEL,
            FakeCoachApi(error = IOException("local fora")),
            FakeCoachApi(error = IOException("remoto fora")),
        )
        assertThatThrownBy { runBlocking { routed.explain(prompt()) } }
            .isInstanceOf(IOException::class.java)
    }
}
