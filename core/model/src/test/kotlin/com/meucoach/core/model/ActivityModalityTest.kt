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
