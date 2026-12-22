package com.meucoach.core.domain.replan

import org.assertj.core.api.Assertions.assertThat
import org.junit.Test
import java.time.LocalDate

class ReplanRationaleFormatTest {
    @Test
    fun `move rationale uses readable weekday and day month in pt-BR`() {
        val rationale = ReplanRationaleFormat.movedSession(
            LocalDate.of(2026, 12, 24),
            LocalDate.of(2026, 12, 23),
        )

        assertThat(rationale).isEqualTo(
            "Você moveu o treino de quinta-feira (24/12) para quarta-feira (23/12), " +
                "com a mesma duração. O restante da semana foi reorganizado sem repor carga.",
        )
        assertThat(rationale).doesNotContain("2026-12-24").doesNotContain("2026-12-23")
    }

    @Test
    fun `move crossing the year includes the year on both dates`() {
        val rationale = ReplanRationaleFormat.movedSession(
            LocalDate.of(2026, 12, 31),
            LocalDate.of(2027, 1, 1),
        )

        assertThat(rationale).contains(
            "quinta-feira (31/12/2026) para sexta-feira (01/01/2027)",
        )
        assertThat(rationale).doesNotContain("2026-12-31").doesNotContain("2027-01-01")
    }

    @Test
    fun `missed and temporary formats never leak ISO dates`() {
        val date = LocalDate.of(2026, 11, 6)

        assertThat(ReplanRationaleFormat.weekdayAndDate(date)).isEqualTo("sexta-feira (06/11)")
        assertThat(ReplanRationaleFormat.missedSession(date))
            .contains("sexta-feira (06/11)")
            .doesNotContain("2026-11-06")
    }
}
