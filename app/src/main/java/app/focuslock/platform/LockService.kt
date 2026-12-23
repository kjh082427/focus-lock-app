package app.focuslock.platform

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.os.SystemClock
import android.util.Log
import app.focuslock.ui.LockActivity
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** 활성 잠금 동안 상시 알림 + 30초마다 tick. 종료 결과는 엔진 onFinished → AppGraph.pendingResult로 전달된다. */
class LockService : Service() {
    // 접근성 서비스와 같은 프로세스 — tick/Room 예외로 프로세스가 죽으면 잠금이 차단 없이 남는다.
    private val scope = CoroutineScope(
        SupervisorJob() + Dispatchers.Default +
            CoroutineExceptionHandler { _, e -> Log.e("LockService", "uncaught in service scope", e) },
    )
    private var loop: Job? = null
    @Volatile private var latestStartId = 0
    private val wake = Channel<Unit>(Channel.CONFLATED)
    private val guard = ReapplyGuard()
    private val dndReceiver = DndChangeReceiver {
        scope.launch {
            AppGraph.lockEngine.reapplyPolicy { active ->
                val t = SystemClock.elapsedRealtime()
                guard.shouldReapply(active, t).also { if (it) guard.markApplied(t) }
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        registerReceiver(
            dndReceiver, IntentFilter(NotificationManager.ACTION_INTERRUPTION_FILTER_CHANGED), RECEIVER_NOT_EXPORTED,
        )
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        latestStartId = startId
        // 포그라운드 실패(시작 제한 등)여도 tick 루프는 돈다 — 종료 알람·정산은 포그라운드와 무관.
        runCatching { startForeground(NOTIF_ID, notification(), ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE) }
            .onFailure { Log.e("LockService", "startForeground failed", it) }
        wake.trySend(Unit)
        if (loop?.isActive != true) loop = scope.launch {
            AppGraph.awaitRecovered()
            while (true) {
                // startId를 tick 전에 잡는다: tick 뒤에 새 잠금이 서비스를 다시 시작했으면
                // stopSelfResult가 false를 돌려주고, 루프는 계속 돈다.
                val id = latestStartId
                if (!AppGraph.lockEngine.tick() && stopSelfResult(id)) break
                withTimeoutOrNull(TICK_MS) { wake.receive() }
            }
        }
        return START_STICKY
    }

    override fun onDestroy() {
        unregisterReceiver(dndReceiver)
        scope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?) = null

    private fun notification(): Notification {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CHANNEL, "집중 잠금", NotificationManager.IMPORTANCE_LOW))
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, LockActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE,
        )
        return Notification.Builder(this, CHANNEL)
            .setSmallIcon(android.R.drawable.ic_lock_idle_lock)
            .setContentTitle("집중 잠금 중")
            .setContentIntent(open)
            .setOngoing(true)
            .build()
    }

    private companion object {
        const val CHANNEL = "lock"
        const val NOTIF_ID = 1
        const val TICK_MS = 30_000L
    }
}
