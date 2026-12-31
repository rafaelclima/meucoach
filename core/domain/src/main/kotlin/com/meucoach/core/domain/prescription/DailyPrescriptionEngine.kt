package com.meucoach.core.domain.prescription

import com.meucoach.core.domain.load.LoadDataState
import com.meucoach.core.domain.load.LoadSnapshot
import com.meucoach.core.domain.readiness.ReadinessFlag
import com.meucoach.core.domain.readiness.ReadinessResult
import com.meucoach.core.model.AthleteProfile
import com.meucoach.core.model.DataConfidence
import com.meucoach.core.model.HeatLevel
import com.meucoach.core.model.ReadinessLevel
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.roundToInt

data class DailyPrescriptionInput(
    val date: LocalDate,
    val profile: AthleteProfile,
    val readiness: ReadinessResult,
    val load: LoadSnapshot? = null,
    /** Effective heat for the day (self-report or forecast), with provenance. */
    val heatSignal: HeatSignal = HeatSignal.NONE,
    /**
     * Start-phase week from DataStore (ADR 0087). Non-null makes the no-plan
     * fallback walk-run and lets self-reported heat replace running by walking.
     */
    val startToRunWeek: Int? = null,
    /** Today's planned session, or null when the week has no intent for today. */
    val plannedSession: PlannedSession? = null,
    val plannedSessionId: String? = null,
    val planConfidence: DataConfidence? = null,
    /**
     * Status of today's planned session. Day-level guards only apply to
     * [SessionStatus.PLANNED]; a finished day is history and is never rewritten.
     */
    val sessionStatus: SessionStatus? = plannedSession?.status,
    /**
     * Post-race recovery window (ADR 0037). It only lowers a `PLANNED` day:
     * quality/long run are downgraded and easy sessions are capped.
     */
    val recovery: RecoveryWindow? = null,
    /**
     * Plan context for the day-level quality gate (ADR 0044 §2.4). `null`
     * phase means a legacy caller without a persisted mesocycle; the gate
     * then still applies readiness and load.
     */
    val phase: MesoPhase? = null,
    /** Race week context; a main quality is not confirmed (micro-dose still is). */
    val raceWeek: Boolean = false,
    /**
     * Active race (event or dated legacy goal) for the taper/race-day context.
     * A no-plan day inside the taper window must not prescribe a full easy run.
     */
    val race: RacePlan? = null,
    /**
     * Cold-start ramp (ADR 0053): recent VDOT with provenance. Lets a green
     * intermediate keep one short quality (≤30 min) without 8 load days.
     */
    val coldStart: ColdStartAllowance? = null,
    /**
     * Focal-pain report of today's check-in (ADR 0091/R-START-02). Orthogonal
     * to readiness, like heat: [painTolerance] is the evaluated level and the
     * three nullable values are the canonical report behind it (`null` = not
     * answered). Legacy callers keep the [PainTolerance.CLEAR] default.
     */
    val painTolerance: PainTolerance = PainTolerance.CLEAR,
    val painLevel0to10: Int? = null,
    val gaitAltered: Boolean? = null,
    val painWorseNextDay: Boolean? = null,
    /**
     * Explicit same-day low-impact walk choice (ADR 0092/`R-PLAN-16`). Only a
     * planned easy/long day still `PLANNED` outside the Start phase honors it;
     * every other day ignores it and keeps the current behavior.
     */
    val lowImpactWalk: Boolean = false,
) {
    init {
        require(painLevel0to10 == null || painLevel0to10 in 0..10) {
            "Focal pain must be between 0 and 10"
        }
    }

    /**
     * Engine-facing class. Source and raw forecast values never change this;
     * `UNKNOWN` from a forecast is already normalized by [HeatPolicy].
     */
    val heatLevel: HeatLevel
        get() = heatSignal.effectiveLevel
}

/**
 * The single day-level decision (ADR 0023).
 *
 * It starts from the weekly plan intent and, with the same inputs, may only
 * keep it, reduce it or downgrade it — never increase type, volume, duration or
 * intensity. Safety (illness/red readiness), readiness, load coverage and heat
 * can all lower the day; the plan itself is never rewritten here.
 *
 * New inputs are a new evaluation, not an increase (ADR 0044 §2.5): when a
 * check-in or a load update arrives before the session is done and the
 * [QualityGate] is now eligible, the planned quality is restored. The caller
 * persists that as a new version; the previous decision stays in history.
 */
