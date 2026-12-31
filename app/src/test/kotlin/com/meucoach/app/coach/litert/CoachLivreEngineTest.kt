package com.meucoach.app.coach.litert

import com.meucoach.core.coach.contract.CoachLivrePrompts
import com.meucoach.core.coach.contract.CoachLivreTools
import com.meucoach.core.domain.coach.CoachProvenance
import com.meucoach.core.domain.coach.chat.CoachChatConversation
import com.meucoach.core.domain.coach.chat.CoachChatMessage
import com.meucoach.core.domain.coach.chat.CoachChatRole
import com.meucoach.core.domain.coach.chat.CoachContextSnapshot
import com.meucoach.core.domain.coach.chat.CoachToolLoopPolicy
import com.meucoach.core.domain.coach.chat.CoachTracePolicy
import com.meucoach.core.domain.coach.gateway.ActivityDetailDto
import com.meucoach.core.domain.coach.gateway.ActivityQuery
import com.meucoach.core.domain.coach.gateway.ActivitySeriesBucketDto
import com.meucoach.core.domain.coach.gateway.ActivitySeriesQuery
import com.meucoach.core.domain.coach.gateway.ActivitySummaryDto
import com.meucoach.core.domain.coach.gateway.AppStateDto
import com.meucoach.core.domain.coach.gateway.AppStateQuery
import com.meucoach.core.domain.coach.gateway.CalculateDto
import com.meucoach.core.domain.coach.gateway.CalculateQuery
import com.meucoach.core.domain.coach.gateway.ChatHistoryQuery
import com.meucoach.core.domain.coach.gateway.ChatTurnDto
import com.meucoach.core.domain.coach.gateway.CheckInDto
import com.meucoach.core.domain.coach.gateway.CoachDataGateway
import com.meucoach.core.domain.coach.gateway.DailyHealthDto
import com.meucoach.core.domain.coach.gateway.GatewayMeta
import com.meucoach.core.domain.coach.gateway.GatewayResult
import com.meucoach.core.domain.coach.gateway.HealthQuery
import com.meucoach.core.domain.coach.gateway.KnowledgeDto
import com.meucoach.core.domain.coach.gateway.KnowledgeQuery
import com.meucoach.core.domain.coach.gateway.PlanQuery
import com.meucoach.core.domain.coach.gateway.PlanResultDto
import com.meucoach.core.domain.coach.gateway.PlannedSessionDto
import com.meucoach.core.domain.coach.gateway.PrescriptionDto
import com.meucoach.core.domain.coach.gateway.ProfileDto
import com.meucoach.core.domain.coach.gateway.ProfileQuery
import com.meucoach.core.domain.coach.gateway.ProgressDto
import com.meucoach.core.domain.coach.gateway.ProgressQuery
import com.meucoach.core.domain.coach.gateway.RaceDto
import com.meucoach.core.domain.coach.gateway.RacesQuery
import com.meucoach.core.domain.coach.gateway.SearchActivitiesQuery
import com.meucoach.core.domain.coach.gateway.StructureDto
import com.meucoach.core.domain.coach.gateway.TargetsDto
import com.meucoach.core.domain.coach.gateway.TrainingHistoryDto
import com.meucoach.core.domain.coach.gateway.TrainingHistoryQuery
import com.meucoach.core.domain.coach.gateway.TrainingStateDto
import com.meucoach.core.domain.coach.gateway.TrainingStateQuery
import com.meucoach.core.domain.coach.gateway.WeatherDto
import com.meucoach.core.domain.coach.gateway.WeatherQuery
import com.meucoach.core.domain.coach.gateway.WeeklyPlanDto
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.assertj.core.api.Assertions.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLog
import java.time.Instant

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class CoachLivreEngineTest {

    @Test
    fun `two passes run planner validation gateway then streaming speaker`() = runBlocking {
        val backend = FakeBackend()
        val gateway = FakeGateway()
        gateway.healthItems = listOf(DailyHealthDto(date = "2026-12-23", sleepDurationMin = 420))
        gateway.healthMeta = GatewayMeta(count = 1)
        backend.plannerResponses +=
            """{"calls":[{"tool":"get_health","arguments":{"from":"2026-12-20","to":"2026-12-23"}},""" +
            """{"tool":"get_profile","arguments":{}}]}"""
        backend.speakerChunks = listOf("Você dormiu ", "420 minutos.")
        val engine = CoachLivreEngine(backend, gateway, nowMillis = { 0L })

        val events = engine.answer(request()).toList()

        assertThat(events.first()).isEqualTo(CoachLivreEvent.Preparing)
        assertThat(gateway.executed).containsExactly("get_health", "get_profile")
        val done = events.filterIsInstance<CoachLivreEvent.Done>().single()
        assertThat(done.text).isEqualTo("Você dormiu 420 minutos.")
        assertThat(done.trace.map { it.tool }).containsExactly("get_health", "get_profile")
        assertThat(events.filterIsInstance<CoachLivreEvent.TextDelta>().map { it.text })
            .containsExactly("Você dormiu ", "420 minutos.")
        val planner = backend.sessions.first()
        assertThat(planner.config.systemInstruction).isEqualTo(CoachLivrePrompts.PLANNER_SYSTEM)
        assertThat(planner.config.jsonSchema).isEqualTo(CoachLivreTools.plannerSchemaJson())
        assertThat(planner.config.maxOutputTokens).isEqualTo(256)
        assertThat(planner.config.temperature).isEqualTo(0.0)
        val speaker = backend.sessions[1]
        assertThat(speaker.streamPrompts.single()).contains("mais recente para o mais antigo")
        assertThat(speaker.config.jsonSchema).isNull()
        assertThat(speaker.config.systemInstruction).contains("Você é o Coach")
        assertThat(speaker.config.maxOutputTokens).isEqualTo(800)
        assertThat(speaker.config.temperature).isEqualTo(0.6)
        assertThat(speaker.config.topP).isEqualTo(0.95f)
        assertThat(backend.sessions.all { it.closed }).isTrue()
        Unit
    }

    @Test
    fun `local engine implements answer engine and Done carries local provenance with model id`() = runBlocking {
        val backend = FakeBackend()
        val engine: CoachLivreAnswerEngine = CoachLivreEngine(backend, FakeGateway(), nowMillis = { 0L })
        backend.plannerResponses += """{"calls":[]}"""
        backend.speakerChunks = listOf("Oi.")

        val events = engine.answer(request()).toList()

        assertThat(engine).isInstanceOf(CoachLivreEngine::class.java)
        assertThat(engine.modelId).isEqualTo(backend.modelId)
        val done = events.filterIsInstance<CoachLivreEvent.Done>().single()
        assertThat(done.provenance).isEqualTo(
            CoachProvenance(CoachProvenance.TRANSPORT_LOCAL, backend.modelId),
        )
        Unit
    }

    @Test
    fun `planner with no calls speaks without touching the gateway`() = runBlocking {
        val backend = FakeBackend()
        val gateway = FakeGateway()
        backend.plannerResponses += """{"calls":[]}"""
        backend.speakerChunks = listOf("Conversa geral.")
        val engine = CoachLivreEngine(backend, gateway, nowMillis = { 0L })

        val events = engine.answer(request("O que é taper?")).toList()

        assertThat(gateway.executed).isEmpty()
        assertThat(events.filterIsInstance<CoachLivreEvent.Done>().single().trace).isEmpty()
        Unit
    }

    @Test
    fun `invalid arguments are never executed`() = runBlocking {
        val backend = FakeBackend()
        val gateway = FakeGateway()
        backend.plannerResponses += """{"calls":[{"tool":"get_plan","arguments":{"weekStart":"2026-12-22"}},""" +
            """{"tool":"get_health","arguments":{"from":"2026-12-01","campoSecreto":1}},""" +
            """{"tool":"get_health","arguments":{"from":"data-invalida"}}]}"""
        backend.speakerChunks = listOf("Sem dados.")
        val engine = CoachLivreEngine(backend, gateway, nowMillis = { 0L })

        val events = engine.answer(request()).toList()

        assertThat(gateway.executed).isEmpty()
        assertThat(events.filterIsInstance<CoachLivreEvent.Done>()).hasSize(1)
        Unit
    }

    @Test
    fun `unknown tool is never executed`() = runBlocking {
        val backend = FakeBackend()
        val gateway = FakeGateway()
        backend.plannerResponses += """{"calls":[{"tool":"apagar_tudo","arguments":{}}]}"""
        backend.speakerChunks = listOf("Não apago nada.")
        val engine = CoachLivreEngine(backend, gateway, nowMillis = { 0L })

        val events = engine.answer(request()).toList()

        assertThat(gateway.executed).isEmpty()
        assertThat(events.filterIsInstance<CoachLivreEvent.Done>()).hasSize(1)
        Unit
    }

    @Test
    fun `invalid tool log never echoes the model produced tool name or validation payload`() = runBlocking {
        val backend = FakeBackend()
        val gateway = FakeGateway()
        backend.plannerResponses +=
            """{"calls":[{"tool":"SEGREDO-TOOL-9182","arguments":{"campoSecreto":"SEGREDO-VALOR"}}]}"""
        backend.speakerChunks = listOf("Não executei nada.")
        val engine = CoachLivreEngine(backend, gateway, nowMillis = { 0L })

        engine.answer(request()).toList()

        val logs = ShadowLog.getLogs().map { it.msg }
        assertThat(logs).noneMatch { it.contains("SEGREDO-TOOL-9182") }
        assertThat(logs).noneMatch { it.contains("SEGREDO-VALOR") }
        assertThat(logs).anyMatch { it.contains("invalid tool=unknown errors=1") }
        Unit
    }

    @Test
    fun `malformed planner output speaks with no calls`() = runBlocking {
        val backend = FakeBackend()
        val gateway = FakeGateway()
        backend.plannerResponses += "isto não é json"
        backend.speakerChunks = listOf("Resposta geral.")
        val engine = CoachLivreEngine(backend, gateway, nowMillis = { 0L })

        val events = engine.answer(request()).toList()

        assertThat(gateway.executed).isEmpty()
        assertThat(events.filterIsInstance<CoachLivreEvent.Done>().single().text).isEqualTo("Resposta geral.")
        Unit
    }

    @Test
    fun `max calls cap stops planning and speaks with gathered facts`() = runBlocking {
        val backend = FakeBackend()
        val gateway = FakeGateway()
        val three = """{"calls":[{"tool":"get_profile","arguments":{}},{"tool":"get_profile","arguments":{}},""" +
            """{"tool":"get_profile","arguments":{}}]}"""
        backend.plannerResponses += listOf(three, three, three, three)
        backend.speakerChunks = listOf("Fatos reunidos.")
        val engine = CoachLivreEngine(backend, gateway, nowMillis = { 0L })

        val events = engine.answer(request()).toList()

        assertThat(gateway.executed).hasSize(CoachToolLoopPolicy.MAX_CALLS)
        assertThat(backend.completeCalls).isEqualTo(3)
        assertThat(events.filterIsInstance<CoachLivreEvent.Done>()).hasSize(1)
        Unit
    }

    @Test
    fun `max rounds cap stops planning and speaks`() = runBlocking {
        val backend = FakeBackend()
        val gateway = FakeGateway()
        val one = """{"calls":[{"tool":"get_profile","arguments":{}}]}"""
        backend.plannerResponses += List(6) { one }
        backend.speakerChunks = listOf("Fatos reunidos.")
        val engine = CoachLivreEngine(backend, gateway, nowMillis = { 0L })

        val events = engine.answer(request()).toList()

        assertThat(backend.completeCalls).isEqualTo(CoachToolLoopPolicy.MAX_ROUNDS)
        assertThat(gateway.executed).hasSize(CoachToolLoopPolicy.MAX_ROUNDS)
        assertThat(events.filterIsInstance<CoachLivreEvent.Done>()).hasSize(1)
        Unit
    }

    @Test
    fun `deadline after executions becomes timeout without speaking`() = runBlocking {
        val backend = FakeBackend()
        val gateway = FakeGateway()
        var now = 0L
        gateway.onExecute = { now = CoachToolLoopPolicy.TOTAL_DEADLINE_MS + 1 }
        backend.plannerResponses += """{"calls":[{"tool":"get_health","arguments":{}}]}"""
        backend.speakerChunks = listOf("Não deveria falar.")
        val engine = CoachLivreEngine(backend, gateway, nowMillis = { now })

        val events = engine.answer(request()).toList()

        assertThat(events.last()).isEqualTo(CoachLivreEvent.Error(CoachLivreErrorKind.TIMEOUT))
        assertThat(backend.sessions).hasSize(1)
        Unit
    }

    @Test
    fun `cooperative cancel during tools stops before the speaker`() = runBlocking {
        val backend = FakeBackend()
        val gateway = FakeGateway()
        val engine = CoachLivreEngine(backend, gateway, nowMillis = { 0L })
        gateway.onExecute = { engine.cancel() }
        backend.plannerResponses += """{"calls":[{"tool":"get_health","arguments":{}}]}"""
        backend.speakerChunks = listOf("Não deveria falar.")

        val events = engine.answer(request()).toList()

        assertThat(events.last()).isEqualTo(CoachLivreEvent.Cancelled)
        assertThat(backend.sessions).hasSize(1)
        assertThat(backend.sessions.single().cancelled).isTrue()
        Unit
    }

    @Test
    fun `cooperative cancel during speaker streaming ends cancelled`() = runBlocking {
        val backend = FakeBackend()
        val gateway = FakeGateway()
        val engine = CoachLivreEngine(backend, gateway, nowMillis = { 0L })
        backend.plannerResponses += """{"calls":[]}"""
        backend.speakerChunks = listOf("Primeiro ", "segundo.")
        backend.cancelSpeakerAfterFirst = true
        backend.onFirstSpeakerChunk = { engine.cancel() }

        val events = engine.answer(request()).toList()

        assertThat(events.filterIsInstance<CoachLivreEvent.TextDelta>().map { it.text })
            .containsExactly("Primeiro ")
        assertThat(events.last()).isEqualTo(CoachLivreEvent.Cancelled)
        Unit
    }

    @Test
    fun `collector cancellation during speaker streaming closes both sessions`() = runBlocking {
        val backend = FakeBackend()
        val gateway = FakeGateway()
        backend.plannerResponses += """{"calls":[]}"""
        backend.speakerChunks = listOf("Primeiro ", "segundo.")
        backend.speakerEntered = CompletableDeferred()
        backend.speakerGate = CompletableDeferred()
        val engine = CoachLivreEngine(backend, gateway, nowMillis = { 0L })

        val job = launch { engine.answer(request()).toList() }
        backend.speakerEntered!!.await()
        job.cancelAndJoin()

        assertThat(backend.sessions).hasSize(2)
        assertThat(backend.sessions.all { it.closed }).isTrue()
        Unit
    }

    @Test
    fun `truncated tool page is signalled in the facts`() = runBlocking {
        val backend = FakeBackend()
        val gateway = FakeGateway()
        gateway.healthItems = listOf(
            DailyHealthDto(date = "2026-12-22", sleepDurationMin = 400),
            DailyHealthDto(date = "2026-12-23", sleepDurationMin = 420),
        )
        gateway.healthMeta = GatewayMeta(count = 2, truncated = true, nextCursor = "2")
        backend.plannerResponses += """{"calls":[{"tool":"get_health","arguments":{"from":"2026-12-20"}}]}"""
        backend.speakerChunks = listOf("Sono recente.")
        val engine = CoachLivreEngine(backend, gateway, nowMillis = { 0L })

        val events = engine.answer(request()).toList()

        val speakerPrompt = backend.sessions[1].streamPrompts.single()
        assertThat(speakerPrompt).contains("truncado")
        val done = events.filterIsInstance<CoachLivreEvent.Done>().single()
        assertThat(done.factsTruncated).isTrue()
        assertThat(events.filterIsInstance<CoachLivreEvent.ToolFinished>().single().truncated).isTrue()
        Unit
    }

    @Test
    fun `facts over the budget keep the newest and signal the cut`() = runBlocking {
        val backend = FakeBackend()
        val gateway = FakeGateway()
        gateway.chatQueue = mutableListOf(
            listOf(
                ChatTurnDto(
                    id = "1",
                    role = "YOU",
                    body = "ANTIGO" + "a".repeat(3_000),
                    createdAt = "x",
                    timezone = "UTC",
                ),
            ),
            listOf(
                ChatTurnDto(
                    id = "2",
                    role = "YOU",
                    body = "MEIO" + "b".repeat(3_000),
                    createdAt = "x",
                    timezone = "UTC",
                ),
            ),
            listOf(
                ChatTurnDto(
                    id = "3",
                    role = "YOU",
                    body = "RECENTE" + "c".repeat(3_000),
                    createdAt = "x",
                    timezone = "UTC",
                ),
            ),
        )
        backend.plannerResponses += """{"calls":[{"tool":"get_chat_history","arguments":{}},""" +
            """{"tool":"get_chat_history","arguments":{}},{"tool":"get_chat_history","arguments":{}}]}"""
        backend.speakerChunks = listOf("Resumo recente.")
        val engine = CoachLivreEngine(backend, gateway, nowMillis = { 0L })

        val events = engine.answer(request()).toList()

        val speakerPrompt = backend.sessions[1].streamPrompts.single()
        assertThat(speakerPrompt).contains("RECENTE")
        assertThat(speakerPrompt).doesNotContain("ANTIGO")
        assertThat(speakerPrompt).contains("truncado")
        assertThat(events.filterIsInstance<CoachLivreEvent.Done>().single().factsTruncated).isTrue()
        Unit
    }

    @Test
    fun `trace carries tool count and period bucket without raw values`() = runBlocking {
        val backend = FakeBackend()
        val gateway = FakeGateway()
        gateway.chatItems = listOf(
            ChatTurnDto(id = "act-secreto", role = "YOU", body = "oi", createdAt = "x", timezone = "UTC"),
            ChatTurnDto(id = "2", role = "COACH", body = "olá", createdAt = "x", timezone = "UTC"),
        )
        backend.plannerResponses +=
            """{"calls":[{"tool":"get_chat_history","arguments":{"from":"2026-12-01","searchText":"termo-secreto"}}]}"""
        backend.speakerChunks = listOf("Achei dois turnos.")
        val engine = CoachLivreEngine(backend, gateway, nowMillis = { 0L })

        val events = engine.answer(request()).toList()

        val done = events.filterIsInstance<CoachLivreEvent.Done>().single()
        assertThat(done.trace).hasSize(1)
        assertThat(done.trace.single().tool).isEqualTo("get_chat_history")
        assertThat(done.trace.single().count).isEqualTo(2)
        assertThat(done.trace.single().periodBucket).isEqualTo("2026-12")
        val json = CoachTracePolicy.toJson(done.trace)
        assertThat(json).doesNotContain("termo-secreto", "act-secreto")
        Unit
    }

    @Test
    fun `planner budget drops the oldest recent turns but never the question`() = runBlocking {
        val backend = FakeBackend()
        val gateway = FakeGateway()
        backend.plannerResponses += """{"calls":[]}"""
        backend.speakerChunks = listOf("Ok.")
        val messages = (0..7).map { index ->
            CoachChatMessage(
                id = "m$index",
                role = if (index % 2 == 0) CoachChatRole.USER else CoachChatRole.ASSISTANT,
                body = (if (index == 7) "NOVO-" else "VELHO-$index-") + "x".repeat(500),
                createdAt = Instant.EPOCH,
            )
        }
        val engine = CoachLivreEngine(backend, gateway, nowMillis = { 0L })

        engine.answer(request(messages = messages)).toList()

        val planner = backend.sessions.first()
        val plannerSeen = planner.config.initialMessages.joinToString("\n") { it.text } +
            planner.completePrompts.joinToString("\n")
        assertThat(plannerSeen).doesNotContain("VELHO-0-")
        assertThat(plannerSeen).contains("NOVO-")
        assertThat(planner.completePrompts.single()).contains("Me ajude com uma dúvida.")
        Unit
    }

    @Test
    fun `second planner round sends only the facts delta on the persistent session`() = runBlocking {
        val backend = FakeBackend()
        val gateway = FakeGateway()
        backend.plannerResponses += listOf(
            """{"calls":[{"tool":"get_profile","arguments":{}}]}""",
            """{"calls":[]}""",
        )
        backend.speakerChunks = listOf("Pronto.")
        val engine = CoachLivreEngine(backend, gateway, nowMillis = { 0L })

        val events = engine.answer(request()).toList()

        val planner = backend.sessions.first()
        assertThat(planner.completePrompts).hasSize(2)
        assertThat(planner.completePrompts[0]).contains("Esquema de ferramentas")
        // The persistent conversation already holds system+schema+question:
        // resending the full prompt would double-count them against the
        // native context window (on-device RESOURCE_EXHAUSTED at round 2).
        assertThat(planner.completePrompts[1]).doesNotContain("Esquema de ferramentas")
        assertThat(planner.completePrompts[1]).doesNotContain(CoachLivreTools.plannerSchemaJson())
        assertThat(planner.completePrompts[1]).contains("já consultados")
        assertThat(events.filterIsInstance<CoachLivreEvent.Done>().single().trace.map { it.tool })
            .containsExactly("get_profile")
        Unit
    }

    @Test
    fun `planner failure after gathered facts speaks instead of erroring`() = runBlocking {
        val backend = FakeBackend()
        val gateway = FakeGateway()
        backend.plannerResponses += """{"calls":[{"tool":"get_profile","arguments":{}}]}"""
        backend.failCompleteOnCall = 2
        backend.speakerChunks = listOf("Com os fatos reunidos.")
        val engine = CoachLivreEngine(backend, gateway, nowMillis = { 0L })

        val events = engine.answer(request()).toList()

        assertThat(events.filterIsInstance<CoachLivreEvent.Error>()).isEmpty()
        val done = events.filterIsInstance<CoachLivreEvent.Done>().single()
        assertThat(done.text).isEqualTo("Com os fatos reunidos.")
        assertThat(done.trace.map { it.tool }).containsExactly("get_profile")
        Unit
    }

    @Test
    fun `invalid planner call retries with the validation hint instead of speaking without facts`() = runBlocking {
        val backend = FakeBackend()
        val gateway = FakeGateway()
        backend.plannerResponses += listOf(
            """{"calls":[{"tool":"get_activity","arguments":{}}]}""",
            """{"calls":[{"tool":"search_activities","arguments":{"limit":5}}]}""",
            """{"calls":[]}""",
        )
        backend.speakerChunks = listOf("Busquei suas atividades.")
        val engine = CoachLivreEngine(backend, gateway, nowMillis = { 0L })

        val events = engine.answer(request()).toList()

        assertThat(gateway.executed).containsExactly("search_activities")
        val planner = backend.sessions.first()
        assertThat(planner.completePrompts).hasSize(3)
        assertThat(planner.completePrompts[1]).contains("missing required field: activityId")
        val done = events.filterIsInstance<CoachLivreEvent.Done>().single()
        assertThat(done.trace.map { it.tool }).containsExactly("search_activities")
        Unit
    }

    @Test
    fun `empty search feeds a widening hint into the next planner round`() = runBlocking {
        val backend = FakeBackend()
        val gateway = FakeGateway()
        gateway.activities = listOf(
            ActivitySummaryDto(
                id = "act-1",
                date = "2026-12-20",
                timezone = "America/Sao_Paulo",
                sport = "RUNNING",
                modality = "TREADMILL",
                sourceKind = "FILE",
                durationSec = 1500,
                distanceM = 5000.0,
            ),
        )
        gateway.searchQueue = mutableListOf(emptyList())
        backend.plannerResponses += listOf(
            """{"calls":[{"tool":"search_activities","arguments":{"from":"2026-12-23","to":"2026-12-23","modality":"OUTDOOR","limit":1}}]}""",
            """{"calls":[{"tool":"search_activities","arguments":{"limit":5}}]}""",
            """{"calls":[]}""",
        )
        backend.speakerChunks = listOf("Achei sua última corrida.")
        val engine = CoachLivreEngine(backend, gateway, nowMillis = { 0L })

        val events = engine.answer(request()).toList()

        val planner = backend.sessions.first()
        assertThat(planner.completePrompts[1]).contains("retornou vazio")
        assertThat(gateway.executed).containsExactly("search_activities", "search_activities")
        assertThat(events.filterIsInstance<CoachLivreEvent.Done>().single().trace.map { it.tool })
            .containsExactly("search_activities", "search_activities")
        Unit
    }

    @Test
    fun `unasked modality filter is stripped from planner searches`() = runBlocking {
        val backend = FakeBackend()
        val gateway = FakeGateway()
        backend.plannerResponses +=
            """{"calls":[{"tool":"search_activities","arguments":{"modality":"OUTDOOR","limit":5}}]}"""
        backend.speakerChunks = listOf("Busquei sem o filtro.")
        val engine = CoachLivreEngine(backend, gateway, nowMillis = { 0L })

        engine.answer(request()).toList()

        assertThat(gateway.lastSearchQuery?.modality).isNull()
        Unit
    }

    @Test
    fun `asked modality filter is kept on planner searches`() = runBlocking {
        val backend = FakeBackend()
        val gateway = FakeGateway()
        backend.plannerResponses +=
            """{"calls":[{"tool":"search_activities","arguments":{"modality":"TREADMILL","limit":5}}]}"""
        backend.speakerChunks = listOf("Busquei na esteira.")
        val engine = CoachLivreEngine(backend, gateway, nowMillis = { 0L })

        engine.answer(request("Qual minha última corrida na esteira?")).toList()

        assertThat(gateway.lastSearchQuery?.modality)
            .isEqualTo(com.meucoach.core.model.ActivityModality.TREADMILL)
        Unit
    }

    @Test
    fun `single-day search window is widened to cover both dates quoted in the question`() = runBlocking {
        val backend = FakeBackend()
        val gateway = FakeGateway()
        backend.plannerResponses +=
            """{"calls":[{"tool":"search_activities","arguments":{"from":"2026-12-20","to":"2026-12-20","sport":"RUNNING","limit":10}}]}"""
        backend.speakerChunks = listOf("Comparei as duas corridas.")
        val engine = CoachLivreEngine(backend, gateway, nowMillis = { 0L })

        engine.answer(request("Minha corrida de 20/12 foi mais rápida que a de 18/12?")).toList()

        assertThat(gateway.lastSearchQuery?.from).isEqualTo("2026-12-18")
        assertThat(gateway.lastSearchQuery?.to).isEqualTo("2026-12-20")
        Unit
    }

    @Test
    fun `search window already covering quoted dates is left untouched`() = runBlocking {
        val backend = FakeBackend()
        val gateway = FakeGateway()
        backend.plannerResponses +=
            """{"calls":[{"tool":"search_activities","arguments":{"from":"2026-12-01","to":"2026-12-31","limit":10}}]}"""
        backend.speakerChunks = listOf("Comparei as duas corridas.")
        val engine = CoachLivreEngine(backend, gateway, nowMillis = { 0L })

        engine.answer(request("Minha corrida de 20/12 foi mais rápida que a de 18/12?")).toList()

        assertThat(gateway.lastSearchQuery?.from).isEqualTo("2026-12-01")
        assertThat(gateway.lastSearchQuery?.to).isEqualTo("2026-12-31")
        Unit
    }

    @Test
    fun `planner window is kept when the question quotes no dates and asks no last run`() = runBlocking {
        val backend = FakeBackend()
        val gateway = FakeGateway()
        backend.plannerResponses +=
            """{"calls":[{"tool":"search_activities","arguments":{"from":"2026-12-20","to":"2026-12-20","limit":5}}]}"""
        backend.speakerChunks = listOf("Achei suas corridas.")
        val engine = CoachLivreEngine(backend, gateway, nowMillis = { 0L })

        engine.answer(request("Quais corridas estão registradas esta semana?")).toList()

        assertThat(gateway.lastSearchQuery?.from).isEqualTo("2026-12-20")
        assertThat(gateway.lastSearchQuery?.to).isEqualTo("2026-12-20")
        Unit
    }

    @Test
    fun `textual quoted dates widen the search window`() = runBlocking {
        val backend = FakeBackend()
        val gateway = FakeGateway()
        backend.plannerResponses +=
            """{"calls":[{"tool":"search_activities","arguments":{"from":"2026-12-20","to":"2026-12-20","limit":10}}]}"""
        backend.speakerChunks = listOf("Comparei as duas corridas.")
        val engine = CoachLivreEngine(backend, gateway, nowMillis = { 0L })

        val question = "Minha corrida de 20 de dezembro foi mais rápida que a de 18 de dezembro?"
        engine.answer(request(question)).toList()

        assertThat(gateway.lastSearchQuery?.from).isEqualTo("2026-12-18")
        assertThat(gateway.lastSearchQuery?.to).isEqualTo("2026-12-20")
        Unit
    }

    @Test
    fun `training history window is widened to cover quoted dates`() = runBlocking {
        val backend = FakeBackend()
        val gateway = FakeGateway()
        backend.plannerResponses +=
            """{"calls":[{"tool":"get_training_history","arguments":{"from":"2026-12-20","to":"2026-12-20","limit":10}}]}"""
        backend.speakerChunks = listOf("Comparei as duas corridas.")
        val engine = CoachLivreEngine(backend, gateway, nowMillis = { 0L })

        engine.answer(request("Minha corrida de 20/12 foi mais rápida que a de 18/12?")).toList()

        assertThat(gateway.lastHistoryQuery?.from).isEqualTo("2026-12-18")
        assertThat(gateway.lastHistoryQuery?.to).isEqualTo("2026-12-20")
        Unit
    }

    @Test
    fun `bounded window is dropped for last-run questions without quoted dates`() = runBlocking {
        val backend = FakeBackend()
        val gateway = FakeGateway()
        backend.plannerResponses +=
            """{"calls":[{"tool":"search_activities","arguments":{"from":"2026-12-21","to":"2026-12-23","limit":5}}]}"""
        backend.speakerChunks = listOf("Achei sua última corrida.")
        val engine = CoachLivreEngine(backend, gateway, nowMillis = { 0L })

        engine.answer(request("Como foi meu pace por km na última corrida?")).toList()

        assertThat(gateway.lastSearchQuery?.from).isNull()
        assertThat(gateway.lastSearchQuery?.to).isNull()
        Unit
    }

    @Test
    fun `bounded window is kept for yesterday questions without last-run wording`() = runBlocking {
        val backend = FakeBackend()
        val gateway = FakeGateway()
        backend.plannerResponses +=
            """{"calls":[{"tool":"search_activities","arguments":{"from":"2026-12-22","to":"2026-12-22","limit":5}}]}"""
        backend.speakerChunks = listOf("Busquei a corrida de ontem.")
        val engine = CoachLivreEngine(backend, gateway, nowMillis = { 0L })

        engine.answer(request("Qual foi o pace da minha corrida de ontem?")).toList()

        assertThat(gateway.lastSearchQuery?.from).isEqualTo("2026-12-22")
        assertThat(gateway.lastSearchQuery?.to).isEqualTo("2026-12-22")
        Unit
    }

    @Test
    fun `quoted dates take precedence over last-run unbounding`() = runBlocking {
        val backend = FakeBackend()
        val gateway = FakeGateway()
        backend.plannerResponses +=
            """{"calls":[{"tool":"search_activities","arguments":{"from":"2026-12-21","to":"2026-12-23","limit":5}}]}"""
        backend.speakerChunks = listOf("Achei a corrida do dia 20.")
        val engine = CoachLivreEngine(backend, gateway, nowMillis = { 0L })

        engine.answer(request("Qual foi minha última corrida em 20/12?")).toList()

        assertThat(gateway.lastSearchQuery?.from).isEqualTo("2026-12-20")
        assertThat(gateway.lastSearchQuery?.to).isEqualTo("2026-12-23")
        Unit
    }

    @Test
    fun `bounded history window is dropped for last-run questions`() = runBlocking {
        val backend = FakeBackend()
        val gateway = FakeGateway()
        backend.plannerResponses +=
            """{"calls":[{"tool":"get_training_history","arguments":{"from":"2026-12-22","to":"2026-12-23","limit":5}}]}"""
        backend.speakerChunks = listOf("Achei seu histórico.")
        val engine = CoachLivreEngine(backend, gateway, nowMillis = { 0L })

        engine.answer(request("Qual foi minha última corrida?")).toList()

        assertThat(gateway.lastHistoryQuery?.from).isNull()
        assertThat(gateway.lastHistoryQuery?.to).isNull()
        Unit
    }

    @Test
    fun `multi-date comparison floors the search limit`() = runBlocking {
        val backend = FakeBackend()
        val gateway = FakeGateway()
        backend.plannerResponses +=
            """{"calls":[{"tool":"search_activities","arguments":{"from":"2026-12-18","to":"2026-12-20","limit":1}}]}"""
        backend.speakerChunks = listOf("Comparei as duas corridas.")
        val engine = CoachLivreEngine(backend, gateway, nowMillis = { 0L })

        engine.answer(request("Qual corrida durou mais: a de 20/12 ou a de 18/12?")).toList()

        assertThat(gateway.lastSearchQuery?.from).isEqualTo("2026-12-18")
        assertThat(gateway.lastSearchQuery?.to).isEqualTo("2026-12-20")
        assertThat(gateway.lastSearchQuery?.limit).isEqualTo(4)
        Unit
    }

    @Test
    fun `single-date question keeps the planner limit`() = runBlocking {
        val backend = FakeBackend()
        val gateway = FakeGateway()
        backend.plannerResponses +=
            """{"calls":[{"tool":"search_activities","arguments":{"from":"2026-12-20","to":"2026-12-20","limit":1}}]}"""
        backend.speakerChunks = listOf("Achei a corrida do dia 20.")
        val engine = CoachLivreEngine(backend, gateway, nowMillis = { 0L })

        engine.answer(request("Como foi meu pace na corrida de 20/12?")).toList()

        assertThat(gateway.lastSearchQuery?.limit).isEqualTo(1)
        Unit
    }

    @Test
    fun `search digest carries max heart rate`() = runBlocking {
        val backend = FakeBackend()
        val gateway = FakeGateway()
        gateway.activities = listOf(
            ActivitySummaryDto(
                id = "act-1",
                date = "2026-12-20",
                timezone = "America/Sao_Paulo",
                sport = "RUNNING",
                modality = "TREADMILL",
                sourceKind = "FILE",
                durationSec = 1500,
                distanceM = 5000.0,
                averageHeartRate = 145,
                maxHeartRate = 158,
            ),
        )
        backend.plannerResponses += """{"calls":[{"tool":"search_activities","arguments":{"limit":5}}]}"""
        backend.speakerChunks = listOf("Sua FC máxima foi registrada.")
        val engine = CoachLivreEngine(backend, gateway, nowMillis = { 0L })

        engine.answer(request()).toList()

        val speakerPrompt = backend.sessions[1].streamPrompts.single()
        assertThat(speakerPrompt).contains("FC máx 158 bpm")
        Unit
    }

    @Test
    fun `search digest carries pace formatted as clock time`() = runBlocking {
        val backend = FakeBackend()
        val gateway = FakeGateway()
        gateway.activities = listOf(
            ActivitySummaryDto(
                id = "act-1",
                date = "2026-12-20",
                timezone = "America/Sao_Paulo",
                sport = "RUNNING",
                modality = "TREADMILL",
                sourceKind = "FILE",
                durationSec = 1500,
                distanceM = 5000.0,
                averagePaceSecPerKm = 300,
            ),
        )
        backend.plannerResponses += """{"calls":[{"tool":"search_activities","arguments":{"limit":5}}]}"""
        backend.speakerChunks = listOf("Seu pace foi registrado.")
        val engine = CoachLivreEngine(backend, gateway, nowMillis = { 0L })

        engine.answer(request()).toList()

        val speakerPrompt = backend.sessions[1].streamPrompts.single()
        assertThat(speakerPrompt).contains("pace 5:00/km")
        assertThat(speakerPrompt).doesNotContain("s/km")
        Unit
    }

    @Test
    fun `plan facts render as digest lines with every session reachable`() = runBlocking {
        val backend = FakeBackend()
        val gateway = FakeGateway()
        gateway.planResult = PlanResultDto(
            plan = WeeklyPlanDto(
                weekStart = "2026-12-21",
                weeklyMinutes = 150,
                sessions = listOf(
                    PlannedSessionDto(
                        id = "plan-mon",
                        date = "2026-12-21",
                        type = "EASY",
                        title = "Corrida leve",
                        durationMin = 30,
                        targets = TargetsDto(paceSlowSecPerKm = 360, distanceKm = 5.0, rpe = 4),
                        status = "PLANNED",
                        structure = StructureDto(warmupMin = 5, cooldownMin = 5, totalMin = 30),
                    ),
                    PlannedSessionDto(
                        id = "plan-sat",
                        date = "2026-12-26",
                        type = "LONG",
                        title = "Longão de sábado",
                        durationMin = 50,
                        targets = TargetsDto(paceSlowSecPerKm = 370, distanceKm = 8.0, rpe = 5),
                        status = "PLANNED",
                        structure = StructureDto(warmupMin = 5, cooldownMin = 5, totalMin = 50),
                    ),
                ),
            ),
            prescription = PrescriptionDto(
                date = "2026-12-25",
                prescribedType = "EASY",
                title = "Corrida leve",
                prescribedDurationMin = 30,
                plannedSessionId = "plan-mon",
                targets = TargetsDto(paceSlowSecPerKm = 360, distanceKm = 5.0, rpe = 4),
                confidence = "HIGH",
            ),
        )
        backend.plannerResponses += """{"calls":[{"tool":"get_plan","arguments":{"weekStart":"2026-12-21"}}]}"""
        backend.speakerChunks = listOf("Seu sábado tem longão.")
        val engine = CoachLivreEngine(backend, gateway, nowMillis = { 0L })

        engine.answer(request("Como faço o treino de sábado na esteira?")).toList()

        val speakerPrompt = backend.sessions[1].streamPrompts.single()
        assertThat(speakerPrompt).contains("2026-12-26")
        assertThat(speakerPrompt).contains("Longão de sábado")
        assertThat(speakerPrompt).contains("pace lento 6:10/km")
        assertThat(speakerPrompt).contains("pace lento 6:00/km")
        assertThat(speakerPrompt).doesNotContain("s/km")
        assertThat(speakerPrompt).contains("prescrição 2026-12-25")
        assertThat(speakerPrompt).doesNotContain("\"sessions\":[")
        assertThat(speakerPrompt).contains("passado | id plan-mon")
        assertThat(speakerPrompt).contains("futuro | id plan-sat")
        assertThat(speakerPrompt).contains("a partir de hoje (2026-12-23): 2026-12-26 | LONG | Longão de sábado")
        Unit
    }

    @Test
    fun `plan digest reports no remaining session when every session is in the past`() = runBlocking {
        val backend = FakeBackend()
        val gateway = FakeGateway()
        gateway.planResult = PlanResultDto(
            plan = WeeklyPlanDto(
                weekStart = "2026-12-21",
                weeklyMinutes = 60,
                sessions = listOf(
                    PlannedSessionDto(
                        id = "plan-mon",
                        date = "2026-12-21",
                        type = "EASY",
                        title = "Corrida leve",
                        durationMin = 30,
                        status = "DONE",
                    ),
                ),
            ),
        )
        backend.plannerResponses += """{"calls":[{"tool":"get_plan","arguments":{"weekStart":"2026-12-21"}}]}"""
        backend.speakerChunks = listOf("Não há sessões restantes nesta semana.")
        val engine = CoachLivreEngine(backend, gateway, nowMillis = { 0L })

        engine.answer(request("Qual é o meu próximo treino?")).toList()

        val speakerPrompt = backend.sessions[1].streamPrompts.single()
        assertThat(speakerPrompt).contains("a partir de hoje (2026-12-23): nenhuma sessão restante nesta semana")
        Unit
    }

    @Test
    fun `plan-intent question forces a plan consult when the planner skips it`() = runBlocking {
        val backend = FakeBackend()
        val gateway = FakeGateway()
        gateway.planResult = PlanResultDto(
            plan = WeeklyPlanDto(
                weekStart = "2026-12-21",
                weeklyMinutes = 150,
                sessions = listOf(
                    PlannedSessionDto(
                        id = "plan-sat",
                        date = "2026-12-26",
                        type = "LONG",
                        title = "Longão de sábado",
                        durationMin = 50,
                        targets = TargetsDto(paceSlowSecPerKm = 370, distanceKm = 8.0, rpe = 5),
                        status = "PLANNED",
                        structure = StructureDto(warmupMin = 5, cooldownMin = 5, totalMin = 50),
                    ),
                ),
            ),
        )
        backend.plannerResponses += """{"calls":[]}"""
        backend.speakerChunks = listOf("O treino de sábado é o longão.")
        val engine = CoachLivreEngine(backend, gateway, nowMillis = { 0L })

        engine.answer(request("Como faço o treino de sábado na esteira?")).toList()

        assertThat(gateway.executed).contains("get_plan")
        val speakerPrompt = backend.sessions[1].streamPrompts.single()
        assertThat(speakerPrompt).contains("2026-12-26")
        assertThat(speakerPrompt).contains("Longão de sábado")
        Unit
    }

    @Test
    fun `non-plan question does not force a plan consult`() = runBlocking {
        val backend = FakeBackend()
        val gateway = FakeGateway()
        backend.plannerResponses += """{"calls":[]}"""
        backend.speakerChunks = listOf("Taper é a redução antes da prova.")
        val engine = CoachLivreEngine(backend, gateway, nowMillis = { 0L })

        engine.answer(request("O que é taper?")).toList()

        assertThat(gateway.executed).doesNotContain("get_plan")
        Unit
    }

    @Test
    fun `plan consult is not duplicated when the planner already asked`() = runBlocking {
        val backend = FakeBackend()
        val gateway = FakeGateway()
        backend.plannerResponses += """{"calls":[{"tool":"get_plan","arguments":{"weekStart":"2026-12-21"}}]}"""
        backend.speakerChunks = listOf("Olhei seu plano.")
        val engine = CoachLivreEngine(backend, gateway, nowMillis = { 0L })

        engine.answer(request("Como faço o treino de sábado na esteira?")).toList()

        assertThat(gateway.executed.count { it == "get_plan" }).isEqualTo(1)
        Unit
    }

    @Test
    fun `missing model becomes typed error without gateway calls`() = runBlocking {
        val backend = FakeBackend()
        backend.unavailable = true
        val gateway = FakeGateway()
        val engine = CoachLivreEngine(backend, gateway, nowMillis = { 0L })

        val events = engine.answer(request()).toList()

        assertThat(events).containsExactly(
            CoachLivreEvent.Preparing,
            CoachLivreEvent.Error(CoachLivreErrorKind.MODEL_UNAVAILABLE),
        )
        assertThat(gateway.executed).isEmpty()
        assertThat(backend.sessions).isEmpty()
        Unit
    }

    @Test
    fun `speaker inference failure becomes typed error without done`() = runBlocking {
        val backend = FakeBackend()
        backend.streamFailure = IllegalStateException("native boom")
        val gateway = FakeGateway()
        backend.plannerResponses += """{"calls":[]}"""
        val engine = CoachLivreEngine(backend, gateway, nowMillis = { 0L })

        val events = engine.answer(request()).toList()

        assertThat(events.last()).isEqualTo(CoachLivreEvent.Error(CoachLivreErrorKind.INFERENCE))
        assertThat(events.filterIsInstance<CoachLivreEvent.Done>()).isEmpty()
        Unit
    }

    @Test
    fun `oversized fixed context becomes overflow error without opening sessions`() = runBlocking {
        val backend = FakeBackend()
        val gateway = FakeGateway()
        val engine = CoachLivreEngine(backend, gateway, nowMillis = { 0L })

        val events = engine.answer(request(question = "x".repeat(20_000))).toList()

        assertThat(events).containsExactly(
            CoachLivreEvent.Preparing,
            CoachLivreEvent.Error(CoachLivreErrorKind.CONTEXT_OVERFLOW),
        )
        assertThat(backend.sessions).isEmpty()
        Unit
    }

    @Test
    fun `second concurrent answer is busy while the first runs`() = runBlocking {
        val backend = FakeBackend()
        backend.plannerGate = CompletableDeferred()
        backend.plannerEntered = CompletableDeferred()
        backend.plannerResponses += """{"calls":[]}"""
        backend.speakerChunks = listOf("Um.")
        val gateway = FakeGateway()
        val engine = CoachLivreEngine(backend, gateway, nowMillis = { 0L })

        val first = async { engine.answer(request()).toList() }
        backend.plannerEntered!!.await()
        val second = engine.answer(request()).toList()
        assertThat(second).containsExactly(CoachLivreEvent.Error(CoachLivreErrorKind.BUSY))
        backend.plannerGate!!.complete(Unit)
        val firstEvents = first.await()
        assertThat(firstEvents.filterIsInstance<CoachLivreEvent.Done>()).hasSize(1)
        Unit
    }

    private fun request(question: String = "Me ajude com uma dúvida.", messages: List<CoachChatMessage> = emptyList()) =
        CoachLivreTurnRequest(
            conversation = CoachChatConversation(id = "c1", timezone = "America/Sao_Paulo", messages = messages),
            snapshot = CoachContextSnapshot(
                date = "2026-12-23",
                timezone = "America/Sao_Paulo",
                athleteName = "Atleta Teste",
            ),
            question = question,
        )

    private class FakeSession(val config: CoachLivreSessionConfig, private val backend: FakeBackend) :
        CoachLivreSession {
        val completePrompts = mutableListOf<String>()
        val streamPrompts = mutableListOf<String>()
        var cancelled = false
        var closed = false

        override suspend fun complete(userPrompt: String): String {
            completePrompts += userPrompt
            backend.completeCalls += 1
            if (backend.completeCalls == backend.failCompleteOnCall) {
                throw CoachLivreInferenceException()
            }
            backend.plannerEntered?.complete(Unit)
            backend.plannerGate?.await()
            return backend.plannerResponses.removeFirstOrNull() ?: """{"calls":[]}"""
        }

        override fun stream(userPrompt: String): Flow<String> = flow {
            streamPrompts += userPrompt
            backend.streamFailure?.let { throw it }
            backend.speakerChunks.forEachIndexed { index, chunk ->
                if (index > 0 && backend.cancelSpeakerAfterFirst && cancelled) {
                    throw CancellationException("cancelled by fake")
                }
                emit(chunk)
                if (index == 0 && backend.cancelSpeakerAfterFirst) {
                    backend.onFirstSpeakerChunk?.invoke()
                }
                val gate = backend.speakerGate
                if (index == 0 && gate != null) {
                    backend.speakerEntered?.complete(Unit)
                    gate.await()
                }
            }
        }

        override fun cancel() {
            cancelled = true
        }

        override fun close() {
            closed = true
        }
    }

    private class FakeBackend : CoachLivreBackend {
        val sessions = mutableListOf<FakeSession>()
        val plannerResponses = mutableListOf<String>()
        var speakerChunks: List<String> = listOf("Resposta.")
        var unavailable = false
        var streamFailure: Throwable? = null
        var completeCalls = 0
        var plannerGate: CompletableDeferred<Unit>? = null
        var plannerEntered: CompletableDeferred<Unit>? = null
        var speakerGate: CompletableDeferred<Unit>? = null
        var speakerEntered: CompletableDeferred<Unit>? = null
        var cancelSpeakerAfterFirst = false
        var onFirstSpeakerChunk: (() -> Unit)? = null
        var failCompleteOnCall = -1

        override val modelId: String = "fake-model"
        override val backendName: String = "cpu"

        override suspend fun openSession(config: CoachLivreSessionConfig): CoachLivreSession {
            if (unavailable) throw CoachLivreModelUnavailableException()
            return FakeSession(config, this).also { sessions += it }
        }

        override suspend fun warmUp() = Unit

        override fun close() = Unit
    }

    @Test
    fun `speaker facts mark the most recent activity by date not by position`() = runBlocking {
        val backend = FakeBackend()
        val gateway = FakeGateway()
        gateway.activities = listOf(
            ActivitySummaryDto(
                id = "act-2",
                date = "2026-12-18",
                timezone = "America/Sao_Paulo",
                sport = "RUNNING",
                modality = "OUTDOOR",
                sourceKind = "FILE",
                durationSec = 1360,
                distanceM = 4000.0,
            ),
            ActivitySummaryDto(
                id = "act-1",
                date = "2026-12-20",
                timezone = "America/Sao_Paulo",
                sport = "RUNNING",
                modality = "TREADMILL",
                sourceKind = "FILE",
                durationSec = 1500,
                distanceM = 5000.0,
            ),
        )
        backend.plannerResponses += """{"calls":[{"tool":"search_activities","arguments":{"limit":5}}]}"""
        backend.speakerChunks = listOf("Última registrada.")
        val engine = CoachLivreEngine(backend, gateway, nowMillis = { 0L })

        engine.answer(request()).toList()

        val speakerPrompt = backend.sessions[1].streamPrompts.single()
        // Digest-only facts: labeled lines newest-first, no raw JSON list
        // competing for the model's selection.
        assertThat(speakerPrompt).contains("mais recente primeiro")
        assertThat(speakerPrompt).contains("act-1")
        assertThat(speakerPrompt).contains("2026-12-20")
        assertThat(speakerPrompt).doesNotContain("\"data\":[")
        Unit
    }

    @Test
    fun `health facts render check-in as labeled digest newest first`() = runBlocking {
        val backend = FakeBackend()
        val gateway = FakeGateway()
        gateway.healthItems = listOf(
            DailyHealthDto(date = "2026-12-22", sleepDurationMin = null),
            DailyHealthDto(
                date = "2026-12-23",
                sleepDurationMin = 420,
                restingHeartRate = 56.0,
                hrvRmssdMs = 68.0,
                spo2Avg = 98.0,
                checkIn = CheckInDto(
                    sleepQuality = 4,
                    fatigue = 2,
                    soreness = 1,
                    stress = 2,
                    hooperSum = 9,
                    illnessOrInjury = false,
                    heatLevel = "NONE",
                    painLevel0to10 = 3,
                    gaitAltered = false,
                    painWorseNextDay = null,
                ),
            ),
        )
        gateway.healthMeta = GatewayMeta(count = 2)
        backend.plannerResponses +=
            """{"calls":[{"tool":"get_health","arguments":{"from":"2026-12-22","to":"2026-12-23"}}]}"""
        backend.speakerChunks = listOf("Check-in de hoje.")
        val engine = CoachLivreEngine(backend, gateway, nowMillis = { 0L })

        engine.answer(request("Como está meu check-in?")).toList()

        val speakerPrompt = backend.sessions[1].streamPrompts.single()
        assertThat(speakerPrompt).contains("saúde diária do mais recente para o mais antigo")
        assertThat(speakerPrompt).contains(
            "2026-12-23 | sono 7h | FC repouso 56 bpm | HRV 68 ms | SpO2 98%",
        )
        assertThat(speakerPrompt).contains(
            "check-in: Sono 4/5, Fadiga 2/5, Dor muscular 1/5, Estresse 2/5, Recuperação 9/20",
        )
        assertThat(speakerPrompt).contains("doença/lesão não, calor não, dor em um ponto 3/10")
        assertThat(speakerPrompt).contains("passada alterada não, piorou no dia seguinte não respondi")
        assertThat(speakerPrompt).contains(
            "2026-12-22 | sono — | FC repouso — | HRV — | SpO2 — | check-in não registrado",
        )
        assertThat(speakerPrompt.indexOf("- 2026-12-23")).isLessThan(speakerPrompt.indexOf("- 2026-12-22"))
        assertThat(speakerPrompt).doesNotContain("\"checkIn\":")
        Unit
    }

    @Test
    fun `check-in question forces a health consult for today when the planner skips it`() = runBlocking {
        val backend = FakeBackend()
        val gateway = FakeGateway()
        gateway.healthItems = listOf(
            DailyHealthDto(
                date = "2026-12-23",
                sleepDurationMin = 420,
                checkIn = CheckInDto(
                    sleepQuality = 4,
                    fatigue = 2,
                    soreness = 1,
                    stress = 2,
                    hooperSum = 9,
                ),
            ),
        )
        gateway.healthMeta = GatewayMeta(count = 1)
        backend.plannerResponses += """{"calls":[]}"""
        backend.speakerChunks = listOf("Seu check-in está nos fatos.")
        val engine = CoachLivreEngine(backend, gateway, nowMillis = { 0L })

        val events = engine.answer(request("Já fiz meu check-in de hoje, como estou me sentindo?")).toList()

        assertThat(gateway.executed).containsExactly("get_health")
        assertThat(gateway.lastHealthQuery?.from).isEqualTo("2026-12-23")
        assertThat(gateway.lastHealthQuery?.to).isEqualTo("2026-12-23")
        val speakerPrompt = backend.sessions[1].streamPrompts.single()
        assertThat(speakerPrompt).contains("check-in: Sono 4/5", "Recuperação 9/20")
        val done = events.filterIsInstance<CoachLivreEvent.Done>().single()
        assertThat(done.trace.map { it.tool }).containsExactly("get_health")
        Unit
    }

    @Test
    fun `health digest formats sleep in hours and minutes instead of total minutes`() = runBlocking {
        val backend = FakeBackend()
        val gateway = FakeGateway()
        gateway.healthItems = listOf(
            DailyHealthDto(date = "2026-12-23", sleepDurationMin = 407),
            DailyHealthDto(date = "2026-12-22", sleepDurationMin = 420),
            DailyHealthDto(date = "2026-12-21", sleepDurationMin = 45),
        )
        gateway.healthMeta = GatewayMeta(count = 3)
        backend.plannerResponses +=
            """{"calls":[{"tool":"get_health","arguments":{"from":"2026-12-21","to":"2026-12-23"}}]}"""
        backend.speakerChunks = listOf("Você dormiu 6h47.")
        val engine = CoachLivreEngine(backend, gateway, nowMillis = { 0L })

        engine.answer(request("Como dormi?")).toList()

        val speakerPrompt = backend.sessions[1].streamPrompts.single()
        assertThat(speakerPrompt).contains("2026-12-23 | sono 6h47 |")
        assertThat(speakerPrompt).contains("2026-12-22 | sono 7h |")
        assertThat(speakerPrompt).contains("2026-12-21 | sono 45 min |")
        assertThat(speakerPrompt).doesNotContain("407 min", "420 min")
        Unit
    }

    @Test
    fun `health question without a day forces the recent week window`() = runBlocking {
        val backend = FakeBackend()
        val gateway = FakeGateway()
        gateway.healthItems = listOf(DailyHealthDto(date = "2026-12-23", sleepDurationMin = 420))
        gateway.healthMeta = GatewayMeta(count = 1)
        backend.plannerResponses += """{"calls":[]}"""
        backend.speakerChunks = listOf("Você dormiu 420 minutos.")
        val engine = CoachLivreEngine(backend, gateway, nowMillis = { 0L })

        engine.answer(request("Como está meu sono?")).toList()

        assertThat(gateway.executed).containsExactly("get_health")
        assertThat(gateway.lastHealthQuery?.from).isEqualTo("2026-12-17")
        assertThat(gateway.lastHealthQuery?.to).isEqualTo("2026-12-23")
        assertThat(gateway.lastHealthQuery?.limit).isEqualTo(7)
        Unit
    }

    @Test
    fun `quoted health date widens the planner window and page`() = runBlocking {
        val backend = FakeBackend()
        val gateway = FakeGateway()
        gateway.healthItems = listOf(DailyHealthDto(date = "2026-12-15", sleepDurationMin = 400))
        gateway.healthMeta = GatewayMeta(count = 1)
        backend.plannerResponses +=
            """{"calls":[{"tool":"get_health","arguments":{"from":"2026-12-23","to":"2026-12-23"}}]}"""
        backend.speakerChunks = listOf("No dia 15 você dormiu 400 minutos.")
        val engine = CoachLivreEngine(backend, gateway, nowMillis = { 0L })

        engine.answer(request("Quanto dormi no dia 15/12?")).toList()

        assertThat(gateway.lastHealthQuery?.from).isEqualTo("2026-12-15")
        assertThat(gateway.lastHealthQuery?.to).isEqualTo("2026-12-23")
        assertThat(gateway.lastHealthQuery?.limit).isEqualTo(9)
        Unit
    }

    @Test
    fun `non-health question does not force a health consult`() = runBlocking {
        val backend = FakeBackend()
        val gateway = FakeGateway()
        backend.plannerResponses += """{"calls":[]}"""
        backend.speakerChunks = listOf("Taper é a redução antes da prova.")
        val engine = CoachLivreEngine(backend, gateway, nowMillis = { 0L })

        engine.answer(request("O que é taper?")).toList()

        assertThat(gateway.executed).doesNotContain("get_health")
        Unit
    }

    @Test
    fun `health consult is not duplicated when the planner already asked`() = runBlocking {
        val backend = FakeBackend()
        val gateway = FakeGateway()
        gateway.healthItems = listOf(DailyHealthDto(date = "2026-12-23", sleepDurationMin = 420))
        gateway.healthMeta = GatewayMeta(count = 1)
        backend.plannerResponses +=
            """{"calls":[{"tool":"get_health","arguments":{"from":"2026-12-23","to":"2026-12-23"}}]}"""
        backend.speakerChunks = listOf("Olhei seu check-in.")
        val engine = CoachLivreEngine(backend, gateway, nowMillis = { 0L })

        engine.answer(request("Já fiz meu check-in de hoje.")).toList()

        assertThat(gateway.executed.count { it == "get_health" }).isEqualTo(1)
        Unit
    }

    private class FakeGateway : CoachDataGateway {
        val executed = mutableListOf<String>()
        var activities: List<ActivitySummaryDto> = emptyList()
        var lastSearchQuery: SearchActivitiesQuery? = null
        var lastHistoryQuery: TrainingHistoryQuery? = null
        var lastHealthQuery: HealthQuery? = null
        var searchQueue: MutableList<List<ActivitySummaryDto>> = mutableListOf()
        var healthItems: List<DailyHealthDto> = emptyList()
        var healthMeta = GatewayMeta(count = 0)
        var chatItems: List<ChatTurnDto> = emptyList()
        var chatQueue: MutableList<List<ChatTurnDto>> = mutableListOf()
        var onExecute: (() -> Unit)? = null

        private fun <T> result(tool: String, data: T, meta: GatewayMeta): GatewayResult<T> {
            executed += tool
            onExecute?.invoke()
            return GatewayResult(data, meta)
        }

        override suspend fun getProfile(query: ProfileQuery): GatewayResult<ProfileDto?> = result(
            "get_profile",
            ProfileDto(
                birthDate = "1990-01-01",
                sex = "MALE",
                experience = "INTERMEDIATE",
                timezone = "America/Sao_Paulo",
                name = "Atleta Teste",
            ),
            GatewayMeta(count = 1),
        )

        override suspend fun getHealth(query: HealthQuery): GatewayResult<List<DailyHealthDto>> {
            lastHealthQuery = query
            return result("get_health", healthItems, healthMeta)
        }

        override suspend fun getTrainingState(query: TrainingStateQuery): GatewayResult<TrainingStateDto?> =
            result("get_training_state", null, GatewayMeta(count = 0, available = false))

        var planResult: PlanResultDto = PlanResultDto()

        override suspend fun getPlan(query: PlanQuery): GatewayResult<PlanResultDto> {
            val empty = planResult.plan == null && planResult.prescription == null
            return result("get_plan", planResult, GatewayMeta(count = if (empty) 0 else 1))
        }

        override suspend fun getTrainingHistory(query: TrainingHistoryQuery): GatewayResult<TrainingHistoryDto> {
            lastHistoryQuery = query
            return result("get_training_history", TrainingHistoryDto(), GatewayMeta(count = 0))
        }

        override suspend fun getRaces(query: RacesQuery): GatewayResult<List<RaceDto>> =
            result("get_races", emptyList(), GatewayMeta(count = 0))

        override suspend fun getProgress(query: ProgressQuery): GatewayResult<ProgressDto> =
            result("get_progress", ProgressDto(), GatewayMeta(count = 0))

        override suspend fun getWeather(query: WeatherQuery): GatewayResult<List<WeatherDto>> =
            result("get_weather", emptyList(), GatewayMeta(count = 0))

        override suspend fun getKnowledge(query: KnowledgeQuery): GatewayResult<KnowledgeDto> =
            result("get_knowledge", KnowledgeDto(topic = query.topic), GatewayMeta(count = 0))

        override suspend fun calculate(query: CalculateQuery): GatewayResult<CalculateDto> =
            result("calculate", CalculateDto(kind = query.kind.name), GatewayMeta(count = 1))

        override suspend fun searchActivities(query: SearchActivitiesQuery): GatewayResult<List<ActivitySummaryDto>> {
            lastSearchQuery = query
            val items = if (searchQueue.isNotEmpty()) searchQueue.removeAt(0) else activities
            return result("search_activities", items, GatewayMeta(count = items.size))
        }

        override suspend fun getActivity(query: ActivityQuery): GatewayResult<ActivityDetailDto?> =
            result("get_activity", null, GatewayMeta(count = 0, available = false))

        override suspend fun getActivitySeries(
            query: ActivitySeriesQuery,
        ): GatewayResult<List<ActivitySeriesBucketDto>?> =
            result("get_activity_series", emptyList(), GatewayMeta(count = 0))

        override suspend fun getChatHistory(query: ChatHistoryQuery): GatewayResult<List<ChatTurnDto>> {
            val items = if (chatQueue.isNotEmpty()) chatQueue.removeAt(0) else chatItems
            return result("get_chat_history", items, GatewayMeta(count = items.size))
        }

        override suspend fun getAppState(query: AppStateQuery): GatewayResult<AppStateDto> =
            result("get_app_state", AppStateDto(date = "2026-12-23", timezone = "UTC"), GatewayMeta(count = 1))
    }
}
