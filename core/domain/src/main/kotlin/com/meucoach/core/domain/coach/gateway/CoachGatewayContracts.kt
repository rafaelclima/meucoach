package com.meucoach.core.domain.coach.gateway

import com.meucoach.core.model.ActivityModality
import com.meucoach.core.model.RaceStatus
import com.meucoach.core.model.Sport
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeParseException

/**
 * Pure contracts of the Coach Livre read-only gateway (ADR 0097 §2.3, CL-02a).
 *
 * These types carry no Android/Room/Hilt reference: the model-facing planner
 * (CL-03) validates JSON arguments into the query types and serializes the
 * results. Absence is always `null`, never a numeric zero.
 */
data class GatewayMeta(
    val count: Int,
    val truncated: Boolean = false,
    val nextCursor: String? = null,
    val available: Boolean = true,
) {
    init {
        require(count >= 0) { "Gateway meta count must not be negative" }
        require(nextCursor == null || truncated) { "A next cursor requires a truncated page" }
    }
}

data class GatewayResult<T>(val data: T, val meta: GatewayMeta)

data class PageResult<T>(val items: List<T>, val meta: GatewayMeta)

object GatewayPagination {
    const val DEFAULT_LIMIT = 5
    const val MIN_LIMIT = 1
    const val MAX_LIMIT = 20

    fun validateLimit(limit: Int) {
        require(limit in MIN_LIMIT..MAX_LIMIT) { "Limit must be between $MIN_LIMIT and $MAX_LIMIT" }
    }

    fun validateCursor(cursor: String?) {
        if (cursor == null) return
        require(offsetOf(cursor) >= 0) { "Cursor must be a non-negative offset" }
    }

    fun offsetOf(cursor: String?): Int {
        if (cursor == null) return 0
        return cursor.toIntOrNull()?.takeIf { it >= 0 }
            ?: throw IllegalArgumentException("Cursor must be a non-negative offset")
    }

    fun <T> page(items: List<T>, limit: Int, cursor: String?): PageResult<T> {
        validateLimit(limit)
        val offset = offsetOf(cursor)
        val sliced = items.drop(offset).take(limit)
        val truncated = offset + sliced.size < items.size
        return PageResult(
            items = sliced,
            meta = GatewayMeta(
                count = sliced.size,
                truncated = truncated,
                nextCursor = if (truncated) (offset + sliced.size).toString() else null,
            ),
        )
    }
}

object GatewayDates {
    fun parseLocalDate(value: String, field: String): LocalDate = try {
        LocalDate.parse(value)
    } catch (error: DateTimeParseException) {
        throw IllegalArgumentException("$field must be an ISO local date (yyyy-MM-dd)", error)
    }

    fun parseRange(from: String?, to: String?): Pair<LocalDate?, LocalDate?> {
        val start = from?.let { parseLocalDate(it, "from") }
        val end = to?.let { parseLocalDate(it, "to") }
        require(start == null || end == null || !end.isBefore(start)) { "from must not be after to" }
        return start to end
    }
}

class ProfileQuery

data class SearchActivitiesQuery(
    val from: String? = null,
    val to: String? = null,
    val sport: Sport? = null,
    val modality: ActivityModality? = null,
    val limit: Int = GatewayPagination.DEFAULT_LIMIT,
    val cursor: String? = null,
) {
    init {
        GatewayPagination.validateLimit(limit)
        GatewayPagination.validateCursor(cursor)
        GatewayDates.parseRange(from, to)
    }
}

data class ActivityQuery(val activityId: String) {
    init {
        require(activityId.isNotBlank()) { "activityId must not be blank" }
    }
}

enum class SeriesBucket {
    KM,
    FIVE_MINUTES,
}

data class ActivitySeriesQuery(
    val activityId: String,
    val bucket: SeriesBucket = SeriesBucket.KM,
    val limit: Int = GatewayPagination.DEFAULT_LIMIT,
    val cursor: String? = null,
) {
    init {
        require(activityId.isNotBlank()) { "activityId must not be blank" }
        GatewayPagination.validateLimit(limit)
        GatewayPagination.validateCursor(cursor)
    }
}

