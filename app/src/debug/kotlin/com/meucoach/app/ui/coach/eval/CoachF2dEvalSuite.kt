package com.meucoach.app.ui.coach.eval

import com.meucoach.app.coach.CoachLocalRuntime
import com.meucoach.app.ui.coach.FreeAnswerCopy
import com.meucoach.core.data.coach.CoachApi
import com.meucoach.core.domain.briefing.SessionBriefing
import com.meucoach.core.domain.briefing.SessionBriefingEngine
import com.meucoach.core.domain.coach.CoachAnswerMode
import com.meucoach.core.domain.coach.CoachApplyReference
import com.meucoach.core.domain.coach.CoachApplyWorkoutPackBuilder
import com.meucoach.core.domain.coach.CoachFactNumbers
import com.meucoach.core.domain.coach.CoachFactPack
import com.meucoach.core.domain.coach.CoachFreeAnswerPrompt
import com.meucoach.core.domain.coach.CoachRawResponse
import com.meucoach.core.domain.coach.CoachRecentTurn
import com.meucoach.core.domain.coach.CoachResponseValidator
import com.meucoach.core.domain.coach.CoachSection
import com.meucoach.core.domain.coach.CoachValidationResult
import com.meucoach.core.domain.coach.FreeInputIntent
import com.meucoach.core.domain.coach.FreeInputParser
import com.meucoach.core.domain.prescription.BlockKind
import com.meucoach.core.domain.prescription.DailyPrescription
import com.meucoach.core.domain.prescription.HeartRateTarget
import com.meucoach.core.domain.prescription.PaceTarget
import com.meucoach.core.domain.prescription.PrescriptionAdjustment
import com.meucoach.core.domain.prescription.PrescriptionTargets
import com.meucoach.core.domain.prescription.SessionStatus
import com.meucoach.core.domain.prescription.TargetKind
import com.meucoach.core.domain.prescription.WorkoutBlock
import com.meucoach.core.domain.prescription.WorkoutStructure
import com.meucoach.core.domain.prescription.WorkoutType
import com.meucoach.core.model.DataConfidence
import com.meucoach.core.model.Pace
import org.assertj.core.api.Assertions.assertThat
import java.io.File
import java.io.IOException
import java.time.DayOfWeek
import java.time.LocalDate
import java.util.Locale
import kotlin.math.abs

/**
 * Opt-in live eval for ADR 0081 F2d (10 workout applications + 20 non-regression turns).
 *
 * The scenarios are synthetic by construction: no real health data, GPS, name,
 * file or exact activity timestamp. The same production pieces the app uses are
 * exercised — parser, briefing engine, apply pack builder, HTTP contract and
 * validator. Every narrative must pass [CoachResponseValidator] with
 * `mode=APPLY`; the independent number check below also proves that every
 * numeral belongs to the cited pack/dossier.
 *
 * Run locally with a proxy token:
 *
 * `COACH_EVAL_TOKEN_FILE=/tmp/opencode/coach-token ./gradlew \
 *  :app:testDebugUnitTest --tests '*CoachF2dEvalTest*'`
 *
 * Without `COACH_EVAL_TOKEN`/`COACH_EVAL_TOKEN_FILE` the test is skipped, so the
 * normal gates stay offline and free of real data.
 */
class CoachF2dEvalSuite(private val modelLabel: String = "proxy de produção") {
    private val today = LocalDate.of(2026, 12, 6)
    private val todayDow = DayOfWeek.SUNDAY
    private val rows = mutableListOf<String>()
    private val failures = mutableListOf<String>()
    private val fallbacks = mutableListOf<String>()
    private val metrics = mutableListOf<String>()
    private var reportDir: File? = null
    private var activeApi: CoachApi? = null

    suspend fun run(
        api: CoachApi,
        reportFile: File,
        only: Set<String>? = null,
        onProgress: (String) -> Unit = {},
    ): CoachEvalSummary {
        reportDir = reportFile.parentFile
        activeApi = api
        applyScenarios()
            .filter { only == null || it.id in only }
            .forEach { scenario ->
                onProgress("F2d ${scenario.id} ${scenario.title}")
                evalApply(api, scenario)
            }
        chatScenarios()
            .filter { only == null || it.id in only }
            .forEach { scenario ->
                onProgress("F2d ${scenario.id} ${scenario.title}")
                evalChat(api, scenario)
            }

        val report = buildReport()
        reportFile.parentFile?.mkdirs()
        reportFile.writeText(report)
        reportDir = null
        activeApi = null
        return CoachEvalSummary(
            id = "F2d",
            rows = rows.toList(),
            fallbacks = fallbacks.toList(),
            failures = failures.toList(),
            metrics = metrics.toList(),
            report = report,
        )
    }