@Suppress("LargeClass") // Single day-level decision engine; splitting is a separate refactor.
class DailyPrescriptionEngine {
    fun prescribe(input: DailyPrescriptionInput): DailyPrescription {
        val readiness = input.readiness
        val planned = input.plannedSession
        val illness = ReadinessFlag.ILLNESS_OR_INJURY in readiness.flags
        val sessionStatus = input.sessionStatus ?: planned?.status
        val openQuality = planned?.type == WorkoutType.QUALITY &&
            sessionStatus == SessionStatus.PLANNED
        val finishedQuality = planned?.type == WorkoutType.QUALITY &&
            sessionStatus != null &&
            sessionStatus != SessionStatus.PLANNED
        // ADR 0044 §2.4: the day gate is the single authority for keeping or
        // downgrading a planned opportunity. History bypasses it entirely.
        // ADR 0091 §2.4: the pain signal is orthogonal to readiness, but a
        // finished day is still history and is never rewritten by it.
        val finishedDay = planned != null && sessionStatus != null &&
            sessionStatus != SessionStatus.PLANNED
        val painLevel = if (finishedDay) PainTolerance.CLEAR else input.painTolerance
        val painReasons = if (finishedDay) emptyList() else painReasonsOf(input)
        val painReduced = painLevel == PainTolerance.REDUCED
        val painRest = painLevel == PainTolerance.REST
        val qualityGate = if (openQuality) {
            QualityGate.evaluate(
                plannedSession = planned,
                readiness = readiness,
                load = input.load,
                recovery = input.recovery,
                profile = input.profile,
                date = input.date,
                phase = input.phase,
                raceWeek = input.raceWeek,
                coldStart = input.coldStart,
                painTolerance = painLevel,
                painLevel0to10 = input.painLevel0to10,
                gaitAltered = input.gaitAltered,
                painWorseNextDay = input.painWorseNextDay,
            )
        } else {
            null
        }

        // ADR 0023/0049: a finished day is history; the gate never rewrites it.
        if (finishedQuality) {
            return keptQuality(input, planned, gate = null, history = true)
        }
        if (illness || readiness.level == ReadinessLevel.RED) {
            return rest(input, illness = illness, gate = qualityGate)
        }
        if (painRest) {
            return rest(input, illness = false, gate = qualityGate, painReasons = painReasons)
        }
        if (planned == null) {
            return noPlan(input)
        }
        if (planned.type == WorkoutType.REST) {
            return plannedRest(input, planned)
        }

        val load = input.load
        val loadState = load?.dataState ?: LoadDataState.INSUFFICIENT
        // D5 (ADR 0039) + R-LOAD-03 v3 (ADR 0046): trust for quality is
        // objective load plus monotony < 2.0, no reliable strain spike and no
        // reliable ACWR > 1.5. An unreliable ratio never vetoes the day.
        val loadTrusted = load?.objectiveDataState == LoadDataState.KNOWN
        val permitsQuality = load?.permitsQuality ?: false
        val acwrHigh = load?.acwrHigh ?: false
        val subjectiveOnlyLoad = loadState == LoadDataState.KNOWN && !loadTrusted
        val shortSleep = ReadinessFlag.SHORT_SLEEP in readiness.flags
        // Missing data lowers confidence and blocks quality, but it is not bad
        // recovery: the plan duration is kept instead of being reduced.
        val absenceOnly = ReadinessFlag.INSUFFICIENT_DATA in readiness.flags && readiness.components.isEmpty()
        val negativeReadiness = readiness.level != ReadinessLevel.GREEN && !absenceOnly
        val safetyReduce = negativeReadiness || shortSleep
        // ADR 0037: after a completed race the day is never strong and the session
        // is capped, even when the persisted plan still has a full session.
        val activeRecovery = input.recovery?.takeIf {
            it.isActive(input.date) && sessionStatus == SessionStatus.PLANNED
        }
        val recoveryActive = activeRecovery != null
        val recoveryCap = activeRecovery?.maxSessionMinutes(input.date)
        val recoveryReason = activeRecovery?.let {
            "recuperação após a prova (dia ${it.dayOfWindow(input.date)} de ${it.totalDays})"
        }
        val safetyReasons = safetyReasons(
            input,
            shortSleep,
            negativeReadiness,
            absenceOnly,
            if (painReduced) painReasons else emptyList(),
        )
        val qualityReasons = qualityReasons(
            loadState,
            loadTrusted,
            acwrHigh,
            permitsQuality,
            load?.let { it.monotonyOk } ?: false,
            load?.let { it.strainSpike && it.strainReliable } ?: false,
        )

        val baseConfidence = confidence(input, loadTrusted = permitsQuality)
        val rules = baseRules(planned)
        val evidence = baseEvidence(planned)
        // A quality day cites only the gate that actually failed; the generic
        // load reasons below belong to the long run and the easy day.
        if (planned.type != WorkoutType.QUALITY) {
            if (!permitsQuality) {
                rules += "R-DATA-01"
                evidence += "EV-IMPELLIZZERI-2020"
            }
            if (loadTrusted && !permitsQuality) {
                rules += "R-LOAD-03"
                evidence += "EV-FOSTER-2001"
            }
        }
        if (subjectiveOnlyLoad) {
            rules += "R-LOAD-04"
            evidence += "EV-FOSTER-2001"
        }

        return when (planned.type) {
            WorkoutType.QUALITY -> {
                val gate = requireNotNull(qualityGate) { "An open quality must always be evaluated" }
                if (!gate.eligible) {
                    val downgraded = reducedDuration(planned.durationMin, PrescriptionPolicy.DOWNGRADE_FACTOR)
                    val duration = if (recoveryActive && recoveryCap != null) {
                        downgraded?.let { minOf(it, recoveryCap) }
                    } else {
                        downgraded
                    }
                    // The eligibility invariant guarantees a reason when blocked.
                    val blockReason = requireNotNull(gate.reason) {
                        "A downgraded quality must name the blocking gate"
                    }
                    val perceivedEffort = subjectiveOnlyLoad &&
                        gate.reason == QualityBlockReason.LOAD_INSUFFICIENT
                    val reason = buildString {
                        append(gate.detail.orEmpty())
                        if (perceivedEffort) append("; carga recente vem do esforço percebido")
                    }
                    val gateRules = listOf(gate.ruleId) +
                        if (perceivedEffort) listOf("R-LOAD-04") else emptyList()
                    val gateEvidence = gate.evidenceIds +
                        if (perceivedEffort) listOf("EV-FOSTER-2001") else emptyList()
                    return build(
                        input = input,
                        planned = planned,
                        type = WorkoutType.EASY,
                        // C4-51 (FR-412): the card says which gate blocked the
                        // quality instead of a generic easy label.
                        title = if (recoveryActive) RECOVERY_REDUCED_TITLE else blockReason.cardTitle(),
                        durationMin = duration,
                        targets = PrescriptionPolicy.targets(
                            type = WorkoutType.EASY,
                            profile = input.profile,
                            durationMin = duration,
                            heat = input.heatLevel,
                        ),
                        adjustment = PrescriptionAdjustment.DOWNGRADE,
                        rationale = "Planejado: ${planned.title} (${planned.durationMin ?: "—"} min). " +
                            "Hoje: fácil, ${duration ?: "—"} min. Motivo: $reason. " +
                            "${gate.unlockHint} Hoje o treino forte fica de fora.",
                        rules = rules + "R-PRESC-02" + gateRules +
                            if (painReduced) listOf("R-SAFE-01") else emptyList(),
                        evidence = evidence + gateEvidence,
                        confidence = baseConfidence,
                        gate = gate,
                    )
                }
                keptQuality(input, planned, gate = gate, history = false)
            }

            WorkoutType.LONG -> {
                val longDowngrade = safetyReduce || acwrHigh || recoveryActive
                if (longDowngrade || painReduced) {
                    val reduced = reducedDuration(planned.durationMin, PrescriptionPolicy.DOWNGRADE_FACTOR)
                    val duration = if (recoveryActive && recoveryCap != null) {
                        reduced?.let { minOf(it, recoveryCap) }
                    } else {
                        reduced
                    }
                    val reason = (
                        safetyReasons + qualityReasons +
                            listOfNotNull(recoveryReason)
                        ).distinct().joinToString("; ")
                    return lowImpactWalk(
                        input,
                        planned,
                        build(
                            input = input,
                            planned = planned,
                            type = WorkoutType.EASY,
                            title = if (recoveryActive) RECOVERY_REDUCED_TITLE else EASY_REDUCED_TITLE,
                            durationMin = duration,
                            targets = PrescriptionPolicy.targets(
                                type = WorkoutType.EASY,
                                profile = input.profile,
                                durationMin = duration,
                                heat = input.heatLevel,
                            ),
                            adjustment = PrescriptionAdjustment.DOWNGRADE,
                            rationale = "Planejado: ${planned.title} (${planned.durationMin ?: "—"} min). " +
                                "Hoje: fácil, ${duration ?: "—"} min. Motivo: $reason. " +
                                "O longão fica para quando a recuperação permitir.",
                            rules = rules + "R-PRESC-02" + recoveryRules(recoveryActive) +
                                readinessRules(negativeReadiness, shortSleep) +
                                (if (acwrHigh) listOf("R-LOAD-03") else emptyList()) +
                                painRules(painReduced),
                            evidence = evidence + readinessEvidence(shortSleep, negativeReadiness) +
                                (if (acwrHigh) listOf("EV-GABBETT-2016") else emptyList()) +
                                painEvidence(painReduced),
                            confidence = baseConfidence,
                        ),
                    )
                }
                lowImpactWalk(
                    input,
                    planned,
                    build(
                        input = input,
                        planned = planned,
                        type = WorkoutType.LONG,
                        title = planned.title,
                        durationMin = planned.durationMin,
                        targets = plannedTargets(planned, WorkoutType.LONG, input),
                        adjustment = PrescriptionAdjustment.KEEP,
                        rationale = "Plano mantido: ${planned.title}, ${planned.durationMin ?: "—"} min, " +
                            "em ritmo fácil e conversável.",
                        rules = rules + "R-PRESC-01",
                        evidence = evidence,
                        confidence = baseConfidence,
                    ).copy(structure = fittedStructure(planned, planned.durationMin)),
                )
            }

            WorkoutType.EASY -> {
                if (planned.isStartToRun && input.heatSignal.source == HeatSource.SELF_REPORT &&
                    input.heatSignal.appliesHeat
                ) {
                    // ADR 0091 §2.4: with REDUCED pain the walk replaces the run
                    // in the already-reduced duration, never stacked upward.
                    val walkDuration = if (painReduced) {
                        reducedDuration(planned.durationMin, PrescriptionPolicy.REDUCE_FACTOR)
                            ?: planned.durationMin ?: 20
                    } else {
                        planned.durationMin ?: planned.structure?.totalMin ?: 20
                    }
                    return startToRunHeatWalk(
                        input,
                        planned,
                        durationMin = walkDuration,
                        painReasons = if (painReduced) painReasons else emptyList(),
                    )
                }
                val effectiveSafetyReduce = safetyReduce || painReduced
                val reduced = if (effectiveSafetyReduce) {
                    reducedDuration(planned.durationMin, PrescriptionPolicy.REDUCE_FACTOR)
                } else {
                    planned.durationMin
                }
                val duration = if (recoveryActive && recoveryCap != null &&
                    reduced != null && reduced > recoveryCap
                ) {
                    recoveryCap
                } else {
                    reduced
                }
                val recoveryReduced = recoveryActive && duration != planned.durationMin
                // F-09: a floor that prevents any cut is not a REDUCE. The day
                // stays KEEP and the copy names the floor and the safety reason.
                val keptAtFloor = effectiveSafetyReduce && planned.durationMin != null &&
                    duration == planned.durationMin
                if (keptAtFloor) {
                    val reason = (safetyReasons + listOfNotNull(recoveryReason))
                        .distinct()
                        .joinToString("; ")
                    val floorNote = if (planned.durationMin == PrescriptionPolicy.MIN_EASY_MINUTES) {
                        "já está no piso de ${PrescriptionPolicy.MIN_EASY_MINUTES} min"
                    } else {
                        "já está no mínimo planejado"
                    }
                    return lowImpactWalk(
                        input,
                        planned,
                        build(
                            input = input,
                            planned = planned,
                            type = WorkoutType.EASY,
                            title = planned.title,
                            durationMin = duration,
                            targets = plannedTargets(planned, WorkoutType.EASY, input, duration),
                            adjustment = PrescriptionAdjustment.KEEP,
                            rationale = "Plano mantido: ${planned.title}, ${planned.durationMin} min. " +
                                "Motivo: $reason; $floorNote, então a duração não diminui.",
                            rules = rules + "R-PRESC-01" + recoveryRules(recoveryActive) +
                                readinessRules(negativeReadiness, shortSleep) + painRules(painReduced),
                            evidence = evidence + readinessEvidence(shortSleep, negativeReadiness) +
                                painEvidence(painReduced),
                            confidence = baseConfidence,
                        ).copy(structure = fittedStructure(planned, duration)),
                    )
                }
                if (effectiveSafetyReduce || recoveryReduced) {
                    val reason = (safetyReasons + listOfNotNull(recoveryReason))
                        .distinct()
                        .joinToString("; ")
                    return lowImpactWalk(
                        input,
                        planned,
                        build(
                            input = input,
                            planned = planned,
                            type = WorkoutType.EASY,
                            title = if (recoveryReduced) RECOVERY_REDUCED_TITLE else EASY_REDUCED_TITLE,
                            durationMin = duration,
                            targets = plannedTargets(planned, WorkoutType.EASY, input, duration),
                            adjustment = PrescriptionAdjustment.REDUCE,
                            rationale = "Planejado: ${planned.title} (${planned.durationMin ?: "—"} min). " +
                                "Hoje: fácil, ${duration ?: "—"} min. Motivo: $reason.",
                            rules = rules + "R-PRESC-02" + recoveryRules(recoveryActive) +
                                readinessRules(negativeReadiness, shortSleep) + painRules(painReduced),
                            evidence = evidence + readinessEvidence(shortSleep, negativeReadiness) +
                                painEvidence(painReduced),
                            confidence = baseConfidence,
                        ).copy(structure = fittedStructure(planned, duration)),
                    )
                }
                lowImpactWalk(
                    input,
                    planned,
                    build(
                        input = input,
                        planned = planned,
                        type = WorkoutType.EASY,
                        title = planned.title,
                        durationMin = planned.durationMin,
                        targets = plannedTargets(planned, WorkoutType.EASY, input),
                        adjustment = PrescriptionAdjustment.KEEP,
                        rationale = "Plano mantido: ${planned.title}, ${planned.durationMin ?: "—"} min, " +
                            "em ritmo fácil e conversável.",
                        rules = rules + "R-PRESC-01",
                        evidence = evidence,
                        confidence = baseConfidence,
                    ).copy(structure = fittedStructure(planned, planned.durationMin)),
                )
            }

            WorkoutType.REST -> plannedRest(input, planned)
        }
    }

