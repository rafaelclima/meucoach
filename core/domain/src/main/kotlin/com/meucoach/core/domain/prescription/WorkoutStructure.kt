package com.meucoach.core.domain.prescription

/** Kind of executable block inside a workout structure (ADR 0047 §2.1, ADR 0087). */
enum class BlockKind {
    WORK,
    RECOVERY,
    STRIDES,
    RACE_PACE,

    /** Walking block of the Start phase; never a quality stimulus. */
    WALK,
}

/**
 * One executable block of a session (ADR 0047 §2.1).
 *
 * [repetitions] is `null` for a single continuous block. Exactly one of
 * [workSec] (duration of one repetition, or of the whole continuous block)
 * and [workDistanceM] (meters of one repetition, WORK/RACE_PACE only, ADR
 * 0113) is present; a distance block also carries [workEstSec], the planning
 * estimate of its seconds per repetition. [recoverySec] is the easy interval
 * after a repetition and is counted after every one of them, including the
 * last, so the estimate never undercounts the time the session needs.
 *
 * A [BlockKind.RECOVERY] block is a standalone easy interval; it cannot nest
 * repetitions nor another recovery.
 */
data class WorkoutBlock(
    val kind: BlockKind,
    val repetitions: Int? = null,
    val workSec: Int? = null,
    val recoverySec: Int? = null,
    /**
     * How the recovery interval is executed. `null` keeps the legacy easy-run
     * recovery; [BlockKind.WALK] is the walk-run recovery of the Start phase.
     */
    val recoveryKind: BlockKind? = null,
    val target: String? = null,
    val note: String? = null,
    /** Meters per repetition (ADR 0113); exclusive with [workSec]. */
    val workDistanceM: Int? = null,
    /** Planning estimate of one distance repetition, in seconds (ADR 0113). */
    val workEstSec: Int? = null,
) {
    init {
        require(repetitions == null || repetitions > 0) { "Block repetitions must be positive" }
        require((workSec != null) != (workDistanceM != null)) {
            "Block needs exactly one of work duration or work distance"
        }
        require(workSec == null || workSec > 0) { "Block work duration must be positive" }
        require(workDistanceM == null || workDistanceM > 0) { "Block work distance must be positive" }
        require((workDistanceM != null) == (workEstSec != null)) {
            "A distance block needs its planning estimate and a duration block forbids one"
        }
        require(workEstSec == null || workEstSec > 0) { "Block work estimate must be positive" }
        require(workDistanceM == null || kind == BlockKind.WORK || kind == BlockKind.RACE_PACE) {
            "Only work and race-pace blocks may carry a distance"
        }
        require(recoverySec == null || recoverySec > 0) { "Block recovery must be positive" }
        require(recoveryKind == null || recoverySec != null) {
            "A recovery kind requires a recovery duration"
        }
        require(kind != BlockKind.RECOVERY || repetitions == null) {
            "A recovery block is a single continuous block"
        }
        require(kind != BlockKind.RECOVERY || recoverySec == null) {
            "A recovery block cannot carry another recovery"
        }
        require(target == null || target.isNotBlank()) { "Block target must not be blank" }
        require(note == null || note.isNotBlank()) { "Block note must not be blank" }
    }

    /** Repetitions of [workSec]; a continuous block repeats once. */
    val effectiveRepetitions: Int get() = repetitions ?: 1

    /** Conservative time this block needs, including recovery after every repetition. */
    val plannedSeconds: Long
        get() {
            val work = (workSec ?: workEstSec)?.toLong() ?: 0L
            val recovery = recoverySec?.toLong() ?: 0L
            return effectiveRepetitions.toLong() * (work + recovery)
        }

    /**
     * Shrinks the block to [maxSeconds], preserving its kind and target.
     *
     * Repetition blocks lose repetitions first; a single repetition then loses
     * work/recovery time. Continuous blocks shrink their work time. One second
     * is the floor so a block is never emitted with a non-positive duration.
     */
    internal fun fittedTo(maxSeconds: Long): WorkoutBlock {
        if (plannedSeconds <= maxSeconds) return this
        if (workDistanceM != null) return fittedDistanceTo(maxSeconds)
        val work = requireNotNull(workSec) { "Block work duration must be positive" }
        val recovery = recoverySec?.toLong() ?: 0L
        val repetitions = repetitions
        if (repetitions == null) {
            return copy(workSec = maxSeconds.coerceIn(1L, work.toLong()).toInt())
        }
        val cycle = work.toLong() + recovery
        val fittedRepetitions = (maxSeconds / cycle).toInt().coerceIn(1, repetitions)
        if (fittedRepetitions > 1 || cycle <= maxSeconds) {
            return copy(repetitions = fittedRepetitions)
        }
        if (recovery == 0L) {
            return copy(repetitions = 1, workSec = maxSeconds.coerceIn(1L, work.toLong()).toInt())
        }
        val fittedRecovery = recovery.coerceIn(1L, (maxSeconds - 1).coerceAtLeast(1L))
        val fittedWork = (maxSeconds - fittedRecovery).coerceIn(1L, work.toLong()).toInt()
        return copy(
            repetitions = 1,
            workSec = fittedWork,
            recoverySec = fittedRecovery.toInt(),
        )
    }

    /**
     * Distance variant of [fittedTo]: repetitions fall first, then the
     * recovery of a single repetition — meters and their estimate never
     * shrink. A single repetition that cannot fit whole is rejected; the
     * caller degrades the session instead of cutting distance in silence.
     */
    private fun fittedDistanceTo(maxSeconds: Long): WorkoutBlock {
        val estimate = requireNotNull(workEstSec) { "Distance block needs its planning estimate" }.toLong()
        val recovery = recoverySec?.toLong() ?: 0L
        val cycle = estimate + recovery
        val repetitions = repetitions
        if (repetitions != null) {
            val fittedRepetitions = (maxSeconds / cycle).toInt().coerceIn(1, repetitions)
            if (fittedRepetitions > 1 || cycle <= maxSeconds) {
                return copy(repetitions = fittedRepetitions)
            }
        }
        require(estimate < maxSeconds) { "One distance repetition must fit the session duration" }
        val fittedRecovery = (maxSeconds - estimate).coerceIn(1L, recovery)
        return copy(
            repetitions = repetitions?.let { 1 },
            recoverySec = fittedRecovery.toInt(),
        )
    }
}

