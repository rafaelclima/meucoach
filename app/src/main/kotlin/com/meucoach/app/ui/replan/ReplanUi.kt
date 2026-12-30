package com.meucoach.app.ui.replan

import androidx.compose.runtime.Immutable
import com.meucoach.app.application.ReplanChange
import com.meucoach.app.application.ReplanChangeKind
import com.meucoach.core.domain.prescription.PlannedSession
import com.meucoach.core.domain.replan.ReplanCause
import com.meucoach.core.domain.replan.ReplanSuggestion
import com.meucoach.core.domain.replan.ReplanTrigger
import com.meucoach.core.model.DataConfidence
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

/** Everything the Today screen needs to offer and explain a replanning revision. */
@Immutable
data class ReplanUiState(
    val isLoading: Boolean = false,
    val isApplying: Boolean = false,
    /**
     * Advances when an explicit request (move, day preferences, replan) reaches
     * its outcome. Sheets use it to bind the result to the request that opened
     * the flow instead of an older automatic suggestion.
     */
    val explicitResultId: Long = 0,
    /** True while an undo request is in flight. */
    val isUndoing: Boolean = false,
    val planVersion: Int = 1,
    val suggestion: ReplanSuggestionUi? = null,
    /** Diff of the latest accepted revision, shown by "Ver o que mudou". */
    val lastChange: ReplanVersionChangeUi? = null,
    /** The latest revision can be reverted as a new version (ADR 0028). */
    val canUndo: Boolean = false,
    /** The latest revision is an anticipation to today that can be cancelled (ADR 0086). */
    val canCancelAnticipation: Boolean = false,
    val message: String? = null,
    /** Eligible lost sessions for the Coach picker; `null` keeps the picker closed. */
    val missedSessions: List<MissedSessionUi>? = null,
    /** Future days that still accept a temporary reduction; `null` keeps it closed. */
    val lessTimeDays: List<LessTimeDayUi>? = null,
)

/** One selectable lost session; the date is the identity the domain validates. */
data class MissedSessionUi(val date: LocalDate, val title: String, val durationMin: Int?)

/** A future day with its persisted availability; any smaller value (including 0) is offered. */
data class LessTimeDayUi(val date: LocalDate, val currentMinutes: Int)

/** One temporary change requested in the picker; `minutes = 0` removes the day. */
data class LessTimeChange(val date: LocalDate, val minutes: Int) {
    val isRemoved: Boolean get() = minutes == 0
}

data class ReplanSuggestionUi(
    val versionFrom: Int,
    val versionTo: Int,
    val trigger: ReplanTrigger,
    val causes: List<ReplanCause>,
    val headline: String,
    val body: String,
    val changes: List<ReplanChangeUi>,
    val confidence: DataConfidence,
    /** What the user asked for, when this proposal answers a specific intent. */
    val requestNote: String? = null,
    /** The proposal anticipates a future session to today (ADR 0086), so today is not immutable. */
    val anticipatesToday: Boolean = false,
)

data class ReplanVersionChangeUi(
    val fromVersion: Int,
    val toVersion: Int,
    val reason: String,
    val changes: List<ReplanChangeUi>,
)

data class ReplanChangeUi(
    val date: LocalDate,
    val kind: ReplanChangeKind,
    val kindLabel: String,
    val previousLabel: String?,
    val nextLabel: String?,
    val previousTargetLabel: String? = null,
    val nextTargetLabel: String? = null,
)

internal fun ReplanSuggestion.toUi(changes: List<ReplanChange>, today: LocalDate? = null): ReplanSuggestionUi =
    ReplanSuggestionUi(
        versionFrom = expectedVersion,
        versionTo = expectedVersion + 1,
        trigger = trigger,
        causes = causes,
        headline = headline(today),
        body = body(today),
        changes = changes.map { it.toUi() },
        confidence = confidence,
        requestNote = requestNote(today),
        anticipatesToday = today != null && intent.sessionMove?.toDate == today,
    )

private fun ReplanSuggestion.requestNote(today: LocalDate?): String? {
    val missed = intent.requestedMissedDate
    return when {
        intent.temporaryAvailability.isNotEmpty() -> temporaryRequestNote()

        missed != null ->
            "Você indicou o treino de ${formatWeekday(missed)} " +
                "(${formatDate(missed)}) como perdido."

        intent.sessionMove != null -> moveRequestNote(today)

        else -> null
    }
}

private fun ReplanSuggestion.temporaryRequestNote(): String {
    val entries = intent.temporaryAvailability.sortedBy { it.date }
    if (entries.size == 1) {
        val entry = entries.single()
        return if (entry.isRemoved) {
            "Você indicou que não pode treinar em " +
                "${formatWeekday(entry.date)} (${formatDate(entry.date)})."
        } else {
            "Você indicou ${entry.minutes} min para " +
                "${formatWeekday(entry.date)} (${formatDate(entry.date)})."
        }
    }
    val detail = entries.joinToString(" · ") { entry ->
        val amount = if (entry.isRemoved) "sem treino" else "${entry.minutes} min"
        "${formatWeekday(entry.date)} (${formatDate(entry.date)}): $amount"
    }
    return "Você indicou: $detail."
}

