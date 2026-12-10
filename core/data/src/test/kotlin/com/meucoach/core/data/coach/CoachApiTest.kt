package com.meucoach.core.data.coach

import com.meucoach.core.domain.coach.CoachAnswerMode
import com.meucoach.core.domain.coach.CoachFactKind
import com.meucoach.core.domain.coach.CoachFactNumbers
import com.meucoach.core.domain.coach.CoachFactPack
import com.meucoach.core.domain.coach.CoachFactSensitivity
import com.meucoach.core.domain.coach.CoachFreeAnswerPrompt
import com.meucoach.core.domain.coach.CoachPrompt
import com.meucoach.core.domain.coach.CoachProvenance
import com.meucoach.core.domain.coach.CoachReviewAdherence
import com.meucoach.core.domain.coach.CoachReviewPrompt
import com.meucoach.core.domain.coach.CoachReviewVolume
import com.meucoach.core.domain.coach.CoachSection
import com.meucoach.core.domain.coach.CoachSessionSummary
import com.meucoach.core.domain.coach.FreeInputIntent
import kotlinx.coroutines.runBlocking
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.Test
import java.io.IOException
import java.time.DayOfWeek

class CoachApiTest {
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

    @Test
    fun `parse extrai content do envelope OpenRouter`() {
        val inner = """{"title":"Foco em base","body":"Vamos manter os 30 min.","bullets":[]}"""
        val escaped = inner.replace("\\", "\\\\").replace("\"", "\\\"")
        val body = """{"choices":[{"message":{"content":"$escaped"}}]}"""

        val parsed = HttpCoachApi.parse(body)

        assertThat(parsed.title).isEqualTo("Foco em base")
        assertThat(parsed.body).contains("30 min")
    }

    @Test
    fun `parse aceita JSON direto`() {
        val parsed = HttpCoachApi.parse("""{"title":"T","body":"Vamos manter os 30 min."}""")

        assertThat(parsed.title).isEqualTo("T")
    }

    @Test
    fun `round-trip contra servidor local`() {
        val inner = """{"title":"Foco","body":"Vamos manter os 30 min."}"""
        val escaped = inner.replace("\\", "\\\\").replace("\"", "\\\"")
        val server = com.sun.net.httpserver.HttpServer.create(java.net.InetSocketAddress(0), 0)
        server.createContext("/api/v1/coach/explain") { exchange ->
            val res = """{"model":"deepseek-chat","choices":[{"message":{"content":"$escaped"}}]}""".toByteArray()
            exchange.sendResponseHeaders(200, res.size.toLong())
            exchange.responseBody.use { it.write(res) }
        }
        server.start()
        try {
            val api = HttpCoachApi(
                baseUrl = "http://localhost:${server.address.port}",
                token = "t",
            )
            val out = runBlocking { api.explain(prompt()) }

            assertThat(out.title).isEqualTo("Foco")
            assertThat(out.provenance)
                .isEqualTo(CoachProvenance(CoachProvenance.TRANSPORT_PROXY, "deepseek-chat"))
        } finally {
            server.stop(0)
        }
    }

    @Test
    fun `erro 500 vira IOException`() {
        val server = com.sun.net.httpserver.HttpServer.create(java.net.InetSocketAddress(0), 0)
        server.createContext("/api/v1/coach/explain") { exchange ->
            val res = """{"error":"x"}""".toByteArray()
            exchange.sendResponseHeaders(500, res.size.toLong())
            exchange.responseBody.use { it.write(res) }
        }
        server.start()
        try {
            val api = HttpCoachApi(
                baseUrl = "http://localhost:${server.address.port}",
                token = "t",
            )
            assertThatThrownBy {
                kotlinx.coroutines.runBlocking { api.explain(prompt()) }
            }.isInstanceOf(IOException::class.java)
        } finally {
            server.stop(0)
        }
    }