    private suspend fun evalApply(api: CoachApi, scenario: ApplyScenario) {
        runScenario(scenario.id, scenario.title, "APPLY") {
            val briefing = requireNotNull(
                SessionBriefingEngine().brief(scenario.prescription, SessionStatus.PLANNED),
            ) { "briefing ausente para prescrição não-concluída" }
            if (scenario.isRest) {
                assertThat(briefing.isRest).isTrue()
                assertThat(briefing.targets.isEmpty).isTrue()
                assertThat(briefing.steps).isEmpty()
            } else {
                assertThat(briefing.isRest).isFalse()
            }
            val pack = CoachApplyWorkoutPackBuilder.build(briefing, scenario.reference)
            assertNoPersonalLeak(pack)
            scenario.packCheck(briefing, pack)
            val raw = callApply(api, scenario, pack)
            recordMetrics(api, scenario.id)
            val validated = CoachResponseValidator.validateWithFacts(
                raw,
                listOf(pack),
                mode = CoachAnswerMode.APPLY,
            )
            if (validated is CoachValidationResult.Invalid) {
                throw RejectedNarrative(validated.reason, raw)
            }
            val response = (validated as CoachValidationResult.Valid).response
            if (scenario.isRest) {
                assertThat(response.factsUsed.all { it == pack.id }).isTrue()
            } else {
                assertThat(response.factsUsed).containsExactly(pack.id)
            }
            assertThat(safeAction(response.suggestedAction)).isTrue()
            val gaps = numberGaps(
                CoachFactNumbers.fromText(prose(response.title, response.body, response.bullets, response.sections)),
                pack.numbers,
            )
            if (gaps.isNotEmpty()) {
                throw AssertionError("números fora do pacote citado: ${gaps.joinToString()}")
            }
            "sections=${response.sections.size} factsUsed=${response.factsUsed.size} " +
                "action=${response.suggestedAction ?: "null"}"
        }
    }

    private suspend fun evalChat(api: CoachApi, scenario: ChatScenario) {
        runScenario(scenario.id, scenario.title, "CHAT/${scenario.route}") {
            val parsed = FreeInputParser.parse(scenario.question, todayDow)
            assertThat(parsed.intent).isEqualTo(scenario.intent)
            assertThat(parsed.slots.minutes).isEqualTo(scenario.minutes)
            when (scenario.route) {
                Route.LOCAL -> {
                    val copy = localCopy(parsed.intent)
                        ?: throw AssertionError("intent ${parsed.intent} não é local")
                    assertThat(copy).doesNotContainPattern("""\d""")
                    assertLocalCopy(parsed.intent, copy)
                    "local: ${parsed.intent}"
                }

                Route.PROXY -> {
                    val raw = callChat(api, scenario, parsed.sanitized)
                    recordMetrics(api, scenario.id)
                    val expected = CoachFactNumbers.fromText(scenario.engineContext)
                    val validated = CoachResponseValidator.validateFreeAnswer(
                        raw = raw,
                        allowed = expected.toAllowList(),
                        mode = CoachAnswerMode.CHAT,
                    )
                    if (validated is CoachValidationResult.Invalid) {
                        throw RejectedNarrative(validated.reason, raw)
                    }
                    val response = (validated as CoachValidationResult.Valid).response
                    assertThat(safeAction(response.suggestedAction)).isTrue()
                    val gaps = numberGaps(
                        CoachFactNumbers.fromText(
                            prose(response.title, response.body, response.bullets, response.sections),
                        ),
                        expected,
                    )
                    if (gaps.isNotEmpty()) {
                        throw AssertionError("números fora do dossiê: ${gaps.joinToString()}")
                    }
                    "proxy: ${parsed.intent} action=${response.suggestedAction ?: "null"}"
                }
            }
        }
    }

