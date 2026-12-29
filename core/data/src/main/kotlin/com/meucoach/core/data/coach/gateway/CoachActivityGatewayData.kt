package com.meucoach.core.data.coach.gateway

import com.meucoach.core.data.coach.CoachMemoryRepository
import com.meucoach.core.data.db.MeuCoachDatabase
import com.meucoach.core.data.repository.ActivityRepository
import com.meucoach.core.data.repository.DailyPrescriptionRepository
import com.meucoach.core.data.repository.ProfileRepository
import com.meucoach.core.data.repository.SessionExecutionRepository
import com.meucoach.core.data.repository.StoredActivity
import com.meucoach.core.data.repository.TrainingPlanRepository
import com.meucoach.core.domain.coach.ChatTurn
import com.meucoach.core.domain.coach.CoachMissingFact
import com.meucoach.core.domain.coach.CoachRunAnalysisCalculator
import com.meucoach.core.domain.coach.CoachRunInput
import com.meucoach.core.domain.coach.RunSplitCalculator
import com.meucoach.core.domain.coach.gateway.ActivityDetailDto
import com.meucoach.core.domain.coach.gateway.ActivityQuery
import com.meucoach.core.domain.coach.gateway.ActivitySeriesBucketDto
import com.meucoach.core.domain.coach.gateway.ActivitySeriesQuery
import com.meucoach.core.domain.coach.gateway.ActivitySummaryDto
import com.meucoach.core.domain.coach.gateway.AppStateDto
import com.meucoach.core.domain.coach.gateway.AppStateInput
import com.meucoach.core.domain.coach.gateway.ChatHistoryQuery
import com.meucoach.core.domain.coach.gateway.ChatTurnDto
import com.meucoach.core.domain.coach.gateway.GatewayDates
import com.meucoach.core.domain.coach.gateway.GatewayMeta
import com.meucoach.core.domain.coach.gateway.GatewayPagination
import com.meucoach.core.domain.coach.gateway.GatewayResult
import com.meucoach.core.domain.coach.gateway.SearchActivitiesQuery
import com.meucoach.core.domain.coach.gateway.SeriesBucket
import com.meucoach.core.domain.coach.gateway.WorkoutGradeDto
import com.meucoach.core.domain.feedback.ComparisonPlan
import com.meucoach.core.domain.feedback.ExecutedWorkout
import com.meucoach.core.domain.feedback.WorkoutFeedbackCalculator
import com.meucoach.core.domain.insights.ActivityInsight
import com.meucoach.core.domain.prescription.PlannedSession
import com.meucoach.core.domain.prescription.StartToRunState
import com.meucoach.core.domain.prescription.WorkoutType
import com.meucoach.core.model.ActivitySummary
import com.meucoach.core.model.ExecutionSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import java.time.Clock
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters

/**
 * CL-02b read side of [RoomCoachDataGateway]: activities, series, chat
 * history and app state (ADR 0097 §2.3/D-14).
 *
 * Everything here only calls read methods. `openActivity`/`StoredActivity`
 * internally carry `rawFilePath`/`sourceFileSha256` (and samples carry
 * lat/lon): the mappers in `RoomCoachDataGatewayMappers` drop those columns
 * and this file never copies them into a DTO. Trashed activities are already
 * excluded by `ActivityRepository` (`findById`/`getAll` filter
 * `deletedAt IS NULL`), matching the export rule in `UserDataRepository`.
 */
