package com.meucoach.app.coach.probe

import android.app.ActivityManager
import android.content.Context
import android.os.BatteryManager
import android.os.Bundle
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
import com.google.ai.edge.litertlm.ModelInfo
import com.meucoach.app.coach.CoachDownloadProgress
import com.meucoach.app.coach.CoachDownloadScheduler
import com.meucoach.app.coach.CoachModel
import com.meucoach.app.coach.CoachModelCatalog
import com.meucoach.app.coach.FileCoachModelStore
import com.meucoach.app.coach.litert.CoachLocalPrompts
import com.meucoach.app.coach.litert.LiteRtLocalEngine
import com.meucoach.core.domain.briefing.SessionBriefingEngine
import com.meucoach.core.domain.coach.CoachAnswerMode
import com.meucoach.core.domain.coach.CoachApplyWorkoutPackBuilder
import com.meucoach.core.domain.coach.CoachFreeAnswerPrompt
import com.meucoach.core.domain.coach.CoachRunAnalysisCalculator
import com.meucoach.core.domain.coach.CoachRunAnalysisPackBuilder
import com.meucoach.core.domain.coach.CoachRunInput
import com.meucoach.core.domain.coach.FreeInputIntent
import com.meucoach.core.domain.prescription.DailyPrescription
import com.meucoach.core.domain.prescription.HeartRateTarget
import com.meucoach.core.domain.prescription.PaceTarget
import com.meucoach.core.domain.prescription.PrescriptionTargets
import com.meucoach.core.domain.prescription.SessionStatus
import com.meucoach.core.domain.prescription.TargetKind
import com.meucoach.core.domain.prescription.WorkoutType
import com.meucoach.core.model.DataConfidence
import com.meucoach.core.model.Pace
import com.meucoach.core.model.Sport
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.io.File
import java.time.LocalDate

/**
 * L4 — debug-only probe of the real on-device context window.
 *
 * Reads the `.litertlm` metadata (`maxContextTokens`, dynamic context), then
 * runs one synthetic ANALYSIS and one synthetic APPLY with the production
 * prompt/schema, recording `BenchmarkInfo` (prefill/decode tokens, TTFT,
 * tok/s), the conversation token count, memory and battery. Only synthetic
 * data and no payload text is written to the report.
 */
