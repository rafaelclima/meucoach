package com.meucoach.app.ui.activitydetail

import android.graphics.Bitmap
import com.meucoach.core.domain.story.ArtFormat
import com.meucoach.core.domain.story.ArtPhotoRef
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.assertj.core.api.Assertions.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ArtPhotoPreviewCacheTest {
    private val photo = ArtPhotoRef(
        photoId = "123e4567-e89b-12d3-a456-426614174000",
        activityId = "activity-1",
    )

    private fun bitmap(): Bitmap = Bitmap.createBitmap(2, 2, Bitmap.Config.ARGB_8888)

    @Test
    fun `concurrent requests for the same key share one decode`() = runTest {
        var calls = 0
        val gate = CompletableDeferred<Unit>()
        val decoded = bitmap()
        val cache = ArtPhotoPreviewCache { _, _, _ ->
            calls++
            gate.await()
            decoded
        }

        val first = async { cache.load(photo, ArtFormat.PORTRAIT_4_5, 540) }
        val second = async { cache.load(photo, ArtFormat.PORTRAIT_4_5, 540) }
        runCurrent()
        gate.complete(Unit)

        assertThat(first.await()).isSameAs(decoded)
        assertThat(second.await()).isSameAs(decoded)
        assertThat(calls).isEqualTo(1)
    }

    @Test
    fun `cache hits by key and keeps at most two crops`() = runTest {
        var calls = 0
        val cache = ArtPhotoPreviewCache { _, _, _ ->
            calls++
            bitmap()
        }

        val first = checkNotNull(cache.load(photo, ArtFormat.PORTRAIT_4_5, 540))
        val second = checkNotNull(cache.load(photo, ArtFormat.SQUARE, 540))
        val third = checkNotNull(cache.load(photo, ArtFormat.PORTRAIT_9_16, 540))
        assertThat(calls).isEqualTo(3)

        assertThat(cache.load(photo, ArtFormat.PORTRAIT_9_16, 540)).isSameAs(third)
        assertThat(calls).isEqualTo(3)

        // The oldest entry (4:5) was evicted; loading it decodes again.
        val reloaded = checkNotNull(cache.load(photo, ArtFormat.PORTRAIT_4_5, 540))
        assertThat(calls).isEqualTo(4)
        assertThat(reloaded).isNotSameAs(first)
        assertThat(second.isRecycled).isFalse()
    }

    @Test
    fun `clear drops references without recycling bitmaps`() = runTest {
        var calls = 0
        val decoded = bitmap()
        val cache = ArtPhotoPreviewCache { _, _, _ ->
            calls++
            decoded
        }

        assertThat(cache.load(photo, ArtFormat.PORTRAIT_4_5, 540)).isSameAs(decoded)
        cache.clear()

        assertThat(decoded.isRecycled).isFalse()
        assertThat(cache.load(photo, ArtFormat.PORTRAIT_4_5, 540)).isSameAs(decoded)
        assertThat(calls).isEqualTo(2)
    }

    @Test
    fun `failures and cancellations are not cached`() = runTest {
        var calls = 0
        val decoded = bitmap()
        val cache = ArtPhotoPreviewCache { _, _, _ ->
            calls++
            when (calls) {
                1 -> throw CancellationException("cancelled")
                2 -> throw IllegalStateException("boom")
                else -> decoded
            }
        }

        val cancelled = runCatching { cache.load(photo, ArtFormat.PORTRAIT_4_5, 540) }
        assertThat(cancelled.exceptionOrNull()).isInstanceOf(CancellationException::class.java)

        val failed = runCatching { cache.load(photo, ArtFormat.PORTRAIT_4_5, 540) }
        assertThat(failed.exceptionOrNull()).isInstanceOf(IllegalStateException::class.java)

        assertThat(cache.load(photo, ArtFormat.PORTRAIT_4_5, 540)).isSameAs(decoded)
        assertThat(calls).isEqualTo(3)
    }
}
