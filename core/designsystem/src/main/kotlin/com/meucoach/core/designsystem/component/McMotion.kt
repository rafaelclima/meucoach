package com.meucoach.core.designsystem.component

import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import com.meucoach.core.designsystem.theme.McColors

/** `motion/fast` token (DESIGN_SYSTEM §9): chips, toggles and state color changes. */
internal const val MC_MOTION_FAST_MILLIS = 160

/**
 * Reads the system animator duration scale, mirroring `TourHeroRoute`/`McGauge`/
 * `McStarRating`. When animations are disabled (`ANIMATOR_DURATION_SCALE == 0`)
 * state changes snap instead of animating.
 */
@Composable
internal fun rememberReducedMotion(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
}

/**
 * Visible 2dp focus ring color: `borderStrong` in dark and `accentText` in light.
 * `borderStrong` in light is too faint on light surfaces; `accentText` in dark
 * is the lima fill itself.
 */
internal fun McColors.focusRingColor(): Color = if (isDark) borderStrong else accentText
