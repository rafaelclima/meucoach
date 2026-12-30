package com.meucoach.core.domain.replan

import com.meucoach.core.domain.load.LoadSnapshot
import com.meucoach.core.domain.prescription.MacroPlanResolver
import com.meucoach.core.domain.prescription.MesoCycle
import com.meucoach.core.domain.prescription.PlannedSession
import com.meucoach.core.domain.prescription.PostStartBridgePolicy
import com.meucoach.core.domain.prescription.PrescriptionTargets
import com.meucoach.core.domain.prescription.QualityKind
import com.meucoach.core.domain.prescription.RACE_EVE_SHAKEOUT_MAX_MIN
import com.meucoach.core.domain.prescription.RacePlan
import com.meucoach.core.domain.prescription.SessionRelocator
import com.meucoach.core.domain.prescription.SessionStatus
import com.meucoach.core.domain.prescription.VolumeReference
import com.meucoach.core.domain.prescription.VolumeReferenceBuilder
import com.meucoach.core.domain.prescription.WeeklyPlan
import com.meucoach.core.domain.prescription.WeeklyPlanGenerator
import com.meucoach.core.domain.prescription.WeeklyPlanInput
import com.meucoach.core.domain.prescription.WorkoutType
import com.meucoach.core.domain.prescription.isStartToRun
import com.meucoach.core.domain.prescription.longRunFloorMinutes
import com.meucoach.core.domain.readiness.ReadinessResult
import com.meucoach.core.model.AthleteProfile
import com.meucoach.core.model.Experience
import com.meucoach.core.model.SessionDayPreferences
import com.meucoach.core.model.SessionDayRules
import com.meucoach.core.model.WeeklyAvailability
import java.security.MessageDigest
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters
import kotlin.math.abs

/**
 * Pure, deterministic replanner for the current week (ADR 0028, R-01).
 *
 * The replanner never creates a training rule: it regenerates the strictly
 * future days with [WeeklyPlanGenerator], merges them with the sessions it must
 * preserve and validates the full week (quality/long-run limits and spacing,
 * availability, weekly aggregates). Sessions of today and of the past, and
 * future `DONE`/`CLOSED` sessions, are copied untouched.
 *
 * It also never compensates a missed session: the future may not gain volume or
 * quality beyond the current future intent. A revision that cannot satisfy the
 * merged-week guardrails is not suggested.
 */
