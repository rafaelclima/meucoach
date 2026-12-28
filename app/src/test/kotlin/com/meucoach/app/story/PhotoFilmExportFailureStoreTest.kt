package com.meucoach.app.story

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
class PhotoFilmExportFailureStoreTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private lateinit var store: PhotoFilmExportFailureStore

    @Before
    fun setUp() {
        store = PhotoFilmExportFailureStore(context)
        store.clearAll()
    }

    @Test
    fun `keeps the failure message until the next export clears it`() {
        store.saveFailure("activity-1", "Encoder sem buffer de entrada.")

        assertThat(store.messageFor("activity-1")).isEqualTo("Encoder sem buffer de entrada.")
        assertThat(store.isStale("activity-1")).isFalse()

        store.clear("activity-1")
        assertThat(store.messageFor("activity-1")).isNull()
    }

    @Test
    fun `stores stale separately from failures and replaces the previous kind`() {
        store.saveFailure("activity-1", "Falha")
        store.saveStale("activity-1")

        assertThat(store.messageFor("activity-1")).isNull()
        assertThat(store.isStale("activity-1")).isTrue()

        store.saveFailure("activity-1", "Falha 2")
        assertThat(store.isStale("activity-1")).isFalse()
        assertThat(store.messageFor("activity-1")).isEqualTo("Falha 2")
    }

    @Test
    fun `isolates entries per activity and clears all on reset`() {
        store.saveFailure("activity-1", "Falha A")
        store.saveStale("activity-2")

        assertThat(store.messageFor("activity-2")).isNull()
        assertThat(store.isStale("activity-1")).isFalse()

        store.clearAll()
        assertThat(store.messageFor("activity-1")).isNull()
        assertThat(store.isStale("activity-2")).isFalse()
    }
}
