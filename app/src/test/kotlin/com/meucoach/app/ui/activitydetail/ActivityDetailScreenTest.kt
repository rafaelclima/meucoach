package com.meucoach.app.ui.activitydetail

import android.net.Uri
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.Density
import com.meucoach.app.ui.common.formatDateTime
import com.meucoach.app.ui.common.formatDuration
import com.meucoach.core.designsystem.theme.McTheme
import com.meucoach.core.domain.calibration.CalibrationCandidate
import com.meucoach.core.domain.calibration.CalibrationSessionLink
import com.meucoach.core.domain.feedback.ExecutedWorkout
import com.meucoach.core.domain.feedback.NotGradedReason
import com.meucoach.core.domain.feedback.SessionComparisonCalculator
import com.meucoach.core.domain.feedback.WorkoutFeedback
import com.meucoach.core.domain.feedback.WorkoutFeedbackCalculator
import com.meucoach.core.domain.feedback.WorkoutStars
import com.meucoach.core.domain.prescription.QualityKind
import com.meucoach.core.domain.prescription.WorkoutType
import com.meucoach.core.domain.story.RouteData
import com.meucoach.core.domain.story.RouteKmMark
import com.meucoach.core.domain.story.RoutePoint
import com.meucoach.core.domain.story.StoryDuration
import com.meucoach.core.domain.story.StoryExtra
import com.meucoach.core.domain.story.StoryMapStyle
import com.meucoach.core.domain.story.StoryPlanCalculator
import com.meucoach.core.domain.story.StoryPreset
import com.meucoach.core.domain.story.StoryRecipe
import com.meucoach.core.domain.story.StoryRouteStroke
import com.meucoach.core.domain.zones.HrZoneDistribution
import com.meucoach.core.domain.zones.HrZoneDuration
import com.meucoach.core.model.ActivityLap
import com.meucoach.core.model.ActivityModality
import com.meucoach.core.model.ActivitySample
import com.meucoach.core.model.ActivitySource
import com.meucoach.core.model.DataConfidence
import com.meucoach.core.model.ExecutionSource
import com.meucoach.core.model.HeartRateZone
import com.meucoach.core.model.ModalitySource
import com.meucoach.core.model.Pace
import org.assertj.core.api.Assertions.assertThat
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
class ActivityDetailScreenTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `shows loading`() {
        setContent { ActivityDetailContent(state = ActivityDetailUiState(), onBack = {}) }

