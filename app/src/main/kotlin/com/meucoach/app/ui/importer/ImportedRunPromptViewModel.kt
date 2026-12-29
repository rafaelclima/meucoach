package com.meucoach.app.ui.importer

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.meucoach.app.application.CompleteSession
import com.meucoach.app.application.CompleteSessionRequest
import com.meucoach.app.application.CompleteSessionResult
import com.meucoach.app.application.GradeWorkoutUseCase
import com.meucoach.app.application.RepairLegacyCompletion
import com.meucoach.app.application.RepairLegacyCompletionRequest
import com.meucoach.app.application.RepairLegacyCompletionResult
import com.meucoach.app.application.ReplaceManualCompletion
import com.meucoach.app.application.ReplaceManualCompletionRequest
import com.meucoach.app.application.ReplaceManualCompletionResult
import com.meucoach.app.importer.ImportedRunPromptStore
import com.meucoach.app.time.TimeProvider
import com.meucoach.app.time.weekStart
import com.meucoach.app.ui.common.formatDistance
import com.meucoach.app.ui.common.formatDuration
import com.meucoach.app.ui.common.paceLabel
import com.meucoach.app.ui.common.sportLabel
import com.meucoach.core.data.repository.ActivityRepository
import com.meucoach.core.data.repository.CheckInRepository
import com.meucoach.core.data.repository.DailyPrescriptionRepository
import com.meucoach.core.data.repository.SessionExecutionRepository
import com.meucoach.core.data.repository.TrainingPlanRepository
import com.meucoach.core.domain.feedback.WorkoutFeedback
import com.meucoach.core.domain.prescription.PlannedSession
import com.meucoach.core.domain.prescription.SessionCompletionDecision
import com.meucoach.core.domain.prescription.SessionCompletionRules
import com.meucoach.core.domain.prescription.SessionStatus
import com.meucoach.core.model.ActivityModality
import com.meucoach.core.model.ActivitySummary
import com.meucoach.core.model.CompletionEvidence
import com.meucoach.core.model.Sport
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject

/** What the import overlay can ask (or tell) the user. */
sealed interface ImportedRunPromptUi {
    val activityId: String
    val activityTitle: String
    val activityDetail: String
    val activityModality: ActivityModality

    data class Offer(
        override val activityId: String,
        override val activityTitle: String,
        override val activityDetail: String,
        override val activityModality: ActivityModality = ActivityModality.UNKNOWN,
        val sessionTitle: String,
        val sessionDurationMin: Int?,
    ) : ImportedRunPromptUi

    data class AlreadyDone(
        override val activityId: String,
        override val activityTitle: String,
        override val activityDetail: String,
        override val activityModality: ActivityModality = ActivityModality.UNKNOWN,
        val evidenceLabel: String,
        /**
         * Evidence that a same-day imported run can correct: an explicit manual
         * declaration or an unlinked `LEGACY_UNVERIFIED` completion.
         */
        val repairEvidence: CompletionEvidence?,
    ) : ImportedRunPromptUi {
        val canRepair: Boolean get() = repairEvidence != null
    }
}

data class ImportedRunPromptState(
    val prompt: ImportedRunPromptUi? = null,
    val isLinking: Boolean = false,
    val message: String? = null,
    /** User-declared modality for an UNKNOWN import (ADR 0085). */
    val modalityChoice: ActivityModality = ActivityModality.UNKNOWN,
    /**
     * One-shot celebration grade armed after a successful link (ADR 0111);
     * shown in place of the [message] InfoDialog and cleared on dismiss.
     */
    val workoutFeedbackCelebration: WorkoutFeedback? = null,
)

/**
 * Turns a finished import into an immediate decision: link the run to today's
 * planned session or keep it as a free run. It is intentionally global (hosted
 * by the main scaffold) so the prompt appears whether the user imported from
 * the Corridas tab or shared a file from another app.
 */
