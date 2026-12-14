package com.meucoach.core.domain.coach

import com.meucoach.core.domain.prescription.DailyPrescription
import com.meucoach.core.domain.prescription.PlannedSession
import com.meucoach.core.domain.prescription.PrescriptionAdjustment
import com.meucoach.core.domain.prescription.WorkoutStructure
import com.meucoach.core.domain.prescription.WorkoutType
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters

/**
 * Deterministic session context for ASK_SESSION / ASK_HOW_TO_RUN (mapa Coach).
 *
 * Pure Kotlin/JVM: given the persisted week and (only for today) the persisted
 * prescription, it builds the only numbers the answer may cite plus the
 * `engineContext` the proxy rewrites. It never invents pace, FC, carga, VDOT
 * or decisions: a future day is always labelled as planned, readiness and
 * sleep only appear for today, and past/missing days are reported as such so
 * the caller can answer locally without a model call.
 */
enum class SessionTask {
    WHAT,
    HOW_TO,
}

data class SessionAnswer(
    val targetDate: LocalDate,
    val dayLabel: String,
    val session: PlannedSession?,
    val isToday: Boolean,
    val isTomorrow: Boolean,
    val isPlannedOnly: Boolean,
    val isRest: Boolean,
    val hasSession: Boolean,
    val engineContext: String,
    val allowedMinutes: Set<Int>,
    val allowedPercents: Set<Int>,
    val allowedCounts: Set<Int>,
    val allowedDistancesKm: Set<Double>,
    /**
     * Deterministic answer shown when the model is unreachable (ADR 0057):
     * motor copy only, no invention possible. Empty when there is no
     * session to report (the caller answers those days locally).
     */
    val fallback: String = "",
)

object CoachSessionAnswer {
    private val dayFormat: DateTimeFormatter = DateTimeFormatter.ofPattern("dd/MM")
    private val minuteRange = Regex(
        """(\d{1,4})\s*(?:[–-]|a|e)\s*(\d{1,4})\s?min\b""",
        RegexOption.IGNORE_CASE,
    )
    private val percentRange = Regex("""(\d{1,3})\s*(?:[–-]|a|e)\s*(\d{1,3})\s?%""", RegexOption.IGNORE_CASE)
    private val distanceRange = Regex(
        """(\d+(?:[.,]\d+)?)\s*(?:[–-]|a|e)\s*(\d+(?:[.,]\d+)?)\s?km\b""",
        RegexOption.IGNORE_CASE,
    )

    fun weekStart(today: LocalDate): LocalDate = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

    /**
     * Resolves a [DayOfWeek] slot to the date inside the week that holds
     * [today] (Monday..Sunday). A null slot means "the next relevant day" and
     * is resolved by the caller, never guessed here.
     */
    fun resolveDayInWeek(today: LocalDate, dayOfWeek: DayOfWeek): LocalDate =
        weekStart(today).plusDays((dayOfWeek.value - DayOfWeek.MONDAY.value).toLong())

    fun build(
        today: LocalDate,
        target: LocalDate,
        sessions: List<PlannedSession>,
        weeklyMinutes: Int,
        task: SessionTask,
        prescription: DailyPrescription? = null,
        shortSleep: Boolean = false,
        hasCheckIn: Boolean = false,
        stage: CoachStageContext = CoachStageContext.STANDARD,
    ): SessionAnswer {
        val session = sessions.find { it.date == target }
        val isToday = target == today
        val isTomorrow = target == today.plusDays(1)
        val dayLabel = dayLabel(today, target)
        val isRest = session?.type == WorkoutType.REST
        val hasSession = session != null
        val prescribed = if (isToday) prescription else null
        val isPlannedOnly = !isToday || prescribed == null
        val numbers = planNumbers(session, prescribed, weeklyMinutes, stage)
        val engineContext = engineContext(
            task = task,
            dayLabel = dayLabel,
            target = target,
            session = session,
            weeklyMinutes = weeklyMinutes,
            prescribed = prescribed,
            isPlannedOnly = isPlannedOnly,
            shortSleep = shortSleep && isToday,
            hasCheckIn = hasCheckIn && isToday,
            stage = stage,
        )
        return SessionAnswer(
            targetDate = target,
            dayLabel = dayLabel,
            session = session,
            isToday = isToday,
            isTomorrow = isTomorrow,
            isPlannedOnly = isPlannedOnly,
            isRest = isRest,
            hasSession = hasSession,
            engineContext = engineContext,
            allowedMinutes = numbers.minutes,
            allowedPercents = numbers.percents,
            allowedCounts = numbers.counts,
            allowedDistancesKm = numbers.distancesKm,
            fallback = fallbackCopy(dayLabel, session, prescribed, isPlannedOnly, task, stage),
        )
    }