data class ChatHistoryQuery(
    val from: String? = null,
    val to: String? = null,
    val searchText: String? = null,
    val limit: Int = GatewayPagination.DEFAULT_LIMIT,
    val cursor: String? = null,
) {
    init {
        GatewayPagination.validateLimit(limit)
        GatewayPagination.validateCursor(cursor)
        GatewayDates.parseRange(from, to)
        require(searchText == null || searchText.length <= MAX_SEARCH_TEXT_LENGTH) {
            "searchText must be at most $MAX_SEARCH_TEXT_LENGTH characters"
        }
    }

    companion object {
        const val MAX_SEARCH_TEXT_LENGTH = 100
    }
}

class AppStateQuery

data class HealthQuery(
    val from: String? = null,
    val to: String? = null,
    val limit: Int = GatewayPagination.DEFAULT_LIMIT,
    val cursor: String? = null,
) {
    init {
        GatewayPagination.validateLimit(limit)
        GatewayPagination.validateCursor(cursor)
        GatewayDates.parseRange(from, to)
    }
}

data class TrainingStateQuery(val date: String? = null) {
    init {
        date?.let { GatewayDates.parseLocalDate(it, "date") }
    }
}

data class PlanQuery(val weekStart: String, val date: String? = null) {
    init {
        val monday = GatewayDates.parseLocalDate(weekStart, "weekStart")
        require(monday.dayOfWeek == DayOfWeek.MONDAY) { "weekStart must be a Monday" }
        date?.let { GatewayDates.parseLocalDate(it, "date") }
    }
}

data class TrainingHistoryQuery(
    val from: String? = null,
    val to: String? = null,
    val limit: Int = GatewayPagination.DEFAULT_LIMIT,
    val cursor: String? = null,
) {
    init {
        GatewayPagination.validateLimit(limit)
        GatewayPagination.validateCursor(cursor)
        GatewayDates.parseRange(from, to)
    }
}

data class RacesQuery(
    val status: RaceStatus? = null,
    val limit: Int = GatewayPagination.DEFAULT_LIMIT,
    val cursor: String? = null,
) {
    init {
        GatewayPagination.validateLimit(limit)
        GatewayPagination.validateCursor(cursor)
    }
}

data class ProgressQuery(val weeks: Int = 4) {
    init {
        require(weeks in 1..MAX_WEEKS) { "Weeks must be between 1 and $MAX_WEEKS" }
    }

    companion object {
        const val MAX_WEEKS = 20
    }
}

data class WeatherQuery(
    val from: String? = null,
    val to: String? = null,
    val limit: Int = GatewayPagination.DEFAULT_LIMIT,
    val cursor: String? = null,
) {
    init {
        GatewayPagination.validateLimit(limit)
        GatewayPagination.validateCursor(cursor)
        GatewayDates.parseRange(from, to)
    }
}

data class KnowledgeQuery(val topic: String) {
    init {
        require(topic.isNotBlank()) { "Topic must not be blank" }
    }
}

enum class CalculateKind {
    PACE_FROM_TIME_DISTANCE,
    TIME_FROM_PACE_DISTANCE,
    DISTANCE_FROM_PACE_TIME,
    HALF_TIME,
}

