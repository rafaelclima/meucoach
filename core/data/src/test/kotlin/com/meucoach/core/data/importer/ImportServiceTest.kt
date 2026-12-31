package com.meucoach.core.data.importer

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.meucoach.core.data.db.MeuCoachDatabase
import com.meucoach.core.data.db.entity.ImportJobStatus
import com.meucoach.core.data.db.testJob
import com.meucoach.core.data.repository.ActivityRepository
import com.meucoach.core.domain.parser.fit.FitParser
import com.meucoach.core.domain.parser.fit.FitWarningCode
import com.meucoach.core.model.ActivitySource
import kotlinx.coroutines.runBlocking
import org.assertj.core.api.Assertions.assertThat
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ImportServiceTest {
    private lateinit var context: Context
    private lateinit var database: MeuCoachDatabase
    private lateinit var repository: ActivityRepository
    private lateinit var service: ImportService
    private val fixedClock = Clock.fixed(Instant.parse("2026-10-30T12:00:00Z"), ZoneOffset.UTC)
    private var nextActivityId = 0
    private var nextJobId = 0

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        database =
            Room
                .inMemoryDatabaseBuilder(context, MeuCoachDatabase::class.java)
                .allowMainThreadQueries()
                .build()
        repository =
            ActivityRepository(
                database = database,
                clock = fixedClock,
                zoneId = ZoneId.of("America/Sao_Paulo"),
                idGenerator = { "activity-${++nextActivityId}" },
            )
        service =
            ImportService(
                database = database,
                repository = repository,
                clock = fixedClock,
                jobIdGenerator = { "job-${++nextJobId}" },
            )
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun `imports a fit file and records a done job`() {
        runBlocking {
            val bytes = fixture("/fit/Zepp20261022195619.fit")

            val result = service.import(
                ImportRequest(
                    bytes = bytes,
                    fileName = "run.fit",
                    mime = "application/vnd.garmin.fit",
                    rawFilePath = "imports/run.fit",
                ),
            )

            assertThat(result).isInstanceOf(ImportResult.Imported::class.java)
            val imported = result as ImportResult.Imported
            assertThat(imported.source).isEqualTo(ActivitySource.FIT)
            assertThat(imported.activityId).isEqualTo("activity-1")
            assertThat(imported.jobId).isEqualTo("job-1")
            val job = database.importJobDao().findById(imported.jobId)
            assertThat(job?.status).isEqualTo(ImportJobStatus.DONE)
            assertThat(job?.activityId).isEqualTo("activity-1")
            assertThat(job?.parserVersion).isEqualTo(FitParser.PARSER_VERSION)
            assertThat(job?.sizeBytes).isEqualTo(bytes.size.toLong())
            assertThat(job?.sha256).isEqualTo(Sha256.hex(bytes))
            assertThat(repository.listActivitySummaries()).hasSize(1)
            val stored = repository.openActivity(imported.activityId)
            assertThat(stored?.rawFilePath).isEqualTo("imports/run.fit")
            assertThat(stored?.imported?.source).isEqualTo(ActivitySource.FIT)
            assertThat(imported.warnings).isEmpty()
            assertThat(stored?.importWarnings).isEmpty()
        }
    }

    @Test
    fun `maps every fit warning code to pt-br copy without codes or identifiers`() {
        val messages = FitWarningCode.entries.map(::fitWarningMessage)

        assertThat(messages).allSatisfy { message ->
            assertThat(message).isNotBlank
            assertThat(message).doesNotContain(":")
            assertThat(message).doesNotContain("_")
            FitWarningCode.entries.forEach { code ->
                assertThat(message).doesNotContain(code.name)
            }
        }
        assertThat(messages.distinct()).hasSize(FitWarningCode.entries.size)
        assertThat(fitWarningMessage(FitWarningCode.MISSING_FILE_ID))
            .isEqualTo("O arquivo não trouxe a identificação do relógio.")
        assertThat(fitWarningMessage(FitWarningCode.MULTIPLE_SESSIONS))
            .isEqualTo("O arquivo tinha mais de uma sessão; só a primeira foi importada.")
    }

    @Test
    fun `returns pt-br warnings and persists them on the activity`() {
        runBlocking {
            val bytes = fixture("/fit/Zepp20261022195619.fit") + byteArrayOf(0x7F)

            val result = service.import(
                ImportRequest(bytes = bytes, fileName = "run.fit", rawFilePath = "imports/run.fit"),
            ) as ImportResult.Imported

            assertThat(result.warnings)
                .containsExactly("O arquivo tinha dados extras no final; eles foram ignorados.")
            val stored = repository.openActivity(result.activityId)
            assertThat(stored?.importWarnings).isEqualTo(result.warnings)
        }
    }

    @Test
    fun `imports tcx and gpx files`() {
        runBlocking {
            val tcx = service.import(
                ImportRequest(fixture("/tcx/Zepp20261008052132.tcx"), "run.tcx"),
            )
            val gpx = service.import(
                ImportRequest(fixture("/gpx/synthetic-extensions.gpx"), "run.gpx"),
            )

            assertThat(tcx).isInstanceOf(ImportResult.Imported::class.java)
            assertThat(gpx).isInstanceOf(ImportResult.Imported::class.java)
            assertThat((tcx as ImportResult.Imported).source).isEqualTo(ActivitySource.TCX)
            assertThat((gpx as ImportResult.Imported).source).isEqualTo(ActivitySource.GPX)
            assertThat(tcx.warnings).isEmpty()
            assertThat(gpx.warnings).isEmpty()
            assertThat(repository.listActivitySummaries()).hasSize(2)
            assertThat(database.importJobDao().getAll()).allSatisfy {
                assertThat(it.status).isEqualTo(ImportJobStatus.DONE)
            }
        }
    }

    @Test
    fun `merges fit tcx and gpx of the same run into one activity`() {
        runBlocking {
            val start = Instant.parse("2026-10-24T08:17:10Z")
            val fit = service.import(
                ImportRequest(fixture("/fit/Zepp20261024051710.fit"), "run.fit"),
            ) as ImportResult.Imported
            val gpx = service.import(
                ImportRequest(gpx(start, durationSec = 1_859, distanceM = 5_106.0), "run.gpx"),
            )
            val tcx = service.import(
                ImportRequest(tcx(start, durationSec = 1_859, distanceM = 5_106.0), "run.tcx"),
            )

            assertThat(fit.source).isEqualTo(ActivitySource.FIT)
            assertThat(gpx).isInstanceOf(ImportResult.Duplicate::class.java)
            assertThat(tcx).isInstanceOf(ImportResult.Duplicate::class.java)
            assertThat((gpx as ImportResult.Duplicate).activityId).isEqualTo(fit.activityId)
            assertThat((tcx as ImportResult.Duplicate).activityId).isEqualTo(fit.activityId)
            assertThat(repository.listActivitySummaries()).hasSize(1)
            val stored = repository.openActivity(fit.activityId)
            assertThat(stored?.imported?.source).isEqualTo(ActivitySource.FIT)
            assertThat(stored?.alternates?.map { it.source })
                .containsExactlyInAnyOrder(ActivitySource.GPX, ActivitySource.TCX)
            assertThat(database.importJobDao().getAll().map { it.status })
                .containsExactlyInAnyOrder(
                    ImportJobStatus.DONE,
                    ImportJobStatus.DUPLICATE,
                    ImportJobStatus.DUPLICATE,
                )
        }
    }

    @Test
    fun `replaces tcx with fit when the richer format arrives later`() {
        runBlocking {
            val start = Instant.parse("2026-10-24T08:17:10Z")
            val tcx = service.import(
                ImportRequest(tcx(start, durationSec = 1_859, distanceM = 5_106.0), "run.tcx"),
            ) as ImportResult.Imported
            val fit = service.import(
                ImportRequest(fixture("/fit/Zepp20261024051710.fit"), "run.fit"),
            ) as ImportResult.Imported

            assertThat(tcx.source).isEqualTo(ActivitySource.TCX)
            assertThat(fit.source).isEqualTo(ActivitySource.FIT)
            assertThat(fit.replacedSource).isEqualTo(ActivitySource.TCX)
            assertThat(fit.activityId).isEqualTo(tcx.activityId)
            assertThat(repository.listActivitySummaries()).hasSize(1)
            val stored = repository.openActivity(fit.activityId)
            assertThat(stored?.imported?.source).isEqualTo(ActivitySource.FIT)
            assertThat(stored?.alternates?.single()?.source).isEqualTo(ActivitySource.TCX)
        }
    }

    @Test
    fun `duplicate file hash returns the existing activity and records a duplicate job`() {
        runBlocking {
            val bytes = fixture("/fit/Zepp20261022195619.fit")
            val request = ImportRequest(bytes, "run.fit")

            val first = service.import(request)
            val second = service.import(request)

            assertThat(first).isInstanceOf(ImportResult.Imported::class.java)
            assertThat(second).isInstanceOf(ImportResult.Duplicate::class.java)
            val existingId = (first as ImportResult.Imported).activityId
            assertThat((second as ImportResult.Duplicate).activityId).isEqualTo(existingId)
            assertThat(repository.listActivitySummaries()).hasSize(1)
            val jobs = database.importJobDao().getAll().sortedBy { it.id }
            assertThat(jobs.map { it.status })
                .containsExactly(ImportJobStatus.DONE, ImportJobStatus.DUPLICATE)
            assertThat(jobs.last().activityId).isEqualTo(existingId)
        }
    }

    @Test
    fun `detects fit by magic when the file has no extension`() {
        runBlocking {
            val result = service.import(
                ImportRequest(fixture("/fit/Zepp20261022195619.fit"), "upload"),
            )

            assertThat(result).isInstanceOf(ImportResult.Imported::class.java)
            assertThat((result as ImportResult.Imported).source).isEqualTo(ActivitySource.FIT)
        }
    }

    @Test
    fun `detects gpx by root element when the file has no extension`() {
        runBlocking {
            val result = service.import(
                ImportRequest(fixture("/gpx/synthetic-extensions.gpx"), "upload"),
            )

            assertThat(result).isInstanceOf(ImportResult.Imported::class.java)
            assertThat((result as ImportResult.Imported).source).isEqualTo(ActivitySource.GPX)
        }
    }

    @Test
    fun `rejects unsupported files and records a failed job`() {
        runBlocking {
            val result = service.import(
                ImportRequest("not a workout".toByteArray(), "notes.txt", "text/plain"),
            )

            assertThat(result).isInstanceOf(ImportResult.Failed::class.java)
            val failed = result as ImportResult.Failed
            assertThat(failed.code).isEqualTo(ImportErrorCode.UNSUPPORTED_FORMAT)
            assertThat(failed.message).contains("FIT")
            val job = database.importJobDao().findById(failed.jobId)
            assertThat(job?.status).isEqualTo(ImportJobStatus.FAILED)
            assertThat(job?.errorCode).isEqualTo(ImportErrorCode.UNSUPPORTED_FORMAT.name)
            assertThat(repository.listActivitySummaries()).isEmpty()
        }
    }

    @Test
    fun `malformed fit fails without persisting an activity`() {
        runBlocking {
            val result = service.import(
                ImportRequest("not a fit file".toByteArray(), "broken.fit"),
            )

            assertThat(result).isInstanceOf(ImportResult.Failed::class.java)
            val failed = result as ImportResult.Failed
            assertThat(failed.code).isEqualTo(ImportErrorCode.PARSE_ERROR)
            assertThat(failed.message).isNotBlank()
            val job = database.importJobDao().findById(failed.jobId)
            assertThat(job?.status).isEqualTo(ImportJobStatus.FAILED)
            assertThat(job?.errorCode).isEqualTo(ImportErrorCode.PARSE_ERROR.name)
            assertThat(repository.listActivitySummaries()).isEmpty()
        }
    }

    @Test
    fun `reimporting a file in the trash returns a conflict without restoring`() {
        runBlocking {
            val bytes = fixture("/fit/Zepp20261022195619.fit")
            val request = ImportRequest(
                bytes = bytes,
                fileName = "run.fit",
                mime = "application/vnd.garmin.fit",
                rawFilePath = "imports/run.fit",
            )
            val first = service.import(request) as ImportResult.Imported
            repository.deleteActivity(first.activityId)

            val second = service.import(request)

            assertThat(second).isInstanceOf(ImportResult.TrashConflict::class.java)
            assertThat((second as ImportResult.TrashConflict).activityId).isEqualTo(first.activityId)
            assertThat(repository.listActivitySummaries()).isEmpty()
            val job = database.importJobDao().findById(second.jobId)
            assertThat(job?.status).isEqualTo(ImportJobStatus.TRASH_CONFLICT)
            assertThat(job?.errorMessage).isEqualTo(
                "Corrida na lixeira. Restaure a corrida em Dados e serviços antes de importar de novo.",
            )
        }
    }

    @Test
    fun `reimporting another format of a trashed activity is a trash conflict`() {
        runBlocking {
            val start = Instant.parse("2026-10-24T08:17:10Z")
            val fit = service.import(
                ImportRequest(fixture("/fit/Zepp20261024051710.fit"), "run.fit"),
            ) as ImportResult.Imported
            repository.deleteActivity(fit.activityId)

            val tcx = service.import(
                ImportRequest(tcx(start, durationSec = 1_859, distanceM = 5_106.0), "run.tcx"),
            )

            assertThat(tcx).isInstanceOf(ImportResult.TrashConflict::class.java)
            assertThat((tcx as ImportResult.TrashConflict).activityId).isEqualTo(fit.activityId)
            assertThat(repository.listActivitySummaries()).isEmpty()
            assertThat(database.importJobDao().findById(tcx.jobId)?.status)
                .isEqualTo(ImportJobStatus.TRASH_CONFLICT)
        }
    }

    @Test
    fun `hashes bytes with sha256`() {
        assertThat(Sha256.hex("abc".toByteArray()))
            .isEqualTo("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad")
    }

    @Test
    fun `reports a failure instead of a queued job when the job cannot be written`() {
        runBlocking {
            database.importJobDao().insert(testJob(activityId = null))
            val colliding =
                ImportService(
                    database = database,
                    repository = repository,
                    clock = fixedClock,
                    jobIdGenerator = { "job-1" },
                )

            val result = colliding.import(
                ImportRequest(fixture("/fit/Zepp20261022195619.fit"), "run.fit"),
            )

            assertThat(result).isInstanceOf(ImportResult.Failed::class.java)
            assertThat((result as ImportResult.Failed).code).isEqualTo(ImportErrorCode.STORAGE_ERROR)
            assertThat(database.importJobDao().getAll()).hasSize(1)
            assertThat(database.importJobDao().findById("job-1")?.status).isEqualTo(ImportJobStatus.DONE)
            assertThat(repository.listActivitySummaries()).isEmpty()
        }
    }

    private fun fixture(path: String): ByteArray {
        val stream = checkNotNull(javaClass.getResourceAsStream(path)) {
            "Missing test fixture $path"
        }
        return stream.use { it.readBytes() }
    }

    private fun gpx(start: Instant, durationSec: Int, distanceM: Double): ByteArray {
        val end = start.plusSeconds(durationSec.toLong())
        val longitude = distanceM / METERS_PER_DEGREE_LONGITUDE
        return """
            <?xml version="1.0" encoding="UTF-8"?>
            <gpx version="1.1" creator="meucoach.test" xmlns="http://www.topografix.com/GPX/1/1">
              <trk>
                <type>running</type>
                <trkseg>
                  <trkpt lat="0.0" lon="-35.21"><time>$start</time></trkpt>
                  <trkpt lat="0.0" lon="${-35.21 + longitude}"><time>$end</time></trkpt>
                </trkseg>
              </trk>
            </gpx>
        """.trimIndent().toByteArray()
    }

    private fun tcx(start: Instant, durationSec: Int, distanceM: Double): ByteArray {
        val end = start.plusSeconds(durationSec.toLong())
        return """
            <?xml version="1.0" encoding="UTF-8"?>
            <TrainingCenterDatabase xmlns="http://www.garmin.com/xmlschemas/TrainingCenterDatabase/v2">
              <Activities>
                <Activity Sport="Running">
                  <Id>$start</Id>
                  <Lap StartTime="$start">
                    <TotalTimeSeconds>$durationSec</TotalTimeSeconds>
                    <DistanceMeters>$distanceM</DistanceMeters>
                    <Track>
                      <Trackpoint><Time>$start</Time></Trackpoint>
                      <Trackpoint><Time>$end</Time></Trackpoint>
                    </Track>
                  </Lap>
                </Activity>
              </Activities>
            </TrainingCenterDatabase>
        """.trimIndent().toByteArray()
    }

    private companion object {
        const val METERS_PER_DEGREE_LONGITUDE = 111_194.9
    }
}
