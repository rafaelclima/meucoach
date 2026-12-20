package com.meucoach.app.ui.tutorial

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.assertj.core.api.Assertions.assertThat
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class TutorialStoreTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Before
    fun clearPreferences() {
        context.getSharedPreferences(TutorialStore.PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
    }

    @Test
    fun `starts with the intro unseen`() {
        val store = TutorialStore(context)

        assertThat(store.isIntroDone()).isFalse()
        assertThat(store.isIntroUpdateAvailable()).isFalse()
    }

    @Test
    fun `marks the intro as done and persists it`() {
        val store = TutorialStore(context)
        store.markIntroDone()

        assertThat(store.isIntroDone()).isTrue()
        assertThat(store.introVersion()).isEqualTo(TutorialStore.CURRENT_INTRO_VERSION)
        assertThat(store.isIntroUpdateAvailable()).isFalse()
        assertThat(TutorialStore(context).isIntroDone()).isTrue()
    }

    @Test
    fun `legacy completed intro versions offer only a non-blocking update`() {
        listOf(1, 2, 3).forEach { version ->
            seedIntro(done = true, version = version)
            val store = TutorialStore(context)

            assertThat(store.isIntroDone()).isTrue()
            assertThat(store.introVersion()).isEqualTo(version)
            assertThat(store.isIntroUpdateAvailable()).isTrue()
        }
    }

    @Test
    fun `an unseen intro does not offer a version update`() {
        seedIntro(done = false, version = 2)
        val store = TutorialStore(context)

        assertThat(store.isIntroDone()).isFalse()
        assertThat(store.isIntroUpdateAvailable()).isFalse()
    }

    @Test
    fun `reset returns to the unseen current version`() {
        val store = TutorialStore(context)
        store.markIntroDone()

        store.reset()

        assertThat(store.isIntroDone()).isFalse()
        assertThat(store.introVersion()).isEqualTo(1)
        assertThat(store.isIntroUpdateAvailable()).isFalse()
    }

    @Test
    fun `welcome seen and tour position persist and clear on intro done`() {
        val store = TutorialStore(context)

        assertThat(store.isWelcomeSeen()).isFalse()
        assertThat(store.tourLastScene()).isEqualTo(0)
        assertThat(store.spotlightStep()).isNull()

        store.markWelcomeSeen()
        store.setTourLastScene(3)
        store.setSpotlightStep(1)

        val restored = TutorialStore(context)
        assertThat(restored.isWelcomeSeen()).isTrue()
        assertThat(restored.tourLastScene()).isEqualTo(3)
        assertThat(restored.spotlightStep()).isEqualTo(1)

        restored.markIntroDone()

        assertThat(restored.tourLastScene()).isEqualTo(0)
        assertThat(restored.spotlightStep()).isNull()
    }

    @Test
    fun `dismisses the checklist for seven days`() {
        val now = 1_000_000L
        val store = TutorialStore(context)

        store.dismissChecklist(nowMillis = now)

        assertThat(store.isChecklistDismissed(nowMillis = now + 1)).isTrue()
        assertThat(store.isChecklistDismissed(nowMillis = now + 7 * 24 * 60 * 60 * 1000L - 1)).isTrue()
    }

    @Test
    fun `reopens the checklist after the dismissal window`() {
        val now = 1_000_000L
        val store = TutorialStore(context)

        store.dismissChecklist(nowMillis = now)

        assertThat(store.isChecklistDismissed(nowMillis = now + 7 * 24 * 60 * 60 * 1000L + 1)).isFalse()
    }

    @Test
    fun `checklist starts only once for fresh profiles`() {
        val store = TutorialStore(context)

        assertThat(store.isChecklistStarted()).isFalse()

        store.startChecklist()

        assertThat(store.isChecklistStarted()).isTrue()
    }

    @Test
    fun `checklist completion is sticky`() {
        val store = TutorialStore(context)
        store.startChecklist()

        assertThat(store.isChecklistCompleted()).isFalse()

        store.markChecklistCompleted()

        assertThat(store.isChecklistCompleted()).isTrue()
        assertThat(TutorialStore(context).isChecklistCompleted()).isTrue()
    }

    @Test
    fun `reopen clears completion and dismissal but keeps the start`() {
        val store = TutorialStore(context)
        store.startChecklist()
        store.markChecklistCompleted()
        store.dismissChecklist()

        store.reopenChecklist()

        assertThat(store.isChecklistStarted()).isTrue()
        assertThat(store.isChecklistCompleted()).isFalse()
        assertThat(store.isChecklistDismissed()).isFalse()
        assertThat(store.isChecklistReopened()).isTrue()
    }

    @Test
    fun `manual reopen starts a checklist that was never seeded`() {
        val store = TutorialStore(context)

        assertThat(store.isChecklistStarted()).isFalse()

        store.reopenChecklist()

        assertThat(store.isChecklistStarted()).isTrue()
        assertThat(store.isChecklistCompleted()).isFalse()
        assertThat(store.isChecklistDismissed()).isFalse()
    }

    @Test
    fun `completion clears the replay flag`() {
        val store = TutorialStore(context)
        store.reopenChecklist()

        store.markChecklistCompleted()

        assertThat(store.isChecklistCompleted()).isTrue()
        assertThat(store.isChecklistReopened()).isFalse()
    }

    @Test
    fun `dismissal clears the replay flag`() {
        val store = TutorialStore(context)
        store.reopenChecklist()

        store.dismissChecklist(nowMillis = 1_000_000L)

        assertThat(store.isChecklistDismissed(nowMillis = 1_000_001L)).isTrue()
        assertThat(store.isChecklistReopened()).isFalse()
    }

    /** Writes the same keys older app versions used, before a versioned tutorial existed. */
    private fun seedIntro(done: Boolean, version: Int) {
        context.getSharedPreferences(TutorialStore.PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean("introDone", done)
            .putInt("introVersion", version)
            .commit()
    }
}
