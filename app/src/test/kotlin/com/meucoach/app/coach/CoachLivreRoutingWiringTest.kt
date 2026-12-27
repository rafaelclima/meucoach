package com.meucoach.app.coach

import android.content.Context
import org.assertj.core.api.Assertions.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class CoachLivreRoutingWiringTest {

    @Test
    fun `default routing wiring is local and cloud activation starts disabled`() {
        val context = RuntimeEnvironment.getApplication()
        context.getSharedPreferences(SharedPreferencesCoachLivreRoutingStore.PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()

        val store = com.meucoach.app.di.CoachModule.provideCoachLivreRoutingStore(context)
        val activation = com.meucoach.app.di.CoachModule.provideCoachLivreCloudActivation()

        assertThat(store.current()).isEqualTo(CoachLivreRoutingPreference.LOCAL)
        assertThat(store.preference.value).isEqualTo(CoachLivreRoutingPreference.LOCAL)
        assertThat(activation.isActivated()).isFalse()
    }
}
