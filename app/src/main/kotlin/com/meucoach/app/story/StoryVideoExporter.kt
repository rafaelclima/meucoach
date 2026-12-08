package com.meucoach.app.story

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Typeface
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.net.Uri
import androidx.core.content.res.ResourcesCompat
import com.meucoach.app.story.render.StoryRunnerSprites
import com.meucoach.core.designsystem.R
import com.meucoach.core.domain.story.StoryPlan
import com.meucoach.core.domain.story.StoryRecipe
import com.meucoach.core.domain.story.StorySegmentType
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import java.io.File
import javax.inject.Inject
import kotlin.math.roundToInt

data class StoryExportResult(
    val uri: Uri,
    val savedToGallery: Boolean,
    val coverUri: Uri? = null,
    val posterUri: Uri? = null,
)

/**
 * Publication settings shared by the story encoder. Instagram re-encodes
 * everything; a 1080p30 master at 16 Mbps with declared BT.709/SDR survives
 * that pass visibly better than the old 10 Mbps file with implicit color.
 */
internal object StoryEncoderSettings {
    const val BITRATE = 16_000_000
}

/**
 * Applies the publication contract to the encoder format.
 *
 * Profile/level and VBR are only declared when the device encoder reports
 * support; otherwise the encoder keeps its defaults and the export still
 * runs. Color keys are always present because they describe the Canvas input.
 */
internal fun MediaFormat.applyStoryEncoderSettings(
    supportsHighProfile41: Boolean,
    supportsVbr: Boolean,
    bitrate: Int = StoryEncoderSettings.BITRATE,
) {
    setInteger(MediaFormat.KEY_BIT_RATE, bitrate)
    setInteger(MediaFormat.KEY_COLOR_STANDARD, MediaFormat.COLOR_STANDARD_BT709)
    setInteger(MediaFormat.KEY_COLOR_TRANSFER, MediaFormat.COLOR_TRANSFER_SDR_VIDEO)
    setInteger(MediaFormat.KEY_COLOR_RANGE, MediaFormat.COLOR_RANGE_LIMITED)
    if (supportsHighProfile41) {
        setInteger(
            MediaFormat.KEY_PROFILE,
            MediaCodecInfo.CodecProfileLevel.AVCProfileHigh,
        )
        setInteger(
            MediaFormat.KEY_LEVEL,
            MediaCodecInfo.CodecProfileLevel.AVCLevel41,
        )
    }
    if (supportsVbr) {
        setInteger(
            MediaFormat.KEY_BITRATE_MODE,
            MediaCodecInfo.EncoderCapabilities.BITRATE_MODE_VBR,
        )
    }
}

/**
 * Frame timing for the story encoder (ENC-02). The recipe quality owns the
 * frame rate; the UI keeps offering only 1080p30 until the 60 fps profile is
 * validated on device (DEV-04).
 */
internal fun storyFrameCount(durationSec: Float, fps: Int): Int = (durationSec * fps).roundToInt().coerceAtLeast(1)

internal fun storyFrameTimeSec(frame: Int, fps: Int): Float = frame.toFloat() / fps

internal fun storyFrameTimeUs(frame: Int, fps: Int): Long = frame * 1_000_000L / fps

internal fun storyFrameTimeNs(frame: Int, fps: Int): Long = frame * 1_000_000_000L / fps

/**
 * Contract for rendering the story MP4 out of a [StoryPlan]. An interface so
 * the background export (ADR 0018) can be tested without the codec pipeline.
 */
interface StoryVideoExporter {
    /**
     * Renders every frame and encodes it. [isCancelled] is polled before each
     * frame, so a cancelled export never starts another encode round. The
     * returned file is owned by the exporter and must not be deleted by callers.
     */
    suspend fun export(
        plan: StoryPlan,
        palette: StoryPalette,
        recipe: StoryRecipe = StoryRecipe(),
        mapBackground: StoryMapSnapshot? = null,
        openingMap: StoryMapSnapshot? = null,
        finalMap: StoryMapSnapshot? = null,
        isCancelled: () -> Boolean = { false },
        onProgress: suspend (progress: Float) -> Unit = {},
    ): StoryExportResult

