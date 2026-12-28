package com.meucoach.app.coach

import com.meucoach.app.application.GetSessionComparison
import com.meucoach.app.application.PersistedTrainingSignals
import com.meucoach.app.application.readinessResult
import com.meucoach.app.time.TimeProvider
import com.meucoach.app.time.weekStart
import com.meucoach.core.data.repository.ActivityRepository
import com.meucoach.core.data.repository.DailyPrescriptionRepository
import com.meucoach.core.data.repository.StoredActivity
import com.meucoach.core.data.repository.TrainingPlanRepository
import com.meucoach.core.domain.coach.CoachNextSubject
import com.meucoach.core.domain.coach.CoachRunInput
import com.meucoach.core.domain.coach.CoachStageContext
import com.meucoach.core.domain.feedback.SessionComparison
import com.meucoach.core.domain.prescription.DailyPrescription
import com.meucoach.core.domain.prescription.PlannedSession
import com.meucoach.core.domain.readiness.ReadinessResult
import com.meucoach.core.model.ActivitySummary
import com.meucoach.core.model.DailyCheckIn
import com.meucoach.core.model.SessionExecution
import com.meucoach.core.model.Sport
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import javax.inject.Inject

/**
 * Read-only snapshot of the last finished run and the day it belongs to
 * (ADR 0078 §5). The source is the only place that touches Room for the run
 * analysis; the pure calculator receives [CoachRunInput] with laps/samples
 * only for the on-device split math. The fact pack built from it never carries
 * the athlete name, GPS, raw file, device name or exact UTC timestamps.
 */
interface CoachLastRunSource {
    /**
     * Loads the run of [dayOffset] (0 = today, -1 = yesterday) or the latest
     * run when null. F1 only resolves relative days; an explicit calendar date
     * stays out of scope. A day without a run returns null instead of falling
     * back to another day, so the analysis never attributes the wrong run.
     */
    suspend fun load(dayOffset: Int? = null): CoachLastRunData?
}

data class CoachLastRunData(
    val activity: StoredActivity,
    val summary: ActivitySummary,
    val localDate: LocalDate,
    val session: PlannedSession?,
    val prescription: DailyPrescription?,
    val execution: SessionExecution?,
    val comparison: SessionComparison?,
    val readiness: ReadinessResult?,
    val checkIn: DailyCheckIn?,
    val nextSession: PlannedSession?,
    val today: LocalDate,
    val stage: CoachStageContext = CoachStageContext.STANDARD,
) {
    /**
     * Maps the persisted aggregate to the pure calculator input. Laps and
     * samples stay on-device because the split calculator needs them; the fact
     * pack only receives derived splits, never the raw series.
     */
    fun toRunInput(): CoachRunInput = CoachRunInput(
        activityId = activity.id,
        date = localDate,
        sport = summary.sport,
        durationSec = summary.durationSec,
        movingTimeSec = activity.imported.movingTimeSec,
        distanceM = summary.distance.meters.takeIf { summary.hasDistance },
        averagePace = summary.averagePace ?: activity.imported.averagePace,
        averageHeartRate = summary.averageHeartRate ?: activity.imported.averageHeartRate,
        maxHeartRate = summary.maxHeartRate ?: activity.imported.maxHeartRate,
        averageCadenceSpm = summary.averageCadenceSpm ?: activity.imported.averageCadenceSpm,
        elevationGainM = activity.imported.elevationGainM,
        laps = activity.imported.laps,
        samples = activity.imported.samples,
        comparison = comparison,
        readiness = readiness,
        checkIn = checkIn,
        nextSession = nextSession,
        modality = summary.modality,
        stage = stage,
    )
}

class RoomCoachLastRunSource @Inject constructor(
    private val activities: ActivityRepository,
    private val plans: TrainingPlanRepository,
    private val prescriptions: DailyPrescriptionRepository,
    private val comparisons: GetSessionComparison,
    private val signals: CoachSignalsSource,
    private val next: CoachNextSource,
    private val time: TimeProvider,
) : CoachLastRunSource {
    override suspend fun load(dayOffset: Int?): CoachLastRunData? {
        val today = time.currentDate()
        val zone = time.zoneId.value
        val targetDate = dayOffset?.let { today.plusDays(it.toLong()) }
        val persisted = signals.observeSignals().first()
        val runs = persisted.activities
            .filter { it.sport == Sport.RUNNING || it.sport == Sport.TREADMILL }
            .filter { targetDate == null || it.startTime.atZone(zone).toLocalDate() == targetDate }
        val latest = runs.firstOrNull() ?: return null

        val latestDay = latest.startTime.atZone(zone).toLocalDate()
        val sameDay = runs.filter { it.startTime.atZone(zone).toLocalDate() == latestDay }
        val daySession = plans.getWeek(latestDay.weekStart())
            ?.sessions
            ?.firstOrNull { it.date == latestDay }
        // The linked run is the day's evidence and explains the prescription;
        // an unlinked run is a free run even when it started later.
        val chosen = sameDay.firstOrNull { summary ->
            persisted.executionFor(summary.id) != null || daySession?.activityId == summary.id
        } ?: sameDay.first()

        val stored = activities.openActivity(chosen.id) ?: return null
        val localDate = stored.localDate
        val session = plans.getWeek(localDate.weekStart())
            ?.sessions
            ?.firstOrNull { it.date == localDate }
        val checkIn = persisted.checkInOn(localDate)
        val nextContext = next.observeNext().first()
        val nextSession = (nextContext.subject as? CoachNextSubject.Training)?.session
        return CoachLastRunData(
            activity = stored,
            summary = chosen,
            localDate = localDate,
            session = session,
            prescription = prescriptions.getLatest(localDate),
            execution = persisted.executionFor(chosen.id),
            comparison = comparisons.forActivity(stored),
            readiness = readinessResult(checkIn, persisted.metrics, localDate),
            checkIn = checkIn,
            nextSession = nextSession,
            today = today,
            stage = nextContext.stage,
        )
    }

    private fun PersistedTrainingSignals.executionFor(activityId: String): SessionExecution? =
        executions.firstOrNull { it.activityId == activityId }
}
