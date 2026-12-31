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
class CoachLivreCloudConsentStoreTest {
    private lateinit var context: Context
    private lateinit var prefs: SharedPreferences

    @Before
    fun setUp() {
        context = RuntimeEnvironment.getApplication()
        prefs = context.getSharedPreferences(
            SharedPreferencesCoachLivreCloudConsentStore.PREFS_NAME,
            Context.MODE_PRIVATE,
        )
        prefs.edit().clear().commit()
    }

    @Test
    fun `default consent is not activated and writes nothing`() {
        val store = store()

        assertThat(store.isActivated()).isFalse()
        assertThat(store.activated.value).isFalse()
        assertThat(prefs.all).isEmpty()
    }

    @Test
    fun `explicit acceptance round trips versions and reactive state`() {
        val store = store()

        store.accept()

        assertThat(store.isActivated()).isTrue()
        assertThat(store.activated.value).isTrue()
        assertThat(prefs.getInt(SharedPreferencesCoachLivreCloudConsentStore.KEY_STORE_VERSION, -1))
            .isEqualTo(SharedPreferencesCoachLivreCloudConsentStore.CURRENT_STORE_VERSION)
        assertThat(prefs.getInt(SharedPreferencesCoachLivreCloudConsentStore.KEY_ACCEPTED_TEXT_VERSION, -1))
            .isEqualTo(CoachLivreCloudConsent.CURRENT_VERSION)
        assertThat(prefs.getBoolean(SharedPreferencesCoachLivreCloudConsentStore.KEY_ACTIVATED, false))
            .isTrue()

        val reopened = store()
        assertThat(reopened.isActivated()).isTrue()
        assertThat(reopened.activated.value).isTrue()
    }

    @Test
    fun `revoking clears activation blocks calls and reopens off`() {
        val store = store()
        store.accept()
        val activation = CoachLivreCloudConsentActivation(store)
        assertThat(activation.isActivated()).isTrue()

        store.revoke()

        assertThat(store.isActivated()).isFalse()
        assertThat(store.activated.value).isFalse()
        assertThat(activation.isActivated()).isFalse()
        assertThat(prefs.all).isEmpty()
        assertThat(store().isActivated()).isFalse()
    }

    @Test
    fun `missing divergent or corrupt values fall back to not activated`() {
        assertCorrupt {
            it.putInt(SharedPreferencesCoachLivreCloudConsentStore.KEY_STORE_VERSION, 1)
                .putInt(SharedPreferencesCoachLivreCloudConsentStore.KEY_ACCEPTED_TEXT_VERSION, 1)
        } // missing activated flag
        assertCorrupt {
            it.putInt(SharedPreferencesCoachLivreCloudConsentStore.KEY_STORE_VERSION, 1)
                .putInt(SharedPreferencesCoachLivreCloudConsentStore.KEY_ACCEPTED_TEXT_VERSION, 1)
                .putString(SharedPreferencesCoachLivreCloudConsentStore.KEY_ACTIVATED, "true")
        } // corrupt type
        assertCorrupt {
            it.putInt(SharedPreferencesCoachLivreCloudConsentStore.KEY_STORE_VERSION, 2)
                .putInt(SharedPreferencesCoachLivreCloudConsentStore.KEY_ACCEPTED_TEXT_VERSION, 1)
                .putBoolean(SharedPreferencesCoachLivreCloudConsentStore.KEY_ACTIVATED, true)
        } // store version mismatch
        assertCorrupt {
            it.putInt(SharedPreferencesCoachLivreCloudConsentStore.KEY_STORE_VERSION, 1)
                .putInt(SharedPreferencesCoachLivreCloudConsentStore.KEY_ACCEPTED_TEXT_VERSION, 1)
                .putBoolean(SharedPreferencesCoachLivreCloudConsentStore.KEY_ACTIVATED, true)
        } // old text version (v1) mismatch asks again under v2
        assertCorrupt {
            it.putString(SharedPreferencesCoachLivreCloudConsentStore.KEY_STORE_VERSION, "1")
                .putInt(SharedPreferencesCoachLivreCloudConsentStore.KEY_ACCEPTED_TEXT_VERSION, 1)
                .putBoolean(SharedPreferencesCoachLivreCloudConsentStore.KEY_ACTIVATED, true)
        } // corrupt store version type
        assertCorrupt {
            it.putInt(SharedPreferencesCoachLivreCloudConsentStore.KEY_STORE_VERSION, 1)
                .putBoolean(SharedPreferencesCoachLivreCloudConsentStore.KEY_ACTIVATED, true)
        } // missing accepted text version
        assertCorrupt {
            it.putInt(SharedPreferencesCoachLivreCloudConsentStore.KEY_STORE_VERSION, 1)
                .putInt(SharedPreferencesCoachLivreCloudConsentStore.KEY_ACCEPTED_TEXT_VERSION, 1)
                .putBoolean(SharedPreferencesCoachLivreCloudConsentStore.KEY_ACTIVATED, false)
                .putString("extraUnknown", "cloud")
        } // explicit false/unknown extra never activates
    }

