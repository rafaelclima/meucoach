package com.meucoach.app.ui.profile

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import com.meucoach.app.ui.replan.ReplanSuggestionUi
import com.meucoach.app.ui.replan.ReplanUiState
import com.meucoach.core.data.health.HealthConnectStatus
import com.meucoach.core.designsystem.theme.McTheme
import com.meucoach.core.domain.profile.MaxHeartRateUpdateOffer
import com.meucoach.core.domain.profile.RestingHeartRateUpdateOffer
import com.meucoach.core.domain.replan.ReplanCause
import com.meucoach.core.domain.replan.ReplanTrigger
import com.meucoach.core.model.DataConfidence
import com.meucoach.core.model.GoalType
import com.meucoach.core.model.RaceDistance
import com.meucoach.core.model.RaceEvent
import com.meucoach.core.model.RaceStatus
import com.meucoach.core.model.TrainingGoal
import com.meucoach.core.model.VdotSource
import org.assertj.core.api.Assertions.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ProfileScreenTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `shows an empty state with a setup action`() {
        var edit = false
        setContent(state = ProfileUiState(isLoading = false, profile = null), onEdit = { edit = true })

        compose.onNodeWithText("Perfil ainda não configurado").assertIsDisplayed()
        compose.onNodeWithText("Configurar perfil").performClick()

        assertThat(edit).isTrue()
    }

    @Test
    fun `shows a loading indicator while the profile state is loading`() {
        setContent(state = ProfileUiState(isLoading = true), onEdit = {})

        compose.onNodeWithTag("profile-loading").assertIsDisplayed()
        compose.onNodeWithTag("profile-list").assertDoesNotExist()
    }

    @Test
    fun `shows the profile summary and opens editing`() {
        var edit = false
        setContent(
            state = ProfileUiState(
                isLoading = false,
                profile = profile(),
                today = LocalDate.of(2026, 11, 6),
            ),
            onEdit = { edit = true },
        )

        compose.onNodeWithText(ProfileTestFixtures.NAME).assertIsDisplayed()
        compose.onAllNodesWithText("Editar perfil").assertCountEquals(1)
        compose.onNodeWithTag("profile-edit-button").assertIsDisplayed().performClick()
        compose.onNodeWithTag("profile-list").performScrollToNode(hasText("33 anos"))
        compose.onNodeWithText("33 anos").assertIsDisplayed()
        compose.onNodeWithText("Outro").assertExists()

        assertThat(edit).isTrue()
    }

    @Test
    fun `shows the reported recent problem and the descriptive weight note`() {
        setContent(
            state = ProfileUiState(
                isLoading = false,
                profile = profile().copy(recentRunningProblem = true),
                today = LocalDate.of(2026, 11, 6),
            ),
            onEdit = {},
        )

        val list = compose.onNodeWithTag("profile-list")
        list.performScrollToNode(hasText("Relatado nos últimos 3 meses"))
        compose.onNodeWithText("Problema recente de corrida").assertIsDisplayed()
        compose.onNodeWithText("Relatado nos últimos 3 meses").assertIsDisplayed()
        list.performScrollToNode(hasText("não celebra perda de peso", substring = true))
        compose.onNodeWithTag("profile-weight-note").assertIsDisplayed()
        compose.onNodeWithText("não celebra perda de peso", substring = true).assertIsDisplayed()
    }

    @Test
    fun `shows the calibration hint while due and calibration opens from its action`() {
        com.meucoach.app.firstrun.FirstRunTipStore(
            androidx.test.core.app.ApplicationProvider.getApplicationContext(),
        ).reset()
        var calibrated = false
        compose.setContent {
            McTheme(darkTheme = true) {
                ProfileContent(
                    state = ProfileUiState(
                        isLoading = false,
                        profile = profile(),
                        today = LocalDate.of(2026, 11, 6),
                        showCalibrationHint = true,
                    ),
                    onEdit = {},
                    onCalibrate = { calibrated = true },
                    onOpenHealth = {},
                    onManageData = {},
                    onShowTutorial = {},
                )
            }
        }

        val list = compose.onNodeWithTag("profile-list")
        list.performScrollToNode(hasText("Calibração opcional"))
        compose.onNodeWithTag("first-run-tip-calibration-hint").assertIsDisplayed()
        compose.onNodeWithText(
            "Com esse esforço dá para calibrar ritmo e zonas. É opcional — sem calibrar, uso o esforço percebido.",
        )
            .assertIsDisplayed()
        compose.onNodeWithTag("first-run-tip-action-calibration-hint").performClick()

        assertThat(calibrated).isTrue()
    }

    @Test
    fun `opens data management from the data section`() {
        var manageData = false
        compose.setContent {
            McTheme(darkTheme = true) {
                ProfileContent(
                    state = ProfileUiState(
                        isLoading = false,
                        profile = profile(),
                        today = LocalDate.of(2026, 11, 6),
                    ),
                    onEdit = {},
                    onCalibrate = {},
                    onOpenHealth = {},
                    onManageData = { manageData = true },
                    onShowTutorial = {},
                )
            }
        }

        val list = compose.onNodeWithTag("profile-list")
        list.performScrollToNode(hasText("Gerenciar dados e serviços"))
        compose.onNodeWithText("Gerenciar dados e serviços").performClick()

        assertThat(manageData).isTrue()
    }

    @Test
    fun `opens the guide from help`() {
        var openedGuide = false
        compose.setContent {
            McTheme(darkTheme = true) {
                ProfileContent(
                    state = ProfileUiState(
                        isLoading = false,
                        profile = profile(),
                        today = LocalDate.of(2026, 11, 6),
                    ),
                    onEdit = {},
                    onCalibrate = {},
                    onOpenHealth = {},
                    onManageData = {},
                    onShowTutorial = {},
                    onShowGuide = { openedGuide = true },
                )
            }
        }

        val list = compose.onNodeWithTag("profile-list")
        list.performScrollToNode(hasText("Abrir guia"))
        compose.onNodeWithText("Abrir guia").performClick()

        assertThat(openedGuide).isTrue()
    }

    @Test
    fun `shows the compact health summary and opens the health tab`() {
        var openedHealth = false
        compose.setContent {
            McTheme(darkTheme = true) {
                ProfileContent(
                    state = ProfileUiState(
                        isLoading = false,
                        profile = profile(),
                        today = LocalDate.of(2026, 11, 6),
                        health = ProfileHealthSummary(
                            status = HealthConnectStatus.AVAILABLE,
                            hasPermissions = true,
                            storedDays = 47,
                            lastSyncedAt = ProfileTestFixtures.FIXED_NOW,
                        ),
                    ),
                    onEdit = {},
                    onCalibrate = {},
                    onOpenHealth = { openedHealth = true },
                    onManageData = {},
                    onShowTutorial = {},
                )
            }
        }

        val list = compose.onNodeWithTag("profile-list")
        list.performScrollToNode(hasText("Conectado · 47 dias"))
        compose.onNodeWithText("Sono, recuperação e oxigenação").assertIsDisplayed()
        compose.onNodeWithText("Conectado · 47 dias").assertIsDisplayed()
        compose.onNodeWithTag("profile-open-health").performClick()

        assertThat(openedHealth).isTrue()
    }

    @Test
    fun `invites the user to connect when health connect is not authorized`() {
        compose.setContent {
            McTheme(darkTheme = true) {
                ProfileContent(
                    state = ProfileUiState(
                        isLoading = false,
                        profile = profile(),
                        today = LocalDate.of(2026, 11, 6),
                        health = ProfileHealthSummary(
                            status = HealthConnectStatus.AVAILABLE,
                            hasPermissions = false,
                        ),
                    ),
                    onEdit = {},
                    onCalibrate = {},
                    onOpenHealth = {},
                    onManageData = {},
                    onShowTutorial = {},
                )
            }
        }

        compose.onNodeWithTag("profile-list")
            .performScrollToNode(hasText("Ainda não conectado"))
        compose.onNodeWithText("Ainda não conectado").assertIsDisplayed()
        compose.onNodeWithTag("profile-open-health").assertIsDisplayed()
    }

    @Test
    fun `keeps the health card neutral while the platform check is pending`() {
        var openedHealth = false
        compose.setContent {
            McTheme(darkTheme = true) {
                ProfileContent(
                    state = ProfileUiState(
                        isLoading = false,
                        profile = profile(),
                        today = LocalDate.of(2026, 11, 6),
                        health = null,
                        healthCheckFailed = false,
                    ),
                    onEdit = {},
                    onCalibrate = {},
                    onOpenHealth = { openedHealth = true },
                    onManageData = {},
                    onShowTutorial = {},
                )
            }
        }

        val list = compose.onNodeWithTag("profile-list")
        list.performScrollToNode(hasText("Sono, recuperação e oxigenação"))
        compose.onNodeWithText("Sono, recuperação e oxigenação").assertIsDisplayed()
        compose.onNodeWithTag("profile-health-status").assertDoesNotExist()
        compose.onNodeWithTag("profile-health-error").assertDoesNotExist()
        compose.onNodeWithText("Indisponível", substring = true).assertDoesNotExist()
        compose.onNodeWithTag("profile-open-health").assertIsDisplayed().performClick()

        assertThat(openedHealth).isTrue()
    }

    @Test
    fun `shows the neutral health failure message without a status pill`() {
        compose.setContent {
            McTheme(darkTheme = true) {
                ProfileContent(
                    state = ProfileUiState(
                        isLoading = false,
                        profile = profile(),
                        today = LocalDate.of(2026, 11, 6),
                        health = null,
                        healthCheckFailed = true,
                    ),
                    onEdit = {},
                    onCalibrate = {},
                    onOpenHealth = {},
                    onManageData = {},
                    onShowTutorial = {},
                )
            }
        }

        val list = compose.onNodeWithTag("profile-list")
        list.performScrollToNode(hasText("Não foi possível verificar a Saúde agora."))
        compose.onNodeWithTag("profile-health-error").assertIsDisplayed()
        compose.onNodeWithText("Não foi possível verificar a Saúde agora.").assertIsDisplayed()
        compose.onNodeWithTag("profile-health-status").assertDoesNotExist()
        compose.onNodeWithTag("profile-open-health").assertIsDisplayed()
    }

    @Test
    fun `shows the reminders section with dynamic times before help`() {
        setContent(
            state = ProfileUiState(
                isLoading = false,
                profile = profile(),
                today = LocalDate.of(2026, 11, 6),
            ),
            onEdit = {},
        )

        val list = compose.onNodeWithTag("profile-list")
        list.performScrollToNode(hasText("Lembretes locais:", substring = true))
        compose.onNodeWithText(
            "Lembretes locais: um para o check-in às 18:00, outro para o treino às 07:00 " +
                "e um resumo da semana aos domingos. Sem cobrança.",
        ).assertIsDisplayed()
        list.performScrollToNode(hasText("Ajuda"))
        compose.onNodeWithText("Ajuda").assertIsDisplayed()
    }

    @Test
    fun `reminders card follows the profile training time`() {
        setContent(
            state = ProfileUiState(
                isLoading = false,
                profile = profile().copy(preferredTrainingTimeMinutes = 4 * 60),
                today = LocalDate.of(2026, 11, 6),
            ),
            onEdit = {},
        )

        val list = compose.onNodeWithTag("profile-list")
        list.performScrollToNode(hasText("check-in às 03:30", substring = true))
        compose.onNodeWithText(
            "um para o check-in às 03:30, outro para o treino às 03:45",
            substring = true,
        ).assertIsDisplayed()
    }

    @Test
    fun `shows the reminders header and card in the profile list`() {
        setContent(
            state = ProfileUiState(
                isLoading = false,
                profile = profile(),
                today = LocalDate.of(2026, 11, 6),
            ),
            onEdit = {},
        )

        val list = compose.onNodeWithTag("profile-list")
        list.performScrollToNode(hasText("Lembretes locais:", substring = true))
        compose.onNodeWithText("Lembretes").assertIsDisplayed()
        compose.onNodeWithTag("profile-notification-card").assertIsDisplayed()
    }

    @Test
    fun `offers the tutorial replay and reports it`() {
        var showTutorial = false
        compose.setContent {
            McTheme(darkTheme = true) {
                ProfileContent(
                    state = ProfileUiState(
                        isLoading = false,
                        profile = profile(),
                        today = LocalDate.of(2026, 11, 6),
                    ),
                    onEdit = {},
                    onCalibrate = {},
                    onOpenHealth = {},
                    onManageData = {},
                    onShowTutorial = { showTutorial = true },
                )
            }
        }

        val list = compose.onNodeWithTag("profile-list")
        list.performScrollToNode(hasText("Rever tutorial"))
        compose.onNodeWithTag("profile-tutorial-update").assertDoesNotExist()
        compose.onNodeWithText("Rever tutorial").performClick()

        assertThat(showTutorial).isTrue()
    }

    @Test
    fun `offers a non-blocking tutorial update and replays the full intro`() {
        var showTutorial = false
        compose.setContent {
            McTheme(darkTheme = true) {
                ProfileContent(
                    state = ProfileUiState(
                        isLoading = false,
                        profile = profile(),
                        today = LocalDate.of(2026, 11, 6),
                        tutorialUpdateAvailable = true,
                    ),
                    onEdit = {},
                    onCalibrate = {},
                    onOpenHealth = {},
                    onManageData = {},
                    onShowTutorial = { showTutorial = true },
                )
            }
        }

        val list = compose.onNodeWithTag("profile-list")
        list.performScrollToNode(hasText("Rever tutorial"))
        compose.onNodeWithTag("profile-tutorial-update").assertIsDisplayed()
        compose.onNodeWithText("Versão nova do tutorial disponível.").assertIsDisplayed()
        compose.onNodeWithText("Rever tutorial").performClick()

        assertThat(showTutorial).isTrue()
    }

    @Test
    fun `renders in the light theme`() {
        compose.setContent {
            McTheme(darkTheme = false) {
                ProfileContent(
                    state = ProfileUiState(
                        isLoading = false,
                        profile = profile(),
                        today = LocalDate.of(2026, 11, 6),
                    ),
                    onEdit = {},
                    onCalibrate = {},
                    onOpenHealth = {},
                    onManageData = {},
                    onShowTutorial = {},
                )
            }
        }

        compose.onNodeWithText(ProfileTestFixtures.NAME).assertIsDisplayed()
    }

    @Test
    fun `shows a profile plan suggestion and accepts it from the profile`() {
        var accepted = false
        compose.setContent {
            McTheme(darkTheme = true) {
                ProfileContent(
                    state = ProfileUiState(
                        isLoading = false,
                        profile = profile(),
                        today = LocalDate.of(2026, 11, 6),
                    ),
                    replan = ReplanUiState(
                        suggestion = ReplanSuggestionUi(
                            versionFrom = 1,
                            versionTo = 2,
                            trigger = ReplanTrigger.PROFILE_CHANGED,
                            causes = listOf(ReplanCause.PROFILE_CHANGED),
                            headline = "Seu perfil mudou",
                            body = "Posso reorganizar só os próximos dias.",
                            changes = emptyList(),
                            confidence = DataConfidence.MEDIUM,
                        ),
                    ),
                    onEdit = {},
                    onCalibrate = {},
                    onOpenHealth = {},
                    onManageData = {},
                    onShowTutorial = {},
                    onReplanAccept = { accepted = true },
                )
            }
        }

        compose.onNodeWithText("Seu perfil mudou").assertIsDisplayed()
        compose.onNodeWithTag("replan-accept").performClick()

        assertThat(accepted).isTrue()
    }

    @Test
    fun `shows a one-shot plan message on the profile`() {
        var dismissed = false
        compose.setContent {
            McTheme(darkTheme = true) {
                ProfileContent(
                    state = ProfileUiState(
                        isLoading = false,
                        profile = profile(),
                        today = LocalDate.of(2026, 11, 6),
                    ),
                    replan = ReplanUiState(message = "Seu plano já está no limite seguro."),
                    onEdit = {},
                    onCalibrate = {},
                    onOpenHealth = {},
                    onManageData = {},
                    onShowTutorial = {},
                    onReplanConsumeMessage = { dismissed = true },
                )
            }
        }

        compose.onNodeWithText("Seu plano já está no limite seguro.").assertIsDisplayed()
        compose.onNodeWithTag("replan-dismiss-message").performClick()

        assertThat(dismissed).isTrue()
    }

    @Test
    fun `explains that a race goal without a date has no volume reduction`() {
        setContent(
            state = ProfileUiState(
                isLoading = false,
                profile = profile().copy(
                    goal = TrainingGoal(type = GoalType.TEN_K, targetDate = null),
                ),
                today = LocalDate.of(2026, 11, 6),
            ),
            onEdit = {},
        )

        val list = compose.onNodeWithTag("profile-list")
        list.performScrollToNode(hasText("Sua meta é uma prova, mas está sem data", substring = true))
        compose.onNodeWithTag("goal-missing-date-note").assertIsDisplayed()
    }

    @Test
    fun `does not warn about the date when the goal has one`() {
        setContent(
            state = ProfileUiState(
                isLoading = false,
                profile = profile(),
                today = LocalDate.of(2026, 11, 6),
            ),
            onEdit = {},
        )

        compose.onNodeWithTag("goal-missing-date-note").assertDoesNotExist()
    }

    @Test
    fun `explains that the planned race is the one the plan uses`() {
        setContent(
            state = ProfileUiState(
                isLoading = false,
                profile = profile(),
                today = LocalDate.of(2026, 11, 6),
                raceEvents = listOf(
                    RaceEvent(
                        id = "event-1",
                        distance = RaceDistance.FIVE_K,
                        targetDate = LocalDate.of(2026, 12, 6),
                        status = RaceStatus.PLANNED,
                        createdAt = Instant.parse("2026-11-01T12:00:00Z"),
                        updatedAt = Instant.parse("2026-11-01T12:00:00Z"),
                    ),
                ),
            ),
            onEdit = {},
        )

        val list = compose.onNodeWithTag("profile-list")
        list.performScrollToNode(hasText("Data da meta (registro)"))
        compose.onNodeWithText("Data da meta (registro)").assertIsDisplayed()
        list.performScrollToNode(hasText("A prova abaixo é a que vale para o plano", substring = true))
        compose.onNodeWithTag("legacy-goal-note").assertIsDisplayed()
        compose.onNodeWithTag("goal-missing-date-note").assertDoesNotExist()
    }

    @Test
    fun `labels the legacy goal and explains the race card without a planned race`() {
        setContent(
            state = ProfileUiState(
                isLoading = false,
                profile = profile(),
                today = LocalDate.of(2026, 11, 6),
            ),
            onEdit = {},
        )

        val list = compose.onNodeWithTag("profile-list")
        list.performScrollToNode(hasText("Tipo de meta"))
        compose.onNodeWithText("Tipo de meta").assertIsDisplayed()
        compose.onNodeWithText("Data da meta").assertExists()
        compose.onNodeWithText("Tempo alvo").assertExists()
        compose.onNodeWithText("Tempo disponível (teto)").assertExists()
        list.performScrollToNode(hasText("Nenhuma prova planejada ainda.", substring = true))
        compose.onNodeWithText(
            "A meta do perfil não vale como prova para o plano",
            substring = true,
        ).assertIsDisplayed()
    }

    @Test
    fun `shows the last calibration date and origin when present`() {
        setContent(
            state = ProfileUiState(
                isLoading = false,
                profile = profile().copy(
                    vdot = 29.6,
                    vdotSource = VdotSource.PERFORMANCE,
                    vdotCalibratedAt = LocalDate.of(2026, 10, 1),
                    vdotReferenceDistanceM = 5_000.0,
                    vdotReferenceDurationSec = 1_800,
                ),
                today = LocalDate.of(2026, 11, 6),
            ),
            onEdit = {},
        )

        val list = compose.onNodeWithTag("profile-list")
        list.performScrollToNode(hasText("Última calibração"))
        compose.onNodeWithText("Última calibração").assertIsDisplayed()
        compose.onNodeWithText("01/10/2026").assertExists()
        compose.onNodeWithText("Origem da calibração").assertExists()
        compose.onNodeWithText("Prova ou esforço recente").assertExists()
    }

    @Test
    fun `shows the max heart rate offer and updates only through the action`() {
        var updated = false
        var dismissed = false
        compose.setContent {
            McTheme(darkTheme = true) {
                ProfileContent(
                    state = ProfileUiState(
                        isLoading = false,
                        profile = profile(),
                        today = LocalDate.of(2026, 11, 6),
                        maxHeartRateOffer = MaxHeartRateUpdateOffer(currentBpm = 185, observedBpm = 186),
                    ),
                    onEdit = {},
                    onCalibrate = {},
                    onOpenHealth = {},
                    onManageData = {},
                    onShowTutorial = {},
                    onMaxHeartRateUpdate = { updated = true },
                    onMaxHeartRateDismiss = { dismissed = true },
                )
            }
        }

        val list = compose.onNodeWithTag("profile-list")
        list.performScrollToNode(hasText("Atualizar FC máxima?"))
        list.performScrollToNode(hasText("Uma corrida registrada teve pico de 186 bpm", substring = true))
        compose.onNodeWithText("Uma corrida registrada teve pico de 186 bpm", substring = true)
            .assertIsDisplayed()
        list.performScrollToNode(hasText("Atualizar para 186 bpm"))
        compose.onNodeWithTag("profile-max-hr-update").performClick()
        list.performScrollToNode(hasText("Manter 185 bpm"))
        compose.onNodeWithTag("profile-max-hr-dismiss").performClick()

        assertThat(updated).isTrue()
        assertThat(dismissed).isTrue()
    }

    @Test
    fun `shows the resting heart rate offer with the recent average and actions`() {
        var updated = false
        var dismissed = false
        compose.setContent {
            McTheme(darkTheme = true) {
                ProfileContent(
                    state = ProfileUiState(
                        isLoading = false,
                        profile = profile(),
                        today = LocalDate.of(2026, 11, 6),
                        restingHeartRateOffer = RestingHeartRateUpdateOffer(
                            currentBpm = 55,
                            proposedBpm = 50,
                            recentAverageBpm = 50.2,
                            days = 6,
                        ),
                    ),
                    onEdit = {},
                    onCalibrate = {},
                    onOpenHealth = {},
                    onManageData = {},
                    onShowTutorial = {},
                    onRestingHeartRateUpdate = { updated = true },
                    onRestingHeartRateDismiss = { dismissed = true },
                )
            }
        }

        val list = compose.onNodeWithTag("profile-list")
        list.performScrollToNode(hasText("Atualizar FC de repouso?"))
        list.performScrollToNode(
            hasText("Média dos últimos 7 dias: 50 bpm (6 dias).", substring = true),
        )
        compose.onNodeWithText("Média dos últimos 7 dias: 50 bpm (6 dias).", substring = true)
            .assertIsDisplayed()
        list.performScrollToNode(hasText("Atualizar para 50 bpm"))
        compose.onNodeWithTag("profile-rhr-update").performClick()
        list.performScrollToNode(hasText("Manter 55 bpm"))
        compose.onNodeWithTag("profile-rhr-dismiss").performClick()

        assertThat(updated).isTrue()
        assertThat(dismissed).isTrue()
    }

    private fun setContent(state: ProfileUiState, onEdit: () -> Unit, onShowChecklist: () -> Unit = {}) {
        compose.setContent {
            McTheme(darkTheme = true) {
                ProfileContent(
                    state = state,
                    onEdit = onEdit,
                    onCalibrate = {},
                    onOpenHealth = {},
                    onManageData = {},
                    onShowTutorial = {},
                    onShowChecklist = onShowChecklist,
                )
            }
        }
    }

    @Test
    fun `help reopens the first-run checklist`() {
        var reopened = false
        setContent(
            state = ProfileUiState(isLoading = false, profile = profile()),
            onEdit = {},
            onShowChecklist = { reopened = true },
        )

        compose.onNodeWithTag("profile-list")
            .performScrollToNode(hasText("Rever passos iniciais"))
        compose.onNodeWithText("Rever passos iniciais").performClick()

        assertThat(reopened).isTrue()
    }

    @Test
    fun `shows day preference summary near availability`() {
        setContent(
            state = ProfileUiState(isLoading = false, profile = profile()),
            onEdit = {},
        )

        val list = compose.onNodeWithTag("profile-list")
        list.performScrollToNode(hasText("Longão preferido"))
        compose.onNodeWithText("Longão preferido").assertIsDisplayed()
        list.performScrollToNode(hasText("Treino forte preferido"))
        compose.onNodeWithText("Treino forte preferido").assertIsDisplayed()
        compose.onAllNodesWithText("O app escolhe").assertCountEquals(2)
    }

    @Test
    fun `shows chosen day preferences in the summary`() {
        val withPrefs = profile().copy(
            dayPreferences = com.meucoach.core.model.SessionDayPreferences(
                longRunDay = DayOfWeek.SATURDAY,
                qualityDays = setOf(DayOfWeek.TUESDAY),
            ),
        )
        setContent(
            state = ProfileUiState(isLoading = false, profile = withPrefs),
            onEdit = {},
        )

        val list = compose.onNodeWithTag("profile-list")
        list.performScrollToNode(hasText("Longão preferido"))
        compose.onNodeWithText("Sábado").assertIsDisplayed()
        list.performScrollToNode(hasText("Terça-feira"))
        compose.onNodeWithText("Terça-feira").assertIsDisplayed()
    }

    private fun profile() = ProfileTestFixtures.profile()
}
