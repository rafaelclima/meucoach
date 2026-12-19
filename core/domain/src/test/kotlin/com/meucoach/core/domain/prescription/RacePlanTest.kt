package com.meucoach.core.domain.prescription

import com.meucoach.core.model.GoalType
import com.meucoach.core.model.RaceDistance
import com.meucoach.core.model.RaceEvent
import com.meucoach.core.model.TrainingGoal
import org.assertj.core.api.Assertions.assertThat
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

class RacePlanTest {
    private val monday = LocalDate.of(2026, 11, 2)

    @Test
    fun `the declared target time never changes the race plan`() {
        val at = Instant.parse("2026-11-10T12:00:00Z")
        val withoutTarget = RaceEvent(
            id = "race-1",
            distance = RaceDistance.TEN_K,
            targetDate = monday.plusDays(20),
            createdAt = at,
            updatedAt = at,
        )

        assertThat(RacePlan.from(withoutTarget.copy(targetTimeSec = 3_000)))
            .isEqualTo(RacePlan.from(withoutTarget))
    }

    @Test
    fun `uses the approved taper window by distance`() {
        assertThat(race(RaceDistance.FIVE_K).taperWindowDays).isEqualTo(14)
        assertThat(race(RaceDistance.TEN_K).taperWindowDays).isEqualTo(14)
        assertThat(race(RaceDistance.HALF_MARATHON).taperWindowDays).isEqualTo(14)
        assertThat(race(RaceDistance.MARATHON).taperWindowDays).isEqualTo(21)
    }

    @Test
    fun `uses the conservative quality cutoff by distance`() {
        assertThat(race(RaceDistance.FIVE_K).qualityCutoffDays).isEqualTo(10)
        assertThat(race(RaceDistance.TEN_K).qualityCutoffDays).isEqualTo(10)
        assertThat(race(RaceDistance.HALF_MARATHON).qualityCutoffDays).isEqualTo(14)
        assertThat(race(RaceDistance.MARATHON).qualityCutoffDays).isEqualTo(14)
    }

    @Test
    fun `no quality in the civil race week`() {
        val plan = race(RaceDistance.TEN_K, target = monday.plusDays(5))

        assertThat(plan.allowsQuality(monday)).isFalse()
        assertThat(plan.allowsQuality(monday.plusDays(4))).isFalse()
        assertThat(plan.allowsQuality(monday.minusWeeks(2))).isTrue()
    }

    @Test
    fun `cutoff is inclusive and the day before it allows quality`() {
        val fiveK = race(RaceDistance.FIVE_K, target = monday.plusDays(20))

        assertThat(fiveK.allowsQuality(monday.plusDays(10))).isFalse()
        assertThat(fiveK.allowsQuality(monday.plusDays(9))).isTrue()

        val half = race(RaceDistance.HALF_MARATHON, target = monday.plusDays(30))
        assertThat(half.allowsQuality(monday.plusDays(16))).isFalse()
        assertThat(half.allowsQuality(monday.plusDays(15))).isTrue()
    }

    @Test
    fun `a race in the past no longer blocks quality or taper`() {
        val plan = race(RaceDistance.TEN_K, target = monday.minusDays(5))

        assertThat(plan.allowsQuality(monday)).isTrue()
        assertThat(plan.isInTaperWindow(monday)).isFalse()
        assertThat(plan.isRaceDayOrLater(monday)).isTrue()
    }

    @Test
    fun `no long run in the civil race week or conservative cutoff`() {
        val fiveK = race(RaceDistance.FIVE_K, target = monday.plusDays(20))

        assertThat(fiveK.allowsLongRun(monday.plusDays(10))).isFalse()
        assertThat(fiveK.allowsLongRun(monday.plusDays(9))).isTrue()

        val half = race(RaceDistance.HALF_MARATHON, target = monday.plusDays(30))

        assertThat(half.allowsLongRun(monday.plusDays(16))).isFalse()
        assertThat(half.allowsLongRun(monday.plusDays(15))).isTrue()

        val raceWeek = race(RaceDistance.FIVE_K, target = monday.plusDays(6))

        assertThat(raceWeek.allowsLongRun(monday)).isFalse()
        assertThat(raceWeek.allowsLongRun(monday.plusDays(6))).isFalse()
        assertThat(raceWeek.allowsLongRun(monday.plusDays(7))).isTrue()
    }

    @Test
    fun `micro dose stays out of the final 48 hours and race day or later`() {
        val fiveK = race(RaceDistance.FIVE_K, target = monday.plusDays(20))

        assertThat(fiveK.allowsMicroDose(monday.plusDays(10))).isTrue()
        assertThat(fiveK.allowsMicroDose(monday.plusDays(9))).isFalse()

        val near = race(RaceDistance.FIVE_K, target = monday.plusDays(10))

        assertThat(near.allowsMicroDose(monday.plusDays(7))).isTrue()
        assertThat(near.allowsMicroDose(monday.plusDays(8))).isFalse()
        assertThat(near.allowsMicroDose(monday.plusDays(9))).isFalse()
        assertThat(near.allowsMicroDose(monday.plusDays(10))).isFalse()
        assertThat(near.allowsMicroDose(monday.plusDays(11))).isFalse()
    }

    @Test
    fun `deep cut applies inside the last seven days`() {
        val plan = race(RaceDistance.TEN_K, target = monday.plusDays(20))

        assertThat(plan.taperFactor(monday.plusDays(8))).isEqualTo(RacePlan.TAPER_FACTOR)
        assertThat(plan.taperFactor(monday.plusDays(13))).isEqualTo(RacePlan.DEEP_CUT_FACTOR)
    }

    @Test
    fun `projects a supported legacy goal and ignores unsupported ones`() {
        val plan = RacePlan.from(
            TrainingGoal(
                type = GoalType.HALF_MARATHON,
                targetDate = monday.plusDays(30),
                targetDistanceM = 21_097.5,
            ),
        )

        assertThat(plan?.distance).isEqualTo(RaceDistance.HALF_MARATHON)
        assertThat(plan?.targetDate).isEqualTo(monday.plusDays(30))
        assertThat(RacePlan.from(TrainingGoal(type = GoalType.CUSTOM, targetDate = monday))).isNull()
        assertThat(RacePlan.from(null)).isNull()
    }

    private fun race(distance: RaceDistance, target: LocalDate = monday.plusDays(30)) =
        RacePlan(eventId = "race-1", distance = distance, targetDate = target)
}
