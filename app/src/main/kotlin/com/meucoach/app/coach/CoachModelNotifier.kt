package com.meucoach.app.coach

import android.Manifest
import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.meucoach.app.MainActivity
import com.meucoach.app.R
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

/** Pure copy of the model download notification; testable without Android. */
object CoachModelNotification {
    const val PROGRESS_ID = 2_004
    const val RESULT_ID = 2_005
    const val COMPLETED = "Baixei e conferi o modelo do Coach offline. Ele já está pronto para usar."

    fun progress(bytes: Long, total: Long): String {
        if (total <= 0L) return "Preparando o download…"
        val percent = ((bytes.toFloat() / total).coerceIn(0f, 1f) * 100).toInt()
        return "$percent% · ${formatMegabytes(bytes)} de ${formatMegabytes(total)}"
    }

    fun failed(message: String): String = "$message Toque para abrir o Coach offline."
}

/**
 * Foreground notification of the model download and its result. Same
 * low-importance pattern as import/story: a 584 MB download never interrupts
 * the user, but Android keeps it alive with a visible progress notification.
 */
class CoachModelNotifier @Inject constructor(@ApplicationContext context: Context) {
    private val appContext = context.applicationContext

    fun ensureChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = appContext.getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ID,
                "Coach offline",
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = "Baixa o modelo do Coach para usar sem internet."
                setShowBadge(false)
            },
        )
    }

    fun buildProgress(bytes: Long, total: Long): Notification {
        ensureChannel()
        val percent = if (total <= 0L) 0 else ((bytes.toFloat() / total).coerceIn(0f, 1f) * 100).toInt()
        return NotificationCompat.Builder(appContext, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("Baixando o Coach offline")
            .setContentText(CoachModelNotification.progress(bytes, total))
            .setProgress(100, percent, false)
            .setOngoing(true)
            .setSilent(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openApp())
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    fun buildVerifying(): Notification {
        ensureChannel()
        return NotificationCompat.Builder(appContext, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("Conferindo o Coach offline")
            .setContentText("Validando o arquivo baixado…")
            .setProgress(100, 100, true)
            .setOngoing(true)
            .setSilent(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openApp())
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    fun notifyCompleted() {
        show(title = "Coach offline pronto", body = CoachModelNotification.COMPLETED)
    }

    fun notifyFailed(message: String) {
        show(title = "Não foi possível baixar o Coach offline", body = CoachModelNotification.failed(message))
    }

    fun cancelAll() {
        val manager = NotificationManagerCompat.from(appContext)
        manager.cancel(CoachModelNotification.PROGRESS_ID)
        manager.cancel(CoachModelNotification.RESULT_ID)
    }

    @SuppressLint("MissingPermission") // checked by canNotify() before posting.
    private fun show(title: String, body: String) {
        ensureChannel()
        if (!canNotify()) return
        val notification = NotificationCompat.Builder(appContext, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(openApp())
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setOnlyAlertOnce(true)
            .build()
        NotificationManagerCompat.from(appContext).notify(CoachModelNotification.RESULT_ID, notification)
    }

    private fun openApp(): PendingIntent {
        val intent = Intent(appContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            appContext,
            CoachModelNotification.RESULT_ID,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun canNotify(): Boolean = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
        appContext.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) ==
        PackageManager.PERMISSION_GRANTED

    companion object {
        const val CHANNEL_ID = "meucoach-coach-model"
    }
}

/** Decimal megabytes, matching the copy in the data screen. */
internal fun formatMegabytes(bytes: Long): String {
    val mb = bytes / 1_000_000.0
    return if (mb >= 100) "${mb.toInt()} MB" else String.format(java.util.Locale.US, "%.1f MB", mb)
}
