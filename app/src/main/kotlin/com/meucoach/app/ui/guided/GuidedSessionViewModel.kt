package com.meucoach.app.ui.guided

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.meucoach.app.application.CompleteSession
import com.meucoach.app.application.CompleteSessionRequest
import com.meucoach.app.application.CompleteSessionResult
import com.meucoach.app.application.GradeWorkoutUseCase
import com.meucoach.app.time.TimeProvider
import com.meucoach.core.data.guided.GuidedPauseInterval
import com.meucoach.core.data.guided.GuidedPhase
import com.meucoach.core.data.guided.GuidedSessionState
import com.meucoach.core.data.guided.GuidedSessionStore
import com.meucoach.core.domain.feedback.WorkoutFeedback
import com.meucoach.core.domain.prescription.SessionCompletionRules
import com.meucoach.core.domain.prescription.WorkoutStep
import com.meucoach.core.model.ActivityModality
import com.meucoach.core.model.CompletionEvidence
import com.meucoach.core.model.ExecutionPause
import com.meucoach.core.model.SessionExecution
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Instant
import java.time.LocalDate
import javax.inject.Inject

/** UI state of the guided player (ADR 0100 §2). */
sealed interface GuidedUiState {
    /** No guided session in progress. */
    data object Idle : GuidedUiState

    /**
     * A guided session is in progress. [currentStepIndex] is derived from
     * [netElapsedSec] against the accumulated step durations on every tick —
     * it is never persisted as truth. [errorMessage] carries the last honest
     * refusal (concurrent start, rejected finish) without losing the session.
     */
    data class Active(
        val snapshot: GuidedSessionState,
        val steps: List<WorkoutStep>,
        val currentStepIndex: Int,
        val netElapsedSec: Int,
        val stepElapsedSec: Int,
        val stepRemainingSec: Int,
        val phase: GuidedPhase,
        val errorMessage: String? = null,
    ) : GuidedUiState

    /**
     * The session was concluded as GUIDED; [execution] is the persisted row.
     * [celebration] is the one-shot adherence grade armed right after the
     * completion (ADR 0111); null keeps the plain exit to Hoje untouched.
     */
    data class Finished(
        val execution: SessionExecution,
        val warning: String? = null,
        val celebration: WorkoutFeedback? = null,
    ) : GuidedUiState
}

/** Position of the net elapsed time inside the step sequence. */
data class GuidedStepPosition(val index: Int, val elapsedSec: Int, val remainingSec: Int)

/**
 * Pure guided-session transitions (ADR 0100 §2.1/§2.5). Every function takes
 * the persisted instants and an explicit `now`, so the ticker, the restore
 * path and the tests all derive the same answers — the UI never accumulates
 * ticks as truth.
 */
object GuidedSessionMachine {

    /** Pauses with the open one (if any) closed at [now], as domain pauses. */
    fun closedPauses(state: GuidedSessionState, now: Instant): List<ExecutionPause> = state.pauses.map { interval ->
        val startedAt = Instant.ofEpochMilli(interval.startedAtEpochMs)
        val endedAt = interval.endedAtEpochMs?.let { Instant.ofEpochMilli(it) } ?: now
        ExecutionPause(
            startedAt = startedAt,
            endedAt = if (endedAt.isBefore(startedAt)) startedAt else endedAt,
        )
    }

    /**
     * Net seconds of [state] at [now] via the domain rule (ADR 0100 §2.5):
     * wall time minus every pause, the open pause growing with [now] while
     * PAUSED so the net freezes. Incoherent instants (clock moved backwards)
     * read as zero, never as a guessed duration.
     */
    fun netElapsedSec(state: GuidedSessionState, now: Instant): Int {
        val net = SessionCompletionRules.guidedNetDurationSec(
            startedAt = Instant.ofEpochMilli(state.startedAtEpochMs),
            endedAt = now,
            pauses = closedPauses(state, now),
            declaredNetDurationMin = null,
        )
        return net?.coerceAtLeast(0) ?: 0
    }