data class CalculateQuery(
    val kind: CalculateKind,
    val paceSecPerKm: Int? = null,
    val distanceM: Double? = null,
    val timeSec: Int? = null,
) {
    init {
        when (kind) {
            CalculateKind.PACE_FROM_TIME_DISTANCE -> {
                require(timeSec != null && timeSec > 0) { "timeSec is required and must be positive" }
                require(distanceM != null && distanceM > 0.0 && distanceM.isFinite()) {
                    "distanceM is required and must be finite and positive"
                }
            }

            CalculateKind.TIME_FROM_PACE_DISTANCE -> {
                require(paceSecPerKm != null && paceSecPerKm > 0) { "paceSecPerKm is required and must be positive" }
                require(distanceM != null && distanceM > 0.0 && distanceM.isFinite()) {
                    "distanceM is required and must be finite and positive"
                }
            }

            CalculateKind.DISTANCE_FROM_PACE_TIME -> {
                require(paceSecPerKm != null && paceSecPerKm > 0) { "paceSecPerKm is required and must be positive" }
                require(timeSec != null && timeSec > 0) { "timeSec is required and must be positive" }
            }

            CalculateKind.HALF_TIME -> {
                require(timeSec != null && timeSec > 0) { "timeSec is required and must be positive" }
            }
        }
    }
}

/**
 * Registered profile snapshot for `get_profile` (ADR 0097 §2.3).
 *
 * Coordinates and the avatar path never appear here (`hasAvatar` only);
 * weight/height are the registered values, exposed for a direct question
 * about them and never as an input to any calculation (M-11/D-14).
 */
data class ProfileDto(
    val birthDate: String,
    val sex: String,
    val experience: String,
    val timezone: String,
    val name: String? = null,
    val goalType: String? = null,
    val goalTargetDate: String? = null,
    val goalTargetDistanceM: Double? = null,
    val goalTargetTimeSec: Int? = null,
    val city: String? = null,
    val units: String = "METRIC",
    val weeklyAvailability: Map<String, Int> = emptyMap(),
    val dayPreferencesLongRunDay: String? = null,
    val dayPreferencesQualityDays: List<String> = emptyList(),
    val preferredTrainingTimeMinutes: Int? = null,
    val restingHeartRate: Int? = null,
    val maxHeartRateObserved: Int? = null,
    val lactateThresholdHeartRate: Int? = null,
    val thresholdPaceSecPerKm: Int? = null,
    val vdot: Double? = null,
    val vdotSource: String? = null,
    val vdotCalibratedAt: String? = null,
    val vdotReferenceDistanceM: Double? = null,
    val vdotReferenceDurationSec: Int? = null,
    val heightCm: Double? = null,
    val weightKg: Double? = null,
    val treadmillAccess: Boolean = false,
    val recentRunningProblem: Boolean? = null,
    val hasAvatar: Boolean = false,
    val startToRunStage: String? = null,
    val startToRunWeek: Int? = null,
)

data class CheckInDto(
    val sleepQuality: Int,
    val fatigue: Int,
    val soreness: Int,
    val stress: Int,
    val hooperSum: Int,
    val illnessOrInjury: Boolean = false,
    val heatLevel: String = "NONE",
    val painLevel0to10: Int? = null,
    val gaitAltered: Boolean? = null,
    val painWorseNextDay: Boolean? = null,
)

data class DailyHealthDto(
    val date: String,
    val sleepDurationMin: Int? = null,
    val restingHeartRate: Double? = null,
    val hrvRmssdMs: Double? = null,
    val spo2Avg: Double? = null,
    val metricsSource: String? = null,
    val checkIn: CheckInDto? = null,
)

data class HrZoneDto(val zone: String, val minBpm: Int, val maxBpm: Int? = null)

data class PaceZoneDto(val zone: String, val minSecPerKm: Int, val maxSecPerKm: Int)

data class TrainingStateDto(
    val date: String,
    val timezone: String,
    val readinessScore: Int? = null,
    val readinessLevel: String? = null,
    val readinessConfidence: String? = null,
    val readinessComponents: Map<String, Int> = emptyMap(),
    val readinessMissing: List<String> = emptyList(),
    val readinessFlags: List<String> = emptyList(),
    val hasCheckIn: Boolean = false,
    val loadMetric: String? = null,
    val loadCtl: Double? = null,
    val loadAtl: Double? = null,
    val loadTsb: Double? = null,
    val acwr: Double? = null,
    val acwrReliable: Boolean? = null,
    val monotony: Double? = null,
    val strain: Double? = null,
    val loadDataState: String? = null,
    val loadCoverageDaysWithLoad: Int? = null,
    val loadCoverageDaysWithoutData: Int? = null,
    val loadCoverageSourceFresh: Boolean? = null,
    val hrZones: List<HrZoneDto>? = null,
    val paceZones: List<PaceZoneDto>? = null,
    val ruleIds: List<String> = emptyList(),
    val evidenceIds: List<String> = emptyList(),
    val confidence: String? = null,
)

