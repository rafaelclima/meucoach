package com.meucoach.core.domain.prescription

import com.meucoach.core.model.DailyCheckIn
import java.time.LocalDate

/**
 * R-START-02 focal-pain signal (ADR 0091/T-40).
 *
 * This is an orthogonal safety signal, like heat: it never enters the
 * readiness score, its weights or its confidence. The Hooper `soreness` keeps
 * its single role in the subjective component, so `soreness = 5` on its own
 * stays `CLEAR` here (reconciliation M-7). `null` means "not answered": it is
 * never 0/false and never triggers anything.
 */
enum class PainTolerance {
    /** No trigger: the day follows the current rules unchanged. */
    CLEAR,

    /** Focal pain >= 3/10 in isolation: reduce/downgrade, never quality or growth. */
    REDUCED,

    /** Altered gait or next-day worsening: rest today. */
    REST,
}

/** Pure evaluator of the optional daily-check-in pain report (ADR 0091 §2.3). */
object PainToleranceEvaluator {
    const val FOCAL_PAIN_THRESHOLD = 3

    /** Number of days, counting the generation day, scanned for recent triggers. */
    const val RECENT_WINDOW_DAYS = 7

    fun evaluate(painLevel0to10: Int?, gaitAltered: Boolean?, painWorseNextDay: Boolean?): PainTolerance {
        require(painLevel0to10 == null || painLevel0to10 in 0..10) {
            "Focal pain must be between 0 and 10"
        }
        if (gaitAltered == true || painWorseNextDay == true) return PainTolerance.REST
        if (painLevel0to10 != null && painLevel0to10 >= FOCAL_PAIN_THRESHOLD) {
            return PainTolerance.REDUCED
        }
        return PainTolerance.CLEAR
    }

    fun evaluate(checkIn: DailyCheckIn?): PainTolerance = if (checkIn == null) {
        PainTolerance.CLEAR
    } else {
        evaluate(checkIn.painLevel0to10, checkIn.gaitAltered, checkIn.painWorseNextDay)
    }

    /** Human-readable reasons for the triggers that fired; empty when clear. */
    fun reasons(painLevel0to10: Int?, gaitAltered: Boolean?, painWorseNextDay: Boolean?): List<String> = buildList {
        if (painLevel0to10 != null && painLevel0to10 >= FOCAL_PAIN_THRESHOLD) {
            add("dor em um ponto $painLevel0to10/10")
        }
        if (gaitAltered == true) add("passada alterada")
        if (painWorseNextDay == true) add("a dor piorou no dia seguinte")
    }

    fun reasons(checkIn: DailyCheckIn?): List<String> = if (checkIn == null) {
        emptyList()
    } else {
        reasons(checkIn.painLevel0to10, checkIn.gaitAltered, checkIn.painWorseNextDay)
    }

    /**
     * True when any check-in in the last [RECENT_WINDOW_DAYS] days up to and
     * including [generationDate] triggered the signal. A missing history is
     * simply "no trigger", never a penalty.
     */
    fun recentlyTriggered(checkIns: List<DailyCheckIn>, generationDate: LocalDate): Boolean {
        val from = generationDate.minusDays((RECENT_WINDOW_DAYS - 1).toLong())
        return checkIns.any { it.date in from..generationDate && evaluate(it) != PainTolerance.CLEAR }
    }
}

/** The focal-pain level of this check-in, without touching the Hooper score. */
fun DailyCheckIn.painTolerance(): PainTolerance = PainToleranceEvaluator.evaluate(this)