class PlanReplanner(private val generator: WeeklyPlanGenerator = WeeklyPlanGenerator()) {
    fun evaluate(input: ReplanInput): ReplanResult {
        val availabilityHash = availabilityHash(input.profile.weeklyAvailability)
        // ADR 0087 §2.5: a Start week is never rewritten by a standard review.
        // The reverse transition (opting in) is explicit and may replace the
        // standard future with walk-run sessions.
        if (input.currentPlan.isStartToRun && input.startToRunWeek == null) {
            return noChange("Esta semana é do Começo e não é replanejada pelo fluxo padrão.", input, availabilityHash)
        }
        val fingerprint = input.planningFingerprint
        val intent = input.intent
        val temporaryAvailability = intent.temporaryAvailability
        val effectiveProfile = input.profile
            .withTemporaryAvailability(temporaryAvailability)
            .withDayPreferences(intent.dayPreferences)
        val profileChanged = input.currentEvaluatedFingerprintVersion != null &&
            input.currentEvaluatedFingerprint != null &&
            (
                input.currentEvaluatedFingerprintVersion != fingerprint.version ||
                    input.currentEvaluatedFingerprint != fingerprint.hash
                )
        val temporalChanged = input.currentTemporalContextHash != null &&
            input.currentTemporalContextHash != input.temporalContextHash
        val t4Triggered = profileChanged || temporalChanged
        // ADR 0031 amendment: a legacy null checkpoint is a baseline capture,
        // never an inferred historical change.
        val raceChanged = input.currentEvaluatedRaceContextHash != null &&
            input.currentEvaluatedRaceContextHash != input.raceContextHash

        if (input.currentPlan.weekStart != currentWeekStart(input.today)) {
            return noChange("Só é possível replanejar a semana vigente.", input, availabilityHash)
        }
        intentFailure(input, effectiveProfile.weeklyAvailability.minutesByDay)?.let { reason ->
            return noChange(reason, input, availabilityHash)
        }

        val missed = eligibleMissedSessions(input)
        // A specific eligible pick forces T1 even below the product threshold;
        // intentFailure already guaranteed the date belongs to `missed`.
        val missedTriggered = missed.size >= input.missedSessionThreshold ||
            intent.requestedMissedDate != null
        val availabilityTriggered = input.currentAvailabilityHash != null &&
            input.currentAvailabilityHash != availabilityHash
        // Any non-empty intent is an explicit request; it must never fall back to
        // the automatic/deviation path and be silently suppressed.
        val userRequested = input.trigger == ReplanTrigger.USER_REQUEST || !intent.isEmpty
        // ADR 0083/0086: a manual session move (R-PLAN-13) freezes automatic
        // upgrades on opening. The automatic evaluation must respect the same
        // freeze instead of resurfacing an upgrade card the user did not ask
        // for; an explicit replan request can still offer the upgrade.
        val upgradeFrozenByManualMove = SessionRelocator.MOVE_RULE_ID in input.currentPlan.ruleIds &&
            !userRequested
        // T5 (ADR 0037): the persisted week still has a strong/long or over-cap
        // session inside an active post-race recovery window.
        val recoveryViolations = recoveryViolations(input)
        val recoveryTriggered = recoveryViolations.isNotEmpty()
        // ADR 0048 §2.2: a week generated by an older engine is re-evaluated
        // for the upgrade path. The version check dominates DATA_READY: a
        // stale week is regenerated with the current engine and data anyway.
        val engineUpgradeTriggered = !upgradeFrozenByManualMove &&
            input.currentPlan.engineVersion != WeeklyPlanGenerator.ENGINE_VERSION
        val dataReadyTriggered = !upgradeFrozenByManualMove &&
            !engineUpgradeTriggered &&
            DATA_INCOMPLETE_RULE_ID in input.currentPlan.ruleIds &&
            input.dataNowComplete
        val deviationTriggered = listOf(
            missedTriggered,
            availabilityTriggered,
            t4Triggered,
            raceChanged,
            recoveryTriggered,
        ).any { it }
        val upgradeTriggered = engineUpgradeTriggered || dataReadyTriggered
        if (!userRequested && !deviationTriggered && !upgradeTriggered) {
            // A missing baseline is captured for the future, never inferred as a change.
            val reason = if (input.currentAvailabilityHash == null) {
                "Disponibilidade atual registrada como referência; ainda não há histórico para comparar."
            } else {
                "Nenhum desvio elegível nesta semana."
            }
            return noChange(reason, input, availabilityHash)
        }

        if (input.profile.weeklyAvailability.minutesByDay.isEmpty()) {
            return noChange(
                "Sem disponibilidade configurada; não é possível replanejar.",
                input,
                availabilityHash,
            )
        }
        if (input.currentPlan.sessions.none { it.date.isAfter(input.today) }) {
            return noChange(
                "Não há dias futuros nesta semana para replanejar.",
                input,
                availabilityHash,
            )
        }

        if (intent.sessionMove != null) {
            return evaluateMove(input, availabilityHash)
        }

        val generated = generator.generate(
            WeeklyPlanInput(
                profile = effectiveProfile,
                readiness = input.readiness,
                load = input.load,
                weekStart = input.currentPlan.weekStart,
                today = input.today,
                previousWeek = input.previousWeek,
                recentWeeks = input.recentWeeks,
                volumeReferences = input.volumeReferences,
                weekNumberInBlock = input.weekNumberInBlock,
                race = input.race,
                raceTargetTimeSec = input.raceTargetTimeSec,
                eventDates = input.eventDates,
                recovery = input.recovery,
                // A completed long run suppresses a second one: without this
                // the regenerated future always contains a new longão and the
                // merge validator rejects the whole revision (ADR 0028 addendum).
                longAlreadyDone = input.currentPlan.sessions.any {
                    it.type == WorkoutType.LONG && it.status == SessionStatus.DONE
                },
                startToRunWeek = input.startToRunWeek,
                graduatedOn = input.graduatedOn,
                recentPainToleranceTriggered = input.recentPainToleranceTriggered,
            ),
        )
        val raceDates = input.eventDates + listOfNotNull(input.race?.targetDate)
        val preserved = input.currentPlan.sessions.filter {
            !it.date.isAfter(input.today) || it.status != SessionStatus.PLANNED
        }
        // ADR 0083: keep manually moved sessions through later replans (e.g.
        // calibration/profile) while refreshing their targets.
        val carryover = MovedSessionPreserver.preserve(
            input = input,
            effectiveProfile = effectiveProfile,
            raceDates = raceDates,
            availabilityTriggered = availabilityTriggered,
        )
        val refreshedMoved = carryover.sessions
        val preservedDates = preserved.map { it.date }.toSet() + refreshedMoved.map { it.date }.toSet()
        val generatedFuture = generated.sessions.filter {
            it.date.isAfter(input.today) &&
                it.date !in preservedDates &&
                it.date !in carryover.vacatedDates &&
                it.date !in raceDates
        }
        val candidateFuture = (refreshedMoved + generatedFuture).sortedBy { it.date }
        val candidateSessions = (preserved + candidateFuture).sortedBy { it.date }
        val currentFuture = input.currentPlan.sessions.filter { it.date.isAfter(input.today) }
        val candidateRuleIds = if (refreshedMoved.isNotEmpty()) {
            (generated.ruleIds + SessionRelocator.MOVE_RULE_ID).distinct()
        } else {
            generated.ruleIds
        }

        validationFailure(candidateSessions, candidateFuture, input)?.let { reason ->
            return noChange(reason, input, availabilityHash)
        }
        ceilingFailure(
            currentFuture = currentFuture,
            candidateFuture = candidateFuture,
            experience = input.profile.experience,
            allowStructuralLongChange = t4Triggered && !missedTriggered,
            // ADR 0044 §2.6: the single structural slot only opens on the
            // upgrade triggers, never on a manual or deviation revision.
            allowQualitySlot = input.allowStructuralQualitySlot &&
                (engineUpgradeTriggered || dataReadyTriggered),
            preferenceRequested = intent.dayPreferences?.isEmpty == false,
        )?.let { reason ->
            return noChange(reason, input, availabilityHash)
        }
        if (sameProjection(currentFuture, candidateFuture)) {
            return noChange(
                "O resto da semana já está como deveria; nada a sugerir.",
                input,
                availabilityHash,
            )
        }

        val causes = buildList {
            if (engineUpgradeTriggered) add(ReplanCause.ENGINE_UPGRADE)
            if (dataReadyTriggered) add(ReplanCause.DATA_READY)
            // A specific intent is more useful than the generic "pedido seu" cause:
            // the UI explains the exact day/time the user indicated.
            if (userRequested && intent.isEmpty) add(ReplanCause.USER_REQUEST)
            if (temporaryAvailability.isNotEmpty()) add(ReplanCause.TEMPORARY_AVAILABILITY)
            if (intent.dayPreferences != null) add(ReplanCause.DAY_PREFERENCE_CHANGED)
            if (profileChanged) add(ReplanCause.PROFILE_CHANGED)
            if (temporalChanged) add(ReplanCause.TIMEZONE_CONTEXT_CHANGED)
            if (recoveryTriggered) add(ReplanCause.RACE_COMPLETED)
            // Completion also changes the active race projection; recovery
            // already names that transition, so it is not double-counted.
            if (raceChanged && !recoveryTriggered) add(ReplanCause.RACE_CHANGED)
            if (missedTriggered) add(ReplanCause.MISSED_SESSIONS)
            if (availabilityTriggered) add(ReplanCause.AVAILABILITY_CHANGED)
        }.distinct()
        val trigger = activeTrigger(causes)
        val rationale = rationale(trigger, causes, missed.size, intent)
        val suggestionRules = if (profileChanged || temporalChanged) {
            (candidateRuleIds + "R-PLAN-09").distinct()
        } else {
            candidateRuleIds
        }
        val candidate = WeeklyPlan(
            weekStart = input.currentPlan.weekStart,
            sessions = candidateSessions,
            weeklyMinutes = candidateSessions.sumOf { it.durationMin ?: 0 },
            longRunMinutes = candidateSessions.firstOrNull { it.type == WorkoutType.LONG }?.durationMin,
            qualityCount = candidateSessions.count { it.type == WorkoutType.QUALITY },
            rationale = rationale,
            confidence = generated.confidence,
            ruleIds = candidateRuleIds,
            evidenceIds = generated.evidenceIds,
            createdOn = input.currentPlan.createdOn,
        )
        return ReplanResult.Suggest(
            suggestion = ReplanSuggestion(
                weekStart = candidate.weekStart,
                trigger = trigger,
                causes = causes,
                missedTrainableCount = missed.size,
                expectedVersion = input.currentVersion,
                expectedInputsHash = inputsHash(input),
                expectedAvailabilityHash = input.currentAvailabilityHash,
                availabilityHash = availabilityHash,
                expectedFingerprintVersion = fingerprint.version,
                expectedFingerprint = fingerprint.hash,
                profileSnapshot = fingerprint.snapshot,
                expectedTemporalContextHash = input.temporalContextHash,
                rationale = rationale,
                ruleIds = suggestionRules,
                evidenceIds = generated.evidenceIds,
                confidence = generated.confidence,
                recoveryEventId = input.recovery?.race?.eventId,
                intent = intent,
                raceContextHash = input.raceContextHash,
            ),
            candidate = candidate,
        )
    }

