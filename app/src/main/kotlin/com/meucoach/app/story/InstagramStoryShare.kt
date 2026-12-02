package com.meucoach.app.story

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.meucoach.app.BuildConfig

/**
 * Direct hand-off to the Instagram Stories composer (ADR 0076).
 *
 * The transparent card is sent as a **sticker** (`interactive_asset_uri`) with
 * a dark brand background; the user can swap the background for a photo inside
 * Instagram. The intent contract requires a Facebook App ID (`source_application`)
 * since January 2023, so the action stays hidden when
 * [BuildConfig.INSTAGRAM_APP_ID] is empty. The URI must be a content URI from
 * our FileProvider with a read grant; the generic Android share remains the
 * fallback.
 */
object InstagramStoryShare {
    const val PACKAGE = "com.instagram.android"
    const val ACTION_ADD_TO_STORY = "com.instagram.share.ADD_TO_STORY"

    private const val EXTRA_SOURCE_APPLICATION = "source_application"
    private const val EXTRA_INTERACTIVE_ASSET = "interactive_asset_uri"
    private const val EXTRA_TOP_COLOR = "top_background_color"
    private const val EXTRA_BOTTOM_COLOR = "bottom_background_color"

    /** Brand dark, used while the user has not picked a photo in Instagram. */
    const val BACKGROUND_TOP_COLOR = "#08090B"
    const val BACKGROUND_BOTTOM_COLOR = "#08090B"

    /** Test seam for Compose screenshots; production leaves it null. */
    @Volatile
    internal var availabilityOverride: Boolean? = null

    fun isConfigured(appId: String = BuildConfig.INSTAGRAM_APP_ID): Boolean = appId.isNotBlank()

    fun isInstalled(context: Context): Boolean = runCatching {
        @Suppress("DEPRECATION")
        context.packageManager.getPackageInfo(PACKAGE, 0)
    }.isSuccess

    fun isAvailable(context: Context): Boolean = availabilityOverride ?: (isConfigured() && isInstalled(context))

    fun createStickerIntent(context: Context, stickerUri: Uri, appId: String = BuildConfig.INSTAGRAM_APP_ID): Intent? {
        if (!isConfigured(appId) || !isInstalled(context)) return null
        return Intent(ACTION_ADD_TO_STORY).apply {
            setPackage(PACKAGE)
            type = "image/png"
            putExtra(EXTRA_SOURCE_APPLICATION, appId)
            putExtra(EXTRA_INTERACTIVE_ASSET, stickerUri)
            putExtra(EXTRA_TOP_COLOR, BACKGROUND_TOP_COLOR)
            putExtra(EXTRA_BOTTOM_COLOR, BACKGROUND_BOTTOM_COLOR)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    /** Explicit grant for the sticker URI; the intent flag covers most devices. */
    fun grantRead(context: Context, stickerUri: Uri) {
        context.grantUriPermission(PACKAGE, stickerUri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
}
