package com.meucoach.app.ui.profile

import android.Manifest
import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ApplicationProvider
import com.meucoach.app.reminder.ReminderNotifier
import com.meucoach.core.designsystem.theme.McTheme
import org.assertj.core.api.Assertions.assertThat
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class NotificationReminderCardTest {
    @get:Rule
    val compose = createComposeRule()

    private lateinit var app: Application
    private lateinit var manager: NotificationManager

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        manager = app.getSystemService(NotificationManager::class.java)
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        shadowOf(manager).setNotificationsEnabled(true)
    }

    @Test
    fun `reminders are enabled when permission is granted and app notifications are on`() {
        assertThat(remindersEnabled(app)).isTrue()
    }

    @Test
    fun `reminders are disabled when app notifications are off`() {
        shadowOf(manager).setNotificationsEnabled(false)

        assertThat(remindersEnabled(app)).isFalse()
    }

    @Test
    fun `reminders are disabled without the runtime permission`() {
        shadowOf(app).denyPermissions(Manifest.permission.POST_NOTIFICATIONS)

        assertThat(remindersEnabled(app)).isFalse()
    }

    @Test
    fun `reminders are disabled when the reminder channel is muted`() {
        manager.createNotificationChannel(
            NotificationChannel(
                ReminderNotifier.CHANNEL_ID,
                "Lembretes de treino",
                NotificationManager.IMPORTANCE_NONE,
            ),
        )

        assertThat(remindersEnabled(app)).isFalse()
    }

    @Test
    fun `an existing channel with normal importance keeps reminders enabled`() {
        manager.createNotificationChannel(
            NotificationChannel(
                ReminderNotifier.CHANNEL_ID,
                "Lembretes de treino",
                NotificationManager.IMPORTANCE_DEFAULT,
            ),
        )

        assertThat(remindersEnabled(app)).isTrue()
    }

    @Test
    fun `card shows the enabled state as a status pill and keeps settings available`() {
        compose.setContent {
            McTheme(darkTheme = true) { NotificationReminderCard() }
        }

        compose.onNodeWithTag("profile-reminders-enabled").assertIsDisplayed()
        compose.onNodeWithText("Lembretes ativados").assertIsDisplayed()
        compose.onNodeWithTag("profile-reminders-settings").assertIsDisplayed()
        compose.onNodeWithTag("profile-reminders-enable").assertDoesNotExist()
    }

    @Test
    fun `card offers activation when notifications are disabled`() {
        shadowOf(manager).setNotificationsEnabled(false)
        compose.setContent {
            McTheme(darkTheme = true) { NotificationReminderCard() }
        }

        compose.onNodeWithTag("profile-reminders-enable").assertIsDisplayed()
        compose.onNodeWithText("Ativar lembretes").assertIsDisplayed()
        compose.onNodeWithTag("profile-reminders-settings").assertIsDisplayed()
        compose.onNodeWithTag("profile-reminders-enabled").assertDoesNotExist()
    }

    @Test
    fun `card derives reminder times from the preferred training time`() {
        compose.setContent {
            McTheme(darkTheme = true) {
                NotificationReminderCard(preferredTrainingTimeMinutes = 4 * 60)
            }
        }

        compose.onNodeWithText(
            "Lembretes locais: um para o check-in às 03:30, outro para o treino às 03:45 " +
                "e um resumo da semana aos domingos. Sem cobrança.",
        ).assertIsDisplayed()
    }

    @Test
    fun `card derives evening reminder times from a 19h training time`() {
        compose.setContent {
            McTheme(darkTheme = true) {
                NotificationReminderCard(preferredTrainingTimeMinutes = 19 * 60)
            }
        }

        compose.onNodeWithText(
            "Lembretes locais: um para o check-in às 18:30, outro para o treino às 18:45 " +
                "e um resumo da semana aos domingos. Sem cobrança.",
        ).assertIsDisplayed()
    }

    @Test
    fun `card keeps the legacy reminder times without a preferred time`() {
        compose.setContent {
            McTheme(darkTheme = true) { NotificationReminderCard() }
        }

        compose.onNodeWithText(
            "Lembretes locais: um para o check-in às 18:00, outro para o treino às 07:00 " +
                "e um resumo da semana aos domingos. Sem cobrança.",
        ).assertIsDisplayed()
    }

    @Test
    fun `card offers activation when the reminder channel is muted`() {
        manager.createNotificationChannel(
            NotificationChannel(
                ReminderNotifier.CHANNEL_ID,
                "Lembretes de treino",
                NotificationManager.IMPORTANCE_NONE,
            ),
        )
        compose.setContent {
            McTheme(darkTheme = true) { NotificationReminderCard() }
        }

        compose.onNodeWithTag("profile-reminders-enable").assertIsDisplayed()
        compose.onNodeWithTag("profile-reminders-enabled").assertDoesNotExist()
    }
}
