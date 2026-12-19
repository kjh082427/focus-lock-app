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
import app.focuslock.lock.FinishResult
import app.focuslock.platform.AppGraph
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

    private fun dial() = startActivity(Intent(Intent.ACTION_DIAL))
    private fun sms() = startActivity(Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_MESSAGING))

    @Composable
    private fun LockScreen(onFinish: () -> Unit) {
        val scope = rememberCoroutineScope()
        var state by remember { mutableStateOf<LockState?>(null) }
        var loaded by remember { mutableStateOf(false) }
        var result by remember { mutableStateOf<FinishResult?>(null) }
        var showPad by remember { mutableStateOf(false) }
        var error by remember { mutableStateOf<String?>(null) }
        var now by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }

        LaunchedEffect(Unit) {
            var wasActive = false
            AppGraph.repository.lockStateFlow().collect { st ->
                state = st; loaded = true
                val active = st?.active == true
                if (active) wasActive = true
                else if (result == null) {
                    // 잠금이 스스로 끝났거나(TIMEOUT), 처음부터 잠금이 없었다.
                    val r = AppGraph.pendingResult.value ?: if (wasActive) AppGraph.lockEngine.lastResult() else null
                    if (r != null) { AppGraph.consumeResult(); result = r } else onFinish()
                }
            }
        }
        LaunchedEffect(Unit) { while (true) { now = SystemClock.elapsedRealtime(); delay(1000) } }

        result?.let { ResultScreen(it, onDone = onFinish); return }
        val st = state
        if (!loaded || st == null || !st.active) return
        val boot = Settings.Global.getInt(contentResolver, Settings.Global.BOOT_COUNT, 0)
        val ms = displayFocusedMs(st, now, boot)
        Surface(Modifier.fillMaxSize()) {
            if (showPad) {
                Box(Modifier.fillMaxSize(), Alignment.Center) {
                    PinPad("비밀번호 입력", error, onCancel = { showPad = false; error = null }, onComplete = { pin ->
                        scope.launch {
                            AppGraph.unlock(pin).fold(
                                { AppGraph.consumeResult(); result = it },
                                { error = it.message ?: "비밀번호가 틀렸습니다" },
                            )
                        }
                    })
                }
            } else Column(Modifier.fillMaxSize().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterVertically)) {
                val s = ms / 1000
                Text("%02d:%02d:%02d".format(s / 3600, s / 60 % 60, s % 60), style = MaterialTheme.typography.displayLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Button({ runCatching { dial() } }) { Text("전화") }
                    Button({ runCatching { sms() } }) { Text("문자") }
                }
                OutlinedButton({ showPad = true }) { Text("해제") }
            }
        }
    }
}
