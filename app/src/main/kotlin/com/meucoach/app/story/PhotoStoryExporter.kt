package com.meucoach.app.story

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import androidx.core.content.FileProvider
import com.meucoach.core.data.repository.ProfileRepository
import com.meucoach.core.domain.story.ArtBackgroundMode
import com.meucoach.core.domain.story.ArtFormat
import com.meucoach.core.domain.story.ArtPlanFingerprint
import com.meucoach.core.domain.story.ArtPlanFingerprints
import com.meucoach.core.domain.story.ArtRecipe
import com.meucoach.core.domain.story.PhotoStoryTimeline
import com.meucoach.core.domain.story.StoryPlan
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDate
import javax.inject.Inject

/** Number of rendered MP4s kept in the film cache; older ones are pruned. */
private const val FILM_CACHE_FILE_LIMIT = 4

private const val PHOTO_FILM_FPS = 30

private const val TAG = "PhotoStoryExporter"

/** Outcome of one foto viva export for the Studio CTAs (ADR 0062 §7). */
sealed interface PhotoStoryExport {
    data class Published(
        val uri: Uri,
        val savedToGallery: Boolean,
        /** True when Compartilhar reused the video of an unchanged recipe. */
        val reused: Boolean,
        /** Still of the finished frame, published as the video cover. */
        val coverUri: Uri? = null,
    ) : PhotoStoryExport

    /** The recipe or photo changed while rendering; nothing was published. */
    data object Stale : PhotoStoryExport

    data class Failure(val message: String) : PhotoStoryExport
}

/**
 * Local export of the foto viva (ADR 0062 §7, ADR 0108): the photo with the
 * animated route, HUD and avatar pin as a 9:16 MP4. No map, no tiles, no
 * network — the render is local and runs in [PhotoFilmExportWorker] with
 * foreground notification, mirroring the story background export. Sharing
 * reuses the last video while activity + plan fingerprint + recipe + photo stay
 * unchanged; saving always publishes a new copy.
 */
interface PhotoStoryExporter {
    suspend fun export(
        plan: StoryPlan,
        localDate: LocalDate?,
        recipe: ArtRecipe,
        activityId: String,
        forShare: Boolean,
        onProgress: suspend (progress: Float) -> Unit,
        currentRecipe: suspend () -> ArtRecipe,
    ): PhotoStoryExport

    /**
     * Clears the reuse memory and wipes `cache/films`. Called on full reset
     * and after an activity deletion so a later share regenerates instead of
     * reusing a stale video.
     */
    suspend fun invalidate()
}

