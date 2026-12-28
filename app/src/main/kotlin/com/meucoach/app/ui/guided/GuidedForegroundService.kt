package com.meucoach.app.ui.guided

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.meucoach.app.MainActivity
import com.meucoach.app.R
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

/**
 * Keeps the guided-session timer alive with the screen off (ADR 0100 gate A3).
 *
 * The service reads no sensor, GPS or health data: it only holds the process
 * in the foreground so the player's ticker and haptic cues keep firing while
 * the user trains with the screen off. That is why the declared type is
 * `specialUse` (see the A3 note in ADR 0100) instead of `health`, which
 * requires health permissions and runtime prerequisites this timer does not
 * have.
 *
 * The persisted [com.meucoach.core.data.guided.GuidedSessionState] plus the
 * ViewModel are the source of truth, so the service returns
 * [START_NOT_STICKY] and never resurrects a clock on its own: after process
 * death the ViewModel restore path covers the gap (dead time never counts).
 * It is only ever started from the player UI in the foreground, never from
 * the background.
 */
class GuidedForegroundService : Service() {

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        ensureChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val title = intent?.getStringExtra(EXTRA_TITLE)?.takeIf { it.isNotBlank() } ?: DEFAULT_TITLE
        val text = intent?.getStringExtra(EXTRA_TEXT)?.takeIf { it.isNotBlank() } ?: DEFAULT_TEXT
        val notification = buildNotification(title, text)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
        return START_NOT_STICKY
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        stopSelf()
        super.onTaskRemoved(rootIntent)
    }

    private fun buildNotification(title: String, text: String): Notification =
        NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setOngoing(true)
            .setSilent(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(playerPendingIntent())
            .build()

    private fun playerPendingIntent(): PendingIntent {
        val intent = Intent(this, MainActivity::class.java).apply {
            action = Intent.ACTION_MAIN
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            this,
            NOTIFICATION_ID,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun ensureChannel() {
        val manager = getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ID,
                "Sessão guiada",
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = "Cronômetro da sessão guiada com a tela apagada."
                setShowBadge(false)
            },
        )
    }

    companion object {
        const val CHANNEL_ID = "meucoach-guided-session"
        const val NOTIFICATION_ID = 3_100

        private const val EXTRA_TITLE = "extraTitle"
        private const val EXTRA_TEXT = "extraText"
        private const val DEFAULT_TITLE = "Sessão guiada em andamento"
        private const val DEFAULT_TEXT = "Cronômetro da sessão guiada."

        fun start(context: Context, title: String, text: String) {
            ContextCompat.startForegroundService(context, intent(context, title, text))
        }

        /** Re-delivers the current step to the already-running service. */
        fun update(context: Context, title: String, text: String) {
            context.startService(intent(context, title, text))
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, GuidedForegroundService::class.java))
        }

        private fun intent(context: Context, title: String, text: String): Intent =
            Intent(context, GuidedForegroundService::class.java)
                .putExtra(EXTRA_TITLE, title)
                .putExtra(EXTRA_TEXT, text)
    }
}

/**
 * Foreground-service lifecycle of the guided player, as seen by the
 * ViewModel. Open class with an `@Inject` constructor (same shape as
 * `StoryNotifier`) so VM tests can subclass it with a counting fake.
 *
 * Start/update failures (e.g. a background start refused on Android 12+,
 * possible when a step turns with the screen off) degrade to a player
 * without the foreground keep-alive instead of crashing the ticker; the
 * persisted session stays the source of truth either way. Logs carry only
 * the failure class, never the notification title/text.
 */
open class GuidedForegroundController @Inject constructor(@ApplicationContext context: Context) {
    private val appContext = context.applicationContext

    open fun start(title: String, text: String) {
        runCatching { GuidedForegroundService.start(appContext, title, text) }
            .onFailure { error ->
                Log.w(TAG, "Serviço em foreground não iniciado: ${error.javaClass.simpleName}")
            }
    }

    open fun update(title: String, text: String) {
        runCatching { GuidedForegroundService.update(appContext, title, text) }
            .onFailure { error ->
                Log.w(TAG, "Notificação da sessão guiada não atualizada: ${error.javaClass.simpleName}")
            }
    }

    open fun stop() {
        GuidedForegroundService.stop(appContext)
    }

    companion object {
        const val TAG = "meucoach-guided"
    }
}
