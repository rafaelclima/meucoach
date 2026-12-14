package com.meucoach.core.domain.coach

import com.meucoach.core.domain.prescription.BlockKind
import com.meucoach.core.domain.prescription.DailyPrescription
import com.meucoach.core.domain.prescription.PlannedSession
import com.meucoach.core.domain.prescription.PrescriptionAdjustment
import com.meucoach.core.domain.prescription.PrescriptionTargets
import com.meucoach.core.domain.prescription.SessionStatus
import com.meucoach.core.domain.prescription.TargetKind
import com.meucoach.core.domain.prescription.WorkoutBlock
import com.meucoach.core.domain.prescription.WorkoutStructure
import com.meucoach.core.domain.prescription.WorkoutType
import com.meucoach.core.model.DataConfidence
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate

class CoachSessionAnswerTest {
    private val monday = LocalDate.of(2026, 11, 16)
    private val tuesday = LocalDate.of(2026, 11, 17)
    private val sunday = LocalDate.of(2026, 11, 22)

    private fun easySession(date: LocalDate) = PlannedSession(
        date = date,
        type = WorkoutType.EASY,
        title = "Rodagem",
        durationMin = 40,
        rationale = "Base aeróbica",
        ruleIds = listOf("R-PLAN-02"),
        evidenceIds = listOf("EV-SEILER-2010"),
        status = SessionStatus.PLANNED,
    )

    @Test
    fun `start phase labels walk-run and keeps the conversational effort`() {
        val start = CoachStageContext(com.meucoach.core.model.TrainingStage.START_TO_RUN, startToRunWeek = 2)
        val session = PlannedSession(
            date = tuesday,
            type = WorkoutType.EASY,
            title = "Começo · semana 2 de 12",
            durationMin = 30,
            rationale = "Começo · semana 2. 5 + 4×(2 corre / 3 caminha) + 5.",
            ruleIds = listOf("R-START-01"),
            evidenceIds = listOf("EV-ACSM-2018"),
            status = SessionStatus.PLANNED,
            structure = WorkoutStructure(
                warmupMin = 0,
                blocks = listOf(
                    WorkoutBlock(kind = BlockKind.WALK, workSec = 300),
                    WorkoutBlock(
                        kind = BlockKind.WORK,
                        repetitions = 4,
                        workSec = 120,
                        recoverySec = 180,
                        recoveryKind = BlockKind.WALK,
                    ),
                    WorkoutBlock(kind = BlockKind.WALK, workSec = 300),
                ),
                cooldownMin = 0,
                totalMin = 30,
                startToRunWeek = 2,
            ),
        )

        val answer = CoachSessionAnswer.build(
            today = monday,
            target = tuesday,
            sessions = listOf(session),
            weeklyMinutes = 90,
            task = SessionTask.HOW_TO,
            stage = start,
        )

        assertTrue(answer.engineContext.contains("FASE ATUAL: Começo"))
        assertTrue(answer.engineContext.contains("caminhada-corrida"))
        assertTrue(answer.engineContext.contains("alterne caminhada e corrida"))
        assertFalse(answer.engineContext.contains("fácil"))
        assertTrue(answer.engineContext.contains("Não há treino forte, longão"))
        assertTrue(answer.fallback.contains("No Começo"))
    }

    @Test
    fun `resolve dia da semana dentro da semana vigente`() {
        assertEquals(tuesday, CoachSessionAnswer.resolveDayInWeek(monday, DayOfWeek.TUESDAY))
        assertEquals(monday, CoachSessionAnswer.resolveDayInWeek(monday, DayOfWeek.MONDAY))
        assertEquals(sunday, CoachSessionAnswer.resolveDayInWeek(monday, DayOfWeek.SUNDAY))
    }

    @Test
    fun `sessao futura e planejada com tarefa WHAT`() {
        val answer = CoachSessionAnswer.build(
            today = monday,
            target = tuesday,
            sessions = listOf(easySession(tuesday)),
            weeklyMinutes = 120,
            task = SessionTask.WHAT,
        )
        assertTrue(answer.hasSession)
        assertTrue(answer.isPlannedOnly)
        assertEquals("Amanhã", answer.dayLabel)
        assertTrue(answer.allowedMinutes.contains(40))
        assertTrue(answer.allowedMinutes.contains(120))
        assertTrue(answer.engineContext.contains("Planejado"))
        assertTrue(answer.engineContext.contains("planejados"))
        assertTrue(answer.engineContext.contains("Rodagem"))
        assertFalse(answer.engineContext.contains("6:10"))
    }

    @Test
    fun `como correr traz estrategia em palavras sem numero novo`() {
        val answer = CoachSessionAnswer.build(
            today = monday,
            target = tuesday,
            sessions = listOf(easySession(tuesday)),
            weeklyMinutes = 120,
            task = SessionTask.HOW_TO,
        )
        assertTrue(answer.engineContext.contains("Como executar"))
        assertTrue(answer.engineContext.contains("comece soltinho"))
        assertTrue(answer.engineContext.contains("dê para conversar"))
        assertFalse(answer.engineContext.contains("reduza"))
        assertFalse(answer.engineContext.contains("bpm"))
    }

