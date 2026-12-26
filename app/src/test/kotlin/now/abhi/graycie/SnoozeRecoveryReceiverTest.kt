package now.abhi.graycie

import android.content.Intent
import org.junit.Assert.assertEquals
import org.junit.Test

class SnoozeRecoveryReceiverTest {
    @Test fun recoveryActionRoutesToDirectResume() {
        var resumed = 0
        var reposted = 0
        routeRecoveryAction(
            SnoozeNotificationManager.ACTION_RESUME,
            unlocked = { true },
            resume = { resumed++ },
            repost = { reposted++ },
        )
        assertEquals(1, resumed)
        assertEquals(0, reposted)

        routeRecoveryAction(SnoozeNotificationManager.ACTION_RESUME, { resumed++ }, { reposted++ }, { false })
        assertEquals(1, resumed)
        routeRecoveryAction(Intent.ACTION_BOOT_COMPLETED, { resumed++ }, { reposted++ }, { false })
        assertEquals(1, reposted)
    }
}
