package com.meucoach.core.domain.parser.gpx

import org.assertj.core.api.Assertions.assertThat
import org.junit.Test
import kotlin.random.Random

/**
 * Fuzz determinístico do parser GPX (T-18 fatia 1), no mesmo molde do FIT.
 * Contrato: devolve modelo ou lança [GpxParseException] — nunca outra exceção
 * ou `Error` escapando para o pipeline de import.
 */
class GpxParserFuzzTest {
    private val parser = GpxParser()

    private val fixtures = listOf(
        "synthetic-extensions.gpx",
        "synthetic-no-elevation.gpx",
    )

    @Test
    fun `mutations of synthetic fixtures never escape the typed error surface`() {
        for (seed in 1..150) {
            for (name in fixtures) {
                val mutation = mutate(fixture(name), seed)
                parseUnderContract(mutation, "fixture=$name seed=$seed")
            }
        }
    }

    @Test
    fun `random garbage never crashes the parser`() {
        val random = Random(GARBAGE_SEED)
        for (round in 0 until 200) {
            val garbage = ByteArray(random.nextInt(1, 8_192)).also(random::nextBytes)
            parseUnderContract(garbage, "garbage round=$round")
        }
    }

    @Test
    fun `empty truncated and encoding lying inputs are typed errors`() {
        parseUnderContract(ByteArray(0), "empty")
        val valid = minimalGpx().toByteArray()
        parseUnderContract(valid.copyOf(10), "truncated header")
        parseUnderContract(valid.copyOf(valid.size / 2), "truncated mid-document")
        parseUnderContract(byteArrayOf(0xFE.toByte(), 0xFF.toByte()) + valid, "utf16 bom over ascii")
        parseUnderContract(
            minimalGpx().replace("encoding=\"UTF-8\"", "encoding=\"x-typo-encoding\"").toByteArray(),
            "unknown declared encoding",
        )
    }

    @Test
    fun `xxe and entity expansion payloads are typed errors`() {
        val xxe = """<?xml version="1.0"?>
            <!DOCTYPE gpx [<!ENTITY xxe SYSTEM "file:///etc/passwd">]>
            <gpx version="1.1"><trk><trkseg><trkpt lat="&xxe;" lon="0"><time>2026-01-01T10:00:00Z</time></trkpt></trkseg></trk></gpx>
        """.trimIndent()
        val laughs = """<?xml version="1.0"?>
            <!DOCTYPE lolz [<!ENTITY a "xxxxxxxxxx"><!ENTITY b "&a;&a;&a;&a;&a;&a;&a;&a;&a;&a;">
            <!ENTITY c "&b;&b;&b;&b;&b;&b;&b;&b;&b;&b;"><!ENTITY d "&c;&c;&c;&c;&c;&c;&c;&c;&c;&c;">]>
            <gpx version="1.1"><trk><trkseg><trkpt lat="0" lon="0"><time>&d;</time></trkpt></trkseg></trk></gpx>
        """.trimIndent()
        parseUnderContract(xxe.toByteArray(), "xxe")
        parseUnderContract(laughs.toByteArray(), "billion laughs")
    }

    @Test
    fun `deeply nested xml is a typed error never a stack overflow`() {
        val depth = 20_000
        val nested = "<n>".repeat(depth) + "</n>".repeat(depth)
        val payload = minimalGpx().replace("</trkseg>", "<extensions>$nested</extensions></trkseg>")
        parseUnderContract(payload.toByteArray(), "depth=$depth")
    }

    @Test
    fun `extreme coordinate and extension values never crash the parser`() {
        val extremes = listOf("1e309", "-1e309", "NaN", "Infinity", "999999999999999999999", "-0.0", "90.0000001")
        for (extreme in extremes) {
            val doc = minimalGpx()
                .replace("lat=\"0.0\"", "lat=\"$extreme\"")
                .replace("lon=\"0.0\"", "lon=\"1e309\"")
                .replace("<ele>10</ele>", "<ele>$extreme</ele>")
                .replace("<hr>150</hr>", "<hr>$extreme</hr>")
            parseUnderContract(doc.toByteArray(), "extreme=$extreme")
        }
    }

