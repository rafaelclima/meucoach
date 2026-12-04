package com.meucoach.app.story

import android.graphics.Bitmap
import android.graphics.PointF
import android.os.Handler
import android.os.Looper
import android.view.TextureView
import com.meucoach.core.domain.story.StoryGeoPoint
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

/** One captured MapLibre frame plus the route projected by the same camera. */
internal data class StoryLiveFrame(
    val bitmap: Bitmap,
    val routePixels: List<PointF>,
    /** Geographic fraction of each [routePixels] vertex, in route order. */
    val routeProgress: FloatArray,
    /** True at the first pixel of each visible contour; hidden gaps are not connected. */
    val routeBreaks: BooleanArray,
    val startPixel: PointF?,
    val endPixel: PointF?,
    /** Returns the buffer to the host pool; must be called after drawing. */
    val release: () -> Unit,
)

/**
 * The UI-side MapView adapter. Kept behind an interface so the exporter can be
 * tested with a deterministic fake and so the Activity owns the GL lifecycle.
 */
internal interface StoryReplayMapHost {
    suspend fun prepare()
    suspend fun renderFrame(timeSec: Float): StoryLiveFrame
    fun release()
}

/**
 * Texture-mode MapView capture for the live 3D replay.
 *
 * The camera is set explicitly for every video timestamp and the host waits
 * for MapLibre to present a frame before reading the TextureView. That makes
 * the exported video independent of wall-clock frame rate: a slow device
 * renders fewer frames per second in real time but the MP4 still has exact
 * 30 fps timestamps.
 */
