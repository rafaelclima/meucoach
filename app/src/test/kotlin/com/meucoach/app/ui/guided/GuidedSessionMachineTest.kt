package com.meucoach.app.ui.guided

import com.meucoach.core.data.guided.GuidedPauseInterval
import com.meucoach.core.data.guided.GuidedPhase
import com.meucoach.core.data.guided.GuidedSessionState
import com.meucoach.core.domain.prescription.WorkoutStep
import com.meucoach.core.model.ActivityModality
import org.assertj.core.api.Assertions.assertThat
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

class GuidedSessionMachineTest {
    private val start: Instant = Instant.parse("2026-11-02T12:00:00Z")

    private fun state(
        phase: GuidedPhase = GuidedPhase.RUNNING,
        pauses: List<GuidedPauseInterval> = emptyList(),
        updatedAt: Instant = start,
    ) = GuidedSessionState(
        plannedSessionId = "2026-11-02-2026-11-02",
        date = LocalDate.of(2026, 11, 2),
        startedAtEpochMs = start.toEpochMilli(),
        pauses = pauses,
        phase = phase,
        modality = ActivityModality.TREADMILL,
        updatedAtEpochMs = updatedAt.toEpochMilli(),
        steps = listOf(
            WorkoutStep(label = "Aqueça 5 min.", durationSec = 60),
            WorkoutStep(label = "Corra 5 min.", durationSec = 60),
        ),
        totalDurationMin = 2,
    )

    @Test
    fun `net grows while running and freezes during the open pause`() {
        val running = state()
        assertThat(GuidedSessionMachine.netElapsedSec(running, start.plusSeconds(120))).isEqualTo(120)

        val paused = GuidedSessionMachine.pause(running, start.plusSeconds(120))
        assertThat(paused.phase).isEqualTo(GuidedPhase.PAUSED)
        assertThat(GuidedSessionMachine.netElapsedSec(paused, start.plusSeconds(300))).isEqualTo(120)
        assertThat(GuidedSessionMachine.netElapsedSec(paused, start.plusSeconds(600))).isEqualTo(120)

        val resumed = GuidedSessionMachine.resume(paused, start.plusSeconds(600))
        assertThat(resumed.phase).isEqualTo(GuidedPhase.RUNNING)
        assertThat(GuidedSessionMachine.netElapsedSec(resumed, start.plusSeconds(660))).isEqualTo(180)
    }

    @Test
    fun `closed pauses are discounted from the net`() {
        val withPause = state(
            pauses = listOf(
                GuidedPauseInterval(
                    startedAtEpochMs = start.plusSeconds(60).toEpochMilli(),
                    endedAtEpochMs = start.plusSeconds(90).toEpochMilli(),
                ),
            ),
        )

        assertThat(GuidedSessionMachine.netElapsedSec(withPause, start.plusSeconds(120))).isEqualTo(90)
    }

    @Test
    fun `pause and resume are no-ops in the wrong phase`() {
        val running = state()
        assertThat(GuidedSessionMachine.resume(running, start.plusSeconds(10))).isEqualTo(running)

        val paused = GuidedSessionMachine.pause(running, start.plusSeconds(10))
        assertThat(GuidedSessionMachine.pause(paused, start.plusSeconds(20))).isEqualTo(paused)
    }

    @Test
    fun `step position turns at accumulated boundaries and clamps past the end`() {
        val steps = listOf(
            WorkoutStep(label = "A", durationSec = 60),
            WorkoutStep(label = "B", durationSec = 60),
        )

        assertThat(GuidedSessionMachine.stepPosition(steps, 0))
            .isEqualTo(GuidedStepPosition(index = 0, elapsedSec = 0, remainingSec = 60))
        assertThat(GuidedSessionMachine.stepPosition(steps, 59))
            .isEqualTo(GuidedStepPosition(index = 0, elapsedSec = 59, remainingSec = 1))
        assertThat(GuidedSessionMachine.stepPosition(steps, 60))
            .isEqualTo(GuidedStepPosition(index = 1, elapsedSec = 0, remainingSec = 60))
        assertThat(GuidedSessionMachine.stepPosition(steps, 119))
            .isEqualTo(GuidedStepPosition(index = 1, elapsedSec = 59, remainingSec = 1))
        assertThat(GuidedSessionMachine.stepPosition(steps, 120))
            .isEqualTo(GuidedStepPosition(index = 1, elapsedSec = 60, remainingSec = 0))
        assertThat(GuidedSessionMachine.stepPosition(steps, 999))
            .isEqualTo(GuidedStepPosition(index = 1, elapsedSec = 60, remainingSec = 0))
    }

    @Test
    fun `restoring a running session pauses it from the last update so dead time does not count`() {
        val saved = state(updatedAt = start.plusSeconds(60))
        val now = start.plusSeconds(3_600)

        val restored = GuidedSessionMachine.restored(saved, now)

        assertThat(restored.phase).isEqualTo(GuidedPhase.PAUSED)
        assertThat(restored.pauses).hasSize(1)
        assertThat(restored.pauses.single().startedAtEpochMs)
            .isEqualTo(start.plusSeconds(60).toEpochMilli())
        assertThat(restored.pauses.single().endedAtEpochMs).isNull()
        assertThat(restored.updatedAtEpochMs).isEqualTo(now.toEpochMilli())
        assertThat(GuidedSessionMachine.netElapsedSec(restored, now)).isEqualTo(60)
    }

    @Test
    fun `restoring a paused session keeps the open pause covering the dead time`() {
        val pausedAt = start.plusSeconds(120)
        val saved = GuidedSessionMachine.pause(state(), pausedAt)
        val now = start.plusSeconds(3_600)

        val restored = GuidedSessionMachine.restored(saved, now)

        assertThat(restored.phase).isEqualTo(GuidedPhase.PAUSED)
        assertThat(restored.pauses).hasSize(1)
        assertThat(restored.pauses.single().startedAtEpochMs).isEqualTo(pausedAt.toEpochMilli())
        assertThat(GuidedSessionMachine.netElapsedSec(restored, now)).isEqualTo(120)
    }

    @Test
    fun `restoring a paused session without an open pause opens one at now`() {
        val saved = state(
            phase = GuidedPhase.PAUSED,
            pauses = listOf(
                GuidedPauseInterval(
                    startedAtEpochMs = start.plusSeconds(30).toEpochMilli(),
                    endedAtEpochMs = start.plusSeconds(60).toEpochMilli(),
                ),
            ),
        )
        val now = start.plusSeconds(600)

        val restored = GuidedSessionMachine.restored(saved, now)

        assertThat(restored.pauses).hasSize(2)
        assertThat(restored.pauses.last().startedAtEpochMs).isEqualTo(now.toEpochMilli())
        assertThat(restored.pauses.last().endedAtEpochMs).isNull()
    }

    @Test
    fun `closed pauses closes the open pause at now`() {
        val paused = GuidedSessionMachine.pause(state(), start.plusSeconds(120))

        val closed = GuidedSessionMachine.closedPauses(paused, start.plusSeconds(300))

        assertThat(closed).hasSize(1)
        assertThat(closed.single().startedAt).isEqualTo(start.plusSeconds(120))
        assertThat(closed.single().endedAt).isEqualTo(start.plusSeconds(300))
    }
}
