package com.meucoach.core.domain.prescription

import com.meucoach.core.domain.zones.PaceZoneCalculator
import com.meucoach.core.model.AthleteProfile
import com.meucoach.core.model.Pace
import com.meucoach.core.model.PaceZone
import java.util.Locale

/**
 * The treadmill instruction for a quality session (ADR 0085 §2.4, R-PLAN-08):
 * one regime per instruction, never both. Blocks with an objective pace
 * prescribe belt speed at a declared 1% incline (T zone for continuous, I
 * zone for intervals, the forecast pace for race-pace); the other blocks
 * prescribe RPE 8 with a 5–10% incline and no invented km/h. HILLS names the
 * incline instead of stacking an abstract hill stimulus on top of it.
 * Interval, fartlek and strides also carry the belt-ramp copy, because the
 * belt does not change speed instantly.
 */
object TreadmillQualityHint {
    fun hint(profile: AthleteProfile, qualityKind: QualityKind, racePacePlan: RacePacePlan?): String? {
        if (!profile.treadmillAccess) return null
        val speed = beltSpeed(profile, qualityKind, racePacePlan)
        val regime = when {
            speed != null -> "Na esteira, se preferir: $speed com inclinação de 1%."

            qualityKind == QualityKind.HILLS ->
                "Na esteira, se preferir: subidas na inclinação de 5% a 10% em esforço 8 de 10."

            else -> "Na esteira, se preferir: inclinação de 5% a 10% em esforço 8 de 10."
        }
        val ramp = if (qualityKind in RAMP_KINDS) {
            " Antecipe a troca de velocidade nos últimos segundos da recuperação."
        } else {
            ""
        }
        return regime + ramp
    }

    private fun beltSpeed(profile: AthleteProfile, qualityKind: QualityKind, racePacePlan: RacePacePlan?): String? =
        when (qualityKind) {
            QualityKind.CONTINUOUS -> zoneSpeed(profile.thresholdPace, PaceZone.T)

            QualityKind.INTERVALS -> zoneSpeed(profile.thresholdPace, PaceZone.I)

            QualityKind.RACE_PACE -> racePaceSpeed(racePacePlan)

            // Effort-led blocks (and 20 s strides) have no sustained belt speed to
            // prescribe; the RPE regime below is the honest instruction.
            QualityKind.FARTLEK, QualityKind.HILLS, QualityKind.STRIDES_ONLY -> null
        }

    private fun zoneSpeed(thresholdPace: Pace?, zone: PaceZone): String? {
        val pace = thresholdPace?.takeIf { it.secondsPerKm in 150..900 } ?: return null
        val range = PaceZoneCalculator.ranges(pace).first { it.zone == zone }
        val slowKmh = 3_600.0 / range.maxSecPerKm
        val fastKmh = 3_600.0 / range.minSecPerKm
        return String.format(PT_BR, "%.1f–%.1f km/h", slowKmh, fastKmh)
    }

    private fun racePaceSpeed(plan: RacePacePlan?): String? {
        val prediction = plan?.prediction ?: return null
        val pace = RacePaceResolver.pointPace(prediction)
        if (pace.secondsPerKm !in 150..900) return null
        return String.format(PT_BR, "%.1f km/h (ritmo da previsão)", 3_600.0 / pace.secondsPerKm)
    }

    private val RAMP_KINDS = setOf(
        QualityKind.INTERVALS,
        QualityKind.FARTLEK,
        QualityKind.STRIDES_ONLY,
    )

    private val PT_BR: Locale = Locale.forLanguageTag("pt-BR")
}
