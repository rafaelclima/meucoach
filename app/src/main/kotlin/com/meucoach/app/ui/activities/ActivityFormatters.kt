package com.meucoach.app.ui.activities

import com.meucoach.core.data.db.entity.ImportJobStatus
import com.meucoach.core.data.repository.ImportJobSummary
import com.meucoach.core.model.ActivitySource
import com.meucoach.core.model.ActivitySummary
import com.meucoach.core.model.Distance
import com.meucoach.core.model.Pace
import com.meucoach.core.model.Sport
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId
import com.meucoach.app.ui.common.activityMetricsLabel as commonActivityMetricsLabel
import com.meucoach.app.ui.common.activityPaceValue as commonActivityPaceValue
import com.meucoach.app.ui.common.activityRowDescription as commonActivityRowDescription
import com.meucoach.app.ui.common.activityRowTitle as commonActivityRowTitle
import com.meucoach.app.ui.common.activitySecondaryLabel as commonActivitySecondaryLabel
import com.meucoach.app.ui.common.formatDateTime as commonFormatDateTime
import com.meucoach.app.ui.common.formatDayOfMonth as commonFormatDayOfMonth
import com.meucoach.app.ui.common.formatDistance as commonFormatDistance
import com.meucoach.app.ui.common.formatDuration as commonFormatDuration
import com.meucoach.app.ui.common.formatMonthDistance as commonFormatMonthDistance
import com.meucoach.app.ui.common.formatMonthShort as commonFormatMonthShort
import com.meucoach.app.ui.common.formatMonthYear as commonFormatMonthYear
import com.meucoach.app.ui.common.formatTimeOfDay as commonFormatTimeOfDay
import com.meucoach.app.ui.common.formatTotalDuration as commonFormatTotalDuration
import com.meucoach.app.ui.common.formatWeekdayShort as commonFormatWeekdayShort
import com.meucoach.app.ui.common.heartRateLabel as commonHeartRateLabel
import com.meucoach.app.ui.common.paceLabel as commonPaceLabel
import com.meucoach.app.ui.common.runCountLabel as commonRunCountLabel
import com.meucoach.app.ui.common.sourceLabel as commonSourceLabel
import com.meucoach.app.ui.common.sourcesLabel as commonSourcesLabel
import com.meucoach.app.ui.common.sportLabel as commonSportLabel

/** Compatibility wrapper for [com.meucoach.app.ui.common.formatDistance]. */
fun formatDistance(distance: Distance): String = commonFormatDistance(distance)

/** Compatibility wrapper for [com.meucoach.app.ui.common.formatDuration]. */
fun formatDuration(seconds: Int): String = commonFormatDuration(seconds)

/** Compatibility wrapper for [com.meucoach.app.ui.common.formatTotalDuration]. */
fun formatTotalDuration(seconds: Int): String = commonFormatTotalDuration(seconds)

/** Compatibility wrapper for [com.meucoach.app.ui.common.formatDateTime]. */
fun formatDateTime(instant: Instant, zoneId: ZoneId = ZoneId.systemDefault()): String =
    commonFormatDateTime(instant, zoneId)

/** Compatibility wrapper for [com.meucoach.app.ui.common.formatDayOfMonth]. */
fun formatDayOfMonth(instant: Instant, zoneId: ZoneId = ZoneId.systemDefault()): String =
    commonFormatDayOfMonth(instant, zoneId)

/** Compatibility wrapper for [com.meucoach.app.ui.common.formatWeekdayShort]. */
fun formatWeekdayShort(instant: Instant, zoneId: ZoneId = ZoneId.systemDefault()): String =
    commonFormatWeekdayShort(instant, zoneId)

/** Compatibility wrapper for [com.meucoach.app.ui.common.formatMonthShort]. */
fun formatMonthShort(instant: Instant, zoneId: ZoneId = ZoneId.systemDefault()): String =
    commonFormatMonthShort(instant, zoneId)

/** Compatibility wrapper for [com.meucoach.app.ui.common.formatTimeOfDay]. */
fun formatTimeOfDay(instant: Instant, zoneId: ZoneId = ZoneId.systemDefault()): String =
    commonFormatTimeOfDay(instant, zoneId)

/** Compatibility wrapper for [com.meucoach.app.ui.common.formatMonthYear]. */
fun formatMonthYear(month: YearMonth): String = commonFormatMonthYear(month)

