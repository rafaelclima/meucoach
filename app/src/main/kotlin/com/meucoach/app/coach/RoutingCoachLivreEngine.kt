package com.meucoach.app.coach

import android.os.SystemClock
import android.util.Log
import com.meucoach.app.coach.litert.CoachLivreAnswerEngine
import com.meucoach.app.coach.litert.CoachLivreErrorKind
import com.meucoach.app.coach.litert.CoachLivreEvent
import com.meucoach.app.coach.litert.CoachLivreTurnRequest
import com.meucoach.core.domain.coach.chat.CoachToolLoopPolicy
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.FlowCollector
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Routing engine of the Coach Livre (CP-05a, ADR 0099 §2.3/DP-11/DP-16):
 * - [CoachLivreRoutingPreference.LOCAL] always answers with the local engine;
 *   the cloud provider is never invoked and no HTTP request exists.
 * - [CoachLivreRoutingPreference.AUTO] only tries the cloud when DP-16 cloud
 *   activation is explicitly granted and a cloud engine is configured;
 *   otherwise it behaves as LOCAL (safe default until CP-05b/CP-08).
 * - Fallback to the local engine happens only before any visible `TextDelta`
 *   (P0-1) and only for conservative cloud failures ([FALLBACK_ERROR_KINDS]):
 *   `MODEL_UNAVAILABLE`, `TIMEOUT` and `INFERENCE`. `CONTEXT_OVERFLOW`, `BUSY`
 *   and `Cancelled` never fall back; after the first `TextDelta`/`Done` a
 *   failure becomes a typed error/cancel without switching engines.
 * - The shared [CoachToolLoopPolicy.TOTAL_DEADLINE_MS] is split explicitly:
 *   the cloud attempt gets at most [CLOUD_ATTEMPT_SLICE_MS] and any local
 *   fallback only the remaining total time; both attempts are bounded by the
 *   same fake-clock-compatible deadline.
 * - One answer at a time ([Mutex] → `BUSY`); cancellation is forwarded to the
 *   active engine and interrupts fallback. `Done` is forwarded unchanged, so
 *   provenance always names the engine that actually answered.
 * - Logs are structural only (engine, fallback, typed reason, latency, status);
 *   question, answer, arguments, results, token and reasoning are never logged.
 */
