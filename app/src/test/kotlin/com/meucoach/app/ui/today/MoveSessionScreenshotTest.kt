package com.meucoach.app.ui.today

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import com.github.takahirom.roborazzi.captureRoboImage
import com.meucoach.core.designsystem.theme.McTheme
import com.meucoach.core.domain.prescription.PlannedSession
import com.meucoach.core.domain.prescription.WeeklyPlan
import com.meucoach.core.domain.prescription.WorkoutType
import com.meucoach.core.model.DataConfidence
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.DayOfWeek
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w393dp-h852dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class MoveSessionScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    private val weekStart = LocalDate.of(2026, 11, 2)
    private val today = LocalDate.of(2026, 11, 4)
    private val availability = mapOf(
        DayOfWeek.MONDAY to 40,
        DayOfWeek.WEDNESDAY to 40,
        DayOfWeek.FRIDAY to 40,
        DayOfWeek.SATURDAY to 90,
    )

    @Test
    fun moveSessionDark() {
        capture(darkTheme = true, file = "src/test/screenshots/move-session-dark.png")
    }

    @Test
    fun moveSessionLight() {
        capture(darkTheme = false, file = "src/test/screenshots/move-session-light.png")
    }

    private fun capture(darkTheme: Boolean, file: String) {
        compose.setContent {
            McTheme(darkTheme = darkTheme) {
                MoveSessionSheet(
                    plan = weekPlan(),
                    fromDate = LocalDate.of(2026, 11, 4 + 2),
                    availabilityMinutes = availability,
                    today = today,
                    eventDates = emptySet(),
                    onDismiss = {},
                    onSubmit = { _, _ -> },
                )
            }
        }
        compose.onRoot().captureRoboImage(file)
    }

    private fun weekPlan() = WeeklyPlan(
        weekStart = weekStart,
        sessions = listOf(
            session(LocalDate.of(2026, 11, 4), WorkoutType.EASY, 40, "Rodagem"),
            session(LocalDate.of(2026, 11, 6), WorkoutType.QUALITY, 40, "Tempo"),
            session(LocalDate.of(2026, 11, 7), WorkoutType.LONG, 60, "Longão"),
        ),
        weeklyMinutes = 140,
        longRunMinutes = 60,
        qualityCount = 1,
        rationale = "Semana original.",
        confidence = DataConfidence.MEDIUM,
        ruleIds = listOf("R-PLAN-02"),
        evidenceIds = listOf("EV-SEILER-2010"),
        createdOn = weekStart,
    )

    private fun session(date: LocalDate, type: WorkoutType, durationMin: Int, title: String) = PlannedSession(
        date = date,
        type = type,
        title = title,
        durationMin = durationMin,
        rationale = "Conteúdo.",
        ruleIds = listOf("R-PLAN-02"),
        evidenceIds = listOf("EV-SEILER-2010"),
    )
}
