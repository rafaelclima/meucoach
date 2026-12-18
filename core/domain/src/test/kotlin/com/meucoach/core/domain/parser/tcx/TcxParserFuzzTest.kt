package com.meucoach.core.domain.parser.tcx

import org.assertj.core.api.Assertions.assertThat
import org.junit.Test
import kotlin.random.Random

/**
 * Fuzz determinístico do parser TCX (T-18 fatia 1), no mesmo molde do FIT.
 *
 * Contrato sob ataque: para QUALQUER entrada, o parser devolve um modelo ou
 * lança [TcxParseException]. Qualquer outra exceção — inclusive `Error`
 * (`StackOverflowError` de XML aninhado, `OutOfMemoryError` de expansão) —
 * escapando para o pipeline de import é bug e falha com repro (`seed`).
 */
class TcxParserFuzzTest {
    private val parser = TcxParser()

    private val fixtures = listOf(
        "Zepp20261008052132.tcx",
        "Zepp20261013052204.tcx",
        "Zepp20261016053227.tcx",
    )

    @Test
    fun `mutations of real fixtures never escape the typed error surface`() {
        for (seed in 1..60) {
            for (name in fixtures) {
                val mutation = mutate(fixture(name), seed)
                parseUnderContract(mutation, "fixture=$name seed=$seed")
            }
        }
    }

    @Test
    fun `random garbage never crashes the parser`() {
        val random = Random(GARBAGE_SEED)
        for (round in 0 until 150) {
            val garbage = ByteArray(random.nextInt(1, 8_192)).also(random::nextBytes)
            parseUnderContract(garbage, "garbage round=$round")
        }
    }

    @Test
    fun `empty truncated and encoding lying inputs are typed errors`() {
        parseUnderContract(ByteArray(0), "empty")
        val valid = minimalTcx().toByteArray()
        parseUnderContract(valid.copyOf(10), "truncated header")
        parseUnderContract(valid.copyOf(valid.size / 2), "truncated mid-document")
        // BOM UTF-16 sobre texto ASCII: o parser deve rejeitar, nunca decodificar errado em silêncio.
        parseUnderContract(byteArrayOf(0xFE.toByte(), 0xFF.toByte()) + valid, "utf16 bom over ascii")
        parseUnderContract(
            valid.toString(Charsets.ISO_8859_1).toByteArray(Charsets.UTF_16BE),
            "utf16be bytes, utf8 declaration",
        )
        parseUnderContract(
            minimalTcx().replace("encoding=\"UTF-8\"", "encoding=\"x-typo-encoding\"").toByteArray(),
            "unknown declared encoding",
        )
    }

    @Test
    fun `xxe and entity expansion payloads are typed errors`() {
        val xxe = """<?xml version="1.0"?>
            <!DOCTYPE TrainingCenterDatabase [<!ENTITY xxe SYSTEM "file:///etc/passwd">]>
            <TrainingCenterDatabase><Activities><Activity Sport="Running"><Id>&xxe;</Id></Activity></Activities></TrainingCenterDatabase>
        """.trimIndent()
        val laughs = """<?xml version="1.0"?>
            <!DOCTYPE lolz [<!ENTITY a "xxxxxxxxxx"><!ENTITY b "&a;&a;&a;&a;&a;&a;&a;&a;&a;&a;">
            <!ENTITY c "&b;&b;&b;&b;&b;&b;&b;&b;&b;&b;"><!ENTITY d "&c;&c;&c;&c;&c;&c;&c;&c;&c;&c;">]>
            <TrainingCenterDatabase><Activities><Activity Sport="Running"><Id>&d;</Id></Activity></Activities></TrainingCenterDatabase>
        """.trimIndent()
        parseUnderContract(xxe.toByteArray(), "xxe")
        parseUnderContract(laughs.toByteArray(), "billion laughs")
    }

    @Test
    fun `deeply nested xml is a typed error never a stack overflow`() {
        val depth = 20_000
        val nested = "<n>".repeat(depth) + "</n>".repeat(depth)
        val payload = minimalTcx().replace("<Creator>", "<Creator>$nested</Creator><Creator>")
        parseUnderContract(payload.toByteArray(), "depth=$depth")
    }

