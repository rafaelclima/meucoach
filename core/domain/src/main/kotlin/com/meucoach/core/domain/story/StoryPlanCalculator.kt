package com.meucoach.core.domain.story

import com.meucoach.core.domain.prescription.PlannedSession
import com.meucoach.core.domain.zones.HeartRateZoneCalculator
import com.meucoach.core.domain.zones.HrZoneDistributionCalculator
import com.meucoach.core.model.ActivitySample
import com.meucoach.core.model.HeartRateZone
import com.meucoach.core.model.ImportedActivity
import com.meucoach.core.model.Pace
import com.meucoach.core.model.haversineMeters
import com.meucoach.core.model.sanitizeSampleCoordinates
import kotlin.math.ceil
import kotlin.math.roundToInt

/**
 * Activity-only inputs of a story plan, reused whenever only the timeline
 * target changes (duration/camera edits, PER-09). Route, splits, zones and
 * verdict depend on the activity/session/calibration, never on the target
 * duration; recomputing them per preview tick was the avoidable cost.
 */
data class StoryPlanInvariants(
    val route: RouteData,
    val allSplits: List<StorySplit>,
    val cards: List<StorySplit>,
    val requiredKms: Set<Int>,
    val geoPoints: List<StoryGeoPoint>,
    val boundingBox: BoundingBox?,
    val distanceKm: Double,
    val durationTotalSec: Int,
    val calories: Int?,
    val averagePace: Pace?,
    val averageHeartRate: Int?,
    val maxHeartRate: Int?,
    val elevationGainM: Double?,
    val averageCadenceSpm: Int?,
    val zoneRuns: List<StoryZoneRun>,
    val verdict: StoryVerdict,
    val deviceName: String? = null,
)

/**
 * Builds the 9:16 story plan from a GPS run. The route moves between km cards;
 * each card pauses for its effort-based duration and the video always closes
 * with a [StorySegmentType.FINAL] summary (ADR 0015 §2.6, ADR 0040 §2.5).
 * Pure planning so the video renderer stays a thin Android adapter.
 */
object StoryPlanCalculator {
    private const val MIN_ROUTE_METERS = 50.0
    private const val MAX_GEO_POINTS = 400
    private const val MIN_SPLIT_HR_SAMPLES = 2
    private const val MIN_SPLIT_CADENCE_SAMPLES = 2

    fun calculate(
        activity: ImportedActivity,
        targetDurationSec: Int = StoryDuration.AUTO.targetSeconds(activity.distanceM?.let { it / 1_000.0 }),
        lthrBpm: Int? = null,
        session: PlannedSession? = null,
        nextSession: PlannedSession? = null,
    ): StoryPlan? {
        if (targetDurationSec <= 0) return null
        val invariants = invariants(activity, lthrBpm, session, nextSession) ?: return null
        return calculate(invariants, targetDurationSec)
    }

    /**
     * Projects activity invariants onto a new target duration. Only the
     * timeline, card selection fit and split bar are recomputed; samples,
     * route, km splits, zone runs and verdict are reused (PER-09).
     */
    fun calculate(invariants: StoryPlanInvariants, targetDurationSec: Int): StoryPlan? {
        if (targetDurationSec <= 0) return null
        val timeline = StoryTimelinePlanner.plan(
            splits = invariants.cards,
            targetDurationSec = targetDurationSec,
            requiredKms = invariants.requiredKms,
        )
        return StoryPlan(
            route = invariants.route,
            splits = timeline.cards,
            allSplits = invariants.allSplits,
            splitBar = StorySplitBarCalculator.calculate(
                allSplits = invariants.allSplits,
                cardKms = timeline.cards.map { it.km }.toSet(),
            ),
            segments = timeline.segments,
            durationSec = timeline.durationSec,
            distanceKm = invariants.distanceKm,
            durationTotalSec = invariants.durationTotalSec,
            calories = invariants.calories,
            averagePace = invariants.averagePace,
            averageHeartRate = invariants.averageHeartRate,
            maxHeartRate = invariants.maxHeartRate,
            elevationGainM = invariants.elevationGainM,
            averageCadenceSpm = invariants.averageCadenceSpm,
            boundingBox = invariants.boundingBox,
            zoneRuns = invariants.zoneRuns,
            verdict = invariants.verdict,
            geoPoints = invariants.geoPoints,
            deviceName = invariants.deviceName,
        )
    }

