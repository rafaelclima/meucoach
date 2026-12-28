package com.meucoach.core.domain.parser.tcx

import com.meucoach.core.domain.parser.xml.SecureXml
import com.meucoach.core.domain.parser.xml.child
import com.meucoach.core.domain.parser.xml.children
import com.meucoach.core.domain.parser.xml.double
import com.meucoach.core.domain.parser.xml.elements
import com.meucoach.core.domain.parser.xml.int
import com.meucoach.core.domain.parser.xml.text
import com.meucoach.core.model.ActivityLap
import com.meucoach.core.model.ActivitySample
import com.meucoach.core.model.ActivitySource
import com.meucoach.core.model.GeoPointFix
import com.meucoach.core.model.ImportedActivity
import com.meucoach.core.model.Pace
import com.meucoach.core.model.Sport
import com.meucoach.core.model.deriveModality
import com.meucoach.core.model.hasRealRoute
import com.meucoach.core.model.haversineMeters
import com.meucoach.core.model.modalitySourceForParser
import com.meucoach.core.model.sanitizeGeoPoints
import com.meucoach.core.model.sanitizeSampleCoordinates
import com.meucoach.core.model.validGeoPoint
import org.w3c.dom.Element
import java.time.Duration
import java.time.Instant
import kotlin.math.roundToInt

class TcxParseException(message: String, cause: Throwable? = null) :
    IllegalArgumentException("TCX: $message", cause)

/**
 * Parses Garmin Training Center XML into the canonical import model.
 *
 * TCX cadence is stored as strides per minute by the Zepp exports used as
 * fixtures; running/treadmill values are doubled to steps per minute, matching
 * the FIT adapter. Positions are optional, so a TCX without GPS still imports.
 */
class TcxParser {
    fun parse(bytes: ByteArray): ImportedActivity {
        if (bytes.isEmpty()) throw TcxParseException("File is empty")

        val document = try {
            SecureXml.parse(bytes)
        } catch (error: Exception) {
            throw TcxParseException("Invalid XML", error)
        }
        val activity = document.elements("Activity").firstOrNull()
            ?: throw TcxParseException("No Activity element")
        val sport = sport(activity.getAttribute("Sport"))
        val laps = activity.children("Lap")
        val allPoints = activity.elements("Trackpoint")
        val startTime = activity.text("Id")?.toInstantOrNull()
            ?: laps.firstNotNullOfOrNull { it.getAttribute("StartTime").toInstantOrNull() }
            ?: allPoints.mapNotNull { it.text("Time")?.toInstantOrNull() }.minOrNull()
            ?: throw TcxParseException("No activity start time")

        val samples = buildSamples(allPoints, startTime, sport)
        val duration = laps.sumOf { lapDuration(it) }
            .takeIf { it > 0 }
            ?: pointSpan(allPoints)
                .takeIf { it > 0 }
            ?: throw TcxParseException("Activity has no positive duration")

        val lapDistances = laps.map { lapDistance(it) }
        val distance = lapDistances.mapNotNull { it }.sum().takeIf { it > 0.0 }
            ?: distanceFromPoints(allPoints).takeIf { it > 0.0 }
            ?: distanceFromSamples(samples).takeIf { it > 0.0 }

        val averageHeartRate = averageHeartRate(laps) ?: samples.mapNotNull { it.heartRate }.averageOrNull()
        val maxHeartRate = maxHeartRate(laps) ?: samples.mapNotNull { it.heartRate }.maxOrNull()
        val averageCadence = samples.mapNotNull { it.cadenceSpm }.filter { it > 0 }.averageOrNull()
        val maxCadence = samples.mapNotNull { it.cadenceSpm }.maxOrNull()
        val averagePower = samples.mapNotNull { it.powerW }.averageOrNull()
        val maxPower = samples.mapNotNull { it.powerW }.maxOrNull()
        val (elevationGain, elevationLoss) = elevationStats(samples)
        val calories = laps.mapNotNull { it.int("Calories") }.takeIf { it.isNotEmpty() }?.sum()
        val averagePace = averagePace(duration, distance, samples)
        // TCX carries no sub-sport: only an explicit treadmill sport wins;
        // otherwise a real GPS route is the outdoor evidence (ADR 0085).
        val modality = deriveModality(sport, null, hasRealRoute(samples, distance))

        val modelLaps = if (laps.isEmpty()) {
            listOf(
                ActivityLap(
                    index = 0,
                    durationSec = duration,
                    distanceM = distance,
                    startTime = startTime,
                    averageHeartRate = averageHeartRate,
                    maxHeartRate = maxHeartRate,
                    averagePace = averagePace,
                    averageCadenceSpm = averageCadence,
                    averagePowerW = averagePower,
                    elevationGainM = elevationGain,
                ),
            )
        } else {
            laps.mapIndexed { index, lap ->
                val lapStart = lap.getAttribute("StartTime").toInstantOrNull()
                val lapSamples = buildSamples(lap.elements("Trackpoint"), startTime, sport)
                val lapDistance = lapDistances[index]
                val lapDuration = lapDuration(lap)
                ActivityLap(
                    index = index,
                    durationSec = lapDuration,
                    distanceM = lapDistance,
                    startTime = lapStart,
                    averageHeartRate = heartRate(lap, "AverageHeartRateBpm")
                        ?: lapSamples.mapNotNull { it.heartRate }.averageOrNull(),
                    maxHeartRate = heartRate(lap, "MaximumHeartRateBpm")
                        ?: lapSamples.mapNotNull { it.heartRate }.maxOrNull(),
                    averagePace = averagePace(lapDuration, lapDistance, lapSamples),
                    averageCadenceSpm = lapSamples.mapNotNull { it.cadenceSpm }
                        .filter { it > 0 }
                        .averageOrNull(),
                    averagePowerW = lapSamples.mapNotNull { it.powerW }.averageOrNull(),
                    elevationGainM = elevationStats(lapSamples).first,
                )
            }
        }

        return ImportedActivity(
            source = ActivitySource.TCX,
            sport = sport,
            startTime = startTime,
            durationSec = duration,
            distanceM = distance,
            sourceId = activity.text("Id"),
            // No moving timer distinct from elapsed in TCX: stays null (ADR 0085).
            averageHeartRate = averageHeartRate,
            maxHeartRate = maxHeartRate,
            averagePace = averagePace,
            averageCadenceSpm = averageCadence,
            maxCadenceSpm = maxCadence,
            averagePowerW = averagePower,
            maxPowerW = maxPower,
            elevationGainM = elevationGain,
            elevationLossM = elevationLoss,
            calories = calories,
            laps = modelLaps,
            samples = samples,
            deviceName = activity.child("Creator")?.text("Name"),
            parserVersion = PARSER_VERSION,
            modality = modality,
            modalitySource = modalitySourceForParser(modality),
        )
    }

