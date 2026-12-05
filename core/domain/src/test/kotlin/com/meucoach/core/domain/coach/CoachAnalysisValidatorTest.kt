package com.meucoach.core.domain.coach

import org.assertj.core.api.Assertions.assertThat
import org.junit.Test

class CoachAnalysisValidatorTest {
    private val factId = "activity:2026-12-01:run-1"

    private val allowed = CoachNumberAllowList(
        minutes = setOf(30),
        percents = setOf(4),
        distancesKm = setOf(4.8),
        counts = setOf(3, 4),
        paces = setOf(375),
        heartRates = setOf(152),
    )

    private fun validate(
        raw: CoachRawResponse,
        allowed: CoachNumberAllowList = this.allowed,
        knownFactIds: Set<String> = setOf(factId),
    ) = CoachResponseValidator.validate(
        raw = raw,
        allowed = allowed,
        mode = CoachAnswerMode.ANALYSIS,
        knownFactIds = knownFactIds,
    )

    private fun analysis(
        body: String = "Você correu bem e sustentou o esforço.",
        sections: List<CoachSection> = sections(),
        factsUsed: List<String> = listOf(factId),
        suggestedAction: String? = null,
        title: String = "Análise da corrida",
    ) = CoachRawResponse(
        title = title,
        body = body,
        sections = sections,
        factsUsed = factsUsed,
        suggestedAction = suggestedAction,
    )

    private fun sections(
        first: String = "Você manteve o esforço controlado.",
        second: String = "A segunda metade pediu atenção.",
        third: String = "Mantenha o fácil no próximo treino.",
    ) = listOf(
        CoachSection("O que foi bem", first),
        CoachSection("O que observar", second),
        CoachSection("Como aplicar", third),
    )

    @Test
    fun `accepts an analysis with verified pace and heart rate`() {
        val result = validate(
            analysis(body = "Você correu 4,8 km em 30 min, pace 6:15/km e FC 152 bpm."),
        )

        assertThat(result).isInstanceOf(CoachValidationResult.Valid::class.java)
        val valid = result as CoachValidationResult.Valid
        assertThat(valid.response.sections).hasSize(3)
        assertThat(valid.response.factsUsed).containsExactly(factId)
    }

    @Test
    fun `accepts four sections`() {
        val result = validate(
            analysis(sections = sections() + CoachSection("Dados usados", "Corrida e prescrição.")),
        )

        assertThat(result).isInstanceOf(CoachValidationResult.Valid::class.java)
    }

    @Test
    fun `rejects pace that is not in the cited facts`() {
        val result = validate(analysis(body = "Você correu a 6:20/km."))

        assertThat(result).isInstanceOf(CoachValidationResult.Invalid::class.java)
    }

    @Test
    fun `frequency cardíaca is training vocabulary, not a medical refusal`() {
        val result = validate(
            analysis(body = "Sua frequência cardíaca média foi 152 bpm e ficou estável."),
        )

        assertThat(result).isInstanceOf(CoachValidationResult.Valid::class.java)
    }

    @Test
    fun `rejects heart rate that is not in the cited facts`() {
        val result = validate(analysis(body = "Sua FC média foi 160 bpm."))

        assertThat(result).isInstanceOf(CoachValidationResult.Invalid::class.java)
    }

    @Test
    fun `numbers inside a verified pace and bpm token do not need bare counts`() {
        val result = validate(
            analysis(body = "Pace 6:15/km com FC 152 bpm."),
            allowed = allowed.copy(counts = emptySet()),
        )

        assertThat(result).isInstanceOf(CoachValidationResult.Valid::class.java)
    }

    @Test
    fun `rejects an analysis with personal numbers and no factsUsed`() {
        val result = validate(analysis(body = "Você correu 4,8 km.", factsUsed = emptyList()))

        assertThat(result).isInstanceOf(CoachValidationResult.Invalid::class.java)
        assertThat((result as CoachValidationResult.Invalid).reason).contains("factsUsed")
    }

    @Test
    fun `rejects any analysis without factsUsed even without personal numbers`() {
        val result = validate(analysis(factsUsed = emptyList()))

        assertThat(result).isInstanceOf(CoachValidationResult.Invalid::class.java)
        assertThat((result as CoachValidationResult.Invalid).reason).contains("factsUsed")
    }

    @Test
    fun `rejects an unknown fact id`() {
        val result = validate(analysis(factsUsed = listOf(factId, "activity:2026-11-01:run-9")))

        assertThat(result).isInstanceOf(CoachValidationResult.Invalid::class.java)
        assertThat((result as CoachValidationResult.Invalid).reason).contains("desconhecido")
    }

    @Test
    fun `rejects a blank fact id`() {
        val result = validate(analysis(factsUsed = listOf(" ")))

        assertThat(result).isInstanceOf(CoachValidationResult.Invalid::class.java)
    }