    private data class SessionNumbers(
        val minutes: Set<Int> = emptySet(),
        val percents: Set<Int> = emptySet(),
        val counts: Set<Int> = emptySet(),
        val distancesKm: Set<Double> = emptySet(),
    ) {
        operator fun plus(other: SessionNumbers): SessionNumbers = SessionNumbers(
            minutes = minutes + other.minutes,
            percents = percents + other.percents,
            counts = counts + other.counts,
            distancesKm = distancesKm + other.distancesKm,
        )
    }

    /**
     * Numbers the model may echo from this session: the typed plan values plus
     * every number the engine itself renders in the title/rationale/structure.
     * Without the structure, an honest answer that repeats "8 min" of warm-up
     * or "6 × 20 s" is rejected as an unplanned duration (the fallback then
     * hides the prose). Dates are not scanned: the day line is not a workout
     * fact and must not authorize a bare 2026/12/09.
     */
    private fun planNumbers(
        session: PlannedSession?,
        prescribed: DailyPrescription?,
        weeklyMinutes: Int,
        stage: CoachStageContext,
    ): SessionNumbers {
        val typedMinutes = buildSet {
            add(weeklyMinutes)
            session?.durationMin?.let(::add)
            prescribed?.plannedDurationMin?.let(::add)
            prescribed?.prescribedDurationMin?.let(::add)
        }
        val typedDistances = buildSet {
            session?.targets?.distanceKm?.let(::add)
            prescribed?.targets?.distanceKm?.let(::add)
        }
        val engineText = buildString {
            session?.let {
                append(it.title).append(' ').append(it.rationale).append(' ')
                it.structure?.let { structure -> append(structure.steps().joinToString(" ")).append(' ') }
            }
            prescribed?.let {
                append(it.title).append(' ').append(it.rationale).append(' ')
                it.structure?.let { structure -> append(structure.steps().joinToString(" ")).append(' ') }
            }
        }
        val quoted = numbersIn(engineText)
        val structure = structureNumbers(session?.structure) + structureNumbers(prescribed?.structure)
        val stageNumbers = CoachStagePackBuilder.allowedNumbers(stage)
        return SessionNumbers(
            minutes = typedMinutes + structure.minutes + quoted.minutes + stageNumbers.minutes,
            percents = structure.percents + quoted.percents + stageNumbers.percents,
            counts = structure.counts + quoted.counts + stageNumbers.counts,
            distancesKm = typedDistances + structure.distancesKm + quoted.distancesKm + stageNumbers.distancesKm,
        )
    }

    private fun structureNumbers(structure: WorkoutStructure?): SessionNumbers {
        if (structure == null) return SessionNumbers()
        val minutes = mutableSetOf(structure.totalMin, structure.plannedMinutes)
        (structure.totalMin - structure.plannedMinutes).takeIf { it >= 1 }?.let(minutes::add)
        if (structure.warmupMin > 0) minutes += structure.warmupMin
        if (structure.cooldownMin > 0) minutes += structure.cooldownMin
        val counts = mutableSetOf<Int>()
        structure.blocks.forEach { block ->
            block.repetitions?.let(counts::add)
            block.workSec?.let { addDuration(it, minutes, counts) }
            block.recoverySec?.let { addDuration(it, minutes, counts) }
        }
        return SessionNumbers(minutes = minutes, counts = counts)
    }

