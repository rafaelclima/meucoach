package com.meucoach.core.data.coach

import com.meucoach.core.domain.coach.CoachFactPack
import com.meucoach.core.domain.coach.CoachFreeAnswerPrompt
import com.meucoach.core.domain.coach.CoachPrompt
import com.meucoach.core.domain.coach.CoachProvenance
import com.meucoach.core.domain.coach.CoachRawResponse
import com.meucoach.core.domain.coach.CoachReviewAdherence
import com.meucoach.core.domain.coach.CoachReviewIntensity
import com.meucoach.core.domain.coach.CoachReviewPrompt
import com.meucoach.core.domain.coach.CoachReviewQuality
import com.meucoach.core.domain.coach.CoachReviewReadiness
import com.meucoach.core.domain.coach.CoachReviewSleep
import com.meucoach.core.domain.coach.CoachReviewVolume
import com.meucoach.core.domain.coach.CoachSection
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException

enum class CoachKind(val path: String) {
    EXPLAIN("explain"),
    REVIEW("review"),
    REPLAN_SUGGEST("replan-suggest"),
    FREE_ANSWER("free-answer"),
}

interface CoachApi {
    @Throws(IOException::class)
    suspend fun explain(prompt: CoachPrompt, kind: CoachKind = CoachKind.EXPLAIN): CoachRawResponse

    @Throws(IOException::class)
    suspend fun review(prompt: CoachReviewPrompt): CoachRawResponse

    @Throws(IOException::class)
    suspend fun freeAnswer(prompt: CoachFreeAnswerPrompt): CoachRawResponse
}

/**
 * A local `CoachApi` that knows which model answered. The routing layer uses
 * this to stamp `CoachProvenance` without depending on the app module.
 */
interface CoachModelInfoProvider {
    val modelId: String?
}

class DisabledCoachApi : CoachApi {
    override suspend fun explain(prompt: CoachPrompt, kind: CoachKind): CoachRawResponse =
        throw IOException("coach disabled")

    override suspend fun review(prompt: CoachReviewPrompt): CoachRawResponse = throw IOException("coach disabled")

    override suspend fun freeAnswer(prompt: CoachFreeAnswerPrompt): CoachRawResponse =
        throw IOException("coach disabled")
}

class FakeCoachApi(
    var response: CoachRawResponse? = null,
    var error: IOException? = null,
    override val modelId: String? = null,
) : CoachApi,
    CoachModelInfoProvider {
    var calls = 0
        private set
    var reviewCalls = 0
        private set
    var freeAnswerCalls = 0
        private set
    var lastFreeAnswerPrompt: CoachFreeAnswerPrompt? = null
        private set

    /** Optional response only for `free-answer`, keeping explain/review stable. */
    var freeAnswerResponse: CoachRawResponse? = null

    override suspend fun explain(prompt: CoachPrompt, kind: CoachKind): CoachRawResponse {
        calls += 1
        error?.let { throw it }
        return response ?: CoachRawResponse(title = "Coach", body = "Resposta de teste.")
    }

    override suspend fun review(prompt: CoachReviewPrompt): CoachRawResponse {
        reviewCalls += 1
        error?.let { throw it }
        return response ?: CoachRawResponse(title = "Coach", body = "Resposta de teste.")
    }

    override suspend fun freeAnswer(prompt: CoachFreeAnswerPrompt): CoachRawResponse {
        freeAnswerCalls += 1
        lastFreeAnswerPrompt = prompt
        error?.let { throw it }
        return freeAnswerResponse ?: response ?: CoachRawResponse(title = "Coach", body = "Resposta de teste.")
    }
}

