package com.meucoach.core.domain.load

import com.meucoach.core.model.AthleteProfile
import com.meucoach.core.model.Pace
import com.meucoach.core.model.Sex
import io.kotest.property.Arb
import io.kotest.property.PropTestConfig
import io.kotest.property.arbitrary.arbitrary
import io.kotest.property.arbitrary.bind
import io.kotest.property.arbitrary.boolean
import io.kotest.property.arbitrary.int
import io.kotest.property.arbitrary.list
import io.kotest.property.arbitrary.orNull
import io.kotest.property.checkAll
import kotlinx.coroutines.runBlocking
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.within
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

/**
 * Property invariants of the load engine (SPORTS_SCIENCE §11.3, T-19): every
 * derived number stays finite and non-negative, the snapshot aggregates are
 * consistent with the series, and calculation is deterministic. Fixed seed.
 */
class TrainingLoadPropertyTest {
    private val engine = TrainingLoadEngine()
    private val today: LocalDate = LocalDate.of(2026, 10, 30)

    private data class Fixture(
        val activities: List<LoadActivity>,
        val profile: AthleteProfile,
        val status: ActivitySourceStatus,
    )

    @Test
    fun `load snapshots are finite consistent and inside their windows`() {
        runBlocking {
            checkAll(PropTestConfig(seed = SEED, iterations = ITERATIONS), fixtureArb) { fixture ->
                val snapshot = engine.calculate(fixture.activities, fixture.profile, today, fixture.status)

                assertThat(snapshot.daily).hasSize(DAYS)
                assertThat(snapshot.daily.map { it.date })
                    .containsExactlyElementsOf((DAYS - 1 downTo 0).map { today.minusDays(it.toLong()) })
                assertThat(snapshot.daily.map { it.load }).allSatisfy { load ->
                    assertThat(load).isFinite().isGreaterThanOrEqualTo(0.0)
                }
                assertThat(snapshot.ctlSeries).hasSize(DAYS)
                assertThat(snapshot.atlSeries).hasSize(DAYS)
                assertThat(snapshot.ctlSeries + snapshot.atlSeries).allSatisfy { value ->
                    assertThat(value).isFinite().isGreaterThanOrEqualTo(0.0)
                }
                assertThat(snapshot.ctl).isEqualTo(snapshot.ctlSeries.last())
                assertThat(snapshot.atl).isEqualTo(snapshot.atlSeries.last())
                assertThat(snapshot.tsb).isCloseTo(snapshot.ctl - snapshot.atl, within(1e-9))
                assertThat(snapshot.acuteAverage7d).isFinite().isGreaterThanOrEqualTo(0.0)
                assertThat(snapshot.chronicAverage28d).isFinite().isGreaterThanOrEqualTo(0.0)
                snapshot.acwr?.let { acwr ->
                    assertThat(acwr).isFinite().isGreaterThanOrEqualTo(0.0)
                }
                snapshot.monotony?.let { monotony ->
                    assertThat(monotony).isFinite().isGreaterThanOrEqualTo(0.0)
                }
                snapshot.strain?.let { strain ->
                    assertThat(strain).isFinite().isGreaterThanOrEqualTo(0.0)
                }
                assertThat(snapshot.missingDays).isEqualTo(snapshot.daily.count { it.metric == null })
                val coverage = snapshot.coverage
                assertThat(coverage.daysWithLoad + coverage.daysWithoutActivity + coverage.daysWithoutData)
                    .isEqualTo(coverage.daysInWindow)
            }
        }
    }

    @Test
    fun `calculation is deterministic for the same inputs`() {
        runBlocking {
            checkAll(PropTestConfig(seed = SEED + 1, iterations = 100), fixtureArb) { fixture ->
                val first = engine.calculate(fixture.activities, fixture.profile, today, fixture.status)
                val second = engine.calculate(fixture.activities, fixture.profile, today, fixture.status)

                assertThat(second).isEqualTo(first)
            }
        }
    }

    private val activityArb = arbitrary {
        val daysAgo = Arb.int(0..90).bind()
        val durationSec = Arb.int(60..10_800).bind()
        val heartRate = Arb.int(80..190).orNull().bind()
        val paceSec = Arb.int(200..700).orNull().bind()
        LoadActivity(
            date = today.minusDays(daysAgo.toLong()),
            durationSec = durationSec,
            averageHeartRate = heartRate,
            averagePace = paceSec?.let(Pace::fromSecondsPerKm),
        )
    }

    private val profileArb = Arb.bind(
        Arb.int(45..70),
        Arb.int(165..205),
        Arb.int(280..500).orNull(),
    ) { resting, maxHr, thresholdSec ->
        AthleteProfile(
            id = "athlete-1",
            birthDate = LocalDate.of(1988, 1, 1),
            sex = Sex.MALE,
            restingHeartRate = resting,
            maxHeartRateObserved = maxHr,
            thresholdPace = thresholdSec?.let(Pace::fromSecondsPerKm),
            timezone = "America/Sao_Paulo",
        )
    }

    private val fixtureArb = arbitrary {
        val activities = Arb.list(activityArb, 0..40).bind()
        val profile = profileArb.bind()
        val fresh = Arb.boolean().bind()
        val firstActivityAt = if (Arb.boolean().bind()) {
            activities.minOfOrNull { it.date }?.atStartOfDay(java.time.ZoneId.of("America/Sao_Paulo"))?.toInstant()
        } else {
            null
        }
        Fixture(
            activities = activities,
            profile = profile,
            status = ActivitySourceStatus(
                lastImportedAt = Instant.parse("2026-10-29T10:00:00Z")
                    .minus(if (fresh) 0 else 40, java.time.temporal.ChronoUnit.DAYS),
                checkedAt = Instant.parse("2026-10-30T10:00:00Z"),
                firstActivityAt = firstActivityAt,
            ),
        )
    }

    private companion object {
        const val SEED = 20261218L
        const val ITERATIONS = 200
        const val DAYS = 42
    }
}
