package com.meucoach.core.domain.prescription

import com.meucoach.core.model.Experience
import org.assertj.core.api.Assertions.assertThat
import org.junit.Test
import java.time.LocalDate

class PostStartBridgePolicyTest {
    private val monday = LocalDate.of(2026, 11, 2)

    @Test
    fun `monday graduation anchors bridge weeks one to four at thirty to forty-five`() {
        val weeks = (0..3).map { offset ->
            PostStartBridgePolicy.resolve(monday, monday.plusWeeks(offset.toLong()))
        }

        assertThat(weeks.map { it?.week }).containsExactly(1, 2, 3, 4)
        assertThat(weeks.map { it?.longRunTargetMin }).containsExactly(30, 35, 40, 45)
    }

    @Test
    fun `midweek graduation keeps the base week at twenty-five until the anchor`() {
        val wednesday = monday.plusDays(2)

        assertThat(PostStartBridgePolicy.resolve(wednesday, monday)?.week).isEqualTo(0)
        assertThat(PostStartBridgePolicy.resolve(wednesday, monday)?.longRunTargetMin).isEqualTo(25)
        assertThat(PostStartBridgePolicy.resolve(wednesday, monday.plusWeeks(1))?.longRunTargetMin)
            .isEqualTo(30)
    }

    @Test
    fun `no date or expired bridge resolves to nothing`() {
        assertThat(PostStartBridgePolicy.resolve(null, monday)).isNull()
        assertThat(PostStartBridgePolicy.resolve(monday, monday.plusWeeks(4))).isNull()
        assertThat(PostStartBridgePolicy.resolve(monday, monday.minusWeeks(1))).isNull()
    }

    @Test
    fun `applies only to a beginner without a usable strong reference in a normal week`() {
        assertThat(
            PostStartBridgePolicy.appliesTo(
                experience = Experience.BEGINNER,
                bridge = PostStartBridgePolicy.resolve(monday, monday),
                hasUsableStrongReference = false,
                targetWeekBlock = VolumeGrowthBlock.NONE,
            ),
        ).isTrue()
        assertThat(
            PostStartBridgePolicy.appliesTo(
                experience = Experience.BEGINNER,
                bridge = PostStartBridgePolicy.resolve(monday, monday),
                hasUsableStrongReference = true,
                targetWeekBlock = VolumeGrowthBlock.NONE,
            ),
        ).isFalse()
        assertThat(
            PostStartBridgePolicy.appliesTo(
                experience = Experience.INTERMEDIATE,
                bridge = PostStartBridgePolicy.resolve(monday, monday),
                hasUsableStrongReference = false,
                targetWeekBlock = VolumeGrowthBlock.NONE,
            ),
        ).isFalse()
        assertThat(
            PostStartBridgePolicy.appliesTo(
                experience = Experience.BEGINNER,
                bridge = PostStartBridgePolicy.resolve(monday, monday),
                hasUsableStrongReference = false,
                targetWeekBlock = VolumeGrowthBlock.TAPER,
            ),
        ).isFalse()
    }
}
