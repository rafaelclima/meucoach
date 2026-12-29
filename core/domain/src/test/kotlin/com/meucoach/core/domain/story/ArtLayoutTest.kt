package com.meucoach.core.domain.story

import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.Test

class ArtLayoutTest {
    @Test
    fun `default layout is top with zero offsets and 100 percent text`() {
        val layout = ArtLayout()

        assertThat(layout.template).isEqualTo(ArtTemplate.TOP)
        assertThat(layout.distanceOffset).isEqualTo(ArtOffset())
        assertThat(layout.paceTimeOffset).isEqualTo(ArtOffset())
        assertThat(layout.extrasOffset).isEqualTo(ArtOffset())
        assertThat(layout.routeOffset).isEqualTo(ArtOffset())
        assertThat(layout.brandOffset).isEqualTo(ArtOffset())
        assertThat(layout.textScalePercent).isEqualTo(100)
    }

    @Test
    fun `offset maps each block to its own offset`() {
        val layout = ArtLayout(
            distanceOffset = ArtOffset(0.02f, -0.04f),
            paceTimeOffset = ArtOffset(0.06f, 0.08f),
            extrasOffset = ArtOffset(-0.1f, 0.12f),
            routeOffset = ArtOffset(0.14f, -0.16f),
            brandOffset = ArtOffset(-0.18f, 0.2f),
        )

        assertThat(layout.offset(ArtBlock.DISTANCE)).isEqualTo(ArtOffset(0.02f, -0.04f))
        assertThat(layout.offset(ArtBlock.PACE_TIME)).isEqualTo(ArtOffset(0.06f, 0.08f))
        assertThat(layout.offset(ArtBlock.EXTRAS)).isEqualTo(ArtOffset(-0.1f, 0.12f))
        assertThat(layout.offset(ArtBlock.ROUTE)).isEqualTo(ArtOffset(0.14f, -0.16f))
        assertThat(layout.offset(ArtBlock.BRAND)).isEqualTo(ArtOffset(-0.18f, 0.2f))
    }

    @Test
    fun `withOffset changes only the selected block`() {
        val original = ArtLayout(
            template = ArtTemplate.CENTER,
            distanceOffset = ArtOffset(0.02f, 0.02f),
            textScalePercent = 115,
        )

        val distance = original.withOffset(ArtBlock.DISTANCE, ArtOffset(0.04f, 0.04f))
        val paceTime = original.withOffset(ArtBlock.PACE_TIME, ArtOffset(0.06f, 0.06f))
        val extras = original.withOffset(ArtBlock.EXTRAS, ArtOffset(0.08f, 0.08f))
        val route = original.withOffset(ArtBlock.ROUTE, ArtOffset(-0.1f, 0.2f))
        val brand = original.withOffset(ArtBlock.BRAND, ArtOffset(0.12f, 0.14f))

        assertThat(distance.distanceOffset).isEqualTo(ArtOffset(0.04f, 0.04f))
        assertThat(distance.paceTimeOffset).isEqualTo(ArtOffset())
        assertThat(paceTime.paceTimeOffset).isEqualTo(ArtOffset(0.06f, 0.06f))
        assertThat(paceTime.distanceOffset).isEqualTo(ArtOffset(0.02f, 0.02f))
        assertThat(extras.extrasOffset).isEqualTo(ArtOffset(0.08f, 0.08f))
        assertThat(extras.routeOffset).isEqualTo(ArtOffset())
        assertThat(route.routeOffset).isEqualTo(ArtOffset(-0.1f, 0.2f))
        assertThat(route.distanceOffset).isEqualTo(ArtOffset(0.02f, 0.02f))
        assertThat(brand.brandOffset).isEqualTo(ArtOffset(0.12f, 0.14f))
        assertThat(brand.routeOffset).isEqualTo(ArtOffset())
        assertThat(route.template).isEqualTo(ArtTemplate.CENTER)
        assertThat(route.textScalePercent).isEqualTo(115)
    }

    @Test
    fun `text scale accepts the full 80 to 130 percent range`() {
        assertThat(ArtLayout(textScalePercent = 80).textScalePercent).isEqualTo(80)
        assertThat(ArtLayout(textScalePercent = 130).textScalePercent).isEqualTo(130)
    }

    @Test
    fun `text scale below 80 or above 130 is rejected`() {
        assertThatThrownBy { ArtLayout(textScalePercent = 79) }
            .isInstanceOf(IllegalArgumentException::class.java)
        assertThatThrownBy { ArtLayout(textScalePercent = 131) }
            .isInstanceOf(IllegalArgumentException::class.java)
    }

    @Test
    fun `offset accepts values up to a full canvas`() {
        assertThat(ArtOffset(dx = 1f, dy = -1f).dx).isEqualTo(1f)
        assertThat(ArtOffset(dx = -1f, dy = 1f).dy).isEqualTo(1f)
    }

    @Test
    fun `offset rejects non finite values and values beyond a full canvas`() {
        assertThatThrownBy { ArtOffset(dx = Float.NaN) }
            .isInstanceOf(IllegalArgumentException::class.java)
        assertThatThrownBy { ArtOffset(dy = Float.POSITIVE_INFINITY) }
            .isInstanceOf(IllegalArgumentException::class.java)
        assertThatThrownBy { ArtOffset(dx = 1.0001f) }
            .isInstanceOf(IllegalArgumentException::class.java)
        assertThatThrownBy { ArtOffset(dy = -1.0001f) }
            .isInstanceOf(IllegalArgumentException::class.java)
    }

    @Test
    fun `withOffset rejects an invalid offset`() {
        assertThatThrownBy {
            ArtLayout().withOffset(ArtBlock.DISTANCE, ArtOffset(dx = 1.1f))
        }.isInstanceOf(IllegalArgumentException::class.java)
    }

    @Test
    fun `blocks and templates expose the documented order`() {
        assertThat(ArtBlock.entries).containsExactly(
            ArtBlock.DISTANCE,
            ArtBlock.PACE_TIME,
            ArtBlock.EXTRAS,
            ArtBlock.ROUTE,
            ArtBlock.BRAND,
        )
        assertThat(ArtTemplate.entries).containsExactly(
            ArtTemplate.TOP,
            ArtTemplate.CENTER,
            ArtTemplate.BOTTOM,
            ArtTemplate.STACK,
            ArtTemplate.POSTER,
        )
    }

    @Test
    fun `poster template round trips through copy and withOffset`() {
        val layout = ArtLayout(template = ArtTemplate.POSTER, textScalePercent = 110)
        val moved = layout.withOffset(ArtBlock.PACE_TIME, ArtOffset(0.1f, -0.2f))
        val copied = layout.copy(textScalePercent = 125)

        assertThat(layout.template).isEqualTo(ArtTemplate.POSTER)
        assertThat(moved.template).isEqualTo(ArtTemplate.POSTER)
        assertThat(moved.paceTimeOffset).isEqualTo(ArtOffset(0.1f, -0.2f))
        assertThat(moved.textScalePercent).isEqualTo(110)
        assertThat(copied.template).isEqualTo(ArtTemplate.POSTER)
        assertThat(copied.textScalePercent).isEqualTo(125)
    }
}
