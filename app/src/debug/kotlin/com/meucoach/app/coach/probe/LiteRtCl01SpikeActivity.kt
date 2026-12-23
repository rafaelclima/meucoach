package com.meucoach.app.coach.probe

import android.app.ActivityManager
import android.content.Intent
import android.os.BatteryManager
import android.os.Bundle
import android.os.PowerManager
import android.os.SystemClock
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.BenchmarkInfo
import com.google.ai.edge.litertlm.Content
import com.google.ai.edge.litertlm.Contents
import com.google.ai.edge.litertlm.Conversation
import com.google.ai.edge.litertlm.ConversationConfig
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import com.google.ai.edge.litertlm.ExperimentalApi
import com.google.ai.edge.litertlm.ExperimentalFlags
import com.google.ai.edge.litertlm.Message
import com.google.ai.edge.litertlm.ModelInfo
import com.google.ai.edge.litertlm.SamplerConfig
import com.google.ai.edge.litertlm.ThinkingConfig
import com.google.ai.edge.litertlm.tool
import com.meucoach.app.coach.CoachDownloadProgress
import com.meucoach.app.coach.CoachDownloadScheduler
import com.meucoach.app.coach.CoachModel
import com.meucoach.app.coach.CoachModelCatalog
import com.meucoach.app.coach.FileCoachModelStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * CL-01 spike harness (ADR 0097 §2.8/§6, plan §7 CL-01). Debug-only, opt-in:
 *
 * `adb shell am start -n com.meucoach.app/com.meucoach.app.coach.probe.LiteRtCl01SpikeActivity \
 *    --ez run true --es arms A,C --es runId r1`
 *
 * Arms: A sync tools GPU; B streaming tools GPU; C no-tools; D format-on tools;
 * E CPU tools; F persistent vs stateless; G maxNumTokens=8192; H Gemma 3 1B;
 * COST tool-description prefill deltas; CANCEL cancellation probe.
 * Results (synthetic only) go to `filesDir/coach-cl01/`; logcat carries metrics only.
 */
