package com.meucoach.core.domain.parser.gpx

import com.meucoach.core.model.ActivityModality
import com.meucoach.core.model.ActivitySource
import com.meucoach.core.model.ModalitySource
import com.meucoach.core.model.Sport
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.assertj.core.api.Assertions.within
import org.junit.Test
import java.time.Instant

class GpxParserTest {
    private val parser = GpxParser()

    private fun fixture(name: String): ByteArray {
        val stream = checkNotNull(javaClass.getResourceAsStream("/gpx/$name")) {
            "Missing test fixture $name"
        }
        return stream.use { it.readBytes() }
    }

    @Test
    fun `parses common track point extensions and cadence`() {
        val activity = parser.parse(fixture("synthetic-extensions.gpx"))

        assertThat(activity.source).isEqualTo(ActivitySource.GPX)
        assertThat(activity.sport).isEqualTo(Sport.RUNNING)
        assertThat(activity.startTime).isEqualTo(Instant.parse("2026-01-01T10:00:00Z"))
        assertThat(activity.durationSec).isEqualTo(120)
        assertThat(activity.distanceM).isCloseTo(22.24, within(0.1))
        assertThat(activity.averageHeartRate).isEqualTo(150)
        assertThat(activity.maxHeartRate).isEqualTo(160)
        assertThat(activity.averageCadenceSpm).isEqualTo(164)
        assertThat(activity.maxCadenceSpm).isEqualTo(168)
        assertThat(activity.averagePowerW).isNull()
        assertThat(activity.maxPowerW).isNull()
        assertThat(activity.elevationGainM).isCloseTo(2.0, within(0.001))
        assertThat(activity.elevationLossM).isCloseTo(1.0, within(0.001))
        assertThat(activity.averagePace).isNotNull()
        assertThat(activity.deviceName).isEqualTo("example.invalid")
        assertThat(activity.parserVersion).isEqualTo(GpxParser.PARSER_VERSION)
        assertThat(activity.laps).isEmpty()
        assertThat(activity.samples).hasSize(3)
        assertThat(activity.samples.first().offsetSec).isZero()
        assertThat(activity.samples.last().offsetSec).isEqualTo(120)
        assertThat(activity.samples.first().latitude).isCloseTo(-5.79, within(1e-9))
        assertThat(activity.samples.first().longitude).isCloseTo(-35.21, within(1e-9))
        assertThat(activity.samples.first().altitudeM).isEqualTo(10.0)
        assertThat(activity.samples.first().speedMps).isEqualTo(2.5)
        assertThat(activity.samples.first().heartRate).isEqualTo(140)
        assertThat(activity.samples.first().cadenceSpm).isEqualTo(160)
    }

    @Test
    fun `parses the same fixture deterministically`() {
        val bytes = fixture("synthetic-extensions.gpx")

        assertThat(parser.parse(bytes)).isEqualTo(parser.parse(bytes))
    }

    @Test
    fun `keeps elevation absent when gpx has no elevation data`() {
        val activity = parser.parse(fixture("synthetic-no-elevation.gpx"))

        assertThat(activity.sport).isEqualTo(Sport.OTHER)
        assertThat(activity.durationSec).isEqualTo(60)
        assertThat(activity.distanceM).isCloseTo(11.12, within(0.1))
        assertThat(activity.elevationGainM).isNull()
        assertThat(activity.elevationLossM).isNull()
        assertThat(activity.averageHeartRate).isNull()
        assertThat(activity.averageCadenceSpm).isNull()
        assertThat(activity.samples).hasSize(2)
        assertThat(activity.samples).allSatisfy {
            assertThat(it.altitudeM).isNull()
            assertThat(it.heartRate).isNull()
            assertThat(it.cadenceSpm).isNull()
        }
    }

    @Test
    fun `normalizes treadmill cadence and parses power extension`() {
        val xml = """
            <?xml version="1.0" encoding="UTF-8"?>
            <gpx version="1.1" creator="Test Device"
                 xmlns="http://www.topografix.com/GPX/1/1"
                 xmlns:gpxtpx="http://www.garmin.com/xmlschemas/TrackPointExtension/v1">
              <trk>
                <type>treadmill</type>
                <trkseg>
                  <trkpt lat="-5.790" lon="-35.210">
                    <time>2026-01-03T10:00:00Z</time>
                    <extensions>
                      <gpxtpx:TrackPointExtension>
                        <gpxtpx:hr>120</gpxtpx:hr>
                        <gpxtpx:cad>85</gpxtpx:cad>
                        <gpxtpx:power>250</gpxtpx:power>
                      </gpxtpx:TrackPointExtension>
                    </extensions>
                  </trkpt>
                  <trkpt lat="-5.790" lon="-35.210">
                    <time>2026-01-03T10:01:00Z</time>
                    <extensions>
                      <gpxtpx:TrackPointExtension>
                        <gpxtpx:hr>130</gpxtpx:hr>
                        <gpxtpx:cad>85</gpxtpx:cad>
                        <gpxtpx:power>250</gpxtpx:power>
                      </gpxtpx:TrackPointExtension>
                    </extensions>
                  </trkpt>
                </trkseg>
              </trk>
            </gpx>
        """.trimIndent()

        val activity = parser.parse(xml.toByteArray())

        assertThat(activity.sport).isEqualTo(Sport.TREADMILL)
        assertThat(activity.modality).isEqualTo(ActivityModality.TREADMILL)
        assertThat(activity.modalitySource).isEqualTo(ModalitySource.PARSER)
        assertThat(activity.movingTimeSec).isNull()
        assertThat(activity.durationSec).isEqualTo(60)
        assertThat(activity.distanceM).isNull()
        assertThat(activity.averageCadenceSpm).isEqualTo(170)
        assertThat(activity.averagePowerW).isEqualTo(250)
        assertThat(activity.maxPowerW).isEqualTo(250)
        assertThat(activity.averageHeartRate).isEqualTo(125)
        assertThat(activity.maxHeartRate).isEqualTo(130)
        assertThat(activity.deviceName).isEqualTo("Test Device")
    }