    /** Mirrors the human label: under a minute is seconds, otherwise whole minutes. */
    private fun addDuration(seconds: Int, minutes: MutableSet<Int>, counts: MutableSet<Int>) {
        if (seconds < 60) {
            counts += seconds
            return
        }
        minutes += seconds / 60
        (seconds % 60).takeIf { it > 0 }?.let(counts::add)
    }

    private fun numbersIn(text: String): SessionNumbers {
        val typed = typedRanges(text)
        return SessionNumbers(
            minutes = buildSet {
                CoachNumberPatterns.minutes.findAll(text).forEach { match ->
                    match.groupValues[1].toIntOrNull()?.let(::add)
                }
                minuteRange.findAll(text).forEach { match -> addRange(match, ::add) }
            },
            percents = buildSet {
                CoachNumberPatterns.percent.findAll(text).forEach { match ->
                    match.groupValues[1].toIntOrNull()?.let(::add)
                }
                percentRange.findAll(text).forEach { match -> addRange(match, ::add) }
            },
            distancesKm = buildSet {
                CoachNumberPatterns.distanceKm.findAll(text).forEach { match ->
                    match.groupValues[1].replace(',', '.').toDoubleOrNull()?.let(::add)
                }
                distanceRange.findAll(text).forEach { match ->
                    match.groupValues[1].replace(',', '.').toDoubleOrNull()?.let(::add)
                    match.groupValues[2].replace(',', '.').toDoubleOrNull()?.let(::add)
                }
            },
            counts = CoachNumberPatterns.bareNumber.findAll(text)
                .filterNot { match -> typed.any { span -> match.range.first in span && match.range.last in span } }
                .mapNotNull { match ->
                    val value = match.value.replace(',', '.').toDoubleOrNull() ?: return@mapNotNull null
                    value.toInt().takeIf { value == it.toDouble() }
                }
                .toSet(),
        )
    }

    private fun addRange(match: MatchResult, add: (Int) -> Unit) {
        match.groupValues[1].toIntOrNull()?.let(add)
        match.groupValues[2].toIntOrNull()?.let(add)
    }

    private fun typedRanges(text: String): List<IntRange> = buildList {
        CoachNumberPatterns.minutes.findAll(text).forEach { add(it.range) }
        minuteRange.findAll(text).forEach { add(it.range) }
        CoachNumberPatterns.percent.findAll(text).forEach { add(it.range) }
        percentRange.findAll(text).forEach { add(it.range) }
        CoachNumberPatterns.distanceKm.findAll(text).forEach { add(it.range) }
        distanceRange.findAll(text).forEach { add(it.range) }
    }

    /**
     * Motor-only answer for an unreachable model: what day, what workout,
     * how long, planned or prescribed — plus the effort line for HOW_TO.
     * No pace, no FC, no invention; the validator never sees it.
     */
    private fun fallbackCopy(
        dayLabel: String,
        session: PlannedSession?,
        prescribed: DailyPrescription?,
        isPlannedOnly: Boolean,
        task: SessionTask,
        stage: CoachStageContext,
    ): String {
        if (session == null) return ""
        if (session.type == WorkoutType.REST) return "$dayLabel é descanso — sem treino."
        val title = (prescribed?.title ?: session.title).trim()
        val duration = prescribed?.prescribedDurationMin ?: session.durationMin
        val head = if (title.startsWith(dayLabel, ignoreCase = true)) "" else "$dayLabel tem "
        val planned = if (isPlannedOnly) " (planejado)" else ""
        val stageLine = if (stage.isStartToRun) " No Começo, o esforço é conversável." else ""
        // On an adjusted day the planned structure (e.g. 5 x 3 min) no longer
        // describes the session; use the prescription rationale instead.
        val rationale = if (prescribed != null && prescribed.differsFromPlan) {
            prescribed.rationale
        } else {
            session.rationale
        }
        val base = "$head$title${duration?.let { " · $it min" }.orEmpty()}$planned. $rationale."
        return if (task == SessionTask.HOW_TO) {
            "$base$stageLine " + if (stage.isStartToRun) {
                "Alterne caminhada e corrida devagar e feche caminhando."
            } else {
                "Comece soltinho e feche leve."
            }
        } else {
            base + stageLine
        }
    }

