package com.meucoach.app.ui.activities

import android.content.Context
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertContentDescriptionContains
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasProgressBarRangeInfo
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.meucoach.app.firstrun.FirstRunTipStore
import com.meucoach.core.data.db.entity.ImportJobStatus
import com.meucoach.core.data.repository.ImportJobSummary
import com.meucoach.core.designsystem.theme.McTheme
import com.meucoach.core.model.ActivityModality
import com.meucoach.core.model.ActivitySource
import com.meucoach.core.model.ActivitySummary
import com.meucoach.core.model.Distance
import com.meucoach.core.model.ModalitySource
import com.meucoach.core.model.Pace
import com.meucoach.core.model.Sport
import org.assertj.core.api.Assertions.assertThat
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ActivitiesScreenTest {
    @get:Rule
    val compose = createComposeRule()

    @Before
    fun hideFirstRunTip() {
        FirstRunTipStore(ApplicationProvider.getApplicationContext<Context>())
            .markShown("first-import")
    }

    @Test
    fun `latest month starts expanded and older months stay collapsed`() {
        setContent(
            listOf(
                activity("dec-02", "2026-12-02T10:00:00Z"),
                activity("dec-07", "2026-12-07T10:00:00Z"),
                activity("dec-09", "2026-12-09T10:00:00Z"),
                activity("nov-30", "2026-11-30T10:00:00Z"),
            ),
        )

        compose.onNodeWithTag("activities-list")
            .performScrollToNode(hasTestTag("activity-month-2026-12"))
        compose.onNodeWithTag("activity-month-2026-12")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Expandido"))
        compose.onNodeWithTag("activities-list")
            .performScrollToNode(hasTestTag("activity-row-dec-02"))
        compose.onNodeWithTag("activity-row-dec-02").assertIsDisplayed()
        compose.onNodeWithTag("activity-row-nov-30").assertDoesNotExist()

        compose.onNodeWithTag("activities-list")
            .performScrollToNode(hasTestTag("activity-month-2026-11"))
        compose.onNodeWithTag("activity-month-2026-11")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Recolhido"))
    }

    @Test
    fun `sparse latest month also opens the previous month`() {
        setContent(
            listOf(
                activity("dec-02", "2026-12-02T10:00:00Z"),
                activity("nov-30", "2026-11-30T10:00:00Z"),
            ),
        )

        compose.onNodeWithTag("activities-list")
            .performScrollToNode(hasTestTag("activity-month-2026-12"))
        compose.onNodeWithTag("activity-month-2026-12")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Expandido"))
        compose.onNodeWithTag("activities-list")
            .performScrollToNode(hasTestTag("activity-month-2026-11"))
        compose.onNodeWithTag("activity-month-2026-11")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Expandido"))

        compose.onNodeWithTag("activities-list")
            .performScrollToNode(hasTestTag("activity-row-dec-02"))
        compose.onNodeWithTag("activity-row-dec-02").assertIsDisplayed()
        compose.onNodeWithTag("activities-list")
            .performScrollToNode(hasTestTag("activity-row-nov-30"))
        compose.onNodeWithTag("activity-row-nov-30").assertIsDisplayed()
    }

    @Test
    fun `tapping an older month reveals its runs`() {
        setContent(
            listOf(
                activity("dec-02", "2026-12-02T10:00:00Z"),
                activity("dec-07", "2026-12-07T10:00:00Z"),
                activity("dec-09", "2026-12-09T10:00:00Z"),
                activity("nov-30", "2026-11-30T10:00:00Z"),
            ),
        )

        compose.onNodeWithTag("activities-list")
            .performScrollToNode(hasTestTag("activity-month-2026-11"))
        compose.onNodeWithTag("activity-month-2026-11")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Recolhido"))
            .performClick()

        compose.onNodeWithTag("activity-month-2026-11")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Expandido"))
        compose.onNodeWithTag("activities-list")
            .performScrollToNode(hasTestTag("activity-row-nov-30"))
        compose.onNodeWithTag("activity-row-nov-30").assertIsDisplayed()
    }

    @Test
    fun `tapping the open month collapses it`() {
        setContent(
            listOf(
                activity("dec-02", "2026-12-02T10:00:00Z"),
                activity("dec-07", "2026-12-07T10:00:00Z"),
            ),
        )

        compose.onNodeWithTag("activities-list")
            .performScrollToNode(hasTestTag("activity-month-2026-12"))
        compose.onNodeWithTag("activity-month-2026-12").performClick()

        compose.onNodeWithTag("activity-month-2026-12")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Recolhido"))
        compose.onNodeWithTag("activity-row-dec-02").assertDoesNotExist()

        compose.onNodeWithTag("activity-month-2026-12").performClick()
        compose.onNodeWithTag("activities-list")
            .performScrollToNode(hasTestTag("activity-row-dec-02"))
        compose.onNodeWithTag("activity-row-dec-02").assertIsDisplayed()
    }

    @Test
    fun `month shows ten runs and reveals the rest on demand`() {
        val activities = (1..12).map { day ->
            val suffix = day.toString().padStart(2, '0')
            activity("dec-$suffix", "2026-12-${suffix}T10:00:00Z")
        }
        setContent(activities)

        compose.onNodeWithTag("activities-list")
            .performScrollToNode(hasTestTag("activity-month-more-2026-12"))
        compose.onNodeWithTag("activity-month-more-2026-12").assertIsDisplayed()
        compose.onNodeWithText("Ver mais 2 corridas", useUnmergedTree = true).assertExists()
        compose.onNodeWithTag("activity-row-dec-01").assertDoesNotExist()

        compose.onNodeWithTag("activity-month-more-2026-12").performClick()
        compose.onNodeWithTag("activities-list")
            .performScrollToNode(hasTestTag("activity-row-dec-01"))
        compose.onNodeWithTag("activity-row-dec-01").assertIsDisplayed()
    }

    @Test
    fun `large font keeps the compact row readable`() {
        setContent(listOf(activity("dec-02", "2026-12-02T10:00:00Z")), fontScale = 2f)

        compose.onNodeWithTag("activities-list")
            .performScrollToNode(hasTestTag("activity-row-dec-02"))
        compose.onNodeWithTag("activity-row-dec-02")
            .assertIsDisplayed()
            .assertContentDescriptionContains("5,00 km", substring = true)
            .assertContentDescriptionContains("7:00/km", substring = true)
    }

    @Test
    fun `activity row speaks the full date and metrics`() {
        setContent(listOf(activity("dec-02", "2026-12-02T10:00:00Z")))

        compose.onNodeWithTag("activities-list")
            .performScrollToNode(hasTestTag("activity-row-dec-02"))
        compose.onNodeWithTag("activity-row-dec-02")
            .assertContentDescriptionContains("qua, 2 dez · 10:00", substring = true)
            .assertContentDescriptionContains("5,00 km · 35:00 · 7:00/km", substring = true)
    }

    @Test
    fun `activity row shows a dash and honest talkback when distance is missing`() {
        setContent(listOf(activity("indoor", "2026-12-02T10:00:00Z", hasDistance = false)))

        compose.onNodeWithTag("activities-list")
            .performScrollToNode(hasTestTag("activity-row-indoor"))
        compose.onNodeWithTag("activity-row-indoor")
            .assertIsDisplayed()
            .assertContentDescriptionContains("Distância não informada · 35:00 · 7:00/km", substring = true)
        compose.onAllNodesWithText("—", useUnmergedTree = true).assertCountEquals(1)
        compose.onNodeWithText("0,00 km", useUnmergedTree = true).assertDoesNotExist()
        compose.onNodeWithText("0,0 km", useUnmergedTree = true).assertDoesNotExist()
        compose.onNodeWithText("1 corrida · 35 min", useUnmergedTree = true).assertExists()
    }

    @Test
    fun `month summary shows total when every run has distance`() {
        setContent(
            listOf(
                activity("dec-02", "2026-12-02T10:00:00Z", meters = 5_000.0),
                activity("dec-07", "2026-12-07T10:00:00Z", meters = 3_000.0),
            ),
        )

        compose.onNodeWithTag("activity-month-2026-12")
            .assertTextContains("2 corridas · 8,0 km · 1 h 10 min", substring = true)
    }

    @Test
    fun `month summary hides distance when no run measured one`() {
        setContent(
            listOf(
                activity("dec-02", "2026-12-02T10:00:00Z", hasDistance = false),
                activity("dec-07", "2026-12-07T10:00:00Z", hasDistance = false),
            ),
        )

        compose.onNodeWithTag("activity-month-2026-12")
            .assertTextContains("2 corridas · 1 h 10 min", substring = true)
        compose.onNodeWithText("0,0 km", substring = true, useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun `month summary names how many runs measured distance`() {
        setContent(
            listOf(
                activity("dec-02", "2026-12-02T10:00:00Z", meters = 5_000.0),
                activity("dec-07", "2026-12-07T10:00:00Z", hasDistance = false),
            ),
        )

        compose.onNodeWithTag("activity-month-2026-12")
            .assertTextContains("2 corridas · 5,0 km (1 de 2 com distância) · 1 h 10 min", substring = true)
    }

    @Test
    fun `large font keeps a missing-distance row readable without a fake zero`() {
        setContent(listOf(activity("indoor", "2026-12-02T10:00:00Z", hasDistance = false)), fontScale = 2f)

        compose.onNodeWithTag("activities-list")
            .performScrollToNode(hasTestTag("activity-row-indoor"))
        compose.onNodeWithTag("activity-row-indoor")
            .assertIsDisplayed()
            .assertContentDescriptionContains("Distância não informada", substring = true)
        compose.onAllNodesWithText("—", useUnmergedTree = true).assertCountEquals(1)
        compose.onNodeWithText("0,00 km", useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun `activity row formats the date in the activity zone`() {
        setContent(
            listOf(
                activity(
                    id = "sao-paulo",
                    startTime = "2026-10-24T08:17:10Z",
                    zoneId = "America/Sao_Paulo",
                ),
            ),
        )

        compose.onNodeWithTag("activities-list")
            .performScrollToNode(hasTestTag("activity-row-sao-paulo"))
        compose.onNodeWithTag("activity-row-sao-paulo")
            .assertContentDescriptionContains("sáb, 24 out · 05:17", substring = true)
        compose.onNodeWithText("24", useUnmergedTree = true).assertExists()
        compose.onNodeWithText("SÁB", useUnmergedTree = true).assertExists()
        compose.onNodeWithText("OUT · 05:17 · 35:00", useUnmergedTree = true).assertExists()
        compose.onNodeWithTag("activity-month-2026-10").assertExists()
    }

    @Test
    fun `empty library shows a single import action`() {
        var clicks = 0
        setContent(
            state = ActivitiesUiState(isLoading = false, activities = emptyList()),
            onImportClick = { clicks++ },
        )

        compose.onNodeWithText("Nenhuma corrida importada").assertIsDisplayed()
        compose.onNodeWithText(
            "Selecione um ou mais arquivos FIT, TCX ou GPX do relógio ou app. " +
                "Você também pode compartilhar um arquivo direto para o MeuCoach.",
        ).assertIsDisplayed()
        compose.onAllNodesWithText("Importar arquivo", useUnmergedTree = true).assertCountEquals(1)
        compose.onNodeWithTag("activities-import").assertDoesNotExist()
        compose.onNodeWithTag("activities-search").assertDoesNotExist()
        compose.onNodeWithTag("activities-filter-open").assertDoesNotExist()
        compose.onNodeWithTag("first-run-tip-activities-empty").assertDoesNotExist()
        compose.onNodeWithText("Comece pela primeira corrida", useUnmergedTree = true).assertDoesNotExist()
        compose.onNodeWithText("Importar", useUnmergedTree = true).assertDoesNotExist()

        compose.onNodeWithText("Importar arquivo").performClick()

        assertThat(clicks).isEqualTo(1)
    }

    @Test
    fun `loading shows a spinner without empty state or import button`() {
        setContent(state = ActivitiesUiState(isLoading = true))

        compose.onNode(hasProgressBarRangeInfo(ProgressBarRangeInfo.Indeterminate)).assertIsDisplayed()
        compose.onNodeWithContentDescription("Carregando corridas").assertIsDisplayed()
        compose.onNodeWithTag("activities-loading").assertIsDisplayed()
        compose.onNodeWithTag("activities-import").assertDoesNotExist()
        compose.onNodeWithTag("activities-search").assertDoesNotExist()
        compose.onNodeWithText("Nenhuma corrida importada").assertDoesNotExist()
    }

    @Test
    fun `library load error shows a retry action instead of the empty state`() {
        var retries = 0
        setContent(
            state = ActivitiesUiState(
                isLoading = false,
                loadError = "Não foi possível carregar as corridas.",
            ),
            onRetryLoad = { retries++ },
        )

        compose.onNodeWithTag("activities-error").assertIsDisplayed()
        compose.onNodeWithText("Não foi possível carregar as corridas.").assertIsDisplayed()
        compose.onNodeWithTag("activities-search").assertDoesNotExist()
        compose.onNodeWithTag("activities-filter-open").assertDoesNotExist()
        compose.onNodeWithText("Nenhuma corrida importada").assertDoesNotExist()
        compose.onNodeWithText("Tentar novamente").performClick()
        assertThat(retries).isEqualTo(1)
    }

    @Test
    fun `populated library keeps the header import button`() {
        var clicks = 0
        setContent(
            state = ActivitiesUiState(
                isLoading = false,
                activities = listOf(activity("dec-02", "2026-12-02T10:00:00Z")),
            ),
            onImportClick = { clicks++ },
        )

        compose.onNodeWithTag("activities-import")
            .assertIsDisplayed()
            .assertTextEquals("Importar")
            .performClick()

        assertThat(clicks).isEqualTo(1)
    }

    @Test
    fun `importing state disables the header import button`() {
        setContent(
            state = ActivitiesUiState(
                isLoading = false,
                activities = listOf(activity("dec-02", "2026-12-02T10:00:00Z")),
                isImporting = true,
            ),
        )

        compose.onNodeWithTag("activities-import")
            .assertIsDisplayed()
            .assertIsNotEnabled()
            .assertTextEquals("Preparando arquivos...")
    }

    @Test
    fun `imports stay compact and keep failures visible`() {
        setContent(
            state = ActivitiesUiState(
                isLoading = false,
                activities = listOf(activity("dec-02", "2026-12-02T10:00:00Z")),
                recentImports = listOf(
                    job("ok-1", "ok-1.fit", ImportJobStatus.DONE),
                    job("failed", "falhou.fit", ImportJobStatus.FAILED, error = "Arquivo inválido"),
                    job("ok-2", "ok-2.fit", ImportJobStatus.DONE),
                ),
            ),
        )

        compose.onNodeWithTag("activities-list")
            .performScrollToNode(hasTestTag("imports-toggle"))
        compose.onNodeWithTag("imports-toggle")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Recolhido"))
        compose.onNodeWithText("falhou.fit", useUnmergedTree = true).assertExists()
        compose.onNodeWithText("2 importações concluídas", useUnmergedTree = true).assertExists()
        compose.onNodeWithText("ok-1.fit", useUnmergedTree = true).assertDoesNotExist()

        compose.onNodeWithTag("imports-toggle").performClick()
        compose.onNodeWithTag("imports-toggle")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Expandido"))
        compose.onNodeWithText("ok-1.fit", useUnmergedTree = true).assertExists()
    }

    @Test
    fun `import jobs show the status label and trash conflict copy`() {
        setContent(
            state = ActivitiesUiState(
                isLoading = false,
                activities = listOf(activity("dec-02", "2026-12-02T10:00:00Z")),
                recentImports = listOf(
                    job("trash", "lixeira.fit", ImportJobStatus.TRASH_CONFLICT),
                    job("failed", "falhou.fit", ImportJobStatus.FAILED, error = "Arquivo inválido"),
                ),
            ),
        )

        compose.onNodeWithTag("activities-list")
            .performScrollToNode(hasTestTag("import-job-trash"))
        compose.onNodeWithTag("import-job-trash").assertIsDisplayed()
        compose.onNodeWithTag("import-job-status-trash", useUnmergedTree = true).assertExists()
        compose.onNodeWithTag("import-job-status-failed", useUnmergedTree = true).assertExists()
        compose.onNodeWithText("Na lixeira", useUnmergedTree = true).assertExists()
        compose.onNodeWithText(
            "Restaure a corrida em Dados e serviços antes de importar de novo",
            useUnmergedTree = true,
        ).assertExists()
        compose.onNodeWithText("Falhou", useUnmergedTree = true).assertExists()
    }

    @Test
    fun `shows the first-import tip at the top of the library while due`() {
        FirstRunTipStore(ApplicationProvider.getApplicationContext<Context>()).reset()
        setContent(
            ActivitiesUiState(
                isLoading = false,
                activities = listOf(activity("dec-02", "2026-12-02T10:00:00Z")),
                showFirstImportTip = true,
            ),
        )

        compose.onNodeWithTag("first-run-tip-first-import").assertIsDisplayed()
        compose.onNodeWithText("Corrida importada").assertIsDisplayed()
        compose.onNodeWithText(
            "Corrida importada. Abra a corrida para ver o resumo, os gráficos e a comparação com o plano " +
                "quando houver.",
        ).assertIsDisplayed()
    }

    @Test
    fun `attention import renders above the history and not in the footer`() {
        setContent(
            ActivitiesUiState(
                isLoading = false,
                activities = listOf(activity("dec-02", "2026-12-02T10:00:00Z")),
                recentImports = listOf(
                    job("failed", "falhou.fit", ImportJobStatus.FAILED, error = "Arquivo inválido"),
                    job("ok", "ok.fit", ImportJobStatus.DONE),
                ),
            ),
        )

        compose.onNodeWithTag("activities-list")
            .performScrollToNode(hasTestTag("imports-top"))
        compose.onNodeWithTag("imports-top").assertIsDisplayed()
        compose.onNodeWithTag("import-job-failed").assertIsDisplayed()
        compose.onNodeWithTag("imports-footer").assertDoesNotExist()
    }

    @Test
    fun `finished imports and duplicates stay in the footer with separate labels`() {
        setContent(
            ActivitiesUiState(
                isLoading = false,
                activities = listOf(activity("dec-02", "2026-12-02T10:00:00Z")),
                recentImports = listOf(
                    job("done", "ok.fit", ImportJobStatus.DONE, activityId = "dec-02"),
                    job("dup", "dup.fit", ImportJobStatus.DUPLICATE, activityId = "dec-02"),
                ),
            ),
        )

        compose.onNodeWithTag("imports-top").assertDoesNotExist()
        compose.onNodeWithTag("activities-list")
            .performScrollToNode(hasTestTag("imports-toggle"))
        compose.onNodeWithTag("imports-footer").assertIsDisplayed()
        compose.onNodeWithText("1 importação concluída · 1 já importada", useUnmergedTree = true).assertExists()
        compose.onNodeWithText("2 imports concluídos", useUnmergedTree = true).assertDoesNotExist()

        compose.onNodeWithTag("imports-toggle").performClick()
        compose.onNodeWithText("Importadas", useUnmergedTree = true).assertExists()
        compose.onNodeWithText("Já importadas", useUnmergedTree = true).assertExists()
    }

    @Test
    fun `done and duplicate cards open the linked run`() {
        val opened = mutableListOf<String>()
        setContent(
            state = ActivitiesUiState(
                isLoading = false,
                activities = listOf(activity("dec-02", "2026-12-02T10:00:00Z")),
                recentImports = listOf(
                    job("done", "ok.fit", ImportJobStatus.DONE, activityId = "run-done"),
                    job("dup", "dup.fit", ImportJobStatus.DUPLICATE, activityId = "run-dup"),
                ),
            ),
            onActivityClick = { opened += it },
        )

        compose.onNodeWithTag("activities-list")
            .performScrollToNode(hasTestTag("imports-toggle"))
        compose.onNodeWithTag("imports-toggle").performClick()
        compose.onNodeWithTag("activities-list")
            .performScrollToNode(hasTestTag("import-job-open-done"))
        compose.onNodeWithTag("import-job-open-done").performClick()
        compose.onNodeWithTag("activities-list")
            .performScrollToNode(hasTestTag("import-job-open-dup"))
        compose.onNodeWithTag("import-job-open-dup").performClick()

        assertThat(opened).containsExactly("run-done", "run-dup")
    }

    @Test
    fun `failed import offers retry and dismiss`() {
        val dismissed = mutableListOf<String>()
        var retries = 0
        setContent(
            state = ActivitiesUiState(
                isLoading = false,
                activities = listOf(activity("dec-02", "2026-12-02T10:00:00Z")),
                recentImports = listOf(
                    job("f1", "falhou.fit", ImportJobStatus.FAILED, error = "Arquivo inválido"),
                    job("f2", "outro.fit", ImportJobStatus.FAILED, error = "Arquivo inválido"),
                ),
            ),
            onImportClick = { retries++ },
            onDismissImport = { dismissed += it },
        )

        compose.onNodeWithTag("activities-list")
            .performScrollToNode(hasTestTag("import-job-retry-f1"))
        compose.onNodeWithTag("import-job-retry-f1").performClick()
        compose.onNodeWithTag("activities-list")
            .performScrollToNode(hasTestTag("import-job-dismiss-f2"))
        compose.onNodeWithTag("import-job-dismiss-f2").performClick()

        assertThat(dismissed).containsExactly("f1", "f2")
        assertThat(retries).isEqualTo(1)
    }

    @Test
    fun `trash conflict opens data management and can be dismissed`() {
        var openData = 0
        val dismissed = mutableListOf<String>()
        setContent(
            state = ActivitiesUiState(
                isLoading = false,
                activities = listOf(activity("dec-02", "2026-12-02T10:00:00Z")),
                recentImports = listOf(job("trash", "lixeira.fit", ImportJobStatus.TRASH_CONFLICT)),
            ),
            onOpenData = { openData++ },
            onDismissImport = { dismissed += it },
        )

        compose.onNodeWithTag("activities-list")
            .performScrollToNode(hasTestTag("import-job-trash-trash"))
        compose.onNodeWithTag("import-job-trash-trash").performClick()
        compose.onNodeWithTag("activities-list")
            .performScrollToNode(hasTestTag("import-job-dismiss-trash"))
        compose.onNodeWithTag("import-job-dismiss-trash").performClick()

        assertThat(openData).isEqualTo(1)
        assertThat(dismissed).containsExactly("trash")
    }

    @Test
    fun `queued and parsing imports show progress without actions`() {
        setContent(
            ActivitiesUiState(
                isLoading = false,
                activities = listOf(activity("dec-02", "2026-12-02T10:00:00Z")),
                recentImports = listOf(
                    job("queued", "fila.fit", ImportJobStatus.QUEUED),
                    job("parsing", "lendo.fit", ImportJobStatus.PARSING),
                ),
            ),
        )

        compose.onNodeWithTag("activities-list")
            .performScrollToNode(hasTestTag("import-job-queued"))
        compose.onNodeWithText("Na fila", useUnmergedTree = true).assertExists()
        compose.onNodeWithTag("activities-list")
            .performScrollToNode(hasTestTag("import-job-parsing"))
        compose.onNodeWithText("Lendo", useUnmergedTree = true).assertExists()
        listOf("queued", "parsing").forEach { id ->
            listOf("open", "retry", "dismiss", "trash").forEach { action ->
                compose.onNodeWithTag("import-job-$action-$id").assertDoesNotExist()
            }
        }
    }

    @Test
    fun `empty library still shows attention import above the empty state`() {
        setContent(
            state = ActivitiesUiState(
                isLoading = false,
                activities = emptyList(),
                recentImports = listOf(
                    job("failed", "falhou.fit", ImportJobStatus.FAILED, error = "Arquivo inválido"),
                ),
            ),
        )

        compose.onNodeWithTag("imports-top").assertIsDisplayed()
        compose.onNodeWithTag("activities-list")
            .performScrollToNode(hasText("Nenhuma corrida importada"))
        compose.onNodeWithText("Nenhuma corrida importada").assertIsDisplayed()
        compose.onNodeWithTag("imports-footer").assertDoesNotExist()
    }

    @Test
    fun `failed import actions stay reachable at 200 percent`() {
        setContent(
            state = ActivitiesUiState(
                isLoading = false,
                activities = listOf(activity("dec-02", "2026-12-02T10:00:00Z")),
                recentImports = listOf(
                    job("f1", "falhou.fit", ImportJobStatus.FAILED, error = "Arquivo inválido"),
                ),
            ),
            fontScale = 2f,
        )

        compose.onNodeWithTag("activities-list")
            .performScrollToNode(hasTestTag("import-job-retry-f1"))
        compose.onNodeWithTag("import-job-retry-f1").assertIsDisplayed()
        compose.onNodeWithTag("activities-list")
            .performScrollToNode(hasTestTag("import-job-dismiss-f1"))
        compose.onNodeWithTag("import-job-dismiss-f1").assertIsDisplayed()
    }

    @Test
    fun `linked run shows a plan badge and announces it in talkback`() {
        setContent(
            ActivitiesUiState(
                isLoading = false,
                activities = listOf(
                    activity("dec-02", "2026-12-02T10:00:00Z"),
                    activity("dec-07", "2026-12-07T10:00:00Z"),
                ),
                linkedActivityIds = setOf("dec-02"),
            ),
        )

        compose.onNodeWithTag("activities-list")
            .performScrollToNode(hasTestTag("activity-row-dec-02"))
        compose.onNodeWithTag("activity-row-dec-02")
            .assertIsDisplayed()
            .assertContentDescriptionContains("vinculada ao plano", substring = true)
        compose.onNodeWithTag("activity-plan-badge-dec-02", useUnmergedTree = true).assertExists()
        compose.onNodeWithTag("activity-plan-badge-dec-07", useUnmergedTree = true).assertDoesNotExist()
        compose.onAllNodesWithText("Plano", useUnmergedTree = true).assertCountEquals(1)
    }

    @Test
    fun `linked run badge stays readable at 200 percent`() {
        setContent(
            state = ActivitiesUiState(
                isLoading = false,
                activities = listOf(activity("dec-02", "2026-12-02T10:00:00Z")),
                linkedActivityIds = setOf("dec-02"),
            ),
            fontScale = 2f,
        )

        compose.onNodeWithTag("activities-list")
            .performScrollToNode(hasTestTag("activity-row-dec-02"))
        compose.onNodeWithTag("activity-row-dec-02")
            .assertIsDisplayed()
            .assertContentDescriptionContains("vinculada ao plano", substring = true)
        compose.onNodeWithTag("activity-plan-badge-dec-02", useUnmergedTree = true)
            .assertIsDisplayed()
    }

    @Test
    fun `compare months action calls the callback`() {
        var compares = 0
        setContent(
            state = ActivitiesUiState(
                isLoading = false,
                activities = listOf(activity("dec-02", "2026-12-02T10:00:00Z")),
            ),
            onComparePeriods = { compares++ },
        )

        compose.onNodeWithTag("activities-list")
            .performScrollToNode(hasTestTag("activity-compare-months-2026-12"))
        compose.onNodeWithTag("activity-compare-months-2026-12")
            .assertIsDisplayed()
            .performClick()
        compose.onNodeWithText("Comparar meses", useUnmergedTree = true).assertExists()

        assertThat(compares).isEqualTo(1)
    }

    @Test
    fun `compare months action stays reachable at 200 percent`() {
        var compares = 0
        setContent(
            state = ActivitiesUiState(
                isLoading = false,
                activities = listOf(activity("dec-02", "2026-12-02T10:00:00Z")),
            ),
            fontScale = 2f,
            onComparePeriods = { compares++ },
        )

        compose.onNodeWithTag("activities-list")
            .performScrollToNode(hasTestTag("activity-compare-months-2026-12"))
        compose.onNodeWithTag("activity-compare-months-2026-12")
            .assertIsDisplayed()
            .performClick()

        assertThat(compares).isEqualTo(1)
    }

    @Test
    fun `enqueue snackbar offers follow action when imports exist`() {
        var messageShown = 0
        setContent(
            state = ActivitiesUiState(
                isLoading = false,
                activities = listOf(activity("dec-02", "2026-12-02T10:00:00Z")),
                recentImports = listOf(job("queued", "fila.fit", ImportJobStatus.QUEUED)),
                message = "1 arquivo na fila de importação",
            ),
            onMessageShown = { messageShown++ },
        )

        compose.waitUntil(timeoutMillis = SNACKBAR_TIMEOUT_MILLIS) {
            compose.onAllNodesWithText("Acompanhar").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("Acompanhar").performClick()
        compose.waitUntil(timeoutMillis = SNACKBAR_TIMEOUT_MILLIS) { messageShown == 1 }
    }

    @Test
    fun `enqueue snackbar with follow action clears itself after the action window`() {
        var messageShown = 0
        setContent(
            state = ActivitiesUiState(
                isLoading = false,
                activities = listOf(activity("dec-02", "2026-12-02T10:00:00Z")),
                recentImports = listOf(job("queued", "fila.fit", ImportJobStatus.QUEUED)),
                message = "1 arquivo na fila de importação",
            ),
            onMessageShown = { messageShown++ },
        )

        compose.waitUntil(timeoutMillis = SNACKBAR_TIMEOUT_MILLIS) {
            compose.onAllNodesWithText("Acompanhar").fetchSemanticsNodes().isNotEmpty()
        }
        compose.mainClock.advanceTimeBy(SNACKBAR_AUTO_DISMISS_MILLIS)
        compose.waitUntil(timeoutMillis = SNACKBAR_TIMEOUT_MILLIS) { messageShown == 1 }
        compose.onNodeWithText("Acompanhar").assertDoesNotExist()
    }

    @Test
    fun `enqueue snackbar has no follow action without imports`() {
        setContent(
            state = ActivitiesUiState(
                isLoading = false,
                activities = listOf(activity("dec-02", "2026-12-02T10:00:00Z")),
                message = "1 arquivo na fila de importação",
            ),
        )

        compose.waitUntil(timeoutMillis = SNACKBAR_TIMEOUT_MILLIS) {
            compose.onAllNodesWithText("1 arquivo na fila de importação").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("Acompanhar").assertDoesNotExist()
    }

    @Test
    fun `follow action scrolls to the imports footer`() {
        var messageShown = 0
        val activities = (1..8).map { day ->
            val suffix = day.toString().padStart(2, '0')
            activity("dec-$suffix", "2026-12-${suffix}T10:00:00Z")
        }
        setContent(
            state = ActivitiesUiState(
                isLoading = false,
                activities = activities,
                recentImports = listOf(job("done", "ok.fit", ImportJobStatus.DONE)),
                message = "1 arquivo na fila de importação",
            ),
            onMessageShown = { messageShown++ },
        )

        compose.waitUntil(timeoutMillis = SNACKBAR_TIMEOUT_MILLIS) {
            compose.onAllNodesWithText("Acompanhar").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("Acompanhar").performClick()
        compose.waitUntil(timeoutMillis = SNACKBAR_TIMEOUT_MILLIS) { messageShown == 1 }
        compose.onNodeWithTag("imports-toggle").assertIsDisplayed()
    }

    @Test
    fun `search field filters by query and clears with the trailing icon`() {
        setFilterableContent(
            activities = listOf(
                activity(
                    "dec-treadmill",
                    "2026-12-02T10:00:00Z",
                    source = ActivitySource.FIT,
                    modality = ActivityModality.TREADMILL,
                ),
                activity(
                    "dec-outdoor",
                    "2026-12-03T10:00:00Z",
                    source = ActivitySource.GPX,
                    modality = ActivityModality.OUTDOOR,
                ),
            ),
        )

        compose.onNodeWithTag("activities-search").assertIsDisplayed()
        compose.onNodeWithTag("activities-filter-open").assertIsDisplayed()
        compose.onNodeWithTag("activities-search-clear").assertDoesNotExist()
        compose.onNodeWithTag("activities-search").performTextInput("esteira")
        compose.onNodeWithTag("activities-search-clear").assertIsDisplayed()
        compose.onNodeWithTag("activities-clear-filters").assertIsDisplayed()
        compose.onNodeWithTag("activities-list").performScrollToNode(hasTestTag("activity-row-dec-treadmill"))
        compose.onNodeWithTag("activity-row-dec-treadmill").assertIsDisplayed()
        compose.onNodeWithTag("activity-row-dec-outdoor").assertDoesNotExist()

        compose.onNodeWithTag("activities-list").performScrollToNode(hasTestTag("activities-search-clear"))
        compose.onNodeWithTag("activities-search-clear")
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        compose.onNodeWithTag("activities-search-clear").assertDoesNotExist()
        compose.onNodeWithTag("activities-list").performScrollToNode(hasTestTag("activity-row-dec-outdoor"))
        compose.onNodeWithTag("activity-row-dec-outdoor").assertIsDisplayed()
        compose.onNodeWithTag("activities-list").performScrollToNode(hasTestTag("activity-row-dec-treadmill"))
        compose.onNodeWithTag("activity-row-dec-treadmill").assertIsDisplayed()
        compose.onNodeWithTag("activities-clear-filters").assertDoesNotExist()
    }

    @Test
    fun `filter sheet applies modality period and source without losing monthly grouping`() {
        setFilterableContent(
            activities = listOf(
                activity(
                    "dec-treadmill-fit",
                    "2026-12-02T10:00:00Z",
                    source = ActivitySource.FIT,
                    modality = ActivityModality.TREADMILL,
                ),
                activity(
                    "dec-outdoor-fit",
                    "2026-12-05T10:00:00Z",
                    source = ActivitySource.FIT,
                    modality = ActivityModality.OUTDOOR,
                ),
                activity(
                    "nov-treadmill-gpx",
                    "2026-11-30T10:00:00Z",
                    source = ActivitySource.GPX,
                    modality = ActivityModality.TREADMILL,
                ),
                activity(
                    "oct-treadmill-fit",
                    "2026-10-01T10:00:00Z",
                    source = ActivitySource.FIT,
                    modality = ActivityModality.TREADMILL,
                ),
            ),
        )

        compose.onNodeWithTag("activities-filter-open").assertIsDisplayed().performClick()
        compose.onNodeWithTag("activities-filter-sheet").assertIsDisplayed()
        compose.onNodeWithTag("activities-filter-modality-treadmill").performClick()
        compose.onNodeWithTag("activities-filter-period-last_30_days").performClick()
        compose.onNodeWithTag("activities-filter-source-fit").performClick()
        compose.onNodeWithTag("activities-filter-modality-treadmill").assertIsSelected()
        compose.onNodeWithTag("activities-filter-modality-all").assertIsNotSelected()
        compose.onNodeWithTag("activities-filter-apply").performClick()

        compose.onNodeWithTag("activities-filter-sheet").assertDoesNotExist()
        compose.onNodeWithTag("activities-filter-open").assertTextContains("Filtros (3)")
        compose.onNodeWithTag("activities-list").performScrollToNode(hasTestTag("activity-month-2026-12"))
        compose.onNodeWithTag("activity-month-2026-12").assertTextContains("1 corrida", substring = true)
        compose.onNodeWithTag("activities-list")
            .performScrollToNode(hasTestTag("activity-row-dec-treadmill-fit"))
        compose.onNodeWithTag("activity-row-dec-treadmill-fit").assertIsDisplayed()
        compose.onNodeWithTag("activity-row-dec-outdoor-fit").assertDoesNotExist()
        compose.onNodeWithTag("activity-row-nov-treadmill-gpx").assertDoesNotExist()
        compose.onNodeWithTag("activity-row-oct-treadmill-fit").assertDoesNotExist()
        compose.onNodeWithTag("activity-month-2026-11").assertDoesNotExist()
        compose.onNodeWithTag("activity-month-2026-10").assertDoesNotExist()

        compose.onNodeWithTag("activities-list").performScrollToNode(hasTestTag("activities-clear-filters"))
        compose.onNodeWithTag("activities-clear-filters")
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        compose.onNodeWithTag("activities-search-clear").assertDoesNotExist()
        compose.onNodeWithTag("activities-filter-open").assertTextEquals("Filtros")
        compose.onNodeWithTag("activities-list").performScrollToNode(hasTestTag("activity-row-dec-outdoor-fit"))
        compose.onNodeWithTag("activity-row-dec-outdoor-fit").assertIsDisplayed()
    }

    @Test
    fun `sheet reset clears facets but keeps the search query`() {
        setFilterableContent(
            activities = listOf(
                activity("dec-outdoor", "2026-12-03T10:00:00Z", modality = ActivityModality.OUTDOOR),
                activity("dec-treadmill", "2026-12-02T10:00:00Z", modality = ActivityModality.TREADMILL),
            ),
            initialFilter = ActivityHistoryFilter(
                query = "rua",
                modality = ActivityModalityFilter.TREADMILL,
                period = ActivityPeriodFilter.THIS_MONTH,
                source = ActivitySourceFilter.FIT,
            ),
        )
        compose.onNodeWithTag("activities-filter-empty").assertIsDisplayed()

        compose.onNodeWithTag("activities-filter-open").performClick()
        compose.onNodeWithTag("activities-filter-reset").performClick()
        compose.onNodeWithTag("activities-filter-apply").performClick()

        compose.onNodeWithTag("activities-filter-sheet").assertDoesNotExist()
        compose.onNodeWithTag("activities-filter-open").assertTextEquals("Filtros")
        compose.onNodeWithTag("activities-search-clear").assertIsDisplayed()
        compose.onNodeWithTag("activities-list").performScrollToNode(hasTestTag("activity-row-dec-outdoor"))
        compose.onNodeWithTag("activity-row-dec-outdoor").assertIsDisplayed()
        compose.onNodeWithTag("activity-row-dec-treadmill").assertDoesNotExist()
    }

    @Test
    fun `changing filter expands the latest month of the result`() {
        setFilterableContent(
            activities = listOf(
                activity("dec-outdoor-1", "2026-12-02T10:00:00Z", modality = ActivityModality.OUTDOOR),
                activity("dec-outdoor-2", "2026-12-05T10:00:00Z", modality = ActivityModality.OUTDOOR),
                activity("dec-outdoor-3", "2026-12-08T10:00:00Z", modality = ActivityModality.OUTDOOR),
                activity("nov-treadmill", "2026-11-30T10:00:00Z", modality = ActivityModality.TREADMILL),
            ),
        )
        compose.onNodeWithTag("activities-list").performScrollToNode(hasTestTag("activity-month-2026-11"))
        compose.onNodeWithTag("activity-month-2026-11")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Recolhido"))

        compose.onNodeWithTag("activities-list").performScrollToNode(hasTestTag("activities-filter-open"))
        compose.onNodeWithTag("activities-filter-open").performClick()
        compose.onNodeWithTag("activities-filter-modality-treadmill").performClick()
        compose.onNodeWithTag("activities-filter-apply").performClick()

        compose.onNodeWithTag("activities-filter-sheet").assertDoesNotExist()
        compose.onNodeWithTag("activity-month-2026-12").assertDoesNotExist()
        compose.onNodeWithTag("activities-list").performScrollToNode(hasTestTag("activity-month-2026-11"))
        compose.onNodeWithTag("activity-month-2026-11")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Expandido"))
        compose.onNodeWithTag("activities-list").performScrollToNode(hasTestTag("activity-row-nov-treadmill"))
        compose.onNodeWithTag("activity-row-nov-treadmill").assertIsDisplayed()

        compose.onNodeWithTag("activities-list").performScrollToNode(hasTestTag("activities-clear-filters"))
        compose.onNodeWithTag("activities-clear-filters").performClick()
        compose.onNodeWithTag("activities-list").performScrollToNode(hasTestTag("activity-month-2026-12"))
        compose.onNodeWithTag("activity-month-2026-12")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Expandido"))
    }

    @Test
    fun `changing query re-expands the collapsed latest month`() {
        setFilterableContent(
            activities = listOf(
                activity("dec-02", "2026-12-02T10:00:00Z"),
                activity("dec-05", "2026-12-05T10:00:00Z"),
                activity("dec-08", "2026-12-08T10:00:00Z"),
            ),
        )
        compose.onNodeWithTag("activities-list").performScrollToNode(hasTestTag("activity-month-2026-12"))
        compose.onNodeWithTag("activity-month-2026-12").performClick()
        compose.onNodeWithTag("activity-month-2026-12")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Recolhido"))

        compose.onNodeWithTag("activities-list").performScrollToNode(hasTestTag("activities-search"))
        compose.onNodeWithTag("activities-search").performTextInput("corrida")

        compose.onNodeWithTag("activities-list").performScrollToNode(hasTestTag("activity-month-2026-12"))
        compose.onNodeWithTag("activity-month-2026-12")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Expandido"))
    }

    @Test
    fun `filter empty state shows clear action and hides global empty state`() {
        var clears = 0
        setContent(
            state = ActivitiesUiState(
                isLoading = false,
                activities = emptyList(),
                totalActivityCount = 3,
                filter = ActivityHistoryFilter(query = "xyz"),
                showFirstImportTip = true,
            ),
            onClearFilters = { clears++ },
        )

        compose.onNodeWithTag("activities-search").assertIsDisplayed()
        compose.onNodeWithTag("activities-filter-empty").assertIsDisplayed()
        compose.onNodeWithText("Nenhuma corrida encontrada").assertIsDisplayed()
        compose.onNodeWithText("Nenhuma corrida importada").assertDoesNotExist()
        compose.onNodeWithTag("first-run-tip-first-import").assertDoesNotExist()
        compose.onNodeWithTag("activities-import").assertIsDisplayed()
        compose.onNodeWithTag("activity-month-2026-12").assertDoesNotExist()
        compose.onNodeWithTag("activities-clear-filters").assertIsDisplayed()

        compose.onNodeWithTag("activities-clear-filters").performClick()
        val emptyAction = hasText("Limpar filtros") and hasAnyAncestor(hasTestTag("activities-filter-empty"))
        compose.onNodeWithTag("activities-list")
            .performScrollToNode(hasText("Ajuste a busca ou limpe os filtros para ver todas as corridas."))
        compose.onNodeWithText("Ajuste a busca ou limpe os filtros para ver todas as corridas.")
            .assertIsDisplayed()
        compose.onNodeWithTag("activities-list").performScrollToNode(emptyAction)
        compose.onNode(emptyAction).performClick()
        assertThat(clears).isEqualTo(2)
    }

    @Test
    fun `filter empty state keeps footer imports reachable from the snackbar`() {
        var messageShown = 0
        setContent(
            state = ActivitiesUiState(
                isLoading = false,
                activities = emptyList(),
                totalActivityCount = 3,
                filter = ActivityHistoryFilter(query = "xyz"),
                recentImports = listOf(job("done", "ok.fit", ImportJobStatus.DONE)),
                message = "1 arquivo na fila de importação",
            ),
            onMessageShown = { messageShown++ },
        )

        compose.onNodeWithTag("activities-filter-empty").assertIsDisplayed()
        compose.waitUntil(timeoutMillis = SNACKBAR_TIMEOUT_MILLIS) {
            compose.onAllNodesWithText("Acompanhar").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("Acompanhar").performClick()
        compose.waitUntil(timeoutMillis = SNACKBAR_TIMEOUT_MILLIS) { messageShown == 1 }
        compose.onNodeWithTag("imports-toggle").assertIsDisplayed()
    }

    @Test
    fun `filter empty state keeps attention imports above the empty state`() {
        setContent(
            state = ActivitiesUiState(
                isLoading = false,
                activities = emptyList(),
                totalActivityCount = 3,
                filter = ActivityHistoryFilter(query = "xyz"),
                recentImports = listOf(
                    job("failed", "falhou.fit", ImportJobStatus.FAILED, error = "Arquivo inválido"),
                ),
            ),
        )

        compose.onNodeWithTag("imports-top").assertIsDisplayed()
        compose.onNodeWithTag("activities-list")
            .performScrollToNode(hasTestTag("activities-filter-empty"))
        compose.onNodeWithTag("activities-filter-empty").assertIsDisplayed()
        compose.onNodeWithTag("imports-footer").assertDoesNotExist()
    }

    @Test
    fun `filtered results keep plan badge and compare months`() {
        var compares = 0
        setContent(
            state = ActivitiesUiState(
                isLoading = false,
                activities = listOf(activity("dec-02", "2026-12-02T10:00:00Z")),
                totalActivityCount = 3,
                filter = ActivityHistoryFilter(query = "corrida"),
                linkedActivityIds = setOf("dec-02"),
            ),
            onComparePeriods = { compares++ },
        )

        compose.onNodeWithTag("activity-month-2026-12").assertTextContains("1 corrida", substring = true)
        compose.onNodeWithTag("activities-list")
            .performScrollToNode(hasTestTag("activity-row-dec-02"))
        compose.onNodeWithTag("activity-row-dec-02")
            .assertIsDisplayed()
            .assertContentDescriptionContains("vinculada ao plano", substring = true)
        compose.onNodeWithTag("activity-plan-badge-dec-02", useUnmergedTree = true).assertExists()
        compose.onNodeWithTag("activities-list")
            .performScrollToNode(hasTestTag("activity-compare-months-2026-12"))
        compose.onNodeWithTag("activity-compare-months-2026-12")
            .assertIsDisplayed()
            .performClick()
        assertThat(compares).isEqualTo(1)
    }

    @Test
    fun `filter sheet exposes radio semantics without duplicated selected text`() {
        setFilterableContent(
            activities = listOf(activity("dec-02", "2026-12-02T10:00:00Z", modality = ActivityModality.OUTDOOR)),
        )

        compose.onNodeWithTag("activities-filter-open")
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        compose.onNodeWithTag("activities-filter-sheet").assertIsDisplayed()
        compose.onNodeWithTag("activities-filter-modality-all")
            .assertIsSelected()
            .assertHeightIsAtLeast(48.dp)
            .assert(hasText("Todas"))
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton))
            .assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.ContentDescription))
        compose.onNodeWithTag("activities-filter-modality-outdoor")
            .assertIsNotSelected()
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        compose.onNodeWithTag("activities-filter-modality-outdoor").assertIsSelected()
        compose.onNodeWithTag("activities-filter-modality-all").assertIsNotSelected()
        compose.onNodeWithTag("activities-filter-period-all")
            .assertIsSelected()
            .assertHeightIsAtLeast(48.dp)
            .assert(hasText("Todos"))
            .assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.ContentDescription))
        compose.onNodeWithTag("activities-filter-source-all")
            .assertIsSelected()
            .assertHeightIsAtLeast(48.dp)
            .assert(hasText("Todas"))
        compose.onNodeWithTag("activities-filter-apply").assertHeightIsAtLeast(48.dp)
        compose.onNodeWithTag("activities-filter-reset").assertHeightIsAtLeast(48.dp)
        compose.onNodeWithTag("activities-search").assertHeightIsAtLeast(48.dp)
    }

    @Test
    fun `filter bar and sheet remain usable at 200 percent`() {
        setFilterableContent(
            activities = listOf(
                activity("dec-treadmill", "2026-12-02T10:00:00Z", modality = ActivityModality.TREADMILL),
                activity("dec-outdoor", "2026-12-03T10:00:00Z", modality = ActivityModality.OUTDOOR),
            ),
            fontScale = 2f,
        )

        compose.onNodeWithTag("activities-search").assertIsDisplayed()
        compose.onNodeWithTag("activities-list")
            .performScrollToNode(hasTestTag("activities-filter-open"))
        compose.onNodeWithTag("activities-filter-open").assertIsDisplayed().performClick()
        compose.onNodeWithTag("activities-filter-sheet").assertIsDisplayed()
        compose.onNodeWithTag("activities-filter-modality-treadmill")
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()
        compose.onNodeWithTag("activities-filter-apply")
            .performScrollTo()
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        compose.onNodeWithTag("activities-filter-sheet").assertDoesNotExist()
        compose.onNodeWithTag("activities-list")
            .performScrollToNode(hasTestTag("activity-row-dec-treadmill"))
        compose.onNodeWithTag("activity-row-dec-treadmill").assertIsDisplayed()
        compose.onNodeWithTag("activity-row-dec-outdoor").assertDoesNotExist()
    }

    private fun setFilterableContent(
        activities: List<ActivitySummary>,
        initialFilter: ActivityHistoryFilter = ActivityHistoryFilter(),
        fontScale: Float = 1f,
        today: LocalDate = LocalDate.of(2026, 12, 10),
    ) {
        val zone = ZoneId.of("UTC")
        compose.setContent {
            val density = LocalDensity.current
            var state by remember {
                mutableStateOf(
                    ActivitiesUiState(
                        isLoading = false,
                        activities = filterActivities(activities, initialFilter, today, zone),
                        totalActivityCount = activities.size,
                        filter = initialFilter,
                    ),
                )
            }
            CompositionLocalProvider(
                LocalDensity provides Density(density.density, fontScale = fontScale),
            ) {
                McTheme(darkTheme = true) {
                    ActivitiesContent(
                        state = state,
                        onImportClick = {},
                        onMessageShown = {},
                        onActivityClick = {},
                        onFilterChange = { next ->
                            state = state.copy(
                                filter = next,
                                activities = filterActivities(activities, next, today, zone),
                                totalActivityCount = activities.size,
                            )
                        },
                        onClearFilters = {
                            state = state.copy(
                                filter = ActivityHistoryFilter(),
                                activities = activities,
                                totalActivityCount = activities.size,
                            )
                        },
                    )
                }
            }
        }
    }

    private fun setContent(activities: List<ActivitySummary>, fontScale: Float = 1f) {
        setContent(
            state = ActivitiesUiState(isLoading = false, activities = activities),
            fontScale = fontScale,
        )
    }

    private fun setContent(
        state: ActivitiesUiState,
        fontScale: Float = 1f,
        onImportClick: () -> Unit = {},
        onActivityClick: (String) -> Unit = {},
        onDismissImport: (String) -> Unit = {},
        onOpenData: () -> Unit = {},
        onComparePeriods: () -> Unit = {},
        onRetryLoad: () -> Unit = {},
        onMessageShown: () -> Unit = {},
        onFilterChange: (ActivityHistoryFilter) -> Unit = {},
        onClearFilters: () -> Unit = {},
    ) {
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(density.density, fontScale = fontScale),
            ) {
                McTheme(darkTheme = true) {
                    ActivitiesContent(
                        state = state,
                        onImportClick = onImportClick,
                        onMessageShown = onMessageShown,
                        onActivityClick = onActivityClick,
                        onDismissImport = onDismissImport,
                        onOpenData = onOpenData,
                        onComparePeriods = onComparePeriods,
                        onRetryLoad = onRetryLoad,
                        onFilterChange = onFilterChange,
                        onClearFilters = onClearFilters,
                    )
                }
            }
        }
    }

    private fun activity(
        id: String,
        startTime: String,
        meters: Double = 5_000.0,
        zoneId: String = "UTC",
        hasDistance: Boolean = true,
        source: ActivitySource = ActivitySource.GPX,
        modality: ActivityModality = ActivityModality.UNKNOWN,
    ) = ActivitySummary(
        id = id,
        source = source,
        sport = Sport.RUNNING,
        startTime = Instant.parse(startTime),
        durationSec = 2_100,
        distance = Distance(if (hasDistance) meters else 0.0),
        averageHeartRate = 145,
        maxHeartRate = 160,
        averagePace = Pace.of(minutes = 7, seconds = 0),
        averageCadenceSpm = 174,
        modality = modality,
        modalitySource = if (modality == ActivityModality.UNKNOWN) null else ModalitySource.PARSER,
        zoneId = zoneId,
        hasDistance = hasDistance,
    )

    private fun job(
        id: String,
        fileName: String,
        status: ImportJobStatus,
        error: String? = null,
        activityId: String? = null,
    ) = ImportJobSummary(
        id = id,
        fileName = fileName,
        status = status,
        activityId = activityId,
        errorCode = null,
        errorMessage = error,
        createdAt = Instant.parse("2026-12-02T10:00:00Z"),
        finishedAt = null,
    )

    private companion object {
        const val SNACKBAR_TIMEOUT_MILLIS = 5_000L
        const val SNACKBAR_AUTO_DISMISS_MILLIS = 15_000L
    }
}