    /**
     * Explicit move of one future session to today or another day of the same
     * week (R-PLAN-13, ADR 0086). The content travels with the exact same
     * duration; the origin becomes rest and the destination opt-in outside the
     * routine is allowed with confirmed minutes. Today can only receive the
     * session when it has no trainable planned session (a rest row is
     * replaced); the merged week still passes spacing, volume and
     * race/recovery validation, and the readiness gate rejects red/illness.
     */
    private fun evaluateMove(input: ReplanInput, availabilityHash: String): ReplanResult {
        val move = requireNotNull(input.intent.sessionMove) { "Move intent must be present" }
        val relocated = when (val result = SessionRelocator.relocate(input.currentPlan, move.fromDate, move.toDate)) {
            is SessionRelocator.RelocateResult.Rejected -> return noChange(result.reason, input, availabilityHash)
            is SessionRelocator.RelocateResult.Applied -> result.sessions
        }
        val raceDates = input.eventDates + listOfNotNull(input.race?.targetDate)
        val preserved = input.currentPlan.sessions.filter {
            !it.date.isAfter(input.today) || it.status != SessionStatus.PLANNED
        }.filterNot {
            // The destination today replaces a planned rest row; it must not
            // survive alongside the moved session.
            move.toDate == input.today &&
                it.date == input.today &&
                it.status == SessionStatus.PLANNED
        }
        val preservedDates = preserved.map { it.date }.toSet()
        val candidateFuture = relocated.filter {
            it.date.isAfter(input.today) &&
                it.date !in preservedDates &&
                it.date !in raceDates
        }
        // A move to today is the one case where the relocated content lives
        // outside the future window and must enter the candidate explicitly.
        val relocatedToday = if (move.toDate == input.today) {
            relocated.filter { it.date == input.today && it.date !in preservedDates }
        } else {
            emptyList()
        }
        val candidateSessions = (preserved + candidateFuture + relocatedToday).sortedBy { it.date }
        val currentFuture = input.currentPlan.sessions.filter { it.date.isAfter(input.today) }

        mergedMoveFailure(candidateSessions, candidateFuture, currentFuture, input)?.let { reason ->
            return noChange(reason, input, availabilityHash)
        }

        val causes = listOf(ReplanCause.DAY_MOVED)
        val trigger = activeTrigger(causes)
        val rationale = ReplanRationaleFormat.movedSession(move.fromDate, move.toDate)
        val candidate = WeeklyPlan(
            weekStart = input.currentPlan.weekStart,
            sessions = candidateSessions,
            weeklyMinutes = candidateSessions.sumOf { it.durationMin ?: 0 },
            longRunMinutes = candidateSessions.firstOrNull { it.type == WorkoutType.LONG }?.durationMin,
            qualityCount = candidateSessions.count { it.type == WorkoutType.QUALITY },
            rationale = rationale,
            confidence = input.currentPlan.confidence,
            ruleIds = (input.currentPlan.ruleIds + SessionRelocator.MOVE_RULE_ID).distinct(),
            evidenceIds = input.currentPlan.evidenceIds,
            createdOn = input.currentPlan.createdOn,
        )
        return ReplanResult.Suggest(
            suggestion = ReplanSuggestion(
                weekStart = candidate.weekStart,
                trigger = trigger,
                causes = causes,
                missedTrainableCount = 0,
                expectedVersion = input.currentVersion,
                expectedInputsHash = inputsHash(input),
                expectedAvailabilityHash = input.currentAvailabilityHash,
                availabilityHash = availabilityHash,
                expectedFingerprintVersion = input.planningFingerprint.version,
                expectedFingerprint = input.planningFingerprint.hash,
                profileSnapshot = input.planningFingerprint.snapshot,
                expectedTemporalContextHash = input.temporalContextHash,
                rationale = rationale,
                ruleIds = (input.currentPlan.ruleIds + SessionRelocator.MOVE_RULE_ID).distinct(),
                evidenceIds = input.currentPlan.evidenceIds,
                confidence = candidate.confidence,
                recoveryEventId = input.recovery?.race?.eventId,
                intent = input.intent,
                raceContextHash = input.raceContextHash,
            ),
            candidate = candidate,
        )
    }