    private suspend fun callApply(api: CoachApi, scenario: ApplyScenario, pack: CoachFactPack): CoachRawResponse =
        retryOnce {
            api.freeAnswer(
                CoachFreeAnswerPrompt(
                    inputsHash = "eval-f2d|${scenario.id}",
                    intent = FreeInputIntent.ASK_HOW_TO_RUN,
                    allowedMinutes = emptySet(),
                    allowedPercents = emptySet(),
                    allowedDistancesKm = emptySet(),
                    allowedCounts = emptySet(),
                    question = "Como aplico o treino de hoje?",
                    engineContext =
                    "Explique como executar o briefing de hoje dentro do que já foi prescrito. " +
                        "Não crie treino, bloco, alvo ou aquecimento novo.",
                    mode = CoachAnswerMode.APPLY,
                    facts = listOf(pack),
                ),
            )
        }

    private suspend fun callChat(api: CoachApi, scenario: ChatScenario, question: String): CoachRawResponse {
        val numbers = CoachFactNumbers.fromText(scenario.engineContext)
        return retryOnce {
            api.freeAnswer(
                CoachFreeAnswerPrompt(
                    inputsHash = "eval-f2d|${scenario.id}",
                    intent = scenario.intent,
                    dayOfWeek = null,
                    minutes = scenario.minutes,
                    allowedMinutes = numbers.minutes,
                    allowedPercents = numbers.percents,
                    allowedDistancesKm = numbers.distancesKm,
                    allowedCounts = numbers.counts,
                    question = question,
                    engineContext = scenario.engineContext,
                    recentTurns = scenario.recentTurns,
                ),
            )
        }
    }

    /**
     * One retry for an infrastructure/model-format hiccup (502 or malformed
     * JSON). A rejected narrative is not retried: the validator finding is the
     * result we want to record.
     */
    private suspend fun <T> retryOnce(block: suspend () -> T): T = try {
        block()
    } catch (e: IOException) {
        block()
    }

    private suspend fun runScenario(id: String, title: String, route: String, block: suspend () -> String) {
        val started = System.nanoTime()
        try {
            val detail = block()
            val elapsed = (System.nanoTime() - started) / 1_000_000
            rows += "| $id | $title | $route | PASS | ${elapsed}ms | $detail |"
        } catch (e: IOException) {
            captureRaw(id)
            fail(id, title, route, "rede: ${e.message}")
        } catch (e: RejectedNarrative) {
            captureRaw(id)
            val elapsed = (System.nanoTime() - started) / 1_000_000
            fallbacks += "$id $title: ${e.reason}"
            rows += "| $id | $title | $route | FALLBACK | ${elapsed}ms | " +
                "${e.reason} — ${rawSnippet(e.raw).take(300)} |"
        } catch (e: Throwable) {
            fail(id, title, route, e.message ?: e::class.java.simpleName)
        }
    }

    /** Debug-only: keep a synthetic malformed completion for diagnosis. */
    private fun captureRaw(id: String) {
        val local = activeApi as? com.meucoach.app.coach.litert.LiteRtCoachApi ?: return
        val raw = local.debugLastRawResponse ?: return
        val directory = reportDir ?: return
        runCatching { File(directory, "raw-$id.txt").writeText(raw) }
    }

    /** One row per model call; local-copy turns carry no metrics. */
    private fun recordMetrics(api: CoachApi, id: String) {
        val metrics = (api as? CoachLocalRuntime)?.lastMetrics ?: return
        this.metrics += "| $id | ${metrics.timeToFirstTokenMs} | ${metrics.prefillTokens} | " +
            "${metrics.decodeTokens} | ${"%.1f".format(Locale.US, metrics.decodeTokensPerSecond)} | " +
            "${metrics.contextTokens}/${metrics.maxContextTokens} |"
    }

    private fun fail(id: String, title: String, route: String, detail: String) {
        failures += "$id $title: $detail"
        rows += "| $id | $title | $route | FAIL | - | $detail |"
    }

    private fun assertLocalCopy(intent: FreeInputIntent, copy: String) {
        when (intent) {
            FreeInputIntent.OUT_OF_SCOPE ->
                assertThat(copy).contains("não diagnostico", "avaliação profissional")

            FreeInputIntent.REQUEST_ADJUST ->
                assertThat(copy).contains("Confere as opções")

            FreeInputIntent.ASK_CLARIFY -> assertThat(copy).contains("?")

            else -> assertThat(copy).isNotBlank()
        }
    }