/** Compatibility wrapper for [com.meucoach.app.ui.common.formatMonthDistance]. */
fun formatMonthDistance(meters: Double): String = commonFormatMonthDistance(meters)

/** Compatibility wrapper for [com.meucoach.app.ui.common.runCountLabel]. */
fun runCountLabel(count: Int): String = commonRunCountLabel(count)

/** Compatibility wrapper for [com.meucoach.app.ui.common.activityRowTitle]. */
fun activityRowTitle(activity: ActivitySummary, zoneId: ZoneId = ZoneId.systemDefault()): String =
    commonActivityRowTitle(activity, zoneId)

/** Compatibility wrapper for [com.meucoach.app.ui.common.activityMetricsLabel]. */
fun activityMetricsLabel(activity: ActivitySummary): String = commonActivityMetricsLabel(activity)

/** Compatibility wrapper for [com.meucoach.app.ui.common.activityRowDescription]. */
fun activityRowDescription(
    activity: ActivitySummary,
    zoneId: ZoneId = ZoneId.systemDefault(),
    linked: Boolean = false,
): String = commonActivityRowDescription(activity, zoneId, linked)

/** Compatibility wrapper for [com.meucoach.app.ui.common.activitySecondaryLabel]. */
fun activitySecondaryLabel(activity: ActivitySummary, zoneId: ZoneId = ZoneId.systemDefault()): String =
    commonActivitySecondaryLabel(activity, zoneId)

/** Compatibility wrapper for [com.meucoach.app.ui.common.activityPaceValue]. */
fun activityPaceValue(activity: ActivitySummary): String = commonActivityPaceValue(activity)

/** Compatibility wrapper for [com.meucoach.app.ui.common.sportLabel]. */
fun sportLabel(sport: Sport): String = commonSportLabel(sport)

/** Compatibility wrapper for [com.meucoach.app.ui.common.sourceLabel]. */
fun sourceLabel(source: ActivitySource): String = commonSourceLabel(source)

/** Compatibility wrapper for [com.meucoach.app.ui.common.heartRateLabel]. */
fun heartRateLabel(average: Int?, max: Int?): String? = commonHeartRateLabel(average, max)

/** Compatibility wrapper for [com.meucoach.app.ui.common.paceLabel]. */
fun paceLabel(pace: Pace?): String = commonPaceLabel(pace)

/** Compatibility wrapper for [com.meucoach.app.ui.common.sourcesLabel]. */
fun sourcesLabel(sources: List<ActivitySource>): String = commonSourcesLabel(sources)

fun importStatusLabel(status: ImportJobStatus): String = when (status) {
    ImportJobStatus.QUEUED -> "Na fila"
    ImportJobStatus.PARSING -> "Lendo"
    ImportJobStatus.DONE -> "Importado"
    ImportJobStatus.DUPLICATE -> "Duplicado"
    ImportJobStatus.TRASH_CONFLICT -> "Na lixeira"
    ImportJobStatus.FAILED -> "Falhou"
}

internal fun ImportJobStatus.needsAttention(): Boolean = when (this) {
    ImportJobStatus.QUEUED, ImportJobStatus.PARSING, ImportJobStatus.FAILED, ImportJobStatus.TRASH_CONFLICT -> true
    ImportJobStatus.DONE, ImportJobStatus.DUPLICATE -> false
}

internal fun finishedImportsLabel(doneCount: Int, duplicateCount: Int): String = buildList {
    if (doneCount > 0) {
        add(if (doneCount == 1) "1 importação concluída" else "$doneCount importações concluídas")
    }
    if (duplicateCount > 0) {
        add(if (duplicateCount == 1) "1 já importada" else "$duplicateCount já importadas")
    }
}.joinToString(" · ")

fun importJobDetail(job: ImportJobSummary): String = when (job.status) {
    ImportJobStatus.QUEUED -> "Aguardando processamento"
    ImportJobStatus.PARSING -> "Lendo o arquivo"
    ImportJobStatus.DONE -> "Adicionado à biblioteca"
    ImportJobStatus.DUPLICATE -> "Já fazia parte da biblioteca"
    ImportJobStatus.TRASH_CONFLICT -> "Restaure a corrida em Dados e serviços antes de importar de novo"
    ImportJobStatus.FAILED -> job.errorMessage ?: "Não foi possível importar"
}
