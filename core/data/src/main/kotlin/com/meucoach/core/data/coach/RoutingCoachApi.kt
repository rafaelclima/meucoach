package com.meucoach.core.data.coach

import com.meucoach.core.domain.coach.CoachAnswerMode
import com.meucoach.core.domain.coach.CoachFreeAnswerPrompt
import com.meucoach.core.domain.coach.CoachPrompt
import com.meucoach.core.domain.coach.CoachProvenance
import com.meucoach.core.domain.coach.CoachRawResponse
import com.meucoach.core.domain.coach.CoachReviewPrompt
import java.io.IOException

/**
 * Transporte `local → proxy → determinístico` (ADR 0084 D2, PRD_IA_LOCAL §6.3).
 *
 * O tier OFF roteia tudo ao remoto; `REPLAN_SUGGEST` é sempre remoto (D14);
 * `REVIEW`, `ANALYSIS` e `APPLY` só usam o local no tier LARGE (o Nano conta
 * tokens e o SMALL não comporta análise — L2/L3 refinam). Falha do local cai
 * no remoto; se ambos falham, o [IOException] do remoto alimenta o fallback
 * determinístico da UI.
 */
class RoutingCoachApi(
    private val capabilitySource: CoachCapabilitySource,
    private val local: CoachApi,
    private val remote: CoachApi,
) : CoachApi {

    /** True when the proxy is configured; the header uses it when local is unavailable. */
    val remoteAvailable: Boolean get() = remote !is DisabledCoachApi

    override suspend fun explain(prompt: CoachPrompt, kind: CoachKind): CoachRawResponse =
        route(kind, CoachAnswerMode.CHAT) { api -> api.explain(prompt, kind) }

    override suspend fun review(prompt: CoachReviewPrompt): CoachRawResponse =
        route(CoachKind.REVIEW, CoachAnswerMode.CHAT) { api -> api.review(prompt) }

    override suspend fun freeAnswer(prompt: CoachFreeAnswerPrompt): CoachRawResponse =
        route(CoachKind.FREE_ANSWER, prompt.mode) { api -> api.freeAnswer(prompt) }

    private suspend fun route(
        kind: CoachKind,
        mode: CoachAnswerMode,
        call: suspend (CoachApi) -> CoachRawResponse,
    ): CoachRawResponse {
        val capability = capabilitySource.evaluate()
        val tier = capability.tier
        val useLocal = when {
            tier == CoachRuntimeTier.OFF -> false

            kind == CoachKind.REPLAN_SUGGEST -> false

            kind == CoachKind.REVIEW -> tier == CoachRuntimeTier.LARGE_MODEL

            kind == CoachKind.FREE_ANSWER && mode != CoachAnswerMode.CHAT ->
                tier == CoachRuntimeTier.LARGE_MODEL && capability.structuredAnalysis

            else -> true
        }
        if (!useLocal) {
            return call(remote).copy(
                provenance = CoachProvenance(CoachProvenance.TRANSPORT_PROXY),
            )
        }
        // Falha do local cai no remoto; erro não-IO sobe (bug, não fallback).
        val attempted = runCatching { call(local) }
        val ioFailure = attempted.exceptionOrNull() as? IOException
        if (ioFailure != null) {
            return call(remote).copy(provenance = CoachProvenance(CoachProvenance.TRANSPORT_PROXY))
        }
        val response = attempted.getOrThrow()
        return response.copy(
            provenance = CoachProvenance(
                transport = CoachProvenance.TRANSPORT_LOCAL,
                model = (local as? CoachModelInfoProvider)?.modelId,
            ),
        )
    }
}
