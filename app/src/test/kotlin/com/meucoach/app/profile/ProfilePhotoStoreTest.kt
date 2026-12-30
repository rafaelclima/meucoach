package com.meucoach.app.profile

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.assertj.core.api.Assertions.assertThat
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.ByteArrayInputStream
import java.io.File
import java.io.FileNotFoundException

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ProfilePhotoStoreTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private lateinit var store: ProfilePhotoStore
    private var uriCounter = 0

    @Before
    fun setUp() {
        File(context.filesDir, PROFILE_DIRECTORY).deleteRecursively()
        store = ProfilePhotoStore(context)
    }

    @Test
    fun `sample size follows the largest dimension`() {
        assertThat(ProfilePhotoSampling.sampleSize(512, 512, 512)).isEqualTo(1)
        assertThat(ProfilePhotoSampling.sampleSize(513, 100, 512)).isEqualTo(2)
        assertThat(ProfilePhotoSampling.sampleSize(1024, 768, 512)).isEqualTo(2)
        assertThat(ProfilePhotoSampling.sampleSize(4000, 400, 512)).isEqualTo(8)
        assertThat(ProfilePhotoSampling.sampleSize(400, 4000, 512)).isEqualTo(8)
        assertThat(ProfilePhotoSampling.sampleSize(200, 100, 512)).isEqualTo(1)
        assertThat(ProfilePhotoSampling.sampleSize(0, 400, 512)).isEqualTo(1)
        assertThat(ProfilePhotoSampling.sampleSize(400, 0, 512)).isEqualTo(1)
        assertThat(ProfilePhotoSampling.sampleSize(400, 400, 0)).isEqualTo(1)
    }

    @Test
    fun `save writes a decodable jpeg to a unique private file`() = runBlocking<Unit> {
        val path = store.save(uriFor(jpegBytes(24, 16)))

        assertThat(path).isNotNull()
        val file = File(checkNotNull(path))
        assertThat(file).exists()
        assertThat(file.parentFile).isEqualTo(File(context.filesDir, PROFILE_DIRECTORY))
        assertThat(file.name).startsWith("avatar-").endsWith(".jpg").isNotEqualTo(LEGACY_NAME)
        assertThat(boundsOf(file)).isEqualTo(24 to 16)
        assertThat(store.load(path)?.let { it.width to it.height }).isEqualTo(24 to 16)
        assertThat(privateDirectory().listFiles { candidate -> candidate.name.endsWith(".tmp") }.orEmpty())
            .isEmpty()
    }

    @Test
    fun `two saves return distinct paths and keep both files`() = runBlocking<Unit> {
        val first = store.save(uriFor(jpegBytes(16, 16)))
        val second = store.save(uriFor(jpegBytes(16, 16)))

        assertThat(second).isNotNull()
        assertThat(first).isNotNull()
        assertThat(second).isNotEqualTo(first)
        assertThat(File(checkNotNull(first))).exists()
        assertThat(File(checkNotNull(second))).exists()
    }

    @Test
    fun `a very wide image is downsampled by its largest side`() = runBlocking<Unit> {
        val path = store.save(uriFor(jpegBytes(4000, 400)), maxSize = 512)

        val (width, height) = boundsOf(File(checkNotNull(path)))
        assertThat(width).isLessThanOrEqualTo(512)
        assertThat(width).isGreaterThan(0)
        assertThat(height).isGreaterThan(0)
    }

    @Test
    fun `exif orientation is applied to the stored copy`() = runBlocking<Unit> {
        val path = store.save(
            uriFor(jpegBytes(width = 40, height = 20, orientation = ExifInterface.ORIENTATION_ROTATE_90)),
        )

        assertThat(boundsOf(File(checkNotNull(path)))).isEqualTo(20 to 40)
    }

    @Test
    fun `invalid bytes and unreadable uris return null without throwing`() = runBlocking<Unit> {
        assertThat(store.save(uriFor("not an image".toByteArray()))).isNull()
        assertThat(store.save(brokenUri())).isNull()
        assertThat(privateDirectory().listFiles().orEmpty()).isEmpty()
    }

    @Test
    fun `delete removes only direct children of the private directory`() = runBlocking<Unit> {
        val own = File(checkNotNull(store.save(uriFor(jpegBytes(8, 8)))))
        val outside = File(context.cacheDir, "outside-avatar.jpg").apply { writeText("outside") }
        val traversal = File(context.filesDir, "$PROFILE_DIRECTORY/../outside-avatar.jpg")

        store.delete(outside.absolutePath)
        store.delete(traversal.absolutePath)

        assertThat(outside).exists()
        store.delete(own.absolutePath)
        assertThat(own).doesNotExist()
    }

    @Test
    fun `load reads a legacy avatar file and files outside the private directory`() {
        val legacy = File(privateDirectory(), LEGACY_NAME).apply { parentFile?.mkdirs() }
        legacy.writeBytes(jpegBytes(12, 12))
        val external = File(context.cacheDir, "external-avatar-${uriCounter++}.jpg")
        external.writeBytes(jpegBytes(10, 10))

        assertThat(store.load(legacy.absolutePath, maxSize = 512)?.let { it.width to it.height })
            .isEqualTo(12 to 12)
        assertThat(store.load(external.absolutePath, maxSize = 512)?.let { it.width to it.height })
            .isEqualTo(10 to 10)
        assertThat(store.load(null)).isNull()
        assertThat(store.load("")).isNull()
        assertThat(store.load(File(context.cacheDir, "missing-avatar.jpg").absolutePath)).isNull()
    }

    @Test
    fun `clear removes the private directory`() = runBlocking<Unit> {
        val path = checkNotNull(store.save(uriFor(jpegBytes(8, 8))))

        assertThat(store.clear()).isTrue()
        assertThat(File(path)).doesNotExist()
    }

    private fun privateDirectory(): File = File(context.filesDir, PROFILE_DIRECTORY)

    private fun jpegBytes(width: Int, height: Int, orientation: Int? = null): ByteArray {
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(Color.RED)
        val file = File(context.cacheDir, "profile-source-${uriCounter++}.jpg")
        file.outputStream().use { output ->
            check(bitmap.compress(Bitmap.CompressFormat.JPEG, 95, output))
        }
        bitmap.recycle()
        if (orientation != null) {
            ExifInterface(file.absolutePath).apply {
                setAttribute(ExifInterface.TAG_ORIENTATION, orientation.toString())
                saveAttributes()
            }
        }
        return file.readBytes().also { file.delete() }
    }

    private fun uriFor(bytes: ByteArray): Uri {
        val uri = Uri.parse("content://test/profile-photo/${uriCounter++}")
        Shadows.shadowOf(context.contentResolver).registerInputStreamSupplier(uri) {
            ByteArrayInputStream(bytes)
        }
        return uri
    }

    private fun brokenUri(): Uri {
        val uri = Uri.parse("content://test/profile-photo/broken-${uriCounter++}")
        Shadows.shadowOf(context.contentResolver).registerInputStreamSupplier(uri) {
            throw FileNotFoundException("revoked")
        }
        return uri
    }

    private fun boundsOf(file: File): Pair<Int, Int> {
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, options)
        return options.outWidth to options.outHeight
    }

    private companion object {
        const val PROFILE_DIRECTORY = "profile"
        const val LEGACY_NAME = "avatar.jpg"
    }
}
