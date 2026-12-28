package com.meucoach.app.ui.today

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.dp
import com.meucoach.app.application.todayState
import com.meucoach.core.designsystem.theme.McTheme
import com.meucoach.core.domain.prescription.DailyPrescription
import com.meucoach.core.domain.prescription.PlannedSession
import com.meucoach.core.domain.prescription.PrescriptionAdjustment
import com.meucoach.core.domain.prescription.PrescriptionTargets
import com.meucoach.core.domain.prescription.SessionStatus
import com.meucoach.core.domain.prescription.TargetKind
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
import java.time.LocalDate

/**
 * ADR 0092: the optional low-impact walk lives in the workout card as an
 * explicit accept/refuse choice with its consequence next to it — never an
 * automatic substitution.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w393dp-h852dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class TodayLowImpactOfferTest {
    @get:Rule
    val compose = createComposeRule()

    private val today = LocalDate.of(2026, 10, 27)

    @Test
    fun `offer shows secondary accept, neutral decline and wires both`() {
        var accepted = false
        var declined = false
        var guidedStarted = false
        val state = todayState(
            checkIn = null,
            plan = plannedEasyToday(),
            prescription = prescription(),
            today = today,
        )
        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(
                    onMissingProfile = {},
                    state = state.copy(
                        workout = state.workout.copy(lowImpactOfferDate = today),
                    ),
                    onAcceptLowImpactWalk = { accepted = true },
                    onDeclineLowImpactWalk = { declined = true },
                    onStartGuided = { guidedStarted = true },
                )
            }
        }

        val list = compose.onNodeWithTag("today-list")
        list.performScrollToNode(hasTestTag("today-low-impact-accept"))

        compose.onNodeWithTag("today-low-impact-offer").assertIsDisplayed()
        compose.onNodeWithTag("today-low-impact-rationale")
            .assertTextEquals(
                "Mesma duração, outro jeito de fazer: caminhada em ritmo leve — " +
                    "esteira inclinada se você preferir.",
            )
        compose.onNodeWithTag("today-low-impact-autonomy")
            .assertTextEquals(
                "Ela não conta como corrida no volume de corrida. " +
                    "Correr como prescrito continua valendo.",
            )
        compose.onNodeWithText("Caminhar hoje").assertIsDisplayed()
        compose.onNodeWithText("Correr como prescrito").assertDoesNotExist()

        val acceptNode = compose.onNodeWithTag("today-low-impact-accept").fetchSemanticsNode()
        val acceptHeightDp = with(compose.density) { acceptNode.size.height.toDp() }
        assertThat(acceptHeightDp).isGreaterThanOrEqualTo(48.dp)
        compose.onNodeWithTag("today-low-impact-accept").performClick()
        assertThat(accepted).isTrue()

        list.performScrollToNode(hasTestTag("today-low-impact-decline"))
        compose.onNodeWithText("Manter corrida").assertIsDisplayed()
        val declineNode = compose.onNodeWithTag("today-low-impact-decline").fetchSemanticsNode()
        val declineHeightDp = with(compose.density) { declineNode.size.height.toDp() }
        assertThat(declineHeightDp).isGreaterThanOrEqualTo(48.dp)
        compose.onNodeWithTag("today-low-impact-decline").performClick()
        assertThat(declined).isTrue()

        list.performScrollToNode(hasTestTag("today-start-cta"))
        compose.onNodeWithTag("today-start-cta").performClick()
        assertThat(guidedStarted).isTrue()
        compose.onNodeWithText("Prévia da sessão").assertDoesNotExist()
    }

    @Test
    fun `accepted walk shows the active state with an undo action`() {
        var undone = false
        val state = todayState(
            checkIn = null,
            plan = plannedEasyToday(),
            today = today,
        )
        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(
                    onMissingProfile = {},
                    state = state.copy(
                        workout = state.workout.copy(lowImpactAccepted = true),
                    ),
                    onUndoLowImpactWalk = { undone = true },
                )
            }
        }

        val list = compose.onNodeWithTag("today-list")
        list.performScrollToNode(hasTestTag("today-low-impact-undo"))

        compose.onNodeWithTag("today-low-impact-active").assertIsDisplayed()
        compose.onNodeWithTag("today-low-impact-offer").assertDoesNotExist()

        compose.onNodeWithTag("today-low-impact-undo").performClick()
        assertThat(undone).isTrue()
    }

    // Prescrição explícita equivalente à saída do motor para a sessão fácil
    // planejada (o fallback demo/preview em todayState foi removido na Onda 1).
    private fun prescription() = DailyPrescription(
        date = today,
        plannedSessionId = "week-$today",
        plannedType = WorkoutType.EASY,
        plannedTitle = "Rodagem",
        plannedDurationMin = 30,
        prescribedType = WorkoutType.EASY,
        title = "Rodagem",
        prescribedDurationMin = 30,
        targets = PrescriptionTargets(zone = "Z2", rpe = 4, primary = TargetKind.RPE),
        adjustment = PrescriptionAdjustment.KEEP,
        rationale = "Base aeróbica.",
        ruleIds = listOf("R-PRESC-01"),
        evidenceIds = listOf("EV-SEILER-2010"),
        confidence = DataConfidence.MEDIUM,
        engineVersion = "daily-prescription-v6",
        inputsHash = "inputs-hash",
    )

    private fun plannedEasyToday() = WeeklyPlan(
        weekStart = today.minusDays(1),
        sessions = listOf(
            PlannedSession(
                date = today,
                type = WorkoutType.EASY,
                title = "Rodagem",
                durationMin = 30,
                rationale = "Base aeróbica.",
                ruleIds = listOf("R-PLAN-02"),
                evidenceIds = listOf("EV-SEILER-2010"),
                status = SessionStatus.PLANNED,
            ),
        ),
        weeklyMinutes = 30,
        longRunMinutes = null,
        qualityCount = 0,
        rationale = "Semana base.",
        confidence = DataConfidence.MEDIUM,
        ruleIds = listOf("R-PLAN-02"),
        evidenceIds = listOf("EV-SEILER-2010"),
    )
}
