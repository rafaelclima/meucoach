package com.meucoach.core.domain.story

import com.meucoach.core.model.ActivitySample
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.assertj.core.data.Offset.offset
import org.junit.Test

class RouteProjectionTest {
    @Test
    fun `returns null without two positioned samples`() {
        assertThat(routeData(emptyList())).isNull()
        assertThat(routeData(listOf(sample(0, -5.79, -35.21)))).isNull()
        assertThat(
            routeData(
                listOf(
                    sample(0, -5.79, -35.21),
                    sample(1, null, null),
                ),
            ),
        ).isNull()
    }

    @Test
    fun `projects points inside the unit square`() {
        val route = routeData(
            listOf(
                sample(0, -5.790, -35.210),
                sample(10, -5.789, -35.209),
                sample(20, -5.788, -35.208),
            ),
        )!!

        assertThat(route.points).hasSize(3)
        route.points.forEach { point ->
            assertThat(point.x).isBetween(0f, 1f)
            assertThat(point.y).isBetween(0f, 1f)
        }
    }

    @Test
    fun `keeps north pointing up and preserves the wider span`() {
        val route = routeData(
            listOf(
                sample(0, 0.001, 0.001),
                sample(10, 0.002, 0.003),
            ),
        )!!

        // Two degrees of longitude span are wider than one of latitude.
        assertThat(route.points.map { it.x }).containsExactly(0f, 1f)
        assertThat(route.points.first().y).isGreaterThan(route.points.last().y)
        assertThat(route.points.last().y).isCloseTo(0.25f, offset(0.001f))
    }

    @Test
    fun `ignores zero-zero dropouts without distorting the route box`() {
        val clean = routeData(
            listOf(
                sample(0, -5.790, -35.210),
                sample(10, -5.789, -35.210),
                sample(20, -5.788, -35.210),
            ),
        )!!
        val withDropout = routeData(
            listOf(
                sample(0, -5.790, -35.210),
                sample(5, 0.0, 0.0),
                sample(10, -5.789, -35.210),
                sample(15, 0.0, 0.0),
                sample(20, -5.788, -35.210),
            ),
        )!!

        assertThat(withDropout).isEqualTo(clean)
        assertThat(withDropout.points).hasSize(3)
    }

    @Test
    fun `downsamples long routes but keeps the last point`() {
        val samples = List(1_000) { index ->
            sample(index, -5.79 + index * 0.00001, -35.21 + index * 0.00001)
        }

        val route = routeData(samples, maxPoints = 50)!!

        assertThat(route.points.size).isLessThanOrEqualTo(51)
        assertThat(route.end).isEqualTo(route.points.last())
    }

    @Test
    fun `requires a valid point limit`() {
        assertThatThrownBy {
            routeData(
                listOf(sample(0, 0.0, 0.0), sample(1, 0.1, 0.1)),
                maxPoints = 1,
            )
        }.isInstanceOf(IllegalArgumentException::class.java)
    }

    @Test
    fun `marks whole kilometers with interpolated positions`() {
        // Two straight north segments of 0.01° latitude (~1112 m each).
        val route = routeData(
            listOf(
                sample(0, -5.790, -35.210),
                sample(600, -5.780, -35.210),
                sample(1_200, -5.770, -35.210),
            ),
        )!!

        assertThat(route.kmMarks.map { it.km }).containsExactly(1, 2)
        route.kmMarks.forEach { mark ->
            assertThat(mark.x).isCloseTo(0.5f, offset(0.001f))
            assertThat(mark.x).isBetween(0f, 1f)
            assertThat(mark.y).isBetween(0f, 1f)
        }
        // 1000 m of ~1112 m first segment: y = 1 - 0.5 * 0.899 = 0.550.
        assertThat(route.kmMarks[0].y).isCloseTo(0.55f, offset(0.01f))
        // 2000 m = full first segment + 888 m of the second: y = 0.5 - 0.5 * 0.798 = 0.101.
        assertThat(route.kmMarks[1].y).isCloseTo(0.10f, offset(0.01f))
    }

    @Test
    fun `short routes have no kilometer marks`() {
        val route = routeData(
            listOf(
                sample(0, -5.7900, -35.2100),
                sample(60, -5.7899, -35.2100),
            ),
        )!!

        assertThat(route.kmMarks).isEmpty()
    }

    @Test
    fun `caps kilometer marks at one hundred`() {
        val route = routeData(
            listOf(
                sample(0, -5.0, -35.0),
                sample(30_000, 1.0, -35.0),
            ),
        )!!

        assertThat(route.kmMarks).hasSize(100)
        assertThat(route.kmMarks.first().km).isEqualTo(1)
        assertThat(route.kmMarks.last().km).isEqualTo(100)
    }

    @Test
    fun `normalizes a relevant elevation profile between zero and one`() {
        val route = routeData(
            listOf(
                sample(0, -5.790, -35.210).copy(altitudeM = 100.0),
                sample(60, -5.789, -35.210).copy(altitudeM = 130.0),
                sample(120, -5.788, -35.210).copy(altitudeM = 120.0),
            ),
        )!!

        assertThat(route.elevationProfile).hasSize(3)
        assertThat(route.elevationProfile[0]).isCloseTo(0f, offset(0.001f))
        assertThat(route.elevationProfile[1]).isCloseTo(1f, offset(0.001f))
        assertThat(route.elevationProfile[2]).isCloseTo(2f / 3f, offset(0.001f))
    }

    @Test
    fun `leaves elevation profile empty without enough altitude or with flat relief`() {
        val withoutAltitude = routeData(
            listOf(
                sample(0, -5.790, -35.210),
                sample(60, -5.789, -35.210),
            ),
        )!!
        val oneAltitude = routeData(
            listOf(
                sample(0, -5.790, -35.210).copy(altitudeM = 100.0),
                sample(60, -5.789, -35.210),
            ),
        )!!
        val flatRelief = routeData(
            listOf(
                sample(0, -5.790, -35.210).copy(altitudeM = 100.0),
                sample(60, -5.789, -35.210).copy(altitudeM = 100.4),
            ),
        )!!

        assertThat(withoutAltitude.elevationProfile).isEmpty()
        assertThat(oneAltitude.elevationProfile).isEmpty()
        assertThat(flatRelief.elevationProfile).isEmpty()
    }

    private fun sample(offset: Int, latitude: Double?, longitude: Double?) = ActivitySample(
        offsetSec = offset,
        latitude = latitude,
        longitude = longitude,
    )
}
