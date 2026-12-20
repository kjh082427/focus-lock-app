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
                // 아직 활성(알람이 일찍·부정확하게 울림)이면 recover가 알람을 다시 걸고 서비스를 띄운다.
                if (AppGraph.lockEngine.tick()) AppGraph.recover() else AppGraph.pokeService()
            } finally { pending.finish() }
        }
    }
}
