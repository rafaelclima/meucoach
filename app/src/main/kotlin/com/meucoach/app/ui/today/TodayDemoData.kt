package com.meucoach.app.ui.today

import com.meucoach.core.domain.load.LoadDataState
import com.meucoach.core.domain.load.LoadMetric
import com.meucoach.core.model.ActivityModality
import com.meucoach.core.model.DataConfidence
import com.meucoach.core.model.ReadinessLevel
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

enum class SignalTone {
    POSITIVE,
    NEUTRAL,
    WARNING,
}

data class ReadinessSignalUi(val label: String, val value: String, val hint: String?, val tone: SignalTone)

data class WorkoutUi(
    val title: String,
    val zone: String,
    val duration: String,
    val distance: String,
    val pace: String,
    val heartRate: String,
    val rationale: String,
    /** Perceived effort fallback when pace/HR are not calibrated. */
    val rpe: Int? = null,
    /** False for a rest prescription; start/complete actions must stay disabled. */
    val canTrain: Boolean = true,
)

data class DayLoadUi(val label: String, val loadKm: Double, val isToday: Boolean)

data class RecentActivityUi(
    val id: String,
    val title: String,
    val subtitle: String,
    val distance: String,
    val duration: String,
    val pace: String,
    val zone: String,
)

/**
 * A treadmill or UNKNOWN-modality run that matches today's planned race and
 * may only complete it after an explicit acceptance (ADR 0085, R-RACE-01).
 */
data class RaceConfirmationOfferUi(val activityId: String, val modality: ActivityModality)

/** An imported run that may correspond to today's planned session. */
data class ActivitySuggestionUi(
    val id: String,
    val title: String,
    val subtitle: String,
    val distance: String,
    val duration: String,
)

/** What was actually executed today; null while the session is still planned. */
data class TodayExecutionUi(
    val duration: String?,
    val distance: String?,
    val pace: String?,
    val rpe: Int?,
    val activityId: String?,
    /** True when the completion has no linked run (manual evidence). */
    val withoutRunData: Boolean,
)

/** Post-race recovery shown in the day card (ADR 0037). */
data class RecoveryUi(
    val dayOfWindow: Int,
    val totalDays: Int,
    /** Last day of the window, inclusive. */
    val until: LocalDate,
)

data class TodayUiState(
    val today: LocalDate,
    val athleteName: String,
    val greeting: String,
    val dateLine: String,
    /** City chosen in the profile; shown next to the date, never with a fake temperature. */
    val cityLabel: String = "",
    /** Weather context from the opt-in (ADR 0079); null when the opt-in is off. */
    val weather: TodayWeatherUi? = null,
    val readinessScore: Int,
    val readinessLevel: ReadinessLevel,
    val readinessConfidence: DataConfidence,
    val readinessSignals: List<ReadinessSignalUi>,
    /** False when there is no check-in or recovery metric; the gauge says "Sem dados". */
    val readinessHasData: Boolean = true,
    val workout: WorkoutUi,
    /** Null until there is at least one activity with distance; the UI shows an empty state. */
    val weeklyLoadKm: Double? = null,
    val days: List<DayLoadUi> = emptyList(),
    /** Null when no load snapshot exists; the UI must not invent fitness, fatigue or form. */
    val ctl: Int? = null,
    val atl: Int? = null,
    val tsb: Int? = null,
    /** Null until at least one activity exists; the UI hides the card instead of inventing a run. */
    val recentActivity: RecentActivityUi? = null,
    val hasCheckedIn: Boolean = false,
    val plan: com.meucoach.core.domain.prescription.WeeklyPlan? = null,
    /**
     * Provisional plan for the next civil week, generated on Sunday. It is an
     * intent, not a confirmed prescription; null on every other day.
     */
    val nextWeekPlan: com.meucoach.core.domain.prescription.WeeklyPlan? = null,
    /** Read-only race cycle projection (ADR 0072); null while loading or without a profile. */
    val cycleOverview: com.meucoach.core.domain.cycle.CycleOverview? = null,
    /** True when the projection failed unexpectedly; the plan card stays authoritative. */
    val cycleOverviewError: Boolean = false,
    /** Single authority of the day; null only before a profile exists. */
    val prescription: com.meucoach.core.domain.prescription.DailyPrescription? = null,
    /** Declared availability backing the "Dias desta semana" sheet (A4b). */
    val availabilityMinutes: Map<java.time.DayOfWeek, Int> = emptyMap(),
    /**
     * Latest day decision for each date of the visible week. The plan card
     * shows the prescribed title/duration instead of the original plan when
     * the day was adjusted (R-PRESC-03). Empty for previews and legacy data.
     */
    val weekPrescriptions: Map<LocalDate, com.meucoach.core.domain.prescription.DailyPrescription> =
        emptyMap(),
    /** Briefing derived from the persisted prescription; null for done/closed days. */
    val briefing: com.meucoach.core.domain.briefing.SessionBriefing? = null,
    /** Single daily authority resolved before rendering (ADR 0030). */
    val decision: com.meucoach.core.domain.today.TodayDecision? = null,
    /** Arithmetic reference of the declared race goal; never a training target (ADR 0032). */
    val raceProjection: com.meucoach.core.domain.race.RaceTargetProjection? = null,
    /** VDOT/Riegel prediction of today's race; never a prescription (ADR 0036). */
    val racePrediction: com.meucoach.core.domain.race.RacePredictionResult? = null,
    /** False when the linked run is in the trash or was purged; the link is suspended. */
    val raceActivityAvailable: Boolean = false,
    /** Treadmill/UNKNOWN candidate offered for today's race; never auto-completed (ADR 0085). */
    val raceOffer: RaceConfirmationOfferUi? = null,
    /** Every event date in the visible week, including resolved history. */
    val eventDates: Set<LocalDate> = emptySet(),
    val explanation: TodayExplanationUi? = null,
    val readinessExplanation: TodayExplanationUi? = null,
    /** Null when there is not enough load history; the UI must not invent a ratio. */
    val acwr: Double? = null,
    /**
     * False while the 28-day window is not fully covered (ADR 0046). The day
     * pill shows "em calibração" instead of the unstable ratio; defaults to
     * true so previews without a snapshot keep the previous behavior.
     */
    val acwrReliable: Boolean = true,
    /** Explains why load/ACWR are missing or outdated; null when no load snapshot exists. */
    val loadDataState: LoadDataState? = null,
    /** Load metric of today; `SRPE` means the day is estimated from perceived effort (ADR 0039). */
    val loadMetric: LoadMetric? = null,
    val avatarPath: String? = null,
    /** Imported runs compatible with today's planned session; never auto-linked. */
    val activitySuggestions: List<ActivitySuggestionUi> = emptyList(),
    /** Summary of today's execution when the planned session is already done. */
    val todayExecution: TodayExecutionUi? = null,
    /** Result of the last completion attempt, shown as passive copy in the card. */
    val completionMessage: String? = null,
    /** Blocks completion and explains why the day is a rest/illness day. */
    val illnessOrInjury: Boolean = false,
    /** Post-race recovery window for today, when active (ADR 0037). */
    val recovery: RecoveryUi? = null,
    /** True while the sync has not settled and the week was not generated yet (ADR 0048 §2.1). */
    val isSyncingData: Boolean = false,
    /** Day-level treadmill override is active for a hot forecast (ADR 0079 §2.3/B4). */
    val treadmillHeatOverride: Boolean = false,
    /** A hot forecast could slow the pace and the profile has treadmill access. */
    val treadmillHeatOverrideAvailable: Boolean = false,
    /**
     * Date with a pending low-impact walk offer (ADR 0092): set only while the
     * day prescription is a planned easy/long still open outside the Começo.
     */
    val lowImpactOfferDate: LocalDate? = null,
    /** The accepted low-impact walk is the active prescription of today (ADR 0092). */
    val lowImpactAccepted: Boolean = false,
    /**
     * A planned quality was downgraded and later restored before the session
     * was done (ADR 0044 §2.5, C4-31). The UI shows "Atualizado: com o
     * check-in, a qualidade foi liberada" only in this case.
     */
    val qualityRestored: Boolean = false,
) {
    /** The race event resolved for today, when the daily decision is competition. */
    val raceEvent: com.meucoach.core.model.RaceEvent?
        get() = (decision as? com.meucoach.core.domain.today.TodayDecision.Competition)?.event
}

