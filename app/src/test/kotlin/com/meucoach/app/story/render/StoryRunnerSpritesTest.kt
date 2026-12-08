package com.meucoach.app.story.render

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Typeface
import androidx.test.core.app.ApplicationProvider
import com.meucoach.app.story.StoryPalette
import com.meucoach.core.model.Sex
import org.assertj.core.api.Assertions.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class StoryRunnerSpritesTest {
    /** Per-row XOR mask: shifts RGB without touching the alpha byte. */
    private val rowMask = 0x00101000

    private val frameColors = listOf(
        Color.RED,
        Color.GREEN,
        Color.BLUE,
        Color.YELLOW,
        Color.CYAN,
        Color.MAGENTA,
    )

    private fun syntheticSheet(rows: Int = 1): Bitmap {
        val frameWidth = 96
        val frameHeight = 144
        val sheet = Bitmap.createBitmap(
            frameWidth * StoryRunnerSprites.FRAME_COUNT,
            frameHeight * rows,
            Bitmap.Config.ARGB_8888,
        )
        val canvas = Canvas(sheet)
        val paint = android.graphics.Paint()
        for (row in 0 until rows) {
            frameColors.forEachIndexed { index, color ->
                // XOR keeps alpha intact and is injective per mask, so every
                // (frame, row) pair stays unique when directions are stacked.
                paint.color = if (rows == 1) color else color xor (row * rowMask)
                canvas.drawRect(
                    (index * frameWidth).toFloat(),
                    (row * frameHeight).toFloat(),
                    ((index + 1) * frameWidth).toFloat(),
                    ((row + 1) * frameHeight).toFloat(),
                    paint,
                )
            }
        }
        return sheet
    }

    @Test
    fun `load rejects missing or malformed sheets`() {
        assertThat(StoryRunnerSprites.load(null)).isNull()
        assertThat(
            StoryRunnerSprites.load(Bitmap.createBitmap(100, 144, Bitmap.Config.ARGB_8888)),
        ).isNull()
        assertThat(
            StoryRunnerSprites.load(Bitmap.createBitmap(96, 10, Bitmap.Config.ARGB_8888)),
        ).isNull()
    }

    @Test
    fun `load accepts a well-formed sheet`() {
        val sheet = syntheticSheet()
        try {
            val sprites = StoryRunnerSprites.load(sheet)
            assertThat(sprites).isNotNull()
            assertThat(sprites!!.size).isEqualTo(StoryRunnerSprites.FRAME_COUNT)
            assertThat(sprites.rows).isEqualTo(1)
        } finally {
            sheet.recycle()
        }
    }

    @Test
    fun `load accepts the four-direction sheet and reports its rows`() {
        val sheet = syntheticSheet(StoryRunnerSprites.DIRECTION_COUNT)
        try {
            val sprites = StoryRunnerSprites.load(sheet)
            assertThat(sprites).isNotNull()
            assertThat(sprites!!.rows).isEqualTo(StoryRunnerSprites.DIRECTION_COUNT)
            assertThat(sprites.size).isEqualTo(StoryRunnerSprites.FRAME_COUNT)
        } finally {
            sheet.recycle()
        }
    }

    @Test
    fun `load rejects a height that splits into neither one row nor four`() {
        // 433 px: taller than a single frame row and not divisible by four.
        val sheet = Bitmap.createBitmap(96, 433, Bitmap.Config.ARGB_8888)
        try {
            assertThat(StoryRunnerSprites.load(sheet)).isNull()
        } finally {
            sheet.recycle()
        }
    }

    @Test
    fun `rowFor maps screen bearings to direction rows`() {
        assertThat(StoryRunnerSprites.rowFor(null)).isEqualTo(StoryRunnerSprites.ROW_BACK)
        assertThat(StoryRunnerSprites.rowFor(Float.NaN)).isEqualTo(StoryRunnerSprites.ROW_BACK)
        assertThat(StoryRunnerSprites.rowFor(Float.POSITIVE_INFINITY))
            .isEqualTo(StoryRunnerSprites.ROW_BACK)
        // Up-screen travel: the camera sees the runner's back.
        assertThat(StoryRunnerSprites.rowFor(0f)).isEqualTo(StoryRunnerSprites.ROW_BACK)
        assertThat(StoryRunnerSprites.rowFor(44.9f)).isEqualTo(StoryRunnerSprites.ROW_BACK)
        assertThat(StoryRunnerSprites.rowFor(315f)).isEqualTo(StoryRunnerSprites.ROW_BACK)
        assertThat(StoryRunnerSprites.rowFor(359.9f)).isEqualTo(StoryRunnerSprites.ROW_BACK)
        // Right/down/left snap to the matching profile or front view.
        assertThat(StoryRunnerSprites.rowFor(45f)).isEqualTo(StoryRunnerSprites.ROW_PROFILE_RIGHT)
        assertThat(StoryRunnerSprites.rowFor(134.9f))
            .isEqualTo(StoryRunnerSprites.ROW_PROFILE_RIGHT)
        assertThat(StoryRunnerSprites.rowFor(135f)).isEqualTo(StoryRunnerSprites.ROW_FRONT)
        assertThat(StoryRunnerSprites.rowFor(224.9f)).isEqualTo(StoryRunnerSprites.ROW_FRONT)
        assertThat(StoryRunnerSprites.rowFor(225f)).isEqualTo(StoryRunnerSprites.ROW_PROFILE_LEFT)
        assertThat(StoryRunnerSprites.rowFor(314.9f))
            .isEqualTo(StoryRunnerSprites.ROW_PROFILE_LEFT)
        // Negative bearings wrap instead of falling into the back view.
        assertThat(StoryRunnerSprites.rowFor(-90f)).isEqualTo(StoryRunnerSprites.ROW_PROFILE_LEFT)
        assertThat(StoryRunnerSprites.rowFor(450f)).isEqualTo(StoryRunnerSprites.ROW_PROFILE_RIGHT)
    }

    @Test
    fun `single-row sheet clamps every direction to the back view`() {
        val sheet = syntheticSheet()
        val sprites = checkNotNull(StoryRunnerSprites.load(sheet))
        val bitmap = Bitmap.createBitmap(400, 400, Bitmap.Config.ARGB_8888)
        try {
            val canvas = Canvas(bitmap)
            // Row 0 is plain RED; a clamped direction must read the same pixels.
            sprites.drawFrame(canvas, 0, StoryRunnerSprites.ROW_FRONT, 200f, 300f, 1f)
            assertThat(bitmap.getPixel(200, 228)).isEqualTo(Color.RED)
            canvas.drawColor(Color.TRANSPARENT, android.graphics.PorterDuff.Mode.CLEAR)
            sprites.drawFrame(canvas, 0, StoryRunnerSprites.ROW_PROFILE_LEFT, 200f, 300f, 1f)
            assertThat(bitmap.getPixel(200, 228)).isEqualTo(Color.RED)
        } finally {
            bitmap.recycle()
            sheet.recycle()
        }
    }

    @Test
    fun `drawn frame matches the requested row on a four-direction sheet`() {
        val sheet = syntheticSheet(StoryRunnerSprites.DIRECTION_COUNT)
        val sprites = checkNotNull(StoryRunnerSprites.load(sheet))
        val bitmap = Bitmap.createBitmap(400, 400, Bitmap.Config.ARGB_8888)
        try {
            val canvas = Canvas(bitmap)
            // Frame 0 of each row: RED carries the per-row XOR mask.
            val expected = (0 until StoryRunnerSprites.DIRECTION_COUNT).map { row ->
                Color.RED xor (row * rowMask)
            }
            expected.forEachIndexed { row, color ->
                canvas.drawColor(Color.TRANSPARENT, android.graphics.PorterDuff.Mode.CLEAR)
                sprites.drawFrame(canvas, 0, row, 200f, 300f, 1f)
                assertThat(bitmap.getPixel(200, 228))
                    .describedAs("row $row")
                    .isEqualTo(color)
            }
        } finally {
            bitmap.recycle()
            sheet.recycle()
        }
    }

    @Test
    fun `bundled sheet loads from assets`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val sprites = StoryRunnerSprites.loadFromAssets(context)
        try {
            assertThat(sprites).isNotNull()
            assertThat(sprites!!.size).isEqualTo(StoryRunnerSprites.FRAME_COUNT)
            assertThat(sprites.rows).isEqualTo(StoryRunnerSprites.DIRECTION_COUNT)
        } finally {
            sprites?.recycle()
        }
    }

    @Test
    fun `asset path keeps the default sheet unless the sex is female`() {
        assertThat(StoryRunnerSprites.assetPathFor(null))
            .isEqualTo(StoryRunnerSprites.ASSET_PATH)
        assertThat(StoryRunnerSprites.assetPathFor(Sex.MALE))
            .isEqualTo(StoryRunnerSprites.ASSET_PATH)
        assertThat(StoryRunnerSprites.assetPathFor(Sex.OTHER))
            .isEqualTo(StoryRunnerSprites.ASSET_PATH)
        assertThat(StoryRunnerSprites.assetPathFor(Sex.UNSPECIFIED))
            .isEqualTo(StoryRunnerSprites.ASSET_PATH)
        assertThat(StoryRunnerSprites.assetPathFor(Sex.FEMALE))
            .isEqualTo(StoryRunnerSprites.ASSET_PATH_FEMALE)
    }

    @Test
    fun `female bundled sheet loads from assets`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val sprites = StoryRunnerSprites.loadFromAssets(context, Sex.FEMALE)
        try {
            assertThat(sprites).isNotNull()
            assertThat(sprites!!.size).isEqualTo(StoryRunnerSprites.FRAME_COUNT)
            assertThat(sprites.rows).isEqualTo(StoryRunnerSprites.DIRECTION_COUNT)
        } finally {
            sprites?.recycle()
        }
    }

    @Test
    fun `female sheet draws a full four-direction sprite`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val male = checkNotNull(StoryRunnerSprites.loadFromAssets(context))
        val female = checkNotNull(StoryRunnerSprites.loadFromAssets(context, Sex.FEMALE))
        try {
            // Same contract, different art: the female pixels must differ
            // from the male ones on the same frame and row.
            val maleBitmap = Bitmap.createBitmap(400, 400, Bitmap.Config.ARGB_8888)
            val femaleBitmap = Bitmap.createBitmap(400, 400, Bitmap.Config.ARGB_8888)
            try {
                male.drawFrame(Canvas(maleBitmap), 0, 0, 200f, 300f, 1f)
                female.drawFrame(Canvas(femaleBitmap), 0, 0, 200f, 300f, 1f)
                assertThat(femaleBitmap.getPixel(200, 228))
                    .describedAs("female back view differs from male")
                    .isNotEqualTo(maleBitmap.getPixel(200, 228))
                assertThat(femaleBitmap.getPixel(200, 290))
                    .describedAs("female frame has an opaque lower leg")
                    .isNotEqualTo(Color.TRANSPARENT)
            } finally {
                maleBitmap.recycle()
                femaleBitmap.recycle()
            }
        } finally {
            male.recycle()
            female.recycle()
        }
    }

    @Test
    fun `frame index cycles deterministically through the stride`() {
        val sheet = syntheticSheet()
        val sprites = checkNotNull(StoryRunnerSprites.load(sheet))
        try {
            val period = 1f / StoryRunnerSprites.STRIDE_HZ
            assertThat(sprites.frameIndexAt(0f)).isEqualTo(0)
            assertThat(sprites.frameIndexAt(period * 0.55f)).isEqualTo(3)
            assertThat(sprites.frameIndexAt(period)).isEqualTo(0)
            assertThat(sprites.frameIndexAt(period * 0.25f)).isEqualTo(1)
            assertThat(sprites.frameIndexAt(Float.NaN)).isEqualTo(0)
            assertThat(sprites.frameIndexAt(Float.POSITIVE_INFINITY)).isEqualTo(0)
            assertThat(sprites.frameIndexAt(-0.1f)).isBetween(0, 5)
        } finally {
            sheet.recycle()
        }
    }

    @Test
    fun `drawn frame matches the requested index`() {
        val sheet = syntheticSheet()
        val sprites = checkNotNull(StoryRunnerSprites.load(sheet))
        val bitmap = Bitmap.createBitmap(400, 400, Bitmap.Config.ARGB_8888)
        try {
            val canvas = Canvas(bitmap)
            sprites.drawFrame(canvas, 0, 0, 200f, 300f, 1f)
            assertThat(bitmap.getPixel(200, 228)).isEqualTo(Color.RED)
            canvas.drawColor(Color.TRANSPARENT, android.graphics.PorterDuff.Mode.CLEAR)
            sprites.drawFrame(canvas, 3, 0, 200f, 300f, 1f)
            assertThat(bitmap.getPixel(200, 228)).isEqualTo(Color.YELLOW)
        } finally {
            bitmap.recycle()
            sheet.recycle()
        }
    }

    @Test
    fun `painter draws sprite instead of badge when loaded`() {
        val sheet = syntheticSheet()
        val sprites = checkNotNull(StoryRunnerSprites.load(sheet))
        val bitmap = Bitmap.createBitmap(400, 400, Bitmap.Config.ARGB_8888)
        try {
            val scope = StoryDrawScope(palette(), Typeface.DEFAULT)
            val painter = StoryRoutePainter(scope, avatarBitmap = null, hasMap = false)
            painter.drawRunnerSprite(Canvas(bitmap), sprites, 200f, 300f, 1f, 0f)
            assertThat(bitmap.getPixel(200, 228)).isEqualTo(Color.RED)
        } finally {
            bitmap.recycle()
            sheet.recycle()
        }
    }

    @Test
    fun `painter falls back to badge without sprites`() {
        val bitmap = Bitmap.createBitmap(400, 400, Bitmap.Config.ARGB_8888)
        try {
            val scope = StoryDrawScope(palette(), Typeface.DEFAULT)
            val painter = StoryRoutePainter(scope, avatarBitmap = null, hasMap = false)
            painter.drawRunnerSprite(Canvas(bitmap), null, 200f, 300f, 1f, 0f)
            assertThat(bitmap.getPixel(200, 300)).isNotEqualTo(Color.TRANSPARENT)
        } finally {
            bitmap.recycle()
        }
    }

    private fun palette() = StoryPalette(
        background = 0xFF0B0C0F.toInt(),
        surface = 0xFF16181D.toInt(),
        surfaceInset = 0xFF1F2229.toInt(),
        border = 0xFF2A2E36.toInt(),
        textPrimary = 0xFFF4F5F7.toInt(),
        textSecondary = 0xFFB7BBC4.toInt(),
        textTertiary = 0xFF8B909A.toInt(),
        accent = 0xFFD8FF3E.toInt(),
        coral = 0xFFFF7A6B.toInt(),
        onAccent = 0xFF0B0C0F.toInt(),
        mapCasing = 0xFF08090B.toInt(),
        mapBaseRoute = 0xFF4A545F.toInt(),
        zone1 = 0xFF4C7DFF.toInt(),
        zone2 = 0xFF38C6A5.toInt(),
        zone3 = 0xFFD8FF3E.toInt(),
        zone4 = 0xFFFFB020.toInt(),
        zone5 = 0xFFFF7A6B.toInt(),
    )
}