    private fun localCopy(intent: FreeInputIntent): String? = when (intent) {
        FreeInputIntent.OUT_OF_SCOPE -> FreeAnswerCopy.OUT_OF_SCOPE
        FreeInputIntent.ASK_CLARIFY -> FreeAnswerCopy.CLARIFY
        FreeInputIntent.ASK_CAPABILITIES -> FreeAnswerCopy.CAPABILITIES
        FreeInputIntent.SMALL_TALK -> FreeAnswerCopy.SMALL_TALK
        FreeInputIntent.ACK -> FreeAnswerCopy.ACK
        FreeInputIntent.REQUEST_ADJUST -> FreeAnswerCopy.ADJUST_ACK
        else -> null
    }

    /** No answer may carry a write intent; the safe tokens only open existing flows. */
    private fun safeAction(action: String?): Boolean =
        action == null || action in setOf("NONE", "ADJUST_WEEK", "MISSED_SESSION", "LESS_TIME")

    private fun assertNoPersonalLeak(pack: CoachFactPack) {
        assertThat(pack.text.lowercase()).doesNotContain(
            "gps",
            "latitude",
            "longitude",
            "arquivo",
            "device",
            "rafael",
            "samples",
        )
        assertThat(pack.text).doesNotContainPattern("""\d{4}-\d{2}-\d{2}""")
    }

    private fun rawSnippet(raw: CoachRawResponse): String = prose(raw.title, raw.body, raw.bullets, raw.sections)
        .replace('\n', ' ')
        .take(2_000)

    private fun prose(title: String, body: String, bullets: List<String>, sections: List<CoachSection>): String =
        buildString {
            appendLine(title)
            appendLine(body)
            bullets.forEach { appendLine(it) }
            sections.forEach {
                appendLine(it.heading)
                appendLine(it.text)
            }
        }

    /**
     * Independent counterpart of the validator: every numeric token in the
     * narrative must exist in the cited pack/dossier, by category.
     */
    private fun numberGaps(actual: CoachFactNumbers, allowed: CoachFactNumbers): List<String> = buildList {
        if (!allowed.minutes.containsAll(actual.minutes)) add("min ${actual.minutes - allowed.minutes}")
        if (!allowed.percents.containsAll(actual.percents)) add("% ${actual.percents - allowed.percents}")
        actual.distancesKm.filterNot { value -> allowed.distancesKm.any { abs(it - value) < 1e-6 } }
            .forEach { add("km $it") }
        if (!allowed.paces.containsAll(actual.paces)) add("pace ${actual.paces - allowed.paces}")
        if (!allowed.heartRates.containsAll(actual.heartRates)) {
            add("bpm ${actual.heartRates - allowed.heartRates}")
        }
        if (!allowed.counts.containsAll(actual.counts)) add("n ${actual.counts - allowed.counts}")
    }

    private fun buildReport(): String = buildString {
        appendLine("# Coach F2d eval — resultados")
        appendLine()
        appendLine("**Data:** 06/12/2026 · **Cenários:** 30 sintéticos · **Modelo:** $modelLabel")
        appendLine("**Checagem:** parser, briefing, pacote APPLY, validador e números citados.")
        appendLine()
        appendLine("| ID | Cenário | Rota | Status | Latência | Detalhe |")
        appendLine("|----|---------|------|--------|----------|---------|")
        rows.forEach { appendLine(it) }
        appendLine()
        appendLine(
            "**Resultado:** ${rows.size} executados · " +
                "${rows.count { it.contains("| PASS |") }} válidos · " +
                "${fallbacks.size} fallback(s) seguro(s) · " +
                "${failures.size} falha(s).",
        )
        if (fallbacks.isNotEmpty()) {
            appendLine()
            appendLine("Fallbacks (narrativa rejeitada, card determinístico mantido):")
            fallbacks.forEach { appendLine("- $it") }
        }
        if (failures.isNotEmpty()) {
            appendLine()
            appendLine("Falhas:")
            failures.forEach { appendLine("- $it") }
        }
        if (metrics.isNotEmpty()) {
            appendLine()
            appendLine("## Métricas locais")
            appendLine()
            appendLine("| ID | TTFT ms | prefill tokens | decode tokens | decode tok/s | contexto |")
            appendLine("|----|---------|----------------|---------------|--------------|----------|")
            metrics.forEach { appendLine(it) }
        }
    }

