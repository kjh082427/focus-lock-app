package app.focuslock.platform

import android.app.Application
import app.focuslock.BuildConfig
import app.focuslock.ui.UiPrefs
import kotlinx.coroutines.launch
import java.time.LocalDate

class FocusLockApp : Application() {
    override fun onCreate() {
        super.onCreate()
        UiPrefs.init(this)
        AllowedApps.init(this)
        AppGraph.init(this)
        // 콜드 스타트 복구 — 어떤 start()보다 먼저(startLock이 recovered를 기다린다).
        AppGraph.scope.launch {
            if (BuildConfig.DEV) DevSeed.run(AppGraph.repository, AppGraph.settings, LocalDate.now())
            AppGraph.recover()
        }
    }
}