    companion object {
        const val WIDTH = 1080
        const val HEIGHT = 1920

        /**
         * The map is rendered ~2.25× larger than the video and drawn down into
         * the frame, so the overview and the 1.65× flyover stay sharp. Raising
         * it further costs ~10 MB of ARGB per step; validate on a low-RAM
         * device before touching this again.
         */
        const val MAP_SUPERSAMPLE = 2.25f

        fun mapWidth(lowRam: Boolean = false): Int =
            (WIDTH * if (lowRam) StoryMapScript.LOW_RAM_SUPERSAMPLE else MAP_SUPERSAMPLE).toInt()

        fun mapHeight(lowRam: Boolean = false): Int =
            (HEIGHT * if (lowRam) StoryMapScript.LOW_RAM_SUPERSAMPLE else MAP_SUPERSAMPLE).toInt()
    }
}

/**
 * Immutable inputs shared by the video, cover and poster passes of one export.
 */
private data class StoryRenderJob(val plan: StoryPlan, val palette: StoryPalette, val recipe: StoryRecipe)

/** Follow plus the two bookend keyframes, each with native route pixels. */
private data class StoryMapSnapshots(
    val follow: StoryMapSnapshot?,
    val opening: StoryMapSnapshot?,
    val final: StoryMapSnapshot?,
)

/**
 * Canvas + MediaCodec MVP for the story video. The encoder uses Image input
 * (YUV420 flexible), so it does not need an EGL surface or a new dependency.
 * Devices whose H.264 encoder lacks that color format return a clear error.
 */
