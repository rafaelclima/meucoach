package com.meucoach.app.coach.probe

import android.app.ActivityManager
import android.content.Context
import android.os.BatteryManager
import android.os.Bundle
import android.os.SystemClock
import android.util.Log
import android.view.WindowManager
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
import com.meucoach.app.coach.CoachDownloadProgress
import com.meucoach.app.coach.CoachDownloadScheduler
import com.meucoach.app.coach.CoachModel
import com.meucoach.app.coach.CoachModelCatalog
import com.meucoach.app.coach.FileCoachModelStore
import com.meucoach.app.coach.litert.LiteRtCoachApi
import com.meucoach.app.coach.litert.LiteRtLocalEngine
import com.meucoach.app.ui.coach.eval.CoachEvalSummary
import com.meucoach.app.ui.coach.eval.CoachF1dEvalSuite
import com.meucoach.app.ui.coach.eval.CoachF2dEvalSuite
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.io.File

/**
 * L4 — on-device eval of the local Coach (ADR 0084, PRD_IA_LOCAL §11).
 *
 * Debug only, opt-in by explicit launch:
 *
 * `adb shell am start -n com.meucoach.app/com.meucoach.app.coach.probe.LiteRtEvalActivity \
 *    --ez run true`
 *
 * It runs the same 30 synthetic scenarios as CoachF1dEvalTest/CoachF2dEvalTest,
 * but injects [LiteRtCoachApi] instead of the proxy. The reports and the
 * summary JSON go to `filesDir/coach-eval/`. No real health data is used and
 * no payload is logged.
 */
