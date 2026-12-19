package app.focuslock.platform

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import kotlinx.coroutines.launch

/** 서비스가 죽어 있어도 시간 잠금이 종료 시각에 끝나게 한다. */
class EndAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        AppGraph.scope.launch {
            try {
                AppGraph.awaitRecovered()
                if (!AppGraph.lockEngine.tick()) AppGraph.pokeService()
            } finally { pending.finish() }
        }
    }
}
