package com.meucoach.app.importer

import com.meucoach.core.data.importer.ImportErrorCode
import com.meucoach.core.data.importer.ImportResult
import com.meucoach.core.model.ActivitySource
import org.assertj.core.api.Assertions.assertThat
import org.junit.Test

class ImportNotificationTest {
    @Test
    fun `failures without a job still explain themselves`() {
        val message = ImportNotification.failure(
            fileName = "corrida.gpx",
            message = ImportFailurePolicy.GIVE_UP_MESSAGE,
        )

        assertThat(message.title).isEqualTo("Não foi possível importar")
        assertThat(message.body)
            .isEqualTo("corrida.gpx: Não foi possível ler o arquivo. Importe o arquivo de novo.")
        assertThat(message.deepLink).isEqualTo("meucoach://activities")
    }

    @Test
    fun `opens the imported activity`() {
        val message = ImportNotification.message(
            ImportResult.Imported(
                jobId = "job-1",
                activityId = "activity-1",
                source = ActivitySource.FIT,
            ),
            fileName = "corrida.fit",
        )

        assertThat(message.title).isEqualTo("Corrida importada")
        assertThat(message.body).isEqualTo("corrida.fit. Toque para abrir.")
        assertThat(message.deepLink).isEqualTo("meucoach://activity/activity-1")
    }

    @Test
    fun `mentions replacement and the single warning`() {
        val message = ImportNotification.message(
            ImportResult.Imported(
                jobId = "job-1",
                activityId = "activity-1",
                source = ActivitySource.FIT,
                warnings = listOf("GPS: 2 pontos descartados"),
                replacedSource = ActivitySource.TCX,
            ),
            fileName = "corrida.fit",
        )

        assertThat(message.title).isEqualTo("Corrida importada")
        assertThat(message.body)
            .isEqualTo("corrida.fit · substituiu o arquivo TCX · GPS: 2 pontos descartados. Toque para abrir.")
    }

    @Test
    fun `shows the first warning and count when there are several`() {
        val message = ImportNotification.message(
            ImportResult.Imported(
                jobId = "job-1",
                activityId = "activity-1",
                source = ActivitySource.FIT,
                warnings = listOf(
                    "O arquivo não trouxe a identificação do relógio.",
                    "O arquivo tinha mais de uma sessão; só a primeira foi importada.",
                ),
            ),
            fileName = "corrida.fit",
        )

        assertThat(message.title).isEqualTo("Corrida importada")
        assertThat(message.body).isEqualTo(
            "corrida.fit · 2 avisos: O arquivo não trouxe a identificação do relógio. Toque para ver.",
        )
        assertThat(message.deepLink).isEqualTo("meucoach://activity/activity-1")
    }

    @Test
    fun `truncates a long warning so the notification stays compact`() {
        val warning = "A".repeat(120)
        val message = ImportNotification.message(
            ImportResult.Imported(
                jobId = "job-1",
                activityId = "activity-1",
                source = ActivitySource.FIT,
                warnings = listOf(warning),
            ),
            fileName = "corrida.fit",
        )

        assertThat(message.body).isEqualTo("corrida.fit · ${"A".repeat(79)}… Toque para abrir.")
    }

    @Test
    fun `imported run without warnings says only the file and tap action`() {
        val message = ImportNotification.message(
            ImportResult.Imported(
                jobId = "job-1",
                activityId = "activity-1",
                source = ActivitySource.GPX,
                warnings = emptyList(),
            ),
            fileName = "volta.gpx",
        )

        assertThat(message.body).isEqualTo("volta.gpx. Toque para abrir.")
        assertThat(message.body).doesNotContain("aviso")
    }

    @Test
    fun `restored activities say so`() {
        val message = ImportNotification.message(
            ImportResult.Imported(
                jobId = "job-1",
                activityId = "activity-1",
                source = ActivitySource.GPX,
                restored = true,
            ),
            fileName = "volta.gpx",
        )

        assertThat(message.title).isEqualTo("Corrida restaurada")
    }

    @Test
    fun `duplicates still open the stored activity`() {
        val message = ImportNotification.message(
            ImportResult.Duplicate(jobId = "job-1", activityId = "activity-9"),
            fileName = "corrida.fit",
        )

        assertThat(message.title).isEqualTo("Corrida já importada")
        assertThat(message.body).isEqualTo("corrida.fit já está no app. Toque para abrir.")
        assertThat(message.deepLink).isEqualTo("meucoach://activity/activity-9")
    }

    @Test
    fun `trash conflicts send the user to data and services`() {
        val message = ImportNotification.message(
            ImportResult.TrashConflict(jobId = "job-1", activityId = "activity-1"),
            fileName = "corrida.fit",
        )

        assertThat(message.title).isEqualTo("Corrida na lixeira")
        assertThat(message.body).isEqualTo(
            "corrida.fit já existe na lixeira. Restaure a corrida em Dados e serviços antes de importar de novo.",
        )
        assertThat(message.deepLink).isEqualTo("meucoach://data")
    }

    @Test
    fun `failures explain the reason and open the list`() {
        val message = ImportNotification.message(
            ImportResult.Failed(
                jobId = "job-1",
                code = ImportErrorCode.PARSE_ERROR,
                message = "Arquivo corrompido.",
            ),
            fileName = "quebrado.fit",
        )

        assertThat(message.title).isEqualTo("Não foi possível importar")
        assertThat(message.body).isEqualTo("quebrado.fit: Arquivo corrompido.")
        assertThat(message.deepLink).isEqualTo("meucoach://activities")
    }
}