    /**
     * ADR 0092/`R-PLAN-16`: an explicit same-day choice swaps a planned easy or
     * long day to a walk at the already-prescribed duration. Composition only:
     * it never restores a reduced duration, never applies to rest/quality, the
     * Start phase, a finished day or a no-plan day.
     */
    private fun lowImpactWalk(
        input: DailyPrescriptionInput,
        planned: PlannedSession,
        prescription: DailyPrescription,
    ): DailyPrescription {
        if (!input.lowImpactWalk) return prescription
        if (planned.type != WorkoutType.EASY && planned.type != WorkoutType.LONG) return prescription
        if (prescription.prescribedType != WorkoutType.EASY &&
            prescription.prescribedType != WorkoutType.LONG
        ) {
            return prescription
        }
        val status = input.sessionStatus ?: planned.status
        if (status != SessionStatus.PLANNED || planned.isStartToRun) return prescription
        val duration = prescription.prescribedDurationMin ?: return prescription
        val structure = WorkoutStructure(
            warmupMin = 0,
            blocks = listOf(
                WorkoutBlock(
                    kind = BlockKind.WALK,
                    workSec = duration * SECONDS_PER_MINUTE,
                    target = "RPE 3",
                    note = "Caminhada em ritmo leve; em esteira, inclinação leve se houver",
                ),
            ),
            cooldownMin = 0,
            totalMin = duration,
            lowImpact = true,
        )
        val adjustment = if (planned.type == WorkoutType.LONG &&
            prescription.adjustment == PrescriptionAdjustment.KEEP
        ) {
            PrescriptionAdjustment.DOWNGRADE
        } else {
            prescription.adjustment
        }
        return prescription.copy(
            prescribedType = WorkoutType.EASY,
            title = if (planned.type == WorkoutType.LONG) "Caminhada longa" else "Caminhada inclinada",
            targets = PrescriptionTargets(rpe = LOW_IMPACT_WALK_RPE, primary = TargetKind.RPE),
            adjustment = adjustment,
            rationale = prescription.rationale +
                " Pela sua escolha de hoje: caminhada de baixo impacto, $duration min, " +
                "em ritmo leve e conversável. Esses minutos não contam como corrida " +
                "no volume de corrida." +
                if (input.heatLevel == HeatLevel.HOT) {
                    " Caminhada sem ritmo prescrito: guie pelo esforço conversável."
                } else {
                    ""
                },
            ruleIds = (prescription.ruleIds + LOW_IMPACT_RULE_ID).distinct(),
            evidenceIds = (prescription.evidenceIds + LOW_IMPACT_EVIDENCE_IDS).distinct(),
            structure = structure,
        )
    }

