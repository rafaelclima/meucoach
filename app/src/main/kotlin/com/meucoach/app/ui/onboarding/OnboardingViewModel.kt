package com.meucoach.app.ui.onboarding

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.meucoach.app.application.EvaluateReplan
import com.meucoach.app.application.EvaluateReplanResult
import com.meucoach.app.replan.ProfilePlanEvaluationStore
import com.meucoach.app.time.TimeProvider
import com.meucoach.app.ui.tutorial.TutorialStore
import com.meucoach.core.data.id.UuidV7
import com.meucoach.core.data.repository.ProfileRepository
import com.meucoach.core.data.start.StartToRunStore
import com.meucoach.core.domain.replan.ReplanIntent
import com.meucoach.core.model.AthleteProfile
import com.meucoach.core.model.SessionDayPreferences
import com.meucoach.core.model.SessionDayRules
import com.meucoach.core.model.TriageResult
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import javax.inject.Inject

data class OnboardingUiState(
    val form: OnboardingForm = OnboardingForm(),
    val step: Int = 0,
    val errors: Map<OnboardingField, String> = emptyMap(),
    val existingProfile: AthleteProfile? = null,
    val isLoading: Boolean = true,
    val isSaving: Boolean = false,
    val isSaved: Boolean = false,
) {
    val isEditing: Boolean get() = existingProfile != null
}