    private fun dayLabel(today: LocalDate, target: LocalDate): String = when (target) {
        today -> "Hoje"
        today.plusDays(1) -> "Amanhã"
        else -> "${weekdayName(target.dayOfWeek)} ${target.format(dayFormat)}"
    }

    private fun weekdayName(day: DayOfWeek): String = when (day) {
        DayOfWeek.MONDAY -> "Segunda"
        DayOfWeek.TUESDAY -> "Terça"
        DayOfWeek.WEDNESDAY -> "Quarta"
        DayOfWeek.THURSDAY -> "Quinta"
        DayOfWeek.FRIDAY -> "Sexta"
        DayOfWeek.SATURDAY -> "Sábado"
        DayOfWeek.SUNDAY -> "Domingo"
    }

    private data class EngineLines(
        val task: SessionTask,
        val dayLabel: String,
        val target: LocalDate,
        val session: PlannedSession?,
        val weeklyMinutes: Int,
        val prescribed: DailyPrescription?,
        val isPlannedOnly: Boolean,
        val shortSleep: Boolean,
        val hasCheckIn: Boolean,
        val stage: CoachStageContext,
    )

    private fun engineContext(
        task: SessionTask,
        dayLabel: String,
        target: LocalDate,
        session: PlannedSession?,
        weeklyMinutes: Int,
        prescribed: DailyPrescription? = null,
        isPlannedOnly: Boolean = true,
        shortSleep: Boolean = false,
        hasCheckIn: Boolean = false,
        stage: CoachStageContext = CoachStageContext.STANDARD,
    ): String = renderLines(
        EngineLines(
            task = task,
            dayLabel = dayLabel,
            target = target,
            session = session,
            weeklyMinutes = weeklyMinutes,
            prescribed = prescribed,
            isPlannedOnly = isPlannedOnly,
            shortSleep = shortSleep,
            hasCheckIn = hasCheckIn,
            stage = stage,
        ),
    )

    private fun renderLines(input: EngineLines): String {
        val taskLine = taskLine(input.task, input.stage)
        val stageLine = if (input.stage.isStartToRun) input.stage.promptLine() + " " else ""
        val weekLine = "Semana: ${input.weeklyMinutes} min planejados no total."
        val session = input.session ?: return "$stageLine$taskLine DIA: ${dayLine(input)}. " +
            "Sem sessão planejada nesse dia (descanso ou fora da disponibilidade). " +
            weekLine
        val kind = kindName(session.type, input.stage)
        val duration = session.durationMin?.let { "$it min" } ?: "sem duração fixa"
        return "$stageLine$taskLine DIA: ${dayLine(input)}. " +
            "SESSÃO: ${session.title} · $duration · $kind. ${authorityLine(input)}. " +
            "Motivo do plano: ${session.rationale}.${prescriptionReason(input)}" +
            "${signalsLine(input)}${effortLine(input)} " +
            weekLine
    }

    private fun prescriptionReason(input: EngineLines): String {
        if (input.isPlannedOnly) return ""
        val rationale = input.prescribed?.rationale?.takeIf { it.isNotBlank() } ?: return ""
        return " Motivo de hoje: $rationale."
    }

