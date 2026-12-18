package com.meucoach.app.ui.today

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.meucoach.app.ui.replan.ReplanFlowStep
import com.meucoach.app.ui.replan.ReplanSuggestionUi
import com.meucoach.app.ui.replan.ReplanUiState
import com.meucoach.core.designsystem.theme.McTheme
import com.meucoach.core.domain.prescription.PlannedSession
import com.meucoach.core.domain.prescription.SessionStatus
import com.meucoach.core.domain.prescription.WeeklyPlan
import com.meucoach.core.domain.prescription.WorkoutType
import com.meucoach.core.domain.replan.ReplanCause
import com.meucoach.core.domain.replan.ReplanTrigger
import com.meucoach.core.model.CompletionEvidence
import com.meucoach.core.model.DataConfidence
import com.meucoach.core.model.SessionDayPreferences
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
class WeekDayPreferenceSheetTest {
    @get:Rule
    val compose = createComposeRule()

    private val weekStart = LocalDate.of(2026, 11, 2)
    private val today = LocalDate.of(2026, 11, 4)
    private val availability = mapOf(
        DayOfWeek.MONDAY to 40,
        DayOfWeek.TUESDAY to 40,
        DayOfWeek.WEDNESDAY to 40,
        DayOfWeek.THURSDAY to 40,
        DayOfWeek.FRIDAY to 40,
        DayOfWeek.SATURDAY to 90,
        DayOfWeek.SUNDAY to 60,
    )

    @Test
    fun `derives the current week mapping from the plan`() {
        val prefs = currentWeekPreferences(weekPlan())

        assertThat(prefs.longRunDay).isEqualTo(DayOfWeek.SATURDAY)
        assertThat(prefs.qualityDays).containsExactly(DayOfWeek.THURSDAY)
    }

    @Test
    fun `past days and today stay disabled with a reason`() {
        val disabled = weekDisabledDays(weekPlan(), today)

        assertThat(disabled[DayOfWeek.MONDAY]).isEqualTo("já passou")
        assertThat(disabled[DayOfWeek.WEDNESDAY]).isEqualTo("é hoje")
        assertThat(disabled).doesNotContainKey(DayOfWeek.THURSDAY)
    }

    @Test
    fun `tomorrow is blocked for strong sessions when today is strong`() {
        val plan = weekPlan(todayType = WorkoutType.QUALITY)
        val disabled = weekDisabledDays(plan, today)

        assertThat(disabled[today.plusDays(1).dayOfWeek]).isEqualTo("ao lado de hoje")
    }

    @Test
    fun `tomorrow stays free when today is easy`() {
        val disabled = weekDisabledDays(weekPlan(todayType = WorkoutType.EASY), today)

        assertThat(disabled).doesNotContainKey(today.plusDays(1).dayOfWeek)
    }

    @Test
    fun `validation refuses past days outside days minimums and adjacency`() {
        assertThat(
            validateWeekSelection(
                longRunDay = DayOfWeek.MONDAY,
                qualityDays = emptySet(),
                availabilityMinutes = availability,
                plan = weekPlan(),
                today = today,
            ),
        ).isEqualTo("Escolha apenas os próximos dias desta semana.")

        assertThat(
            validateWeekSelection(
                longRunDay = DayOfWeek.FRIDAY,
                qualityDays = emptySet(),
                availabilityMinutes = availability - DayOfWeek.FRIDAY,
                plan = weekPlan(),
                today = today,
            ),
        ).isEqualTo("Um dos dias não faz parte da sua disponibilidade.")

        assertThat(
            validateWeekSelection(
                longRunDay = DayOfWeek.THURSDAY,
                qualityDays = emptySet(),
                availabilityMinutes = availability + (DayOfWeek.THURSDAY to 20),
                plan = weekPlan(),
                today = today,
            ),
        ).contains("30 min")

        assertThat(
            validateWeekSelection(
                longRunDay = null,
                qualityDays = setOf(DayOfWeek.THURSDAY),
                availabilityMinutes = availability + (DayOfWeek.THURSDAY to 20),
                plan = weekPlan(),
                today = today,
            ),
        ).contains("25 min")

        assertThat(
            validateWeekSelection(
                longRunDay = DayOfWeek.SATURDAY,
                qualityDays = setOf(DayOfWeek.SATURDAY),
                availabilityMinutes = availability,
                plan = weekPlan(),
                today = today,
            ),
        ).isEqualTo("O treino forte não pode ficar no dia do longão nem ao lado dele.")

        assertThat(
            validateWeekSelection(
                longRunDay = DayOfWeek.SATURDAY,
                qualityDays = setOf(DayOfWeek.SUNDAY),
                availabilityMinutes = availability,
                plan = weekPlan(),
                today = today,
            ),
        ).isEqualTo("O treino forte não pode ficar no dia do longão nem ao lado dele.")
    }

