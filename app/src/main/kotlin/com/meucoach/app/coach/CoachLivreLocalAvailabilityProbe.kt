package com.meucoach.app.coach

import android.util.Log
import kotlinx.coroutines.CancellationException

/**
 * Typed conservative answer of the local availability probe (CP-05a, ADR 0099
 * DP-11): only [AVAILABLE] permits the cloud→local fallback. Unknown or absent
 * is treated as unavailable so the router never starts a doomed local
 * inference (no model, read failure, disabled switch).
 */
enum class CoachLivreLocalAvailability {
    AVAILABLE,
    MODEL_ABSENT,
    DISABLED,
    UNKNOWN,
    ;

    val available: Boolean get() = this == AVAILABLE
}

/**
 * Named probe behind the router's fallback decision. Implementations only read
 * metadata: no session, no warm-up, no inference and no network.
 */
fun interface CoachLivreLocalAvailabilityProbe {
    suspend fun check(): CoachLivreLocalAvailability
}

/**
 * Reads [CoachModelStore.installed] and [CoachLocalSettings.isEnabled] without
 * opening the LiteRT backend or starting warm-up/inference. File paths, hashes
 * and secrets are never logged; read failures become [CoachLivreLocalAvailability.UNKNOWN].
 */
class CoachModelLocalAvailabilityProbe(
    private val modelStore: CoachModelStore,
    private val localSettings: CoachLocalSettings,
) : CoachLivreLocalAvailabilityProbe {
    override suspend fun check(): CoachLivreLocalAvailability {
        val enabled = try {
            localSettings.isEnabled()
        } catch (error: Exception) {
            Log.w(TAG, "livre probe error=${error.javaClass.simpleName}")
            return CoachLivreLocalAvailability.UNKNOWN
        }
        if (!enabled) return CoachLivreLocalAvailability.DISABLED
        val installed = try {
            modelStore.installed()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            Log.w(TAG, "livre probe error=${error.javaClass.simpleName}")
            return CoachLivreLocalAvailability.UNKNOWN
        }
        return if (installed != null) {
            CoachLivreLocalAvailability.AVAILABLE
        } else {
            CoachLivreLocalAvailability.MODEL_ABSENT
        }
    }

    private companion object {
        const val TAG = "MeuCoachCoachLivre"
    }
}

/**
 * DP-16 cloud activation consent seam (CP-05b plugs the versioned in-app
 * opt-in store). Until then AUTO without explicit activation behaves as LOCAL
 * and never constructs the cloud client (ADR 0099 §2.3/§2.5).
 */
fun interface CoachLivreCloudActivation {
    fun isActivated(): Boolean

    companion object {
        val Disabled: CoachLivreCloudActivation = CoachLivreCloudActivation { false }
    }
}
