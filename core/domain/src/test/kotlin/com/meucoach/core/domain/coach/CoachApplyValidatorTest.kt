package com.meucoach.core.domain.coach

import org.assertj.core.api.Assertions.assertThat
import org.junit.Test

class CoachApplyValidatorTest {
    private val factId = "prescription:2026-12-01:session-briefing-v2"

    private val facts = listOf(
        CoachFactPack(
            id = factId,
            kind = CoachFactKind.DAILY_PRESCRIPTION,
            text = "fato",
            numbers = CoachFactNumbers(
                minutes = setOf(30),
                distancesKm = setOf(5.0),
                counts = setOf(4, 10),
                decimals = setOf(1.6),
                paces = setOf(390, 420),
                heartRates = setOf(140, 155),
            ),
            sensitivity = CoachFactSensitivity.TRAINING,
            sourceLabel = "Treino de terça",
        ),
    )

    @Test
    fun `accepts apply guidance with verified target pace and heart rate`() {
        val result = validate(
            apply(
                body = "Hoje é fácil: 30 min, ritmo entre 6:30 e 7:00 por km e FC 140–155 bpm.",
            ),
        )

        assertThat(result).isInstanceOf(CoachValidationResult.Valid::class.java)
        val valid = result as CoachValidationResult.Valid
        assertThat(valid.response.sections).hasSize(3)
        assertThat(valid.response.factsUsed).containsExactly(factId)
    }

    @Test
    fun `accepts a decimal that exists in the cited fact`() {
        val result = validate(
            apply(
                body = "Seu histórico é de 1,6 por sessão.",
                sections = listOf(
                    CoachSection("Como executar", "Seu histórico é de 1,6 por sessão."),
                    CoachSection("O que observar", "Nada a corrigir."),
                    CoachSection("Se apertar", "Mantenha o plano."),
                ),
            ),
        )

        assertThat(result).isInstanceOf(CoachValidationResult.Valid::class.java)
    }

    @Test
    fun `rejects pace that is not in the cited facts`() {
        val result = validate(apply(body = "Corra a 7:30/km."))

        assertThat(result).isInstanceOf(CoachValidationResult.Invalid::class.java)
    }

    @Test
    fun `rejects heart rate that is not in the cited facts`() {
        val result = validate(apply(body = "Mantenha a FC em 170 bpm."))

        assertThat(result).isInstanceOf(CoachValidationResult.Invalid::class.java)
    }

    @Test
    fun `requires factsUsed when the answer cites a personal number`() {
        val result = validate(apply(body = "Faça os 30 min.", factsUsed = emptyList()))

        assertThat(result).isInstanceOf(CoachValidationResult.Invalid::class.java)
        assertThat((result as CoachValidationResult.Invalid).reason).contains("factsUsed")
    }

    @Test
    fun `rejects an unknown fact id`() {
        val result = validate(apply(factsUsed = listOf(factId, "prescription:2026-11-30:other")))

        assertThat(result).isInstanceOf(CoachValidationResult.Invalid::class.java)
        assertThat((result as CoachValidationResult.Invalid).reason).contains("desconhecido")
    }

    @Test
    fun `rejects fewer than three sections`() {
        val result = validate(apply(sections = sections().take(2)))

        assertThat(result).isInstanceOf(CoachValidationResult.Invalid::class.java)
    }

    @Test
    fun `accepts the engine entre-X-e-Y-bpm conjunction`() {
        // SessionBriefingEngine writes "fique entre 133 e 147 bpm". A faithful
        // echo of that copy must not be rejected as an uncovered number: the
        // conjunction form is typed, exactly like the dash form.
        val factsWithHr = listOf(
            CoachFactPack(
                id = "prescription:2026-12-01:session-briefing-v2",
                kind = CoachFactKind.DAILY_PRESCRIPTION,
                text = "fato",
                numbers = CoachFactNumbers(heartRates = setOf(133, 147)),
                sensitivity = CoachFactSensitivity.TRAINING,
                sourceLabel = "Treino de segunda",
            ),
        )
        val result = validate(
            apply(body = "Guie pela FC: fique entre 133 e 147 bpm."),
            facts = factsWithHr,
        )

        assertThat(result).isInstanceOf(CoachValidationResult.Valid::class.java)
    }