    @Test
    fun `review usa o endpoint review com payload da semana`() {
        val inner = """{"title":"Semana passada","body":"3 de 4 sessões, 75% do volume."}"""
        val escaped = inner.replace("\\", "\\\\").replace("\"", "\\\"")
        var received = ""
        val server = com.sun.net.httpserver.HttpServer.create(java.net.InetSocketAddress(0), 0)
        server.createContext("/api/v1/coach/review") { exchange ->
            received = exchange.requestBody.bufferedReader().readText()
            val res = """{"choices":[{"message":{"content":"$escaped"}}]}""".toByteArray()
            exchange.sendResponseHeaders(200, res.size.toLong())
            exchange.responseBody.use { it.write(res) }
        }
        server.start()
        try {
            val api = HttpCoachApi(baseUrl = "http://localhost:${server.address.port}", token = "t")
            val out = runBlocking { api.review(reviewPrompt()) }

            assertThat(out.title).isEqualTo("Semana passada")
            assertThat(received).contains("\"weekStart\":\"2026-11-09\"")
            assertThat(received).contains("\"planned\":4")
            assertThat(received).contains("\"percentOfPlan\":75")
            assertThat(received).doesNotContain("Rafael")
        } finally {
            server.stop(0)
        }
    }

    @Test
    fun `freeAnswer usa o endpoint free-answer com intent, pergunta e fatos permitidos`() {
        val inner = """{"title":"Entendido","body":"Fechado, mexo só quinta e sexta."}"""
        val escaped = inner.replace("\\", "\\\\").replace("\"", "\\\"")
        var received = ""
        val server = com.sun.net.httpserver.HttpServer.create(java.net.InetSocketAddress(0), 0)
        server.createContext("/api/v1/coach/free-answer") { exchange ->
            received = exchange.requestBody.bufferedReader().readText()
            val res = """{"choices":[{"message":{"content":"$escaped"}}]}""".toByteArray()
            exchange.sendResponseHeaders(200, res.size.toLong())
            exchange.responseBody.use { it.write(res) }
        }
        server.start()
        try {
            val api = HttpCoachApi(baseUrl = "http://localhost:${server.address.port}", token = "t")
            val out = runBlocking {
                api.freeAnswer(
                    CoachFreeAnswerPrompt(
                        inputsHash = "coach-free-v1|hash",
                        intent = FreeInputIntent.ASK_COACHING,
                        dayOfWeek = DayOfWeek.THURSDAY,
                        minutes = 30,
                        allowedMinutes = setOf(30, 40),
                        allowedPercents = setOf(80, 20),
                        allowedCounts = setOf(3, 4),
                        allowedDistancesKm = setOf(8.0),
                        question = "o que e fartlek?",
                        engineContext = "Semana base com 3 treinos",
                    ),
                )
            }

            assertThat(out.title).isEqualTo("Entendido")
            assertThat(received).contains("\"intent\":\"ASK_COACHING\"")
            assertThat(received).contains("\"dayOfWeek\":\"THURSDAY\"")
            assertThat(received).contains("\"minutes\":30")
            assertThat(received).contains("\"question\":\"o que e fartlek?\"")
            assertThat(received).contains("\"allowedCounts\":[3,4]")
            assertThat(received).contains("\"inputsHash\":\"coach-free-v1|hash\"")
        } finally {
            server.stop(0)
        }
    }

    @Test
    fun `freeAnswer envia recentTurns do dia atual sanitizados`() {
        val inner = """{"title":"Entendido","body":"Fechado, mexo só quinta e sexta."}"""
        val escaped = inner.replace("\\", "\\\\").replace("\"", "\\\"")
        var received = ""
        val server = com.sun.net.httpserver.HttpServer.create(java.net.InetSocketAddress(0), 0)
        server.createContext("/api/v1/coach/free-answer") { exchange ->
            received = exchange.requestBody.bufferedReader().readText()
            val res = """{"choices":[{"message":{"content":"$escaped"}}]}""".toByteArray()
            exchange.sendResponseHeaders(200, res.size.toLong())
            exchange.responseBody.use { it.write(res) }
        }
        server.start()
        try {
            val api = HttpCoachApi(baseUrl = "http://localhost:${server.address.port}", token = "t")
            val out = runBlocking {
                api.freeAnswer(
                    CoachFreeAnswerPrompt(
                        inputsHash = "coach-free-v1|hash",
                        intent = FreeInputIntent.ASK_COACHING,
                        allowedMinutes = setOf(30),
                        allowedPercents = emptySet(),
                        allowedDistancesKm = emptySet(),
                        question = "e amanhã?",
                        engineContext = "dossiê",
                        recentTurns = listOf(
                            com.meucoach.core.domain.coach.CoachRecentTurn(
                                com.meucoach.core.domain.coach.CoachRecentTurn.Speaker.YOU,
                                "por que hoje é fácil?",
                            ),
                            com.meucoach.core.domain.coach.CoachRecentTurn(
                                com.meucoach.core.domain.coach.CoachRecentTurn.Speaker.COACH,
                                "Porque o sono foi curto.",
                            ),
                        ),
                    ),
                )
            }

            assertThat(out.title).isEqualTo("Entendido")
            assertThat(received).contains("\"recentTurns\"")
            assertThat(received).contains("\"role\":\"you\"")
            assertThat(received).contains("por que hoje")
            assertThat(received).contains("\"role\":\"coach\"")
            assertThat(received).doesNotContain("Rafael")
        } finally {
            server.stop(0)
        }
    }