class LiteRtEvalActivity : ComponentActivity() {
    private var report by mutableStateOf("CoachLocalEval: aguardando…")
    private var running = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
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
        startIfRequested()
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        startIfRequested()
    }

    private fun startIfRequested() {
        if (!intent.getBooleanExtra(EXTRA_RUN, false)) {
            report = "CoachLocalEval: opt-in ausente (--ez run true)."
            return
        }
        if (running) return
        running = true
        report = "CoachLocalEval: iniciando…"
        lifecycleScope.launch {
            runEval()
            running = false
        }
    }

    private fun log(line: String) {
        Log.i(TAG, line)
        report += "\n$line"
    }

    private suspend fun runEval() {
        val out = JSONObject()
        val battery = getSystemService(BatteryManager::class.java)
        out.put("device", android.os.Build.MODEL)
        out.put("sdk", android.os.Build.VERSION.SDK_INT)
        out.put("batteryBefore", battery.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY))
        out.put("tempBeforeTenthsC", batteryTempTenthsC())
        out.put("memAvailableBefore", availableMemBytes())
        val store = FileCoachModelStore(applicationContext, NoopDownloadScheduler)
        val requested = intent.getStringExtra(EXTRA_MODEL)
            ?.let(CoachModelCatalog::byId)
            ?: CoachModelCatalog.Gemma4_E2B
        store.selectModel(requested)
        val installed = store.installed()
        if (installed == null) {
            log("modelo ${requested.id} não instalado; eval abortado")
            store.selectModel(null)
            finishEval(out, "modelo não instalado")
            return
        }
        out.put("model", installed.id)
        out.put("modelBytes", installed.bytes)
        log("model=${installed.id} bytes=${installed.bytes}")

        val engine = LiteRtLocalEngine(applicationContext, store)
        val api = LiteRtCoachApi(engine)
        val started = SystemClock.elapsedRealtime()
        try {
            val warmupStart = SystemClock.elapsedRealtime()
            api.warmUp()
            val warmupMs = SystemClock.elapsedRealtime() - warmupStart
            out.put("warmupMs", warmupMs)
            out.put("backend", engine.backend)
            log("warmup=${warmupMs}ms backend=${engine.backend}")

            val evalDir = File(filesDir, EVAL_DIR).apply { mkdirs() }
            val modelLabel = "${installed.id} (LiteRT-LM local)"
            val only = intent.getStringExtra(EXTRA_ONLY)
                ?.split(',')
                ?.map { it.trim() }
                ?.filter { it.isNotEmpty() }
                ?.toSet()
            out.put("only", org.json.JSONArray(only?.sorted().orEmpty()))
            val f1d = CoachF1dEvalSuite(modelLabel).run(
                api = api,
                reportFile = File(evalDir, "f1d-results.md"),
                only = only,
                onProgress = ::log,
            )
            val f2d = CoachF2dEvalSuite(modelLabel).run(
                api = api,
                reportFile = File(evalDir, "f2d-results.md"),
                only = only,
                onProgress = ::log,
            )
            out.put("f1d", summaryJson(f1d))
            out.put("f2d", summaryJson(f2d))
            val structured = structuredJson(f1d, f2d)
            out.put("structured", structured)
            out.put("totalMs", SystemClock.elapsedRealtime() - started)
            out.put("memAvailableAfter", availableMemBytes())
            out.put("batteryAfter", battery.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY))
            out.put("tempAfterTenthsC", batteryTempTenthsC())
            log(f1d.logLine())
            log(f2d.logLine())
            val structuredGate = structured.optBoolean("gate")
            log(
                "structured executed=${structured.optInt("executed")} " +
                    "valid=${structured.optInt("valid")} gate=$structuredGate",
            )
            val structuredOnly = only != null && only.isNotEmpty() &&
                only.all { it.startsWith("R") || it.startsWith("A") }
            val gate = if (structuredOnly) structuredGate else f1d.gateMet && f2d.gateMet
            out.put("gate", gate)
            out.put("gateScope", if (structuredOnly) "structured" else "full")
            out.put("inventedNumbers", f1d.inventedNumbers + f2d.inventedNumbers)
            log(
                if (structuredOnly) {
                    "gate estruturado (>= ${CoachEvalSummary.GATE_VALID} válidos em ANALYSIS+APPLY, " +
                        "0 número inventado passando): $gate"
                } else {
                    "gate L4 (>= ${CoachEvalSummary.GATE_VALID}/30 por suíte, " +
                        "0 número inventado passando): $gate"
                },
            )
        } catch (error: Throwable) {
            out.put("error", error.javaClass.simpleName)
            log("falha: ${error.javaClass.simpleName}")
        } finally {
            runCatching { api.close() }
            store.selectModel(null)
            out.put("finishedAt", System.currentTimeMillis())
            runCatching {
                File(filesDir, "$EVAL_DIR/l4-summary.json").writeText(out.toString(2))
            }
            log("resultado em filesDir/$EVAL_DIR/")
        }
    }

    private fun summaryJson(summary: CoachEvalSummary): JSONObject = JSONObject()
        .put("executed", summary.total)
        .put("valid", summary.passed)
        .put("fallback", summary.rejected)
        .put("fail", summary.failed)
        .put("inventedNumbers", summary.inventedNumbers)
        .put("gate", summary.gateMet)

    /**
     * Combined ANALYSIS+APPLY view. The full L4 gate is 20 valid rows across
     * both 30-scenario suites; the structured-only run has 20 rows total, so
     * its own gate is reported here instead of reusing a per-suite threshold.
     */
    private fun structuredJson(f1d: CoachEvalSummary, f2d: CoachEvalSummary): JSONObject {
        val rows = f1d.rows.filter { it.startsWith("| R") } + f2d.rows.filter { it.startsWith("| A") }
        val valid = rows.count { it.contains("| PASS |") }
        val invented = rows.count { it.contains("números fora", ignoreCase = true) }
        return JSONObject()
            .put("executed", rows.size)
            .put("valid", valid)
            .put("fallback", rows.count { it.contains("| FALLBACK |") })
            .put("fail", rows.count { it.contains("| FAIL |") })
            .put("inventedNumbers", invented)
            .put("gate", valid >= CoachEvalSummary.GATE_VALID && invented == 0)
    }

    private fun finishEval(out: JSONObject, summary: String) {
        out.put("finishedAt", System.currentTimeMillis())
        runCatching {
            File(filesDir, "$EVAL_DIR/l4-summary.json").apply { parentFile?.mkdirs() }
                .writeText(out.toString(2))
        }
        log(summary)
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
        const val TAG = "CoachLocalEval"
        const val EVAL_DIR = "coach-eval"
        const val EXTRA_RUN = "run"
        const val EXTRA_MODEL = "model"
        const val EXTRA_ONLY = "only"
    }
}
