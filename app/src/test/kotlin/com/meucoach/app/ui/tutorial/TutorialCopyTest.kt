package com.meucoach.app.ui.tutorial

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.meucoach.app.R
import org.assertj.core.api.Assertions.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Guards the first-action copy against unmeasured durations (P1-20 BV-11).
 *
 * `PRODUCT.md` §6.1 keeps the check-in time as a manual UX goal, not a promise
 * shown to the user, and there is no local measurement for Health Connect.
 * The scene may describe the action; it may not promise "30 s" or "2 min".
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class TutorialCopyTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Test
    fun `first action copy has no fixed duration`() {
        FIRST_ACTION_STRINGS.forEach { id ->
            val text = context.getString(id)
            assertThat(FIXED_DURATION.containsMatchIn(text))
                .describedAs("%s = %s", context.resources.getResourceEntryName(id), text)
                .isFalse()
        }
    }

    @Test
    fun `first action starts with the check-in without a stopwatch`() {
        val title = context.getString(R.string.tutorial_scene_3_title)

        assertThat(title).contains("check-in")
        assertThat(title).doesNotContain("30")
        assertThat(context.getString(R.string.tutorial_scene_3_checkin_meta)).isEqualTo("Prontidão")
        assertThat(context.getString(R.string.tutorial_scene_3_import_meta)).isEqualTo("Histórico")
        assertThat(context.getString(R.string.tutorial_scene_3_health_meta)).isEqualTo("Opcional")
    }

    @Test
    fun `tour v4 copy has no fixed duration, jargon or long bodies`() {
        TOUR_V4_STRINGS.forEach { id ->
            val text = context.getString(id)
            val name = context.resources.getResourceEntryName(id)
            assertThat(FIXED_DURATION.containsMatchIn(text))
                .describedAs("%s has a fixed duration: %s", name, text)
                .isFalse()
            FORBIDDEN_JARGON.forEach { term ->
                assertThat(text.contains(term, ignoreCase = true))
                    .describedAs("%s contains forbidden term %s: %s", name, term, text)
                    .isFalse()
            }
        }
        TOUR_BODY_STRINGS.forEach { id ->
            val text = context.getString(id)
            assertThat(text.split(Regex("\\s+")).filter { it.isNotBlank() }.size)
                .describedAs("%s exceeds 30 words: %s", context.resources.getResourceEntryName(id), text)
                .isLessThanOrEqualTo(30)
        }
    }

    @Test
    fun `first import tip does not promise sections every file lacks`() {
        val body = context.getString(R.string.tour_tip_first_import_body)

        assertThat(body).contains("Abra a corrida")
        assertThat(body).contains("quando houver")
        assertThat(body).doesNotContain("trechos")
        assertThat(body).doesNotContain("zonas")
        assertThat(body).doesNotContain("planejado × executado")
    }

    @Test
    fun `guide coach chapter carries the same who-decides copy as the tour`() {
        assertThat(context.getString(R.string.guide_coach_body))
            .isEqualTo(context.getString(R.string.tour_scene_4_body))
    }

    @Test
    fun `tour v4 privacy copy keeps the ai exception explicit`() {
        assertThat(context.getString(R.string.tour_scene_4_body))
            .contains("nunca escolhe")
        assertThat(context.getString(R.string.tour_scene_4_body))
            .doesNotContain("nada é enviado")
    }

    private companion object {
        val FIXED_DURATION = Regex("""\b\d+\s*(s|seg|segundos?|min|minutos?)\b""", RegexOption.IGNORE_CASE)
        val FORBIDDEN_JARGON = listOf("TRIMP", "ACWR", "VDOT", "LTHR", "taper", "qualidade", "motor", "R-", "EV-")
        val TOUR_V4_STRINGS = listOf(
            R.string.tour_welcome_title,
            R.string.tour_welcome_body,
            R.string.tour_scene_3_title,
            R.string.tour_scene_3_body,
            R.string.tour_scene_3_today,
            R.string.tour_scene_3_runs,
            R.string.tour_scene_3_coach,
            R.string.tour_scene_3_trends,
            R.string.tour_scene_3_health,
            R.string.tour_scene_3_profile_note,
            R.string.tour_scene_4_title,
            R.string.tour_scene_4_body,
            R.string.tour_scene_4_step_1_title,
            R.string.tour_scene_4_step_1_body,
            R.string.tour_scene_4_step_2_title,
            R.string.tour_scene_4_step_2_body,
            R.string.tour_scene_2_start_body,
            R.string.tour_spotlight_readiness_body,
            R.string.tour_spotlight_workout_body,
            R.string.tour_spotlight_plan_body,
            R.string.tour_spotlight_tabs_body,
            R.string.tour_spotlight_readiness_title,
            R.string.tour_spotlight_workout_title,
            R.string.tour_spotlight_plan_title,
            R.string.tour_spotlight_tabs_title,
            R.string.tour_spotlight_readiness_start_body,
            R.string.tour_spotlight_workout_start_body,
            R.string.tour_spotlight_skip_all,
            R.string.tour_spotlight_tabs_cta,
            R.string.tour_tip_first_import_title,
            R.string.tour_tip_run_detail_story_title,
            R.string.tour_tip_health_connected_title,
            R.string.tour_tip_coach_first_open_title,
            R.string.tour_tip_calibration_hint_title,
            R.string.tour_tip_first_import_body,
            R.string.tour_tip_run_detail_story_body,
            R.string.tour_tip_health_connected_body,
            R.string.tour_tip_coach_first_open_body,
            R.string.tour_tip_calibration_hint_body,
        )
        val TOUR_BODY_STRINGS = listOf(
            R.string.tour_welcome_body,
            R.string.tour_scene_3_body,
            R.string.tour_scene_4_body,
            R.string.tour_spotlight_readiness_body,
            R.string.tour_spotlight_workout_body,
            R.string.tour_spotlight_plan_body,
            R.string.tour_spotlight_tabs_body,
            R.string.tour_spotlight_readiness_start_body,
            R.string.tour_spotlight_workout_start_body,
        )
        val FIRST_ACTION_STRINGS = listOf(
            R.string.tutorial_scene_3_title,
            R.string.tutorial_scene_3_body,
            R.string.tutorial_scene_3_checkin_meta,
            R.string.tutorial_scene_3_import_meta,
            R.string.tutorial_scene_3_health_meta,
            R.string.tutorial_scene_3_cta_checkin,
            R.string.tutorial_scene_3_cta_import,
            R.string.tutorial_scene_3_cta_health,
            R.string.tutorial_scene_3_footer,
        )
    }
}
