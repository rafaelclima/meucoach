package com.meucoach.core.domain.prescription

import org.assertj.core.api.Assertions.assertThat
import org.junit.Test
import java.time.LocalDate

class SessionRelocatorTest {
    private val monday = LocalDate.of(2026, 11, 2)
    private val tuesday = monday.plusDays(1)
    private val wednesday = monday.plusDays(2)
    private val friday = monday.plusDays(4)

    @Test
    fun `move to empty day keeps exact training`() {
        val current = planOf(
            session(wednesday, WorkoutType.QUALITY, 40, "Tempo"),
            session(friday, WorkoutType.EASY, 30, "Rodagem"),
        )

        val result = SessionRelocator.relocate(current, wednesday, tuesday)

        val applied = result as SessionRelocator.RelocateResult.Applied
        val moved = applied.sessions.first { it.date == tuesday }
        assertThat(moved.type).isEqualTo(WorkoutType.QUALITY)
        assertThat(moved.title).isEqualTo("Tempo")
        assertThat(moved.durationMin).isEqualTo(40)
        assertThat(moved.ruleIds).contains(SessionRelocator.MOVE_RULE_ID)
        assertThat(moved.rationale).contains("quarta")
        assertThat(moved.rationale).contains("terça")
        assertThat(moved.rationale).contains("Você moveu de quarta-feira para terça-feira com o mesmo tempo.")
        assertThat(applied.sessions.none { it.date == wednesday }).isTrue()
        assertThat(applied.sessions.sumOf { it.durationMin ?: 0 })
            .isEqualTo(current.sessions.sumOf { it.durationMin ?: 0 })
    }

    @Test
    fun `swap keeps both exact durations`() {
        val current = planOf(
            session(wednesday, WorkoutType.QUALITY, 40, "Tempo"),
            session(friday, WorkoutType.EASY, 30, "Rodagem"),
        )

        val result = SessionRelocator.relocate(current, wednesday, friday)

        val applied = result as SessionRelocator.RelocateResult.Applied
        val toFriday = applied.sessions.first { it.date == friday }
        val toWednesday = applied.sessions.first { it.date == wednesday }
        assertThat(toFriday.durationMin).isEqualTo(40)
        assertThat(toFriday.type).isEqualTo(WorkoutType.QUALITY)
        assertThat(toWednesday.durationMin).isEqualTo(30)
        assertThat(toWednesday.type).isEqualTo(WorkoutType.EASY)
        assertThat(toFriday.ruleIds).contains(SessionRelocator.MOVE_RULE_ID)
        assertThat(toWednesday.ruleIds).contains(SessionRelocator.MOVE_RULE_ID)
    }

    @Test
    fun `same day is rejected`() {
        val current = planOf(session(wednesday, WorkoutType.EASY, 40))

        val result = SessionRelocator.relocate(current, wednesday, wednesday)

        assertThat(result).isInstanceOf(SessionRelocator.RelocateResult.Rejected::class.java)
    }

    @Test
    fun `missing origin is rejected`() {
        val current = planOf(session(friday, WorkoutType.EASY, 30))

        val result = SessionRelocator.relocate(current, wednesday, tuesday)

        val rejected = result as SessionRelocator.RelocateResult.Rejected
        assertThat(rejected.reason).contains("origem")
    }

    @Test
    fun `protected destination is rejected`() {
        val current = planOf(
            session(wednesday, WorkoutType.EASY, 40),
            session(friday, WorkoutType.EASY, 30, status = SessionStatus.DONE),
        )

        val result = SessionRelocator.relocate(current, wednesday, friday)

        val rejected = result as SessionRelocator.RelocateResult.Rejected
        assertThat(rejected.reason).contains("concluído")
    }

    @Test
    fun `move to rest day replaces the rest row`() {
        val current = planOf(
            session(wednesday, WorkoutType.QUALITY, 40, "Tempo"),
            session(friday, WorkoutType.REST, null, "Descanso"),
        )

        val result = SessionRelocator.relocate(current, wednesday, friday)

        val applied = result as SessionRelocator.RelocateResult.Applied
        val fridaySessions = applied.sessions.filter { it.date == friday }
        assertThat(fridaySessions).hasSize(1)
        assertThat(fridaySessions.single().type).isEqualTo(WorkoutType.QUALITY)
        assertThat(fridaySessions.single().durationMin).isEqualTo(40)
        assertThat(applied.sessions.none { it.date == wednesday }).isTrue()
    }

    private fun planOf(vararg sessions: PlannedSession, createdOn: LocalDate = monday) = WeeklyPlan(
        weekStart = monday,
        sessions = sessions.toList().sortedBy { it.date },
        weeklyMinutes = sessions.sumOf { it.durationMin ?: 0 },
        longRunMinutes = sessions.firstOrNull { it.type == WorkoutType.LONG }?.durationMin,
        qualityCount = sessions.count { it.type == WorkoutType.QUALITY },
        rationale = "Plano vigente da semana.",
        confidence = com.meucoach.core.model.DataConfidence.MEDIUM,
        ruleIds = listOf("R-PLAN-02", "R-PLAN-03"),
        evidenceIds = listOf("EV-SEILER-2010"),
        createdOn = createdOn,
    )

    private fun session(
        date: LocalDate,
        type: WorkoutType,
        durationMin: Int?,
        title: String = "Rodagem",
        status: SessionStatus = SessionStatus.PLANNED,
    ) = PlannedSession(
        date = date,
        type = type,
        title = title,
        durationMin = durationMin,
        rationale = "Conteúdo da sessão.",
        ruleIds = listOf("R-PLAN-02"),
        evidenceIds = listOf("EV-SEILER-2010"),
        status = status,
        completionEvidence = if (status == SessionStatus.DONE) {
            com.meucoach.core.model.CompletionEvidence.ACTIVITY
        } else {
            null
        },
        activityId = if (status == SessionStatus.DONE) "act-1" else null,
    )
}
