package app.focuslock.platform

import android.accessibilityservice.AccessibilityService
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.PowerManager
import android.os.SystemClock
import android.view.accessibility.AccessibilityEvent
import app.focuslock.ui.LockActivity
import kotlinx.coroutines.launch

class FocusAccessibilityService : AccessibilityService() {
    private lateinit var allowed: AllowedPackages
    private val throttle = LaunchThrottle()

    override fun onServiceConnected() {
        allowed = AllowedPackages(SystemPackageSources(this))
        registerReceiver(screen, IntentFilter(Intent.ACTION_SCREEN_ON).apply { addAction(Intent.ACTION_SCREEN_OFF) })
        AllowedApps.meter.screen(getSystemService(PowerManager::class.java).isInteractive)
        // 재부팅 뒤 시스템이 접근성 서비스를 다시 켜면 여기서 복구하고 잠금 화면을 띄운다.
        AppGraph.scope.launch {
            AppGraph.recover()
            if (LockFlag.active) startActivity(
                Intent(this@FocusAccessibilityService, LockActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        if (event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED || !LockFlag.active) return
        val pkg = event.packageName?.toString() ?: return
        if (!allowed.isOverlay(pkg)) AllowedApps.meter.foreground(allowed.isChosen(pkg))
        if (pkg == packageName) { throttle.shouldLaunch(pkg, packageName, 0); return }
        if (allowed.isAllowed(pkg)) return
        if (!throttle.shouldLaunch(pkg, packageName, SystemClock.elapsedRealtime())) return
        // Verify on device: Android 16 background-activity-launch limits may block this.
        startActivity(
            Intent(this, LockActivity::class.java).addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP,
            ),
        )
    }

    override fun onInterrupt() {}

    /** 화면이 꺼진 동안은 허용 앱을 쓴 것으로 치지 않는다. */
    private val screen = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) = AllowedApps.meter.screen(i.action == Intent.ACTION_SCREEN_ON)
    }

    override fun onDestroy() { runCatching { unregisterReceiver(screen) }; AllowedApps.meter.foreground(false); super.onDestroy() }
}
