package com.meucoach.app.coach.litert

import com.meucoach.core.coach.contract.CoachAnalysisMode
import com.meucoach.core.coach.contract.CoachResponseSchemas
import com.meucoach.core.coach.contract.CoachSystemPrompts
import com.meucoach.core.data.coach.CoachKind
import com.meucoach.core.domain.coach.CoachAnswerMode
import com.meucoach.core.domain.coach.CoachFactKind
import com.meucoach.core.domain.coach.CoachFactNumbers
import com.meucoach.core.domain.coach.CoachFactPack
import com.meucoach.core.domain.coach.CoachFactSensitivity
import com.meucoach.core.domain.coach.CoachFreeAnswerPrompt
import com.meucoach.core.domain.coach.CoachPrompt
import com.meucoach.core.domain.coach.CoachRecentTurn
import com.meucoach.core.domain.coach.CoachReviewAdherence
import com.meucoach.core.domain.coach.CoachReviewIntensity
import com.meucoach.core.domain.coach.CoachReviewPrompt
import com.meucoach.core.domain.coach.CoachReviewQuality
import com.meucoach.core.domain.coach.CoachReviewReadiness
import com.meucoach.core.domain.coach.CoachReviewSleep
import com.meucoach.core.domain.coach.CoachReviewVolume
import com.meucoach.core.domain.coach.CoachSessionSummary
import com.meucoach.core.domain.coach.CoachStageContext
import com.meucoach.core.domain.coach.FreeInputIntent
import com.meucoach.core.model.TrainingStage
import org.assertj.core.api.Assertions.assertThat
import org.json.JSONObject
import org.junit.Test

class CoachLocalPromptsTest {
    @Test
    fun `explain uses the canonical prompt and serializes the week`() {
        val request = CoachLocalPrompts.explain(prompt())
        val payload = JSONObject(request.userPrompt)

        assertThat(request.systemInstruction).isEqualTo(CoachSystemPrompts.EXPLAIN)
        assertThat(request.jsonSchema).isEqualTo(CoachResponseSchemas.chat())
        assertThat(request.maxOutputTokens).isEqualTo(CoachLocalPrompts.CHAT_MAX_OUTPUT_TOKENS)
        assertThat(payload.getInt("weeklyMinutes")).isEqualTo(90)
        assertThat(payload.getString("rationale")).isEqualTo("Semana base")
        assertThat(payload.getJSONArray("sessions").length()).isEqualTo(1)
    }

    @Test
    fun `start stage appends the appendix and serializes the stage`() {
        val start = CoachStageContext(TrainingStage.START_TO_RUN, startToRunWeek = 2)
        val explain = CoachLocalPrompts.explain(prompt().copy(trainingStage = start.stage, startToRunWeek = 2))
        assertThat(explain.systemInstruction).contains(CoachSystemPrompts.START_TO_RUN_APPENDIX)
        assertThat(JSONObject(explain.userPrompt).getString("trainingStage")).isEqualTo("START_TO_RUN")
        assertThat(JSONObject(explain.userPrompt).getInt("startToRunWeek")).isEqualTo(2)

        val chat = CoachLocalPrompts.freeAnswer(
            freePrompt(CoachAnswerMode.CHAT).copy(trainingStage = start.stage, startToRunWeek = 2),
        )
        assertThat(chat.systemInstruction).contains(CoachSystemPrompts.START_TO_RUN_APPENDIX)
        assertThat(JSONObject(chat.userPrompt).getString("trainingStage")).isEqualTo("START_TO_RUN")

        val review = CoachLocalPrompts.review(
            reviewPrompt().copy(trainingStage = start.stage, startToRunWeek = 2),
        )
        assertThat(review.systemInstruction).contains(CoachSystemPrompts.START_TO_RUN_APPENDIX)
        assertThat(JSONObject(review.userPrompt).getString("trainingStage")).isEqualTo("START_TO_RUN")
    }

