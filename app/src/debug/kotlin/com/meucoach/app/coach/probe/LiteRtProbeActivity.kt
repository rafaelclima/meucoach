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
import com.meucoach.app.coach.CoachDeviceProbe
import com.meucoach.app.coach.CoachDownloadProgress
import com.meucoach.app.coach.CoachDownloadScheduler
import com.meucoach.app.coach.CoachLocalSettings
import com.meucoach.app.coach.CoachModel
import com.meucoach.app.coach.DeviceCoachCapabilitySource
import com.meucoach.app.coach.FileCoachModelStore
import com.meucoach.app.coach.L2PendingNanoStatusProvider
import com.meucoach.app.coach.litert.LiteRtCoachApi
import com.meucoach.app.coach.litert.LiteRtLocalEngine
import com.meucoach.core.data.coach.CoachCapabilitySource
import com.meucoach.core.data.coach.CoachDeviceCapability
import com.meucoach.core.data.coach.CoachRuntimeTier
import com.meucoach.core.data.coach.DisabledCoachApi
import com.meucoach.core.data.coach.RoutingCoachApi
import com.meucoach.core.domain.coach.CoachAnswerMode
import com.meucoach.core.domain.coach.CoachFreeAnswerPrompt
import com.meucoach.core.domain.coach.CoachNumberAllowList
import com.meucoach.core.domain.coach.CoachPrompt
import com.meucoach.core.domain.coach.CoachResponseValidator
import com.meucoach.core.domain.coach.CoachSessionSummary
import com.meucoach.core.domain.coach.CoachValidationResult
import com.meucoach.core.domain.coach.FreeInputIntent
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.io.File

/**
 * L3 — probe do LiteRT-LM no aparelho (ADR 0084, PRD_IA_LOCAL §10).
 *
 * Debug only. Usa apenas dados sintéticos e o mesmo `LiteRtCoachApi` da
 * produção: warmup, explicação e uma resposta de chat. Mede latência, backend,
 * memória disponível, bateria e temperatura; grava `filesDir/coach-local-probe.json`
 * e `logcat -s CoachLocalProbe`. Nenhum dado real de saúde entra no probe.
 */
class LiteRtProbeActivity : ComponentActivity() {
    private var report by mutableStateOf("CoachLocalProbe: iniciando…")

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
        log("Aparelho: ${android.os.Build.MODEL} · memória livre ${availableMemBytes() / 1_000_000} MB")

