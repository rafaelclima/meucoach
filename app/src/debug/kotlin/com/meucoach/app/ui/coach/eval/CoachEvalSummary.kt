package com.meucoach.app.ui.coach.eval

/**
 * Result of one synthetic eval suite (F1d or F2d). The suite only records;
 * the caller decides the gate (the JVM test asserts, the on-device harness
 * writes the report and logs).
 */
data class CoachEvalSummary(
    val id: String,
    val rows: List<String>,
    val fallbacks: List<String>,
    val failures: List<String>,
    val metrics: List<String>,
    val report: String,
) {
    val total: Int get() = rows.size

    val passed: Int get() = rows.count { it.contains("| PASS |") }

    val rejected: Int get() = rows.count { it.contains("| FALLBACK |") }

    val failed: Int get() = rows.count { it.contains("| FAIL |") }

    fun logLine(): String = "$id executed=$total valid=$passed fallback=$rejected fail=$failed " +
        "gate20of30=${passed >= 20 && failed == 0}"
}
