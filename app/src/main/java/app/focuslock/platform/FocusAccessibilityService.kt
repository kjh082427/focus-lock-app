package app.focuslock.platform

import android.accessibilityservice.AccessibilityService
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.app.KeyguardManager
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.view.accessibility.AccessibilityEvent
import app.focuslock.ui.LockActivity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

class FocusAccessibilityService : AccessibilityService() {
    private lateinit var allowed: AllowedPackages
    private val throttle = LaunchThrottle()
    private val guard = LockGuard()
    private val handler = Handler(Looper.getMainLooper())

    override fun onServiceConnected() {
        allowed = AllowedPackages(SystemPackageSources(this))
        registerReceiver(screen, IntentFilter(Intent.ACTION_SCREEN_ON).apply {
            addAction(Intent.ACTION_SCREEN_OFF); addAction(Intent.ACTION_USER_PRESENT)
        })
        self = this; _connected.value = true
        AllowedApps.meter.screen(getSystemService(PowerManager::class.java).isInteractive)
        // 재부팅 뒤 시스템이 접근성 서비스를 다시 켜면 여기서 복구하고 잠금 화면을 띄운다.
        AppGraph.scope.launch {
            AppGraph.recover()
            if (LockFlag.active) handler.post { launchLock(); watch() }
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        if (event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED || !LockFlag.active) return
        val pkg = event.packageName?.toString() ?: return
        if (!allowed.isOverlay(pkg)) AllowedApps.meter.foreground(allowed.isChosen(pkg))
        if (pkg == packageName) { throttle.shouldLaunch(pkg, packageName, 0); return }
        if (allowed.isAllowed(pkg)) { if (!allowed.isOverlay(pkg)) guard.clear(); return }
        watch()
        if (!throttle.shouldLaunch(pkg, packageName, SystemClock.elapsedRealtime())) return
        launchLock()
    }

    // Verify on device: Android 16 background-activity-launch limits may block this.
    private fun launchLock() = startActivity(
        Intent(this, LockActivity::class.java).addFlags(
            Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT or
                Intent.FLAG_ACTIVITY_SINGLE_TOP,
        ),
    )

    private fun watch() { guard.watch(); schedule() }
    // 이벤트가 몰려도 검사가 뒤로 밀리지 않게, 이미 잡혀 있으면 그대로 둔다.
    private fun schedule() { if (guard.watching && !handler.hasCallbacks(recheck)) handler.postDelayed(recheck, RECHECK_MS) }

    private val recheck: Runnable = Runnable {
        if (!LockFlag.active) { guard.clear(); return@Runnable }
        // 화면이 꺼졌거나 폰 잠금화면이면 멈춘다. 다시 켜면 screen 수신기가 이어서 검사한다.
        if (!getSystemService(PowerManager::class.java).isInteractive ||
            getSystemService(KeyguardManager::class.java).isKeyguardLocked) return@Runnable
        if (guard.check(LockActivity.onTop)) launchLock()
        schedule()
    }

    override fun onInterrupt() {}

    /** 화면이 꺼진 동안은 허용 앱을 쓴 것으로 치지 않는다. */
    private val screen = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) {
            AllowedApps.meter.screen(i.action != Intent.ACTION_SCREEN_OFF)
            schedule()
        }
    }

    override fun onDestroy() {
        self = null; _connected.value = false
        handler.removeCallbacksAndMessages(null)
        runCatching { unregisterReceiver(screen) }; AllowedApps.meter.foreground(false); super.onDestroy()
    }

    companion object {
        private const val RECHECK_MS = 500L
        @Volatile private var self: FocusAccessibilityService? = null
        private val _connected = MutableStateFlow(false)
        /** 실제로 작동 중인지. 강제 종료된 뒤에는 설정에 "켜짐"으로 남아 있어도 연결되지 않는다. */
        val connected: StateFlow<Boolean> get() = _connected

        /** 잠금을 막 시작했을 때: 잠금 화면이 뜨기 전에 홈으로 나가도 다시 띄운다. */
        fun watchLock() { self?.run { handler.post { watch() } } }
        /** 잠금 화면에서 허용된 앱을 여는 중: 그 앱이 늦게 떠도 끌어내리지 않는다. */
        fun leaving() { self?.run { handler.post { guard.clear() } } }
    }
}