private fun ReplanSuggestion.moveRequestNote(today: LocalDate?): String {
    val move = requireNotNull(intent.sessionMove) { "Move note requires a session move" }
    return if (today != null && move.toDate == today) {
        "Você pediu para antecipar o treino de " +
            "${formatWeekday(move.fromDate)} (${formatDate(move.fromDate)}) para hoje, com o mesmo tempo."
    } else {
        "Você pediu para mover o treino de " +
            "${formatWeekday(move.fromDate)} (${formatDate(move.fromDate)}) para " +
            "${formatWeekday(move.toDate)} (${formatDate(move.toDate)}) com o mesmo tempo."
    }
}

private fun ReplanSuggestion.headline(today: LocalDate?): String = when {
    intent.temporaryAvailability.isNotEmpty() -> "Cabe no tempo que você tem?"

    intent.requestedMissedDate != null -> "Ajustar o resto da semana?"

    causes == listOf(ReplanCause.DAY_PREFERENCE_CHANGED) && intent.dayPreferences?.isEmpty == true ->
        "Deixar o app escolher esta semana?"

    causes == listOf(ReplanCause.DAY_PREFERENCE_CHANGED) -> "Ajustar os dias desta semana?"

    causes == listOf(ReplanCause.DAY_MOVED) &&
        today != null &&
        intent.sessionMove?.toDate == today -> "Antecipar o treino para hoje?"

    causes == listOf(ReplanCause.DAY_MOVED) -> "Mover o treino de dia?"

    causes.size > 1 -> "Vale ajustar o resto da semana?"

    causes == listOf(ReplanCause.TIMEZONE_CONTEXT_CHANGED) -> "Seu fuso mudou"

    else -> triggerHeadline()
}

private fun ReplanSuggestion.triggerHeadline(): String = when (trigger) {
    ReplanTrigger.ENGINE_UPGRADE -> "Nova versão do treino disponível"
    ReplanTrigger.DATA_READY -> "Chegaram dados novos do seu relógio"
    ReplanTrigger.PROFILE_CHANGED -> "Seu perfil mudou"
    ReplanTrigger.USER_REQUEST -> "Reorganizar o resto da semana?"
    ReplanTrigger.RACE_COMPLETED -> "Ajustar o resto da semana após a prova?"
    ReplanTrigger.RACE_CHANGED -> "A prova mudou"
    ReplanTrigger.MISSED_SESSIONS -> "Dá para ajustar o resto da semana"
    else -> "Sua disponibilidade mudou"
}

private fun ReplanSuggestion.body(today: LocalDate?): String = when {
    intent.temporaryAvailability.isNotEmpty() ->
        "Só os próximos dias mudam para caber na sua disponibilidade temporária, " +
            "sem repor carga e sem mexer no que já passou."

    intent.requestedMissedDate != null ->
        "Posso reorganizar só os próximos dias, sem repor o treino perdido e sem mexer no que já passou."

    causes == listOf(ReplanCause.DAY_PREFERENCE_CHANGED) && intent.dayPreferences?.isEmpty == true ->
        "Você devolveu a escolha dos dias ao app nesta semana. " +
            "Posso reorganizar só os próximos dias, sem repor carga e sem mexer no que já passou."

    causes == listOf(ReplanCause.DAY_PREFERENCE_CHANGED) ->
        "As próximas semanas já usam sua preferência. Posso reorganizar só os próximos dias desta, " +
            "sem aumentar a carga e sem mexer no que já passou."

    causes == listOf(ReplanCause.DAY_MOVED) &&
        today != null &&
        intent.sessionMove?.toDate == today ->
        "O treino vai para hoje com o mesmo tempo. O dia de origem vira descanso; " +
            "se você não fizer hoje, hoje conta como treino não realizado."

    causes == listOf(ReplanCause.DAY_MOVED) ->
        "O treino vai para o novo dia com o mesmo tempo, sem aumentar a carga e sem mexer no que já passou."

    causes.size > 1 -> {
        "Mais de um motivo motivou a revisão: ${causes.joinToString(" e ") { it.label() }}. " +
            "Posso reorganizar só os próximos dias, sem repor carga e sem mexer no que já passou."
    }

    causes == listOf(ReplanCause.TIMEZONE_CONTEXT_CHANGED) ->
        "O fuso que define seus dias mudou. Posso reorganizar só os próximos dias, " +
            "sem aumentar a carga e sem mexer no que já passou."

    else -> triggerBody()
}

