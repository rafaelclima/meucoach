package com.meucoach.app.coach.probe

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.BatteryManager
import android.os.Bundle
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
import com.google.mlkit.genai.common.DownloadStatus
import com.google.mlkit.genai.common.ExperimentalGenAiApi
import com.google.mlkit.genai.common.FeatureStatus
import com.google.mlkit.genai.common.GenAiException
import com.google.mlkit.genai.prompt.Feature
import com.google.mlkit.genai.prompt.GenerateContentRequest
import com.google.mlkit.genai.prompt.Generation
import com.google.mlkit.genai.prompt.TextPart
import com.google.mlkit.genai.prompt.generateTypedContentRequest
import com.google.mlkit.genai.schema.annotations.Generable
import com.google.mlkit.genai.schema.annotations.Guide
import com.meucoach.core.domain.coach.CoachAnswerMode
import com.meucoach.core.domain.coach.CoachFactKind
import com.meucoach.core.domain.coach.CoachFactNumbers
import com.meucoach.core.domain.coach.CoachFactPack
import com.meucoach.core.domain.coach.CoachFactSensitivity
import com.meucoach.core.domain.coach.CoachRawResponse
import com.meucoach.core.domain.coach.CoachResponseValidator
import com.meucoach.core.domain.coach.CoachSection
import com.meucoach.core.domain.coach.CoachValidationResult
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * L0 — probe do Gemini Nano no aparelho (ADR 0084, PRD_IA_LOCAL §10).
 *
 * Debug only: não entra no release, não altera produção, schema, motor ou ciência.
 * Usa apenas dados sintéticos (nenhum dado real de saúde) e valida a análise com o
 * [CoachResponseValidator] real. Resultado em `logcat -s NanoProbe`, na tela e em
 * `filesDir/nano-probe.json`.
 */
@OptIn(ExperimentalGenAiApi::class)
class NanoProbeActivity : ComponentActivity() {