class LiteRtContextProbeActivity : ComponentActivity() {
    private var report by mutableStateOf("CoachContextProbe: iniciando…")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                Text(report)
            }
        }
        lifecycleScope.launch { runProbe() }
    }

    private fun log(line: String) {
        Log.i(TAG, line)
        report += "\n$line"
    }

    private suspend fun runProbe() {
        val out = JSONObject()
        out.put("device", android.os.Build.MODEL)
        out.put("sdk", android.os.Build.VERSION.SDK_INT)
        val battery = getSystemService(BatteryManager::class.java)
        out.put("batteryBefore", battery.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY))
        out.put("tempBeforeTenthsC", batteryTempTenthsC())
        out.put("memAvailableBefore", availableMemBytes())
        val store = FileCoachModelStore(applicationContext, NoopDownloadScheduler)
        store.selectModel(CoachModelCatalog.Gemma4_E2B)
        val installed = store.installed()
        if (installed == null) {
            log("modelo não instalado")
            finishProbe(out, "Modelo não instalado")
            return
        }
        out.put("model", installed.id)
        out.put("modelBytes", installed.bytes)
        val modelInfo = runCatching { ModelInfo.from(installed.path) }.getOrNull()
        out.put("maxContextTokens", modelInfo?.maxContextTokens())
        out.put("dynamicContext", modelInfo?.isDynamicContext())
        out.put("modelType", modelInfo?.modelType?.name)
        log(
            "model=${installed.id} bytes=${installed.bytes} " +
                "maxContextTokens=${modelInfo?.maxContextTokens()} dynamic=${modelInfo?.isDynamicContext()} " +
                "type=${modelInfo?.modelType?.name}",
        )

        val engine = LiteRtLocalEngine(applicationContext, store)
        val cpu = intent.getBooleanExtra("cpu", false)
        engine.forceCpuForEval = cpu
        try {
            val warmupStart = SystemClock.elapsedRealtime()
            engine.warmUp()
            out.put("warmupMs", SystemClock.elapsedRealtime() - warmupStart)
            out.put("backend", engine.backend)
            log("warmup=${SystemClock.elapsedRealtime() - warmupStart}ms backend=${engine.backend}")

            val analysis = analysisPrompt()
            val apply = applyPrompt()
            out.put("analysisInputChars", analysis.userPrompt.length + analysis.systemInstruction.length)
            out.put("analysisSchemaChars", analysis.jsonSchema?.length ?: 0)
            out.put("applyInputChars", apply.userPrompt.length + apply.systemInstruction.length)

            val prefix = if (cpu) "cpu" else "gpu"
            val analysisResult = measure(engine, analysis, "$prefix-schema-analysis")
            out.put("${prefix}SchemaAnalysis", analysisResult)
            log("$prefix-schema-analysis=$analysisResult")
            val applyResult = measure(engine, apply, "$prefix-schema-apply")
            out.put("${prefix}SchemaApply", applyResult)
            log("$prefix-schema-apply=$applyResult")

            val plainAnalysis = measure(engine, analysis.copy(jsonSchema = null), "$prefix-plain-analysis")
            out.put("${prefix}PlainAnalysis", plainAnalysis)
            log("$prefix-plain-analysis=$plainAnalysis")
            val plainApply = measure(engine, apply.copy(jsonSchema = null), "$prefix-plain-apply")
            out.put("${prefix}PlainApply", plainApply)
            log("$prefix-plain-apply=$plainApply")
        } catch (error: Throwable) {
            out.put("error", error.javaClass.simpleName)
            out.put("errorMessage", error.message?.take(240))
            Log.e(TAG, "falha no probe", error)
            log("falha: ${error.javaClass.simpleName}: ${error.message?.take(160)}")
        } finally {
            runCatching { engine.close() }
        }
        out.put("memAvailableAfter", availableMemBytes())
        out.put("batteryAfter", battery.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY))
        out.put("tempAfterTenthsC", batteryTempTenthsC())
        finishProbe(out, "Probe de contexto concluído")
    }

    private suspend fun measure(
        engine: LiteRtLocalEngine,
        request: com.meucoach.app.coach.litert.LocalCoachRequest,
        label: String,
    ): JSONObject {
        val out = JSONObject()
        val started = SystemClock.elapsedRealtime()
        var firstChunkMs = -1L
        val builder = StringBuilder()
        try {
            engine.generate(request).collect { chunk ->
                if (firstChunkMs < 0) firstChunkMs = SystemClock.elapsedRealtime() - started
                builder.append(chunk)
            }
        } catch (error: Throwable) {
            out.put("exception", error.javaClass.simpleName)
            out.put("message", error.message?.take(160))
            out.put("totalMs", SystemClock.elapsedRealtime() - started)
            return out
        }
        val text = builder.toString()
        out.put("totalMs", SystemClock.elapsedRealtime() - started)
        out.put("firstChunkMs", firstChunkMs)
        out.put("chars", text.length)
        out.put("validJson", runCatching { JSONObject(text) }.isSuccess)
        out.put("validCandidateJson", runCatching { JSONObject(candidate(text)) }.isSuccess)
        out.put("candidateChars", candidate(text).length)
        out.put("fenced", text.trimStart().startsWith("```"))
        engine.lastMetrics?.let { metrics ->
            out.put(
                "metrics",
                JSONObject()
                    .put("ttftMs", metrics.timeToFirstTokenMs)
                    .put("prefillTokens", metrics.prefillTokens)
                    .put("decodeTokens", metrics.decodeTokens)
                    .put("prefillTokPerSec", metrics.prefillTokensPerSecond)
                    .put("decodeTokPerSec", metrics.decodeTokensPerSecond)
                    .put("contextTokens", metrics.contextTokens)
                    .put("maxContextTokens", metrics.maxContextTokens),
            )
        }
        // Synthetic output only, for local inspection during the L4 measurement.
        runCatching { File(filesDir, "coach-context-probe-$label.txt").writeText(text) }
        return out
    }

    private fun candidate(text: String): String {
        val start = text.indexOf('{')
        val end = text.lastIndexOf('}')
        return if (start >= 0 && end > start) text.substring(start, end + 1) else text
    }

    private fun analysisPrompt(): com.meucoach.app.coach.litert.LocalCoachRequest {
        val date = LocalDate.of(2026, 12, 9)
        val input = CoachRunInput(
            activityId = "probe-long",
            date = date,
            sport = Sport.RUNNING,
            durationSec = 5_400,
            movingTimeSec = 5_360,
            distanceM = 15_000.0,
            averagePace = Pace.fromSecondsPerKm(360),
            averageHeartRate = 145,
            maxHeartRate = 160,
            averageCadenceSpm = 168,
            elevationGainM = 120.0,
            laps = (0 until 5).map { index ->
                com.meucoach.core.model.ActivityLap(
                    index = index,
                    durationSec = 1_080,
                    distanceM = 3_000.0,
                    averageHeartRate = 140,
                    maxHeartRate = 158,
                    elevationGainM = 20.0,
                )
            },
        )
        val pack = CoachRunAnalysisPackBuilder.build(CoachRunAnalysisCalculator.calculate(input))
        val prompt = CoachFreeAnswerPrompt(
            inputsHash = "probe-l4",
            intent = FreeInputIntent.ANALYZE_LAST_RUN,
            allowedMinutes = emptySet(),
            allowedPercents = emptySet(),
            allowedDistancesKm = emptySet(),
            allowedCounts = emptySet(),
            question = "Analise minha última corrida.",
            engineContext = "Analise a última corrida usando apenas os fatos enviados nos pacotes.",
            mode = CoachAnswerMode.ANALYSIS,
            facts = listOf(pack),
        )
        return CoachLocalPrompts.freeAnswer(prompt)
    }

    private fun applyPrompt(): com.meucoach.app.coach.litert.LocalCoachRequest {
        val prescription = DailyPrescription(
            date = LocalDate.of(2026, 12, 9),
            plannedSessionId = null,
            plannedType = WorkoutType.QUALITY,
            plannedTitle = "Intervalado",
            plannedDurationMin = 45,
            prescribedType = WorkoutType.QUALITY,
            title = "Intervalado",
            prescribedDurationMin = 45,
            targets = PrescriptionTargets(
                pace = PaceTarget(Pace.fromSecondsPerKm(340), Pace.fromSecondsPerKm(355)),
                heartRate = HeartRateTarget(minBpm = 160, maxBpm = 175),
                primary = TargetKind.PACE,
            ),
            adjustment = com.meucoach.core.domain.prescription.PrescriptionAdjustment.KEEP,
            rationale = "Estímulo de VO2max no meio da semana.",
            ruleIds = listOf("R-PLAN-02"),
            evidenceIds = listOf("EV-SEILER-2010"),
            confidence = DataConfidence.MEDIUM,
            engineVersion = "daily-prescription-v10",
            inputsHash = "probe-l4",
            structure = com.meucoach.core.domain.prescription.WorkoutStructure(
                warmupMin = 10,
                blocks = listOf(
                    com.meucoach.core.domain.prescription.WorkoutBlock(
                        kind = com.meucoach.core.domain.prescription.BlockKind.WORK,
                        repetitions = 5,
                        workSec = 180,
                        recoverySec = 120,
                    ),
                ),
                cooldownMin = 10,
                totalMin = 45,
            ),
        )
        val briefing = requireNotNull(SessionBriefingEngine().brief(prescription, SessionStatus.PLANNED))
        val pack = CoachApplyWorkoutPackBuilder.build(briefing, reference = null)
        val prompt = CoachFreeAnswerPrompt(
            inputsHash = "probe-l4",
            intent = FreeInputIntent.ASK_HOW_TO_RUN,
            allowedMinutes = emptySet(),
            allowedPercents = emptySet(),
            allowedDistancesKm = emptySet(),
            allowedCounts = emptySet(),
            question = "Como aplico o treino de hoje?",
            engineContext = "Explique como executar o briefing de hoje dentro do que já foi prescrito.",
            mode = CoachAnswerMode.APPLY,
            facts = listOf(pack),
        )
        return CoachLocalPrompts.freeAnswer(prompt)
    }

    private fun finishProbe(out: JSONObject, summary: String) {
        out.put("finishedAt", System.currentTimeMillis())
        runCatching {
            File(filesDir, "coach-context-probe.json").writeText(out.toString(2))
        }
        log(summary)
        log("resultado em filesDir/coach-context-probe.json")
    }

    private fun availableMemBytes(): Long {
        val manager = requireNotNull(getSystemService(ActivityManager::class.java))
        return ActivityManager.MemoryInfo().also { manager.getMemoryInfo(it) }.availMem
    }

    private fun batteryTempTenthsC(): Int =
        registerReceiver(null, android.content.IntentFilter(android.content.Intent.ACTION_BATTERY_CHANGED))
            ?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, -1)
            ?: -1

    private object NoopDownloadScheduler : CoachDownloadScheduler {
        override fun enqueue(model: CoachModel) = Unit

        override suspend fun activeDownload(model: CoachModel): CoachDownloadProgress? = null

        override fun cancel() = Unit
    }

    private companion object {
        const val TAG = "CoachContextProbe"
    }
}
