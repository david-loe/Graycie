package now.abhi.graycie

import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class SnoozeRecoveryReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        routeRecoveryAction(
            action = intent?.action,
            unlocked = {
                val keyguard = context.getSystemService(KeyguardManager::class.java)
                !keyguard.isKeyguardLocked && !keyguard.isDeviceLocked
            },
            resume = { ManagerController.get(context).resumeFromSnooze() },
            repost = { ManagerController.get(context).repostSnoozeRecovery() },
        )
    }
}

internal inline fun routeRecoveryAction(
    action: String?,
    resume: () -> Unit,
    repost: () -> Unit,
    unlocked: () -> Boolean,
) {
    when (action) {
        SnoozeNotificationManager.ACTION_RESUME -> if (unlocked()) resume()
        Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED -> repost()
    }
}
