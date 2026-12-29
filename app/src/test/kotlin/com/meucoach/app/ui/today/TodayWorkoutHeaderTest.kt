package com.meucoach.app.ui.today

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import com.meucoach.core.designsystem.theme.McTheme
import com.meucoach.core.domain.prescription.DailyPrescription
import com.meucoach.core.domain.prescription.PrescriptionAdjustment
import com.meucoach.core.domain.prescription.PrescriptionTargets
import com.meucoach.core.domain.prescription.QualityBlockReason
import com.meucoach.core.domain.prescription.TargetKind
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
class TodayWorkoutHeaderTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `zone chip stays on one line under 36 dp and has a readable description at 200 percent`() {
        val today = LocalDate.of(2026, 11, 2)
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(density.density, fontScale = 2f),
            ) {
                McTheme(darkTheme = true) {
                    TodayScreen(
                        onMissingProfile = {},
                        state = demoTodayUiState(today),
                    )
                }
            }
        }

        val list = compose.onNodeWithTag("today-list")
        list.performScrollToNode(hasTestTag("today-zone-chip"))

        val zone = compose.onNodeWithTag("today-zone-chip")
        zone.assertIsDisplayed()
        val zoneNode = zone.fetchSemanticsNode()
        val heightDp = with(zoneNode.layoutInfo.density) { zoneNode.size.height.toDp() }
        assertThat(heightDp.value).isBetween(28f, 36f)

        compose.onNodeWithContentDescription("Zona 2, leve").assertExists()

        val layouts = mutableListOf<TextLayoutResult>()
        val textNode = compose
            .onNodeWithText("Z2 · leve", useUnmergedTree = true)
            .fetchSemanticsNode()
        val getLayoutResult = checkNotNull(textNode.config[SemanticsActions.GetTextLayoutResult])
        checkNotNull(getLayoutResult.action).invoke(layouts)
        assertThat(layouts).hasSize(1)
        val layout = layouts.single()
        assertThat(layout.lineCount).isEqualTo(1)
        assertThat(layout.layoutInput.maxLines).isEqualTo(1)
        assertThat(layout.layoutInput.softWrap).isFalse()
        assertThat(layout.layoutInput.overflow).isEqualTo(TextOverflow.Ellipsis)
    }

    @Test
    fun `status stays next to the title and the zone chip sits above the metrics`() {
        val today = LocalDate.of(2026, 11, 2)
        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(
                    onMissingProfile = {},
                    state = demoTodayUiState(today).copy(
                        workout = demoTodayUiState(today).workout.copy(prescription = adjustedPrescription(today)),
                    ),
                )
            }
        }

        val list = compose.onNodeWithTag("today-list")
        list.performScrollToNode(hasText("TREINO DE HOJE"))

        val title = compose.onNodeWithTag("today-workout-title").fetchSemanticsNode().boundsInRoot
        val status = compose.onNodeWithTag("prescription-adjusted").fetchSemanticsNode().boundsInRoot
        val zone = compose.onNodeWithTag("today-zone-chip").fetchSemanticsNode().boundsInRoot
        val metrics = compose.onNodeWithTag("today-workout-metrics").fetchSemanticsNode().boundsInRoot

        compose.onNodeWithTag("prescription-adjusted").assertIsDisplayed()
        compose.onNodeWithTag("today-zone-chip").assertIsDisplayed()
        assertThat(zone.top).isGreaterThanOrEqualTo(status.bottom)
        assertThat(status.top).isGreaterThanOrEqualTo(title.bottom)
        assertThat(metrics.top).isGreaterThanOrEqualTo(zone.bottom)
    }

    private fun adjustedPrescription(date: LocalDate) = DailyPrescription(
        date = date,
        plannedSessionId = "week-$date",
        plannedType = WorkoutType.QUALITY,
        plannedTitle = "Intervalado",
        plannedDurationMin = 40,
        prescribedType = WorkoutType.EASY,
        title = "Hoje é fácil",
        prescribedDurationMin = 28,
        targets = PrescriptionTargets(zone = "Z2", rpe = 4, primary = TargetKind.RPE),
        adjustment = PrescriptionAdjustment.DOWNGRADE,
        rationale = "Planejado: Intervalado (40 min). Hoje: fácil, 28 min.",
        ruleIds = listOf("R-PER-04", "R-READY-03"),
        evidenceIds = listOf("EV-DANIELS-2014"),
        confidence = DataConfidence.MEDIUM,
        engineVersion = "daily-prescription-v6",
        inputsHash = "inputs-hash",
        qualityBlockReason = QualityBlockReason.LOW_READINESS,
        decisionDetail = "prontidão moderada (score 66)",
        unlockHint = "Recupere até a prontidão ficar verde e confirme no check-in.",
    )
}
