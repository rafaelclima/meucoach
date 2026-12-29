package com.meucoach.core.domain.story

import org.assertj.core.api.Assertions.assertThat
import org.junit.Test

class ArtLayoutSpecTest {
    @Test
    fun `design canvas and margins match the documented 1080 grid`() {
        assertThat(ArtLayoutSpec.DESIGN_WIDTH).isEqualTo(1080)
        assertThat(ArtLayoutSpec.MARGIN).isEqualTo(88)
        assertThat(ArtLayoutSpec.ROUTE_INSET).isEqualTo(24)
        assertThat(ArtLayoutSpec.MIN_ROUTE_SIDE).isEqualTo(280)
    }

    @Test
    fun `brand and content gaps match the documented values`() {
        assertThat(ArtLayoutSpec.BRAND_TOP).isEqualTo(84)
        assertThat(ArtLayoutSpec.BRAND_HEIGHT).isEqualTo(44)
        assertThat(ArtLayoutSpec.BRAND_GAP).isEqualTo(56)
        assertThat(ArtLayoutSpec.BLOCK_GAP).isEqualTo(32)
        assertThat(ArtLayoutSpec.ROUTE_GAP).isEqualTo(56)
    }

    @Test
    fun `route square stays between the min side and the cap`() {
        assertThat(ArtLayoutSpec.MIN_ROUTE_SIDE).isEqualTo(280)
        assertThat(ArtLayoutSpec.MAX_ROUTE_SIDE).isEqualTo(640)
        assertThat(ArtLayoutSpec.MIN_ROUTE_SIDE).isLessThan(ArtLayoutSpec.MAX_ROUTE_SIDE)
    }

    @Test
    fun `transparent cards keep a larger bottom margin than the side margin`() {
        assertThat(ArtLayoutSpec.BOTTOM_MARGIN).isEqualTo(150)
        assertThat(ArtLayoutSpec.BOTTOM_MARGIN).isGreaterThan(ArtLayoutSpec.MARGIN)
    }

    @Test
    fun `the free nudge region stays a small inset from the canvas edges`() {
        assertThat(ArtLayoutSpec.NUDGE_MARGIN).isEqualTo(32)
        assertThat(ArtLayoutSpec.NUDGE_MARGIN).isLessThan(ArtLayoutSpec.MARGIN)
    }

    @Test
    fun `photo story safe area keeps the native story UI clear`() {
        assertThat(ArtLayoutSpec.PHOTO_9X16_SAFE_TOP).isEqualTo(250)
        assertThat(ArtLayoutSpec.PHOTO_9X16_SAFE_BOTTOM).isEqualTo(340)
    }

    @Test
    fun `base text sizes match the documented values`() {
        assertThat(ArtLayoutSpec.DISTANCE_SIZE_4_5).isEqualTo(135)
        assertThat(ArtLayoutSpec.DISTANCE_SIZE_9_16).isEqualTo(135)
        assertThat(ArtLayoutSpec.DISTANCE_SIZE_SQUARE).isEqualTo(117)
        assertThat(ArtLayoutSpec.DISTANCE_LABEL_SIZE).isEqualTo(24)
        assertThat(ArtLayoutSpec.PACE_TIME_LABEL_SIZE).isEqualTo(22)
        assertThat(ArtLayoutSpec.PACE_TIME_VALUE_SIZE).isEqualTo(52)
        assertThat(ArtLayoutSpec.EXTRA_SIZE).isEqualTo(34)
        assertThat(ArtLayoutSpec.BRAND_TEXT_SIZE).isEqualTo(30)
    }

    @Test
    fun `stacked story sizes and gaps match the documented values`() {
        assertThat(ArtLayoutSpec.STACK_LABEL_SIZE).isEqualTo(22)
        assertThat(ArtLayoutSpec.STACK_VALUE_SIZE).isEqualTo(56)
        assertThat(ArtLayoutSpec.STACK_DISTANCE_VALUE_SIZE).isEqualTo(72)
        assertThat(ArtLayoutSpec.STACK_UNIT_SIZE).isEqualTo(32)
        assertThat(ArtLayoutSpec.STACK_UNIT_GAP).isEqualTo(14)
        assertThat(ArtLayoutSpec.STACK_LABEL_GAP).isEqualTo(6)
        assertThat(ArtLayoutSpec.STACK_GROUP_GAP).isEqualTo(12)
        assertThat(ArtLayoutSpec.STACK_TOP_GAP).isEqualTo(48)
        assertThat(ArtLayoutSpec.STACK_ROUTE_GAP).isEqualTo(20)
        assertThat(ArtLayoutSpec.STACK_BRAND_GAP).isEqualTo(20)
        assertThat(ArtLayoutSpec.STACK_MAX_ROUTE_SIDE).isEqualTo(360)
        assertThat(ArtLayoutSpec.STACK_ICON_MAX_SIZE).isEqualTo(240)
        assertThat(ArtLayoutSpec.STACK_ICON_RATIO).isEqualTo(0.72f)
    }

