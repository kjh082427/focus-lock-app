package app.focuslock.platform

import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

data class AppInfo(val pkg: String, val label: String)

/** 잠금 중에도 쓸 수 있게 사용자가 고른 앱. 접근성 서비스가 창이 바뀔 때마다 읽으므로 메모리에 둔다. */
object AllowedApps {
    private lateinit var prefs: SharedPreferences
    private lateinit var app: Context
    private val _chosen = MutableStateFlow<Set<String>>(emptySet())
    val chosen: StateFlow<Set<String>> get() = _chosen
    val meter = AppUseMeter(android.os.SystemClock::elapsedRealtime)

    fun init(c: Context) {
        app = c.applicationContext
        prefs = app.getSharedPreferences("allowed", Context.MODE_PRIVATE)
        _chosen.value = prefs.getStringSet("pkgs", emptySet())!!.toSet()
    }

    /** 잠금 중에는 바꾸지 않는다. */
    fun set(pkg: String, on: Boolean) {
        if (LockFlag.active || (on && pkg in SystemPackageSources(app).notChoosable())) return
        _chosen.value = if (on) _chosen.value + pkg else _chosen.value - pkg
        prefs.edit().putStringSet("pkgs", _chosen.value).apply()
    }

    /** 고를 수 있는 앱을 이름순으로. 앱 이름을 읽느라 느릴 수 있어 백그라운드에서 부른다. */
    fun choosable(): List<AppInfo> {
        val pm = app.packageManager
        val no = SystemPackageSources(app).notChoosable()
        return pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
            .map { it.activityInfo.packageName }.distinct().filter { it !in no }
            .map { AppInfo(it, label(it)) }.sortedBy { it.label.lowercase() }
    }

    /** 고른 앱 가운데 지금 설치돼 있어 열 수 있는 것. */
    fun openable(): List<AppInfo> = _chosen.value
        .filter { app.packageManager.getLaunchIntentForPackage(it) != null }
        .map { AppInfo(it, label(it)) }.sortedBy { it.label.lowercase() }

    private fun label(pkg: String): String = runCatching {
        app.packageManager.run { getApplicationLabel(getApplicationInfo(pkg, 0)).toString() }
    }.getOrDefault(pkg)
}
