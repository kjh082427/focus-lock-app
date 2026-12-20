package app.focuslock.ui

import android.content.Intent
import android.os.Bundle
import android.os.SystemClock
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.focuslock.data.LockState
import app.focuslock.platform.AppGraph
import app.focuslock.platform.SystemPackageSources
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class LockActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // 잠금 중에는 뒤로가기 무시. 결과 화면(잠금 종료 후)에서는 확인 버튼으로만 나간다.
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {}
        })
        setContent { MaterialTheme { LockScreen { finish() } } }
    }

    // 앱이 여러 개면 암시적 인텐트가 선택 창을 띄우고, 선택 창은 허용 패키지가 아니라 튕겨 나간다 —
    // 기본 앱을 직접 띄운다. QUERY_ALL_PACKAGES 없이 안 보이는 패키지면 MAIN/LAUNCHER+setPackage로
    // startActivity(가시성 필터 없음)에 맡긴다.
    private val sources by lazy { SystemPackageSources(this) }
    private fun dial() = launchDefault(sources.dialer(), Intent(Intent.ACTION_DIAL))
    private fun sms() = launchDefault(sources.sms(), Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_MESSAGING))

    private fun launchDefault(pkg: String?, fallback: Intent) {
        val explicit = pkg?.let {
            packageManager.getLaunchIntentForPackage(it)
                ?: Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setPackage(it)
        }
        runCatching { startActivity(explicit!!.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            .recoverCatching { startActivity(fallback.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }

    @Composable
    private fun LockScreen(onFinish: () -> Unit) {
        val scope = rememberCoroutineScope()
        var state by remember { mutableStateOf<LockState?>(null) }
        var loaded by remember { mutableStateOf(false) }
        val pending by AppGraph.pendingResult.collectAsState()
        var showPad by remember { mutableStateOf(false) }
        var error by remember { mutableStateOf<String?>(null) }
        var now by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }

        var boot by remember { mutableIntStateOf(0) }

        LaunchedEffect(Unit) {
            AppGraph.repository.lockStateFlow().collect { st ->
                // 열린 시점에 잠금도 보여 줄 결과도 없으면 닫는다. 이후의 종료는 pendingResult가
                // 늦게 채워질 수 있으니(Room 방출이 onFinished보다 빠를 수 있음) 닫지 않는다.
                if (!loaded && st?.active != true && AppGraph.pendingResult.value == null) onFinish()
                state = st; loaded = true
            }
        }
        LaunchedEffect(Unit) {
            while (true) {
                now = SystemClock.elapsedRealtime()
                boot = Settings.Global.getInt(contentResolver, Settings.Global.BOOT_COUNT, 0)
                delay(1000)
            }
        }

        // 종료됐는데 보여 줄 결과가 없으면 잠시 기다렸다 닫는다(빈 화면+뒤로가기 막힘 방지).
        // Room 방출이 onFinished보다 빠를 수 있어 바로 닫지 않는다 — pending이 채워지면 키가 바뀌어 취소된다.
        val endedNoResult = loaded && state?.active != true && pending == null
        LaunchedEffect(endedNoResult) {
            if (endedNoResult) { delay(1500); onFinish() }
        }

        val st = state
        if (!loaded) return
        if (st?.active != true) {
            pending?.let { ResultScreen(it, onDone = { AppGraph.consumeResult(); onFinish() }) }
            return
        }
        val ms = displayFocusedMs(st, now, boot)
        Surface(Modifier.fillMaxSize()) {
            if (showPad) {
                Box(Modifier.fillMaxSize(), Alignment.Center) {
                    PinPad("비밀번호 입력", error, onTyping = { error = null }, onCancel = { showPad = false; error = null }, onComplete = { pin ->
                        scope.launch {
                            // 예외가 새면 프로세스(접근성 서비스 포함)가 죽는다.
                            runCatching { AppGraph.unlock(pin) }.fold(
                                { r -> r.onFailure { error = it.message ?: "비밀번호가 틀렸습니다" } /* 성공 결과는 onFinished → pendingResult */ },
                                { if (it is kotlinx.coroutines.CancellationException) throw it; error = "처리 중 오류가 발생했습니다" },
                            )
                        }
                    })
                }
            } else Column(Modifier.fillMaxSize().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterVertically)) {
                val s = ms / 1000
                Text("%02d:%02d:%02d".format(s / 3600, s / 60 % 60, s % 60), style = MaterialTheme.typography.displayLarge)
                if (androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp >= 560) BattleScene()
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Button({ dial() }) { Text("전화") }
                    Button({ sms() }) { Text("문자") }
                }
                OutlinedButton({ showPad = true }) { Text("해제") }
            }
        }
    }
}
