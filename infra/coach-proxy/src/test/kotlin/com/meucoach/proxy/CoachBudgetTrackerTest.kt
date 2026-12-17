package com.meucoach.proxy

import io.ktor.http.HttpStatusCode
import java.nio.file.Files
import java.time.YearMonth
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CoachBudgetTrackerTest {
    @Test
    fun `alerts fire once at 80 and once at 100`() {
        val alerts = mutableListOf<String>()
        val tracker = CoachBudgetTracker(
            limitUsd = 10.0,
            now = { YearMonth.of(2026, 12) },
            onAlert = alerts::add,
        )

        tracker.record(7.0)
        assertEquals(0, alerts.size)
        tracker.record(1.0) // reaches 80%
        assertEquals(1, alerts.size)
        assertTrue(alerts.single().contains("(80%)"))
        tracker.record(1.0)
        assertEquals(1, alerts.size)
        tracker.record(1.0) // reaches 100%
        assertEquals(2, alerts.size)
        assertTrue(alerts.last().contains("(100%)"))
        assertTrue(tracker.exhausted())
    }

    @Test
    fun `spend and warnings survive a restart via the state file`() {
        val dir = Files.createTempDirectory("coach-budget-test")
        val file = dir.resolve("budget.json")
        val month = { YearMonth.of(2026, 12) }
        val firstAlerts = mutableListOf<String>()
        val first = CoachBudgetTracker(
            limitUsd = 10.0,
            now = month,
            stateFile = file,
            onAlert = firstAlerts::add,
        )
        first.record(8.0)
        assertEquals(1, firstAlerts.size)
        assertTrue(Files.exists(file))

        val secondAlerts = mutableListOf<String>()
        val second = CoachBudgetTracker(
            limitUsd = 10.0,
            now = month,
            stateFile = file,
            onAlert = secondAlerts::add,
        )
        assertEquals(8.0, second.spentUsd())
        second.record(0.5)
        assertEquals(0, secondAlerts.size) // 80% warning already fired pre-restart.
        assertEquals(8.5, second.spentUsd())
    }

    @Test
    fun `new month resets spend and warnings`() {
        var month = YearMonth.of(2026, 12)
        val tracker = CoachBudgetTracker(limitUsd = 10.0, now = { month })

        tracker.record(9.0)
        assertTrue(tracker.exhausted() == false)
        month = YearMonth.of(2027, 1)
        tracker.record(1.0)

        assertEquals(YearMonth.of(2027, 1), tracker.currentMonth())
        assertEquals(1.0, tracker.spentUsd())
    }

    @Test
    fun `corrupt state file starts fresh instead of crashing`() {
        val dir = Files.createTempDirectory("coach-budget-corrupt")
        val file = dir.resolve("budget.json")
        Files.writeString(file, "not json{{{")

        val tracker = CoachBudgetTracker(
            limitUsd = 10.0,
            now = { YearMonth.of(2026, 12) },
            stateFile = file,
        )

        assertEquals(0.0, tracker.spentUsd())
        tracker.record(2.0) // rewrites the file with valid state.
        assertEquals(2.0, tracker.spentUsd())
    }

    @Test
    fun `health report degrades without upstreams and lists probe results`() {
        val (emptyStatus, emptyBody) = healthReport(emptyList())
        assertEquals(HttpStatusCode.ServiceUnavailable, emptyStatus)
        assertTrue(emptyBody.contains("degraded"))

        val (status, body) = healthReport(listOf("deepseek", "go"))
        assertEquals(HttpStatusCode.OK, status)
        assertTrue(body.startsWith("ok upstreams=deepseek,go"))
        assertTrue(body.contains("upstream deepseek configured"))
        assertFalse(body.contains("reachable"))

        val (_, probed) = healthReport(
            labels = listOf("deepseek"),
            reachability = mapOf("deepseek" to false),
        )
        assertTrue(probed.contains("upstream deepseek configured reachable=false"))
    }
}