    @Test
    fun `validation refuses strong tomorrow next to strong today`() {
        val plan = weekPlan(todayType = WorkoutType.QUALITY)

        assertThat(
            validateWeekSelection(
                longRunDay = null,
                qualityDays = setOf(DayOfWeek.THURSDAY),
                availabilityMinutes = availability,
                plan = plan,
                today = today,
            ),
        ).isEqualTo("Amanhã não pode ter treino forte ao lado do treino de hoje.")
    }

    @Test
    fun `preview falls back to the app choice when nothing is selected`() {
        assertThat(
            longPreviewLine(
                current = DayOfWeek.SATURDAY,
                currentDurationMin = 90,
                selected = null,
                availabilityMinutes = availability,
            ),
        ).isEqualTo("Longão: sábado → o app escolhe")
        assertThat(
            longPreviewLine(
                current = null,
                currentDurationMin = null,
                selected = null,
                availabilityMinutes = availability,
            ),
        ).isNull()
    }

    @Test
    fun `preview names the move with available minutes`() {
        val line = longPreviewLine(
            current = DayOfWeek.SATURDAY,
            currentDurationMin = 90,
            selected = DayOfWeek.SUNDAY,
            availabilityMinutes = availability,
        )

        assertThat(line).isEqualTo("Longão: sábado 90 min → domingo (até 60 min)")
    }

    @Test
    fun `preview marks an unchanged week`() {
        assertThat(
            longPreviewLine(
                current = DayOfWeek.SATURDAY,
                currentDurationMin = 90,
                selected = DayOfWeek.SATURDAY,
                availabilityMinutes = availability,
            ),
        ).isEqualTo("Longão: sábado (sem mudança)")
        assertThat(
            qualityPreviewLine(
                current = setOf(DayOfWeek.TUESDAY, DayOfWeek.THURSDAY),
                selected = setOf(DayOfWeek.TUESDAY, DayOfWeek.THURSDAY),
            ),
        ).isEqualTo("Treino forte: terça-feira e quinta-feira (sem mudança)")
    }

    @Test
    fun `preview shows the strong delta instead of repeating the current day`() {
        assertThat(
            qualityPreviewLine(
                current = setOf(DayOfWeek.THURSDAY),
                selected = setOf(DayOfWeek.THURSDAY, DayOfWeek.FRIDAY),
            ),
        ).isEqualTo("Treino forte: + sexta-feira")
        assertThat(
            qualityPreviewLine(
                current = setOf(DayOfWeek.THURSDAY, DayOfWeek.FRIDAY),
                selected = setOf(DayOfWeek.THURSDAY),
            ),
        ).isEqualTo("Treino forte: sem sexta-feira")
        assertThat(
            qualityPreviewLine(
                current = setOf(DayOfWeek.THURSDAY),
                selected = setOf(DayOfWeek.FRIDAY),
            ),
        ).isEqualTo("Treino forte: + sexta-feira, sem quinta-feira")
    }

    @Test
    fun `volume note fires only when a bigger day is chosen`() {
        assertThat(
            showsWeekVolumeNote(
                currentLong = DayOfWeek.SUNDAY,
                currentLongDurationMin = 40,
                currentQualityDays = setOf(DayOfWeek.THURSDAY),
                currentQualityDurationMax = 30,
                selectedLong = DayOfWeek.SATURDAY,
                selectedQualityDays = setOf(DayOfWeek.THURSDAY),
                availabilityMinutes = availability,
            ),
        ).isTrue()
        assertThat(
            showsWeekVolumeNote(
                currentLong = DayOfWeek.SATURDAY,
                currentLongDurationMin = 90,
                currentQualityDays = setOf(DayOfWeek.THURSDAY),
                currentQualityDurationMax = 30,
                selectedLong = DayOfWeek.SUNDAY,
                selectedQualityDays = setOf(DayOfWeek.THURSDAY),
                availabilityMinutes = availability,
            ),
        ).isFalse()
    }