        compose.onNodeWithTag("activity-detail-loading").assertIsDisplayed()
    }

    @Test
    fun `shows hero and loading row while derived detail is still loading`() {
        setContent {
            ActivityDetailContent(
                state = ActivityDetailUiState(
                    isLoading = true,
                    activity = ActivityDetailTestData.activity(),
                ),
                onBack = {},
            )
        }

        compose.onNodeWithText("Corrida").assertIsDisplayed()
        val list = compose.onNodeWithTag("activity-detail-list")
        list.performScrollToNode(hasTestTag("activity-detail-loading"))
        compose.onNodeWithTag("activity-detail-loading").assertIsDisplayed()
        compose.onNodeWithTag("activity-chart-missing").assertDoesNotExist()
        compose.onNodeWithTag("activity-zones-missing").assertDoesNotExist()
        compose.onNodeWithTag("activity-detail-error").assertDoesNotExist()
    }

    @Test
    fun `keeps the partial hero and offers retry when derived loading fails`() {
        var retries = 0
        setContent {
            ActivityDetailContent(
                state = ActivityDetailUiState(
                    isLoading = false,
                    activity = ActivityDetailTestData.activity(),
                    loadError = ActivityDetailViewModel.LOAD_ERROR_MESSAGE,
                ),
                onBack = {},
                onRetryLoad = { retries++ },
            )
        }

        compose.onNodeWithText("Corrida").assertIsDisplayed()
        val list = compose.onNodeWithTag("activity-detail-list")
        list.performScrollToNode(hasTestTag("activity-detail-error"))
        compose.onNodeWithTag("activity-detail-error").assertIsDisplayed()
        compose.onNodeWithTag("activity-detail-loading").assertDoesNotExist()
        compose.onNodeWithTag("activity-chart-missing").assertDoesNotExist()
        list.performScrollToNode(hasTestTag("activity-detail-retry"))
        compose.onNodeWithTag("activity-detail-retry").performClick()
        assertThat(retries).isEqualTo(1)
    }

    @Test
    fun `shows a load error card and retries instead of an endless spinner`() {
        var retries = 0
        setContent {
            ActivityDetailContent(
                state = ActivityDetailUiState(
                    isLoading = false,
                    loadError = ActivityDetailViewModel.LOAD_ERROR_MESSAGE,
                ),
                onBack = {},
                onRetryLoad = { retries++ },
            )
        }

        compose.onNodeWithTag("activity-detail-error").assertIsDisplayed()
        compose.onNodeWithText(ActivityDetailViewModel.LOAD_ERROR_MESSAGE).assertIsDisplayed()
        compose.onNodeWithTag("activity-detail-loading").assertDoesNotExist()
        compose.onNodeWithTag("activity-detail-retry").performClick()
        assertThat(retries).isEqualTo(1)
    }

    @Test
    fun `shows not found with a back action`() {
        var back = false
        setContent {
            ActivityDetailContent(
                state = ActivityDetailUiState(isLoading = false, notFound = true),
                onBack = { back = true },
            )
        }

        compose.onNodeWithText("Corrida não encontrada").assertIsDisplayed()
        compose.onNodeWithText("Ela pode ter sido apagada. Volte para a lista de corridas.").assertIsDisplayed()
        compose.onNodeWithText("Voltar").performClick()
        assertThat(back).isTrue()
    }

    @Test
    fun `shows import warnings in an about this file card without merging them`() {
        val warnings = listOf(
            "O arquivo não trouxe a identificação do relógio.",
            "O arquivo tinha mais de uma sessão; só a primeira foi importada.",
        )
        setContent {
            ActivityDetailContent(
                state = ActivityDetailTestData.state(importWarnings = warnings),
                onBack = {},
            )
        }

        val list = compose.onNodeWithTag("activity-detail-list")
        list.performScrollToNode(hasTestTag("activity-import-warnings"))
        compose.onNodeWithTag("activity-import-warnings").assertIsDisplayed()
        compose.onNodeWithText("Sobre este arquivo").assertIsDisplayed()
        warnings.forEach { warning ->
            compose.onNodeWithText(warning).assertIsDisplayed()
        }
    }

    @Test
    fun `hides the import warnings card when there are no warnings`() {
        setContent {
            ActivityDetailContent(state = ActivityDetailTestData.state(), onBack = {})
        }

        compose.onNodeWithTag("activity-import-warnings").assertDoesNotExist()
        compose.onNodeWithText("Sobre este arquivo").assertDoesNotExist()
    }

    @Test
    fun `hero shows a dash and explains a missing distance`() {
        setContent {
            ActivityDetailContent(
                state = ActivityDetailTestData.state(
                    storedActivity = ActivityDetailTestData.activity(distanceM = null),
                ),
                onBack = {},
            )
        }

        compose.onNodeWithContentDescription("Distância não informada").assertIsDisplayed()
        compose.onNodeWithTag("activity-distance-missing").assertIsDisplayed()
        compose.onNodeWithText("Distância não informada neste arquivo.").assertIsDisplayed()
        compose.onNodeWithText("0,00 km", substring = true, useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun `splits show a dash for a lap without distance and keep the file pace`() {
        val base = ActivityDetailTestData.activity()
        val imported = base.imported.copy(
            laps = listOf(
                ActivityLap(
                    index = 0,
                    durationSec = 900,
                    distanceM = null,
                    averageHeartRate = 148,
                    averagePace = Pace.fromSecondsPerKm(360),
                ),
            ),
        )
        setContent {
            ActivityDetailContent(
                state = ActivityDetailTestData.state(storedActivity = base.copy(imported = imported)),
                onBack = {},
            )
        }

        val list = compose.onNodeWithTag("activity-detail-list")
        list.performScrollToNode(hasText("Trechos"))
        list.performScrollToNode(hasText("6:00") and hasAnyAncestor(hasTestTag("activity-splits-card")))
        compose.onNodeWithText("—", useUnmergedTree = true).assertExists()
        compose.onNodeWithText("0,00 km", substring = true, useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun `splits show the pace unit and fastest slowest highlights with a summary`() {
        setContent {
            ActivityDetailContent(state = varyingSplitsState(), onBack = {})
        }

        val list = compose.onNodeWithTag("activity-detail-list")
        list.performScrollToNode(hasTestTag("activity-splits-card"))
        compose.onNodeWithText("RITMO /km").assertIsDisplayed()
        compose.onNode(
            hasText("6:00") and hasAnyAncestor(hasTestTag("activity-splits-card")),
        ).assertIsDisplayed()
        compose.onNode(
            hasText("6:56") and hasAnyAncestor(hasTestTag("activity-splits-card")),
        ).assertIsDisplayed()
        list.performScrollToNode(hasTestTag("activity-split-fastest-0"))
        compose.onNodeWithTag("activity-split-fastest-0").assertTextContains("Mais rápido")
        compose.onNodeWithTag("activity-split-slowest-1").assertTextContains("Mais lento")
        list.performScrollToNode(hasTestTag("activity-splits-summary"))
        compose.onNodeWithTag("activity-splits-summary")
            .assertTextContains("Mais rápido: trecho 1 · Mais lento: trecho 2")
    }

    @Test
    fun `splits without distinct paces show no fastest slowest badges or summary`() {
        setContent {
            ActivityDetailContent(state = ActivityDetailTestData.state(), onBack = {})
        }

        compose.onNodeWithTag("activity-detail-list")
            .performScrollToNode(hasTestTag("activity-splits-card"))
        compose.onNodeWithTag("activity-splits-summary").assertDoesNotExist()
        compose.onNodeWithTag("activity-split-fastest-0").assertDoesNotExist()
        compose.onNodeWithTag("activity-split-slowest-0").assertDoesNotExist()
    }

    @Test
    fun `large font splits show the pace unit highlights and summary without clipping`() {
        setContent(fontScale = 2f) {
            ActivityDetailContent(state = varyingSplitsState(), onBack = {})
        }

        val list = compose.onNodeWithTag("activity-detail-list")
        list.performScrollToNode(hasTestTag("activity-splits-large-text"))
        compose.onNodeWithTag("activity-splits-large-text", useUnmergedTree = true).assertExists()
        compose.onNodeWithText("Ritmo 6:00 /km", substring = true, useUnmergedTree = true).assertExists()
        compose.onNodeWithText("Ritmo 6:56 /km", substring = true, useUnmergedTree = true).assertExists()
        compose.onNodeWithTag("activity-split-fastest-0", useUnmergedTree = true).assertExists()
        compose.onNodeWithTag("activity-split-slowest-1", useUnmergedTree = true).assertExists()
        compose.onNodeWithTag("activity-splits-summary", useUnmergedTree = true).assertExists()
        val listBounds = list.fetchSemanticsNode().boundsInRoot
        val cardBounds = compose.onNodeWithTag("activity-splits-card").fetchSemanticsNode().boundsInRoot
        assertThat(cardBounds.left).isGreaterThanOrEqualTo(listBounds.left - 0.5f)
        assertThat(cardBounds.right).isLessThanOrEqualTo(listBounds.right + 0.5f)
    }

    @Test
    fun `reading includes the fastest and slowest split summary when there is room`() {
        setContent {
            ActivityDetailContent(state = varyingSplitsState(), onBack = {})
        }

        val list = compose.onNodeWithTag("activity-detail-list")
        list.performScrollToNode(hasTestTag("activity-reading"))
        compose.onNode(
            hasText("Mais rápido: trecho 1 · Mais lento: trecho 2") and
                hasAnyAncestor(hasTestTag("activity-reading")),
        ).assertIsDisplayed()
    }

    @Test
    fun `reading shows the next plan step from the state when there is room`() {
        val next = NextPlanStep(
            date = LocalDate.parse("2026-12-29"),
            title = "Fácil 30 min",
            isRest = false,
        )
        setContent {
            ActivityDetailContent(
                state = ActivityDetailTestData.state().copy(nextPlanStep = next),
                onBack = {},
            )
        }

        val list = compose.onNodeWithTag("activity-detail-list")
        list.performScrollToNode(hasTestTag("activity-reading"))
        compose.onNode(
            hasText("Próximo do plano: 29/12 · Fácil 30 min") and
                hasAnyAncestor(hasTestTag("activity-reading")),
        ).assertIsDisplayed()
    }

    @Test
    fun `large font shows missing distance and import warnings without clipping`() {
        val warnings = listOf(
            "O arquivo não trouxe a identificação do relógio.",
            "O arquivo tinha mais de uma sessão; só a primeira foi importada.",
        )
        setContent(fontScale = 2f) {
            ActivityDetailContent(
                state = ActivityDetailTestData.state(
                    storedActivity = ActivityDetailTestData.activity(distanceM = null),
                    importWarnings = warnings,
                ),
                onBack = {},
            )
        }

        compose.onNodeWithContentDescription("Distância não informada").assertIsDisplayed()
        compose.onNodeWithTag("activity-distance-missing").assertIsDisplayed()
        val list = compose.onNodeWithTag("activity-detail-list")
        list.performScrollToNode(hasTestTag("activity-import-warnings"))
        compose.onNodeWithTag("activity-import-warnings").assertIsDisplayed()
        warnings.forEach { warning ->
            compose.onNodeWithText(warning).assertIsDisplayed()
        }
        val listBounds = list.fetchSemanticsNode().boundsInRoot
        val cardBounds = compose.onNodeWithTag("activity-import-warnings").fetchSemanticsNode().boundsInRoot
        assertThat(cardBounds.left).isGreaterThanOrEqualTo(listBounds.left - 0.5f)
        assertThat(cardBounds.right).isLessThanOrEqualTo(listBounds.right + 0.5f)
    }

    @Test
    fun `shows the story tip on a routed detail while due`() {
        com.meucoach.app.firstrun.FirstRunTipStore(
            androidx.test.core.app.ApplicationProvider.getApplicationContext(),
        ).reset()
        setContent {
            ActivityDetailContent(state = ActivityDetailTestData.state().copy(showStoryTip = true), onBack = {})
        }

        compose.onNodeWithTag("activity-detail-list")
            .performScrollToNode(hasText("Sua corrida em detalhe"))
        compose.onNodeWithTag("first-run-tip-run-detail-story").assertIsDisplayed()
        compose.onNodeWithText("Aqui dá para gerar Story e Arte da corrida. A arte funciona offline.")
            .assertIsDisplayed()
    }

    @Test
    fun `shows hero metrics and explainable sections`() {
        val state = ActivityDetailTestData.state()
        val insight = state.insights.single().message
        setContent {
            ActivityDetailContent(state = state, onBack = {})
        }

        compose.onNodeWithText("Corrida").assertIsDisplayed()
        compose.onNodeWithText("5,00").assertIsDisplayed()
        compose.onNodeWithContentDescription("Voltar").assertIsDisplayed()

        val list = compose.onNodeWithTag("activity-detail-list")
        list.performScrollToNode(hasTestTag("activity-reading"))
        compose.onNodeWithText("LEITURA DA CORRIDA").assertIsDisplayed()
        compose.onNodeWithText(insight).assertIsDisplayed()
        compose.onNodeWithText("LEITURA DO COACH").assertDoesNotExist()

        list.performScrollToNode(hasText("Ritmo × FC × tempo"))
        compose.onNodeWithText("Ritmo × FC × tempo").assertIsDisplayed()
        list.performScrollToNode(hasText("Ritmo (/km) e FC (bpm) usam escalas independentes."))
        compose.onNodeWithText("Ritmo (/km) e FC (bpm) usam escalas independentes.").assertIsDisplayed()
        list.performScrollToNode(hasText("Ritmo 5:45–6:10/km"))
        compose.onNodeWithText("Ritmo 5:45–6:10/km").assertIsDisplayed()
        list.performScrollToNode(hasText("FC 140–160 bpm"))
        compose.onNodeWithText("FC 140–160 bpm").assertIsDisplayed()
        val chartDescription = "Gráfico de ritmo e frequência cardíaca ao longo do tempo. " +
            "Ritmo de 5:45 a 6:10 /km; FC de 140 a 160 bpm; duração 30:00."
        list.performScrollToNode(hasContentDescription(chartDescription))
        compose.onNodeWithContentDescription(chartDescription).assertIsDisplayed()

        list.performScrollToNode(hasText("Tempo em cada intensidade", substring = true))
        compose.onNodeWithText("Zonas de FC").assertIsDisplayed()
        compose.onNodeWithText("Tempo em cada intensidade", substring = true).assertIsDisplayed()

        list.performScrollToNode(hasText("Trechos"))
        compose.onNodeWithText("Trechos").assertIsDisplayed()

        compose.onNodeWithText("O que aprendemos").assertDoesNotExist()
        compose.onNodeWithText("R-ACT-01", substring = true).assertDoesNotExist()
        compose.onNodeWithText("EV-", substring = true).assertDoesNotExist()
    }

    @Test
    fun `declares treadmill modality and optional incline from the detail`() {
        var savedModality: com.meucoach.core.model.ActivityModality? = null
        var savedIncline: Double? = null
        var uiState by mutableStateOf(ActivityDetailTestData.state())
        setContent {
            ActivityDetailContent(
                state = uiState,
                onBack = {},
                onModalityChange = { modality, incline ->
                    savedModality = modality
                    savedIncline = incline
                    uiState = uiState.copy(modalitySave = ModalitySaveUiState.Saved)
                },
                onResetModalitySave = {
                    uiState = uiState.copy(modalitySave = ModalitySaveUiState.Idle)
                },
            )
        }

        val list = compose.onNodeWithTag("activity-detail-list")
        list.performScrollToNode(hasText("Onde foi esta corrida?"))
        compose.onNodeWithTag("modality-treadmill").performClick()
        compose.onNodeWithText(
            "O ritmo da esteira não calibra o pace de rua nem disputa os recordes de rua. " +
                "Volume e carga contam igual.",
        ).assertIsDisplayed()
        compose.onNodeWithTag("activity-modality-incline").performTextInput("1,5")
        list.performScrollToNode(hasTestTag("activity-modality-save"))
        compose.onNodeWithTag("activity-modality-save").performClick()

        assertThat(savedModality).isEqualTo(com.meucoach.core.model.ActivityModality.TREADMILL)
        assertThat(savedIncline).isEqualTo(1.5)
        list.performScrollToNode(hasText("Salvo."))
        compose.onNodeWithTag("activity-modality-saved").assertIsDisplayed()
        compose.onNodeWithText("Salvo.").assertIsDisplayed()
    }

    @Test
    fun `does not confirm modality before saving and shows inline error`() {
        var uiState by mutableStateOf(ActivityDetailTestData.state())
        setContent {
            ActivityDetailContent(
                state = uiState,
                onBack = {},
                onModalityChange = { _, _ ->
                    uiState = uiState.copy(
                        modalitySave = ModalitySaveUiState.Error("Não foi possível salvar. Tente de novo."),
                    )
                },
            )
        }

        val list = compose.onNodeWithTag("activity-detail-list")
        list.performScrollToNode(hasText("Onde foi esta corrida?"))
        compose.onNodeWithTag("modality-treadmill").performClick()
        list.performScrollToNode(hasTestTag("activity-modality-save"))
        compose.onNodeWithTag("activity-modality-save").performClick()

        compose.onNodeWithText("Salvo.").assertDoesNotExist()
        list.performScrollToNode(hasTestTag("activity-modality-error"))
        compose.onNodeWithTag("activity-modality-error").assertIsDisplayed()
        compose.onNodeWithText("Não foi possível salvar. Tente de novo.").assertIsDisplayed()
    }

    @Test
    fun `disables modality save while saving`() {
        setContent {
            ActivityDetailContent(
                state = ActivityDetailTestData.state().copy(modalitySave = ModalitySaveUiState.Saving),
                onBack = {},
                onModalityChange = { _, _ -> },
            )
        }

        val list = compose.onNodeWithTag("activity-detail-list")
        list.performScrollToNode(hasText("Onde foi esta corrida?"))
        compose.onNodeWithTag("modality-treadmill").performClick()
        list.performScrollToNode(hasTestTag("activity-modality-save"))
        compose.onNodeWithText("Salvando...").assertIsDisplayed()
        compose.onNodeWithTag("activity-modality-save").assertIsNotEnabled()
        compose.onNodeWithText("Salvo.").assertDoesNotExist()
    }

    @Test
    fun `rejects an incline outside the accepted range`() {
        setContent {
            ActivityDetailContent(
                state = ActivityDetailTestData.state(),
                onBack = {},
                onModalityChange = { _, _ -> },
            )
        }

        val list = compose.onNodeWithTag("activity-detail-list")
        list.performScrollToNode(hasText("Onde foi esta corrida?"))
        compose.onNodeWithTag("modality-treadmill").performClick()
        list.performScrollToNode(hasTestTag("activity-modality-incline"))
        compose.onNodeWithTag("activity-modality-incline").performTextInput("45")
        list.performScrollToNode(hasText("Use um valor entre 0 e 30."))
        compose.onNodeWithText("Use um valor entre 0 e 30.").assertIsDisplayed()
        list.performScrollToNode(hasTestTag("activity-modality-save"))
        compose.onNodeWithTag("activity-modality-save").assertIsNotEnabled()
    }

    @Test
    fun `clears saved confirmation when editing the modality fields`() {
        var resets = 0
        setContent {
            ActivityDetailContent(
                state = ActivityDetailTestData.state().copy(modalitySave = ModalitySaveUiState.Saved),
                onBack = {},
                onResetModalitySave = { resets += 1 },
            )
        }

        val list = compose.onNodeWithTag("activity-detail-list")
        list.performScrollToNode(hasText("Onde foi esta corrida?"))
        compose.onNodeWithTag("modality-treadmill").performClick()
        compose.onNodeWithTag("activity-modality-incline").performTextInput("1,5")

        assertThat(resets).isEqualTo(2)
    }

    @Test
    fun `declares total time when the file has no moving time`() {
        val stored = ActivityDetailTestData.activity().let { activity ->
            activity.copy(imported = activity.imported.copy(movingTimeSec = null))
        }
        setContent {
            ActivityDetailContent(
                state = ActivityDetailTestData.state(storedActivity = stored),
                onBack = {},
            )
        }

        compose.onNodeWithTag("activity-detail-list")
            .performScrollToNode(hasTestTag("activity-total-time-note"))
        compose.onNodeWithTag("activity-total-time-note").assertExists()
        compose.onNodeWithText("Tempo total", substring = true).assertExists()
    }

    @Test
    fun `explains a disabled save when nothing changed`() {
        setContent {
            ActivityDetailContent(
                state = ActivityDetailTestData.state(),
                onBack = {},
                onModalityChange = { _, _ -> },
            )
        }

        val list = compose.onNodeWithTag("activity-detail-list")
        list.performScrollToNode(hasText("Onde foi esta corrida?"))
        compose.onNodeWithText(
            "Sem declarar, este treino não calibra pace nem entra nos recordes de ritmo.",
        ).assertIsDisplayed()
        compose.onNodeWithTag("modality-treadmill").performClick()
        compose.onNodeWithTag("modality-unknown").performClick()

        list.performScrollToNode(hasText("Nada mudou para salvar."))
        compose.onNodeWithText("Nada mudou para salvar.").assertIsDisplayed()
        list.performScrollToNode(hasTestTag("activity-modality-save"))
        compose.onNodeWithTag("activity-modality-save").assertIsNotEnabled()
    }

    @Test
    fun `compares the planned and executed run`() {
        setContent {
            ActivityDetailContent(
                state = ActivityDetailTestData.state(comparison = ActivityDetailTestData.linkedComparison()),
                onBack = {},
            )
        }

        val list = compose.onNodeWithTag("activity-detail-list")
        list.performScrollToNode(hasTestTag("activity-comparison"))
        compose.onNodeWithText("PLANEJADO × EXECUTADO").assertIsDisplayed()
        compose.onNodeWithText("Fácil 30 min").assertIsDisplayed()
        compose.onNodeWithText("Duração", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Tudo dentro do planejado.").assertIsDisplayed()
        compose.onNodeWithText("R-", substring = true).assertDoesNotExist()
    }

    @Test
    fun `labels a free run without inventing a target`() {
        setContent {
            ActivityDetailContent(
                state = ActivityDetailTestData.state(comparison = ActivityDetailTestData.freeRunComparison()),
                onBack = {},
            )
        }

        val list = compose.onNodeWithTag("activity-detail-list")
        list.performScrollToNode(hasTestTag("activity-comparison"))
        compose.onNodeWithText("Treino livre").assertIsDisplayed()
        compose.onNodeWithText("Sem plano vinculado a esta corrida.").assertIsDisplayed()
        compose.onNodeWithText("Ritmo 6:00/km", substring = true).assertIsDisplayed()
        compose.onNodeWithText("no alvo", substring = true).assertDoesNotExist()
        compose.onNodeWithTag("activity-link-session").assertDoesNotExist()
    }

    @Test
    fun `offers calibration when the run can be a threshold effort`() {
        var calibratedId: String? = null
        setContent {
            ActivityDetailContent(
                state = ActivityDetailTestData.state().copy(
                    calibrationCandidate = CalibrationCandidate(
                        distanceM = 7_000.0,
                        durationSec = 1_800,
                        date = java.time.LocalDate.parse("2026-10-24"),
                        averageHeartRate = 176,
                        heartRateCoverage = 1.0,
                    ),
                ),
                onBack = {},
                onCalibrate = { calibratedId = it },
            )
        }

        val list = compose.onNodeWithTag("activity-detail-list")
        list.performScrollToNode(hasText("Esta corrida pode calibrar seu limite"))
        compose.onNodeWithText("Esta corrida pode calibrar seu limite").assertIsDisplayed()
        compose.onNodeWithTag("activity-calibration-structured").assertDoesNotExist()
        list.performScrollToNode(hasText("Usar esta corrida para calibrar"))
        compose.onNodeWithTag("activity-calibrate").performClick()

        assertThat(calibratedId).isEqualTo("activity-1")
    }

    @Test
    fun `warns when the calibration candidate came from a structured session`() {
        setContent {
            ActivityDetailContent(
                state = ActivityDetailTestData.state().copy(
                    calibrationCandidate = CalibrationCandidate(
                        distanceM = 7_000.0,
                        durationSec = 1_800,
                        date = java.time.LocalDate.parse("2026-10-24"),
                        averageHeartRate = 176,
                        heartRateCoverage = 1.0,
                        linkedSession = CalibrationSessionLink(
                            type = WorkoutType.QUALITY,
                            qualityKind = QualityKind.INTERVALS,
                        ),
                    ),
                ),
                onBack = {},
            )
        }

        val list = compose.onNodeWithTag("activity-detail-list")
        list.performScrollToNode(hasText("Esta corrida pode calibrar seu limite"))
        list.performScrollToNode(hasTestTag("activity-calibration-structured"))
        compose.onNodeWithTag("activity-calibration-structured").assertIsDisplayed()
        compose.onNodeWithText(
            "Esta corrida está ligada a um treino planejado de qualidade (intervalado) — " +
                "não é um teste contínuo. Só use se foi um esforço máximo e contínuo de 25 a 35 min.",
        ).assertIsDisplayed()
    }

    @Test
    fun `hides calibration when the run is not a threshold effort`() {
        setContent {
            ActivityDetailContent(state = ActivityDetailTestData.state(), onBack = {})
        }

        compose.onNodeWithTag("activity-detail-list")
            .performScrollToNode(hasText("Story da corrida"))
        compose.onNodeWithTag("activity-calibrate").assertDoesNotExist()
    }

    @Test
    fun `confirms before deleting the race with honest trash copy`() {
        var deleted = false
        setContent {
            ActivityDetailContent(
                state = ActivityDetailTestData.state(),
                onBack = {},
                onDelete = { deleted = true },
            )
        }

        compose.onNodeWithTag("activity-menu").performClick()
        compose.onNodeWithText("Apagar corrida").performClick()
        compose.onNodeWithText("Apagar corrida?").assertIsDisplayed()
        compose.onNodeWithText("A corrida vai para a lixeira por 7 dias", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Perfil › Dados e serviços › Lixeira", substring = true).assertIsDisplayed()
        compose.onNodeWithText(
            "A foto e a arte ficam guardadas enquanto a corrida estiver na lixeira",
            substring = true,
        ).assertIsDisplayed()
        compose.onNodeWithText("são apagadas de vez no expurgo automático", substring = true).assertIsDisplayed()
        compose.onNodeWithText("não pode ser desfeita", substring = true).assertDoesNotExist()
        assertThat(deleted).isFalse()

        compose.onNodeWithTag("activity-delete-confirm").performClick()
        assertThat(deleted).isTrue()
    }

    @Test
    fun `keeps the confirmation open with progress while deleting`() {
        var uiState by mutableStateOf(ActivityDetailTestData.state())
        setContent {
            ActivityDetailContent(
                state = uiState,
                onBack = {},
                onDelete = { uiState = uiState.copy(isDeleting = true) },
            )
        }

        compose.onNodeWithTag("activity-menu").performClick()
        compose.onNodeWithText("Apagar corrida").performClick()
        compose.onNodeWithTag("activity-delete-confirm").performClick()

        compose.onNodeWithText("Apagar corrida?").assertIsDisplayed()
        compose.onNodeWithText("Apagando...").assertIsDisplayed()
        compose.onNodeWithTag("activity-delete-confirm").assertIsNotEnabled()
        compose.onNodeWithTag("activity-delete-cancel").assertIsNotEnabled()
    }

    @Test
    fun `closes the confirmation and shows the error when delete fails`() {
        var uiState by mutableStateOf(ActivityDetailTestData.state())
        setContent {
            ActivityDetailContent(
                state = uiState,
                onBack = {},
                onDelete = {
                    uiState = uiState.copy(
                        isDeleting = false,
                        deleteError = "Não foi possível apagar a corrida. Tente de novo.",
                    )
                },
                onClearDeleteError = { uiState = uiState.copy(deleteError = null) },
            )
        }

        compose.onNodeWithTag("activity-menu").performClick()
        compose.onNodeWithText("Apagar corrida").performClick()
        compose.onNodeWithTag("activity-delete-confirm").performClick()

        compose.onNodeWithText("Apagar corrida?").assertDoesNotExist()
        compose.onNodeWithText("Não foi possível apagar").assertIsDisplayed()
        compose.onNodeWithText("Não foi possível apagar a corrida. Tente de novo.").assertIsDisplayed()
        compose.onNodeWithText("Fechar").performClick()
        compose.onNodeWithText("Não foi possível apagar").assertDoesNotExist()
    }

    @Test
    fun `opens the story studio from the card`() {
        var opened = false
        setContent {
            ActivityDetailContent(
                state = ActivityDetailTestData.state(),
                onBack = {},
                storyActions = StoryStudioActions(onOpen = { opened = true }),
            )
        }

        val list = compose.onNodeWithTag("activity-detail-list")
        list.performScrollToNode(hasTestTag("story-studio-open"))
        compose.onNodeWithTag("story-studio-open").performClick()

        assertThat(opened).isTrue()
    }

    @Test
    fun `shows the art studio without a valid route when only the art plan exists`() {
        val base = ActivityDetailTestData.activity()
        val noGpsImported = base.imported.copy(
            samples = base.imported.samples.map { it.copy(latitude = null, longitude = null) },
        )
        val noGpsActivity = base.copy(imported = noGpsImported)
        val artPlan = StoryPlanCalculator.calculateWithoutRoute(noGpsImported)
            ?.copy(localDate = noGpsActivity.localDate)
        assertThat(artPlan).isNotNull()

        setContent {
            ActivityDetailContent(
                state = ActivityDetailUiState(
                    isLoading = false,
                    activity = noGpsActivity,
                    storyStudio = StoryStudioUiState(artPlan = artPlan),
                ),
                onBack = {},
            )
        }

        val list = compose.onNodeWithTag("activity-detail-list")
        list.performScrollToNode(hasText("Arte da corrida"))
        compose.onNodeWithText("Arte da corrida").assertIsDisplayed()
        val copy = "Este arquivo não trouxe rota GPS. A Arte usa distância, ritmo e tempo (ou sua foto)."
        list.performScrollToNode(hasText(copy))
        compose.onNodeWithText(copy).assertIsDisplayed()
        list.performScrollToNode(hasTestTag("story-studio-open"))
        compose.onNodeWithTag("story-studio-open").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Abrir Arte").assertIsDisplayed()
        compose.onNodeWithText("Story da corrida").assertDoesNotExist()
        compose.onNodeWithText("OpenFreeMap", substring = true).assertDoesNotExist()
        list.performScrollToNode(hasTestTag("activity-story-card"))
        compose.onNodeWithTag("activity-story-card").assertIsDisplayed()
        compose.onNodeWithTag("story-card-preview").assertDoesNotExist()
    }

    @Test
    fun `uses the art card and hides the story tip with a one-point route`() {
        val base = ActivityDetailTestData.activity()
        val onePointImported = base.imported.copy(
            samples = listOf(base.imported.samples.first()),
        )
        val onePointActivity = base.copy(imported = onePointImported)
        val plan = StoryPlanCalculator.calculate(onePointImported, targetDurationSec = 15)
        val artPlan = StoryPlanCalculator.calculateWithoutRoute(onePointImported)
            ?.copy(localDate = onePointActivity.localDate)
        assertThat(plan).isNull()
        assertThat(artPlan).isNotNull()

        setContent {
            ActivityDetailContent(
                state = ActivityDetailUiState(
                    isLoading = false,
                    activity = onePointActivity,
                    storyStudio = StoryStudioUiState(plan = plan, artPlan = artPlan),
                    showStoryTip = false,
                ),
                onBack = {},
            )
        }

        val list = compose.onNodeWithTag("activity-detail-list")
        list.performScrollToNode(hasText("Arte da corrida"))
        compose.onNodeWithText("Arte da corrida").assertIsDisplayed()
        compose.onNodeWithText("Story da corrida").assertDoesNotExist()
        compose.onNodeWithText("Story Studio").assertDoesNotExist()
        list.performScrollToNode(hasTestTag("story-studio-open"))
        compose.onNodeWithText("Abrir Arte").assertIsDisplayed()
        compose.onNodeWithTag("story-card-preview").assertDoesNotExist()
        compose.onNodeWithTag("first-run-tip-run-detail-story").assertDoesNotExist()
    }

    @Test
    fun `hides the studio without a story plan and without an art plan`() {
        val base = ActivityDetailTestData.activity()
        val noGpsImported = base.imported.copy(
            samples = base.imported.samples.map { it.copy(latitude = null, longitude = null) },
        )
        val noGpsActivity = base.copy(imported = noGpsImported)

        setContent {
            ActivityDetailContent(
                state = ActivityDetailUiState(
                    isLoading = false,
                    activity = noGpsActivity,
                    storyStudio = StoryStudioUiState(plan = null, artPlan = null),
                ),
                onBack = {},
            )
        }

        compose.onNodeWithTag("story-studio-open").assertDoesNotExist()
        compose.onNodeWithText("Arte da corrida").assertDoesNotExist()
        compose.onNodeWithText("Story da corrida").assertDoesNotExist()
    }

    @Test
    fun `explains the public map tiles and keeps the route drawing local`() {
        setContent {
            ActivityDetailContent(state = ActivityDetailTestData.state(), onBack = {})
        }

        val list = compose.onNodeWithTag("activity-detail-list")
        list.performScrollToNode(hasText("Traçado a partir do GPS; este desenho fica no aparelho."))
        compose.onNodeWithText("Traçado a partir do GPS; este desenho fica no aparelho.").assertIsDisplayed()
        list.performScrollToNode(hasText("Story da corrida"))
        compose.onNodeWithText("Story da corrida").assertIsDisplayed()
        compose.onNodeWithText("Vídeo 9:16 com rota, km e encerramento.", substring = true).assertIsDisplayed()
        list.performScrollToNode(hasText("OpenFreeMap/OpenStreetMap", substring = true))
        compose.onNodeWithText("OpenFreeMap/OpenStreetMap", substring = true).assertIsDisplayed()
        compose.onNodeWithText("região aproximada da rota", substring = true).assertIsDisplayed()
        compose.onNodeWithText("nenhuma coordenada exata é enviada", substring = true).assertDoesNotExist()
        compose.onNodeWithText("A localização não sai do aparelho.", substring = true).assertDoesNotExist()
    }

    @Test
    fun `forwards the route stroke selected in the video studio`() {
        var selected: StoryRouteStroke? = null
        setContent {
            ActivityDetailContent(
                state = ActivityDetailTestData.state().copy(
                    storyStudio = StoryStudioUiState(isOpen = true),
                ),
                onBack = {},
                storyActions = StoryStudioActions(onRouteStroke = { selected = it }),
            )
        }

        compose.onNodeWithTag("story-route-stroke-dashed").performScrollTo().performClick()

        assertThat(selected).isEqualTo(StoryRouteStroke.DASHED)
    }

    @Test
    fun `summarizes the recipe and keeps the options inside the studio`() {
        val base = ActivityDetailTestData.state()
        setContent {
            ActivityDetailContent(
                state = base.copy(
                    storyStudio = base.storyStudio.copy(
                        recipe = StoryRecipe(
                            preset = StoryPreset.CUSTOM,
                            extras = listOf(StoryExtra.AVG_HR),
                            duration = StoryDuration.SEC_30,
                            mapStyle = StoryMapStyle.MEUCOACH_LIGHT,
                        ),
                    ),
                ),
                onBack = {},
            )
        }

        val list = compose.onNodeWithTag("activity-detail-list")
        list.performScrollToNode(hasText("Três essenciais + FC média · 30 s · mapa claro."))
        compose.onNodeWithText("Três essenciais + FC média · 30 s · mapa claro.").assertIsDisplayed()
        compose.onNodeWithTag("story-style-dark").assertDoesNotExist()
        compose.onNodeWithTag("story-style-light").assertDoesNotExist()
        compose.onNodeWithTag("story-style-terrain").assertDoesNotExist()
    }

    @Test
    fun `offers cancel while preparing the map`() {
        var cancelled = false
        setContent {
            ActivityDetailContent(
                state = ActivityDetailTestData.state().copy(
                    storyExport = StoryExportUiState.PreparingMap,
                ),
                onBack = {},
                onCancelStory = { cancelled = true },
            )
        }

        val list = compose.onNodeWithTag("activity-detail-list")
        list.performScrollToNode(hasText("Baixando o mapa público…"))
        compose.onNodeWithText("Baixando o mapa público…").assertIsDisplayed()
        list.performScrollToNode(hasText("Cancelar"))
        compose.onNodeWithTag("story-cancel").performClick()

        assertThat(cancelled).isTrue()
    }

    @Test
    fun `shows the estimate, background hint and cancel while generating`() {
        var cancelled = false
        setContent {
            ActivityDetailContent(
                state = ActivityDetailTestData.state().copy(
                    storyExport = StoryExportUiState.Generating(progress = 0.25f, etaSec = 12),
                ),
                onBack = {},
                onCancelStory = { cancelled = true },
            )
        }

        val list = compose.onNodeWithTag("activity-detail-list")
        list.performScrollToNode(hasText("Pode sair da tela: avisamos quando ficar pronto."))
        compose.onNodeWithText("Gerando vídeo… 25%").assertExists()
        compose.onNodeWithText("Cerca de 12 s restantes").assertIsDisplayed()
        compose.onNodeWithText("Pode sair da tela: avisamos quando ficar pronto.").assertIsDisplayed()
        list.performScrollToNode(hasText("Cancelar"))
        compose.onNodeWithTag("story-cancel").performClick()

        assertThat(cancelled).isTrue()
    }

    @Test
    fun `shares the video and explains a missing poster`() {
        val uri = Uri.parse("content://media/external/video/media/42")
        var shared: Uri? = null
        setContent {
            ActivityDetailContent(
                state = ActivityDetailTestData.state().copy(
                    storyExport = StoryExportUiState.Done(uri = uri, savedToGallery = true),
                ),
                onBack = {},
                onShareStory = { shared = it },
            )
        }

        val list = compose.onNodeWithTag("activity-detail-list")
        list.performScrollToNode(hasText("Vídeo salvo na galeria."))
        compose.onNodeWithText("Vídeo salvo na galeria.").assertIsDisplayed()
        list.performScrollToNode(hasText("O pôster 4:5 não pôde ser gerado; o vídeo está pronto."))
        compose.onNodeWithText("O pôster 4:5 não pôde ser gerado; o vídeo está pronto.").assertIsDisplayed()
        list.performScrollToNode(hasTestTag("story-share-video"))
        compose.onNodeWithTag("story-share-video").performClick()
        compose.onNodeWithTag("story-share-poster").assertDoesNotExist()

        assertThat(shared).isEqualTo(uri)
    }

    @Test
    fun `shares the cover and the poster separately`() {
        val uri = Uri.parse("content://media/external/video/media/42")
        val cover = Uri.parse("content://media/external/images/media/43")
        val poster = Uri.parse("content://media/external/images/media/44")
        var sharedCover: Uri? = null
        var sharedPoster: Uri? = null
        setContent {
            ActivityDetailContent(
                state = ActivityDetailTestData.state().copy(
                    storyExport = StoryExportUiState.Done(
                        uri = uri,
                        savedToGallery = true,
                        coverUri = cover,
                        posterUri = poster,
                    ),
                ),
                onBack = {},
                onShareCover = { sharedCover = it },
                onSharePoster = { sharedPoster = it },
            )
        }

        val list = compose.onNodeWithTag("activity-detail-list")
        list.performScrollToNode(hasText("Vídeo, capa 9:16 e pôster 4:5 salvos na galeria."))
        compose.onNodeWithText("Vídeo, capa 9:16 e pôster 4:5 salvos na galeria.").assertIsDisplayed()
        list.performScrollToNode(hasText("A capa 9:16 é o frame final, para stories. O pôster 4:5 é a capa do feed."))
        compose.onNodeWithText(
            "A capa 9:16 é o frame final, para stories. O pôster 4:5 é a capa do feed.",
        ).assertIsDisplayed()
        compose.onNodeWithText("pronta para o feed", substring = true).assertDoesNotExist()

        list.performScrollToNode(hasTestTag("story-share-poster"))
        compose.onNodeWithTag("story-share-poster").performClick()
        list.performScrollToNode(hasTestTag("story-share-cover"))
        compose.onNodeWithText("Compartilhar capa 9:16").assertIsDisplayed()
        compose.onNodeWithTag("story-share-cover").performClick()

        assertThat(sharedPoster).isEqualTo(poster)
        assertThat(sharedCover).isEqualTo(cover)
    }

    @Test
    fun `hides the pace legend and explains the heart-rate-only chart`() {
        val base = ActivityDetailTestData.activity()
        val samples = base.imported.samples.map { it.copy(speedMps = null) }
        val activity = base.copy(imported = base.imported.copy(samples = samples))
        setContent {
            ActivityDetailContent(
                state = ActivityDetailTestData.state(storedActivity = activity),
                onBack = {},
            )
        }

        val list = compose.onNodeWithTag("activity-detail-list")
        list.performScrollToNode(hasText("Ritmo × FC × tempo"))
        list.performScrollToNode(hasText("FC em bpm, em escala própria do gráfico."))
        compose.onNodeWithText("FC em bpm, em escala própria do gráfico.").assertIsDisplayed()
        compose.onNodeWithText("Ritmo 5:45–6:10/km").assertDoesNotExist()
        list.performScrollToNode(hasText("FC 140–160 bpm"))
        compose.onNodeWithText("FC 140–160 bpm").assertIsDisplayed()
        val chartDescription = "Gráfico de frequência cardíaca ao longo do tempo. " +
            "FC de 140 a 160 bpm; duração 30:00."
        list.performScrollToNode(hasContentDescription(chartDescription))
        compose.onNodeWithContentDescription(chartDescription).assertIsDisplayed()
    }

    @Test
    fun `shows canonical zone labels, accessible bar and no coverage note when complete`() {
        val state = ActivityDetailTestData.state()
        val distribution = requireNotNull(state.hrZones)
        setContent {
            ActivityDetailContent(state = state, onBack = {})
        }

        val list = compose.onNodeWithTag("activity-detail-list")
        list.performScrollToNode(hasText("Zonas de FC"))
        compose.onNodeWithText("Zonas de FC").assertIsDisplayed()
        list.performScrollToNode(hasText("Z1 · Recuperação"))
        compose.onNodeWithText("Z1 · Recuperação").assertIsDisplayed()
        list.performScrollToNode(hasText("Z2 · Base"))
        compose.onNodeWithText("Z2 · Base").assertIsDisplayed()
        list.performScrollToNode(hasText("Z3 · Moderado"))
        compose.onNodeWithText("Z3 · Moderado").assertIsDisplayed()
        list.performScrollToNode(hasText("Z4 · Limiar"))
        compose.onNodeWithText("Z4 · Limiar").assertIsDisplayed()
        list.performScrollToNode(hasText("Z5 · VO2max"))
        compose.onNodeWithText("Z5 · VO2max").assertIsDisplayed()
        list.performScrollToNode(hasContentDescription(zonesBarDescription(distribution)))
        compose.onNodeWithContentDescription(zonesBarDescription(distribution)).assertIsDisplayed()
        compose.onNodeWithTag("activity-zones-coverage").assertDoesNotExist()
        list.performScrollToNode(hasTestTag("zone-row-Z2"))
        compose.onNodeWithTag("zone-row-Z2")
            .assertTextContains("Z2 · Base")
            .assertTextContains(formatDuration(distribution.durationOf(HeartRateZone.Z2)))
        assertThat(distribution.totalSec).isEqualTo(distribution.elapsedSec)
    }

    @Test
    fun `shows partial heart-rate coverage without inventing missing time`() {
        val partial = HrZoneDistribution(
            zones = listOf(
                HrZoneDuration(HeartRateZone.Z1, 0),
                HrZoneDuration(HeartRateZone.Z2, 120),
                HrZoneDuration(HeartRateZone.Z3, 60),
                HrZoneDuration(HeartRateZone.Z4, 0),
                HrZoneDuration(HeartRateZone.Z5, 0),
            ),
            totalSec = 180,
            elapsedSec = 1_800,
        )
        setContent {
            ActivityDetailContent(
                state = ActivityDetailTestData.state().copy(hrZones = partial),
                onBack = {},
            )
        }

        val list = compose.onNodeWithTag("activity-detail-list")
        list.performScrollToNode(hasTestTag("activity-zones-coverage"))
        compose.onNodeWithText(
            "Com FC em 3:00 de 30:00 (10%). Os percentuais usam só o tempo com FC.",
        ).assertIsDisplayed()
        list.performScrollToNode(hasContentDescription("Distribuição por zona: Z2 67%, Z3 33%."))
        compose.onNodeWithContentDescription("Distribuição por zona: Z2 67%, Z3 33%.")
            .assertIsDisplayed()
        list.performScrollToNode(hasTestTag("zone-row-Z2"))
        compose.onNodeWithTag("zone-row-Z2")
            .assertTextContains("Z2 · Base")
            .assertTextContains("2:00")
            .assertTextContains("67%")
        assertThat(zonesCoverageText(partial)).startsWith("Com FC em 3:00 de 30:00 (10%).")
    }

    @Test
    fun `stacks zones in large font without clipping`() {
        setContent(fontScale = 2f) {
            ActivityDetailContent(state = ActivityDetailTestData.state(), onBack = {})
        }

        val list = compose.onNodeWithTag("activity-detail-list")
        list.performScrollToNode(hasText("Z5 · VO2max"))
        compose.onNodeWithTag("activity-zones-large-text", useUnmergedTree = true).assertExists()
        compose.onNodeWithText("Z2 · Base").assertIsDisplayed()
        compose.onNodeWithText("Z5 · VO2max").assertIsDisplayed()

        val listBounds = list.fetchSemanticsNode().boundsInRoot
        val lastRow = compose.onNodeWithTag("zone-row-Z5", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        assertThat(lastRow.left).isGreaterThanOrEqualTo(listBounds.left - 0.5f)
        assertThat(lastRow.right).isLessThanOrEqualTo(listBounds.right + 0.5f)
    }

    @Test
    fun `renders in the light theme`() {
        compose.setContent {
            McTheme(darkTheme = false) {
                ActivityDetailContent(state = ActivityDetailTestData.state(), onBack = {})
            }
        }

        compose.onNodeWithText("Corrida").assertIsDisplayed()
    }

    @Test
    fun `large font shows a dash for a lap without distance`() {
        setContent(fontScale = 2f) {
            ActivityDetailContent(
                state = ActivityDetailTestData.state(
                    storedActivity = ActivityDetailTestData.activity(distanceM = null),
                ),
                onBack = {},
            )
        }

        val list = compose.onNodeWithTag("activity-detail-list")
        list.performScrollToNode(hasText("#1 · —"))
        compose.onNodeWithText("#1 · —", useUnmergedTree = true).assertExists()
        compose.onNodeWithText("0,00 km", substring = true, useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun `large font stacks metrics and splits instead of squeezing columns`() {
        setContent(fontScale = 2f) {
            ActivityDetailContent(state = ActivityDetailTestData.state(), onBack = {})
        }

        val list = compose.onNodeWithTag("activity-detail-list")
        list.performScrollToNode(hasTestTag("activity-metrics-large-text"))
        compose.onNodeWithTag("activity-metrics-large-text").assertExists()

        list.performScrollToNode(hasTestTag("activity-splits-large-text"))
        compose.onNodeWithTag("activity-splits-large-text", useUnmergedTree = true).assertExists()
    }

    @Test
    fun `large font stacks comparison rows instead of squeezing them`() {
        setContent(fontScale = 2f) {
            ActivityDetailContent(
                state = ActivityDetailTestData.state(comparison = ActivityDetailTestData.linkedComparison()),
                onBack = {},
            )
        }

        val list = compose.onNodeWithTag("activity-detail-list")
        list.performScrollToNode(hasText("PLANEJADO × EXECUTADO"))
        compose.onNodeWithTag("activity-comparison-large-text", useUnmergedTree = true).assertExists()
    }

    @Test
    fun `loading row has an accessible description`() {
        setContent { ActivityDetailContent(state = ActivityDetailUiState(), onBack = {}) }

        compose.onNode(hasTestTag("activity-detail-loading") and hasContentDescription("Carregando corrida"))
            .assertIsDisplayed()
    }

    @Test
    fun `preparing story announces its status politely`() {
        setContent {
            ActivityDetailContent(
                state = ActivityDetailTestData.state().copy(storyExport = StoryExportUiState.PreparingMap),
                onBack = {},
            )
        }

        val list = compose.onNodeWithTag("activity-detail-list")
        list.performScrollToNode(hasTestTag("story-progress-status"))
        val status = compose.onNodeWithTag("story-progress-status").fetchSemanticsNode()
        assertThat(status.config[SemanticsProperties.LiveRegion]).isEqualTo(LiveRegionMode.Polite)
        compose.onNodeWithText("Baixando o mapa público…").assertIsDisplayed()
    }

    @Test
    fun `generating story exposes accessible progress and polite status`() {
        setContent {
            ActivityDetailContent(
                state = ActivityDetailTestData.state().copy(
                    storyExport = StoryExportUiState.Generating(progress = 0.25f, etaSec = 12),
                ),
                onBack = {},
            )
        }

        val list = compose.onNodeWithTag("activity-detail-list")
        list.performScrollToNode(hasTestTag("story-progress-status"))
        val status = compose.onNodeWithTag("story-progress-status").fetchSemanticsNode()
        assertThat(status.config[SemanticsProperties.LiveRegion]).isEqualTo(LiveRegionMode.Polite)
        assertThat(status.config[SemanticsProperties.ProgressBarRangeInfo])
            .isEqualTo(ProgressBarRangeInfo(0.25f, 0f..1f))
        compose.onNodeWithText("Gerando vídeo… 25%").assertExists()
    }

    @Test
    fun `known modality starts collapsed and edits after tapping Corrigir`() {
        var savedModality: ActivityModality? = null
        var savedIncline: Double? = null
        val known = ActivityDetailTestData.activity(
            modality = ActivityModality.OUTDOOR,
            modalitySource = ModalitySource.PARSER,
        )
        var uiState by mutableStateOf(ActivityDetailTestData.state(storedActivity = known))
        setContent {
            ActivityDetailContent(
                state = uiState,
                onBack = {},
                onModalityChange = { modality, incline ->
                    savedModality = modality
                    savedIncline = incline
                    val current = requireNotNull(uiState.activity)
                    uiState = uiState.copy(
                        activity = current.copy(
                            imported = current.imported.copy(
                                modality = modality,
                                modalitySource = ModalitySource.USER,
                                inclinePercent = incline,
                            ),
                        ),
                        modalitySave = ModalitySaveUiState.Saved,
                    )
                },
                onResetModalitySave = { uiState = uiState.copy(modalitySave = ModalitySaveUiState.Idle) },
            )
        }

        val list = compose.onNodeWithTag("activity-detail-list")
        list.performScrollToNode(hasTestTag("activity-modality-card"))
        compose.onNodeWithTag("activity-modality-summary").assertIsDisplayed()
        compose.onNodeWithText("Onde foi: Rua").assertIsDisplayed()
        compose.onNodeWithText("Informado pelo arquivo do relógio.").assertIsDisplayed()
        compose.onNodeWithTag("activity-modality-edit").assertIsDisplayed()
        compose.onNodeWithTag("activity-modality-save").assertDoesNotExist()
        compose.onNodeWithTag("modality-outdoor").assertDoesNotExist()

        compose.onNodeWithTag("activity-modality-edit").performClick()
        list.performScrollToNode(hasText("Onde foi esta corrida?"))
        compose.onNodeWithText("Onde foi esta corrida?").assertIsDisplayed()
        compose.onNodeWithTag("modality-treadmill").performClick()
        list.performScrollToNode(hasTestTag("activity-modality-save"))
        compose.onNodeWithTag("activity-modality-save").performClick()

        assertThat(savedModality).isEqualTo(ActivityModality.TREADMILL)
        assertThat(savedIncline).isNull()
        list.performScrollToNode(hasText("Salvo."))
        compose.onNodeWithTag("activity-modality-saved").assertIsDisplayed()

        list.performScrollToNode(hasTestTag("activity-modality-close"))
        compose.onNodeWithTag("activity-modality-close").performClick()
        compose.onNodeWithTag("activity-modality-save").assertDoesNotExist()
        compose.onNodeWithTag("activity-modality-summary").assertIsDisplayed()
        compose.onNodeWithText("Onde foi: Esteira").assertIsDisplayed()
        compose.onNodeWithText("Corrigido por você.").assertIsDisplayed()
    }

    @Test
    fun `unknown modality starts expanded in the correction form`() {
        setContent {
            ActivityDetailContent(
                state = ActivityDetailTestData.state(),
                onBack = {},
                onModalityChange = { _, _ -> },
            )
        }

        val list = compose.onNodeWithTag("activity-detail-list")
        list.performScrollToNode(hasText("Onde foi esta corrida?"))
        compose.onNodeWithText("Onde foi esta corrida?").assertIsDisplayed()
        compose.onNodeWithTag("modality-outdoor").assertIsDisplayed()
        list.performScrollToNode(hasTestTag("activity-modality-save"))
        compose.onNodeWithTag("activity-modality-save").assertIsDisplayed()
        compose.onNodeWithTag("activity-modality-edit").assertDoesNotExist()
    }

    @Test
    fun `offers calibration for zones when a GPX run has no heart rate and LTHR is missing`() {
        val base = ActivityDetailTestData.activity(
            source = ActivitySource.GPX,
            laps = emptyList(),
            averageHeartRate = null,
            maxHeartRate = null,
            samples = listOf(
                ActivitySample(offsetSec = 0, latitude = -5.79, longitude = -35.21),
                ActivitySample(offsetSec = 600, latitude = -5.78, longitude = -35.20),
            ),
        )
        val state = ActivityDetailTestData.state(storedActivity = base, lthr = null)
        var calibratedId: String? = null
        setContent {
            ActivityDetailContent(
                state = state,
                onBack = {},
                onCalibrate = { calibratedId = it },
            )
        }

        val list = compose.onNodeWithTag("activity-detail-list")
        list.performScrollToNode(hasTestTag("activity-zones-missing"))
        compose.onNodeWithTag("activity-zones-missing").assertIsDisplayed()
        compose.onNodeWithText("Zonas de FC").assertIsDisplayed()
        compose.onNodeWithText(
            "Este arquivo não trouxe amostras de FC e ainda falta seu limite de FC para calcular zonas.",
        ).assertIsDisplayed()
        compose.onNodeWithTag("activity-zones-card").assertDoesNotExist()
        list.performScrollToNode(hasTestTag("activity-zones-calibrate"))
        compose.onNodeWithTag("activity-zones-calibrate").performClick()

        assertThat(calibratedId).isEqualTo("activity-1")
    }

    @Test
    fun `offers calibration for zones when the run has heart rate but LTHR is missing`() {
        val state = ActivityDetailTestData.state(lthr = null)
        var calibratedId: String? = null
        setContent {
            ActivityDetailContent(
                state = state,
                onBack = {},
                onCalibrate = { calibratedId = it },
            )
        }

        val list = compose.onNodeWithTag("activity-detail-list")
        list.performScrollToNode(hasTestTag("activity-zones-missing"))
        compose.onNodeWithText("Falta seu limite de FC para calcular as zonas desta corrida.").assertIsDisplayed()
        list.performScrollToNode(hasTestTag("activity-zones-calibrate"))
        compose.onNodeWithTag("activity-zones-calibrate").performClick()

        assertThat(calibratedId).isEqualTo("activity-1")
    }

    @Test
    fun `explains missing heart-rate series without calibration when LTHR exists`() {
        val base = ActivityDetailTestData.activity(
            averageHeartRate = null,
            maxHeartRate = null,
            samples = ActivityDetailTestData.defaultSamples().map { it.copy(heartRate = null) },
        )
        val state = ActivityDetailTestData.state(storedActivity = base, lthr = 180)
        assertThat(state.hrZones).isNull()
        setContent {
            ActivityDetailContent(state = state, onBack = {})
        }

        val list = compose.onNodeWithTag("activity-detail-list")
        list.performScrollToNode(hasTestTag("activity-zones-missing"))
        compose.onNodeWithTag("activity-zones-missing").assertIsDisplayed()
        compose.onNodeWithText("Este arquivo não trouxe FC suficiente para calcular as zonas.").assertIsDisplayed()
        compose.onNodeWithTag("activity-zones-calibrate").assertDoesNotExist()
    }

    @Test
    fun `shows missing chart card when the file has no samples`() {
        val base = ActivityDetailTestData.activity(samples = emptyList())
        setContent {
            ActivityDetailContent(state = ActivityDetailTestData.state(storedActivity = base), onBack = {})
        }

        val list = compose.onNodeWithTag("activity-detail-list")
        list.performScrollToNode(hasTestTag("activity-chart-missing"))
        compose.onNodeWithTag("activity-chart-missing").assertIsDisplayed()
        compose.onNodeWithText("Gráfico indisponível").assertIsDisplayed()
        compose.onNodeWithTag("activity-sample-warning").assertDoesNotExist()
    }

    @Test
    fun `shows missing chart card when the file has fewer than two samples`() {
        val base = ActivityDetailTestData.activity(
            samples = listOf(ActivitySample(offsetSec = 0, heartRate = 140)),
        )
        setContent {
            ActivityDetailContent(state = ActivityDetailTestData.state(storedActivity = base), onBack = {})
        }

        val list = compose.onNodeWithTag("activity-detail-list")
        list.performScrollToNode(hasTestTag("activity-chart-missing"))
        compose.onNodeWithTag("activity-chart-missing").assertIsDisplayed()
        compose.onNodeWithText("Gráfico indisponível").assertIsDisplayed()
        compose.onNodeWithText(
            "Este arquivo não trouxe amostras suficientes para o gráfico.",
        ).assertIsDisplayed()
        compose.onNodeWithTag("activity-sample-warning").assertDoesNotExist()
        compose.onNodeWithText("Ritmo × FC × tempo").assertDoesNotExist()
    }

    @Test
    fun `shows missing chart card when two or more samples have no pace or heart rate`() {
        val samples = ActivityDetailTestData.defaultSamples().map { sample ->
            sample.copy(speedMps = null, heartRate = null)
        }
        val state = ActivityDetailTestData.state(
            storedActivity = ActivityDetailTestData.activity(samples = samples),
        )
        assertThat(state.chartData).isNull()
        setContent {
            ActivityDetailContent(state = state, onBack = {})
        }

        val list = compose.onNodeWithTag("activity-detail-list")
        list.performScrollToNode(hasTestTag("activity-chart-missing"))
        compose.onNodeWithTag("activity-chart-missing").assertIsDisplayed()
        compose.onNodeWithText("Gráfico indisponível").assertIsDisplayed()
        compose.onNodeWithText(
            "Este arquivo não trouxe ritmo ou FC suficientes para o gráfico.",
        ).assertIsDisplayed()
        compose.onNodeWithTag("activity-sample-warning").assertDoesNotExist()
        compose.onNodeWithText("Ritmo × FC × tempo").assertDoesNotExist()
    }

    @Test
    fun `renders chart and route from precomputed state instead of rescanning samples`() {
        val state = ActivityDetailTestData.state().copy(chartData = null, routeData = null)
        setContent {
            ActivityDetailContent(state = state, onBack = {})
        }

        val list = compose.onNodeWithTag("activity-detail-list")
        list.performScrollToNode(hasTestTag("activity-chart-missing"))
        compose.onNodeWithText(
            "Este arquivo não trouxe ritmo ou FC suficientes para o gráfico.",
        ).assertIsDisplayed()
        compose.onNodeWithText("Ritmo × FC × tempo").assertDoesNotExist()

        list.performScrollToNode(hasTestTag("story-studio-open"))
        compose.onNodeWithText("Traçado a partir do GPS; este desenho fica no aparelho.")
            .assertDoesNotExist()
    }

    @Test
    @Config(sdk = [35], qualifiers = "w393dp-h3000dp-xxhdpi")
    fun `shows sample warning before the chart and only once`() {
        val warning = "As séries temporais desta atividade estão incompletas."
        val base = ActivityDetailTestData.activity().copy(sampleWarning = warning)
        setContent {
            ActivityDetailContent(state = ActivityDetailTestData.state(storedActivity = base), onBack = {})
        }

        compose.onAllNodesWithTag("activity-sample-warning").assertCountEquals(1)
        compose.onAllNodesWithText(warning).assertCountEquals(1)
        val warningTop = compose.onNodeWithTag("activity-sample-warning").fetchSemanticsNode().boundsInRoot.top
        val chartTop = compose.onNodeWithText("Ritmo × FC × tempo").fetchSemanticsNode().boundsInRoot.top
        assertThat(warningTop).isLessThan(chartTop)
    }

    @Test
    fun `shows only the sample warning when unreadable samples leave no chart`() {
        val warning = "Não foi possível ler as séries temporais desta atividade."
        val base = ActivityDetailTestData.activity(samples = emptyList()).copy(sampleWarning = warning)
        setContent {
            ActivityDetailContent(state = ActivityDetailTestData.state(storedActivity = base), onBack = {})
        }

        val list = compose.onNodeWithTag("activity-detail-list")
        list.performScrollToNode(hasTestTag("activity-sample-warning"))
        compose.onNodeWithTag("activity-sample-warning").assertIsDisplayed()
        compose.onNodeWithText(warning).assertIsDisplayed()
        compose.onNodeWithTag("activity-chart-missing").assertDoesNotExist()
    }

    @Test
    fun `shows missing splits card when the file has no laps`() {
        val base = ActivityDetailTestData.activity(laps = emptyList())
        setContent {
            ActivityDetailContent(state = ActivityDetailTestData.state(storedActivity = base), onBack = {})
        }

        val list = compose.onNodeWithTag("activity-detail-list")
        list.performScrollToNode(hasText("Trechos"))
        compose.onNodeWithText("Trechos").assertIsDisplayed()
        list.performScrollToNode(hasTestTag("activity-splits-missing"))
        compose.onNodeWithTag("activity-splits-missing").assertIsDisplayed()
        compose.onNodeWithText("Sem trechos").assertIsDisplayed()
        compose.onNodeWithText("Este arquivo não trouxe voltas/trechos.").assertIsDisplayed()
    }

    @Test
    fun `shows unified reading after metrics with linked summary and insights`() {
        val state = ActivityDetailTestData.state(comparison = ActivityDetailTestData.linkedComparison())
        val insight = state.insights.single().message
        setContent {
            ActivityDetailContent(state = state, onBack = {})
        }

        val list = compose.onNodeWithTag("activity-detail-list")
        list.performScrollToNode(hasTestTag("activity-reading"))
        compose.onNodeWithText("LEITURA DA CORRIDA").assertIsDisplayed()
        compose.onNode(
            hasText("Tudo dentro do planejado.") and hasAnyAncestor(hasTestTag("activity-reading")),
        ).assertIsDisplayed()
        compose.onNodeWithText(insight).assertIsDisplayed()
        compose.onNodeWithText("O que aprendemos").assertDoesNotExist()
    }

    @Test
    fun `shows factual comparison notes in the reading when there are differences`() {
        setContent {
            ActivityDetailContent(
                state = ActivityDetailTestData.state(
                    comparison = ActivityDetailTestData.linkedComparisonWithNotes(),
                ),
                onBack = {},
            )
        }

        val list = compose.onNodeWithTag("activity-detail-list")
        list.performScrollToNode(hasTestTag("activity-reading"))
        compose.onNode(
            hasText("Duração acima do planejado (133%) · Distância acima do planejado (124%) · …") and
                hasAnyAncestor(hasTestTag("activity-reading")),
        ).assertIsDisplayed()
    }

    @Test
    @Config(sdk = [35], qualifiers = "w393dp-h3000dp-xxhdpi")
    fun `places the reading card right after metrics and before comparison`() {
        setContent {
            ActivityDetailContent(
                state = ActivityDetailTestData.state(comparison = ActivityDetailTestData.linkedComparison()),
                onBack = {},
            )
        }

        val readingTop = compose.onNodeWithTag("activity-reading").fetchSemanticsNode().boundsInRoot.top
        val heroTop = compose.onNodeWithText("5,00").fetchSemanticsNode().boundsInRoot.top
        val modalityTop = compose.onNodeWithTag("activity-modality-card").fetchSemanticsNode().boundsInRoot.top
        val comparisonTop = compose.onNodeWithTag("activity-comparison").fetchSemanticsNode().boundsInRoot.top
        assertThat(readingTop).isGreaterThan(heroTop)
        assertThat(readingTop).isLessThan(modalityTop)
        assertThat(readingTop).isLessThan(comparisonTop)
    }

    @Test
    fun `free run reading has no generic praise`() {
        val state = ActivityDetailTestData.state(comparison = ActivityDetailTestData.freeRunComparison())
        val insight = state.insights.single().message
        setContent {
            ActivityDetailContent(state = state, onBack = {})
        }

        val list = compose.onNodeWithTag("activity-detail-list")
        list.performScrollToNode(hasTestTag("activity-reading"))
        compose.onNodeWithText("LEITURA DA CORRIDA").assertIsDisplayed()
        compose.onNodeWithText(insight).assertIsDisplayed()
        compose.onNodeWithText("Tudo dentro do planejado.").assertDoesNotExist()
        compose.onNodeWithText("Corrida feita", substring = true).assertDoesNotExist()
        compose.onNodeWithText("Cada corrida conta.", substring = true).assertDoesNotExist()
    }

    @Test
    fun `free run without insights hides the reading card`() {
        val base = ActivityDetailTestData.activity(
            laps = emptyList(),
            samples = listOf(ActivitySample(offsetSec = 0, latitude = -5.79, longitude = -35.21)),
        )
        val state = ActivityDetailTestData.state(
            comparison = ActivityDetailTestData.freeRunComparison(),
            storedActivity = base,
        )
        assertThat(state.insights).isEmpty()
        setContent {
            ActivityDetailContent(state = state, onBack = {})
        }

        compose.onNodeWithTag("activity-reading").assertDoesNotExist()
        compose.onNodeWithText("LEITURA DA CORRIDA").assertDoesNotExist()
    }

    @Test
    fun `shows sample insights for a GPX run in the reading`() {
        val samples = (0..30).map { index ->
            ActivitySample(
                offsetSec = index * 60,
                speedMps = 3.0,
                heartRate = if (index <= 15) 140 else 160,
            )
        }
        val base = ActivityDetailTestData.activity(
            source = ActivitySource.GPX,
            laps = emptyList(),
            samples = samples,
        )
        val state = ActivityDetailTestData.state(storedActivity = base)
        assertThat(state.insights).hasSize(2)
        setContent {
            ActivityDetailContent(state = state, onBack = {})
        }

        val list = compose.onNodeWithTag("activity-detail-list")
        list.performScrollToNode(hasTestTag("activity-reading"))
        compose.onNodeWithText("LEITURA DA CORRIDA").assertIsDisplayed()
        state.insights.forEach { insight ->
            compose.onNodeWithText(insight.message).assertIsDisplayed()
        }
    }

    @Test
    fun `marks key detail sections as headings for TalkBack`() {
        setContent {
            ActivityDetailContent(
                state = ActivityDetailTestData.state(comparison = ActivityDetailTestData.linkedComparison()),
                onBack = {},
            )
        }

        compose.onNode(headingText("Corrida")).assertExists()
        val list = compose.onNodeWithTag("activity-detail-list")
        list.performScrollToNode(hasText("LEITURA DA CORRIDA"))
        compose.onNode(headingText("LEITURA DA CORRIDA")).assertExists()
        list.performScrollToNode(hasText("Onde foi esta corrida?"))
        compose.onNode(headingText("Onde foi esta corrida?")).assertExists()
        list.performScrollToNode(hasText("PLANEJADO × EXECUTADO"))
        compose.onNode(headingText("PLANEJADO × EXECUTADO")).assertExists()
        list.performScrollToNode(hasText("Ritmo × FC × tempo"))
        compose.onNode(headingText("Ritmo × FC × tempo")).assertExists()
        list.performScrollToNode(hasText("Zonas de FC"))
        compose.onNode(headingText("Zonas de FC")).assertExists()
        list.performScrollToNode(hasText("Trechos"))
        compose.onNode(headingText("Trechos")).assertExists()
        list.performScrollToNode(hasText("Story da corrida"))
        compose.onNode(headingText("Story da corrida")).assertExists()
        list.performScrollToNode(hasText("Como foi?"))
        compose.onNode(headingText("Como foi?")).assertExists()
        list.performScrollToNode(hasText("Rota"))
        compose.onNode(headingText("Rota")).assertExists()
    }

    @Test
    fun `large font shows missing section cards without clipping`() {
        val base = ActivityDetailTestData.activity(
            source = ActivitySource.GPX,
            laps = emptyList(),
            averageHeartRate = null,
            maxHeartRate = null,
            samples = listOf(ActivitySample(offsetSec = 0, latitude = -5.79, longitude = -35.21)),
        )
        val state = ActivityDetailTestData.state(storedActivity = base, lthr = null)
        setContent(fontScale = 2f) {
            ActivityDetailContent(state = state, onBack = {})
        }

        val list = compose.onNodeWithTag("activity-detail-list")
        val listBounds = list.fetchSemanticsNode().boundsInRoot
        list.performScrollToNode(hasTestTag("activity-chart-missing"))
        compose.onNodeWithTag("activity-chart-missing").assertIsDisplayed()
        val chartBounds = compose.onNodeWithTag("activity-chart-missing").fetchSemanticsNode().boundsInRoot
        assertThat(chartBounds.left).isGreaterThanOrEqualTo(listBounds.left - 0.5f)
        assertThat(chartBounds.right).isLessThanOrEqualTo(listBounds.right + 0.5f)

        list.performScrollToNode(hasTestTag("activity-zones-calibrate"))
        compose.onNodeWithTag("activity-zones-calibrate").assertIsDisplayed()
        val calibrateBounds = compose.onNodeWithTag("activity-zones-calibrate").fetchSemanticsNode().boundsInRoot
        assertThat(calibrateBounds.left).isGreaterThanOrEqualTo(listBounds.left - 0.5f)
        assertThat(calibrateBounds.right).isLessThanOrEqualTo(listBounds.right + 0.5f)

        list.performScrollToNode(hasTestTag("activity-splits-missing"))
        compose.onNodeWithTag("activity-splits-missing").assertIsDisplayed()
        compose.onNodeWithText("Sem trechos").assertIsDisplayed()
        val splitsBounds = compose.onNodeWithTag("activity-splits-missing").fetchSemanticsNode().boundsInRoot
        assertThat(splitsBounds.left).isGreaterThanOrEqualTo(listBounds.left - 0.5f)
        assertThat(splitsBounds.right).isLessThanOrEqualTo(listBounds.right + 0.5f)
    }

    @Test
    fun `large font shows modality summary and expanded form without clipping`() {
        val known = ActivityDetailTestData.activity(
            modality = ActivityModality.OUTDOOR,
            modalitySource = ModalitySource.PARSER,
        )
        setContent(fontScale = 2f) {
            ActivityDetailContent(
                state = ActivityDetailTestData.state(storedActivity = known),
                onBack = {},
                onModalityChange = { _, _ -> },
            )
        }

        val list = compose.onNodeWithTag("activity-detail-list")
        val listBounds = list.fetchSemanticsNode().boundsInRoot
        list.performScrollToNode(hasTestTag("activity-modality-card"))
        compose.onNodeWithTag("activity-modality-card").assertIsDisplayed()
        compose.onNodeWithTag("activity-modality-edit").assertIsDisplayed()
        val cardBounds = compose.onNodeWithTag("activity-modality-card").fetchSemanticsNode().boundsInRoot
        assertThat(cardBounds.left).isGreaterThanOrEqualTo(listBounds.left - 0.5f)
        assertThat(cardBounds.right).isLessThanOrEqualTo(listBounds.right + 0.5f)

        compose.onNodeWithTag("activity-modality-edit").performClick()
        list.performScrollToNode(hasTestTag("activity-modality-save"))
        compose.onNodeWithTag("activity-modality-save").assertIsDisplayed()
        list.performScrollToNode(hasTestTag("activity-modality-close"))
        compose.onNodeWithTag("activity-modality-close").assertIsDisplayed()
        val closeBounds = compose.onNodeWithTag("activity-modality-close").fetchSemanticsNode().boundsInRoot
        assertThat(closeBounds.left).isGreaterThanOrEqualTo(listBounds.left - 0.5f)
        assertThat(closeBounds.right).isLessThanOrEqualTo(listBounds.right + 0.5f)
    }

    @Test
    @Config(sdk = [35], qualifiers = "w360dp-h800dp-xxhdpi")
    fun `narrow large font hero fits long distance and multiple sources`() {
        val base = ActivityDetailTestData.activity(
            distanceM = 42_200.0,
            alternates = listOf(
                ActivityDetailTestData.alternate(ActivitySource.TCX),
                ActivityDetailTestData.alternate(ActivitySource.GPX),
            ),
        )
        setContent(fontScale = 2f) {
            ActivityDetailContent(
                state = ActivityDetailTestData.state(storedActivity = base),
                onBack = {},
            )
        }

        compose.onNodeWithText("42,20").assertIsDisplayed()
        compose.onNodeWithText("FIT · TCX · GPX").assertExists()
        val listBounds = compose.onNodeWithTag("activity-detail-list").fetchSemanticsNode().boundsInRoot
        val distanceBounds = compose.onNodeWithText("42,20").fetchSemanticsNode().boundsInRoot
        val pillBounds = compose.onNodeWithText("FIT · TCX · GPX").fetchSemanticsNode().boundsInRoot
        assertThat(distanceBounds.left).isGreaterThanOrEqualTo(listBounds.left - 0.5f)
        assertThat(distanceBounds.right).isLessThanOrEqualTo(listBounds.right + 0.5f)
        assertThat(pillBounds.left).isGreaterThanOrEqualTo(listBounds.left - 0.5f)
        assertThat(pillBounds.right).isLessThanOrEqualTo(listBounds.right + 0.5f)
    }

    @Test
    fun `feedback card shows provenance and accessible rpe selection`() {
        val base = ActivityDetailTestData.activity(
            userRpe = 5,
            userNote = "confortável",
            userFeedbackAt = Instant.parse("2026-10-30T02:30:00Z"),
        )
        setContent {
            ActivityDetailContent(
                state = ActivityDetailTestData.state(storedActivity = base),
                onBack = {},
            )
        }

        val list = compose.onNodeWithTag("activity-detail-list")
        list.performScrollToNode(hasTestTag("activity-feedback-card"))
        compose.onNodeWithText("Como foi?").assertIsDisplayed()
        compose.onNodeWithText(
            "Seu registro nesta corrida: esforço de 1 a 10 e uma nota de uma linha.",
            substring = true,
        ).assertIsDisplayed()
        compose.onNodeWithTag("activity-feedback-provenance")
            .assertTextContains("Registrado por você em 29/10/2026")
        compose.onNodeWithTag("activity-feedback-rpe-5").assertIsSelected()
        compose.onNodeWithTag("activity-feedback-rpe-5")
            .assertContentDescriptionEquals("Esforço 5 de 10")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton))
        compose.onNodeWithTag("activity-feedback-rpe-1")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Selected, false))
        compose.onNodeWithTag("activity-feedback-note").assert(
            SemanticsMatcher.expectValue(
                SemanticsProperties.EditableText,
                AnnotatedString("confortável"),
            ),
        )
    }

    @Test
    fun `feedback selection is optional and saving sends normalized rpe and note`() {
        var savedRpe: Int? = null
        var savedNote: String? = null
        var resets = 0
        setContent {
            ActivityDetailContent(
                state = ActivityDetailTestData.state(),
                onBack = {},
                onSaveFeedback = { rpe, note ->
                    savedRpe = rpe
                    savedNote = note
                },
                onResetFeedbackSave = { resets++ },
            )
        }

        val list = compose.onNodeWithTag("activity-detail-list")
        list.performScrollToNode(hasTestTag("activity-feedback-card"))
        compose.onNodeWithTag("activity-feedback-title")
            .assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading))
        compose.onNodeWithTag("activity-feedback-save").assertIsNotEnabled()
        compose.onNodeWithTag("activity-feedback-rpe-7").performClick()
        compose.onNodeWithTag("activity-feedback-rpe-7").assertIsSelected()
        compose.onNodeWithTag("activity-feedback-note").performTextInput("  forte  ")
        list.performScrollToNode(hasTestTag("activity-feedback-save"))
        compose.onNodeWithTag("activity-feedback-save").assertIsEnabled().performClick()

        assertThat(savedRpe).isEqualTo(7)
        assertThat(savedNote).isEqualTo("forte")
        assertThat(resets).isGreaterThanOrEqualTo(2)
    }

    @Test
    fun `feedback save shows saving confirmation and error with live regions`() {
        var uiState by mutableStateOf(
            ActivityDetailTestData.state(
                storedActivity = ActivityDetailTestData.activity(
                    userRpe = 5,
                    userNote = "ok",
                    userFeedbackAt = Instant.parse("2026-10-30T02:30:00Z"),
                ),
            ).copy(feedbackSave = FeedbackSaveUiState.Saving),
        )
        setContent {
            ActivityDetailContent(state = uiState, onBack = {})
        }

        val list = compose.onNodeWithTag("activity-detail-list")
        list.performScrollToNode(hasTestTag("activity-feedback-card"))
        compose.onNodeWithText("Salvando...").assertIsDisplayed()
        compose.onNodeWithTag("activity-feedback-save").assertIsNotEnabled()
        compose.onNodeWithText("Salvo.").assertDoesNotExist()

        uiState = uiState.copy(feedbackSave = FeedbackSaveUiState.Saved)
        compose.waitForIdle()
        list.performScrollToNode(hasTestTag("activity-feedback-saved"))
        compose.onNodeWithTag("activity-feedback-saved").assertTextContains("Salvo.")
        assertThat(
            compose.onNodeWithTag("activity-feedback-saved").fetchSemanticsNode()
                .config[SemanticsProperties.LiveRegion],
        ).isEqualTo(LiveRegionMode.Polite)

        uiState = uiState.copy(
            feedbackSave = FeedbackSaveUiState.Error("Não foi possível salvar. Tente de novo."),
        )
        compose.waitForIdle()
        list.performScrollToNode(hasTestTag("activity-feedback-error"))
        compose.onNodeWithTag("activity-feedback-error")
            .assertTextContains("Não foi possível salvar. Tente de novo.")
        assertThat(
            compose.onNodeWithTag("activity-feedback-error").fetchSemanticsNode()
                .config[SemanticsProperties.LiveRegion],
        ).isEqualTo(LiveRegionMode.Polite)
        compose.onNodeWithTag("activity-feedback-saved").assertDoesNotExist()
    }

    @Test
    fun `feedback clear button saves null rpe and note`() {
        var savedRpe: Int? = 0
        var savedNote: String? = "initial"
        var cleared = false
        setContent {
            ActivityDetailContent(
                state = ActivityDetailTestData.state(
                    storedActivity = ActivityDetailTestData.activity(
                        userRpe = 6,
                        userNote = "ok",
                        userFeedbackAt = Instant.parse("2026-10-30T02:30:00Z"),
                    ),
                ),
                onBack = {},
                onSaveFeedback = { rpe, note ->
                    cleared = true
                    savedRpe = rpe
                    savedNote = note
                },
            )
        }

        val list = compose.onNodeWithTag("activity-detail-list")
        list.performScrollToNode(hasTestTag("activity-feedback-clear"))
        compose.onNodeWithTag("activity-feedback-clear").performClick()

        assertThat(cleared).isTrue()
        assertThat(savedRpe).isNull()
        assertThat(savedNote).isNull()
    }

    @Test
    @Config(sdk = [35], qualifiers = "w360dp-h800dp-xxhdpi")
    fun `large font feedback card fits without clipping`() {
        setContent(fontScale = 2f) {
            ActivityDetailContent(
                state = ActivityDetailTestData.state(
                    storedActivity = ActivityDetailTestData.activity(
                        userRpe = 4,
                        userNote = "bom ritmo",
                        userFeedbackAt = Instant.parse("2026-10-30T02:30:00Z"),
                    ),
                ),
                onBack = {},
                onSaveFeedback = { _, _ -> },
            )
        }

        val list = compose.onNodeWithTag("activity-detail-list")
        list.performScrollToNode(hasTestTag("activity-feedback-card"))
        compose.onNodeWithTag("activity-feedback-card").assertIsDisplayed()
        list.performScrollToNode(hasTestTag("activity-feedback-clear"))
        compose.onNodeWithTag("activity-feedback-save").assertIsDisplayed()
        compose.onNodeWithTag("activity-feedback-clear").assertIsDisplayed()
        val listBounds = list.fetchSemanticsNode().boundsInRoot
        val cardBounds = compose.onNodeWithTag("activity-feedback-card").fetchSemanticsNode().boundsInRoot
        val saveBounds = compose.onNodeWithTag("activity-feedback-save").fetchSemanticsNode().boundsInRoot
        assertThat(cardBounds.left).isGreaterThanOrEqualTo(listBounds.left - 0.5f)
        assertThat(cardBounds.right).isLessThanOrEqualTo(listBounds.right + 0.5f)
        assertThat(saveBounds.left).isGreaterThanOrEqualTo(listBounds.left - 0.5f)
        assertThat(saveBounds.right).isLessThanOrEqualTo(listBounds.right + 0.5f)
    }

    @Test
    fun `free run with a candidate offers linking and opens the confirmation diff`() {
        val state = ActivityDetailTestData.state(
            comparison = ActivityDetailTestData.freeRunComparison(),
        ).copy(sessionLinkCandidate = ActivityDetailTestData.linkPreview(otherSameDayRuns = 2))
        var confirmed = 0
        setContent {
            ActivityDetailContent(
                state = state,
                onBack = {},
                onConfirmLink = { confirmed++ },
            )
        }

        val list = compose.onNodeWithTag("activity-detail-list")
        list.performScrollToNode(hasTestTag("activity-comparison"))
        compose.onNodeWithText("Este dia tem um treino planejado sem corrida vinculada.").assertIsDisplayed()
        list.performScrollToNode(hasTestTag("activity-link-session"))
        compose.onNodeWithTag("activity-link-session").performClick()

        compose.onNodeWithText("Vincular a um treino do plano?").assertIsDisplayed()
        compose.onNodeWithTag("activity-link-target").assertTextContains("Fácil 40 min")
        compose.onNodeWithText("24/10/2026 · 40 min").assertIsDisplayed()
        val expectedTime = formatDateTime(
            Instant.parse("2026-10-24T08:17:10Z"),
            ZoneId.of("America/Sao_Paulo"),
        )
        compose.onNodeWithTag("activity-link-evidence").assertTextContains(expectedTime)
        compose.onNodeWithText(
            "Duração 30:00 · Distância 5,00 km · Ritmo 6:00/km",
        ).assertIsDisplayed()
        compose.onNodeWithTag("activity-link-other-runs").assertTextContains(
            "Há mais 2 corridas neste dia: só esta será vinculada; as outras continuam como treino livre.",
        )
        compose.onNodeWithTag("activity-link-confirm").performClick()
        assertThat(confirmed).isEqualTo(1)
        compose.onNodeWithTag("activity-link-cancel").performClick()
        compose.onNodeWithText("Vincular a um treino do plano?").assertDoesNotExist()
    }

    @Test
    fun `link dialog shows busy state and keeps open with error until cancel`() {
        val base = ActivityDetailTestData.state(
            comparison = ActivityDetailTestData.freeRunComparison(),
        ).copy(sessionLinkCandidate = ActivityDetailTestData.linkPreview())
        var uiState by mutableStateOf(base)
        var clears = 0
        setContent {
            ActivityDetailContent(
                state = uiState,
                onBack = {},
                onConfirmLink = { uiState = uiState.copy(sessionLinkBusy = true) },
                onClearLinkError = {
                    clears++
                    uiState = uiState.copy(sessionLinkError = null)
                },
            )
        }

        val list = compose.onNodeWithTag("activity-detail-list")
        list.performScrollToNode(hasTestTag("activity-link-session"))
        compose.onNodeWithTag("activity-link-session").performClick()
        compose.onNodeWithTag("activity-link-confirm").performClick()
        compose.waitForIdle()

        compose.onNodeWithText("Vinculando...").assertIsDisplayed()
        compose.onNodeWithTag("activity-link-confirm").assertIsNotEnabled()
        compose.onNodeWithTag("activity-link-cancel").assertIsNotEnabled()
        compose.onNodeWithTag("activity-link-error").assertDoesNotExist()

        uiState = uiState.copy(
            sessionLinkBusy = false,
            sessionLinkError = "Este treino já foi concluído.",
        )
        compose.waitForIdle()
        compose.onNodeWithText("Vincular a um treino do plano?").assertIsDisplayed()
        compose.onNodeWithTag("activity-link-error")
            .assertTextContains("Este treino já foi concluído.")
        assertThat(
            compose.onNodeWithTag("activity-link-error").fetchSemanticsNode()
                .config[SemanticsProperties.LiveRegion],
        ).isEqualTo(LiveRegionMode.Polite)

        compose.onNodeWithTag("activity-link-cancel").performClick()
        compose.onNodeWithText("Vincular a um treino do plano?").assertDoesNotExist()
        compose.onNodeWithText("Este treino já foi concluído.").assertDoesNotExist()
        assertThat(clears).isGreaterThanOrEqualTo(1)
    }

    @Test
    fun `link success shows inline notice with undo and undo feedback stays readable`() {
        var undos = 0
        var uiState by mutableStateOf(
            ActivityDetailTestData.state(
                comparison = ActivityDetailTestData.linkedComparison(),
            ).copy(
                sessionLinkReceipt = ActivityDetailTestData.linkReceipt(),
                sessionLinkFeedback = "Corrida vinculada ao treino “Fácil 40 min”.",
            ),
        )
        setContent {
            ActivityDetailContent(
                state = uiState,
                onBack = {},
                onUndoLink = { undos++ },
            )
        }

        val list = compose.onNodeWithTag("activity-detail-list")
        list.performScrollToNode(hasTestTag("activity-link-notice"))
        compose.onNodeWithTag("activity-link-feedback")
            .assertTextContains("Corrida vinculada ao treino “Fácil 40 min”.")
        assertThat(
            compose.onNodeWithTag("activity-link-feedback").fetchSemanticsNode()
                .config[SemanticsProperties.LiveRegion],
        ).isEqualTo(LiveRegionMode.Polite)
        compose.onNodeWithTag("activity-link-undo").performClick()
        assertThat(undos).isEqualTo(1)

        uiState = uiState.copy(sessionLinkBusy = true)
        compose.waitForIdle()
        compose.onNodeWithTag("activity-link-undo").assertIsNotEnabled()
        assertThat(undos).isEqualTo(1)

        uiState = uiState.copy(
            sessionLinkBusy = false,
            sessionLinkReceipt = null,
            sessionLinkFeedback = "Vínculo desfeito. A corrida voltou a ser treino livre.",
        )
        compose.waitForIdle()
        compose.onNodeWithText(
            "Vínculo desfeito. A corrida voltou a ser treino livre.",
        ).assertIsDisplayed()
        compose.onNodeWithTag("activity-link-undo").assertDoesNotExist()
    }

    @Test
    fun `undo error appears in a dismissible card outside the dialog`() {
        val message = "Não foi possível desfazer: o vínculo mudou depois."
        var uiState by mutableStateOf(
            ActivityDetailTestData.state(
                comparison = ActivityDetailTestData.freeRunComparison(),
            ).copy(sessionLinkError = message),
        )
        setContent {
            ActivityDetailContent(
                state = uiState,
                onBack = {},
                onClearLinkError = { uiState = uiState.copy(sessionLinkError = null) },
            )
        }

        val list = compose.onNodeWithTag("activity-detail-list")
        list.performScrollToNode(hasTestTag("activity-link-error-card"))
        compose.onNodeWithTag("activity-link-error").assertTextContains(message)
        assertThat(
            compose.onNodeWithTag("activity-link-error").fetchSemanticsNode()
                .config[SemanticsProperties.LiveRegion],
        ).isEqualTo(LiveRegionMode.Polite)
        compose.onNodeWithTag("activity-link-error-dismiss").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("activity-link-error-card").assertDoesNotExist()
    }

    @Test
    fun `route card shows kilometer marks, direction and elevation profile with gain`() {
        val route = RouteData(
            points = listOf(RoutePoint(0f, 1f), RoutePoint(0.5f, 0.5f), RoutePoint(1f, 0f)),
            kmMarks = listOf(
                RouteKmMark(1, 0.25f, 0.75f),
                RouteKmMark(2, 0.5f, 0.5f),
                RouteKmMark(3, 0.75f, 0.25f),
            ),
            elevationProfile = listOf(0f, 0.5f, 1f),
        )
        setContent {
            ActivityDetailContent(
                state = ActivityDetailTestData.state().copy(routeData = route),
                onBack = {},
            )
        }

        val list = compose.onNodeWithTag("activity-detail-list")
        list.performScrollToNode(hasTestTag("activity-route-card"))
        compose.onNodeWithTag("activity-route-card").assertIsDisplayed()
        compose.onNodeWithText("Rota").assertIsDisplayed()
        compose.onNodeWithText("Sentido").assertIsDisplayed()
        compose.onNodeWithTag("activity-route-km-marks").assertIsDisplayed()
        compose.onNodeWithTag("activity-route-elevation").assertIsDisplayed()
        compose.onNodeWithText("Perfil de elevação").assertIsDisplayed()
        compose.onNodeWithText("Subida 40 m").assertIsDisplayed()
        compose.onNodeWithTag("activity-route-canvas").assertContentDescriptionEquals(
            routeAccessibleDescription(route, 40.0),
        )
        assertThat(routeAccessibleDescription(route, 40.0))
            .contains("3 marcas de km", "perfil de elevação com subida de 40 m")
        compose.onNodeWithTag("activity-route-elevation-canvas")
            .assertContentDescriptionEquals("Perfil de elevação da rota com subida de 40 m.")
    }

    @Test
    fun `route card hides elevation without positive gain and omits marks on short routes`() {
        val route = RouteData(
            points = listOf(RoutePoint(0f, 1f), RoutePoint(1f, 0f)),
            kmMarks = emptyList(),
            elevationProfile = listOf(0f, 1f),
        )
        setContent {
            ActivityDetailContent(
                state = ActivityDetailTestData.state(
                    storedActivity = ActivityDetailTestData.activity(elevationGainM = 0.0),
                ).copy(routeData = route),
                onBack = {},
            )
        }

        val list = compose.onNodeWithTag("activity-detail-list")
        list.performScrollToNode(hasTestTag("activity-route-card"))
        compose.onNodeWithTag("activity-route-card").assertIsDisplayed()
        compose.onNodeWithTag("activity-route-km-marks").assertDoesNotExist()
        compose.onNodeWithTag("activity-route-elevation").assertDoesNotExist()
        val description = routeAccessibleDescription(route, 0.0)
        assertThat(description).contains("sem marcas de km")
        assertThat(description).doesNotContain("perfil de elevação")
        compose.onNodeWithTag("activity-route-canvas").assertContentDescriptionEquals(description)
    }

    @Test
    fun `story card offers direct generation with mini preview and customization link`() {
        var generated = 0
        var opened = 0
        setContent {
            ActivityDetailContent(
                state = ActivityDetailTestData.state(),
                onBack = {},
                storyActions = StoryStudioActions(
                    onOpen = { opened++ },
                    onGenerate = { generated++ },
                ),
            )
        }

        val list = compose.onNodeWithTag("activity-detail-list")
        list.performScrollToNode(hasTestTag("story-generate-share"))
        compose.onNodeWithTag("story-generate-share").assertIsDisplayed()
        compose.onNodeWithText("Gerar e compartilhar").assertIsDisplayed()
        compose.onNodeWithTag("story-generate-share").performClick()
        assertThat(generated).isEqualTo(1)
        assertThat(opened).isZero()

        list.performScrollToNode(hasTestTag("story-card-preview"))
        compose.onNodeWithTag("story-card-preview").assertIsDisplayed()
        compose.onNodeWithTag("story-card-preview")
            .assertContentDescriptionEquals("Prévia do story da corrida")
        list.performScrollToNode(hasTestTag("story-studio-open"))
        compose.onNodeWithText("Personalizar").assertIsDisplayed()
        compose.onNodeWithTag("story-studio-open").performClick()
        assertThat(opened).isEqualTo(1)
    }

    @Test
    @Config(sdk = [35], qualifiers = "w360dp-h800dp-xxhdpi")
    fun `large font keeps story and route cards inside the screen`() {
        setContent(fontScale = 2f) {
            ActivityDetailContent(state = ActivityDetailTestData.state(), onBack = {})
        }

        val list = compose.onNodeWithTag("activity-detail-list")
        val listBounds = list.fetchSemanticsNode().boundsInRoot
        list.performScrollToNode(hasTestTag("activity-route-card"))
        compose.onNodeWithTag("activity-route-card").assertIsDisplayed()
        val routeBounds = compose.onNodeWithTag("activity-route-card").fetchSemanticsNode().boundsInRoot
        assertThat(routeBounds.left).isGreaterThanOrEqualTo(listBounds.left - 0.5f)
        assertThat(routeBounds.right).isLessThanOrEqualTo(listBounds.right + 0.5f)
        list.performScrollToNode(hasTestTag("story-generate-share"))
        compose.onNodeWithTag("story-generate-share").assertIsDisplayed()
        val storyBounds = compose.onNodeWithTag("story-generate-share").fetchSemanticsNode().boundsInRoot
        assertThat(storyBounds.left).isGreaterThanOrEqualTo(listBounds.left - 0.5f)
        assertThat(storyBounds.right).isLessThanOrEqualTo(listBounds.right + 0.5f)
    }

    @Test
    fun `workout feedback card exposes one merged description with stars band and positives`() {
        val state = ActivityDetailTestData.state(
            comparison = ActivityDetailTestData.linkedComparison(),
        ).copy(workoutFeedback = perfectFeedback())
        setContent {
            ActivityDetailContent(state = state, onBack = {})
        }

        val list = compose.onNodeWithTag("activity-detail-list")
        list.performScrollToNode(hasTestTag("workout-feedback-card"))
        compose.onNodeWithTag("workout-feedback-card").assertIsDisplayed()
        compose.onNodeWithText("ADERÊNCIA AO PLANO", useUnmergedTree = true).assertExists()
        compose.onNodeWithText("Fácil", useUnmergedTree = true).assertExists()
        compose.onNodeWithText("Dentro do planejado", useUnmergedTree = true).assertExists()
        compose.onNodeWithText("Foto do plano, do começo ao fim.", useUnmergedTree = true).assertExists()
        compose.onNodeWithText("Duração: 30 min de 30 min planejados.", useUnmergedTree = true).assertExists()
        compose.onNodeWithText("Distância: 5,00 km de 5,50 km planejados.", useUnmergedTree = true).assertExists()
        compose.onNodeWithText(
            "Ritmo: 6:00/km de 5:50–6:30/km planejados.",
            useUnmergedTree = true,
        ).assertExists()
        val description = "Nota de aderência: 5 de 5 estrelas. Dentro do planejado. " +
            "Foto do plano, do começo ao fim. Duração: 30 min de 30 min planejados. " +
            "Distância: 5,00 km de 5,50 km planejados. " +
            "Ritmo: 6:00/km de 5:50–6:30/km planejados. Leitura, confiança alta."
        compose.onNodeWithContentDescription(description).assertExists()
    }

    @Test
    fun `workout feedback card shows attention point and keeps badge out of semantics`() {
        val state = ActivityDetailTestData.state(
            comparison = ActivityDetailTestData.linkedComparisonWithNotes(),
        ).copy(
            workoutFeedback = WorkoutFeedback(
                stars = WorkoutStars(4),
                notGradedReason = null,
                dimensions = emptyList(),
                reasons = emptyList(),
                confidence = DataConfidence.MEDIUM,
            ),
        )
        setContent {
            ActivityDetailContent(state = state, onBack = {})
        }

        val list = compose.onNodeWithTag("activity-detail-list")
        list.performScrollToNode(hasTestTag("workout-feedback-card"))
        compose.onNodeWithText("Quase tudo dentro do planejado", useUnmergedTree = true).assertExists()
        compose.onNodeWithText("Quase tudo como o plano pediu.", useUnmergedTree = true).assertExists()
        val attention = "FC média acima da faixa do plano: 168 bpm contra 140–155 bpm."
        compose.onNodeWithText(attention, useUnmergedTree = true).assertExists()
        compose.onNodeWithText("Leitura · confiança média").assertDoesNotExist()
        val description = "Nota de aderência: 4 de 5 estrelas. Quase tudo dentro do planejado. " +
            "Quase tudo como o plano pediu. Ponto de atenção: $attention Leitura, confiança média."
        compose.onNodeWithContentDescription(description).assertExists()
    }

    @Test
    fun `manual evidence card renders without stars and keeps its headline`() {
        val state = ActivityDetailTestData.state(
            comparison = ActivityDetailTestData.linkedComparison(),
        ).copy(
            workoutFeedback = WorkoutFeedback(
                stars = null,
                notGradedReason = NotGradedReason.MANUAL_EVIDENCE_V1,
                dimensions = emptyList(),
                reasons = emptyList(),
                confidence = DataConfidence.HIGH,
            ),
        )
        setContent {
            ActivityDetailContent(state = state, onBack = {})
        }

        val list = compose.onNodeWithTag("activity-detail-list")
        list.performScrollToNode(hasTestTag("workout-feedback-card"))
        compose.onNodeWithText("Registrado sem corrida vinculada.", useUnmergedTree = true).assertExists()
        compose.onNodeWithText("Duração registrada: 30 min.", useUnmergedTree = true).assertExists()
        compose.onNodeWithText("Esforço registrado: 5/10.", useUnmergedTree = true).assertExists()
        val description = "Aderência ao plano: sem estrelas. Registrado sem corrida vinculada. " +
            "Duração registrada: 30 min. Esforço registrado: 5/10. Leitura, confiança alta."
        compose.onNodeWithContentDescription(description).assertExists()
    }

    @Test
    fun `celebrating workout feedback card offers the open activity action`() {
        var opened = 0
        val ui = workoutFeedbackUi(
            feedback = perfectFeedback(),
            comparison = ActivityDetailTestData.linkedComparison(),
        )
        setContent {
            WorkoutFeedbackCard(
                feedback = ui,
                celebrating = true,
                onOpenActivity = { opened++ },
            )
        }

        compose.onNodeWithTag("workout-feedback-card").assertIsDisplayed()
        compose.onNodeWithTag("workout-feedback-open-activity").performClick()
        assertThat(opened).isEqualTo(1)
    }

    @Test
    @Config(sdk = [35], qualifiers = "w360dp-h800dp-xxhdpi")
    fun `large font workout feedback card fits without clipping`() {
        val state = ActivityDetailTestData.state(
            comparison = ActivityDetailTestData.linkedComparison(),
        ).copy(workoutFeedback = perfectFeedback())
        setContent(fontScale = 2f) {
            ActivityDetailContent(state = state, onBack = {})
        }

        val list = compose.onNodeWithTag("activity-detail-list")
        list.performScrollToNode(hasTestTag("workout-feedback-card"))
        compose.onNodeWithTag("workout-feedback-card").assertIsDisplayed()
        compose.onNodeWithText("Dentro do planejado", useUnmergedTree = true).assertExists()
        val listBounds = list.fetchSemanticsNode().boundsInRoot
        val cardBounds = compose.onNodeWithTag("workout-feedback-card").fetchSemanticsNode().boundsInRoot
        assertThat(cardBounds.left).isGreaterThanOrEqualTo(listBounds.left - 0.5f)
        assertThat(cardBounds.right).isLessThanOrEqualTo(listBounds.right + 0.5f)
    }

    private fun perfectFeedback(): WorkoutFeedback {
        val plan = requireNotNull(ActivityDetailTestData.linkedComparison().plan)
        val executed = ExecutedWorkout(
            durationSec = 1_800,
            distanceM = 5_100.0,
            averagePace = Pace.fromSecondsPerKm(353),
            averageHeartRate = 150,
            rpe = 5,
            source = ExecutionSource.ACTIVITY,
            modality = ActivityModality.UNKNOWN,
        )
        return WorkoutFeedbackCalculator.grade(plan, executed)
    }

    private fun varyingSplitsState(): ActivityDetailUiState {
        val base = ActivityDetailTestData.activity()
        val laps = listOf(
            ActivityLap(index = 0, durationSec = 900, distanceM = 2_500.0, averageHeartRate = 148),
            ActivityLap(index = 1, durationSec = 1_040, distanceM = 2_500.0, averageHeartRate = 152),
        )
        val activity = base.copy(imported = base.imported.copy(laps = laps))
        return ActivityDetailTestData.state(storedActivity = activity)
    }

    private fun headingText(text: String) = hasText(text) and SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading)

    private fun setContent(fontScale: Float = 1f, content: @androidx.compose.runtime.Composable () -> Unit) {
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(density.density, fontScale = fontScale),
            ) {
                McTheme(darkTheme = true) {
                    content()
                }
            }
        }
    }
}
