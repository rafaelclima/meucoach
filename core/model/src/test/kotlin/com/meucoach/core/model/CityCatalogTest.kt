package com.meucoach.core.model

import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.assertj.core.data.Offset.offset
import org.junit.Test
import java.time.LocalDate

class CityCatalogTest {
    @Test
    fun `offers unique cities with valid two-decimal centroids`() {
        assertThat(CityCatalog.cities).hasSize(19)
        assertThat(CityCatalog.names).doesNotHaveDuplicates()
        assertThat(CityCatalog.names).isSorted()
        CityCatalog.cities.forEach { city ->
            assertThat(city.name).isNotBlank()
            assertThat(city.latitude).isBetween(-90.0, 90.0)
            assertThat(city.longitude).isBetween(-180.0, 180.0)
            assertThat(city.latitude).isCloseTo(city.latitude.roundToTwoDecimals(), offset(1e-9))
            assertThat(city.longitude).isCloseTo(city.longitude.roundToTwoDecimals(), offset(1e-9))
        }
    }

    @Test
    fun `finds Natal by its catalog name`() {
        assertThat(CityCatalog.find("Natal")).isEqualTo(CityOption("Natal", -5.79, -35.21))
        assertThat(CityCatalog.find("Atlantis")).isNull()
        assertThat(CityCatalog.find(null)).isNull()
    }

    @Test
    fun `falls back to the catalog when the profile has no coordinates`() {
        val profile = profile(city = "Natal", latitude = null, longitude = null)

        assertThat(profile.weatherCoordinates()).isEqualTo(Coordinates(-5.79, -35.21))
    }

    @Test
    fun `prefers stored coordinates and rejects unknown cities without them`() {
        val stored = profile(city = "Natal", latitude = -5.80, longitude = -35.20)
        val unknown = profile(city = "Atlantis", latitude = null, longitude = null)

        assertThat(stored.weatherCoordinates()).isEqualTo(Coordinates(-5.80, -35.20))
        assertThat(unknown.weatherCoordinates()).isNull()
    }

    @Test
    fun `rejects coordinates outside the valid range`() {
        assertThatThrownBy { Coordinates(91.0, 0.0) }
            .isInstanceOf(IllegalArgumentException::class.java)
        assertThatThrownBy { Coordinates(0.0, -181.0) }
            .isInstanceOf(IllegalArgumentException::class.java)
    }

    private fun profile(city: String?, latitude: Double?, longitude: Double?) = AthleteProfile(
        id = "athlete-1",
        birthDate = LocalDate.of(1988, 1, 1),
        sex = Sex.MALE,
        city = city,
        latitude = latitude,
        longitude = longitude,
    )

    private fun Double.roundToTwoDecimals(): Double = kotlin.math.round(this * 100) / 100
}