    @Test
    fun `poster geometry and typography match the documented values`() {
        assertThat(ArtLayoutSpec.POSTER_FORMAT_SCALE_9_16).isEqualTo(1.00f)
        assertThat(ArtLayoutSpec.POSTER_FORMAT_SCALE_4_5).isEqualTo(0.88f)
        assertThat(ArtLayoutSpec.POSTER_FORMAT_SCALE_SQUARE).isEqualTo(0.64f)
        assertThat(ArtLayoutSpec.POSTER_SIDE_MARGIN).isEqualTo(24)
        assertThat(ArtLayoutSpec.POSTER_LABEL_SIZE).isEqualTo(46)
        assertThat(ArtLayoutSpec.POSTER_LABEL_WEIGHT).isEqualTo(600)
        assertThat(ArtLayoutSpec.POSTER_LABEL_TRACKING_EM).isEqualTo(0.10f)
        assertThat(ArtLayoutSpec.POSTER_DISTANCE_SIZE).isEqualTo(240)
        assertThat(ArtLayoutSpec.POSTER_DISTANCE_WEIGHT).isEqualTo(900)
        assertThat(ArtLayoutSpec.POSTER_DISTANCE_TRACKING_EM).isEqualTo(-0.01f)
        assertThat(ArtLayoutSpec.POSTER_DISTANCE_LABEL_GAP).isEqualTo(77)
        assertThat(ArtLayoutSpec.POSTER_DISTANCE_BLOCK_GAP).isEqualTo(110)
        assertThat(ArtLayoutSpec.POSTER_UNIT_SIZE).isEqualTo(88)
        assertThat(ArtLayoutSpec.POSTER_UNIT_WEIGHT).isEqualTo(700)
        assertThat(ArtLayoutSpec.POSTER_UNIT_GAP).isEqualTo(28)
        assertThat(ArtLayoutSpec.POSTER_VALUE_SIZE).isEqualTo(92)
        assertThat(ArtLayoutSpec.POSTER_VALUE_WEIGHT).isEqualTo(700)
        assertThat(ArtLayoutSpec.POSTER_COLUMN_LABEL_GAP).isEqualTo(61)
        assertThat(ArtLayoutSpec.POSTER_COLUMN_GAP).isEqualTo(48)
        assertThat(ArtLayoutSpec.POSTER_EXTRAS_SIZE).isEqualTo(30)
        assertThat(ArtLayoutSpec.POSTER_EXTRAS_WEIGHT).isEqualTo(500)
        assertThat(ArtLayoutSpec.POSTER_EXTRAS_GAP).isEqualTo(44)
        assertThat(ArtLayoutSpec.POSTER_ROUTE_GAP).isEqualTo(24)
        assertThat(ArtLayoutSpec.POSTER_ROUTE_MAX_SIDE).isEqualTo(400)
        assertThat(ArtLayoutSpec.POSTER_ROUTE_LINE_WIDTH).isEqualTo(12)
        assertThat(ArtLayoutSpec.POSTER_ICON_RATIO).isEqualTo(0.68f)
        assertThat(ArtLayoutSpec.POSTER_ICON_MAX_SIZE).isEqualTo(220)
        assertThat(ArtLayoutSpec.POSTER_BRAND_HEIGHT).isEqualTo(90)
        assertThat(ArtLayoutSpec.POSTER_BRAND_WORDMARK_SIZE).isEqualTo(72)
        assertThat(ArtLayoutSpec.POSTER_BRAND_WORDMARK_WEIGHT).isEqualTo(800)
        assertThat(ArtLayoutSpec.POSTER_DEVICE_GAP).isEqualTo(32)
        assertThat(ArtLayoutSpec.POSTER_DEVICE_ICON_SIZE).isEqualTo(28)
        assertThat(ArtLayoutSpec.POSTER_DEVICE_ICON_GAP).isEqualTo(20)
        assertThat(ArtLayoutSpec.POSTER_DEVICE_TEXT_SIZE).isEqualTo(30)
        assertThat(ArtLayoutSpec.POSTER_DEVICE_TEXT_WEIGHT).isEqualTo(500)
        assertThat(ArtLayoutSpec.POSTER_LABEL_ALPHA).isEqualTo(255)
    }

    @Test
    fun `poster format factors match the documented route side caps`() {
        assertThat(ArtLayoutSpec.POSTER_ROUTE_MAX_SIDE * ArtLayoutSpec.POSTER_FORMAT_SCALE_9_16).isEqualTo(400f)
        assertThat(ArtLayoutSpec.POSTER_ROUTE_MAX_SIDE * ArtLayoutSpec.POSTER_FORMAT_SCALE_4_5).isEqualTo(352f)
        assertThat(ArtLayoutSpec.POSTER_ROUTE_MAX_SIDE * ArtLayoutSpec.POSTER_FORMAT_SCALE_SQUARE).isEqualTo(256f)
    }
}