    private fun rest(
        input: DailyPrescriptionInput,
        illness: Boolean,
        gate: QualityEligibility?,
        painReasons: List<String> = emptyList(),
    ): DailyPrescription {
        val planned = input.plannedSession
        val plannedNote = planned?.let {
            "Planejado: ${it.title} (${it.durationMin ?: "—"} min). "
        }.orEmpty()
        val gateRules = gate?.let { listOf(it.ruleId) } ?: if (illness) {
            listOf("R-SAFE-01", "R-READY-03")
        } else {
            listOf("R-READY-03")
        }
        val painRules = if (painReasons.isNotEmpty()) listOf("R-START-02", "R-SAFE-01") else emptyList()
        return build(
            input = input,
            planned = planned,
            type = WorkoutType.REST,
            title = "Descanso",
            durationMin = null,
            targets = PrescriptionTargets(primary = TargetKind.RPE),
            adjustment = PrescriptionAdjustment.REST,
            rationale = plannedNote + when {
                painReasons.isNotEmpty() ->
                    "Motivo: ${painReasons.joinToString("; ")}. Sem treino hoje. " +
                        "Não corra por cima da dor; se persistir, procure avaliação."

                illness ->
                    "Sinal de doença ou lesão: sem treino hoje. Se persistir, procure avaliação."

                else ->
                    "Prontidão baixa: o corpo pede descanso. Não reponha o treino de outra forma."
            },
            rules = (planned?.ruleIds.orEmpty() + gateRules + painRules + "R-PRESC-02").distinct(),
            evidence = (planned?.evidenceIds.orEmpty() + gate?.evidenceIds.orEmpty() + "EV-SAW-2016").distinct(),
            confidence = confidence(input, loadTrusted = input.load?.permitsQuality ?: false),
            gate = gate,
        )
    }

    /**
     * Keeps the planned quality. Finished days are history: the rationale says
     * so and no gate is applied (ADR 0023/0049).
     */
    private fun keptQuality(
        input: DailyPrescriptionInput,
        planned: PlannedSession,
        gate: QualityEligibility?,
        history: Boolean,
    ): DailyPrescription {
        val rules = baseRules(planned) + "R-PRESC-01" +
            if (!history && gate != null) listOf(gate.ruleId) else emptyList()
        val evidence = baseEvidence(planned) +
            if (!history && gate != null) gate.evidenceIds else emptyList()
        val coldStartNote = if (!history && gate?.ruleId == "R-COLD-01") {
            " Com prova recente, seu índice de aptidão libera este treino forte curto; " +
                "o volume segue mantido, sem progressão."
        } else {
            ""
        }
        return build(
            input = input,
            planned = planned,
            type = WorkoutType.QUALITY,
            title = planned.title,
            durationMin = planned.durationMin,
            targets = plannedTargets(planned, WorkoutType.QUALITY, input),
            adjustment = PrescriptionAdjustment.KEEP,
            rationale = if (history) {
                "Plano mantido: ${planned.title}, ${planned.durationMin ?: "—"} min. " +
                    "Histórico: o dia já fechou; o plano não muda."
            } else {
                "Plano mantido: ${planned.title}, ${planned.durationMin ?: "—"} min. " +
                    "Prontidão e carga permitem o treino forte de hoje.$coldStartNote"
            },
            rules = rules,
            evidence = evidence,
            confidence = confidence(input, loadTrusted = input.load?.permitsQuality ?: false),
        ).copy(structure = fittedStructure(planned, planned.durationMin))
    }