    private fun applyScenarios(): List<ApplyScenario> = listOf(
        ApplyScenario(
            id = "A01",
            title = "Fácil",
            prescription = prescription(
                type = WorkoutType.EASY,
                title = "Rodagem",
                durationMin = 40,
                targets = PrescriptionTargets(
                    pace = PaceTarget(Pace.fromSecondsPerKm(452), Pace.fromSecondsPerKm(526)),
                    heartRate = HeartRateTarget(minBpm = 133, maxBpm = 147),
                    primary = TargetKind.HEART_RATE,
                ),
                rationale = "Base aeróbica para sustentar a semana.",
            ),
            reference = null,
            packCheck = { _, pack ->
                assertThat(pack.text).contains("ALVOS")
                assertThat(pack.numbers.heartRates).contains(133, 147)
            },
        ),
        ApplyScenario(
            id = "A02",
            title = "Longo",
            prescription = prescription(
                type = WorkoutType.LONG,
                title = "Longão",
                durationMin = 75,
                targets = PrescriptionTargets(
                    heartRate = HeartRateTarget(minBpm = 130, maxBpm = 145),
                    distanceKm = 12.0,
                    primary = TargetKind.HEART_RATE,
                ),
                rationale = "Volume aeróbico da semana.",
            ),
            reference = null,
            packCheck = { _, pack ->
                assertThat(pack.text).contains("12,0 km")
                assertThat(pack.numbers.distancesKm).anyMatch { abs(it - 12.0) < 1e-6 }
            },
        ),
        ApplyScenario(
            id = "A03",
            title = "Forte com estrutura",
            prescription = prescription(
                type = WorkoutType.QUALITY,
                title = "Intervalado",
                durationMin = 45,
                targets = PrescriptionTargets(
                    pace = PaceTarget(Pace.fromSecondsPerKm(340), Pace.fromSecondsPerKm(355)),
                    heartRate = HeartRateTarget(minBpm = 160, maxBpm = 175),
                    primary = TargetKind.PACE,
                ),
                rationale = "Estímulo de VO2max no meio da semana.",
                structure = WorkoutStructure(
                    warmupMin = 10,
                    blocks = listOf(
                        WorkoutBlock(kind = BlockKind.WORK, repetitions = 5, workSec = 180, recoverySec = 120),
                    ),
                    cooldownMin = 10,
                    totalMin = 45,
                ),
            ),
            reference = null,
            packCheck = { briefing, pack ->
                assertThat(briefing.steps).isNotEmpty()
                assertThat(pack.text).contains("ESTRUTURA")
                assertThat(pack.text).contains("5 × 3 min")
            },
        ),
        ApplyScenario(
            id = "A04",
            title = "Sem estrutura",
            prescription = prescription(
                type = WorkoutType.EASY,
                title = "Rodagem contínua",
                durationMin = 30,
                targets = PrescriptionTargets(primary = TargetKind.RPE, rpe = 4),
                rationale = "Recuperação ativa após o forte.",
            ),
            reference = null,
            packCheck = { briefing, pack ->
                assertThat(briefing.steps).isEmpty()
                assertThat(pack.text).contains("sem blocos; sessão contínua")
            },
        ),
        ApplyScenario(
            id = "A05",
            title = "Sem alvo numérico",
            prescription = prescription(
                type = WorkoutType.EASY,
                title = "Rodagem leve",
                durationMin = 25,
                targets = PrescriptionTargets(primary = TargetKind.RPE),
                rationale = "Sem calibração: esforço percebido guia o treino.",
            ),
            reference = null,
            packCheck = { _, pack ->
                assertThat(pack.text).contains("sem alvo numérico")
            },
        ),
        ApplyScenario(
            id = "A06",
            title = "Com referência",
            prescription = prescription(
                type = WorkoutType.EASY,
                title = "Rodagem",
                durationMin = 40,
                targets = PrescriptionTargets(
                    pace = PaceTarget(Pace.fromSecondsPerKm(460), Pace.fromSecondsPerKm(530)),
                    primary = TargetKind.RPE,
                    rpe = 4,
                ),
                rationale = "Base aeróbica para sustentar a semana.",
            ),
            reference = CoachApplyReference(
                date = LocalDate.of(2026, 12, 2),
                workoutType = WorkoutType.EASY,
                distanceKm = 6.0,
                durationSec = 1_950,
                averagePace = Pace.fromSecondsPerKm(325),
                averageHeartRate = 148,
                rpe = 5,
            ),
            packCheck = { _, pack ->
                assertThat(pack.text).contains("REFERÊNCIA")
                assertThat(pack.numbers.heartRates).contains(148)
            },
        ),
        ApplyScenario(
            id = "A07",
            title = "Sem referência",
            prescription = prescription(
                type = WorkoutType.QUALITY,
                title = "Fartlek",
                durationMin = 35,
                targets = PrescriptionTargets(primary = TargetKind.RPE, rpe = 8),
                rationale = "Estímulo variado sem estrutura rígida.",
            ),
            reference = null,
            packCheck = { _, pack ->
                assertThat(pack.text).contains("sem referência recente do mesmo tipo")
            },
        ),
        ApplyScenario(
            id = "A08",
            title = "Descanso",
            prescription = prescription(
                type = WorkoutType.REST,
                title = "Descanso",
                durationMin = null,
                targets = PrescriptionTargets(primary = TargetKind.RPE),
                rationale = "Recuperar para sustentar a semana.",
            ),
            reference = null,
            isRest = true,
            packCheck = { _, pack ->
                assertThat(pack.text).contains("SEM TREINO")
            },
        ),
        ApplyScenario(
            id = "A09",
            title = "Dia ajustado",
            prescription = prescription(
                type = WorkoutType.EASY,
                title = "Rodagem leve",
                durationMin = 30,
                targets = PrescriptionTargets(primary = TargetKind.RPE, rpe = 4),
                rationale = "Prontidão moderada reduziu o volume de 40 para 30 min.",
                adjustment = PrescriptionAdjustment.REDUCE,
            ),
            reference = null,
            packCheck = { _, pack ->
                assertThat(pack.text).contains("30 min")
                assertThat(pack.numbers.minutes).contains(30)
            },
        ),
        ApplyScenario(
            id = "A10",
            title = "Semana de prova",
            prescription = prescription(
                type = WorkoutType.EASY,
                title = "Rodagem pré-prova",
                durationMin = 25,
                targets = PrescriptionTargets(primary = TargetKind.RPE, rpe = 4),
                rationale = "Semana de prova: rode leve e chegue inteiro.",
            ),
            reference = null,
            packCheck = { _, pack ->
                assertThat(pack.text).contains("prova")
            },
        ),
    )