data class TargetsDto(
    val paceFastSecPerKm: Int? = null,
    val paceSlowSecPerKm: Int? = null,
    val heartRateMinBpm: Int? = null,
    val heartRateMaxBpm: Int? = null,
    val zone: String? = null,
    val distanceKm: Double? = null,
    val rpe: Int? = null,
    val primary: String? = null,
)

data class BlockDto(
    val kind: String,
    val repetitions: Int? = null,
    val workSec: Int? = null,
    val recoverySec: Int? = null,
    val recoveryKind: String? = null,
    val target: String? = null,
)

data class StructureDto(
    val warmupMin: Int,
    val cooldownMin: Int,
    val totalMin: Int,
    val startToRunWeek: Int? = null,
    val lowImpact: Boolean = false,
    val blocks: List<BlockDto> = emptyList(),
)

data class PlannedSessionDto(
    val id: String,
    val date: String,
    val type: String,
    val title: String,
    val durationMin: Int? = null,
    val rationale: String? = null,
    val targets: TargetsDto? = null,
    val status: String? = null,
    val completionEvidence: String? = null,
    val qualityKind: String? = null,
    val structure: StructureDto? = null,
    val ruleIds: List<String> = emptyList(),
    val evidenceIds: List<String> = emptyList(),
    val executionId: String? = null,
    val activityId: String? = null,
)

data class WeeklyPlanDto(
    val weekStart: String,
    val createdOn: String? = null,
    val version: Int? = null,
    val generatorVersion: String? = null,
    val weeklyMinutes: Int? = null,
    val longRunMinutes: Int? = null,
    val qualityCount: Int? = null,
    val rationale: String? = null,
    val confidence: String? = null,
    val ruleIds: List<String> = emptyList(),
    val evidenceIds: List<String> = emptyList(),
    val sessions: List<PlannedSessionDto> = emptyList(),
)

data class PrescriptionDto(
    val date: String,
    val prescribedType: String,
    val title: String,
    val prescribedDurationMin: Int? = null,
    val plannedSessionId: String? = null,
    val plannedType: String? = null,
    val adjustment: String? = null,
    val rationale: String? = null,
    val targets: TargetsDto? = null,
    val confidence: String? = null,
    val engineVersion: String? = null,
    val qualityBlockReason: String? = null,
    val decisionDetail: String? = null,
    val unlockHint: String? = null,
    val heatSource: String? = null,
    val ruleIds: List<String> = emptyList(),
    val evidenceIds: List<String> = emptyList(),
)

data class PlanResultDto(val plan: WeeklyPlanDto? = null, val prescription: PrescriptionDto? = null)

data class SessionExecutionDto(
    val id: String,
    val plannedSessionId: String? = null,
    val activityId: String? = null,
    val date: String? = null,
    val durationSec: Int,
    val distanceM: Double? = null,
    val rpe: Int? = null,
    val source: String,
    val modality: String = "UNKNOWN",
    val lowImpact: Boolean = false,
)

data class ReplacedSessionDto(
    val date: String,
    val type: String,
    val title: String,
    val durationMin: Int? = null,
    val status: String? = null,
)

data class PlanRevisionDto(
    val id: String,
    val weekStart: String,
    val fromVersion: Int,
    val toVersion: Int,
    val trigger: String,
    val reason: String,
    val createdAtDate: String? = null,
    val confidence: String? = null,
    val ruleIds: List<String> = emptyList(),
    val evidenceIds: List<String> = emptyList(),
    val replacedSessions: List<ReplacedSessionDto> = emptyList(),
)