    @Test
    fun `rejects fewer than three sections`() {
        val result = validate(analysis(sections = sections().take(2)))

        assertThat(result).isInstanceOf(CoachValidationResult.Invalid::class.java)
    }

    @Test
    fun `rejects more than four sections`() {
        val result = validate(
            analysis(
                sections = sections() + listOf(
                    CoachSection("Extra 1", "Texto."),
                    CoachSection("Extra 2", "Texto."),
                ),
            ),
        )

        assertThat(result).isInstanceOf(CoachValidationResult.Invalid::class.java)
    }

    @Test
    fun `rejects a section over six hundred characters`() {
        val result = validate(
            analysis(sections = sections(first = "a".repeat(601))),
        )

        assertThat(result).isInstanceOf(CoachValidationResult.Invalid::class.java)
    }

    @Test
    fun `rejects an analysis over two thousand five hundred characters`() {
        val longSection = "a".repeat(600)
        val result = validate(
            analysis(
                body = "b".repeat(1_000),
                sections = sections(first = longSection, second = longSection, third = longSection),
            ),
        )

        assertThat(result).isInstanceOf(CoachValidationResult.Invalid::class.java)
    }

    @Test
    fun `keeps the medical and prescription guardrails in an analysis`() {
        listOf(
            "Se a dor persistir, procure um médico.",
            "Troque o treino de hoje por descanso.",
            "Vou lembrar do seu longo para a próxima.",
            "O dado veio de INTENSITY_ABOVE_EASY_TARGET.",
        ).forEach { text ->
            val result = validate(analysis(sections = sections(first = text)))
            assertThat(result).describedAs(text).isInstanceOf(CoachValidationResult.Invalid::class.java)
        }
    }

    @Test
    fun `accepts the safe suggested action and rejects an unknown one`() {
        val accepted = validate(analysis(body = "Bom trabalho.", suggestedAction = "ADJUST_WEEK"))
        val rejected = validate(analysis(body = "Bom trabalho.", suggestedAction = "APPLY_PLAN"))

        assertThat(accepted).isInstanceOf(CoachValidationResult.Valid::class.java)
        assertThat((accepted as CoachValidationResult.Valid).response.suggestedAction)
            .isEqualTo("ADJUST_WEEK")
        assertThat(rejected).isInstanceOf(CoachValidationResult.Invalid::class.java)
    }

    @Test
    fun `fact ids with dates are not personal numbers in the prose`() {
        val result = validate(
            analysis(
                body = "Bom trabalho no ritmo.",
                factsUsed = listOf(factId),
                sections = sections(
                    first = "Ritmo constante.",
                    second = "Nada a corrigir.",
                    third = "Mantenha o plano.",
                ),
            ),
        )

        assertThat(result).isInstanceOf(CoachValidationResult.Valid::class.java)
    }

    @Test
    fun `chat mode keeps the shorter limit`() {
        val raw = CoachRawResponse(title = "Semana", body = "a".repeat(2_100))
        val result = CoachResponseValidator.validate(
            raw = raw,
            allowed = allowed,
            mode = CoachAnswerMode.CHAT,
        )

        assertThat(result).isInstanceOf(CoachValidationResult.Invalid::class.java)
    }

    @Test
    fun `fact based validation only allows numbers from cited packs`() {
        val run = pack(
            id = factId,
            numbers = CoachFactNumbers(
                minutes = setOf(30),
                distancesKm = setOf(4.8),
                paces = setOf(375),
                heartRates = setOf(152),
            ),
        )
        val readiness = pack(
            id = "readiness:2026-12-01",
            numbers = CoachFactNumbers(counts = setOf(7)),
        )

        val accepted = CoachResponseValidator.validateWithFacts(
            raw = analysis(body = "Você correu 4,8 km em 30 min, pace 6:15/km e FC 152 bpm."),
            facts = listOf(run, readiness),
        )
        val uncitedNumber = CoachResponseValidator.validateWithFacts(
            raw = analysis(body = "Seu check-in fez 7 pontos."),
            facts = listOf(run, readiness),
        )

        assertThat(accepted).isInstanceOf(CoachValidationResult.Valid::class.java)
        assertThat(uncitedNumber).isInstanceOf(CoachValidationResult.Invalid::class.java)
    }

    @Test
    fun `fact based validation rejects an id that was not sent`() {
        val result = CoachResponseValidator.validateWithFacts(
            raw = analysis(factsUsed = listOf("activity:2026-11-01:run-9")),
            facts = listOf(pack(factId, CoachFactNumbers(minutes = setOf(30)))),
        )

        assertThat(result).isInstanceOf(CoachValidationResult.Invalid::class.java)
    }

    private fun pack(id: String, numbers: CoachFactNumbers) = CoachFactPack(
        id = id,
        kind = CoachFactKind.ACTIVITY_DETAIL,
        text = "fato",
        numbers = numbers,
        sensitivity = CoachFactSensitivity.TRAINING,
        sourceLabel = "Corrida",
    )
}
