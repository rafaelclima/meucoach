package com.meucoach.core.domain.prescription

import java.security.MessageDigest

/**
 * Deterministic fingerprint of every input that can change the decision.
 * Equal hashes mean the persisted version is still authoritative.
 */
internal object DailyPrescriptionHash {
    fun of(input: DailyPrescriptionInput): String {
        val planned = input.plannedSession
        val canonical = buildString {
            append("engine=").append(PrescriptionPolicy.ENGINE_VERSION).append('|')
            append("date=").append(input.date).append('|')
            append("plannedId=").append(input.plannedSessionId).append('|')
            append("profile=").append(input.profile.id).append(',')
            append(input.profile.experience).append(',')
            append(input.profile.thresholdPace?.secondsPerKm).append(',')
            append(input.profile.lactateThresholdHeartRate).append(',')
            append(input.profile.treadmillAccess).append(',')
            append(input.profile.weeklyAvailability.minutesByDay.toSortedMap()).append('|')
            // R-SAFE-04: marking a recent running problem must version the day so
            // the caution copy appears; null/false stay the same neutral input.
            append("recentRunningProblem=").append(input.profile.recentRunningProblem == true).append('|')
            append("readiness=").append(input.readiness.score).append(',')
            append(input.readiness.level).append(',')
            append(input.readiness.confidence).append(',')
            append(input.readiness.flags.map { it.name }.sorted()).append(',')
            // ADR 0044 §2.5/FR-406: a check-in can arrive without changing the
            // score (objective-only data may already be green), so the
            // subjective component itself must change the fingerprint.
            append(
                input.readiness.components.entries
                    .sortedBy { it.key.name }
                    .joinToString(",") { "${it.key.name}=${it.value}" },
            ).append(',')
            append(input.readiness.missing.map { it.name }.sorted()).append(',')
            append(input.readiness.qualityEligibleByReadiness).append('|')
            append("load=").append(input.load?.dataState).append(',')
            append(input.load?.objectiveDataState).append(',')
            append(input.load?.acwr).append(',')
            append(input.load?.acwrReliable).append(',')
            append(input.load?.acwrHigh).append(',')
            append(input.load?.monotony).append(',')
            append(input.load?.monotonyOk).append(',')
            append(input.load?.strain).append(',')
            append(input.load?.strainReliable).append(',')
            append(input.load?.strainSpike).append(',')
            append(input.load?.permitsQuality).append(',')
            append(input.load?.subjectiveDaysInWindow).append(',')
            append(input.load?.coverage?.daysInWindow).append(',')
            append(input.load?.coverage?.daysWithLoad).append(',')
            append(input.load?.coverage?.daysWithoutActivity).append(',')
            append(input.load?.coverage?.daysWithoutData).append(',')
            append(input.load?.coverage?.daysBeforeHistory).append(',')
            append(input.load?.coverage?.sourceFresh).append(',')
            append(input.load?.coverage?.lastActivityAt).append('|')
            // ADR 0079 §2.3: only the effective class changes the decision.
            // The source and raw forecast values are provenance, so a forecast
            // refresh or a self-report that keeps the same class keeps this hash.
            append("heat=").append(input.heatLevel).append('|')
            // ADR 0091 §2.4: the evaluated level and the canonical nullable
            // report both fingerprint the day (editing pain versions it).
            append("pain=").append(input.painTolerance).append(',')
            append(input.painLevel0to10).append(',')
            append(input.gaitAltered).append(',')
            append(input.painWorseNextDay).append('|')
            // ADR 0092 §2.2: accepting the low-impact walk versions the day.
            append("lowImpact=").append(input.lowImpactWalk).append('|')
            append("recovery=").append(
                input.recovery?.takeIf { it.isActive(input.date) }
                    ?.let { "${it.race.eventId},${it.dayOfWindow(input.date)}" } ?: "null",
            ).append('|')
            append("planConfidence=").append(input.planConfidence).append('|')
            append("status=").append(input.sessionStatus).append('|')
            append("phase=").append(input.phase).append('|')
            append("raceWeek=").append(input.raceWeek).append('|')
            // The taper/race context changes a no-plan day; it must change the hash.
            append("race=").append(
                input.race?.let { "${it.distance},${it.targetDate}" } ?: "null",
            ).append('|')
            append("coldStart=").append(input.coldStart?.isValid()).append(',')
            append(input.coldStart?.vdotSource).append(',')
            append(input.coldStart?.calibratedAt).append('|')
            if (planned != null) {
                append("planned=").append(planned.date).append(',')
                append(planned.type).append(',')
                append(planned.durationMin).append(',')
                append(planned.title).append(',')
                append(planned.targets).append(',')
                append(planned.ruleIds.sorted()).append(',')
                append(planned.evidenceIds.sorted()).append(',')
                append(planned.qualityKind).append(',')
                append(planned.structure)
            }
        }
        return MessageDigest.getInstance("SHA-256")
            .digest(canonical.toByteArray(Charsets.UTF_8))
            .joinToString("") { byte -> "%02x".format(byte.toInt() and 0xFF) }
    }
}