    @Test
    fun `many trackpoints parse under contract`() {
        val base = java.time.Instant.parse("2026-01-01T10:00:00Z")
        val points = (0 until 10_000).joinToString("") { i ->
            """<trkpt lat="0.0" lon="0.0"><time>${base.plusSeconds(i.toLong())}</time></trkpt>"""
        }
        val doc = """<?xml version="1.0" encoding="UTF-8"?>
            <gpx version="1.1" creator="fuzz" xmlns="http://www.topografix.com/GPX/1/1">
            <trk><trkseg>$points</trkseg></trk></gpx>
        """.trimIndent()

        val activity = parser.parse(doc.toByteArray())

        assertThat(activity.samples).hasSize(10_000)
    }

    @Test
    fun `parsing the same mutated input twice is deterministic`() {
        for (seed in 1..40) {
            val base = fixture(fixtures[seed % fixtures.size])
            val mutation = mutate(base, seed)
            val first = runCatching { parser.parse(mutation) }
            val second = runCatching { parser.parse(mutation) }
            check(first.exceptionOrNull()?.javaClass == second.exceptionOrNull()?.javaClass) {
                "Parser divergiu entre duas execuções idênticas (seed=$seed)"
            }
        }
    }

    private fun parseUnderContract(bytes: ByteArray, repro: String) {
        try {
            parser.parse(bytes)
        } catch (expected: GpxParseException) {
            check(expected.message?.startsWith("GPX:") == true) {
                "GpxParseException sem prefixo na mensagem ($repro): ${expected.message}"
            }
        } catch (other: Throwable) {
            throw AssertionError(
                "Parser escapou da superfície de erro tipada ($repro, bytes=${bytes.size}): " +
                    "${other.javaClass.simpleName}: ${other.message}",
                other,
            )
        }
    }

    private fun mutate(base: ByteArray, seed: Int): ByteArray {
        val random = Random(seed)
        var bytes = base.copyOf()
        if (random.nextBoolean()) {
            bytes = bytes.copyOf(random.nextInt(bytes.size + 1))
        }
        if (bytes.isEmpty()) return bytes
        when (random.nextInt(6)) {
            0 -> repeat(random.nextInt(1, 33)) { index ->
                val offset = random.nextInt(bytes.size)
                bytes[offset] = (bytes[offset].toInt() xor (1 shl random.nextInt(8))).toByte()
            }

            1 -> repeat(random.nextInt(1, 17)) {
                bytes[random.nextInt(bytes.size)] = random.nextInt(256).toByte()
            }

            2 -> bytes += ByteArray(random.nextInt(1, 65)).also(random::nextBytes)

            3 -> {
                val from = random.nextInt(bytes.size)
                val length = random.nextInt(1, 65).coerceAtMost(bytes.size - from)
                bytes += bytes.copyOfRange(from, from + length)
            }

            4 -> {
                val from = random.nextInt(bytes.size)
                val length = random.nextInt(1, 65).coerceAtLeast(1).coerceAtMost(bytes.size - from)
                repeat(length) { bytes[from + it] = 0 }
            }

            else -> {
                val text = bytes.toString(Charsets.UTF_8)
                val extremes = listOf("NaN", "1e309", "-9999999999999999999", "Infinity")
                val number = Regex("""\d{3,}""").find(text) ?: return bytes
                bytes = text.replaceRange(number.range, extremes[random.nextInt(extremes.size)]).toByteArray()
            }
        }
        return bytes
    }

    private fun minimalGpx(): String = """<?xml version="1.0" encoding="UTF-8"?>
        <gpx version="1.1" creator="fuzz-seed" xmlns="http://www.topografix.com/GPX/1/1">
        <trk><trkseg>
        <trkpt lat="0.0" lon="0.0"><ele>10</ele><time>2026-01-01T10:00:00Z</time><extensions><hr>150</hr></extensions></trkpt>
        <trkpt lat="0.001" lon="0.001"><ele>11</ele><time>2026-01-01T10:02:00Z</time><extensions><hr>155</hr></extensions></trkpt>
        </trkseg></trk></gpx>
        """

    private fun fixture(name: String): ByteArray =
        checkNotNull(javaClass.getResourceAsStream("/gpx/$name")) { "Missing test fixture $name" }
            .use { it.readBytes() }

    private companion object {
        const val GARBAGE_SEED = 42
    }
}
