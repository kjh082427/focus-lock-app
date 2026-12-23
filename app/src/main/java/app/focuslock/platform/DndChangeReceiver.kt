package app.focuslock.platform

import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** 매니페스트로는 받을 수 없다. LockService가 동적으로 register/unregister 한다. */
class DndChangeReceiver(private val reapply: () -> Unit) : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == NotificationManager.ACTION_INTERRUPTION_FILTER_CHANGED) reapply()
    }
}