fun demoTodayUiState(today: LocalDate, now: LocalTime = LocalTime.NOON): TodayUiState {
    val labels = listOf("Seg", "Ter", "Qua", "Qui", "Sex", "Sáb", "Dom")
    val loads = listOf(0.0, 4.2, 0.0, 5.6, 0.0, 8.1, 0.0)
    val todayIndex = today.dayOfWeek.value - 1
    val days =
        labels.mapIndexed { index, label ->
            DayLoadUi(label = label, loadKm = loads[index], isToday = index == todayIndex)
        }

    return TodayUiState(
        today = today,
        athleteName = "Rafael",
        greeting = greetingFor(now),
        dateLine = formatDateLine(today),
        cityLabel = "Natal",
        readinessScore = 72,
        readinessLevel = ReadinessLevel.GREEN,
        readinessConfidence = DataConfidence.MEDIUM,
        readinessSignals =
        listOf(
            ReadinessSignalUi(
                label = "Sono",
                value = "6h10",
                hint = "abaixo do ideal",
                tone = SignalTone.WARNING,
            ),
            ReadinessSignalUi(
                label = "Variabilidade",
                value = "média",
                hint = "7 noites",
                tone = SignalTone.NEUTRAL,
            ),
            ReadinessSignalUi(
                label = "Carga",
                value = "1,1",
                hint = "aumento seguro",
                tone = SignalTone.POSITIVE,
            ),
        ),
        workout =
        WorkoutUi(
            title = "Rodagem leve",
            zone = "Z2 · leve",
            duration = "40",
            distance = "6,0",
            pace = "7:40–8:20",
            heartRate = "146–161",
            rationale = "Base aeróbica em ritmo fácil. O volume semanal sobe 6%, sem treino forte.",
        ),
        weeklyLoadKm = loads.sum(),
        days = days,
        ctl = 24,
        atl = 31,
        tsb = -7,
        recentActivity =
        RecentActivityUi(
            id = "demo-activity",
            title = "Corrida de rua",
            subtitle = "5k do parque · 24 out",
            distance = "5,11 km",
            duration = "30:59",
            pace = "6:04 /km",
            zone = "Z5 · máximo",
        ),
        hasCheckedIn = true,
    )
}

private fun greetingFor(time: LocalTime): String = when {
    time.hour < 12 -> "Bom dia"
    time.hour < 18 -> "Boa tarde"
    else -> "Boa noite"
}

private fun formatDateLine(date: LocalDate): String {
    val locale = Locale.forLanguageTag("pt-BR")
    val formatted = date
        .format(DateTimeFormatter.ofPattern("EEE, d 'de' MMMM", locale))
        .replace(".", "")
    return formatted.replaceFirstChar { character ->
        if (character.isLowerCase()) character.titlecase(locale) else character.toString()
    }
}
