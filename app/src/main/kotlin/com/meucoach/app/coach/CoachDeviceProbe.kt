package com.meucoach.app.coach

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/** Raw device numbers the tier decision and the settings screen both read. */
data class CoachDeviceBudget(
    val totalRamBytes: Long,
    val freeStorageBytes: Long,
    val isArm64: Boolean,
    val isLowRamDevice: Boolean,
) {
    fun supports(model: CoachModel): Boolean = isArm64 && !isLowRamDevice &&
        totalRamBytes >= model.minRamBytes &&
        freeStorageBytes >= model.requiredFreeBytes

    /** Pt-BR explanation for the `Unavailable` state; null when supported. */
    fun unsupportedReason(model: CoachModel): String? = when {
        isLowRamDevice -> "Este aparelho é de baixa memória."

        !isArm64 -> "O Coach offline só funciona em aparelhos arm64."

        totalRamBytes < model.minRamBytes ->
            "Este aparelho tem menos de ${model.minRamBytes / 1_000_000_000L} GB de RAM."

        freeStorageBytes < model.requiredFreeBytes ->
            "Faltam ${formatMegabytes(model.requiredFreeBytes - freeStorageBytes)} livres."

        else -> null
    }
}

/** Boundary used by the settings screen so its tests do not depend on real RAM/storage. */
interface CoachDeviceBudgetSource {
    fun evaluate(): CoachDeviceBudget
}

@Singleton
class CoachDeviceProbe @Inject constructor(@ApplicationContext context: Context) : CoachDeviceBudgetSource {
    private val appContext = context.applicationContext

    override fun evaluate(): CoachDeviceBudget {
        val activityManager = requireNotNull(appContext.getSystemService(ActivityManager::class.java)) {
            "ActivityManager indisponível"
        }
        val memory = ActivityManager.MemoryInfo().also { activityManager.getMemoryInfo(it) }
        return CoachDeviceBudget(
            totalRamBytes = memory.totalMem,
            freeStorageBytes = appContext.filesDir.usableSpace,
            isArm64 = Build.SUPPORTED_ABIS.any { it == "arm64-v8a" },
            isLowRamDevice = activityManager.isLowRamDevice,
        )
    }
}
