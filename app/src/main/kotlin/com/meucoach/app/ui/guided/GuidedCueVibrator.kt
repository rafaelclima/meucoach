package com.meucoach.app.ui.guided

import android.content.Context
import android.os.VibrationEffect
import android.os.VibratorManager
import android.util.Log
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

/**
 * Haptic cue of the guided player (ADR 0100 §2.3, gate A3 slice): one short
 * pulse on each step turn and on finish, only when the user enabled
 * `cuesEnabled`. No sound/TTS in this slice — haptic only.
 *
 * Open class with an `@Inject` constructor (same shape as `StoryNotifier`)
 * so the ViewModel tests can subclass it with a counting fake instead of
 * depending on `ShadowVibrator`.
 */
open class GuidedCueVibrator @Inject constructor(@ApplicationContext context: Context) {
    private val appContext = context.applicationContext

    open fun pulse() {
        try {
            val manager = appContext.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            val vibrator = manager?.defaultVibrator ?: return
            vibrator.vibrate(
                VibrationEffect.createOneShot(PULSE_DURATION_MS, VibrationEffect.DEFAULT_AMPLITUDE),
            )
        } catch (error: SecurityException) {
            Log.w(TAG, "Cue tátil indisponível: ${error.javaClass.simpleName}")
        }
    }

    companion object {
        const val TAG = "meucoach-guided-cue"
        const val PULSE_DURATION_MS = 200L
    }
}