    @Test
    fun `running type without sub-sport leaves modality unknown`() {
        val xml = """
            <?xml version="1.0" encoding="UTF-8"?>
            <gpx version="1.1" xmlns="http://www.topografix.com/GPX/1/1">
              <trk>
                <type>running</type>
                <trkseg>
                  <trkpt lat="-5.790" lon="-35.210"><time>2026-01-05T10:00:00Z</time></trkpt>
                  <trkpt lat="-5.789" lon="-35.210"><time>2026-01-05T10:01:00Z</time></trkpt>
                </trkseg>
              </trk>
            </gpx>
        """.trimIndent()

        val activity = parser.parse(xml.toByteArray())

        assertThat(activity.sport).isEqualTo(Sport.RUNNING)
        assertThat(activity.modality).isEqualTo(ActivityModality.UNKNOWN)
        assertThat(activity.modalitySource).isNull()
        assertThat(activity.movingTimeSec).isNull()
    }

    @Test
    fun `running type with a real route derives outdoor modality`() {
        val activity = parser.parse(routeGpx(type = "running").toByteArray())

        assertThat(activity.sport).isEqualTo(Sport.RUNNING)
        assertThat(activity.modality).isEqualTo(ActivityModality.OUTDOOR)
        assertThat(activity.modalitySource).isEqualTo(ModalitySource.PARSER)
    }

    @Test
    fun `treadmill type with a route stays treadmill`() {
        val activity = parser.parse(routeGpx(type = "treadmill").toByteArray())

        assertThat(activity.sport).isEqualTo(Sport.TREADMILL)
        assertThat(activity.modality).isEqualTo(ActivityModality.TREADMILL)
        assertThat(activity.modalitySource).isEqualTo(ModalitySource.PARSER)
    }

    private fun routeGpx(type: String): String {
        val points = (0..11).joinToString("") { index ->
            val minute = (index).toString().padStart(2, '0')
            """<trkpt lat="${-5.79 + index * 0.001}" lon="-35.21">""" +
                """<time>2026-01-05T10:$minute:00Z</time></trkpt>"""
        }
        return """
            <?xml version="1.0" encoding="UTF-8"?>
            <gpx version="1.1" xmlns="http://www.topografix.com/GPX/1/1">
              <trk>
                <type>$type</type>
                <trkseg>$points</trkseg>
              </trk>
            </gpx>
        """.trimIndent()
    }

    @Test
    fun `drops invalid coordinates and elevation`() {
        val xml = """
            <?xml version="1.0" encoding="UTF-8"?>
            <gpx version="1.1" xmlns="http://www.topografix.com/GPX/1/1">
              <trk><trkseg>
                <trkpt lat="100" lon="200">
                  <ele>10000</ele>
                  <time>2026-01-04T10:00:00Z</time>
                </trkpt>
                <trkpt lat="0.0" lon="0.0">
                  <time>2026-01-04T10:01:00Z</time>
                </trkpt>
              </trkseg></trk>
            </gpx>
        """.trimIndent()

        val activity = parser.parse(xml.toByteArray())

        assertThat(activity.distanceM).isNull()
        assertThat(activity.samples).hasSize(2)
        assertThat(activity.samples.first().latitude).isNull()
        assertThat(activity.samples.first().longitude).isNull()
        assertThat(activity.samples.first().altitudeM).isNull()
        assertThat(activity.samples.last().latitude).isNull()
        assertThat(activity.samples.last().longitude).isNull()
    }