@HiltViewModel
class OnboardingViewModel @Inject constructor(
    private val repository: ProfileRepository,
    private val photoStore: com.meucoach.app.profile.ProfilePhotoStore,
    private val timeProvider: TimeProvider,
    private val evaluateReplan: EvaluateReplan,
    private val planEvaluationStore: ProfilePlanEvaluationStore,
    private val tutorialStore: TutorialStore,
    private val startToRun: StartToRunStore,
) : ViewModel() {
    private val _uiState = MutableStateFlow(OnboardingUiState())
    val uiState: StateFlow<OnboardingUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            val profile = repository.getProfile()
            _uiState.value = OnboardingUiState(
                form = OnboardingValidator.fromProfile(profile),
                existingProfile = profile,
                isLoading = false,
            )
        }
    }

    fun update(transform: (OnboardingForm) -> OnboardingForm) {
        _uiState.value = _uiState.value.copy(
            form = transform(_uiState.value.form),
            errors = emptyMap(),
        )
    }

    fun toggleDay(day: DayOfWeek) {
        update { form ->
            val minutes = form.availabilityMinutes.toMutableMap()
            val removed = minutes.remove(day) != null
            if (!removed) minutes[day] = DEFAULT_DAY_MINUTES
            form.copy(
                availabilityMinutes = minutes,
                preferredLongRunDay = if (removed) {
                    form.preferredLongRunDay?.takeUnless { it == day }
                } else {
                    form.preferredLongRunDay
                },
                preferredQualityDays = if (removed) form.preferredQualityDays - day else form.preferredQualityDays,
            )
        }
    }

    fun updateDayMinutes(day: DayOfWeek, minutes: String) {
        update { form ->
            if (day !in form.availabilityMinutes) {
                form
            } else {
                val digits = minutes.filter { it.isDigit() }
                val parsed = digits.toIntOrNull()
                form.copy(
                    availabilityMinutes = form.availabilityMinutes + (day to digits),
                    preferredLongRunDay = if (parsed == null || parsed < SessionDayRules.MIN_LONG_MINUTES) {
                        form.preferredLongRunDay?.takeUnless { it == day }
                    } else {
                        form.preferredLongRunDay
                    },
                    preferredQualityDays = if (parsed == null || parsed < SessionDayRules.MIN_QUALITY_MINUTES) {
                        form.preferredQualityDays - day
                    } else {
                        form.preferredQualityDays
                    },
                )
            }
        }
    }

    fun setAvatar(uri: android.net.Uri) {
        viewModelScope.launch {
            val path = photoStore.save(uri) ?: return@launch
            val previous = _uiState.value.form.avatarPath
            if (previous.isNotBlank() && previous != path) photoStore.delete(previous)
            update { it.copy(avatarPath = path) }
        }
    }

    fun clearAvatar() {
        val previous = _uiState.value.form.avatarPath
        photoStore.delete(previous)
        update { it.copy(avatarPath = "") }
    }

    /** Jumps to a step after the profile loads (profile-edit deep link). */
    fun goToStep(step: Int) {
        val state = _uiState.value
        if (state.isLoading) return
        val target = step.coerceIn(0, LAST_STEP)
        if (state.step != target) {
            _uiState.value = state.copy(step = target, errors = emptyMap())
        }
    }

    fun next() {
        val state = _uiState.value
        if (state.step >= LAST_STEP) return
        val validation = OnboardingValidator.validateStep(state.step, state.form, timeProvider.currentDate())
        if (!validation.isValid) {
            _uiState.value = state.copy(errors = validation.errors)
            return
        }
        _uiState.value = state.copy(step = state.step + 1, errors = emptyMap())
    }

    fun back() {
        val state = _uiState.value
        if (state.step == 0) return
        _uiState.value = state.copy(step = state.step - 1, errors = emptyMap())
    }

    fun save() {
        val state = _uiState.value
        val today = timeProvider.currentDate()
        val validation = OnboardingValidator.validateAll(state.form, today)
        if (!validation.isValid) {
            _uiState.value = state.copy(
                step = stepFor(validation.errors.keys),
                errors = validation.errors,
            )
            return
        }
        if (state.isSaving) return

        viewModelScope.launch {
            _uiState.value = state.copy(isSaving = true)
            val profile = OnboardingValidator.toProfile(
                form = state.form,
                id = state.existingProfile?.id ?: UuidV7.generate(),
                existing = state.existingProfile,
                today = today,
            )
            repository.saveProfile(profile)
            if (!state.isEditing) {
                val currentStart = startToRun.state.first()
                if (state.form.startToRunOptIn) {
                    val triage = if (state.form.triageAnswers.isPositive) {
                        TriageResult.POSITIVE
                    } else {
                        TriageResult.CLEAR
                    }
                    if (currentStart.isActive) {
                        startToRun.setTriage(triage, today)
                    } else {
                        startToRun.start(today, triage)
                    }
                } else if (currentStart.isActive) {
                    startToRun.stopStart()
                }
            }
            // A fresh profile starts the one-time first-run checklist (BV-02).
            // Edits never reseed it.
            if (state.existingProfile == null) {
                tutorialStore.startChecklist()
            }
            // A changed day preference is an explicit request for the current
            // week (R-PLAN-12); the persisted profile is already the new one, so
            // the intent only makes the week follow it. Other edits keep T4's
            // automatic evaluation.
            val newPreferences = profile.dayPreferences
            val previousPreferences = state.existingProfile?.dayPreferences ?: SessionDayPreferences()
            val preferencesChanged = previousPreferences != newPreferences
            val intent = if (preferencesChanged) {
                ReplanIntent(dayPreferences = newPreferences)
            } else {
                ReplanIntent()
            }
            // Profile edits must evaluate T4 after the write. A first-run
            // onboarding has no week yet, so the store is simply cleared.
            runCatching { evaluateReplan(explicit = preferencesChanged, intent = intent) }
                .onSuccess { result ->
                    when (result) {
                        is EvaluateReplanResult.Unavailable -> planEvaluationStore.clear()
                        else -> planEvaluationStore.publish(result, explicit = preferencesChanged)
                    }
                }
            _uiState.value = _uiState.value.copy(
                isSaving = false,
                isSaved = true,
                existingProfile = profile,
            )
        }
    }

    fun consumeSaved() {
        _uiState.value = _uiState.value.copy(isSaved = false)
    }

    private fun stepFor(fields: Set<OnboardingField>): Int = when {
        fields.any { it in ABOUT_FIELDS || it == OnboardingField.TRIAGE } -> 0
        fields.any { it in GOAL_FIELDS } -> 1
        else -> 2
    }

    companion object {
        const val LAST_STEP = 2
        private const val DEFAULT_DAY_MINUTES = "40"

        private val ABOUT_FIELDS = setOf(
            OnboardingField.NAME,
            OnboardingField.BIRTH_DATE,
            OnboardingField.HEIGHT,
            OnboardingField.WEIGHT,
        )
        private val GOAL_FIELDS = setOf(
            OnboardingField.TARGET_DATE,
            OnboardingField.TARGET_TIME,
            OnboardingField.AVAILABILITY,
            OnboardingField.DAY_PREFERENCES,
        )
    }
}
