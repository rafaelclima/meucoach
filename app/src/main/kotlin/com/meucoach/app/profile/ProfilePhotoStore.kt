package com.meucoach.app.profile

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import com.meucoach.app.story.ExifOrientation
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.max

/**
 * Copies the picked profile photo into app-private storage and downscales it.
 * Only a local path is persisted in the profile — no cloud, no broad storage
 * permission, and the original URI is not kept.
 *
 * Saves are atomic and never overwrite an existing file: the decoded JPEG is
 * written to a temporary file in the private directory, checked, and only then
 * renamed to a unique `avatar-<uuid>.jpg`. The caller owns deleting replaced
 * files (the onboarding flow keeps the picked photo as a draft until the
 * profile save commits it).
 */
@Singleton
class ProfilePhotoStore @Inject constructor(@ApplicationContext context: Context) {
    private val directory = File(context.filesDir, "profile")
    private val resolver = context.contentResolver

    /**
     * Decodes [uri], applies the EXIF orientation, and stores the result.
     * Returns the private absolute path, or null on any failure — never throws
     * (cancellation excepted).
     */
    @Suppress("SwallowedException") // Save failures intentionally degrade to null; the caller shows a neutral error.
    suspend fun save(uri: Uri, maxSize: Int = 512): String? = withContext(Dispatchers.IO) {
        if (maxSize <= 0) return@withContext null
        var decoded: Bitmap? = null
        var upright: Bitmap? = null
        var temporary: File? = null
        var committed: File? = null
        try {
            val orientation = readOrientation(uri)
            val bounds = readBounds(uri) ?: return@withContext null
            val sample = ProfilePhotoSampling.sampleSize(bounds.first, bounds.second, maxSize)
            decoded = decode(uri, sample) ?: return@withContext null
            upright = ExifOrientation.apply(decoded, orientation)
            directory.mkdirs()
            if (!directory.isDirectory) return@withContext null
            val id = UUID.randomUUID().toString()
            temporary = File(directory, "avatar-$id.tmp")
            committed = File(directory, "avatar-$id.jpg")
            if (!writeJpeg(upright, temporary)) return@withContext null
            if (!temporary.renameTo(committed)) return@withContext null
            committed.absolutePath
        } catch (cancellation: CancellationException) {
            temporary?.delete()
            committed?.delete()
            throw cancellation
        } catch (error: Exception) {
            null
        } finally {
            temporary?.delete()
            recycleDistinct(decoded, upright)
        }
    }

    /**
     * Loads the avatar downscaled for UI/video use; null when the file is gone.
     * Reads are not restricted to the private directory: exporters and tests
     * pass the persisted profile path (and test fixtures) here.
     */
    fun load(path: String?, maxSize: Int = 512): Bitmap? = ProfilePhotoSampling.decodeFile(path, maxSize)

    /** Deletes [path] only when it is a direct child of the private directory. */
    fun delete(path: String?) {
        if (path.isNullOrBlank()) return
        runCatching {
            val canonicalDirectory = directory.canonicalFile
            val canonicalFile = File(path).canonicalFile
            if (canonicalFile.parentFile == canonicalDirectory) canonicalFile.delete()
        }
    }

    /** Removes the private profile image directory on a full local reset. */
    fun clear(): Boolean = directory.deleteRecursively()

    private fun readOrientation(uri: Uri): Int = runCatching {
        resolver.openInputStream(uri)?.use { input ->
            ExifInterface(input).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL,
            )
        } ?: ExifInterface.ORIENTATION_NORMAL
    }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

    private fun readBounds(uri: Uri): Pair<Int, Int>? = runCatching {
        resolver.openInputStream(uri)?.use { input ->
            val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeStream(input, null, options)
            if (options.outWidth <= 0 || options.outHeight <= 0) {
                null
            } else {
                options.outWidth to options.outHeight
            }
        }
    }.getOrNull()

    private fun decode(uri: Uri, sampleSize: Int): Bitmap? = runCatching {
        resolver.openInputStream(uri)?.use { input ->
            val options = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
                inScaled = false
            }
            BitmapFactory.decodeStream(input, null, options)
        }
    }.getOrNull()

    private fun writeJpeg(bitmap: Bitmap, file: File): Boolean {
        FileOutputStream(file).use { output ->
            if (!bitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, output)) return false
            output.fd.sync()
        }
        return true
    }

    private fun recycleDistinct(vararg bitmaps: Bitmap?) {
        val recycled = mutableListOf<Bitmap>()
        bitmaps.filterNotNull().forEach { bitmap ->
            if (recycled.none { it === bitmap }) {
                runCatching { bitmap.recycle() }
                recycled += bitmap
            }
        }
    }

    private companion object {
        const val JPEG_QUALITY = 90
    }
}

/** Pure downsample math and bounded file decode shared by the store and the UI. */
internal object ProfilePhotoSampling {
    /**
     * Power-of-two sample that brings the largest dimension to at most
     * [maxSize] (approximately: the largest power of two not exceeding the
     * ratio), so very wide or tall images are not decoded at full size.
     */
    fun sampleSize(width: Int, height: Int, maxSize: Int): Int {
        if (width <= 0 || height <= 0 || maxSize <= 0) return 1
        var sample = 1
        val largest = max(width, height)
        while (largest / sample > maxSize) {
            sample *= 2
        }
        return sample
    }

    /** Decodes [path] downscaled so its largest side fits [maxSizePx]; null on failure. */
    fun decodeFile(path: String?, maxSizePx: Int): Bitmap? {
        if (path.isNullOrBlank() || maxSizePx <= 0) return null
        val file = File(path)
        if (!file.isFile) return null
        return runCatching {
            val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(path, options)
            if (options.outWidth <= 0 || options.outHeight <= 0) {
                null
            } else {
                options.inSampleSize = sampleSize(options.outWidth, options.outHeight, maxSizePx)
                options.inJustDecodeBounds = false
                BitmapFactory.decodeFile(path, options)
            }
        }.getOrNull()
    }
}
