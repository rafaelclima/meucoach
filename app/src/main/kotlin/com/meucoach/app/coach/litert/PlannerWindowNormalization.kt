package com.meucoach.app.coach.litert

import com.meucoach.core.domain.coach.chat.CoachToolCall
import com.meucoach.core.domain.coach.gateway.GatewayPagination
import com.meucoach.core.domain.coach.gateway.HealthQuery
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * Deterministic normalization of planner activity windows, in two rules
 * measured on device (CL-09):
 *
 * 1. Quoted dates win: a window is widened outward until it covers every
 *    explicit date the question quotes (r32/C10: the planner windowed a
 *    single day, from=to=2026-12-20, for "20/12 vs 18/12?", so the 18/12
 *    comparator never reached the facts), and 2+ quoted dates also floor
 *    the page limit at twice the distinct-date count (r35/V5: limit=1
 *    returned only the newest run of a two-date comparison).
 * 2. Last-run questions unbound: without quoted dates, a question asking for
 *    the last run/workout/activity drops the planner window entirely (r35:
 *    C6/C12/T10/V4 windowed only the last 2–3 days for "última corrida",
 *    hiding the newest run and producing a false absence; the empty-search
 *    hint did not reliably recover). Relative-day questions ("ontem") keep
 *    their window: no last-run wording, no unbounding.
 * 3. Quoted dates also widen get_health and raise its page to cover the whole
 *    span (one row per day, newest first), so an older quoted day cannot fall
 *    beyond the page; `healthQueryFor` builds the deterministic fallback
 *    window used by the check-in/health guarantee.
 *
 * Only `from`/`to`/`limit` ever move; unbounded sides, already-correct windows
 * and paginated calls (cursor set, window normalized on the first page) pass
 * through untouched.
 */
internal object PlannerWindowNormalization {

    fun normalize(call: CoachToolCall, question: String, snapshotDate: String): CoachToolCall {
        val quoted = quotedDates(question, snapshotDate)
        if (quoted.isNotEmpty()) {
            return widenToQuotedDates(call, quoted)
        }
        if (!asksForLastRun(question)) return call
        return unboundWindow(call)
    }

    private fun widenToQuotedDates(call: CoachToolCall, quoted: List<LocalDate>): CoachToolCall {
        val quotedMin = quoted.min().toString()
        val quotedMax = quoted.max().toString()
        // 2+ distinct quoted dates need every compared run on the page:
        // floor at twice the distinct count (each date may hold more than
        // one run), capped at the gateway page maximum.
        val distinctDates = quoted.distinct().size
        val limitFloor = if (distinctDates >= 2) {
            (distinctDates * 2).coerceAtMost(GatewayPagination.MAX_LIMIT)
        } else {
            null
        }
        return when (call) {
            is CoachToolCall.SearchActivities -> widenSearch(call, quotedMin, quotedMax, limitFloor)
            is CoachToolCall.GetTrainingHistory -> widenHistory(call, quotedMin, quotedMax, limitFloor)
            is CoachToolCall.GetHealth -> widenHealth(call, quotedMin, quotedMax)
            else -> call
        }
    }

    private fun widenSearch(
        call: CoachToolCall.SearchActivities,
        quotedMin: String,
        quotedMax: String,
        limitFloor: Int?,
    ): CoachToolCall {
        val query = call.query
        if (query.cursor != null) return call
        val from = widenFrom(query.from, quotedMin)
        val to = widenTo(query.to, quotedMax)
        val limit = limitFloor?.let { floor -> maxOf(query.limit, floor) } ?: query.limit
        if (from == query.from && to == query.to && limit == query.limit) return call
        return call.copy(query = query.copy(from = from, to = to, limit = limit))
    }

    private fun widenHistory(
        call: CoachToolCall.GetTrainingHistory,
        quotedMin: String,
        quotedMax: String,
        limitFloor: Int?,
    ): CoachToolCall {
        val query = call.query
        if (query.cursor != null) return call
        val from = widenFrom(query.from, quotedMin)
        val to = widenTo(query.to, quotedMax)
        val limit = limitFloor?.let { floor -> maxOf(query.limit, floor) } ?: query.limit
        if (from == query.from && to == query.to && limit == query.limit) return call
        return call.copy(query = query.copy(from = from, to = to, limit = limit))
    }