    private fun mergedMoveFailure(
        candidateSessions: List<PlannedSession>,
        candidateFuture: List<PlannedSession>,
        currentFuture: List<PlannedSession>,
        input: ReplanInput,
    ): String? {
        validationFailure(candidateSessions, candidateFuture, input)?.let { return it }
        ceilingFailure(
            currentFuture = currentFuture,
            candidateFuture = candidateFuture,
            experience = input.profile.experience,
            allowStructuralLongChange = false,
        )?.let { return it }
        if (sameProjection(currentFuture, candidateFuture)) {
            return "O resto da semana já está como deveria; nada a sugerir."
        }
        return null
    }

    private fun noChange(reason: String, input: ReplanInput, availabilityHash: String): ReplanResult.NoChange =
        ReplanResult.NoChange(
            reason = reason,
            availabilityHash = availabilityHash,
            checkpoint = PlanEvaluationCheckpoint(
                fingerprintVersion = input.planningFingerprint.version,
                fingerprint = input.planningFingerprint.hash,
                profileSnapshot = input.planningFingerprint.snapshot,
                temporalContextHash = input.temporalContextHash,
                availabilityHash = availabilityHash,
                raceContextHash = input.raceContextHash,
            ),
        )

    /**
     * Future `PLANNED` sessions that violate an active recovery window (ADR 0037).
     * A week already compatible with the window produces no suggestion.
     */
    private fun recoveryViolations(input: ReplanInput): List<PlannedSession> {
        val recovery = input.recovery ?: return emptyList()
        return input.currentPlan.sessions.filter { session ->
            session.status == SessionStatus.PLANNED &&
                session.date.isAfter(input.today) &&
                recovery.blocks(session.type, session.date, session.durationMin)
        }
    }

    /**
     * T1 counts `PLANNED` sessions of the week that are already in the past and
     * were trainable, without changing their status (A5). Days before the plan
     * was created and days known as rest/illness never count.
     *
     * Public because the Coach picker offers exactly this list; the eligibility
     * rule stays here and is never duplicated by the UI.
     */
    fun eligibleMissedSessions(input: ReplanInput): List<PlannedSession> =
        input.currentPlan.sessions.filter { session ->
            session.status == SessionStatus.PLANNED &&
                session.type != WorkoutType.REST &&
                session.date.isBefore(input.today) &&
                !session.date.isBefore(input.currentPlan.createdOn) &&
                session.date !in input.nonTrainablePastDates &&
                session.date !in input.eventDates &&
                session.date != input.race?.targetDate
        }

    /**
     * A temporary availability may only reduce future days that already exist in
     * the persisted availability (`0` removes the day); a missed-session pick must
     * be one of the eligible ones. A day preference must exist in the effective
     * availability and clear the executable minimum for its role. Anything else is
     * a `NoChange` with a clear reason — never a silent fallback to the persisted
     * baseline.
     */
    private fun intentFailure(input: ReplanInput, effectiveAvailability: Map<DayOfWeek, Int>): String? {
        temporaryAvailabilityFailure(input)?.let { return it }
        dayPreferenceFailure(input.intent.dayPreferences, effectiveAvailability)?.let { return it }
        sessionMoveFailure(input, effectiveAvailability)?.let { return it }
        val requestedMissed = input.intent.requestedMissedDate
        return when {
            requestedMissed == null -> null
            eligibleMissedSessions(input).any { it.date == requestedMissed } -> null
            else -> "Esse treino não está como perdido nesta semana. Escolha um treino que ficou para trás."
        }
    }

    private fun temporaryAvailabilityFailure(input: ReplanInput): String? {
        val weekEnd = input.currentPlan.weekStart.plusDays(6)
        val availability = input.profile.weeklyAvailability.minutesByDay
        input.intent.temporaryAvailability.forEach { temp ->
            val failure = when {
                !temp.date.isAfter(input.today) || temp.date.isAfter(weekEnd) ->
                    "A disponibilidade temporária precisa ser em um dia futuro desta semana."

                temp.date.dayOfWeek !in availability ->
                    "Esse dia não faz parte da sua disponibilidade."

                temp.minutes >= availability.getValue(temp.date.dayOfWeek) ->
                    "A disponibilidade temporária só pode diminuir o tempo do dia."

                else -> null
            }
            if (failure != null) return failure
        }
        return null
    }

    private fun dayPreferenceFailure(preferences: SessionDayPreferences?, availability: Map<DayOfWeek, Int>): String? {
        if (preferences == null) return null
        val longRunMinutes = preferences.longRunDay?.let { availability[it] }
        val qualityBelowMinimum = preferences.qualityDays.firstOrNull { day ->
            availability[day]?.let { it < SessionDayRules.MIN_QUALITY_MINUTES } == true
        }
        return when {
            preferences.longRunDay != null && longRunMinutes == null ->
                "O dia escolhido para a sessão longa não faz parte da sua disponibilidade nesta semana."

            longRunMinutes != null && longRunMinutes < SessionDayRules.MIN_LONG_MINUTES ->
                "O dia escolhido para a sessão longa precisa de pelo menos " +
                    "${SessionDayRules.MIN_LONG_MINUTES} min; ele tem $longRunMinutes."

            preferences.qualityDays.any { it !in availability } ->
                "O dia escolhido para o treino forte não faz parte da sua disponibilidade nesta semana."

            qualityBelowMinimum != null ->
                "O dia escolhido para o treino forte precisa de pelo menos " +
                    "${SessionDayRules.MIN_QUALITY_MINUTES} min; ele tem " +
                    "${availability.getValue(qualityBelowMinimum)}."

            else -> null
        }
    }

