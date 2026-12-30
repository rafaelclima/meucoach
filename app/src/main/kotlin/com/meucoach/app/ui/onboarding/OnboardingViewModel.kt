package com.meucoach.app.ui.onboarding

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.meucoach.app.application.EvaluateReplan
import com.meucoach.app.application.EvaluateReplanResult
import com.meucoach.app.application.ProfileCalibrationCandidateLoader
import com.meucoach.app.replan.ProfilePlanEvaluationStore
import com.meucoach.app.time.TimeProvider
import com.meucoach.app.ui.tutorial.TutorialStore
import com.meucoach.core.data.id.UuidV7
import com.meucoach.core.data.repository.ProfileRepository
import com.meucoach.core.data.start.StartToRunStore
import com.meucoach.core.domain.calibration.CalibrationManualCheck
import com.meucoach.core.domain.replan.ReplanIntent
import com.meucoach.core.model.AthleteProfile
import com.meucoach.core.model.Pace
import com.meucoach.core.model.SessionDayPreferences
import com.meucoach.core.model.SessionDayRules
import com.meucoach.core.model.TriageResult
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject

data class ManualCalibrationConfirmation(
    val manualLthr: Int?,
    val manualPace: Pace?,
    val candidateLthr: Int?,
    val candidatePace: Pace?,
    val lthrDeltaBpm: Int?,
    val paceDeltaSecPerKm: Int?,
)

data class OnboardingUiState(
    val form: OnboardingForm = OnboardingForm(),
    val step: Int = 0,
    val errors: Map<OnboardingField, String> = emptyMap(),
    val existingProfile: AthleteProfile? = null,
    val isLoading: Boolean = true,
    val isSaving: Boolean = false,
    val isSaved: Boolean = false,
    /** Explicit confirmation required before saving a divergent manual threshold. */
    val manualCalibrationConfirmation: ManualCalibrationConfirmation? = null,
    /** ADR 0103 fatia 2: Tier A preview from the declared last race, when eligible. */
    val lastRacePreview: String? = null,
    /** Friendly photo import failure; kept until the next edit attempt. */
    val photoError: String? = null,
    /** True while a picked photo is being copied into the draft store. */
    val isPhotoSaving: Boolean = false,
    /** Friendly persistence failure; the current draft can be retried as-is. */
    val saveError: String? = null,
) {
    val isEditing: Boolean get() = existingProfile != null
}