    @Test
    fun `freeAnswer envia mode e facts mantendo as allow-lists antigas`() {
        val inner = """{"title":"Entendido","body":"Boa corrida."}"""
        val escaped = inner.replace("\\", "\\\\").replace("\"", "\\\"")
        var received = ""
        val server = com.sun.net.httpserver.HttpServer.create(java.net.InetSocketAddress(0), 0)
        server.createContext("/api/v1/coach/free-answer") { exchange ->
            received = exchange.requestBody.bufferedReader().readText()
            val res = """{"choices":[{"message":{"content":"$escaped"}}]}""".toByteArray()
            exchange.sendResponseHeaders(200, res.size.toLong())
            exchange.responseBody.use { it.write(res) }
        }
        server.start()
        try {
            val api = HttpCoachApi(baseUrl = "http://localhost:${server.address.port}", token = "t")
            runBlocking {
                api.freeAnswer(
                    CoachFreeAnswerPrompt(
                        inputsHash = "run|run-1|no-prescription|no-engine|run-analysis-v1",
                        intent = FreeInputIntent.ANALYZE_LAST_RUN,
                        allowedMinutes = setOf(30),
                        allowedPercents = emptySet(),
                        allowedDistancesKm = setOf(5.0),
                        question = "analisa minha última corrida",
                        engineContext = "Analise a corrida.",
                        mode = CoachAnswerMode.ANALYSIS,
                        facts = listOf(analysisPack()),
                    ),
                )
            }

            assertThat(received).contains("\"mode\":\"ANALYSIS\"")
            assertThat(received).contains("\"facts\":[{")
            assertThat(received).contains("\"id\":\"activity:2026-12-01:run-1\"")
            assertThat(received).contains("\"kind\":\"ACTIVITY_DETAIL\"")
            assertThat(received).contains("\"sensitivity\":\"TRAINING\"")
            assertThat(received).contains("\"sourceLabel\":\"Corrida de terça\"")
            assertThat(received).contains("\"decimals\":[1.6]")
            assertThat(received).contains("\"paces\":[360]")
            assertThat(received).contains("\"heartRates\":[150]")
            assertThat(received).contains("\"allowedMinutes\":[30]")
            assertThat(received).contains("\"allowedDistancesKm\":[5]")
        } finally {
            server.stop(0)
        }
    }

    @Test
    fun `parse aceita sections e factsUsed`() {
        val parsed = HttpCoachApi.parse(
            """{"title":"Sua terça","body":"Resumo da corrida.", "sections":[
                {"heading":"O que foi bem","text":"Ritmo constante."},
                {"heading":"O que observar","text":"FC subiu no fim."},
                {"heading":"Como aplicar","text":"Comece tranquilo."}],
                "factsUsed":["activity:2026-12-01:run-1"],"suggestedAction":"ADJUST_WEEK"}""",
        )

        assertThat(parsed.title).isEqualTo("Sua terça")
        assertThat(parsed.sections).containsExactly(
            CoachSection("O que foi bem", "Ritmo constante."),
            CoachSection("O que observar", "FC subiu no fim."),
            CoachSection("Como aplicar", "Comece tranquilo."),
        )
        assertThat(parsed.factsUsed).containsExactly("activity:2026-12-01:run-1")
        assertThat(parsed.suggestedAction).isEqualTo("ADJUST_WEEK")
    }

    @Test
    fun `parse aceita sections no envelope OpenRouter`() {
        val sections = """{"heading":"O que foi bem","text":"Ritmo."},""" +
            """{"heading":"O que observar","text":"FC."},""" +
            """{"heading":"Como aplicar","text":"Solto."}"""
        val inner = """{"title":"Sua terça","body":"Resumo.","sections":[$sections],""" +
            """"factsUsed":["activity:2026-12-01:run-1"]}"""
        val escaped = inner.replace("\\", "\\\\").replace("\"", "\\\"")
        val body = """{"choices":[{"message":{"content":"$escaped"}}]}"""

        val parsed = HttpCoachApi.parse(body)

        assertThat(parsed.sections).hasSize(3)
        assertThat(parsed.factsUsed).containsExactly("activity:2026-12-01:run-1")
    }