    @Test
    fun `hoje com prescricao mostra prescrito e sinais do dia`() {
        val prescription = DailyPrescription(
            date = monday,
            plannedSessionId = null,
            plannedType = WorkoutType.EASY,
            plannedTitle = "Rodagem",
            plannedDurationMin = 40,
            prescribedType = WorkoutType.EASY,
            title = "Rodagem leve",
            prescribedDurationMin = 30,
            targets = PrescriptionTargets(primary = TargetKind.RPE, rpe = 4),
            adjustment = PrescriptionAdjustment.REDUCE,
            rationale = "Sono curto, reduz sem culpa",
            ruleIds = listOf("R-PRESC-01"),
            evidenceIds = listOf("EV-SEILER-2010"),
            confidence = DataConfidence.MEDIUM,
            engineVersion = "daily-prescription-v6",
            inputsHash = "hash",
        )
        val answer = CoachSessionAnswer.build(
            today = monday,
            target = monday,
            sessions = listOf(easySession(monday)),
            weeklyMinutes = 120,
            task = SessionTask.HOW_TO,
            prescription = prescription,
            shortSleep = true,
            hasCheckIn = false,
        )
        assertEquals("Hoje", answer.dayLabel)
        assertFalse(answer.isPlannedOnly)
        assertTrue(answer.allowedMinutes.contains(30))
        assertTrue(answer.engineContext.contains("Reduzido para o dia"))
        assertTrue(answer.engineContext.contains("Sono curto"))
        assertTrue(answer.engineContext.contains("Sem check-in ainda"))
    }

    @Test
    fun `sono normal nao entra no contexto`() {
        val prescription = DailyPrescription(
            date = monday,
            plannedSessionId = null,
            plannedType = WorkoutType.EASY,
            plannedTitle = "Rodagem",
            plannedDurationMin = 40,
            prescribedType = WorkoutType.EASY,
            title = "Rodagem leve",
            prescribedDurationMin = 30,
            targets = PrescriptionTargets(primary = TargetKind.RPE, rpe = 4),
            adjustment = PrescriptionAdjustment.KEEP,
            rationale = "Dia verde",
            ruleIds = listOf("R-PRESC-01"),
            evidenceIds = listOf("EV-SEILER-2010"),
            confidence = DataConfidence.MEDIUM,
            engineVersion = "daily-prescription-v6",
            inputsHash = "hash",
        )
        val answer = CoachSessionAnswer.build(
            today = monday,
            target = monday,
            sessions = listOf(easySession(monday)),
            weeklyMinutes = 120,
            task = SessionTask.HOW_TO,
            prescription = prescription,
            shortSleep = false,
            hasCheckIn = true,
        )
        assertFalse(answer.engineContext.contains("Sono"))
        assertTrue(answer.engineContext.contains("Check-in feito"))
    }

    @Test
    fun `dia sem sessao e ausencia honesta`() {
        val answer = CoachSessionAnswer.build(
            today = monday,
            target = tuesday,
            sessions = emptyList(),
            weeklyMinutes = 120,
            task = SessionTask.WHAT,
        )
        assertFalse(answer.hasSession)
        assertTrue(answer.engineContext.contains("Sem sessão planejada"))
        assertTrue(answer.allowedMinutes.contains(120))
    }

    @Test
    fun `fallback conta o dia sem inventar`() {
        val what = CoachSessionAnswer.build(
            today = monday,
            target = tuesday,
            sessions = listOf(easySession(tuesday)),
            weeklyMinutes = 120,
            task = SessionTask.WHAT,
        )
        assertTrue(what.fallback.contains("Amanhã tem Rodagem"))
        assertTrue(what.fallback.contains("40 min"))
        assertTrue(what.fallback.contains("planejado"))

        val howTo = CoachSessionAnswer.build(
            today = monday,
            target = tuesday,
            sessions = listOf(easySession(tuesday)),
            weeklyMinutes = 120,
            task = SessionTask.HOW_TO,
        )
        assertTrue(howTo.fallback.contains("Comece soltinho"))

        val rest = CoachSessionAnswer.build(
            today = monday,
            target = tuesday,
            sessions = listOf(easySession(tuesday).copy(type = WorkoutType.REST)),
            weeklyMinutes = 120,
            task = SessionTask.WHAT,
        )
        assertTrue(rest.fallback.contains("descanso"))
    }

