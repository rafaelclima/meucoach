package com.meucoach.app.ui.today

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.meucoach.core.designsystem.theme.McTheme
import com.meucoach.core.domain.prescription.PlannedSession
import com.meucoach.core.domain.prescription.SessionStatus
import com.meucoach.core.domain.prescription.WeeklyPlan
import com.meucoach.core.domain.prescription.WorkoutType
import com.meucoach.core.model.DataConfidence
import org.assertj.core.api.Assertions.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.DayOfWeek
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class MoveSessionSheetTest {
    @get:Rule
    val compose = createComposeRule()

    private val weekStart = LocalDate.of(2026, 11, 2)
    private val today = LocalDate.of(2026, 11, 4)
    private val wednesday = LocalDate.of(2026, 11, 4)
    private val thursday = LocalDate.of(2026, 11, 5)
    private val friday = LocalDate.of(2026, 11, 6)
    private val tuesday = LocalDate.of(2026, 11, 3)
    private val availability = mapOf(
        DayOfWeek.MONDAY to 40,
        DayOfWeek.WEDNESDAY to 40,
        DayOfWeek.FRIDAY to 40,
        DayOfWeek.SATURDAY to 90,
    )

    @Test
    fun `race and finished destinations stay disabled`() {
        val plan = planOf(
            session(wednesday, WorkoutType.EASY, 40),
            session(friday, WorkoutType.EASY, 30),
        )

        assertThat(
            moveDestinationReason(
                toDate = friday,
                originDurationMin = 40,
                originDay = DayOfWeek.WEDNESDAY,
                plan = plan,
                availabilityMinutes = availability,
                eventDates = setOf(friday),
            ),
        ).isEqualTo("dia de prova")

        val donePlan = planOf(
            session(wednesday, WorkoutType.EASY, 40),
            session(
                friday,
                WorkoutType.EASY,
                30,
                status = SessionStatus.DONE,
            ),
        )
        assertThat(
            moveDestinationReason(
                toDate = friday,
                originDurationMin = 40,
                originDay = DayOfWeek.WEDNESDAY,
                plan = donePlan,
                availabilityMinutes = availability,
                eventDates = emptySet(),
            ),
        ).isEqualTo("já concluído ou encerrado")
    }

    @Test
    fun `inside day without enough minutes stays disabled`() {
        val plan = planOf(
            session(wednesday, WorkoutType.QUALITY, 40),
            session(friday, WorkoutType.EASY, 30),
        )

        assertThat(
            moveDestinationReason(
                toDate = friday,
                originDurationMin = 40,
                originDay = DayOfWeek.WEDNESDAY,
                plan = plan,
                availabilityMinutes = mapOf(DayOfWeek.WEDNESDAY to 40, DayOfWeek.FRIDAY to 30),
                eventDates = emptySet(),
            ),
        ).isEqualTo("tem 30 min; precisa de 40")
    }

    @Test
    fun `preview names the move with the same time`() {
        val lines = movePreviewLines(
            fromDate = wednesday,
            originTitle = "Tempo",
            originDurationMin = 40,
            toDate = thursday,
            destinationTitle = null,
            destinationDurationMin = null,
        )

        assertThat(lines).hasSize(2)
        assertThat(lines[0]).contains("Quarta").contains("Tempo 40 min").contains("descanso")
        assertThat(lines[1]).contains("Quinta").contains("descanso").contains("Tempo 40 min")
    }

    @Test
    fun `preview names both sides of a swap`() {
        val lines = movePreviewLines(
            fromDate = wednesday,
            originTitle = "Tempo",
            originDurationMin = 40,
            toDate = friday,
            destinationTitle = "Rodagem",
            destinationDurationMin = 30,
        )

        assertThat(lines[0]).contains("Quarta").contains("Tempo 40 min").contains("Rodagem 30 min")
        assertThat(lines[1]).contains("Sexta").contains("Rodagem 30 min").contains("Tempo 40 min")
    }

    @Test
    fun `sheet selects an outside day and submits the same minutes`() {
        val plan = planOf(
            session(wednesday, WorkoutType.QUALITY, 40, "Tempo"),
            session(friday, WorkoutType.EASY, 30, "Rodagem"),
        )
        var submitted: Pair<LocalDate, Int?>? = null
        compose.setContent {
            McTheme {
                MoveSessionSheet(
                    plan = plan,
                    fromDate = wednesday,
                    availabilityMinutes = availability,
                    today = today,
                    eventDates = emptySet(),
                    onDismiss = {},
                    onSubmit = { toDate, targetMinutes -> submitted = toDate to targetMinutes },
                )
            }
        }

        compose.onNodeWithTag("move-session-sheet").assertIsDisplayed()
        compose.onNodeWithTag("move-session-hint").assertIsDisplayed()
        compose.onNodeWithTag("move-session-apply").assertIsNotEnabled()

        // Thursday is outside the routine: enabled with the same 40 min.
        compose.onNodeWithTag("move-session-dest-$thursday").assertIsDisplayed()
        compose.onNodeWithTag("move-session-dest-$thursday").performScrollTo().performClick()

        compose.onNodeWithTag("move-session-preview").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("move-session-apply").performScrollTo().assertIsEnabled()
        compose.onNodeWithTag("move-session-apply").performScrollTo().performClick()

        assertThat(submitted?.first).isEqualTo(thursday)
        assertThat(submitted?.second).isEqualTo(40)
    }

    @Test
    fun `sheet submits null for an inside day`() {
        val insideAvailability = availability + (DayOfWeek.THURSDAY to 45)
        val plan = planOf(
            session(wednesday, WorkoutType.QUALITY, 40, "Tempo"),
            session(friday, WorkoutType.EASY, 30, "Rodagem"),
        )
        var submitted: Pair<LocalDate, Int?>? = null
        compose.setContent {
            McTheme {
                MoveSessionSheet(
                    plan = plan,
                    fromDate = wednesday,
                    availabilityMinutes = insideAvailability,
                    today = today,
                    eventDates = emptySet(),
                    onDismiss = {},
                    onSubmit = { toDate, targetMinutes -> submitted = toDate to targetMinutes },
                )
            }
        }

        compose.onNodeWithTag("move-session-dest-$thursday").performScrollTo().performClick()
        compose.onNodeWithTag("move-session-apply").performScrollTo().performClick()

        assertThat(submitted?.first).isEqualTo(thursday)
        assertThat(submitted?.second).isNull()
    }

    @Test
    fun `sheet announces reasons with TalkBack`() {
        val plan = planOf(session(wednesday, WorkoutType.EASY, 40))
        compose.setContent {
            McTheme {
                MoveSessionSheet(
                    plan = plan,
                    fromDate = wednesday,
                    availabilityMinutes = availability,
                    today = today,
                    eventDates = setOf(friday),
                    onDismiss = {},
                    onSubmit = { _, _ -> },
                )
            }
        }

        compose.onNodeWithText("Mudar treino de dia").assertIsDisplayed()
        compose.onNodeWithText("Vale só para esta semana. O treino mantém o mesmo tempo.")
            .assertIsDisplayed()
        compose.onNodeWithTag("move-session-hint").assertIsDisplayed()
    }

    @Test
    fun `race week shows a caution note`() {
        val racePlan = planOf(session(wednesday, WorkoutType.EASY, 40)).copy(
            ruleIds = listOf("R-PLAN-05", "R-PLAN-10"),
        )
        compose.setContent {
            McTheme {
                MoveSessionSheet(
                    plan = racePlan,
                    fromDate = wednesday,
                    availabilityMinutes = availability,
                    today = today,
                    eventDates = emptySet(),
                    onDismiss = {},
                    onSubmit = { _, _ -> },
                )
            }
        }

        compose.onNodeWithTag("move-session-race-note").assertIsDisplayed()
    }

    private fun planOf(vararg sessions: PlannedSession) = WeeklyPlan(
        weekStart = weekStart,
        sessions = sessions.toList().sortedBy { it.date },
        weeklyMinutes = sessions.sumOf { it.durationMin ?: 0 },
        longRunMinutes = sessions.firstOrNull { it.type == WorkoutType.LONG }?.durationMin,
        qualityCount = sessions.count { it.type == WorkoutType.QUALITY },
        rationale = "Plano vigente da semana.",
        confidence = DataConfidence.MEDIUM,
        ruleIds = listOf("R-PLAN-02"),
        evidenceIds = listOf("EV-SEILER-2010"),
        createdOn = weekStart,
    )

    private fun session(
        date: LocalDate,
        type: WorkoutType,
        durationMin: Int,
        title: String = "Rodagem",
        status: SessionStatus = SessionStatus.PLANNED,
    ) = PlannedSession(
        date = date,
        type = type,
        title = title,
        durationMin = durationMin,
        rationale = "Conteúdo.",
        ruleIds = listOf("R-PLAN-02"),
        evidenceIds = listOf("EV-SEILER-2010"),
        status = status,
        completionEvidence = if (status == SessionStatus.DONE) {
            com.meucoach.core.model.CompletionEvidence.ACTIVITY
        } else {
            null
        },
        activityId = if (status == SessionStatus.DONE) "act-1" else null,
    )
}