        val store = FileCoachModelStore(applicationContext, NoopDownloadScheduler)
        val installed = store.installed()
        if (installed == null) {
            out.put("decision", "modelo não instalado")
            val local = LiteRtCoachApi(LiteRtLocalEngine(applicationContext, store))
            val routed = RoutingCoachApi(
                capabilitySource = object : CoachCapabilitySource {
                    override suspend fun evaluate() = CoachDeviceCapability(
                        tier = CoachRuntimeTier.SMALL_MODEL,
                        totalRamBytes = 11_350_000_000L,
                        freeStorageBytes = 53_000_000_000L,
                        isArm64 = true,
                        isLowRamDevice = false,
                        nanoStatus = null,
                        modelId = null,
                        modelBytes = null,
                    )
                },
                local = local,
                remote = DisabledCoachApi(),
            )
            val failure = runCatching { routed.explain(syntheticPrompt()) }.exceptionOrNull()
            out.put("fallbackException", failure?.javaClass?.simpleName)
            log("sem modelo: local+remoto falharam (${failure?.javaClass?.simpleName}) → fallback determinístico")
            runCatching { local.close() }
            finishProbe(out, "Modelo não instalado; fallback determinístico validado")
            return
        }
        out.put("model", installed.id)
        out.put("modelBytes", installed.bytes)
        val tier = DeviceCoachCapabilitySource(
            nanoStatus = L2PendingNanoStatusProvider(),
            modelStore = store,
            localSettings = CoachLocalSettings(applicationContext),
            deviceProbe = CoachDeviceProbe(applicationContext),
        ).evaluate().tier
        out.put("tier", tier.name)
        log("tier=${tier.name}")
        val engine = LiteRtLocalEngine(applicationContext, store)
        val api = LiteRtCoachApi(engine)
        try {
            val warmupStart = SystemClock.elapsedRealtime()
            api.warmUp()
            val warmupMs = SystemClock.elapsedRealtime() - warmupStart
            out.put("warmupMs", warmupMs)
            out.put("backend", engine.backend)
            out.put("memAvailableAfterWarmup", availableMemBytes())
            log("warmup=${warmupMs}ms backend=${engine.backend}")

            val explainStart = SystemClock.elapsedRealtime()
            val explain = api.explain(syntheticPrompt())
            val explainMs = SystemClock.elapsedRealtime() - explainStart
            val explainValid = CoachResponseValidator.validate(
                explain,
                CoachNumberAllowList(minutes = setOf(30), counts = setOf(1)),
            )
            out.put("explainMs", explainMs)
            out.put("explainChars", explain.title.length + explain.body.length)
            out.put("explainValid", explainValid is CoachValidationResult.Valid)
            out.put("explainReason", (explainValid as? CoachValidationResult.Invalid)?.reason)
            log(
                "explain=${explainMs}ms chars=${explain.title.length + explain.body.length} " +
                    "valid=${explainValid is CoachValidationResult.Valid}",
            )

            val chatStart = SystemClock.elapsedRealtime()
            val chat = api.freeAnswer(syntheticChatPrompt())
            val chatMs = SystemClock.elapsedRealtime() - chatStart
            val chatValid = CoachResponseValidator.validateFreeAnswer(
                chat,
                CoachNumberAllowList(minutes = setOf(30), counts = setOf(1)),
            )
            out.put("chatMs", chatMs)
            out.put("chatChars", chat.title.length + chat.body.length)
            out.put("chatValid", chatValid is CoachValidationResult.Valid)
            out.put("chatReason", (chatValid as? CoachValidationResult.Invalid)?.reason)
            out.put("memAvailableAfter", availableMemBytes())
            out.put("batteryAfter", battery.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY))
            out.put("tempAfterTenthsC", batteryTempTenthsC())
            log(
                "chat=${chatMs}ms chars=${chat.title.length + chat.body.length} " +
                    "valid=${chatValid is CoachValidationResult.Valid} " +
                    "mem=${availableMemBytes() / 1_000_000}MB",
            )
            finishProbe(out, "Probe concluído")
        } catch (error: Throwable) {
            out.put("error", error.javaClass.simpleName)
            finishProbe(out, "Falha: ${error.javaClass.simpleName}")
        } finally {
            runCatching { api.close() }
        }
    }

    private fun finishProbe(out: JSONObject, summary: String) {
        out.put("finishedAt", System.currentTimeMillis())
        runCatching {
            File(filesDir, "coach-local-probe.json").writeText(out.toString(2))
        }
        log(summary)
        log("resultado em filesDir/coach-local-probe.json")
    }

    private fun syntheticPrompt() = CoachPrompt(
        engineVersion = "probe",
        inputsHash = "probe",
        locale = "pt-BR",
        weeklyMinutes = 30,
        executedMinutes = null,
        adherenceRatio = null,
        sessions = listOf(
            CoachSessionSummary(date = "2026-12-10", type = "EASY", durationMin = 30, status = "PLANNED"),
        ),
        rationale = "Semana base com uma rodagem leve.",
        ruleIds = listOf("R-PLAN-02"),
        confidence = "MEDIUM",
    )

    private fun syntheticChatPrompt() = CoachFreeAnswerPrompt(
        inputsHash = "probe-chat",
        intent = FreeInputIntent.ASK_WEEK,
        allowedMinutes = setOf(30),
        allowedPercents = emptySet(),
        allowedDistancesKm = emptySet(),
        allowedCounts = setOf(1),
        question = "Como está a minha semana?",
        engineContext = "Semana com uma rodagem leve de 30 min.",
        mode = CoachAnswerMode.CHAT,
    )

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
        const val TAG = "CoachLocalProbe"
    }
}
