package com.meucoach.core.data.coach.gateway

import com.meucoach.core.data.db.entity.PlannedSessionEntity
import com.meucoach.core.data.db.entity.plannedSessionId
import com.meucoach.core.data.prescription.PlanJson
import com.meucoach.core.data.repository.toList
import com.meucoach.core.domain.coach.ChatTurn
import com.meucoach.core.domain.coach.CoachRunHalves
import com.meucoach.core.domain.coach.CoachRunSplit
import com.meucoach.core.domain.coach.gateway.ActivityAlternateDto
import com.meucoach.core.domain.coach.gateway.ActivityHalvesDto
import com.meucoach.core.domain.coach.gateway.ActivityInsightDto
import com.meucoach.core.domain.coach.gateway.ActivityLapDto
import com.meucoach.core.domain.coach.gateway.ActivitySplitDto
import com.meucoach.core.domain.coach.gateway.ActivitySummaryDto
import com.meucoach.core.domain.coach.gateway.AdherenceDto
import com.meucoach.core.domain.coach.gateway.BlockDto
import com.meucoach.core.domain.coach.gateway.ChatTurnDto
import com.meucoach.core.domain.coach.gateway.CheckInDto
import com.meucoach.core.domain.coach.gateway.HrZoneDto
import com.meucoach.core.domain.coach.gateway.ObservationDto
import com.meucoach.core.domain.coach.gateway.PaceZoneDto
import com.meucoach.core.domain.coach.gateway.PlanRevisionDto
import com.meucoach.core.domain.coach.gateway.PlannedSessionDto
import com.meucoach.core.domain.coach.gateway.PrescriptionDto
import com.meucoach.core.domain.coach.gateway.QualityDto
import com.meucoach.core.domain.coach.gateway.RaceDto
import com.meucoach.core.domain.coach.gateway.ReadinessWeekDto
import com.meucoach.core.domain.coach.gateway.ReplacedSessionDto
import com.meucoach.core.domain.coach.gateway.SessionExecutionDto
import com.meucoach.core.domain.coach.gateway.SleepWeekDto
import com.meucoach.core.domain.coach.gateway.StructureDto
import com.meucoach.core.domain.coach.gateway.TargetsDto
import com.meucoach.core.domain.coach.gateway.TrainingStateDto
import com.meucoach.core.domain.coach.gateway.VolumeDto
import com.meucoach.core.domain.coach.gateway.WeeklyProgressDto
import com.meucoach.core.domain.insights.ActivityInsight
import com.meucoach.core.domain.prescription.DailyPrescription
import com.meucoach.core.domain.prescription.PlannedSession
import com.meucoach.core.domain.prescription.PrescriptionTargets
import com.meucoach.core.domain.prescription.WorkoutStructure
import com.meucoach.core.domain.race.RacePredictionResult
import com.meucoach.core.domain.race.RaceTargetProjector
import com.meucoach.core.domain.race.RaceTimePredictor
import com.meucoach.core.domain.review.WeeklyReview
import com.meucoach.core.domain.zones.HeartRateZoneCalculator
import com.meucoach.core.domain.zones.PaceZoneCalculator
import com.meucoach.core.model.ActivityLap
import com.meucoach.core.model.ActivitySource
import com.meucoach.core.model.ActivitySummary
import com.meucoach.core.model.AthleteProfile
import com.meucoach.core.model.DailyCheckIn
import com.meucoach.core.model.SessionExecution
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * DTO mapping for [RoomCoachDataGateway] (CL-02a). Pure entity/model -> DTO
 * translation: every denylisted column is dropped here, never copied across.
 */

