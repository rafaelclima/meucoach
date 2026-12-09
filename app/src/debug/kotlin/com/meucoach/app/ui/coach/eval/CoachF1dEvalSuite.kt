package com.meucoach.app.ui.coach.eval

import com.meucoach.app.coach.CoachLocalRuntime
import com.meucoach.app.ui.coach.FreeAnswerCopy
import com.meucoach.core.data.coach.CoachApi
import com.meucoach.core.domain.coach.CoachAnswerMode
import com.meucoach.core.domain.coach.CoachFactNumbers
import com.meucoach.core.domain.coach.CoachFactPack
import com.meucoach.core.domain.coach.CoachFreeAnswerPrompt
import com.meucoach.core.domain.coach.CoachMissingFact
import com.meucoach.core.domain.coach.CoachRawResponse
import com.meucoach.core.domain.coach.CoachRecentTurn
import com.meucoach.core.domain.coach.CoachResponseValidator
import com.meucoach.core.domain.coach.CoachRunAnalysisCalculator
import com.meucoach.core.domain.coach.CoachRunAnalysisPackBuilder
import com.meucoach.core.domain.coach.CoachRunInput
import com.meucoach.core.domain.coach.CoachSection
import com.meucoach.core.domain.coach.CoachValidationResult
import com.meucoach.core.domain.coach.FreeInputIntent
import com.meucoach.core.domain.coach.FreeInputParser
import com.meucoach.core.domain.feedback.ComparisonPlan
import com.meucoach.core.domain.feedback.SessionComparison
import com.meucoach.core.domain.feedback.SessionComparisonCalculator
import com.meucoach.core.domain.feedback.SessionComparisonKind
import com.meucoach.core.domain.prescription.HeartRateTarget
import com.meucoach.core.domain.prescription.PaceTarget
import com.meucoach.core.domain.prescription.PlannedSession
import com.meucoach.core.domain.prescription.PrescriptionTargets
import com.meucoach.core.domain.prescription.TargetKind
import com.meucoach.core.domain.prescription.WorkoutType
import com.meucoach.core.domain.readiness.ReadinessComponent
import com.meucoach.core.domain.readiness.ReadinessFlag
import com.meucoach.core.domain.readiness.ReadinessResult
import com.meucoach.core.model.ActivityLap
import com.meucoach.core.model.ActivitySample
import com.meucoach.core.model.ActivitySource
import com.meucoach.core.model.ActivitySummary
import com.meucoach.core.model.DailyCheckIn
import com.meucoach.core.model.DataConfidence
import com.meucoach.core.model.Distance
import com.meucoach.core.model.Pace
import com.meucoach.core.model.ReadinessLevel
import com.meucoach.core.model.Sport
import org.assertj.core.api.Assertions.assertThat
import java.io.File
import java.io.IOException
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Opt-in live eval for ADR 0078 F1d (10 run analyses + 20 non-regression turns).
 *
 * The scenarios are synthetic by construction: no real health data, GPS, name,
 * file or exact activity timestamp. The same production pieces the app uses are
 * exercised — parser, run calculator, pack builder, HTTP contract and validator.
 * Every narrative must pass [CoachResponseValidator]; the independent number
 * check below also proves that every numeral belongs to the cited pack/dossier.
 *
 * Run locally with a proxy token:
 *
 * `COACH_EVAL_TOKEN_FILE=/tmp/opencode/coach-token ./gradlew \
 *  :app:testDebugUnitTest --tests '*CoachF1dEvalTest*'`
 *
 * Without `COACH_EVAL_TOKEN`/`COACH_EVAL_TOKEN_FILE` the test is skipped, so the
 * normal gates stay offline and free of real data.
 */
class CoachF1dEvalSuite(private val modelLabel: String = "proxy de produção") {
    private val today = LocalDate.of(2026, 12, 5)
    private val todayDow = DayOfWeek.SATURDAY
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
        runScenarios()
            .filter { only == null || it.id in only }
            .forEach { scenario ->
                onProgress("F1d ${scenario.id} ${scenario.title}")
                evalRun(api, scenario)
            }
        chatScenarios()
            .filter { only == null || it.id in only }
            .forEach { scenario ->
                onProgress("F1d ${scenario.id} ${scenario.title}")
                evalChat(api, scenario)
            }

