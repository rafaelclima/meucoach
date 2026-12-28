package com.meucoach.app.ui.today

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import com.meucoach.core.designsystem.theme.McTheme
import com.meucoach.core.domain.prescription.DailyPrescription
import com.meucoach.core.domain.prescription.PrescriptionAdjustment
import com.meucoach.core.domain.prescription.PrescriptionTargets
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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w360dp-h800dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PlanWeekHeaderTest {
    @get:Rule
    val compose = createComposeRule()

    private val today = LocalDate.of(2026, 11, 30)

    @Test
    fun `header badges keep one line without clipping at 360dp and 200 percent`() {
        val plan = WeeklyPlan(
            weekStart = today,
            sessions = emptyList(),
            weeklyMinutes = 0,
            longRunMinutes = null,
            qualityCount = 0,
            rationale = "Semana leve.",
            confidence = DataConfidence.MEDIUM,
            ruleIds = listOf("R-ZONE-01"),
            evidenceIds = listOf("EV-SEILER-2010"),
        )
        val adjusted = DailyPrescription(
            date = today,
            plannedSessionId = "week-$today",
            plannedType = WorkoutType.EASY,
            plannedTitle = "Rodagem",
            plannedDurationMin = 30,
            prescribedType = WorkoutType.EASY,
            title = "Rodagem curta",
            prescribedDurationMin = 20,
            targets = PrescriptionTargets(zone = "Z2", rpe = 4, primary = TargetKind.RPE),
            adjustment = PrescriptionAdjustment.REDUCE,
            rationale = "Planejado: Rodagem (30 min). Hoje: 20 min.",
            ruleIds = listOf("R-READY-03"),
            evidenceIds = listOf("EV-SEILER-2010"),
            confidence = DataConfidence.MEDIUM,
            engineVersion = "daily-prescription-v14",
            inputsHash = "inputs-hash",
        )
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(density.density, fontScale = 2f),
            ) {
                McTheme(darkTheme = true) {
                    TodayScreen(
                        onMissingProfile = {},
                        state = demoTodayUiState(today).copy(
                            plan = demoTodayUiState(today).plan.copy(
                                plan = plan,
                                recovery = RecoveryUi(dayOfWindow = 1, totalDays = 5, until = today.plusDays(4)),
                            ),
                            workout = demoTodayUiState(today).workout.copy(
                                prescription = adjusted,
                            ),
                        ),
                    )
                }
            }
        }

        val list = compose.onNodeWithTag("today-list")
        list.performScrollToNode(hasTestTag("plan-week-range"))
        compose.onNodeWithTag("plan-week-range").assertIsDisplayed()
        compose.onNodeWithTag("plan-week-range").assertTextEquals("30 nov–6 dez")
        compose.onNodeWithTag("plan-adjusted").assertIsDisplayed()
        compose.onNodeWithTag("plan-recovery").assertIsDisplayed()

        assertSingleLineWithoutOverflow("Ajustado", "plan-adjusted")
        assertSingleLineWithoutOverflow("Recuperação", "plan-recovery")
        val adjustedBounds = headerTextNode("Ajustado", "plan-adjusted").getBoundsInRoot()
        val recoveryBounds = headerTextNode("Recuperação", "plan-recovery").getBoundsInRoot()
        val overlap = adjustedBounds.left.value < recoveryBounds.right.value &&
            recoveryBounds.left.value < adjustedBounds.right.value &&
            adjustedBounds.top.value < recoveryBounds.bottom.value &&
            recoveryBounds.top.value < adjustedBounds.bottom.value
        assertThat(overlap).isFalse()
    }

    private fun headerTextNode(text: String, ancestorTag: String) = compose.onNode(
        hasText(text) and hasAnyAncestor(hasTestTag(ancestorTag)),
        useUnmergedTree = true,
    )

    private fun assertSingleLineWithoutOverflow(text: String, ancestorTag: String) {
        val layouts = mutableListOf<TextLayoutResult>()
        val node = headerTextNode(text, ancestorTag).fetchSemanticsNode()
        val getLayoutResult = checkNotNull(node.config[SemanticsActions.GetTextLayoutResult])
        checkNotNull(getLayoutResult.action).invoke(layouts)
        assertThat(layouts).hasSize(1)
        val layout = layouts.single()
        assertThat(layout.lineCount).isEqualTo(1)
        assertThat(layout.isLineEllipsized(0)).isFalse()
        assertThat(layout.getLineEnd(0)).isEqualTo(text.length)
        assertThat(layout.layoutInput.softWrap).isFalse()
    }
}
