package com.meucoach.core.model

import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.Test
import java.time.DayOfWeek

class SessionDayPreferencesTest {
    @Test
    fun `defaults to empty`() {
        val prefs = SessionDayPreferences()

        assertThat(prefs.isEmpty).isTrue()
        assertThat(prefs.longRunDay).isNull()
        assertThat(prefs.qualityDays).isEmpty()
    }

    @Test
    fun `rejects more than two quality days`() {
        assertThatThrownBy {
            SessionDayPreferences(
                qualityDays = setOf(DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY),
            )
        }.isInstanceOf(IllegalArgumentException::class.java)
    }

    @Test
    fun `rejects long run day inside quality days`() {
        assertThatThrownBy {
            SessionDayPreferences(
                longRunDay = DayOfWeek.SATURDAY,
                qualityDays = setOf(DayOfWeek.SATURDAY, DayOfWeek.TUESDAY),
            )
        }.isInstanceOf(IllegalArgumentException::class.java)
    }

    @Test
    fun `canonical is stable regardless of set order`() {
        val first = SessionDayPreferences(
            longRunDay = DayOfWeek.SATURDAY,
            qualityDays = setOf(DayOfWeek.THURSDAY, DayOfWeek.TUESDAY),
        )
        val second = SessionDayPreferences(
            longRunDay = DayOfWeek.SATURDAY,
            qualityDays = setOf(DayOfWeek.TUESDAY, DayOfWeek.THURSDAY),
        )

        assertThat(first.canonical()).isEqualTo(second.canonical())
        assertThat(first.canonical()).isEqualTo("longRunDay=SATURDAY;qualityDays=TUESDAY,THURSDAY")
    }
}
