package app.focuslock.platform

import android.app.Application
import kotlinx.coroutines.launch

class FocusLockApp : Application() {
    override fun onCreate() {
        super.onCreate()
        AppGraph.init(this)
        // 콜드 스타트 복구 — 어떤 start()보다 먼저(startLock이 recovered를 기다린다).
        AppGraph.scope.launch { AppGraph.recover() }
    }
}