@Suppress("LongParameterList")
@HiltViewModel
class OnboardingViewModel @Inject constructor(
    private val repository: ProfileRepository,
    private val photoStore: com.meucoach.app.profile.ProfilePhotoStore,
    private val timeProvider: TimeProvider,
    private val evaluateReplan: EvaluateReplan,
    private val planEvaluationStore: ProfilePlanEvaluationStore,
    private val tutorialStore: TutorialStore,
    private val startToRun: StartToRunStore,
    private val calibrationCandidateLoader: ProfileCalibrationCandidateLoader,
) : ViewModel() {
    private val _uiState = MutableStateFlow(OnboardingUiState())
    val uiState: StateFlow<OnboardingUiState> = _uiState.asStateFlow()

    private var photoJob: Job? = null

    /** Avatar path persisted in the loaded/saved profile; deleted only after a save commits a replacement. */
    private var persistedAvatarPath: String? = null

    /** Photo files created by this editing session that no successful save has committed yet. */
    private val draftAvatarPaths = mutableSetOf<String>()

    init {
        viewModelScope.launch {
            val profile = repository.getProfile()
            persistedAvatarPath = profile?.avatarPath?.takeIf { it.isNotBlank() }
            _uiState.value = OnboardingUiState(
                form = OnboardingValidator.fromProfile(profile),
                existingProfile = profile,
                isLoading = false,
            )
        }
    }

    fun update(transform: (OnboardingForm) -> OnboardingForm) {
        if (_uiState.value.isSaving) return
        var form = transform(_uiState.value.form)
        // ADR 0103 fatia 2: while the user has not picked an experience chip,
        // the declared routine keeps suggesting the starting level.
        if (form.alreadyRunning && !form.experienceTouched) {
            suggestedExperience(form)?.let { form = form.copy(experience = it) }
        }
        _uiState.value = _uiState.value.copy(
            form = form,
            errors = emptyMap(),
            manualCalibrationConfirmation = null,
            lastRacePreview = lastRacePreviewText(form, timeProvider.currentDate()),
            photoError = null,
            saveError = null,
        )
    }

    fun toggleDay(day: DayOfWeek) {
        update { form ->
            val minutes = form.availabilityMinutes.toMutableMap()
            val removed = minutes.remove(day) != null
            if (!removed) minutes[day] = seededDayMinutes(form)?.toString() ?: DEFAULT_DAY_MINUTES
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

    /**
     * ADR 0103 fatia 2: picking the preferred long-run day raises that day to
     * the declared current long run when it is larger — the declared routine
     * is the floor the plan starts from, never invented beyond it.
     */
    fun selectPreferredLongRunDay(day: DayOfWeek?) {
        update { form ->
            if (day == null) {
                form.copy(preferredLongRunDay = null)
            } else {
                val current = form.availabilityMinutes[day]?.toIntOrNull()
                val declaredLong = if (form.alreadyRunning) {
                    form.currentLongRunMinutes.toIntOrNull()
                } else {
                    null
                }
                val elevated = if (declaredLong != null && (current == null || declaredLong > current)) {
                    declaredLong.toString()
                } else {
                    form.availabilityMinutes[day]
                }
                form.copy(
                    preferredLongRunDay = day,
                    availabilityMinutes = if (elevated != null) {
                        form.availabilityMinutes + (day to elevated)
                    } else {
                        form.availabilityMinutes
                    },
                )
            }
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

    /**
     * Picks a new photo as a draft: the file is stored, but neither the
     * persisted photo nor earlier drafts are deleted until a profile save
     * commits the choice (or the edit is discarded).
     */
    fun setAvatar(uri: android.net.Uri) {
        val state = _uiState.value
        if (state.isLoading || state.isSaving) return
        photoJob?.cancel()
        _uiState.value = state.copy(isPhotoSaving = true, photoError = null)
        photoJob = viewModelScope.launch {
            try {
                val path = photoStore.save(uri)
                if (currentCoroutineContext()[Job] !== photoJob) {
                    // Superseded by a newer pick: keep the file tracked as a
                    // draft so discarding/committing still cleans it up.
                    if (path != null) draftAvatarPaths += path
                    return@launch
                }
                val current = _uiState.value
                if (path == null) {
                    _uiState.value = current.copy(isPhotoSaving = false, photoError = PHOTO_ERROR_MESSAGE)
                } else {
                    draftAvatarPaths += path
                    _uiState.value = current.copy(
                        form = current.form.copy(avatarPath = path),
                        isPhotoSaving = false,
                        photoError = null,
                    )
                }
            } catch (cancellation: CancellationException) {
                if (currentCoroutineContext()[Job] === photoJob) {
                    _uiState.value = _uiState.value.copy(isPhotoSaving = false)
                }
                throw cancellation
            }
        }
    }

    /** Clears the draft choice only; the persisted file is deleted after a committed save. */
    fun clearAvatar() {
        val state = _uiState.value
        if (state.isLoading || state.isSaving) return
        photoJob?.cancel()
        photoJob = null
        _uiState.value = state.copy(
            form = state.form.copy(avatarPath = ""),
            isPhotoSaving = false,
            photoError = null,
        )
    }

    /**
     * Discards uncommitted photo drafts (cancel/back navigation). The persisted
     * photo is never touched here; committed drafts are no longer tracked.
     */
    internal fun discardUncommittedAvatarDrafts() {
        photoJob?.cancel()
        photoJob = null
        draftAvatarPaths.forEach { path ->
            if (path != persistedAvatarPath) photoStore.delete(path)
        }
        draftAvatarPaths.clear()
        if (_uiState.value.isPhotoSaving) {
            _uiState.value = _uiState.value.copy(isPhotoSaving = false)
        }
    }

    override fun onCleared() {
        discardUncommittedAvatarDrafts()
        super.onCleared()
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
        if (state.isSaving) return
        val today = timeProvider.currentDate()
        val pendingPhoto = photoJob?.takeIf { it.isActive }
        if (pendingPhoto != null) {
            // Freeze edits now; the photo job updates the form while this save
            // waits for it, so the persisted avatarPath can never go stale.
            _uiState.value = state.copy(
                isSaving = true,
                manualCalibrationConfirmation = null,
                saveError = null,
            )
            viewModelScope.launch {
                pendingPhoto.join()
                persistValidated(today)
            }
            return
        }
        val validation = OnboardingValidator.validateAll(state.form, today)
        if (!validation.isValid) {
            _uiState.value = state.copy(
                step = stepFor(validation.errors.keys),
                errors = validation.errors,
            )
            return
        }

        _uiState.value = state.copy(
            isSaving = true,
            manualCalibrationConfirmation = null,
            saveError = null,
        )
        viewModelScope.launch { persistValidated(today) }
    }

    /** User explicitly confirms a manual threshold edit that diverges from the estimate. */
    fun confirmManualCalibration() {
        val state = _uiState.value
        if (state.manualCalibrationConfirmation == null || state.isSaving) return
        val today = timeProvider.currentDate()
        val validation = OnboardingValidator.validateAll(state.form, today)
        if (!validation.isValid) {
            _uiState.value = state.copy(
                step = stepFor(validation.errors.keys),
                errors = validation.errors,
                manualCalibrationConfirmation = null,
            )
            return
        }
        val pendingPhoto = photoJob?.takeIf { it.isActive }
        _uiState.value = state.copy(
            isSaving = true,
            manualCalibrationConfirmation = null,
            saveError = null,
        )
        viewModelScope.launch {
            pendingPhoto?.join()
            persistProfileGuarded(today)
        }
    }

    @Suppress("SwallowedException") // Any validation failure maps to a neutral retry message; no payload is logged.
    private suspend fun persistValidated(today: LocalDate) {
        val current = _uiState.value
        val validation = OnboardingValidator.validateAll(current.form, today)
        if (!validation.isValid) {
            _uiState.value = current.copy(
                isSaving = false,
                step = stepFor(validation.errors.keys),
                errors = validation.errors,
                manualCalibrationConfirmation = null,
            )
            return
        }
        try {
            if (needsManualCalibrationConfirmation(current, today)) return
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (error: Exception) {
            _uiState.value = _uiState.value.copy(isSaving = false, saveError = SAVE_ERROR_MESSAGE)
            return
        }
        persistProfileGuarded(today)
    }

    @Suppress("SwallowedException") // Any persistence failure maps to a neutral retry message; no payload is logged.
    private suspend fun persistProfileGuarded(today: LocalDate) {
        try {
            persistProfile(_uiState.value, today)
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (error: Exception) {
            _uiState.value = _uiState.value.copy(isSaving = false, saveError = SAVE_ERROR_MESSAGE)
        }
    }

    /** Dismisses the confirmation and lets the user review the manual values. */
    fun cancelManualCalibration() {
        _uiState.value = _uiState.value.copy(manualCalibrationConfirmation = null)
    }

    private suspend fun needsManualCalibrationConfirmation(state: OnboardingUiState, today: LocalDate): Boolean {
        val existing = state.existingProfile ?: return false
        val manualLthr = state.form.lactateThresholdHeartRate.toIntOrNull()
        val manualPace = OnboardingValidator.parseThresholdPace(state.form.thresholdPace)
        val changed = manualLthr != existing.lactateThresholdHeartRate ||
            manualPace != existing.thresholdPace
        if (!changed) return false
        val zone = runCatching { ZoneId.of(existing.timezone) }.getOrNull() ?: timeProvider.zoneId.value
        val candidate = calibrationCandidateLoader.load(existing, today, zone)
        val divergence = CalibrationManualCheck.check(manualLthr, manualPace, candidate)
        if (divergence?.isDivergent != true) return false
        _uiState.value = state.copy(
            isSaving = false,
            manualCalibrationConfirmation = ManualCalibrationConfirmation(
                manualLthr = manualLthr,
                manualPace = manualPace,
                candidateLthr = divergence.candidateLthr,
                candidatePace = divergence.candidateThresholdPace,
                lthrDeltaBpm = divergence.lthrDeltaBpm,
                paceDeltaSecPerKm = divergence.paceDeltaSecPerKm,
            ),
        )
        return true
    }

    private suspend fun persistProfile(state: OnboardingUiState, today: LocalDate) {
        val profile = OnboardingValidator.toProfile(
            form = state.form,
            id = state.existingProfile?.id ?: UuidV7.generate(),
            existing = state.existingProfile,
            today = today,
        )
        repository.saveProfile(profile)
        // The profile now points at the chosen avatar (or none): only now may
        // the replaced persisted file and superseded drafts be deleted.
        commitAvatarDrafts(profile)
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
            manualCalibrationConfirmation = null,
        )
    }

    fun consumeSaved() {
        _uiState.value = _uiState.value.copy(isSaved = false)
    }

    private fun commitAvatarDrafts(profile: AthleteProfile) {
        val persistedPath = profile.avatarPath?.takeIf { it.isNotBlank() }
        val replacedPath = persistedAvatarPath
        if (replacedPath != null && replacedPath != persistedPath) {
            photoStore.delete(replacedPath)
        }
        draftAvatarPaths.filter { it != persistedPath }.forEach { photoStore.delete(it) }
        draftAvatarPaths.clear()
        persistedAvatarPath = persistedPath
    }

    private fun stepFor(fields: Set<OnboardingField>): Int = when {
        fields.any { it in ABOUT_FIELDS || it == OnboardingField.TRIAGE } -> 0
        fields.any { it in GOAL_FIELDS } -> 1
        else -> 2
    }

    companion object {
        const val LAST_STEP = 2
        private const val DEFAULT_DAY_MINUTES = "40"
        private const val PHOTO_ERROR_MESSAGE = "Não foi possível usar essa foto. Escolha outra imagem."
        private const val SAVE_ERROR_MESSAGE = "Não foi possível salvar o perfil. Tente novamente."

        private val ABOUT_FIELDS = setOf(
            OnboardingField.NAME,
            OnboardingField.BIRTH_DATE,
            OnboardingField.HEIGHT,
            OnboardingField.WEIGHT,
            OnboardingField.ALREADY_RUNNING,
            OnboardingField.CURRENT_DAYS_PER_WEEK,
            OnboardingField.CURRENT_MINUTES_PER_WEEK,
            OnboardingField.CURRENT_LONG_RUN_MINUTES,
            OnboardingField.LAST_RACE_DISTANCE,
            OnboardingField.LAST_RACE_TIME,
            OnboardingField.LAST_RACE_DATE,
        )
        private val GOAL_FIELDS = setOf(
            OnboardingField.TARGET_DATE,
            OnboardingField.TARGET_TIME,
            OnboardingField.AVAILABILITY,
            OnboardingField.DAY_PREFERENCES,
        )
    }
}
