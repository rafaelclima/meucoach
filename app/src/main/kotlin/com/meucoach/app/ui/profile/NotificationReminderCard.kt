package com.meucoach.app.ui.profile

import android.Manifest
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.meucoach.app.R
import com.meucoach.app.reminder.ReminderNotifier
import com.meucoach.app.reminder.ReminderTimes
import com.meucoach.core.designsystem.component.McCard
import com.meucoach.core.designsystem.component.McCardVariant
import com.meucoach.core.designsystem.component.McPill
import com.meucoach.core.designsystem.component.McSecondaryButton
import com.meucoach.core.designsystem.component.McTextButton
import com.meucoach.core.designsystem.theme.McTheme
import java.util.Locale

/**
 * Contextual notification priming. The app never asks for POST_NOTIFICATIONS on launch;
 * the system dialog only appears after the user chooses to enable reminders.
 */
@Composable
internal fun NotificationReminderCard(modifier: Modifier = Modifier, preferredTrainingTimeMinutes: Int? = null) {
    val context = LocalContext.current
    val colors = McTheme.colors
    val checkIn = ReminderTimes.checkIn(preferredTrainingTimeMinutes)
    val workout = ReminderTimes.workout(preferredTrainingTimeMinutes)
    val checkInTime = String.format(Locale.US, "%02d:%02d", checkIn.hour, checkIn.minute)
    val workoutTime = String.format(Locale.US, "%02d:%02d", workout.hour, workout.minute)
    var enabled by remember { mutableStateOf(remindersEnabled(context)) }
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) {
        enabled = remindersEnabled(context)
    }
    LifecycleResumeEffect(context) {
        // Re-read after returning from system settings, where the user may
        // have changed the app or channel notification switch.
        enabled = remindersEnabled(context)
        onPauseOrDispose { }
    }

    McCard(
        variant = McCardVariant.INSET,
        modifier = modifier.testTag("profile-notification-card"),
    ) {
        Text(
            text = stringResource(
                R.string.profile_reminders_body,
                checkInTime,
                workoutTime,
            ),
            style = MaterialTheme.typography.bodyMedium,
            color = colors.textSecondary,
        )
        Spacer(modifier = Modifier.height(12.dp))
        if (enabled) {
            McPill(
                text = stringResource(R.string.profile_reminders_enabled),
                containerColor = colors.accentSoft,
                contentColor = colors.textPrimary,
                modifier = Modifier.testTag("profile-reminders-enabled"),
            )
            Spacer(modifier = Modifier.height(4.dp))
        } else {
            McSecondaryButton(
                text = stringResource(R.string.profile_reminders_enable),
                onClick = {
                    val needsRuntimePermission =
                        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                            ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.POST_NOTIFICATIONS,
                            ) != PackageManager.PERMISSION_GRANTED
                    if (needsRuntimePermission) {
                        permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        openNotificationSettings(context)
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("profile-reminders-enable"),
            )
        }
        McTextButton(
            text = stringResource(R.string.profile_reminders_settings),
            onClick = { openNotificationSettings(context) },
            trailingArrow = false,
            contentColor = colors.textSecondary,
            modifier = Modifier.testTag("profile-reminders-settings"),
        )
    }
}

/**
 * Reminders are only truly enabled when the runtime permission is granted
 * (API 33+), notifications are not blocked for the app, and the reminder
 * channel is not muted. A channel that does not exist yet is not disabled:
 * the worker creates it on first use.
 */
internal fun remindersEnabled(context: Context): Boolean {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS,
        ) != PackageManager.PERMISSION_GRANTED
    ) {
        return false
    }
    if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) return false
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        val channel = context
            .getSystemService(NotificationManager::class.java)
            ?.getNotificationChannel(ReminderNotifier.CHANNEL_ID)
        if (channel != null && channel.importance == NotificationManager.IMPORTANCE_NONE) return false
    }
    return true
}

private fun openNotificationSettings(context: Context) {
    val settingsIntent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
        .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    val opened = runCatching { context.startActivity(settingsIntent) }.isSuccess
    if (opened) return
    val fallbackIntent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
        .setData(Uri.parse("package:${context.packageName}"))
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { context.startActivity(fallbackIntent) }
}
