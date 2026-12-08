package com.meucoach.app.story.render

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import com.meucoach.core.model.Sex

/**
 * Sprite strip for the story runner marker (runcut-style replay).
 *
 * The animation is a pure function of [timeSec], so previews, workers and
 * the live chase render the same frame. When the sheet cannot be read the
 * loader returns `null` and the caller keeps the badge/dot marker, so a
 * corrupt or missing asset degrades to the old marker instead of failing
 * the export.
 *
 * Direction matters: a static snapshot keeps every screen direction, so a
 * back-view-only runner reads as "running backwards" whenever the route
 * heads down-screen. The sheet may stack up to [DIRECTION_COUNT] rows and
 * [rowFor] picks one from the screen-space bearing; a single-row sheet
 * clamps every direction to the back view, so the art can land in stages.
 *
 * Art spec for the designer (`app/src/main/assets/story/runner_sheet.png`,
 * female variant `runner_sheet_female.png`):
 * - PNG with transparency, 6 frames per row (stride cycle), rows stacked:
 *   back, front, profile-right, profile-left (left may be the mirrored
 *   profile baked in at assembly).
 * - Each frame 96×144 px (4-row sheet 576×576); the loader also accepts any
 *   sheet whose width splits into 6 equal frames of 48–192 px wide with rows
 *   of 72–288 px, so minor export differences don't silently fall back.
 * - Same character in every row, feet near the bottom center with a soft
 *   in-frame ground shadow; only the limbs change between frames
 *   (contact → passing → flight).
 * - Flat vector style: lima jersey (#D8FF3E), near-black shorts (#08090B),
 *   free choice of skin tone. Original art only, no third-party trace.
 */
class StoryRunnerSprites private constructor(
    private val sheet: Bitmap,
    private val frameWidth: Int,
    private val frameHeight: Int,
    /** Direction rows in the sheet: 1 (back only) or [DIRECTION_COUNT]. */
    val rows: Int,
) {
    /** Frames drawn from the first row, left to right. */
    val size: Int get() = FRAME_COUNT

    /** Deterministic frame for [timeSec]: 6 frames per stride period. */
    fun frameIndexAt(timeSec: Float): Int {
        if (!timeSec.isFinite()) return 0
        val period = 1f / STRIDE_HZ
        val phase = (((timeSec % period) + period) % period) / period
        return (phase * FRAME_COUNT).toInt().coerceIn(0, FRAME_COUNT - 1)
    }

    /**
     * Draws frame [index] of direction [row] with the feet anchored at
     * ([x], [y]), preserving the frame aspect with bilinear filtering. Rows
     * beyond the sheet (single-row art) clamp to the back view.
     */
    fun drawFrame(canvas: Canvas, index: Int, row: Int, x: Float, y: Float, scale: Float) {
        val safeIndex = index.coerceIn(0, FRAME_COUNT - 1)
        val safeRow = row.coerceIn(0, rows - 1)
        val src = Rect(
            safeIndex * frameWidth,
            safeRow * frameHeight,
            (safeIndex + 1) * frameWidth,
            (safeRow + 1) * frameHeight,
        )
        val width = frameWidth * scale
        val height = frameHeight * scale
        val dst = RectF(x - width / 2f, y - height, x + width / 2f, y)
        canvas.drawBitmap(sheet, src, dst, Paint(Paint.FILTER_BITMAP_FLAG))
    }

    /** Releases the sheet. Frames share its pixels, so one call frees all. */
    fun recycle() {
        sheet.recycle()
    }

    companion object {
        /** Fixed stride rate: 1.4 Hz reads as ~168 steps/min, a relaxed run. */
        const val STRIDE_HZ = 1.4f

        /** Frames per run cycle, laid out left to right in the sheet. */
        const val FRAME_COUNT = 6

        /** Asset path, relative to `src/main/assets`, once the art lands. */
        const val ASSET_PATH = "story/runner_sheet.png"

        /** Female variant of the sheet: same layout, ponytail athlete. */
        const val ASSET_PATH_FEMALE = "story/runner_sheet_female.png"

        /**
         * Bundled sheet for [sex]. Only `FEMALE` picks the female art; every
         * other value (including `null`, i.e. unknown) keeps the default
         * sheet, so a missing answer never changes what is on screen today.
         */
        fun assetPathFor(sex: Sex?): String = if (sex == Sex.FEMALE) ASSET_PATH_FEMALE else ASSET_PATH

        /** Row order in the sheet: back, front, profile-right, profile-left. */
        const val ROW_BACK = 0
        const val ROW_FRONT = 1
        const val ROW_PROFILE_RIGHT = 2
        const val ROW_PROFILE_LEFT = 3

        /** Direction rows when the art ships all four views. */
        const val DIRECTION_COUNT = 4

        private const val MIN_FRAME_WIDTH = 48
        private const val MAX_FRAME_WIDTH = 192
        private const val MIN_FRAME_HEIGHT = 72
        private const val MAX_FRAME_HEIGHT = 288

        /**
         * Sheet row for the screen-space travel [bearingDeg] (clockwise from
         * up). `null` or non-finite keeps the back view: the live chase flies
         * behind the runner, and a hidden/degenerate stretch has no trustworthy
         * tangent. Diagonals snap to the nearest profile — a top-down runner
         * reads fine at 45°, wrong only when completely mirrored.
         */
        fun rowFor(bearingDeg: Float?): Int {
            if (bearingDeg == null || !bearingDeg.isFinite()) return ROW_BACK
            val bearing = ((bearingDeg % 360f) + 360f) % 360f
            return when {
                bearing < 45f || bearing >= 315f -> ROW_BACK
                bearing < 135f -> ROW_PROFILE_RIGHT
                bearing < 225f -> ROW_FRONT
                else -> ROW_PROFILE_LEFT
            }
        }

        /**
         * Wraps [sheet] or returns `null` when it is missing or malformed.
         * Callers fall back to the badge/dot marker on `null`.
         */
        fun load(sheet: Bitmap?): StoryRunnerSprites? {
            if (sheet == null || sheet.isRecycled) return null
            if (sheet.width % FRAME_COUNT != 0) return null
            val frameWidth = sheet.width / FRAME_COUNT
            if (frameWidth !in MIN_FRAME_WIDTH..MAX_FRAME_WIDTH) return null
            // Single-row art stays valid (every direction clamps to back);
            // otherwise the height must split into equal direction rows.
            val rows = when {
                sheet.height in MIN_FRAME_HEIGHT..MAX_FRAME_HEIGHT -> 1
                sheet.height % DIRECTION_COUNT != 0 -> return null
                else -> DIRECTION_COUNT
            }
            val frameHeight = sheet.height / rows
            if (frameHeight !in MIN_FRAME_HEIGHT..MAX_FRAME_HEIGHT) return null
            return StoryRunnerSprites(sheet, frameWidth, frameHeight, rows)
        }

        /**
         * Reads the bundled sheet (`assets/story/runner_sheet*.png`) for [sex]
         * or returns `null` when the asset cannot be read. Callers fall back
         * to the badge/dot marker on `null`, so a missing asset never fails
         * an export.
         */
        fun loadFromAssets(context: Context, sex: Sex? = null): StoryRunnerSprites? {
            val bitmap = runCatching {
                context.assets.open(assetPathFor(sex)).use { input ->
                    BitmapFactory.decodeStream(
                        input,
                        null,
                        BitmapFactory.Options().apply {
                            inPreferredConfig = Bitmap.Config.ARGB_8888
                        },
                    )
                }
            }.getOrNull() ?: return null
            return load(bitmap)
        }
    }
}