    private fun taskLine(task: SessionTask, stage: CoachStageContext): String = when (task) {
        SessionTask.WHAT ->
            "TAREFA: responder à pergunta do atleta sobre o dia usando o contexto, sem inventar número novo. " +
                "Diga o essencial uma vez só: o que é, quanto tempo, e só mencione mudança " +
                "quando houver (redução, descanso). Se ele perguntar por quê, explique o motivo do dia " +
                "em linguagem de corrida. Nunca diga 'o plano manteve' — diga o que o treino é."

        SessionTask.HOW_TO ->
            "TAREFA: responder à pergunta do atleta sobre como executar a sessão, em linguagem de corrida, " +
                (
                    if (stage.isStartToRun) {
                        "Nesta fase fale em caminhada-corrida, sem pace/FC, e use 'conversar' como âncora. " +
                            "Não diga longão, qualidade, calibração ou 80/20. "
                    } else {
                        ""
                    }
                    ) +
                "sem citar pace, FC ou números novos (a referência numérica fica no cartão do motor). " +
                "Fale com o atleta (você): frases curtas, " +
                "verbos de ação ('comece', 'segure', 'feche'). Pode usar 'soltinho', 'trotinho', " +
                "'sem pressa'. Proibido jargão: 'conversável', 'esforço contínuo', 'o plano manteve'. " +
                "Se o contexto disser sono curto, explique em uma frase o que muda " +
                "('dormiu pouco, então começa bem solto'); sem sono curto, não fale de sono. " +
                "Feche variando: Bora? / Fechado? / Topa? / Combinado?"
    }

    private fun dayLine(input: EngineLines): String =
        "${input.dayLabel} (${input.target.format(DateTimeFormatter.ISO_LOCAL_DATE)})"

    private fun kindName(type: WorkoutType, stage: CoachStageContext): String = when (type) {
        WorkoutType.REST -> "descanso"
        WorkoutType.EASY -> if (stage.isStartToRun) "caminhada-corrida" else "fácil"
        WorkoutType.LONG -> "longo"
        WorkoutType.QUALITY -> "forte"
    }

    private fun authorityLine(input: EngineLines): String {
        if (input.isPlannedOnly) return "Planejado (a confirmação do dia sai no check-in da manhã)"
        val prescribed = input.prescribed
        val adjustment = when (prescribed?.adjustment) {
            PrescriptionAdjustment.KEEP -> "Mantido como planejado"

            PrescriptionAdjustment.REDUCE -> "Reduzido para o dia"

            PrescriptionAdjustment.DOWNGRADE ->
                if (input.stage.isStartToRun) "Ajustado para caminhada" else "Ajustado para fácil"

            PrescriptionAdjustment.REST -> "Descanso prescrito"

            PrescriptionAdjustment.NO_PLAN ->
                if (prescribed?.prescribedType == WorkoutType.REST) {
                    "Descanso fora do plano"
                } else {
                    if (input.stage.isStartToRun) "Começo, sem plano" else "Fácil conservador"
                }

            null -> "Prescrito para hoje"
        }
        return prescribed?.let {
            val duration = it.prescribedDurationMin?.let { d -> "$d min" } ?: "sem duração fixa"
            "Prescrito: ${it.title} · $duration ($adjustment)"
        } ?: adjustment
    }

    private fun signalsLine(input: EngineLines): String {
        if (input.prescribed == null && !input.shortSleep && !input.hasCheckIn) return ""
        val sleep = if (input.shortSleep) " Sono curto." else ""
        val checkIn = if (input.hasCheckIn) " Check-in feito." else " Sem check-in ainda."
        return "$sleep$checkIn"
    }

    private fun effortLine(input: EngineLines): String {
        if (input.task != SessionTask.HOW_TO) return ""
        val session = input.session ?: return ""
        if (session.type == WorkoutType.REST) return " Como executar: descanso é treino — sem rodar para compensar."
        val structure = if (session.structure != null) "com blocos" else "contínuo"
        if (input.stage.isStartToRun) {
            return " Como executar: comece caminhando, alterne caminhada e corrida devagar e mantenha um " +
                "esforço que permita conversar ($structure); se não conseguir, caminhe mais e feche leve."
        }
        return " Como executar: comece soltinho, sem pressa nos primeiros minutos; " +
            "depois encaixe um ritmo leve, que dê para conversar ($structure); " +
            "se apertar, diminua e feche leve, sem trocar por outro treino."
    }
}