    @Test
    fun `ignores zero-zero dropouts and implausible jumps in distance and samples`() {
        val xml = """
            <?xml version="1.0" encoding="UTF-8"?>
            <gpx version="1.1" xmlns="http://www.topografix.com/GPX/1/1">
              <trk><type>running</type><trkseg>
                <trkpt lat="-5.790" lon="-35.210"><time>2026-01-06T10:00:00Z</time></trkpt>
                <trkpt lat="0.0" lon="0.0"><time>2026-01-06T10:01:00Z</time></trkpt>
                <trkpt lat="-5.789" lon="-35.210"><time>2026-01-06T10:02:00Z</time></trkpt>
                <trkpt lat="45.0" lon="45.0"><time>2026-01-06T10:03:00Z</time></trkpt>
                <trkpt lat="-5.788" lon="-35.210"><time>2026-01-06T10:04:00Z</time></trkpt>
              </trkseg></trk>
            </gpx>
        """.trimIndent()

        val activity = parser.parse(xml.toByteArray())

        // Two legitimate ~111 m segments remain; the dropout and the jump do not add distance.
        assertThat(activity.distanceM).isCloseTo(222.4, within(1.0))
        assertThat(activity.samples).hasSize(5)
        assertThat(activity.samples[1].latitude).isNull()
        assertThat(activity.samples[1].longitude).isNull()
        assertThat(activity.samples[3].latitude).isNull()
        assertThat(activity.samples[3].longitude).isNull()
        assertThat(activity.samples.last().latitude).isCloseTo(-5.788, within(1e-9))
    }

    @Test
    fun `leaves distance null when no point has a valid position or speed`() {
        val xml = """
            <?xml version="1.0" encoding="UTF-8"?>
            <gpx version="1.1" xmlns="http://www.topografix.com/GPX/1/1">
              <trk><type>running</type><trkseg>
                <trkpt lat="0.0" lon="0.0"><time>2026-01-07T10:00:00Z</time></trkpt>
                <trkpt lat="0.0" lon="0.0"><time>2026-01-07T10:01:00Z</time></trkpt>
              </trkseg></trk>
            </gpx>
        """.trimIndent()

        val activity = parser.parse(xml.toByteArray())

        assertThat(activity.durationSec).isEqualTo(60)
        assertThat(activity.distanceM).isNull()
        assertThat(activity.averagePace).isNull()
    }

    @Test
    fun `rejects empty malformed and incomplete gpx`() {
        assertThatThrownBy { parser.parse(ByteArray(0)) }
            .isInstanceOf(GpxParseException::class.java)
            .hasMessageContaining("empty")

        assertThatThrownBy { parser.parse("<gpx>".toByteArray()) }
            .isInstanceOf(GpxParseException::class.java)
            .hasMessageContaining("Invalid XML")

        assertThatThrownBy {
            parser.parse("<gpx xmlns=\"http://www.topografix.com/GPX/1/1\"/>".toByteArray())
        }.isInstanceOf(GpxParseException::class.java)
            .hasMessageContaining("No track points")

        val noTime = """
            <gpx xmlns="http://www.topografix.com/GPX/1/1">
              <trk><trkseg><trkpt lat="0" lon="0"/></trkseg></trk>
            </gpx>
        """.trimIndent()

        assertThatThrownBy { parser.parse(noTime.toByteArray()) }
            .isInstanceOf(GpxParseException::class.java)
            .hasMessageContaining("time")

        val onePoint = """
            <gpx xmlns="http://www.topografix.com/GPX/1/1">
              <trk><trkseg>
                <trkpt lat="0" lon="0"><time>2026-01-05T10:00:00Z</time></trkpt>
              </trkseg></trk>
            </gpx>
        """.trimIndent()

        assertThatThrownBy { parser.parse(onePoint.toByteArray()) }
            .isInstanceOf(GpxParseException::class.java)
            .hasMessageContaining("duration")
    }

    @Test
    fun `parses namespace-less gpx ignoring waypoints and timeless points`() {
        // Edge fixture (T-18): no xmlns (GPX 1.0 style), a <wpt> that must not
        // count as a trackpoint, and a middle trkpt without <time> whose HR
        // must not leak into the samples (offsets come from timed points).
        val activity = parser.parse(fixture("synthetic-no-namespace.gpx"))

        assertThat(activity.sport).isEqualTo(Sport.OTHER)
        assertThat(activity.durationSec).isEqualTo(120)
        assertThat(activity.samples).hasSize(2)
        assertThat(activity.samples.map { it.heartRate }).containsExactly(140, 160)
        assertThat(activity.samples.first().offsetSec).isZero()
        assertThat(activity.samples.last().offsetSec).isEqualTo(120)
    }

    @Test
    fun `rejects external entity xml`() {
        val xxe = """
            <?xml version="1.0"?>
            <!DOCTYPE foo [<!ENTITY xxe SYSTEM "file:///etc/passwd">]>
            <gpx xmlns="http://www.topografix.com/GPX/1/1">
              <trk><trkseg>
                <trkpt lat="0" lon="0"><time>&xxe;</time></trkpt>
              </trkseg></trk>
            </gpx>
        """.trimIndent()

        assertThatThrownBy { parser.parse(xxe.toByteArray()) }
            .isInstanceOf(GpxParseException::class.java)
    }
}