    @Test
    fun `parse mantem o formato antigo de title body bullets`() {
        val parsed = HttpCoachApi.parse(
            """{"title":"T","body":"Vamos manter os 30 min.","bullets":["Base","Constância"]}""",
        )

        assertThat(parsed.bullets).containsExactly("Base", "Constância")
        assertThat(parsed.sections).isEmpty()
        assertThat(parsed.factsUsed).isEmpty()
    }

    @Test
    fun `parse rejeita sections e factsUsed invalidos`() {
        assertThatThrownBy {
            HttpCoachApi.parse("""{"title":"T","body":"B","sections":"x"}""")
        }.isInstanceOf(IOException::class.java)
        assertThatThrownBy {
            HttpCoachApi.parse(
                """{"title":"T","body":"B","sections":[{"heading":"","text":"x"}]}""",
            )
        }.isInstanceOf(IOException::class.java)
        assertThatThrownBy {
            HttpCoachApi.parse("""{"title":"T","body":"B","factsUsed":[1]}""")
        }.isInstanceOf(IOException::class.java)
    }

    @Test
    fun `parse rejeita body que nao e texto`() {
        assertThatThrownBy {
            HttpCoachApi.parse("""{"title":"Coach","body":{"":": "Semana de 09/11 a 15/11."}}""")
        }.isInstanceOf(IOException::class.java)
    }

    @Test
    fun `parse rejeita payload sem title ou body`() {
        assertThatThrownBy {
            HttpCoachApi.parse("""{"body":"Semana de 09/11 a 15/11."}""")
        }.isInstanceOf(IOException::class.java)
        assertThatThrownBy {
            HttpCoachApi.parse("""{"title":"Coach","body":"   "}""")
        }.isInstanceOf(IOException::class.java)
    }

    @Test
    fun `parse rejeita json invalido em vez de exibir texto cru`() {
        assertThatThrownBy {
            HttpCoachApi.parse("isso não é json")
        }.isInstanceOf(IOException::class.java)
    }

    @Test
    fun `erro de upstream nao copia o corpo para a IOException`() {
        val server = com.sun.net.httpserver.HttpServer.create(java.net.InetSocketAddress(0), 0)
        server.createContext("/api/v1/coach/explain") { exchange ->
            val res = """{"secret":"SEGREDO"}""".toByteArray()
            exchange.sendResponseHeaders(400, res.size.toLong())
            exchange.responseBody.use { it.write(res) }
        }
        server.start()
        try {
            val api = HttpCoachApi(baseUrl = "http://localhost:${server.address.port}", token = "t")
            val failure = runCatching {
                runBlocking { api.explain(prompt()) }
            }.exceptionOrNull()

            assertThat(failure).isInstanceOf(IOException::class.java)
            assertThat(failure?.message).contains("400").doesNotContain("SEGREDO")
        } finally {
            server.stop(0)
        }
    }

    private fun analysisPack() = CoachFactPack(
        id = "activity:2026-12-01:run-1",
        kind = CoachFactKind.ACTIVITY_DETAIL,
        text = "CORRIDA: 5,0 km · 30 min · pace médio 6:00/km · FC média 150 bpm.",
        numbers = CoachFactNumbers(
            minutes = setOf(30),
            distancesKm = setOf(5.0),
            decimals = setOf(1.6),
            paces = setOf(360),
            heartRates = setOf(150),
        ),
        sensitivity = CoachFactSensitivity.TRAINING,
        sourceLabel = "Corrida de terça",
    )

    private fun reviewPrompt() = CoachReviewPrompt(
        inputsHash = "coach-review-v1|hash",
        locale = "pt-BR",
        weekStart = "2026-11-09",
        weekEnd = "2026-11-15",
        status = "AVAILABLE",
        adherence = CoachReviewAdherence(
            planned = 4,
            done = 3,
            verified = 2,
            manual = 1,
            legacy = 0,
            skipped = 1,
            percent = 75,
        ),
        volume = CoachReviewVolume(plannedMin = 120, executedMin = 90, extraMin = 10, percentOfPlan = 75),
        quality = null,
        readiness = null,
        sleep = null,
        intensity = null,
        observations = listOf("ADHERENCE_PARTIAL"),
        ruleIds = listOf("R-REVIEW-01"),
        confidence = "MEDIUM",
    )
}
