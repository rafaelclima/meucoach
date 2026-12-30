package com.meucoach.app.ui.common

import org.assertj.core.api.Assertions.assertThat
import org.junit.Test

class TargetTimeInputTest {
    @Test
    fun `splits persisted seconds into the selected mask`() {
        val minutes = targetTimeParts(1_500, TargetTimeUnit.MINUTES)
        assertThat(minutes).isEqualTo(TargetTimeParts(minutes = "25", seconds = "00"))
        assertThat(minutes.totalSeconds(TargetTimeUnit.MINUTES)).isEqualTo(1_500)

        val hours = targetTimeParts(3_723, TargetTimeUnit.HOURS)
        assertThat(hours).isEqualTo(TargetTimeParts(hours = "1", minutes = "02", seconds = "03"))
        assertThat(hours.totalSeconds(TargetTimeUnit.HOURS)).isEqualTo(3_723)
    }

    @Test
    fun `accepts more than 59 minutes when the user chooses minutes`() {
        val parts = TargetTimeParts(minutes = "60", seconds = "00")

        assertThat(parts.totalSeconds(TargetTimeUnit.MINUTES)).isEqualTo(3_600)
        assertThat(parts.totalSeconds(TargetTimeUnit.HOURS)).isNull()
    }

    @Test
    fun `rejects impossible hour or minute segments`() {
        assertThat(TargetTimeParts(minutes = "1", seconds = "60").totalSeconds(TargetTimeUnit.MINUTES)).isNull()
        assertThat(
            TargetTimeParts(hours = "1", minutes = "60", seconds = "00")
                .totalSeconds(TargetTimeUnit.HOURS),
        ).isNull()
        assertThat(TargetTimeParts(minutes = "abc", seconds = "00").totalSeconds(TargetTimeUnit.MINUTES)).isNull()
    }

    @Test
    fun `blank is optional and zero is not a valid target`() {
        assertThat(TargetTimeParts().totalSeconds(TargetTimeUnit.MINUTES)).isNull()
        assertThat(TargetTimeParts(minutes = "0", seconds = "00").totalSeconds(TargetTimeUnit.MINUTES))
            .isEqualTo(0)
    }

    @Test
    fun `converts the current value when the unit changes`() {
        val minutes = TargetTimeParts(minutes = "90", seconds = "30")

        val hours = minutes.convert(TargetTimeUnit.MINUTES, TargetTimeUnit.HOURS)
        assertThat(hours).isEqualTo(TargetTimeParts(hours = "1", minutes = "30", seconds = "30"))
        assertThat(hours.totalSeconds(TargetTimeUnit.HOURS)).isEqualTo(5_430)

        val back = hours.convert(TargetTimeUnit.HOURS, TargetTimeUnit.MINUTES)
        assertThat(back).isEqualTo(TargetTimeParts(minutes = "90", seconds = "30"))
    }

    @Test
    fun `normalizes out-of-range segments instead of erasing the typed value`() {
        val minutes = TargetTimeParts(minutes = "70", seconds = "90")

        assertThat(minutes.convert(TargetTimeUnit.MINUTES, TargetTimeUnit.HOURS))
            .isEqualTo(TargetTimeParts(hours = "1", minutes = "11", seconds = "30"))
        // Strict validation still rejects the typed segments on submit.
        assertThat(minutes.totalSeconds(TargetTimeUnit.MINUTES)).isNull()

        val hours = TargetTimeParts(hours = "2", minutes = "70", seconds = "10")

        assertThat(hours.convert(TargetTimeUnit.HOURS, TargetTimeUnit.MINUTES))
            .isEqualTo(TargetTimeParts(minutes = "190", seconds = "10"))
        assertThat(hours.totalSeconds(TargetTimeUnit.HOURS)).isNull()
    }

    @Test
    fun `normalizes seconds above 59 when the unit changes`() {
        assertThat(
            TargetTimeParts(hours = "1", minutes = "00", seconds = "90")
                .convert(TargetTimeUnit.HOURS, TargetTimeUnit.MINUTES),
        ).isEqualTo(TargetTimeParts(minutes = "61", seconds = "30"))
        assertThat(
            TargetTimeParts(minutes = "90", seconds = "99")
                .convert(TargetTimeUnit.MINUTES, TargetTimeUnit.HOURS),
        ).isEqualTo(TargetTimeParts(hours = "1", minutes = "31", seconds = "39"))
    }

    @Test
    fun `convert keeps blank empty and preserves non-numeric values instead of erasing them`() {
        assertThat(TargetTimeParts().convert(TargetTimeUnit.MINUTES, TargetTimeUnit.HOURS))
            .isEqualTo(TargetTimeParts())
        assertThat(TargetTimeParts().convert(TargetTimeUnit.HOURS, TargetTimeUnit.MINUTES))
            .isEqualTo(TargetTimeParts())

        val nonNumeric = TargetTimeParts(minutes = "abc", seconds = "00")
        assertThat(nonNumeric.convert(TargetTimeUnit.MINUTES, TargetTimeUnit.HOURS)).isEqualTo(nonNumeric)

        val invalid = TargetTimeParts(minutes = "70", seconds = "90")
        assertThat(invalid.convert(TargetTimeUnit.MINUTES, TargetTimeUnit.MINUTES)).isEqualTo(invalid)
    }

    @Test
    fun `mask labels follow the selected unit`() {
        assertThat(TargetTimeUnit.MINUTES.maskLabel()).isEqualTo("mm:ss")
        assertThat(TargetTimeUnit.HOURS.maskLabel()).isEqualTo("h:mm:ss")
        assertThat(TargetTimeUnit.MINUTES.formatLabel()).isEqualTo("Formato mm:ss")
        assertThat(TargetTimeUnit.HOURS.formatLabel()).isEqualTo("Formato h:mm:ss")
        assertThat(TargetTimeUnit.MINUTES.unitLabel()).isEqualTo("Minutos")
        assertThat(TargetTimeUnit.HOURS.unitLabel()).isEqualTo("Horas")
    }
}