data class TrainingHistoryDto(
    val executions: List<SessionExecutionDto> = emptyList(),
    val revisions: List<PlanRevisionDto> = emptyList(),
)

data class RaceDto(
    val id: String,
    val date: String,
    val distanceMeters: Double,
    val status: String,
    val distanceLabel: String? = null,
    val distanceClass: String? = null,
    val targetTimeSec: Int? = null,
    val targetPaceSecPerKm: Int? = null,
    val predictedTimeSec: Int? = null,
    val predictionRangeMinSec: Int? = null,
    val predictionRangeMaxSec: Int? = null,
    val predictionConfidence: String? = null,
    val predictionUnavailableReason: String? = null,
    val completionSource: String? = null,
    val activityId: String? = null,
    val resolvedDate: String? = null,
)

data class AdherenceDto(
    val planned: Int,
    val done: Int,
    val verified: Int,
    val manual: Int,
    val legacy: Int,
    val skipped: Int,
    val completionRatio: Double? = null,
    val verifiedRatio: Double? = null,
)

data class VolumeDto(
    val plannedMin: Int? = null,
    val executedMin: Int? = null,
    val percentOfPlan: Int? = null,
    val extraMin: Int? = null,
    val lowImpactMin: Int? = null,
)

data class QualityDto(val planned: Int, val kept: Int, val downgraded: Int, val firstDowngradeDetail: String? = null)

data class ReadinessWeekDto(val measuredDays: Int, val averageScore: Int? = null, val redDays: Int = 0)

data class SleepWeekDto(val measuredNights: Int, val averageMinutes: Int? = null, val shortNights: Int = 0)

data class ObservationDto(
    val kind: String,
    val ruleId: String,
    val confidence: String? = null,
    val evidenceIds: List<String> = emptyList(),
)

data class WeeklyProgressDto(
    val weekStart: String,
    val weekEnd: String,
    val status: String,
    val adherence: AdherenceDto? = null,
    val volume: VolumeDto? = null,
    val quality: QualityDto? = null,
    val readiness: ReadinessWeekDto? = null,
    val sleep: SleepWeekDto? = null,
    val observations: List<ObservationDto> = emptyList(),
    val ruleIds: List<String> = emptyList(),
    val evidenceIds: List<String> = emptyList(),
    val confidence: String? = null,
)

data class ProgressSummaryDto(
    val availableWeeks: Int = 0,
    val plannedSessions: Int = 0,
    val doneSessions: Int = 0,
    val adherencePercent: Int? = null,
    val plannedMinutes: Int = 0,
    val executedMinutes: Int = 0,
    val extraMinutes: Int = 0,
    val volumePercent: Int? = null,
    val avgReadiness: Int? = null,
    val redDays: Int = 0,
    val avgSleepMinutes: Int? = null,
    val shortNights: Int = 0,
    val easyPercent28d: Int? = null,
    val intensitySessions28d: Int = 0,
)

data class ProgressDto(
    val weeks: List<WeeklyProgressDto> = emptyList(),
    val summary: ProgressSummaryDto = ProgressSummaryDto(),
)

data class WeatherDto(
    val validAt: String,
    val timezone: String,
    val temperatureC: Double? = null,
    val dewPointC: Double? = null,
    val apparentTemperatureC: Double? = null,
    val humidityPct: Double? = null,
    val precipitationProbabilityPct: Double? = null,
    val weatherCode: Int? = null,
    val windSpeedKph: Double? = null,
    val heat: String? = null,
    val source: String? = null,
)

data class KnowledgeEntryDto(val kind: String, val id: String, val title: String, val source: String = "")

data class KnowledgeDto(val topic: String, val matches: List<KnowledgeEntryDto> = emptyList())

data class CalculateDto(
    val kind: String,
    val paceSecPerKm: Int? = null,
    val pace: String? = null,
    val timeSec: Int? = null,
    val time: String? = null,
    val distanceM: Double? = null,
    val distanceKm: Double? = null,
    val halfTimeSec: Int? = null,
    val halfTime: String? = null,
)

