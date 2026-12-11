package com.meucoach.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test
import java.time.Instant

class ActivityModalityTest {

    @Test
    fun `derives treadmill from treadmill sport and indoor sub sports`() {
        assertEquals(ActivityModality.TREADMILL, deriveModality(Sport.TREADMILL, "treadmill"))
        assertEquals(ActivityModality.TREADMILL, deriveModality(Sport.TREADMILL, "indoor_running"))
        assertEquals(ActivityModality.TREADMILL, deriveModality(Sport.RUNNING, "treadmill"))
    }

    @Test
    fun `derives outdoor from street track and trail sub sports`() {
        assertEquals(ActivityModality.OUTDOOR, deriveModality(Sport.RUNNING, "street"))
        assertEquals(ActivityModality.OUTDOOR, deriveModality(Sport.RUNNING, "track"))
        assertEquals(ActivityModality.OUTDOOR, deriveModality(Sport.RUNNING, "trail"))
    }

    @Test
    fun `unknown modality when the file does not state where it happened`() {
        assertEquals(ActivityModality.UNKNOWN, deriveModality(Sport.RUNNING, null))
        assertEquals(ActivityModality.UNKNOWN, deriveModality(Sport.RUNNING, "unknown"))
        assertEquals(ActivityModality.UNKNOWN, deriveModality(Sport.WALKING, null))
        // An explicit treadmill sub-sport is declared evidence in any sport.
        assertEquals(ActivityModality.TREADMILL, deriveModality(Sport.OTHER, "treadmill"))
    }

    @Test
    fun `derives outdoor from a real route when the file states nothing else`() {
        assertEquals(
            ActivityModality.OUTDOOR,
            deriveModality(Sport.RUNNING, null, hasRealRoute = true),
        )
        assertEquals(
            ActivityModality.OUTDOOR,
            deriveModality(Sport.RUNNING, "running", hasRealRoute = true),
        )
    }

    @Test
    fun `an explicit treadmill statement wins over route evidence`() {
        assertEquals(
            ActivityModality.TREADMILL,
            deriveModality(Sport.TREADMILL, null, hasRealRoute = true),
        )
        assertEquals(
            ActivityModality.TREADMILL,
            deriveModality(Sport.RUNNING, "treadmill", hasRealRoute = true),
        )
    }

    @Test
    fun `a straight outdoor run counts as a real route`() {
        // 12 fixes marching north, ~111 m apart: ~1,2 km of path and box.
        val samples = (0..11).map { index ->
            ActivitySample(offsetSec = index * 60, latitude = -5.79 + index * 0.001, longitude = -35.21)
        }

        assertEquals(true, hasRealRoute(samples, distanceM = 1_300.0))
    }

    @Test
    fun `gps wander around one spot is not a real route`() {
        val samples = (0..11).map { index ->
            ActivitySample(
                offsetSec = index * 60,
                latitude = -5.7900 + (index % 2) * 0.00005,
                longitude = -35.2100 + (index % 3) * 0.00005,
            )
        }

        assertEquals(false, hasRealRoute(samples, distanceM = 10_000.0))
    }

    @Test
    fun `a constant fix and zero-zero dropouts are not a real route`() {
        val constant = (0..11).map { index ->
            ActivitySample(offsetSec = index * 60, latitude = -5.79, longitude = -35.21)
        }
        assertEquals(false, hasRealRoute(constant, distanceM = 5_000.0))

        val withDropouts = (0..11).map { index ->
            ActivitySample(offsetSec = index * 60, latitude = 0.0, longitude = 0.0)
        }
        assertEquals(false, hasRealRoute(withDropouts, distanceM = 5_000.0))
    }

    @Test
    fun `a route far shorter than the recorded distance is not a real route`() {
        // GPS nearly still while the file claims 10 km (treadmill-style).
        val samples = (0..11).map { index ->
            ActivitySample(offsetSec = index * 60, latitude = -5.79 + index * 0.00001, longitude = -35.21)
        }

        assertEquals(false, hasRealRoute(samples, distanceM = 10_000.0))
    }

    @Test
    fun `imported activity defaults to unknown modality without incline`() {
        val activity = importedActivity()

        assertEquals(ActivityModality.UNKNOWN, activity.modality)
        assertNull(activity.modalitySource)
        assertNull(activity.inclinePercent)
    }

    @Test
    fun `known modality requires a source`() {
        assertThrows(IllegalArgumentException::class.java) {
            importedActivity(modality = ActivityModality.TREADMILL, modalitySource = null)
        }
        assertThrows(IllegalArgumentException::class.java) {
            importedActivity(modality = ActivityModality.OUTDOOR, modalitySource = null)
        }
    }

    @Test
    fun `incline requires treadmill modality and a sane range`() {
        val ok = importedActivity(
            modality = ActivityModality.TREADMILL,
            modalitySource = ModalitySource.USER,
            inclinePercent = 1.0,
        )
        assertEquals(1.0, ok.inclinePercent)

        assertThrows(IllegalArgumentException::class.java) {
            importedActivity(
                modality = ActivityModality.OUTDOOR,
                modalitySource = ModalitySource.PARSER,
                inclinePercent = 1.0,
            )
        }
        assertThrows(IllegalArgumentException::class.java) {
            importedActivity(modality = ActivityModality.UNKNOWN, inclinePercent = 1.0)
        }
        assertThrows(IllegalArgumentException::class.java) {
            importedActivity(
                modality = ActivityModality.TREADMILL,
                modalitySource = ModalitySource.USER,
                inclinePercent = -1.0,
            )
        }
        assertThrows(IllegalArgumentException::class.java) {
            importedActivity(
                modality = ActivityModality.TREADMILL,
                modalitySource = ModalitySource.USER,
                inclinePercent = 31.0,
            )
        }
    }

    @Test
    fun `execution carries modality with unknown default`() {
        val execution = SessionExecution(
            id = "exec-1",
            plannedSessionId = "session-1",
            activityId = null,
            startedAt = null,
            endedAt = null,
            pauses = emptyList(),
            durationSec = 1_800,
            distanceM = null,
            rpe = 5,
            source = ExecutionSource.MANUAL,
            createdAt = Instant.parse("2026-12-11T10:00:00Z"),
        )

        assertEquals(ActivityModality.UNKNOWN, execution.modality)
    }

    private fun importedActivity(
        modality: ActivityModality = ActivityModality.UNKNOWN,
        modalitySource: ModalitySource? = null,
        inclinePercent: Double? = null,
    ) = ImportedActivity(
        source = ActivitySource.FIT,
        sport = Sport.TREADMILL,
        startTime = Instant.parse("2026-12-11T10:00:00Z"),
        durationSec = 1_800,
        distanceM = 5_000.0,
        subSport = "treadmill",
        modality = modality,
        modalitySource = modalitySource,
        inclinePercent = inclinePercent,
    )
}
