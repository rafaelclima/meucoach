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
    fun `analysis asks for sections and factsUsed enum`(): Unit = runBlocking {
        val engine = FakeEngine(
            """{"title":"Análise","body":"Bom treino.","sections":[""" +
                """{"heading":"Carga","text":"Dentro do plano."},""" +
                """{"heading":"Ritmo","text":"Constante."},""" +
                """{"heading":"Próximo","text":"Mantenha fácil."}],""" +
                """"factsUsed":["pack-1"]}""",
        )
        val response = LiteRtCoachApi(engine).freeAnswer(freePrompt(CoachAnswerMode.ANALYSIS))

        assertThat(response.sections).hasSize(3)
        assertThat(response.factsUsed).containsExactly("pack-1")
        assertThat(engine.lastRequest?.jsonSchema).contains("\"pack-1\"", "\"sections\"", "\"factsUsed\"")
        assertThat(engine.lastRequest?.systemInstruction)
            .contains("factsUsed", "FORMATO LOCAL OBRIGATÓRIO")
        assertThat(engine.lastRequest?.maxOutputTokens)
            .isEqualTo(CoachLocalPrompts.ANALYSIS_MAX_OUTPUT_TOKENS)
    }

    @Test
    fun `apply uses the apply prompt and its three headings`(): Unit = runBlocking {
        val engine = FakeEngine("""{"title":"Como fazer","body":"Ok."}""")
        LiteRtCoachApi(engine).freeAnswer(freePrompt(CoachAnswerMode.APPLY))

        assertThat(engine.lastRequest?.systemInstruction)
            .contains("briefing", "ALVO", "Como executar", "FORMATO LOCAL OBRIGATÓRIO")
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

    private class FakeEngine(private val response: String, private val delayMs: Long = 0) : LocalCoachEngine {
        override val backend: String = "cpu"
        var lastRequest: LocalCoachRequest? = null
            private set

        override fun generate(request: LocalCoachRequest): Flow<String> = flow {
            lastRequest = request
            if (delayMs > 0) delay(delayMs)
            emit(response)
        }

        override suspend fun warmUp() = Unit

        override fun close() = Unit
    }
}