/**
 * Activity summary for `search_activities`/`get_activity` (ADR 0097 §2.3).
 *
 * [date] is the local date of the start instant in the profile timezone.
 * [sourceKind] is a generic type only (`FILE`/`HEALTH_CONNECT`/`MANUAL`):
 * serial FIT, device name and raw file path never appear here. Trashed
 * activities are excluded by every activity tool.
 */
data class ActivitySummaryDto(
    val id: String,
    val date: String,
    val timezone: String,
    val sport: String,
    val modality: String,
    val sourceKind: String,
    val durationSec: Int,
    /** Null when the file had no distance (ADR 0101); never zero for absence. */
    val distanceM: Double? = null,
    val movingTimeSec: Int? = null,
    val averagePaceSecPerKm: Int? = null,
    val bestPaceSecPerKm: Int? = null,
    val averageHeartRate: Int? = null,
    val maxHeartRate: Int? = null,
    val averageCadenceSpm: Int? = null,
    val modalitySource: String? = null,
    val inclinePercent: Double? = null,
) {
    init {
        require(distanceM == null || (distanceM.isFinite() && distanceM >= 0.0)) {
            "Activity distance must be null or finite and non-negative"
        }
    }
}

data class ActivityLapDto(
    val index: Int,
    val durationSec: Int,
    /** Null when the lap carried no distance (ADR 0101); never zero for absence. */
    val distanceM: Double? = null,
    val averageHeartRate: Int? = null,
    val maxHeartRate: Int? = null,
    val averagePaceSecPerKm: Int? = null,
    val averageCadenceSpm: Int? = null,
    val averagePowerW: Int? = null,
    val elevationGainM: Double? = null,
) {
    init {
        require(distanceM == null || (distanceM.isFinite() && distanceM >= 0.0)) {
            "Lap distance must be null or finite and non-negative"
        }
    }
}

data class ActivitySplitDto(
    val index: Int,
    val distanceKm: Double,
    val durationSec: Int,
    val paceSecPerKm: Int? = null,
    val averageHeartRate: Int? = null,
    val maxHeartRate: Int? = null,
    val elevationGainM: Double? = null,
    val isPartial: Boolean = false,
    val source: String,
)

data class ActivityHalvesDto(
    val firstPaceSecPerKm: Int? = null,
    val secondPaceSecPerKm: Int? = null,
    val paceChangePercent: Int? = null,
    val firstAverageHeartRate: Int? = null,
    val secondAverageHeartRate: Int? = null,
    val heartRateChangePercent: Int? = null,
    val firstDistanceKm: Double? = null,
    val secondDistanceKm: Double? = null,
    val firstDurationSec: Int? = null,
    val secondDurationSec: Int? = null,
)

data class ActivityInsightDto(
    val ruleId: String,
    val evidenceIds: List<String> = emptyList(),
    val confidence: String? = null,
    val tone: String? = null,
    val message: String,
)

data class ActivityAlternateDto(
    val sourceKind: String,
    val importedAt: String? = null,
    val sampleCount: Int,
    val durationSec: Int,
    /** Null when the alternate file had no distance (ADR 0101); never zero for absence. */
    val distanceM: Double? = null,
    val modality: String,
    val modalitySource: String? = null,
) {
    init {
        require(distanceM == null || (distanceM.isFinite() && distanceM >= 0.0)) {
            "Alternate distance must be null or finite and non-negative"
        }
    }
}

/**
 * Adherence grade of one activity for `get_activity` (ADR 0110,
 * `R-FEEDBACK-02`): deterministic stars of adherence to the day's plan, or
 * the honest reason there is none. Exactly one of [stars] and
 * [notGradedReason] is set. It is never recorded user satisfaction: the
 * user's own RPE/note never enter this DTO (ADR 0107 §2.4).
 */
