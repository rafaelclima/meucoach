package com.meucoach.core.domain.coach

import com.meucoach.core.domain.prescription.PlannedSession
import com.meucoach.core.domain.prescription.SessionStatus
import com.meucoach.core.domain.prescription.WeeklyPlan
import com.meucoach.core.domain.prescription.WeeklyPlanGenerator
import com.meucoach.core.domain.prescription.WorkoutType
import com.meucoach.core.model.DataConfidence
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class CoachPromptBuilderTest {
    private fun plan(): WeeklyPlan = WeeklyPlan(
        weekStart = LocalDate.of(2026, 11, 16),
        sessions = listOf(
            PlannedSession(
                date = LocalDate.of(2026, 11, 17),
                type = WorkoutType.EASY,
                title = "Fácil",
                durationMin = 30,
                rationale = "Base",
                ruleIds = listOf("R-ZONE-01"),
                evidenceIds = listOf("EV-SEILER-2010"),
                status = SessionStatus.PLANNED,
            ),
        ),
        weeklyMinutes = 30,
        longRunMinutes = null,
        qualityCount = 0,
        rationale = "Semana base",
        confidence = DataConfidence.MEDIUM,
        ruleIds = listOf("R-PLAN-02"),
        evidenceIds = listOf("EV-SEILER-2010"),
        createdOn = LocalDate.of(2026, 11, 16),
        engineVersion = WeeklyPlanGenerator.ENGINE_VERSION,
    )

    @Test
    fun `minimiza payload sem vazar identificadores`() {
        val prompt = CoachPromptBuilder.build(plan(), inputsHash = "abc123")
        assertEquals(30, prompt.weeklyMinutes)
        assertEquals("2026-11-17", prompt.sessions.single().date)
        assertTrue(prompt.sessions.single().type == "EASY")
    }

    @Test
    fun `start stage enters prompt and hash`() {
        val stage = CoachStageContext(com.meucoach.core.model.TrainingStage.START_TO_RUN, startToRunWeek = 2)
        val prompt = CoachPromptBuilder.build(plan(), inputsHash = "abc123", stage = stage)

        assertEquals(com.meucoach.core.model.TrainingStage.START_TO_RUN, prompt.trainingStage)
        assertEquals(2, prompt.startToRunWeek)
        assertTrue(prompt.inputsHash.contains("stage=start:2"))
        assertTrue(12 in CoachPromptBuilder.allowedCounts(prompt))
        assertTrue(25 in CoachPromptBuilder.allowedMinutes(prompt))
    }

    @Test
    fun `preserva nulos sem inventar`() {
        val prompt = CoachPromptBuilder.build(plan(), inputsHash = "abc123")
        assertEquals(null, prompt.executedMinutes)
        assertEquals(null, prompt.adherenceRatio)
    }

    @Test
    fun `deterministico para mesmo plano`() {
        val first = CoachPromptBuilder.build(plan(), inputsHash = "abc123")
        val second = CoachPromptBuilder.build(plan(), inputsHash = "abc123")
        assertEquals(first, second)
    }

    @Test
    fun `numeros do rationale entram na allow-list e validam`() {
        val prompt = CoachPromptBuilder.build(
            plan().copy(
                rationale = "Faltam 2 semanas para a prova. Na semana anterior você fez 127 min " +
                    "e 75% do volume planejado.",
            ),
            inputsHash = "abc123",
        )

        assertTrue(2 in CoachPromptBuilder.allowedCounts(prompt))
        assertTrue(127 in CoachPromptBuilder.allowedMinutes(prompt))
        assertTrue(75 in CoachPromptBuilder.allowedPercents(prompt))

        val allowed = CoachNumberAllowList(
            minutes = CoachPromptBuilder.allowedMinutes(prompt),
            percents = CoachPromptBuilder.allowedPercents(prompt),
            counts = CoachPromptBuilder.allowedCounts(prompt),
        )
        val validated = CoachResponseValidator.validate(
            raw = CoachRawResponse(
                title = "Faltam 2 semanas",
                body = "Você fez 127 min, 75% do volume planejado.",
            ),
            allowed = allowed,
            forbiddenCodes = prompt.ruleIds.toSet(),
        )

        assertTrue(validated is CoachValidationResult.Valid)
    }
}