internal fun trainingStateDto(
    profile: AthleteProfile,
    date: LocalDate,
    hasCheckIn: Boolean,
    readiness: com.meucoach.core.domain.readiness.ReadinessResult,
    load: com.meucoach.core.domain.load.LoadSnapshot,
): TrainingStateDto {
    val noComponents = readiness.components.isEmpty() &&
        com.meucoach.core.domain.readiness.ReadinessFlag.ILLNESS_OR_INJURY !in readiness.flags
    val ruleIds = buildList {
        if (!noComponents) add("R-READY-01")
        if (load.coverage.daysWithLoad > 0) add("R-LOAD-03")
    }
    val evidenceIds = buildList {
        if ("R-READY-01" in ruleIds) add("EV-SAW-2016")
        if ("R-LOAD-03" in ruleIds) add("EV-GABBETT-2016")
    }
    val hasLoad = load.coverage.daysWithLoad > 0
    return TrainingStateDto(
        date = date.toString(),
        timezone = profile.timezone,
        readinessScore = if (noComponents) null else readiness.score,
        readinessLevel = if (noComponents) null else readiness.level.name,
        readinessConfidence = readiness.confidence.name,
        readinessComponents = readiness.components.mapKeys { (component, _) -> component.name },
        readinessMissing = readiness.missing.map { it.name },
        readinessFlags = readiness.flags.map { it.name },
        hasCheckIn = hasCheckIn,
        loadMetric = if (hasLoad) load.daily.lastOrNull { it.metric != null }?.metric?.name else null,
        loadCtl = if (hasLoad) load.ctl else null,
        loadAtl = if (hasLoad) load.atl else null,
        loadTsb = if (hasLoad) load.tsb else null,
        acwr = if (hasLoad) load.acwr else null,
        acwrReliable = load.acwrReliable,
        monotony = if (hasLoad) load.monotony else null,
        strain = if (hasLoad) load.strain else null,
        loadDataState = load.dataState.name,
        loadCoverageDaysWithLoad = load.coverage.daysWithLoad,
        loadCoverageDaysWithoutData = load.coverage.daysWithoutData,
        loadCoverageSourceFresh = load.coverage.sourceFresh,
        hrZones = profile.lactateThresholdHeartRate?.let { lthr ->
            runCatching { HeartRateZoneCalculator.ranges(lthr) }.getOrNull()
                ?.map { HrZoneDto(zone = it.zone.name, minBpm = it.minBpm, maxBpm = it.maxBpm) }
        },
        paceZones = profile.thresholdPace?.let { threshold ->
            runCatching { PaceZoneCalculator.ranges(threshold) }.getOrNull()
                ?.map {
                    PaceZoneDto(zone = it.zone.name, minSecPerKm = it.minSecPerKm, maxSecPerKm = it.maxSecPerKm)
                }
        },
        ruleIds = ruleIds,
        evidenceIds = evidenceIds,
        confidence = readiness.confidence.name,
    )
}

// --- DTO mapping ---

internal fun DailyCheckIn.toDto() = CheckInDto(
    sleepQuality = sleepQuality,
    fatigue = fatigue,
    soreness = soreness,
    stress = stress,
    hooperSum = hooperSum,
    illnessOrInjury = illnessOrInjury,
    heatLevel = heatLevel.name,
    painLevel0to10 = painLevel0to10,
    gaitAltered = gaitAltered,
    painWorseNextDay = painWorseNextDay,
)

internal fun PlannedSession.toDto(weekStart: LocalDate, liveActivityIds: Set<String>) = PlannedSessionDto(
    id = plannedSessionId(weekStart, date),
    date = date.toString(),
    type = type.name,
    title = title,
    durationMin = durationMin,
    rationale = rationale,
    targets = targets.toDto(),
    status = status.name,
    completionEvidence = completionEvidence?.name,
    qualityKind = qualityKind?.name,
    structure = structure?.toDto(),
    ruleIds = ruleIds,
    evidenceIds = evidenceIds,
    executionId = executionId,
    activityId = activityId?.takeIf { it in liveActivityIds },
)

internal fun DailyPrescription.toDto() = PrescriptionDto(
    date = date.toString(),
    prescribedType = prescribedType.name,
    title = title,
    prescribedDurationMin = prescribedDurationMin,
    plannedSessionId = plannedSessionId,
    plannedType = plannedType?.name,
    adjustment = adjustment.name,
    rationale = rationale,
    targets = targets.toDto(),
    confidence = confidence.name,
    engineVersion = engineVersion,
    qualityBlockReason = qualityBlockReason?.name,
    decisionDetail = decisionDetail,
    unlockHint = unlockHint,
    heatSource = appliedHeat?.source?.name,
    ruleIds = ruleIds,
    evidenceIds = evidenceIds,
)

internal fun PrescriptionTargets.toDto() = TargetsDto(
    paceFastSecPerKm = pace?.fast?.secondsPerKm,
    paceSlowSecPerKm = pace?.slow?.secondsPerKm,
    heartRateMinBpm = heartRate?.minBpm,
    heartRateMaxBpm = heartRate?.maxBpm,
    zone = zone,
    distanceKm = distanceKm,
    rpe = rpe,
    primary = primary.name,
)

