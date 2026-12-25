package com.meucoach.app.coach.litert

import java.time.LocalDate

/**
 * Digest-only rendering for get_plan results: one labeled line per planned
 * session (chronological) plus the selected prescription, instead of the
 * raw weekly-plan JSON that overflowed the facts cap and was head-trimmed,
 * losing the later sessions (on device the speaker then claimed it had no
 * access to the workout the app itself had prepared). Sessions are also
 * tagged relative to the snapshot date (passado/hoje/futuro) and the first
 * session from today on is repeated on its own line: on device the speaker
 * picked the Monday (past) line as the "next workout" when asked on Friday.
 * Reflection-based, like the activity digest; null when the result has
 * neither plan nor prescription (the JSON path in the engine stays).
 */
internal object PlanDigest {

    /**
     * Clock form of a pace in s/km ("8:20/km"): the only pace form the
     * digests carry. The raw-seconds equivalence is deliberately absent —
     * useless to runners and a waste of prompt tokens (user 0, 25/12/2026).
     */
    fun clockPace(totalSec: Int): String {
        val minutes = totalSec / 60
        val seconds = (totalSec % 60).toString().padStart(2, '0')
        return "$minutes:$seconds/km"
    }

    fun block(tool: String, count: Int, truncated: Boolean, data: Any?, snapshotDate: String): String? {
        if (tool != "get_plan") return null
        val plan = data?.let { fieldValue(it, "plan") }
        val prescription = data?.let { fieldValue(it, "prescription") }
        if (plan == null && prescription == null) return null
        val weekStart = nestedString(plan, "weekStart") ?: "?"
        val weeklyMinutes = nestedString(plan, "weeklyMinutes") ?: "—"
        val sessionsRaw = plan?.let { fieldValue(it, "sessions") }
        val sessions = when (sessionsRaw) {
            is Iterable<*> -> sessionsRaw.filterNotNull()

            else -> if (sessionsRaw?.javaClass?.isArray == true) {
                (sessionsRaw as Array<*>).filterNotNull()
            } else {
                emptyList()
            }
        }.sortedBy { fieldString(it, "date") ?: "" }
        val truncNote = if (truncated) ", há mais itens — refine a consulta ou use o cursor" else ""
        val today = runCatching { LocalDate.parse(snapshotDate) }.getOrNull()
        return buildString {
            append("[ferramenta get_plan — plano semanal e prescrição, $count no total$truncNote]")
            append("\nsemana $weekStart | $weeklyMinutes min previstos")
            if (today != null) {
                append("\na partir de hoje ($today): ${nextSessionLine(sessions, today)}")
            }
            sessions.forEach { session -> append("\n- ${sessionLine(session, today)}") }
            prescription?.let { append("\nprescrição ${prescriptionLine(it)}") }
        }
    }

    /** First session dated today or later (sessions sorted ascending), engine-computed. */
    private fun nextSessionLine(sessions: List<Any>, today: LocalDate): String {
        val next = sessions.firstOrNull { session ->
            val date = sessionDate(session)
            date != null && !date.isBefore(today)
        }
        return next?.let { sessionLine(it, today) } ?: "nenhuma sessão restante nesta semana"
    }

    private fun sessionDate(session: Any): LocalDate? {
        val raw = fieldString(session, "date") ?: return null
        return runCatching { LocalDate.parse(raw) }.getOrNull()
    }

    private fun relativeMarker(date: LocalDate?, today: LocalDate?): String {
        if (date == null || today == null) return ""
        return when {
            date.isBefore(today) -> " | passado"
            date.isAfter(today) -> " | futuro"
            else -> " | hoje"
        }
    }

    private fun sessionLine(session: Any, today: LocalDate?): String {
        val date = fieldString(session, "date") ?: "?"
        val type = fieldString(session, "type") ?: "?"
        val title = fieldString(session, "title") ?: "?"
        val duration = fieldString(session, "durationMin") ?: "—"
        val targets = fieldValue(session, "targets")
        val paceSec = nestedString(targets, "paceSlowSecPerKm")?.toIntOrNull()
        val pace = paceSec?.let { clockPace(it) } ?: "—"
        val distance = nestedString(targets, "distanceKm") ?: "—"
        val rpe = nestedString(targets, "rpe") ?: "—"
        val structure = fieldValue(session, "structure")
        val warmup = nestedString(structure, "warmupMin") ?: "—"
        val cooldown = nestedString(structure, "cooldownMin") ?: "—"
        val total = nestedString(structure, "totalMin") ?: "—"
        val status = fieldString(session, "status") ?: "—"
        val marker = relativeMarker(sessionDate(session), today)
        val id = fieldString(session, "id") ?: "?"
        return "$date | $type | $title | $duration min | pace lento $pace | $distance km | RPE $rpe | " +
            "estrutura $warmup+$cooldown/$total min | $status$marker | id $id"
    }

    private fun prescriptionLine(prescription: Any): String {
        val date = fieldString(prescription, "date") ?: "?"
        val type = fieldString(prescription, "prescribedType") ?: "?"
        val title = fieldString(prescription, "title") ?: "?"
        val duration = fieldString(prescription, "prescribedDurationMin") ?: "—"
        val targets = fieldValue(prescription, "targets")
        val paceSec = nestedString(targets, "paceSlowSecPerKm")?.toIntOrNull()
        val pace = paceSec?.let { clockPace(it) } ?: "—"
        val distance = nestedString(targets, "distanceKm") ?: "—"
        val rpe = nestedString(targets, "rpe") ?: "—"
        val sessionId = fieldString(prescription, "plannedSessionId") ?: "—"
        val confidence = fieldString(prescription, "confidence") ?: "—"
        return "$date: $type \"$title\" $duration min | pace lento $pace | $distance km | RPE $rpe | " +
            "sessão $sessionId | confiança $confidence"
    }

    private fun nestedString(target: Any?, name: String): String? = target?.let { fieldString(it, name) }

    private fun fieldString(target: Any, name: String): String? = fieldValue(target, name)?.toString()

    private fun fieldValue(target: Any, name: String): Any? = runCatching {
        val field = target.javaClass.getDeclaredField(name)
        field.isAccessible = true
        field.get(target)
    }.getOrNull()
}