    private fun plannedRest(input: DailyPrescriptionInput, planned: PlannedSession): DailyPrescription = build(
        input = input,
        planned = planned,
        type = WorkoutType.REST,
        title = "Descanso",
        durationMin = null,
        targets = PrescriptionTargets(primary = TargetKind.RPE),
        adjustment = PrescriptionAdjustment.KEEP,
        rationale = "Hoje é descanso no plano. Descansar também faz parte do treino.",
        rules = (planned.ruleIds + "R-PRESC-01").distinct(),
        evidence = planned.evidenceIds,
        confidence = confidence(input, loadTrusted = input.load?.permitsQuality ?: false),
    )

    private fun noPlan(input: DailyPrescriptionInput): DailyPrescription {
        input.startToRunWeek?.let { return startToRunNoPlan(input, it) }
        val race = input.race
        if (race != null && race.isInTaperWindow(input.date)) {
            return noPlanTaperRest(input, race)
        }
        if (effectivePainLevel(input) == PainTolerance.REDUCED) {
            return noPlanPainReduced(input)
        }
        val recommendation = WorkoutRecommender().recommend(
            PrescriptionInput(
                profile = input.profile,
                readiness = input.readiness,
                load = input.load,
                today = input.date,
                heatLevel = input.heatLevel,
            ),
        )
        return DailyPrescription(
            date = input.date,
            plannedSessionId = null,
            plannedType = null,
            plannedTitle = null,
            plannedDurationMin = null,
            prescribedType = recommendation.type,
            title = recommendation.title,
            prescribedDurationMin = recommendation.durationMin,
            targets = if (recommendation.type == WorkoutType.REST) {
                PrescriptionTargets(primary = TargetKind.RPE)
            } else {
                PrescriptionTargets(
                    pace = recommendation.pace,
                    heartRate = recommendation.heartRate,
                    zone = "Fácil (Z2)",
                    distanceKm = recommendation.distanceKm,
                    rpe = if (recommendation.heartRate == null) {
                        PrescriptionPolicy.EASY_RPE +
                            if (input.heatLevel == HeatLevel.HOT) PrescriptionPolicy.HEAT_RPE_STEP else 0
                    } else {
                        null
                    },
                    primary = PrescriptionPolicy.primaryFor(
                        recommendation.type,
                        recommendation.pace,
                        recommendation.heartRate,
                    ),
                )
            },
            adjustment = PrescriptionAdjustment.NO_PLAN,
            rationale = "Sem plano para hoje: " + recommendation.rationale +
                " " + noPlanTargetsNote(recommendation.type, recommendation.pace, recommendation.heartRate),
            ruleIds = (recommendation.ruleIds + "R-PRESC-03").distinct(),
            evidenceIds = recommendation.evidenceIds,
            confidence = DataConfidence.LOW,
            engineVersion = PrescriptionPolicy.ENGINE_VERSION,
            inputsHash = inputsHash(input),
            appliedHeat = input.heatSignal.takeIf {
                it.appliesHeat && recommendation.type != WorkoutType.REST
            },
        )
    }

    /**
     * ADR 0091 §2.4: without a plan, REDUCED pain never invents quality or a
     * long run — a short easy day at the floor, with the heat adjustment
     * still applied to its targets.
     */
    private fun noPlanPainReduced(input: DailyPrescriptionInput): DailyPrescription {
        val duration = PrescriptionPolicy.MIN_EASY_MINUTES
        val targets = PrescriptionPolicy.targets(
            type = WorkoutType.EASY,
            profile = input.profile,
            durationMin = duration,
            heat = input.heatLevel,
        )
        val reason = painReasonsOf(input).joinToString("; ")
        val closing = noPlanTargetsNote(WorkoutType.EASY, targets.pace, targets.heartRate)
        return DailyPrescription(
            date = input.date,
            plannedSessionId = null,
            plannedType = null,
            plannedTitle = null,
            plannedDurationMin = null,
            prescribedType = WorkoutType.EASY,
            title = "Rodagem leve",
            prescribedDurationMin = duration,
            targets = targets,
            adjustment = PrescriptionAdjustment.NO_PLAN,
            rationale = "Sem plano para hoje: $reason pede um dia leve e curto, " +
                "sem treino forte e sem aumentar a carga. $closing" +
                if (input.heatLevel == HeatLevel.HOT) {
                    " No calor, use a FC como guia, reduza o ritmo e prefira sombra " +
                        "ou o início do dia; beba água."
                } else {
                    ""
                },
            ruleIds = (listOf("R-START-02", "R-SAFE-01", "R-PRESC-03") + targetRules(targets)).distinct(),
            evidenceIds = (
                listOf("EV-SAW-2016") + targetEvidence(targets) +
                    if (input.heatLevel == HeatLevel.HOT) listOf("EV-ELY-2007") else emptyList()
                ).distinct(),
            confidence = DataConfidence.LOW,
            engineVersion = PrescriptionPolicy.ENGINE_VERSION,
            inputsHash = inputsHash(input),
            appliedHeat = input.heatSignal.takeIf { it.appliesHeat },
        )
    }

    /**
     * ADR 0087: self-reported heat replaces running with walking in the Start
     * phase. Forecast alone never changes the session; it only pre-fills the
     * check-in. The total time is kept, so the dose is walking, not a shorter
     * invented session.
     */
    private fun startToRunHeatWalk(
        input: DailyPrescriptionInput,
        planned: PlannedSession,
        durationMin: Int? = null,
        painReasons: List<String> = emptyList(),
    ): DailyPrescription {
        val duration = durationMin ?: planned.durationMin ?: planned.structure?.totalMin ?: 20
        val structure = WorkoutStructure(
            warmupMin = 0,
            blocks = listOf(
                WorkoutBlock(
                    kind = BlockKind.WALK,
                    workSec = duration * 60,
                    target = "RPE 2-3",
                ),
            ),
            cooldownMin = 0,
            totalMin = duration,
            startToRunWeek = planned.structure?.startToRunWeek,
        )
        return DailyPrescription(
            date = input.date,
            plannedSessionId = input.plannedSessionId,
            plannedType = planned.type,
            plannedTitle = planned.title,
            plannedDurationMin = planned.durationMin,
            prescribedType = WorkoutType.EASY,
            title = "Começo · caminhada (calor)",
            prescribedDurationMin = duration,
            targets = PrescriptionTargets(rpe = 3, primary = TargetKind.RPE),
            adjustment = PrescriptionAdjustment.DOWNGRADE,
            rationale = buildString {
                append("Calor informado no check-in: hoje a corrida vira caminhada")
                if (painReasons.isNotEmpty()) {
                    append(". A duração já reduzida vem do que você relatou: ${painReasons.joinToString("; ")}")
                } else {
                    append(", mantendo o tempo total")
                }
                append(". Prefira sombra ou o início do dia e beba água. ")
                append("A previsão sozinha não muda a sessão; quem confirma é você.")
            },
            ruleIds = (
                planned.ruleIds + listOf("R-START-01", "R-PLAN-07") +
                    painRules(painReasons.isNotEmpty())
                ).distinct(),
            evidenceIds = (
                planned.evidenceIds + listOf("EV-ELY-2007", "EV-ACSM-2023") +
                    painEvidence(painReasons.isNotEmpty())
                ).distinct(),
            confidence = DataConfidence.LOW,
            engineVersion = PrescriptionPolicy.ENGINE_VERSION,
            inputsHash = inputsHash(input),
            structure = structure,
            appliedHeat = input.heatSignal,
        )
    }