internal fun WorkoutStructure.toDto() = StructureDto(
    warmupMin = warmupMin,
    cooldownMin = cooldownMin,
    totalMin = totalMin,
    startToRunWeek = startToRunWeek,
    lowImpact = lowImpact,
    blocks = blocks.map { block ->
        BlockDto(
            kind = block.kind.name,
            repetitions = block.repetitions,
            workSec = block.workSec,
            recoverySec = block.recoverySec,
            recoveryKind = block.recoveryKind?.name,
            target = block.target,
        )
    },
)

internal fun SessionExecution.toDto(date: LocalDate?, liveActivityIds: Set<String>) = SessionExecutionDto(
    id = id,
    plannedSessionId = plannedSessionId,
    activityId = activityId?.takeIf { it in liveActivityIds },
    date = date?.toString(),
    durationSec = durationSec,
    distanceM = distanceM,
    rpe = rpe,
    source = source.name,
    modality = modality.name,
    lowImpact = lowImpact,
)

internal fun com.meucoach.core.data.db.entity.WeeklyPlanRevisionEntity.toDto(zone: ZoneId): PlanRevisionDto {
    val replaced = PlanJson.sessionsFromJson(replacedSessionsJson, weekStart)
    return PlanRevisionDto(
        id = id,
        weekStart = weekStart,
        fromVersion = fromVersion,
        toVersion = toVersion,
        trigger = trigger,
        reason = reason,
        createdAtDate = Instant.ofEpochMilli(createdAt).atZone(zone).toLocalDate().toString(),
        confidence = confidence.name,
        ruleIds = ruleIdsJson.toList(),
        evidenceIds = evidenceIdsJson.toList(),
        replacedSessions = replaced.map { session: PlannedSessionEntity ->
            ReplacedSessionDto(
                date = session.date,
                type = session.type.name,
                title = session.title,
                durationMin = session.durationMin,
                status = session.status.name,
            )
        },
    )
}

internal fun com.meucoach.core.model.RaceEvent.toDto(
    profile: AthleteProfile?,
    today: LocalDate,
    zone: ZoneId,
    liveActivityIds: Set<String>,
): RaceDto {
    val projection = RaceTargetProjector.project(distance, targetTimeSec)
    val prediction = profile?.let { RaceTimePredictor.predict(it, distance, today) }
    val available = prediction as? RacePredictionResult.Available
    val unavailable = prediction as? RacePredictionResult.Unavailable
    return RaceDto(
        id = id,
        date = targetDate.toString(),
        distanceMeters = distance.meters,
        status = status.name,
        distanceLabel = distance.displayLabel,
        distanceClass = distance.ruleClass.name,
        targetTimeSec = targetTimeSec,
        targetPaceSecPerKm = projection?.targetPaceSecPerKm,
        predictedTimeSec = available?.prediction?.predictedSec,
        predictionRangeMinSec = available?.prediction?.rangeSec?.first,
        predictionRangeMaxSec = available?.prediction?.rangeSec?.last,
        predictionConfidence = available?.prediction?.confidence?.name,
        predictionUnavailableReason = unavailable?.reason?.name
            ?: if (profile == null) "NO_PROFILE" else null,
        completionSource = completionSource?.name,
        activityId = activityId?.takeIf { it in liveActivityIds },
        resolvedDate = resolvedAt?.atZone(zone)?.toLocalDate()?.toString(),
    )
}

internal fun WeeklyReview.toDto() = WeeklyProgressDto(
    weekStart = weekStart.toString(),
    weekEnd = weekEnd.toString(),
    status = status.name,
    adherence = adherence?.let {
        AdherenceDto(
            planned = it.planned,
            done = it.done,
            verified = it.verified,
            manual = it.manual,
            legacy = it.legacy,
            skipped = it.skipped,
            completionRatio = it.completionRatio,
            verifiedRatio = it.verifiedRatio,
        )
    },
    volume = volume?.let {
        VolumeDto(
            plannedMin = it.plannedMin,
            executedMin = it.executedMin,
            percentOfPlan = it.percentOfPlan,
            extraMin = it.extraMin,
            lowImpactMin = it.lowImpactMin,
        )
    },
    quality = quality?.let {
        QualityDto(
            planned = it.planned,
            kept = it.kept,
            downgraded = it.downgraded,
            firstDowngradeDetail = it.firstDowngradeDetail,
        )
    },
    readiness = readiness?.let {
        ReadinessWeekDto(
            measuredDays = it.measuredDays,
            averageScore = it.averageScore,
            redDays = it.redDays,
        )
    },
    sleep = sleep?.let {
        SleepWeekDto(
            measuredNights = it.measuredNights,
            averageMinutes = it.averageMinutes,
            shortNights = it.shortNights,
        )
    },
    observations = observations.map {
        ObservationDto(
            kind = it.kind.name,
            ruleId = it.ruleId,
            confidence = it.confidence.name,
            evidenceIds = it.evidenceIds,
        )
    },
    ruleIds = ruleIds,
    evidenceIds = evidenceIds,
    confidence = confidence.name,
)

