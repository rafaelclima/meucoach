package com.meucoach.app.ui.coach

import android.util.Log
import com.meucoach.app.coach.litert.CoachLivreAnswerEngine
import com.meucoach.app.coach.litert.CoachLivreErrorKind
import com.meucoach.app.coach.litert.CoachLivreEvent
import com.meucoach.app.coach.litert.CoachLivreTurnRequest
import com.meucoach.app.time.TimeProvider
import com.meucoach.core.data.coach.CoachMemoryRepository
import com.meucoach.core.data.repository.ProfileRepository
import com.meucoach.core.domain.coach.ChatTurn
import com.meucoach.core.domain.coach.CoachProvenance
import com.meucoach.core.domain.coach.CoachStageContext
import com.meucoach.core.domain.coach.chat.CoachChatConversation
import com.meucoach.core.domain.coach.chat.CoachChatMessage
import com.meucoach.core.domain.coach.chat.CoachChatRole
import com.meucoach.core.domain.coach.chat.CoachContextSnapshot
import com.meucoach.core.domain.coach.chat.CoachTraceEntry
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.json.JSONArray
import java.time.Instant
import java.time.ZoneId

/** One persisted message of the continuous Coach Livre conversation (CL-05). */
data class CoachLivreMessage(
    val id: String,
    val role: CoachChatRole,
    val body: String,
    val createdAt: Instant,
    val trace: List<CoachTraceEntry> = emptyList(),
    val provenance: CoachProvenance? = null,
)

/**
 * Typed state of one Coach Livre answer. `Preparing` is the first event of
 * the engine; a missing model becomes `Error(MODEL_UNAVAILABLE)`. Tool events
 * expose only "consultando <ferramenta>" (never arguments or payload), text
 * deltas update `Generating.partialText`, `Done` carries the closed D-11
 * trace and cancellation/errors discard the partial text (nothing persisted).
 */
sealed interface CoachLivreAnswerState {
    data object Idle : CoachLivreAnswerState

    data object Preparing : CoachLivreAnswerState

    data class Planning(val round: Int) : CoachLivreAnswerState

    data class ConsultingTool(val tool: String) : CoachLivreAnswerState {
        val label: String get() = "consultando $tool"
    }

    data class Generating(val partialText: String = "") : CoachLivreAnswerState

    data class Done(val text: String, val trace: List<CoachTraceEntry>, val factsTruncated: Boolean) :
        CoachLivreAnswerState

    data object Cancelled : CoachLivreAnswerState

    data class Error(val kind: CoachLivreErrorKind) : CoachLivreAnswerState
}

/**
 * Reactive state of the Coach Livre: persisted timeline plus current answer.
 *
 * [athleteName] is the profile name for the deterministic greeting (CL-06 UI);
 * a nameless profile keeps it `null` — never a placeholder name.
 */
data class CoachLivreUiState(
    val messages: List<CoachLivreMessage> = emptyList(),
    val answer: CoachLivreAnswerState = CoachLivreAnswerState.Idle,
    val athleteName: String? = null,
    /**
     * Deterministic attachment of the current exchange (CL-06): ephemeral
     * session state, never persisted — a reopened tab has no attachment
     * instead of resurrecting stale numbers under an old question.
     */
    val attachment: CoachLivreAttachmentState? = null,
    /**
     * True once the first Room emission (or its failure) settled the history.
     * Default `true` keeps direct constructions (tests, previews) simple; the
     * controller starts `false` so the feed never flashes the empty greeting
     * before an existing conversation arrives.
     */
    val historyLoaded: Boolean = true,
) {
    val isAnswering: Boolean
        get() = answer is CoachLivreAnswerState.Preparing ||
            answer is CoachLivreAnswerState.Planning ||
            answer is CoachLivreAnswerState.ConsultingTool ||
            answer is CoachLivreAnswerState.Generating
}

/** Fixed natural-language quick prompts; no parser or intent routing (CL-05). */
object CoachLivreQuickPrompts {
    const val EXPLAIN_WEEK = "Pode explicar minha semana?"
    const val REVIEW_WEEK = "Como foi semana passada?"
    const val LAST_RUN = "Analise minha última corrida."
    const val APPLY_TODAY = "Como aplico o treino de hoje?"
    const val PROGRESS = "Como estou evoluindo?"
}

/**
 * Conversation controller of the Coach Livre (ADR 0097 §2.4/§2.5, CL-05).
 *
 * Observes the single `chat_turns` table and maps only the Livre turns into
 * `CoachChatConversation` (`YOU` -> USER, `COACH/CHAT` -> ASSISTANT with D-11
 * trace and provenance, `CHAT_SUMMARY` -> SUMMARY context); legacy origins
 * stay in the existing archive untouched. Free sends persist the `YOU` turn
 * before inference (no parser, no 500 cap; blank sends nothing), stream deltas
 * into state, answer tool events with "consultando <ferramenta>" and persist
 * the `COACH` turn exactly once on `Done` with the provenance carried by the
 * event. Cancelled and Error discard the partial text and persist no answer.
 * No prompt, text, argument, result or trace content is ever logged.
 */
