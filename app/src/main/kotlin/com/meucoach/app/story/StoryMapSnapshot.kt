package com.meucoach.app.story

import android.graphics.Bitmap
import android.graphics.PointF
import com.meucoach.core.domain.story.StoryGeoPoint

/**
 * Bitmap rendered by MapLibre plus the route projected by the same native
 * camera. [routePixels] are in bitmap pixels: the renderer scales them to the
 * video frame instead of reprojecting the geography with the Kotlin port.
 *
 * Production snapshots come from [MapBackgroundRenderer], which calls
 * `MapSnapshot.pixelForLatLng`; [fromFallback] exists only for tests and for a
 * documented emergency fallback (MAP-02/MAP-03).
 */
data class StoryMapSnapshot(
    val bitmap: Bitmap,
    val routePixels: List<PointF>,
    val startPixel: PointF? = routePixels.firstOrNull(),
    val endPixel: PointF? = routePixels.lastOrNull(),
    /**
     * Geographic fraction of each [routePixels] vertex, in route order. Live
     * chase frames use it to put the avatar at the runner's real position on a
     * pitched camera; the aerial path leaves it null and keeps PathMeasure.
     */
    val routeProgress: FloatArray? = null,
    /**
     * True at the first pixel of each visible contour. Pixels between two
     * contour starts form a hidden stretch and must not be connected, or the
     * route draws a chord across the frame when it passes behind the camera.
     */
    val routeBreaks: BooleanArray? = null,
) {
    init {
        require(bitmap.width > 0 && bitmap.height > 0) { "O snapshot precisa ter dimensões positivas." }
        require(routePixels.all { it.x.isFinite() && it.y.isFinite() }) {
            "Os pixels da rota precisam ser finitos."
        }
        require(routeProgress == null || routeProgress.size == routePixels.size) {
            "Cada pixel da rota precisa de um progresso correspondente."
        }
        require(routeProgress == null || routeProgress.all { it.isFinite() && it in 0f..1f }) {
            "O progresso da rota precisa estar entre 0 e 1."
        }
        require(routeBreaks == null || routeBreaks.size == routePixels.size) {
            "Cada pixel da rota precisa de uma quebra correspondente."
        }
    }

    companion object {
        /**
         * Emergency fallback: projects the route with the pure Kotlin port.
         * Never used by the production renderer, which requires the exact
         * pixels returned by MapLibre.
         */
        fun fromFallback(bitmap: Bitmap, camera: StoryMapCamera, geoPoints: List<StoryGeoPoint>): StoryMapSnapshot {
            val projection = StoryMapProjection(camera, bitmap.width, bitmap.height)
            val points = geoPoints.map { point ->
                val projected = projection.project(point.latitude, point.longitude)
                PointF(projected[0], projected[1])
            }
            return StoryMapSnapshot(bitmap = bitmap, routePixels = points)
        }
    }
}
