package com.meucoach.core.domain.importer

import org.assertj.core.api.Assertions.assertThat
import org.junit.Test
import kotlin.random.Random

/**
 * Fuzz determinístico do parser CSV de métricas diárias (T-18 fatia 1).
 *
 * Contrato: devolve [DailyMetricsCsvResult] (linhas ruins viram erro de linha,
 * nunca descartam o arquivo) ou lança [IllegalArgumentException] para o
 * arquivo inteiro inválido (vazio/sem coluna de data). Qualquer outra
 * exceção escapando é bug do parser e falha com o seed de repro.
 */
class DailyMetricsCsvParserFuzzTest {
    private val parser = DailyMetricsCsvParser()

    @Test
    fun `mutations of a valid template never escape the contract`() {
        for (seed in 1..300) {
            parseUnderContract(mutate(SEED_CSV, seed), "seed=$seed")
        }
    }

    @Test
    fun `random garbage text never crashes the parser`() {
        val random = Random(GARBAGE_SEED)
        val alphabet = "abc0123,.-\n\r\t\"'/: \u0000\u00E9\u4E2D\uD83D\uDE00"
        for (round in 0 until 200) {
            val garbage = buildString(random.nextInt(1, 4_096)) {
                repeat(random.nextInt(1, 4_096)) { append(alphabet[random.nextInt(alphabet.length)]) }
            }
            parseUnderContract(garbage, "garbage round=$round")
        }
    }

    @Test
    fun `extreme numeric cells are row errors not crashes`() {
        val extremes = listOf("1e309", "-1e309", "NaN", "Infinity", "99999999999999999999999", "-5", "0", "100000")
        for (extreme in extremes) {
            val csv = "date,sleep_minutes,resting_heart_rate,hrv_rmssd,spo2\n" +
                "2026-01-01,$extreme,$extreme,$extreme,$extreme"
            val result = parser.parse(csv)
            // Linha única com valores fora das faixas do modelo: erro de linha, arquivo salvo.
            assertThat(result.errors).isNotEmpty()
            assertThat(result.metrics).isEmpty()
        }
    }

    @Test
    fun `structural abuse stays under contract`() {
        // Sem newline final, CRLF misturado, células a mais/a menos, aspas (o parser é split simples).
        parseUnderContract(SEED_CSV.trimEnd('\n'), "no trailing newline")
        parseUnderContract(SEED_CSV.replace("\n", "\r\n"), "crlf")
        parseUnderContract(SEED_CSV.replace("\n", "\r"), "cr only")
        parseUnderContract("date,sleep_minutes\n\"2026-01-01\",\"420\"", "quoted cells")
        parseUnderContract("date,sleep_minutes\n2026-01-01,420,extra,extra,extra", "extra cells")
        parseUnderContract("date,sleep_minutes\n2026-01-01", "missing cells")
        parseUnderContract("date,sleep_minutes\n,420", "empty date cell")
        parseUnderContract("\uFEFFdate,sleep_minutes\n2026-01-01,420", "bom")
        parseUnderContract("date,sleep_minutes\n\u0000,420", "nul byte in date")
        // Célula gigante de lixo numérico.
        parseUnderContract("date,sleep_minutes\n2026-01-01," + "9".repeat(100_000), "giant numeric cell")
    }

    @Test
    fun `thousands of duplicate rows complete and count duplicates`() {
        val rows = (0 until 5_000).joinToString("\n") { "2026-01-01,420,55,42.5,98" }
        val result = parser.parse("date,sleep_minutes,resting_heart_rate,hrv_rmssd,spo2\n$rows")

        assertThat(result.metrics).hasSize(1)
        assertThat(result.duplicateDates).isEqualTo(4_999)
        assertThat(result.errors).isEmpty()
    }

    @Test
    fun `parsing the same mutated input twice is deterministic`() {
        for (seed in 1..60) {
            val mutated = mutate(SEED_CSV, seed)
            val first = runCatching { parser.parse(mutated) }
            val second = runCatching { parser.parse(mutated) }
            check(first.exceptionOrNull()?.javaClass == second.exceptionOrNull()?.javaClass) {
                "Parser divergiu entre duas execuções idênticas (seed=$seed)"
            }
            check(first.getOrNull() == second.getOrNull()) {
                "Resultado divergiu entre duas execuções idênticas (seed=$seed)"
            }
        }
    }

    private fun parseUnderContract(text: String, repro: String) {
        try {
            parser.parse(text)
        } catch (expected: IllegalArgumentException) {
            // Arquivo inteiro inválido (vazio/sem coluna de data) é rejeição tipada válida.
            check(!expected.message.isNullOrBlank()) { "Exceção sem mensagem ($repro)" }
        } catch (other: Throwable) {
            throw AssertionError(
                "Parser escapou do contrato ($repro, chars=${text.length}): " +
                    "${other.javaClass.simpleName}: ${other.message}",
                other,
            )
        }
    }

    private fun mutate(base: String, seed: Int): String {
        val random = Random(seed)
        var text = base
        if (random.nextBoolean() && text.isNotEmpty()) {
            text = text.substring(0, random.nextInt(text.length + 1))
        }
        if (text.isEmpty()) return text
        return when (random.nextInt(6)) {
            0 -> buildString {
                append(text)
                repeat(random.nextInt(1, 33)) {
                    val index = random.nextInt(length)
                    replaceRange(index, index + 1, random.nextInt(0x300).toChar().toString())
                }
            }

            1 -> text + "\n" + "garbage,".repeat(random.nextInt(1, 20))

            2 -> {
                val lines = text.lines()
                val from = random.nextInt(lines.size)
                text.lines().toMutableList().apply { add(from, lines[random.nextInt(lines.size)]) }.joinToString("\n")
            }

            3 -> text.lines().filterIndexed { index, _ ->
                index != random.nextInt(text.lines().size)
            }.joinToString("\n")

            4 -> {
                val extremes = listOf("NaN", "1e309", "-9999999999999999999", "Infinity", "999999999999")
                val number = Regex("""\d{3,}""").find(text) ?: return text
                text.replaceRange(number.range, extremes[random.nextInt(extremes.size)])
            }

            else -> text.replace(",", random.nextInt(0x300).toChar().toString().repeat(random.nextInt(1, 4)))
        }
    }

    private companion object {
        const val GARBAGE_SEED = 42

        val SEED_CSV = """
            date,sleep_minutes,resting_heart_rate,hrv_rmssd,spo2
            2026-01-01,420,55,42.5,98
            2026-01-02,390,56,40.1,97
            02/01/2026,410,55,44.0,98
        """.trimIndent() + "\n"
    }
}
