package com.meucoach.app.ui.calibration

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.meucoach.app.application.EvaluateReplan
import com.meucoach.app.application.EvaluateReplanResult
import com.meucoach.app.replan.ProfilePlanEvaluationStore
import com.meucoach.app.time.TimeProvider
import com.meucoach.app.ui.common.DateMask
import com.meucoach.app.ui.common.targetTimeParts
import com.meucoach.app.ui.common.targetTimeUnitFor
import com.meucoach.core.data.repository.ActivityRepository
import com.meucoach.core.data.repository.ProfileRepository
import com.meucoach.core.data.repository.TrainingPlanRepository
import com.meucoach.core.data.start.StartToRunStore
import com.meucoach.core.domain.calibration.CalibrationCalculator
import com.meucoach.core.domain.calibration.CalibrationCandidate
import com.meucoach.core.domain.calibration.CalibrationCandidateDetector
import com.meucoach.core.domain.calibration.CalibrationInput
import com.meucoach.core.domain.calibration.CalibrationPerformance
import com.meucoach.core.domain.calibration.CalibrationResult
import com.meucoach.core.domain.calibration.CalibrationTier
import com.meucoach.core.model.ActivityModality
import com.meucoach.core.model.AthleteProfile
import com.meucoach.core.model.VdotSource
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale
import javax.inject.Inject

data class CalibrationUiState(
    val isLoading: Boolean = true,
    val profile: AthleteProfile? = null,
    val form: CalibrationForm = CalibrationForm(),
    val errors: CalibrationFormErrors = CalibrationFormErrors(),
    val result: CalibrationResult? = null,
    val trainingEfforts: List<CalibrationPerformance> = emptyList(),
    val prefilledFrom: CalibrationCandidate? = null,
    val isSaving: Boolean = false,
    val isSaved: Boolean = false,
    /** ADR 0087/R-CAL-04: no TT is allowed before Start graduation. */
    val isStartToRun: Boolean = false,
) {
    /** The training efforts are the single source of truth for both the count and the estimate. */
    val recentEfforts: Int
        get() = trainingEfforts.size

    /** Outdoor efforts only: the subset Tier B may estimate from (R-MOD-01). */
    val outdoorEfforts: Int
        get() = trainingEfforts.count { it.modality == ActivityModality.OUTDOOR }

    /** Recent efforts kept out of the estimate for being treadmill (R-MOD-01). */
    val excludedTreadmillEfforts: Int
        get() = trainingEfforts.count { it.modality == ActivityModality.TREADMILL }

    /** Recent efforts kept out of the estimate for having UNKNOWN modality (R-MOD-01). */
    val excludedUnknownEfforts: Int
        get() = trainingEfforts.count { it.modality == ActivityModality.UNKNOWN }

    /** Recent outdoor efforts kept out of Tier B for being linked to QUALITY/LONG sessions. */
    val excludedStructuredEfforts: Int
        get() = trainingEfforts.count {
            it.modality == ActivityModality.OUTDOOR && it.linkedSession?.isStructured == true
        }
}