class CanvasStoryVideoExporter @Inject constructor(
    @ApplicationContext private val context: Context,
    private val profiles: com.meucoach.core.data.repository.ProfileRepository,
    private val photos: com.meucoach.app.profile.ProfilePhotoStore,
    private val publisher: GalleryImagePublisher,
) : StoryVideoExporter {
    private val typeface: Typeface by lazy {
        ResourcesCompat.getFont(context, R.font.inter_variable) ?: Typeface.DEFAULT
    }

    private val defaultLogoBitmap: Bitmap? by lazy { StoryBranding.logo(context) }

    override suspend fun export(
        plan: StoryPlan,
        palette: StoryPalette,
        recipe: StoryRecipe,
        mapBackground: StoryMapSnapshot?,
        openingMap: StoryMapSnapshot?,
        finalMap: StoryMapSnapshot?,
        isCancelled: () -> Boolean,
        onProgress: suspend (progress: Float) -> Unit,
    ): StoryExportResult = StoryMp4Encoder.withEncoderThread {
        exportOnEncoderThread(
            StoryRenderJob(plan, palette, recipe),
            StoryMapSnapshots(mapBackground, openingMap, finalMap),
            isCancelled,
            onProgress,
        )
    }

    private suspend fun exportOnEncoderThread(
        renderJob: StoryRenderJob,
        maps: StoryMapSnapshots,
        isCancelled: () -> Boolean,
        onProgress: suspend (progress: Float) -> Unit,
    ): StoryExportResult {
        // Cancellation must be polled synchronously: the encode loop never
        // suspends, so simply cancelling this coroutine would not stop it.
        val coroutineJob = requireNotNull(currentCoroutineContext()[Job]) { "Export precisa de um Job ativo." }
        val cancelled = { !coroutineJob.isActive }
        val directory = File(context.cacheDir, "stories").apply { mkdirs() }
        val stamp = System.currentTimeMillis()
        val output = File(directory, StoryFileNames.video(renderJob.plan, stamp))
        val profile = runCatching { profiles.getProfile() }.getOrNull()
        val avatar = runCatching {
            profile?.avatarPath?.let { photos.load(it, maxSize = 256) }
        }.getOrNull()
        val sprites = runCatching { StoryRunnerSprites.loadFromAssets(context, profile?.sex) }.getOrNull()
        return try {
            encode(renderJob, maps, output, cancelled, onProgress, avatar, sprites)
            val cover = runCatching {
                writeCover(renderJob, maps, directory, stamp, avatar, sprites)
            }.getOrNull()
            // The poster is an extra: a failure (or a plan without a route)
            // still leaves a completed video and cover.
            val poster = runCatching {
                writePoster(renderJob, directory, stamp)
            }.getOrNull()
            publish(output, cover, poster)
        } catch (error: Throwable) {
            // A partial MP4 is unreadable: a cancelled or failed export leaves
            // nothing in the cache for the user to stumble on.
            runCatching { output.delete() }
            throw error
        } finally {
            // ENC-08: the avatar is a per-export decode (≤256 px); the shared
            // logo bitmap stays alive. Releasing here covers encode, cover and
            // failure paths with a single owner.
            avatar?.let { runCatching { it.recycle() } }
            sprites?.let { runCatching { it.recycle() } }
        }
    }

    /**
     * Still cover for the feed and for the story thumbnail. Rendering the final
     * frame with the same renderer guarantees the cover matches the video.
     */
    private fun writeCover(
        renderJob: StoryRenderJob,
        maps: StoryMapSnapshots,
        directory: File,
        stamp: Long,
        avatar: Bitmap?,
        sprites: StoryRunnerSprites?,
    ): File {
        val file = File(directory, StoryFileNames.cover(renderJob.plan, stamp))
        val bitmap = Bitmap.createBitmap(StoryVideoExporter.WIDTH, StoryVideoExporter.HEIGHT, Bitmap.Config.ARGB_8888)
        try {
            val finalStart = renderJob.plan.segments.lastOrNull { it.type == StorySegmentType.FINAL }?.startSec
                ?: (renderJob.plan.durationSec - 1f).coerceAtLeast(0f)
            val timeSec = finalStart + 1f
            val canvas = Canvas(bitmap)
            StoryFrameRenderer(
                renderJob.palette,
                typeface,
                defaultLogoBitmap,
                maps.follow,
                avatar,
                maps.opening,
                maps.final,
                renderJob.recipe,
                sprites,
            ).render(canvas, renderJob.plan, timeSec, StoryVideoExporter.WIDTH, StoryVideoExporter.HEIGHT)
            StoryFilm.drawGrain(canvas, StoryVideoExporter.WIDTH, StoryVideoExporter.HEIGHT, timeSec)
            file.outputStream().use { output ->
                check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, output)) {
                    "Não foi possível salvar a capa do story."
                }
            }
        } finally {
            bitmap.recycle()
        }
        return file
    }

    /**
     * 4:5 poster for the feed (VIS-05). Independent from the codec, so a
     * poster failure never fails the export; [writePoster] returns null when
     * the renderer has no route or the PNG cannot be written.
     */
    private fun writePoster(renderJob: StoryRenderJob, directory: File, stamp: Long): File? {
        val file = File(directory, StoryFileNames.poster(renderJob.plan, stamp))
        return try {
            val written = file.outputStream().use { output ->
                StoryPosterRenderer(renderJob.palette, typeface, defaultLogoBitmap)
                    .writePng(renderJob.plan, renderJob.recipe, output)
            }
            if (written) {
                file
            } else {
                runCatching { file.delete() }
                null
            }
        } catch (error: Throwable) {
            runCatching { file.delete() }
            throw error
        }
    }

    private suspend fun encode(
        renderJob: StoryRenderJob,
        maps: StoryMapSnapshots,
        output: File,
        isCancelled: () -> Boolean,
        onProgress: suspend (progress: Float) -> Unit,
        avatar: Bitmap?,
        sprites: StoryRunnerSprites?,
    ) {
        // ENC-02: the recipe quality owns the frame rate (1080p30 today; 60 fps
        // stays unexposed until DEV-04 validates it on device).
        val fps = renderJob.recipe.quality.fps
        val frameCount = storyFrameCount(renderJob.plan.durationSec, fps)
        val renderer = StoryFrameRenderer(
            renderJob.palette,
            typeface,
            defaultLogoBitmap,
            maps.follow,
            avatar,
            maps.opening,
            maps.final,
            renderJob.recipe,
            sprites,
        )
        StoryMp4Encoder.encode(
            output = output,
            fps = fps,
            frameCount = frameCount,
            bitrate = renderJob.recipe.quality.bitrate,
            renderFrame = { canvas, frame ->
                val timeSec = storyFrameTimeSec(frame, fps)
                renderer.render(canvas, renderJob.plan, timeSec, StoryVideoExporter.WIDTH, StoryVideoExporter.HEIGHT)
                StoryFilm.drawGrain(canvas, StoryVideoExporter.WIDTH, StoryVideoExporter.HEIGHT, timeSec)
            },
            isCancelled = isCancelled,
            onProgress = onProgress,
        )
    }

    private fun publish(file: File, cover: File?, poster: File?): StoryExportResult {
        // Cover and poster failures stay skippable: a video without them is
        // still a finished export (ADR 0058 §2.7 preserves the contract).
        val coverUri = cover?.let { image -> runCatching { publisher.publish(image).uri }.getOrNull() }
        val posterUri = poster?.let { image -> runCatching { publisher.publish(image).uri }.getOrNull() }
        return StoryExportResult(
            uri = publisher.publishVideo(file).uri,
            savedToGallery = true,
            coverUri = coverUri,
            posterUri = posterUri,
        )
    }
}