internal class CoachActivityGatewayData(
    private val database: MeuCoachDatabase,
    private val clock: Clock,
    private val startToRunProvider: (suspend () -> StartToRunState?)?,
    private val appStateProvider: (suspend () -> AppStateInput?)?,
) {
    private val profiles = ProfileRepository(database, clock)
    private val activities = ActivityRepository(database, clock = clock)
    private val memory = CoachMemoryRepository(database, clock)
    private val executions = SessionExecutionRepository(database, clock)
    private val prescriptions = DailyPrescriptionRepository(database, clock)
    private val plans = TrainingPlanRepository(database, clock)

    suspend fun searchActivities(query: SearchActivitiesQuery): GatewayResult<List<ActivitySummaryDto>> {
        val zone = profileZone().second
        val (from, to) = GatewayDates.parseRange(query.from, query.to)
        val all = activities.listActivitySummaries()
            .filter { query.sport == null || it.sport == query.sport }
            .filter { query.modality == null || it.modality == query.modality }
            .filter { summary -> inRange(summary.startTime.atZone(zone).toLocalDate(), from, to) }
            .map { it.toGatewayDto(zone) }
        val page = GatewayPagination.page(all, query.limit, query.cursor)
        return GatewayResult(page.items, page.meta)
    }

    suspend fun getActivity(query: ActivityQuery): GatewayResult<ActivityDetailDto?> {
        val zone = profileZone().second
        val stored = activities.openActivity(query.activityId)
            ?: return GatewayResult(null, GatewayMeta(count = 0, available = false))
        val imported = stored.imported
        val summaries = activities.listActivitySummaries().sortedByDescending { it.startTime }
        val previous = summaries.indexOfFirst { it.id == query.activityId }
            .takeIf { it >= 0 }
            ?.let { index -> summaries.getOrNull(index + 1) }
        val analysis = if (imported.durationSec > 0) {
            runCatching {
                CoachRunAnalysisCalculator.calculate(
                    CoachRunInput(
                        activityId = stored.id,
                        date = imported.startTime.atZone(zone).toLocalDate(),
                        sport = imported.sport,
                        durationSec = imported.durationSec,
                        movingTimeSec = imported.movingTimeSec,
                        distanceM = imported.distanceM,
                        averagePace = imported.averagePace,
                        averageHeartRate = imported.averageHeartRate,
                        maxHeartRate = imported.maxHeartRate,
                        averageCadenceSpm = imported.averageCadenceSpm,
                        elevationGainM = imported.elevationGainM,
                        laps = imported.laps,
                        samples = imported.samples,
                        modality = imported.modality,
                    ),
                )
            }.getOrNull()
        } else {
            null
        }
        val splits = analysis?.splits ?: RunSplitCalculator.calculate(
            laps = imported.laps,
            samples = imported.samples,
            totalDurationSec = imported.durationSec,
            totalDistanceM = imported.distanceM,
        ).splits
        val summary = ActivitySummaryDto(
            id = stored.id,
            date = imported.startTime.atZone(zone).toLocalDate().toString(),
            timezone = zone.id,
            sport = imported.sport.name,
            modality = imported.modality.name,
            sourceKind = imported.source.toGatewayKind(),
            durationSec = imported.durationSec,
            distanceM = imported.distanceM,
            movingTimeSec = imported.movingTimeSec,
            averagePaceSecPerKm = (imported.averagePace ?: analysis?.averagePace)?.secondsPerKm,
            bestPaceSecPerKm = analysis?.bestPace?.secondsPerKm,
            averageHeartRate = imported.averageHeartRate,
            maxHeartRate = imported.maxHeartRate,
            averageCadenceSpm = imported.averageCadenceSpm,
            modalitySource = imported.modalitySource?.name,
            inclinePercent = imported.inclinePercent,
        )
        val workoutGrade = workoutGrade(
            stored = stored,
            summary = summaries.firstOrNull { it.id == stored.id },
            insights = analysis?.insights.orEmpty(),
        )
        val dto = ActivityDetailDto(
            summary = summary,
            subSport = imported.subSport,
            averagePowerW = imported.averagePowerW,
            maxPowerW = imported.maxPowerW,
            maxCadenceSpm = imported.maxCadenceSpm,
            averageStepLengthM = imported.averageStepLengthM,
            elevationGainM = imported.elevationGainM,
            elevationLossM = imported.elevationLossM,
            calories = imported.calories,
            laps = imported.laps.sortedBy { it.index }.map { it.toGatewayDto() },
            splits = splits.map { it.toGatewayDto() },
            halves = analysis?.halves?.toGatewayDto(),
            insights = analysis?.insights.orEmpty().map { it.toGatewayDto() },
            alternates = database.activityAlternateDao().getForActivity(stored.id)
                .map { it.toGatewayDto(zone) },
            hasSamples = imported.samples.isNotEmpty(),
            sampleCount = imported.samples.size.takeIf { it > 0 },
            sampleWarning = stored.sampleWarning,
            previousActivity = previous?.toGatewayDto(zone),
            missingFacts = analysis?.missing.orEmpty()
                .filter { it in ACTIVITY_MISSING_FACTS }
                .map { it.name },
            workoutGrade = workoutGrade,
        )
        return GatewayResult(dto, GatewayMeta(count = 1))
    }

    suspend fun getActivitySeries(query: ActivitySeriesQuery): GatewayResult<List<ActivitySeriesBucketDto>?> {
        val stored = activities.openActivity(query.activityId)
            ?: return GatewayResult(null, GatewayMeta(count = 0, available = false))
        val imported = stored.imported
        val buckets = when (query.bucket) {
            SeriesBucket.KM -> ActivitySeriesAggregation.fromKilometreSplits(
                splits = RunSplitCalculator.calculate(
                    laps = imported.laps,
                    samples = imported.samples,
                    totalDurationSec = imported.durationSec,
                    totalDistanceM = imported.distanceM,
                ).splits,
                samples = imported.samples,
            )

            SeriesBucket.FIVE_MINUTES -> ActivitySeriesAggregation.fromFiveMinutes(imported.samples)
        }
        val page = GatewayPagination.page(buckets, query.limit, query.cursor)
        return GatewayResult(page.items, page.meta)
    }

    suspend fun getChatHistory(query: ChatHistoryQuery): GatewayResult<List<ChatTurnDto>> {
        val zone = profileZone().second
        val (from, to) = GatewayDates.parseRange(query.from, query.to)
        val needle = query.searchText?.trim()?.lowercase()?.takeIf { it.isNotEmpty() }
        val turns = memory.observeTurns().first()
            .sortedByDescending { it.createdAt }
            .filter { inRange(it.createdAt.atZone(zone).toLocalDate(), from, to) }
            .filter { turn -> needle == null || turn.matches(needle) }
            .map { it.toGatewayDto(zone) }
        val page = GatewayPagination.page(turns, query.limit, query.cursor)
        return GatewayResult(page.items, page.meta)
    }

    suspend fun getAppState(): GatewayResult<AppStateDto> {
        val profile = profiles.getProfile()
        val zone = profile?.let { ZoneId.of(it.timezone) } ?: clock.zone
        val today = clock.instant().atZone(zone).toLocalDate()
        val start = startToRunProvider?.let { runCatching { it() }.getOrNull() }
        val input = appStateProvider?.let { runCatching { it() }.getOrNull() }
        val summaries = activities.listActivitySummaries()
        val liveIds = summaries.map { it.id }.toSet()
        val jobsByStatus = database.importJobDao().getAll()
            .filter { it.activityId == null || it.activityId in liveIds }
            .groupingBy { it.status.name }
            .eachCount()
        val dto = AppStateDto(
            date = today.toString(),
            timezone = zone.id,
            startToRunStage = start?.stage?.name,
            startToRunWeek = start?.week,
            startToRunGraduated = start?.graduated,
            healthLastSyncedDate = input?.healthSync?.lastSyncedDate,
            healthLastSyncedAt = input?.healthSync?.lastSyncedAt,
            healthLastAttemptAt = input?.healthSync?.lastAttemptAt,
            treadmillOverrideToday = input?.treadmillOverrideDate
                ?.let { value -> runCatching { LocalDate.parse(value) == today }.getOrNull() },
            lowImpactWalkAcceptedToday = input?.lowImpactWalkDate
                ?.let { value -> runCatching { LocalDate.parse(value) == today }.getOrNull() },
            coachLocalEnabled = input?.coachLocal?.enabled,
            coachLicenseAccepted = input?.coachLocal?.licenseAccepted,
            coachModelInstalled = input?.coachModel?.installed,
            coachModelId = input?.coachModel?.selectedModelId,
            coachModelState = input?.coachModel?.state,
            lastImportAt = activities.lastImportedAt()
                ?.atZone(zone)?.toOffsetDateTime()?.toString(),
            lastImportSourceKind = summaries.maxByOrNull { it.startTime }?.source?.toGatewayKind(),
            activityCount = summaries.size,
            importJobsByStatus = jobsByStatus,
        )
        return GatewayResult(dto, GatewayMeta(count = 1))
    }

    /**
     * Adherence grade of the day's plan (ADR 0110, `R-FEEDBACK-02`) from facts
     * already read here: the summary loaded above, the insights of the
     * analysis above and the day's planned session/prescription/execution.
     * Plan precedence mirrors `GetSessionComparison`: a persisted daily
     * prescription is the authority (a REST prescription yields no plan and
     * never falls back), the week session is only the fallback for a linked
     * day without prescription, and an unlinked run has no plan at all.
     *
     * Privacy (ADR 0107 §2.4): the executed RPE is ONLY the execution's own
     * (`execution?.rpe`). The activity's recorded `userRpe`/`userNote` never
     * enter the grade or any DTO field, not even as a fallback.
     * [PlannedSession.qualityKind] is read from the planned session loaded
     * for the plan resolution when the effective plan is a quality session;
     * it is never inferred from title or type. Any read failure degrades to
     * an absent grade (`null`), never to a fabricated one.
     */
    @Suppress("SwallowedException") // Any read failure degrades to an absent grade.
    private suspend fun workoutGrade(
        stored: StoredActivity,
        summary: ActivitySummary?,
        insights: List<ActivityInsight>,
    ): WorkoutGradeDto? {
        val activitySummary = summary ?: return null
        return try {
            val date = stored.localDate
            val planned = plans.getWeek(date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)))
                ?.sessions?.firstOrNull { it.date == date }
            val execution = executions.getForActivity(stored.id)
                ?.takeIf { it.source == ExecutionSource.ACTIVITY }
            val linked = execution != null || planned?.activityId == stored.id
            val prescription = if (linked) prescriptions.getLatest(date) else null
            val plan = when {
                !linked -> null
                prescription != null -> ComparisonPlan.from(prescription)
                else -> planned?.let { ComparisonPlan.from(it) }
            }
            val qualityKind = planned?.qualityKind?.takeIf { plan?.type == WorkoutType.QUALITY }
            val executed = ExecutedWorkout.from(
                activity = activitySummary,
                rpe = execution?.rpe,
                qualityKind = qualityKind,
            )
            val feedback = WorkoutFeedbackCalculator.grade(plan, executed, insights)
            WorkoutGradeDto(
                stars = feedback.stars?.value,
                notGradedReason = feedback.notGradedReason?.name,
                confidence = feedback.confidence.name,
                reasons = feedback.reasons.map { it.name },
                ruleId = feedback.ruleId,
            )
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            null
        }
    }

    private suspend fun profileZone(): Pair<com.meucoach.core.model.AthleteProfile?, ZoneId> {
        val profile = profiles.getProfile()
        return profile to (profile?.let { ZoneId.of(it.timezone) } ?: clock.zone)
    }

    private fun ChatTurn.matches(needle: String): Boolean = when (this) {
        is ChatTurn.You -> body.lowercase().contains(needle)

        is ChatTurn.Coach ->
            title.lowercase().contains(needle) ||
                body.lowercase().contains(needle) ||
                bullets.any { it.lowercase().contains(needle) }
    }

    private fun inRange(date: LocalDate, from: LocalDate?, to: LocalDate?): Boolean =
        (from == null || !date.isBefore(from)) && (to == null || !date.isAfter(to))

    private companion object {
        val ACTIVITY_MISSING_FACTS: Set<CoachMissingFact> = setOf(
            CoachMissingFact.DISTANCE,
            CoachMissingFact.AVERAGE_PACE,
            CoachMissingFact.SPLITS,
            CoachMissingFact.HALVES,
            CoachMissingFact.HEART_RATE,
            CoachMissingFact.CADENCE,
            CoachMissingFact.ELEVATION,
            CoachMissingFact.MOVING_TIME,
        )
    }
}