@HiltViewModel
@Suppress("LongParameterList") // 8 deps + the read-only plan link lookup (T-27/F-03).
class CalibrationViewModel @Inject constructor(
    private val profileRepository: ProfileRepository,
    private val activityRepository: ActivityRepository,
    private val plans: TrainingPlanRepository,
    private val timeProvider: TimeProvider,
    private val evaluateReplan: EvaluateReplan,
    private val planEvaluationStore: ProfilePlanEvaluationStore,
    private val startToRunStore: StartToRunStore,
    savedStateHandle: SavedStateHandle,
) : ViewModel() {
    private val activityId: String? = savedStateHandle[ARG_ACTIVITY_ID]
    private val _uiState = MutableStateFlow(CalibrationUiState())
    val uiState: StateFlow<CalibrationUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            val profile = profileRepository.getProfile()
            val summaries = activityRepository.listActivitySummaries()
            val zone = timeProvider.zoneId.value
            val today = timeProvider.currentDate()
            val recent = recentEffortActivities(summaries, zone, today)
            val linkedSessions = plans.getLinkedSessionsByActivityId(
                (recent.map { it.id } + listOfNotNull(activityId)).distinct(),
            )
            val efforts = recent.toCalibrationEfforts(zone, linkedSessions)
            val candidate = activityId
                ?.let { activityRepository.openActivity(it) }
                ?.let { stored ->
                    CalibrationCandidateDetector.detect(
                        activity = stored.imported,
                        date = stored.localDate,
                        today = today,
                        linkedSession = linkedSessions[stored.id]?.toCalibrationLink(),
                    )
                }
            _uiState.value = _uiState.value.copy(
                isLoading = false,
                profile = profile,
                form = candidate?.let { prefillForm(it) } ?: CalibrationForm(),
                prefilledFrom = candidate,
                trainingEfforts = efforts,
                isStartToRun = startToRunStore.state.first().isActive,
            )
        }
    }

    fun update(transform: (CalibrationForm) -> CalibrationForm) {
        _uiState.value = _uiState.value.copy(
            form = transform(_uiState.value.form),
            errors = CalibrationFormErrors(),
            result = null,
        )
    }

    fun calculate() {
        val state = _uiState.value
        if (state.isStartToRun) return
        val today = timeProvider.currentDate()
        val errors = CalibrationFormValidator.validate(state.form, today)
        if (!errors.isValid) {
            _uiState.value = state.copy(errors = errors, result = null)
            return
        }
        val result = CalibrationCalculator.calibrate(
            calibrationInput(
                state = state,
                today = today,
                performance = CalibrationFormValidator.toPerformance(state.form, today),
            ) ?: return,
        )
        _uiState.value = state.copy(errors = CalibrationFormErrors(), result = result)
    }

    /**
     * Tier B (R-CAL-02): without a recent performance, estimate threshold pace,
     * VDOT and LTHR from the best sustained training effort already loaded.
     */
    fun estimateFromTraining() {
        val state = _uiState.value
        if (state.isStartToRun) return
        val result = CalibrationCalculator.calibrate(
            calibrationInput(
                state = state,
                today = timeProvider.currentDate(),
                performance = null,
            ) ?: return,
        )
        _uiState.value = state.copy(errors = CalibrationFormErrors(), result = result)
    }

    private fun calibrationInput(
        state: CalibrationUiState,
        today: LocalDate,
        performance: CalibrationPerformance?,
    ): CalibrationInput? {
        val profile = state.profile ?: return null
        return CalibrationInput(
            profile = profile,
            today = today,
            performance = performance,
            // Same list, outdoor subset: the gate and the estimate cannot disagree.
            recentActivitiesWithHeartRateAndPace = state.outdoorEfforts,
            trainingEfforts = state.trainingEfforts,
        )
    }

    fun save() {
        val state = _uiState.value
        if (state.isStartToRun || state.profile == null) return
        val profile = requireNotNull(state.profile)
        val result = state.result ?: return
        if (result.vdot == null && result.thresholdPace == null && result.lthr == null) return
        if (state.isSaving) return

        viewModelScope.launch {
            _uiState.value = state.copy(isSaving = true)
            val today = timeProvider.currentDate()
            val performance = if (result.tier == CalibrationTier.A) {
                runCatching { CalibrationFormValidator.toPerformance(state.form, today) }.getOrNull()
            } else {
                null
            }
            val source = when (result.tier) {
                CalibrationTier.A -> VdotSource.PERFORMANCE
                CalibrationTier.B -> VdotSource.TRAINING_ESTIMATE
                CalibrationTier.C -> null
            }
            profileRepository.saveProfile(
                profile.copy(
                    lactateThresholdHeartRate = result.lthr ?: profile.lactateThresholdHeartRate,
                    thresholdPace = result.thresholdPace ?: profile.thresholdPace,
                    vdot = result.vdot ?: profile.vdot,
                    vdotSource = if (result.vdot != null) source else profile.vdotSource,
                    vdotCalibratedAt = if (result.vdot != null) today else profile.vdotCalibratedAt,
                    vdotReferenceDistanceM = if (result.vdot != null) {
                        performance?.distanceM
                    } else {
                        profile.vdotReferenceDistanceM
                    },
                    vdotReferenceDurationSec = if (result.vdot != null) {
                        performance?.durationSec
                    } else {
                        profile.vdotReferenceDurationSec
                    },
                ),
            )
            // Calibration changes target inputs, so it participates in T4.
            runCatching { evaluateReplan(explicit = false) }
                .onSuccess { evaluation ->
                    when (evaluation) {
                        is EvaluateReplanResult.Unavailable -> planEvaluationStore.clear()
                        else -> planEvaluationStore.publish(evaluation, explicit = false)
                    }
                }
            _uiState.value = _uiState.value.copy(isSaving = false, isSaved = true)
        }
    }

    fun consumeSaved() {
        _uiState.value = _uiState.value.copy(isSaved = false)
    }

    private fun prefillForm(candidate: CalibrationCandidate): CalibrationForm {
        val unit = targetTimeUnitFor(candidate.durationSec)
        return CalibrationForm(
            distanceKm = String.format(Locale.forLanguageTag("pt-BR"), "%.2f", candidate.distanceM / 1_000.0),
            timeParts = targetTimeParts(candidate.durationSec, unit),
            timeUnit = unit,
            date = DateMask.toDigits(candidate.date),
            averageHeartRate = candidate.averageHeartRate.toString(),
        )
    }

    companion object {
        const val ARG_ACTIVITY_ID = "activityId"
    }
}