    /**
     * O-1 (ADR 0087 §2.5): without a weekly plan, a Start athlete still gets a
     * walk-run session — never the standard continuous easy fallback.
     */
    private fun startToRunNoPlan(input: DailyPrescriptionInput, week: Int): DailyPrescription {
        val available = input.profile.weeklyAvailability.minutesOn(input.date.dayOfWeek)
            .takeIf { it >= StartToRunLadder.MIN_MINUTES }
            ?: StartToRunLadder.MIN_MINUTES
        val base = StartToRunLadder.structure(week, available)
            ?: StartToRunLadder.structure(0, available)
            ?: return noPlanRest(input)
        val heatWalk = input.heatSignal.source == HeatSource.SELF_REPORT && input.heatSignal.appliesHeat
        val painReduced = effectivePainLevel(input) == PainTolerance.REDUCED
        val painReasons = if (painReduced) painReasonsOf(input) else emptyList()
        val reducedTotal = if (painReduced) {
            reducedDuration(base.totalMin, PrescriptionPolicy.REDUCE_FACTOR) ?: base.totalMin
        } else {
            base.totalMin
        }
        val structure = if (heatWalk) {
            WorkoutStructure(
                warmupMin = 0,
                blocks = listOf(WorkoutBlock(kind = BlockKind.WALK, workSec = reducedTotal * 60)),
                cooldownMin = 0,
                totalMin = reducedTotal,
                startToRunWeek = week,
            )
        } else if (painReduced) {
            StartToRunLadder.structure(week, reducedTotal) ?: base
        } else {
            base
        }
        return DailyPrescription(
            date = input.date,
            plannedSessionId = null,
            plannedType = null,
            plannedTitle = null,
            plannedDurationMin = null,
            prescribedType = WorkoutType.EASY,
            title = if (heatWalk) "Começo · caminhada (calor)" else "Começo · caminhada-corrida",
            prescribedDurationMin = structure.totalMin,
            targets = PrescriptionTargets(rpe = StartToRunLadder.TARGET_RPE, primary = TargetKind.RPE),
            adjustment = PrescriptionAdjustment.NO_PLAN,
            rationale = buildString {
                append(
                    "Sem plano para hoje: o Começo prescreve caminhada-corrida, " +
                        "com esforço conversável, em vez de corrida contínua. Sem ritmo nem FC " +
                        "prescritos.",
                )
                if (heatWalk) {
                    append(
                        " Calor informado no check-in: hoje é caminhada. " +
                            "Prefira sombra ou o início do dia e beba água.",
                    )
                }
                if (painReasons.isNotEmpty()) {
                    append(" Motivo: ${painReasons.joinToString("; ")}. Hoje é caminhada-corrida reduzida.")
                }
            },
            ruleIds = (
                listOf("R-START-01", "R-START-03", "R-PRESC-03", "R-PLAN-07") +
                    painRules(painReduced)
                ).distinct(),
            evidenceIds = (
                listOf("EV-ACSM-2018", "EV-OOMS-2013", "EV-ELY-2007") +
                    painEvidence(painReduced)
                ).distinct(),
            confidence = DataConfidence.LOW,
            engineVersion = PrescriptionPolicy.ENGINE_VERSION,
            inputsHash = inputsHash(input),
            structure = structure,
            appliedHeat = input.heatSignal.takeIf { heatWalk },
        )
    }

    private fun noPlanTargetsNote(type: WorkoutType, pace: PaceTarget?, heartRate: HeartRateTarget?): String = when {
        type == WorkoutType.REST -> "Hoje não há treino nem alvo de ritmo ou FC."
        pace == null && heartRate == null -> "Hoje você corre pelo esforço, sem alvo de ritmo nem FC."
        else -> "Os alvos de ritmo e FC de hoje vêm da sua calibração, não de um plano."
    }

    private fun noPlanRest(input: DailyPrescriptionInput): DailyPrescription = DailyPrescription(
        date = input.date,
        plannedSessionId = null,
        plannedType = null,
        plannedTitle = null,
        plannedDurationMin = null,
        prescribedType = WorkoutType.REST,
        title = "Descanso",
        prescribedDurationMin = null,
        targets = PrescriptionTargets(primary = TargetKind.RPE),
        adjustment = PrescriptionAdjustment.NO_PLAN,
        rationale = "Sem plano e sem disponibilidade mínima para o Começo: hoje é descanso.",
        ruleIds = listOf("R-START-01", "R-PRESC-03"),
        evidenceIds = listOf("EV-ACSM-2018"),
        confidence = DataConfidence.LOW,
        engineVersion = PrescriptionPolicy.ENGINE_VERSION,
        inputsHash = inputsHash(input),
    )

