package com.meucoach.app.importer

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.meucoach.core.data.id.UuidV7
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayInputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.GZIPInputStream
import java.util.zip.ZipInputStream
import javax.inject.Inject

/**
 * Copies a picked or shared document into app-private storage before it is queued.
 *
 * The URI permission from the picker/share sheet is temporary, so the worker
 * cannot rely on it later. Files are stored under `files/imports` with a
 * generated name; the original display name is kept only in the import job.
 */
class ImportStaging internal constructor(
    context: Context,
    private val maxBytes: Long,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    @Inject
    constructor(@ApplicationContext context: Context) : this(context, MAX_IMPORT_BYTES, Dispatchers.IO)

    private val appContext = context.applicationContext
    private val resolver = appContext.contentResolver
    private val importsDir = File(appContext.filesDir, RELATIVE_DIR)

    suspend fun stage(uri: Uri): StagedImport = withContext(dispatcher) {
        val displayName = displayName(uri)
        val mime = runCatching { resolver.getType(uri) }.getOrNull()
        val extension = displayName
            .substringAfterLast('.', "")
            .lowercase()
            .filter { it.isLetterOrDigit() }
            .take(MAX_EXTENSION_LENGTH)
        val fileName = if (extension.isEmpty()) UuidV7.generate() else "${UuidV7.generate()}.$extension"
        val relativePath = "$RELATIVE_DIR/$fileName"
        val target = File(appContext.filesDir, relativePath)
        val part = File(appContext.filesDir, "$relativePath.part")
        target.parentFile?.mkdirs()

        try {
            val input = resolver.openInputStream(uri)
                ?: throw ImportStagingException("Não foi possível abrir o arquivo.")
            val size = input.use { source ->
                part.outputStream().use { output -> copyLimited(source, output) }
            }
            if (!part.renameTo(target)) {
                throw ImportStagingException("Não foi possível preparar o arquivo.")
            }
            StagedImport(
                relativePath = relativePath,
                displayName = displayName,
                mime = mime,
                sizeBytes = size,
            )
        } catch (error: ImportStagingException) {
            part.delete()
            throw error
        } catch (error: IOException) {
            part.delete()
            throw ImportStagingException("Não foi possível copiar o arquivo.", error)
        }
    }

    suspend fun read(relativePath: String): ByteArray = withContext(dispatcher) {
        resolve(relativePath).readBytes()
    }

    /** ADR 0104: ZIP containers are detected by magic bytes, never by name. */
    suspend fun isZip(staged: StagedImport): Boolean = withContext(dispatcher) {
        runCatching {
            resolve(staged.relativePath).inputStream().use { input ->
                val head = ByteArray(ZIP_MAGIC_BYTES)
                var read = 0
                while (read < head.size) {
                    val count = input.read(head, read, head.size - read)
                    if (count < 0) break
                    read += count
                }
                read == head.size &&
                    head[0] == ZIP_MAGIC_P &&
                    head[1] == ZIP_MAGIC_K &&
                    (
                        (head[2] == 3.toByte() && head[3] == 4.toByte()) ||
                            (head[2] == 5.toByte() && head[3] == 6.toByte()) ||
                            (head[2] == 7.toByte() && head[3] == 8.toByte())
                        )
            }
        }.getOrDefault(false)
    }

    /**
     * ADR 0104 fatia A: expands a staged ZIP into one staged file per activity
     * entry (FIT/TCX/GPX, `.gz`-wrapped included), flattening folders. Every
     * entry goes through the same size/empty guards as a picked file; a bad
     * entry fails alone. The ZIP copy is always deleted afterwards.
     */
    suspend fun expandZip(staged: StagedImport): ZipExpansion = withContext(dispatcher) {
        val expanded = mutableListOf<StagedImport>()
        val failures = mutableListOf<ImportEnqueueFailure>()
        val zipFile = resolve(staged.relativePath)
        try {
            ZipInputStream(ByteArrayInputStream(zipFile.readBytes())).use { input ->
                var entriesSeen = 0
                var entry = input.nextEntry
                while (entry != null) {
                    val segment = entry.name.substringAfterLast('/').substringAfterLast('\\')
                    if (!entry.isDirectory && segment.isNotBlank()) {
                        entriesSeen++
                        if (entriesSeen > MAX_ZIP_ENTRIES) {
                            failures += ImportEnqueueFailure(
                                staged.displayName,
                                "ZIP com corridas em excesso: só as primeiras $MAX_ZIP_ENTRIES foram preparadas.",
                            )
                            break
                        }
                        expandEntry(input, segment, expanded, failures)
                    }
                    entry = input.nextEntry
                }
            }
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            failures += ImportEnqueueFailure(
                staged.displayName,
                "Não foi possível ler este ZIP. Verifique se o arquivo está completo.",
            )
        } finally {
            zipFile.delete()
        }
        if (expanded.isEmpty() && failures.isEmpty()) {
            failures += ImportEnqueueFailure(
                staged.displayName,
                "Nenhuma corrida (FIT/TCX/GPX) encontrada neste ZIP.",
            )
        }
        ZipExpansion(stagedFiles = expanded, failures = failures)
    }

    private fun expandEntry(
        input: ZipInputStream,
        segment: String,
        expanded: MutableList<StagedImport>,
        failures: MutableList<ImportEnqueueFailure>,
    ) {
        val gzipped = segment.lowercase().endsWith(".gz")
        val innerName = if (gzipped) segment.dropLast(3) else segment
        val extension = innerName.substringAfterLast('.', "").lowercase()
        if (extension !in ACTIVITY_EXTENSIONS) return
        try {
            val stream: InputStream = if (gzipped) GZIPInputStream(input) else input
            expanded += writeZipEntry(innerName, stream)
        } catch (error: CancellationException) {
            throw error
        } catch (error: ImportStagingException) {
            failures += ImportEnqueueFailure(
                innerName,
                error.message ?: "Não foi possível preparar o arquivo.",
            )
        } catch (_: IOException) {
            failures += ImportEnqueueFailure(innerName, "Não foi possível ler esta entrada do ZIP.")
        }
    }

    private fun writeZipEntry(displayName: String, input: InputStream): StagedImport {
        val extension = displayName
            .substringAfterLast('.', "")
            .lowercase()
            .filter { it.isLetterOrDigit() }
            .take(MAX_EXTENSION_LENGTH)
        val fileName = if (extension.isEmpty()) UuidV7.generate() else "${UuidV7.generate()}.$extension"
        val relativePath = "$RELATIVE_DIR/$fileName"
        val target = File(appContext.filesDir, relativePath)
        val part = File(appContext.filesDir, "$relativePath.part")
        target.parentFile?.mkdirs()
        val size = runCatching { part.outputStream().use { output -> copyLimited(input, output) } }
            .onFailure { part.delete() }
            .getOrElse { error ->
                throw when (error) {
                    is ImportStagingException -> error
                    is IOException -> ImportStagingException("Não foi possível copiar o arquivo.", error)
                    else -> error
                }
            }
        if (!part.renameTo(target)) {
            part.delete()
            throw ImportStagingException("Não foi possível preparar o arquivo.")
        }
        return StagedImport(
            relativePath = relativePath,
            displayName = displayName.take(MAX_NAME_LENGTH),
            mime = null,
            sizeBytes = size,
        )
    }

    suspend fun delete(relativePath: String): Boolean = withContext(dispatcher) {
        resolve(relativePath).delete()
    }

    /** Removes every staged file and partial copy after a full reset. */
    suspend fun clear(): Boolean = withContext(dispatcher) {
        importsDir.deleteRecursively()
    }

    private fun copyLimited(input: InputStream, output: OutputStream): Long {
        val buffer = ByteArray(COPY_BUFFER_BYTES)
        var total = 0L
        while (true) {
            val read = input.read(buffer)
            if (read < 0) break
            total += read
            if (total > maxBytes) {
                throw ImportStagingException("Arquivo maior que ${limitLabel()}.")
            }
            output.write(buffer, 0, read)
        }
        if (total == 0L) throw ImportStagingException("O arquivo está vazio.")
        return total
    }

    private fun displayName(uri: Uri): String {
        val queried = runCatching {
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (cursor.moveToFirst() && index >= 0) cursor.getString(index) else null
            }
        }.getOrNull()
        val raw = queried
            ?.takeIf { it.isNotBlank() }
            ?: uri.lastPathSegment?.substringAfterLast('/')
            ?: FALLBACK_NAME
        return raw
            .substringAfterLast('/')
            .substringAfterLast('\\')
            .take(MAX_NAME_LENGTH)
            .ifBlank { FALLBACK_NAME }
    }

    private fun resolve(relativePath: String): File {
        val file = File(appContext.filesDir, relativePath).canonicalFile
        if (!file.toPath().startsWith(importsDir.canonicalFile.toPath())) {
            throw ImportStagingException("Caminho de importação inválido.")
        }
        return file
    }

    private fun limitLabel(): String = if (maxBytes >= MEBIBYTE) "${maxBytes / MEBIBYTE} MB" else "$maxBytes bytes"

    companion object {
        const val RELATIVE_DIR = "imports"
        const val MAX_IMPORT_BYTES = 64L * 1024 * 1024
        private const val COPY_BUFFER_BYTES = 64 * 1024
        private const val MAX_EXTENSION_LENGTH = 8
        private const val MAX_NAME_LENGTH = 200
        private const val FALLBACK_NAME = "arquivo"
        private const val MEBIBYTE = 1024L * 1024L
        private const val ZIP_MAGIC_BYTES = 4
        private const val MAX_ZIP_ENTRIES = 2_000
        private const val ZIP_MAGIC_P: Byte = 0x50
        private const val ZIP_MAGIC_K: Byte = 0x4B
        private val ACTIVITY_EXTENSIONS = setOf("fit", "tcx", "gpx")
    }
}

/** ADR 0104: outcome of expanding one staged ZIP (queued files + per-entry failures). */
data class ZipExpansion(val stagedFiles: List<StagedImport>, val failures: List<ImportEnqueueFailure> = emptyList())

data class StagedImport(val relativePath: String, val displayName: String, val mime: String?, val sizeBytes: Long)

class ImportStagingException(message: String, cause: Throwable? = null) : IOException(message, cause)