    @Test
    fun `replan kind uses the replan prompt`() {
        val request = CoachLocalPrompts.explain(prompt(), CoachKind.REPLAN_SUGGEST)

        assertThat(request.systemInstruction).isEqualTo(CoachSystemPrompts.REPLAN)
    }

    @Test
    fun `review uses the review prompt and serializes the closed week`() {
        val request = CoachLocalPrompts.review(reviewPrompt())
        val payload = JSONObject(request.userPrompt)

        assertThat(request.systemInstruction).isEqualTo(CoachSystemPrompts.REVIEW)
        assertThat(request.jsonSchema).isEqualTo(CoachResponseSchemas.review())
        assertThat(payload.getString("status")).isEqualTo("CLOSED")
        assertThat(payload.getJSONObject("adherence").getInt("done")).isEqualTo(3)
        assertThat(payload.getJSONObject("volume").getInt("percentOfPlan")).isEqualTo(75)
        assertThat(payload.getJSONObject("sleep").getInt("shortNights")).isEqualTo(1)
        assertThat(payload.getJSONArray("observations").length()).isEqualTo(1)
    }

    @Test
    fun `chat keeps the free answer prompt and the allowed numbers`() {
        val request = CoachLocalPrompts.freeAnswer(freePrompt(CoachAnswerMode.CHAT))
        val payload = JSONObject(request.userPrompt)

        assertThat(request.systemInstruction).isEqualTo(CoachSystemPrompts.FREE_ANSWER)
        assertThat(request.jsonSchema).isEqualTo(CoachResponseSchemas.chat())
        assertThat(request.temperature).isEqualTo(0.0)
        assertThat(request.stopWhenJsonComplete).isFalse()
        assertThat(payload.getString("mode")).isEqualTo("CHAT")
        val allowedMinutes = payload.getJSONArray("allowedMinutes")
        assertThat(List(allowedMinutes.length()) { allowedMinutes.getInt(it) }).containsExactly(30)
        assertThat(payload.has("facts")).isFalse()
    }

    @Test
    fun `analysis uses the analysis prompt, flat schema and fact gate`() {
        val request = CoachLocalPrompts.freeAnswer(freePrompt(CoachAnswerMode.ANALYSIS))
        val payload = JSONObject(request.userPrompt)
        val fact = payload.getJSONArray("facts").getJSONObject(0)

        assertThat(request.systemInstruction).contains(
            CoachSystemPrompts.RUN_ANALYSIS,
            CoachSystemPrompts.localAnalysisFormat(CoachAnalysisMode.ANALYSIS),
        )
        assertThat(request.jsonSchema)
            .contains("\"pack-1\"", "\"factUsed\"", "\"oQueFoiBem\"", "\"comoAplicar\"")
            .doesNotContain("\"sections\"", "\"factsUsed\"")
        assertThat(request.maxOutputTokens).isEqualTo(CoachLocalPrompts.ANALYSIS_MAX_OUTPUT_TOKENS)
        assertThat(request.repetitionPenalty).isEqualTo(1.1f)
        assertThat(request.stopWhenJsonComplete).isFalse()
        assertThat(payload.getString("mode")).isEqualTo("ANALYSIS")
        assertThat(fact.getString("id")).isEqualTo("pack-1")
        assertThat(fact.getString("text")).contains("30 min")
        assertThat(fact.has("numbers")).isFalse()
    }

    @Test
    fun `analysis sends the allowed paces formatted as m ss`() {
        val base = freePrompt(CoachAnswerMode.ANALYSIS)
        val fact = base.facts.single().copy(
            numbers = base.facts.single().numbers.copy(paces = setOf(375, 360)),
        )
        val payload = JSONObject(CoachLocalPrompts.freeAnswer(base.copy(facts = listOf(fact))).userPrompt)

        val allowed = payload.getJSONArray("allowedPaces")
        assertThat(List(allowed.length()) { allowed.getString(it) }).containsExactly("6:00", "6:15")
    }

