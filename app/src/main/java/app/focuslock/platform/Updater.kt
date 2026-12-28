package app.focuslock.platform

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.net.Uri
import android.provider.Settings
import android.util.Log
import app.focuslock.BuildConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState
    data object Latest : UpdateState
    data class Available(val version: String, val apkUrl: String) : UpdateState
    data class Downloading(val percent: Int) : UpdateState
    data object Installing : UpdateState
    data class Failed(val message: String) : UpdateState
}

/** "v2.10" > "2.9" 처럼 숫자끼리 비교한다. 숫자가 아닌 버전은 새 것으로 보지 않는다. */
fun isNewerVersion(tag: String, current: String): Boolean {
    fun parts(v: String): List<Int>? = v.trim().removePrefix("v").split('.').map { it.toIntOrNull() ?: return null }
    val a = parts(tag) ?: return false
    val b = parts(current) ?: return false
    for (i in 0 until maxOf(a.size, b.size)) {
        val d = a.getOrElse(i) { 0 } - b.getOrElse(i) { 0 }
        if (d != 0) return d > 0
    }
    return false
}

/** GitHub "latest release" 응답에서 배포용 APK를 찾는다(개발자용 -dev 파일은 제외). 새 버전이 아니면 null. */
fun parseRelease(json: String, current: String): UpdateState.Available? {
    val o = JSONObject(json)
    val tag = o.getString("tag_name")
    if (!isNewerVersion(tag, current)) return null
    val assets = o.getJSONArray("assets")
    for (i in 0 until assets.length()) {
        val a = assets.getJSONObject(i)
        val name = a.getString("name").lowercase()
        if (name.endsWith(".apk") && "dev" !in name) return UpdateState.Available(tag.removePrefix("v"), a.getString("browser_download_url"))
    }
    return null
}

/**
 * 앱 안 업데이트: GitHub Releases의 최신 버전을 확인하고, 받아서 시스템 설치 창을 띄운다.
 * 같은 키로 서명된 파일만 안드로이드가 덮어 설치해 주므로 바꿔치기한 파일은 설치되지 않는다.
 */
object Updater {
    private val _state = MutableStateFlow<UpdateState>(UpdateState.Idle)
    val state: StateFlow<UpdateState> get() = _state
    private var autoChecked = false
    /** 설치를 취소해도 안내가 남도록 마지막 제안을 기억한다. */
    @Volatile private var offer: UpdateState.Available? = null

    /** 앱을 켤 때 한 번 조용히 확인한다. 실패해도 알리지 않는다. */
    suspend fun autoCheck() {
        if (autoChecked || BuildConfig.DEV) return
        autoChecked = true
        check()
        if (_state.value !is UpdateState.Available) _state.value = UpdateState.Idle
    }

    suspend fun check() {
        _state.value = UpdateState.Checking
        _state.value = guard("업데이트를 확인하지 못했습니다. 인터넷 연결을 확인해 주세요") {
            val c = open(BuildConfig.UPDATE_URL)
            try {
                if (c.responseCode == 404) UpdateState.Latest // 아직 올린 배포가 없음
                else parseRelease(c.inputStream.bufferedReader().use { it.readText() }, BuildConfig.VERSION_NAME) ?: UpdateState.Latest
            } finally { c.disconnect() }
        }
    }

    suspend fun install(context: Context, u: UpdateState.Available) {
        val app = context.applicationContext
        val pm = app.packageManager
        // 설치하면 앱이 한 번 꺼지므로 잠금 중에는 하지 않는다.
        if (AppGraph.repository.lockState().active) { _state.value = UpdateState.Failed("잠금 중에는 업데이트할 수 없습니다"); return }
        if (!pm.canRequestPackageInstalls()) {
            context.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${app.packageName}")))
            return // 상태는 Available 그대로 — 허용하고 돌아와 다시 누른다
        }
        offer = u
        _state.value = UpdateState.Downloading(0)
        _state.value = guard("업데이트를 받지 못했습니다. 다시 시도해 주세요") {
            val apk = File(app.cacheDir, "update.apk")
            download(u.apkUrl, apk)
            val info = pm.getPackageArchiveInfo(apk.path, 0)
            val mine = pm.getPackageInfo(app.packageName, 0).longVersionCode
            if (info?.packageName != app.packageName || info.longVersionCode <= mine) throw IOException("unexpected apk")
            commit(app, apk)
            UpdateState.Installing
        }
    }

    internal fun onInstallFailed() { _state.value = UpdateState.Failed("설치하지 못했습니다. 다시 시도해 주세요") }
    internal fun onInstallCancelled() { _state.value = offer ?: UpdateState.Idle }

    private fun open(url: String) = (URL(url).openConnection() as HttpURLConnection).apply {
        connectTimeout = 10_000; readTimeout = 20_000
        setRequestProperty("User-Agent", "focus-lock-updater")
    }

    private fun download(url: String, to: File) {
        val c = open(url)
        try {
            if (c.responseCode != 200) throw IOException("HTTP ${c.responseCode}")
            val total = c.contentLengthLong
            var done = 0L
            c.inputStream.use { input ->
                to.outputStream().use { out ->
                    val buf = ByteArray(64 * 1024)
                    while (true) {
                        val n = input.read(buf); if (n < 0) break
                        out.write(buf, 0, n); done += n
                        if (total > 0) _state.value = UpdateState.Downloading((done * 100 / total).toInt())
                    }
                }
            }
            if (total > 0 && done != total) throw IOException("truncated")
        } finally { c.disconnect() }
    }

    private fun commit(app: Context, apk: File) {
        val installer = app.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply { setAppPackageName(app.packageName) }
        installer.openSession(installer.createSession(params)).use { s ->
            s.openWrite("update", 0, apk.length()).use { out -> apk.inputStream().use { it.copyTo(out) }; s.fsync(out) }
            // 시스템이 결과를 채워 넣어야 해서 MUTABLE. 받는 쪽은 이 앱의 비공개 수신기로 고정돼 있다.
            val pi = PendingIntent.getBroadcast(
                app, 0, Intent(app, UpdateReceiver::class.java), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE,
            )
            s.commit(pi.intentSender)
        }
    }

    private suspend fun guard(message: String, block: suspend () -> UpdateState): UpdateState = withContext(Dispatchers.IO) {
        try { block() } catch (e: CancellationException) { throw e } catch (e: Exception) {
            Log.w("Updater", "update failed", e); UpdateState.Failed(message)
        }
    }
}

/** 설치 세션의 진행 알림: 확인이 필요하면 시스템 설치 창을 띄운다. */
class UpdateReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
            PackageInstaller.STATUS_PENDING_USER_ACTION ->
                intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
                    ?.let { context.startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            PackageInstaller.STATUS_SUCCESS -> {}
            PackageInstaller.STATUS_FAILURE_ABORTED -> Updater.onInstallCancelled()
            else -> Updater.onInstallFailed()
        }
    }
}
