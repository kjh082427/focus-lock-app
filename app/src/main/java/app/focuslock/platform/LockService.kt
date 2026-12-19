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
import app.focuslock.ui.LockActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** 활성 잠금 동안 상시 알림 + 30초마다 tick. 결과는 AppGraph.lockEngine.lastResult()에 남는다. */
class LockService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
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
        startForeground(NOTIF_ID, notification(), ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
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