    @Test
    fun `fallback de dia ajustado usa o motivo da prescricao, nao a estrutura planejada`() {
        val qualitySession = easySession(monday).copy(
            type = WorkoutType.QUALITY,
            title = "Intervalado",
            durationMin = 40,
            rationale = "Aquecimento 10 min. Faça 5 × 3 min em ritmo forte. Volta à calma.",
        )
        val prescription = DailyPrescription(
            date = monday,
            plannedSessionId = "session-1",
            plannedType = WorkoutType.QUALITY,
            plannedTitle = "Intervalado",
            plannedDurationMin = 40,
            prescribedType = WorkoutType.EASY,
            title = "Hoje é fácil",
            prescribedDurationMin = 28,
            targets = PrescriptionTargets(primary = TargetKind.RPE, rpe = 4),
            adjustment = PrescriptionAdjustment.DOWNGRADE,
            rationale = "Planejado: Intervalado (40 min). Hoje: fácil, 28 min. Motivo: prontidão moderada.",
            ruleIds = listOf("R-PRESC-02"),
            evidenceIds = listOf("EV-SEILER-2010"),
            confidence = DataConfidence.MEDIUM,
            engineVersion = "daily-prescription-v6",
            inputsHash = "hash",
        )
        val answer = CoachSessionAnswer.build(
            today = monday,
            target = monday,
            sessions = listOf(qualitySession),
            weeklyMinutes = 120,
            task = SessionTask.HOW_TO,
            prescription = prescription,
        )

        assertTrue(answer.fallback.contains("Hoje é fácil"))
        assertTrue(answer.fallback.contains("Motivo: prontidão moderada"))
        assertFalse(answer.fallback.contains("5 × 3"))
        assertFalse(answer.fallback.contains("Aquecimento 10 min"))
        assertFalse(answer.fallback.contains("Hoje tem Hoje"))
    }

    @Test
    fun `fallback de dia mantido preserva a estrutura planejada`() {
        val qualitySession = easySession(monday).copy(
            type = WorkoutType.QUALITY,
            title = "Intervalado",
            durationMin = 40,
            rationale = "Aquecimento 10 min. Faça 5 × 3 min em ritmo forte. Volta à calma.",
        )
        val prescription = DailyPrescription(
            date = monday,
            plannedSessionId = "session-1",
            plannedType = WorkoutType.QUALITY,
            plannedTitle = "Intervalado",
            plannedDurationMin = 40,
            prescribedType = WorkoutType.QUALITY,
            title = "Intervalado",
            prescribedDurationMin = 40,
            targets = PrescriptionTargets(primary = TargetKind.RPE, rpe = 8),
            adjustment = PrescriptionAdjustment.KEEP,
            rationale = "Plano mantido: Intervalado, 40 min.",
            ruleIds = listOf("R-PRESC-01"),
            evidenceIds = listOf("EV-SEILER-2010"),
            confidence = DataConfidence.MEDIUM,
            engineVersion = "daily-prescription-v6",
            inputsHash = "hash",
        )
        val answer = CoachSessionAnswer.build(
            today = monday,
            target = monday,
            sessions = listOf(qualitySession),
            weeklyMinutes = 120,
            task = SessionTask.WHAT,
            prescription = prescription,
        )

        assertTrue(answer.fallback.contains("5 × 3 min"))
        assertTrue(answer.fallback.contains("Aquecimento 10 min"))
    }

    @Test
    fun `estrutura da sessao entra nas duracoes e contagens permitidas`() {
        val structure = WorkoutStructure(
            warmupMin = 8,
            blocks = listOf(
                WorkoutBlock(
                    kind = BlockKind.STRIDES,
                    repetitions = 6,
                    workSec = 20,
                    recoverySec = 60,
                ),
            ),
            cooldownMin = 9,
            totalMin = 25,
        )
        val session = easySession(tuesday).copy(
            type = WorkoutType.QUALITY,
            title = "Estímulo",
            durationMin = 25,
            rationale = "Base aeróbica.",
            structure = structure,
        )
        val answer = CoachSessionAnswer.build(
            today = monday,
            target = tuesday,
            sessions = listOf(session),
            weeklyMinutes = 25,
            task = SessionTask.WHAT,
        )

        assertTrue(answer.allowedMinutes.containsAll(setOf(8, 1, 9, 25)))
        assertTrue(answer.allowedCounts.containsAll(setOf(6, 20)))
        assertFalse(answer.allowedCounts.contains(8))
    }

    @Test
    fun `razoes sem estrutura continuam citaveis`() {
        val session = easySession(tuesday).copy(
            type = WorkoutType.QUALITY,
            title = "Intervalado",
            durationMin = 40,
            rationale = "Aquecimento 10 min. Faça 5 × 3 min em ritmo forte. Volta à calma. " +
                "Entre 45 e 60 min, mirando 25–30% do volume.",
        )
        val answer = CoachSessionAnswer.build(
            today = monday,
            target = tuesday,
            sessions = listOf(session),
            weeklyMinutes = 120,
            task = SessionTask.WHAT,
        )

        assertTrue(answer.allowedMinutes.containsAll(setOf(10, 3, 45, 60)))
        assertTrue(answer.allowedCounts.contains(5))
        assertTrue(answer.allowedPercents.containsAll(setOf(25, 30)))
    }

    @Test
    fun `distancia do plano entra no permitido`() {
        val session = easySession(tuesday).copy(
            targets = PrescriptionTargets(primary = TargetKind.RPE, rpe = 4, distanceKm = 8.0),
        )
        val answer = CoachSessionAnswer.build(
            today = monday,
            target = tuesday,
            sessions = listOf(session),
            weeklyMinutes = 120,
            task = SessionTask.WHAT,
        )
        assertTrue(answer.allowedDistancesKm.contains(8.0))
    }
}