    @Test
    fun `accepts R-SAFE-01 stop and referral with red-flag symptoms`() {
        // SPORTS_SCIENCE R-SAFE-01 (STRONG): red-flag signs stop the session
        // and recommend evaluation. The deterministic briefing carries this
        // copy, so a faithful model narrative must not be rejected for naming
        // the symptoms when it also tells the athlete to stop and seek care.
        val result = validate(
            apply(
                body = "Sessão fácil dentro do prescrito.",
                sections = sections(
                    first = "Siga o plano com esforço conversável.",
                    second = "Observe os alvos sem trocar a sessão.",
                    third = "Reduza o esforço ou interrompa se deixar de ser sustentável. " +
                        "Dor no peito, tontura ou falta de ar são sinais para parar " +
                        "e procurar avaliação profissional.",
                ),
            ),
        )

        assertThat(result).isInstanceOf(CoachValidationResult.Valid::class.java)
    }

    @Test
    fun `referral without a stop directive stays blocked`() {
        // R-SAFE-01 requires BOTH stop and referral. A referral alone, with
        // no stop verb anywhere in the prose, keeps the fail-closed refusal.
        val result = validate(
            apply(
                body = "Sessão fácil dentro do prescrito.",
                sections = sections(
                    first = "Se a dor persistir, procure um médico.",
                    second = "Observe os alvos com atenção.",
                    third = "Feche leve, sem compensar o que faltou.",
                ),
            ),
        )

        assertThat(result).isInstanceOf(CoachValidationResult.Invalid::class.java)
    }

    @Test
    fun `keeps the medical and prescription guardrails in apply mode`() {
        listOf(
            "Isso parece tendinite, procure um médico.",
            "Troque o treino de hoje por descanso.",
            "Vou lembrar do seu longo para a próxima.",
            "O dado veio de INTENSITY_ABOVE_EASY_TARGET.",
        ).forEach { text ->
            val result = validate(apply(sections = sections(first = text)))
            assertThat(result).describedAs(text).isInstanceOf(CoachValidationResult.Invalid::class.java)
        }
    }

    @Test
    fun `chat keeps the shorter limit than apply`() {
        val raw = CoachRawResponse(title = "Treino", body = "a".repeat(2_100))

        val chat = CoachResponseValidator.validate(
            raw = raw,
            allowed = CoachNumberAllowList(),
            mode = CoachAnswerMode.CHAT,
        )
        val apply = CoachResponseValidator.validateWithFacts(
            raw = raw.copy(sections = sections()),
            facts = facts,
            mode = CoachAnswerMode.APPLY,
        )

        assertThat(chat).isInstanceOf(CoachValidationResult.Invalid::class.java)
        assertThat(apply).isInstanceOf(CoachValidationResult.Valid::class.java)
    }

    private fun validate(raw: CoachRawResponse, facts: List<CoachFactPack> = this.facts) =
        CoachResponseValidator.validateWithFacts(
            raw = raw,
            facts = facts,
            mode = CoachAnswerMode.APPLY,
        )

    private fun apply(
        body: String = "Hoje é fácil e controlado.",
        sections: List<CoachSection> = sections(),
        factsUsed: List<String> = listOf(factId),
        suggestedAction: String? = null,
        title: String = "Como aplicar hoje",
    ) = CoachRawResponse(
        title = title,
        body = body,
        sections = sections,
        factsUsed = factsUsed,
        suggestedAction = suggestedAction,
    )

    private fun sections(
        first: String = "Comece soltinho e deixe o corpo aquecer.",
        second: String = "Se a FC subir, reduza sem trocar a sessão.",
        third: String = "Feche leve, sem compensar o que faltou.",
    ) = listOf(
        CoachSection("Como executar", first),
        CoachSection("O que observar", second),
        CoachSection("Se apertar", third),
    )
}