    /**
     * A taper/race-window day with no planned session is rest, not an extra easy
     * run. The weekly plan already carries the reduced volume; adding a full
     * 60-min fallback would erase the taper (SPORTS_SCIENCE §8.6, ADR 0030).
     * The copy leaves the choice open to a short easy run without prescribing it.
     */
    private fun noPlanTaperRest(input: DailyPrescriptionInput, race: RacePlan): DailyPrescription {
        val days = race.daysTo(input.date)
        val rationale = when {
            days == 0L -> "Prova hoje: sem treino comum no plano."

            days == 1L -> "Véspera da prova: descanso. O plano não inclui treino hoje."

            else ->
                "Sem plano para hoje: semana de prova em $days dias. " +
                    "O plano desta semana já está montado; descansar ajuda a chegar inteiro na prova. " +
                    "Se quiser correr, mantenha leve e curto, sem treino forte."
        }
        return DailyPrescription(
            date = input.date,
            plannedSessionId = null,
            plannedType = null,
            plannedTitle = null,
            plannedDurationMin = null,
            prescribedType = WorkoutType.REST,
            title = "Descanso",
            prescribedDurationMin = null,
            targets = PrescriptionTargets(primary = TargetKind.RPE),
            adjustment = PrescriptionAdjustment.NO_PLAN,
            rationale = rationale,
            ruleIds = listOf("R-PLAN-05", "R-PLAN-10", "R-PRESC-03"),
            evidenceIds = listOf("EV-BOSQUET-2007", "EV-MUJIKA-2003"),
            confidence = DataConfidence.LOW,
            engineVersion = PrescriptionPolicy.ENGINE_VERSION,
            inputsHash = inputsHash(input),
        )
    }

    private fun build(
        input: DailyPrescriptionInput,
        planned: PlannedSession?,
        type: WorkoutType,
        title: String,
        durationMin: Int?,
        targets: PrescriptionTargets,
        adjustment: PrescriptionAdjustment,
        rationale: String,
        rules: List<String>,
        evidence: List<String>,
        confidence: DataConfidence,
        gate: QualityEligibility? = null,
    ): DailyPrescription {
        val previousProblem = input.profile.recentRunningProblem == true && type != WorkoutType.REST
        val finalRationale = rationale + heatHint(input, targets, adjustment) +
            previousProblemHint(type, previousProblem)
        val heatRules = if (input.heatLevel == HeatLevel.HOT) {
            buildList {
                add("R-PLAN-07")
                if (input.profile.treadmillAccess) add("R-PLAN-08")
            }
        } else {
            emptyList()
        }
        val heatEvidence = if (input.heatLevel == HeatLevel.HOT) listOf("EV-ELY-2007") else emptyList()
        return DailyPrescription(
            date = input.date,
            plannedSessionId = input.plannedSessionId,
            plannedType = planned?.type,
            plannedTitle = planned?.title,
            plannedDurationMin = planned?.durationMin,
            prescribedType = type,
            title = title,
            prescribedDurationMin = durationMin,
            targets = targets,
            adjustment = adjustment,
            rationale = finalRationale,
            ruleIds = (
                rules + heatRules + "R-PRESC-03" + targetRules(targets) +
                    if (previousProblem) listOf("R-SAFE-04") else emptyList<String>()
                ).distinct(),
            evidenceIds = (
                evidence + heatEvidence + targetEvidence(targets) +
                    if (previousProblem) listOf("EV-LINDMAN-2025") else emptyList<String>()
                ).distinct(),
            confidence = confidence,
            engineVersion = PrescriptionPolicy.ENGINE_VERSION,
            inputsHash = inputsHash(input),
            qualityBlockReason = gate?.reason,
            decisionDetail = gate?.detail,
            unlockHint = gate?.unlockHint,
            appliedHeat = input.heatSignal.takeIf {
                it.appliesHeat && adjustment != PrescriptionAdjustment.REST
            },
        )
    }

    /**
     * Fits the planned structure to the prescribed duration (ADR 0047 §2.1).
     * A duration that cannot hold warm-up and cool-down drops the shape
     * instead of promising more work than fits.
     */
    private fun fittedStructure(planned: PlannedSession?, durationMin: Int?): WorkoutStructure? {
        val structure = planned?.structure ?: return null
        if (durationMin == null) return null
        // ADR 0087: the Start ladder has its own fit (drop repetitions, never
        // shrink a 1-min run into 48 s). Standard structures keep the generic fit.
        structure.startToRunWeek?.let { week ->
            return StartToRunLadder.structure(week, durationMin)
        }
        return runCatching { structure.fittedTo(durationMin) }.getOrNull()
    }

    private fun plannedTargets(
        planned: PlannedSession,
        type: WorkoutType,
        input: DailyPrescriptionInput,
        durationMin: Int? = planned.durationMin,
    ): PrescriptionTargets {
        val base = if (planned.targets.isEmpty) {
            PrescriptionPolicy.targets(
                type = type,
                profile = input.profile,
                durationMin = durationMin,
                heat = HeatLevel.NONE,
                qualityKind = planned.qualityKind,
                structure = planned.structure,
            )
        } else {
            planned.targets
        }
        return base.withHeat(input.heatLevel).forDuration(durationMin)
    }

    private fun heatHint(
        input: DailyPrescriptionInput,
        targets: PrescriptionTargets,
        adjustment: PrescriptionAdjustment,
    ): String {
        if (input.heatLevel != HeatLevel.HOT) return ""
        if (adjustment == PrescriptionAdjustment.REST) return ""
        val percent = ((PrescriptionPolicy.HEAT_PACE_FACTOR - 1.0) * 100).roundToInt()
        val guide = if (targets.pace != null) {
            "ritmo alvo $percent% mais lento, sem mudar a FC"
        } else {
            "reduza o ritmo pelo esforço, sem mudar a FC"
        }
        val treadmill = if (input.profile.treadmillAccess) " A esteira também é válida hoje." else ""
        val origin = when (input.heatSignal.source) {
            HeatSource.FORECAST -> {
                val hour = runCatching {
                    Instant.ofEpochSecond(requireNotNull(input.heatSignal.validAtEpochSec))
                        .atZone(ZoneId.of(input.profile.timezone))
                        .hour
                }.getOrNull()
                if (hour != null) "Calor previsto (Open-Meteo, ${hour}h)" else "Calor previsto (Open-Meteo)"
            }

            HeatSource.SELF_REPORT -> "Calor informado no check-in"

            HeatSource.NONE -> "Calor"
        }
        return " $origin: $guide e use a FC como guia. " +
            "Prefira sombra ou o início do dia e beba água.$treadmill"
    }

    /**
     * ADR 0093/`R-SAFE-04`: a reported recent running problem is context for
     * the day only — caution copy, never a gate and never a numeric change.
     */
    private fun previousProblemHint(type: WorkoutType, applies: Boolean): String {
        if (!applies) return ""
        val walk = if (type == WorkoutType.EASY || type == WorkoutType.LONG) {
            " Em dia fácil/longo, a caminhada de baixo impacto é uma opção na mesma " +
                "duração, se você preferir."
        } else {
            ""
        }
        return " Contexto que você relatou: problema ou lesão de corrida nos últimos " +
            "3 meses — cautela hoje, sem aumentar além do prescrito.$walk"
    }

