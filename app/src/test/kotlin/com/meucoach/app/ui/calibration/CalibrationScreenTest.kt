package com.meucoach.app.ui.calibration

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.Density
import com.meucoach.app.ui.common.TargetTimeParts
import com.meucoach.core.designsystem.theme.McTheme
import com.meucoach.core.domain.calibration.CalibrationCandidate
import com.meucoach.core.domain.calibration.CalibrationPerformance
import com.meucoach.core.domain.calibration.CalibrationResult
import com.meucoach.core.domain.calibration.CalibrationSessionLink
import com.meucoach.core.domain.calibration.CalibrationTier
import com.meucoach.core.domain.calibration.CalibrationWarning
import com.meucoach.core.domain.prescription.QualityKind
import com.meucoach.core.domain.prescription.WorkoutType
import com.meucoach.core.model.ActivityModality
import com.meucoach.core.model.AthleteProfile
import com.meucoach.core.model.DataConfidence
import com.meucoach.core.model.Experience
import com.meucoach.core.model.Pace
import com.meucoach.core.model.Sex
import org.assertj.core.api.Assertions.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class CalibrationScreenTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `shows the form and calculates`() {
        var calculated = false
        setContent(state = loadedState(), onCalculate = { calculated = true })

        compose.onNodeWithText("Seu limite de esforço").assertIsDisplayed()
        compose.onNodeWithTag("calibration-list").performScrollToNode(hasText("Calcular"))
        compose.onNodeWithText("Calcular").performClick()

        assertThat(calculated).isTrue()
    }

    @Test
    fun `shows the result and saves it`() {
        var saved = false
        setContent(
            state = loadedState().copy(result = result()),
            onSave = { saved = true },
        )

        compose.onNodeWithTag("calibration-list")
            .performScrollToNode(hasText("CALIBRAÇÃO POR PROVA RECENTE"))
        compose.onNodeWithText("CALIBRAÇÃO POR PROVA RECENTE").assertIsDisplayed()
        compose.onNodeWithText("R-CAL-01", substring = true).assertDoesNotExist()
        compose.onNodeWithTag("calibration-list").performScrollToNode(hasText("6:28"))
        compose.onNodeWithText("29,6").assertIsDisplayed()
        compose.onAllNodesWithText("181")[0].assertIsDisplayed()
        compose.onNodeWithText("6:28").assertIsDisplayed()
        compose.onNodeWithTag("calibration-list").performScrollToNode(hasText("Salvar no perfil"))
        compose.onNodeWithTag("calibration-save").performClick()

        assertThat(saved).isTrue()
    }

    @Test
    fun `hides save for a result without metrics`() {
        setContent(
            state = loadedState().copy(
                result = result().copy(
                    tier = CalibrationTier.C,
                    vdot = null,
                    lthr = null,
                    thresholdPace = null,
                    confidence = DataConfidence.LOW,
                ),
            ),
        )

        compose.onNodeWithTag("calibration-list")
            .performScrollToNode(hasText("BASE INICIAL"))
        compose.onNodeWithTag("calibration-save").assertDoesNotExist()
        compose.onNodeWithText("BASE INICIAL").assertIsDisplayed()
    }

    @Test
    fun `shows the prefill confirmation when the form came from a run`() {
        setContent(
            state = loadedState().copy(
                prefilledFrom = CalibrationCandidate(
                    distanceM = 7_000.0,
                    durationSec = 1_800,
                    date = java.time.LocalDate.parse("2026-10-24"),
                    averageHeartRate = 176,
                    heartRateCoverage = 1.0,
                ),
            ),
        )

        compose.onNodeWithTag("calibration-list")
            .performScrollToNode(hasText("Confirme se foi um esforço máximo", substring = true))
        compose.onNodeWithText("Dados da corrida").assertIsDisplayed()
        compose.onNodeWithText("Confirme se foi um esforço máximo", substring = true).assertIsDisplayed()
    }

    @Test
    fun `signals a structured prefill candidate and keeps the continuous test confirmation`() {
        setContent(
            state = loadedState().copy(
                prefilledFrom = CalibrationCandidate(
                    distanceM = 4_793.0,
                    durationSec = 1_800,
                    date = java.time.LocalDate.parse("2026-12-01"),
                    averageHeartRate = 164,
                    heartRateCoverage = 1.0,
                    linkedSession = CalibrationSessionLink(
                        type = WorkoutType.QUALITY,
                        qualityKind = QualityKind.RACE_PACE,
                    ),
                ),
            ),
        )

        compose.onNodeWithTag("calibration-list")
            .performScrollToNode(hasText("treino planejado de qualidade", substring = true))
        compose.onNodeWithTag("calibration-prefill-structured").assertIsDisplayed()
        compose.onNodeWithText("treino planejado de qualidade (ritmo de prova)", substring = true)
            .assertIsDisplayed()
        compose.onNodeWithText("não é um teste contínuo", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Confirme se foi um esforço máximo e contínuo", substring = true)
            .assertIsDisplayed()
    }

    @Test
    fun `reports structured effort exclusions next to modality exclusions`() {
        setContent(
            state = loadedState().copy(
                trainingEfforts = efforts(count = 2) + listOf(
                    efforts(count = 1).single().copy(
                        linkedSession = CalibrationSessionLink(
                            type = WorkoutType.QUALITY,
                            qualityKind = QualityKind.RACE_PACE,
                        ),
                    ),
                    efforts(count = 1, modality = ActivityModality.TREADMILL).single(),
                    efforts(count = 1, modality = ActivityModality.UNKNOWN).single(),
                ),
            ),
        )

        compose.onNodeWithTag("calibration-list")
            .performScrollToNode(hasText("ficaram fora da estimativa", substring = true))
        compose.onNodeWithText(
            "1 treino recente ligado a uma sessão planejada de qualidade ou longão ficou fora da estimativa.",
        ).assertIsDisplayed()
        compose.onNodeWithText(
            "2 treinos recentes ficaram fora da estimativa: 1 de esteira e 1 sem modalidade declarada.",
        ).assertIsDisplayed()
    }

    @Test
    fun `offers the training estimate only with enough recent efforts`() {
        var estimated = false
        setContent(
            state = loadedState().copy(trainingEfforts = efforts(count = 3)),
            onEstimate = { estimated = true },
        )

        compose.onNodeWithTag("calibration-list")
            .performScrollToNode(hasTestTag("calibration-estimate"))
        compose.onNodeWithTag("calibration-estimate").performClick()

        assertThat(estimated).isTrue()
    }

    @Test
    fun `hides the training estimate without enough recent efforts`() {
        setContent(state = loadedState().copy(trainingEfforts = efforts(count = 2)))

        compose.onNodeWithTag("calibration-list").performScrollToNode(hasText("Calcular"))
        compose.onNodeWithTag("calibration-estimate").assertDoesNotExist()
    }

    @Test
    fun `shows the tier B estimate with honest copy and no technical ids`() {
        setContent(state = loadedState().copy(result = tierBResult()))

        compose.onNodeWithTag("calibration-list")
            .performScrollToNode(hasText("Estimativa pelo seu melhor treino sustentado", substring = true))
        compose.onNodeWithText("ESTIMATIVA PELOS SEUS TREINOS").assertIsDisplayed()
        compose.onNodeWithText(
            "Estimativa pelo seu melhor treino sustentado",
            substring = true,
        ).assertIsDisplayed()
        compose.onNodeWithText("R-CAL-02", substring = true).assertDoesNotExist()
        compose.onNodeWithText("EV-", substring = true).assertDoesNotExist()
    }

    @Test
    fun `suggests intermediate for a beginner with a recent VDOT`() {
        setContent(
            state = loadedState().copy(
                profile = beginnerProfile(),
                result = result(),
            ),
        )

        compose.onNodeWithTag("calibration-list")
            .performScrollToNode(hasTestTag("calibration-level-suggestion"))
        compose.onNodeWithTag("calibration-level-suggestion").assertIsDisplayed()
        compose.onNodeWithText("Nível sugerido: Intermediário", substring = true).assertIsDisplayed()
    }

    @Test
    fun `hides the level suggestion without a result`() {
        setContent(state = loadedState().copy(profile = beginnerProfile()))

        compose.onNodeWithTag("calibration-list").performScrollToNode(hasText("Calcular"))
        compose.onNodeWithTag("calibration-level-suggestion").assertDoesNotExist()
    }

    @Test
    fun `labels a tier B without numbers as a missing estimate`() {
        setContent(
            state = loadedState().copy(
                result = tierBResult().copy(
                    vdot = null,
                    thresholdPace = null,
                    lthr = null,
                ),
            ),
        )

        compose.onNodeWithTag("calibration-list")
            .performScrollToNode(hasText("TREINOS RECENTES SEM ESTIMATIVA"))
        compose.onNodeWithText("TREINOS RECENTES SEM ESTIMATIVA").assertIsDisplayed()
        compose.onNodeWithTag("calibration-save").assertDoesNotExist()
    }

    @Test
    fun `shows form errors`() {
        setContent(
            state = loadedState().copy(
                errors = CalibrationFormErrors(time = "Informe minutos e segundos (0 a 59)."),
            ),
        )

        compose.onNodeWithTag("calibration-list")
            .performScrollToNode(hasText("Informe minutos e segundos (0 a 59)."))
        compose.onNodeWithText("Informe minutos e segundos (0 a 59).").assertIsDisplayed()
    }

    @Test
    fun `masks the date and keeps time segments explicit`() {
        var state by mutableStateOf(loadedState().copy(form = CalibrationForm()))
        compose.setContent {
            McTheme(darkTheme = true) {
                CalibrationContent(
                    state = state,
                    onUpdate = { transform -> state = state.copy(form = transform(state.form)) },
                    onCalculate = {},
                    onSave = {},
                    onEstimate = {},
                    onBack = {},
                )
            }
        }

        compose.onNodeWithTag("calibration-list").performScrollToNode(hasTestTag("calibration-time-minutes"))
        compose.onNodeWithTag("calibration-time-minutes").performTextInput("30")
        compose.onNodeWithTag("calibration-time-seconds").performTextInput("59")
        compose.onNodeWithTag("calibration-list").performScrollToNode(hasTestTag("calibration-date"))
        compose.onNodeWithTag("calibration-date").performTextInput("24102026")

        assertThat(state.form.timeParts).isEqualTo(TargetTimeParts(minutes = "30", seconds = "59"))
        assertThat(state.form.date).isEqualTo("24102026")
        compose.onNodeWithTag("calibration-date").assertTextContains("24/10/2026")
    }

    @Test
    @Config(qualifiers = "w360dp-h800dp-xxhdpi")
    fun `keeps the time and date fields usable at 200 percent font`() {
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale = 2f)) {
                McTheme(darkTheme = false) {
                    CalibrationContent(
                        state = loadedState(),
                        onUpdate = {},
                        onCalculate = {},
                        onSave = {},
                        onEstimate = {},
                        onBack = {},
                    )
                }
            }
        }

        compose.onNodeWithTag("calibration-list").performScrollToNode(hasTestTag("calibration-time-minutes"))
        compose.onNodeWithTag("calibration-time-mask").assertIsDisplayed()
        compose.onNodeWithTag("calibration-time-minutes").assertIsDisplayed()
        compose.onNodeWithTag("calibration-list").performScrollToNode(hasTestTag("calibration-date"))
        compose.onNodeWithTag("calibration-date").assertIsDisplayed()
    }

    private fun setContent(
        state: CalibrationUiState,
        onCalculate: () -> Unit = {},
        onSave: () -> Unit = {},
        onEstimate: () -> Unit = {},
    ) {
        compose.setContent {
            McTheme(darkTheme = true) {
                CalibrationContent(
                    state = state,
                    onUpdate = {},
                    onCalculate = onCalculate,
                    onSave = onSave,
                    onEstimate = onEstimate,
                    onBack = {},
                )
            }
        }
    }

    private fun loadedState() = CalibrationUiState(
        isLoading = false,
        form = CalibrationForm(
            distanceKm = "5",
            timeParts = TargetTimeParts(minutes = "30", seconds = "59"),
            date = "24102026",
            averageHeartRate = "181",
        ),
    )

    @Test
    fun `reports exclusions and still offers the estimate with a mixed history`() {
        setContent(
            state = loadedState().copy(
                trainingEfforts = efforts(count = 3) +
                    efforts(count = 1, modality = ActivityModality.TREADMILL) +
                    efforts(count = 1, modality = ActivityModality.UNKNOWN),
            ),
        )

        compose.onNodeWithTag("calibration-list")
            .performScrollToNode(
                hasText("2 treinos recentes ficaram fora da estimativa", substring = true),
            )
        compose.onNodeWithText(
            "2 treinos recentes ficaram fora da estimativa: 1 de esteira e 1 sem modalidade declarada.",
        ).assertIsDisplayed()
        compose.onNodeWithText("3 treinos recentes na rua", substring = true).assertIsDisplayed()
        compose.onNodeWithTag("calibration-list").performScrollToNode(hasTestTag("calibration-estimate"))
        compose.onNodeWithTag("calibration-estimate").assertIsDisplayed()
    }

    @Test
    fun `hides the estimate and reports exclusions when only treadmill efforts exist`() {
        setContent(
            state = loadedState().copy(
                trainingEfforts = efforts(count = 3, modality = ActivityModality.TREADMILL),
            ),
        )

        compose.onNodeWithTag("calibration-list")
            .performScrollToNode(
                hasText("3 treinos recentes ficaram fora da estimativa: 3 de esteira.", substring = true),
            )
        compose.onNodeWithText(
            "3 treinos recentes ficaram fora da estimativa: 3 de esteira.",
        ).assertIsDisplayed()
        compose.onNodeWithTag("calibration-list").performScrollToNode(hasText("Calcular"))
        compose.onNodeWithTag("calibration-estimate").assertDoesNotExist()
    }

    private fun efforts(count: Int, modality: ActivityModality = ActivityModality.OUTDOOR) = List(count) { index ->
        CalibrationPerformance(
            distanceM = 6_000.0,
            durationSec = 1_800,
            date = java.time.LocalDate.parse("2026-10-24"),
            averageHeartRate = 170 + index,
            modality = modality,
        )
    }

    private fun result() = CalibrationResult(
        tier = CalibrationTier.A,
        vdot = 29.6477,
        thresholdPace = Pace.fromSecondsPerKm(388),
        lthr = 181,
        confidence = DataConfidence.HIGH,
        ruleId = "R-CAL-01",
        evidenceIds = listOf("EV-DANIELS-2014", "EV-FRIEL-2018"),
        warnings = emptySet(),
        recommendation = "Use as paces E/M/T/I/R e recalibre em 6–8 semanas.",
    )

    private fun tierBResult() = result().copy(
        tier = CalibrationTier.B,
        vdot = 40.9223,
        thresholdPace = Pace.fromSecondsPerKm(300),
        lthr = 174,
        confidence = DataConfidence.MEDIUM,
        ruleId = "R-CAL-02",
        recommendation = "Estimativa pelo seu melhor esforço sustentado de 20–35 min. " +
            "Confirme com um teste de 30 min quando possível; até lá, ajuste pelo esforço percebido.",
    )

    private fun beginnerProfile() = AthleteProfile(
        id = "athlete-1",
        birthDate = java.time.LocalDate.of(1988, 1, 1),
        sex = Sex.MALE,
        experience = Experience.BEGINNER,
        timezone = "America/Sao_Paulo",
    )
}