/** Generic source kind only: file formats collapse to `FILE`; serials/paths never surface. */
internal fun ActivitySource.toGatewayKind(): String = when (this) {
    ActivitySource.FIT, ActivitySource.TCX, ActivitySource.GPX -> "FILE"
    ActivitySource.HEALTH_CONNECT -> "HEALTH_CONNECT"
    ActivitySource.MANUAL -> "MANUAL"
}

internal fun ActivitySummary.toGatewayDto(zone: ZoneId): ActivitySummaryDto = ActivitySummaryDto(
    id = id,
    date = startTime.atZone(zone).toLocalDate().toString(),
    timezone = zone.id,
    sport = sport.name,
    modality = modality.name,
    sourceKind = source.toGatewayKind(),
    durationSec = durationSec,
    distanceM = distance.meters.takeIf { hasDistance },
    averagePaceSecPerKm = averagePace?.secondsPerKm,
    averageHeartRate = averageHeartRate,
    maxHeartRate = maxHeartRate,
    averageCadenceSpm = averageCadenceSpm,
    modalitySource = modalitySource?.name,
)

internal fun ActivityLap.toGatewayDto() = ActivityLapDto(
    index = index,
    durationSec = durationSec,
    distanceM = distanceM,
    averageHeartRate = averageHeartRate,
    maxHeartRate = maxHeartRate,
    averagePaceSecPerKm = averagePace?.secondsPerKm,
    averageCadenceSpm = averageCadenceSpm,
    averagePowerW = averagePowerW,
    elevationGainM = elevationGainM,
)

internal fun CoachRunSplit.toGatewayDto() = ActivitySplitDto(
    index = index,
    distanceKm = distanceKm,
    durationSec = durationSec,
    paceSecPerKm = pace?.secondsPerKm,
    averageHeartRate = averageHeartRate,
    maxHeartRate = maxHeartRate,
    elevationGainM = elevationGainM,
    isPartial = isPartial,
    source = source.name,
)

internal fun CoachRunHalves.toGatewayDto() = ActivityHalvesDto(
    firstPaceSecPerKm = firstPace.secondsPerKm,
    secondPaceSecPerKm = secondPace.secondsPerKm,
    paceChangePercent = paceChangePercent,
    firstAverageHeartRate = firstAverageHeartRate,
    secondAverageHeartRate = secondAverageHeartRate,
    heartRateChangePercent = heartRateChangePercent,
    firstDistanceKm = firstDistanceKm,
    secondDistanceKm = secondDistanceKm,
    firstDurationSec = firstDurationSec,
    secondDurationSec = secondDurationSec,
)

internal fun ActivityInsight.toGatewayDto() = ActivityInsightDto(
    ruleId = ruleId,
    evidenceIds = evidenceIds,
    confidence = confidence.name,
    tone = tone.name,
    message = message,
)

internal fun com.meucoach.core.data.db.entity.ActivityAlternateEntity.toGatewayDto(zone: ZoneId) = ActivityAlternateDto(
    sourceKind = source.toGatewayKind(),
    importedAt = java.time.Instant.ofEpochMilli(importedAt).atZone(zone).toLocalDate().toString(),
    sampleCount = sampleCount,
    durationSec = durationSec,
    distanceM = distanceM.takeIf { hasDistance },
    modality = modality.name,
    modalitySource = modalitySource?.name,
)

internal fun ChatTurn.toGatewayDto(zone: ZoneId): ChatTurnDto = when (this) {
    is ChatTurn.You -> ChatTurnDto(
        id = id,
        role = "YOU",
        body = body,
        createdAt = createdAt.atZone(zone).toOffsetDateTime().toString(),
        timezone = zone.id,
    )

    is ChatTurn.Coach -> ChatTurnDto(
        id = id,
        role = "COACH",
        body = body,
        createdAt = createdAt.atZone(zone).toOffsetDateTime().toString(),
        timezone = zone.id,
        title = title,
        bullets = bullets,
        origin = origin.name,
        weekStart = weekStart?.toString(),
        transport = provenance?.transport,
        model = provenance?.model,
    )
}
