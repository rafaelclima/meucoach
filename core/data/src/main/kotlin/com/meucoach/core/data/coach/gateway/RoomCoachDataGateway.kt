package com.meucoach.core.data.coach.gateway

import com.meucoach.core.data.db.MeuCoachDatabase
import com.meucoach.core.data.db.entity.PlannedSessionEntity
import com.meucoach.core.data.db.entity.plannedSessionId
import com.meucoach.core.data.prescription.PlanJson
import com.meucoach.core.data.repository.ActivityRepository
import com.meucoach.core.data.repository.CheckInRepository
import com.meucoach.core.data.repository.DailyMetricsRepository
import com.meucoach.core.data.repository.DailyPrescriptionRepository
import com.meucoach.core.data.repository.ProfileRepository
import com.meucoach.core.data.repository.RaceEventRepository
import com.meucoach.core.data.repository.SessionExecutionRepository
import com.meucoach.core.data.repository.TrainingPlanRepository
import com.meucoach.core.data.repository.toList
import com.meucoach.core.data.weather.toModel
import com.meucoach.core.domain.coach.CoachProgress
import com.meucoach.core.domain.coach.gateway.ActivityDetailDto
import com.meucoach.core.domain.coach.gateway.ActivityQuery
import com.meucoach.core.domain.coach.gateway.ActivitySeriesBucketDto
import com.meucoach.core.domain.coach.gateway.ActivitySeriesQuery
import com.meucoach.core.domain.coach.gateway.ActivitySummaryDto
import com.meucoach.core.domain.coach.gateway.AdherenceDto
import com.meucoach.core.domain.coach.gateway.AppStateDto
import com.meucoach.core.domain.coach.gateway.AppStateInput
import com.meucoach.core.domain.coach.gateway.AppStateQuery
import com.meucoach.core.domain.coach.gateway.BlockDto
import com.meucoach.core.domain.coach.gateway.CalculateDto
import com.meucoach.core.domain.coach.gateway.CalculateQuery
import com.meucoach.core.domain.coach.gateway.ChatHistoryQuery
import com.meucoach.core.domain.coach.gateway.ChatTurnDto
import com.meucoach.core.domain.coach.gateway.CheckInDto
import com.meucoach.core.domain.coach.gateway.CoachCalculator
import com.meucoach.core.domain.coach.gateway.CoachDataGateway
import com.meucoach.core.domain.coach.gateway.CoachKnowledge
import com.meucoach.core.domain.coach.gateway.DailyHealthDto
import com.meucoach.core.domain.coach.gateway.GatewayDates
import com.meucoach.core.domain.coach.gateway.GatewayMeta
import com.meucoach.core.domain.coach.gateway.GatewayPagination
import com.meucoach.core.domain.coach.gateway.GatewayResult
import com.meucoach.core.domain.coach.gateway.HealthQuery
import com.meucoach.core.domain.coach.gateway.HrZoneDto
import com.meucoach.core.domain.coach.gateway.KnowledgeDto
import com.meucoach.core.domain.coach.gateway.KnowledgeQuery
import com.meucoach.core.domain.coach.gateway.ObservationDto
import com.meucoach.core.domain.coach.gateway.PaceZoneDto
import com.meucoach.core.domain.coach.gateway.PlanQuery
import com.meucoach.core.domain.coach.gateway.PlanResultDto
import com.meucoach.core.domain.coach.gateway.PlanRevisionDto
import com.meucoach.core.domain.coach.gateway.PlannedSessionDto
import com.meucoach.core.domain.coach.gateway.PrescriptionDto
import com.meucoach.core.domain.coach.gateway.ProfileDto
import com.meucoach.core.domain.coach.gateway.ProfileQuery
import com.meucoach.core.domain.coach.gateway.ProgressDto
import com.meucoach.core.domain.coach.gateway.ProgressQuery
import com.meucoach.core.domain.coach.gateway.ProgressSummaryDto
import com.meucoach.core.domain.coach.gateway.QualityDto
import com.meucoach.core.domain.coach.gateway.RaceDto
import com.meucoach.core.domain.coach.gateway.RacesQuery
import com.meucoach.core.domain.coach.gateway.ReadinessWeekDto
import com.meucoach.core.domain.coach.gateway.ReplacedSessionDto
import com.meucoach.core.domain.coach.gateway.SearchActivitiesQuery
import com.meucoach.core.domain.coach.gateway.SessionExecutionDto
import com.meucoach.core.domain.coach.gateway.SleepWeekDto
import com.meucoach.core.domain.coach.gateway.StructureDto
import com.meucoach.core.domain.coach.gateway.TargetsDto
import com.meucoach.core.domain.coach.gateway.TrainingHistoryDto
import com.meucoach.core.domain.coach.gateway.TrainingHistoryQuery
import com.meucoach.core.domain.coach.gateway.TrainingStateDto
import com.meucoach.core.domain.coach.gateway.TrainingStateQuery
import com.meucoach.core.domain.coach.gateway.VolumeDto
import com.meucoach.core.domain.coach.gateway.WeatherDto
import com.meucoach.core.domain.coach.gateway.WeatherQuery
import com.meucoach.core.domain.coach.gateway.WeeklyPlanDto
import com.meucoach.core.domain.coach.gateway.WeeklyProgressDto
import com.meucoach.core.domain.load.ActivitySourceStatus
import com.meucoach.core.domain.load.LoadActivity
import com.meucoach.core.domain.load.LoadExecution
import com.meucoach.core.domain.load.LoadSnapshot
import com.meucoach.core.domain.load.TrainingLoadEngine
import com.meucoach.core.domain.prescription.DailyPrescription
import com.meucoach.core.domain.prescription.PlanCompletionCalculator
import com.meucoach.core.domain.prescription.PlanSessionEligibility
import com.meucoach.core.domain.prescription.PlannedSession
import com.meucoach.core.domain.prescription.PrescriptionTargets
import com.meucoach.core.domain.prescription.StartToRunState
import com.meucoach.core.domain.prescription.WorkoutStructure
import com.meucoach.core.domain.prescription.WorkoutType
import com.meucoach.core.domain.race.RacePredictionResult
import com.meucoach.core.domain.race.RaceTargetProjector
import com.meucoach.core.domain.race.RaceTimePredictor
import com.meucoach.core.domain.readiness.DailyMetricsReadinessBuilder
import com.meucoach.core.domain.readiness.ReadinessCalculator
import com.meucoach.core.domain.readiness.ReadinessFlag
import com.meucoach.core.domain.readiness.ReadinessHistoryCalculator
import com.meucoach.core.domain.readiness.toSubjectiveCheckIn
import com.meucoach.core.domain.review.QualityWeekSummary
import com.meucoach.core.domain.review.WeeklyReview
import com.meucoach.core.domain.review.WeeklyReviewCalculator
import com.meucoach.core.domain.trends.IntensityDistributionCalculator
import com.meucoach.core.domain.trends.IntensitySession
import com.meucoach.core.domain.zones.HeartRateZoneCalculator
import com.meucoach.core.domain.zones.PaceZoneCalculator
import com.meucoach.core.model.ActivitySummary
import com.meucoach.core.model.AthleteProfile
import com.meucoach.core.model.DailyCheckIn
import com.meucoach.core.model.ExecutionSource
import com.meucoach.core.model.SessionExecution
import com.meucoach.core.model.Sport
import com.meucoach.core.model.weatherLocationKey
import java.time.Clock
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters
import kotlin.math.roundToInt

