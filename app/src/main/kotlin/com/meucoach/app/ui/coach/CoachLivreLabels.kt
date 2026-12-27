package com.meucoach.app.ui.coach

import com.meucoach.app.coach.litert.CoachLivreErrorKind
import com.meucoach.core.domain.coach.chat.CoachTraceEntry
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Presentation copy of the Coach Livre chat-first screen (ADR 0097 §2.9).
 *
 * Presentation only: friendly pt-BR names for the read-only tools, honest
 * status/error copy and day/time labels in the profile zone. Tool names
 * never reach the surface raw, and no copy here computes or invents data —
 * counts and period buckets come straight from the closed D-11 trace.
 */
internal object CoachLivreLabels {

    /** Friendly name of one read-only tool consulted while answering. */
    fun toolLabel(tool: String): String = TOOL_LABELS[tool] ?: DEFAULT_TOOL_LABEL

    /** Status line while the selected engine prepares the answer. */
    const val PREPARING = "Preparando o Coach…"

    /** Status line while the planner decides what to consult. */
    const val PLANNING = "Consultando seus dados…"

    /** Status line prefix while a tool runs: "Consultando suas corridas…". */
    fun consulting(tool: String): String = "Consultando ${toolLabel(tool)}…"

    /** Status line header of the trace disclosure. */
    const val TRACE_TITLE = "Dados usados nesta resposta"

    /** Shown inside the expanded trace when no tool was consulted. */
    const val TRACE_EMPTY = "Nenhuma consulta foi feita — resposta de conhecimento geral."

    /** Shown inside the expanded trace when facts were summarized to fit. */
    const val TRACE_TRUNCATED = "Algumas consultas foram resumidas para caber na resposta."

    /** Short closing line of a cancelled answer. */
    const val CANCELLED = "Resposta cancelada. Nada foi guardado."

    /** Greeting of the empty conversation; the name comes from the profile. */
    fun greeting(athleteName: String?): String = if (athleteName.isNullOrBlank()) {
        "Oi! Pergunta sobre seus treinos, corridas ou recuperação."
    } else {
        "Oi, ${athleteName.trim()}! Pergunta sobre seus treinos, corridas ou recuperação."
    }

    /** Empty-state guidance under the greeting. */
    const val EMPTY_HINT = "A conversa fica guardada neste aparelho até você apagar. " +
        "O Coach pode errar e não substitui um profissional de saúde."

    /** Honest pt-BR copy per typed failure; never a technical reason. */
    fun errorCopy(kind: CoachLivreErrorKind): String = when (kind) {
        CoachLivreErrorKind.MODEL_UNAVAILABLE ->
            "O modelo do Coach ainda não está instalado neste aparelho. " +
                "Baixe em Dados e serviços para conversar no aparelho ou ative o modo nuvem."

        CoachLivreErrorKind.BUSY ->
            "Já estou respondendo outra pergunta. Espera só um instante e tenta de novo."

        CoachLivreErrorKind.TIMEOUT ->
            "Demorou demais e não consegui terminar. Tenta de novo?"

        CoachLivreErrorKind.INFERENCE ->
            "Algo falhou aqui dentro e não consegui responder. Tenta de novo?"

        CoachLivreErrorKind.CONTEXT_OVERFLOW ->
            "A conversa ficou longa demais para responder agora. " +
                "Tenta de novo ou apaga a conversa para recomeçar."
    }

    /** Day divider label in the profile zone: Hoje / Ontem / data. */
    fun dayLabel(date: LocalDate, today: LocalDate): String = when (date) {
        today -> "Hoje"
        today.minusDays(1) -> "Ontem"
        else -> DAY_FORMAT.format(date)
    }

    /** Quiet per-message time (HH:mm) in the profile zone. */
    fun time(instant: Instant, zoneId: ZoneId): String = TIME_FORMAT.format(instant.atZone(zoneId))

    /** One expanded trace line: friendly tool, count and optional period. */
    fun traceLine(entry: CoachTraceEntry): String {
        val label = toolLabel(entry.tool)
        val count = if (entry.count == 1) "1 registro" else "${entry.count} registros"
        val bucket = entry.periodBucket
        return if (bucket == null) {
            "$label: $count"
        } else {
            "$label: $count · ${periodLabel(bucket)}"
        }
    }

    /** `yyyy-MM` bucket as `MM/yyyy` for the trace line. */
    fun periodLabel(bucket: String): String {
        val parts = bucket.split("-")
        return if (parts.size == 2) "${parts[1]}/${parts[0]}" else bucket
    }

    private val TOOL_LABELS = mapOf(
        "get_profile" to "seu perfil",
        "get_health" to "saúde, sono e check-ins",
        "get_training_state" to "prontidão e carga",
        "get_plan" to "seu plano",
        "get_training_history" to "seu histórico de treinos",
        "get_races" to "suas provas",
        "get_progress" to "sua evolução",
        "get_weather" to "o clima",
        "get_knowledge" to "o guia do app",
        "calculate" to "a calculadora",
        "search_activities" to "suas corridas",
        "get_activity" to "essa corrida",
        "get_activity_series" to "os dados dessa corrida",
        "get_app_state" to "o estado do app",
        "get_chat_history" to "a conversa",
    )

    private const val DEFAULT_TOOL_LABEL = "seus dados"

    private val DAY_FORMAT: DateTimeFormatter =
        DateTimeFormatter.ofPattern("dd/MM/uuuu", Locale.forLanguageTag("pt-BR"))
    private val TIME_FORMAT: DateTimeFormatter =
        DateTimeFormatter.ofPattern("HH:mm", Locale.forLanguageTag("pt-BR"))
}