    /**
     * A session move keeps the exact duration: the destination must hold the
     * same minutes. Inside the routine the persisted availability must fit;
     * outside the routine the user confirms the same minutes for this week
     * only (`targetMinutes`). Combining a move with another intent is rejected
     * so one explicit request stays auditable.
     */
    private fun sessionMoveFailure(input: ReplanInput, availability: Map<DayOfWeek, Int>): String? =
        SessionMoveValidator.failure(input, availability)

    /** Validates the whole merged week: only executed sessions and the new future constrain it. */
    private fun validationFailure(
        sessions: List<PlannedSession>,
        future: List<PlannedSession>,
        input: ReplanInput,
    ): String? {
        val raceDates = input.eventDates + listOfNotNull(input.race?.targetDate)
        val race = input.race
        val raceEve = race?.targetDate?.minusDays(1)
        future.forEach { session ->
            if (session.date in raceDates) {
                return "Dia de prova não recebe sessão de treino."
            }
            raceWeekFailure(session, race, raceEve)?.let { return it }
            if (input.recovery != null &&
                input.recovery.blocks(session.type, session.date, session.durationMin)
            ) {
                return "Recuperação após a prova: sem treino forte, longão ou sessão acima do teto."
            }
        }
        val effective = sessions.filter {
            it.status == SessionStatus.DONE ||
                (it.status == SessionStatus.PLANNED && !it.date.isBefore(input.today))
        }
        val qualities = effective.filter { it.type == WorkoutType.QUALITY }
        if (qualities.size > MAX_QUALITIES) {
            return "O plano permite no máximo $MAX_QUALITIES treinos fortes por semana."
        }
        val longDays = effective.filter { it.type == WorkoutType.LONG }.map { it.date.dayOfWeek }
        if (longDays.size > 1) {
            return "O plano permite um único longão por semana."
        }
        qualities.forEach { quality ->
            if (longDays.any { it == quality.date.dayOfWeek || adjacent(it, quality.date.dayOfWeek) }) {
                return "Treino forte não pode ficar no dia do longão nem ao lado dele."
            }
        }
        qualities.forEachIndexed { index, quality ->
            qualities.drop(index + 1).forEach { other ->
                if (adjacent(quality.date.dayOfWeek, other.date.dayOfWeek)) {
                    return "Não deixe dois treinos fortes em dias consecutivos."
                }
            }
        }
        // A temporary availability must still be a day the athlete has; deriving
        // it here keeps the validation signature (and detekt baseline) stable.
        // A session move may target a day outside the routine with confirmed
        // minutes for this week only (R-PLAN-13); that date is explicitly allowed,
        // including when a later replan preserves the moved session.
        val allowedOutside = buildSet {
            input.intent.sessionMove?.toDate?.let(::add)
            future.filter { SessionRelocator.MOVE_RULE_ID in it.ruleIds }.forEach { add(it.date) }
        }
        return availabilityFailure(future, input, allowedOutside)
    }

    private fun availabilityFailure(
        future: List<PlannedSession>,
        input: ReplanInput,
        allowedOutside: Set<LocalDate>,
    ): String? {
        val availableDays = input.profile
            .withTemporaryAvailability(input.intent.temporaryAvailability)
            .weeklyAvailability.minutesByDay.keys
        future.forEach { session ->
            if (session.date.dayOfWeek !in availableDays && session.date !in allowedOutside) {
                return "Dia sem disponibilidade no futuro; revise sua semana."
            }
        }
        return null
    }

    /**
     * A revision never compensates missed work: future volume and the number of
     * future quality sessions may not exceed the current future intent.
     *
     * The one exception is the long-run floor (ADR 0045): a legacy future long
     * below 45/60 min may be raised to the floor because the plan is migrating
     * to the current engine, not compensating a missed session. The correction
     * is bounded by the floor and may never raise any other future session.
     *
     * A T4 profile/temporal revision may also reflect a new availability that
     * moves or creates the long run; that is a structural change the user can
     * accept, still bounded by "no other future session grows". Missed sessions
     * never unlock the structural exception.
     *
     * The single structural quality slot (ADR 0044 §2.6) opens only when
     * [allowQualitySlot] is true: the opening upgrade path (`ENGINE_UPGRADE`
     * or `DATA_READY`) may add one quality when the current future has none.
     */
    private fun ceilingFailure(
        currentFuture: List<PlannedSession>,
        candidateFuture: List<PlannedSession>,
        experience: Experience,
        allowStructuralLongChange: Boolean,
        allowQualitySlot: Boolean = false,
        preferenceRequested: Boolean = false,
    ): String? {
        val current = currentFuture.filter { it.status == SessionStatus.PLANNED }
        val candidate = candidateFuture.filter { it.status == SessionStatus.PLANNED }
        val currentVolume = current.sumOf { it.durationMin ?: 0 }
        val candidateVolume = candidate.sumOf { it.durationMin ?: 0 }
        val currentLong = current.filter { it.type == WorkoutType.LONG }.sumOf { it.durationMin ?: 0 }
        val candidateLong = candidate.filter { it.type == WorkoutType.LONG }.sumOf { it.durationMin ?: 0 }
        val currentOther = currentVolume - currentLong
        val candidateOther = candidateVolume - candidateLong
        val longFloor = longRunFloorMinutes(experience)
        val floorCorrection = currentLong in 1 until longFloor &&
            candidateLong in (currentLong + 1)..longFloor &&
            candidateOther <= currentOther
        val structuralLongChange = allowStructuralLongChange &&
            candidateLong > currentLong &&
            candidateOther <= currentOther
        if (candidateVolume > currentVolume && !floorCorrection && !structuralLongChange) {
            return if (preferenceRequested) {
                "O dia preferido tem mais tempo, mas o app não aumenta o volume no meio da semana. " +
                    "A preferência vale para a próxima."
            } else {
                "A revisão não pode aumentar o volume futuro da semana; ela não repõe treinos perdidos."
            }
        }
        val currentQuality = current.count { it.type == WorkoutType.QUALITY }
        val candidateQuality = candidate.count { it.type == WorkoutType.QUALITY }
        val singleSlot = allowQualitySlot && currentQuality == 0 && candidateQuality == 1
        if (candidateQuality > currentQuality && !singleSlot) {
            return "A revisão não pode adicionar treino forte além do que já estava planejado."
        }
        return null
    }