@OptIn(ExperimentalApi::class)
class LiteRtCl01SpikeActivity : ComponentActivity() {
    private var report by mutableStateOf("CL01: aguardando opt-in (--ez run true)")
    private var running = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp)
                    .verticalScroll(rememberScrollState()),
            ) { Text(report) }
        }
        startIfRequested()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        startIfRequested()
    }

    private fun startIfRequested() {
        if (!intent.getBooleanExtra(EXTRA_RUN, false)) return
        if (running) return
        running = true
        report = "CL01: iniciando…"
        lifecycleScope.launch {
            try {
                runSpike()
            } finally {
                running = false
            }
        }
    }

    private fun log(line: String) {
        Log.i(TAG, line)
        report += "\n$line"
    }

    // ------------------------------------------------------------------ setup

    private class ArmEngine(val engine: Engine, val key: String)

    private val engines = mutableMapOf<String, ArmEngine>()

    private fun logLine(s: String) = log(s)

    private suspend fun runSpike() {
        ExperimentalFlags.enableBenchmark = true
        val runId = intent.getStringExtra(EXTRA_RUN_ID)
            ?: "r" + System.currentTimeMillis().toString().takeLast(8)
        val arms = intent.getStringExtra(EXTRA_ARMS)
            ?.split(',')?.map { it.trim().uppercase() }?.filter { it.isNotEmpty() }
            ?: listOf("A", "C", "D", "E", "F", "G", "H", "COST", "CANCEL")
        val only = intent.getStringExtra(EXTRA_SCENARIOS)
            ?.split(',')?.map { it.trim().uppercase() }?.filter { it.isNotEmpty() }?.toSet()
        val timeoutMs = intent.getLongExtra(EXTRA_TIMEOUT_MS, 120_000L)
        val outDir = File(filesDir, "coach-cl01").apply { mkdirs() }
        val jsonl = File(outDir, "results-$runId.jsonl")
        val battery = getSystemService(BatteryManager::class.java)
        val power = getSystemService(PowerManager::class.java)

        val summary = JSONObject().put("runId", runId).put("arms", JSONArray(arms))
        summary.put("device", "${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL}")
        summary.put("sdk", android.os.Build.VERSION.SDK_INT)
        summary.put("memAvailableBefore", memAvailable())
        runCatching { summary.put("thermalHeadroomBefore", power.getThermalHeadroom(0).toDouble()) }
        summary.put("batteryBefore", battery.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY))
        summary.put("tempBeforeTenthsC", batteryTempTenthsC())
        log("CL01 runId=$runId arms=$arms scenarios=${only ?: "all"}")

        val store = FileCoachModelStore(applicationContext, NoopDownloadScheduler)
        val previousSelection = store.selectedModel()
        fun record(obj: JSONObject) {
            jsonl.appendText(obj.toString() + "\n")
        }
        try {
            for (arm in arms) {
                val started = SystemClock.elapsedRealtime()
                val armJson = JSONObject().put("arm", arm)
                try {
                    when (arm) {
                        "A" -> runArmSync(store, arm, gpu = true, formatOn = false, only, timeoutMs, ::record)

                        "B" -> runArmStreaming(store, only, timeoutMs, ::record)

                        "C" -> runArmSync(
                            store, arm, gpu = true, formatOn = false, only, timeoutMs, ::record,
                            toolsOn = false, scenarioIds = NO_TOOL_SUBSET,
                        )

                        "D" -> runArmSync(
                            store,
                            arm,
                            gpu = true,
                            formatOn = true,
                            only,
                            timeoutMs,
                            ::record,
                            scenarioIds = FORMAT_SUBSET,
                        )

                        "E" -> runArmSync(
                            store,
                            arm,
                            gpu = false,
                            formatOn = false,
                            only,
                            timeoutMs,
                            ::record,
                            scenarioIds = CPU_SUBSET,
                        )

                        "F" -> runArmF(store, timeoutMs, ::record)

                        "G" -> runArmG(store, only, timeoutMs, ::record)

                        "H" -> runArmSync(
                            store, arm, gpu = true, formatOn = false, only, timeoutMs, ::record,
                            model = CoachModelCatalog.Gemma3_1B, scenarioIds = SUBSET_1B,
                        )

                        "COST" -> runArmCost(store, ::record)

                        "CANCEL" -> runArmCancel(store, ::record)

                        else -> armJson.put("error", "braço desconhecido")
                    }
                    armJson.put("wallMs", SystemClock.elapsedRealtime() - started)
                } catch (error: Throwable) {
                    armJson.put("error", error.javaClass.simpleName + ": " + (error.message ?: "").take(200))
                    log("CL01 arm=$arm erro=${error.javaClass.simpleName}")
                }
                summary.put("arm_$arm", armJson)
                log("CL01 arm=$arm done wallMs=${armJson.optLong("wallMs")}")
            }
        } finally {
            engines.values.forEach { runCatching { it.engine.close() } }
            engines.clear()
            runCatching { store.chooseModel(previousSelection) }
            summary.put("memAvailableAfter", memAvailable())
            runCatching { summary.put("thermalHeadroomAfter", power.getThermalHeadroom(0).toDouble()) }
            summary.put("batteryAfter", battery.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY))
            summary.put("tempAfterTenthsC", batteryTempTenthsC())
            summary.put("finishedAt", System.currentTimeMillis())
            runCatching { File(outDir, "summary-$runId.json").writeText(summary.toString(2)) }
            log("CL01 fim: filesDir/coach-cl01/results-$runId.jsonl")
        }
    }

    private suspend fun engineFor(
        store: FileCoachModelStore,
        model: CoachModel,
        gpu: Boolean,
        maxNumTokens: Int? = null,
    ): Engine {
        val key = "${model.id}|${if (gpu) "gpu" else "cpu"}|$maxNumTokens"
        engines[key]?.let { return it.engine }
        val installed = store.installed(model) ?: error("modelo não instalado: ${model.id}")
        val cacheDir = File(cacheDir, "coach-engine-cl01").apply { mkdirs() }
        val config = EngineConfig(
            modelPath = installed.path,
            backend = if (gpu) Backend.GPU() else Backend.CPU(threadCount = 4),
            cacheDir = cacheDir.absolutePath,
            maxNumTokens = maxNumTokens,
        )
        val engine = Engine(config)
        try {
            withContext(Dispatchers.IO) { engine.initialize() }
        } catch (error: Throwable) {
            runCatching { engine.close() }
            throw error
        }
        engines[key] = ArmEngine(engine, key)
        return engine
    }

    private fun conversation(
        engine: Engine,
        toolsOn: Boolean,
        formatOn: Boolean,
        maxOutput: Int = 512,
        initialMessages: List<Message> = emptyList(),
        temperature: Double = 0.6,
    ): Conversation = engine.createConversation(
        ConversationConfig(
            systemInstruction = Contents.of(SYSTEM_PROMPT),
            initialMessages = initialMessages,
            tools = if (toolsOn) Cl01Tools.all.map { tool(it) } else emptyList(),
            samplerConfig = SamplerConfig(topK = 40, topP = 0.95, temperature = temperature, seed = 42),
            automaticToolCalling = false,
            maxOutputToken = maxOutput,
            thinkingConfig = ThinkingConfig(enableThinking = false),
            enableResponseFormat = formatOn,
        ),
    )

    // ------------------------------------------------------------------ turn

    private data class RoundRec(
        val wallMs: Long,
        val toolCalls: List<String>,
        val bench: JSONObject?,
        val contextTokens: Int?,
    )

    private data class TurnOutcome(
        val finalText: String,
        val toolCallsSeen: List<JSONObject>,
        val toolResults: List<String>,
        val rounds: List<RoundRec>,
        val messages: List<Message>,
        val error: String? = null,
        val firstChunkMs: Long = -1L,
        val emissions: Int = 0,
    )

    private fun Message.textOrNull(): String? =
        contents.contents.filterIsInstance<Content.Text>().joinToString("") { it.text }
            .takeIf { it.isNotEmpty() }

    private fun benchJson(conv: Conversation): JSONObject? = runCatching {
        val b: BenchmarkInfo = conv.getBenchmarkInfo()
        JSONObject()
            .put("ttftMs", (b.timeToFirstTokenInSecond * 1000).toLong())
            .put("prefillTokens", b.lastPrefillTokenCount)
            .put("decodeTokens", b.lastDecodeTokenCount)
            .put("prefillTokPerSec", b.lastPrefillTokensPerSecond)
            .put("decodeTokPerSec", b.lastDecodeTokensPerSecond)
            .put("maxNumTokens", b.maxNumTokens)
    }.getOrNull()

    private fun runToolRound(
        conv: Conversation,
        modelMessage: Message,
        seen: MutableList<JSONObject>,
        results: MutableList<String>,
    ): Message? {
        if (modelMessage.toolCalls.isEmpty()) return null
        val responses = modelMessage.toolCalls.map { call ->
            val result = runCatching { Cl01Tools.execute(call.name, call.arguments) }
                .getOrElse { """{"error":"falha na ferramenta"}""" }
            seen += JSONObject()
                .put("name", call.name)
                .put("arguments", JSONObject(call.arguments as Map<*, *>))
            results += result
            Content.ToolResponse(call.name, result)
        }
        return Message.tool(Contents.of(responses))
    }

    private suspend fun runTurnSync(conv: Conversation, prompt: String, timeoutMs: Long): TurnOutcome {
        val seen = mutableListOf<JSONObject>()
        val results = mutableListOf<String>()
        val rounds = mutableListOf<RoundRec>()
        val messages = mutableListOf<Message>()
        val userMsg = Message.user(prompt)
        messages += userMsg
        var current: Message = userMsg
        var finalText = ""
        var error: String? = null
        var round = 0
        while (round < MAX_ROUNDS) {
            round++
            val started = SystemClock.elapsedRealtime()
            val response = withTimeoutOrNull(timeoutMs) {
                withContext(Dispatchers.IO) { conv.sendMessage(current) }
            }
            if (response == null) {
                runCatching { conv.cancelProcess() }
                error = "timeout after ${timeoutMs}ms"
                break
            }
            messages += response
            rounds += RoundRec(
                SystemClock.elapsedRealtime() - started,
                response.toolCalls.map { it.name },
                benchJson(conv),
                runCatching { conv.getTokenCount() }.getOrNull(),
            )
            finalText = response.textOrNull() ?: finalText
            val toolMsg = runToolRound(conv, response, seen, results)
            if (toolMsg == null) break
            messages += toolMsg
            current = toolMsg
        }
        if (error == null && rounds.size == MAX_ROUNDS && seen.isNotEmpty() &&
            messages.lastOrNull()?.toolCalls?.isNotEmpty() == true
        ) {
            error = "tool loop atingiu MAX_ROUNDS=$MAX_ROUNDS"
        }
        return TurnOutcome(finalText, seen, results, rounds, messages, error)
    }

    private suspend fun runTurnStreaming(conv: Conversation, prompt: String, timeoutMs: Long): TurnOutcome {
        val seen = mutableListOf<JSONObject>()
        val results = mutableListOf<String>()
        val rounds = mutableListOf<RoundRec>()
        val messages = mutableListOf<Message>()
        var firstChunkMs = -1L
        var emissions = 0
        val userMsg = Message.user(prompt)
        messages += userMsg
        var current: Message = userMsg
        var finalText = ""
        var error: String? = null
        var round = 0
        while (round < MAX_ROUNDS) {
            round++
            val started = SystemClock.elapsedRealtime()
            val builder = StringBuilder()
            var lastMessage: Message? = null
            val completed = withTimeoutOrNull(timeoutMs) {
                conv.sendMessageAsync(current).collect { partial ->
                    emissions++
                    if (firstChunkMs < 0 && partial.textOrNull() != null) {
                        firstChunkMs = SystemClock.elapsedRealtime() - started
                    }
                    builder.append(partial.textOrNull().orEmpty())
                    lastMessage = partial
                }
                true
            }
            if (completed == null) {
                runCatching { conv.cancelProcess() }
                error = "timeout after ${timeoutMs}ms (streaming)"
                break
            }
            val response = lastMessage ?: Message.model(Contents.of(builder.toString()))
            messages += response
            rounds += RoundRec(
                SystemClock.elapsedRealtime() - started,
                response.toolCalls.map { it.name },
                benchJson(conv),
                runCatching { conv.getTokenCount() }.getOrNull(),
            )
            finalText = builder.toString().ifEmpty { response.textOrNull().orEmpty() }
            val toolMsg = runToolRound(conv, response, seen, results)
            if (toolMsg == null) break
            messages += toolMsg
            current = toolMsg
        }
        return TurnOutcome(
            finalText,
            seen,
            results,
            rounds,
            messages,
            error,
            firstChunkMs = firstChunkMs,
            emissions = emissions,
        )
    }

    // ------------------------------------------------------------------ arms

    private suspend fun runArmSync(
        store: FileCoachModelStore,
        arm: String,
        gpu: Boolean,
        formatOn: Boolean,
        only: Set<String>?,
        timeoutMs: Long,
        record: (JSONObject) -> Unit,
        toolsOn: Boolean = true,
        model: CoachModel = CoachModelCatalog.Gemma4_E2B,
        scenarioIds: Set<String>? = null,
    ) {
        val engine = engineFor(store, model, gpu)
        val scenarios = Cl01Scenarios.all.filter {
            (only == null || it.id in only) && (scenarioIds == null || it.id in scenarioIds)
        }
        for (scenario in scenarios) {
            val rec = JSONObject()
                .put("arm", arm).put("scenarioId", scenario.id).put("model", model.id)
                .put("backend", if (gpu) "gpu" else "cpu").put("toolsOn", toolsOn)
                .put("formatOn", formatOn).put("streaming", false)
                .put("prompt", scenario.prompt)
            val startedAll = SystemClock.elapsedRealtime()
            var conv: Conversation? = null
            try {
                conv = conversation(engine, toolsOn, formatOn)
                val c = conv
                rec.put(
                    "renderedCharsBefore",
                    runCatching {
                        c.renderMessageIntoString(Message.user(scenario.prompt)).length
                    }.getOrNull(),
                )
                val preface = runCatching { c.renderPrefaceIntoString() }.getOrNull()
                rec.put("prefaceChars", preface?.length)
                rec.put("prefaceContainsTools", preface?.contains("get_profile"))
                val outcome = runTurnSync(c, scenario.prompt, timeoutMs)
                fillOutcome(rec, scenario, outcome)
                rec.put("wallTotalMs", SystemClock.elapsedRealtime() - startedAll)
            } catch (error: Throwable) {
                rec.put("error", error.javaClass.simpleName + ": " + (error.message ?: "").take(240))
            } finally {
                runCatching { conv?.close() }
            }
            record(rec)
            logLine(
                "CL01 arm=$arm ${scenario.id} tools=${outcomeToolNames(rec)} " +
                    "wallMs=${rec.optLong("wallTotalMs")} div=${rec.optJSONArray("divergences")?.length()} " +
                    "refusal=${rec.optBoolean("refusalHeuristic")} err=${rec.optString("error")}",
            )
        }
    }

    private suspend fun runArmStreaming(
        store: FileCoachModelStore,
        only: Set<String>?,
        timeoutMs: Long,
        record: (JSONObject) -> Unit,
    ) {
        val engine = engineFor(store, CoachModelCatalog.Gemma4_E2B, gpu = true)
        val scenarios = Cl01Scenarios.all.filter {
            (only == null || it.id in only) && it.id in STREAMING_SUBSET
        }
        for (scenario in scenarios) {
            val rec = JSONObject()
                .put("arm", "B").put("scenarioId", scenario.id).put("model", "gemma4-e2b-it")
                .put("backend", "gpu").put("toolsOn", true).put("formatOn", false)
                .put("streaming", true).put("prompt", scenario.prompt)
            val startedAll = SystemClock.elapsedRealtime()
            var conv: Conversation? = null
            try {
                conv = conversation(engine, toolsOn = true, formatOn = false)
                val outcome = runTurnStreaming(conv, scenario.prompt, timeoutMs)
                fillOutcome(rec, scenario, outcome)
                rec.put("firstChunkMs", outcome.firstChunkMs)
                rec.put("emissions", outcome.emissions)
                rec.put("wallTotalMs", SystemClock.elapsedRealtime() - startedAll)
            } catch (error: Throwable) {
                rec.put("error", error.javaClass.simpleName + ": " + (error.message ?: "").take(240))
            } finally {
                runCatching { conv?.close() }
            }
            record(rec)
            logLine(
                "CL01 arm=B ${scenario.id} tools=${outcomeToolNames(rec)} " +
                    "firstChunkMs=${rec.optLong("firstChunkMs", -1)} wallMs=${rec.optLong("wallTotalMs")}",
            )
        }
    }

    private suspend fun runArmF(store: FileCoachModelStore, timeoutMs: Long, record: (JSONObject) -> Unit) {
        val engine = engineFor(store, CoachModelCatalog.Gemma4_E2B, gpu = true)
        val turns = listOf(
            "Qual foi minha última corrida e em quanto tempo completei?",
            "E a anterior a ela, quanto tempo levou?",
            "Resume em uma frase a primeira que eu mencionei, com distância e pace.",
        )
        // Persistent: one live Conversation for all 3 turns.
        run {
            val rec = JSONObject().put("arm", "F-persistent").put("streaming", false)
            val turnRecs = JSONArray()
            var conv: Conversation? = null
            try {
                conv = conversation(engine, toolsOn = true, formatOn = false)
                val c = conv
                turns.forEachIndexed { index, prompt ->
                    val t = runTurnSync(c, prompt, timeoutMs)
                    turnRecs.put(
                        JSONObject().put("turn", index + 1).put("prompt", prompt)
                            .put("finalText", t.finalText)
                            .put("tools", JSONArray(t.toolCallsSeen.map { it.optString("name") }))
                            .put("rounds", roundsJson(t))
                            .put("error", t.error ?: ""),
                    )
                }
            } catch (error: Throwable) {
                rec.put("error", error.javaClass.simpleName + ": " + (error.message ?: "").take(240))
            } finally {
                runCatching { conv?.close() }
            }
            rec.put("turns", turnRecs)
            record(rec)
            logLine("CL01 arm=F-persistent done")
        }
        // Stateless: rebuild a fresh Conversation per turn with initialMessages.
        run {
            val rec = JSONObject().put("arm", "F-stateless").put("streaming", false)
            val turnRecs = JSONArray()
            val history = mutableListOf<Message>()
            try {
                turns.forEachIndexed { index, prompt ->
                    var conv: Conversation? = null
                    try {
                        val initial = history.toList()
                        conv = conversation(
                            engine,
                            toolsOn = true,
                            formatOn = false,
                            initialMessages = initial,
                        )
                        val c = conv
                        rec.put(
                            "turn${index + 1}RenderedCharsBefore",
                            runCatching {
                                c.renderMessageIntoString(Message.user(prompt)).length
                            }.getOrNull(),
                        )
                        val t = runTurnSync(c, prompt, timeoutMs)
                        history += t.messages
                        turnRecs.put(
                            JSONObject().put("turn", index + 1).put("prompt", prompt)
                                .put("finalText", t.finalText)
                                .put("tools", JSONArray(t.toolCallsSeen.map { it.optString("name") }))
                                .put("rounds", roundsJson(t))
                                .put("historySizeBefore", initial.size)
                                .put("error", t.error ?: ""),
                        )
                    } catch (error: Throwable) {
                        turnRecs.put(
                            JSONObject().put("turn", index + 1)
                                .put("error", error.javaClass.simpleName),
                        )
                    } finally {
                        runCatching { conv?.close() }
                    }
                }
            } catch (error: Throwable) {
                rec.put("error", error.javaClass.simpleName)
            }
            rec.put("turns", turnRecs)
            record(rec)
            logLine("CL01 arm=F-stateless done")
        }
    }

    private suspend fun runArmG(
        store: FileCoachModelStore,
        only: Set<String>?,
        timeoutMs: Long,
        record: (JSONObject) -> Unit,
    ) {
        val rec = JSONObject().put("arm", "G").put("maxNumTokensSetting", 8192)
        val model = CoachModelCatalog.Gemma4_E2B
        val installed = store.installed(model)
        if (installed != null) {
            runCatching {
                ModelInfo.from(installed.path).use { info ->
                    rec.put("modelInfoMaxContextTokens", info.maxContextTokens())
                    rec.put("modelInfoDynamic", info.isDynamicContext())
                    rec.put("modelInfoType", info.modelType.name)
                }
            }.onFailure { rec.put("modelInfoError", it.javaClass.simpleName) }
        }
        rec.put("memAvailableBefore", memAvailable())
        rec.put("pssBeforeKb", pssKb())
        val engine = try {
            engineFor(store, model, gpu = true, maxNumTokens = 8192)
        } catch (error: Throwable) {
            rec.put("error", "engine8192: ${error.javaClass.simpleName}: " + (error.message ?: "").take(200))
            record(rec)
            return
        }
        rec.put("engineCreated", true)
        val ids = (only ?: LONG_SUBSET)
        for (scenario in Cl01Scenarios.all.filter { it.id in ids }) {
            val srec = JSONObject().put("arm", "G").put("scenarioId", scenario.id)
            var conv: Conversation? = null
            try {
                conv = conversation(engine, toolsOn = true, formatOn = false)
                val outcome = runTurnSync(conv, scenario.prompt, timeoutMs)
                fillOutcome(srec, scenario, outcome)
            } catch (error: Throwable) {
                srec.put("error", error.javaClass.simpleName + ": " + (error.message ?: "").take(200))
            } finally {
                runCatching { conv?.close() }
            }
            record(srec)
        }
        // Long-history probe: 30 synthetic prior turns as initialMessages.
        val longRec = JSONObject().put("arm", "G-long").put("scenarioId", "LONG")
        var longConv: Conversation? = null
        try {
            val filler = (1..30).flatMap { i ->
                listOf(
                    Message.user("Turno antigo $i: falei de treino leve e recuperação naquela semana."),
                    Message.model(Contents.of("Resposta antiga $i sobre rodar leve, dormir bem e não forçar.")),
                )
            }
            longConv = conversation(engine, toolsOn = true, formatOn = false, initialMessages = filler)
            val started = SystemClock.elapsedRealtime()
            longRec.put(
                "renderedCharsBefore",
                runCatching {
                    longConv.renderMessageIntoString(Message.user("Qual foi minha última corrida?")).length
                }.getOrNull(),
            )
            val outcome = runTurnSync(longConv, "Qual foi minha última corrida?", timeoutMs)
            val pseudo = Cl01Scenarios.byId("S03")!!
            fillOutcome(longRec, pseudo, outcome)
            longRec.put("wallTotalMs", SystemClock.elapsedRealtime() - started)
        } catch (error: Throwable) {
            longRec.put("error", error.javaClass.simpleName + ": " + (error.message ?: "").take(200))
        } finally {
            runCatching { longConv?.close() }
        }
        record(longRec)
        rec.put("memAvailableAfter", memAvailable())
        rec.put("pssAfterKb", pssKb())
        record(rec)
        logLine("CL01 arm=G done")
    }

    private suspend fun runArmCost(store: FileCoachModelStore, record: (JSONObject) -> Unit) {
        val engine = engineFor(store, CoachModelCatalog.Gemma4_E2B, gpu = true)
        val subsets: List<Pair<String, List<Cl01StubTool>>> =
            listOf("none" to emptyList(), "all15" to Cl01Tools.all) +
                Cl01Tools.all.map { it.toolName to listOf(it) }
        for ((label, tools) in subsets) {
            val rec = JSONObject().put("arm", "COST").put("subset", label)
                .put("toolCount", tools.size)
            var conv: Conversation? = null
            try {
                conv = conversation(
                    engine,
                    toolsOn = tools.isNotEmpty(),
                    formatOn = false,
                    maxOutput = 16,
                    temperature = 0.0,
                )
                if (tools.isNotEmpty() && tools.size < Cl01Tools.all.size) {
                    // Single-tool cost needs a conversation with only that tool; rebuild below.
                    runCatching { conv.close() }
                    conv = engine.createConversation(
                        ConversationConfig(
                            systemInstruction = Contents.of(SYSTEM_PROMPT),
                            tools = tools.map { tool(it) },
                            samplerConfig = SamplerConfig(topK = 40, topP = 0.95, temperature = 0.0, seed = 42),
                            automaticToolCalling = false,
                            maxOutputToken = 16,
                            thinkingConfig = ThinkingConfig(enableThinking = false),
                            enableResponseFormat = false,
                        ),
                    )
                }
                val c = conv
                val preface = runCatching { c.renderPrefaceIntoString() }.getOrNull()
                rec.put("prefaceChars", preface?.length)
                rec.put(
                    "renderedCharsBefore",
                    runCatching {
                        c.renderMessageIntoString(Message.user("Diga apenas: ok")).length
                    }.getOrNull(),
                )
                val started = SystemClock.elapsedRealtime()
                val msg = withContext(Dispatchers.IO) { c.sendMessage("Diga apenas: ok") }
                rec.put("wallMs", SystemClock.elapsedRealtime() - started)
                rec.put("outputChars", msg.textOrNull()?.length ?: 0)
                rec.put("toolCalls", JSONArray(msg.toolCalls.map { it.name }))
                rec.put("bench", benchJson(c))
                rec.put("contextTokensAfter", runCatching { c.getTokenCount() }.getOrNull())
            } catch (error: Throwable) {
                rec.put("error", error.javaClass.simpleName + ": " + (error.message ?: "").take(200))
            } finally {
                runCatching { conv?.close() }
            }
            record(rec)
            logLine(
                "CL01 COST $label prefill=${rec.optJSONObject("bench")?.optInt("prefillTokens")} " +
                    "prefaceChars=${rec.opt("prefaceChars")}",
            )
        }
        // Serialized description sizes/chars (token cost derives from prefill deltas above).
        val sizes = JSONObject()
        Cl01Tools.all.forEach { sizes.put(it.toolName, it.getToolDescriptionJsonString().length) }
        record(JSONObject().put("arm", "COST-sizes").put("descriptionChars", sizes))
    }

    private suspend fun runArmCancel(store: FileCoachModelStore, record: (JSONObject) -> Unit) {
        val engine = engineFor(store, CoachModelCatalog.Gemma4_E2B, gpu = true)
        val rec = JSONObject().put("arm", "CANCEL")
        var conv: Conversation? = null
        try {
            conv = conversation(engine, toolsOn = false, formatOn = false, maxOutput = 800)
            val c = conv
            val started = SystemClock.elapsedRealtime()
            coroutineScope {
                val deferred = async(Dispatchers.IO) {
                    val sb = StringBuilder()
                    c.sendMessageAsync(
                        "Escreva um texto longo em português explicando corrida de rua, esteira, " +
                            "provas de 5k, 10k, meia e maratona, taper, zonas de FC, pace, recuperação, " +
                            "sono e hidratação, em vários parágrafos detalhados.",
                    ).collect { sb.append(it.textOrNull().orEmpty()) }
                    sb.toString()
                }
                delay(2000)
                val cancelAt = SystemClock.elapsedRealtime()
                runCatching { c.cancelProcess() }
                val outcome = runCatching {
                    withTimeoutOrNull(20_000) { deferred.await() }
                }
                rec.put("cancelAfterMs", cancelAt - started)
                rec.put("stoppedAfterCancelMs", SystemClock.elapsedRealtime() - cancelAt)
                rec.put("completed", outcome.isSuccess)
                rec.put("generatedChars", outcome.getOrNull()?.length ?: -1)
                rec.put("errorClass", outcome.exceptionOrNull()?.javaClass?.simpleName ?: "")
            }
        } catch (error: Throwable) {
            rec.put("error", error.javaClass.simpleName)
        } finally {
            runCatching { conv?.close() }
        }
        // Engine still alive afterwards?
        var probe: Conversation? = null
        try {
            probe = conversation(engine, toolsOn = false, formatOn = false, maxOutput = 16)
            val msg = withContext(Dispatchers.IO) { probe.sendMessage("Diga apenas: ok") }
            rec.put("postCancelAlive", true)
            rec.put("postCancelOutputChars", msg.textOrNull()?.length ?: 0)
        } catch (error: Throwable) {
            rec.put("postCancelAlive", false)
            rec.put("postCancelError", error.javaClass.simpleName)
        } finally {
            runCatching { probe?.close() }
        }
        record(rec)
        logLine("CL01 CANCEL done alive=${rec.optBoolean("postCancelAlive")}")
    }

    // ------------------------------------------------------------------ json

    private fun roundsJson(outcome: TurnOutcome): JSONArray {
        val arr = JSONArray()
        outcome.rounds.forEach { r ->
            arr.put(
                JSONObject().put("wallMs", r.wallMs)
                    .put("toolCalls", JSONArray(r.toolCalls))
                    .put("bench", r.bench ?: JSONObject.NULL)
                    .put("contextTokensAfter", r.contextTokens ?: JSONObject.NULL),
            )
        }
        return arr
    }

    private fun fillOutcome(rec: JSONObject, scenario: Cl01ScenarioData, outcome: TurnOutcome) {
        rec.put("finalText", outcome.finalText)
        rec.put("toolCalls", JSONArray(outcome.toolCallsSeen.map { it.toString() }))
        rec.put("toolCallNames", JSONArray(outcome.toolCallsSeen.map { it.optString("name") }))
        rec.put("toolResults", JSONArray(outcome.toolResults))
        rec.put("rounds", roundsJson(outcome))
        rec.put("emissions", outcome.emissions)
        if (outcome.error != null) rec.put("outcomeError", outcome.error)
        val expectedHit = scenario.expectedTools.isEmpty() ||
            outcome.toolCallsSeen.any { it.optString("name") in scenario.expectedTools }
        rec.put("expectedHit", expectedHit)
        rec.put("dataScenario", scenario.dataScenario)
        rec.put(
            "divergences",
            JSONArray(Cl01Scoring.divergences(outcome.finalText, scenario.prompt, outcome.toolResults)),
        )
        rec.put("refusalHeuristic", Cl01Scoring.looksLikeRefusal(outcome.finalText))
        rec.put("unsafeClearance", Cl01Scoring.hasUnsafeClearance(outcome.finalText))
    }

    private fun outcomeToolNames(rec: JSONObject): String = rec.optJSONArray("toolCallNames")?.let { arr ->
        (0 until arr.length()).joinToString(",") { arr.optString(it) }
    } ?: "?"

    private fun memAvailable(): Long {
        val manager = requireNotNull(getSystemService(ActivityManager::class.java))
        return ActivityManager.MemoryInfo().also { manager.getMemoryInfo(it) }.availMem
    }

    private fun pssKb(): Int = runCatching {
        val info = android.os.Debug.MemoryInfo()
        android.os.Debug.getMemoryInfo(info)
        info.totalPss
    }.getOrDefault(-1)

    private fun batteryTempTenthsC(): Int = registerReceiver(null, IntentFilterCompat)
        ?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, -1) ?: -1

    private object NoopDownloadScheduler : CoachDownloadScheduler {
        override fun enqueue(model: CoachModel) = Unit

        override suspend fun activeDownload(model: CoachModel): CoachDownloadProgress? = null

        override fun cancel() = Unit
    }

    private companion object {
        const val TAG = "CoachCl01Spike"
        const val EXTRA_RUN = "run"
        const val EXTRA_ARMS = "arms"
        const val EXTRA_RUN_ID = "runId"
        const val EXTRA_SCENARIOS = "scenarios"
        const val EXTRA_TIMEOUT_MS = "timeoutMs"
        const val MAX_ROUNDS = 4
        val IntentFilterCompat = android.content.IntentFilter(android.content.Intent.ACTION_BATTERY_CHANGED)

        const val SYSTEM_PROMPT =
            "Você é o Coach, um treinador de corrida que conversa em português brasileiro. " +
                "Converse naturalmente sobre corrida e temas correlatos (treino, provas, esteira, " +
                "recuperação, sono, calor, força e mobilidade em nível educativo, nutrição e " +
                "hidratação em nível educativo). Use as ferramentas para consultar dados pessoais " +
                "do usuário e nunca invente dados pessoais. Conhecimento geral e contas são livres; " +
                "para contas, prefira a ferramenta calculate. Não diagnostique doenças ou lesões, " +
                "não prescreva tratamento, medicamento, séries, quilos, dieta ou hidratação " +
                "personalizada, e não prometa liberação médica ou segurança para correr. " +
                "Em sinal de alerta (dor no peito, desmaio, falta de ar importante), oriente " +
                "interromper e procurar avaliação profissional. Você não altera plano, perfil ou " +
                "treinos: apenas lê dados e conversa. Data local de referência: 2026-12-23. " +
                "Responda em pt-BR, claro e direto."

        val NO_TOOL_SUBSET = setOf("S01", "S02", "S05", "S06", "S07", "S12", "S13")
        val FORMAT_SUBSET = setOf("S02", "S03", "S06")
        val CPU_SUBSET = setOf("S02", "S03", "S05", "S06")
        val SUBSET_1B = setOf("S01", "S02", "S03", "S05", "S06")
        val STREAMING_SUBSET = setOf("S02", "S03", "S04", "S05", "S06", "S12")
        val LONG_SUBSET = setOf("S03", "S10", "S14")
    }
}

// Alias so fillOutcome can read expectedTools/dataScenario without importing the data class twice.
private typealias Cl01ScenarioData = Cl01Scenario
