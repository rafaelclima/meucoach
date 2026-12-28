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
 * [repetitions] is `null` for a single continuous block. [workSec] is always the
 * duration of one repetition (or of the whole continuous block). [recoverySec]
 * is the easy interval after a repetition and is counted after every one of
 * them, including the last, so the estimate never undercounts the time the
 * session needs.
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
) {
    init {
        require(repetitions == null || repetitions > 0) { "Block repetitions must be positive" }
        require(workSec != null && workSec > 0) { "Block work duration must be positive" }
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
            val work = workSec?.toLong() ?: 0L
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
}

/**
 * Executable prescription of a session (ADR 0047 §2.1, PRD §5.3).
 *
 * The invariant is what protects the athlete from an impossible session:
 * warm-up + blocks + recoveries + cool-down never exceed [totalMin]. The
 * structure carries no pace and no clock; targets are labels resolved by the
 * briefing and the targets of the prescription.
 */
data class WorkoutStructure(
    val version: Int = 1,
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
            add(WorkoutStep(label = describeBlock(block), durationSec = block.plannedSeconds.toInt()))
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

    private fun describeBlock(block: WorkoutBlock): String {
        val work = requireNotNull(block.workSec) { "Block work duration must be positive" }
        val repetitions = block.repetitions
        val recoveryVerb = if (block.recoveryKind == BlockKind.WALK) "caminhada" else "recuperação"
        val recovery = block.recoverySec?.let {
            ", com ${durationLabel(it)} de $recoveryVerb após cada um"
        } ?: ""
        val target = block.target?.let(::targetPhrase)
        return when (block.kind) {
            BlockKind.STRIDES ->
                "Faça ${repetitions ?: 1} × ${durationLabel(work)} rápidos e soltos, sem tensão$recovery."

            BlockKind.RACE_PACE ->
                "Faça ${repetitions ?: 1} × ${durationLabel(work)} no " +
                    "${target ?: "pace de prova"}$recovery."

            BlockKind.WORK -> if (repetitions != null) {
                val running = if (block.recoveryKind == BlockKind.WALK) " correndo" else ""
                "Faça $repetitions × ${durationLabel(work)}$running" +
                    "${target?.let { " em $it" } ?: ""}$recovery."
            } else {
                "Corra ${durationLabel(work)}${target?.let { " em $it" } ?: ""}."
            }

            BlockKind.RECOVERY -> "Corra ${durationLabel(work)} em ritmo leve."

            BlockKind.WALK -> "Caminhe ${durationLabel(work)} em ritmo leve."
        }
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
