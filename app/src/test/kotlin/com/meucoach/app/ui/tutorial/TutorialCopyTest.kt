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

    private companion object {
        val FIXED_DURATION = Regex("""\b\d+\s*(s|seg|segundos?|min|minutos?)\b""", RegexOption.IGNORE_CASE)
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
