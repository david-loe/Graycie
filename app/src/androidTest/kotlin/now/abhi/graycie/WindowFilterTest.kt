package now.abhi.graycie

import android.accessibilityservice.AccessibilityServiceInfo
import android.view.accessibility.AccessibilityEvent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WindowFilterTest {
    @Test fun modeChangesRemoveOldFiltersAndWindowAccess() {
        val info = AccessibilityServiceInfo()
        val windows = AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS
        val state = AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED
        info.applyMonitoring(WindowMonitoring.Grayscale)
        assertEquals(windows, info.flags and windows)
        assertEquals(state or AccessibilityEvent.TYPE_WINDOWS_CHANGED, info.eventTypes)

        info.applyMonitoring(WindowMonitoring.SnoozeOnly(setOf("test.bank")))
        assertEquals(0, info.flags and windows)
        assertEquals(state, info.eventTypes)
        assertEquals(listOf("test.bank"), info.packageNames.toList())

        info.applyMonitoring(WindowMonitoring.Off)
        assertEquals(0, info.eventTypes)
        assertEquals(0, info.flags and windows)
        assertNull(info.packageNames)

        info.applyMonitoring(WindowMonitoring.SnoozeOnly(setOf("test.bank")))
        info.applyMonitoring(WindowMonitoring.Grayscale)
        assertNull(info.packageNames)
        assertEquals(windows, info.flags and windows)
    }
}