/**
 * Executable prescription of a session (ADR 0047 §2.1, PRD §5.3).
 *
 * The invariant is what protects the athlete from an impossible session:
 * warm-up + blocks + recoveries + cool-down never exceed [totalMin]. The
 * structure carries no target pace and no clock; targets are labels resolved
 * by the briefing and the targets of the prescription. Distance blocks
 * (ADR 0113) carry only the planning estimate used to fit the time budget.
 */
data class WorkoutStructure(
    val version: Int = 2,
    val warmupMin: Int,
    val blocks: List<WorkoutBlock>,
    val cooldownMin: Int,
    val totalMin: Int,
    /**
     * 1..12 marks a Start-phase week (ADR 0087); 0 is the optional walk-only
     * week. `null` means a standard session. It lives in the structure JSON so
     * no Room migration is needed in Phase A.
     */
    val startToRunWeek: Int? = null,
    /**
     * True when the day was explicitly swapped to a low-impact walk (ADR 0092):
     * a single [BlockKind.WALK] block, never a run stimulus. It lives in the
     * structure JSON like [startToRunWeek], so no Room migration is needed.
     */
    val lowImpact: Boolean = false,
) {
    init {
        require(version >= 1) { "Structure version must be positive" }
        require(warmupMin >= 0) { "Warm-up must not be negative" }
        require(cooldownMin >= 0) { "Cool-down must not be negative" }
        require(totalMin > 0) { "Structure total must be positive" }
        require(blocks.isNotEmpty()) { "Structure must have at least one block" }
        require(startToRunWeek == null || startToRunWeek in 0..12) {
            "Start week must be between 0 and 12"
        }
        require(!lowImpact || startToRunWeek == null) {
            "A low-impact walk is not a Start-phase session"
        }
        require(!lowImpact || blocks.all { it.kind == BlockKind.WALK }) {
            "A low-impact walk only carries walking blocks"
        }
        require(plannedSeconds <= totalMin.toLong() * SECONDS_PER_MINUTE) {
            "Workout must fit in $totalMin min (planned ${plannedSeconds}s)"
        }
    }

    /** True when this structure belongs to the Start phase (ADR 0087). */
    val isStartToRun: Boolean get() = startToRunWeek != null

    /** Warm-up + every block + cool-down, in seconds. */
    val plannedSeconds: Long
        get() = warmupMin.toLong() * SECONDS_PER_MINUTE +
            blocks.sumOf { it.plannedSeconds } +
            cooldownMin.toLong() * SECONDS_PER_MINUTE

    /** Rounded-up planned time; a partial minute still occupies the session. */
    val plannedMinutes: Int
        get() = ((plannedSeconds + SECONDS_PER_MINUTE - 1) / SECONDS_PER_MINUTE).toInt()

    /**
     * Fits the executable blocks into a real session duration (ADR 0047 §2.1).
     *
     * A longer session keeps the prescribed work and raises [totalMin]; the
     * spare time is easy running described by the plan copy. A shorter session
     * shrinks repetitions or a continuous block so the structure never promises
     * more than the athlete has time for. Warm-up and cool-down are fixed: a
     * duration that cannot hold them is invalid, not silently cut.
     */
    fun fittedTo(minutes: Int): WorkoutStructure {
        require(minutes > 0) { "Session duration must be positive" }
        val budget = minutes.toLong() * SECONDS_PER_MINUTE
        if (plannedSeconds <= budget) return copy(totalMin = minutes)
        val fixedSeconds = (warmupMin + cooldownMin).toLong() * SECONDS_PER_MINUTE
        require(fixedSeconds < budget) {
            "Warm-up and cool-down must fit in $minutes min"
        }
        return copy(blocks = fitBlocks(blocks, budget - fixedSeconds), totalMin = minutes)
    }

    private fun fitBlocks(source: List<WorkoutBlock>, budget: Long): List<WorkoutBlock> {
        require(budget >= source.size) { "Not enough time for every block" }
        val totalWeight = source.sumOf { it.plannedSeconds }.coerceAtLeast(1L)
        var remaining = budget
        return source.mapIndexed { index, block ->
            val left = source.size - index - 1
            val share = if (index == source.lastIndex) {
                remaining
            } else {
                budget * block.plannedSeconds / totalWeight
            }
            val fittedShare = share.coerceIn(1L, remaining - left)
            remaining -= fittedShare
            block.fittedTo(fittedShare)
        }
    }

    /**
     * Human-readable steps of the executable session (ADR 0047 §2.1, C4-19).
     *
     * Single source for the plan rationale and the day briefing: warm-up,
     * every block, cool-down and the remaining easy minutes. The list never
     * promises more than [totalMin] because [plannedSeconds] is bounded by
     * the invariant above.
     */
    fun steps(): List<String> = buildList {
        if (warmupMin > 0) {
            add("Aqueça $warmupMin min em ritmo leve.")
        }
        blocks.forEach { block -> add(describeBlock(block)) }
        if (cooldownMin > 0) {
            add("Termine com $cooldownMin min em ritmo leve.")
        }
        val remaining = totalMin - plannedMinutes
        if (remaining >= 1) {
            val verb = if (isStartToRun || lowImpact) "Caminhe" else "Complete"
            val suffix = " em ritmo leve."
            add("$verb os $remaining min restantes$suffix")
        }
    }

    /**
     * The same steps as [steps] with their planned durations (ADR 0100 §2.2),
     * so the guided player can turn blocks by accumulated time. Each block
     * occupies its conservative [WorkoutBlock.plannedSeconds]; the spare
     * minutes up to [totalMin] become a final easy step, exactly like [steps].
     * Distance blocks carry the estimated-time suffix and flag (ADR 0113).
     */
    fun timedSteps(): List<WorkoutStep> = buildList {
        if (warmupMin > 0) {
            add(
                WorkoutStep(
                    label = "Aqueça $warmupMin min em ritmo leve.",
                    durationSec = warmupMin * SECONDS_PER_MINUTE.toInt(),
                ),
            )
        }
        blocks.forEach { block ->
            add(
                WorkoutStep(
                    label = timedLabel(block),
                    durationSec = block.plannedSeconds.toInt(),
                    estimated = block.workDistanceM != null,
                ),
            )
        }
        if (cooldownMin > 0) {
            add(
                WorkoutStep(
                    label = "Termine com $cooldownMin min em ritmo leve.",
                    durationSec = cooldownMin * SECONDS_PER_MINUTE.toInt(),
                ),
            )
        }
        val remaining = totalMin - plannedMinutes
        if (remaining >= 1) {
            val verb = if (isStartToRun || lowImpact) "Caminhe" else "Complete"
            add(
                WorkoutStep(
                    label = "$verb os $remaining min restantes em ritmo leve.",
                    durationSec = remaining * SECONDS_PER_MINUTE.toInt(),
                ),
            )
        }
    }

    /**
     * The same steps as [steps] as structured descriptors, so the briefing
     * can render a repetition block as one group with a single
     * work/recovery cycle instead of a flat sentence. Top-level durations
     * mirror [timedSteps]: a group covers every repetition including the
     * recovery after the last one, and spare minutes become the final
     * [WorkoutStepKind.EASY_REMAINING] leaf.
     */
    fun stepDescriptors(): List<WorkoutStepDescriptor> = buildList {
        if (warmupMin > 0) {
            add(
                WorkoutStepDescriptor(
                    kind = WorkoutStepKind.WARMUP,
                    title = "Aquecimento",
                    detail = "Aqueça $warmupMin min em ritmo leve.",
                    durationSec = warmupMin * SECONDS_PER_MINUTE.toInt(),
                ),
            )
        }
        blocks.forEach { block -> add(stepDescriptorFor(block)) }
        if (cooldownMin > 0) {
            add(
                WorkoutStepDescriptor(
                    kind = WorkoutStepKind.COOLDOWN,
                    title = "Desaquecimento",
                    detail = "Termine com $cooldownMin min em ritmo leve.",
                    durationSec = cooldownMin * SECONDS_PER_MINUTE.toInt(),
                ),
            )
        }
        val remaining = totalMin - plannedMinutes
        if (remaining >= 1) {
            val verb = if (isStartToRun || lowImpact) "Caminhe" else "Complete"
            add(
                WorkoutStepDescriptor(
                    kind = WorkoutStepKind.EASY_REMAINING,
                    title = "Ritmo leve",
                    detail = "$verb os $remaining min restantes em ritmo leve.",
                    durationSec = remaining * SECONDS_PER_MINUTE.toInt(),
                ),
            )
        }
    }

    private fun stepDescriptorFor(block: WorkoutBlock): WorkoutStepDescriptor {
        val work = requireNotNull(block.workSec ?: block.workEstSec) {
            "Block work must carry duration or distance"
        }
        val repetitions = block.repetitions
        if (repetitions == null || repetitions == 1) {
            return WorkoutStepDescriptor(
                kind = stepKindOf(block.kind),
                title = blockTitle(block, isGroup = false),
                detail = describeBlock(block),
                durationSec = block.plannedSeconds.toInt(),
                verbalTarget = verbalTargetOf(block),
                note = block.note,
                distanceMeters = block.workDistanceM,
            )
        }
        val isWalkRecovery = block.recoveryKind == BlockKind.WALK
        val children = buildList {
            add(
                WorkoutStepDescriptor(
                    kind = stepKindOf(block.kind),
                    title = workChildTitle(block.kind),
                    detail = describeWorkOnce(block),
                    durationSec = work,
                    verbalTarget = verbalTargetOf(block),
                    distanceMeters = block.workDistanceM,
                ),
            )
            block.recoverySec?.let { recovery ->
                add(
                    WorkoutStepDescriptor(
                        kind = if (isWalkRecovery) WorkoutStepKind.WALK else WorkoutStepKind.RECOVERY,
                        title = if (isWalkRecovery) "Caminhada de recuperação" else "Recuperação",
                        detail = describeRecoveryOnce(recovery, isWalkRecovery),
                        durationSec = recovery,
                    ),
                )
            }
        }
        return WorkoutStepDescriptor(
            kind = stepKindOf(block.kind),
            title = blockTitle(block, isGroup = true),
            detail = describeBlock(block),
            durationSec = block.plannedSeconds.toInt(),
            repetitions = repetitions,
            children = children,
            note = block.note,
            distanceMeters = block.workDistanceM,
        )
    }

    private fun stepKindOf(kind: BlockKind): WorkoutStepKind = when (kind) {
        BlockKind.WORK -> WorkoutStepKind.WORK
        BlockKind.RECOVERY -> WorkoutStepKind.RECOVERY
        BlockKind.STRIDES -> WorkoutStepKind.STRIDES
        BlockKind.RACE_PACE -> WorkoutStepKind.RACE_PACE
        BlockKind.WALK -> WorkoutStepKind.WALK
    }

    private fun blockTitle(block: WorkoutBlock, isGroup: Boolean): String {
        if (isGroup) return "Repetir ${block.repetitions} vezes"
        return when (block.kind) {
            BlockKind.WORK -> "Corrida contínua"
            BlockKind.RECOVERY -> "Corrida leve"
            BlockKind.STRIDES -> "Acelerações curtas"
            BlockKind.RACE_PACE -> "Pace de prova"
            BlockKind.WALK -> "Caminhada"
        }
    }

    private fun workChildTitle(kind: BlockKind): String = when (kind) {
        BlockKind.WORK -> "Corrida"
        BlockKind.RECOVERY -> "Corrida leve"
        BlockKind.STRIDES -> "Acelerações curtas"
        BlockKind.RACE_PACE -> "Pace de prova"
        BlockKind.WALK -> "Caminhada"
    }

    private fun verbalTargetOf(block: WorkoutBlock): String? =
        if (block.kind == BlockKind.WORK || block.kind == BlockKind.RACE_PACE) {
            block.target?.let(::targetPhrase)
        } else {
            null
        }

    private fun describeWorkOnce(block: WorkoutBlock): String {
        val workLabel = workLabel(block)
        return when (block.kind) {
            BlockKind.STRIDES -> "$workLabel rápidos e soltos, sem tensão."

            BlockKind.RACE_PACE ->
                "Corra $workLabel no ${block.target?.let(::targetPhrase) ?: "ritmo de prova"}."

            BlockKind.WORK ->
                "Corra $workLabel${block.target?.let { " em ${targetPhrase(it)}" } ?: ""}."

            BlockKind.RECOVERY -> "Corra $workLabel em ritmo leve."

            BlockKind.WALK -> "Caminhe $workLabel em ritmo leve."
        }
    }

    private fun describeRecoveryOnce(recoverySec: Int, isWalk: Boolean): String = if (isWalk) {
        "Caminhe ${durationLabel(recoverySec)} em ritmo leve."
    } else {
        "Corra ${durationLabel(recoverySec)} em ritmo leve."
    }

    /** Guided-player label: distance blocks declare their estimated time (ADR 0113). */
    private fun timedLabel(block: WorkoutBlock): String {
        val label = describeBlock(block)
        return if (block.workDistanceM != null) {
            label.removeSuffix(".") + " (tempo estimado)."
        } else {
            label
        }
    }

    private fun describeBlock(block: WorkoutBlock): String {
        val workLabel = workLabel(block)
        val repetitions = block.repetitions
        val recoveryVerb = if (block.recoveryKind == BlockKind.WALK) "caminhada" else "recuperação"
        val recovery = block.recoverySec?.let {
            ", com ${durationLabel(it)} de $recoveryVerb após cada um"
        } ?: ""
        val target = block.target?.let(::targetPhrase)
        return when (block.kind) {
            BlockKind.STRIDES ->
                "Faça ${repetitions ?: 1} × $workLabel rápidos e soltos, sem tensão$recovery."

            BlockKind.RACE_PACE ->
                "Faça ${repetitions ?: 1} × $workLabel no " +
                    "${target ?: "ritmo de prova"}$recovery."

            BlockKind.WORK -> if (repetitions != null) {
                val running = if (block.recoveryKind == BlockKind.WALK) " correndo" else ""
                "Faça $repetitions × $workLabel$running" +
                    "${target?.let { " em $it" } ?: ""}$recovery."
            } else {
                "Corra $workLabel${target?.let { " em $it" } ?: ""}."
            }

            BlockKind.RECOVERY -> "Corra $workLabel em ritmo leve."

            BlockKind.WALK -> "Caminhe $workLabel em ritmo leve."
        }
    }

    private fun workLabel(block: WorkoutBlock): String {
        val distance = block.workDistanceM
        if (distance != null) return distanceLabel(distance)
        val work = requireNotNull(block.workSec) { "Block work duration must be positive" }
        return durationLabel(work)
    }

    private fun distanceLabel(meters: Int): String {
        if (meters < 1_000) return "$meters m"
        val kmText = String.format(java.util.Locale.US, "%.3f", meters / 1_000.0)
            .trimEnd('0')
            .trimEnd('.')
        return "${kmText.replace('.', ',')} km"
    }

    private fun durationLabel(seconds: Int): String {
        if (seconds < MINUTE_SECONDS) return "$seconds s"
        val minutes = seconds / MINUTE_SECONDS
        val rest = seconds % MINUTE_SECONDS
        return if (rest == 0) "$minutes min" else "$minutes min ${rest}s"
    }

    private fun targetPhrase(target: String): String = when {
        target.startsWith("RPE") -> "esforço ${target.removePrefix("RPE").trim()} de 10"
        target == "T" -> "ritmo forte sustentado"
        target == "I" -> "ritmo de intervalado"
        target == "GOAL_5K" -> "ritmo atual de 5 km"
        target == "GOAL_10K" -> "ritmo atual de 10 km"
        target == "GOAL_HALF" -> "ritmo atual de 21,1 km"
        target == "GOAL_MARATHON" -> "ritmo atual de 42,2 km"
        target.startsWith("GOAL_KM:") -> "ritmo atual de ${target.removePrefix("GOAL_KM:")} km"
        else -> target
    }

    private companion object {
        const val SECONDS_PER_MINUTE = 60L
        const val MINUTE_SECONDS = 60
    }
}