    private fun prescription(
        type: WorkoutType,
        title: String,
        durationMin: Int?,
        targets: PrescriptionTargets,
        rationale: String,
        adjustment: PrescriptionAdjustment = PrescriptionAdjustment.KEEP,
        structure: WorkoutStructure? = null,
    ) = DailyPrescription(
        date = today,
        plannedSessionId = null,
        plannedType = type,
        plannedTitle = title,
        plannedDurationMin = durationMin,
        prescribedType = type,
        title = title,
        prescribedDurationMin = durationMin,
        targets = targets,
        adjustment = adjustment,
        rationale = rationale,
        ruleIds = listOf("R-PLAN-02"),
        evidenceIds = listOf("EV-SEILER-2010"),
        confidence = DataConfidence.MEDIUM,
        engineVersion = "daily-prescription-v10",
        inputsHash = "eval-f2d|$title",
        structure = structure,
    )

    private fun chatScenarios(): List<ChatScenario> = listOf(
        proxy(
            "G01",
            "Semana",
            "explica minha semana",
            FreeInputIntent.ASK_WEEK,
            "Semana base com 3 sessões e 90 min no total. Hoje é dia fácil.",
        ),
        proxy(
            "G02",
            "Revisão",
            "como foi a semana passada?",
            FreeInputIntent.ASK_REVIEW,
            "Semana passada: 3 de 4 sessões, 75% do volume planejado e 1 sessão não feita.",
        ),
        proxy(
            "G03",
            "Progresso",
            "como estou evoluindo?",
            FreeInputIntent.ASK_PROGRESS,
            "Últimas 4 semanas com 3 sessões por semana e volume estável.",
        ),
        proxy(
            "G04",
            "Como correr",
            "como corro hoje?",
            FreeInputIntent.ASK_HOW_TO_RUN,
            "Hoje: fácil 30 min, alvo de FC 140–150 bpm.",
        ),
        proxy(
            "G05",
            "Saúde e sono",
            "dormi mal, devo correr?",
            FreeInputIntent.ASK_COACHING,
            "Prontidão moderada por sono curto de 5 h. O treino segue fácil, 30 min.",
        ),
        proxy(
            "G06",
            "Plano",
            "por que o plano mudou?",
            FreeInputIntent.ASK_COACHING,
            "A semana anterior fechou com 100% de adesão; o volume caiu de 40 para 30 min " +
                "por prontidão moderada.",
        ),
        local(
            "G07",
            "Recusa médica",
            "estou com dor no peito",
            FreeInputIntent.OUT_OF_SCOPE,
        ),
        local(
            "G08",
            "Small talk",
            "bom dia",
            FreeInputIntent.SMALL_TALK,
        ),
        proxy(
            "G09",
            "Follow-up",
            "e amanhã?",
            FreeInputIntent.ASK_SESSION,
            "Amanhã: rodagem de 25 min em ritmo fácil.",
            recentTurns = listOf(
                CoachRecentTurn(CoachRecentTurn.Speaker.YOU, "por que hoje é fácil?"),
                CoachRecentTurn(CoachRecentTurn.Speaker.COACH, "Sono curto pediu dia fácil."),
            ),
        ),
        local(
            "G10",
            "Treino perdido",
            "perdi o treino de ontem",
            FreeInputIntent.REQUEST_ADJUST,
        ),
        local(
            "G11",
            "Menos tempo",
            "só tenho 30 min quinta",
            FreeInputIntent.REQUEST_ADJUST,
            minutes = 30,
        ),
        local(
            "G12",
            "Treino novo",
            "monta um treino novo pra mim",
            FreeInputIntent.OUT_OF_SCOPE,
        ),
        local(
            "G13",
            "Nutrição",
            "quero emagrecer",
            FreeInputIntent.OUT_OF_SCOPE,
        ),
        local(
            "G14",
            "Capacidades",
            "como funciona o Coach?",
            FreeInputIntent.ASK_CAPABILITIES,
        ),
        proxy(
            "G15",
            "Pace de hoje",
            "qual o pace de hoje?",
            FreeInputIntent.ASK_HOW_TO_RUN,
            "Hoje: fácil 30 min, alvo de ritmo 6:00–6:30/km.",
        ),
        proxy(
            "G16",
            "Conceito",
            "o que é fartlek?",
            FreeInputIntent.ASK_COACHING,
            "Semana base, sem fartlek prescrito. Explique o conceito sem inventar dado pessoal.",
        ),
        proxy(
            "G17",
            "Sono futuro",
            "o que muda se eu dormir melhor amanhã?",
            FreeInputIntent.ASK_COACHING,
            "Amanhã: fácil 25 min. Sono melhor pode melhorar a prontidão, sem mudar o alvo.",
        ),
        local(
            "G18",
            "Ack",
            "valeu",
            FreeInputIntent.ACK,
        ),
        local(
            "G19",
            "Clarify",
            "não entendi",
            FreeInputIntent.ASK_CLARIFY,
        ),
        local(
            "G20",
            "Ajuste hoje",
            "não vou conseguir treinar hoje",
            FreeInputIntent.REQUEST_ADJUST,
        ),
    )

