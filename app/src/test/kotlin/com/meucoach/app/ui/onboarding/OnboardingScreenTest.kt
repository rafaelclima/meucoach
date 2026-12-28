package com.meucoach.app.ui.onboarding

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextInputSelection
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.unit.Density
import com.meucoach.app.ui.common.TargetTimeParts
import com.meucoach.app.ui.common.TargetTimeUnit
import com.meucoach.core.designsystem.theme.McTheme
import com.meucoach.core.model.GoalType
import com.meucoach.core.model.Pace
import org.assertj.core.api.Assertions.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class OnboardingScreenTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `shows the first step and continues`() {
        var continued = false
        setContent(state = step(0), onNext = { continued = true })

        compose.onNodeWithText("Vamos nos conhecer").assertIsDisplayed()
        compose.onNodeWithTag("onboarding-list")
            .performScrollToNode(hasText("Data de nascimento (obrigatório)"))
        compose.onNodeWithText("Data de nascimento (obrigatório)").assertIsDisplayed()
        compose.onNodeWithText("Continuar").performClick()

        assertThat(continued).isTrue()
    }

    @Test
    fun `explains the product before asking for data`() {
        setContent(state = step(0))

        compose.onNodeWithTag("onboarding-promise").assertIsDisplayed()
        compose.onNodeWithText("Seu treino, com um porquê.").assertIsDisplayed()
        compose.onNodeWithText("Você pode começar sem relógio, Health Connect ou IA.").assertIsDisplayed()
        compose.onNodeWithTag("onboarding-list")
            .performScrollToNode(hasText("Nome e nascimento são obrigatórios; o resto é opcional."))
        compose.onNodeWithText("Nome e nascimento são obrigatórios; o resto é opcional.").assertIsDisplayed()
    }

    @Test
    fun `marks required and optional profile fields`() {
        setContent(state = step(0))

        compose.onNodeWithTag("onboarding-list")
            .performScrollToNode(hasText("Seu nome (obrigatório)"))
        compose.onNodeWithText("Seu nome (obrigatório)").assertIsDisplayed()
        compose.onNodeWithTag("onboarding-list")
            .performScrollToNode(hasText("Sexo (opcional)"))
        compose.onNodeWithText("Sexo (opcional)").assertIsDisplayed()
        compose.onNodeWithTag("onboarding-list")
            .performScrollToNode(hasText("Altura (opcional)"))
        compose.onNodeWithText("Altura (opcional)").assertIsDisplayed()
        compose.onNodeWithText("Peso (opcional)").assertIsDisplayed()
    }

    @Test
    fun `does not repeat the promise while editing`() {
        setContent(state = step(0).copy(existingProfile = existingProfile()), onCancel = {})

        compose.onNodeWithTag("onboarding-promise").assertDoesNotExist()
    }

    @Test
    fun `editing names the goal step after the days too`() {
        setContent(state = step(1).copy(existingProfile = existingProfile(), form = form()))

        compose.onNodeWithText("Objetivo e dias").assertIsDisplayed()
    }

    @Test
    fun `shows goal and availability on the second step`() {
        setContent(state = step(1).copy(form = form(goalType = GoalType.FIVE_K)))

        compose.onNodeWithText("Qual é o seu objetivo?").assertIsDisplayed()
        compose.onNodeWithText("5 km").assertIsDisplayed()
        compose.onNodeWithTag("onboarding-list").performScrollToNode(hasText("Disponibilidade"))
        compose.onNodeWithText("Disponibilidade").assertIsDisplayed()
    }

    @Test
    fun `availability copy says minutes are a ceiling`() {
        setContent(state = step(1))

        compose.onNodeWithTag("onboarding-list")
            .performScrollToNode(hasText("Os minutos são um teto", substring = true))
        compose.onNodeWithText("Os minutos são um teto", substring = true).assertIsDisplayed()
    }

    @Test
    fun `experience copy says the level changes stimuli from build`() {
        setContent(state = step(0))

        compose.onNodeWithTag("onboarding-list")
            .performScrollToNode(hasText("O nível muda os estímulos a partir da fase de construção", substring = true))
        compose.onNodeWithText("O nível muda os estímulos a partir da fase de construção", substring = true)
            .assertIsDisplayed()
    }

    @Test
    fun `shows the save action on the last step`() {
        var saved = false
        setContent(state = step(2), onSave = { saved = true })

        compose.onNodeWithText("Sua rotina").assertIsDisplayed()
        compose.onNodeWithText("Salvar perfil").performClick()

        assertThat(saved).isTrue()
    }

    @Test
    fun `shows validation errors`() {
        setContent(
            state = step(0).copy(errors = mapOf(OnboardingField.BIRTH_DATE to "Use dd/mm/aaaa.")),
        )

        compose.onNodeWithTag("onboarding-list")
            .performScrollToNode(hasText("Use dd/mm/aaaa."))
        compose.onNodeWithText("Use dd/mm/aaaa.").assertIsDisplayed()
    }

    @Test
    fun `shows and triggers cancel while editing`() {
        var cancelled = false
        setContent(state = step(0).copy(existingProfile = existingProfile()), onCancel = { cancelled = true })

        compose.onNodeWithText("EDITAR PERFIL").assertIsDisplayed()
        compose.onNodeWithText("Cancelar").performClick()

        assertThat(cancelled).isTrue()
    }

    @Test
    fun `shows loading without the form`() {
        setContent(state = OnboardingUiState(), onNext = {})

        compose.onNodeWithText("Vamos nos conhecer").assertDoesNotExist()
    }

    @Test
    fun `formats the birth date while typing`() {
        var state by mutableStateOf(step(0))
        compose.setContent {
            McTheme(darkTheme = true) {
                OnboardingContent(
                    state = state,
                    onUpdate = { transform -> state = state.copy(form = transform(state.form)) },
                    onNext = {},
                    onBack = {},
                    onSave = {},
                    onToggleDay = {},
                    onDayMinutes = { _, _ -> },
                )
            }
        }

        compose.onNodeWithTag("onboarding-list")
            .performScrollToNode(hasTestTag("birth-date-field"))
        compose.onNodeWithTag("birth-date-field").performTextInput("01111988")

        compose.onNodeWithTag("birth-date-field").assertTextContains("01/11/1988")
        assertThat(state.form.birthDate).isEqualTo("01111988")
    }

    @Test
    fun `edits the target time with explicit segments and converts the unit`() {
        var state by mutableStateOf(step(1))
        compose.setContent {
            McTheme(darkTheme = true) {
                OnboardingContent(
                    state = state,
                    onUpdate = { transform -> state = state.copy(form = transform(state.form)) },
                    onNext = {},
                    onBack = {},
                    onSave = {},
                    onToggleDay = {},
                    onDayMinutes = { _, _ -> },
                )
            }
        }

        compose.onNodeWithTag("onboarding-list").performScrollToNode(hasTestTag("target-time-minutes"))
        compose.onNodeWithTag("target-time-minutes").performTextInput("90")
        compose.onNodeWithTag("target-time-seconds").performTextInput("30")
        compose.onNodeWithTag("target-time-unit-hours").performClick()

        compose.onNodeWithTag("target-time-hours").assertTextContains("1")
        compose.onNodeWithTag("target-time-minutes").assertTextContains("30")
        compose.onNodeWithTag("target-time-seconds").assertTextContains("30")
        assertThat(state.form.targetTimeParts).isEqualTo(TargetTimeParts(hours = "1", minutes = "30", seconds = "30"))
        assertThat(state.form.targetTimeUnit).isEqualTo(TargetTimeUnit.HOURS)
    }

    @Test
    fun `keeps digits in place when editing the birth date in the middle`() {
        var state by mutableStateOf(step(0))
        compose.setContent {
            McTheme(darkTheme = true) {
                OnboardingContent(
                    state = state,
                    onUpdate = { transform -> state = state.copy(form = transform(state.form)) },
                    onNext = {},
                    onBack = {},
                    onSave = {},
                    onToggleDay = {},
                    onDayMinutes = { _, _ -> },
                )
            }
        }

        compose.onNodeWithTag("onboarding-list")
            .performScrollToNode(hasTestTag("birth-date-field"))
        compose.onNodeWithTag("birth-date-field").performTextInput("01011990")
        compose.onNodeWithTag("birth-date-field").performTextInputSelection(TextRange(2))
        compose.onNodeWithTag("birth-date-field").performTextInput("2")

        assertThat(state.form.birthDate).isEqualTo("01201199")
        compose.onNodeWithTag("birth-date-field").assertTextContains("01/20/1199")
    }

    @Test
    @Config(qualifiers = "w360dp-h800dp-xxhdpi")
    fun `keeps the target time usable at 200 percent font`() {
        var state by mutableStateOf(step(1))
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale = 2f)) {
                McTheme(darkTheme = true) {
                    OnboardingContent(
                        state = state,
                        onUpdate = { transform -> state = state.copy(form = transform(state.form)) },
                        onNext = {},
                        onBack = {},
                        onSave = {},
                        onToggleDay = {},
                        onDayMinutes = { _, _ -> },
                    )
                }
            }
        }

        compose.onNodeWithTag("onboarding-list").performScrollToNode(hasTestTag("target-time-minutes"))
        compose.onNodeWithTag("target-time-mask").assertIsDisplayed()
        compose.onNodeWithTag("target-time-unit-minutes").assertIsDisplayed()
        compose.onNodeWithTag("target-time-minutes").assertIsDisplayed()
        compose.onNodeWithTag("target-time-seconds").assertIsDisplayed()
    }

    @Test
    fun `picks a timezone from a searchable list`() {
        var state by mutableStateOf(step(2))
        compose.setContent {
            McTheme(darkTheme = true) {
                OnboardingContent(
                    state = state,
                    onUpdate = { transform -> state = state.copy(form = transform(state.form)) },
                    onNext = {},
                    onBack = {},
                    onSave = {},
                    onToggleDay = {},
                    onDayMinutes = { _, _ -> },
                )
            }
        }

        compose.onNodeWithTag("onboarding-list").performScrollToNode(hasTestTag("timezone-field"))
        compose.onNodeWithTag("timezone-field").performClick()
        compose.onNodeWithTag("selection-search").performTextInput("noronha")
        compose.onNodeWithText("Fernando de Noronha").assertIsDisplayed()
        compose.onNodeWithText("Fernando de Noronha").performClick()

        assertThat(state.form.timezone).isEqualTo("America/Noronha")
    }

    @Test
    fun `edits the manual lactate threshold heart rate`() {
        var state by mutableStateOf(step(2))
        compose.setContent {
            McTheme(darkTheme = true) {
                OnboardingContent(
                    state = state,
                    onUpdate = { transform -> state = state.copy(form = transform(state.form)) },
                    onNext = {},
                    onBack = {},
                    onSave = {},
                    onToggleDay = {},
                    onDayMinutes = { _, _ -> },
                )
            }
        }

        compose.onNodeWithTag("onboarding-list").performScrollToNode(hasTestTag("profile-lthr-field"))
        compose.onNodeWithTag("profile-lthr-field").performTextInput("178")

        assertThat(state.form.lactateThresholdHeartRate).isEqualTo("178")
    }

    @Test
    fun `edits the manual threshold pace`() {
        var state by mutableStateOf(step(2))
        compose.setContent {
            McTheme(darkTheme = true) {
                OnboardingContent(
                    state = state,
                    onUpdate = { transform -> state = state.copy(form = transform(state.form)) },
                    onNext = {},
                    onBack = {},
                    onSave = {},
                    onToggleDay = {},
                    onDayMinutes = { _, _ -> },
                )
            }
        }

        compose.onNodeWithTag("onboarding-list")
            .performScrollToNode(hasTestTag("profile-threshold-pace-field"))
        compose.onNodeWithTag("profile-threshold-pace-field").performTextInput("0610")

        compose.onNodeWithTag("profile-threshold-pace-field").assertTextContains("06:10")
        assertThat(state.form.thresholdPace).isEqualTo("0610")
    }

    @Test
    fun `shows the manual calibration confirmation and calls the explicit actions`() {
        var confirmed = false
        var cancelled = false
        compose.setContent {
            McTheme(darkTheme = true) {
                OnboardingContent(
                    state = OnboardingUiState(
                        isLoading = false,
                        step = 2,
                        form = form(),
                        manualCalibrationConfirmation = ManualCalibrationConfirmation(
                            manualLthr = 185,
                            manualPace = Pace.fromSecondsPerKm(376),
                            candidateLthr = 164,
                            candidatePace = Pace.fromSecondsPerKm(376),
                            lthrDeltaBpm = 21,
                            paceDeltaSecPerKm = 0,
                        ),
                    ),
                    onUpdate = {},
                    onNext = {},
                    onBack = {},
                    onSave = {},
                    onToggleDay = {},
                    onDayMinutes = { _, _ -> },
                    onConfirmManualCalibration = { confirmed = true },
                    onCancelManualCalibration = { cancelled = true },
                )
            }
        }

        compose.onNodeWithTag("manual-calibration-confirm-dialog").assertIsDisplayed()
        compose.onNodeWithText("você informou 185 bpm", substring = true).assertIsDisplayed()
        compose.onNodeWithTag("manual-calibration-confirm").performClick()
        compose.onNodeWithTag("manual-calibration-cancel").performClick()

        assertThat(confirmed).isTrue()
        assertThat(cancelled).isTrue()
    }

    @Test
    fun `formats the habitual training time with a colon while typing`() {
        var state by mutableStateOf(step(2))
        compose.setContent {
            McTheme(darkTheme = true) {
                OnboardingContent(
                    state = state,
                    onUpdate = { transform -> state = state.copy(form = transform(state.form)) },
                    onNext = {},
                    onBack = {},
                    onSave = {},
                    onToggleDay = {},
                    onDayMinutes = { _, _ -> },
                )
            }
        }

        compose.onNodeWithTag("onboarding-list")
            .performScrollToNode(hasTestTag("profile-training-time-field"))
        compose.onNodeWithTag("profile-training-time-field").performTextInput("0400")

        compose.onNodeWithTag("profile-training-time-field").assertTextContains("04:00")
        assertThat(state.form.preferredTrainingTime).isEqualTo("0400")
    }

    // ADR 0103 fatia 2: the "already running" branch on step 0.

    @Test
    fun `already running switch reveals the current routine fields`() {
        var state by mutableStateOf(step(0))
        compose.setContent {
            McTheme(darkTheme = true) {
                OnboardingContent(
                    state = state,
                    onUpdate = { transform -> state = state.copy(form = transform(state.form)) },
                    onNext = {},
                    onBack = {},
                    onSave = {},
                    onToggleDay = {},
                    onDayMinutes = { _, _ -> },
                )
            }
        }

        compose.onNodeWithTag("onboarding-list")
            .performScrollToNode(hasTestTag("regular-runner-opt-in"))
        compose.onNodeWithTag("regular-runner-opt-in").performClick()

        assertThat(state.form.alreadyRunning).isTrue()
        compose.onNodeWithTag("onboarding-list")
            .performScrollToNode(hasTestTag("current-days-field"))
        compose.onNodeWithTag("current-days-field").assertIsDisplayed()
        compose.onNodeWithTag("current-long-run-field").assertExists()
        compose.onNodeWithTag("last-race-date-field").assertExists()
    }

    @Test
    fun `already running branch is hidden while editing the profile`() {
        setContent(state = step(0).copy(existingProfile = existingProfile()))

        compose.onNodeWithTag("regular-runner-card").assertDoesNotExist()
    }

    @Test
    fun `already running branch is hidden when the athlete cannot run twenty minutes`() {
        setContent(state = step(0).copy(form = form().copy(runAnswer = RunAnswer.CANNOT_RUN_20)))

        compose.onNodeWithTag("regular-runner-card").assertDoesNotExist()
    }

    @Test
    fun `shows the last race calibration preview when provided`() {
        val previewState = step(0).copy(
            form = form().copy(alreadyRunning = true),
            lastRacePreview = "Com essa prova, o ritmo de limiar estimado é 5:57/km (VDOT 31.0) " +
                "e será aplicado ao salvar.",
        )
        setContent(state = previewState)

        compose.onNodeWithTag("onboarding-list")
            .performScrollToNode(hasTestTag("last-race-preview"))
        compose.onNodeWithTag("last-race-preview").assertIsDisplayed()
    }

    private fun setContent(
        state: OnboardingUiState,
        onNext: () -> Unit = {},
        onBack: () -> Unit = {},
        onSave: () -> Unit = {},
        onCancel: (() -> Unit)? = null,
    ) {
        compose.setContent {
            McTheme(darkTheme = true) {
                OnboardingContent(
                    state = state,
                    onUpdate = {},
                    onNext = onNext,
                    onBack = onBack,
                    onSave = onSave,
                    onToggleDay = {},
                    onDayMinutes = { _, _ -> },
                    onCancel = onCancel,
                )
            }
        }
    }

    @Test
    fun `shows preferred day chips only for available days with minutes`() {
        val form = form().copy(
            availabilityMinutes = mapOf(
                java.time.DayOfWeek.MONDAY to "40",
                java.time.DayOfWeek.SATURDAY to "90",
            ),
        )
        setContent(state = step(1).copy(form = form))

        compose.onNodeWithTag("onboarding-list")
            .performScrollToNode(hasTestTag("day-pref-long-MONDAY"))
        compose.onNodeWithTag("day-pref-long-MONDAY").assertIsDisplayed()
        compose.onNodeWithTag("day-pref-long-MONDAY").assertTextContains("Seg · 40 min livres")
        compose.onNodeWithTag("onboarding-list")
            .performScrollToNode(hasTestTag("day-pref-long-SATURDAY"))
        compose.onNodeWithTag("day-pref-long-SATURDAY").assertIsDisplayed()
        compose.onNodeWithTag("day-pref-long-SATURDAY").assertTextContains("Sáb · 90 min livres")
        compose.onNodeWithTag("day-pref-long-TUESDAY").assertDoesNotExist()
        compose.onNodeWithTag("onboarding-list")
            .performScrollToNode(hasTestTag("day-pref-clear-long"))
        compose.onNodeWithTag("day-pref-clear-long").assertIsDisplayed()
        compose.onNodeWithTag("onboarding-list")
            .performScrollToNode(hasTestTag("day-pref-clear-quality"))
        compose.onNodeWithTag("day-pref-clear-quality").assertIsDisplayed()
    }

    @Test
    fun `disables days below the minimum with a reason`() {
        val form = form().copy(
            availabilityMinutes = mapOf(
                java.time.DayOfWeek.MONDAY to "20",
                java.time.DayOfWeek.SATURDAY to "90",
            ),
        )
        setContent(state = step(1).copy(form = form))

        compose.onNodeWithTag("onboarding-list")
            .performScrollToNode(hasTestTag("day-pref-long-MONDAY"))
        compose.onNodeWithTag("day-pref-long-MONDAY").assertIsNotEnabled()
        compose.onNodeWithTag("day-pref-long-SATURDAY").assertIsEnabled()
        compose.onNodeWithTag("onboarding-list")
            .performScrollToNode(hasTestTag("day-pref-quality-MONDAY"))
        compose.onNodeWithTag("day-pref-quality-MONDAY").assertIsNotEnabled()
    }

    @Test
    fun `disables remaining quality days after two are chosen`() {
        val form = form().copy(
            availabilityMinutes = mapOf(
                java.time.DayOfWeek.MONDAY to "40",
                java.time.DayOfWeek.TUESDAY to "40",
                java.time.DayOfWeek.WEDNESDAY to "40",
            ),
            preferredQualityDays = setOf(
                java.time.DayOfWeek.MONDAY,
                java.time.DayOfWeek.TUESDAY,
            ),
        )
        setContent(state = step(1).copy(form = form))

        compose.onNodeWithTag("onboarding-list")
            .performScrollToNode(hasTestTag("day-pref-quality-WEDNESDAY"))
        compose.onNodeWithTag("day-pref-quality-MONDAY").assertIsEnabled()
        compose.onNodeWithTag("day-pref-quality-WEDNESDAY").assertIsNotEnabled()
    }

    @Test
    fun `clears preferences and shows the beginner note`() {
        var state by androidx.compose.runtime.mutableStateOf(
            step(1).copy(
                form = form().copy(
                    availabilityMinutes = mapOf(
                        java.time.DayOfWeek.MONDAY to "40",
                        java.time.DayOfWeek.SATURDAY to "90",
                    ),
                    experience = com.meucoach.core.model.Experience.BEGINNER,
                    preferredLongRunDay = java.time.DayOfWeek.SATURDAY,
                    preferredQualityDays = setOf(java.time.DayOfWeek.MONDAY),
                ),
            ),
        )
        compose.setContent {
            McTheme(darkTheme = true) {
                OnboardingContent(
                    state = state,
                    onUpdate = { transform -> state = state.copy(form = transform(state.form)) },
                    onNext = {},
                    onBack = {},
                    onSave = {},
                    onToggleDay = {},
                    onDayMinutes = { _, _ -> },
                )
            }
        }

        compose.onNodeWithTag("onboarding-list")
            .performScrollToNode(hasTestTag("day-pref-clear-long"))
        compose.onNodeWithTag("onboarding-list")
            .performScrollToNode(hasText("No seu nível, a semana pode não ter treino forte", substring = true))
        compose.onNodeWithText(
            "No seu nível, a semana pode não ter treino forte",
            substring = true,
        ).assertIsDisplayed()
        compose.onNodeWithTag("onboarding-list")
            .performScrollToNode(hasTestTag("day-pref-clear-long"))
        compose.onNodeWithTag("day-pref-clear-long").performClick()
        compose.onNodeWithTag("onboarding-list")
            .performScrollToNode(hasTestTag("day-pref-clear-quality"))
        compose.onNodeWithTag("day-pref-clear-quality").performClick()

        org.assertj.core.api.Assertions.assertThat(state.form.preferredLongRunDay).isNull()
        org.assertj.core.api.Assertions.assertThat(state.form.preferredQualityDays).isEmpty()
    }

    @Test
    fun `shows the day preference error with an accessible tag`() {
        val form = form().copy(
            availabilityMinutes = mapOf(
                java.time.DayOfWeek.MONDAY to "40",
                java.time.DayOfWeek.SATURDAY to "90",
            ),
        )
        setContent(
            state = step(1).copy(
                form = form,
                errors = mapOf(
                    OnboardingField.DAY_PREFERENCES to
                        "O treino forte não pode ficar no dia do longão nem ao lado dele.",
                ),
            ),
        )

        compose.onNodeWithTag("onboarding-list")
            .performScrollToNode(hasTestTag("day-pref-error"))
        compose.onNodeWithTag("day-pref-error").assertIsDisplayed()
        compose.onNodeWithText(
            "O treino forte não pode ficar no dia do longão nem ao lado dele.",
        ).assertIsDisplayed()
    }

    @Test
    fun `hides the preference section without availability`() {
        setContent(state = step(1).copy(form = form()))

        compose.onNodeWithText("Dias preferidos (opcional)").assertDoesNotExist()
        compose.onNodeWithTag("day-pref-clear-long").assertDoesNotExist()
    }

    @Test
    fun `announces chips with day minutes and group`() {
        val form = form().copy(
            availabilityMinutes = mapOf(
                java.time.DayOfWeek.MONDAY to "40",
                java.time.DayOfWeek.SATURDAY to "90",
            ),
            preferredLongRunDay = java.time.DayOfWeek.SATURDAY,
        )
        setContent(state = step(1).copy(form = form))

        compose.onNodeWithTag("onboarding-list")
            .performScrollToNode(hasTestTag("day-pref-long-SATURDAY"))
        compose.onNodeWithContentDescription("Sábado, 90 minutos livres, selecionado para o longão")
            .assertIsDisplayed()
        compose.onNodeWithTag("onboarding-list")
            .performScrollToNode(hasTestTag("day-pref-quality-MONDAY"))
        compose.onNodeWithContentDescription(
            "Segunda-feira, 40 minutos livres, não selecionado para treino forte",
        ).assertIsDisplayed()
    }

    @Test
    fun `shows the short long run hint between 30 and 44 minutes`() {
        val form = form().copy(
            availabilityMinutes = mapOf(
                java.time.DayOfWeek.MONDAY to "40",
                java.time.DayOfWeek.SATURDAY to "90",
            ),
            preferredLongRunDay = java.time.DayOfWeek.MONDAY,
        )
        setContent(state = step(1).copy(form = form))

        compose.onNodeWithTag("onboarding-list")
            .performScrollToNode(hasText("Esse dia pode deixar a sessão longa mais curta", substring = true))
        compose.onNodeWithText(
            "Esse dia pode deixar a sessão longa mais curta",
            substring = true,
        ).assertIsDisplayed()
    }

    @Test
    fun `offers the start opt-in and triage when the athlete cannot run twenty minutes`() {
        val startForm = form().copy(
            runAnswer = RunAnswer.CANNOT_RUN_20,
            startToRunOptIn = true,
            triageAnswers = TriageAnswers(
                cardiac = false,
                symptoms = false,
                musculoskeletal = false,
                other = false,
            ),
        )
        setContent(state = step(0).copy(form = startForm))

        compose.onNodeWithTag("onboarding-list")
            .performScrollToNode(hasText("Começar pelo Começo"))
        compose.onNodeWithTag("start-to-run-card").assertIsDisplayed()
        compose.onNodeWithTag("onboarding-list")
            .performScrollToNode(hasText("Antes de começar"))
        compose.onNodeWithText("Antes de começar").assertExists()
        compose.onNodeWithText(
            "Algum médico já disse que você tem problema no coração, pressão alta " +
                "não controlada ou outra condição que pede cuidado ao se exercitar?",
            substring = true,
        ).assertExists()
    }

    private fun step(index: Int) = OnboardingUiState(
        isLoading = false,
        step = index,
        form = form(),
    )

    private fun form(goalType: GoalType = GoalType.FIVE_K) = OnboardingForm(
        birthDate = "01011988",
        goalType = goalType,
        targetDate = "14032027",
        timezone = "America/Sao_Paulo",
    )

    private fun existingProfile() = com.meucoach.core.model.AthleteProfile(
        id = "athlete-1",
        birthDate = java.time.LocalDate.of(1988, 1, 1),
        sex = com.meucoach.core.model.Sex.MALE,
    )
}