    /**
     * NoChange compares the full semantic future — date, type, title, duration,
     * targets, rules and evidence — not only the session count.
     */
    private fun sameProjection(currentFuture: List<PlannedSession>, candidateFuture: List<PlannedSession>): Boolean {
        val current = currentFuture.map { it.projection() }.sortedWith(PROJECTION_ORDER)
        val candidate = candidateFuture.map { it.projection() }.sortedWith(PROJECTION_ORDER)
        return current == candidate
    }

    private fun activeTrigger(causes: List<ReplanCause>): ReplanTrigger = when {
        ReplanCause.ENGINE_UPGRADE in causes -> ReplanTrigger.ENGINE_UPGRADE

        ReplanCause.DATA_READY in causes -> ReplanTrigger.DATA_READY

        ReplanCause.USER_REQUEST in causes -> ReplanTrigger.USER_REQUEST

        // A temporary availability is an explicit request; it has no trigger of
        // its own because the persisted availability did not change.
        ReplanCause.TEMPORARY_AVAILABILITY in causes -> ReplanTrigger.USER_REQUEST

        // Choosing days for this week is also a direct request; the persisted
        // preference may have changed or not.
        ReplanCause.DAY_PREFERENCE_CHANGED in causes -> ReplanTrigger.USER_REQUEST

        // Moving one session to another day is also a direct request.
        ReplanCause.DAY_MOVED in causes -> ReplanTrigger.USER_REQUEST

        ReplanCause.PROFILE_CHANGED in causes ||
            ReplanCause.TIMEZONE_CONTEXT_CHANGED in causes -> ReplanTrigger.PROFILE_CHANGED

        ReplanCause.RACE_COMPLETED in causes -> ReplanTrigger.RACE_COMPLETED

        ReplanCause.RACE_CHANGED in causes -> ReplanTrigger.RACE_CHANGED

        ReplanCause.MISSED_SESSIONS in causes -> ReplanTrigger.MISSED_SESSIONS

        else -> ReplanTrigger.AVAILABILITY_CHANGED
    }

    private fun rationale(
        trigger: ReplanTrigger,
        causes: List<ReplanCause>,
        missedCount: Int,
        intent: ReplanIntent,
    ): String = singleCauseRationale(causes, intent) ?: triggerRationale(trigger, causes, missedCount)

    private fun singleCauseRationale(causes: List<ReplanCause>, intent: ReplanIntent): String? {
        if (causes.size != 1) {
            return if (causes.size > 1) {
                val labels = causes.joinToString(" e ") { it.label() }
                "Mais de um motivo motivou a revisão: $labels. " +
                    "O restante da semana foi reorganizado sem repor carga."
            } else {
                null
            }
        }
        val temporary = intent.temporaryAvailability.sortedBy { it.date }
        return when {
            temporary.isNotEmpty() -> temporaryRationale(temporary)

            intent.dayPreferences != null -> dayPreferencesRationale(intent.dayPreferences)

            intent.sessionMove != null -> dayMoveRationale(intent.sessionMove)

            intent.requestedMissedDate != null ->
                ReplanRationaleFormat.missedSession(intent.requestedMissedDate)

            else -> null
        }
    }

    private fun triggerRationale(trigger: ReplanTrigger, causes: List<ReplanCause>, missedCount: Int): String =
        when (trigger) {
            ReplanTrigger.ENGINE_UPGRADE ->
                "Nova versão do plano disponível. " +
                    "O restante da semana foi regenerado sem repor treinos perdidos."

            ReplanTrigger.DATA_READY ->
                "Os dados da sincronização chegaram. " +
                    "A semana foi reavaliada com os dados disponíveis, sem repor treinos perdidos."

            ReplanTrigger.USER_REQUEST ->
                "Revisão pedida por você. O restante da semana foi reorganizado sem repor treinos perdidos."

            ReplanTrigger.PROFILE_CHANGED -> when {
                ReplanCause.TIMEZONE_CONTEXT_CHANGED in causes &&
                    ReplanCause.PROFILE_CHANGED !in causes ->
                    "Seu fuso mudou. O restante da semana foi reorganizado sem aumentar a carga."

                else ->
                    "Seu perfil de planejamento mudou. " +
                        "O restante da semana foi reorganizado sem aumentar a carga."
            }

            ReplanTrigger.MISSED_SESSIONS ->
                "Treinos elegíveis sem conclusão: $missedCount. " +
                    "O restante da semana foi reorganizado sem repor carga."

            ReplanTrigger.RACE_COMPLETED ->
                "A prova foi concluída. O restante da semana foi encurtado para a recuperação, " +
                    "sem treino forte, sem repor carga e sem mexer no que já passou."

            ReplanTrigger.RACE_CHANGED ->
                "A prova mudou (data, distância, meta ou situação). " +
                    "O restante da semana foi reorganizado sem repor carga e sem mexer no que já passou."

            ReplanTrigger.AVAILABILITY_CHANGED ->
                "Sua disponibilidade mudou. O restante da semana foi reorganizado sem aumentar a carga."
        }

    private fun temporaryRationale(entries: List<TemporaryAvailability>): String {
        if (entries.size == 1) {
            val entry = entries.single()
            val day = ReplanRationaleFormat.weekdayAndDate(entry.date)
            return if (entry.isRemoved) {
                "Você indicou que não pode treinar em $day. " +
                    "O restante da semana foi reorganizado sem repor carga."
            } else {
                "Você indicou ${entry.minutes} min em $day. " +
                    "O restante da semana foi reorganizado para caber nesse tempo, sem repor carga."
            }
        }
        val detail = entries.joinToString(", ") { entry ->
            val day = ReplanRationaleFormat.weekdayAndDate(entry.date)
            if (entry.isRemoved) "$day: sem treino" else "$day: ${entry.minutes} min"
        }
        return "Você indicou uma disponibilidade temporária ($detail). " +
            "O restante da semana foi reorganizado para caber nesse tempo, sem repor carga."
    }