    /** Step holding [netElapsedSec] by accumulated durations; past the end stays on the last step. */
    fun stepPosition(steps: List<WorkoutStep>, netElapsedSec: Int): GuidedStepPosition {
        require(steps.isNotEmpty()) { "Guided steps must not be empty" }
        var remaining = netElapsedSec.coerceAtLeast(0)
        steps.forEachIndexed { index, step ->
            if (remaining < step.durationSec) {
                return GuidedStepPosition(
                    index = index,
                    elapsedSec = remaining,
                    remainingSec = step.durationSec - remaining,
                )
            }
            remaining -= step.durationSec
        }
        val last = steps.last()
        return GuidedStepPosition(
            index = steps.lastIndex,
            elapsedSec = last.durationSec,
            remainingSec = 0,
        )
    }

    /** Opens a pause at [now]; a no-op outside RUNNING. */
    fun pause(state: GuidedSessionState, now: Instant): GuidedSessionState {
        if (state.phase != GuidedPhase.RUNNING) return state
        val nowMs = now.toEpochMilli()
        return state.copy(
            phase = GuidedPhase.PAUSED,
            pauses = state.pauses + GuidedPauseInterval(
                startedAtEpochMs = nowMs,
                endedAtEpochMs = null,
            ),
            updatedAtEpochMs = nowMs,
        )
    }

    /** Closes the open pause at [now]; a no-op outside PAUSED. */
    fun resume(state: GuidedSessionState, now: Instant): GuidedSessionState {
        if (state.phase != GuidedPhase.PAUSED) return state
        val nowMs = now.toEpochMilli()
        val pauses = state.pauses.mapIndexed { index, interval ->
            if (index == state.pauses.lastIndex && interval.endedAtEpochMs == null) {
                interval.copy(endedAtEpochMs = maxOf(nowMs, interval.startedAtEpochMs))
            } else {
                interval
            }
        }
        return state.copy(
            phase = GuidedPhase.RUNNING,
            pauses = pauses,
            updatedAtEpochMs = nowMs,
        )
    }

    /**
     * State to resume in [now] after process death. A session saved RUNNING
     * becomes PAUSED with an open pause starting at the last persisted
     * update, so the dead time [updatedAt, now) never counts as running. A
     * session saved PAUSED already carries that open pause covering the dead
     * time; it is kept (a fresh one opens at [now] only if none is open).
     */
    fun restored(state: GuidedSessionState, now: Instant): GuidedSessionState {
        val nowMs = now.toEpochMilli()
        val lastPause = state.pauses.lastOrNull()
        val hasOpenPause = lastPause != null && lastPause.endedAtEpochMs == null
        return when (state.phase) {
            GuidedPhase.RUNNING -> {
                val pauseStart = minOf(state.updatedAtEpochMs, nowMs)
                val pauses = if (hasOpenPause) {
                    state.pauses
                } else {
                    state.pauses + GuidedPauseInterval(
                        startedAtEpochMs = pauseStart,
                        endedAtEpochMs = null,
                    )
                }
                state.copy(
                    phase = GuidedPhase.PAUSED,
                    pauses = pauses,
                    updatedAtEpochMs = nowMs,
                )
            }

            GuidedPhase.PAUSED -> {
                val pauses = if (hasOpenPause) {
                    state.pauses
                } else {
                    state.pauses + GuidedPauseInterval(
                        startedAtEpochMs = nowMs,
                        endedAtEpochMs = null,
                    )
                }
                state.copy(pauses = pauses, updatedAtEpochMs = nowMs)
            }
        }
    }
}

/**
 * Guided session player state holder (ADR 0100 §2). Owns the single
 * in-progress session: start/pause/resume/finish/cancel plus a ticker that
 * re-derives the net elapsed time and the current step from the persisted
 * instants via [GuidedSessionMachine]. On creation it restores the persisted
 * session (see [GuidedSessionMachine.restored]): dead time never counts.
 *
 * [finish] is the only path that concludes the planned session, always
 * through `CompleteSession` with GUIDED evidence; a refusal keeps the
 * session Active with the refusal as [GuidedUiState.Active.errorMessage].
 * [cancel] discards the in-progress state without creating any execution.
 */
