package com.meucoach.app.ui.coach

import android.util.Log
import com.meucoach.app.coach.litert.CoachLivreEngine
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
 * the `COACH` turn exactly once on `Done` with the local provenance. Cancelled
 * and Error discard the partial text and persist no answer. No prompt, text,
 * argument, result or trace content is ever logged.
 */
internal class CoachLivreChatController(
    private val engine: CoachLivreEngine,
    private val memory: CoachMemoryRepository,
    private val profiles: ProfileRepository,
    private val timeProvider: TimeProvider,
    private val stage: StateFlow<CoachStageContext>,
    private val scope: CoroutineScope,
) {
    private val _state = MutableStateFlow(CoachLivreUiState())
    val state: StateFlow<CoachLivreUiState> = _state.asStateFlow()

    private var activeJob: Job? = null
    private var lastQuestion: String? = null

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
                }
                .collect { turns ->
                    val messages = turns
                        .asReversed()
                        .mapNotNull { it.toLivreMessage() }
                    _state.update { it.copy(messages = messages) }
                }
        }
    }

    fun send(text: String) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        if (activeJob?.isActive == true) {
            _state.update { it.copy(answer = CoachLivreAnswerState.Error(CoachLivreErrorKind.BUSY)) }
            return
        }
        lastQuestion = clean
        cancelRequested = false
        activeJob = scope.launch { runAnswer(clean, recordYou = true) }
    }

    fun retry() {
        val question = lastQuestion ?: return
        if (activeJob?.isActive == true) {
            _state.update { it.copy(answer = CoachLivreAnswerState.Error(CoachLivreErrorKind.BUSY)) }
            return
        }
        cancelRequested = false
        activeJob = scope.launch { runAnswer(question, recordYou = false) }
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
        cancelRequested = false
        if (job?.isActive == true) {
            engine.cancel()
            job.cancel()
        }
        _state.update { it.copy(answer = CoachLivreAnswerState.Idle) }
    }

    private suspend fun runAnswer(question: String, recordYou: Boolean) {
        val job = currentCoroutineContext()[Job]
        try {
            val persisted = loadMessages()
            val contextMessages = if (recordYou) persisted else persisted.dropLastQuestion(question)
            _state.update { it.copy(answer = CoachLivreAnswerState.Preparing) }
            if (recordYou) persistYou(question)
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
                val generating = current.answer as? CoachLivreAnswerState.Generating
                    ?: CoachLivreAnswerState.Generating()
                current.copy(answer = generating.copy(partialText = generating.partialText + event.text))
            }

            is CoachLivreEvent.Done -> return onDone(event, persistedDone)

            CoachLivreEvent.Cancelled -> setAnswer(CoachLivreAnswerState.Cancelled)

            is CoachLivreEvent.Error -> setAnswer(CoachLivreAnswerState.Error(event.kind))
        }
        return persistedDone
    }

    private suspend fun onDone(event: CoachLivreEvent.Done, persistedDone: Boolean): Boolean {
        if (persistedDone) return true
        val body = event.text.trim()
        if (body.isEmpty()) {
            setAnswer(CoachLivreAnswerState.Error(CoachLivreErrorKind.INFERENCE))
            return true
        }
        val provenance = CoachProvenance(CoachProvenance.TRANSPORT_LOCAL, engine.modelId)
        val saved = try {
            memory.recordChatCoachTurn(body = body, trace = event.trace, provenance = provenance)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            Log.w(TAG, "livre answer persist error=${error.javaClass.simpleName}")
            false
        }
        if (saved) {
            setAnswer(CoachLivreAnswerState.Done(event.text, event.trace, event.factsTruncated))
        } else {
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

    private suspend fun persistYou(question: String) {
        try {
            memory.recordChatYouTurn(question)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            Log.w(TAG, "livre you persist error=${error.javaClass.simpleName}")
        }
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
