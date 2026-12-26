package now.abhi.graycie

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.content.Intent
import android.content.pm.LauncherApps
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.os.UserHandle
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityWindowInfo
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

internal sealed interface WindowMonitoring {
    data object Off : WindowMonitoring
    data class SnoozeOnly(val packages: Set<String>) : WindowMonitoring
    data object Grayscale : WindowMonitoring
}

internal fun ManagerSnapshot.windowMonitoring(): WindowMonitoring = when {
    snoozedForPackage != null -> WindowMonitoring.Off
    managerEnabled -> WindowMonitoring.Grayscale
    snoozePackages.isNotEmpty() -> WindowMonitoring.SnoozeOnly(snoozePackages)
    else -> WindowMonitoring.Off
}

internal fun AccessibilityServiceInfo.applyMonitoring(mode: WindowMonitoring) {
    flags = flags and AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS.inv()
    packageNames = null
    eventTypes = when (mode) {
        WindowMonitoring.Off -> 0
        is WindowMonitoring.SnoozeOnly -> {
            packageNames = mode.packages.toTypedArray()
            AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED
        }
        WindowMonitoring.Grayscale -> {
            flags = flags or AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS
            AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED or AccessibilityEvent.TYPE_WINDOWS_CHANGED
        }
    }
}

class ForegroundAccessibilityService : AccessibilityService() {
    private var monitoring: WindowMonitoring? = null
    private var subscription: Job? = null
    private val controller by lazy { ManagerController.get(this) }
    private val launcherApps by lazy { getSystemService(LauncherApps::class.java) }
    private val classifier = ForegroundWindowClassifier()
    private val stabilizer = TransitionStabilizer()
    private val handler = Handler(Looper.getMainLooper())
    private var launchablePackages = emptySet<String>()
    private var callbackRegistered = false
    private var eventGeneration = 0L
    private var transitionStartedAt = 0L

    private val packagesChanged = object : LauncherApps.Callback() {
        override fun onPackageAdded(packageName: String, user: UserHandle) = refreshPackages()
        override fun onPackageRemoved(packageName: String, user: UserHandle) = refreshPackages()
        override fun onPackageChanged(packageName: String, user: UserHandle) = refreshPackages()
        override fun onPackagesAvailable(packages: Array<out String>, user: UserHandle, replacing: Boolean) = refreshPackages()
        override fun onPackagesUnavailable(packages: Array<out String>, user: UserHandle, replacing: Boolean) = refreshPackages()
    }

    private fun refreshPackages() {
        if (monitoring == WindowMonitoring.Grayscale) {
            launchablePackages = AppCatalog(this).packageNames() + packageName
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        subscription?.cancel()
        cancelChecks()
        stopCatalog()
        monitoring = null
        controller.onServiceConnected()
        subscription = CoroutineScope(Dispatchers.Main.immediate).launch {
            controller.snapshots.collect { configure(it.windowMonitoring()) }
        }
    }

    private fun configure(next: WindowMonitoring) {
        if (monitoring == next) return
        val info = serviceInfo ?: return
        cancelChecks()
        monitoring = next
        info.applyMonitoring(next)
        serviceInfo = info
        if (next == WindowMonitoring.Grayscale) {
            launcherApps.registerCallback(packagesChanged, handler)
            callbackRegistered = true
            refreshPackages()
            // Enabling may not produce a window event for the already visible app.
            requestCheck()
        } else {
            stopCatalog()
        }
    }

    private fun stopCatalog() {
        if (callbackRegistered) launcherApps.unregisterCallback(packagesChanged)
        callbackRegistered = false
        launchablePackages = emptySet()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val mode = monitoring ?: return
        if (event == null || mode == WindowMonitoring.Off) return
        when (event.eventType) {
            AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED -> {
                val pkg = event.packageName?.toString()
                if (mode is WindowMonitoring.SnoozeOnly && pkg !in mode.packages) return
                if (pkg != null && controller.automaticSnooze(pkg) { disableSelf() }) return
            }
            AccessibilityEvent.TYPE_WINDOWS_CHANGED -> Unit
            else -> return
        }
        if (monitoring == WindowMonitoring.Grayscale) requestCheck()
    }

    private fun requestCheck() {
        eventGeneration++
        val generation = eventGeneration
        transitionStartedAt = SystemClock.uptimeMillis() + SETTLE_DELAY_MS
        stabilizer.reset()
        handler.removeCallbacksAndMessages(RECHECK_TOKEN)
        schedule(generation, SETTLE_DELAY_MS)
    }

    private fun classifyForeground(generation: Long) {
        if (generation != eventGeneration || monitoring != WindowMonitoring.Grayscale) return
        // The default Home app can change without its package being added, removed, or updated.
        val homePackages = controller.activeHomePackages()
        val elapsed = (SystemClock.uptimeMillis() - transitionStartedAt).coerceAtLeast(0)
        val classification = classifier.classify(
            windows = windows.map { it.toMetadata() },
            launchablePackages = launchablePackages,
            homePackages = homePackages,
            retryExpired = stabilizer.retryExpired(elapsed),
        )
        when (stabilizer.action(classification, elapsed)) {
            TransitionAction.Apply -> {
                when (classification) {
                    is ForegroundClassification.Settled ->
                        controller.engine.onForeground(classification.packageName, true)
                    is ForegroundClassification.HomeOverview ->
                        controller.engine.onHome(classification.packageName)
                    else -> error("Only stable destinations can be applied")
                }
            }
            TransitionAction.Retry -> schedule(generation, stabilizer.nextDelayMs())
            TransitionAction.Ignore -> Unit
        }
    }

    private fun AccessibilityWindowInfo.toMetadata(): WindowMetadata {
        val rootPackage = root?.packageName?.toString()
        return WindowMetadata(
            packageName = rootPackage,
            focused = isFocused,
            active = isActive,
            type = type,
            pictureInPicture = isInPictureInPictureMode,
            hasRoot = rootPackage != null,
        )
    }

    override fun onInterrupt() = Unit

    override fun onUnbind(intent: Intent?): Boolean {
        disconnect()
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        disconnect()
        super.onDestroy()
    }

    private fun disconnect() {
        subscription?.cancel() ?: return
        subscription = null
        monitoring = null
        cancelChecks()
        stopCatalog()
        controller.onServiceDisconnected()
    }

    private fun cancelChecks() {
        eventGeneration++
        stabilizer.reset()
        handler.removeCallbacksAndMessages(RECHECK_TOKEN)
    }

    private fun schedule(generation: Long, delayMs: Long) {
        handler.postAtTime(
            { classifyForeground(generation) },
            RECHECK_TOKEN,
            SystemClock.uptimeMillis() + delayMs,
        )
    }

    private companion object {
        const val SETTLE_DELAY_MS = 250L
        val RECHECK_TOKEN = Any()
    }
}
