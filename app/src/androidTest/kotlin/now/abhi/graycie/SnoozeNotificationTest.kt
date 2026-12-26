package now.abhi.graycie

import android.app.Notification
import android.app.NotificationManager
import android.os.Build
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SnoozeNotificationTest {
    @Test fun recoveryChannelIsActiveRatherThanSilent() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        SnoozeNotificationManager(context)

        val channel = context.getSystemService(NotificationManager::class.java)
            .getNotificationChannel(SnoozeNotificationManager.CHANNEL_ID)

        assertEquals(NotificationManager.IMPORTANCE_DEFAULT, channel.importance)
    }

    @Test fun resumeUsesExplicitPrivateReceiverRatherThanMainActivity() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val intent = SnoozeNotificationManager.resumeIntent(context)

        assertEquals(SnoozeNotificationManager.ACTION_RESUME, intent.action)
        assertEquals(SnoozeRecoveryReceiver::class.java.name, intent.component?.className)
        assertNotEquals(MainActivity::class.java.name, intent.component?.className)
    }

    @Test fun notificationIsLocalAndDoesNotIdentifyThePausedApp() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val notification = SnoozeNotificationManager(context).buildNotification(true)
        assertTrue(notification.flags and Notification.FLAG_LOCAL_ONLY != 0)
        assertEquals(Notification.VISIBILITY_SECRET, notification.visibility)
        assertEquals("Accessibility is paused. Resume when you’re ready.",
            notification.extras.getCharSequence(Notification.EXTRA_TEXT).toString())
        if (Build.VERSION.SDK_INT >= 31) assertTrue(notification.actions.single().isAuthenticationRequired)
    }

    @Test fun recoveryActionReflectsThePreSnoozeManagerState() {
        assertEquals(
            "Grant & Re-enable",
            SnoozeNotificationManager.recoveryActionLabel(reenableManager = true),
        )
        assertEquals(
            "Grant Permission",
            SnoozeNotificationManager.recoveryActionLabel(reenableManager = false),
        )
    }
}