    private fun buildSamples(points: List<Element>, startTime: Instant, sport: Sport): List<ActivitySample> {
        val normalizeCadence = sport == Sport.RUNNING || sport == Sport.TREADMILL
        val samples = points.mapNotNull { point ->
            val timestamp = point.text("Time")?.toInstantOrNull() ?: return@mapNotNull null
            val offset = Duration.between(startTime, timestamp).seconds
            if (offset < 0 || offset > Int.MAX_VALUE) return@mapNotNull null
            val rawCadence = point.int("Cadence")
            val cadence = if (normalizeCadence) rawCadence?.times(2) else rawCadence
            val position = point.child("Position")
            ActivitySample(
                offsetSec = offset.toInt(),
                timestamp = timestamp,
                latitude = position?.double("LatitudeDegrees")?.takeIf { it in -90.0..90.0 },
                longitude = position?.double("LongitudeDegrees")?.takeIf { it in -180.0..180.0 },
                altitudeM = point.double("AltitudeMeters")?.takeIf { it in -500.0..9000.0 },
                speedMps = extensionDouble(point, "Speed")?.takeIf { it in 0.0..30.0 },
                heartRate = heartRate(point, "HeartRateBpm"),
                cadenceSpm = cadence?.takeIf { it in 0..300 },
                powerW = extensionDouble(point, "Watts")?.takeIf { it.isFinite() }?.roundToInt()
                    ?.takeIf { it in 0..2500 },
            )
        }.sortedBy { it.offsetSec }
        return sanitizeSampleCoordinates(samples)
    }

    // Non-finite XML numbers (1e309, Infinity) are absent data, never measurements:
    // they must not reach model invariants (T-18 fuzz regression).
    private fun lapDuration(lap: Element): Int =
        lap.double("TotalTimeSeconds")?.takeIf { it > 0.0 && it.isFinite() }?.roundToInt()
            ?: pointSpan(lap.elements("Trackpoint"))

