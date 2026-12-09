package com.meucoach.app.coach.litert

import com.meucoach.core.domain.coach.CoachAnswerMode
import com.meucoach.core.domain.coach.CoachFactKind
import com.meucoach.core.domain.coach.CoachFactNumbers
import com.meucoach.core.domain.coach.CoachFactPack
import com.meucoach.core.domain.coach.CoachFactSensitivity
import com.meucoach.core.domain.coach.CoachFreeAnswerPrompt
import com.meucoach.core.domain.coach.CoachPrompt
import com.meucoach.core.domain.coach.CoachReviewPrompt
import com.meucoach.core.domain.coach.CoachSessionSummary
import com.meucoach.core.domain.coach.FreeInputIntent
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.runBlocking
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.IOException

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class LiteRtCoachApiTest {

    @Test
    fun `explain parses the same title body bullets contract`(): Unit = runBlocking {
        val engine = FakeEngine(
            """{"title":"Semana leve","body":"Mantenha o ritmo fácil.","bullets":["Hidrate"]}""",
        )
        val response = LiteRtCoachApi(engine).explain(prompt())

        assertThat(response.title).isEqualTo("Semana leve")
        assertThat(response.body).isEqualTo("Mantenha o ritmo fácil.")
        assertThat(response.bullets).containsExactly("Hidrate")
        assertThat(engine.lastRequest?.jsonSchema).contains("\"title\"")
        assertThat(engine.lastRequest?.systemInstruction).contains("Nunca invente pace")
    }

    @Test
    fun `review uses the chat contract`(): Unit = runBlocking {
        val engine = FakeEngine("""{"title":"Revisão","body":"Semana concluída."}""")
        val response = LiteRtCoachApi(engine).review(reviewPrompt())

        assertThat(response.title).isEqualTo("Revisão")
        assertThat(engine.lastRequest?.jsonSchema).doesNotContain("\"sections\"")
    }

    @Test
    fun `analysis maps the flat local fields to canonical sections`(): Unit = runBlocking {
        val engine = FakeEngine(
            """{"factUsed":"pack-1","title":"Análise","body":"Bom treino.",""" +
                """"oQueFoiBem":"Carga dentro do plano.","oQueObservar":"Ritmo constante.",""" +
                """"comoAplicar":"Mantenha fácil.","suggestedAction":"NONE"}""",
        )
        val response = LiteRtCoachApi(engine).freeAnswer(freePrompt(CoachAnswerMode.ANALYSIS))

        assertThat(response.sections).hasSize(3)
        assertThat(response.sections.map { it.heading })
            .containsExactly("O que foi bem", "O que observar", "Como aplicar")
        assertThat(response.factsUsed).containsExactly("pack-1")
        assertThat(engine.lastRequest?.jsonSchema)
            .contains("\"pack-1\"", "\"oQueFoiBem\"", "\"factUsed\"")
            .doesNotContain("\"sections\"", "\"factsUsed\"")
        assertThat(engine.lastRequest?.systemInstruction)
            .contains("factUsed", "FORMATO LOCAL OBRIGATÓRIO")
        assertThat(engine.lastRequest?.maxOutputTokens)
            .isEqualTo(CoachLocalPrompts.ANALYSIS_MAX_OUTPUT_TOKENS)
    }

    @Test
    fun `analysis retries once when the first completion has a blank section`(): Unit = runBlocking {
        val engine = FakeEngine(
            listOf(
                """{"factUsed":"pack-1","title":"Análise","body":"Bom treino.",""" +
                    """"oQueFoiBem":"Carga dentro do plano.","oQueObservar":"",""" +
                    """"comoAplicar":"Mantenha fácil.","suggestedAction":"NONE"}""",
                """{"factUsed":"pack-1","title":"Análise","body":"Bom treino.",""" +
                    """"oQueFoiBem":"Carga dentro do plano.","oQueObservar":"Ritmo constante.",""" +
                    """"comoAplicar":"Mantenha fácil.","suggestedAction":"NONE"}""",
            ),
        )
        val response = LiteRtCoachApi(engine).freeAnswer(freePrompt(CoachAnswerMode.ANALYSIS))

        assertThat(response.sections.map { it.text })
            .containsExactly("Carga dentro do plano.", "Ritmo constante.", "Mantenha fácil.")
        assertThat(engine.requests).hasSize(2)
        assertThat(engine.requests[1].systemInstruction).contains("CORREÇÃO OBRIGATÓRIA")
    }

    @Test
    fun `analysis retries once when the first completion cites an uncovered pace`(): Unit = runBlocking {
        val base = freePrompt(CoachAnswerMode.ANALYSIS)
        val fact = base.facts.single().copy(numbers = base.facts.single().numbers.copy(paces = setOf(373)))
        val engine = FakeEngine(
            listOf(
                """{"factUsed":"pack-1","title":"Análise","body":"Ritmo de 6:12/km.",""" +
                    """"oQueFoiBem":"A","oQueObservar":"B","comoAplicar":"C","suggestedAction":"NONE"}""",
                """{"factUsed":"pack-1","title":"Análise","body":"Ritmo de 6:13/km.",""" +
                    """"oQueFoiBem":"A","oQueObservar":"B","comoAplicar":"C","suggestedAction":"NONE"}""",
            ),
        )
        val response = LiteRtCoachApi(engine).freeAnswer(base.copy(facts = listOf(fact)))

        assertThat(response.body).contains("6:13/km")
        assertThat(engine.requests).hasSize(2)
        assertThat(engine.requests[1].systemInstruction).contains("CORREÇÃO OBRIGATÓRIA")
    }

    @Test
    fun `analysis retries a native failure with the next seed`(): Unit = runBlocking {
        val engine = FlakyEngine(
            """{"factUsed":"pack-1","title":"Análise","body":"Bom treino.",""" +
                """"oQueFoiBem":"A","oQueObservar":"B","comoAplicar":"C","suggestedAction":"NONE"}""",
        )
        val response = LiteRtCoachApi(engine).freeAnswer(freePrompt(CoachAnswerMode.ANALYSIS))

        assertThat(response.title).isEqualTo("Análise")
        assertThat(engine.seeds).containsExactly(42, 43)
    }

    @Test
    fun `analysis normalizes decimal comma only in pace context`(): Unit = runBlocking {
        val engine = FakeEngine(
            """{"factUsed":"pack-1","title":"Análise","body":"Ritmo de 6,15 por quilômetro.",""" +
                """"oQueFoiBem":"Distância de 6,15 km.","oQueObservar":"Pace 6,15/km.",""" +
                """"comoAplicar":"Mantenha fácil.","suggestedAction":"NONE"}""",
        )
        val response = LiteRtCoachApi(engine).freeAnswer(freePrompt(CoachAnswerMode.ANALYSIS))

        assertThat(response.body).contains("6:15 por quilômetro")
        assertThat(response.sections[0].text).contains("6,15 km")
        assertThat(response.sections[1].text).contains("6:15/km")
    }

    @Test
    fun `apply maps the flat local fields to the apply headings`(): Unit = runBlocking {
        val engine = FakeEngine(
            """{"factUsed":"pack-1","title":"Como fazer","body":"Ok.",""" +
                """"comoExecutar":"Aqueça e rode.","oQueObservar":"Mantenha o esforço.",""" +
                """"seApertar":"Reduza o esforço.","suggestedAction":"NONE"}""",
        )
        val response = LiteRtCoachApi(engine).freeAnswer(freePrompt(CoachAnswerMode.APPLY))

        assertThat(response.sections.map { it.heading })
            .containsExactly("Como executar", "O que observar", "Se apertar")
        assertThat(engine.lastRequest?.systemInstruction)
            .contains("briefing", "ALVO", "Como executar", "FORMATO LOCAL OBRIGATÓRIO")
        assertThat(engine.lastRequest?.jsonSchema)
            .contains("\"comoExecutar\"", "\"seApertar\"")
            .doesNotContain("\"sections\"")
    }

    @Test
    fun `root json completion detector ignores braces inside strings`() {
        assertThat(jsonRootComplete("""{"title":"a } b","body":"ok"}""")).isTrue()
        assertThat(jsonRootComplete("""{"title":"a } b","body":"ok"""")).isFalse()
        assertThat(jsonRootComplete("""```json{"title":"x","body":"y"}```""")).isTrue()
        assertThat(jsonRootComplete("""{"title":"escaped \" }","body":"y"}""")).isTrue()
    }

    @Test
    fun `invalid JSON becomes IOException for the routing fallback`() {
        val api = LiteRtCoachApi(FakeEngine("não é json"))
        assertThatThrownBy { runBlocking { api.explain(prompt()) } }
            .isInstanceOf(IOException::class.java)
    }

    @Test
    fun `timeout becomes IOException instead of cancelling the caller`() {
        val api = LiteRtCoachApi(FakeEngine("{}", delayMs = 500), chatTimeoutMs = 20)
        assertThatThrownBy { runBlocking { api.explain(prompt()) } }
            .isInstanceOf(IOException::class.java)
    }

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
        facts = listOf(
            CoachFactPack(
                id = "pack-1",
                kind = CoachFactKind.ACTIVITY_DETAIL,
                text = "Exemplo: 30 min",
                numbers = CoachFactNumbers(minutes = setOf(30)),
                sensitivity = CoachFactSensitivity.TRAINING,
                sourceLabel = "Exemplo",
            ),
        ),
    )

    private class FlakyEngine(private val response: String) : LocalCoachEngine {
        override val backend: String = "cpu"
        val seeds = mutableListOf<Int>()

        override fun generate(request: LocalCoachRequest): Flow<String> = flow {
            seeds += request.seed
            if (seeds.size == 1) throw IllegalStateException("native sampler failure")
            emit(response)
        }

        override suspend fun warmUp() = Unit

        override fun close() = Unit
    }

    private class FakeEngine(private val responses: List<String>, private val delayMs: Long = 0) : LocalCoachEngine {
        constructor(response: String, delayMs: Long = 0) : this(listOf(response), delayMs)

        override val backend: String = "cpu"
        val requests = mutableListOf<LocalCoachRequest>()
        val lastRequest: LocalCoachRequest? get() = requests.lastOrNull()
        private var index = 0

        override fun generate(request: LocalCoachRequest): Flow<String> = flow {
            requests += request
            if (delayMs > 0) delay(delayMs)
            emit(responses.getOrElse(index) { responses.last() })
            index += 1
        }

        override suspend fun warmUp() = Unit

        override fun close() = Unit
    }
}
