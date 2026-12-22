package com.meucoach.app.ui.common

import org.assertj.core.api.Assertions.assertThat
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.util.TimeZone

class DatePickerMillisTest {
    @Test
    fun `local date round trips through the picker UTC millis`() {
        listOf(
            LocalDate.of(2026, 12, 24),
            LocalDate.of(2027, 3, 14),
            LocalDate.of(2024, 2, 29),
        ).forEach { date ->
            val millis = date.toDatePickerUtcMillis()
            assertThat(millis).isEqualTo(date.atStartOfDay(java.time.ZoneOffset.UTC).toInstant().toEpochMilli())
            assertThat(datePickerUtcMillisToLocalDate(millis)).isEqualTo(date)
        }
    }

    @Test
    fun `conversion ignores the device time zone overnight shift`() {
        val previous = TimeZone.getDefault()
        try {
            TimeZone.setDefault(TimeZone.getTimeZone("America/Sao_Paulo"))
            val millis = Instant.parse("2026-12-24T00:00:00Z").toEpochMilli()

            assertThat(datePickerUtcMillisToLocalDate(millis)).isEqualTo(LocalDate.of(2026, 12, 24))
            assertThat(LocalDate.of(2026, 12, 24).toDatePickerUtcMillis()).isEqualTo(millis)
        } finally {
            TimeZone.setDefault(previous)
        }
    }
}