    private fun confidence(input: DailyPrescriptionInput, loadTrusted: Boolean): DataConfidence {
        val planConfidence = input.planConfidence ?: DataConfidence.MEDIUM
        var confidence = capped(input.readiness.confidence, planConfidence)
        if (input.heatLevel == HeatLevel.HOT) confidence = downgrade(confidence)
        if (!loadTrusted) confidence = downgrade(confidence)
        return confidence
    }

    /** ADR 0091: a finished day is history; its pain report never rewrites it. */
    private fun effectivePainLevel(input: DailyPrescriptionInput): PainTolerance {
        val planned = input.plannedSession
        val status = input.sessionStatus ?: planned?.status
        val finishedDay = planned != null && status != null && status != SessionStatus.PLANNED
        return if (finishedDay) PainTolerance.CLEAR else input.painTolerance
    }

    private fun painReasonsOf(input: DailyPrescriptionInput): List<String> {
        val reasons = PainToleranceEvaluator.reasons(
            painLevel0to10 = input.painLevel0to10,
            gaitAltered = input.gaitAltered,
            painWorseNextDay = input.painWorseNextDay,
        )
        if (reasons.isNotEmpty()) return reasons
        return when (effectivePainLevel(input)) {
            PainTolerance.REDUCED -> listOf("dor em um ponto que pede reduzir hoje")
            PainTolerance.REST -> listOf("sinal de dor que pede descanso hoje")
            PainTolerance.CLEAR -> emptyList()
        }
    }

    private fun painRules(triggered: Boolean): List<String> =
        if (triggered) listOf("R-START-02", "R-SAFE-01") else emptyList()

    private fun painEvidence(triggered: Boolean): List<String> = if (triggered) listOf("EV-SAW-2016") else emptyList()

    private fun safetyReasons(
        input: DailyPrescriptionInput,
        shortSleep: Boolean,
        negativeReadiness: Boolean,
        absenceOnly: Boolean,
        painReasons: List<String> = emptyList(),
    ): List<String> = buildList {
        if (shortSleep) add("sono abaixo de 6 h")
        if (negativeReadiness) add("prontidão moderada")
        if (absenceOnly) add("faltam dados de recuperação")
        addAll(painReasons)
    }

    private fun qualityReasons(
        loadState: LoadDataState,
        loadTrusted: Boolean,
        acwrHigh: Boolean,
        permitsQuality: Boolean,
        monotonyOk: Boolean,
        strainSpike: Boolean,
    ): List<String> = buildList {
        when (loadState) {
            LoadDataState.STALE -> add("dados de carga desatualizados")

            LoadDataState.INSUFFICIENT -> add("faltam dados de carga das últimas 4 semanas")

            // Subjective-only load (ADR 0039): the series is known, but it is
            // perceived effort, not an objective metric.
            LoadDataState.KNOWN -> if (!loadTrusted) add("carga recente vem do esforço percebido")
        }
        if (acwrHigh) add("sua carga subiu rápido")
        if (!acwrHigh && loadTrusted && !permitsQuality) {
            if (!monotonyOk) add("sua semana variou pouco")
            if (strainSpike) add("sua carga concentrou demais")
            if (monotonyOk && !strainSpike) add("sua carga recente não libera treino forte")
        }
    }

    private fun readinessRules(negativeReadiness: Boolean, shortSleep: Boolean): List<String> = buildList {
        if (negativeReadiness) add("R-READY-03")
        if (shortSleep) add("R-READY-04")
    }

    private fun readinessEvidence(shortSleep: Boolean, negativeReadiness: Boolean): List<String> = buildList {
        if (negativeReadiness || shortSleep) add("EV-SAW-2016")
    }

    /** ADR 0037: recovery is a product convention, never a physiological claim. */
    private fun recoveryRules(active: Boolean): List<String> = if (active) listOf("R-RACE-04") else emptyList()

    private fun targetRules(targets: PrescriptionTargets): List<String> = buildList {
        if (targets.pace != null || targets.heartRate != null) add("R-ZONE-01")
        if (targets.pace == null && targets.heartRate == null && targets.rpe != null) add("R-CAL-02")
    }

    private fun targetEvidence(targets: PrescriptionTargets): List<String> = buildList {
        if (targets.pace != null || targets.heartRate != null) add("EV-DANIELS-2014")
        if (targets.pace == null && targets.heartRate == null && targets.rpe != null) add("EV-FRIEL-2018")
    }

    private fun baseRules(planned: PlannedSession?): MutableList<String> =
        (planned?.ruleIds.orEmpty() + "R-ZONE-01").distinct().toMutableList()

    private fun baseEvidence(planned: PlannedSession?): MutableList<String> =
        (planned?.evidenceIds.orEmpty() + listOf("EV-SEILER-2010", "EV-DANIELS-2014"))
            .distinct()
            .toMutableList()

    private fun reducedDuration(planned: Int?, factor: Double): Int? {
        if (planned == null) return null
        val floor = PrescriptionPolicy.MIN_EASY_MINUTES
        val target = (planned * factor).roundToInt()
        return minOf(planned, maxOf(floor, target))
    }

    private fun capped(confidence: DataConfidence, cap: DataConfidence): DataConfidence {
        val rank = mapOf(DataConfidence.LOW to 0, DataConfidence.MEDIUM to 1, DataConfidence.HIGH to 2)
        return if (rank.getValue(confidence) <= rank.getValue(cap)) confidence else cap
    }

    private fun downgrade(confidence: DataConfidence): DataConfidence = when (confidence) {
        DataConfidence.HIGH -> DataConfidence.MEDIUM
        DataConfidence.MEDIUM, DataConfidence.LOW -> DataConfidence.LOW
    }

    private fun inputsHash(input: DailyPrescriptionInput): String = DailyPrescriptionHash.of(input)

    private companion object {
        const val EASY_REDUCED_TITLE = "Rodagem leve"
        const val RECOVERY_REDUCED_TITLE = "Recuperação: fácil e curto"
        const val SECONDS_PER_MINUTE = 60
        const val LOW_IMPACT_WALK_RPE = 3
        const val LOW_IMPACT_RULE_ID = "R-PLAN-16"
        val LOW_IMPACT_EVIDENCE_IDS = listOf("EV-ACSM-2018", "EV-VANHOOREN-2020")
    }
}
