package com.meucoach.app.ui.coach

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.meucoach.app.application.ReplanChangeKind
import com.meucoach.app.firstrun.FirstRunTipStore
import com.meucoach.app.ui.replan.LessTimeChange
import com.meucoach.app.ui.replan.LessTimeDayUi
import com.meucoach.app.ui.replan.MissedSessionUi
import com.meucoach.app.ui.replan.ReplanChangeUi
import com.meucoach.app.ui.replan.ReplanSuggestionUi
import com.meucoach.app.ui.replan.ReplanUiState
import com.meucoach.app.ui.replan.ReplanVersionChangeUi
import com.meucoach.core.designsystem.theme.McTheme
import com.meucoach.core.domain.replan.ReplanCause
import com.meucoach.core.domain.replan.ReplanTrigger
import com.meucoach.core.model.DataConfidence
import org.assertj.core.api.Assertions.assertThat
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate
import java.time.ZoneId

/**
 * CL-08 slimming: the legacy feed/cards/composer suites were deleted with
 * the code they exercised. What remains is the deterministic replan surface
 * (picker/suggestion/diff/undo sheets), the header settings affordance and
 * the first-open tip — all still driven from the Coach Livre screen.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class CoachScreenTest {
    @get:Rule
    val compose = createComposeRule()

    @After
    fun settleAnimations() {
        compose.mainClock.advanceTimeBy(1_000)
        compose.waitForIdle()
    }

    @Test
    fun `perdi um treino abre o picker e a selecao chama o callback`() {
        val monday = LocalDate.of(2026, 11, 2)
        var selected: LocalDate? = null
        setContent(
            replan = ReplanUiState(
                missedSessions = listOf(
                    MissedSessionUi(date = monday, title = "Fácil e conversável", durationMin = 30),
                ),
            ),
            onReplanMissedSelected = { selected = it },
        )

        compose.onNodeWithTag("coach-missed-sheet").assertIsDisplayed()
        compose.onNodeWithText("Seg 02/11 · Fácil e conversável · 30 min").assertIsDisplayed()
        compose.onNodeWithTag("coach-missed-2026-11-02").performClick()

        assertThat(selected).isEqualTo(monday)
    }

    @Test
    fun `picker de treino perdido vazio explica a ausencia`() {
        setContent(replan = ReplanUiState(missedSessions = emptyList()))

        compose.onNodeWithTag("coach-missed-empty").assertIsDisplayed()
        compose.onNodeWithText("Não encontrei treinos perdidos nesta semana.").assertIsDisplayed()
    }

    @Test
    fun `menos tempo valida os minutos localmente antes de avaliar`() {
        val friday = LocalDate.of(2026, 11, 6)
        var reviewed: List<LessTimeChange>? = null
        setContent(
            replan = ReplanUiState(
                lessTimeDays = listOf(LessTimeDayUi(date = friday, currentMinutes = 40)),
            ),
            onReplanLessTimeSelected = { reviewed = it },
        )

        compose.onNodeWithTag("coach-less-time-sheet").assertIsDisplayed()
        compose.onNodeWithTag("coach-less-time-minutes").performTextInput("40")
        compose.onNodeWithTag("coach-less-time-review").performClick()

        compose.onNodeWithTag("coach-less-time-error").assertIsDisplayed()
        assertThat(reviewed).isNull()

        compose.onNodeWithTag("coach-less-time-minutes").performTextClearance()
        compose.onNodeWithTag("coach-less-time-minutes").performTextInput("25")
        compose.onNodeWithTag("coach-less-time-review").performClick()

        assertThat(reviewed).containsExactly(LessTimeChange(friday, 25))
    }

    @Test
    fun `menos tempo permite remover mais de um dia`() {
        val thursday = LocalDate.of(2026, 11, 5)
        val friday = LocalDate.of(2026, 11, 6)
        var reviewed: List<LessTimeChange>? = null
        setContent(
            replan = ReplanUiState(
                lessTimeDays = listOf(
                    LessTimeDayUi(date = thursday, currentMinutes = 25),
                    LessTimeDayUi(date = friday, currentMinutes = 30),
                ),
            ),
            onReplanLessTimeSelected = { reviewed = it },
        )

        compose.onNodeWithTag("coach-less-time-day-$friday").performClick()
        compose.onNodeWithTag("coach-less-time-minutes").performTextInput("0")
        compose.onNodeWithTag("coach-less-time-review").performClick()

        assertThat(reviewed).containsExactly(
            LessTimeChange(thursday, 0),
            LessTimeChange(friday, 0),
        )
    }

    @Test
    fun `sugestao mostra o pedido explicito do usuario`() {
        setContent(
            replan = ReplanUiState(
                planVersion = 1,
                suggestion = ReplanSuggestionUi(
                    versionFrom = 1,
                    versionTo = 2,
                    trigger = ReplanTrigger.USER_REQUEST,
                    causes = listOf(ReplanCause.TEMPORARY_AVAILABILITY),
                    headline = "Cabe no tempo que você tem?",
                    body = "Só os próximos dias mudam para caber nesse tempo.",
                    changes = emptyList(),
                    confidence = DataConfidence.MEDIUM,
                    requestNote = "Você indicou 20 min para sexta-feira (06/11).",
                ),
            ),
        )

        compose.onNodeWithText("Você indicou 20 min para sexta-feira (06/11).").assertIsDisplayed()
    }

    @Test
    fun `sugestao abre o sheet com diff sem selo de versao`() {
        var accepted = false
        setContent(
            replan = ReplanUiState(
                planVersion = 1,
                suggestion = ReplanSuggestionUi(
                    versionFrom = 1,
                    versionTo = 2,
                    trigger = ReplanTrigger.USER_REQUEST,
                    causes = listOf(ReplanCause.USER_REQUEST),
                    headline = "Reorganizar o resto da semana?",
                    body = "O que já passou e o treino de hoje ficam como estão.",
                    changes = listOf(
                        ReplanChangeUi(
                            date = LocalDate.of(2026, 11, 6),
                            kind = ReplanChangeKind.ADDED,
                            kindLabel = "Novo",
                            previousLabel = null,
                            nextLabel = "Fácil e conversável · 25 min",
                        ),
                    ),
                    confidence = DataConfidence.MEDIUM,
                ),
            ),
            onReplanAccept = { accepted = true },
        )

        compose.onNodeWithTag("replan-suggestion-sheet").assertIsDisplayed()
        compose.onNodeWithTag("replan-version").assertDoesNotExist()
        compose.onNodeWithText("v1 → v2").assertDoesNotExist()
        compose.onNodeWithText("Reorganizar o resto da semana?").assertIsDisplayed()
        compose.onNodeWithText("Fácil e conversável · 25 min").assertIsDisplayed()
        compose.onNodeWithTag("replan-accept").performScrollTo().performClick()

        assertThat(accepted).isTrue()
    }

    @Test
    fun `desfazer aparece depois de aplicar e tambem no sheet do diff`() {
        var undone = 0
        setContent(
            replan = ReplanUiState(
                planVersion = 2,
                canUndo = true,
                message = "Semana ajustada. O que já passou e o treino de hoje não mudaram.",
                lastChange = ReplanVersionChangeUi(
                    fromVersion = 1,
                    toVersion = 2,
                    reason = "Revisão pedida por você.",
                    changes = listOf(
                        ReplanChangeUi(
                            date = LocalDate.of(2026, 11, 6),
                            kind = ReplanChangeKind.MODIFIED,
                            kindLabel = "Muda",
                            previousLabel = "Fácil e conversável · 30 min",
                            nextLabel = "Fácil e conversável · 25 min",
                        ),
                    ),
                ),
            ),
            onReplanUndo = { undone++ },
        )

        compose.onNodeWithTag("replan-undo").performClick()
        assertThat(undone).isEqualTo(1)

        compose.onNodeWithTag("replan-show-changes").performClick()
        compose.onNodeWithTag("replan-changes-sheet").assertIsDisplayed()
        compose.onNodeWithTag("replan-sheet-undo").performClick()
        assertThat(undone).isEqualTo(2)
    }

    @Test
    fun `engrenagem do header abre o perfil`() {
        var settings = 0
        setContent(onSettingsClick = { settings++ })

        compose.onNodeWithTag("coach-chat-settings").performClick()

        assertThat(settings).isEqualTo(1)
    }

    @Test
    fun `ajustar abre sheet com as tres opcoes`() {
        var missed = 0
        setContent(onReplanRequestMissed = { missed++ })

        compose.onNodeWithTag("coach-livre-quick-adjust").performScrollTo().performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("coach-adjust-sheet").assertIsDisplayed()
        compose.onNodeWithTag("coach-adjust-missed").performClick()
        compose.waitForIdle()
        assertThat(missed).isEqualTo(1)
    }

    @Test
    fun `menos tempo sai do sheet de ajustar`() {
        var lessTime = 0
        setContent(onReplanRequestLessTime = { lessTime++ })

        compose.onNodeWithTag("coach-livre-quick-adjust").performScrollTo().performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("coach-adjust-less-time").performClick()
        compose.waitForIdle()
        assertThat(lessTime).isEqualTo(1)
    }

    @Test
    fun `shows the first-open tip at the top of the coach while due`() {
        FirstRunTipStore(ApplicationProvider.getApplicationContext()).reset()
        setContent(showFirstOpenTip = true)

        compose.onNodeWithTag("first-run-tip-coach-first-open").assertIsDisplayed()
        compose.onNodeWithText("O Coach explica o porquê").assertExists()
        compose.onNodeWithText(
            "O Coach explica a semana com os fatos do plano. A IA é opcional e nunca decide o treino.",
        )
            .assertExists()
    }

    private fun setContent(
        replan: ReplanUiState = ReplanUiState(),
        showFirstOpenTip: Boolean = false,
        onSettingsClick: () -> Unit = {},
        onReplanRequestMissed: () -> Unit = {},
        onReplanRequestLessTime: () -> Unit = {},
        onReplanMissedSelected: (LocalDate) -> Unit = {},
        onReplanLessTimeSelected: (List<LessTimeChange>) -> Unit = {},
        onReplanAccept: () -> Unit = {},
        onReplanUndo: () -> Unit = {},
    ) {
        compose.setContent {
            McTheme(darkTheme = true) {
                CoachScreen(
                    livreState = CoachLivreUiState(),
                    replan = replan,
                    today = LocalDate.of(2026, 11, 16),
                    zoneId = ZoneId.systemDefault(),
                    showFirstOpenTip = showFirstOpenTip,
                    onSettingsClick = onSettingsClick,
                    onReplanRequestMissed = onReplanRequestMissed,
                    onReplanRequestLessTime = onReplanRequestLessTime,
                    onReplanMissedSelected = onReplanMissedSelected,
                    onReplanLessTimeSelected = onReplanLessTimeSelected,
                    onReplanAccept = onReplanAccept,
                    onReplanUndo = onReplanUndo,
                )
            }
        }
        compose.waitForIdle()
    }
}
