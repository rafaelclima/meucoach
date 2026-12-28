package com.meucoach.app.ui.today

import androidx.compose.ui.test.assertAny
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.dp
import com.meucoach.app.application.ReplanChangeKind
import com.meucoach.app.ui.replan.ReplanChangeUi
import com.meucoach.app.ui.replan.ReplanMessageCard
import com.meucoach.app.ui.replan.ReplanUiState
import com.meucoach.app.ui.replan.ReplanVersionChangeUi
import com.meucoach.core.designsystem.theme.McTheme
import com.meucoach.core.domain.prescription.PlannedSession
import com.meucoach.core.domain.prescription.SessionStatus
import com.meucoach.core.domain.prescription.WeeklyPlan
import com.meucoach.core.domain.prescription.WorkoutType
import com.meucoach.core.model.DataConfidence
import com.meucoach.core.model.RaceCompletionSource
import com.meucoach.core.model.RaceDistance
import com.meucoach.core.model.RaceEvent
import com.meucoach.core.model.RaceStatus
import org.assertj.core.api.Assertions.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.Instant
import java.time.LocalDate

/**
 * UX-HOJE-10: política única de links na aba Hoje.
 *
 * Navegação tem seta e usa `textSecondary`; ação no lugar não tem seta
 * (lima para afirmativas, `textSecondary` para dispensas neutras).
 * Alinhamento consistente por tipo de card (rodapé único à direita,
 * rodapé múltiplo à esquerda, pares em `SpaceBetween`, por-linha à direita).
 * Todos com alvo mínimo de 48 dp e no máximo 1–2 links por card.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class TodayLinksPolicyTest {
    @get:Rule
    val compose = createComposeRule()

    private val today = LocalDate.of(2026, 11, 4)
    private val future = today.plusDays(2)

    @Test
    fun `in-place actions have no arrow and meet 48dp`() {
        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(
                    onMissingProfile = {},
                    state = demoTodayUiState(today).copy(
                        plan = demoTodayUiState(today).plan.copy(plan = planWithFuture()),
                    ),
                    replan = ReplanUiState(planVersion = 2),
                    onReplanRequest = {},
                )
            }
        }

        val list = compose.onNodeWithTag("today-list")
        // Já corri: ação no lugar, sem seta.
        list.performScrollToNode(hasTestTag("complete-today"))
        assertNoArrow("complete-today")
        assertMinHeight("complete-today")
        // Replanejar semana: gera novo plano (ação), sem seta.
        list.performScrollToNode(hasTestTag("plan-more-actions"))
        compose.onNodeWithTag("plan-more-actions").performClick()
        list.performScrollToNode(hasText("Replanejar semana"))
        assertNoArrow("plan-replan")
        assertMinHeight("plan-replan")
        // Pular: ação por linha, sem seta, à direita.
        assertNoArrow("plan-skip-$today")
        assertMinHeight("plan-skip-$today")
    }

    @Test
    fun `navigation links show arrow and meet 48dp`() {
        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(
                    onMissingProfile = {},
                    state = demoTodayUiState(today).copy(
                        plan = demoTodayUiState(today).plan.copy(
                            plan = planWithFuture(),
                            cycleOverview = CycleOverviewFixtures.overview(),
                        ),
                    ),
                    replan = ReplanUiState(
                        planVersion = 2,
                        lastChange = ReplanVersionChangeUi(
                            fromVersion = 1,
                            toVersion = 2,
                            reason = "Revisão pedida por você.",
                            changes = listOf(
                                ReplanChangeUi(
                                    date = future,
                                    kind = ReplanChangeKind.MODIFIED,
                                    kindLabel = "Muda",
                                    previousLabel = "Tempo · 30 min",
                                    nextLabel = "Fácil e conversável · 30 min",
                                ),
                            ),
                        ),
                    ),
                    onReplanRequest = {},
                )
            }
        }

        val list = compose.onNodeWithTag("today-list")
        // Recuperação e prontidão: navegação, com seta.
        list.performScrollToNode(hasTestTag("readiness-health-link"))
        assertHasArrow("readiness-health-link")
        assertMinHeight("readiness-health-link")
        assertHasArrow("readiness-why-link")
        assertMinHeight("readiness-why-link")
        // Tendências: navegação, com seta, rodapé à direita.
        list.performScrollToNode(hasTestTag("today-trends-link"))
        assertHasArrow("today-trends-link")
        assertMinHeight("today-trends-link")
        // Plano: navegação, com seta.
        list.performScrollToNode(hasText("Por que este plano?"))
        assertHasArrow("plan-explanation-link")
        assertMinHeight("plan-explanation-link")
        list.performScrollToNode(hasTestTag("plan-more-actions"))
        compose.onNodeWithTag("plan-more-actions").performClick()
        list.performScrollToNode(hasText("Ver o que mudou"))
        assertHasArrow("plan-changes")
        assertMinHeight("plan-changes")
        // Caminho até a prova: navegação, com seta.
        list.performScrollToNode(hasTestTag("cycle-summary-open"))
        assertHasArrow("cycle-summary-open")
        assertMinHeight("cycle-summary-open")
    }

    @Test
    fun `plan footer links share start alignment and skip aligns end`() {
        compose.setContent {
            McTheme(darkTheme = true) {
                TodayScreen(
                    onMissingProfile = {},
                    state = demoTodayUiState(today).copy(
                        plan = demoTodayUiState(today).plan.copy(plan = planWithFuture()),
                    ),
                    replan = ReplanUiState(
                        planVersion = 2,
                        lastChange = ReplanVersionChangeUi(
                            fromVersion = 1,
                            toVersion = 2,
                            reason = "Revisão pedida por você.",
                            changes = listOf(
                                ReplanChangeUi(
                                    date = future,
                                    kind = ReplanChangeKind.MODIFIED,
                                    kindLabel = "Muda",
                                    previousLabel = "Tempo · 30 min",
                                    nextLabel = "Fácil e conversável · 30 min",
                                ),
                            ),
                        ),
                    ),
                    onReplanRequest = {},
                )
            }
        }

        val list = compose.onNodeWithTag("today-list")
        list.performScrollToNode(hasTestTag("plan-more-actions"))
        compose.onNodeWithTag("plan-more-actions").performClick()
        list.performScrollToNode(hasText("Replanejar semana"))
        val density = compose.density
        fun left(tag: String) = with(density) {
            compose.onNodeWithTag(tag, useUnmergedTree = true).fetchSemanticsNode().positionInRoot.x.toDp()
        }
        val explanationLeft = left("plan-explanation-link")
        val changesLeft = left("plan-changes")
        val replanLeft = left("plan-replan")
        val skipLeft = left("plan-skip-$today")
        // Rodapé múltiplo: tudo à esquerda, mesma coluna.
        assertThat((changesLeft - explanationLeft).value).isBetween(-1f, 1f)
        assertThat((replanLeft - explanationLeft).value).isBetween(-1f, 1f)
        // Por linha: à direita, alinhado à coluna de duração.
        assertThat((skipLeft - explanationLeft).value).isGreaterThan(24f)
    }

    @Test
    fun `replan message card navigation has arrow and actions do not`() {
        compose.setContent {
            McTheme(darkTheme = true) {
                ReplanMessageCard(
                    message = "Semana atualizada.",
                    onDismiss = {},
                    canUndo = true,
                    onUndo = {},
                    onShowChanges = {},
                )
            }
        }

        assertHasArrow("replan-show-changes")
        assertMinHeight("replan-show-changes")
        assertNoArrow("replan-undo")
        assertMinHeight("replan-undo")
        assertNoArrow("replan-dismiss-message")
        assertMinHeight("replan-dismiss-message")
    }

    @Test
    fun `race completion links follow the policy`() {
        val event = RaceEvent(
            id = "race-1",
            distance = RaceDistance.FIVE_K,
            targetDate = today,
            status = RaceStatus.COMPLETED,
            activityId = "activity-1",
            completionSource = RaceCompletionSource.AUTO_IMPORT,
            createdAt = Instant.parse("2026-11-01T10:00:00Z"),
            updatedAt = Instant.parse("2026-11-04T10:00:00Z"),
            resolvedAt = Instant.parse("2026-11-04T10:00:00Z"),
        )
        compose.setContent {
            McTheme(darkTheme = true) {
                RaceDayCard(
                    event = event,
                    projection = null,
                    prediction = null,
                    activityAvailable = true,
                    suggestions = emptyList(),
                    completionMessage = null,
                    onComplete = {},
                    onCancel = {},
                    onNoShow = {},
                    onUndoAutoCompletion = {},
                    onConsumeMessage = {},
                    onActivityClick = {},
                )
            }
        }

        assertHasArrow("race-open-activity")
        assertMinHeight("race-open-activity")
        assertNoArrow("race-undo-auto")
        assertMinHeight("race-undo-auto")
    }

    @Test
    fun `secondary text on surface meets AA`() {
        // textSecondary sobre surface deve manter 4.5:1 nas duas marcas.
        assertThat(contrast("#A2A9B0", "#121418")).isGreaterThanOrEqualTo(4.5)
        assertThat(contrast("#5C646D", "#FFFFFF")).isGreaterThanOrEqualTo(4.5)
    }

    private fun assertHasArrow(tag: String) {
        compose.onAllNodes(hasTestTag("mc-link-arrow"), useUnmergedTree = true)
            .assertAny(hasAnyAncestor(hasTestTag(tag)))
    }

    private fun assertNoArrow(tag: String) {
        // Nenhum nó de seta tem o botão auditado como ancestral.
        compose.onAllNodes(
            hasTestTag("mc-link-arrow") and hasAnyAncestor(hasTestTag(tag)),
            useUnmergedTree = true,
        ).assertCountEquals(0)
    }

    private fun assertMinHeight(tag: String) {
        val node = compose.onNodeWithTag(tag, useUnmergedTree = true).fetchSemanticsNode()
        val heightDp = with(compose.density) { node.size.height.toDp() }
        assertThat(heightDp).isGreaterThanOrEqualTo(48.dp)
    }

    private fun planWithFuture() = WeeklyPlan(
        weekStart = today.minusDays(today.dayOfWeek.value - 1L),
        sessions = listOf(
            PlannedSession(
                date = today,
                type = WorkoutType.EASY,
                title = "Fácil e conversável",
                durationMin = 40,
                rationale = "Base.",
                ruleIds = listOf("R-ZONE-01"),
                evidenceIds = listOf("EV-SEILER-2010"),
            ),
            PlannedSession(
                date = future,
                type = WorkoutType.QUALITY,
                title = "Tempo",
                durationMin = 30,
                rationale = "Qualidade.",
                ruleIds = listOf("R-PLAN-02"),
                evidenceIds = listOf("EV-DANIELS-2014"),
            ),
        ),
        weeklyMinutes = 70,
        longRunMinutes = null,
        qualityCount = 1,
        rationale = "Semana original com carga distribuída e progressão conservadora para o teste de alinhamento.",
        confidence = DataConfidence.LOW,
        ruleIds = listOf("R-PLAN-02"),
        evidenceIds = listOf("EV-SEILER-2010"),
    )

    private fun contrast(foreground: String, background: String): Double {
        fun channel(hex: String, start: Int): Double {
            val v = hex.substring(start, start + 2).toInt(16) / 255.0
            return if (v <= 0.03928) v / 12.92 else Math.pow((v + 0.055) / 1.055, 2.4)
        }
        fun luminance(hex: String): Double {
            val r = channel(hex, 1)
            val g = channel(hex, 3)
            val b = channel(hex, 5)
            return 0.2126 * r + 0.7152 * g + 0.0722 * b
        }
        val l1 = luminance(foreground)
        val l2 = luminance(background)
        val (lighter, darker) = if (l1 > l2) l1 to l2 else l2 to l1
        return (lighter + 0.05) / (darker + 0.05)
    }
}
