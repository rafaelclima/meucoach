package com.meucoach.core.domain.story

/** Background of the art card (ADR 0061 §2.1); transparent remains the default. */
enum class ArtBackgroundMode { TRANSPARENT, PHOTO }

/**
 * Photo-mode backdrop of the text blocks (ADR 0075 §2.4). `ON` keeps the 58%
 * scrim from ADR 0061; `OFF` leaves the text direct on the photo. Ignored by
 * the transparent background.
 */
enum class ArtScrimMode { ON, OFF }

/** Independently movable groups of the art layout (ADR 0061 §2.4, ADR 0075 §2.5). */
enum class ArtBlock { DISTANCE, PACE_TIME, EXTRAS, ROUTE, BRAND }

/**
 * Preset that anchors the blocks before the per-block offsets are applied.
 * `STACK` (ADR 0075 §2.3) is the exception: it centers the metrics in a single
 * column and places the brand right after the route, forming one compact block.
 * `POSTER` é o modelo pôster 9:16 (foto full-bleed, sem scrim, número gigante,
 * TEMPO/PACE em duas colunas e rodapé com o logo MeuCoach e o dispositivo).
 */
enum class ArtTemplate { TOP, CENTER, BOTTOM, STACK, POSTER }

/**
 * Offset of one block as a fraction of the canvas: [dx] of the width and [dy]
 * of the height. Zero means the template position; offsets are applied after
 * the template and are never multiplied by the text scale. The range reaches
 * a full canvas so narrow blocks can still touch the free-region edges; the
 * box-aware clamp in the layout engine keeps every block on-screen, and the
 * Studio persists the effective value.
 */
data class ArtOffset(val dx: Float = 0f, val dy: Float = 0f) {
    init {
        require(dx.isFinite() && dy.isFinite()) { "Art offset must be finite (dx=$dx, dy=$dy)." }
        require(dx in MIN..MAX && dy in MIN..MAX) {
            "Art offset must stay within a full canvas (dx=$dx, dy=$dy)."
        }
    }

    companion object {
        const val MIN = -1f
        const val MAX = 1f
    }
}

/**
 * Position and scale of the art blocks. Each block keeps its own offset so
 * moving the distance never moves the route. [textScalePercent] multiplies
 * text sizes, line heights and internal paddings in the layout engine; the
 * brand, route and casing do not scale (ADR 0061 §2.4). The brand has an
 * offset but no removal (ADR 0075 §2.5).
 */
data class ArtLayout(
    val template: ArtTemplate = ArtTemplate.TOP,
    val distanceOffset: ArtOffset = ArtOffset(),
    val paceTimeOffset: ArtOffset = ArtOffset(),
    val extrasOffset: ArtOffset = ArtOffset(),
    val routeOffset: ArtOffset = ArtOffset(),
    /** The brand cannot be removed, but the user may move it (ADR 0075 §2.5). */
    val brandOffset: ArtOffset = ArtOffset(),
    val textScalePercent: Int = DEFAULT_TEXT_SCALE_PERCENT,
) {
    init {
        require(textScalePercent in MIN_TEXT_SCALE_PERCENT..MAX_TEXT_SCALE_PERCENT) {
            "Text scale must be between 80 and 130 percent: $textScalePercent."
        }
    }

    fun offset(block: ArtBlock): ArtOffset = when (block) {
        ArtBlock.DISTANCE -> distanceOffset
        ArtBlock.PACE_TIME -> paceTimeOffset
        ArtBlock.EXTRAS -> extrasOffset
        ArtBlock.ROUTE -> routeOffset
        ArtBlock.BRAND -> brandOffset
    }

    fun withOffset(block: ArtBlock, offset: ArtOffset): ArtLayout = when (block) {
        ArtBlock.DISTANCE -> copy(distanceOffset = offset)
        ArtBlock.PACE_TIME -> copy(paceTimeOffset = offset)
        ArtBlock.EXTRAS -> copy(extrasOffset = offset)
        ArtBlock.ROUTE -> copy(routeOffset = offset)
        ArtBlock.BRAND -> copy(brandOffset = offset)
    }

    companion object {
        const val MIN_TEXT_SCALE_PERCENT = 80
        const val MAX_TEXT_SCALE_PERCENT = 130
        const val DEFAULT_TEXT_SCALE_PERCENT = 100
    }
}

/**
 * Numeric layout values in design pixels of a 1080-wide canvas. The canvas
 * grows to the format height (1350/1080/1920); previews scale these values and
 * exports use them at 1080. The app measures the real text boxes and applies
 * the templates/offsets — the domain only owns the shared numbers, so preview,
 * export and clamp cannot drift (ADR 0061 §2.4).
 */
object ArtLayoutSpec {
    const val DESIGN_WIDTH = 1080

    const val MARGIN = 88
    const val BRAND_TOP = 84
    const val BRAND_HEIGHT = 44
    const val BRAND_GAP = 56
    const val BLOCK_GAP = 32
    const val ROUTE_GAP = 56
    const val ROUTE_INSET = 24
    const val MIN_ROUTE_SIDE = 280

    /**
     * Route square cap in design pixels. The square still fills the free space
     * of short cards (1:1 stays height-bound); on tall cards (4:5, 9:16) the
     * cap keeps the route from dominating the card, and the leftover space
     * becomes breathing room around it.
     */
    const val MAX_ROUTE_SIDE = 640

