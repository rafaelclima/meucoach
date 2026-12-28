package com.meucoach.app.ui.activities

import com.meucoach.core.data.db.entity.ImportJobStatus
import com.meucoach.core.data.repository.ImportJobSummary
import com.meucoach.core.model.ActivitySource
import com.meucoach.core.model.ActivitySummary
import com.meucoach.core.model.Distance
import com.meucoach.core.model.Pace
import com.meucoach.core.model.Sport
import org.assertj.core.api.Assertions.assertThat
import org.junit.Test
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId

class ActivityFormattersTest {
    @Test
    fun `formats distance with brazilian decimal separator`() {
        assertThat(formatDistance(Distance(5_106.0))).isEqualTo("5,11")
        assertThat(formatDistance(Distance(3_030.0))).isEqualTo("3,03")
    }

    @Test
    fun `compatibility wrappers delegate to the shared formatting`() {
        val instant = Instant.parse("2026-10-24T08:17:10Z")
        val zone = ZoneId.of("America/Sao_Paulo")
        val run = activity(
            id = "run",
            startTime = "2026-10-24T08:17:10Z",
            sport = Sport.RUNNING,
            pace = Pace.of(minutes = 7, seconds = 0),
        )

        assertThat(formatDistance(Distance(5_106.0)))
            .isEqualTo(com.meucoach.app.ui.common.formatDistance(Distance(5_106.0)))
        assertThat(formatDuration(3_723))
            .isEqualTo(com.meucoach.app.ui.common.formatDuration(3_723))
        assertThat(formatTotalDuration(3_900))
            .isEqualTo(com.meucoach.app.ui.common.formatTotalDuration(3_900))
        assertThat(formatDateTime(instant, zone))
            .isEqualTo(com.meucoach.app.ui.common.formatDateTime(instant, zone))
        assertThat(formatDayOfMonth(instant, zone))
            .isEqualTo(com.meucoach.app.ui.common.formatDayOfMonth(instant, zone))
        assertThat(formatWeekdayShort(instant, zone))
            .isEqualTo(com.meucoach.app.ui.common.formatWeekdayShort(instant, zone))
        assertThat(formatMonthShort(instant, zone))
            .isEqualTo(com.meucoach.app.ui.common.formatMonthShort(instant, zone))
        assertThat(formatTimeOfDay(instant, zone))
            .isEqualTo(com.meucoach.app.ui.common.formatTimeOfDay(instant, zone))
        assertThat(formatMonthYear(YearMonth.of(2026, 12)))
            .isEqualTo(com.meucoach.app.ui.common.formatMonthYear(YearMonth.of(2026, 12)))
        assertThat(formatMonthDistance(8_500.0))
            .isEqualTo(com.meucoach.app.ui.common.formatMonthDistance(8_500.0))
        assertThat(runCountLabel(2)).isEqualTo(com.meucoach.app.ui.common.runCountLabel(2))
        assertThat(activityRowTitle(run, zone))
            .isEqualTo(com.meucoach.app.ui.common.activityRowTitle(run, zone))
        assertThat(activityMetricsLabel(run))
            .isEqualTo(com.meucoach.app.ui.common.activityMetricsLabel(run))
        assertThat(activityRowDescription(run, zone, linked = true))
            .isEqualTo(com.meucoach.app.ui.common.activityRowDescription(run, zone, linked = true))
        assertThat(activitySecondaryLabel(run, zone))
            .isEqualTo(com.meucoach.app.ui.common.activitySecondaryLabel(run, zone))
        assertThat(activityPaceValue(run))
            .isEqualTo(com.meucoach.app.ui.common.activityPaceValue(run))
        assertThat(sportLabel(Sport.TREADMILL))
            .isEqualTo(com.meucoach.app.ui.common.sportLabel(Sport.TREADMILL))
        assertThat(sourceLabel(ActivitySource.HEALTH_CONNECT))
            .isEqualTo(com.meucoach.app.ui.common.sourceLabel(ActivitySource.HEALTH_CONNECT))
        assertThat(heartRateLabel(150, 170))
            .isEqualTo(com.meucoach.app.ui.common.heartRateLabel(150, 170))
        assertThat(paceLabel(Pace.of(minutes = 7, seconds = 0)))
            .isEqualTo(com.meucoach.app.ui.common.paceLabel(Pace.of(minutes = 7, seconds = 0)))
        assertThat(sourcesLabel(listOf(ActivitySource.FIT, ActivitySource.GPX)))
            .isEqualTo(com.meucoach.app.ui.common.sourcesLabel(listOf(ActivitySource.FIT, ActivitySource.GPX)))
    }

