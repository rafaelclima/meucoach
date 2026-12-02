package com.meucoach.core.domain.story

/**
 * Surface a route line is painted on. The renderers work at different design
 * scales (video overlay, transparent/photo art, poster), so the same stroke
 * resolves to different absolute widths per surface while keeping one optical
 * identity (ADR 0062, foto viva).
 */
enum class StoryRouteSurface { VIDEO, ART, POSTER }

/** Design-pixel widths of a route stroke on one surface. */
data class StoryStrokeWidths(val casing: Float, val line: Float, val traveled: Float) {
    init {
        require(casing > 0f && line > 0f && traveled > 0f) { "Stroke widths must be positive" }
        require(casing >= line) { "The casing must cover the line" }
    }
}

/**
 * Width table of the shared stroke catalog (ADR 0062). Existing strokes keep
 * their exact widths; [StoryRouteStroke.FINE] is a true hairline (line ~3 px
 * with a minimal shell) so lapped loops read as separate threads instead of
 * one merged band. Pure so preview, export, art and poster cannot drift.
 */
fun storyStrokeWidths(stroke: StoryRouteStroke, surface: StoryRouteSurface): StoryStrokeWidths = when (surface) {
    StoryRouteSurface.VIDEO -> when (stroke) {
        StoryRouteStroke.FINE -> StoryStrokeWidths(casing = 5f, line = 2.5f, traveled = 2.5f)

        StoryRouteStroke.SOLID,
        StoryRouteStroke.NEON,
        StoryRouteStroke.DASHED,
        StoryRouteStroke.DOTTED,
        -> StoryStrokeWidths(casing = 19f, line = 10f, traveled = 11f)
    }

    StoryRouteSurface.ART -> when (stroke) {
        StoryRouteStroke.FINE -> StoryStrokeWidths(casing = 6f, line = 3f, traveled = 3f)

        StoryRouteStroke.SOLID,
        StoryRouteStroke.NEON,
        StoryRouteStroke.DASHED,
        StoryRouteStroke.DOTTED,
        -> StoryStrokeWidths(casing = 30f, line = 14f, traveled = 14f)
    }

    StoryRouteSurface.POSTER -> when (stroke) {
        StoryRouteStroke.FINE -> StoryStrokeWidths(casing = 5f, line = 3f, traveled = 3f)

        StoryRouteStroke.SOLID,
        StoryRouteStroke.NEON,
        StoryRouteStroke.DASHED,
        StoryRouteStroke.DOTTED,
        -> StoryStrokeWidths(casing = 20f, line = 12f, traveled = 12f)
    }
}
