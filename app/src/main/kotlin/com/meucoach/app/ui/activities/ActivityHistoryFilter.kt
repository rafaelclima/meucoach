package com.meucoach.app.ui.activities

import com.meucoach.core.model.ActivityModality
import com.meucoach.core.model.ActivitySource
import com.meucoach.core.model.ActivitySummary
import java.text.Normalizer
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Modality facet of the history filter; labels are pt-BR UI copy. */
enum class ActivityModalityFilter(val label: String) {
    ALL("Todas"),
    OUTDOOR("Rua"),
    TREADMILL("Esteira"),
    UNKNOWN("Não informada"),
    ;

    fun matches(modality: ActivityModality): Boolean = when (this) {
        ALL -> true
        OUTDOOR -> modality == ActivityModality.OUTDOOR
        TREADMILL -> modality == ActivityModality.TREADMILL
        UNKNOWN -> modality == ActivityModality.UNKNOWN
    }
}

/** Source facet; other canonical sources (Health Connect, manual) only appear under [ALL]. */
enum class ActivitySourceFilter(val label: String) {
    ALL("Todas"),
    FIT("FIT"),
    TCX("TCX"),
    GPX("GPX"),
    ;

    fun matches(source: ActivitySource): Boolean = when (this) {
        ALL -> true
        FIT -> source == ActivitySource.FIT
        TCX -> source == ActivitySource.TCX
        GPX -> source == ActivitySource.GPX
    }
}

/** Period facet relative to the profile's local today (DAD-09). */
enum class ActivityPeriodFilter(val label: String) {
    ALL("Todos"),
    THIS_MONTH("Este mês"),
    LAST_30_DAYS("30 dias"),
    LAST_90_DAYS("90 dias"),
}

data class ActivityHistoryFilter(
    val query: String = "",
    val modality: ActivityModalityFilter = ActivityModalityFilter.ALL,
    val source: ActivitySourceFilter = ActivitySourceFilter.ALL,
    val period: ActivityPeriodFilter = ActivityPeriodFilter.ALL,
) {
    /** True when the query has visible text or any facet is narrower than ALL. */
    val isActive: Boolean
        get() = query.isNotBlank() ||
            modality != ActivityModalityFilter.ALL ||
            source != ActivitySourceFilter.ALL ||
            period != ActivityPeriodFilter.ALL

    /** Active facet groups only (query excluded); drives the compact button badge. */
    val activeFacetCount: Int
        get() = listOf(
            modality != ActivityModalityFilter.ALL,
            source != ActivitySourceFilter.ALL,
            period != ActivityPeriodFilter.ALL,
        ).count { it }
}

/**
 * Filters the canonical activity list without reordering it: the repository
 * order is preserved and the UI groups by month afterwards.
 *
 * Period uses each activity's own local date (the same day/month shown in the
 * list and detail, DAD-09) against [today] in the profile zone. "Last N days"
 * is a closed window ending today (`today - (N - 1)` through today), so a
 * future-dated run from clock skew stays out of past windows; "This month"
 * compares the local [YearMonth]. [zoneId] is only the fallback when an
 * activity carries an unreadable zone id.
 */
fun filterActivities(
    activities: List<ActivitySummary>,
    filter: ActivityHistoryFilter,
    today: LocalDate,
    zoneId: ZoneId,
): List<ActivitySummary> {
    if (!filter.isActive) return activities
    val query = normalizeSearchText(filter.query)
    return activities.filter { activity ->
        val activityZone = activityZoneOrFallback(activity, zoneId)
        val date = activity.startTime.atZone(activityZone).toLocalDate()
        filter.modality.matches(activity.modality) &&
            filter.source.matches(activity.source) &&
            matchesPeriod(date, filter.period, today) &&
            (query.isEmpty() || matchesQuery(activity, activityZone, query))
    }
}

internal fun activityModalityLabel(modality: ActivityModality): String = when (modality) {
    ActivityModality.OUTDOOR -> "Rua"
    ActivityModality.TREADMILL -> "Esteira"
    ActivityModality.UNKNOWN -> "Não informada"
}

private fun matchesPeriod(date: LocalDate, period: ActivityPeriodFilter, today: LocalDate): Boolean = when (period) {
    ActivityPeriodFilter.ALL -> true
    ActivityPeriodFilter.THIS_MONTH -> YearMonth.from(date) == YearMonth.from(today)
    ActivityPeriodFilter.LAST_30_DAYS -> date in today.minusDays(LAST_30_DAYS_BACK)..today
    ActivityPeriodFilter.LAST_90_DAYS -> date in today.minusDays(LAST_90_DAYS_BACK)..today
}

private fun activityZoneOrFallback(activity: ActivitySummary, fallback: ZoneId): ZoneId =
    runCatching { ZoneId.of(activity.zoneId) }.getOrDefault(fallback)

private fun matchesQuery(activity: ActivitySummary, zoneId: ZoneId, normalizedQuery: String): Boolean =
    normalizeSearchText(searchableText(activity, zoneId)).contains(normalizedQuery)

private fun searchableText(activity: ActivitySummary, zoneId: ZoneId): String {
    val local = activity.startTime.atZone(zoneId)
    return buildString {
        append(local.format(SEARCH_DATE_FULL)).append(' ')
        append(local.format(SEARCH_DATE_SHORT)).append(' ')
        append(local.format(SEARCH_MONTH_YEAR)).append(' ')
        append(activityModalityLabel(activity.modality)).append(' ')
        append(sportLabel(activity.sport)).append(' ')
        activity.sources.forEach { source -> append(sourceLabel(source)).append(' ') }
    }
}

private fun normalizeSearchText(text: String): String {
    val lowercase = text.trim().lowercase(PT_BR)
    if (lowercase.isEmpty()) return ""
    val decomposed = Normalizer.normalize(lowercase, Normalizer.Form.NFD)
    return DIACRITICS.replace(decomposed, "")
}

private const val LAST_30_DAYS_BACK = 29L
private const val LAST_90_DAYS_BACK = 89L
private val PT_BR = Locale.forLanguageTag("pt-BR")
private val SEARCH_DATE_FULL = DateTimeFormatter.ofPattern("dd/MM/yyyy", PT_BR)
private val SEARCH_DATE_SHORT = DateTimeFormatter.ofPattern("dd/MM", PT_BR)
private val SEARCH_MONTH_YEAR = DateTimeFormatter.ofPattern("MMMM yyyy", PT_BR)
private val DIACRITICS = Regex("\\p{M}+")