    private var report by mutableStateOf("NanoProbe: iniciando…")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            Column(
                modifier = Modifier.fillMaxSize().padding(16.dp).verticalScroll(rememberScrollState()),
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
        val startedAt = System.currentTimeMillis()
        out.put("device", android.os.Build.MODEL)
        out.put("startedAt", startedAt)
        val battery = getSystemService(BatteryManager::class.java)
        val capBefore = battery.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
        val tempBefore = batteryTempTenthsC()
        out.put("batteryBefore", capBefore)
        out.put("tempBeforeTenthsC", tempBefore)
        out.put("wifiConnected", isWifiConnected())
        log("Aparelho: ${android.os.Build.MODEL} bateria=$capBefore% temp=${tempBefore / 10.0}°C")

        val model = Generation.getClient()
        try {
            val status = withTimeout(30_000) { model.checkStatus() }
            val statusName = statusName(status)
            out.put("checkStatus", statusName)
            log("checkStatus: $statusName")

            if (status == FeatureStatus.UNAVAILABLE) {
                out.put("decision", "Nano indisponível → LiteRT")
                return finishProbe(out, "Decisão: Nano indisponível → LiteRT")
            }
            if (status == FeatureStatus.DOWNLOADABLE || status == FeatureStatus.DOWNLOADING) {
                log("Baixando Nano…")
                val dl = withTimeoutOrNull(600_000) {
                    model.download().catch { e -> log("download erro: ${e.message}") }.collect { s ->
                        when (s) {
                            is DownloadStatus.DownloadStarted -> log("download iniciado")

                            is DownloadStatus.DownloadProgress ->
                                log("download: ${s.totalBytesDownloaded} bytes")

                            DownloadStatus.DownloadCompleted -> log("download concluído")

                            is DownloadStatus.DownloadFailed ->
                                log("download falhou: ${s.e.message}")
                        }
                    }
                }
                if (dl == null) {
                    out.put("download", "TIMEOUT_10MIN")
                    out.put("decision", "Download excedeu 10 min → LiteRT")
                    return finishProbe(out, "Decisão: download excedeu 10 min → LiteRT")
                }
                val after = withTimeout(30_000) { model.checkStatus() }
                out.put("checkStatusAfterDownload", statusName(after))
                log("checkStatus pós-download: ${statusName(after)}")
                if (after != FeatureStatus.AVAILABLE) {
                    out.put("decision", "Nano indisponível → LiteRT")
                    return finishProbe(out, "Decisão: Nano indisponível → LiteRT")
                }
            }

            val baseModel = runCatching { withTimeout(30_000) { model.getBaseModelName() } }
            val tokenLimit = runCatching { withTimeout(30_000) { model.getTokenLimit() } }
            val features = runCatching { withTimeout(30_000) { model.getAvailableFeatures() } }
            out.put("baseModelName", baseModel.getOrElse { "ERRO: ${it.message}" })
            out.put("tokenLimit", tokenLimit.getOrElse { -1 })
            out.put("availableFeatures", JSONArray(features.getOrElse { emptyList() }.map(::featureName)))
            log("baseModelName: ${baseModel.getOrNull()}")
            log("tokenLimit: ${tokenLimit.getOrNull()}")
            log("features: ${features.getOrNull()?.map(::featureName)}")
            val structured = features.getOrNull()?.contains(Feature.STRUCTURED_OUTPUT) == true
            out.put("structuredOutput", structured)

            val warmupMs = kotlin.system.measureTimeMillis {
                runCatching { withTimeout(120_000) { model.warmup() } }
                    .onFailure { log("warmup falhou: ${it.message}") }
            }
            out.put("warmupMs", warmupMs)
            log("warmupMs: $warmupMs")

            // 1) Chat pt-BR com streaming (TTFT + total + tok/s).
            val chatPrompt = "Em 3 frases curtas e em português, explique por que correr leve " +
                "depois de uma noite curta de sono costuma parecer mais difícil."
            val chatReq = GenerateContentRequest.Builder(TextPart(chatPrompt)).build()
            val chatTokens = runCatching { model.countTokens(chatReq).totalTokens }.getOrNull()
            out.put("chatInputTokens", chatTokens ?: -1)
            log("chat input tokens: $chatTokens")
            val chat = runChat(model, chatPrompt)
            out.put("chat", chat.json)
            log("chat: ttft=${chat.ttftMs}ms total=${chat.totalMs}ms outTokens=${chat.outTokens} texto=${chat.text}")

            // 2) Análise estruturada 3× com fatos sintéticos, validada no validador real.
            val facts = syntheticFacts()
            val analysisPrompt = buildAnalysisPrompt(facts)
            val analysisReq = generateTypedContentRequest(
                generateContentRequest = GenerateContentRequest.Builder(TextPart(analysisPrompt)).build(),
                outputClass = NanoProbeAnalysis::class,
            )
            val analysisTokens = runCatching { model.countTokens(analysisReq).totalTokens }.getOrNull()
            out.put("analysisInputTokens", analysisTokens ?: -1)
            log("analysis input tokens: $analysisTokens (limit=$tokenLimit)")
            val analyses = JSONArray()
            var valid = 0
            var outOfFacts = 0
            repeat(3) { i ->
                val r = runAnalysis(model, analysisReq, facts, structured)
                if (r.valid) valid++
                if (r.numberOutsideFacts) outOfFacts++
                analyses.put(r.json)
                log("análise ${i + 1}: valid=${r.valid} ms=${r.totalMs} reason=${r.reason}")
            }
            out.put("analyses", analyses)
            out.put("analysesValid", "$valid/3")
            out.put("numbersOutsideFacts", outOfFacts)

            val capAfter = battery.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
            val tempAfter = batteryTempTenthsC()
            out.put("batteryAfter", capAfter)
            out.put("tempAfterTenthsC", tempAfter)

            val limit = tokenLimit.getOrNull() ?: 0
            val decision = when {
                limit in 1..1499 -> "Nano só chat (ou LiteRT)"
                valid >= 2 && chat.okPt -> "Nano aprovado"
                valid >= 1 || chat.okPt -> "Nano só chat"
                else -> "Nano indisponível → LiteRT"
            }
            out.put("decision", decision)
            finishProbe(out, "Decisão: $decision")
        } catch (e: TimeoutCancellationException) {
            out.put("error", "TIMEOUT: ${e.message}")
            finishProbe(out, "TIMEOUT: ${e.message}")
        } catch (e: GenAiException) {
            out.put("error", "GenAiException code=${e.errorCode}: ${e.message}")
            finishProbe(out, "GenAiException code=${e.errorCode}: ${e.message}")
        } catch (e: Exception) {
            out.put("error", "${e::class.simpleName}: ${e.message}")
            finishProbe(out, "ERRO: ${e.message}")
        } finally {
            runCatching { model.close() }
        }
    }

