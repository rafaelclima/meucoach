package com.meucoach.core.domain.replan

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

/** pt-BR wording shared by the persisted plan rationale (never raw ISO dates). */
internal object ReplanRationaleFormat {
    private val PT_BR: Locale = Locale.forLanguageTag("pt-BR")
    private val DAY_MONTH: DateTimeFormatter = DateTimeFormatter.ofPattern("dd/MM", PT_BR)
    private val DAY_MONTH_YEAR: DateTimeFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy", PT_BR)

    fun movedSession(from: LocalDate, to: LocalDate): String {
        val includeYear = from.year != to.year
        return "Você moveu o treino de ${weekdayAndDate(from, includeYear)} para " +
            "${weekdayAndDate(to, includeYear)}, com a mesma duração. " +
            "O restante da semana foi reorganizado sem repor carga."
    }

    fun weekdayAndDate(date: LocalDate, includeYear: Boolean = false): String {
        val weekday = date.dayOfWeek.getDisplayName(TextStyle.FULL, PT_BR)
        val pattern = if (includeYear) DAY_MONTH_YEAR else DAY_MONTH
        return "$weekday (${date.format(pattern)})"
    }

    fun missedSession(date: LocalDate): String = "Você indicou o treino de ${weekdayAndDate(date)} como perdido. " +
        "O restante da semana foi reorganizado sem repor carga."
}