    /**
     * Bottom inset of the template safe area on transparent cards. Larger than
     * [MARGIN] so the text group and the route never hug the bottom edge.
     * The 9:16 photo mode keeps [PHOTO_9X16_SAFE_BOTTOM] for the native UI.
     */
    const val BOTTOM_MARGIN = 150

    /**
     * Inset of the free nudge region from the canvas edges. Templates place
     * the blocks inside the safe area, but the user may push any block out to
     * this region — positioning freedom, not a silent correction.
     */
    const val NUDGE_MARGIN = 32

    /** Native story UI reserved at the top and bottom of the 9:16 photo mode. */
    const val PHOTO_9X16_SAFE_TOP = 250
    const val PHOTO_9X16_SAFE_BOTTOM = 340

    /** Base sizes at 100%; the layout engine multiplies text by the scale. */
    const val DISTANCE_SIZE_4_5 = 135
    const val DISTANCE_SIZE_9_16 = 135
    const val DISTANCE_SIZE_SQUARE = 117
    const val DISTANCE_LABEL_SIZE = 24
    const val PACE_TIME_LABEL_SIZE = 22
    const val PACE_TIME_VALUE_SIZE = 52
    const val EXTRA_SIZE = 34
    const val BRAND_TEXT_SIZE = 30

    /**
     * Stacked story preset (ADR 0075 §2.3): one centered metric column, the
     * brand right after the route. Values are smaller than the editorial
     * distance so all three metrics read as a block.
     */
    const val STACK_LABEL_SIZE = 22
    const val STACK_VALUE_SIZE = 56
    const val STACK_DISTANCE_VALUE_SIZE = 72
    const val STACK_UNIT_SIZE = 32
    const val STACK_UNIT_GAP = 14
    const val STACK_LABEL_GAP = 6
    const val STACK_GROUP_GAP = 12
    const val STACK_TOP_GAP = 48

    /** Compact route/icon and brand gaps inside the stacked block; not scaled. */
    const val STACK_ROUTE_GAP = 20
    const val STACK_BRAND_GAP = 20
    const val STACK_MAX_ROUTE_SIDE = 360

    /** Largest sport-icon fallback when the activity has no usable route. */
    const val STACK_ICON_MAX_SIZE = 240
    const val STACK_ICON_RATIO = 0.72f

    /**
     * Poster template (9:16 primary). Design values at 100% text scale; the
     * engine multiplies format-dependent values by the format factor and text
     * values by the text scale. The footer brand/device keep only the format
     * factor (ADR 0061: brand does not follow text scale).
     */
    const val POSTER_FORMAT_SCALE_9_16 = 1.00f
    const val POSTER_FORMAT_SCALE_4_5 = 0.88f
    const val POSTER_FORMAT_SCALE_SQUARE = 0.64f

    /** Extra side margin inside the template safe area (content is safe ± 24). */
    const val POSTER_SIDE_MARGIN = 24

    /** Labels (DISTÂNCIA/RITMO MÉDIO/TEMPO TOTAL) and value typography. */
    const val POSTER_LABEL_SIZE = 46
    const val POSTER_LABEL_WEIGHT = 600
    const val POSTER_LABEL_TRACKING_EM = 0.10f
    const val POSTER_DISTANCE_SIZE = 240
    const val POSTER_DISTANCE_WEIGHT = 900
    const val POSTER_DISTANCE_TRACKING_EM = -0.01f
    const val POSTER_DISTANCE_LABEL_GAP = 77
    const val POSTER_DISTANCE_BLOCK_GAP = 110
    const val POSTER_UNIT_SIZE = 88
    const val POSTER_UNIT_WEIGHT = 700
    const val POSTER_UNIT_GAP = 28
    const val POSTER_VALUE_SIZE = 92
    const val POSTER_VALUE_WEIGHT = 700
    const val POSTER_COLUMN_LABEL_GAP = 61
    const val POSTER_COLUMN_GAP = 48

    /** Optional extras line and its breathing room before the route. */
    const val POSTER_EXTRAS_SIZE = 30
    const val POSTER_EXTRAS_WEIGHT = 500
    const val POSTER_EXTRAS_GAP = 44
    const val POSTER_ROUTE_GAP = 24

    /** Route square cap, bare stroke width and no-GPS icon fallback. */
    const val POSTER_ROUTE_MAX_SIDE = 400
    const val POSTER_ROUTE_LINE_WIDTH = 12
    const val POSTER_ICON_RATIO = 0.68f
    const val POSTER_ICON_MAX_SIZE = 220

    /** Footer logo, fallback wordmark and device line (format-scaled only). */
    const val POSTER_BRAND_HEIGHT = 90
    const val POSTER_BRAND_WORDMARK_SIZE = 72
    const val POSTER_BRAND_WORDMARK_WEIGHT = 800
    const val POSTER_DEVICE_GAP = 32
    const val POSTER_DEVICE_ICON_SIZE = 28
    const val POSTER_DEVICE_ICON_GAP = 20
    const val POSTER_DEVICE_TEXT_SIZE = 30
    const val POSTER_DEVICE_TEXT_WEIGHT = 500

    /** Poster labels and extras use opaque text instead of the legacy 178 alpha. */
    const val POSTER_LABEL_ALPHA = 255
}