class CanvasPhotoStoryExporter
@Inject
constructor(
    @ApplicationContext private val context: Context,
    private val publisher: GalleryImagePublisher,
    private val photoStore: ArtPhotoStore,
    private val photoLoader: ArtPhotoLoader,
    private val profiles: ProfileRepository,
    private val photos: com.meucoach.app.profile.ProfilePhotoStore,
) : PhotoStoryExporter {
    private var lastKey: FilmExportKey? = null
    private var lastUri: Uri? = null
    private var lastCoverUri: Uri? = null
    private var lastFile: File? = null

    override suspend fun invalidate() = withContext(Dispatchers.IO) {
        lastKey = null
        lastUri = null
        lastCoverUri = null
        lastFile = null
        val dir = File(context.cacheDir, FILM_CACHE_DIRECTORY)
        if (dir.exists()) {
            dir.deleteRecursively()
        }
    }

    override suspend fun export(
        plan: StoryPlan,
        localDate: LocalDate?,
        recipe: ArtRecipe,
        activityId: String,
        forShare: Boolean,
        onProgress: suspend (progress: Float) -> Unit,
        currentRecipe: suspend () -> ArtRecipe,
    ): PhotoStoryExport = withContext(Dispatchers.Default) {
        val photo = recipe.photo
            ?: return@withContext PhotoStoryExport.Failure(StoryMessages.FILM_EXPORT_FAILED)
        if (recipe.background != ArtBackgroundMode.PHOTO) {
            return@withContext PhotoStoryExport.Failure(StoryMessages.FILM_EXPORT_FAILED)
        }
        val job = requireNotNull(currentCoroutineContext()[Job]) { "Export precisa de um Job ativo." }
        val cancelled = { !job.isActive }
        val fingerprint = ArtPlanFingerprints.of(plan)
        val key = keyFor(fingerprint, recipe, activityId)
        if (forShare) {
            reusableUri(key, recipe)?.let { uri ->
                return@withContext PhotoStoryExport.Published(
                    uri = uri,
                    coverUri = lastCoverUri,
                    savedToGallery = true,
                    reused = true,
                )
            }
        }
        var rendered: File? = null
        try {
            val bitmap = photoLoader.load(photo, ArtFormat.PORTRAIT_9_16, StoryVideoExporter.WIDTH)
                ?: return@withContext PhotoStoryExport.Failure(StoryMessages.FILM_EXPORT_FAILED)
            val avatar = runCatching {
                profiles.getProfile()?.avatarPath?.let { photos.load(it, maxSize = 256) }
            }.getOrNull()
            try {
                val file = render(plan, localDate, recipe, bitmap, avatar, cancelled, onProgress)
                rendered = file
                if (!isStillCurrent(fingerprint, recipe, activityId, currentRecipe) || !photoExists(recipe)) {
                    discard(file)
                    return@withContext PhotoStoryExport.Stale
                }
                val video = publisher.publishVideo(file)
                val cover = runCatching { writeCover(plan, localDate, recipe, bitmap, avatar) }
                    .getOrNull()
                    ?.let { coverFile -> runCatching { publisher.publish(coverFile).uri }.getOrNull() }
                lastKey = key
                lastUri = video.uri
                lastCoverUri = cover
                lastFile = file
                pruneCache(keep = file)
                PhotoStoryExport.Published(
                    uri = video.uri,
                    coverUri = cover,
                    savedToGallery = video.savedToGallery,
                    reused = false,
                )
            } finally {
                runCatching { bitmap.recycle() }
                // ENC-08: the avatar is a per-export decode (≤256 px).
                runCatching { avatar?.recycle() }
            }
        } catch (cancellation: CancellationException) {
            rendered?.let(::discard)
            throw cancellation
        } catch (error: Throwable) {
            rendered?.let(::discard)
            Log.w(TAG, "Falha ao renderizar/publicar a foto viva (${error::class.simpleName})")
            PhotoStoryExport.Failure(StoryMessages.FILM_EXPORT_FAILED)
        }
    }

    private suspend fun render(
        plan: StoryPlan,
        localDate: LocalDate?,
        recipe: ArtRecipe,
        photo: Bitmap,
        avatar: Bitmap?,
        isCancelled: () -> Boolean,
        onProgress: suspend (progress: Float) -> Unit,
    ): File {
        val directory = File(context.cacheDir, FILM_CACHE_DIRECTORY).apply { mkdirs() }
        val stamp = System.currentTimeMillis()
        val output = File(directory, StoryFileNames.photoFilm(plan, stamp))
        val renderer = PhotoStoryFrameRenderer(
            recipe = recipe,
            typeface = recipe.font.typeface(context),
            logoBitmap = StoryBranding.logo(context),
            avatarBitmap = avatar,
        )
        val totalSec = PhotoStoryTimeline.totalSecFor(plan.distanceKm)
        val frameCount = storyFrameCount(totalSec, PHOTO_FILM_FPS)
        try {
            StoryMp4Encoder.withEncoderThread {
                val encoderJob = requireNotNull(currentCoroutineContext()[Job]) {
                    "Export precisa de um Job ativo."
                }
                StoryMp4Encoder.encode(
                    output = output,
                    fps = PHOTO_FILM_FPS,
                    frameCount = frameCount,
                    bitrate = StoryEncoderSettings.BITRATE,
                    renderFrame = { canvas, frame ->
                        val timeSec = storyFrameTimeSec(frame, PHOTO_FILM_FPS)
                        check(
                            renderer.renderInto(canvas, plan, localDate, photo, timeSec),
                        ) { "Sem foto ou rota suficiente para a foto viva." }
                    },
                    isCancelled = { isCancelled() || !encoderJob.isActive },
                    onProgress = onProgress,
                )
            }
        } catch (error: Throwable) {
            runCatching { output.delete() }
            throw error
        }
        return output
    }

    private fun writeCover(
        plan: StoryPlan,
        localDate: LocalDate?,
        recipe: ArtRecipe,
        photo: Bitmap,
        avatar: Bitmap?,
    ): File? {
        val directory = File(context.cacheDir, FILM_CACHE_DIRECTORY).apply { mkdirs() }
        val stamp = System.currentTimeMillis()
        val renderer = PhotoStoryFrameRenderer(
            recipe = recipe,
            typeface = recipe.font.typeface(context),
            logoBitmap = StoryBranding.logo(context),
            avatarBitmap = avatar,
        )
        val bitmap = checkNotNull(
            renderer.render(
                plan,
                localDate,
                photo,
                PhotoStoryTimeline.totalSecFor(plan.distanceKm),
                StoryVideoExporter.WIDTH,
                StoryVideoExporter.HEIGHT,
            ),
        ) { "Sem foto ou rota suficiente para a capa da foto viva." }
        return try {
            val file = File(directory, StoryFileNames.photoFilmCover(plan, stamp))
            file.outputStream().use { output ->
                check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, output)) {
                    "Não foi possível salvar a capa da foto viva."
                }
            }
            file
        } finally {
            bitmap.recycle()
        }
    }

    /** Reuses only while the key, cache file and MediaStore URI are all valid. */
    private fun reusableUri(key: FilmExportKey, recipe: ArtRecipe): Uri? {
        val sameKey = lastKey == key
        val fileExists = lastFile?.isFile == true
        val uri = lastUri
        return uri?.takeIf { sameKey && fileExists && canOpen(it) && photoExists(recipe) }
    }

    private suspend fun isStillCurrent(
        fingerprint: ArtPlanFingerprint,
        recipe: ArtRecipe,
        activityId: String,
        currentRecipe: suspend () -> ArtRecipe,
    ): Boolean {
        val current = runCatching { currentRecipe() }.getOrNull() ?: return false
        return keyFor(fingerprint, current, activityId) == keyFor(fingerprint, recipe, activityId)
    }

    /**
     * The export always lays out 9:16, whatever the saved art format, so the
     * format is pinned in the key: switching the static card between 4:5 and
     * 1:1 must not invalidate the video.
     */
    private fun keyFor(fingerprint: ArtPlanFingerprint, recipe: ArtRecipe, activityId: String): FilmExportKey =
        FilmExportKey(
            activityId = activityId,
            planFingerprint = fingerprint,
            recipe = recipe.copy(format = ArtFormat.PORTRAIT_9_16),
        )

    private fun photoExists(recipe: ArtRecipe): Boolean {
        val photo = recipe.photo ?: return false
        return runCatching {
            photoStore.isUsablePhotoFile(photoStore.photoFile(photo.photoId))
        }.getOrDefault(false)
    }

    private fun canOpen(uri: Uri): Boolean = runCatching {
        context.contentResolver.openInputStream(uri)?.use { true } ?: false
    }.getOrDefault(false)

    private fun discard(file: File) {
        if (file != lastFile) file.delete()
    }

    /** Keeps the film cache bounded after a successful publish. */
    private fun pruneCache(keep: File) {
        val files = keep.parentFile?.listFiles { file ->
            file.isFile && file.extension.lowercase() == "mp4"
        } ?: return
        files.sortedByDescending { it.lastModified() }
            .drop(FILM_CACHE_FILE_LIMIT)
            .filter { it != keep }
            .forEach { stale -> stale.delete() }
    }

    private data class FilmExportKey(
        val activityId: String,
        val planFingerprint: ArtPlanFingerprint,
        val recipe: ArtRecipe,
    )

    private companion object {
        const val FILM_CACHE_DIRECTORY = "films"
    }
}