    private fun widenHealth(call: CoachToolCall.GetHealth, quotedMin: String, quotedMax: String): CoachToolCall {
        val query = call.query
        if (query.cursor != null) return call
        // Health returns one row per day newest-first: bound an open side at
        // the quoted range and raise the page to cover the whole widened span
        // so an older quoted day cannot fall beyond the page (max limit cap).
        val from = widenFrom(query.from, quotedMin) ?: quotedMin
        val to = widenTo(query.to, quotedMax) ?: quotedMax
        val span = ChronoUnit.DAYS.between(LocalDate.parse(from), LocalDate.parse(to)).toInt() + 1
        val limit = maxOf(query.limit, span.coerceIn(1, GatewayPagination.MAX_LIMIT))
        if (from == query.from && to == query.to && limit == query.limit) return call
        return call.copy(query = query.copy(from = from, to = to, limit = limit))
    }

    /** Drops both bounds for last-run questions; a paginated call keeps its window. */
    private fun unboundWindow(call: CoachToolCall): CoachToolCall = when (call) {
        is CoachToolCall.SearchActivities -> {
            val query = call.query
            if (query.cursor != null || (query.from == null && query.to == null)) {
                call
            } else {
                call.copy(query = query.copy(from = null, to = null))
            }
        }

        is CoachToolCall.GetTrainingHistory -> {
            val query = call.query
            if (query.cursor != null || (query.from == null && query.to == null)) {
                call
            } else {
                call.copy(query = query.copy(from = null, to = null))
            }
        }

        else -> call
    }

    private fun asksForLastRun(question: String): Boolean {
        val lowered = question.lowercase()
        return LAST_RUN_PHRASES.any { lowered.contains(it) }
    }

    /**
     * Plan-intent wording ("treino de sábado", "próximo treino", "meu
     * plano"): the engine guarantees one get_plan consult for these even
     * when the planner skipped it (on device the planner variably flailed
     * into knowledge/search instead, and the speaker then claimed it had
     * no access to the workout the app itself prepared).
     */
    fun asksForPlan(question: String): Boolean {
        val lowered = question.lowercase()
        return PLAN_PHRASES.any { lowered.contains(it) }
    }

    /**
     * Health/check-in intent wording ("meu check-in", "como dormi", "meu
     * sono"): the engine guarantees one get_health consult for these even
     * when the planner skipped it, so the speaker never claims to lack the
     * check-in the user just saved.
     */
    fun asksForHealth(question: String): Boolean {
        val lowered = question.lowercase()
        return HEALTH_PHRASES.any { lowered.contains(it) }
    }

    /**
     * Deterministic get_health query for the fallback consult: quoted dates
     * bound the exact range; relative days ("hoje", "ontem", "anteontem")
     * bound that day; anything else asks for the last 7 days ending on the
     * snapshot date (enough for a check-in or recent sleep question).
     */
    fun healthQueryFor(question: String, snapshotDate: String): HealthQuery {
        val today = runCatching { LocalDate.parse(snapshotDate) }.getOrNull()
        val quoted = quotedDates(question, snapshotDate)
        if (quoted.isNotEmpty()) {
            val from = quoted.min()
            val to = quoted.max()
            val days = ChronoUnit.DAYS.between(from, to).toInt() + 1
            return HealthQuery(
                from = from.toString(),
                to = to.toString(),
                limit = days.coerceIn(1, GatewayPagination.MAX_LIMIT),
            )
        }
        if (today != null) {
            val lowered = question.lowercase()
            val namedDay = when {
                lowered.contains("anteontem") -> today.minusDays(2)
                lowered.contains("ontem") -> today.minusDays(1)
                lowered.contains("hoje") -> today
                else -> null
            }
            if (namedDay != null) {
                return HealthQuery(from = namedDay.toString(), to = namedDay.toString())
            }
            return HealthQuery(
                from = today.minusDays(6).toString(),
                to = today.toString(),
                limit = RECENT_HEALTH_DAYS,
            )
        }
        return HealthQuery(limit = RECENT_HEALTH_DAYS)
    }

    private fun widenFrom(from: String?, quotedMin: String): String? =
        if (from == null || from <= quotedMin) from else quotedMin

    private fun widenTo(to: String?, quotedMax: String): String? = if (to == null || to >= quotedMax) to else quotedMax

    /**
     * Explicit calendar dates quoted in the question ("20/12", "20/12/2026",
     * "20 de dezembro"): a yearless date more than a month ahead of the
     * snapshot date belongs to the previous year (a December race asked
     * about in January). Invalid mentions (31/02) are ignored.
     */
    private fun quotedDates(question: String, snapshotDate: String): List<LocalDate> {
        val today = runCatching { LocalDate.parse(snapshotDate) }.getOrNull()
        val dates = mutableListOf<LocalDate>()
        NUMERIC_QUOTED_DATE.findAll(question).forEach { match ->
            val resolved = resolveQuotedDate(match.groupValues[1], match.groupValues[2], match.groupValues[3], today)
            if (resolved != null) dates += resolved
        }
        TEXTUAL_QUOTED_DATE.findAll(question).forEach { match ->
            val month = QUOTED_MONTHS[match.groupValues[2].lowercase()]
            val resolved = if (month == null) {
                null
            } else {
                resolveQuotedDate(match.groupValues[1], month.toString(), match.groupValues[3], today)
            }
            if (resolved != null) dates += resolved
        }
        return dates
    }

