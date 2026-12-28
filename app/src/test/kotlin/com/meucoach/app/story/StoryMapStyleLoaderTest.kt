package com.meucoach.app.story

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.meucoach.core.domain.story.StoryMapStyle
import kotlinx.coroutines.runBlocking
import org.assertj.core.api.Assertions.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class StoryMapStyleLoaderTest {
    private val context: Context get() = ApplicationProvider.getApplicationContext()

    private fun loader(onCustomize: () -> Unit): StoryMapStyleLoader = StoryMapStyleLoader(
        context = context,
        tileSource = object : StoryTileSource {
            override val name: String = "fake"

            override val styleUrl: String = "http://127.0.0.1:1/unreachable-style.json"

            override fun customize(json: String, style: StoryMapStyle): String {
                onCustomize()
                return json
            }
        },
    )

    @Test
    fun `cached style is read from disk without touching the network source`() {
        runBlocking {
            val style = StoryMapStyle.MEUCOACH_DARK
            val json = """{"version":8,"marker":"disk-cache-test"}"""
            StoryMapDiskCache.writeStyle(context.cacheDir, style, json)
            var customized = false

            val loader = loader { customized = true }

            assertThat(loader.cached(style)).isEqualTo(json)
            assertThat(loader.load(style)).isEqualTo(json)
            assertThat(customized).isFalse()
        }
    }

    @Test
    fun `cached style stays in memory after the disk file is removed`() {
        runBlocking {
            val style = StoryMapStyle.MEUCOACH_LIGHT
            val json = """{"version":8,"marker":"memory-cache-test"}"""
            StoryMapDiskCache.writeStyle(context.cacheDir, style, json)
            val loader = loader { error("network should not run for a cached style") }

            assertThat(loader.cached(style)).isEqualTo(json)
            assertThat(StoryMapDiskCache.styleFile(context.cacheDir, style).delete()).isTrue()
            assertThat(loader.cached(style)).isEqualTo(json)
        }
    }

    @Test
    fun `missing style returns null from cache`() {
        runBlocking {
            val style = StoryMapStyle.TERRAIN
            StoryMapDiskCache.styleFile(context.cacheDir, style).delete()

            assertThat(loader {}.cached(style)).isNull()
        }
    }
}