class HttpCoachApi(
    private val baseUrl: String,
    private val token: String,
    private val timeoutMs: Int = 45_000,
    /**
     * A free answer is a rewrite of motor copy the app already holds: when the
     * upstream chain is slow, the deterministic fallback answers sooner, so
     * this caps at 25 s while explain/review keep the full budget.
     */
    private val freeAnswerTimeoutMs: Int = 25_000,
) : CoachApi {
    override suspend fun explain(prompt: CoachPrompt, kind: CoachKind): CoachRawResponse =
        post(kind.path, payload(prompt), timeoutMs)

    override suspend fun review(prompt: CoachReviewPrompt): CoachRawResponse =
        post(CoachKind.REVIEW.path, payload(prompt), timeoutMs)

    override suspend fun freeAnswer(prompt: CoachFreeAnswerPrompt): CoachRawResponse =
        post(CoachKind.FREE_ANSWER.path, payload(prompt), freeAnswerTimeoutMs)

    private suspend fun post(path: String, json: String, readTimeoutMs: Int): CoachRawResponse =
        withContext(Dispatchers.IO) {
            require(baseUrl.isNotBlank()) { "Coach base URL must not be blank" }
            val url = java.net.URL(baseUrl.trimEnd('/') + "/api/v1/coach/" + path)
            val connection = (url.openConnection() as java.net.HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = minOf(readTimeoutMs, 10_000)
                readTimeout = readTimeoutMs
                doOutput = true
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("X-Coach-Token", token)
            }
            try {
                connection.outputStream.use { it.write(json.toByteArray(Charsets.UTF_8)) }
                val code = connection.responseCode
                // The upstream body can echo the prompt or a provider payload:
                // never read it on error and never put it in the exception/log.
                if (code !in 200..299) throw IOException("coach upstream $code")
                val body = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                // Direct remote use (routing flag off) still needs provenance:
                // the badge and chat_turns must say "Na nuvem", never blank.
                // The upstream model name travels in the envelope; it is audit
                // metadata, never payload.
                parse(body).copy(provenance = proxyProvenance(body))
            } finally {
                connection.disconnect()
            }
        }

    private fun payload(prompt: CoachPrompt): String = JSONObject()
        .put("engineVersion", prompt.engineVersion)
        .put("inputsHash", prompt.inputsHash)
        .put("locale", prompt.locale)
        .put("weeklyMinutes", prompt.weeklyMinutes)
        .put("executedMinutes", prompt.executedMinutes ?: JSONObject.NULL)
        .put("adherenceRatio", prompt.adherenceRatio ?: JSONObject.NULL)
        .put(
            "sessions",
            prompt.sessions.map {
                JSONObject()
                    .put("date", it.date)
                    .put("type", it.type)
                    .put("durationMin", it.durationMin ?: JSONObject.NULL)
                    .put("status", it.status)
            },
        )
        .put("rationale", prompt.rationale)
        .put("ruleIds", prompt.ruleIds)
        .put("confidence", prompt.confidence)
        .put("trainingStage", prompt.trainingStage.name)
        .put("startToRunWeek", prompt.startToRunWeek ?: JSONObject.NULL)
        .toString()

    private fun payload(prompt: CoachReviewPrompt): String = JSONObject()
        .put("inputsHash", prompt.inputsHash)
        .put("locale", prompt.locale)
        .put("weekStart", prompt.weekStart)
        .put("weekEnd", prompt.weekEnd)
        .put("status", prompt.status)
        .put("adherence", prompt.adherence?.toJson() ?: JSONObject.NULL)
        .put("volume", prompt.volume?.toJson() ?: JSONObject.NULL)
        .put("quality", prompt.quality?.toJson() ?: JSONObject.NULL)
        .put("readiness", prompt.readiness?.toJson() ?: JSONObject.NULL)
        .put("sleep", prompt.sleep?.toJson() ?: JSONObject.NULL)
        .put("intensity", prompt.intensity?.toJson() ?: JSONObject.NULL)
        .put("observations", prompt.observations)
        .put("ruleIds", prompt.ruleIds)
        .put("confidence", prompt.confidence)
        .put("trainingStage", prompt.trainingStage.name)
        .put("startToRunWeek", prompt.startToRunWeek ?: JSONObject.NULL)
        .toString()

    private fun payload(prompt: CoachFreeAnswerPrompt): String = JSONObject()
        .put("inputsHash", prompt.inputsHash)
        .put("locale", prompt.locale)
        .put("intent", prompt.intent.name)
        .put("dayOfWeek", prompt.dayOfWeek?.name ?: JSONObject.NULL)
        .put("minutes", prompt.minutes ?: JSONObject.NULL)
        .put("allowedMinutes", prompt.allowedMinutes.sorted())
        .put("allowedPercents", prompt.allowedPercents.sorted())
        .put("allowedDistancesKm", prompt.allowedDistancesKm.sorted())
        .put("allowedCounts", prompt.allowedCounts.sorted())
        .put("mode", prompt.mode.name)
        .put(
            "facts",
            JSONArray().apply {
                prompt.facts.forEach { put(it.toPayload()) }
            },
        )
        .put("question", prompt.question ?: JSONObject.NULL)
        .put("engineContext", prompt.engineContext)
        .put("trainingStage", prompt.trainingStage.name)
        .put("startToRunWeek", prompt.startToRunWeek ?: JSONObject.NULL)
        .put(
            "recentTurns",
            prompt.recentTurns.map {
                JSONObject()
                    .put(
                        "role",
                        if (it.speaker ==
                            com.meucoach.core.domain.coach.CoachRecentTurn.Speaker.YOU
                        ) {
                            "you"
                        } else {
                            "coach"
                        },
                    )
                    .put("text", it.text)
            },
        )
        .toString()

    private fun CoachFactPack.toPayload(): JSONObject = JSONObject()
        .put("id", id)
        .put("kind", kind.name)
        .put("text", text)
        .put(
            "numbers",
            JSONObject()
                .put("minutes", numbers.minutes.sorted())
                .put("percents", numbers.percents.sorted())
                .put("distancesKm", numbers.distancesKm.sorted())
                .put("counts", numbers.counts.sorted())
                .put("decimals", numbers.decimals.sorted())
                .put("paces", numbers.paces.sorted())
                .put("heartRates", numbers.heartRates.sorted()),
        )
        .put("sensitivity", sensitivity.name)
        .put("sourceLabel", sourceLabel)

    private fun CoachReviewAdherence.toJson(): JSONObject = JSONObject()
        .put("planned", planned)
        .put("done", done)
        .put("verified", verified)
        .put("manual", manual)
        .put("legacy", legacy)
        .put("skipped", skipped)
        .put("percent", percent ?: JSONObject.NULL)

    private fun CoachReviewVolume.toJson(): JSONObject = JSONObject()
        .put("plannedMin", plannedMin ?: JSONObject.NULL)
        .put("executedMin", executedMin ?: JSONObject.NULL)
        .put("extraMin", extraMin ?: JSONObject.NULL)
        .put("percentOfPlan", percentOfPlan ?: JSONObject.NULL)

    private fun CoachReviewQuality.toJson(): JSONObject = JSONObject()
        .put("planned", planned)
        .put("kept", kept)
        .put("downgraded", downgraded)

    private fun CoachReviewReadiness.toJson(): JSONObject = JSONObject()
        .put("measuredDays", measuredDays)
        .put("averageScore", averageScore ?: JSONObject.NULL)
        .put("redDays", redDays)

    private fun CoachReviewSleep.toJson(): JSONObject = JSONObject()
        .put("measuredNights", measuredNights)
        .put("averageMinutes", averageMinutes ?: JSONObject.NULL)
        .put("shortNights", shortNights)

    private fun CoachReviewIntensity.toJson(): JSONObject = JSONObject()
        .put("easyPercent", easyPercent)
        .put("sessions", sessions)

    /**
     * Cloud provenance for a direct remote answer. The model name comes from
     * the provider envelope when present; a proxy that omits it still records
     * `proxy` instead of leaving `chat_turns.transport` blank.
     */
    private fun proxyProvenance(body: String): CoachProvenance = CoachProvenance(
        transport = CoachProvenance.TRANSPORT_PROXY,
        model = runCatching {
            JSONObject(body).optString("model").trim().takeIf { it.isNotEmpty() }
        }.getOrNull(),
    )

    companion object {
        /**
         * Contract of the proxy: `{title, body, bullets[]}` with `title`/`body`
         * as non-blank strings. Anything else is a schema violation and falls
         * back to the deterministic engine copy instead of being persisted.
         */
        fun parse(body: String): CoachRawResponse = try {
            val outer = JSONObject(body)
            val innerText = if (outer.has("choices")) {
                outer.getJSONArray("choices")
                    .getJSONObject(0)
                    .getJSONObject("message")
                    .getString("content")
            } else {
                body
            }
            val inner = JSONObject(innerText)
            val title = inner.opt("title") as? String
            val text = inner.opt("body") as? String
            if (title.isNullOrBlank() || text.isNullOrBlank()) {
                throw IOException("coach response missing title/body")
            }
            val bullets = inner.optJSONArray("bullets")?.let { array ->
                List(array.length()) { index -> array.opt(index) as? String }
                    .filterNotNull()
                    .filter { it.isNotBlank() }
            } ?: emptyList()
            val action = inner.opt("suggestedAction") as? String
            CoachRawResponse(
                title = title,
                body = text,
                bullets = bullets,
                suggestedAction = action?.takeIf { it.isNotBlank() },
                sections = parseSections(inner),
                factsUsed = parseFactsUsed(inner),
            )
        } catch (e: IOException) {
            throw e
        } catch (e: Exception) {
            throw IOException("coach invalid response", e)
        }

        /**
         * Structured analysis payload (ADR 0078 §7.3). The key is optional so
         * the legacy `title/body/bullets` contract keeps working, but when it
         * is present every section must be a non-blank `heading`/`text` pair;
         * a malformed section is a schema violation, never silently dropped.
         */
        private fun parseSections(inner: JSONObject): List<CoachSection> {
            if (!inner.has("sections") || inner.isNull("sections")) return emptyList()
            val array = inner.optJSONArray("sections")
                ?: throw IOException("coach response invalid sections")
            val sections = List(array.length()) { index ->
                val row = array.optJSONObject(index) ?: return@List null
                val heading = row.opt("heading") as? String
                val text = row.opt("text") as? String
                if (heading.isNullOrBlank() || text.isNullOrBlank()) {
                    null
                } else {
                    CoachSection(heading.trim(), text.trim())
                }
            }
            if (sections.any { it == null }) throw IOException("coach response invalid sections")
            return sections.filterNotNull()
        }

        private fun parseFactsUsed(inner: JSONObject): List<String> {
            if (!inner.has("factsUsed") || inner.isNull("factsUsed")) return emptyList()
            val array = inner.optJSONArray("factsUsed")
                ?: throw IOException("coach response invalid factsUsed")
            return List(array.length()) { index ->
                (array.opt(index) as? String)?.trim()?.takeIf { it.isNotEmpty() }
                    ?: throw IOException("coach response invalid factsUsed")
            }
        }
    }
}