@HiltViewModel
class ImportedRunPromptViewModel @Inject constructor(
    private val activities: ActivityRepository,
    private val plans: TrainingPlanRepository,
    private val prescriptions: DailyPrescriptionRepository,
    private val checkIns: CheckInRepository,
    private val executions: SessionExecutionRepository,
    private val completeSession: CompleteSession,
    private val replaceManualCompletion: ReplaceManualCompletion,
    private val repairLegacyCompletion: RepairLegacyCompletion,
    private val store: ImportedRunPromptStore,
    private val timeProvider: TimeProvider,
    private val gradeWorkout: GradeWorkoutUseCase? = null,
) : ViewModel() {
    private val prompt = MutableStateFlow<ImportedRunPromptUi?>(null)
    private val linking = MutableStateFlow(false)
    private val message = MutableStateFlow<String?>(null)
    private val modalityChoice = MutableStateFlow(ActivityModality.UNKNOWN)
    private val celebrationFeedback = MutableStateFlow<WorkoutFeedback?>(null)

    val uiState: StateFlow<ImportedRunPromptState> =
        combine(
            prompt,
            linking,
            message,
            modalityChoice,
            celebrationFeedback,
        ) { current, isLinking, feedback, choice, celebration ->
            ImportedRunPromptState(
                prompt = current,
                isLinking = isLinking,
                message = feedback,
                modalityChoice = choice,
                workoutFeedbackCelebration = celebration,
            )
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = ImportedRunPromptState(),
        )

    init {
        viewModelScope.launch {
            combine(store.pending, timeProvider.today) { pending, today -> pending to today }
                .distinctUntilChanged()
                .collect { (pending, today) -> resolve(pending, today) }
        }
    }

    fun selectModality(modality: ActivityModality) {
        modalityChoice.value = modality
    }

    /** Persists a user-declared modality for an UNKNOWN import before linking. */
    private suspend fun persistDeclaredModality(current: ImportedRunPromptUi) {
        val choice = modalityChoice.value
        if (current.activityModality == ActivityModality.UNKNOWN &&
            choice != ActivityModality.UNKNOWN
        ) {
            activities.updateModality(current.activityId, choice)
        }
    }

    fun link() {
        val offer = prompt.value as? ImportedRunPromptUi.Offer ?: return
        if (linking.value) return
        viewModelScope.launch {
            linking.value = true
            persistDeclaredModality(offer)
            val today = timeProvider.currentDate()
            val result = completeSession(
                CompleteSessionRequest(
                    date = today,
                    today = today,
                    evidence = CompletionEvidence.ACTIVITY,
                    activityId = offer.activityId,
                    prescription = prescriptions.getLatest(today),
                    illnessOrInjury = checkIns.get(today)?.illnessOrInjury == true,
                    zoneId = timeProvider.zoneId.value,
                ),
            )
            linking.value = false
            when (result) {
                is CompleteSessionResult.Completed -> {
                    store.clear()
                    prompt.value = null
                    armCelebration(offer.activityId, "Corrida vinculada ao treino de hoje.")
                }

                is CompleteSessionResult.Closed -> message.value = result.message

                is CompleteSessionResult.Rejected -> message.value = result.message
            }
        }
    }

    /** Keeps the run in the library without linking it to the planned session. */
    fun keepAsFreeRun() {
        store.clear()
        prompt.value = null
        message.value = null
    }

    /** Corrects a same-day manual or legacy completion with the imported run. */
    fun repairRecord() {
        val current = prompt.value as? ImportedRunPromptUi.AlreadyDone ?: return
        val evidence = current.repairEvidence ?: return
        if (linking.value) return
        viewModelScope.launch {
            linking.value = true
            persistDeclaredModality(current)
            val today = timeProvider.currentDate()
            val zone = timeProvider.zoneId.value
            when (evidence) {
                CompletionEvidence.MANUAL -> {
                    val result = replaceManualCompletion(
                        ReplaceManualCompletionRequest(
                            date = today,
                            today = today,
                            activityId = current.activityId,
                            zoneId = zone,
                        ),
                    )
                    linking.value = false
                    when (result) {
                        is ReplaceManualCompletionResult.Replaced -> finishRepair(
                            activityId = current.activityId,
                            feedback = if (result.execution.lowImpact) {
                                "Registro manual substituído pela corrida. " +
                                    "Como caminhada de baixo impacto, ela fica fora do volume de corrida."
                            } else {
                                "Registro manual substituído pela corrida. " +
                                    "O treino agora entra em volume, carga e zonas."
                            },
                        )

                        is ReplaceManualCompletionResult.Rejected -> message.value = result.message
                    }
                }

                CompletionEvidence.LEGACY_UNVERIFIED -> {
                    val result = repairLegacyCompletion(
                        RepairLegacyCompletionRequest(
                            date = today,
                            today = today,
                            activityId = current.activityId,
                            confirmed = true,
                            zoneId = zone,
                            lowImpactWalk = prescriptions.getLatest(today)?.structure?.lowImpact == true,
                        ),
                    )
                    linking.value = false
                    when (result) {
                        is RepairLegacyCompletionResult.Repaired -> finishRepair(
                            activityId = current.activityId,
                            feedback = "Registro reparado: a corrida de hoje agora é o treino. " +
                                "O histórico antigo continua como estava.",
                        )

                        is RepairLegacyCompletionResult.Rejected -> message.value = result.message
                    }
                }

                else -> linking.value = false
            }
        }
    }

    private suspend fun finishRepair(activityId: String, feedback: String) {
        store.clear()
        prompt.value = null
        armCelebration(activityId, feedback)
    }

    /**
     * Arms the one-shot celebration sheet in place of the success InfoDialog
     * (ADR 0111, same pattern as Hoje). The link is already persisted; the
     * grade is a read-only follow-up, so a failure, a missing grader or an
     * unstarred grade simply keeps today's [message] flow, byte-identical.
     */
    private suspend fun armCelebration(activityId: String, fallbackMessage: String) {
        val celebration = gradeWorkout?.let { grader ->
            runCatching { grader.forActivity(activityId) }.getOrNull()
        }?.takeIf { it.stars != null }
        if (celebration != null) {
            celebrationFeedback.value = celebration
        } else {
            message.value = fallbackMessage
        }
    }

    fun consumeMessage() {
        message.value = null
    }

    /** Dismissing the sheet closes the flow exactly like the InfoDialog did. */
    fun consumeWorkoutFeedbackCelebration() {
        celebrationFeedback.value = null
        message.value = null
    }

    private suspend fun resolve(pending: Set<String>, today: LocalDate) {
        if (pending.isEmpty()) {
            prompt.value = null
            return
        }
        val zone = timeProvider.zoneId.value
        val stale = mutableSetOf<String>()
        var resolved: ImportedRunPromptUi? = null
        for (activityId in pending) {
            val candidate = candidate(activityId, today, zone)
            if (candidate == null) {
                stale += activityId
            } else if (resolved == null) {
                resolved = candidate
            }
        }
        if (stale.isNotEmpty()) store.remove(stale)
        prompt.value = resolved
        modalityChoice.value = ActivityModality.UNKNOWN
    }

    private suspend fun candidate(activityId: String, today: LocalDate, zone: ZoneId): ImportedRunPromptUi? {
        val activity = activities.getActivitySummary(activityId) ?: return null
        if (activity.sport != Sport.RUNNING && activity.sport != Sport.TREADMILL) return null
        val activityDate = activity.startTime.atZone(zone).toLocalDate()
        val plan = if (activityDate == today) plans.getWeek(today.weekStart()) else null
        val session = plan?.sessions?.firstOrNull { it.date == today } ?: return null

        val title = sportLabel(activity.sport)
        val detail = activityDetail(activity)
        return when {
            executions.getForActivity(activityId) != null -> null

            session.status == SessionStatus.CLOSED -> null

            session.activityId == activityId -> null

            prescriptions.getLatest(today)?.isRest == true -> null

            session.status == SessionStatus.PLANNED -> ImportedRunPromptUi.Offer(
                activityId = activity.id,
                activityTitle = title,
                activityDetail = detail,
                activityModality = activity.modality,
                sessionTitle = session.title,
                sessionDurationMin = session.durationMin,
            )

            else -> ImportedRunPromptUi.AlreadyDone(
                activityId = activity.id,
                activityTitle = title,
                activityDetail = detail,
                activityModality = activity.modality,
                evidenceLabel = evidenceLabel(session.completionEvidence),
                repairEvidence = repairEvidence(session, activityDate, today),
            )
        }
    }

    private fun repairEvidence(
        session: PlannedSession,
        activityDate: LocalDate,
        today: LocalDate,
    ): CompletionEvidence? = when {
        session.completionEvidence == CompletionEvidence.MANUAL -> CompletionEvidence.MANUAL

        session.completionEvidence == CompletionEvidence.LEGACY_UNVERIFIED &&
            SessionCompletionRules.checkLegacyRepair(
                session = session,
                activityDate = activityDate,
                today = today,
                confirmed = true,
            ) is SessionCompletionDecision.Allowed -> CompletionEvidence.LEGACY_UNVERIFIED

        else -> null
    }

    private fun activityDetail(activity: ActivitySummary): String = listOfNotNull(
        if (activity.hasDistance) "${formatDistance(activity.distance)} km" else "—",
        formatDuration(activity.durationSec),
        activity.averagePace?.let { "${paceLabel(it)} /km" },
    ).joinToString(" · ")

    private fun evidenceLabel(evidence: CompletionEvidence?): String = when (evidence) {
        CompletionEvidence.ACTIVITY -> "com corrida vinculada"
        CompletionEvidence.GUIDED -> "com sessão guiada"
        CompletionEvidence.MANUAL -> "sem registro de corrida"
        CompletionEvidence.LEGACY_UNVERIFIED, null -> "não verificado"
    }

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}