    private fun resolveQuotedDate(dayText: String, monthText: String, yearText: String, today: LocalDate?): LocalDate? {
        val day = dayText.toIntOrNull() ?: return null
        val month = monthText.toIntOrNull() ?: return null
        val year = quotedYear(yearText, month, day, today) ?: return null
        return runCatching { LocalDate.of(year, month, day) }.getOrNull()
    }

    private fun quotedYear(yearText: String, month: Int, day: Int, today: LocalDate?): Int? = when (yearText.length) {
        4 -> yearText.toIntOrNull()

        2 -> yearText.toIntOrNull()?.let { TWO_DIGIT_YEAR_BASE + it }

        else -> today?.let { current ->
            val candidate = runCatching { LocalDate.of(current.year, month, day) }.getOrNull()
            when {
                candidate == null -> null
                candidate.isAfter(current.plusDays(YEAR_ROLLOVER_MARGIN_DAYS)) -> current.year - 1
                else -> current.year
            }
        }
    }

    /**
     * Last-run wording (accented and unaccented): "última corrida", "último
     * treino", "atividade mais recente" and kin. Deliberately specific: a
     * bare "última" does not unbound, and relative-day questions ("ontem")
     * never reach this rule.
     */
    private val LAST_RUN_PHRASES = listOf(
        "última corrida",
        "ultima corrida",
        "último treino",
        "ultimo treino",
        "última atividade",
        "ultima atividade",
        "última sessão",
        "ultima sessão",
        "última sessao",
        "ultima sessao",
        "mais recente",
    )

    /** Plan-intent phrases (accented and unaccented spellings), day-specific first. */
    private val PLAN_PHRASES = listOf(
        "treino de hoje",
        "treino de amanhã",
        "treino de amanha",
        "treino de sábado",
        "treino de sabado",
        "treino de domingo",
        "treino de segunda",
        "treino de terça",
        "treino de terca",
        "treino de quarta",
        "treino de quinta",
        "treino de sexta",
        "próximo treino",
        "proximo treino",
        "meu plano",
        "minha semana",
        "plano da semana",
        "como aplicar",
    )

    /** Health/check-in data-intent phrases (accented and unaccented spellings). */
    private val HEALTH_PHRASES = listOf(
        "check-in",
        "checkin",
        "check in",
        "como me sinto",
        "como estou me sentindo",
        "como eu estou me sentindo",
        "meu sono",
        "minha noite de sono",
        "quanto dormi",
        "como dormi",
        "horas de sono",
        "como foi meu sono",
        "como está meu sono",
        "como esta meu sono",
        "meu hrv",
        "minha hrv",
        "meu spo2",
        "minha spo2",
        "fc de repouso",
        "frequência cardíaca de repouso",
        "frequencia cardiaca de repouso",
        "histórico de saúde",
        "historico de saude",
    )

    private const val RECENT_HEALTH_DAYS = 7

    /** Numeric quoted dates: "20/12", "20/12/2026" (a 2-digit year is tolerated). */
    private val NUMERIC_QUOTED_DATE = Regex("""\b(\d{1,2})/(\d{1,2})(?:/(\d{4}|\d{2}))?\b""")

    /** Textual pt-BR quoted dates: "20 de dezembro", "20 de dezembro de 2026". */
    private val TEXTUAL_QUOTED_DATE = Regex("""(?i)\b(\d{1,2})\s+de\s+([a-zà-ÿ]+)(?:\s+de\s+(\d{4}))?\b""")

    /** pt-BR month names (accented and unaccented spellings) to month numbers. */
    private val QUOTED_MONTHS = mapOf(
        "janeiro" to 1,
        "fevereiro" to 2,
        "março" to 3,
        "marco" to 3,
        "abril" to 4,
        "maio" to 5,
        "junho" to 6,
        "julho" to 7,
        "agosto" to 8,
        "setembro" to 9,
        "outubro" to 10,
        "novembro" to 11,
        "dezembro" to 12,
    )

    /** A yearless quoted date this far ahead of today belongs to last year. */
    private const val YEAR_ROLLOVER_MARGIN_DAYS = 31L

    private const val TWO_DIGIT_YEAR_BASE = 2000
}
