package com.meucoach.app.ui.today

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.github.takahirom.roborazzi.captureRoboImage
import com.meucoach.core.designsystem.theme.McTheme
import com.meucoach.core.domain.prescription.PlannedSession
import com.meucoach.core.domain.prescription.SessionStatus
import com.meucoach.core.domain.prescription.WeeklyPlan
import com.meucoach.core.domain.prescription.WorkoutType
import com.meucoach.core.model.DataConfidence
import com.meucoach.core.model.SessionDayPreferences
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.DayOfWeek
import java.time.LocalDate

/**
 * A4b goldens for the "Dias desta semana" sheet. The fixture uses a compact
 * week (3 available days) so the preview and the actions fit in the capture;
 * the full-week behavior is covered by [WeekDayPreferenceSheetTest].
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w393dp-h852dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class WeekDayPreferenceScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    private val weekStart = LocalDate.of(2026, 11, 2)
    private val today = LocalDate.of(2026, 11, 4)
    private val availability = mapOf(
        DayOfWeek.THURSDAY to 40,
        DayOfWeek.SATURDAY to 90,
        DayOfWeek.SUNDAY to 60,
    )

    @Test
    fun weekDayPreferencesDark() {
        capture(
            darkTheme = true,
            file = "src/test/screenshots/week-day-preferences-dark.png",
            initial = SessionDayPreferences(
                longRunDay = DayOfWeek.SUNDAY,
                qualityDays = setOf(DayOfWeek.THURSDAY),
            ),
        )
    }

    @Test
    fun weekDayPreferencesLight() {
        capture(
            darkTheme = false,
            file = "src/test/screenshots/week-day-preferences-light.png",
            initial = SessionDayPreferences(
                longRunDay = DayOfWeek.SUNDAY,
                qualityDays = setOf(DayOfWeek.THURSDAY),
            ),
        )
    }

    @Test
    fun weekDayPreferencesDisabledDark() {
        compose.setContent {
            McTheme(darkTheme = true) {
                WeekDayPreferenceSheet(
                    plan = weekPlan(qualityCount = 0, withQuality = false),
                    availabilityMinutes = availability,
                    today = today,
                    initialPreferences = SessionDayPreferences(longRunDay = DayOfWeek.SATURDAY),
                    onDismiss = {},
                    onSubmit = {},
                )
            }
        }

        compose.onRoot().captureRoboImage("src/test/screenshots/week-day-preferences-disabled-dark.png")
    }

    @Test
    fun weekDayPreferencesErrorDark() {
        compose.setContent {
            McTheme(darkTheme = true) {
                WeekDayPreferenceSheet(
                    plan = weekPlan(),
                    availabilityMinutes = availability,
                    today = today,
                    initialPreferences = SessionDayPreferences(),
                    onDismiss = {},
                    onSubmit = {},
                )
            }
        }

        compose.onNodeWithTag("day-pref-long-SATURDAY").performScrollTo().performClick()
        compose.onNodeWithTag("day-pref-quality-SUNDAY").performScrollTo().performClick()
        compose.onNodeWithTag("week-day-pref-apply").performScrollTo().performClick()
        compose.onNodeWithTag("day-pref-error").performScrollTo()

        compose.onRoot().captureRoboImage("src/test/screenshots/week-day-preferences-error-dark.png")
    }

    private fun capture(darkTheme: Boolean, file: String, initial: SessionDayPreferences) {
        compose.setContent {
            McTheme(darkTheme = darkTheme) {
                WeekDayPreferenceSheet(
                    plan = weekPlan(),
                    availabilityMinutes = availability,
                    today = today,
                    initialPreferences = initial,
                    onDismiss = {},
                    onSubmit = {},
                )
            }
        }

        compose.onRoot().captureRoboImage(file)
    }

    private fun weekPlan(qualityCount: Int = 1, withQuality: Boolean = true): WeeklyPlan {
        val sessions = mutableListOf(
            session(today, WorkoutType.EASY, "Fácil e conversável", 40),
            session(weekStart.plusDays(5), WorkoutType.LONG, "Longão", 90),
            session(weekStart.plusDays(6), WorkoutType.EASY, "Rodagem leve", 40),
        )
        if (withQuality) {
            sessions += session(weekStart.plusDays(3), WorkoutType.QUALITY, "Tempo", 30)
        }
        val ordered = sessions.sortedBy { it.date }
        return WeeklyPlan(
            weekStart = weekStart,
            sessions = ordered,
            weeklyMinutes = ordered.sumOf { it.durationMin ?: 0 },
            longRunMinutes = 90,
            qualityCount = qualityCount,
            rationale = "Semana original.",
            confidence = DataConfidence.MEDIUM,
            ruleIds = listOf("R-PLAN-02"),
            evidenceIds = listOf("EV-SEILER-2010"),
        )
    }

    private fun session(date: LocalDate, type: WorkoutType, title: String, minutes: Int) = PlannedSession(
        date = date,
        type = type,
        title = title,
        durationMin = minutes,
        rationale = "Base.",
        ruleIds = listOf("R-PLAN-02"),
        evidenceIds = listOf(if (type == WorkoutType.LONG) "EV-SEILER-2010" else "EV-DANIELS-2014"),
        status = SessionStatus.PLANNED,
    )
}