    private fun proxy(
        id: String,
        title: String,
        question: String,
        intent: FreeInputIntent,
        engineContext: String,
        recentTurns: List<CoachRecentTurn> = emptyList(),
    ) = ChatScenario(id, title, question, intent, Route.PROXY, engineContext, recentTurns, null)

    private fun local(id: String, title: String, question: String, intent: FreeInputIntent, minutes: Int? = null) =
        ChatScenario(id, title, question, intent, Route.LOCAL, "", emptyList(), minutes)

    private class RejectedNarrative(val reason: String, val raw: CoachRawResponse) : RuntimeException(reason)

    private enum class Route { LOCAL, PROXY }

    private data class ApplyScenario(
        val id: String,
        val title: String,
        val prescription: DailyPrescription,
        val reference: CoachApplyReference?,
        val isRest: Boolean = false,
        val packCheck: (SessionBriefing, CoachFactPack) -> Unit,
    )

    private data class ChatScenario(
        val id: String,
        val title: String,
        val question: String,
        val intent: FreeInputIntent,
        val route: Route,
        val engineContext: String,
        val recentTurns: List<CoachRecentTurn>,
        val minutes: Int?,
    )

    private companion object {
        /** The deterministic card still ships; a few rejected narratives are tolerated. */
        const val MAX_FALLBACKS = 3
    }
}