    @Test
    fun `formats duration with and without hours`() {
        assertThat(formatDuration(1_859)).isEqualTo("30:59")
        assertThat(formatDuration(3_723)).isEqualTo("1:02:03")
        assertThat(formatDuration(5)).isEqualTo("0:05")
    }

    @Test
    fun `formats total duration in short human units`() {
        assertThat(formatTotalDuration(2_100)).isEqualTo("35 min")
        assertThat(formatTotalDuration(3_900)).isEqualTo("1 h 05 min")
        assertThat(formatTotalDuration(3_600)).isEqualTo("1 h 00 min")
        assertThat(formatTotalDuration(7_200)).isEqualTo("2 h 00 min")
        assertThat(formatTotalDuration(59)).isEqualTo("0 min")
        assertThat(formatTotalDuration(0)).isEqualTo("0 min")
    }

    @Test
    fun `formats date and time in the given zone`() {
        assertThat(
            formatDateTime(
                instant = Instant.parse("2026-10-24T08:17:10Z"),
                zoneId = ZoneId.of("America/Sao_Paulo"),
            ),
        ).isEqualTo("sáb, 24 out · 05:17")
    }

    @Test
    fun `formats month labels and totals`() {
        assertThat(formatMonthYear(YearMonth.of(2026, 12))).isEqualTo("Dezembro 2026")
        assertThat(formatMonthYear(YearMonth.of(2025, 1))).isEqualTo("Janeiro 2025")
        assertThat(formatMonthDistance(8_500.0)).isEqualTo("8,5")
        assertThat(formatMonthDistance(1_000.0)).isEqualTo("1,0")
        assertThat(runCountLabel(1)).isEqualTo("1 corrida")
        assertThat(runCountLabel(5)).isEqualTo("5 corridas")
    }

    @Test
    fun `formats the compact activity row`() {
        val run = activity(
            id = "run",
            startTime = "2026-10-24T08:17:10Z",
            sport = Sport.RUNNING,
            pace = Pace.of(minutes = 7, seconds = 0),
        )
        val walk = activity(
            id = "walk",
            startTime = "2026-10-24T08:17:10Z",
            sport = Sport.WALKING,
            pace = null,
        )

        assertThat(activityRowTitle(run, ZoneId.of("America/Sao_Paulo")))
            .isEqualTo("sáb, 24 out · 05:17")
        assertThat(activityRowTitle(walk, ZoneId.of("America/Sao_Paulo")))
            .isEqualTo("Caminhada · sáb, 24 out · 05:17")
        assertThat(activityMetricsLabel(run)).isEqualTo("5,00 km · 35:00 · 7:00/km")
        assertThat(activityMetricsLabel(walk)).isEqualTo("5,00 km · 35:00")
    }

    @Test
    fun `announces missing distance instead of a fake zero`() {
        val noDistance = activity(
            id = "indoor",
            startTime = "2026-10-24T08:17:10Z",
            sport = Sport.TREADMILL,
            pace = Pace.of(minutes = 7, seconds = 0),
            hasDistance = false,
        )

        assertThat(activityMetricsLabel(noDistance))
            .isEqualTo("Distância não informada · 35:00 · 7:00/km")
    }

