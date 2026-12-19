package app.focuslock.platform

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.os.SystemClock
import android.view.accessibility.AccessibilityEvent
import app.focuslock.ui.LockActivity

class FocusAccessibilityService : AccessibilityService() {
    private lateinit var allowed: AllowedPackages
    private var lastLaunch = 0L

    override fun onServiceConnected() {
        allowed = AllowedPackages(SystemPackageSources(this))
        // Task 11: call recover() here
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        if (event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED || !LockFlag.active) return
        val pkg = event.packageName?.toString() ?: return
        if (pkg == packageName || allowed.isAllowed(pkg)) return
        val now = SystemClock.elapsedRealtime()
        if (now - lastLaunch < 300) return
        lastLaunch = now
        // Verify on device: Android 16 background-activity-launch limits may block this.
        startActivity(
            Intent(this, LockActivity::class.java).addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP,
            ),
        )
    }

    override fun onInterrupt() {}
}
