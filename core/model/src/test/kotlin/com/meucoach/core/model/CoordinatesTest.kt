package com.meucoach.core.model

import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.Test
import java.time.Instant

class CoordinatesTest {
    @Test
    fun `rejects missing out of range and zero-zero coordinates`() {
        assertThat(isValidCoordinate(null, null)).isFalse()
        assertThat(isValidCoordinate(10.0, null)).isFalse()
        assertThat(isValidCoordinate(Double.NaN, 10.0)).isFalse()
        assertThat(isValidCoordinate(91.0, 10.0)).isFalse()
        assertThat(isValidCoordinate(10.0, -181.0)).isFalse()
        assertThat(isValidCoordinate(0.0, 0.0)).isFalse()
        assertThat(isValidCoordinate(-0.0, -0.0)).isFalse()
        assertThat(isValidCoordinate(0.0, -35.21)).isTrue()
        assertThat(isValidCoordinate(-5.79, 0.0)).isTrue()
        assertThat(isValidCoordinate(-5.79, -35.21)).isTrue()
    }

    @Test
    fun `sanitizes samples without dropping other signals`() {
        val samples = listOf(
            ActivitySample(offsetSec = 0, latitude = -5.790, longitude = -35.210, heartRate = 140),
            ActivitySample(offsetSec = 60, latitude = 0.0, longitude = 0.0, heartRate = 145),
            ActivitySample(offsetSec = 120, latitude = -5.789, longitude = -35.210, heartRate = 150),
        )

        val sanitized = sanitizeSampleCoordinates(samples)

        assertThat(sanitized).hasSize(3)
        assertThat(sanitized[0].latitude).isEqualTo(-5.790)
        assertThat(sanitized[1].latitude).isNull()
        assertThat(sanitized[1].longitude).isNull()
        assertThat(sanitized[1].heartRate).isEqualTo(145)
        assertThat(sanitized[2].latitude).isEqualTo(-5.789)
    }

    @Test
    fun `drops an isolated jump but keeps the following legitimate point`() {
        val start = Instant.parse("2026-01-01T10:00:00Z")
        val samples = listOf(
            ActivitySample(offsetSec = 0, timestamp = start, latitude = -5.790, longitude = -35.210),
            ActivitySample(
                offsetSec = 60,
                timestamp = start.plusSeconds(60),
                latitude = 45.0,
                longitude = 45.0,
            ),
            ActivitySample(
                offsetSec = 120,
                timestamp = start.plusSeconds(120),
                latitude = -5.789,
                longitude = -35.210,
            ),
        )

        val sanitized = sanitizeSampleCoordinates(samples)

        assertThat(sanitized[0].latitude).isEqualTo(-5.790)
        assertThat(sanitized[1].latitude).isNull()
        assertThat(sanitized[1].longitude).isNull()
        assertThat(sanitized[2].latitude).isEqualTo(-5.789)
        assertThat(sanitized[2].longitude).isEqualTo(-35.210)
    }

    @Test
    fun `uses relative offsets when absolute timestamps are absent`() {
        val fixes = listOf<GeoPointFix?>(
            GeoPointFix(-5.790, -35.210, offsetSec = 0),
            GeoPointFix(45.0, 45.0, offsetSec = 1),
            GeoPointFix(-5.789, -35.210, offsetSec = 120),
        )

        val sanitized = sanitizeGeoPoints(fixes)

        assertThat(sanitized[0]).isNotNull()
        assertThat(sanitized[1]).isNull()
        assertThat(sanitized[2]).isNotNull()
    }

    @Test
    fun `does not jump filter without a valid consecutive time gap`() {
        val noTime = listOf<GeoPointFix?>(
            GeoPointFix(-5.790, -35.210),
            GeoPointFix(45.0, 45.0),
        )

        assertThat(sanitizeGeoPoints(noTime)).containsExactlyElementsOf(noTime)
    }

    @Test
    fun `rejects non-positive max speed`() {
        assertThatThrownBy { sanitizeGeoPoints(emptyList(), maxSpeedMps = 0.0) }
            .isInstanceOf(IllegalArgumentException::class.java)
        assertThatThrownBy { sanitizeGeoPoints(emptyList(), maxSpeedMps = Double.NaN) }
            .isInstanceOf(IllegalArgumentException::class.java)
    }
}
