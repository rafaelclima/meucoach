package com.meucoach.app.ui.today

import androidx.compose.runtime.Immutable
import com.meucoach.app.application.ActivitySuggestionUi
import com.meucoach.app.application.RaceConfirmationOfferUi
import com.meucoach.app.application.RecentActivityUi
import com.meucoach.core.domain.feedback.WorkoutFeedback
import com.meucoach.core.domain.load.LoadDataState
import com.meucoach.core.domain.load.LoadMetric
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

@Immutable
data class ReadinessSignalUi(val label: String, val value: String, val hint: String?, val tone: SignalTone)

@Immutable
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

@Immutable
data class DayLoadUi(val label: String, val loadKm: Double, val isToday: Boolean)

/** What was actually executed today; null while the session is still planned. */
@Immutable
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
@Immutable
data class RecoveryUi(
    val dayOfWindow: Int,
    val totalDays: Int,
    /** Last day of the window, inclusive. */
    val until: LocalDate,
)

@Immutable
data class TodayHeaderUi(
    val athleteName: String,
    val greeting: String,
    val dateLine: String,
    /** City chosen in the profile; shown next to the date, never with a fake temperature. */
    val cityLabel: String = "",
    val avatarPath: String? = null,
)

@Immutable
data class TodayReadinessUi(
    val score: Int,
    val level: ReadinessLevel,
    val confidence: DataConfidence,
    val signals: List<ReadinessSignalUi>,
    /** False when there is no check-in or recovery metric; the gauge says "Sem dados". */
    val hasData: Boolean = true,
    val explanation: TodayExplanationUi? = null,
    val hasCheckedIn: Boolean = false,
)

@Immutable
data class TodayWorkoutSectionUi(
    val workout: WorkoutUi,
    /** Single authority of the day; null only before a profile exists. */
    val prescription: com.meucoach.core.domain.prescription.DailyPrescription? = null,
    /** Briefing derived from the persisted prescription; null for done/closed days. */
    val briefing: com.meucoach.core.domain.briefing.SessionBriefing? = null,
    /** Single daily authority resolved before rendering (ADR 0030). */
    val decision: com.meucoach.core.domain.today.TodayDecision? = null,
    val explanation: TodayExplanationUi? = null,
    /** Summary of today's execution when the planned session is already done. */
    val todayExecution: TodayExecutionUi? = null,
    /** Imported runs compatible with today's planned session; never auto-linked. */
    val activitySuggestions: List<ActivitySuggestionUi> = emptyList(),
    /** Treadmill/UNKNOWN candidate offered for today's race; never auto-completed (ADR 0085). */
    val raceOffer: RaceConfirmationOfferUi? = null,
    /** Arithmetic reference of the declared race goal; never a training target (ADR 0032). */
    val raceProjection: com.meucoach.core.domain.race.RaceTargetProjection? = null,
    /** VDOT/Riegel prediction of today's race; never a prescription (ADR 0036). */
    val racePrediction: com.meucoach.core.domain.race.RacePredictionResult? = null,
    /** False when the linked run is in the trash or was purged; the link is suspended. */
    val raceActivityAvailable: Boolean = false,
    /**
     * A planned quality was downgraded and later restored before the session
     * was done (ADR 0044 §2.5, C4-31). The UI shows "Atualizado: com o
     * check-in, a qualidade foi liberada" only in this case.
     */
    val qualityRestored: Boolean = false,
    /**
     * Date with a pending low-impact walk offer (ADR 0092): set only while the
     * day prescription is a planned easy/long still open outside the Começo.
     */
    val lowImpactOfferDate: LocalDate? = null,
    /** The accepted low-impact walk is the active prescription of today (ADR 0092). */
    val lowImpactAccepted: Boolean = false,
    /** Day-level treadmill override is active for a hot forecast (ADR 0079 §2.3/B4). */
    val treadmillHeatOverride: Boolean = false,
    /** A hot forecast could slow the pace and the profile has treadmill access. */
    val treadmillHeatOverrideAvailable: Boolean = false,
    /** Blocks completion and explains why the day is a rest/illness day. */
    val illnessOrInjury: Boolean = false,
)

@Immutable
data class TodayPlanSectionUi(
    val plan: com.meucoach.core.domain.prescription.WeeklyPlan? = null,
    /**
     * Provisional plan for the next civil week, generated on Sunday. It is an
     * intent, not a confirmed prescription; null on every other day.
     */
    val nextWeekPlan: com.meucoach.core.domain.prescription.WeeklyPlan? = null,
    /**
     * Latest day decision for each date of the visible week. The plan card
     * shows the prescribed title/duration instead of the original plan when
     * the day was adjusted (R-PRESC-03). Empty for previews and legacy data.
     */
    val weekPrescriptions: Map<LocalDate, com.meucoach.core.domain.prescription.DailyPrescription> =
        emptyMap(),
    /**
     * Adherence grades of the visible week (ADR 0111), loaded in reading in
     * one batch; empty when absent or on failure — the plan then shows no chip.
     */
    val weekGrades: Map<LocalDate, WorkoutFeedback> = emptyMap(),
    /** Declared availability backing the "Dias desta semana" sheet (A4b). */
    val availabilityMinutes: Map<java.time.DayOfWeek, Int> = emptyMap(),
    /** Read-only race cycle projection (ADR 0072); null while loading or without a profile. */
    val cycleOverview: com.meucoach.core.domain.cycle.CycleOverview? = null,
    /** True when the projection failed unexpectedly; the plan card stays authoritative. */
    val cycleOverviewError: Boolean = false,
    /** Every event date in the visible week, including resolved history. */
    val eventDates: Set<LocalDate> = emptySet(),
    /** Post-race recovery window for today, when active (ADR 0037). */
    val recovery: RecoveryUi? = null,
)

