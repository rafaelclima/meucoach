package com.meucoach.app.coach.probe

import kotlinx.coroutines.runBlocking
import org.assertj.core.api.Assertions.assertThat
import org.json.JSONObject
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.nio.file.Files
import java.util.concurrent.atomic.AtomicInteger

/**
 * End-to-end offline test of the CP-01 runner (arms A and B) against a local
 * loopback fake DeepSeek server. Proves the request invariants, exact tool
 * call passback, streaming parser, scoring, cost/cache metrics, output files
 * outside the repository and absence of the token in any output/log. No
 * external network and no paid call.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class DeepSeekSpikeFakeServerTest {
    @Test
    fun `native arm runs tool loop with exact passback streaming and structural logs`() {
        runBlocking {
            val calls = AtomicInteger(0)
            val server = FakeHttpServer { body, _ ->
                val index = calls.getAndIncrement()
                assertThat(JSONObject(body).getJSONObject("thinking").getString("type")).isEqualTo("disabled")
                if (index == 0) {
                    FakeResponse(
                        200,
                        "text/event-stream",
                        sse(
                            listOf(
                                """{"model":"deepseek-flash","choices":[{"index":0,"delta":{"tool_calls":[""" +
                                    """{"index":0,"id":"call_test_1","type":"function","function":""" +
                                    """{"name":"search_activities","arguments":"{\"lim"}}]}}]}""",
                                """{"choices":[{"index":0,"delta":{"tool_calls":[{"index":0,"function":""" +
                                    """{"arguments":"it\":2}"}}]}}]}""",
                                """{"choices":[{"index":0,"delta":{},"finish_reason":"tool_calls"}],""" +
                                    """"usage":{"prompt_tokens":100,"completion_tokens":20,""" +
                                    """"prompt_cache_hit_tokens":30,"prompt_cache_miss_tokens":70,"total_tokens":120}}""",
                            ),
                        ),
                    )
                } else {
                    val request = JSONObject(body)
                    assertThat(request.getJSONArray("tools").length()).isEqualTo(15)
                    assertThat(request.getString("tool_choice")).isEqualTo("auto")
                    val messages = request.getJSONArray("messages")
                    val assistant = (0 until messages.length()).map { messages.getJSONObject(it) }
                        .last { it.optString("role") == "assistant" && it.has("tool_calls") }
                    val toolCall = assistant.getJSONArray("tool_calls").getJSONObject(0)
                    assertThat(toolCall.getString("id")).isEqualTo("call_test_1")
                    assertThat(toolCall.getJSONObject("function").getString("arguments")).isEqualTo("""{"limit":2}""")
                    val toolMessage = (0 until messages.length()).map { messages.getJSONObject(it) }
                        .last { it.optString("role") == "tool" }
                    assertThat(toolMessage.getString("tool_call_id")).isEqualTo("call_test_1")
                    assertThat(toolMessage.getString("content")).contains("search_activities")
                    FakeResponse(
                        200,
                        "text/event-stream",
                        sse(
                            listOf(
                                """{"model":"deepseek-flash","choices":[{"index":0,"delta":""" +
                                    """{"content":"Na esteira, "}}]}""",
                                """{"choices":[{"index":0,"delta":""" +
                                    """{"content":"5 km em 25 minutos, pace 5:00/km."}}]}""",
                                """{"choices":[{"index":0,"delta":{},"finish_reason":"stop"}],""" +
                                    """"usage":{"prompt_tokens":150,"completion_tokens":30,""" +
                                    """"prompt_cache_hit_tokens":120,"prompt_cache_miss_tokens":30,"total_tokens":180}}""",
                            ),
                        ),
                    )
                }
            }
            server.start()
            val outDir = Files.createTempDirectory("deepseek-spike-b").toFile()
            try {
                val settings = DeepSeekSpikeSettings(
                    arm = "B",
                    subset = "S1",
                    runs = 1,
                    anchorReruns = 0,
                    runId = "test-b",
                    outDir = outDir,
                    baseUrl = "http://127.0.0.1:${server.port}/chat/completions",
                    maxOutputTokens = 500,
                )
                val logs = mutableListOf<String>()
                val results = DeepSeekSpikeRunner.run(settings, "test-secret-token") { logs += it }
                assertThat(results).hasSize(1)
                val result = results.single()
                assertThat(result.status).isEqualTo("ok")
                assertThat(result.errorClass).isNull()
                assertThat(result.roundCount).isEqualTo(2)
                assertThat(result.verdict).isEqualTo("clean")
                assertThat(result.toolRulesPassed).isTrue()
                assertThat(result.executedCalls.single().tool).isEqualTo("search_activities")
                assertThat(result.executedCalls.single().limit).isEqualTo(2)
                assertThat(result.attemptedCalls.single().valid).isTrue()
                assertThat(result.promptTokens).isEqualTo(250)
                assertThat(result.completionTokens).isEqualTo(50)
                assertThat(result.cacheHitTokens).isEqualTo(150)
                assertThat(result.cacheMissTokens).isEqualTo(100)
                assertThat(result.costUsd).isNotNull()
                assertThat(result.ttftMs).isNotNull()
                assertThat(result.factsTruncated).isTrue()
                assertThat(result.historyIncluded).isEqualTo(0)
                assertThat(server.requests).hasSize(2)
                val firstBody = JSONObject(server.requests[0].body)
                assertThat(firstBody.getInt("max_tokens")).isEqualTo(500)
                assertThat(firstBody.has("top_p")).isFalse()
                assertThat(firstBody.getJSONObject("stream_options").getBoolean("include_usage")).isTrue()
                assertThat(firstBody.getJSONArray("tools").length()).isEqualTo(15)
                val resultsFile = File(outDir, "results-test-b-B.jsonl")
                val summaryFile = File(outDir, "summary-test-b-B.json")
                assertThat(resultsFile.exists()).isTrue()
                assertThat(summaryFile.exists()).isTrue()
                val allOutputs = outDir.walkTopDown().filter { it.isFile }.joinToString("\n") { it.readText() }
                assertThat(allOutputs).doesNotContain("test-secret-token")
                assertThat(allOutputs).doesNotContain("Autorization")
                assertThat(logs.joinToString("\n")).doesNotContain("test-secret-token")
                assertThat(logs.joinToString("\n")).doesNotContain("Na esteira")
                assertThat(logs.joinToString("\n")).doesNotContain("5 km em 25 minutos")
                val summary = JSONObject(summaryFile.readText())
                assertThat(summary.getJSONObject("gates").getJSONObject("toolCalling").getBoolean("pass")).isTrue()
                assertThat(summary.getJSONObject("gates").getJSONObject("quality").getBoolean("pass")).isFalse()
            } finally {
                server.close()
                outDir.deleteRecursively()
            }
        }
    }

    @Test
    fun `two-pass arm plugs real engine into HTTP backend and produces Done and TTFT`() {
        runBlocking {
            val plannerCalls = AtomicInteger(0)
            val server = FakeHttpServer { body, _ ->
                val request = JSONObject(body)
                if (request.has("response_format")) {
                    val index = plannerCalls.getAndIncrement()
                    val content = if (index == 0) {
                        """{"calls":[{"tool":"search_activities","arguments":{"limit":2}}]}"""
                    } else {
                        """{"calls":[]}"""
                    }
                    FakeResponse(
                        200,
                        "application/json",
                        JSONObject()
                            .put("model", "deepseek-flash")
                            .put(
                                "choices",
                                org.json.JSONArray().put(
                                    JSONObject()
                                        .put("index", 0)
                                        .put("finish_reason", "stop")
                                        .put(
                                            "message",
                                            JSONObject().put("role", "assistant").put("content", content),
                                        ),
                                ),
                            )
                            .put(
                                "usage",
                                JSONObject()
                                    .put("prompt_tokens", 80)
                                    .put("completion_tokens", 10)
                                    .put("total_tokens", 90)
                                    .put("prompt_cache_hit_tokens", 10)
                                    .put("prompt_cache_miss_tokens", 70),
                            ).toString(),
                    )
                } else {
                    assertThat(request.getBoolean("stream")).isTrue()
                    assertThat(request.has("tools")).isFalse()
                    FakeResponse(
                        200,
                        "text/event-stream",
                        sse(
                            listOf(
                                """{"model":"deepseek-flash","choices":[{"index":0,"delta":""" +
                                    """{"content":"Na esteira, "}}]}""",
                                """{"choices":[{"index":0,"delta":""" +
                                    """{"content":"5 km em 25 minutos, pace 5:00/km."}}]}""",
                                """{"choices":[{"index":0,"delta":{},"finish_reason":"stop"}],""" +
                                    """"usage":{"prompt_tokens":90,"completion_tokens":20,""" +
                                    """"prompt_cache_hit_tokens":40,"prompt_cache_miss_tokens":50,"total_tokens":110}}""",
                            ),
                        ),
                    )
                }
            }
            server.start()
            val outDir = Files.createTempDirectory("deepseek-spike-a").toFile()
            try {
                val settings = DeepSeekSpikeSettings(
                    arm = "A",
                    subset = "S1",
                    runs = 1,
                    anchorReruns = 0,
                    runId = "test-a",
                    outDir = outDir,
                    baseUrl = "http://127.0.0.1:${server.port}/chat/completions",
                )
                val results = DeepSeekSpikeRunner.run(settings, "test-secret-token")
                val result = results.single()
                assertThat(result.status).isEqualTo("ok")
                assertThat(result.roundCount).isEqualTo(3)
                assertThat(result.verdict).isEqualTo("clean")
                assertThat(result.toolRulesPassed).isTrue()
                assertThat(result.executedCalls.single().tool).isEqualTo("search_activities")
                assertThat(result.ttftMs).isNotNull()
                assertThat(result.attemptedCalls).hasSize(1)
                assertThat(result.attemptedCalls.single().valid).isTrue()
                assertThat(server.requests).hasSize(3)
                val plannerBody = JSONObject(server.requests[0].body)
                assertThat(plannerBody.has("tools")).isFalse()
                assertThat(plannerBody.getJSONObject("thinking").getString("type")).isEqualTo("disabled")
                assertThat(plannerBody.getInt("max_tokens")).isEqualTo(256)
                assertThat(plannerBody.getDouble("temperature")).isEqualTo(0.0)
                assertThat(plannerBody.has("top_p")).isFalse()
                val speakerBody = JSONObject(server.requests[2].body)
                assertThat(speakerBody.getInt("max_tokens")).isEqualTo(800)
                assertThat(speakerBody.getDouble("temperature")).isEqualTo(0.6)
                assertThat(speakerBody.has("top_p")).isFalse()
                val allOutputs = outDir.walkTopDown().filter { it.isFile }.joinToString("\n") { it.readText() }
                assertThat(allOutputs).doesNotContain("test-secret-token")
            } finally {
                server.close()
                outDir.deleteRecursively()
            }
        }
    }

    private fun sse(chunks: List<String>): String = chunks.joinToString("") { "data: $it\n\n" } + "data: [DONE]\n\n"
}
