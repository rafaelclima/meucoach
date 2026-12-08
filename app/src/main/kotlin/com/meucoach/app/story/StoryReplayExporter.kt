package com.meucoach.app.story

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Typeface
import androidx.core.content.res.ResourcesCompat
import com.meucoach.app.profile.ProfilePhotoStore
import com.meucoach.app.story.render.StoryRunnerSprites
import com.meucoach.core.data.repository.ProfileRepository
import com.meucoach.core.designsystem.R
import com.meucoach.core.domain.story.StoryPlan
import com.meucoach.core.domain.story.StoryRecipe
import com.meucoach.core.domain.story.StorySegmentType
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import java.io.File
import javax.inject.Inject

/**
 * Encodes the live 3D replay. The map is rendered by MapLibre one frame at a
 * time through [StoryReplayMapHost]; the route and HUD are composed over the
 * captured texture with the exact same renderers as the offline story.
 *
 * The producer/consumer pair is deliberate: MapLibre renders on the main
 * thread, while MediaCodec and the EGL blit run on the encoder thread. A
 * one-frame channel gives natural backpressure; a slow device produces the
 * video more slowly, never with duplicated or out-of-order frames.
 */
internal class StoryReplayExporter @Inject constructor(
    @ApplicationContext private val context: Context,
    private val profiles: ProfileRepository,
    private val photos: ProfilePhotoStore,
    private val publisher: GalleryImagePublisher,
) {
    private val typeface: Typeface by lazy {
        ResourcesCompat.getFont(context, R.font.inter_variable) ?: Typeface.DEFAULT
    }

    private val defaultLogoBitmap: Bitmap? by lazy { StoryBranding.logo(context) }

    suspend fun export(
        host: StoryReplayMapHost,
        plan: StoryPlan,
        palette: StoryPalette,
        recipe: StoryRecipe,
        onProgress: suspend (Float) -> Unit = {},
        isCancelled: () -> Boolean = { false },
    ): StoryExportResult {
        require(plan.geoPoints.size >= 2) { "O replay 3D precisa de uma rota GPS." }
        val geometry = StoryRouteGeometry.from(plan.geoPoints)
            ?: error("O replay 3D precisa de uma rota com extensão.")
        val directory = File(context.cacheDir, "stories").apply { mkdirs() }
        val stamp = System.currentTimeMillis()
        val output = File(directory, StoryFileNames.video(plan, stamp))
        val profile = runCatching { profiles.getProfile() }.getOrNull()
        val avatar = runCatching {
            profile?.avatarPath?.let { photos.load(it, maxSize = 256) }
        }.getOrNull()
        val sprites = runCatching { StoryRunnerSprites.loadFromAssets(context, profile?.sex) }.getOrNull()
        val frameRenderer = StoryFrameRenderer(
            palette = palette,
            typeface = typeface,
            logoBitmap = defaultLogoBitmap,
            avatarBitmap = avatar,
            recipe = recipe,
            runnerSprites = sprites,
        )
        try {
            onProgress(0.01f)
            host.prepare()
            onProgress(0.03f)
            encode(host, plan, recipe, geometry, frameRenderer, output, onProgress, isCancelled)
            val cover = runCatching {
                writeCover(host, plan, frameRenderer, directory, stamp)
            }.getOrNull()
            val poster = runCatching {
                writePoster(plan, recipe, palette, directory, stamp)
            }.getOrNull()
            return publish(output, cover, poster)
        } catch (error: Throwable) {
            runCatching { output.delete() }
            throw error
        } finally {
            host.release()
            avatar?.let { runCatching { it.recycle() } }
            sprites?.let { runCatching { it.recycle() } }
        }
    }

    @Suppress("LongParameterList")
    private suspend fun encode(
        host: StoryReplayMapHost,
        plan: StoryPlan,
        recipe: StoryRecipe,
        geometry: StoryRouteGeometry,
        renderer: StoryFrameRenderer,
        output: File,
        onProgress: suspend (Float) -> Unit,
        isCancelled: () -> Boolean,
    ) {
        val fps = recipe.quality.fps
        val frameCount = storyFrameCount(plan.durationSec, fps)
        val frames = Channel<StoryLiveFrame>(capacity = 1)
        coroutineScope {
            val producer = launch(Dispatchers.Main.immediate) {
                var pending: StoryLiveFrame? = null
                try {
                    for (frame in 0 until frameCount) {
                        if (isCancelled()) break
                        val timeSec = storyFrameTimeSec(frame, fps)
                        val live = host.renderFrame(timeSec)
                        pending = live
                        frames.send(live)
                        pending = null
                    }
                    frames.close()
                } catch (error: Throwable) {
                    frames.close(error)
                } finally {
                    pending?.release()
                }
            }
            try {
                StoryMp4Encoder.withEncoderThread {
                    StoryMp4Encoder.encode(
                        output = output,
                        fps = fps,
                        frameCount = frameCount,
                        bitrate = recipe.quality.bitrate,
                        renderFrame = { canvas, frame ->
                            val result = runBlocking { frames.receiveCatching() }
                            if (result.isClosed) {
                                val cause = result.exceptionOrNull()
                                if (cause is CancellationException) throw cause
                                throw IllegalStateException(
                                    "O mapa 3D parou de produzir frames: ${cause?.message}",
                                    cause,
                                )
                            }
                            val live = result.getOrThrow()
                            try {
                                renderer.renderLive(
                                    canvas = canvas,
                                    plan = plan,
                                    timeSec = storyFrameTimeSec(frame, fps),
                                    width = StoryVideoExporter.WIDTH,
                                    height = StoryVideoExporter.HEIGHT,
                                    snapshot = StoryMapSnapshot(
                                        bitmap = live.bitmap,
                                        routePixels = live.routePixels,
                                        startPixel = live.startPixel,
                                        endPixel = live.endPixel,
                                        routeProgress = live.routeProgress,
                                        routeBreaks = live.routeBreaks,
                                    ),
                                )
                                StoryFilm.drawGrain(
                                    canvas,
                                    StoryVideoExporter.WIDTH,
                                    StoryVideoExporter.HEIGHT,
                                    storyFrameTimeSec(frame, fps),
                                )
                            } finally {
                                live.release()
                            }
                        },
                        isCancelled = { isCancelled() || !geometry.totalMeters.isFinite() },
                        onProgress = { fraction -> onProgress(0.03f + 0.97f * fraction) },
                    )
                }
            } finally {
                producer.cancel()
                frames.close()
                drain(frames)
            }
        }
    }

    @Suppress("SwallowedException")
    private suspend fun writeCover(
        host: StoryReplayMapHost,
        plan: StoryPlan,
        renderer: StoryFrameRenderer,
        directory: File,
        stamp: Long,
    ): File? {
        val file = File(directory, StoryFileNames.cover(plan, stamp))
        val finalStart = plan.segments.lastOrNull { it.type == StorySegmentType.FINAL }?.startSec
            ?: (plan.durationSec - 1f).coerceAtLeast(0f)
        val timeSec = finalStart + 1f
        val live = host.renderFrame(timeSec)
        val bitmap = Bitmap.createBitmap(StoryVideoExporter.WIDTH, StoryVideoExporter.HEIGHT, Bitmap.Config.ARGB_8888)
        try {
            val canvas = Canvas(bitmap)
            renderer.renderLive(
                canvas = canvas,
                plan = plan,
                timeSec = timeSec,
                width = StoryVideoExporter.WIDTH,
                height = StoryVideoExporter.HEIGHT,
                snapshot = StoryMapSnapshot(
                    bitmap = live.bitmap,
                    routePixels = live.routePixels,
                    startPixel = live.startPixel,
                    endPixel = live.endPixel,
                    routeProgress = live.routeProgress,
                    routeBreaks = live.routeBreaks,
                ),
            )
            StoryFilm.drawGrain(canvas, StoryVideoExporter.WIDTH, StoryVideoExporter.HEIGHT, timeSec)
            file.outputStream().use { output ->
                check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, output)) {
                    "Não foi possível salvar a capa do replay 3D."
                }
            }
            return file
        } catch (error: Throwable) {
            runCatching { file.delete() }
            return null
        } finally {
            live.release()
            bitmap.recycle()
        }
    }

    private fun writePoster(
        plan: StoryPlan,
        recipe: StoryRecipe,
        palette: StoryPalette,
        directory: File,
        stamp: Long,
    ): File? {
        val file = File(directory, StoryFileNames.poster(plan, stamp))
        return try {
            val written = file.outputStream().use { output ->
                StoryPosterRenderer(palette, typeface, defaultLogoBitmap)
                    .writePng(plan, recipe, output)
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

    private fun publish(file: File, cover: File?, poster: File?): StoryExportResult {
        val coverUri = cover?.let { image -> runCatching { publisher.publish(image).uri }.getOrNull() }
        val posterUri = poster?.let { image -> runCatching { publisher.publish(image).uri }.getOrNull() }
        return StoryExportResult(
            uri = publisher.publishVideo(file).uri,
            savedToGallery = true,
            coverUri = coverUri,
            posterUri = posterUri,
        )
    }

    private fun drain(frames: Channel<StoryLiveFrame>) {
        while (true) {
            val frame = frames.tryReceive().getOrNull() ?: return
            frame.release()
        }
    }
}