    @Test
    fun `apply uses the apply prompt and its flat three fields`() {
        val request = CoachLocalPrompts.freeAnswer(freePrompt(CoachAnswerMode.APPLY))

        assertThat(request.systemInstruction).contains(
            CoachSystemPrompts.APPLY_WORKOUT,
            CoachSystemPrompts.localAnalysisFormat(CoachAnalysisMode.APPLY),
        )
        assertThat(request.jsonSchema)
            .contains("\"comoExecutar\"", "\"oQueObservar\"", "\"seApertar\"")
            .doesNotContain("\"sections\"")
    }

    @Test
    fun `recent turns map to the proxy roles`() {
        val request = CoachLocalPrompts.freeAnswer(
            freePrompt(CoachAnswerMode.CHAT).copy(
                recentTurns = listOf(
                    CoachRecentTurn(CoachRecentTurn.Speaker.YOU, "e amanhã?"),
                    CoachRecentTurn(CoachRecentTurn.Speaker.COACH, "Amanhã é leve."),
                ),
            ),
        )
        val turns = JSONObject(request.userPrompt).getJSONArray("recentTurns")

        assertThat(turns.getJSONObject(0).getString("role")).isEqualTo("you")
        assertThat(turns.getJSONObject(1).getString("role")).isEqualTo("coach")
    }

    private fun prompt() = CoachPrompt(
        engineVersion = "weekly-plan-v6",
        inputsHash = "abc",
        locale = "pt-BR",
        weeklyMinutes = 90,
        executedMinutes = 60,
        adherenceRatio = 0.67,
        sessions = listOf(
            CoachSessionSummary(date = "2026-12-09", type = "EASY", durationMin = 30, status = "PLANNED"),
        ),
        rationale = "Semana base",
        ruleIds = listOf("R-PLAN-02"),
        confidence = "MEDIUM",
    )

    private fun reviewPrompt() = CoachReviewPrompt(
        inputsHash = "rev",
        locale = "pt-BR",
        weekStart = "2026-12-01",
        weekEnd = "2026-12-07",
        status = "CLOSED",
        adherence = CoachReviewAdherence(
            planned = 4,
            done = 3,
            verified = 3,
            manual = 0,
            legacy = 0,
            skipped = 1,
            percent = 75,
        ),
        volume = CoachReviewVolume(plannedMin = 120, executedMin = 90, extraMin = 0, percentOfPlan = 75),
        quality = CoachReviewQuality(planned = 1, kept = 1, downgraded = 0),
        readiness = CoachReviewReadiness(measuredDays = 3, averageScore = 78, redDays = 0),
        sleep = CoachReviewSleep(measuredNights = 4, averageMinutes = 420, shortNights = 1),
        intensity = CoachReviewIntensity(easyPercent = 80, sessions = 3),
        observations = listOf("Volume caiu"),
        ruleIds = listOf("R-REVIEW-01"),
        confidence = "MEDIUM",
    )

    private fun freePrompt(mode: CoachAnswerMode) = CoachFreeAnswerPrompt(
        inputsHash = "free",
        intent = if (mode == CoachAnswerMode.CHAT) {
            FreeInputIntent.ASK_WEEK
        } else {
            FreeInputIntent.ANALYZE_LAST_RUN
        },
        allowedMinutes = setOf(30),
        allowedPercents = emptySet(),
        allowedDistancesKm = emptySet(),
        engineContext = "Semana base",
        question = "Como está a semana?",
        mode = mode,
        facts = if (mode == CoachAnswerMode.CHAT) {
            emptyList()
        } else {
            listOf(
                CoachFactPack(
                    id = "pack-1",
                    kind = CoachFactKind.ACTIVITY_DETAIL,
                    text = "Exemplo: 30 min",
                    numbers = CoachFactNumbers(minutes = setOf(30)),
                    sensitivity = CoachFactSensitivity.TRAINING,
                    sourceLabel = "Exemplo",
                ),
            )
        },
    )
}