    /**
     * Computes the activity-only part of the plan once: sanitized route,
     * projected points, cumulative distance, km splits, zone runs and verdict.
     * Null when the run has no usable GPS route (callers keep art fallback).
     */
    fun invariants(
        activity: ImportedActivity,
        lthrBpm: Int? = null,
        session: PlannedSession? = null,
        nextSession: PlannedSession? = null,
    ): StoryPlanInvariants? {
        val samples = sanitizeSampleCoordinates(activity.samples)
        val route = routeData(samples) ?: return null
        val points = geoPoints(samples)
        if (points.size < 2) return null
        val cumulative = cumulativeMeters(points)
        val totalMeters = cumulative.last()
        if (totalMeters < MIN_ROUTE_METERS) return null

        val rawSplits = kmSplits(points = points, cumulative = cumulative, totalMeters = totalMeters)
        val verdict = StoryVerdictCalculator.calculate(
            session = session,
            distribution = lthrBpm?.let { HrZoneDistributionCalculator.calculate(activity.samples, it) },
            lthrBpm = lthrBpm,
            efforts = rawSplits.map { StoryKmEffort(km = it.km, averageHeartRateBpm = it.heartRate) },
            nextSession = nextSession,
        )
        val stamps = verdict.stamps.associateBy { it.km }
        val allSplits = rawSplits.map { split -> split.copy(verdict = stamps[split.km]?.tone) }
        val cards = StoryCardSelector.select(allSplits)
        val distanceKm = totalMeters / 1_000.0
        return StoryPlanInvariants(
            route = route,
            allSplits = allSplits,
            cards = cards,
            requiredKms = requiredKms(cards),
            geoPoints = sampledGeoPoints(points),
            boundingBox = bounds(points),
            distanceKm = distanceKm,
            durationTotalSec = activity.durationSec,
            calories = activity.calories,
            averagePace = activity.averagePace ?: averagePace(activity.durationSec, distanceKm),
            averageHeartRate = activity.averageHeartRate ?: averageHeartRate(points),
            maxHeartRate = activity.maxHeartRate ?: points.mapNotNull { it.heartRate }.maxOrNull(),
            elevationGainM = activity.elevationGainM ?: StoryElevation.gain(points.mapNotNull { it.altitudeM }),
            averageCadenceSpm = activity.averageCadenceSpm ?: averageCadence(points),
            zoneRuns = lthrBpm?.let { zoneRuns(points, cumulative, totalMeters, it) }.orEmpty(),
            verdict = verdict,
            deviceName = sanitizedDeviceName(activity),
        )
    }

    private fun sanitizedDeviceName(activity: ImportedActivity): String? =
        activity.deviceName?.trim()?.takeIf { it.isNotEmpty() }

    private data class GeoPoint(
        val latitude: Double,
        val longitude: Double,
        val offsetSec: Double,
        val heartRate: Int?,
        val cadenceSpm: Int?,
        val altitudeM: Double?,
    )

    private fun geoPoints(samples: List<ActivitySample>): List<GeoPoint> = samples.mapNotNull { sample ->
        val latitude = sample.latitude ?: return@mapNotNull null
        val longitude = sample.longitude ?: return@mapNotNull null
        GeoPoint(
            latitude = latitude,
            longitude = longitude,
            offsetSec = sample.offsetSec.toDouble(),
            heartRate = sample.heartRate,
            cadenceSpm = sample.cadenceSpm,
            altitudeM = sample.altitudeM,
        )
    }

    private fun bounds(points: List<GeoPoint>): BoundingBox? {
        if (points.isEmpty()) return null
        return BoundingBox(
            minLat = points.minOf { it.latitude },
            maxLat = points.maxOf { it.latitude },
            minLon = points.minOf { it.longitude },
            maxLon = points.maxOf { it.longitude },
        )
    }