/**
 * Room-backed [CoachDataGateway] for the CL-02a core tools (ADR 0097 §2.3).
 *
 * Read-only by construction: it holds repositories only to call their read
 * methods and never exposes a DAO, an entity or a free-SQL surface. Denylisted
 * columns (GPS, serial/path/hash, photo path, trash links, raw revision
 * snapshots) are mapped away here and locked by the completeness test.
 * Readiness, load, zones, race prediction and weekly review reuse the pure
 * domain calculators; no new physiological rule lives in this file.
 */
class RoomCoachDataGateway(
    database: MeuCoachDatabase,
    private val clock: Clock = Clock.systemUTC(),
    private val startToRunProvider: (suspend () -> StartToRunState?)? = null,
    appStateProvider: (suspend () -> AppStateInput?)? = null,
) : CoachDataGateway {
    private val activityGatewayData = CoachActivityGatewayData(
        database = database,
        clock = clock,
        startToRunProvider = startToRunProvider,
        appStateProvider = appStateProvider,
    )
    private val profiles = ProfileRepository(database, clock)
    private val checkIns = CheckInRepository(database, clock)
    private val metrics = DailyMetricsRepository(database, clock)
    private val activities = ActivityRepository(database, clock = clock)
    private val plans = TrainingPlanRepository(database, clock)
    private val prescriptions = DailyPrescriptionRepository(database, clock)
    private val executions = SessionExecutionRepository(database, clock)
    private val races = RaceEventRepository(database, clock)
    private val revisionsDao = database.weeklyPlanRevisionDao()
    private val weatherDao = database.weatherSnapshotDao()

    override suspend fun getProfile(query: ProfileQuery): GatewayResult<ProfileDto?> {
        val profile = profiles.getProfile()
            ?: return GatewayResult(null, GatewayMeta(count = 0, available = false))
        val start = startToRunProvider?.let { runCatching { it() }.getOrNull() }
        val dto = ProfileDto(
            birthDate = profile.birthDate.toString(),
            sex = profile.sex.name,
            experience = profile.experience.name,
            timezone = profile.timezone,
            name = profile.name,
            goalType = profile.goal?.type?.name,
            goalTargetDate = profile.goal?.targetDate?.toString(),
            goalTargetDistanceM = profile.goal?.targetDistanceM,
            goalTargetTimeSec = profile.goal?.targetTimeSec,
            city = profile.city,
            units = profile.units.name,
            weeklyAvailability = profile.weeklyAvailability.minutesByDay
                .mapKeys { (day, _) -> day.name },
            dayPreferencesLongRunDay = profile.dayPreferences.longRunDay?.name,
            dayPreferencesQualityDays = profile.dayPreferences.qualityDays
                .sortedBy { it.value }.map { it.name },
            preferredTrainingTimeMinutes = profile.preferredTrainingTimeMinutes,
            restingHeartRate = profile.restingHeartRate,
            maxHeartRateObserved = profile.maxHeartRateObserved,
            lactateThresholdHeartRate = profile.lactateThresholdHeartRate,
            thresholdPaceSecPerKm = profile.thresholdPace?.secondsPerKm,
            vdot = profile.vdot,
            vdotSource = profile.vdotSource?.name,
            vdotCalibratedAt = profile.vdotCalibratedAt?.toString(),
            vdotReferenceDistanceM = profile.vdotReferenceDistanceM,
            vdotReferenceDurationSec = profile.vdotReferenceDurationSec,
            heightCm = profile.heightCm,
            weightKg = profile.weightKg,
            treadmillAccess = profile.treadmillAccess,
            recentRunningProblem = profile.recentRunningProblem,
            hasAvatar = !profile.avatarPath.isNullOrBlank(),
            startToRunStage = start?.stage?.name,
            startToRunWeek = start?.takeIf { it.isActive }?.week,
        )
        return GatewayResult(dto, GatewayMeta(count = 1))
    }

    override suspend fun getHealth(query: HealthQuery): GatewayResult<List<DailyHealthDto>> {
        val (from, to) = GatewayDates.parseRange(query.from, query.to)
        val metricsByDate = metrics.getAll()
            .filter { inRange(it.date, from, to) }
            .associateBy { it.date }
        val checkInsByDate = checkIns.getAll()
            .filter { inRange(it.date, from, to) }
            .associateBy { it.date }
        // Newest first: a default page must carry today's check-in instead of
        // the oldest rows in the database (observed on device: get_health
        // without dates hid recent check-ins behind old metric rows).
        val dates = (metricsByDate.keys + checkInsByDate.keys).sortedDescending()
        val all = dates.map { date ->
            val row = metricsByDate[date]
            DailyHealthDto(
                date = date.toString(),
                sleepDurationMin = row?.sleepDurationMin,
                restingHeartRate = row?.restingHeartRate,
                hrvRmssdMs = row?.hrvRmssdMs,
                spo2Avg = row?.spo2Avg,
                metricsSource = row?.source?.name,
                checkIn = checkInsByDate[date]?.toDto(),
            )
        }
        val page = GatewayPagination.page(all, query.limit, query.cursor)
        return GatewayResult(page.items, page.meta)
    }

    override suspend fun getTrainingState(query: TrainingStateQuery): GatewayResult<TrainingStateDto?> {
        val profile = profiles.getProfile()
            ?: return GatewayResult(null, GatewayMeta(count = 0, available = false))
        val zone = zoneOf(profile)
        val date = query.date?.let { GatewayDates.parseLocalDate(it, "date") } ?: todayIn(profile)
        val checkIn = checkIns.get(date)
        val allMetrics = metrics.getAll()
        val readiness = readinessOf(checkIn, allMetrics, date)
        val load = loadOf(profile, date, activities.listActivitySummaries(), executions.listAll(), zone)
        val dto = trainingStateDto(profile, date, checkIn != null, readiness, load)
        return GatewayResult(dto, GatewayMeta(count = 1))
    }

    override suspend fun getPlan(query: PlanQuery): GatewayResult<PlanResultDto> {
        val profile = profiles.getProfile()
        val weekStart = GatewayDates.parseLocalDate(query.weekStart, "weekStart")
        val record = plans.getWeekRecord(weekStart)
        val liveActivityIds = record?.plan?.sessions
            ?.mapNotNull { it.activityId }
            ?.takeIf { it.isNotEmpty() }
            ?.let { activities.listActivitySummaries().map { summary -> summary.id }.toSet() }
            .orEmpty()
        val planDto = record?.let { stored ->
            WeeklyPlanDto(
                weekStart = stored.plan.weekStart.toString(),
                createdOn = stored.plan.createdOn.toString(),
                version = stored.version,
                generatorVersion = stored.generatorVersion,
                weeklyMinutes = stored.plan.weeklyMinutes,
                longRunMinutes = stored.plan.longRunMinutes,
                qualityCount = stored.plan.qualityCount,
                rationale = stored.plan.rationale,
                confidence = stored.plan.confidence.name,
                ruleIds = stored.plan.ruleIds,
                evidenceIds = stored.plan.evidenceIds,
                sessions = stored.plan.sessions.map { session ->
                    session.toDto(weekStart, liveActivityIds)
                },
            )
        }
        val prescriptionDate = query.date?.let { GatewayDates.parseLocalDate(it, "date") }
            ?: profile?.let { todayIn(it) }
            ?: LocalDate.now(clock)
        val prescriptionDto = prescriptions.getLatest(prescriptionDate)?.toDto()
        val available = planDto != null || prescriptionDto != null
        return GatewayResult(
            PlanResultDto(plan = planDto, prescription = prescriptionDto),
            GatewayMeta(count = planDto?.sessions?.size ?: 0, available = available),
        )
    }

    override suspend fun getTrainingHistory(query: TrainingHistoryQuery): GatewayResult<TrainingHistoryDto> {
        val profile = profiles.getProfile()
        val zone = profile?.let { zoneOf(it) } ?: clock.zone
        val (from, to) = GatewayDates.parseRange(query.from, query.to)
        val liveActivityIds = activities.listActivitySummaries().map { it.id }.toSet()
        val allExecutions = executions.listAll()
            .map { execution -> execution to executionDate(execution, zone) }
            .filter { (_, date) -> date == null || inRange(date, from, to) }
            .sortedWith(
                compareByDescending<Pair<SessionExecution, LocalDate?>> { it.second }
                    .thenByDescending { it.first.createdAt },
            )
        val offset = GatewayPagination.offsetOf(query.cursor)
        val pagedExecutions = allExecutions.drop(offset).take(query.limit)
        val allRevisions = revisionsDao.getAll()
            .map { revision ->
                revision to Instant.ofEpochMilli(revision.createdAt).atZone(zone).toLocalDate()
            }
            .filter { (_, date) -> inRange(date, from, to) }
            .sortedByDescending { it.first.createdAt }
        val pagedRevisions = allRevisions.drop(offset).take(query.limit)
        val truncated = offset + pagedExecutions.size < allExecutions.size ||
            offset + pagedRevisions.size < allRevisions.size
        val dto = TrainingHistoryDto(
            executions = pagedExecutions.map { (execution, date) ->
                execution.toDto(date, liveActivityIds)
            },
            revisions = pagedRevisions.map { (revision, _) -> revision.toDto(zone) },
        )
        return GatewayResult(
            dto,
            GatewayMeta(
                count = pagedExecutions.size,
                truncated = truncated,
                nextCursor = if (truncated) (offset + query.limit).toString() else null,
            ),
        )
    }

    override suspend fun getRaces(query: RacesQuery): GatewayResult<List<RaceDto>> {
        val profile = profiles.getProfile()
        val zone = profile?.let { zoneOf(it) } ?: clock.zone
        val today = profile?.let { todayIn(it) } ?: LocalDate.now(clock)
        val liveActivityIds = activities.listActivitySummaries().map { it.id }.toSet()
        val all = races.listAll()
            .filter { query.status == null || it.status == query.status }
            .map { race -> race.toDto(profile, today, zone, liveActivityIds) }
        val page = GatewayPagination.page(all, query.limit, query.cursor)
        return GatewayResult(page.items, page.meta)
    }

    override suspend fun getProgress(query: ProgressQuery): GatewayResult<ProgressDto> {
        val profile = profiles.getProfile()
            ?: return GatewayResult(
                ProgressDto(),
                GatewayMeta(count = 0, available = false),
            )
        val zone = zoneOf(profile)
        val today = todayIn(profile)
        val starts = closedStarts(today, query.weeks)
        val excludedRaceDates = races.listAll()
            .filter { it.targetDate in starts.first()..starts.last().plusDays(6) }
            .map { it.targetDate }
            .toSet()
        val completion = PlanCompletionCalculator().calculate(
            plans = plans.getWeeks(starts),
            today = today,
            weeks = starts.size + 1,
            excludedDates = excludedRaceDates,
        )
        val reviews = starts.map { weekStart ->
            assembleWeek(
                weekStart,
                zone,
                today,
                completion.weeks.firstOrNull { it.weekStart == weekStart },
                excludedRaceDates,
            )
        }
        val easyPercent = easyPercent28d(profile, zone, today)
        val summary = CoachProgress.summarize(reviews, easyPercent?.percent)
        val dto = ProgressDto(
            weeks = reviews.map { it.toDto() },
            summary = ProgressSummaryDto(
                availableWeeks = summary.availableWeeks,
                plannedSessions = summary.plannedSessions,
                doneSessions = summary.doneSessions,
                adherencePercent = summary.adherencePercent,
                plannedMinutes = summary.plannedMinutes,
                executedMinutes = summary.executedMinutes,
                extraMinutes = summary.extraMinutes,
                volumePercent = summary.volumePercent,
                avgReadiness = summary.avgReadiness,
                redDays = summary.redDays,
                avgSleepMinutes = summary.avgSleepMinutes,
                shortNights = summary.shortNights,
                easyPercent28d = summary.easyPercent28d,
                intensitySessions28d = easyPercent?.sessions ?: 0,
            ),
        )
        return GatewayResult(dto, GatewayMeta(count = dto.weeks.size))
    }

    override suspend fun getWeather(query: WeatherQuery): GatewayResult<List<WeatherDto>> {
        val profile = profiles.getProfile()
        val latitude = profile?.latitude
        val longitude = profile?.longitude
        if (profile == null || latitude == null || longitude == null) {
            return GatewayResult(emptyList(), GatewayMeta(count = 0, available = false))
        }
        val zone = zoneOf(profile)
        val today = todayIn(profile)
        val (from, to) = GatewayDates.parseRange(query.from, query.to)
        val startDate = from ?: today
        val endDate = to ?: startDate.plusDays(6)
        val fromEpoch = startDate.atStartOfDay(zone).toEpochSecond()
        val toEpoch = endDate.atTime(LocalTime.MAX).atZone(zone).toEpochSecond()
        val key = weatherLocationKey(latitude, longitude)
        val all = weatherDao.range(key, fromEpoch, toEpoch).map { entity ->
            val model = entity.toModel()
            WeatherDto(
                validAt = Instant.ofEpochSecond(entity.validAtEpochSec)
                    .atZone(ZoneId.of(entity.timezone)).toOffsetDateTime().toString(),
                timezone = entity.timezone,
                temperatureC = entity.temperatureC,
                dewPointC = entity.dewPointC,
                apparentTemperatureC = entity.apparentTemperatureC,
                humidityPct = entity.relativeHumidityPct,
                precipitationProbabilityPct = entity.precipitationProbabilityPct,
                weatherCode = entity.weatherCode,
                windSpeedKph = entity.windSpeedKph,
                heat = model.heat.name,
                source = entity.source,
            )
        }
        val page = GatewayPagination.page(all, query.limit, query.cursor)
        return GatewayResult(page.items, page.meta)
    }

    override suspend fun getKnowledge(query: KnowledgeQuery): GatewayResult<KnowledgeDto> {
        val dto = CoachKnowledge.lookup(query.topic)
        return GatewayResult(dto, GatewayMeta(count = dto.matches.size))
    }

    override suspend fun calculate(query: CalculateQuery): GatewayResult<CalculateDto> =
        GatewayResult(CoachCalculator.calculate(query), GatewayMeta(count = 1))

    override suspend fun searchActivities(query: SearchActivitiesQuery) = activityGatewayData.searchActivities(query)

    override suspend fun getActivity(query: ActivityQuery) = activityGatewayData.getActivity(query)

    override suspend fun getActivitySeries(query: ActivitySeriesQuery) = activityGatewayData.getActivitySeries(query)

    override suspend fun getChatHistory(query: ChatHistoryQuery) = activityGatewayData.getChatHistory(query)

    override suspend fun getAppState(query: AppStateQuery) = activityGatewayData.getAppState()

    // --- weekly progress assembly (mirrors the app WeeklyReviewAssembler) ---

    private suspend fun assembleWeek(
        weekStart: LocalDate,
        zone: ZoneId,
        today: LocalDate,
        completion: com.meucoach.core.domain.prescription.PlanCompletionWeek?,
        excludedDates: Set<LocalDate>,
    ): WeeklyReview {
        val weekEnd = weekStart.plusDays(6)
        val plan = plans.getWeek(weekStart)
        val allCheckIns = checkIns.getAll()
        val allMetrics = metrics.getAll()
        val allSummaries = activities.listActivitySummaries()
        val allExecutions = executions.listAll()
        val readinessDays = ReadinessHistoryCalculator().calculate(
            checkIns = allCheckIns,
            metrics = allMetrics,
            today = today,
            days = READINESS_HISTORY_DAYS,
        )
        val lowImpactActivityIds = allExecutions.filter { it.lowImpact }.mapNotNull { it.activityId }.toSet()
        val sessionDates = plan?.sessions.orEmpty().associate { plannedSessionId(weekStart, it.date) to it.date }
        val weekSummaries = allSummaries
            .filter { it.sport == Sport.RUNNING || it.sport == Sport.TREADMILL }
            .filter { summary ->
                val date = summary.startTime.atZone(zone).toLocalDate()
                date in weekStart..weekEnd
            }
        val lowImpactMin = (
            weekSummaries.filter { it.id in lowImpactActivityIds }.sumOf { it.durationSec } +
                allExecutions.filter {
                    it.lowImpact && it.activityId == null && it.source == ExecutionSource.MANUAL &&
                        it.plannedSessionId?.let(sessionDates::get)
                            ?.let { date -> date in weekStart..weekEnd } == true
                }.sumOf { it.durationSec }
            ).toMinutesOrNull()
        val runSummaries = weekSummaries.filter { it.id !in lowImpactActivityIds }
        val executedMin = runSummaries.sumOf { it.durationSec }.toMinutesOrNull()
        val linkedIds = plan?.sessions.orEmpty().mapNotNull { it.activityId }.toSet()
        val extraMin = runSummaries.filter { it.id !in linkedIds }
            .sumOf { it.durationSec }.toMinutesOrNull()
        val eligibleSessions = plan
            ?.let { PlanSessionEligibility.eligible(it, today, excludedDates) }
            .orEmpty()
        val plannedMin = eligibleSessions
            .mapNotNull { it.durationMin }
            .sum()
            .takeIf { it > 0 }
        val hasPlan = eligibleSessions.isNotEmpty()
        return WeeklyReviewCalculator().calculate(
            weekStart = weekStart,
            today = today,
            hasPlan = hasPlan,
            completion = completion,
            plannedDurationMin = if (hasPlan) plannedMin else null,
            executedDurationMin = executedMin,
            extraDurationMin = extraMin,
            lowImpactDurationMin = lowImpactMin,
            quality = qualityOf(plan),
            intensity = null,
            intensitySessions = 0,
            readinessDays = readinessDays,
            metrics = allMetrics,
            checkIns = allCheckIns,
        )
    }

    private suspend fun qualityOf(plan: com.meucoach.core.domain.prescription.WeeklyPlan?) = plan?.sessions.orEmpty()
        .filter { it.type == WorkoutType.QUALITY }
        .map { it.date }
        .sorted()
        .takeIf { it.isNotEmpty() }
        ?.let { qualityDates ->
            val latestByDate = qualityDates
                .mapNotNull { date -> prescriptions.getLatest(date)?.let { date to it } }
                .toMap()
            QualityWeekSummary.summarize(qualityDates, latestByDate).takeIf { it.hasDecision }
        }

    private data class EasyPercent(val percent: Int?, val sessions: Int)

    private suspend fun easyPercent28d(profile: AthleteProfile, zone: ZoneId, today: LocalDate): EasyPercent? {
        val lthr = profile.lactateThresholdHeartRate ?: return null
        val start = today.minusDays((INTENSITY_WINDOW_DAYS - 1).toLong())
        val sessions = activities.listActivitySummaries()
            .filter { it.sport == Sport.RUNNING || it.sport == Sport.TREADMILL }
            .mapNotNull { summary ->
                val date = summary.startTime.atZone(zone).toLocalDate()
                if (date.isBefore(start) || date.isAfter(today)) return@mapNotNull null
                val samples = activities.openActivity(summary.id)?.imported?.samples.orEmpty()
                if (samples.isEmpty()) null else IntensitySession(date = date, samples = samples)
            }
        val intensity = IntensityDistributionCalculator().calculate(
            sessions = sessions,
            today = today,
            lthrBpm = lthr,
            windowDays = INTENSITY_WINDOW_DAYS,
        )
        return EasyPercent(
            percent = intensity?.let { it.easyPercent().roundToInt() },
            sessions = sessions.size,
        )
    }

    // --- signal helpers shared with the app TrainingSignalSource ---

    private fun readinessOf(
        checkIn: DailyCheckIn?,
        allMetrics: List<com.meucoach.core.model.DailyMetrics>,
        date: LocalDate,
    ): com.meucoach.core.domain.readiness.ReadinessResult {
        val inputs = DailyMetricsReadinessBuilder.build(allMetrics, date)
        return ReadinessCalculator.calculate(
            checkIn = checkIn?.toSubjectiveCheckIn(),
            sleep = inputs.sleep,
            hrv = inputs.hrv,
            restingHeartRate = inputs.restingHeartRate,
            signals = inputs.signals.copy(
                illnessOrInjury = inputs.signals.illnessOrInjury || checkIn?.illnessOrInjury == true,
            ),
        )
    }

    private suspend fun loadOf(
        profile: AthleteProfile,
        date: LocalDate,
        summaries: List<ActivitySummary>,
        allExecutions: List<SessionExecution>,
        zone: ZoneId,
    ): LoadSnapshot {
        val loadExecutions = allExecutions.mapNotNull { execution ->
            val rpe = execution.rpe ?: return@mapNotNull null
            val execDate = execution.startedAt?.atZone(zone)?.toLocalDate()
                ?: execution.plannedSessionId?.let { plannedSessionDate(it) }
                ?: return@mapNotNull null
            val durationMin = execution.durationSec / SECONDS_PER_MINUTE
            if (durationMin <= 0) return@mapNotNull null
            LoadExecution(date = execDate, durationMin = durationMin, rpe = rpe)
        }
        val subjectiveLoggedAt = allExecutions.filter { it.rpe != null }.maxOfOrNull { it.createdAt }
        return TrainingLoadEngine().calculate(
            activities = summaries.map { summary ->
                LoadActivity(
                    date = summary.startTime.atZone(zone).toLocalDate(),
                    durationSec = summary.durationSec,
                    averageHeartRate = summary.averageHeartRate,
                    averagePace = summary.averagePace,
                    startTime = summary.startTime,
                )
            },
            profile = profile,
            today = date,
            sourceStatus = ActivitySourceStatus(
                lastImportedAt = activities.lastImportedAt(),
                checkedAt = date.atTime(LocalTime.MAX).atZone(zone).toInstant(),
                lastSubjectiveLogAt = subjectiveLoggedAt,
                firstActivityAt = summaries.minOfOrNull { it.startTime },
            ),
            executions = loadExecutions,
        )
    }

    private fun executionDate(execution: SessionExecution, zone: ZoneId): LocalDate? =
        execution.startedAt?.atZone(zone)?.toLocalDate()
            ?: execution.plannedSessionId?.let { plannedSessionDate(it) }
            ?: execution.createdAt.atZone(zone).toLocalDate()

    private fun plannedSessionDate(plannedSessionId: String): LocalDate? =
        runCatching { LocalDate.parse(plannedSessionId.takeLast(10)) }.getOrNull()

    private fun zoneOf(profile: AthleteProfile): ZoneId = ZoneId.of(profile.timezone)

    private fun todayIn(profile: AthleteProfile): LocalDate = clock.instant().atZone(zoneOf(profile)).toLocalDate()

    private fun inRange(date: LocalDate, from: LocalDate?, to: LocalDate?): Boolean =
        (from == null || !date.isBefore(from)) && (to == null || !date.isAfter(to))

    private fun Int.toMinutesOrNull(): Int? = if (this <= 0) null else (this / 60.0).roundToInt().takeIf { it > 0 }

    private companion object {
        const val SECONDS_PER_MINUTE = 60
        const val INTENSITY_WINDOW_DAYS = 28
        const val READINESS_HISTORY_DAYS = 60
    }
}

/** Closed Monday weeks, oldest first; the current partial week never judges progress. */
private fun closedStarts(today: LocalDate, weeks: Int): List<LocalDate> {
    val currentMonday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    return (1..weeks).map { currentMonday.minusWeeks(it.toLong()) }.reversed()
}
