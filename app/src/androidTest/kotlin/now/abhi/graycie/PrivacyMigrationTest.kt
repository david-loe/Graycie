package now.abhi.graycie

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class PrivacyMigrationTest {
    @Test fun migrationOnlyDeletesTheLegacyForegroundPackage() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val name = "test_privacy_migration"
        val prefs = context.getSharedPreferences(name, Context.MODE_PRIVATE)
        try {
            prefs.edit().putString("lastRecognisedPackage", "test.reader")
                .putStringSet("selectedPackages", setOf("test.selected"))
                .putString("snoozedForPackage", "test.bank")
                .putBoolean("ownsColorCorrection", true).apply()
            val expected = prefs.all - "lastRecognisedPackage"
            repeat(2) { prefs.removeLegacyForeground() }
            assertFalse(prefs.contains("lastRecognisedPackage"))
            assertEquals(expected, prefs.all)
        } finally {
            context.deleteSharedPreferences(name)
        }
    }
}
