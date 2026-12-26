package com.meucoach.app.coach.litert

import java.math.BigDecimal

/**
 * Digest-only rendering for get_health results: one labeled line per day
 * (newest first) with the daily metrics and the check-in fields when
 * present, instead of the raw JSON whose nested `checkIn` object the speaker
 * ignored on device ("não tenho acesso direto ao seu check-in" right after
 * `get_health` ran with count=1). Absence stays explicit as "—" or
 * "não registrado"/"não respondi", never zero. Reflection-based, like the
 * plan/activity digests; returns null for other tools or empty lists so the
 * JSON path in the engine stays.
 */
internal object HealthDigest {

    fun block(tool: String, count: Int, truncated: Boolean, data: Any?): String? {
        if (tool != "get_health") return null
        val raw = data as? Iterable<*> ?: return null
        val items = raw.filterNotNull()
        if (items.isEmpty()) return null
        val sorted = items.sortedByDescending { fieldString(it, "date") ?: "" }
        val truncNote = if (truncated) ", há mais itens — refine a consulta ou use o cursor" else ""
        return buildString {
            append(
                "[ferramenta get_health — saúde diária do mais recente para o mais antigo, " +
                    "$count no total$truncNote]",
            )
            sorted.forEach { day -> append("\n- ${dayLine(day)}") }
        }
    }

    private fun dayLine(day: Any): String = buildString {
        append(fieldString(day, "date") ?: "?")
        append(" | sono ")
        append(sleepDuration(fieldString(day, "sleepDurationMin")) ?: "—")
        append(" | FC repouso ")
        append(metric(day, "restingHeartRate")?.let { "$it bpm" } ?: "—")
        append(" | HRV ")
        append(metric(day, "hrvRmssdMs")?.let { "$it ms" } ?: "—")
        append(" | SpO2 ")
        append(metric(day, "spo2Avg")?.let { "$it%" } ?: "—")
        append(" | ")
        append(checkInLine(fieldValue(day, "checkIn")))
    }

    private fun checkInLine(checkIn: Any?): String {
        if (checkIn == null) return "check-in não registrado"
        val pain = fieldString(checkIn, "painLevel0to10")?.let { "$it/10" } ?: "não respondi"
        return "check-in: Sono ${fieldString(checkIn, "sleepQuality") ?: "—"}/5, " +
            "Fadiga ${fieldString(checkIn, "fatigue") ?: "—"}/5, " +
            "Dor muscular ${fieldString(checkIn, "soreness") ?: "—"}/5, " +
            "Estresse ${fieldString(checkIn, "stress") ?: "—"}/5, " +
            "Recuperação ${fieldString(checkIn, "hooperSum") ?: "—"}/20 (Hooper), " +
            "doença/lesão ${triState(fieldValue(checkIn, "illnessOrInjury"))}, " +
            "calor ${heat(fieldValue(checkIn, "heatLevel"))}, " +
            "dor em um ponto $pain, " +
            "passada alterada ${triState(fieldValue(checkIn, "gaitAltered"))}, " +
            "piorou no dia seguinte ${triState(fieldValue(checkIn, "painWorseNextDay"))}"
    }

    private fun triState(value: Any?): String = when (value) {
        true -> "sim"
        false -> "não"
        else -> "não respondi"
    }

    private fun heat(value: Any?): String = when (value?.toString()) {
        "HOT" -> "sim"
        "NONE" -> "não"
        else -> "—"
    }

    /**
     * Sleep in the form runners and sleep apps use ("6h47", "7h", "45 min")
     * instead of raw total minutes: on device the speaker copied the digest's
     * "sono 407 min" as "407 minutos" (user 0, 25/12/2026). The raw-minute
     * equivalence is deliberately absent, like the seconds equivalence of
     * pace in [PlanDigest.clockPace].
     */
    private fun sleepDuration(raw: String?): String? {
        val minutes = raw?.toIntOrNull() ?: return raw
        if (minutes < 0) return raw
        val hours = minutes / 60
        val rest = minutes % 60
        return when {
            hours == 0 -> "$rest min"
            rest == 0 -> "${hours}h"
            else -> "${hours}h${rest.toString().padStart(2, '0')}"
        }
    }

    private fun metric(target: Any, name: String): String? = when (val value = fieldValue(target, name)) {
        null -> null
        is Double -> formatNumber(value)
        is Float -> formatNumber(value.toDouble())
        else -> value.toString()
    }

    private fun formatNumber(value: Double): String = if (!value.isFinite()) {
        value.toString()
    } else {
        BigDecimal.valueOf(value).stripTrailingZeros().toPlainString()
    }

    private fun fieldString(target: Any, name: String): String? = fieldValue(target, name)?.toString()

    private fun fieldValue(target: Any, name: String): Any? = runCatching {
        val field = target.javaClass.getDeclaredField(name)
        field.isAccessible = true
        field.get(target)
    }.getOrNull()
}