data class WorkoutGradeDto(
    val stars: Int?,
    val notGradedReason: String?,
    val confidence: String,
    val reasons: List<String>,
    val ruleId: String,
) {
    init {
        require((stars == null) != (notGradedReason == null)) {
            "Exactly one of stars and not-graded reason must be set"
        }
        require(stars == null || stars in 1..5) { "Workout grade stars must be between 1 and 5" }
        require(notGradedReason == null || notGradedReason.isNotBlank()) {
            "Not-graded reason must not be blank"
        }
        require(confidence.isNotBlank()) { "Workout grade confidence must not be blank" }
        require(ruleId.isNotBlank()) { "Workout grade rule id must not be blank" }
    }
}

/**
 * Detail of one activity for `get_activity`: laps, kilometre splits, halves
 * comparison and insights from the existing pure calculators, with no
 * coordinates anywhere. [missingFacts] names only activity facts the source
 * did not have; absence is never filled with zero.
 */
data class ActivityDetailDto(
    val summary: ActivitySummaryDto,
    val subSport: String? = null,
    val averagePowerW: Int? = null,
    val maxPowerW: Int? = null,
    val maxCadenceSpm: Int? = null,
    val averageStepLengthM: Double? = null,
    val elevationGainM: Double? = null,
    val elevationLossM: Double? = null,
    val calories: Int? = null,
    val laps: List<ActivityLapDto> = emptyList(),
    val splits: List<ActivitySplitDto> = emptyList(),
    val halves: ActivityHalvesDto? = null,
    val insights: List<ActivityInsightDto> = emptyList(),
    val alternates: List<ActivityAlternateDto> = emptyList(),
    val hasSamples: Boolean = false,
    val sampleCount: Int? = null,
    val sampleWarning: String? = null,
    val previousActivity: ActivitySummaryDto? = null,
    val missingFacts: List<String> = emptyList(),
    /** Adherence grade of the day's plan (ADR 0110); null when it could not be read. */
    val workoutGrade: WorkoutGradeDto? = null,
)

/**
 * One aggregated bucket of `get_activity_series`. Metrics absent from the
 * samples of the bucket stay `null`, never zero.
 */
data class ActivitySeriesBucketDto(
    val index: Int,
    val startOffsetSec: Int? = null,
    val distanceKm: Double? = null,
    val distanceM: Double? = null,
    val durationSec: Int? = null,
    val paceSecPerKm: Int? = null,
    val averageHeartRate: Int? = null,
    val averageCadenceSpm: Int? = null,
    val elevationGainM: Double? = null,
    val sampleCount: Int? = null,
    val isPartial: Boolean = false,
)

/**
 * One existing conversation turn for `get_chat_history` (CL-02b; Coach Livre
 * `CHAT`/`CHAT_SUMMARY` turns since Room v34/CL-04b). Only turns already
 * persisted are read; `traceJson` stays in DB/export only (D-11) and is
 * never invented or exposed here. `expiresAt`/`inputsHash` never appear.
 */
data class ChatTurnDto(
    val id: String,
    val role: String,
    val body: String,
    val createdAt: String,
    val timezone: String,
    val title: String? = null,
    val bullets: List<String> = emptyList(),
    val origin: String? = null,
    val weekStart: String? = null,
    val transport: String? = null,
    val model: String? = null,
)

/** Typed read of `HealthSyncStore`; `null` snapshot means "not wired". */
data class HealthSyncSnapshot(
    val lastSyncedDate: String? = null,
    val lastSyncedAt: String? = null,
    val lastAttemptAt: String? = null,
)

/** Typed read of `FileCoachModelStore`; never a path, sha256 or bytes. */
data class CoachModelSnapshot(
    val installed: Boolean? = null,
    val selectedModelId: String? = null,
    val state: String? = null,
)

/** Typed read of `CoachLocalSettings`; never a license key or token. */
data class CoachLocalSnapshot(val enabled: Boolean? = null, val licenseAccepted: Boolean? = null)