    private fun sampledGeoPoints(points: List<GeoPoint>, maxPoints: Int = MAX_GEO_POINTS): List<StoryGeoPoint> {
        if (points.size <= maxPoints) return points.map { StoryGeoPoint(it.latitude, it.longitude) }
        val step = ceil(points.size.toDouble() / maxPoints).toInt().coerceAtLeast(1)
        val sampled = buildList {
            points.forEachIndexed { index, point ->
                if (index % step == 0) add(StoryGeoPoint(point.latitude, point.longitude))
            }
            val last = points.last()
            if (lastOrNull()?.latitude != last.latitude || lastOrNull()?.longitude != last.longitude) {
                add(StoryGeoPoint(last.latitude, last.longitude))
            }
        }
        return sampled
    }

    private fun averagePace(durationSec: Int, distanceKm: Double): Pace? {
        if (durationSec <= 0 || distanceKm <= 0.0) return null
        val secondsPerKm = (durationSec / distanceKm).roundToInt()
        return if (secondsPerKm > 0) Pace.fromSecondsPerKm(secondsPerKm) else null
    }

    /**
     * Summary-only plan for the transparent art of an activity without a usable
     * route (ADR 0075 §2.1). The route, splits, timeline, verdict and map stay
     * empty; the video, cover and poster keep using [calculate] and remain
     * route-gated. Returns null when the activity has no distance or pace.
     */
    fun calculateWithoutRoute(activity: ImportedActivity): StoryPlan? {
        val distanceM = activity.distanceM ?: return null
        val distanceKm = distanceM / 1_000.0
        if (!distanceKm.isFinite() || distanceKm <= 0.0 || activity.durationSec <= 0) return null
        val samples = activity.samples
        return StoryPlan(
            route = RouteData(emptyList()),
            splits = emptyList(),
            allSplits = emptyList(),
            splitBar = StorySplitBar.Empty,
            segments = emptyList(),
            durationSec = activity.durationSec.toFloat(),
            distanceKm = distanceKm,
            durationTotalSec = activity.durationSec,
            calories = activity.calories,
            averagePace = activity.averagePace ?: averagePace(activity.durationSec, distanceKm) ?: return null,
            averageHeartRate = activity.averageHeartRate ?: averageSampleHeartRate(samples),
            maxHeartRate = activity.maxHeartRate ?: samples.mapNotNull { it.heartRate }.maxOrNull(),
            elevationGainM = activity.elevationGainM ?: StoryElevation.gain(samples.mapNotNull { it.altitudeM }),
            averageCadenceSpm = activity.averageCadenceSpm ?: averageSampleCadence(samples),
            boundingBox = null,
            deviceName = sanitizedDeviceName(activity),
        )
    }

    private fun averageSampleHeartRate(samples: List<ActivitySample>): Int? = samples
        .mapNotNull { it.heartRate }
        .filter { it > 0 }
        .takeIf { it.isNotEmpty() }
        ?.average()
        ?.roundToInt()

    private fun averageSampleCadence(samples: List<ActivitySample>): Int? = samples
        .mapNotNull { it.cadenceSpm }
        .filter { it > 0 }
        .takeIf { it.isNotEmpty() }
        ?.average()
        ?.roundToInt()

    private fun averageHeartRate(points: List<GeoPoint>): Int? = points
        .mapNotNull { it.heartRate }
        .filter { it > 0 }
        .takeIf { it.isNotEmpty() }
        ?.average()
        ?.roundToInt()

    private fun averageCadence(points: List<GeoPoint>): Int? = points
        .mapNotNull { it.cadenceSpm }
        .filter { it > 0 }
        .takeIf { it.isNotEmpty() }
        ?.average()
        ?.roundToInt()

