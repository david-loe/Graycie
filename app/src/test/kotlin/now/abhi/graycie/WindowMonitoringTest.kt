package now.abhi.graycie

import org.junit.Assert.assertEquals
import org.junit.Test

class WindowMonitoringTest {
    private val off = ManagerSnapshot(
        "manager", true, true, false, Policy.ONLY_SELECTED, setOf("reader"), null, null
    )

    @Test fun grayscaleSelectionDoesNotEnableMonitoringWhenOff() {
        assertEquals(WindowMonitoring.Off, off.windowMonitoring())
    }

    @Test fun autoSnoozeAloneOnlyWatchesConfiguredPackages() {
        val configured = off.copy(snoozePackages = setOf("test.bank"))
        assertEquals(WindowMonitoring.SnoozeOnly(setOf("test.bank")), configured.windowMonitoring())
        assertEquals(WindowMonitoring.Off, configured.copy(snoozePackages = emptySet()).windowMonitoring())
    }

    @Test fun bothPoliciesNeedTransitionsAwayFromSelectedApps() {
        for (policy in Policy.entries) {
            val active = off.copy(managerEnabled = true, policy = policy, snoozePackages = setOf("test.bank"))
            assertEquals(WindowMonitoring.Grayscale, active.windowMonitoring())
        }
    }

    @Test fun pendingSnoozeStopsAllChecksUntilReconnected() {
        for (enabled in listOf(false, true)) {
            val paused = off.copy(managerEnabled = enabled, snoozePackages = setOf("test.bank"),
                snoozedForPackage = "test.bank", status = ManagerStatus.RESUMING)
            assertEquals(WindowMonitoring.Off, paused.windowMonitoring())
        }
    }
}