    @Test
    fun `row description mentions only when the run is linked to the plan`() {
        val run = activity(
            id = "run",
            startTime = "2026-10-24T08:17:10Z",
            sport = Sport.RUNNING,
            pace = Pace.of(minutes = 7, seconds = 0),
        )
        val zone = ZoneId.of("America/Sao_Paulo")

        assertThat(activityRowDescription(run, zone, linked = false))
            .isEqualTo("sáb, 24 out · 05:17. 5,00 km · 35:00 · 7:00/km.")
        assertThat(activityRowDescription(run, zone, linked = true))
            .isEqualTo("sáb, 24 out · 05:17. 5,00 km · 35:00 · 7:00/km. Corrida vinculada ao plano.")
    }

    @Test
    fun `formats the row date block pieces`() {
        val zone = ZoneId.of("America/Sao_Paulo")
        val instant = Instant.parse("2026-10-24T08:17:10Z")

        assertThat(formatDayOfMonth(instant, zone)).isEqualTo("24")
        assertThat(formatWeekdayShort(instant, zone)).isEqualTo("SÁB")
        assertThat(formatMonthShort(instant, zone)).isEqualTo("OUT")
        assertThat(formatTimeOfDay(instant, zone)).isEqualTo("05:17")
        assertThat(formatDayOfMonth(Instant.parse("2026-12-02T10:00:00Z"), ZoneId.of("UTC")))
            .isEqualTo("02")
    }

    @Test
    fun `formats the row secondary line and pace`() {
        val run = activity(
            id = "run",
            startTime = "2026-10-24T08:17:10Z",
            sport = Sport.RUNNING,
            pace = Pace.of(minutes = 7, seconds = 0),
        )
        val walk = activity(
            id = "walk",
            startTime = "2026-10-24T08:17:10Z",
            sport = Sport.WALKING,
            pace = null,
        )
        val treadmill = activity(
            id = "treadmill",
            startTime = "2026-10-24T08:17:10Z",
            sport = Sport.TREADMILL,
            pace = Pace.of(minutes = 6, seconds = 30),
        )
        val zone = ZoneId.of("America/Sao_Paulo")

        assertThat(activitySecondaryLabel(run, zone)).isEqualTo("OUT · 05:17 · 35:00")
        assertThat(activitySecondaryLabel(walk, zone)).isEqualTo("CAMINHADA · OUT · 05:17 · 35:00")
        assertThat(activitySecondaryLabel(treadmill, zone)).isEqualTo("ESTEIRA · OUT · 05:17 · 35:00")
        assertThat(activityPaceValue(run)).isEqualTo("7:00 /km")
        assertThat(activityPaceValue(walk)).isEqualTo("—")
    }

    @Test
    fun `formats pace`() {
        assertThat(paceLabel(Pace.fromSecondsPerKm(364))).isEqualTo("6:04")
        assertThat(paceLabel(null)).isEqualTo("—")
    }

    @Test
    fun `maps sport and source labels`() {
        assertThat(sportLabel(Sport.RUNNING)).isEqualTo("Corrida")
        assertThat(sportLabel(Sport.TREADMILL)).isEqualTo("Esteira")
        assertThat(sportLabel(Sport.WALKING)).isEqualTo("Caminhada")
        assertThat(sportLabel(Sport.OTHER)).isEqualTo("Atividade")
        assertThat(sourceLabel(ActivitySource.FIT)).isEqualTo("FIT")
        assertThat(sourceLabel(ActivitySource.HEALTH_CONNECT)).isEqualTo("Health Connect")
    }

    @Test
    fun `formats heart rate variants`() {
        assertThat(heartRateLabel(150, 170)).isEqualTo("150/170")
        assertThat(heartRateLabel(150, null)).isEqualTo("150")
        assertThat(heartRateLabel(null, 170)).isEqualTo("máx 170")
        assertThat(heartRateLabel(null, null)).isNull()
    }

