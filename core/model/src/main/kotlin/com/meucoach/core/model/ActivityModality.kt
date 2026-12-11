package com.meucoach.core.model

import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Where a workout actually happened (ADR 0085), kept separate from [Sport]:
 * the same sport can happen indoors or outdoors, and the file may not say.
 * [UNKNOWN] is the honest default — never upgraded to outdoor without evidence.
 */
enum class ActivityModality {
    OUTDOOR,
    TREADMILL,
    UNKNOWN,
}

/** Who stated the modality: the source file, or an explicit user correction. */
enum class ModalitySource {
    PARSER,
    USER,
}

/**
 * Derives the modality a parser can honestly claim from the file metadata.
 * Treadmill wins over the bare sport (a `RUNNING` file whose sub-sport says
 * treadmill is a treadmill file); outdoor needs an explicit outdoor sub-sport
 * or real route evidence ([hasRealRoute]). Anything else stays
 * [ActivityModality.UNKNOWN] for the user to clarify.
 *
 * Precedence is deliberate: an explicit treadmill statement beats route
 * evidence, because a workout recorded outside in treadmill mode (or with a
 * spurious indoor fix) stays a treadmill claim until the user corrects it.
 */
fun deriveModality(sport: Sport, subSport: String?, hasRealRoute: Boolean = false): ActivityModality {
    val normalized = subSport?.lowercase()
    return when {
        sport == Sport.TREADMILL || normalized == "treadmill" || normalized == "indoor_running" ->
            ActivityModality.TREADMILL

        sport == Sport.RUNNING && normalized in OUTDOOR_SUB_SPORTS -> ActivityModality.OUTDOOR

        hasRealRoute -> ActivityModality.OUTDOOR

        else -> ActivityModality.UNKNOWN
    }
}

/**
 * Whether the samples carry a real outdoor route — evidence strong enough
 * that the workout cannot have happened on a belt (ADR 0085 amendment):
 * at least [MIN_ROUTE_POINTS] valid fixes (the `(0.0, 0.0)` dropout pair is
 * not a position), a bounding box at least [MIN_ROUTE_BOX_DIAGONAL_M] across,
 * and a haversine path of at least [MIN_ROUTE_PATH_M] covering at least half
 * of the recorded distance. Indoor GPS wander around one spot fails the box
 * and the path ratio; a constant fix fails every test.
 */
fun hasRealRoute(samples: List<ActivitySample>, distanceM: Double): Boolean {
    if (!distanceM.isFinite() || distanceM <= 0.0) return false
    val points = samples.mapNotNull { sample ->
        val latitude = sample.latitude ?: return@mapNotNull null
        val longitude = sample.longitude ?: return@mapNotNull null
        if (latitude == 0.0 && longitude == 0.0) {
            null
        } else if (latitude in -90.0..90.0 && longitude in -180.0..180.0) {
            latitude to longitude
        } else {
            null
        }
    }
    if (points.size < MIN_ROUTE_POINTS) return false

    val minLat = points.minOf { it.first }
    val maxLat = points.maxOf { it.first }
    val minLon = points.minOf { it.second }
    val maxLon = points.maxOf { it.second }
    val meanLatRadians = Math.toRadians((minLat + maxLat) / 2.0)
    val boxHeightM = (maxLat - minLat) * METERS_PER_DEGREE_LATITUDE
    val boxWidthM = (maxLon - minLon) * METERS_PER_DEGREE_LATITUDE * cos(meanLatRadians)
    if (kotlin.math.hypot(boxWidthM, boxHeightM) < MIN_ROUTE_BOX_DIAGONAL_M) return false

    val pathM = points.zipWithNext { from, to -> haversineM(from, to) }.sum()
    return pathM >= MIN_ROUTE_PATH_M && pathM >= MIN_ROUTE_PATH_RATIO * distanceM
}

private fun haversineM(from: Pair<Double, Double>, to: Pair<Double, Double>): Double {
    val deltaLat = Math.toRadians(to.first - from.first)
    val deltaLon = Math.toRadians(to.second - from.second)
    val a = sin(deltaLat / 2) * sin(deltaLat / 2) +
        cos(Math.toRadians(from.first)) * cos(Math.toRadians(to.first)) *
        sin(deltaLon / 2) * sin(deltaLon / 2)
    return 2 * EARTH_RADIUS_M * asin(sqrt(a.coerceIn(0.0, 1.0)))
}

private const val MIN_ROUTE_POINTS = 10
private const val MIN_ROUTE_BOX_DIAGONAL_M = 100.0
private const val MIN_ROUTE_PATH_M = 500.0
private const val MIN_ROUTE_PATH_RATIO = 0.5
private const val METERS_PER_DEGREE_LATITUDE = 111_320.0
private const val EARTH_RADIUS_M = 6_371_000.0

private val OUTDOOR_SUB_SPORTS = setOf("street", "track", "trail")

/** Source to record for a parser-derived modality: stated, or null when unknown. */
fun modalitySourceForParser(modality: ActivityModality): ModalitySource? =
    if (modality == ActivityModality.UNKNOWN) null else ModalitySource.PARSER
