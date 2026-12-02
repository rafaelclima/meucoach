package com.meucoach.app.story

import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import org.assertj.core.api.Assertions.assertThat
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class InstagramStoryShareTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val sticker = Uri.parse("content://com.meucoach.app.fileprovider/art/arte-4x5.png")

    @After
    fun resetOverride() {
        InstagramStoryShare.availabilityOverride = null
    }

    @Test
    fun `blank app id keeps the direct action unavailable`() {
        assertThat(InstagramStoryShare.isConfigured("")).isFalse()
        assertThat(InstagramStoryShare.createStickerIntent(context, sticker, appId = "")).isNull()
    }

    @Test
    fun `builds the stories sticker intent with the app id and file uri`() {
        installInstagram()

        val intent = checkNotNull(InstagramStoryShare.createStickerIntent(context, sticker, appId = "123456"))

        assertThat(intent.action).isEqualTo(InstagramStoryShare.ACTION_ADD_TO_STORY)
        assertThat(intent.`package`).isEqualTo(InstagramStoryShare.PACKAGE)
        assertThat(intent.type).isEqualTo("image/png")
        assertThat(intent.getStringExtra("source_application")).isEqualTo("123456")
        assertThat(intent.getParcelableExtra<Uri>("interactive_asset_uri")).isEqualTo(sticker)
        assertThat(intent.getStringExtra("top_background_color")).isEqualTo("#08090B")
        assertThat(intent.getStringExtra("bottom_background_color")).isEqualTo("#08090B")
        assertThat(intent.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION).isNotZero()
    }

    @Test
    fun `is available only when configured and instagram is installed`() {
        assertThat(InstagramStoryShare.isInstalled(context)).isFalse()
        assertThat(InstagramStoryShare.isAvailable(context)).isFalse()

        installInstagram()

        assertThat(InstagramStoryShare.isInstalled(context)).isTrue()
        assertThat(InstagramStoryShare.isAvailable(context)).isFalse()
        InstagramStoryShare.availabilityOverride = true
        assertThat(InstagramStoryShare.isAvailable(context)).isTrue()
    }

    private fun installInstagram() {
        val packageInfo = PackageInfo().apply { packageName = InstagramStoryShare.PACKAGE }
        Shadows.shadowOf(context.packageManager).addPackage(packageInfo)
    }
}