    private fun cumulativeMeters(points: List<GeoPoint>): DoubleArray {
        val result = DoubleArray(points.size)
        for (index in 1 until points.size) {
            val previous = points[index - 1]
            val current = points[index]
            result[index] = result[index - 1] + haversineMeters(
                previous.latitude,
                previous.longitude,
                current.latitude,
                current.longitude,
            )
        }
        return result
    }

    private fun kmSplits(points: List<GeoPoint>, cumulative: DoubleArray, totalMeters: Double): List<StorySplit> {
        // A 10.000 km run can measure a few metres short after haversine
        // rounding; the last complete kilometre must still produce a split.
        val fullKilometers = (totalMeters / 1_000.0 + 5e-3).toInt()
        if (fullKilometers <= 0) return emptyList()
        var previousTime = 0.0
        var previousIndex = 0
        return (1..fullKilometers).mapNotNull { km ->
            val target = (km * 1_000.0).coerceAtMost(totalMeters)
            val endIndex = cumulative.indexOfFirst { it >= target }
            if (endIndex <= 0) return@mapNotNull null
            val startDistance = cumulative[endIndex - 1]
            val endDistance = cumulative[endIndex]
            val fraction = if (endDistance > startDistance) {
                ((target - startDistance) / (endDistance - startDistance)).coerceIn(0.0, 1.0)
            } else {
                0.0
            }
            val time = points[endIndex - 1].offsetSec +
                (points[endIndex].offsetSec - points[endIndex - 1].offsetSec) * fraction
            val pace = (time - previousTime).roundToInt().coerceAtLeast(1)
            val samples = points.subList(previousIndex, endIndex + 1)
            val heartRates = samples.mapNotNull { it.heartRate }.filter { it > 0 }
            val cadences = samples.mapNotNull { it.cadenceSpm }.filter { it > 0 }
            previousTime = time
            previousIndex = endIndex
            StorySplit(
                km = km,
                pace = Pace.fromSecondsPerKm(pace),
                heartRate = heartRates.takeIf { it.size >= MIN_SPLIT_HR_SAMPLES }?.average()?.roundToInt(),
                maxHeartRate = heartRates.maxOrNull(),
                cadenceSpm = cadences.takeIf { it.size >= MIN_SPLIT_CADENCE_SAMPLES }?.average()?.roundToInt(),
                elevationGainM = StoryElevation.gain(samples.mapNotNull { it.altitudeM }),
                progress = (target / totalMeters).toFloat().coerceIn(0f, 1f),
            )
        }
    }

    private fun requiredKms(cards: List<StorySplit>): Set<Int> {
        if (cards.isEmpty()) return emptySet()
        return buildSet {
            add(cards.first().km)
            add(cards.last().km)
            cards.minByOrNull { it.pace.secondsPerKm }?.let { add(it.km) }
            cards.maxByOrNull { it.pace.secondsPerKm }?.let { add(it.km) }
        }
    }

    private fun zoneRuns(
        points: List<GeoPoint>,
        cumulative: DoubleArray,
        totalMeters: Double,
        lthrBpm: Int,
    ): List<StoryZoneRun> {
        if (totalMeters <= 0.0) return emptyList()
        val runs = mutableListOf<StoryZoneRun>()
        var runStart = 0.0
        var runZone: HeartRateZone? = null
        points.forEachIndexed { index, point ->
            val zone = point.heartRate?.let { bpm ->
                runCatching { HeartRateZoneCalculator.zoneFor(bpm, lthrBpm) }.getOrNull()
            }
            val current = runZone
            if (zone != current) {
                if (current != null) {
                    runs += StoryZoneRun(
                        startProgress = (runStart / totalMeters).toFloat().coerceIn(0f, 1f),
                        endProgress = (cumulative[index] / totalMeters).toFloat().coerceIn(0f, 1f),
                        zone = current,
                    )
                }
                runStart = cumulative[index]
                runZone = zone
            }
        }
        runZone?.let { zone ->
            runs += StoryZoneRun(
                startProgress = (runStart / totalMeters).toFloat().coerceIn(0f, 1f),
                endProgress = 1f,
                zone = zone,
            )
        }
        return runs.filter { it.endProgress > it.startProgress }
    }
}
