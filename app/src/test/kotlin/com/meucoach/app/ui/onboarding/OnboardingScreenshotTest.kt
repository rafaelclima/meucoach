package com.meucoach.app.ui.onboarding

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import com.github.takahirom.roborazzi.captureRoboImage
import com.meucoach.app.ui.common.TargetTimeParts
import com.meucoach.core.designsystem.theme.McTheme
import com.meucoach.core.model.GoalType
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w393dp-h852dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class OnboardingScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun onboardingDark() {
        capture(darkTheme = true, file = "src/test/screenshots/onboarding-dark.png")
    }

    @Test
    fun onboardingLight() {
        capture(darkTheme = false, file = "src/test/screenshots/onboarding-light.png")
    }

    @Test
    fun onboardingRoutineDark() {
        capture(darkTheme = true, step = 2, file = "src/test/screenshots/onboarding-routine-dark.png")
    }

    @Test
    fun onboardingGoalDark() {
        capture(
            darkTheme = true,
            step = 1,
            file = "src/test/screenshots/onboarding-goal-dark.png",
            form = defaultForm().copy(
                goalType = GoalType.FIVE_K,
                targetDate = "14032027",
                targetTimeParts = TargetTimeParts(minutes = "30", seconds = "00"),
            ),
        )
    }

    @Test
    fun onboardingDayPreferencesDark() {
        capture(
            darkTheme = true,
            step = 1,
            file = "src/test/screenshots/onboarding-day-preferences-dark.png",
            form = dayPreferenceForm(),
        )
    }

    @Test
    fun onboardingDayPreferencesLight() {
        capture(
            darkTheme = false,
            step = 1,
            file = "src/test/screenshots/onboarding-day-preferences-light.png",
            form = dayPreferenceForm(),
        )
    }

    @Test
    fun onboardingDayPreferencesErrorDark() {
        compose.setContent {
            McTheme(darkTheme = true) {
                OnboardingContent(
                    state = OnboardingUiState(
                        isLoading = false,
                        step = 1,
                        form = dayPreferenceForm(),
                        errors = mapOf(
                            OnboardingField.DAY_PREFERENCES to
                                "O treino forte não pode ficar no dia do longão nem ao lado dele.",
                        ),
                    ),
                    onUpdate = {},
                    onNext = {},
                    onBack = {},
                    onSave = {},
                    onToggleDay = {},
                    onDayMinutes = { _, _ -> },
                )
            }
        }

        compose.onRoot().captureRoboImage("src/test/screenshots/onboarding-day-preferences-error-dark.png")
    }

    private fun dayPreferenceForm() = defaultForm().copy(
        goalType = GoalType.FIVE_K,
        targetDate = "14032027",
        targetTimeParts = TargetTimeParts(minutes = "30", seconds = "00"),
        experience = com.meucoach.core.model.Experience.BEGINNER,
        availabilityMinutes = mapOf(
            java.time.DayOfWeek.MONDAY to "40",
            java.time.DayOfWeek.TUESDAY to "20",
            java.time.DayOfWeek.WEDNESDAY to "50",
            java.time.DayOfWeek.SATURDAY to "90",
        ),
        preferredLongRunDay = java.time.DayOfWeek.SATURDAY,
        preferredQualityDays = setOf(java.time.DayOfWeek.MONDAY),
    )

    private fun capture(darkTheme: Boolean, step: Int = 0, file: String, form: OnboardingForm = defaultForm()) {
        compose.setContent {
            McTheme(darkTheme = darkTheme) {
                OnboardingContent(
                    state = OnboardingUiState(
                        isLoading = false,
                        step = step,
                        form = form,
                    ),
                    onUpdate = {},
                    onNext = {},
                    onBack = {},
                    onSave = {},
                    onToggleDay = {},
                    onDayMinutes = { _, _ -> },
                )
            }
        }

        compose.onRoot().captureRoboImage(file)
    }

    private fun defaultForm() = OnboardingForm(
        birthDate = "01011988",
        heightCm = "174",
        weightKg = "97",
        timezone = "America/Sao_Paulo",
        city = "Natal",
    )
}