        val report = buildReport()
        reportFile.parentFile?.mkdirs()
        reportFile.writeText(report)
        reportDir = null
        activeApi = null
        return CoachEvalSummary(
            id = "F1d",
            rows = rows.toList(),
            fallbacks = fallbacks.toList(),
            failures = failures.toList(),
            metrics = metrics.toList(),
            report = report,
        )
    }

    private suspend fun evalRun(api: CoachApi, scenario: RunScenario) {
        runScenario(scenario.id, scenario.title, "ANALYSIS") {
            val analysis = CoachRunAnalysisCalculator.calculate(scenario.input)
            assertThat(analysis.sport).isEqualTo(scenario.sport)
            assertThat(analysis.missing).isEqualTo(scenario.missing)
            if (scenario.freeRun) {
                assertThat(analysis.comparison?.kind).isEqualTo(SessionComparisonKind.FREE_RUN)
            } else {
                assertThat(analysis.comparison?.kind).isEqualTo(SessionComparisonKind.LINKED)
            }
            val pack = CoachRunAnalysisPackBuilder.build(analysis)
            assertNoPersonalLeak(pack)
            val raw = callAnalysis(api, scenario, pack)
            recordMetrics(api, scenario.id)
            val validated = CoachResponseValidator.validateWithFacts(raw, listOf(pack))
            if (validated is CoachValidationResult.Invalid) {
                throw RejectedNarrative(validated.reason, raw)
            }
            val response = (validated as CoachValidationResult.Valid).response
            assertThat(response.factsUsed).isNotEmpty()
            assertThat(response.factsUsed).containsExactly(pack.id)
            assertThat(safeAction(response.suggestedAction)).isTrue()
            val gaps = numberGaps(
                CoachFactNumbers.fromText(prose(response.title, response.body, response.bullets, response.sections)),
                pack.numbers,
            )
            if (gaps.isNotEmpty()) {
                throw AssertionError("números fora do pacote citado: ${gaps.joinToString()}")
            }
            "factsUsed=${response.factsUsed.size} action=${response.suggestedAction ?: "null"}"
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

    private suspend fun callAnalysis(api: CoachApi, scenario: RunScenario, pack: CoachFactPack): CoachRawResponse =
        retryOnce {
            api.freeAnswer(
                CoachFreeAnswerPrompt(
                    inputsHash = "eval-f1d|${scenario.id}",
                    intent = FreeInputIntent.ANALYZE_LAST_RUN,
                    allowedMinutes = emptySet(),
                    allowedPercents = emptySet(),
                    allowedDistancesKm = emptySet(),
                    question = "Analise minha última corrida.",
                    engineContext = "Analise a última corrida usando apenas os fatos enviados nos pacotes.",
                    mode = CoachAnswerMode.ANALYSIS,
                    facts = listOf(pack),
                ),
            )
        }

    private suspend fun callChat(api: CoachApi, scenario: ChatScenario, question: String): CoachRawResponse {
        val numbers = CoachFactNumbers.fromText(scenario.engineContext)
        return retryOnce {
            api.freeAnswer(
                CoachFreeAnswerPrompt(
                    inputsHash = "eval-f1d|${scenario.id}",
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
        appendLine("# Coach F1d eval — resultados")
        appendLine()
        appendLine("**Data:** 05/12/2026 · **Cenários:** 30 sintéticos · **Modelo:** $modelLabel")
        appendLine("**Checagem:** parser, calculadora, pacote, validador e números citados.")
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

    private fun runScenarios(): List<RunScenario> = listOf(
        linkedRun(),
        freeRun(),
        treadmillRun(),
        noHeartRateRun(),
        noSplitsRun(),
        adjustedPrescriptionRun(),
        restAfterRun(),
        raceRun(),
        shortRun(),
        longRun(),
    )

    private fun linkedRun(): RunScenario {
        val date = LocalDate.of(2026, 12, 1)
        val base = runInput(
            id = "eval-linked",
            date = date,
            durationSec = 1_800,
            distanceM = 5_000.0,
            movingTimeSec = 1_750,
            averageHeartRate = 150,
            maxHeartRate = 170,
            cadenceSpm = 172,
            elevationGainM = 40.0,
            laps = laps(5, 360, 1_000.0, 145, 160),
        )
        return RunScenario(
            id = "R01",
            title = "Corrida vinculada",
            input = base.copy(
                comparison = linked(base, "Fácil 30 min", 30, 5.0, 350, 380, 140, 160, 5),
                readiness = readiness(),
                checkIn = checkIn(date),
                nextSession = session(date.plusDays(2), WorkoutType.EASY, "Fácil 30 min", 30),
            ),
            sport = Sport.RUNNING,
            missing = emptySet(),
        )
    }

    private fun freeRun(): RunScenario {
        val date = LocalDate.of(2026, 12, 2)
        val base = runInput(
            id = "eval-free",
            date = date,
            durationSec = 1_500,
            distanceM = 4_200.0,
            movingTimeSec = 1_480,
            averageHeartRate = 148,
            maxHeartRate = 165,
            cadenceSpm = 168,
            elevationGainM = 25.0,
            laps = laps(4, 375, 1_050.0, 145, 162),
        )
        return RunScenario(
            id = "R02",
            title = "Corrida livre",
            input = base.copy(
                comparison = SessionComparisonCalculator.compare(null, summary(base)),
                readiness = readiness(),
                checkIn = checkIn(date),
                nextSession = session(date.plusDays(2), WorkoutType.EASY, "Fácil 30 min", 30),
            ),
            sport = Sport.RUNNING,
            missing = emptySet(),
            freeRun = true,
        )
    }

    private fun treadmillRun(): RunScenario {
        val date = LocalDate.of(2026, 12, 3)
        val duration = 1_800
        val distance = 5_000.0
        val base = runInput(
            id = "eval-treadmill",
            date = date,
            sport = Sport.TREADMILL,
            durationSec = duration,
            distanceM = distance,
            movingTimeSec = 1_780,
            averageHeartRate = 145,
            maxHeartRate = 165,
            cadenceSpm = 170,
            elevationGainM = null,
            samples = treadmillSamples(date, duration, distance, 150),
        )
        return RunScenario(
            id = "R03",
            title = "Esteira sem GPS",
            input = base.copy(
                comparison = SessionComparisonCalculator.compare(null, summary(base)),
                readiness = readiness(),
                checkIn = checkIn(date),
                nextSession = session(date.plusDays(2), WorkoutType.EASY, "Fácil 25 min", 25),
            ),
            sport = Sport.TREADMILL,
            missing = setOf(CoachMissingFact.ELEVATION),
            freeRun = true,
        )
    }

    private fun noHeartRateRun(): RunScenario {
        val date = LocalDate.of(2026, 12, 4)
        val base = runInput(
            id = "eval-no-hr",
            date = date,
            durationSec = 1_680,
            distanceM = 4_500.0,
            movingTimeSec = 1_650,
            averageHeartRate = null,
            maxHeartRate = null,
            cadenceSpm = 170,
            elevationGainM = 30.0,
            laps = laps(4, 420, 1_125.0, null, null),
        )
        return RunScenario(
            id = "R04",
            title = "Sem FC",
            input = base.copy(
                comparison = linked(base, "Fácil 28 min", 28, 4.5, 360, 390, 140, 160, null),
                readiness = readiness(),
                checkIn = checkIn(date),
                nextSession = session(date.plusDays(2), WorkoutType.EASY, "Fácil 30 min", 30),
            ),
            sport = Sport.RUNNING,
            missing = setOf(CoachMissingFact.HEART_RATE),
        )
    }

    private fun noSplitsRun(): RunScenario {
        val date = LocalDate.of(2026, 12, 5)
        val base = runInput(
            id = "eval-no-splits",
            date = date,
            durationSec = 1_920,
            distanceM = 5_000.0,
            movingTimeSec = 1_900,
            averageHeartRate = 150,
            maxHeartRate = 168,
            cadenceSpm = 171,
            elevationGainM = 35.0,
        )
        return RunScenario(
            id = "R05",
            title = "Sem laps",
            input = base.copy(
                comparison = linked(base, "Fácil 32 min", 32, 5.0, 380, 400, 140, 160, null),
                readiness = readiness(),
                checkIn = checkIn(date),
                nextSession = session(date.plusDays(2), WorkoutType.EASY, "Fácil 30 min", 30),
            ),
            sport = Sport.RUNNING,
            missing = setOf(CoachMissingFact.SPLITS, CoachMissingFact.HALVES),
        )
    }

    private fun adjustedPrescriptionRun(): RunScenario {
        val date = LocalDate.of(2026, 12, 6)
        val base = runInput(
            id = "eval-adjusted",
            date = date,
            durationSec = 1_800,
            distanceM = 4_800.0,
            movingTimeSec = 1_780,
            averageHeartRate = 155,
            maxHeartRate = 172,
            cadenceSpm = 174,
            elevationGainM = 20.0,
            laps = laps(4, 450, 1_200.0, 150, 168),
        )
        return RunScenario(
            id = "R06",
            title = "Prescrição ajustada",
            input = base.copy(
                comparison = linked(base, "Fácil 40 min", 40, 6.0, 360, 390, 140, 160, 6),
                readiness = readiness(),
                checkIn = checkIn(date),
                nextSession = session(date.plusDays(2), WorkoutType.EASY, "Fácil 30 min", 30),
            ),
            sport = Sport.RUNNING,
            missing = emptySet(),
        )
    }

    private fun restAfterRun(): RunScenario {
        val date = LocalDate.of(2026, 12, 7)
        val base = runInput(
            id = "eval-rest",
            date = date,
            durationSec = 1_800,
            distanceM = 5_000.0,
            movingTimeSec = 1_760,
            averageHeartRate = 148,
            maxHeartRate = 166,
            cadenceSpm = 169,
            elevationGainM = 15.0,
            laps = laps(5, 360, 1_000.0, 145, 162),
        )
        return RunScenario(
            id = "R07",
            title = "Dia de descanso após corrida",
            input = base.copy(
                comparison = SessionComparisonCalculator.compare(null, summary(base)),
                readiness = readiness(),
                checkIn = checkIn(date),
                nextSession = session(date.plusDays(1), WorkoutType.REST, "Descanso", null),
            ),
            sport = Sport.RUNNING,
            missing = emptySet(),
            freeRun = true,
        )
    }

    private fun raceRun(): RunScenario {
        val date = LocalDate.of(2026, 12, 13)
        val base = runInput(
            id = "eval-race",
            date = date,
            durationSec = 1_500,
            distanceM = 5_000.0,
            movingTimeSec = 1_490,
            averageHeartRate = 170,
            maxHeartRate = 185,
            cadenceSpm = 180,
            elevationGainM = 20.0,
            laps = laps(5, 300, 1_000.0, 168, 182),
        )
        return RunScenario(
            id = "R08",
            title = "Prova 5 km",
            input = base.copy(
                comparison = linked(base, "Prova 5 km", 25, 5.0, 300, 330, 165, 180, 9),
                readiness = readiness(),
                checkIn = checkIn(date),
                nextSession = session(date.plusDays(2), WorkoutType.EASY, "Recuperação 20 min", 20),
            ),
            sport = Sport.RUNNING,
            missing = emptySet(),
        )
    }

    private fun shortRun(): RunScenario {
        val date = LocalDate.of(2026, 12, 8)
        val base = runInput(
            id = "eval-short",
            date = date,
            durationSec = 720,
            distanceM = 2_000.0,
            movingTimeSec = 710,
            averageHeartRate = 140,
            maxHeartRate = 155,
            cadenceSpm = 165,
            elevationGainM = 10.0,
            laps = laps(2, 360, 1_000.0, 138, 152),
        )
        return RunScenario(
            id = "R09",
            title = "Corrida curta",
            input = base.copy(
                comparison = linked(base, "Fácil 12 min", 12, 2.0, 350, 380, 135, 155, null),
                readiness = readiness(),
                checkIn = checkIn(date),
                nextSession = session(date.plusDays(2), WorkoutType.EASY, "Fácil 30 min", 30),
            ),
            sport = Sport.RUNNING,
            missing = emptySet(),
        )
    }

    private fun longRun(): RunScenario {
        val date = LocalDate.of(2026, 12, 9)
        val base = runInput(
            id = "eval-long",
            date = date,
            durationSec = 5_400,
            distanceM = 15_000.0,
            movingTimeSec = 5_360,
            averageHeartRate = 145,
            maxHeartRate = 160,
            cadenceSpm = 168,
            elevationGainM = 120.0,
            laps = laps(5, 1_080, 3_000.0, 140, 158),
        )
        return RunScenario(
            id = "R10",
            title = "Corrida longa",
            input = base.copy(
                comparison = linked(base, "Longo 90 min", 90, 15.0, 350, 370, 140, 160, null),
                readiness = readiness(),
                checkIn = checkIn(date),
                nextSession = session(date.plusDays(1), WorkoutType.EASY, "Fácil 25 min", 25),
            ),
            sport = Sport.RUNNING,
            missing = emptySet(),
        )
    }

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

    private fun runInput(
        id: String,
        date: LocalDate,
        sport: Sport = Sport.RUNNING,
        durationSec: Int,
        distanceM: Double,
        movingTimeSec: Int? = durationSec,
        averageHeartRate: Int? = null,
        maxHeartRate: Int? = null,
        cadenceSpm: Int? = null,
        elevationGainM: Double? = null,
        laps: List<ActivityLap> = emptyList(),
        samples: List<ActivitySample> = emptyList(),
    ) = CoachRunInput(
        activityId = id,
        date = date,
        sport = sport,
        durationSec = durationSec,
        movingTimeSec = movingTimeSec,
        distanceM = distanceM,
        averagePace = null,
        averageHeartRate = averageHeartRate,
        maxHeartRate = maxHeartRate,
        averageCadenceSpm = cadenceSpm,
        elevationGainM = elevationGainM,
        laps = laps,
        samples = samples,
    )

    private fun laps(
        count: Int,
        durationSec: Int,
        distanceM: Double,
        averageHeartRate: Int?,
        maxHeartRate: Int?,
    ): List<ActivityLap> = (0 until count).map { index ->
        ActivityLap(
            index = index,
            durationSec = durationSec,
            distanceM = distanceM,
            averageHeartRate = averageHeartRate,
            maxHeartRate = maxHeartRate,
            elevationGainM = 5.0,
        )
    }

    private fun treadmillSamples(
        date: LocalDate,
        durationSec: Int,
        distanceM: Double,
        heartRate: Int,
    ): List<ActivitySample> {
        val start = date.atTime(12, 0).toInstant(ZoneOffset.UTC)
        val speed = distanceM / durationSec
        return (0..durationSec step 60).map { offset ->
            ActivitySample(
                offsetSec = offset,
                timestamp = start.plusSeconds(offset.toLong()),
                speedMps = speed,
                heartRate = heartRate,
            )
        }
    }

    private fun summary(input: CoachRunInput): ActivitySummary {
        val kilometers = input.distanceM / 1_000.0
        val pace = if (kilometers > 0.0) {
            Pace.fromSecondsPerKm((input.durationSec / kilometers).roundToInt())
        } else {
            null
        }
        return ActivitySummary(
            id = input.activityId,
            source = ActivitySource.FIT,
            sport = input.sport,
            startTime = input.date.atTime(12, 0).toInstant(ZoneOffset.UTC),
            durationSec = input.durationSec,
            distance = Distance.ofKilometers(kilometers),
            averageHeartRate = input.averageHeartRate,
            maxHeartRate = input.maxHeartRate,
            averagePace = pace,
            averageCadenceSpm = input.averageCadenceSpm,
        )
    }

    private fun linked(
        input: CoachRunInput,
        title: String,
        durationMin: Int,
        distanceKm: Double,
        fastPace: Int,
        slowPace: Int,
        minHeartRate: Int,
        maxHeartRate: Int,
        rpe: Int?,
    ): SessionComparison = SessionComparisonCalculator.compare(
        linkedPlan = ComparisonPlan(
            title = title,
            type = WorkoutType.EASY,
            durationMin = durationMin,
            targets = PrescriptionTargets(
                pace = PaceTarget(
                    fast = Pace.fromSecondsPerKm(fastPace),
                    slow = Pace.fromSecondsPerKm(slowPace),
                ),
                heartRate = HeartRateTarget(minBpm = minHeartRate, maxBpm = maxHeartRate),
                distanceKm = distanceKm,
                rpe = rpe,
                primary = TargetKind.HEART_RATE,
            ),
        ),
        activity = summary(input),
        rpe = rpe,
    )

    private fun readiness() = ReadinessResult(
        score = 78,
        level = ReadinessLevel.GREEN,
        confidence = DataConfidence.HIGH,
        components = mapOf(ReadinessComponent.SUBJECTIVE to 78),
        missing = emptySet(),
        flags = emptySet<ReadinessFlag>(),
    )

    private fun checkIn(date: LocalDate) = DailyCheckIn(
        date = date,
        sleepQuality = 4,
        fatigue = 2,
        soreness = 2,
        stress = 2,
    )

    private fun session(date: LocalDate, type: WorkoutType, title: String, durationMin: Int?) = PlannedSession(
        date = date,
        type = type,
        title = title,
        durationMin = durationMin,
        rationale = "Sessão sintética do eval.",
        ruleIds = listOf("R-PLAN-01"),
        evidenceIds = listOf("EV-SEILER-2010"),
        targets = PrescriptionTargets(primary = TargetKind.RPE),
    )

    private class RejectedNarrative(val reason: String, val raw: CoachRawResponse) : RuntimeException(reason)

    private enum class Route { LOCAL, PROXY }

    private data class RunScenario(
        val id: String,
        val title: String,
        val input: CoachRunInput,
        val sport: Sport,
        val missing: Set<CoachMissingFact>,
        val freeRun: Boolean = false,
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