private fun ReplanSuggestion.triggerBody(): String = when (trigger) {
    ReplanTrigger.ENGINE_UPGRADE ->
        "O plano foi atualizado. Posso regenerar só os próximos dias, " +
            "sem aumentar a carga e sem mexer no que já passou."

    ReplanTrigger.DATA_READY ->
        "Os dados da sincronização chegaram. Posso reavaliar só os próximos dias " +
            "com os dados disponíveis, sem aumentar a carga e sem mexer no que já passou."

    ReplanTrigger.PROFILE_CHANGED ->
        "Seu perfil de planejamento mudou. Posso reorganizar só os próximos dias, " +
            "sem aumentar a carga e sem mexer no que já passou."

    ReplanTrigger.USER_REQUEST ->
        "O que já passou e o treino de hoje ficam como estão. A mudança vale só para os próximos dias."

    ReplanTrigger.MISSED_SESSIONS ->
        "$missedSentence Posso reorganizar só os próximos dias, " +
            "sem repor carga e sem mexer no que já passou."

    ReplanTrigger.RACE_COMPLETED ->
        "Você concluiu a prova. Posso encurtar os próximos dias e tirar o treino forte " +
            "durante a recuperação, sem repor carga e sem mexer no que já passou."

    ReplanTrigger.RACE_CHANGED ->
        "A prova mudou (data, distância, meta ou situação). Posso reorganizar só os próximos dias, " +
            "sem repor carga, sem aumentar o volume e sem mexer no que já passou."

    else ->
        "Posso reorganizar só os próximos dias com os horários que você tem agora, " +
            "sem aumentar a carga e sem mexer no que já passou."
}

private fun ReplanCause.label(): String = when (this) {
    ReplanCause.PROFILE_CHANGED -> "perfil"
    ReplanCause.TIMEZONE_CONTEXT_CHANGED -> "fuso"
    ReplanCause.MISSED_SESSIONS -> "treinos não concluídos"
    ReplanCause.AVAILABILITY_CHANGED -> "disponibilidade"
    ReplanCause.USER_REQUEST -> "pedido seu"
    ReplanCause.RACE_COMPLETED -> "recuperação após a prova"
    ReplanCause.RACE_CHANGED -> "prova"
    ReplanCause.DATA_READY -> "dados da sincronização"
    ReplanCause.ENGINE_UPGRADE -> "nova versão do plano"
    ReplanCause.TEMPORARY_AVAILABILITY -> "tempo reduzido"
    ReplanCause.DAY_PREFERENCE_CHANGED -> "dias preferidos"
    ReplanCause.DAY_MOVED -> "treino movido de dia"
}

internal fun ReplanChange.toUi(): ReplanChangeUi = ReplanChangeUi(
    date = date,
    kind = kind,
    kindLabel = when (kind) {
        ReplanChangeKind.ADDED -> "Novo"
        ReplanChangeKind.REMOVED -> "Sai"
        ReplanChangeKind.MODIFIED -> "Muda"
    },
    previousLabel = before?.label(),
    nextLabel = after?.label(),
    previousTargetLabel = before?.targets?.shortLabel(),
    nextTargetLabel = after?.targets?.shortLabel(),
)

internal fun PlannedSession.label(): String = durationMin?.let { "$title · $it min" } ?: title

/**
 * Alvo principal resumido para o diff. Quando título/duração são iguais mas o
 * alvo mudou (ex: FC 140–154 → 137–151), é esse detalhe que explica o "Muda".
 */
internal fun com.meucoach.core.domain.prescription.PrescriptionTargets.shortLabel(): String? = heartRate?.let { hr ->
    val range = hr.maxBpm?.let { max -> "${hr.minBpm}–$max" } ?: "${hr.minBpm}+"
    "FC $range bpm"
} ?: pace?.let { target ->
    "Ritmo ${target.fast.format()}–${target.slow.format()} /km"
} ?: rpe?.let { "Esforço $it/10" } ?: zone ?: distanceKm?.let { "$it km" }

private val ReplanSuggestion.missedSentence: String
    get() = when (missedTrainableCount) {
        1 -> "1 treino desta semana não aconteceu."
        else -> "$missedTrainableCount treinos desta semana não aconteceram."
    }

/** Short weekday used by change rows and pickers: "Seg", "Qua". */
internal fun formatDay(date: LocalDate): String {
    val locale = Locale.forLanguageTag("pt-BR")
    val label = date.dayOfWeek.getDisplayName(TextStyle.SHORT, locale)
    return label.replaceFirstChar { it.uppercaseChar() }.trimEnd('.')
}

/** Full weekday for sentences: "segunda-feira", "sábado". */
internal fun formatWeekday(date: LocalDate): String =
    date.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.forLanguageTag("pt-BR"))

/** Day and month without the year: "02/11". */
internal fun formatDate(date: LocalDate): String =
    String.format(Locale.ROOT, "%02d/%02d", date.dayOfMonth, date.monthValue)

/** Picker row label: "Sex 06/11". */
internal fun formatDayDate(date: LocalDate): String = "${formatDay(date)} ${formatDate(date)}"