    private fun dayPreferencesRationale(preferences: SessionDayPreferences): String = if (preferences.isEmpty) {
        "Você devolveu a escolha dos dias ao app nesta semana. " +
            "O restante desta semana foi reorganizado nos mesmos limites, sem repor carga."
    } else {
        "Você ajustou os dias preferidos desta semana. " +
            "O restante desta semana foi reorganizado nos mesmos limites, sem repor carga."
    }

    private fun dayMoveRationale(move: SessionMove): String =
        ReplanRationaleFormat.movedSession(move.fromDate, move.toDate)

    companion object {
        /**
         * Product heuristic (A6), not a scientific threshold: two eligible missed
         * sessions suggest a revision. Callers may configure another value.
         */
        const val PRODUCT_MISSED_SESSION_THRESHOLD = 2

        private const val MAX_QUALITIES = 2

        /** Stable hash of the configured availability; order of the map never matters. */
        fun availabilityHash(availability: WeeklyAvailability): String = sha256(
            availability.minutesByDay.entries
                .sortedBy { it.key.value }
                .joinToString("|") { "${it.key.name}=${it.value}" },
        )

        /** Stable hash of every input that can change the candidate plan. */
        fun inputsHash(input: ReplanInput): String = sha256(input.canonical())
    }
}

/** ADR 0088: race-week/cutoff LONG, activation and shakeout guardrails. */
private fun raceWeekFailure(session: PlannedSession, race: RacePlan?, raceEve: LocalDate?): String? {
    if (race == null) return null
    if (session.type == WorkoutType.LONG && !race.allowsLongRun(session.date)) {
        return "Sem longão na semana da prova nem dentro do corte conservador."
    }
    if (session.type == WorkoutType.QUALITY &&
        !race.allowsQuality(session.date) &&
        !session.isTaperMicroDose(race)
    ) {
        return "Sem treino forte na semana da prova nem dentro do corte conservador."
    }
    if (session.date == raceEve && !session.isRaceEveShakeout()) {
        return "Véspera da prova: no máximo 1 trote fácil de até 20 min, sem estrutura."
    }
    if (race.daysTo(session.date) in 1L..2L && session.isActivation()) {
        return "Sem ativação nas 48 h finais antes da prova."
    }
    return null
}

/**
 * ADR 0069/R-PLAN-10: the taper micro-dose is a `QUALITY` session by design
 * and is allowed inside the conservative cutoff and the race week, never in
 * the final 48 h (ADR 0088). The replanner must not reject the very session
 * the generator created to keep the stimulus without adding load.
 */
private fun PlannedSession.isTaperMicroDose(race: RacePlan?): Boolean =
    qualityKind == QualityKind.STRIDES_ONLY && race?.allowsMicroDose(date) == true

/** ADR 0088: the eve allows at most one plain EASY of up to 20 min. */
private fun PlannedSession.isRaceEveShakeout(): Boolean = type == WorkoutType.EASY &&
    structure == null &&
    qualityKind == null &&
    durationMin != null &&
    durationMin <= RACE_EVE_SHAKEOUT_MAX_MIN

/** ADR 0088: no strong or structured stimulus in D-2/D-1. */
private fun PlannedSession.isActivation(): Boolean = type == WorkoutType.QUALITY ||
    type == WorkoutType.LONG ||
    structure != null ||
    qualityKind != null

private data class SessionProjection(
    val date: LocalDate,
    val type: WorkoutType,
    val title: String,
    val durationMin: Int?,
    val targets: PrescriptionTargets,
    val ruleIds: List<String>,
    val evidenceIds: List<String>,
)

private val PROJECTION_ORDER: Comparator<SessionProjection> = compareBy(
    { it.date },
    { it.type },
    { it.title },
    { it.durationMin ?: -1 },
)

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

/** Effective profile for generation only; the persisted profile keeps the baseline. */
private fun AthleteProfile.withTemporaryAvailability(temporary: List<TemporaryAvailability>): AthleteProfile {
    if (temporary.isEmpty()) return this
    val days = weeklyAvailability.minutesByDay.toMutableMap()
    temporary.forEach { entry ->
        if (entry.isRemoved) {
            days.remove(entry.date.dayOfWeek)
        } else {
            days[entry.date.dayOfWeek] = entry.minutes
        }
    }
    return copy(weeklyAvailability = weeklyAvailability.copy(minutesByDay = days))
}

/** Preference for this evaluation only; `null` keeps the persisted profile. */
private fun AthleteProfile.withDayPreferences(preferences: SessionDayPreferences?): AthleteProfile =
    if (preferences == null) this else copy(dayPreferences = preferences)

private fun PlannedSession.projection(): SessionProjection = SessionProjection(
    date = date,
    type = type,
    title = title,
    durationMin = durationMin,
    targets = targets,
    ruleIds = ruleIds,
    evidenceIds = evidenceIds,
)

private fun currentWeekStart(today: LocalDate): LocalDate =
    today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

private fun adjacent(a: DayOfWeek, b: DayOfWeek): Boolean {
    val diff = abs(a.value - b.value)
    return diff == 1 || diff == 6
}

