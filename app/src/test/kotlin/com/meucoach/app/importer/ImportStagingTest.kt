package com.meucoach.app.importer

import android.content.Context
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ImportStagingTest {
    private lateinit var context: Context
    private lateinit var staging: ImportStaging

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        File(context.filesDir, ImportStaging.RELATIVE_DIR).deleteRecursively()
        staging = ImportStaging(context)
    }

    @After
    fun tearDown() {
        File(context.filesDir, ImportStaging.RELATIVE_DIR).deleteRecursively()
    }

    @Test
    fun `copies a file into private storage and reads it back`() {
        runBlocking {
            val source = sourceFile("corrida.fit", byteArrayOf(1, 2, 3))

            val staged = staging.stage(Uri.fromFile(source))

            assertThat(staged.relativePath).startsWith("${ImportStaging.RELATIVE_DIR}/")
            assertThat(staged.displayName).isEqualTo("corrida.fit")
            assertThat(staged.mime).isNull()
            assertThat(staged.sizeBytes).isEqualTo(3)
            assertThat(staging.read(staged.relativePath)).containsExactly(1, 2, 3)
            assertThat(File(context.filesDir, staged.relativePath)).exists()
        }
    }

    @Test
    fun `deletes the staged copy`() {
        runBlocking {
            val staged = staging.stage(Uri.fromFile(sourceFile("corrida.gpx", byteArrayOf(9))))

            assertThat(staging.delete(staged.relativePath)).isTrue()
            assertThat(File(context.filesDir, staged.relativePath)).doesNotExist()
            assertThat(staging.delete(staged.relativePath)).isFalse()
        }
    }

    @Test
    fun `rejects files above the configured limit`() {
        val limited = ImportStaging(context, maxBytes = 2)

        assertThatThrownBy {
            runBlocking { limited.stage(Uri.fromFile(sourceFile("grande.fit", byteArrayOf(1, 2, 3)))) }
        }
            .isInstanceOf(ImportStagingException::class.java)
            .hasMessageContaining("2 bytes")
    }

    @Test
    fun `rejects empty files`() {
        assertThatThrownBy {
            runBlocking { staging.stage(Uri.fromFile(sourceFile("vazio.fit", ByteArray(0)))) }
        }
            .isInstanceOf(ImportStagingException::class.java)
            .hasMessageContaining("vazio")
    }

    @Test
    fun `rejects paths outside the imports directory`() {
        assertThatThrownBy {
            runBlocking { staging.read("../meucoach.db") }
        }
            .isInstanceOf(ImportStagingException::class.java)
            .hasMessageContaining("inválido")
    }

    // ADR 0104 fatia A: ZIP expansion at the staging edge.

    @Test
    fun `expands zip activity entries and deletes the zip`() {
        runBlocking {
            val zipBytes = zipBytes(
                "activities/run1.fit" to byteArrayOf(1, 2, 3),
                "run2.TCX" to byteArrayOf(4, 5),
                "notes/readme.txt" to byteArrayOf(9),
                "GPX/run3.gpx" to byteArrayOf(6),
            )
            val stagedZip = staging.stage(Uri.fromFile(sourceFile("export.zip", zipBytes)))

            assertThat(staging.isZip(stagedZip)).isTrue()
            val expansion = staging.expandZip(stagedZip)

            assertThat(expansion.failures).isEmpty()
            assertThat(expansion.stagedFiles.map { it.displayName })
                .containsExactlyInAnyOrder("run1.fit", "run2.TCX", "run3.gpx")
            val byName = expansion.stagedFiles.associateBy { it.displayName }
            assertThat(staging.read(byName.getValue("run1.fit").relativePath)).containsExactly(1, 2, 3)
            assertThat(staging.read(byName.getValue("run3.gpx").relativePath)).containsExactly(6)
            assertThat(File(context.filesDir, stagedZip.relativePath)).doesNotExist()
        }
    }

    @Test
    fun `expands gzipped fit entries from strava style exports`() {
        runBlocking {
            val zipBytes = zipBytes("activities/run.fit.gz" to gzipBytes(byteArrayOf(7, 7, 7)))
            val stagedZip = staging.stage(Uri.fromFile(sourceFile("strava.zip", zipBytes)))

            val expansion = staging.expandZip(stagedZip)

            assertThat(expansion.failures).isEmpty()
            assertThat(expansion.stagedFiles.single().displayName).isEqualTo("run.fit")
            assertThat(staging.read(expansion.stagedFiles.single().relativePath)).containsExactly(7, 7, 7)
        }
    }

    @Test
    fun `corrupt zip reports one named failure and stages nothing`() {
        runBlocking {
            val stagedZip = staging.stage(
                Uri.fromFile(sourceFile("quebrado.zip", byteArrayOf(0x50, 0x4B, 3, 4, 9, 9, 9, 9))),
            )

            val expansion = staging.expandZip(stagedZip)

            assertThat(expansion.stagedFiles).isEmpty()
            assertThat(expansion.failures).hasSize(1)
            assertThat(expansion.failures.single().fileName).isEqualTo("quebrado.zip")
            assertThat(expansion.failures.single().message).contains("ZIP")
            assertThat(File(context.filesDir, stagedZip.relativePath)).doesNotExist()
        }
    }

    @Test
    fun `zip without activities reports the missing runs failure`() {
        runBlocking {
            val zipBytes = zipBytes("notes/readme.txt" to byteArrayOf(1))
            val stagedZip = staging.stage(Uri.fromFile(sourceFile("vazio.zip", zipBytes)))

            val expansion = staging.expandZip(stagedZip)

            assertThat(expansion.stagedFiles).isEmpty()
            assertThat(expansion.failures).hasSize(1)
            assertThat(expansion.failures.single().message).contains("Nenhuma corrida")
        }
    }

    @Test
    fun `an empty entry fails alone while the others expand`() {
        runBlocking {
            val zipBytes = zipBytes(
                "empty.fit" to ByteArray(0),
                "ok.fit" to byteArrayOf(1),
            )
            val stagedZip = staging.stage(Uri.fromFile(sourceFile("misto.zip", zipBytes)))

            val expansion = staging.expandZip(stagedZip)

            assertThat(expansion.stagedFiles.map { it.displayName }).containsExactly("ok.fit")
            assertThat(expansion.failures).hasSize(1)
            assertThat(expansion.failures.single().fileName).isEqualTo("empty.fit")
        }
    }

    private fun zipBytes(vararg entries: Pair<String, ByteArray>): ByteArray {
        val out = java.io.ByteArrayOutputStream()
        java.util.zip.ZipOutputStream(out).use { zip ->
            entries.forEach { (name, bytes) ->
                zip.putNextEntry(java.util.zip.ZipEntry(name))
                zip.write(bytes)
                zip.closeEntry()
            }
        }
        return out.toByteArray()
    }

    private fun gzipBytes(bytes: ByteArray): ByteArray {
        val out = java.io.ByteArrayOutputStream()
        java.util.zip.GZIPOutputStream(out).use { it.write(bytes) }
        return out.toByteArray()
    }

    private fun sourceFile(name: String, bytes: ByteArray): File = File(context.cacheDir, name).apply {
        parentFile?.mkdirs()
        writeBytes(bytes)
    }
}