internal class MapViewReplayHost(
    private val mapView: MapView,
    private val plan: com.meucoach.core.domain.story.StoryPlan,
    private val geometry: StoryRouteGeometry,
    private val styleJson: String,
    private val captureWidth: Int = StoryVideoExporter.WIDTH,
    private val captureHeight: Int = StoryVideoExporter.HEIGHT,
) : StoryReplayMapHost {
    private val handler = Handler(Looper.getMainLooper())
    private val ready = CompletableDeferred<MapLibreMap>()
    private val started = AtomicBoolean(false)
    private val pool = Channel<Bitmap>(capacity = 2)
    private val allBuffers = mutableListOf<Bitmap>()
    private var textureView: TextureView? = null
    private var map: MapLibreMap? = null
    private var lastCamera: StoryLiveCamera? = null

    /** On-screen route preview; called on the main thread after each capture. */
    var previewListener: ((List<PointF>, BooleanArray, PointF?) -> Unit)? = null

    init {
        repeat(2) {
            val bitmap = Bitmap.createBitmap(captureWidth, captureHeight, Bitmap.Config.ARGB_8888)
            allBuffers += bitmap
            pool.trySend(bitmap)
        }
    }

    override suspend fun prepare() {
        withContext(Dispatchers.Main.immediate) {
            if (!started.compareAndSet(false, true)) {
                ready.await()
                return@withContext
            }
            textureView = mapView.renderView as? TextureView
            checkNotNull(textureView) { "O mapa 3D precisa do renderer TextureView." }
            mapView.getMapAsync { mapLibreMap ->
                map = mapLibreMap
                mapLibreMap.uiSettings.apply {
                    isLogoEnabled = false
                    isAttributionEnabled = false
                    isCompassEnabled = false
                    isRotateGesturesEnabled = false
                    isTiltGesturesEnabled = false
                    isZoomGesturesEnabled = false
                    isScrollGesturesEnabled = false
                    isDoubleTapGesturesEnabled = false
                    isQuickZoomGesturesEnabled = false
                }
                mapLibreMap.setStyle(Style.Builder().fromJson(styleJson)) {
                    ready.complete(mapLibreMap)
                }
            }
            val loaded = withTimeoutOrNull(PREPARE_TIMEOUT_MS) { ready.await() }
                ?: error("O mapa 3D não carregou a tempo.")
            val texture = textureView ?: error("O mapa 3D não tem superfície.")
            awaitSurface(texture)
            loaded.cameraPosition = StoryChaseCamera.frame(
                plan = plan,
                geometry = geometry,
                timeSec = 0f,
                viewportWidth = texture.width,
                viewportHeight = texture.height,
            ).toCameraPosition()
        }
    }

    override suspend fun renderFrame(timeSec: Float): StoryLiveFrame = withContext(Dispatchers.Main.immediate) {
        val map = map ?: error("O mapa 3D não foi preparado.")
        val texture = textureView ?: error("O mapa 3D não tem superfície.")
        awaitSurface(texture)
        val bitmap = pool.receive()
        try {
            val camera = StoryChaseCamera.frame(
                plan = plan,
                geometry = geometry,
                timeSec = timeSec,
                viewportWidth = texture.width,
                viewportHeight = texture.height,
            )
            // The closing card freezes the camera for several seconds. Reusing
            // the presented texture avoids waiting for a render that the
            // renderer may not schedule while the camera is idle.
            if (camera != lastCamera) {
                awaitRenderedFrame(map, camera)
                lastCamera = camera
            }
            val captured = texture.getBitmap(bitmap)
            val release: () -> Unit
            if (captured === bitmap) {
                release = { returnToPool(bitmap) }
            } else {
                // Some API levels allocate a new bitmap when the supplied one
                // does not match the surface; keep the pool buffer free.
                returnToPool(bitmap)
                release = { captured.recycle() }
            }
            val route = projectRoute(map, texture, captured)
            check(route.pixels.size >= 2) { "O mapa 3D não projetou a rota." }
            val marker = projectPoint(
                map,
                texture,
                captured,
                geometry.pointAt(StoryMotion.progressAt(plan, timeSec)),
            )
            previewListener?.invoke(route.pixels, route.breaks, marker)
            StoryLiveFrame(
                bitmap = captured,
                routePixels = route.pixels,
                routeProgress = route.progress,
                routeBreaks = route.breaks,
                startPixel = route.pixels.first(),
                endPixel = route.pixels.last(),
                release = release,
            )
        } catch (error: Throwable) {
            returnToPool(bitmap)
            throw error
        }
    }

    override fun release() {
        pool.close()
        allBuffers.forEach { runCatching { it.recycle() } }
        allBuffers.clear()
    }

    private suspend fun awaitSurface(texture: TextureView) {
        val startedAt = android.os.SystemClock.elapsedRealtime()
        while (!texture.isAvailable || texture.width <= 0 || texture.height <= 0) {
            if (android.os.SystemClock.elapsedRealtime() - startedAt > SURFACE_TIMEOUT_MS) {
                error("A superfície do mapa 3D não ficou disponível.")
            }
            delay(16)
        }
    }

    /**
     * Sets the camera and waits for two presented frames. The extra frame
     * covers the camera update being queued after the frame already in flight.
     * An idle camera (card freeze) falls back to capturing the current surface.
     */
    private suspend fun awaitRenderedFrame(map: MapLibreMap, camera: StoryLiveCamera) {
        val rendered = CompletableDeferred<Unit>()
        val remaining = AtomicInteger(FRAMES_AFTER_CAMERA)
        val completed = AtomicBoolean(false)
        val listener = object : MapView.OnDidFinishRenderingFrameListener {
            override fun onDidFinishRenderingFrame(fullyRendered: Boolean, fps: Double, renderTimeMs: Double) {
                if (remaining.decrementAndGet() > 0) return
                if (!completed.compareAndSet(false, true)) return
                mapView.removeOnDidFinishRenderingFrameListener(this)
                handler.post { rendered.complete(Unit) }
            }
        }
        mapView.addOnDidFinishRenderingFrameListener(listener)
        map.cameraPosition = camera.toCameraPosition()
        val finished = withTimeoutOrNull(FRAME_TIMEOUT_MS) { rendered.await() }
        if (finished == null && completed.compareAndSet(false, true)) {
            mapView.removeOnDidFinishRenderingFrameListener(listener)
        }
    }

    private fun returnToPool(bitmap: Bitmap) {
        pool.trySend(bitmap)
    }

    private fun projectRoute(map: MapLibreMap, texture: TextureView, bitmap: Bitmap): ProjectedRoute {
        val scaleX = bitmap.width.toFloat() / texture.width
        val scaleY = bitmap.height.toFloat() / texture.height
        val region = map.projection.visibleRegion
        val corners = listOfNotNull(region.nearLeft, region.nearRight, region.farRight, region.farLeft)
            .map { StoryGeoPoint(it.latitude, it.longitude) }
        val projected = plan.geoPoints.mapIndexedNotNull { index, point ->
            val screen = map.projection.toScreenLocation(LatLng(point.latitude, point.longitude))
            val x = screen.x * scaleX
            val y = screen.y * scaleY
            // A point behind the camera can come back non-finite; dropping it
            // is safer than failing the whole export inside StoryMapSnapshot.
            if (x.isFinite() && y.isFinite()) {
                ProjectedVertex(
                    point = PointF(x, y),
                    progress = geometry.progressAt(index),
                    visible = StoryVisibleRegion.contains(corners, point),
                )
            } else {
                null
            }
        }
        check(projected.size >= 2) { "O mapa 3D não projetou a rota." }
        val contours = visibleContours(projected)
            .map { simplifyRoute(it, tolerancePx = ROUTE_SIMPLIFY_TOLERANCE_PX) }
            .filter { it.size >= 2 }
        check(contours.isNotEmpty()) { "O mapa 3D não deixou nenhum trecho visível da rota." }
        val vertices = contours.flatten()
        val breaks = BooleanArray(vertices.size)
        var start = 0
        contours.forEach { contour ->
            breaks[start] = true
            start += contour.size
        }
        return ProjectedRoute(
            pixels = vertices.map { it.point },
            progress = vertices.map { it.progress }.toFloatArray(),
            breaks = breaks,
        )
    }

    /**
     * Splits the route where it leaves the camera's visible ground quad. A
     * behind-camera or beyond-horizon vertex projects to a bounded but bogus
     * screen point; connecting it would paint a line across the frame.
     */
    private fun visibleContours(points: List<ProjectedVertex>): List<List<ProjectedVertex>> {
        val contours = mutableListOf<List<ProjectedVertex>>()
        var current = mutableListOf<ProjectedVertex>()
        fun flush() {
            if (current.size >= 2) contours += current
            current = mutableListOf()
        }
        points.forEach { vertex ->
            if (vertex.visible) {
                current += vertex
            } else {
                flush()
            }
        }
        flush()
        return contours
    }

    /**
     * A real GPS trace wobbles several metres between samples; at chase zoom
     * that turns a straight street into a wide, wavy band. Douglas–Peucker
     * keeps corners that deviate more than the tolerance and removes the
     * low-amplitude wobble along a straight street. Each retained pixel keeps
     * its geographic progress, so simplification never desyncs the avatar.
     * Contours are simplified one by one, so a hidden gap never becomes a
     * chord.
     */
    private fun simplifyRoute(points: List<ProjectedVertex>, tolerancePx: Float): List<ProjectedVertex> {
        if (points.size < 3) return points
        val toleranceSq = tolerancePx * tolerancePx
        val keep = BooleanArray(points.size)
        keep[0] = true
        keep[points.lastIndex] = true
        simplifySegment(points, 0, points.lastIndex, toleranceSq, keep)
        val simplified = points.filterIndexed { index, _ -> keep[index] }
        return if (simplified.size >= 2) simplified else points
    }

    private fun simplifySegment(
        points: List<ProjectedVertex>,
        first: Int,
        last: Int,
        toleranceSq: Float,
        keep: BooleanArray,
    ) {
        if (last <= first + 1) return
        var farthest = -1
        var farthestSq = toleranceSq
        val start = points[first].point
        val end = points[last].point
        for (index in first + 1 until last) {
            val distanceSq = distanceToSegmentSq(points[index].point, start, end)
            if (distanceSq > farthestSq) {
                farthestSq = distanceSq
                farthest = index
            }
        }
        if (farthest < 0) return
        keep[farthest] = true
        simplifySegment(points, first, farthest, toleranceSq, keep)
        simplifySegment(points, farthest, last, toleranceSq, keep)
    }

    private fun distanceToSegmentSq(point: PointF, start: PointF, end: PointF): Float {
        val dx = end.x - start.x
        val dy = end.y - start.y
        val lengthSq = dx * dx + dy * dy
        if (lengthSq <= 1e-6f) {
            val px = point.x - start.x
            val py = point.y - start.y
            return px * px + py * py
        }
        val projection = (((point.x - start.x) * dx + (point.y - start.y) * dy) / lengthSq)
            .coerceIn(0f, 1f)
        val nearestX = start.x + projection * dx
        val nearestY = start.y + projection * dy
        val px = point.x - nearestX
        val py = point.y - nearestY
        return px * px + py * py
    }

    private fun projectPoint(map: MapLibreMap, texture: TextureView, bitmap: Bitmap, point: StoryGeoPoint): PointF? {
        val screen = map.projection.toScreenLocation(LatLng(point.latitude, point.longitude))
        val x = screen.x * bitmap.width.toFloat() / texture.width
        val y = screen.y * bitmap.height.toFloat() / texture.height
        return if (x.isFinite() && y.isFinite()) PointF(x, y) else null
    }

    private fun StoryLiveCamera.toCameraPosition(): CameraPosition = CameraPosition.Builder()
        .target(LatLng(latitude, longitude))
        .zoom(zoom)
        .tilt(pitchDegrees)
        .bearing(bearingDegrees)
        .build()

    private data class ProjectedRoute(val pixels: List<PointF>, val progress: FloatArray, val breaks: BooleanArray)

    private data class ProjectedVertex(val point: PointF, val progress: Float, val visible: Boolean)

    private companion object {
        const val PREPARE_TIMEOUT_MS = 20_000L
        const val SURFACE_TIMEOUT_MS = 10_000L
        const val FRAME_TIMEOUT_MS = 500L
        const val FRAMES_AFTER_CAMERA = 2

        /** ~7 px at 1080p: removes GPS wobble, preserves street corners. */
        const val ROUTE_SIMPLIFY_TOLERANCE_PX = 7f
    }
}
