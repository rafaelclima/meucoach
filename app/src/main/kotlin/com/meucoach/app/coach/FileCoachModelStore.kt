package com.meucoach.app.coach

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Filesystem-backed [CoachModelStore] (L3, ADR 0084).
 *
 * Layout: `filesDir/coach/models/<id>/<fileName>` plus a `model.json`
 * sidecar written only after SHA-256 verification. The sidecar lets startup
 * trust the install without re-reading 584 MB; the length check still guards
 * truncation. A `.part` file survives retries and powers `Range` resume.
 */
@Singleton
class FileCoachModelStore @Inject constructor(
    @ApplicationContext context: Context,
    private val scheduler: CoachDownloadScheduler,
) : CoachModelStore {
    private val appContext = context.applicationContext
    private val _state = MutableStateFlow<CoachModelState>(CoachModelState.Checking)
    override val state: StateFlow<CoachModelState> = _state.asStateFlow()

    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    override suspend fun installed(): CoachModelInfo? = installed(selectedModel())

    override suspend fun installed(model: CoachModel): CoachModelInfo? = withContext(Dispatchers.IO) {
        readInstalled(model)
    }

    override fun selectedModel(): CoachModel = activeModel()

    override fun chooseModel(model: CoachModel) {
        prefs.edit().putString(KEY_MODEL_ID, model.id).apply()
    }

    /**
     * Selects any model, including `null` for the default. Debug/eval only:
     * the product UI always chooses a concrete model through [chooseModel].
     */
    fun selectModel(model: CoachModel?) {
        prefs.edit().putString(KEY_MODEL_ID, model?.id).apply()
    }

    private fun activeModel(): CoachModel =
        prefs.getString(KEY_MODEL_ID, null)?.let(CoachModelCatalog::byId) ?: CoachModelCatalog.default

    override suspend fun refresh() {
        withContext(Dispatchers.IO) {
            val model = activeModel()
            val info = readInstalled(model)
            if (info != null) {
                _state.value = CoachModelState.Installed(info)
                return@withContext
            }
            val active = scheduler.activeDownload(model)
            _state.value = when {
                active != null && active.downloadedBytes >= active.totalBytes ->
                    CoachModelState.Verifying

                active != null ->
                    CoachModelState.Downloading(active.downloadedBytes, active.totalBytes)

                prefs.getString(KEY_FAILURE, null) != null ->
                    CoachModelState.Failed(prefs.getString(KEY_FAILURE, null).orEmpty())

                else -> CoachModelState.NotInstalled
            }
        }
    }

    override suspend fun download(model: CoachModel): Boolean {
        val free = freeBytes()
        if (free < model.requiredFreeBytes) {
            _state.value = CoachModelState.InsufficientSpace(
                requiredBytes = model.requiredFreeBytes,
                freeBytes = free,
            )
            return false
        }
        prefs.edit().remove(KEY_FAILURE).putString(KEY_MODEL_ID, model.id).apply()
        _state.value = CoachModelState.Downloading(downloadedBytes = 0L, totalBytes = model.bytes)
        scheduler.enqueue(model)
        return true
    }

    override suspend fun delete() {
        scheduler.cancel()
        withContext(Dispatchers.IO) {
            File(appContext.filesDir, MODEL_ROOT).deleteRecursively()
            prefs.edit().remove(KEY_FAILURE).remove(KEY_MODEL_ID).apply()
            _state.value = CoachModelState.NotInstalled
        }
    }

    override suspend fun delete(model: CoachModel) {
        scheduler.cancel()
        withContext(Dispatchers.IO) {
            modelDir(model).deleteRecursively()
            prefs.edit().remove(KEY_FAILURE).apply()
        }
        refresh()
    }

    override fun cancelDownload() {
        scheduler.cancel()
        prefs.edit().remove(KEY_FAILURE).apply()
        _state.value = CoachModelState.NotInstalled
    }

    override fun freeBytes(): Long = appContext.filesDir.usableSpace

    // --- Worker boundary -------------------------------------------------

    fun partFile(model: CoachModel): File = File(modelDir(model), "${model.fileName}.part")

    fun modelFile(model: CoachModel): File = File(modelDir(model), model.fileName)

    fun reportDownloading(downloadedBytes: Long, totalBytes: Long) {
        _state.value = CoachModelState.Downloading(downloadedBytes, totalBytes)
    }

    fun reportVerifying() {
        _state.value = CoachModelState.Verifying
    }

    fun reportInsufficientSpace(requiredBytes: Long, freeBytes: Long) {
        _state.value = CoachModelState.InsufficientSpace(requiredBytes, freeBytes)
        prefs.edit().putString(KEY_FAILURE, SPACE_MESSAGE).apply()
    }

    fun reportFailed(message: String) {
        prefs.edit().putString(KEY_FAILURE, message).apply()
        _state.value = CoachModelState.Failed(message)
    }

    /** Called only after the downloader verified length + SHA-256. */
    fun reportInstalled(model: CoachModel, partFile: File, file: File) {
        if (file.exists()) file.delete()
        if (!partFile.renameTo(file)) {
            reportFailed(INSTALL_MESSAGE)
            return
        }
        val info = CoachModelInfo(
            id = model.id,
            version = model.version,
            sha256 = model.sha256,
            bytes = model.bytes,
            path = file.absolutePath,
            license = model.license,
        )
        writeSidecar(file.parentFile ?: modelDir(model), info)
        prefs.edit().remove(KEY_FAILURE).apply()
        _state.value = CoachModelState.Installed(info)
    }

    // --- Sidecar ---------------------------------------------------------

    private fun readInstalled(model: CoachModel): CoachModelInfo? {
        val file = modelFile(model)
        val sidecar = File(modelDir(model), SIDECAR)
        val json = sidecar
            .takeIf { file.isFile && file.length() == model.bytes && it.isFile }
            ?.let { candidate -> runCatching { JSONObject(candidate.readText()) }.getOrNull() }
            ?: return null
        val license = CoachModelLicense.entries.firstOrNull { it.id == json.optString("license") }
            ?: return null
        val valid = json.optString("id") == model.id &&
            json.optString("version") == model.version &&
            json.optString("sha256") == model.sha256 &&
            json.optLong("bytes", -1L) == model.bytes
        if (!valid) return null
        return CoachModelInfo(
            id = model.id,
            version = model.version,
            sha256 = model.sha256,
            bytes = model.bytes,
            path = file.absolutePath,
            license = license,
        )
    }

    private fun writeSidecar(directory: File, info: CoachModelInfo) {
        directory.mkdirs()
        val json = JSONObject()
            .put("id", info.id)
            .put("version", info.version)
            .put("sha256", info.sha256)
            .put("bytes", info.bytes)
            .put("license", info.license.id)
            .toString()
        val target = File(directory, SIDECAR)
        val temp = File(directory, "$SIDECAR.tmp")
        temp.writeText(json)
        if (!temp.renameTo(target)) {
            target.writeText(json)
            temp.delete()
        }
    }

    private fun modelDir(model: CoachModel): File = File(File(appContext.filesDir, MODEL_ROOT), model.id)

    companion object {
        const val MODEL_ROOT = "coach/models"
        const val SIDECAR = "model.json"
        const val PREFS_NAME = "meucoach_coach_model"
        private const val KEY_FAILURE = "downloadFailure"
        private const val KEY_MODEL_ID = "selectedModelId"
        private const val SPACE_MESSAGE = "Espaço insuficiente para baixar o modelo."
        private const val INSTALL_MESSAGE = "Não foi possível instalar o modelo."

        /** Recomputes a digest for tests; production trusts the verified sidecar. */
        fun sha256(file: File): String {
            val digest = MessageDigest.getInstance("SHA-256")
            file.inputStream().use { input ->
                val buffer = ByteArray(64 * 1024)
                while (true) {
                    val read = input.read(buffer)
                    if (read <= 0) break
                    digest.update(buffer, 0, read)
                }
            }
            return digest.digest().joinToString("") { byte ->
                "%02x".format(java.util.Locale.US, byte.toInt() and 0xff)
            }
        }
    }
}
