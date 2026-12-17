package com.meucoach.proxy

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.time.YearMonth
import java.time.ZoneOffset

/**
 * Monthly budget alert for DeepSeek usage (T-04).
 *
 * Legacy behaviour preserved: the tracker never blocks a request unless the
 * operator opts in (see COACH_BUDGET_BLOCKING in Main); the quality-first
 * policy wins by default. What changed: the month total and the 80%/100%
 * warning flags persist to [stateFile] when configured, so a restart no
 * longer resets the spend or re-fires alerts, and crossings are also handed
 * to [onAlert] (operator webhook). Prices are the conservative peak
 * estimates from the DeepSeek pricing page (01/12/2026). [onAlert] runs
 * inside [record]'s lock: it must be fast/non-blocking (spawn work instead).
 */
internal class CoachBudgetTracker(
    private val limitUsd: Double,
    private val stateFile: Path? = null,
    private val onAlert: (String) -> Unit = {},
    // Last on purpose: existing callers pass the clock as a trailing lambda.
    private val now: () -> YearMonth = { YearMonth.now(ZoneOffset.UTC) },
) {
    private var month: YearMonth = now()
    private var spentUsd = 0.0
    private var warned80 = false
    private var warned100 = false

    init {
        loadPersisted()
    }

    @Synchronized
    fun record(costUsd: Double) {
        if (!costUsd.isFinite() || costUsd <= 0.0 || limitUsd <= 0.0) return
        syncMonth()
        spentUsd += costUsd
        val ratio = spentUsd / limitUsd
        if (!warned80 && ratio >= 0.8) {
            warned80 = true
            notifyCrossing(80)
        }
        if (!warned100 && ratio >= 1.0) {
            warned100 = true
            notifyCrossing(100)
        }
        persist()
    }

    @Synchronized
    fun spentUsd(): Double = spentUsd

    @Synchronized
    fun currentMonth(): YearMonth = month

    /** True once this month's estimated spend reached the configured limit. */
    @Synchronized
    fun exhausted(): Boolean {
        syncMonth()
        return limitUsd > 0.0 && spentUsd >= limitUsd
    }

    private fun syncMonth() {
        val current = now()
        if (current != month) {
            month = current
            spentUsd = 0.0
            warned80 = false
            warned100 = false
        }
    }

    private fun notifyCrossing(percent: Int) {
        val message =
            "coach budget month=$month spentUsd=${"%.6f".format(spentUsd)} " +
                "limitUsd=${"%.2f".format(limitUsd)} ($percent%)"
        println(message)
        onAlert(message)
    }

    private fun loadPersisted() {
        val file = stateFile ?: return
        try {
            if (!Files.exists(file)) return
            val root = Json.parseToJsonElement(Files.readString(file)).jsonObject
            val storedMonth = root["month"]?.jsonPrimitive?.content?.let(YearMonth::parse)
            // A state file from another month is history, not current spend.
            if (storedMonth == null || storedMonth != month) return
            spentUsd = root["spentUsd"]?.jsonPrimitive?.doubleOrNull ?: 0.0
            warned80 = root["warned80"]?.jsonPrimitive?.booleanOrNull ?: false
            warned100 = root["warned100"]?.jsonPrimitive?.booleanOrNull ?: false
        } catch (e: Exception) {
            // Corrupt/unreadable state must never take the proxy down: start
            // the month at zero and let the next record() rewrite the file.
            println("coach budget state file unreadable, starting fresh: ${e.message}")
            spentUsd = 0.0
            warned80 = false
            warned100 = false
        }
    }

    private fun persist() {
        val file = stateFile ?: return
        try {
            Files.createDirectories(file.parent ?: Path.of("."))
            val json = buildString {
                append('{')
                append("\"month\":\"").append(month).append("\",")
                append("\"spentUsd\":").append(spentUsd).append(',')
                append("\"warned80\":").append(warned80).append(',')
                append("\"warned100\":").append(warned100)
                append('}')
            }
            val tmp = file.resolveSibling(file.fileName.toString() + ".tmp")
            Files.writeString(tmp, json)
            try {
                Files.move(tmp, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
            } catch (e: Exception) {
                Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING)
            }
        } catch (e: Exception) {
            println("coach budget state file write failed: ${e.message}")
        }
    }
}