    private fun lapDistance(lap: Element): Double? {
        val declared = lap.double("DistanceMeters")?.takeIf { it > 0.0 && it.isFinite() }
        if (declared != null) return declared
        val points = lap.elements("Trackpoint")
        val fromPoints = distanceFromPoints(points).takeIf { it > 0.0 }
        if (fromPoints != null) return fromPoints
        return distanceFromSamples(buildSamples(points, pointStart(points), Sport.OTHER))
            .takeIf { it > 0.0 }
    }

    private fun pointStart(points: List<Element>): Instant =
        points.mapNotNull { it.text("Time")?.toInstantOrNull() }.minOrNull() ?: Instant.EPOCH

    private fun pointSpan(points: List<Element>): Int {
        val times = points.mapNotNull { it.text("Time")?.toInstantOrNull() }
        val first = times.minOrNull() ?: return 0
        val last = times.maxOrNull() ?: return 0
        return Duration.between(first, last).seconds.toInt().coerceAtLeast(0)
    }

    private fun averageHeartRate(laps: List<Element>): Int? {
        val values = laps.mapNotNull { heartRate(it, "AverageHeartRateBpm") }
        return values.takeIf { it.isNotEmpty() }?.average()?.roundToInt()
    }

    private fun maxHeartRate(laps: List<Element>): Int? {
        val values = laps.mapNotNull { heartRate(it, "MaximumHeartRateBpm") }
        return values.maxOrNull()
    }

    private fun heartRate(element: Element, name: String): Int? =
        element.child(name)?.int("Value")?.takeIf { it in 30..250 }

    private fun extensionDouble(point: Element, name: String): Double? =
        point.elements(name).firstOrNull()?.textContent?.trim()?.toDoubleOrNull()

    private fun averagePace(durationSec: Int, distanceM: Double?, samples: List<ActivitySample>): Pace? {
        if (distanceM != null && distanceM > 0.0) {
            val secondsPerKm = (durationSec / (distanceM / 1_000.0)).roundToInt()
            if (secondsPerKm > 0) return Pace.fromSecondsPerKm(secondsPerKm)
        }
        val speeds = samples.mapNotNull { it.speedMps }.filter { it > 0.0 }
        if (speeds.isEmpty()) return null
        return Pace.fromSpeedMetersPerSecond(speeds.average())
    }

    private fun distanceFromSamples(samples: List<ActivitySample>): Double {
        var distance = 0.0
        for (index in 1 until samples.size) {
            val previous = samples[index - 1]
            val current = samples[index]
            val previousSpeed = previous.speedMps ?: continue
            val currentSpeed = current.speedMps ?: continue
            val seconds = (current.offsetSec - previous.offsetSec).coerceAtLeast(0)
            distance += (previousSpeed + currentSpeed) / 2.0 * seconds
        }
        return distance
    }

    private fun distanceFromPoints(points: List<Element>): Double {
        val fixes = points.map { point ->
            val position = point.child("Position")
            validGeoPoint(
                latitude = position?.double("LatitudeDegrees"),
                longitude = position?.double("LongitudeDegrees"),
                timestamp = point.text("Time")?.toInstantOrNull(),
            )
        }
        var distance = 0.0
        var previous: GeoPointFix? = null
        for (fix in sanitizeGeoPoints(fixes)) {
            if (fix == null) continue
            val last = previous
            if (last != null) {
                distance += haversineMeters(last.latitude, last.longitude, fix.latitude, fix.longitude)
            }
            previous = fix
        }
        return distance
    }

    private fun elevationStats(samples: List<ActivitySample>): Pair<Double?, Double?> {
        val altitudes = samples.mapNotNull { it.altitudeM }
        if (altitudes.size < 2) return null to null
        var gain = 0.0
        var loss = 0.0
        for (index in 1 until altitudes.size) {
            val delta = altitudes[index] - altitudes[index - 1]
            if (delta > 0.0) gain += delta else loss -= delta
        }
        return gain to loss
    }

    private fun String.toInstantOrNull(): Instant? = runCatching { Instant.parse(trim()) }.getOrNull()

    private fun List<Int>.averageOrNull(): Int? = takeIf { it.isNotEmpty() }?.average()?.roundToInt()

    private fun sport(value: String?): Sport = when (value?.uppercase()) {
        "RUNNING" -> Sport.RUNNING
        "TREADMILL" -> Sport.TREADMILL
        "WALKING" -> Sport.WALKING
        else -> Sport.OTHER
    }

    companion object {
        const val PARSER_VERSION = "1.2.0"
    }
}