internal class CoachLivreChatController(
    private val engine: CoachLivreAnswerEngine,
    private val memory: CoachMemoryRepository,
    private val profiles: ProfileRepository,
    private val timeProvider: TimeProvider,
    private val stage: StateFlow<CoachStageContext>,
    private val scope: CoroutineScope,
    private val attachmentLoader: CoachLivreAttachmentLoader? = null,
) {
    private val _state = MutableStateFlow(CoachLivreUiState(historyLoaded = false))
    val state: StateFlow<CoachLivreUiState> = _state.asStateFlow()

    private var activeJob: Job? = null
    private var lastQuestion: String? = null

    /** Monotonic guard: only the latest attachment load may publish. */
    @Volatile
    private var attachmentToken = 0L

    private var lastAttachmentKind: CoachLivreAttachmentKind? = null

    @Volatile
    private var cancelRequested = false

    init {
        scope.launch {
            // Greeting name (CL-06 UI): profile name or null, never placeholder.
            val profile = try {
                profiles.getProfile()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                Log.w(TAG, "livre greeting profile error=${error.javaClass.simpleName}")
                null
            }
            val name = profile?.name?.trim()?.takeIf { it.isNotEmpty() }
            if (name != null) _state.update { it.copy(athleteName = name) }
        }
        scope.launch {
            memory.observeTurns()
                .catch { error ->
                    Log.w(TAG, "livre history error=${error.javaClass.simpleName}")
                    _state.update { it.copy(historyLoaded = true) }
                }
                .collect { turns ->
                    val messages = turns
                        .asReversed()
                        .mapNotNull { it.toLivreMessage() }
                    _state.update { it.copy(messages = messages, historyLoaded = true) }
                }
        }
    }

    /**
     * True while a previous answer is still in flight. A previous job whose
     * answer already reached a terminal state is only finishing bounded
     * session cleanup (its attachment may already be published and tappable);
     * cancel it so a new question is never silently dropped in that window.
     * Its detached closes still run, and the job's finally only clears
     * [activeJob] when it still owns it.
     */
    private fun previousAnswerInFlight(): Boolean {
        val job = activeJob ?: return false
        if (!job.isActive) return false
        val terminal = _state.value.answer is CoachLivreAnswerState.Done ||
            _state.value.answer is CoachLivreAnswerState.Cancelled ||
            _state.value.answer is CoachLivreAnswerState.Error
        if (!terminal) return true
        job.cancel()
        return false
    }

    fun send(text: String) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        if (previousAnswerInFlight()) return
        lastQuestion = clean
        cancelRequested = false
        // Preparing is published synchronously so the UI leaves the terminal
        // state before any suspension (no retry/send window during the load).
        _state.update {
            it.copy(answer = CoachLivreAnswerState.Preparing, attachment = null)
        }
        startAttachmentFor(clean)
        val job = scope.launch(start = CoroutineStart.LAZY) { runAnswer(clean, recordYou = true) }
        activeJob = job
        job.start()
    }

    fun retry() {
        val question = lastQuestion ?: return
        if (previousAnswerInFlight()) return
        cancelRequested = false
        _state.update {
            it.copy(answer = CoachLivreAnswerState.Preparing, attachment = null)
        }
        startAttachmentFor(question)
        val job = scope.launch(start = CoroutineStart.LAZY) { runAnswer(question, recordYou = false) }
        activeJob = job
        job.start()
    }

    /**
     * Reloads the deterministic attachment after a source `Error`/`Empty`
     * (CL-06). A `Ready` attachment or an in-flight load is left untouched;
     * the answer itself is never re-inferred here — that is [retry].
     */
    fun retryAttachment() {
        val current = _state.value.attachment
        val kind = (current as? CoachLivreAttachmentState.Error)?.kind
            ?: (current as? CoachLivreAttachmentState.Empty)?.kind
            ?: lastAttachmentKind
            ?: return
        val loader = attachmentLoader ?: return
        val reloadable = current == null ||
            current is CoachLivreAttachmentState.Error ||
            current is CoachLivreAttachmentState.Empty
        if (!reloadable) return
        val token = ++attachmentToken
        lastAttachmentKind = kind
        _state.update { it.copy(attachment = CoachLivreAttachmentState.Loading(kind)) }
        scope.launch {
            val loaded = loader.load(kind)
            publishAttachment(token, loaded)
        }
    }

    /**
     * Starts the parallel deterministic load for [question] (CL-06 matcher:
     * at most one kind, ambiguity attaches nothing; the question itself is
     * never altered — it always goes to the engine unchanged).
     */
    private fun startAttachmentFor(question: String) {
        val token = ++attachmentToken
        val loader = attachmentLoader
        val kind = if (loader != null) CoachLivreAttachmentMatcher.match(question) else null
        lastAttachmentKind = kind
        _state.update {
            it.copy(attachment = kind?.let(CoachLivreAttachmentState::Loading))
        }
        if (loader == null || kind == null) return
        scope.launch {
            val loaded = loader.load(kind)
            publishAttachment(token, loaded)
        }
    }

    private fun publishAttachment(token: Long, loaded: CoachLivreAttachmentState) {
        // Cancelled/Error answers clear the attachment and bump the token, so
        // a late load can never resurrect an orphan card beside a failure. A
        // stale Error from a previous exchange must not block this load: the
        // token is the only guard (the load may finish before Preparing).
        if (token != attachmentToken) return
        _state.update { current ->
            if (current.attachment is CoachLivreAttachmentState.Loading) {
                current.copy(attachment = loaded)
            } else {
                current
            }
        }
    }

    /** Drops the attachment with its answer (cancel/error/reset): no orphans. */
    private fun clearAttachment() {
        attachmentToken++
        lastAttachmentKind = null
        _state.update { it.copy(attachment = null) }
    }

    /** Cooperative cancel of the running answer (`Conversation.cancelProcess`). */
    fun cancel() {
        cancelRequested = true
        if (activeJob?.isActive == true) engine.cancel()
    }

    /** Stops any running answer and returns to Idle (clear history/revoke). */
    fun cancelAndReset() {
        val job = activeJob
        activeJob = null
        lastQuestion = null
        attachmentToken++
        lastAttachmentKind = null
        cancelRequested = false
        if (job?.isActive == true) {
            engine.cancel()
            job.cancel()
        }
        _state.update { it.copy(answer = CoachLivreAnswerState.Idle, attachment = null) }
    }

    private suspend fun runAnswer(question: String, recordYou: Boolean) {
        val job = currentCoroutineContext()[Job]
        try {
            val persisted = loadMessages()
            val contextMessages = if (recordYou) persisted else persisted.dropLastQuestion(question)
            if (recordYou && !persistYou(question)) {
                clearAttachment()
                setAnswer(CoachLivreAnswerState.Error(CoachLivreErrorKind.INFERENCE))
                return
            }
            val snapshot = buildSnapshot()
            val conversation = CoachChatConversation(
                id = CONVERSATION_ID,
                timezone = snapshot.timezone,
                messages = contextMessages.map {
                    CoachChatMessage(
                        id = it.id,
                        role = it.role,
                        body = it.body,
                        createdAt = it.createdAt,
                    )
                },
            )
            val request = CoachLivreTurnRequest(
                conversation = conversation,
                snapshot = snapshot,
                question = question,
            )
            if (cancelRequested) {
                clearAttachment()
                setAnswer(CoachLivreAnswerState.Cancelled)
                return
            }
            var persistedDone = false
            engine.answer(request).collect { event ->
                persistedDone = onEvent(event, persistedDone)
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            Log.w(TAG, "livre controller error=${error.javaClass.simpleName}")
            clearAttachment()
            _state.update { it.copy(answer = CoachLivreAnswerState.Error(CoachLivreErrorKind.INFERENCE)) }
        } finally {
            if (activeJob === job) activeJob = null
        }
    }

    private suspend fun onEvent(event: CoachLivreEvent, persistedDone: Boolean): Boolean {
        when (event) {
            CoachLivreEvent.Preparing -> setAnswer(CoachLivreAnswerState.Preparing)

            is CoachLivreEvent.Planning -> setAnswer(CoachLivreAnswerState.Planning(event.round))

            is CoachLivreEvent.ToolStarted -> setAnswer(CoachLivreAnswerState.ConsultingTool(event.tool))

            is CoachLivreEvent.ToolFinished -> setAnswer(CoachLivreAnswerState.ConsultingTool(event.tool))

            CoachLivreEvent.Generating -> setAnswer(CoachLivreAnswerState.Generating())

            is CoachLivreEvent.TextDelta -> _state.update { current ->
                val partial = (current.answer as? CoachLivreAnswerState.Generating)?.partialText.orEmpty()
                current.copy(answer = CoachLivreAnswerState.Generating(partialText = partial + event.text))
            }

            is CoachLivreEvent.Done -> return onDone(event, persistedDone)

            CoachLivreEvent.Cancelled -> {
                clearAttachment()
                setAnswer(CoachLivreAnswerState.Cancelled)
            }

            is CoachLivreEvent.Error -> {
                clearAttachment()
                setAnswer(CoachLivreAnswerState.Error(event.kind))
            }
        }
        return persistedDone
    }

    private suspend fun onDone(event: CoachLivreEvent.Done, persistedDone: Boolean): Boolean {
        if (persistedDone) return true
        val body = event.text.trim()
        if (body.isEmpty()) {
            clearAttachment()
            setAnswer(CoachLivreAnswerState.Error(CoachLivreErrorKind.INFERENCE))
            return true
        }
        val saved = try {
            memory.recordChatCoachTurn(body = body, trace = event.trace, provenance = event.provenance)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            Log.w(TAG, "livre answer persist error=${error.javaClass.simpleName}")
            false
        }
        if (saved) {
            setAnswer(CoachLivreAnswerState.Done(event.text, event.trace, event.factsTruncated))
        } else {
            clearAttachment()
            setAnswer(CoachLivreAnswerState.Error(CoachLivreErrorKind.INFERENCE))
        }
        return true
    }

    private suspend fun loadMessages(): List<CoachLivreMessage> = try {
        memory.observeTurns()
            .first()
            .asReversed()
            .mapNotNull { it.toLivreMessage() }
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: Exception) {
        Log.w(TAG, "livre load error=${error.javaClass.simpleName}")
        emptyList()
    }

    private suspend fun persistYou(question: String): Boolean = try {
        memory.recordChatYouTurn(question)
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: Exception) {
        Log.w(TAG, "livre you persist error=${error.javaClass.simpleName}")
        false
    }

    private suspend fun buildSnapshot(): CoachContextSnapshot {
        val profile = try {
            profiles.getProfile()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            Log.w(TAG, "livre profile error=${error.javaClass.simpleName}")
            null
        }
        val zone = profile?.timezone
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?.let { runCatching { ZoneId.of(it) }.getOrNull() }
            ?: timeProvider.zoneId.value
        val athleteName = profile?.name?.trim()?.takeIf { it.isNotEmpty() }
        if (athleteName != null) _state.update { it.copy(athleteName = athleteName) }
        val currentStage = stage.value
        val stageLabel = if (currentStage.isStartToRun) {
            "Começo · semana ${currentStage.startToRunWeek ?: 1}"
        } else {
            null
        }
        return CoachContextSnapshot(
            date = timeProvider.now().atZone(zone).toLocalDate().toString(),
            timezone = zone.id,
            athleteName = athleteName,
            stage = stageLabel,
        )
    }

    private fun setAnswer(answer: CoachLivreAnswerState) {
        _state.update { it.copy(answer = answer) }
    }

    private companion object {
        const val TAG = "MeuCoachCoachLivre"
        const val CONVERSATION_ID = "coach-livre"
    }
}

