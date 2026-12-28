package com.meucoach.app.ui.today

import com.meucoach.app.application.TodayContext
import com.meucoach.app.application.suggestionsFor
import com.meucoach.core.domain.prescription.DailyPrescription
import com.meucoach.core.domain.prescription.PlannedSession
import com.meucoach.core.domain.prescription.PrescriptionAdjustment
import com.meucoach.core.domain.prescription.PrescriptionTargets
import com.meucoach.core.domain.prescription.SessionMatcher
import com.meucoach.core.domain.prescription.TargetKind
import com.meucoach.core.domain.prescription.WeeklyPlan
import com.meucoach.core.domain.prescription.WorkoutType
import com.meucoach.core.model.ActivitySource
import com.meucoach.core.model.ActivitySummary
import com.meucoach.core.model.DataConfidence
import com.meucoach.core.model.Distance
import com.meucoach.core.model.Sport
import org.assertj.core.api.Assertions.assertThat
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * Regressão do matcher da aba Hoje: num dia REDUCE/DOWNGRADE a sessão
 * pretendida precisa usar os alvos PRESCRITOS (duração e distância), senão a
 * corrida feita na dose reduzida não casa e some das sugestões.
 */
class TodaySuggestionsTest {
    private val matcher = SessionMatcher()
    private val zone = ZoneId.of("America/Sao_Paulo")
    private val today = LocalDate.of(2026, 11, 4)
    private val monday = today.minusDays(today.dayOfWeek.value - 1L)

    @Test
    fun `suggests the run done at the reduced prescribed targets`() {
        val reduced = activity(durationMin = 48, distanceKm = 7.2, id = "reduced")
        val wrongDistance = activity(durationMin = 48, distanceKm = 9.0, id = "wrong-distance")

        val suggestions = suggestionsFor(
            plan = plan(session(durationMin = 60, distanceKm = 9.0)),
            prescription = prescription(
                plannedDurationMin = 60,
                prescribedDurationMin = 48,
                prescribedDistanceKm = 7.2,
            ),
            context = context(listOf(reduced, wrongDistance)),
            zone = zone,
            matcher = matcher,
        )

        assertThat(suggestions.map { it.id }).containsExactly(reduced.id)
    }

    @Test
    fun `without prescription still matches against the planned targets`() {
        val planned = activity(durationMin = 60, distanceKm = 9.0, id = "planned")
        val reduced = activity(durationMin = 48, distanceKm = 7.2, id = "reduced")

        val suggestions = suggestionsFor(
            plan = plan(session(durationMin = 60, distanceKm = 9.0)),
            prescription = null,
            context = context(listOf(planned, reduced)),
            zone = zone,
            matcher = matcher,
        )

        assertThat(suggestions.map { it.id }).containsExactly(planned.id)
    }

    private fun session(durationMin: Int, distanceKm: Double) = PlannedSession(
        date = today,
        type = WorkoutType.EASY,
        title = "Fácil",
        durationMin = durationMin,
        rationale = "Base.",
        ruleIds = listOf("R-ZONE-01"),
        evidenceIds = listOf("EV-SEILER-2010"),
        targets = PrescriptionTargets(distanceKm = distanceKm, primary = TargetKind.RPE),
    )

    private fun plan(session: PlannedSession) = WeeklyPlan(
        weekStart = monday,
        sessions = listOf(session),
        weeklyMinutes = session.durationMin ?: 0,
        longRunMinutes = null,
        qualityCount = 0,
        rationale = "Semana original.",
        confidence = DataConfidence.MEDIUM,
        ruleIds = listOf("R-PLAN-02"),
        evidenceIds = listOf("EV-SEILER-2010"),
    )

    private fun prescription(plannedDurationMin: Int, prescribedDurationMin: Int, prescribedDistanceKm: Double) =
        DailyPrescription(
            date = today,
            plannedSessionId = "session-1",
            plannedType = WorkoutType.EASY,
            plannedTitle = "Fácil",
            plannedDurationMin = plannedDurationMin,
            prescribedType = WorkoutType.EASY,
            title = "Fácil reduzido",
            prescribedDurationMin = prescribedDurationMin,
            targets = PrescriptionTargets(distanceKm = prescribedDistanceKm, primary = TargetKind.RPE),
            adjustment = PrescriptionAdjustment.REDUCE,
            rationale = "Planejado: Fácil (60 min). Hoje: fácil, 48 min.",
            ruleIds = listOf("R-PER-04"),
            evidenceIds = listOf("EV-DANIELS-2014"),
            confidence = DataConfidence.MEDIUM,
            engineVersion = "daily-prescription-v14",
            inputsHash = "inputs-hash",
        )

    private fun activity(durationMin: Int, distanceKm: Double, id: String) = ActivitySummary(
        id = id,
        source = ActivitySource.FIT,
        sport = Sport.RUNNING,
        startTime = Instant.parse("2026-11-04T10:00:00Z"),
        durationSec = durationMin * 60,
        distance = Distance(distanceKm * 1_000.0),
    )

    private fun context(activities: List<ActivitySummary>) = TodayContext(
        checkIn = null,
        metrics = emptyList(),
        profile = null,
        load = null,
        today = today,
        weeklyLoadKm = 0.0,
        lastActivityImportAt = null,
        kmByDay = emptyMap(),
        recentActivity = null,
        activities = activities,
        linkedActivityIds = emptySet(),
    )
}