/**
 * App-store snapshot injected into `get_app_state` (CL-02b). The stores that
 * live in the app module (`TreadmillHeatOverrideStore`, `LowImpactWalkStore`,
 * `FileCoachModelStore`, `CoachLocalSettings`) are read through this input so
 * `core:data` never depends on `Context`; `null` means "not wired" and stays
 * `null` in the DTO, never `false`.
 */
data class AppStateInput(
    val healthSync: HealthSyncSnapshot? = null,
    val treadmillOverrideDate: String? = null,
    val lowImpactWalkDate: String? = null,
    val coachModel: CoachModelSnapshot? = null,
    val coachLocal: CoachLocalSnapshot? = null,
)

/**
 * Summarized app state for `get_app_state` (ADR 0097 §2.3/D-14). Import jobs
 * appear only as counts by status; the other app stores (tour, story, tips,
 * `DataEpochStore` and internal cursors) are declared excluded in
 * [excludedStores] and are never read.
 */
data class AppStateDto(
    val date: String,
    val timezone: String,
    val startToRunStage: String? = null,
    val startToRunWeek: Int? = null,
    val startToRunGraduated: Boolean? = null,
    val healthLastSyncedDate: String? = null,
    val healthLastSyncedAt: String? = null,
    val healthLastAttemptAt: String? = null,
    val treadmillOverrideToday: Boolean? = null,
    val lowImpactWalkAcceptedToday: Boolean? = null,
    val coachLocalEnabled: Boolean? = null,
    val coachLicenseAccepted: Boolean? = null,
    val coachModelInstalled: Boolean? = null,
    val coachModelId: String? = null,
    val coachModelState: String? = null,
    val lastImportAt: String? = null,
    val lastImportSourceKind: String? = null,
    val activityCount: Int = 0,
    val importJobsByStatus: Map<String, Int> = emptyMap(),
    val excludedStores: List<String> = EXCLUDED_STORES,
) {
    companion object {
        val EXCLUDED_STORES: List<String> = listOf("DATA_EPOCH", "TOUR", "STORY", "TIPS")
    }
}

/**
 * Read-only surface of the Coach Livre tools (ADR 0097 §2.3, CL-02a+CL-02b).
 *
 * Implementations must never expose a write DAO, free SQL or a Room entity;
 * every method only returns the pure DTOs above.
 */
interface CoachDataGateway {
    suspend fun getProfile(query: ProfileQuery = ProfileQuery()): GatewayResult<ProfileDto?>

    suspend fun getHealth(query: HealthQuery): GatewayResult<List<DailyHealthDto>>

    suspend fun getTrainingState(query: TrainingStateQuery = TrainingStateQuery()): GatewayResult<TrainingStateDto?>

    suspend fun getPlan(query: PlanQuery): GatewayResult<PlanResultDto>

    suspend fun getTrainingHistory(query: TrainingHistoryQuery): GatewayResult<TrainingHistoryDto>

    suspend fun getRaces(query: RacesQuery): GatewayResult<List<RaceDto>>

    suspend fun getProgress(query: ProgressQuery = ProgressQuery()): GatewayResult<ProgressDto>

    suspend fun getWeather(query: WeatherQuery): GatewayResult<List<WeatherDto>>

    suspend fun getKnowledge(query: KnowledgeQuery): GatewayResult<KnowledgeDto>

    suspend fun calculate(query: CalculateQuery): GatewayResult<CalculateDto>

    suspend fun searchActivities(query: SearchActivitiesQuery): GatewayResult<List<ActivitySummaryDto>>

    suspend fun getActivity(query: ActivityQuery): GatewayResult<ActivityDetailDto?>

    suspend fun getActivitySeries(query: ActivitySeriesQuery): GatewayResult<List<ActivitySeriesBucketDto>?>

    suspend fun getChatHistory(query: ChatHistoryQuery): GatewayResult<List<ChatTurnDto>>

    suspend fun getAppState(query: AppStateQuery = AppStateQuery()): GatewayResult<AppStateDto>
}