private fun ChatTurn.toLivreMessage(): CoachLivreMessage? = when (this) {
    is ChatTurn.You -> CoachLivreMessage(
        id = id,
        role = CoachChatRole.USER,
        body = body,
        createdAt = createdAt,
    )

    is ChatTurn.Coach -> when (origin) {
        ChatTurn.Origin.CHAT -> CoachLivreMessage(
            id = id,
            role = CoachChatRole.ASSISTANT,
            body = body,
            createdAt = createdAt,
            trace = parseTrace(traceJson),
            provenance = provenance,
        )

        ChatTurn.Origin.CHAT_SUMMARY -> CoachLivreMessage(
            id = id,
            role = CoachChatRole.SUMMARY,
            body = body,
            createdAt = createdAt,
        )

        // Legacy origins stay visible in the archive (`history`) as today and
        // do not enter the new conversation context (CL-05, plan §9).
        ChatTurn.Origin.EXPLAIN,
        ChatTurn.Origin.REVIEW,
        ChatTurn.Origin.SUMMARY,
        ChatTurn.Origin.ANSWER,
        -> null
    }
}

private fun List<CoachLivreMessage>.dropLastQuestion(question: String): List<CoachLivreMessage> {
    val index = indexOfLast { it.role == CoachChatRole.USER && it.body == question }
    if (index < 0) return this
    return filterIndexed { position, _ -> position != index }
}

private fun parseTrace(traceJson: String?): List<CoachTraceEntry> {
    if (traceJson.isNullOrBlank()) return emptyList()
    val array = runCatching { JSONArray(traceJson) }.getOrNull() ?: return emptyList()
    return (0 until array.length()).mapNotNull { index ->
        val row = array.optJSONObject(index) ?: return@mapNotNull null
        val tool = row.optString("tool")
        val count = row.optInt("count", -1)
        if (tool.isBlank() || count < 0) return@mapNotNull null
        val period = if (row.isNull("period")) {
            null
        } else {
            row.optString("period").takeIf { it.isNotEmpty() }
        }
        runCatching { CoachTraceEntry(tool = tool, count = count, periodBucket = period) }.getOrNull()
    }
}
