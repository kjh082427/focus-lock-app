package app.focuslock.ui

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import app.focuslock.platform.AppGraph
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    /** onResume마다 증가 — 시스템 설정에서 돌아왔을 때 상태 재확인용. */
    private var resumes by mutableIntStateOf(0)
    private var lockWatch: kotlinx.coroutines.Job? = null
    private var recovered by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        AppGraph.scope.launch { AppGraph.awaitRecovered(); recovered = true }
        // 잠금이 켜지는 순간(false→true) 잠금 화면을 띄운다. onResume은 안전망.
        lockWatch = AppGraph.scope.launch {
            var was = false
            AppGraph.repository.lockStateFlow().collect { st ->
                val on = st?.active == true
                if (on && !was) withContext(Dispatchers.Main) { startActivity(Intent(this@MainActivity, LockActivity::class.java)) }
                was = on
            }
        }
        setContent {
            MaterialTheme {
                val status = remember(resumes) { readSetup(this) }
                var pinSet by remember { mutableStateOf<Boolean?>(null) }
                LaunchedEffect(resumes) { pinSet = AppGraph.settings.hasPin() }
                val pending by AppGraph.pendingResult.collectAsState()
                when {
                    pinSet == null -> {}
                    pending != null -> ResultScreen(pending!!) { AppGraph.consumeResult() }
                    !status.ok || pinSet != true -> OnboardingScreen(status, pinSet == true) { pinSet = true }
                    else -> {
                        val ch by AppGraph.character.state().collectAsState(null)
                        var picked by remember { mutableStateOf(false) }
                        val c = ch
                        when {
                            c == null -> {}
                            !picked && (c.cls == null || c.gender == null) -> ClassPickScreen { picked = true }
                            else -> Tabs(recovered, resumes)
                        }
                    }
                }
            }
        }
    }

    override fun onDestroy() { lockWatch?.cancel(); super.onDestroy() }

    override fun onResume() {
        super.onResume()
        resumes++
        AppGraph.scope.launch {
            AppGraph.awaitRecovered()
            if (AppGraph.repository.lockState().active) withContext(Dispatchers.Main) {
                startActivity(Intent(this@MainActivity, LockActivity::class.java))
            }
        }
    }
}

@Composable
private fun Tabs(ready: Boolean, refresh: Int) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    Scaffold(bottomBar = {
        NavigationBar {
            listOf("홈", "캘린더", "캐릭터·상점", "설정").forEachIndexed { i, t ->
                NavigationBarItem(tab == i, { tab = i }, icon = {}, label = { Text(t) }, alwaysShowLabel = true)
            }
        }
    }) { pad ->
        androidx.compose.foundation.layout.Box(Modifier.padding(pad)) {
            when (tab) {
                0 -> HomeScreen(ready, true, refresh)
                1 -> CalendarScreen()
                2 -> CharacterShopScreen()
                else -> SettingsScreen()
            }
        }
    }
}
