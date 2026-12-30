package com.meucoach.app.coach

import android.content.Context
import android.content.SharedPreferences
import org.assertj.core.api.Assertions.assertThat
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class CoachLivreRoutingStoreTest {
    private lateinit var context: Context
    private lateinit var prefs: SharedPreferences

    @Before
    fun setUp() {
        context = RuntimeEnvironment.getApplication()
        prefs = context.getSharedPreferences(SharedPreferencesCoachLivreRoutingStore.PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().clear().commit()
    }

    @Test
    fun `default preference is local without writing preference values`() {
        val store = SharedPreferencesCoachLivreRoutingStore(context)

        assertThat(store.current()).isEqualTo(CoachLivreRoutingPreference.LOCAL)
        assertThat(store.preference.value).isEqualTo(CoachLivreRoutingPreference.LOCAL)
        assertThat(prefs.all).isEmpty()
    }

    @Test
    fun `round trip persists both directions and exposes reactive state`() {
        val store = SharedPreferencesCoachLivreRoutingStore(context)

        store.set(CoachLivreRoutingPreference.AUTO)

        assertThat(store.current()).isEqualTo(CoachLivreRoutingPreference.AUTO)
        assertThat(store.preference.value).isEqualTo(CoachLivreRoutingPreference.AUTO)
        val reopened = SharedPreferencesCoachLivreRoutingStore(context)
        assertThat(reopened.current()).isEqualTo(CoachLivreRoutingPreference.AUTO)
        assertThat(reopened.preference.value).isEqualTo(CoachLivreRoutingPreference.AUTO)

        reopened.set(CoachLivreRoutingPreference.LOCAL)

        assertThat(SharedPreferencesCoachLivreRoutingStore(context).current())
            .isEqualTo(CoachLivreRoutingPreference.LOCAL)
        assertThat(prefs.getInt(SharedPreferencesCoachLivreRoutingStore.KEY_VERSION, -1))
            .isEqualTo(SharedPreferencesCoachLivreRoutingStore.CURRENT_VERSION)
        assertThat(prefs.getString(SharedPreferencesCoachLivreRoutingStore.KEY_PREFERENCE, null))
            .isEqualTo("local")
    }

    @Test
    fun `reset clears prefs and returns reactive preference to local`() {
        val store = SharedPreferencesCoachLivreRoutingStore(context)
        store.set(CoachLivreRoutingPreference.AUTO)

        store.reset()

        assertThat(store.current()).isEqualTo(CoachLivreRoutingPreference.LOCAL)
        assertThat(store.preference.value).isEqualTo(CoachLivreRoutingPreference.LOCAL)
        assertThat(prefs.all).isEmpty()
        assertThat(SharedPreferencesCoachLivreRoutingStore(context).current())
            .isEqualTo(CoachLivreRoutingPreference.LOCAL)
    }

    @Test
    fun `unknown value and corrupt value types fall back to local`() {
        prefs.edit()
            .putInt(SharedPreferencesCoachLivreRoutingStore.KEY_VERSION, 1)
            .putString(SharedPreferencesCoachLivreRoutingStore.KEY_PREFERENCE, "cloud")
            .commit()
        assertThat(store().current()).isEqualTo(CoachLivreRoutingPreference.LOCAL)
        assertThat(store().preference.value).isEqualTo(CoachLivreRoutingPreference.LOCAL)

        prefs.edit()
            .putInt(SharedPreferencesCoachLivreRoutingStore.KEY_VERSION, 1)
            .putInt(SharedPreferencesCoachLivreRoutingStore.KEY_PREFERENCE, 7)
            .commit()
        assertThat(store().current()).isEqualTo(CoachLivreRoutingPreference.LOCAL)

        prefs.edit()
            .putString(SharedPreferencesCoachLivreRoutingStore.KEY_VERSION, "1")
            .putString(SharedPreferencesCoachLivreRoutingStore.KEY_PREFERENCE, "auto")
            .commit()
        assertThat(store().current()).isEqualTo(CoachLivreRoutingPreference.LOCAL)
    }

    @Test
    fun `version mismatch falls back to local until the store rewrites the versioned value`() {
        prefs.edit()
            .putInt(SharedPreferencesCoachLivreRoutingStore.KEY_VERSION, 2)
            .putString(SharedPreferencesCoachLivreRoutingStore.KEY_PREFERENCE, "auto")
            .commit()

        val store = store()

        assertThat(store.current()).isEqualTo(CoachLivreRoutingPreference.LOCAL)
        assertThat(store.preference.value).isEqualTo(CoachLivreRoutingPreference.LOCAL)
        store.set(CoachLivreRoutingPreference.AUTO)
        assertThat(prefs.getInt(SharedPreferencesCoachLivreRoutingStore.KEY_VERSION, -1))
            .isEqualTo(SharedPreferencesCoachLivreRoutingStore.CURRENT_VERSION)
        assertThat(prefs.getString(SharedPreferencesCoachLivreRoutingStore.KEY_PREFERENCE, null))
            .isEqualTo("auto")
        assertThat(store.current()).isEqualTo(CoachLivreRoutingPreference.AUTO)
    }

    @Test
    fun `unversioned legacy value is ignored as local`() {
        prefs.edit().putString(SharedPreferencesCoachLivreRoutingStore.KEY_PREFERENCE, "auto").commit()

        assertThat(store().current()).isEqualTo(CoachLivreRoutingPreference.LOCAL)
    }

    @Test
    fun `store writes only its named preference entry and never touches app files`() {
        val filesBefore = context.filesDir.listFiles()?.map(File::getName)?.toSet().orEmpty()
        val databasesBefore = File(context.applicationInfo.dataDir, "databases").listFiles()
            ?.map(File::getName)
            ?.toSet()
            .orEmpty()
        val store = SharedPreferencesCoachLivreRoutingStore(context)

        store.set(CoachLivreRoutingPreference.AUTO)

        assertThat(context.filesDir.listFiles()?.map(File::getName)?.toSet().orEmpty())
            .isEqualTo(filesBefore)
        assertThat(
            File(context.applicationInfo.dataDir, "databases").listFiles()?.map(File::getName)?.toSet().orEmpty(),
        ).isEqualTo(databasesBefore)
        assertThat(prefs.all.keys).containsExactlyInAnyOrder(
            SharedPreferencesCoachLivreRoutingStore.KEY_VERSION,
            SharedPreferencesCoachLivreRoutingStore.KEY_PREFERENCE,
        )
        assertThat(store.toString()).doesNotContain("auto")
    }

    private fun store(): SharedPreferencesCoachLivreRoutingStore = SharedPreferencesCoachLivreRoutingStore(context)
}
