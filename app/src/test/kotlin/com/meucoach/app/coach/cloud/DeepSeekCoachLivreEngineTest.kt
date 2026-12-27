package com.meucoach.app.coach.cloud

import com.meucoach.app.coach.litert.CoachLivreErrorKind
import com.meucoach.app.coach.litert.CoachLivreEvent
import com.meucoach.app.coach.litert.CoachLivreTurnRequest
import com.meucoach.core.coach.contract.CoachLivreCloudErrorCode
import com.meucoach.core.coach.contract.CoachLivreCloudEvent
import com.meucoach.core.coach.contract.CoachLivreCloudFinishReason
import com.meucoach.core.coach.contract.CoachLivreCloudToolCall
import com.meucoach.core.coach.contract.CoachLivreCloudUsage
import com.meucoach.core.coach.contract.CoachLivrePrompts
import com.meucoach.core.domain.coach.CoachProvenance
import com.meucoach.core.domain.coach.chat.CloudContextBudget
import com.meucoach.core.domain.coach.chat.CloudContextPlanner
import com.meucoach.core.domain.coach.chat.CloudMessage
import com.meucoach.core.domain.coach.chat.CloudPassback
import com.meucoach.core.domain.coach.chat.CoachChatConversation
import com.meucoach.core.domain.coach.chat.CoachChatMessage
import com.meucoach.core.domain.coach.chat.CoachChatRole
import com.meucoach.core.domain.coach.chat.CoachContextSnapshot
import com.meucoach.core.domain.coach.chat.CoachGroundingGuard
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
import com.meucoach.core.domain.coach.gateway.CoachDataGateway
import com.meucoach.core.domain.coach.gateway.DailyHealthDto
import com.meucoach.core.domain.coach.gateway.GatewayMeta
import com.meucoach.core.domain.coach.gateway.GatewayResult
import com.meucoach.core.domain.coach.gateway.HealthQuery
import com.meucoach.core.domain.coach.gateway.KnowledgeDto
import com.meucoach.core.domain.coach.gateway.KnowledgeQuery
import com.meucoach.core.domain.coach.gateway.PlanQuery
import com.meucoach.core.domain.coach.gateway.PlanResultDto
import com.meucoach.core.domain.coach.gateway.ProfileDto
import com.meucoach.core.domain.coach.gateway.ProfileQuery
import com.meucoach.core.domain.coach.gateway.ProgressDto
import com.meucoach.core.domain.coach.gateway.ProgressQuery
import com.meucoach.core.domain.coach.gateway.RaceDto
import com.meucoach.core.domain.coach.gateway.RacesQuery
import com.meucoach.core.domain.coach.gateway.SearchActivitiesQuery
import com.meucoach.core.domain.coach.gateway.TrainingHistoryDto
import com.meucoach.core.domain.coach.gateway.TrainingHistoryQuery
import com.meucoach.core.domain.coach.gateway.TrainingStateDto
import com.meucoach.core.domain.coach.gateway.TrainingStateQuery
import com.meucoach.core.domain.coach.gateway.WeatherDto
import com.meucoach.core.domain.coach.gateway.WeatherQuery
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.assertj.core.api.Assertions.assertThat
import org.json.JSONObject
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLog
import java.net.InetSocketAddress
import java.time.Instant
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicInteger

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class DeepSeekCoachLivreEngineTest {

    @Test
    fun `answer without tool emits buffered deterministic final deltas and proxy provenance`() = runBlocking {
        val client = FakeClient()
        client.enqueue(
            completed(
                text = "Resposta final completa.",
                model = "deepseek-flash-retornado",
            ),
        )
        val gateway = FakeGateway()
        val engine = DeepSeekCoachLivreEngine(client, gateway, nowMillis = { 0L })

        val events = engine.answer(request()).toList()

        assertThat(engine.modelId).isEqualTo("deepseek-flash")
        assertThat(events).containsExactly(
            CoachLivreEvent.Preparing,
            CoachLivreEvent.Planning(1),
            CoachLivreEvent.Generating,
            CoachLivreEvent.TextDelta("Resposta "),
            CoachLivreEvent.TextDelta("final "),
            CoachLivreEvent.TextDelta("completa."),
            CoachLivreEvent.Done(
                text = "Resposta final completa.",
                trace = emptyList(),
                factsTruncated = false,
                provenance = CoachProvenance(
                    CoachProvenance.TRANSPORT_PROXY,
                    "deepseek-flash-retornado",
                ),
            ),
        )
        assertThat(gateway.executed).isEmpty()
        val expectedPlan = CloudContextPlanner.plan(
            request().conversation,
            request().snapshot,
            request().question,
        )
        assertThat(client.sent.single()).isEqualTo(expectedPlan.messages)
        assertThat(client.sent.single().first()).isInstanceOf(CloudMessage.System::class.java)
        assertThat((client.sent.single().first() as CloudMessage.System).content)
            .isEqualTo(CoachLivrePrompts.CLOUD_SYSTEM)
        assertThat(client.sent.single().joinToString("\n") { messageText(it) })
            .doesNotContain("Atleta Teste")
        assertThat(client.remainingMs.single()).isEqualTo(CoachToolLoopPolicy.TOTAL_DEADLINE_MS)
        Unit
    }

    @Test
    fun `one tool call executes gateway and passes assistant verbatim with paired tool response`() = runBlocking {
        val call = call("c_1", "get_profile", "{}")
        val client = FakeClient()
        client.enqueue(
            completed(text = "", calls = listOf(call), finish = CoachLivreCloudFinishReason.TOOL_CALLS),
            completed(text = "Você é o atleta.", model = "deepseek-flash"),
        )
        val gateway = FakeGateway()
        val engine = DeepSeekCoachLivreEngine(client, gateway, nowMillis = { 0L })

        val events = engine.answer(request()).toList()

        assertThat(gateway.executed).containsExactly("get_profile")
        assertThat(events.filterIsInstance<CoachLivreEvent.ToolStarted>().map { it.tool })
            .containsExactly("get_profile")
        assertThat(events.filterIsInstance<CoachLivreEvent.ToolFinished>().single())
            .isEqualTo(CoachLivreEvent.ToolFinished("get_profile", count = 1, truncated = false))
        val done = events.filterIsInstance<CoachLivreEvent.Done>().single()
        assertThat(done.trace.map { it.tool }).containsExactly("get_profile")
        assertThat(done.trace.single().count).isEqualTo(1)
        assertThat(done.provenance).isEqualTo(CoachProvenance(CoachProvenance.TRANSPORT_PROXY, "deepseek-flash"))
        assertThat(client.sent).hasSize(2)
        val second = client.sent[1]
        assertThat(CloudPassback.validate(second)).isEmpty()
        val assistant = second.filterIsInstance<CloudMessage.Assistant>().single()
        assertThat(assistant.content).isNull()
        assertThat(assistant.toolCalls).containsExactly(call)
        val tool = second.filterIsInstance<CloudMessage.Tool>().single()
        assertThat(tool.toolCallId).isEqualTo("c_1")
        assertThat(tool.content).contains("\"tool\":\"get_profile\"", "\"count\":1")
        Unit
    }

    @Test
    fun `tool round text is never emitted and final text is emitted once after final response`() = runBlocking {
        val client = FakeClient()
        client.enqueue(
            completed(
                text = "Vou consultar seus dados.",
                calls = listOf(call("c_1", "get_profile")),
                finish = CoachLivreCloudFinishReason.TOOL_CALLS,
            ),
            completed(text = "Resposta final."),
        )
        val engine = DeepSeekCoachLivreEngine(client, FakeGateway(), nowMillis = { 0L })

        val events = engine.answer(request()).toList()

        assertThat(events.filterIsInstance<CoachLivreEvent.TextDelta>().map { it.text })
            .containsExactly("Resposta ", "final.")
        val generatingIndex = events.indexOf(CoachLivreEvent.Generating)
        val textIndex = events.indexOf(CoachLivreEvent.TextDelta("Resposta "))
        val doneIndex = events.indexOfFirst { it is CoachLivreEvent.Done }
        assertThat(generatingIndex).isGreaterThan(-1)
        assertThat(textIndex).isGreaterThan(generatingIndex)
        assertThat(doneIndex).isGreaterThan(textIndex)
        assertThat(events.take(generatingIndex).any { it is CoachLivreEvent.TextDelta }).isFalse()
        val assistant = client.sent[1].filterIsInstance<CloudMessage.Assistant>().single()
        assertThat(assistant.content).isEqualTo("Vou consultar seus dados.")
        Unit
    }

    @Test
    fun `chained tools run in order and each round passes exact messages back`() = runBlocking {
        val client = FakeClient()
        client.enqueue(
            completed(
                text = "",
                calls = listOf(call("c_1", "get_profile")),
                finish = CoachLivreCloudFinishReason.TOOL_CALLS,
            ),
            completed(
                text = "",
                calls = listOf(call("c_2", "get_health", """{"from":"2026-12-23","to":"2026-12-23"}""")),
                finish = CoachLivreCloudFinishReason.TOOL_CALLS,
            ),
            completed(text = "Você dormiu 7h."),
        )
        val gateway = FakeGateway().apply {
            healthItems = listOf(DailyHealthDto(date = "2026-12-23", sleepDurationMin = 420))
            healthMeta = GatewayMeta(count = 1)
        }
        val engine = DeepSeekCoachLivreEngine(client, gateway, nowMillis = { 0L })

        val events = engine.answer(request()).toList()

        assertThat(gateway.executed).containsExactly("get_profile", "get_health")
        assertThat(client.sent).hasSize(3)
        assertThat(CloudPassback.validate(client.sent[2])).isEmpty()
        val done = events.filterIsInstance<CoachLivreEvent.Done>().single()
        assertThat(done.trace.map { it.tool }).containsExactly("get_profile", "get_health")
        assertThat(client.sent[2].filterIsInstance<CloudMessage.Tool>().map { it.content }.joinToString("\n"))
            .contains("2026-12-23 | sono 7h")
        Unit
    }

    @Test
    fun `parallel tool calls execute sequentially in order and all receive responses`() = runBlocking {
        val rawArgs = """ { "limit" : 2 } """
        val calls = listOf(
            call("call_a", "get_profile", "{}"),
            call("call_b", "search_activities", rawArgs),
        )
        val client = FakeClient()
        client.enqueue(
            completed(text = "", calls = calls, finish = CoachLivreCloudFinishReason.TOOL_CALLS),
            completed(text = "Pronto."),
        )
        val gateway = FakeGateway()
        val engine = DeepSeekCoachLivreEngine(client, gateway, nowMillis = { 0L })

        engine.answer(request()).toList()

        assertThat(gateway.executed).containsExactly("get_profile", "search_activities")
        val second = client.sent[1]
        assertThat(CloudPassback.validate(second)).isEmpty()
        val assistant = second.filterIsInstance<CloudMessage.Assistant>().single()
        assertThat(assistant.toolCalls).isEqualTo(calls)
        assertThat(assistant.toolCalls.last().argumentsJson).isEqualTo(rawArgs)
        val tools = second.filterIsInstance<CloudMessage.Tool>()
        assertThat(tools.map { it.toolCallId }).containsExactly("call_a", "call_b")
        Unit
    }

    @Test
    fun `invalid tool calls never execute and return field named errors counted in limit`() = runBlocking {
        val client = FakeClient()
        client.enqueue(
            completed(
                text = "",
                calls = listOf(
                    call("c_1", "get_plan", "{}"),
                    call("c_2", "apagar_tudo", "{}"),
                    call("c_3", "get_health", """{"from":"2026-12-01","campoSecreto":"VALOR-SECRETO"}"""),
                    call("c_4", "get_health", "{nao json"),
                ),
                finish = CoachLivreCloudFinishReason.TOOL_CALLS,
            ),
            completed(text = "Sem dados."),
        )
        val gateway = FakeGateway()
        val engine = DeepSeekCoachLivreEngine(client, gateway, nowMillis = { 0L })

        val events = engine.answer(request()).toList()

        assertThat(gateway.executed).isEmpty()
        val second = client.sent[1]
        assertThat(CloudPassback.validate(second)).isEmpty()
        val tools = second.filterIsInstance<CloudMessage.Tool>()
        assertThat(tools.map { it.toolCallId }).containsExactly("c_1", "c_2", "c_3", "c_4")
        assertThat(tools[0].content).contains("get_plan", "weekStart")
        assertThat(tools[1].content).contains("apagar_tudo")
        assertThat(tools[2].content).contains("get_health", "campoSecreto")
        assertThat(tools[3].content).contains("get_health", "arguments")
        assertThat(tools.joinToString("\n") { it.content })
            .doesNotContain("VALOR-SECRETO", "2026-12-01")
        val done = events.filterIsInstance<CoachLivreEvent.Done>().single()
        assertThat(done.trace).isEmpty()
        assertThat(events.filterIsInstance<CoachLivreEvent.ToolStarted>()).isEmpty()
        Unit
    }

    @Test
    fun `valid correction in the next round executes after an invalid attempt`() = runBlocking {
        val client = FakeClient()
        client.enqueue(
            completed(
                text = "",
                calls = listOf(call("c_1", "get_plan", "{}")),
                finish = CoachLivreCloudFinishReason.TOOL_CALLS,
            ),
            completed(
                text = "",
                calls = listOf(call("c_2", "get_plan", """{"weekStart":"2026-12-21"}""")),
                finish = CoachLivreCloudFinishReason.TOOL_CALLS,
            ),
            completed(text = "Plano consultado."),
        )
        val gateway = FakeGateway()
        val engine = DeepSeekCoachLivreEngine(client, gateway, nowMillis = { 0L })

        val events = engine.answer(request()).toList()

        assertThat(gateway.executed).containsExactly("get_plan")
        assertThat(events.filterIsInstance<CoachLivreEvent.Done>().single().trace.map { it.tool })
            .containsExactly("get_plan")
        assertThat(client.sent).hasSize(3)
        assertThat(CloudPassback.validate(client.sent[2])).isEmpty()
        assertThat(client.sent[1].filterIsInstance<CloudMessage.Tool>().single().content)
            .contains("weekStart")
        Unit
    }

    @Test
    fun `tool calls beyond call cap are answered with structured limit error and not executed`() = runBlocking {
        val calls = (1..(CoachToolLoopPolicy.MAX_CALLS + 2)).map { index ->
            call("c_$index", "get_profile", "{}")
        }
        val client = FakeClient()
        client.enqueue(
            completed(text = "", calls = calls, finish = CoachLivreCloudFinishReason.TOOL_CALLS),
            completed(text = "Resumo."),
        )
        val gateway = FakeGateway()
        val engine = DeepSeekCoachLivreEngine(client, gateway, nowMillis = { 0L })

        val events = engine.answer(request()).toList()

        assertThat(gateway.executed).hasSize(CoachToolLoopPolicy.MAX_CALLS)
        val second = client.sent[1]
        assertThat(CloudPassback.validate(second)).isEmpty()
        val tools = second.filterIsInstance<CloudMessage.Tool>()
        assertThat(tools).hasSize(CoachToolLoopPolicy.MAX_CALLS + 2)
        assertThat(tools.take(CoachToolLoopPolicy.MAX_CALLS).map { it.toolCallId })
            .containsExactlyElementsOf(calls.take(CoachToolLoopPolicy.MAX_CALLS).map { it.id })
        assertThat(tools.drop(CoachToolLoopPolicy.MAX_CALLS).map { it.content })
            .allSatisfy { content -> assertThat(content).contains("limite", "get_profile") }
        assertThat(events.filterIsInstance<CoachLivreEvent.Done>().single().trace)
            .hasSize(CoachToolLoopPolicy.MAX_CALLS)
        Unit
    }

    @Test
    fun `max tool rounds still allows one final answer request`() = runBlocking {
        val client = FakeClient()
        repeat(CoachToolLoopPolicy.MAX_ROUNDS) { index ->
            client.enqueue(
                completed(
                    text = "",
                    calls = listOf(call("c_$index", "get_profile", "{}")),
                    finish = CoachLivreCloudFinishReason.TOOL_CALLS,
                ),
            )
        }
        client.enqueue(completed(text = "Resposta após os limites."))
        val gateway = FakeGateway()
        val engine = DeepSeekCoachLivreEngine(client, gateway, nowMillis = { 0L })

        val events = engine.answer(request()).toList()

        assertThat(gateway.executed).hasSize(CoachToolLoopPolicy.MAX_ROUNDS)
        assertThat(client.sent).hasSize(CoachToolLoopPolicy.MAX_ROUNDS + 1)
        val done = events.filterIsInstance<CoachLivreEvent.Done>().single()
        assertThat(done.text).isEqualTo("Resposta após os limites.")
        assertThat(done.trace).hasSize(CoachToolLoopPolicy.MAX_ROUNDS)
        assertThat(CloudPassback.validate(client.sent.last())).isEmpty()
        Unit
    }

    @Test
    fun `model requesting tools after round cap fails typed without done`() = runBlocking {
        val client = FakeClient()
        repeat(CoachToolLoopPolicy.MAX_ROUNDS + 2) { index ->
            client.enqueue(
                completed(
                    text = "",
                    calls = listOf(call("c_$index", "get_profile", "{}")),
                    finish = CoachLivreCloudFinishReason.TOOL_CALLS,
                ),
            )
        }
        val gateway = FakeGateway()
        val engine = DeepSeekCoachLivreEngine(client, gateway, nowMillis = { 0L })

        val events = engine.answer(request()).toList()

        assertThat(events.last()).isEqualTo(CoachLivreEvent.Error(CoachLivreErrorKind.INFERENCE))
        assertThat(events.filterIsInstance<CoachLivreEvent.Done>()).isEmpty()
        assertThat(events.filterIsInstance<CoachLivreEvent.TextDelta>()).isEmpty()
        assertThat(gateway.executed).hasSize(CoachToolLoopPolicy.MAX_ROUNDS)
        assertThat(client.sent).hasSize(CoachToolLoopPolicy.MAX_ROUNDS + 1)
        Unit
    }

    @Test
    fun `deadline includes http time and shared remaining decreases across rounds`() = runBlocking {
        var now = 0L
        val client = FakeClient()
        client.onSend = { _, _, _ ->
            if (client.sent.size == 1) {
                now = 25_000L
                completed(
                    text = "",
                    calls = listOf(call("c_1", "get_profile", "{}")),
                    finish = CoachLivreCloudFinishReason.TOOL_CALLS,
                )
            } else {
                now = CoachToolLoopPolicy.TOTAL_DEADLINE_MS + 1
                completed(text = "Não deveria responder.")
            }
        }
        val engine = DeepSeekCoachLivreEngine(client, FakeGateway(), nowMillis = { now })
        val events = engine.answer(request()).toList()

        assertThat(events.last()).isEqualTo(CoachLivreEvent.Error(CoachLivreErrorKind.TIMEOUT))
        assertThat(events.filterIsInstance<CoachLivreEvent.Done>()).isEmpty()
        assertThat(client.remainingMs[0]).isEqualTo(CoachToolLoopPolicy.TOTAL_DEADLINE_MS)
        assertThat(client.remainingMs[1]).isEqualTo(CoachToolLoopPolicy.TOTAL_DEADLINE_MS - 25_000L)
        Unit
    }

    @Test
    fun `timeout during a round becomes typed timeout without done`() = runBlocking {
        var now = 0L
        val client = FakeClient()
        client.onSend = { _, _, _ ->
            now = CoachToolLoopPolicy.TOTAL_DEADLINE_MS + 5
            completed(text = "Tarde demais.")
        }
        val engine = DeepSeekCoachLivreEngine(client, FakeGateway(), nowMillis = { now })

        val events = engine.answer(request()).toList()

        assertThat(events.last()).isEqualTo(CoachLivreEvent.Error(CoachLivreErrorKind.TIMEOUT))
        assertThat(events.filterIsInstance<CoachLivreEvent.Done>()).isEmpty()
        assertThat(events.filterIsInstance<CoachLivreEvent.TextDelta>()).isEmpty()
        Unit
    }

    @Test
    fun `cancel during request emits cancelled without done and cancels the client`() = runBlocking {
        val gate = CompletableDeferred<Unit>()
        val entered = CompletableDeferred<Unit>()
        val client = FakeClient().apply {
            this.gate = gate
            this.entered = entered
            onCancel = { gate.complete(Unit) }
            enqueue(completed(text = "Não deve virar Done."))
        }
        val engine = DeepSeekCoachLivreEngine(client, FakeGateway(), nowMillis = { 0L })

        val job = async { engine.answer(request()).toList() }
        withTimeout(1_000) { entered.await() }
        engine.cancel()
        val events = withTimeout(1_000) { job.await() }

        assertThat(events.last()).isEqualTo(CoachLivreEvent.Cancelled)
        assertThat(events.filterIsInstance<CoachLivreEvent.Done>()).isEmpty()
        assertThat(events.filterIsInstance<CoachLivreEvent.TextDelta>()).isEmpty()
        assertThat(client.cancelCalls).isEqualTo(1)
        Unit
    }

    @Test
    fun `cancel during tool execution stops before next round without done`() = runBlocking {
        val client = FakeClient()
        client.enqueue(
            completed(
                text = "",
                calls = listOf(call("c_1", "get_profile", "{}")),
                finish = CoachLivreCloudFinishReason.TOOL_CALLS,
            ),
            completed(text = "Não deveria chamar."),
        )
        lateinit var engine: DeepSeekCoachLivreEngine
        val gateway = FakeGateway().apply {
            onExecute = { engine.cancel() }
        }
        engine = DeepSeekCoachLivreEngine(client, gateway, nowMillis = { 0L })

        val events = engine.answer(request()).toList()

        assertThat(events.last()).isEqualTo(CoachLivreEvent.Cancelled)
        assertThat(events.filterIsInstance<CoachLivreEvent.Done>()).isEmpty()
        assertThat(client.sent).hasSize(1)
        assertThat(client.cancelCalls).isEqualTo(1)
        Unit
    }

    @Test
    fun `truncated page and fact cap set factsTruncated and signal the cut in tool content`() = runBlocking {
        val client = FakeClient()
        client.enqueue(
            completed(
                text = "",
                calls = listOf(call("c_1", "get_health", """{"from":"2026-12-23","to":"2026-12-23"}""")),
                finish = CoachLivreCloudFinishReason.TOOL_CALLS,
            ),
            completed(
                text = "",
                calls = listOf(call("c_2", "get_chat_history", "{}")),
                finish = CoachLivreCloudFinishReason.TOOL_CALLS,
            ),
            completed(text = "Resumo."),
        )
        val gateway = FakeGateway().apply {
            healthItems = listOf(DailyHealthDto(date = "2026-12-23", sleepDurationMin = 420))
            healthMeta = GatewayMeta(count = 1, truncated = true)
            chatItems = listOf(
                ChatTurnDto(
                    id = "turn-1",
                    role = "YOU",
                    body = "conteudo " + "x".repeat(8_000),
                    createdAt = "x",
                    timezone = "UTC",
                ),
            )
        }
        val engine = DeepSeekCoachLivreEngine(client, gateway, nowMillis = { 0L })

        val events = engine.answer(request()).toList()

        val done = events.filterIsInstance<CoachLivreEvent.Done>().single()
        assertThat(done.factsTruncated).isTrue()
        assertThat(events.filterIsInstance<CoachLivreEvent.ToolFinished>().first().truncated).isTrue()
        val tools = client.sent[2].filterIsInstance<CloudMessage.Tool>()
        assertThat(tools.first().content).contains("truncado")
        assertThat(tools.last().content).contains("truncado")
        assertThat(tools.last().content.length).isLessThan(5_000)
        Unit
    }

    @Test
    fun `trace keeps only tool count and bucket without raw values`() = runBlocking {
        val client = FakeClient()
        client.enqueue(
            completed(
                text = "",
                calls = listOf(
                    call(
                        "c_1",
                        "get_chat_history",
                        """{"from":"2026-12-01","searchText":"termo-secreto"}""",
                    ),
                ),
                finish = CoachLivreCloudFinishReason.TOOL_CALLS,
            ),
            completed(text = "Achei."),
        )
        val gateway = FakeGateway().apply {
            chatItems = listOf(
                ChatTurnDto(id = "act-secreto", role = "YOU", body = "oi", createdAt = "x", timezone = "UTC"),
            )
        }
        val engine = DeepSeekCoachLivreEngine(client, gateway, nowMillis = { 0L })

        val events = engine.answer(request("Busque termo-secreto")).toList()

        val done = events.filterIsInstance<CoachLivreEvent.Done>().single()
        assertThat(done.trace.single().tool).isEqualTo("get_chat_history")
        assertThat(done.trace.single().count).isEqualTo(1)
        assertThat(done.trace.single().periodBucket).isEqualTo("2026-12")
        val traceJson = CoachTracePolicy.toJson(done.trace)
        assertThat(traceJson).doesNotContain("termo-secreto", "act-secreto")
        Unit
    }

    @Test
    fun `abnormal finish reasons become typed errors without done`() = runBlocking {
        val abnormal = listOf(
            CoachLivreCloudFinishReason.LENGTH,
            CoachLivreCloudFinishReason.CONTENT_FILTER,
            CoachLivreCloudFinishReason.INSUFFICIENT_SYSTEM_RESOURCE,
            CoachLivreCloudFinishReason.ABORTED,
        )
        abnormal.forEach { reason ->
            val client = FakeClient()
            client.enqueue(completed(text = "cortado", finish = reason))
            val engine = DeepSeekCoachLivreEngine(client, FakeGateway(), nowMillis = { 0L })

            val events = engine.answer(request()).toList()

            assertThat(events.last()).isEqualTo(CoachLivreEvent.Error(CoachLivreErrorKind.INFERENCE))
            assertThat(events.filterIsInstance<CoachLivreEvent.Done>()).isEmpty()
            assertThat(events.filterIsInstance<CoachLivreEvent.TextDelta>()).isEmpty()
        }
        Unit
    }

    @Test
    fun `client failures map to typed error kinds`() = runBlocking {
        val cases = listOf(
            failed(DeepSeekLivreFailure.HTTP, status = 401) to CoachLivreErrorKind.INFERENCE,
            failed(DeepSeekLivreFailure.HTTP, status = 429) to CoachLivreErrorKind.INFERENCE,
            failed(DeepSeekLivreFailure.HTTP, status = 413) to CoachLivreErrorKind.INFERENCE,
            failed(DeepSeekLivreFailure.HTTP, status = 502) to CoachLivreErrorKind.INFERENCE,
            failed(DeepSeekLivreFailure.HTTP, status = 503) to CoachLivreErrorKind.INFERENCE,
            failed(DeepSeekLivreFailure.HTTP, status = 504) to CoachLivreErrorKind.TIMEOUT,
            failed(DeepSeekLivreFailure.TIMEOUT) to CoachLivreErrorKind.TIMEOUT,
            failed(DeepSeekLivreFailure.IO) to CoachLivreErrorKind.INFERENCE,
            failed(DeepSeekLivreFailure.PROTOCOL) to CoachLivreErrorKind.INFERENCE,
            failed(DeepSeekLivreFailure.UNAVAILABLE) to CoachLivreErrorKind.MODEL_UNAVAILABLE,
            failed(DeepSeekLivreFailure.REMOTE, code = CoachLivreCloudErrorCode.RATE_LIMITED) to
                CoachLivreErrorKind.INFERENCE,
            failed(DeepSeekLivreFailure.REMOTE, code = CoachLivreCloudErrorCode.TIMEOUT) to
                CoachLivreErrorKind.TIMEOUT,
            failed(DeepSeekLivreFailure.REMOTE, code = CoachLivreCloudErrorCode.LENGTH) to
                CoachLivreErrorKind.INFERENCE,
        )
        cases.forEach { (result, expected) ->
            val client = FakeClient()
            client.enqueue(result)
            val engine = DeepSeekCoachLivreEngine(client, FakeGateway(), nowMillis = { 0L })

            val events = engine.answer(request()).toList()

            assertThat(events.last()).isEqualTo(CoachLivreEvent.Error(expected))
            assertThat(events.filterIsInstance<CoachLivreEvent.Done>()).isEmpty()
        }
        val cancelledClient = FakeClient()
        cancelledClient.enqueue(failed(DeepSeekLivreFailure.REMOTE, code = CoachLivreCloudErrorCode.CANCELLED))
        val cancelledEvents = DeepSeekCoachLivreEngine(cancelledClient, FakeGateway(), nowMillis = { 0L })
            .answer(request())
            .toList()
        assertThat(cancelledEvents.last()).isEqualTo(CoachLivreEvent.Cancelled)
        assertThat(cancelledEvents.filterIsInstance<CoachLivreEvent.Done>()).isEmpty()
        Unit
    }

    @Test
    fun `context overflow fails without network or discovery events`() = runBlocking {
        val client = FakeClient()
        val engine = DeepSeekCoachLivreEngine(
            client = client,
            gateway = FakeGateway(),
            nowMillis = { 0L },
            budget = CloudContextBudget(contextMaxTokens = 100),
        )

        val events = engine.answer(request()).toList()

        assertThat(events).containsExactly(
            CoachLivreEvent.Preparing,
            CoachLivreEvent.Error(CoachLivreErrorKind.CONTEXT_OVERFLOW),
        )
        assertThat(client.sent).isEmpty()
        Unit
    }

    @Test
    fun `second concurrent answer is busy while the first runs`() = runBlocking {
        val gate = CompletableDeferred<Unit>()
        val entered = CompletableDeferred<Unit>()
        val client = FakeClient().apply {
            this.gate = gate
            this.entered = entered
            enqueue(completed(text = "Um."))
        }
        val engine = DeepSeekCoachLivreEngine(client, FakeGateway(), nowMillis = { 0L })

        val first = async { engine.answer(request()).toList() }
        withTimeout(1_000) { entered.await() }
        val second = engine.answer(request()).toList()
        assertThat(second).containsExactly(CoachLivreEvent.Error(CoachLivreErrorKind.BUSY))
        gate.complete(Unit)
        val firstEvents = withTimeout(1_000) { first.await() }
        assertThat(firstEvents.filterIsInstance<CoachLivreEvent.Done>()).hasSize(1)
        Unit
    }

    @Test
    fun `no text event is emitted before the final response completes`() = runBlocking {
        val gate = CompletableDeferred<Unit>()
        val entered = CompletableDeferred<Unit>()
        val client = FakeClient().apply {
            this.gate = gate
            this.entered = entered
            enqueue(
                completed(
                    text = "",
                    calls = listOf(call("c_1", "get_profile")),
                    finish = CoachLivreCloudFinishReason.TOOL_CALLS,
                ),
                completed(text = "Só no fim."),
            )
        }
        val engine = DeepSeekCoachLivreEngine(client, FakeGateway(), nowMillis = { 0L })
        val events = CopyOnWriteArrayList<CoachLivreEvent>()
        val planning = CompletableDeferred<Unit>()
        val job = launch {
            engine.answer(request()).collect { event ->
                events += event
                if (event is CoachLivreEvent.Planning) planning.complete(Unit)
            }
        }
        withTimeout(1_000) { planning.await() }
        assertThat(events.any { it is CoachLivreEvent.Generating || it is CoachLivreEvent.TextDelta }).isFalse()
        gate.complete(Unit)
        withTimeout(1_000) { job.join() }

        assertThat(events.filterIsInstance<CoachLivreEvent.TextDelta>().map { it.text })
            .containsExactly("Só no fim.")
        assertThat(events.filterIsInstance<CoachLivreEvent.Done>().single().text).isEqualTo("Só no fim.")
        Unit
    }

    @Test
    fun `final turn gate receives grounding facts and runs before emission seam`() = runBlocking {
        var seenQuestion: String? = null
        var seenText: String? = null
        var seenUsable: List<String> = emptyList()
        val gate = CoachLivreFinalTurnGate { text, grounding ->
            seenQuestion = grounding.question
            seenText = text
            seenUsable = grounding.usableFacts.map { it.tool }
            "SEGURO: $text"
        }
        val client = FakeClient()
        client.enqueue(
            completed(
                text = "",
                calls = listOf(call("c_1", "get_profile"), call("c_2", "apagar_tudo")),
                finish = CoachLivreCloudFinishReason.TOOL_CALLS,
            ),
            completed(text = "Texto bruto."),
        )
        val engine = DeepSeekCoachLivreEngine(
            client = client,
            gateway = FakeGateway(),
            nowMillis = { 0L },
            finalTurnGate = gate,
        )

        val events = engine.answer(request("Minha pergunta")).toList()

        assertThat(seenQuestion).isEqualTo("Minha pergunta")
        assertThat(seenText).isEqualTo("Texto bruto.")
        assertThat(seenUsable).containsExactly("get_profile")
        assertThat(events.filterIsInstance<CoachLivreEvent.TextDelta>().map { it.text })
            .containsExactly("SEGURO: ", "Texto bruto.")
        assertThat(events.filterIsInstance<CoachLivreEvent.Done>().single().text)
            .isEqualTo("SEGURO: Texto bruto.")
        Unit
    }

    @Test
    fun `structural logs never carry question answer arguments or results`() = runBlocking {
        ShadowLog.clear()
        val secretQuestion = "SEGREDO-PERGUNTA-918273"
        val secretAnswer = "SEGREDO-RESPOSTA-564738"
        val secretTerm = "TERMO-SECRETO-123"
        val secretResult = "RESULTADO-SECRETO-456"
        val client = FakeClient()
        client.enqueue(
            completed(
                text = "",
                calls = listOf(
                    call(
                        "c_1",
                        "get_chat_history",
                        """{"searchText":"$secretTerm"}""",
                    ),
                ),
                finish = CoachLivreCloudFinishReason.TOOL_CALLS,
            ),
            completed(text = secretAnswer),
        )
        val gateway = FakeGateway().apply {
            chatItems = listOf(
                ChatTurnDto(id = "id-1", role = "YOU", body = secretResult, createdAt = "x", timezone = "UTC"),
            )
        }
        val engine = DeepSeekCoachLivreEngine(client, gateway, nowMillis = { 0L })

        engine.answer(request(secretQuestion)).toList()

        val logs = ShadowLog.getLogs().map { it.msg.orEmpty() + it.throwable?.stackTraceToString().orEmpty() }
        val combined = logs.joinToString("\n")
        assertThat(combined).doesNotContain(
            secretQuestion,
            secretAnswer,
            secretTerm,
            secretResult,
            "token",
        )
        assertThat(combined).contains("round=1", "tool=get_chat_history")
        Unit
    }

    @Test
    fun `engine and real client consume fake proxy ndjson across tool round and final stop`() = runBlocking {
        val callLine = """{"type":"tool_calls","calls":[{"id":"c1","name":"get_profile","arguments":"{}"}]}"""
        val doneTools = """{"type":"done","finish_reason":"tool_calls","model":"deepseek-flash-proxy","usage":{""" +
            """"prompt_tokens":5,"completion_tokens":2,"prompt_cache_hit_tokens":0,""" +
            """"prompt_cache_miss_tokens":5,"total_tokens":7}}"""
        val roundOne = listOf(callLine, doneTools).joinToString("\n") + "\n"
        val doneStop = """{"type":"done","finish_reason":"stop","model":"deepseek-flash-proxy","usage":{""" +
            """"prompt_tokens":8,"completion_tokens":4,"prompt_cache_hit_tokens":2,""" +
            """"prompt_cache_miss_tokens":6,"total_tokens":12}}"""
        val roundTwo = listOf(
            """{"type":"text_delta","text":"Resposta final "}""",
            """{"type":"text_delta","text":"via proxy."}""",
            doneStop,
        ).joinToString("\n") + "\n"
        val responses = listOf(roundOne, roundTwo)
        val bodies = CopyOnWriteArrayList<String>()
        val requestCount = AtomicInteger(0)
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/api/v1/coach/livre/chat") { exchange ->
            bodies += exchange.requestBody.bufferedReader(Charsets.UTF_8).readText()
            val index = requestCount.getAndIncrement()
            exchange.responseHeaders.add("Content-Type", "application/x-ndjson")
            exchange.sendResponseHeaders(200, 0)
            exchange.responseBody.use { out ->
                responses.getOrElse(index) { "" }.lineSequence().filter { it.isNotBlank() }.forEach { line ->
                    out.write((line + "\n").toByteArray(Charsets.UTF_8))
                    out.flush()
                }
            }
        }
        server.start()
        try {
            val gateway = FakeGateway()
            val client = DeepSeekLivreClient(
                baseUrl = "http://127.0.0.1:${server.address.port}",
                token = "token-secreto",
                connectTimeoutMs = 1_000,
                readTimeoutMs = 1_000,
            )
            val engine = DeepSeekCoachLivreEngine(client, gateway, nowMillis = { 0L })

            val events = engine.answer(request("Qual meu perfil?")).toList()

            assertThat(gateway.executed).containsExactly("get_profile")
            val done = events.filterIsInstance<CoachLivreEvent.Done>().single()
            assertThat(done.text).isEqualTo("Resposta final via proxy.")
            assertThat(events.filterIsInstance<CoachLivreEvent.TextDelta>().joinToString("") { it.text })
                .isEqualTo(done.text)
            assertThat(events.filterIsInstance<CoachLivreEvent.Done>()).hasSize(1)
            assertThat(done.trace.map { it.tool }).containsExactly("get_profile")
            assertThat(done.provenance).isEqualTo(
                CoachProvenance(CoachProvenance.TRANSPORT_PROXY, "deepseek-flash-proxy"),
            )
            assertThat(bodies).hasSize(2)
            bodies.forEach { body ->
                val json = JSONObject(body)
                assertThat(json.keys().asSequence().toList()).containsExactly("messages")
                assertThat(body).doesNotContain("DEEPSEEK", "token-secreto")
            }
            assertThat(bodies[1]).contains(
                "\"tool_calls\":[{\"id\":\"c1\"",
                "\"arguments\":\"{}\"",
                "\"tool_call_id\":\"c1\"",
            )
        } finally {
            server.stop(0)
        }
        Unit
    }

    @Test
    fun `warmup is a safe no-op and cancel without active answer is safe`() = runBlocking {
        val client = FakeClient()
        val engine = DeepSeekCoachLivreEngine(client, FakeGateway(), nowMillis = { 0L })

        engine.warmUp()
        engine.cancel()
        engine.warmUp()

        assertThat(client.cancelCalls).isEqualTo(1)
        Unit
    }

    @Test
    fun `streamed final turn buffers deltas until done and gate then emits deterministic chunks`() = runBlocking {
        val parts = listOf(
            "Esta é a primeira parte da resposta ",
            "que continua chegando em ",
            "varios pedacos pelo NDJSON.",
        )
        val raw = parts.joinToString("")
        val deltasSent = CompletableDeferred<Unit>()
        val allowDone = CompletableDeferred<Unit>()
        val events = CopyOnWriteArrayList<CoachLivreEvent>()
        val gateSeen = mutableListOf<String>()
        val gateSnapshots = mutableListOf<List<CoachLivreEvent>>()
        val gate = CoachLivreFinalTurnGate { text, grounding ->
            gateSeen += text
            gateSnapshots += events.toList()
            assertThat(grounding.question).isEqualTo("Pergunta streaming")
            "APROVADO: $text"
        }
        val client = FakeClient().apply {
            onSend = { _, _, onEvent ->
                parts.forEach { onEvent(CoachLivreCloudEvent.TextDelta(it)) }
                deltasSent.complete(Unit)
                allowDone.await()
                onEvent(
                    CoachLivreCloudEvent.Done(
                        finishReason = CoachLivreCloudFinishReason.STOP,
                        model = "deepseek-flash-stream",
                        usage = usage(),
                    ),
                )
                completed(text = raw, model = "deepseek-flash-stream")
            }
        }
        val engine = DeepSeekCoachLivreEngine(client, FakeGateway(), nowMillis = { 0L }, finalTurnGate = gate)

        val job = launch { engine.answer(request("Pergunta streaming")).collect { events += it } }
        withTimeout(1_000) { deltasSent.await() }
        assertThat(
            events.any {
                it is CoachLivreEvent.Generating || it is CoachLivreEvent.TextDelta || it is CoachLivreEvent.Done
            },
        ).isFalse()
        assertThat(gateSeen).isEmpty()
        allowDone.complete(Unit)
        withTimeout(1_000) { job.join() }

        assertThat(gateSeen).containsExactly(raw)
        assertThat(gateSnapshots.single().none { it is CoachLivreEvent.Generating || it is CoachLivreEvent.TextDelta })
            .isTrue()
        val expected = "APROVADO: $raw"
        val deltas = events.filterIsInstance<CoachLivreEvent.TextDelta>().map { it.text }
        assertThat(deltas.size).isGreaterThan(1)
        assertThat(deltas.joinToString("")).isEqualTo(expected)
        val done = events.filterIsInstance<CoachLivreEvent.Done>().single()
        assertThat(done.text).isEqualTo(expected)
        assertThat(done.provenance).isEqualTo(
            CoachProvenance(CoachProvenance.TRANSPORT_PROXY, "deepseek-flash-stream"),
        )
        assertThat(events.count { it == CoachLivreEvent.Generating }).isEqualTo(1)
        assertThat(events.last()).isInstanceOf(CoachLivreEvent.Done::class.java)
        Unit
    }

    @Test
    fun `gate suppressing streamed final to empty becomes typed error without text or done`() = runBlocking {
        val client = FakeClient()
        client.enqueue(completed(text = "Resposta que sera suprimida."))
        val engine = DeepSeekCoachLivreEngine(
            client = client,
            gateway = FakeGateway(),
            nowMillis = { 0L },
            finalTurnGate = CoachLivreFinalTurnGate { _, _ -> "   " },
        )

        val events = engine.answer(request()).toList()

        assertThat(events.last()).isEqualTo(CoachLivreEvent.Error(CoachLivreErrorKind.INFERENCE))
        assertThat(events.filterIsInstance<CoachLivreEvent.TextDelta>()).isEmpty()
        assertThat(events.filterIsInstance<CoachLivreEvent.Generating>()).isEmpty()
        assertThat(events.filterIsInstance<CoachLivreEvent.Done>()).isEmpty()
        Unit
    }

    @Test
    fun `stream error after final text deltas fails typed without visible text or done`() = runBlocking {
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/api/v1/coach/livre/chat") { exchange ->
            exchange.responseHeaders.add("Content-Type", "application/x-ndjson")
            exchange.sendResponseHeaders(200, 0)
            exchange.responseBody.use { out ->
                listOf(
                    """{"type":"text_delta","text":"Texto parcial "}""",
                    """{"type":"text_delta","text":"que nao pode aparecer."}""",
                    """{"type":"error","code":"rate_limited"}""",
                ).forEach { line ->
                    out.write((line + "\n").toByteArray(Charsets.UTF_8))
                    out.flush()
                }
            }
        }
        server.start()
        try {
            val client = DeepSeekLivreClient(
                baseUrl = "http://127.0.0.1:${server.address.port}",
                token = "t",
                connectTimeoutMs = 1_000,
                readTimeoutMs = 1_000,
            )
            val engine = DeepSeekCoachLivreEngine(client, FakeGateway(), nowMillis = { 0L })

            val events = engine.answer(request()).toList()

            assertThat(events.last()).isEqualTo(CoachLivreEvent.Error(CoachLivreErrorKind.INFERENCE))
            assertThat(events.filterIsInstance<CoachLivreEvent.TextDelta>()).isEmpty()
            assertThat(events.filterIsInstance<CoachLivreEvent.Generating>()).isEmpty()
            assertThat(events.filterIsInstance<CoachLivreEvent.Done>()).isEmpty()
        } finally {
            server.stop(0)
        }
        Unit
    }

    @Test
    fun `stream error during a tool round fails typed without text or done`() = runBlocking {
        val client = FakeClient().apply {
            onSend = { _, _, onEvent ->
                if (sent.size == 1) {
                    completed(
                        text = "",
                        calls = listOf(call("c_1", "get_profile")),
                        finish = CoachLivreCloudFinishReason.TOOL_CALLS,
                    )
                } else {
                    onEvent(CoachLivreCloudEvent.TextDelta("Vou responder mas falha."))
                    onEvent(CoachLivreCloudEvent.Error(CoachLivreCloudErrorCode.RATE_LIMITED))
                    failed(DeepSeekLivreFailure.REMOTE, code = CoachLivreCloudErrorCode.RATE_LIMITED)
                }
            }
        }
        val gateway = FakeGateway()
        val engine = DeepSeekCoachLivreEngine(client, gateway, nowMillis = { 0L })

        val events = engine.answer(request()).toList()

        assertThat(gateway.executed).containsExactly("get_profile")
        assertThat(events.last()).isEqualTo(CoachLivreEvent.Error(CoachLivreErrorKind.INFERENCE))
        assertThat(events.filterIsInstance<CoachLivreEvent.TextDelta>()).isEmpty()
        assertThat(events.filterIsInstance<CoachLivreEvent.Done>()).isEmpty()
        Unit
    }

    @Test
    fun `cancel during streamed final turn emits cancelled without visible text or done`() = runBlocking {
        val deltaDelivered = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        val client = FakeClient().apply {
            onSend = { _, _, onEvent ->
                onEvent(CoachLivreCloudEvent.TextDelta("Texto parcial bufferizado."))
                deltaDelivered.complete(Unit)
                release.await()
                failed(DeepSeekLivreFailure.CANCELLED)
            }
            onCancel = { release.complete(Unit) }
        }
        val engine = DeepSeekCoachLivreEngine(client, FakeGateway(), nowMillis = { 0L })

        val job = async { engine.answer(request()).toList() }
        withTimeout(1_000) { deltaDelivered.await() }
        engine.cancel()
        val events = withTimeout(1_000) { job.await() }

        assertThat(events.last()).isEqualTo(CoachLivreEvent.Cancelled)
        assertThat(events.filterIsInstance<CoachLivreEvent.TextDelta>()).isEmpty()
        assertThat(events.filterIsInstance<CoachLivreEvent.Done>()).isEmpty()
        assertThat(client.cancelCalls).isEqualTo(1)
        Unit
    }

    @Test
    fun `round requests preserve the plan prefix and append passback verbatim`() = runBlocking {
        val call = call("c_1", "get_profile", "{}")
        val client = FakeClient()
        client.enqueue(
            completed(
                text = "Vou consultar.",
                calls = listOf(call),
                finish = CoachLivreCloudFinishReason.TOOL_CALLS,
            ),
            completed(text = "Pronto."),
        )
        val engine = DeepSeekCoachLivreEngine(client, FakeGateway(), nowMillis = { 0L })

        engine.answer(request()).toList()

        assertThat(client.sent).hasSize(2)
        val first = client.sent[0]
        val second = client.sent[1]
        assertThat(second.take(first.size)).isEqualTo(first)
        assertThat(second.drop(first.size)).hasSize(2)
        val assistant = second[second.size - 2] as CloudMessage.Assistant
        assertThat(assistant.content).isEqualTo("Vou consultar.")
        assertThat(assistant.toolCalls).containsExactly(call)
        val tool = second.last() as CloudMessage.Tool
        assertThat(tool.toolCallId).isEqualTo("c_1")
        assertThat(first.first()).isEqualTo(CloudMessage.System(CoachLivrePrompts.CLOUD_SYSTEM))
        val finalUser = first.last() as CloudMessage.User
        assertThat(finalUser.content).contains("2026-12-23", "America/Sao_Paulo", "Pergunta sintética.")
        assertThat(finalUser.content).doesNotContain("Atleta Teste")
        Unit
    }

    @Test
    fun `long conversation cut uses budget guidance and keeps recent turns and question`() = runBlocking {
        val messages = (1..30).map { index ->
            CoachChatMessage(
                id = "t$index",
                role = if (index % 2 == 0) CoachChatRole.ASSISTANT else CoachChatRole.USER,
                body = "turno $index " + "x".repeat(300),
                createdAt = Instant.parse("2026-12-23T12:00:00Z"),
            )
        }
        val client = FakeClient()
        client.enqueue(completed(text = "Resposta final."))
        val engine = DeepSeekCoachLivreEngine(
            client = client,
            gateway = FakeGateway(),
            nowMillis = { 0L },
            budget = CloudContextBudget(contextMaxTokens = 6000),
        )

        engine.answer(request("Como estou?", messages)).toList()

        val sent = client.sent.single()
        val finalUser = sent.last() as CloudMessage.User
        assertThat(finalUser.content).contains("Como estou?", "get_chat_history")
        val history = sent.drop(1).dropLast(1)
        assertThat(history).isNotEmpty()
        assertThat(history.size).isLessThan(messages.size)
        assertThat(history.joinToString { messageText(it) }).doesNotContain("turno 1 ", "get_chat_history")
        assertThat(messageText(history.last())).contains("turno 30 ")
        Unit
    }

    @Test
    fun `summary stays context only and never becomes grounding fact`() = runBlocking {
        val summary = CoachChatMessage(
            id = "s1",
            role = CoachChatRole.SUMMARY,
            body = "Resumo antigo: pace 3:00/km e plano inventado.",
            createdAt = Instant.parse("2026-12-23T12:00:00Z"),
        )
        var seenFacts: List<String> = emptyList()
        val gate = CoachLivreFinalTurnGate { text, grounding ->
            seenFacts = grounding.usableFacts.map { it.tool }
            assertThat(grounding.usableText()).doesNotContain("3:00", "Resumo antigo")
            text
        }
        val client = FakeClient()
        client.enqueue(completed(text = "Não tenho esse dado."))
        val engine = DeepSeekCoachLivreEngine(
            client = client,
            gateway = FakeGateway(),
            nowMillis = { 0L },
            finalTurnGate = gate,
        )

        val events = engine.answer(request("Qual meu pace?", listOf(summary))).toList()

        assertThat(seenFacts).isEmpty()
        val sent = client.sent.single()
        val summaryMessage = sent.filterIsInstance<CloudMessage.System>()
            .single { it.content.startsWith("Resumo (contexto, nunca fato): ") }
        assertThat(summaryMessage.content).contains("3:00/km")
        assertThat(sent.last()).isInstanceOf(CloudMessage.User::class.java)
        assertThat(events.filterIsInstance<CoachLivreEvent.Done>().single().trace).isEmpty()
        Unit
    }

    @Test
    fun `round budget overflow fails typed before sending another request`() = runBlocking {
        val client = FakeClient()
        client.enqueue(
            completed(
                text = "",
                calls = listOf(call("c_1", "get_chat_history", "{}")),
                finish = CoachLivreCloudFinishReason.TOOL_CALLS,
            ),
            completed(text = "Não deveria enviar."),
        )
        val gateway = FakeGateway().apply {
            chatItems = listOf(
                ChatTurnDto(
                    id = "turn-1",
                    role = "YOU",
                    body = "conteudo " + "x".repeat(8_000),
                    createdAt = "x",
                    timezone = "UTC",
                ),
            )
        }
        val engine = DeepSeekCoachLivreEngine(
            client = client,
            gateway = gateway,
            nowMillis = { 0L },
            budget = CloudContextBudget(
                contextMaxTokens = 3600,
                outputReserveTokens = 0,
                marginTokens = 0,
            ),
        )

        val events = engine.answer(request()).toList()

        assertThat(client.sent).hasSize(1)
        assertThat(events.last()).isEqualTo(CoachLivreEvent.Error(CoachLivreErrorKind.CONTEXT_OVERFLOW))
        assertThat(events.filterIsInstance<CoachLivreEvent.Done>()).isEmpty()
        assertThat(events.filterIsInstance<CoachLivreEvent.TextDelta>()).isEmpty()
        Unit
    }

    @Test
    fun `usage cache hit and miss from done are logged structurally without payload`() = runBlocking {
        ShadowLog.clear()
        val secretQuestion = "PERGUNTA-CACHE-SECRETA-9"
        val secretAnswer = "RESPOSTA-CACHE-SECRETA-8"
        val client = FakeClient().apply {
            enqueue(
                CoachLivreCloudRoundResult.Completed(
                    text = "",
                    toolCalls = listOf(call("c_1", "get_profile", "{}")),
                    finishReason = CoachLivreCloudFinishReason.TOOL_CALLS,
                    model = "deepseek-flash",
                    usage = CoachLivreCloudUsage(
                        promptTokens = 20,
                        completionTokens = 7,
                        promptCacheHitTokens = 11,
                        promptCacheMissTokens = 9,
                        totalTokens = 27,
                    ),
                ),
                CoachLivreCloudRoundResult.Completed(
                    text = secretAnswer,
                    toolCalls = emptyList(),
                    finishReason = CoachLivreCloudFinishReason.STOP,
                    model = "deepseek-flash",
                    usage = CoachLivreCloudUsage(
                        promptTokens = 30,
                        completionTokens = 5,
                        promptCacheHitTokens = 21,
                        promptCacheMissTokens = 9,
                        totalTokens = 35,
                    ),
                ),
            )
        }
        val engine = DeepSeekCoachLivreEngine(client, FakeGateway(), nowMillis = { 0L })

        val events = engine.answer(request(secretQuestion)).toList()

        assertThat(events.filterIsInstance<CoachLivreEvent.Done>().single().text).isEqualTo(secretAnswer)
        val logs = ShadowLog.getLogs().joinToString("\n") { it.msg.orEmpty() }
        assertThat(logs).contains(
            "promptTokens=20",
            "completionTokens=7",
            "cacheHitTokens=11",
            "cacheMissTokens=9",
            "totalTokens=27",
            "promptTokens=50",
            "completionTokens=12",
            "cacheHitTokens=32",
            "cacheMissTokens=18",
            "totalTokens=62",
        )
        assertThat(logs).doesNotContain(secretQuestion, secretAnswer, "token", "arguments")
        Unit
    }

    @Test
    fun `grounding guard approves grounded personal answer without repair`() = runBlocking {
        ShadowLog.clear()
        val client = FakeClient()
        client.enqueue(
            completed(
                text = "",
                calls = listOf(call("c_1", "get_health", "{}")),
                finish = CoachLivreCloudFinishReason.TOOL_CALLS,
            ),
            completed(text = "Você dormiu 6h47.", model = "deepseek-flash"),
        )
        val gateway = FakeGateway().apply {
            healthItems = listOf(DailyHealthDto(date = "2026-12-23", sleepDurationMin = 407))
            healthMeta = GatewayMeta(count = 1)
        }
        val engine = DeepSeekCoachLivreEngine(client, gateway, nowMillis = { 0L })

        val events = engine.answer(request("Como foi meu sono?")).toList()

        assertThat(client.sent).hasSize(2)
        val done = events.filterIsInstance<CoachLivreEvent.Done>().single()
        assertThat(done.text).isEqualTo("Você dormiu 6h47.")
        assertThat(done.trace.map { it.tool }).containsExactly("get_health")
        assertThat(done.provenance).isEqualTo(CoachProvenance(CoachProvenance.TRANSPORT_PROXY, "deepseek-flash"))
        val logs = ShadowLog.getLogs().joinToString("\n") { it.msg.orEmpty() }
        assertThat(logs).contains("guard=approved")
        assertThat(logs).doesNotContain("6h47", "Você dormiu")
        Unit
    }

    @Test
    fun `guard repairs divergence once and emits only corrected text with usage and provenance`() = runBlocking {
        ShadowLog.clear()
        val client = FakeClient()
        client.enqueue(
            completed(text = "Seu pace é 5:00/km.", model = "deepseek-flash-first"),
            completed(text = "Não tenho seu pace registrado.", model = "deepseek-flash-repair"),
        )
        val engine = DeepSeekCoachLivreEngine(client, FakeGateway(), nowMillis = { 0L })

        val events = engine.answer(request("Qual meu pace?")).toList()

        assertThat(client.sent).hasSize(2)
        val firstMessages = client.sent[0]
        val repairMessages = client.sent[1]
        assertThat(repairMessages.take(firstMessages.size)).isEqualTo(firstMessages)
        assertThat(repairMessages.drop(firstMessages.size)).hasSize(2)
        val assistant = repairMessages[firstMessages.size] as CloudMessage.Assistant
        assertThat(assistant.content).isEqualTo("Seu pace é 5:00/km.")
        val instruction = (repairMessages.last() as CloudMessage.User).content
        assertThat(instruction).contains("classes: PACE", "sem lastro", "não está registrado")
        assertThat(instruction).doesNotContain("5:00", "300", "Seu pace é")
        val expected = "Não tenho seu pace registrado."
        assertThat(events.filterIsInstance<CoachLivreEvent.Generating>()).hasSize(1)
        val deltas = events.filterIsInstance<CoachLivreEvent.TextDelta>()
        assertThat(deltas.joinToString("") { it.text }).isEqualTo(expected)
        val done = events.filterIsInstance<CoachLivreEvent.Done>().single()
        assertThat(done.text).isEqualTo(expected)
        assertThat(done.provenance).isEqualTo(
            CoachProvenance(CoachProvenance.TRANSPORT_PROXY, "deepseek-flash-repair"),
        )
        assertThat(client.remainingMs).containsExactly(
            CoachToolLoopPolicy.TOTAL_DEADLINE_MS,
            CoachToolLoopPolicy.TOTAL_DEADLINE_MS,
        )
        val logs = ShadowLog.getLogs().joinToString("\n") { it.msg.orEmpty() }
        assertThat(logs).contains(
            "guard=needs_repair",
            "classes=PACE",
            "guard repair=attempt",
            "guard=repaired",
            "round=2",
            "promptTokens=20",
            "completionTokens=10",
            "cacheHitTokens=4",
            "cacheMissTokens=16",
            "totalTokens=30",
        )
        assertThat(logs).doesNotContain("5:00", "Seu pace", "300", expected)
        Unit
    }

    @Test
    fun `guard suppresses divergent sentence after repair still diverges preserving trace and provenance`() =
        runBlocking {
            ShadowLog.clear()
            val client = FakeClient()
            client.enqueue(
                completed(
                    text = "",
                    calls = listOf(call("c_1", "get_health", "{}")),
                    finish = CoachLivreCloudFinishReason.TOOL_CALLS,
                ),
                completed(text = "Seu pace é 5:00/km. Descanse bem.", model = "repair-one"),
                completed(text = "Seu pace é 5:00/km. Descanse bem.", model = "repair-two"),
            )
            val gateway = FakeGateway().apply {
                healthItems = listOf(DailyHealthDto(date = "2026-12-23", sleepDurationMin = 407))
                healthMeta = GatewayMeta(count = 1, truncated = true)
            }
            val engine = DeepSeekCoachLivreEngine(client, gateway, nowMillis = { 0L })

            val events = engine.answer(request("Qual meu pace?")).toList()

            assertThat(client.sent).hasSize(3)
            val expected = "Descanse bem. ${CoachGroundingGuard.SUPPRESSION_CLOSING}"
            val deltas = events.filterIsInstance<CoachLivreEvent.TextDelta>()
            assertThat(deltas.joinToString("") { it.text }).isEqualTo(expected)
            val done = events.filterIsInstance<CoachLivreEvent.Done>().single()
            assertThat(done.text).isEqualTo(expected)
            assertThat(done.text).doesNotContain("5:00")
            assertThat(done.trace.map { it.tool }).containsExactly("get_health")
            assertThat(done.factsTruncated).isTrue()
            assertThat(done.provenance).isEqualTo(
                CoachProvenance(CoachProvenance.TRANSPORT_PROXY, "repair-two"),
            )
            val logs = ShadowLog.getLogs().joinToString("\n") { it.msg.orEmpty() }
            assertThat(logs).contains(
                "guard=needs_repair_after_repair",
                "guard=suppressed",
                "removed=1",
                "closing=true",
            )
            assertThat(logs).doesNotContain("5:00", "Descanse bem")
            Unit
        }

    @Test
    fun `guard empty suppression after repair fails typed without text or done`() = runBlocking {
        ShadowLog.clear()
        val client = FakeClient()
        client.enqueue(
            completed(text = "Seu pace é 5:00/km.", model = "first"),
            completed(text = "Você dormiu 7h.", model = "repair"),
        )
        val engine = DeepSeekCoachLivreEngine(client, FakeGateway(), nowMillis = { 0L })

        val events = engine.answer(request("Qual meu pace?")).toList()

        assertThat(client.sent).hasSize(2)
        assertThat(events.last()).isEqualTo(CoachLivreEvent.Error(CoachLivreErrorKind.INFERENCE))
        assertThat(events.filterIsInstance<CoachLivreEvent.Generating>()).isEmpty()
        assertThat(events.filterIsInstance<CoachLivreEvent.TextDelta>()).isEmpty()
        assertThat(events.filterIsInstance<CoachLivreEvent.Done>()).isEmpty()
        val logs = ShadowLog.getLogs().joinToString("\n") { it.msg.orEmpty() }
        assertThat(logs).contains("guard=empty_after_suppression", "removed=1", "total=1")
        assertThat(logs).doesNotContain("5:00", "7h")
        Unit
    }

    @Test
    fun `repair respects max rounds and suppresses without extra request`() = runBlocking {
        ShadowLog.clear()
        val client = FakeClient()
        repeat(CoachToolLoopPolicy.MAX_ROUNDS) { index ->
            client.enqueue(
                completed(
                    text = "",
                    calls = listOf(call("c_$index", "get_profile", "{}")),
                    finish = CoachLivreCloudFinishReason.TOOL_CALLS,
                ),
            )
        }
        client.enqueue(completed(text = "Seu pace é 5:00/km. Mantenha o ritmo.", model = "final"))
        val engine = DeepSeekCoachLivreEngine(client, FakeGateway(), nowMillis = { 0L })

        val events = engine.answer(request("Qual meu pace?")).toList()

        assertThat(client.sent).hasSize(CoachToolLoopPolicy.MAX_ROUNDS + 1)
        val done = events.filterIsInstance<CoachLivreEvent.Done>().single()
        assertThat(done.text).isEqualTo("Mantenha o ritmo. ${CoachGroundingGuard.SUPPRESSION_CLOSING}")
        assertThat(done.trace).hasSize(CoachToolLoopPolicy.MAX_ROUNDS)
        val logs = ShadowLog.getLogs().joinToString("\n") { it.msg.orEmpty() }
        assertThat(logs).contains("guard repair=skipped", "reason=round_limit", "guard=suppressed")
        assertThat(logs).doesNotContain("5:00", "Mantenha o ritmo")
        Unit
    }

    @Test
    fun `repair skips without network when repair messages do not fit the context budget`() = runBlocking {
        ShadowLog.clear()
        val initialPlan = CloudContextPlanner.plan(
            request("Qual meu pace?").conversation,
            request("Qual meu pace?").snapshot,
            request("Qual meu pace?").question,
        )
        val tightBudget = CloudContextBudget(contextMaxTokens = initialPlan.estimatedTotalTokens)
        val client = FakeClient()
        client.enqueue(completed(text = "Seu pace é 5:00/km. Mantenha o ritmo."))
        val engine = DeepSeekCoachLivreEngine(
            client = client,
            gateway = FakeGateway(),
            nowMillis = { 0L },
            budget = tightBudget,
        )

        val events = engine.answer(request("Qual meu pace?")).toList()

        assertThat(client.sent).hasSize(1)
        val done = events.filterIsInstance<CoachLivreEvent.Done>().single()
        assertThat(done.text).isEqualTo("Mantenha o ritmo. ${CoachGroundingGuard.SUPPRESSION_CLOSING}")
        val logs = ShadowLog.getLogs().joinToString("\n") { it.msg.orEmpty() }
        assertThat(logs).contains("guard repair=skipped", "reason=budget", "guard=suppressed")
        assertThat(logs).doesNotContain("5:00")
        Unit
    }

    @Test
    fun `repair failures never emit partial text or done and cancellation cancels`() = runBlocking {
        val cases = listOf(
            completed(text = "Texto tarde demais.", finish = CoachLivreCloudFinishReason.LENGTH) to
                CoachLivreErrorKind.INFERENCE,
            completed(text = "   ") to CoachLivreErrorKind.INFERENCE,
            completed(
                text = "",
                calls = listOf(call("r_1", "get_profile", "{}")),
                finish = CoachLivreCloudFinishReason.TOOL_CALLS,
            ) to CoachLivreErrorKind.INFERENCE,
            failed(DeepSeekLivreFailure.TIMEOUT) to CoachLivreErrorKind.TIMEOUT,
            failed(DeepSeekLivreFailure.HTTP, status = 500) to CoachLivreErrorKind.INFERENCE,
            failed(DeepSeekLivreFailure.REMOTE, code = CoachLivreCloudErrorCode.RATE_LIMITED) to
                CoachLivreErrorKind.INFERENCE,
        )
        cases.forEach { (repairResult, expectedKind) ->
            val client = FakeClient()
            client.enqueue(completed(text = "Seu pace é 5:00/km."))
            client.enqueue(repairResult)
            val engine = DeepSeekCoachLivreEngine(client, FakeGateway(), nowMillis = { 0L })

            val events = engine.answer(request("Qual meu pace?")).toList()

            assertThat(client.sent).hasSize(2)
            assertThat(events.last()).isEqualTo(CoachLivreEvent.Error(expectedKind))
            assertThat(events.filterIsInstance<CoachLivreEvent.Generating>()).isEmpty()
            assertThat(events.filterIsInstance<CoachLivreEvent.TextDelta>()).isEmpty()
            assertThat(events.filterIsInstance<CoachLivreEvent.Done>()).isEmpty()
        }

        val repairEntered = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        val client = FakeClient().apply {
            enqueue(completed(text = "Seu pace é 5:00/km."))
            onSend = { _, _, _ ->
                if (sent.size == 2) {
                    repairEntered.complete(Unit)
                    release.await()
                    failed(DeepSeekLivreFailure.CANCELLED)
                } else {
                    null
                }
            }
            onCancel = { release.complete(Unit) }
        }
        val engine = DeepSeekCoachLivreEngine(client, FakeGateway(), nowMillis = { 0L })
        val job = async { engine.answer(request("Qual meu pace?")).toList() }
        withTimeout(1_000) { repairEntered.await() }
        engine.cancel()
        val events = withTimeout(1_000) { job.await() }
        assertThat(events.last()).isEqualTo(CoachLivreEvent.Cancelled)
        assertThat(events.filterIsInstance<CoachLivreEvent.Generating>()).isEmpty()
        assertThat(events.filterIsInstance<CoachLivreEvent.TextDelta>()).isEmpty()
        assertThat(events.filterIsInstance<CoachLivreEvent.Done>()).isEmpty()
        assertThat(client.sent).hasSize(2)
        assertThat(client.cancelCalls).isEqualTo(1)
        Unit
    }

    @Test
    fun `repair request receives the remaining shared deadline`() = runBlocking {
        var now = 0L
        val client = FakeClient().apply {
            onSend = { _, _, _ ->
                if (sent.size == 1) now = 20_000L
                null
            }
            enqueue(completed(text = "Seu pace é 5:00/km.", model = "first"))
            enqueue(completed(text = "Não tenho seu pace registrado.", model = "repair"))
        }
        val engine = DeepSeekCoachLivreEngine(client, FakeGateway(), nowMillis = { now })

        val events = engine.answer(request("Qual meu pace?")).toList()

        assertThat(client.sent).hasSize(2)
        assertThat(client.remainingMs).containsExactly(
            CoachToolLoopPolicy.TOTAL_DEADLINE_MS,
            CoachToolLoopPolicy.TOTAL_DEADLINE_MS - 20_000L,
        )
        assertThat(events.filterIsInstance<CoachLivreEvent.Done>().single().text)
            .isEqualTo("Não tenho seu pace registrado.")
        Unit
    }

    @Test
    fun `failed tool fact never grounds final answer and guard repairs it`() = runBlocking {
        val client = FakeClient()
        client.enqueue(
            completed(
                text = "",
                calls = listOf(call("c_1", "get_health", "{}")),
                finish = CoachLivreCloudFinishReason.TOOL_CALLS,
            ),
            completed(text = "Você dormiu 6h47.", model = "first"),
            completed(text = "Não tenho esse dado registrado.", model = "repair"),
        )
        val gateway = FakeGateway().apply {
            healthItems = listOf(DailyHealthDto(date = "2026-12-23", sleepDurationMin = 407))
            healthMeta = GatewayMeta(count = 1, available = false)
        }
        val engine = DeepSeekCoachLivreEngine(client, gateway, nowMillis = { 0L })

        val events = engine.answer(request("Como foi meu sono?")).toList()

        assertThat(client.sent).hasSize(3)
        val done = events.filterIsInstance<CoachLivreEvent.Done>().single()
        assertThat(done.text).isEqualTo("Não tenho esse dado registrado.")
        assertThat(done.trace.map { it.tool }).containsExactly("get_health")
        Unit
    }

    @Test
    fun `repair uses only closed messages through real client and fake proxy`() = runBlocking {
        fun doneLine(model: String) = """{"type":"done","finish_reason":"stop","model":"$model","usage":{""" +
            """"prompt_tokens":8,"completion_tokens":4,"prompt_cache_hit_tokens":2,""" +
            """"prompt_cache_miss_tokens":6,"total_tokens":12}}"""
        val roundOne = listOf(
            """{"type":"text_delta","text":"Seu pace é 5:00/km."}""",
            doneLine("deepseek-flash-proxy"),
        ).joinToString("\n") + "\n"
        val roundTwo = listOf(
            """{"type":"text_delta","text":"Não tenho seu pace "}""",
            """{"type":"text_delta","text":"registrado."}""",
            doneLine("deepseek-flash-repair-proxy"),
        ).joinToString("\n") + "\n"
        val responses = listOf(roundOne, roundTwo)
        val bodies = CopyOnWriteArrayList<String>()
        val requestCount = AtomicInteger(0)
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/api/v1/coach/livre/chat") { exchange ->
            bodies += exchange.requestBody.bufferedReader(Charsets.UTF_8).readText()
            val index = requestCount.getAndIncrement()
            exchange.responseHeaders.add("Content-Type", "application/x-ndjson")
            exchange.sendResponseHeaders(200, 0)
            exchange.responseBody.use { out ->
                responses.getOrElse(index) { "" }.lineSequence().filter { it.isNotBlank() }.forEach { line ->
                    out.write((line + "\n").toByteArray(Charsets.UTF_8))
                    out.flush()
                }
            }
        }
        server.start()
        try {
            val client = DeepSeekLivreClient(
                baseUrl = "http://127.0.0.1:${server.address.port}",
                token = "token-secreto",
                connectTimeoutMs = 1_000,
                readTimeoutMs = 1_000,
            )
            val engine = DeepSeekCoachLivreEngine(client, FakeGateway(), nowMillis = { 0L })

            val events = engine.answer(request("Qual meu pace?")).toList()

            assertThat(bodies).hasSize(2)
            bodies.forEach { body ->
                val json = JSONObject(body)
                assertThat(json.keys().asSequence().toList()).containsExactly("messages")
                assertThat(body).doesNotContain("DEEPSEEK", "token-secreto", "max_tokens", "tools")
            }
            val repairMessages = JSONObject(bodies[1]).getJSONArray("messages")
            val size = repairMessages.length()
            val assistant = repairMessages.getJSONObject(size - 2)
            val feedback = repairMessages.getJSONObject(size - 1)
            assertThat(assistant.getString("role")).isEqualTo("assistant")
            assertThat(assistant.getString("content")).isEqualTo("Seu pace é 5:00/km.")
            assertThat(assistant.keys().asSequence().toList()).containsExactly("role", "content")
            assertThat(feedback.getString("role")).isEqualTo("user")
            assertThat(feedback.getString("content"))
                .contains("Revise a resposta anterior", "classes: PACE")
                .doesNotContain("5:00", "Seu pace é", "token-secreto")
            val expected = "Não tenho seu pace registrado."
            assertThat(events.filterIsInstance<CoachLivreEvent.TextDelta>().joinToString("") { it.text })
                .isEqualTo(expected)
            val done = events.filterIsInstance<CoachLivreEvent.Done>().single()
            assertThat(done.text).isEqualTo(expected)
            assertThat(done.provenance).isEqualTo(
                CoachProvenance(CoachProvenance.TRANSPORT_PROXY, "deepseek-flash-repair-proxy"),
            )
        } finally {
            server.stop(0)
        }
        Unit
    }

    private fun request(question: String = "Pergunta sintética.", messages: List<CoachChatMessage> = emptyList()) =
        CoachLivreTurnRequest(
            conversation = CoachChatConversation(id = "c1", timezone = "America/Sao_Paulo", messages = messages),
            snapshot = CoachContextSnapshot(
                date = "2026-12-23",
                timezone = "America/Sao_Paulo",
                athleteName = "Atleta Teste",
                stage = "Base",
            ),
            question = question,
        )

    private fun messageText(message: CloudMessage): String = when (message) {
        is CloudMessage.System -> message.content
        is CloudMessage.User -> message.content
        is CloudMessage.Assistant -> (message.content.orEmpty()) + message.toolCalls.joinToString { it.argumentsJson }
        is CloudMessage.Tool -> message.content
    }

    private fun call(id: String, name: String, arguments: String = "{}") =
        CoachLivreCloudToolCall(id = id, name = name, argumentsJson = arguments)

    private fun usage() = CoachLivreCloudUsage(
        promptTokens = 10,
        completionTokens = 5,
        promptCacheHitTokens = 2,
        promptCacheMissTokens = 8,
        totalTokens = 15,
    )

    private fun completed(
        text: String = "",
        calls: List<CoachLivreCloudToolCall> = emptyList(),
        finish: CoachLivreCloudFinishReason = if (calls.isEmpty()) {
            CoachLivreCloudFinishReason.STOP
        } else {
            CoachLivreCloudFinishReason.TOOL_CALLS
        },
        model: String = "deepseek-flash",
    ) = CoachLivreCloudRoundResult.Completed(
        text = text,
        toolCalls = calls,
        finishReason = finish,
        model = model,
        usage = usage(),
    )

    private fun failed(kind: DeepSeekLivreFailure, status: Int? = null, code: CoachLivreCloudErrorCode? = null) =
        CoachLivreCloudRoundResult.Failed(kind = kind, httpStatus = status, errorCode = code)

    private class FakeClient : CoachLivreCloudClient {
        val sent = mutableListOf<List<CloudMessage>>()
        val remainingMs = mutableListOf<Long>()
        private val queue = ArrayDeque<CoachLivreCloudRoundResult>()
        var gate: CompletableDeferred<Unit>? = null
        var entered: CompletableDeferred<Unit>? = null
        var onCancel: (() -> Unit)? = null
        var cancelCalls = 0
        var onSend: (
            suspend (
                List<CloudMessage>,
                Long,
                (CoachLivreCloudEvent) -> Unit,
            ) -> CoachLivreCloudRoundResult?
        )? =
            null

        fun enqueue(vararg results: CoachLivreCloudRoundResult) {
            results.forEach { queue.addLast(it) }
        }

        override suspend fun send(
            messages: List<CloudMessage>,
            remainingMs: Long,
            onEvent: (CoachLivreCloudEvent) -> Unit,
        ): CoachLivreCloudRoundResult {
            sent += messages
            this.remainingMs += remainingMs
            entered?.complete(Unit)
            onSend?.invoke(messages, remainingMs, onEvent)?.let { return it }
            gate?.await()
            val result = queue.removeFirstOrNull()
                ?: CoachLivreCloudRoundResult.Failed(DeepSeekLivreFailure.PROTOCOL)
            emitStreamed(result, onEvent)
            return result
        }

        private fun emitStreamed(result: CoachLivreCloudRoundResult, onEvent: (CoachLivreCloudEvent) -> Unit) {
            when (result) {
                is CoachLivreCloudRoundResult.Completed -> {
                    if (result.text.isNotEmpty()) onEvent(CoachLivreCloudEvent.TextDelta(result.text))
                    if (result.toolCalls.isNotEmpty()) onEvent(CoachLivreCloudEvent.ToolCalls(result.toolCalls))
                    onEvent(
                        CoachLivreCloudEvent.Done(
                            finishReason = result.finishReason,
                            model = result.model,
                            usage = result.usage,
                        ),
                    )
                }

                is CoachLivreCloudRoundResult.Failed -> {
                    if (result.kind == DeepSeekLivreFailure.REMOTE && result.errorCode != null) {
                        onEvent(CoachLivreCloudEvent.Error(result.errorCode))
                    }
                }
            }
        }

        override fun cancel() {
            cancelCalls++
            onCancel?.invoke()
        }
    }

    private class FakeGateway : CoachDataGateway {
        val executed = mutableListOf<String>()
        var activities: List<ActivitySummaryDto> = emptyList()
        var healthItems: List<DailyHealthDto> = emptyList()
        var healthMeta = GatewayMeta(count = 0)
        var chatItems: List<ChatTurnDto> = emptyList()
        var planResult: PlanResultDto = PlanResultDto()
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

        override suspend fun getHealth(query: HealthQuery): GatewayResult<List<DailyHealthDto>> =
            result("get_health", healthItems, healthMeta)

        override suspend fun getTrainingState(query: TrainingStateQuery): GatewayResult<TrainingStateDto?> =
            result("get_training_state", null, GatewayMeta(count = 0, available = false))

        override suspend fun getPlan(query: PlanQuery): GatewayResult<PlanResultDto> {
            val empty = planResult.plan == null && planResult.prescription == null
            return result("get_plan", planResult, GatewayMeta(count = if (empty) 0 else 1))
        }

        override suspend fun getTrainingHistory(query: TrainingHistoryQuery): GatewayResult<TrainingHistoryDto> =
            result("get_training_history", TrainingHistoryDto(), GatewayMeta(count = 0))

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

        override suspend fun searchActivities(query: SearchActivitiesQuery): GatewayResult<List<ActivitySummaryDto>> =
            result("search_activities", activities, GatewayMeta(count = activities.size))

        override suspend fun getActivity(query: ActivityQuery): GatewayResult<ActivityDetailDto?> =
            result("get_activity", null, GatewayMeta(count = 0, available = false))

        override suspend fun getActivitySeries(
            query: ActivitySeriesQuery,
        ): GatewayResult<List<ActivitySeriesBucketDto>?> =
            result("get_activity_series", emptyList(), GatewayMeta(count = 0))

        override suspend fun getChatHistory(query: ChatHistoryQuery): GatewayResult<List<ChatTurnDto>> =
            result("get_chat_history", chatItems, GatewayMeta(count = chatItems.size))

        override suspend fun getAppState(query: AppStateQuery): GatewayResult<AppStateDto> =
            result("get_app_state", AppStateDto(date = "2026-12-23", timezone = "UTC"), GatewayMeta(count = 1))
    }
}
