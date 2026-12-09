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

    /**
     * Independent number check violations. A validator rejection is a
     * fallback, not an invented number passing; only a FAIL with this reason
     * means the narrative reached the independent check with a number outside
     * the cited facts.
     */
    val inventedNumbers: Int get() = failures.count { it.contains("números fora", ignoreCase = true) }

    /**
     * The L4 gate as specified: at least 20 valid scenarios and no invented
     * number passing. Parse/native failures fail closed (proxy in production)
     * and do not lower the valid count below the gate by themselves.
     */
    val gateMet: Boolean get() = passed >= GATE_VALID && inventedNumbers == 0

    fun logLine(): String = "$id executed=$total valid=$passed fallback=$rejected fail=$failed " +
        "inventedNumbers=$inventedNumbers gate20of30=$gateMet"

    companion object {
        const val GATE_VALID = 20
    }
}