    private data class ChatResult(
        val okPt: Boolean,
        val ttftMs: Long,
        val totalMs: Long,
        val outTokens: Int,
        val text: String,
        val json: JSONObject,
    )

    private suspend fun runChat(model: com.google.mlkit.genai.prompt.GenerativeModel, prompt: String): ChatResult {
        val json = JSONObject()
        val t0 = System.currentTimeMillis()
        var ttft: Long = -1
        val full = StringBuilder()
        return try {
            withTimeout(15_000) {
                model.generateContentStream(prompt).collect { resp ->
                    val chunk = resp.candidates.firstOrNull()?.text.orEmpty()
                    if (ttft < 0 && chunk.isNotEmpty()) ttft = System.currentTimeMillis() - t0
                    full.append(chunk)
                }
            }
            val total = System.currentTimeMillis() - t0
            val text = full.toString()
            val outTokens = runCatching {
                model.countTokens(GenerateContentRequest.Builder(TextPart(text)).build()).totalTokens
            }.getOrDefault(-1)
            val okPt = text.isNotBlank() && text.length < 2000
            json.put("ttftMs", ttft)
            json.put("totalMs", total)
            json.put("outTokens", outTokens)
            json.put("chars", text.length)
            json.put("text", text)
            ChatResult(okPt, ttft, total, outTokens, text, json)
        } catch (e: Exception) {
            json.put("error", "${e::class.simpleName}: ${e.message}")
            ChatResult(false, ttft, System.currentTimeMillis() - t0, -1, "", json)
        }
    }

    private data class AnalysisResult(
        val valid: Boolean,
        val numberOutsideFacts: Boolean,
        val totalMs: Long,
        val reason: String,
        val json: JSONObject,
    )

    private suspend fun runAnalysis(
        model: com.google.mlkit.genai.prompt.GenerativeModel,
        req: com.google.mlkit.genai.prompt.GenerateTypedContentRequest<NanoProbeAnalysis>,
        facts: List<CoachFactPack>,
        structured: Boolean,
    ): AnalysisResult {
        val json = JSONObject()
        val t0 = System.currentTimeMillis()
        if (!structured) {
            json.put("skipped", "STRUCTURED_OUTPUT ausente")
            return AnalysisResult(false, false, 0, "STRUCTURED_OUTPUT ausente", json)
        }
        return try {
            val parsed = withTimeout(60_000) {
                model.generateContent(req).candidates.firstOrNull()?.response
            }
            val total = System.currentTimeMillis() - t0
            if (parsed == null) {
                json.put("error", "resposta nula (finishReason?)")
                return AnalysisResult(false, false, total, "resposta nula", json)
            }
            val raw = CoachRawResponse(
                title = parsed.title,
                body = parsed.body,
                bullets = parsed.bullets,
                sections = parsed.sections.map { CoachSection(it.heading, it.text) },
                factsUsed = parsed.factsUsed,
            )
            val verdict = CoachResponseValidator.validateWithFacts(
                raw = raw,
                facts = facts,
                mode = CoachAnswerMode.ANALYSIS,
            )
            val valid = verdict is CoachValidationResult.Valid
            val reason = (verdict as? CoachValidationResult.Invalid)?.reason ?: "ok"
            json.put("valid", valid)
            json.put("totalMs", total)
            json.put("reason", reason)
            json.put("title", parsed.title)
            json.put("factsUsed", JSONArray(parsed.factsUsed))
            AnalysisResult(valid, reason.contains("número", ignoreCase = true), total, reason, json)
        } catch (e: Exception) {
            val total = System.currentTimeMillis() - t0
            json.put("error", "${e::class.simpleName}: ${e.message}")
            AnalysisResult(false, false, total, "exceção: ${e.message}", json)
        }
    }