@Immutable
data class TodayLoadSectionUi(
    /** Null until there is at least one activity with distance; the UI shows an empty state. */
    val weeklyLoadKm: Double? = null,
    val days: List<DayLoadUi> = emptyList(),
    /** Null when no load snapshot exists; the UI must not invent fitness, fatigue or form. */
    val ctl: Int? = null,
    val atl: Int? = null,
    val tsb: Int? = null,
    /** Null when there is not enough load history; the UI must not invent a ratio. */
    val acwr: Double? = null,
    /**
     * False while the 28-day window is not fully covered (ADR 0046). The day
     * pill shows "em calibração" instead of the unstable ratio. Defaults to
     * false: without a load snapshot there is no reliable ACWR to claim; the
     * demo factory sets it explicitly.
     */
    val acwrReliable: Boolean = false,
    /** Explains why load/ACWR are missing or outdated; null when no load snapshot exists. */
    val loadDataState: LoadDataState? = null,
    /** Load metric of today; `SRPE` means the day is estimated from perceived effort (ADR 0039). */
    val loadMetric: LoadMetric? = null,
    /** Null until at least one activity exists; the UI hides the card instead of inventing a run. */
    val recentActivity: RecentActivityUi? = null,
)

@Immutable
data class TodayUiState(
    val today: LocalDate,
    val header: TodayHeaderUi,
    val readiness: TodayReadinessUi,
    val workout: TodayWorkoutSectionUi,
    val plan: TodayPlanSectionUi,
    val load: TodayLoadSectionUi,
    /** Weather context from the opt-in (ADR 0079); null when the opt-in is off. */
    val weather: TodayWeatherUi? = null,
    /** Result of the last completion attempt, shown as passive copy in the card. */
    val completionMessage: String? = null,
    /** True while the sync has not settled and the week was not generated yet (ADR 0048 §2.1). */
    val isSyncingData: Boolean = false,
    /**
     * True when the sync gate settled as failed/timed out and the day was
     * produced with incomplete data; false on gate success (or while syncing).
     */
    val dataIncomplete: Boolean = false,
    /**
     * Non-technical day load failure (Room/transforms), shown with a retry
     * action; null on success. Never carries a technical cause or payload.
     */
    val errorMessage: String? = null,
    /**
     * Habitual training time from the profile ("18h"/"18h30", pt-BR); null
     * when the profile does not inform it — never invented.
     */
    val habitualTrainingTimeLabel: String? = null,
    /**
     * Adherence grade of today's completed session (ADR 0111), loaded in
     * reading by the ViewModel; null until loaded, when absent or on failure.
     */
    val workoutFeedback: WorkoutFeedback? = null,
    /**
     * One-shot celebration grade armed right after a completion recorded in
     * this session (ADR 0111); consumed by the sheet dismissal, never shown
     * again on reopen.
     */
    val workoutFeedbackCelebration: WorkoutFeedback? = null,
) {
    /** The race event resolved for today, when the daily decision is competition. */
    val raceEvent: com.meucoach.core.model.RaceEvent?
        get() = (workout.decision as? com.meucoach.core.domain.today.TodayDecision.Competition)?.event
}

/** Neutral workout shown while the real prescription has not arrived; never demo data. */
internal fun neutralWorkoutPlaceholder(): WorkoutUi = WorkoutUi(
    title = "Preparando o seu dia",
    zone = "—",
    duration = "—",
    distance = "—",
    pace = "—",
    heartRate = "—",
    rationale = "",
    rpe = null,
    canTrain = false,
)

/**
 * Initial/loading state for production: honest placeholders only.
 * No demo athlete, score or workout; readiness is absent until real inputs arrive.
 */
fun loadingTodayUiState(today: LocalDate, now: LocalTime = LocalTime.NOON): TodayUiState = TodayUiState(
    today = today,
    header = TodayHeaderUi(
        athleteName = "",
        greeting = greetingFor(now),
        dateLine = formatDateLine(today),
    ),
    readiness = TodayReadinessUi(
        score = 0,
        level = ReadinessLevel.AMBER,
        confidence = DataConfidence.LOW,
        signals = emptyList(),
        hasData = false,
    ),
    workout = TodayWorkoutSectionUi(workout = neutralWorkoutPlaceholder()),
    plan = TodayPlanSectionUi(),
    load = TodayLoadSectionUi(),
)

/** Somente preview/teste — nunca produção: dados fictícios ("Rafael", 72, "Rodagem leve"). */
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
        header = TodayHeaderUi(
            athleteName = "Rafael",
            greeting = greetingFor(now),
            dateLine = formatDateLine(today),
            cityLabel = "Natal",
        ),
        readiness = TodayReadinessUi(
            score = 72,
            level = ReadinessLevel.GREEN,
            confidence = DataConfidence.MEDIUM,
            signals =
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
            hasCheckedIn = true,
        ),
        workout = TodayWorkoutSectionUi(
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
        ),
        plan = TodayPlanSectionUi(),
        load = TodayLoadSectionUi(
            weeklyLoadKm = loads.sum(),
            days = days,
            ctl = 24,
            atl = 31,
            tsb = -7,
            acwrReliable = true,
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
        ),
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