    @Test
    fun `store writes only named preference keys and logs no payload`() {
        val filesBefore = context.filesDir.listFiles()?.map(File::getName)?.toSet().orEmpty()
        val databasesBefore = File(context.applicationInfo.dataDir, "databases").listFiles()
            ?.map(File::getName)
            ?.toSet()
            .orEmpty()
        val store = store()

        store.accept()

        assertThat(context.filesDir.listFiles()?.map(File::getName)?.toSet().orEmpty())
            .isEqualTo(filesBefore)
        assertThat(
            File(context.applicationInfo.dataDir, "databases").listFiles()?.map(File::getName)?.toSet().orEmpty(),
        )
            .isEqualTo(databasesBefore)
        assertThat(prefs.all.keys).containsExactlyInAnyOrder(
            SharedPreferencesCoachLivreCloudConsentStore.KEY_STORE_VERSION,
            SharedPreferencesCoachLivreCloudConsentStore.KEY_ACCEPTED_TEXT_VERSION,
            SharedPreferencesCoachLivreCloudConsentStore.KEY_ACTIVATED,
        )
        assertThat(store.toString()).doesNotContain("DeepSeek", "true", "activated")
        assertThat(prefs.all.values.joinToString(" ")).doesNotContain("DeepSeek", "conversa")
    }

    @Test
    fun `consent text declares what leaves destination retention local mode and separate consent`() {
        val text = CoachLivreCloudConsent.FULL_TEXT

        assertThat(text).contains("pergunta")
        assertThat(text).contains("conversa")
        assertThat(text).contains("respostas")
        assertThat(text).contains("contexto do dia sem seu nome")
        assertThat(text).contains("15 ferramentas de leitura")
        assertThat(text).contains("DeepSeek, pelo servidor do Coach")
        assertThat(text).contains("retenção")
        assertThat(text).contains("desconhecidos")
        assertThat(text).contains("Preferir no aparelho, nada é enviado")
        assertThat(text).contains("até você apagar")
        assertThat(text).contains("cards determinísticos")
        assertThat(text).contains("revogar")
        assertThat(text).contains("bloqueadas")
        assertThat(text).contains("não é o antigo consentimento v4")
        assertThat(text).contains("não substitui a licença")
        assertThat(text).contains("Versão do aviso: ${CoachLivreCloudConsent.CURRENT_VERSION}")
    }

    private fun assertCorrupt(configure: (SharedPreferences.Editor) -> Unit) {
        prefs.edit().clear().commit()
        prefs.edit().also(configure).commit()
        val store = store()
        assertThat(store.isActivated()).isFalse()
        assertThat(store.activated.value).isFalse()
    }

    private fun store(): SharedPreferencesCoachLivreCloudConsentStore =
        SharedPreferencesCoachLivreCloudConsentStore(context)
}
