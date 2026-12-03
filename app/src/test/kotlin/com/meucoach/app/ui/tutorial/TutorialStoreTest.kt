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
        assertThat(TutorialStore(context).isIntroDone()).isFalse()
    }

    @Test
    fun `marks the intro as done and persists it`() {
        val store = TutorialStore(context)
        store.markIntroDone()

        assertThat(store.isIntroDone()).isTrue()
        assertThat(store.introVersion()).isEqualTo(TutorialStore.CURRENT_INTRO_VERSION)
        assertThat(TutorialStore(context).isIntroDone()).isTrue()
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
}
