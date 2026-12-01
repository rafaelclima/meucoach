package com.meucoach.proxy

import java.time.YearMonth
import java.time.ZoneOffset

/**
 * Best-effort monthly budget alert for DeepSeek usage.
 *
 * The proxy is stateless and may restart; this tracker is operational
 * visibility, not billing. It never blocks a request: the quality-first policy
 * wins, and the alert only tells the operator when the month is close to the
 * configured limit. Prices are the conservative peak estimates from the
 * DeepSeek pricing page (01/12/2026).
 */
internal class CoachBudgetTracker(
    private val limitUsd: Double,
    private val now: () -> YearMonth = { YearMonth.now(ZoneOffset.UTC) },
) {
    private var month = now()
    private var spentUsd = 0.0
    private var warned80 = false
    private var warned100 = false

    @Synchronized
    fun record(costUsd: Double) {
        if (!costUsd.isFinite() || costUsd <= 0.0 || limitUsd <= 0.0) return
        val current = now()
        if (current != month) {
            month = current
            spentUsd = 0.0
            warned80 = false
            warned100 = false
        }
        spentUsd += costUsd
        val ratio = spentUsd / limitUsd
        if (!warned80 && ratio >= 0.8) {
            warned80 = true
            println(
                "coach budget month=$month spentUsd=${"%.6f".format(spentUsd)} " +
                    "limitUsd=${"%.2f".format(limitUsd)} (80%)",
            )
        }
        if (!warned100 && ratio >= 1.0) {
            warned100 = true
            println(
                "coach budget month=$month spentUsd=${"%.6f".format(spentUsd)} " +
                    "limitUsd=${"%.2f".format(limitUsd)} (100%)",
            )
        }
    }

    @Synchronized
    fun spentUsd(): Double = spentUsd

    @Synchronized
    fun currentMonth(): YearMonth = month
}