private fun ReplanInput.canonical(): String = buildString {
    append("week=").append(currentPlan.weekStart)
    append(";createdOn=").append(currentPlan.createdOn)
    append(";today=").append(today)
    append(";availability=").append(PlanReplanner.availabilityHash(profile.weeklyAvailability))
    append(";dayPreferences=").append(profile.dayPreferences.canonical())
    append(";fingerprintVersion=").append(planningFingerprint.version)
    append(";fingerprint=").append(planningFingerprint.hash)
    append(";temporalContext=").append(temporalContextHash)
    append(";readiness=").append(readiness.canonical())
    append(";load=").append(load?.canonical() ?: "null")
    append(";previous=").append(previousWeek?.canonical() ?: "null")
    append(";recent=").append(recentWeeks.sortedBy { it.weekStart }.joinToString("|") { it.canonical() })
    append(";volume=").append(
        volumeReferences?.sortedBy { it.weekStart }?.joinToString("|") { it.canonical() } ?: "legacy",
    )
    append(";block=").append(weekNumberInBlock)
    append(";meso=").append(mesoCanonical())
    append(";nonTrainable=").append(nonTrainablePastDates.sorted().joinToString(","))
    append(";race=").append(
        race?.let { "${it.eventId},${it.distance.name},${it.targetDate}" } ?: "null",
    )
    append(";raceTargetTime=").append(raceTargetTimeSec?.toString() ?: "null")
    append(";eventDates=").append(eventDates.sorted().joinToString(","))
    append(";recovery=").append(
        recovery?.let { "${it.race.eventId},${it.race.distance.name},${it.race.raceDate}" } ?: "null",
    )
    append(";threshold=").append(missedSessionThreshold)
    append(";slot=").append(allowStructuralQualitySlot)
    append(";dataComplete=").append(dataNowComplete)
    append(";startToRun=").append(startToRunWeek?.toString() ?: "null")
    append(";graduatedOn=").append(graduatedOn?.toString() ?: "null")
    append(";bridgeWeek=").append(
        PostStartBridgePolicy.resolve(graduatedOn, currentPlan.weekStart)?.week?.toString() ?: "null",
    )
    append(";recentPain=").append(recentPainToleranceTriggered)
    append(";intent=").append(intent.canonical)
    append(";sessions=").append(currentPlan.sessions.joinToString("|") { it.canonical() })
}

private fun ReplanInput.mesoCanonical(): String {
    val weekStart = currentPlan.weekStart
    val combined = (recentWeeks + listOfNotNull(previousWeek)).distinctBy { it.weekStart }
    val volume = volumeReferences ?: VolumeReferenceBuilder.fromPlans(combined)
    val isRaceWeek = race != null && race.targetDate in weekStart..weekStart.plusDays(6)
    val isTaperWeek = race != null && (0L..6L).any { race.isInTaperWindow(weekStart.plusDays(it)) }
    val recoveryActive = recovery != null && recovery.intersects(weekStart, weekStart.plusDays(6))
    // Mirrors the generator: a race beyond the macro horizon uses the general
    // rotation, and a macro week carries its phase/rotation position. Without
    // this the canonical hash would describe a different mesocycle than the
    // generated one (FR-411).
    val macroPlan = MacroPlanResolver.resolve(race, today)
    val macroIntent = macroPlan.weeks.singleOrNull { it.weekStart == weekStart }
    val meso = MesoCycle.resolve(
        targetWeekStart = weekStart,
        race = race.takeUnless { macroPlan.isGeneral },
        recoveryActive = recoveryActive,
        isRaceWeek = isRaceWeek,
        isTaperWeek = isTaperWeek,
        references = volume,
        fallbackWeekNumberInBlock = weekNumberInBlock,
        phaseOverride = macroIntent?.phase,
        overrideWeekInPhase = macroIntent?.weekInPhase ?: 0,
        overridePhaseWeeks = macroIntent?.phaseWeeks,
    )
    val hash = PlanningFingerprints.mesoHash(meso.phase.name, meso.strongStreak, meso.totalStrong)
    return "${meso.phase.name},${meso.strongStreak},${meso.totalStrong},$hash"
}

private fun ReadinessResult.canonical(): String = buildString {
    append(score).append(',')
    append(level.name).append(',')
    append(confidence.name).append(',')
    append(components.entries.sortedBy { it.key.name }.joinToString("|") { "${it.key.name}=${it.value}" })
    append(',')
    append(missing.map { it.name }.sorted().joinToString("|")).append(',')
    append(flags.map { it.name }.sorted().joinToString("|"))
}

private fun LoadSnapshot.canonical(): String = listOf(
    dataState.name,
    acwr?.toString(),
    ctl.toString(),
    atl.toString(),
    coverage.daysWithLoad.toString(),
    coverage.sourceFresh.toString(),
    coverage.lastActivityAt?.toString(),
).joinToString(",")

private fun WeeklyPlan.canonical(): String = buildString {
    append(weekStart).append(':')
    append(sessions.joinToString("|") { it.canonical() })
}

private fun VolumeReference.canonical(): String = listOf(
    weekStart.toString(),
    plannedMinutes?.toString(),
    executedMinutes.toString(),
    strongMinutes.toString(),
    strongSessions.toString(),
    plannedSessions.toString(),
    createdOn?.toString(),
    specialWeek.toString(),
).joinToString(",")

private fun PlannedSession.canonical(): String = listOf(
    date.toString(),
    type.name,
    title,
    durationMin?.toString(),
    targets.zone,
    targets.pace?.fast?.secondsPerKm?.toString(),
    targets.pace?.slow?.secondsPerKm?.toString(),
    targets.heartRate?.minBpm?.toString(),
    targets.heartRate?.maxBpm?.toString(),
    targets.distanceKm?.toString(),
    targets.rpe?.toString(),
    ruleIds.joinToString(","),
    evidenceIds.joinToString(","),
    status.name,
    skipReason,
    completionEvidence?.name,
    executionId,
    activityId,
    closureReason?.name,
    closedAt?.toString(),
).joinToString(";")

private fun sha256(value: String): String {
    val digest = MessageDigest.getInstance("SHA-256").digest(value.toByteArray(Charsets.UTF_8))
    val digits = "0123456789abcdef"
    val hex = CharArray(digest.size * 2)
    digest.forEachIndexed { index, byte ->
        val unsigned = byte.toInt() and 0xFF
        hex[index * 2] = digits[unsigned ushr 4]
        hex[index * 2 + 1] = digits[unsigned and 0x0F]
    }
    return String(hex)
}