@HiltViewModel
class GuidedSessionViewModel @Inject constructor(
    private val store: GuidedSessionStore,
    private val completeSession: CompleteSession,
    private val timeProvider: TimeProvider,
    private val cueVibrator: GuidedCueVibrator,
    private val foregroundController: GuidedForegroundController,
    private val gradeWorkout: GradeWorkoutUseCase? = null,
) : ViewModel() {

    private val _uiState = MutableStateFlow<GuidedUiState>(GuidedUiState.Idle)

    /** Player state for the guided screen (G3). */
    val uiState: StateFlow<GuidedUiState> = _uiState.asStateFlow()

    private val mutex = Mutex()
    private var snapshot: GuidedSessionState? = null
    private var lastError: String? = null
    private var ticker: Job? = null
    private var lastStepIndex: Int? = null
    private var foregroundStarted = false
    private var lastNotifiedPhase: GuidedPhase? = null

    /** Ticker period; overridable by tests in the same module. */
    internal var tickIntervalMs: Long = TICK_INTERVAL_MS

    init {
        viewModelScope.launch { restore() }
    }

    /**
     * Starts the guided session for [plannedSessionId] at the current time.
     * An empty [steps] list degrades to a single total-duration step of
     * [totalDurationMin] minutes (ADR 0100 §2.2: no structure, no invented
     * blocks). Starting a different session while one is in progress is
     * refused honestly — the current session is kept and the refusal rides
     * [GuidedUiState.Active.errorMessage]; starting the same session again
     * reuses the persisted state untouched.
     */
    fun start(
        plannedSessionId: String,
        date: LocalDate,
        steps: List<WorkoutStep>,
        modality: ActivityModality,
        totalDurationMin: Int,
    ) {
        viewModelScope.launch {
            mutex.withLock {
                val now = timeProvider.now()
                val existing = store.load() ?: snapshot
                if (existing != null) {
                    snapshot = existing
                    if (existing.plannedSessionId != plannedSessionId) {
                        lastError = "Já há uma sessão guiada em andamento. " +
                            "Encerre ou cancele antes de iniciar outra."
                    } else {
                        lastError = null
                    }
                    publishActive(existing, now)
                    startTicker()
                    return@withLock
                }
                val effectiveSteps = steps.ifEmpty {
                    if (totalDurationMin > 0) {
                        listOf(
                            WorkoutStep(
                                label = SINGLE_STEP_LABEL,
                                durationSec = totalDurationMin * SECONDS_PER_MINUTE,
                            ),
                        )
                    } else {
                        emptyList()
                    }
                }
                if (effectiveSteps.isEmpty()) return@withLock
                val started = GuidedSessionState(
                    plannedSessionId = plannedSessionId,
                    date = date,
                    startedAtEpochMs = now.toEpochMilli(),
                    pauses = emptyList(),
                    phase = GuidedPhase.RUNNING,
                    modality = modality,
                    updatedAtEpochMs = now.toEpochMilli(),
                    steps = effectiveSteps,
                    totalDurationMin = if (totalDurationMin > 0) {
                        totalDurationMin
                    } else {
                        effectiveSteps.sumOf { it.durationSec } / SECONDS_PER_MINUTE
                    },
                )
                store.save(started)
                snapshot = started
                lastError = null
                publishActive(started, now)
                startTicker()
            }
        }
    }

    /** Freezes the net elapsed time; persisted at the transition instant. */
    fun pause() {
        viewModelScope.launch {
            mutex.withLock {
                val state = snapshot ?: return@withLock
                if (state.phase != GuidedPhase.RUNNING) return@withLock
                val now = timeProvider.now()
                val paused = GuidedSessionMachine.pause(state, now)
                store.save(paused)
                snapshot = paused
                lastError = null
                publishActive(paused, now)
            }
        }
    }

    /** Resumes from the open pause; persisted at the transition instant. */
    fun resume() {
        viewModelScope.launch {
            mutex.withLock {
                val state = snapshot ?: return@withLock
                if (state.phase != GuidedPhase.PAUSED) return@withLock
                val now = timeProvider.now()
                val resumed = GuidedSessionMachine.resume(state, now)
                store.save(resumed)
                snapshot = resumed
                lastError = null
                publishActive(resumed, now)
            }
        }
    }

    /**
     * Persists the haptic-cues preference (ADR 0100 §2.3). A configuration
     * transition only: instants, pauses and ticking are untouched, so the
     * net elapsed time derives exactly as before.
     */
    fun setCuesEnabled(enabled: Boolean) {
        viewModelScope.launch {
            mutex.withLock {
                val state = snapshot ?: return@withLock
                if (state.cuesEnabled == enabled) return@withLock
                val updated = state.copy(cuesEnabled = enabled)
                store.save(updated)
                snapshot = updated
                publishActive(updated, timeProvider.now())
            }
        }
    }

    /**
     * Concludes the session through `CompleteSession` with GUIDED evidence:
     * net duration from the persisted instants minus pauses, the open pause
     * closed at now. Success clears the store and lands on
     * [GuidedUiState.Finished]; any refusal (including a day closed as
     * rest/illness) keeps the session Active with the refusal message.
     */
    fun finish(rpe: Int) {
        viewModelScope.launch {
            mutex.withLock {
                val state = snapshot ?: return@withLock
                val now = timeProvider.now()
                val pauses = GuidedSessionMachine.closedPauses(state, now)
                val startedAt = Instant.ofEpochMilli(state.startedAtEpochMs)
                val netSec = SessionCompletionRules.guidedNetDurationSec(
                    startedAt = startedAt,
                    endedAt = now,
                    pauses = pauses,
                    declaredNetDurationMin = null,
                )
                if (netSec == null || netSec <= 0) {
                    lastError = "A sessão guiada ainda não tem tempo líquido suficiente para encerrar."
                    publishActive(state, now)
                    return@withLock
                }
                stopTicker()
                val result = completeSession(
                    CompleteSessionRequest(
                        date = state.date,
                        today = timeProvider.currentDate(),
                        evidence = CompletionEvidence.GUIDED,
                        durationMin = ((netSec + SECONDS_PER_MINUTE / 2) / SECONDS_PER_MINUTE)
                            .coerceAtLeast(1),
                        rpe = rpe,
                        modality = state.modality,
                        guidedStartedAt = startedAt,
                        guidedEndedAt = now,
                        guidedPauses = pauses,
                    ),
                )
                when (result) {
                    is CompleteSessionResult.Completed -> {
                        store.clear()
                        snapshot = null
                        lastError = null
                        if (state.cuesEnabled) cueVibrator.pulse()
                        stopForeground()
                        lastStepIndex = null
                        // The execution is already persisted; the celebration
                        // grade is a read-only follow-up and never blocks or
                        // reverts it (ADR 0111, same pattern as Hoje). Only a
                        // starred grade celebrates; any failure degrades to
                        // the plain exit, byte-identical to before.
                        val celebration = gradeWorkout?.let { grader ->
                            runCatching { grader.forSession(state.date) }.getOrNull()
                        }?.takeIf { it.stars != null }
                        _uiState.value = GuidedUiState.Finished(
                            execution = result.execution,
                            warning = result.warning,
                            celebration = celebration,
                        )
                    }

                    is CompleteSessionResult.Rejected -> {
                        lastError = result.message
                        publishActive(state, now)
                        startTicker()
                    }

                    is CompleteSessionResult.Closed -> {
                        lastError = result.message
                        publishActive(state, now)
                        startTicker()
                    }
                }
            }
        }
    }

    /** Discards the in-progress session; creates no execution. */
    fun cancel() {
        viewModelScope.launch {
            mutex.withLock {
                store.clear()
                snapshot = null
                lastError = null
                stopTicker()
                stopForeground()
                lastStepIndex = null
                _uiState.value = GuidedUiState.Idle
            }
        }
    }

    override fun onCleared() {
        // The player destination is gone: the keep-alive must not outlive
        // the UI. The persisted session survives any later restore.
        stopForeground()
        super.onCleared()
    }

    private suspend fun restore() {
        mutex.withLock {
            val loaded = store.load() ?: return@withLock
            val now = timeProvider.now()
            val normalized = if (loaded.steps.isEmpty()) {
                loaded.copy(
                    steps = listOf(
                        WorkoutStep(
                            label = SINGLE_STEP_LABEL,
                            durationSec = loaded.totalDurationMin * SECONDS_PER_MINUTE,
                        ),
                    ),
                )
            } else {
                loaded
            }
            val restored = GuidedSessionMachine.restored(normalized, now)
            store.save(restored)
            snapshot = restored
            lastError = null
            publishActive(restored, now)
            startTicker()
        }
    }

    private fun publishActive(state: GuidedSessionState, now: Instant) {
        val netSec = GuidedSessionMachine.netElapsedSec(state, now)
        val position = GuidedSessionMachine.stepPosition(state.steps, netSec)
        // The first publish (start/restore) only sets the baseline: a cue
        // fires when a later tick — or a transition publish — lands on a
        // different step than the previous one.
        val stepChanged = lastStepIndex != null && lastStepIndex != position.index
        if (stepChanged && state.cuesEnabled) cueVibrator.pulse()
        lastStepIndex = position.index
        _uiState.value = GuidedUiState.Active(
            snapshot = state,
            steps = state.steps,
            currentStepIndex = position.index,
            netElapsedSec = netSec,
            stepElapsedSec = position.elapsedSec,
            stepRemainingSec = position.remainingSec,
            phase = state.phase,
            errorMessage = lastError,
        )
        syncForeground(state, position.index, stepChanged)
    }

    /**
     * Foreground keep-alive lifecycle (ADR 0100 gate A3): started on the
     * first RUNNING publish (the player's own start/resume, always with the
     * UI in the foreground), refreshed with the new step label on every
     * step turn or phase change, and stopped on finish/cancel/clear. A
     * restored PAUSED session does not start it until the user resumes.
     */
    private fun syncForeground(state: GuidedSessionState, stepIndex: Int, stepChanged: Boolean) {
        val title = if (state.phase == GuidedPhase.RUNNING) TITLE_RUNNING else TITLE_PAUSED
        val stepLabel = state.steps.getOrNull(stepIndex)?.label ?: SINGLE_STEP_LABEL
        val text = "$stepLabel · Passo ${stepIndex + 1} de ${state.steps.size}"
        if (!foregroundStarted) {
            if (state.phase == GuidedPhase.RUNNING) {
                foregroundController.start(title, text)
                foregroundStarted = true
                lastNotifiedPhase = state.phase
            }
            return
        }
        if (stepChanged || lastNotifiedPhase != state.phase) {
            foregroundController.update(title, text)
            lastNotifiedPhase = state.phase
        }
    }

    private fun stopForeground() {
        if (!foregroundStarted) return
        foregroundController.stop()
        foregroundStarted = false
        lastNotifiedPhase = null
    }

    private fun startTicker() {
        if (ticker?.isActive == true) return
        ticker = viewModelScope.launch {
            while (isActive) {
                delay(tickIntervalMs)
                val state = snapshot ?: continue
                publishActive(state, timeProvider.now())
            }
        }
    }

    private fun stopTicker() {
        ticker?.cancel()
        ticker = null
    }

    private companion object {
        const val TICK_INTERVAL_MS = 500L
        const val SECONDS_PER_MINUTE = 60
        const val SINGLE_STEP_LABEL = "Sessão completa"
        const val TITLE_RUNNING = "Sessão guiada em andamento"
        const val TITLE_PAUSED = "Sessão guiada pausada"
    }
}
