package com.meucoach.core.domain.parser.gpx

import com.meucoach.core.domain.parser.xml.SecureXml
import com.meucoach.core.domain.parser.xml.double
import com.meucoach.core.domain.parser.xml.elements
import com.meucoach.core.domain.parser.xml.text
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

class GpxParseException(message: String, cause: Throwable? = null) :
    IllegalArgumentException("GPX: $message", cause)

/**
 * Parses GPX tracks into the canonical import model.
 *
 * GPX has no laps or sport. This adapter uses one inferred activity, keeps
 * missing elevation as null, and understands the common Garmin TrackPoint
 * extensions (hr, cad, speed and power). Running cadence is normalized from
 * strides/min to steps/min.
 */
class GpxParser {
    fun parse(bytes: ByteArray): ImportedActivity {
        if (bytes.isEmpty()) throw GpxParseException("File is empty")

        val document = try {
            SecureXml.parse(bytes)
        } catch (error: Exception) {
            throw GpxParseException("Invalid XML", error)
        }
        val points = document.elements("trkpt")
        if (points.isEmpty()) throw GpxParseException("No track points")

        val times = points.mapNotNull { it.text("time")?.toInstantOrNull() }
        val startTime = times.minOrNull() ?: throw GpxParseException("No track point time")
        val endTime = times.maxOrNull() ?: throw GpxParseException("No track point time")
        val duration = Duration.between(startTime, endTime).seconds.toInt()
        if (duration <= 0) throw GpxParseException("Activity has no positive duration")

        val sport = sport(document)
        val samples = buildSamples(points, startTime, sport)
        val distance = distanceFromPoints(points).takeIf { it > 0.0 }
            ?: distanceFromSamples(samples).takeIf { it > 0.0 }
        // Explicit type token wins; otherwise a real GPS route is outdoor
        // evidence and a bare "running" type without one stays UNKNOWN (ADR 0085).
        val modality = deriveModality(sport, typeToken(document)?.lowercase(), hasRealRoute(samples, distance))
        val averageHeartRate = samples.mapNotNull { it.heartRate }.averageOrNull()
        val maxHeartRate = samples.mapNotNull { it.heartRate }.maxOrNull()
        val averageCadence = samples.mapNotNull { it.cadenceSpm }.filter { it > 0 }.averageOrNull()
        val maxCadence = samples.mapNotNull { it.cadenceSpm }.maxOrNull()
        val averagePower = samples.mapNotNull { it.powerW }.averageOrNull()
        val maxPower = samples.mapNotNull { it.powerW }.maxOrNull()
        val (elevationGain, elevationLoss) = elevationStats(samples)

        return ImportedActivity(
            source = ActivitySource.GPX,
            sport = sport,
            startTime = startTime,
            durationSec = duration,
            distanceM = distance,
            // No moving timer distinct from elapsed in GPX: stays null (ADR 0085).
            averageHeartRate = averageHeartRate,
            maxHeartRate = maxHeartRate,
            averagePace = averagePace(duration, distance, samples),
            averageCadenceSpm = averageCadence,
            maxCadenceSpm = maxCadence,
            averagePowerW = averagePower,
            maxPowerW = maxPower,
            elevationGainM = elevationGain,
            elevationLossM = elevationLoss,
            samples = samples,
            deviceName = deviceName(document),
            parserVersion = PARSER_VERSION,
            modality = modality,
            modalitySource = modalitySourceForParser(modality),
        )
    }

    private fun buildSamples(points: List<Element>, startTime: Instant, sport: Sport): List<ActivitySample> {
        val normalizeCadence = sport == Sport.RUNNING || sport == Sport.TREADMILL
        val samples = points.mapNotNull { point ->
            val timestamp = point.text("time")?.toInstantOrNull() ?: return@mapNotNull null
            val offset = Duration.between(startTime, timestamp).seconds
            if (offset < 0 || offset > Int.MAX_VALUE) return@mapNotNull null
            val rawCadence = extensionInt(point, "cad")
            val cadence = if (normalizeCadence) rawCadence?.times(2) else rawCadence
            ActivitySample(
                offsetSec = offset.toInt(),
                timestamp = timestamp,
                latitude = point.getAttribute("lat").toDoubleOrNull()?.takeIf { it in -90.0..90.0 },
                longitude = point.getAttribute("lon").toDoubleOrNull()?.takeIf { it in -180.0..180.0 },
                altitudeM = point.double("ele")?.takeIf { it in -500.0..9000.0 },
                speedMps = extensionDouble(point, "speed")?.takeIf { it in 0.0..30.0 },
                heartRate = extensionInt(point, "hr")?.takeIf { it in 30..250 },
                cadenceSpm = cadence?.takeIf { it in 0..300 },
                powerW = extensionDouble(point, "power")?.takeIf { it.isFinite() }?.roundToInt()
                    ?.takeIf { it in 0..2500 },
            )
        }.sortedBy { it.offsetSec }
        return sanitizeSampleCoordinates(samples)
    }

    private fun extensionDouble(point: Element, name: String): Double? =
        point.elements(name).firstOrNull()?.textContent?.trim()?.toDoubleOrNull()

    // roundToInt() throws on NaN/Infinity: non-finite extension text is absent data (T-18 fuzz).
    private fun extensionInt(point: Element, name: String): Int? =
        extensionDouble(point, name)?.takeIf { it.isFinite() }?.roundToInt()

    private fun distanceFromPoints(points: List<Element>): Double {
        val fixes = points.map { point ->
            validGeoPoint(
                latitude = point.getAttribute("lat").toDoubleOrNull(),
                longitude = point.getAttribute("lon").toDoubleOrNull(),
                timestamp = point.text("time")?.toInstantOrNull(),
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

    private fun averagePace(durationSec: Int, distanceM: Double?, samples: List<ActivitySample>): Pace? {
        if (distanceM != null && distanceM > 0.0) {
            val secondsPerKm = (durationSec / (distanceM / 1_000.0)).roundToInt()
            if (secondsPerKm > 0) return Pace.fromSecondsPerKm(secondsPerKm)
        }
        val speeds = samples.mapNotNull { it.speedMps }.filter { it > 0.0 }
        if (speeds.isEmpty()) return null
        return Pace.fromSpeedMetersPerSecond(speeds.average())
    }

    private fun deviceName(document: org.w3c.dom.Document): String? =
        document.elements("creator").firstOrNull()?.textContent?.trim()?.takeIf { it.isNotEmpty() }
            ?: document.documentElement.getAttribute("creator").trim().takeIf { it.isNotEmpty() }

    private fun typeToken(document: org.w3c.dom.Document): String? =
        document.elements("type").firstOrNull()?.textContent?.trim()?.takeIf { it.isNotEmpty() }

    private fun sport(document: org.w3c.dom.Document): Sport {
        val type = typeToken(document)?.uppercase()
        return when (type) {
            "RUNNING", "RUN" -> Sport.RUNNING
            "TREADMILL" -> Sport.TREADMILL
            "WALKING", "WALK" -> Sport.WALKING
            else -> Sport.OTHER
        }
    }

    private fun String.toInstantOrNull(): Instant? = runCatching { Instant.parse(trim()) }.getOrNull()

    private fun List<Int>.averageOrNull(): Int? = takeIf { it.isNotEmpty() }?.average()?.roundToInt()

    companion object {
        const val PARSER_VERSION = "1.2.0"
    }
}
