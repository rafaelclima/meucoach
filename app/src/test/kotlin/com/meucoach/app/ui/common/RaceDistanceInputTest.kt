package com.meucoach.app.ui.common

import com.meucoach.core.model.RaceDistance
import org.assertj.core.api.Assertions.assertThat
import org.junit.Test

class RaceDistanceInputTest {
    @Test
    fun `formats existing distances as field text without the unit`() {
        assertThat(RaceDistance.PRESETS.map(::raceDistanceInputText))
            .containsExactly("5", "10", "21,1", "42,2")
        assertThat(raceDistanceInputText(RaceDistance(7_500.0))).isEqualTo("7,5")
    }

    @Test
    fun `sanitizes typed input keeping digits and one decimal separator`() {
        assertThat(sanitizeRaceDistanceInput("7.5")).isEqualTo("7,5")
        assertThat(sanitizeRaceDistanceInput("abc 15 km")).isEqualTo("15")
        assertThat(sanitizeRaceDistanceInput("1,2,3")).isEqualTo("1,23")
        assertThat(sanitizeRaceDistanceInput("1234567")).isEqualTo("12345")
    }

    @Test
    fun `parses custom distances and snaps presets to the official meters`() {
        assertThat(parseRaceDistanceInput("7")).isEqualTo(RaceDistanceInputResult.Valid(RaceDistance(7_000.0)))
        assertThat(parseRaceDistanceInput("15")).isEqualTo(RaceDistanceInputResult.Valid(RaceDistance(15_000.0)))
        assertThat(parseRaceDistanceInput("15,5")).isEqualTo(RaceDistanceInputResult.Valid(RaceDistance(15_500.0)))
        assertThat(parseRaceDistanceInput("15.5")).isEqualTo(RaceDistanceInputResult.Valid(RaceDistance(15_500.0)))
        assertThat(parseRaceDistanceInput("21,1"))
            .isEqualTo(RaceDistanceInputResult.Valid(RaceDistance.HALF_MARATHON))
        assertThat(parseRaceDistanceInput("42,2"))
            .isEqualTo(RaceDistanceInputResult.Valid(RaceDistance.MARATHON))
        assertThat(parseRaceDistanceInput("1"))
            .isEqualTo(RaceDistanceInputResult.Valid(RaceDistance(1_000.0)))
    }

    @Test
    fun `rejects invalid, out of range and over precise distances`() {
        assertThat(parseRaceDistanceInput(""))
            .isEqualTo(RaceDistanceInputResult.Invalid(RACE_DISTANCE_RANGE_ERROR))
        assertThat(parseRaceDistanceInput("0"))
            .isEqualTo(RaceDistanceInputResult.Invalid(RACE_DISTANCE_RANGE_ERROR))
        assertThat(parseRaceDistanceInput("43"))
            .isEqualTo(RaceDistanceInputResult.Invalid(RACE_DISTANCE_RANGE_ERROR))
        assertThat(parseRaceDistanceInput("42,3"))
            .isEqualTo(RaceDistanceInputResult.Invalid(RACE_DISTANCE_RANGE_ERROR))
        assertThat(parseRaceDistanceInput("7,55"))
            .isEqualTo(RaceDistanceInputResult.Invalid(RACE_DISTANCE_PRECISION_ERROR))
        assertThat(parseRaceDistanceInput(","))
            .isEqualTo(RaceDistanceInputResult.Invalid(RACE_DISTANCE_RANGE_ERROR))
    }
}
