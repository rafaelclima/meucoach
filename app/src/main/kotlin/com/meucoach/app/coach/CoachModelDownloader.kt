package com.meucoach.app.coach

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import kotlin.coroutines.coroutineContext

/** Outcome of one model transfer; the worker maps it to WorkManager. */
sealed interface CoachModelDownloadResult {
    data object Success : CoachModelDownloadResult

    data class InsufficientSpace(val requiredBytes: Long, val freeBytes: Long) : CoachModelDownloadResult

    data object IntegrityMismatch : CoachModelDownloadResult

    data object NetworkFailure : CoachModelDownloadResult
}

/**
 * Resumable, checksummed download of a `.litertlm` file (PRD_IA_LOCAL §6.5).
 *
 * Each URL is tried in order (official gated repository → byte-identical
 * mirror). A `.part` file is appended with `Range` when the server honors it;
 * a server that ignores the range restarts from zero. The file only becomes
 * installable after both length and SHA-256 match the catalog.
 *
 * The connection factory and hasher are injectable so tests exercise resume,
 * ignored ranges and corruption without the network or the real weights.
 */
class CoachModelDownloader(
    private val connectionFactory: (URL) -> HttpURLConnection = { url ->
        (url.openConnection() as HttpURLConnection)
    },
    private val sha256: (File) -> String = FileCoachModelStore::sha256,
) {
    suspend fun download(
        model: CoachModel,
        partFile: File,
        freeBytes: Long,
        onProgress: suspend (downloadedBytes: Long, totalBytes: Long) -> Unit,
    ): CoachModelDownloadResult = withContext(Dispatchers.IO) {
        if (freeBytes < model.requiredFreeBytes) {
            return@withContext CoachModelDownloadResult.InsufficientSpace(
                requiredBytes = model.requiredFreeBytes,
                freeBytes = freeBytes,
            )
        }
        partFile.parentFile?.mkdirs()
        var integrityMismatch = false
        var result: CoachModelDownloadResult? = null
        for (url in model.urls) {
            when (transfer(url, model, partFile, onProgress)) {
                Transfer.Done -> {
                    val length = partFile.length()
                    if (length == model.bytes && sha256(partFile).equals(model.sha256, ignoreCase = true)) {
                        result = CoachModelDownloadResult.Success
                        break
                    }
                    if (length != model.bytes) {
                        partFile.delete()
                    } else {
                        integrityMismatch = true
                        partFile.delete()
                    }
                }

                Transfer.Unavailable, Transfer.Retry -> Unit
            }
        }
        result ?: if (integrityMismatch) {
            CoachModelDownloadResult.IntegrityMismatch
        } else {
            CoachModelDownloadResult.NetworkFailure
        }
    }

    @Suppress("SwallowedException") // Each failed attempt intentionally falls through to the next URL.
    private suspend fun transfer(
        url: String,
        model: CoachModel,
        partFile: File,
        onProgress: suspend (Long, Long) -> Unit,
    ): Transfer {
        coroutineContext.ensureActive()
        val existing = partFile.length().coerceAtMost(model.bytes)
        if (existing == model.bytes) {
            onProgress(existing, model.bytes)
            return Transfer.Done
        }
        var connection: HttpURLConnection? = null
        return try {
            connection = connectionFactory(URL(url)).apply {
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                instanceFollowRedirects = true
                setRequestProperty("Accept-Encoding", "identity")
                setRequestProperty("User-Agent", USER_AGENT)
                if (existing > 0L) setRequestProperty("Range", "bytes=$existing-")
            }
            val code = connection.responseCode
            when {
                code == HttpURLConnection.HTTP_OK -> stream(connection, model, partFile, start = 0L, onProgress)

                code == HttpURLConnection.HTTP_PARTIAL -> {
                    val start = contentRangeStart(connection.getHeaderField("Content-Range"))
                    if (start == existing) {
                        stream(connection, model, partFile, start = existing, onProgress)
                    } else if (start == 0L) {
                        stream(connection, model, partFile, start = 0L, onProgress)
                    } else {
                        Transfer.Retry
                    }
                }

                code == 416 -> {
                    if (existing == model.bytes) {
                        Transfer.Done
                    } else {
                        partFile.delete()
                        Transfer.Retry
                    }
                }

                code in 400..499 -> Transfer.Unavailable

                else -> Transfer.Retry
            }
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            throw cancelled
        } catch (error: IOException) {
            // A broken transfer keeps the .part: WorkManager retries and the
            // next attempt resumes instead of restarting 584 MB.
            Transfer.Retry
        } finally {
            connection?.disconnect()
        }
    }

    @Suppress("SwallowedException") // A broken read keeps the .part; retry resumes it.
    private suspend fun stream(
        connection: HttpURLConnection,
        model: CoachModel,
        partFile: File,
        start: Long,
        onProgress: suspend (Long, Long) -> Unit,
    ): Transfer {
        if (start == 0L && partFile.exists()) partFile.delete()
        var written = start
        onProgress(written, model.bytes)
        connection.inputStream.use { input ->
            FileOutputStream(partFile, start > 0L).use { output ->
                written = copy(input, output, model, written, onProgress)
            }
        }
        if (written < model.bytes) return Transfer.Retry
        onProgress(written, model.bytes)
        return Transfer.Done
    }

    private suspend fun copy(
        input: java.io.InputStream,
        output: FileOutputStream,
        model: CoachModel,
        start: Long,
        onProgress: suspend (Long, Long) -> Unit,
    ): Long {
        var written = start
        var lastReported = start
        val buffer = ByteArray(BUFFER_BYTES)
        while (true) {
            coroutineContext.ensureActive()
            val read = input.read(buffer)
            if (read <= 0) break
            output.write(buffer, 0, read)
            written += read
            if (written - lastReported >= PROGRESS_STEP_BYTES || written >= model.bytes) {
                lastReported = written
                onProgress(written, model.bytes)
            }
        }
        output.flush()
        return written
    }

    private fun contentRangeStart(header: String?): Long? {
        val match = CONTENT_RANGE.find(header.orEmpty()) ?: return null
        return match.groupValues[1].toLongOrNull()
    }

    private enum class Transfer { Done, Retry, Unavailable }

    private companion object {
        const val CONNECT_TIMEOUT_MS = 20_000
        const val READ_TIMEOUT_MS = 30_000
        const val BUFFER_BYTES = 64 * 1024
        const val PROGRESS_STEP_BYTES = 1_000_000L
        const val USER_AGENT = "MeuCoach/0.1 (Android)"
        val CONTENT_RANGE = Regex("""bytes\s+(\d+)-(\d+)/(\d+|\*)""", RegexOption.IGNORE_CASE)
    }
}