class RoutingCoachLivreEngine(
    private val localEngine: CoachLivreAnswerEngine,
    private val cloudEngineProvider: () -> CoachLivreAnswerEngine?,
    private val routingStore: CoachLivreRoutingStore,
    private val localAvailability: CoachLivreLocalAvailabilityProbe,
    private val cloudActivation: CoachLivreCloudActivation = CoachLivreCloudActivation.Disabled,
    private val nowMillis: () -> Long = { SystemClock.elapsedRealtime() },
    private val cloudAttemptSliceMs: Long = CLOUD_ATTEMPT_SLICE_MS,
) : CoachLivreAnswerEngine {
    init {
        require(cloudAttemptSliceMs > 0L) { "cloudAttemptSliceMs must be positive" }
        require(cloudAttemptSliceMs <= CoachToolLoopPolicy.TOTAL_DEADLINE_MS) {
            "cloudAttemptSliceMs must not exceed the shared Coach loop deadline"
        }
    }

    private val inference = Mutex()

    @Volatile
    private var cancelRequested = false

    @Volatile
    private var activeEngine: CoachLivreAnswerEngine? = null

    /** Router has no single model; real provenance travels in `Done`. */
    override val modelId: String
        get() = localEngine.modelId

    override suspend fun warmUp() {
        localEngine.warmUp()
    }

    override fun cancel() {
        cancelRequested = true
        activeEngine?.cancel()
    }

    override fun answer(request: CoachLivreTurnRequest): Flow<CoachLivreEvent> = flow {
        if (!inference.tryLock()) {
            emit(CoachLivreEvent.Error(CoachLivreErrorKind.BUSY))
            return@flow
        }
        try {
            runAnswer(request)
        } finally {
            activeEngine = null
            inference.unlock()
        }
    }

    private suspend fun FlowCollector<CoachLivreEvent>.runAnswer(request: CoachLivreTurnRequest) {
        cancelRequested = false
        val startedAt = nowMillis()
        if (!usesCloud()) {
            runLocalOrUnavailable(request, startedAt)
            return
        }
        if (cancelRequested) {
            emit(CoachLivreEvent.Cancelled)
            return
        }
        val cloud = cloudEngineNow()
        if (cloud == null) {
            runLocalOrUnavailable(request, startedAt)
            return
        }
        runAuto(cloud, request, startedAt)
    }

    private suspend fun FlowCollector<CoachLivreEvent>.runLocalOrUnavailable(
        request: CoachLivreTurnRequest,
        startedAt: Long,
    ) {
        val availability = checkLocalAvailability()
        if (cancelRequested) {
            emit(CoachLivreEvent.Cancelled)
            return
        }
        if (availability != CoachLivreLocalAvailability.AVAILABLE) {
            Log.i(TAG, "livre route engine=local status=unavailable reason=local_${availability.name.lowercase()}")
            emit(CoachLivreEvent.Error(CoachLivreErrorKind.MODEL_UNAVAILABLE))
            return
        }
        runSingle(LOCAL_LABEL, localEngine, request, startedAt)
    }

    private fun usesCloud(): Boolean = preferenceNow() == CoachLivreRoutingPreference.AUTO && activationEnabled()

    private fun preferenceNow(): CoachLivreRoutingPreference =
        runCatching { routingStore.current() }.getOrElse { CoachLivreRoutingPreference.LOCAL }

    private fun activationEnabled(): Boolean = runCatching { cloudActivation.isActivated() }.getOrElse { false }

    private fun cloudEngineNow(): CoachLivreAnswerEngine? = runCatching { cloudEngineProvider() }.getOrNull()

    private suspend fun FlowCollector<CoachLivreEvent>.runSingle(
        label: String,
        engine: CoachLivreAnswerEngine,
        request: CoachLivreTurnRequest,
        startedAt: Long,
        fallback: Boolean = false,
    ) {
        if (cancelRequested) {
            emit(CoachLivreEvent.Cancelled)
            return
        }
        val outcome = runAttempt(engine, request, remainingMillis(startedAt))
        logOutcome(label, outcome, fallback)
        finishOutcome(outcome)
    }

    private suspend fun FlowCollector<CoachLivreEvent>.runAuto(
        cloud: CoachLivreAnswerEngine,
        request: CoachLivreTurnRequest,
        startedAt: Long,
    ) {
        val cloudDeadline = minOf(cloudAttemptSliceMs, remainingMillis(startedAt))
        val cloudOutcome = runAttempt(cloud, request, cloudDeadline)
        logOutcome(CLOUD_LABEL, cloudOutcome, fallback = false)
        if (cloudOutcome.status == AttemptStatus.DONE || cloudOutcome.status == AttemptStatus.CANCELLED) return
        if (cancelRequested) {
            emit(CoachLivreEvent.Cancelled)
            return
        }
        val failureKind = outcomeKind(cloudOutcome)
        if (cloudOutcome.sawVisibleDelta || failureKind !in FALLBACK_ERROR_KINDS) {
            emit(CoachLivreEvent.Error(failureKind))
            return
        }
        fallbackToLocal(failureKind, request, startedAt)
    }

    private suspend fun FlowCollector<CoachLivreEvent>.fallbackToLocal(
        failureKind: CoachLivreErrorKind,
        request: CoachLivreTurnRequest,
        startedAt: Long,
    ) {
        val availability = checkLocalAvailability()
        if (cancelRequested) {
            emit(CoachLivreEvent.Cancelled)
            return
        }
        if (availability != CoachLivreLocalAvailability.AVAILABLE) {
            Log.i(
                TAG,
                "livre route fallback=none reason=local_${availability.name.lowercase()} " +
                    "cloudError=${failureKind.name.lowercase()}",
            )
            emit(CoachLivreEvent.Error(failureKind))
            return
        }
        val remaining = remainingMillis(startedAt)
        if (remaining <= 0L) {
            Log.w(TAG, "livre route fallback=none reason=deadline cloudError=${failureKind.name.lowercase()}")
            emit(CoachLivreEvent.Error(CoachLivreErrorKind.TIMEOUT))
            return
        }
        Log.i(
            TAG,
            "livre route engine=local fallback=true reason=${failureKind.name.lowercase()} remainingMs=$remaining",
        )
        val outcome = runAttempt(localEngine, request, remaining)
        logOutcome(LOCAL_LABEL, outcome, fallback = true)
        finishOutcome(outcome)
    }

    private suspend fun checkLocalAvailability(): CoachLivreLocalAvailability = try {
        localAvailability.check()
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: Exception) {
        Log.w(TAG, "livre route probe error=${error.javaClass.simpleName}")
        CoachLivreLocalAvailability.UNKNOWN
    }

    private suspend fun FlowCollector<CoachLivreEvent>.finishOutcome(outcome: AttemptOutcome) {
        when (outcome.status) {
            AttemptStatus.DONE, AttemptStatus.CANCELLED -> Unit
            AttemptStatus.TIMED_OUT, AttemptStatus.FAILED, AttemptStatus.EMPTY -> emitTerminalError(outcome)
        }
    }

    private suspend fun FlowCollector<CoachLivreEvent>.emitTerminalError(outcome: AttemptOutcome) {
        if (cancelRequested) {
            emit(CoachLivreEvent.Cancelled)
        } else {
            emit(CoachLivreEvent.Error(outcomeKind(outcome)))
        }
    }

    private suspend fun FlowCollector<CoachLivreEvent>.runAttempt(
        engine: CoachLivreAnswerEngine,
        request: CoachLivreTurnRequest,
        deadlineMs: Long,
    ): AttemptOutcome {
        if (deadlineMs <= 0L) return AttemptOutcome(AttemptStatus.TIMED_OUT, sawVisibleDelta = false)
        activeEngine = engine
        var sawDelta = false
        var done = false
        var cancelled = false
        var failure: CoachLivreErrorKind? = null
        val startedAt = nowMillis()
        val completed = try {
            withTimeoutOrNull(deadlineMs) {
                engine.answer(request).collect { event ->
                    when (event) {
                        is CoachLivreEvent.TextDelta -> {
                            sawDelta = true
                            emit(event)
                        }

                        is CoachLivreEvent.Done -> {
                            done = true
                            emit(event)
                        }

                        CoachLivreEvent.Cancelled -> {
                            cancelled = true
                            emit(event)
                        }

                        is CoachLivreEvent.Error -> if (failure == null) failure = event.kind

                        else -> emit(event)
                    }
                }
                true
            }
        } catch (cancelledError: CancellationException) {
            throw cancelledError
        } catch (error: Exception) {
            Log.w(TAG, "livre route error=${error.javaClass.simpleName}")
            if (failure == null) failure = CoachLivreErrorKind.INFERENCE
            true
        }
        val latency = (nowMillis() - startedAt).coerceAtLeast(0L)
        if (completed == null) {
            engine.cancel()
            clearActive(engine)
            return AttemptOutcome(AttemptStatus.TIMED_OUT, sawDelta, latency)
        }
        clearActive(engine)
        return outcomeOf(done, cancelled, failure, sawDelta, latency)
    }

    private fun clearActive(engine: CoachLivreAnswerEngine) {
        if (activeEngine === engine) activeEngine = null
    }

    private fun outcomeOf(
        done: Boolean,
        cancelled: Boolean,
        failure: CoachLivreErrorKind?,
        sawDelta: Boolean,
        latencyMs: Long,
    ): AttemptOutcome = when {
        done -> AttemptOutcome(AttemptStatus.DONE, sawDelta, latencyMs)
        cancelled -> AttemptOutcome(AttemptStatus.CANCELLED, sawDelta, latencyMs)
        failure != null -> AttemptOutcome(AttemptStatus.FAILED, sawDelta, latencyMs, failure)
        else -> AttemptOutcome(AttemptStatus.EMPTY, sawDelta, latencyMs, CoachLivreErrorKind.INFERENCE)
    }

    private fun outcomeKind(outcome: AttemptOutcome): CoachLivreErrorKind = when (outcome.status) {
        AttemptStatus.TIMED_OUT -> CoachLivreErrorKind.TIMEOUT
        AttemptStatus.EMPTY -> CoachLivreErrorKind.INFERENCE
        else -> outcome.kind ?: CoachLivreErrorKind.INFERENCE
    }

    private fun remainingMillis(startedAt: Long): Long =
        CoachToolLoopPolicy.TOTAL_DEADLINE_MS - (nowMillis() - startedAt)

    private fun logOutcome(label: String, outcome: AttemptOutcome, fallback: Boolean) {
        val status = when (outcome.status) {
            AttemptStatus.DONE -> "done"
            AttemptStatus.CANCELLED -> "cancelled"
            AttemptStatus.TIMED_OUT -> "timeout"
            AttemptStatus.FAILED, AttemptStatus.EMPTY -> "error"
        }
        val reason = when (outcome.status) {
            AttemptStatus.DONE, AttemptStatus.CANCELLED -> ""
            else -> " reason=${outcomeKind(outcome).name.lowercase()}"
        }
        val line = "livre route engine=$label fallback=$fallback status=$status$reason " +
            "latencyMs=${outcome.latencyMs}"
        if (outcome.status == AttemptStatus.DONE) {
            Log.i(TAG, line)
        } else {
            Log.w(TAG, line)
        }
    }

    private enum class AttemptStatus {
        DONE,
        CANCELLED,
        FAILED,
        EMPTY,
        TIMED_OUT,
    }

    private data class AttemptOutcome(
        val status: AttemptStatus,
        val sawVisibleDelta: Boolean,
        val latencyMs: Long = 0L,
        val kind: CoachLivreErrorKind? = null,
    )

    companion object {
        const val CLOUD_ATTEMPT_SLICE_MS: Long = CoachToolLoopPolicy.TOTAL_DEADLINE_MS / 2

        private const val TAG = "MeuCoachCoachLivre"
        private const val LOCAL_LABEL = "local"
        private const val CLOUD_LABEL = "cloud"

        /** Conservative cloud failures that may fall back to local before the first delta. */
        private val FALLBACK_ERROR_KINDS: Set<CoachLivreErrorKind> = setOf(
            CoachLivreErrorKind.MODEL_UNAVAILABLE,
            CoachLivreErrorKind.TIMEOUT,
            CoachLivreErrorKind.INFERENCE,
        )
    }
}