    @Test
    fun `describes import jobs`() {
        assertThat(importStatusLabel(ImportJobStatus.DONE)).isEqualTo("Importado")
        assertThat(importStatusLabel(ImportJobStatus.DUPLICATE)).isEqualTo("Duplicado")
        assertThat(importStatusLabel(ImportJobStatus.TRASH_CONFLICT)).isEqualTo("Na lixeira")
        assertThat(importStatusLabel(ImportJobStatus.FAILED)).isEqualTo("Falhou")
        assertThat(importJobDetail(job(ImportJobStatus.DONE, errorMessage = null)))
            .isEqualTo("Adicionado à biblioteca")
        assertThat(importJobDetail(job(ImportJobStatus.DUPLICATE, errorMessage = null)))
            .isEqualTo("Já fazia parte da biblioteca")
        assertThat(importJobDetail(job(ImportJobStatus.TRASH_CONFLICT, errorMessage = null)))
            .isEqualTo("Restaure a corrida em Dados e serviços antes de importar de novo")
        assertThat(importJobDetail(job(ImportJobStatus.FAILED, errorMessage = "Arquivo inválido")))
            .isEqualTo("Arquivo inválido")
        assertThat(importJobDetail(job(ImportJobStatus.FAILED, errorMessage = null)))
            .isEqualTo("Não foi possível importar")
    }

    @Test
    fun `flags only pending or failed import jobs as needing attention`() {
        assertThat(ImportJobStatus.QUEUED.needsAttention()).isTrue()
        assertThat(ImportJobStatus.PARSING.needsAttention()).isTrue()
        assertThat(ImportJobStatus.FAILED.needsAttention()).isTrue()
        assertThat(ImportJobStatus.TRASH_CONFLICT.needsAttention()).isTrue()
        assertThat(ImportJobStatus.DONE.needsAttention()).isFalse()
        assertThat(ImportJobStatus.DUPLICATE.needsAttention()).isFalse()
    }

    @Test
    fun `labels finished imports separately from duplicates`() {
        assertThat(finishedImportsLabel(doneCount = 1, duplicateCount = 0)).isEqualTo("1 importação concluída")
        assertThat(finishedImportsLabel(doneCount = 2, duplicateCount = 0)).isEqualTo("2 importações concluídas")
        assertThat(finishedImportsLabel(doneCount = 0, duplicateCount = 1)).isEqualTo("1 já importada")
        assertThat(finishedImportsLabel(doneCount = 0, duplicateCount = 3)).isEqualTo("3 já importadas")
        assertThat(finishedImportsLabel(doneCount = 2, duplicateCount = 1))
            .isEqualTo("2 importações concluídas · 1 já importada")
    }

    private fun activity(id: String, startTime: String, sport: Sport, pace: Pace?, hasDistance: Boolean = true) =
        ActivitySummary(
            id = id,
            source = ActivitySource.GPX,
            sport = sport,
            startTime = Instant.parse(startTime),
            durationSec = 2_100,
            distance = Distance(if (hasDistance) 5_000.0 else 0.0),
            averagePace = pace,
            zoneId = "UTC",
            hasDistance = hasDistance,
        )

    private fun job(status: ImportJobStatus, errorMessage: String?) = ImportJobSummary(
        id = "job-1",
        fileName = "corrida.fit",
        status = status,
        activityId = null,
        errorCode = null,
        errorMessage = errorMessage,
        createdAt = Instant.parse("2026-10-30T12:00:00Z"),
        finishedAt = null,
    )

    @Test
    fun `labels combined sources`() {
        assertThat(sourcesLabel(listOf(ActivitySource.FIT))).isEqualTo("FIT")
        assertThat(
            sourcesLabel(
                listOf(ActivitySource.FIT, ActivitySource.TCX, ActivitySource.GPX),
            ),
        ).isEqualTo("FIT · TCX · GPX")
    }
}