    private fun syntheticFacts(): List<CoachFactPack> = listOf(
        CoachFactPack(
            id = "probe:run-exemplo",
            kind = CoachFactKind.ACTIVITY_DETAIL,
            text = "Corrida fictícia de exemplo: 30 min, 5 km, pace médio 6:00/km, " +
                "FC média 140 bpm, esforço moderado.",
            numbers = CoachFactNumbers(
                minutes = setOf(30),
                distancesKm = setOf(5.0),
                counts = setOf(30, 5),
                paces = setOf(360),
                heartRates = setOf(140),
            ),
            sensitivity = CoachFactSensitivity.TRAINING,
            sourceLabel = "Exemplo fictício",
        ),
        CoachFactPack(
            id = "probe:prontidao-exemplo",
            kind = CoachFactKind.READINESS,
            text = "Prontidão fictícia de exemplo: nota 7 de 10, sono de 7 h, sem dor.",
            numbers = CoachFactNumbers(counts = setOf(7, 10)),
            sensitivity = CoachFactSensitivity.HEALTH,
            sourceLabel = "Exemplo fictício",
        ),
    )

    private fun buildAnalysisPrompt(facts: List<CoachFactPack>): String = buildString {
        appendLine("Você é um treinador de corrida. Responda EM PORTUGUÊS, de forma curta.")
        appendLine("Use APENAS os números que aparecem nos fatos abaixo. Não invente pace, distância, tempo ou FC.")
        appendLine("Preencha factsUsed com os IDs dos fatos que você citar.")
        appendLine("Fatos:")
        facts.forEach { appendLine("- ${it.id}: ${it.text}") }
        appendLine("Analise a corrida de exemplo em 3 seções: o que foi bem, o que observar, como aplicar.")
    }

    private fun statusName(status: Int): String = when (status) {
        FeatureStatus.AVAILABLE -> "AVAILABLE"
        FeatureStatus.DOWNLOADABLE -> "DOWNLOADABLE"
        FeatureStatus.DOWNLOADING -> "DOWNLOADING"
        FeatureStatus.UNAVAILABLE -> "UNAVAILABLE"
        else -> "DESCONHECIDO($status)"
    }

    private fun featureName(feature: Int): String = when (feature) {
        Feature.STRUCTURED_OUTPUT -> "STRUCTURED_OUTPUT"
        else -> "FEATURE($feature)"
    }

    private fun batteryTempTenthsC(): Int {
        val intent = registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        return intent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, -1) ?: -1
    }

    private fun isWifiConnected(): Boolean {
        val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        val net = cm?.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(net) ?: return false
        return caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
    }

    private fun finishProbe(out: JSONObject, lastLine: String) {
        out.put("finishedAt", System.currentTimeMillis())
        runCatching {
            File(filesDir, "nano-probe.json").writeText(out.toString(2))
            log("JSON em: ${File(filesDir, "nano-probe.json").absolutePath}")
        }.onFailure { log("falha ao gravar JSON: ${it.message}") }
        log(lastLine)
    }

    companion object {
        private const val TAG = "NanoProbe"
    }
}

@Generable("Seção curta da análise de corrida em português")
data class NanoProbeSection(
    @Guide(description = "Título curto da seção em português")
    val heading: String,
    @Guide(description = "Texto da seção em português, só com números dos fatos")
    val text: String,
)

@Generable("Análise curta de corrida em português com fatos citados")
data class NanoProbeAnalysis(
    @Guide(description = "Título curto em português")
    val title: String,
    @Guide(description = "Resumo de uma frase em português")
    val body: String,
    @Guide(description = "Seções da análise: o que foi bem, o que observar, como aplicar", minItems = 3, maxItems = 4)
    val sections: List<NanoProbeSection>,
    @Guide(description = "IDs dos fatos citados na resposta")
    val factsUsed: List<String>,
    @Guide(description = "Frases curtas de destaque, opcionais")
    val bullets: List<String> = emptyList(),
)
