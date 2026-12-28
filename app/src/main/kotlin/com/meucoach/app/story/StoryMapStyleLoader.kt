package com.meucoach.app.story

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.meucoach.core.domain.story.StoryMapStyle
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Resolves the customized OpenFreeMap style document used by both the offline
 * snapshot renderer and the live 3D replay. The disk cache and the in-memory
 * cache are shared, so opening the Studio and then rendering the replay never
 * downloads the same style twice.
 */
@Singleton
class StoryMapStyleLoader @Inject constructor(
    @ApplicationContext private val context: Context,
    private val tileSource: StoryTileSource,
) {
    private val cachedStyles = ConcurrentHashMap<StoryMapStyle, String>()

    fun hasNetwork(): Boolean {
        val manager = context.getSystemService(ConnectivityManager::class.java) ?: return true
        val network = manager.activeNetwork ?: return false
        val capabilities = manager.getNetworkCapabilities(network) ?: return false
        return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    suspend fun load(style: StoryMapStyle): String {
        cached(style)?.let { return it }
        val json = runCatching {
            withContext(Dispatchers.IO) {
                val connection = (URL(tileSource.styleUrl).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 10_000
                    readTimeout = 15_000
                    requestMethod = "GET"
                    setRequestProperty("User-Agent", "MeuCoach/0.1 (Android)")
                    instanceFollowRedirects = true
                }
                val body = connection.getInputStream().bufferedReader().use { it.readText() }
                tileSource.customize(body, style)
            }
        }.getOrElse { error ->
            if (error is CancellationException) throw error
            if (style == StoryMapStyle.TERRAIN) {
                // No relief overlay without the style download; keep the story usable.
                return load(StoryMapStyle.CLASSIC)
            }
            return OSM_RASTER_STYLE
        }
        cachedStyles[style] = json
        if (json != OSM_RASTER_STYLE) {
            withContext(Dispatchers.IO) {
                StoryMapDiskCache.writeStyle(context.cacheDir, style, json)
            }
        }
        return json
    }

    /**
     * Reads the style from cache before touching the network (worker/preview).
     * The in-memory hit stays immediate; the disk fallback always hops to IO so
     * callers on Main never read the style file synchronously.
     */
    suspend fun cached(style: StoryMapStyle): String? {
        cachedStyles[style]?.let { return it }
        val disk = withContext(Dispatchers.IO) {
            StoryMapDiskCache.readStyle(context.cacheDir, style)
        } ?: return null
        cachedStyles[style] = disk
        return disk
    }

    private companion object {
        // Fallback when OpenFreeMap is unreachable: inline OSM raster tiles, no key.
        val OSM_RASTER_STYLE = """
            {
              "version": 8,
              "sources": {
                "osm": {
                  "type": "raster",
                  "tiles": ["https://tile.openstreetmap.org/{z}/{x}/{y}.png"],
                  "tileSize": 256,
                  "maxzoom": 19,
                  "attribution": "© OpenStreetMap contributors"
                }
              },
              "layers": [
                { "id": "osm", "type": "raster", "source": "osm" }
              ]
            }
        """.trimIndent()
    }
}
