package com.meucoach.app.story

import android.graphics.Bitmap
import android.graphics.Canvas
import android.media.Image
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaCodecList
import android.media.MediaFormat
import android.media.MediaMuxer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.Executors
import kotlin.math.roundToInt

/**
 * Stateless H.264 frame loop shared by the map story and the foto viva
 * (ADR 0062 §7). The caller owns what each frame draws; the encoder only
 * owns the codec, the YUV conversion and the muxer. Extracted verbatim from
 * [CanvasStoryVideoExporter] so the map path keeps one codec loop.
 */
internal object StoryMp4Encoder {
    // Verbatim move from CanvasStoryVideoExporter (see the deleted baseline
    // entries): the loop keeps its complexity budget instead of duplicating it.
    @Suppress("CyclomaticComplexMethod")
    suspend fun encode(
        output: File,
        fps: Int,
        frameCount: Int,
        bitrate: Int,
        renderFrame: (canvas: Canvas, frame: Int) -> Unit,
        isCancelled: () -> Boolean,
        onProgress: suspend (progress: Float) -> Unit,
    ) {
        val codecInfo = selectEncoder()
        val codec = MediaCodec.createByCodecName(codecInfo.name)
        val muxer = MediaMuxer(output.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        var muxerStarted = false
        var trackIndex = -1
        val info = MediaCodec.BufferInfo()
        val bitmap = Bitmap.createBitmap(StoryVideoExporter.WIDTH, StoryVideoExporter.HEIGHT, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val yuvSize = StoryVideoExporter.WIDTH * StoryVideoExporter.HEIGHT * 3 / 2
        val useSurface = supportsSurface(codecInfo)
        var pixels: IntArray? = null
        var luma: ByteArray? = null
        var chroma: ByteArray? = null
        var inputSurface: android.view.Surface? = null
        var glEncoder: StorySurfaceEncoder? = null

        fun drain(endOfStream: Boolean) {
            var idle = 0
            while (true) {
                val outIndex = codec.dequeueOutputBuffer(info, if (endOfStream) 10_000L else 0L)
                when {
                    outIndex == MediaCodec.INFO_TRY_AGAIN_LATER -> {
                        if (!endOfStream || idle++ > 50) return
                    }

                    outIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        trackIndex = muxer.addTrack(codec.outputFormat)
                        muxer.start()
                        muxerStarted = true
                    }

                    outIndex >= 0 -> {
                        val buffer = codec.getOutputBuffer(outIndex)
                        val isConfig = info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG != 0
                        if (buffer != null && info.size > 0 && !isConfig) {
                            check(muxerStarted) { "Muxer não iniciou antes do primeiro frame." }
                            buffer.position(info.offset)
                            buffer.limit(info.offset + info.size)
                            muxer.writeSampleData(trackIndex, buffer, info)
                        }
                        val end = info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0
                        codec.releaseOutputBuffer(outIndex, false)
                        if (end) return
                    }
                }
            }
        }

        try {
            val format = MediaFormat.createVideoFormat(
                MIME,
                StoryVideoExporter.WIDTH,
                StoryVideoExporter.HEIGHT,
            ).apply {
                setInteger(
                    MediaFormat.KEY_COLOR_FORMAT,
                    if (useSurface) {
                        MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface
                    } else {
                        MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Flexible
                    },
                )
                setInteger(MediaFormat.KEY_FRAME_RATE, fps)
                setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
                applyStoryEncoderSettings(
                    supportsHighProfile41 = supportsHighProfile41(codecInfo),
                    supportsVbr = supportsVbr(codecInfo),
                    bitrate = bitrate,
                )
            }
            codec.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            if (useSurface) {
                inputSurface = codec.createInputSurface()
                // Grafika order: EGL surface first, then start the codec, so the
                // producer is attached before the first buffer arrives.
                glEncoder = StorySurfaceEncoder(inputSurface)
            }
            codec.start()

            for (frame in 0 until frameCount) {
                if (isCancelled()) {
                    throw CancellationException("Geração do story cancelada.")
                }
                renderFrame(canvas, frame)
                val encoder = glEncoder
                if (encoder != null) {
                    encoder.draw(bitmap, storyFrameTimeNs(frame, fps))
                } else {
                    val inputIndex = codec.dequeueInputBuffer(10_000L)
                    check(inputIndex >= 0) { "Encoder sem buffer de entrada." }
                    val image = codec.getInputImage(inputIndex)
                        ?: error("Encoder sem entrada de imagem YUV.")
                    val pixelBuffer = pixels ?: IntArray(StoryVideoExporter.WIDTH * StoryVideoExporter.HEIGHT)
                        .also { pixels = it }
                    val lumaBuffer = luma ?: ByteArray(StoryVideoExporter.WIDTH * StoryVideoExporter.HEIGHT)
                        .also { luma = it }
                    val chromaBuffer = chroma ?: ByteArray(StoryVideoExporter.WIDTH * StoryVideoExporter.HEIGHT / 2)
                        .also { chroma = it }
                    fillImage(bitmap, image, pixelBuffer, lumaBuffer, chromaBuffer)
                    codec.queueInputBuffer(
                        inputIndex,
                        0,
                        yuvSize,
                        storyFrameTimeUs(frame, fps),
                        0,
                    )
                }
                drain(endOfStream = false)
                if (frame % PROGRESS_EVERY_FRAMES == 0) onProgress(frame.toFloat() / frameCount)
            }

            if (isCancelled()) {
                throw CancellationException("Geração do story cancelada.")
            }
            if (glEncoder != null) {
                codec.signalEndOfInputStream()
            } else {
                val inputIndex = codec.dequeueInputBuffer(10_000L)
                check(inputIndex >= 0) { "Encoder sem buffer para finalizar." }
                codec.queueInputBuffer(
                    inputIndex,
                    0,
                    0,
                    storyFrameTimeUs(frameCount, fps),
                    MediaCodec.BUFFER_FLAG_END_OF_STREAM,
                )
            }
            drain(endOfStream = true)
            onProgress(1f)
        } finally {
            glEncoder?.release()
            runCatching { codec.stop() }
            codec.release()
            inputSurface?.release()
            if (muxerStarted) runCatching { muxer.stop() }
            runCatching { muxer.release() }
            // ENC-08: the 1080×1920 ARGB frame (~8 MB) is per-export scratch;
            // release the native memory instead of waiting for the GC.
            runCatching { bitmap.recycle() }
        }
    }

    /**
     * Runs [block] on a dedicated encoder thread. EGL contexts are bound to
     * the thread that made them current; a shared pool could resume the loop
     * on another thread and break the encoder Surface (EGL_BAD_ACCESS).
     */
    suspend fun <T> withEncoderThread(block: suspend CoroutineScope.() -> T): T {
        val dispatcher = Executors
            .newSingleThreadExecutor { runnable -> Thread(runnable, "story-encoder") }
            .asCoroutineDispatcher()
        return try {
            withContext(dispatcher, block)
        } finally {
            dispatcher.close()
        }
    }

    /** The coroutine [Job] behind [withEncoderThread]; polling it stops the loop. */
    suspend fun encoderJobActive(): Boolean = currentCoroutineContext()[Job]?.isActive == true

    private fun selectEncoder(): MediaCodecInfo {
        val encoders = MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos.filter { info ->
            info.isEncoder && info.supportedTypes.any { it.equals(MIME, ignoreCase = true) }
        }
        return encoders.firstOrNull { supportsSurface(it) }
            ?: encoders.firstOrNull { supportsFlexibleYuv(it) }
            ?: error("Nenhum encoder H.264 compatível neste aparelho.")
    }

    private fun supportsSurface(info: MediaCodecInfo): Boolean =
        info.colorFormats().contains(MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)

    private fun supportsFlexibleYuv(info: MediaCodecInfo): Boolean =
        info.colorFormats().contains(MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Flexible)

    /** Some encoders list High at 4.0/4.2 but not 4.1; only declare an exact match. */
    private fun supportsHighProfile41(info: MediaCodecInfo): Boolean = runCatching {
        info.getCapabilitiesForType(MIME).profileLevels.any {
            it.profile == MediaCodecInfo.CodecProfileLevel.AVCProfileHigh &&
                it.level == MediaCodecInfo.CodecProfileLevel.AVCLevel41
        }
    }.getOrDefault(false)

    private fun supportsVbr(info: MediaCodecInfo): Boolean = runCatching {
        info.getCapabilitiesForType(MIME).encoderCapabilities
            ?.isBitrateModeSupported(MediaCodecInfo.EncoderCapabilities.BITRATE_MODE_VBR) == true
    }.getOrDefault(false)

    private fun MediaCodecInfo.colorFormats(): IntArray = getCapabilitiesForType(MIME).colorFormats

    /**
     * Converts the rendered ARGB frame into the encoder's YUV420 planes.
     *
     * The planes are filled into reusable [luma]/[chroma] byte arrays and then
     * copied in bulk rows; writing one byte at a time through the direct
     * ByteBuffer crosses into native code ~3M times per frame. Layouts the
     * fast path cannot describe fall back to the original per-pixel write.
     */
    private fun fillImage(bitmap: Bitmap, image: Image, pixels: IntArray, luma: ByteArray, chroma: ByteArray) {
        bitmap.getPixels(pixels, 0, StoryVideoExporter.WIDTH, 0, 0, StoryVideoExporter.WIDTH, StoryVideoExporter.HEIGHT)
        val yPlane = image.planes[0]
        val uPlane = image.planes[1]
        val vPlane = image.planes.getOrNull(2)
        if (yPlane.pixelStride != 1) {
            fillPerPixel(pixels, yPlane, uPlane, vPlane)
            return
        }

        for (y in 0 until StoryVideoExporter.HEIGHT) {
            val row = y * StoryVideoExporter.WIDTH
            for (x in 0 until StoryVideoExporter.WIDTH) {
                val color = pixels[row + x]
                val red = (color shr 16) and 0xff
                val green = (color shr 8) and 0xff
                val blue = color and 0xff
                luma[row + x] = (((66 * red + 129 * green + 25 * blue + 128) shr 8) + 16).toByte()
            }
        }
        writePlaneRows(yPlane, luma, StoryVideoExporter.WIDTH, StoryVideoExporter.HEIGHT)

        if (vPlane == null) {
            // Semi-planar: U and V interleaved, two bytes per sample (pixelStride 2).
            if (uPlane.pixelStride != 2) {
                fillPerPixel(pixels, yPlane, uPlane, vPlane)
                return
            }
            for (y in 0 until StoryVideoExporter.HEIGHT step 2) {
                val uvRow = (y / 2) * StoryVideoExporter.WIDTH
                val pixelRow = y * StoryVideoExporter.WIDTH
                for (x in 0 until StoryVideoExporter.WIDTH step 2) {
                    val color = pixels[pixelRow + x]
                    val red = (color shr 16) and 0xff
                    val green = (color shr 8) and 0xff
                    val blue = color and 0xff
                    chroma[uvRow + x] = (((-38 * red - 74 * green + 112 * blue + 128) shr 8) + 128).toByte()
                    chroma[uvRow + x + 1] = (((112 * red - 94 * green - 18 * blue + 128) shr 8) + 128).toByte()
                }
            }
            writePlaneRows(uPlane, chroma, StoryVideoExporter.WIDTH, StoryVideoExporter.HEIGHT / 2)
            return
        }

        if (uPlane.pixelStride != 1 || vPlane.pixelStride != 1) {
            fillPerPixel(pixels, yPlane, uPlane, vPlane)
            return
        }
        val halfWidth = StoryVideoExporter.WIDTH / 2
        val vOffset = StoryVideoExporter.WIDTH * StoryVideoExporter.HEIGHT / 4
        for (y in 0 until StoryVideoExporter.HEIGHT step 2) {
            val row = (y / 2) * halfWidth
            val pixelRow = y * StoryVideoExporter.WIDTH
            for (x in 0 until StoryVideoExporter.WIDTH step 2) {
                val color = pixels[pixelRow + x]
                val red = (color shr 16) and 0xff
                val green = (color shr 8) and 0xff
                val blue = color and 0xff
                chroma[row + x / 2] = (((-38 * red - 74 * green + 112 * blue + 128) shr 8) + 128).toByte()
                chroma[vOffset + row + x / 2] = (((112 * red - 94 * green - 18 * blue + 128) shr 8) + 128).toByte()
            }
        }
        writePlaneRows(uPlane, chroma, halfWidth, StoryVideoExporter.HEIGHT / 2)
        writePlaneRows(vPlane, chroma, halfWidth, StoryVideoExporter.HEIGHT / 2, start = vOffset)
    }

    /** Bulk copy into a plane, honouring any row padding the encoder reports. */
    private fun writePlaneRows(plane: Image.Plane, bytes: ByteArray, rowLength: Int, rows: Int, start: Int = 0) {
        val buffer = plane.buffer
        if (plane.rowStride == rowLength) {
            buffer.position(0)
            buffer.put(bytes, start, rowLength * rows)
            return
        }
        for (row in 0 until rows) {
            buffer.position(row * plane.rowStride)
            buffer.put(bytes, start + row * rowLength, rowLength)
        }
    }

    /** Encoder layouts outside the common YUV420 ones: slow but always correct. */
    @Suppress("NestedBlockDepth")
    private fun fillPerPixel(pixels: IntArray, yPlane: Image.Plane, uPlane: Image.Plane, vPlane: Image.Plane?) {
        for (y in 0 until StoryVideoExporter.HEIGHT) {
            for (x in 0 until StoryVideoExporter.WIDTH) {
                val color = pixels[y * StoryVideoExporter.WIDTH + x]
                val red = (color shr 16) and 0xff
                val green = (color shr 8) and 0xff
                val blue = color and 0xff
                val yValue = ((66 * red + 129 * green + 25 * blue + 128) shr 8) + 16
                yPlane.buffer.put(y * yPlane.rowStride + x * yPlane.pixelStride, yValue.toByte())
                if (y % 2 == 0 && x % 2 == 0) {
                    val uValue = ((-38 * red - 74 * green + 112 * blue + 128) shr 8) + 128
                    val vValue = ((112 * red - 94 * green - 18 * blue + 128) shr 8) + 128
                    val uIndex = (y / 2) * uPlane.rowStride + (x / 2) * uPlane.pixelStride
                    uPlane.buffer.put(uIndex, uValue.toByte())
                    if (vPlane == null) {
                        uPlane.buffer.put(uIndex + uPlane.pixelStride, vValue.toByte())
                    } else {
                        val vIndex = (y / 2) * vPlane.rowStride + (x / 2) * vPlane.pixelStride
                        vPlane.buffer.put(vIndex, vValue.toByte())
                    }
                }
            }
        }
    }

    private const val MIME = "video/avc"

    /** Progress callback stays cheap for the encoder loop; callers throttle further. */
    private const val PROGRESS_EVERY_FRAMES = 12
}