    @Test
    fun `extreme numeric fields never crash the parser`() {
        val extremes =
            listOf(
                "1e309",
                "-1e309",
                "NaN",
                "Infinity",
                "999999999999999999999999999",
                "-0.0",
                "0.0000001",
                "2147483648",
            )
        for (extreme in extremes) {
            val doc = minimalTcx()
                .replace("<TotalTimeSeconds>120</TotalTimeSeconds>", "<TotalTimeSeconds>$extreme</TotalTimeSeconds>")
                .replace("<DistanceMeters>1000</DistanceMeters>", "<DistanceMeters>$extreme</DistanceMeters>")
                .replace("<LatitudeDegrees>-23.0</LatitudeDegrees>", "<LatitudeDegrees>$extreme</LatitudeDegrees>")
                .replace("<Value>150</Value>", "<Value>$extreme</Value>")
            parseUnderContract(doc.toByteArray(), "extreme=$extreme")
        }
    }

    @Test
    fun `many trackpoints parse under contract`() {
        val base = java.time.Instant.parse("2026-01-01T10:00:00Z")
        val points = (0 until 10_000).joinToString("") { i ->
            val time = base.plusSeconds(i.toLong())
            "<Trackpoint><Time>$time</Time></Trackpoint>"
        }
        val doc = """<?xml version="1.0" encoding="UTF-8"?>
            <TrainingCenterDatabase xmlns="http://www.garmin.com/xmlschemas/TrainingCenterDatabase/v2">
            <Activities><Activity Sport="Running"><Id>2026-01-01T10:00:00Z</Id>
            <Lap StartTime="2026-01-01T10:00:00Z"><TotalTimeSeconds>10000</TotalTimeSeconds><DistanceMeters>2000</DistanceMeters>
            <Track>$points</Track></Lap></Activity></Activities></TrainingCenterDatabase>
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
        } catch (expected: TcxParseException) {
            check(expected.message?.startsWith("TCX:") == true) {
                "TcxParseException sem prefixo na mensagem ($repro): ${expected.message}"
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
                // Troca um número do documento por extremo textual (NaN/overflow/negativo gigante).
                val text = bytes.toString(Charsets.UTF_8)
                val extremes = listOf("NaN", "1e309", "-9999999999999999999", "Infinity")
                val number = Regex("""\d{3,}""").find(text) ?: return bytes
                bytes = text.replaceRange(number.range, extremes[random.nextInt(extremes.size)]).toByteArray()
            }
        }
        return bytes
    }

    private fun minimalTcx(): String = """<?xml version="1.0" encoding="UTF-8"?>
        <TrainingCenterDatabase xmlns="http://www.garmin.com/xmlschemas/TrainingCenterDatabase/v2">
        <Activities><Activity Sport="Running"><Id>2026-01-01T10:00:00Z</Id><Creator><Name>Fix</Name></Creator>
        <Lap StartTime="2026-01-01T10:00:00Z"><TotalTimeSeconds>120</TotalTimeSeconds><DistanceMeters>1000</DistanceMeters>
        <Track>
        <Trackpoint><Time>2026-01-01T10:00:00Z</Time><Position><LatitudeDegrees>-23.0</LatitudeDegrees><LongitudeDegrees>-46.0</LongitudeDegrees></Position><HeartRateBpm><Value>150</Value></HeartRateBpm></Trackpoint>
        <Trackpoint><Time>2026-01-01T10:02:00Z</Time><HeartRateBpm><Value>155</Value></HeartRateBpm></Trackpoint>
        </Track></Lap></Activity></Activities></TrainingCenterDatabase>
        """

    private fun fixture(name: String): ByteArray =
        checkNotNull(javaClass.getResourceAsStream("/tcx/$name")) { "Missing test fixture $name" }
            .use { it.readBytes() }

    private companion object {
        const val GARBAGE_SEED = 42
    }
}