    @Test
    fun `sheet shows chips sessions and preview`() {
        compose.setContent {
            McTheme(darkTheme = true) {
                WeekDayPreferenceSheet(
                    plan = weekPlan(),
                    availabilityMinutes = availability,
                    today = today,
                    initialPreferences = currentWeekPreferences(weekPlan()),
                    onDismiss = {},
                    onSubmit = {},
                )
            }
        }

        compose.onNodeWithText("Dias desta semana").assertIsDisplayed()
        compose.onNodeWithText(
            "Vale só para esta semana. Só aparecem os dias da sua disponibilidade.",
        ).assertIsDisplayed()
        compose.onNodeWithTag("week-day-pref-default").assertIsDisplayed()
        compose.onNodeWithTag("week-day-pref-sheet").assertIsDisplayed()
        compose.onNodeWithTag("day-pref-long-SATURDAY").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("week-day-pref-preview").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Longão: sábado (sem mudança)").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Treino forte: quinta-feira (sem mudança)").assertIsDisplayed()
        compose.onNodeWithText("A semana já está assim.").assertIsDisplayed()
        compose.onNodeWithTag("week-day-pref-apply").assertIsNotEnabled()
        compose.onNodeWithText(
            "Nada é aplicado antes de você confirmar.",
        ).assertIsDisplayed()
    }

    @Test
    fun `a stale initial never blocks a real change`() {
        compose.setContent {
            McTheme(darkTheme = true) {
                WeekDayPreferenceSheet(
                    plan = weekPlan(),
                    availabilityMinutes = availability,
                    today = today,
                    initialPreferences = SessionDayPreferences(
                        longRunDay = DayOfWeek.SUNDAY,
                        qualityDays = setOf(DayOfWeek.THURSDAY),
                    ),
                    onDismiss = {},
                    onSubmit = {},
                )
            }
        }

        compose.onNodeWithText("A semana já está assim.").assertDoesNotExist()
        compose.onNodeWithTag("week-day-pref-apply").assertIsEnabled()
    }

    @Test
    fun `submitting sends the new preference`() {
        var submitted: SessionDayPreferences? = null
        val plan = weekPlan(withLongOnSunday = true)
        compose.setContent {
            McTheme(darkTheme = true) {
                WeekDayPreferenceSheet(
                    plan = plan,
                    availabilityMinutes = availability,
                    today = today,
                    initialPreferences = currentWeekPreferences(plan),
                    onDismiss = {},
                    onSubmit = { submitted = it },
                )
            }
        }

        compose.onNodeWithTag("day-pref-quality-FRIDAY").performScrollTo().performClick()
        compose.onNodeWithTag("week-day-pref-apply").assertIsEnabled()
        compose.onNodeWithTag("week-day-pref-apply").performClick()

        assertThat(submitted).isEqualTo(
            SessionDayPreferences(
                longRunDay = DayOfWeek.SUNDAY,
                qualityDays = setOf(DayOfWeek.THURSDAY, DayOfWeek.FRIDAY),
            ),
        )
    }

    @Test
    fun `an unchanged week never submits`() {
        var submitted: SessionDayPreferences? = null
        compose.setContent {
            McTheme(darkTheme = true) {
                WeekDayPreferenceSheet(
                    plan = weekPlan(),
                    availabilityMinutes = availability,
                    today = today,
                    initialPreferences = currentWeekPreferences(weekPlan()),
                    onDismiss = {},
                    onSubmit = { submitted = it },
                )
            }
        }

        compose.onNodeWithTag("week-day-pref-apply").performClick()

        assertThat(submitted).isNull()
        compose.onNodeWithText("A semana já está assim.").assertIsDisplayed()
    }

    @Test
    fun `the long day is never offered for the strong session`() {
        compose.setContent {
            McTheme(darkTheme = true) {
                WeekDayPreferenceSheet(
                    plan = weekPlan(),
                    availabilityMinutes = availability,
                    today = today,
                    initialPreferences = currentWeekPreferences(weekPlan()),
                    onDismiss = {},
                    onSubmit = {},
                )
            }
        }

        compose.onNodeWithTag("day-pref-quality-SATURDAY").performScrollTo().assertIsNotEnabled()
        compose.onNodeWithTag("day-pref-quality-FRIDAY").performScrollTo().assertIsNotEnabled()
        val saturday = compose.onNodeWithTag("day-pref-quality-SATURDAY").fetchSemanticsNode()
        assertThat(saturday.config[SemanticsProperties.ContentDescription])
            .anyMatch { it.contains("dia do longão") }
        val friday = compose.onNodeWithTag("day-pref-quality-FRIDAY").fetchSemanticsNode()
        assertThat(friday.config[SemanticsProperties.ContentDescription])
            .anyMatch { it.contains("ao lado do longão") }
    }

    @Test
    fun `the strong day is never offered for the long run`() {
        compose.setContent {
            McTheme(darkTheme = true) {
                WeekDayPreferenceSheet(
                    plan = weekPlan(),
                    availabilityMinutes = availability,
                    today = today,
                    initialPreferences = currentWeekPreferences(weekPlan()),
                    onDismiss = {},
                    onSubmit = {},
                )
            }
        }

        compose.onNodeWithTag("day-pref-long-THURSDAY").performScrollTo().assertIsNotEnabled()
        compose.onNodeWithTag("day-pref-long-FRIDAY").performScrollTo().assertIsNotEnabled()
        val thursday = compose.onNodeWithTag("day-pref-long-THURSDAY").fetchSemanticsNode()
        assertThat(thursday.config[SemanticsProperties.ContentDescription])
            .anyMatch { it.contains("dia do forte") }
        val friday = compose.onNodeWithTag("day-pref-long-FRIDAY").fetchSemanticsNode()
        assertThat(friday.config[SemanticsProperties.ContentDescription])
            .anyMatch { it.contains("ao lado do forte") }
    }

    @Test
    fun `chips show free time instead of the current session`() {
        compose.setContent {
            McTheme(darkTheme = true) {
                WeekDayPreferenceSheet(
                    plan = weekPlan(),
                    availabilityMinutes = availability,
                    today = today,
                    initialPreferences = currentWeekPreferences(weekPlan()),
                    onDismiss = {},
                    onSubmit = {},
                )
            }
        }

        compose.onNodeWithTag("day-pref-long-SATURDAY").assertTextContains("Sáb · 90 min livres")
        compose.onNodeWithTag("day-pref-long-SUNDAY").assertTextContains("Dom · 60 min livres")
    }

    @Test
    fun `the default action leaves the sheet`() {
        var changed = false
        compose.setContent {
            McTheme(darkTheme = true) {
                WeekDayPreferenceSheet(
                    plan = weekPlan(),
                    availabilityMinutes = availability,
                    today = today,
                    initialPreferences = currentWeekPreferences(weekPlan()),
                    onDismiss = {},
                    onSubmit = {},
                    onChangeDefault = { changed = true },
                )
            }
        }

        compose.onNodeWithTag("week-day-pref-default").performClick()

        assertThat(changed).isTrue()
    }

    @Test
    fun `an invalid stale selection still errors without submitting`() {
        var submitted: SessionDayPreferences? = null
        compose.setContent {
            McTheme(darkTheme = true) {
                WeekDayPreferenceSheet(
                    plan = weekPlan(),
                    availabilityMinutes = availability,
                    today = today,
                    initialPreferences = SessionDayPreferences(
                        longRunDay = DayOfWeek.SATURDAY,
                        qualityDays = setOf(DayOfWeek.SUNDAY),
                    ),
                    onDismiss = {},
                    onSubmit = { submitted = it },
                )
            }
        }

        compose.onNodeWithTag("week-day-pref-apply").performClick()

        compose.onNodeWithTag("day-pref-error").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText(
            "O treino forte não pode ficar no dia do longão nem ao lado dele.",
        ).assertIsDisplayed()
        assertThat(submitted).isNull()
    }

    @Test
    fun `a week without strong sessions disables the quality group`() {
        compose.setContent {
            McTheme(darkTheme = true) {
                WeekDayPreferenceSheet(
                    plan = weekPlan(qualityCount = 0, withQuality = false),
                    availabilityMinutes = availability,
                    today = today,
                    initialPreferences = SessionDayPreferences(
                        longRunDay = DayOfWeek.SATURDAY,
                    ),
                    onDismiss = {},
                    onSubmit = {},
                )
            }
        }

        compose.onNodeWithText(
            "Esta semana não tem treino forte; a preferência de forte vale para a próxima.",
        ).performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("day-pref-quality-FRIDAY").assertDoesNotExist()
    }

    @Test
    fun `a finished long run disables the long group`() {
        compose.setContent {
            McTheme(darkTheme = true) {
                WeekDayPreferenceSheet(
                    plan = weekPlan(longStatus = SessionStatus.DONE),
                    availabilityMinutes = availability,
                    today = today,
                    initialPreferences = SessionDayPreferences(),
                    onDismiss = {},
                    onSubmit = {},
                )
            }
        }

        compose.onNodeWithText("O longão desta semana já foi concluído.").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("day-pref-long-SATURDAY").assertDoesNotExist()
    }

    @Test
    fun `a week without a long session explains the long group`() {
        compose.setContent {
            McTheme(darkTheme = true) {
                WeekDayPreferenceSheet(
                    plan = weekPlan(withLong = false),
                    availabilityMinutes = availability,
                    today = today,
                    initialPreferences = SessionDayPreferences(),
                    onDismiss = {},
                    onSubmit = {},
                )
            }
        }

        compose.onNodeWithText("Esta semana não tem sessão longa.").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("day-pref-long-SATURDAY").assertDoesNotExist()
    }

    @Test
    fun `tomorrow announces why it cannot take a strong session`() {
        val plan = weekPlan(todayType = WorkoutType.QUALITY)
        compose.setContent {
            McTheme(darkTheme = true) {
                WeekDayPreferenceSheet(
                    plan = plan,
                    availabilityMinutes = availability,
                    today = today,
                    initialPreferences = SessionDayPreferences(),
                    onDismiss = {},
                    onSubmit = {},
                )
            }
        }

        val node = compose.onNodeWithTag("day-pref-quality-THURSDAY").fetchSemanticsNode()
        val descriptions = node.config[SemanticsProperties.ContentDescription]
        assertThat(descriptions).anyMatch { it.contains("ao lado de hoje") }
    }

    @Test
    fun `loading step keeps the week sheet open with progress and disabled actions`() {
        compose.setContent {
            McTheme(darkTheme = true) {
                WeekDayPreferenceSheet(
                    plan = weekPlan(withLongOnSunday = true),
                    availabilityMinutes = availability,
                    today = today,
                    initialPreferences = SessionDayPreferences(
                        longRunDay = DayOfWeek.SUNDAY,
                        qualityDays = setOf(DayOfWeek.THURSDAY),
                    ),
                    onDismiss = {},
                    onSubmit = {},
                    step = ReplanFlowStep.Loading,
                )
            }
        }

        compose.onNodeWithTag("week-day-pref-sheet").assertIsDisplayed()
        compose.onNodeWithTag("week-day-pref-loading-status").assertIsDisplayed()
        compose.onNodeWithTag("week-day-pref-apply").assertIsNotEnabled()
        compose.onNodeWithTag("day-pref-long-SATURDAY").assertIsNotEnabled()
        compose.onNodeWithTag("week-day-pref-default").assertIsNotEnabled()
    }

    @Test
    fun `review step shows the suggestion and exposes actions`() {
        var accepted = false
        var declined = false
        var edited = false
        compose.setContent {
            McTheme(darkTheme = true) {
                WeekDayPreferenceSheet(
                    plan = weekPlan(),
                    availabilityMinutes = availability,
                    today = today,
                    initialPreferences = currentWeekPreferences(weekPlan()),
                    onDismiss = {},
                    onSubmit = {},
                    step = ReplanFlowStep.Review(ReplanUiState(suggestion = dayPreferenceSuggestion())),
                    onAccept = { accepted = true },
                    onDecline = { declined = true },
                    onEditSelection = { edited = true },
                )
            }
        }

        compose.onNodeWithText("Sugestão pronta").assertIsDisplayed()
        compose.onNodeWithText("Ajustar os dias desta semana?").assertIsDisplayed()
        compose.onNodeWithTag("replan-suppress").assertDoesNotExist()
        compose.onNodeWithTag("replan-accept").performScrollTo().performClick()
        compose.onNodeWithTag("replan-decline").performScrollTo().performClick()
        compose.onNodeWithTag("replan-edit-selection").performScrollTo().performClick()

        assertThat(accepted).isTrue()
        assertThat(declined).isTrue()
        assertThat(edited).isTrue()
    }

    @Test
    fun `failed step shows the reason above the sticky actions`() {
        compose.setContent {
            McTheme(darkTheme = true) {
                WeekDayPreferenceSheet(
                    plan = weekPlan(),
                    availabilityMinutes = availability,
                    today = today,
                    initialPreferences = currentWeekPreferences(weekPlan()),
                    onDismiss = {},
                    onSubmit = {},
                    step = ReplanFlowStep.Failed("O dia escolhido não cabe nesta semana."),
                )
            }
        }

        compose.onNodeWithTag("week-day-pref-flow-error").assertIsDisplayed()
        compose.onNodeWithText("O dia escolhido não cabe nesta semana.").assertIsDisplayed()
        compose.onNodeWithTag("week-day-pref-apply").assertIsDisplayed()
    }

    @Test
    fun `a bigger day warns that volume does not grow midweek`() {
        compose.setContent {
            McTheme(darkTheme = true) {
                WeekDayPreferenceSheet(
                    plan = weekPlan(withLongOnSunday = true),
                    availabilityMinutes = availability,
                    today = today,
                    initialPreferences = SessionDayPreferences(longRunDay = DayOfWeek.SUNDAY),
                    onDismiss = {},
                    onSubmit = {},
                )
            }
        }

        compose.onNodeWithTag("day-pref-long-SATURDAY").performScrollTo().performClick()
        compose.onNodeWithText(
            "Esse dia tem mais tempo, mas o app não aumenta o volume no meio da semana. " +
                "A preferência vale para a próxima.",
        ).performScrollTo().assertIsDisplayed()
    }

    private fun dayPreferenceSuggestion() = ReplanSuggestionUi(
        versionFrom = 1,
        versionTo = 2,
        trigger = ReplanTrigger.USER_REQUEST,
        causes = listOf(ReplanCause.DAY_PREFERENCE_CHANGED),
        headline = "Ajustar os dias desta semana?",
        body = "As próximas semanas já usam sua preferência. Posso reorganizar só os próximos dias desta.",
        changes = emptyList(),
        confidence = DataConfidence.MEDIUM,
    )

    private fun weekPlan(
        todayType: WorkoutType = WorkoutType.EASY,
        qualityCount: Int = 1,
        withQuality: Boolean = true,
        withLong: Boolean = true,
        withLongOnSunday: Boolean = false,
        longStatus: SessionStatus = SessionStatus.PLANNED,
    ): WeeklyPlan {
        val sessions = mutableListOf(
            PlannedSession(
                date = today,
                type = todayType,
                title = if (todayType == WorkoutType.QUALITY) "Tempo" else "Fácil e conversável",
                durationMin = 40,
                rationale = "Hoje.",
                ruleIds = listOf("R-PLAN-02"),
                evidenceIds = listOf("EV-DANIELS-2014"),
                status = SessionStatus.PLANNED,
            ),
        )
        if (withQuality) {
            sessions += PlannedSession(
                date = weekStart.plusDays(3),
                type = WorkoutType.QUALITY,
                title = "Tempo",
                durationMin = 30,
                rationale = "Forte.",
                ruleIds = listOf("R-PLAN-02"),
                evidenceIds = listOf("EV-DANIELS-2014"),
            )
        }
        if (withLong) {
            if (withLongOnSunday) {
                sessions += PlannedSession(
                    date = weekStart.plusDays(6),
                    type = WorkoutType.LONG,
                    title = "Longão",
                    durationMin = 40,
                    rationale = "Longa.",
                    ruleIds = listOf("R-PLAN-03"),
                    evidenceIds = listOf("EV-SEILER-2010"),
                    status = longStatus,
                    completionEvidence = if (longStatus == SessionStatus.DONE) {
                        CompletionEvidence.MANUAL
                    } else {
                        null
                    },
                )
            } else {
                sessions += PlannedSession(
                    date = weekStart.plusDays(5),
                    type = WorkoutType.LONG,
                    title = "Longão",
                    durationMin = 90,
                    rationale = "Longa.",
                    ruleIds = listOf("R-PLAN-03"),
                    evidenceIds = listOf("EV-SEILER-2010"),
                    status = longStatus,
                    completionEvidence = if (longStatus == SessionStatus.DONE) {
                        CompletionEvidence.MANUAL
                    } else {
                        null
                    },
                )
            }
        }
        if (!withLongOnSunday) {
            sessions += PlannedSession(
                date = weekStart.plusDays(6),
                type = WorkoutType.EASY,
                title = "Fácil e conversável",
                durationMin = 40,
                rationale = "Base.",
                ruleIds = listOf("R-PLAN-02"),
                evidenceIds = listOf("EV-SEILER-2010"),
            )
        }
        return WeeklyPlan(
            weekStart = weekStart,
            sessions = sessions.sortedBy { it.date },
            weeklyMinutes = sessions.sumOf { it.durationMin ?: 0 },
            longRunMinutes = if (withLong) 90 else null,
            qualityCount = qualityCount,
            rationale = "Semana original.",
            confidence = DataConfidence.MEDIUM,
            ruleIds = listOf("R-PLAN-02"),
            evidenceIds = listOf("EV-DANIELS-2014"),
        )
    }
}
