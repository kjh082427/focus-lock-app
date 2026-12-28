package app.focuslock.ui

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import app.focuslock.BuildConfig
import app.focuslock.platform.AppGraph
import app.focuslock.platform.Updater
import app.focuslock.scene.SceneMode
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
        AppGraph.scope.launch { Updater.autoCheck() }
        setContent {
            SystemBars()
            FocusTheme {
                val alive = blockerAlive()
                val status = remember(resumes, alive) {
                    // 개발자용은 바로 둘러볼 수 있게 하되, 없으면 아무것도 막지 못하는 접근성만은 확인한다.
                    readSetup(this, alive).let { if (BuildConfig.DEV) it.copy(dnd = true, battery = true, alarm = true, notif = true) else it }
                }
                val missing = status.warning
                var pinSet by remember { mutableStateOf<Boolean?>(null) }
                LaunchedEffect(resumes) { AppGraph.awaitRecovered(); pinSet = AppGraph.settings.hasPin() }
                var fixing by remember { mutableStateOf(false) }
                val pending by AppGraph.pendingResult.collectAsState()
                val ch by remember { AppGraph.character.state() }.collectAsState(null)
                val ready = missing == null && pinSet == true
                LaunchedEffect(ready) { if (ready) { UiPrefs.setupDone = true; fixing = false } }
                val c = ch
                when {
                    pinSet == null || c == null -> {}
                    pending != null -> ResultScreen(pending!!) { AppGraph.consumeResult() }
                    // 한 번 끝낸 뒤 권한이 빠진 경우는 홈의 경고로 알리고, 누르면 이 화면으로 온다.
                    !ready && (fixing || (!UiPrefs.setupDone && !BuildConfig.DEV)) -> {
                        if (fixing) BackHandler { fixing = false }
                        OnboardingScreen(status, pinSet == true) { pinSet = true }
                    }
                    c.cls == null || c.gender == null -> ClassPickScreen()
                    else -> Tabs(recovered, missing, resumes) { fixing = true }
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

private enum class Tab(val label: String, val icon: ImageVector) {
    HOME("홈", Icons.Default.Home), CALENDAR("캘린더", Icons.Default.DateRange),
    CHARACTER("캐릭터", Icons.Default.Person), SETTINGS("설정", Icons.Default.Settings),
}

@Composable
private fun Tabs(ready: Boolean, missing: String?, refresh: Int, onFixSetup: () -> Unit) {
    var tab by rememberSaveable { mutableStateOf(Tab.HOME) }
    var resetPin by remember { mutableStateOf(false) }
    var credits by remember { mutableStateOf(false) }
    var apps by remember { mutableStateOf(false) }
    val scene by remember { AppGraph.scenes.state() }.collectAsState(null)
    if (resetPin) { PinSetup({ resetPin = false }) { resetPin = false }; return }
    if (credits) { CreditsScreen { credits = false }; return }
    if (apps) { AllowedAppsScreen { apps = false }; return }
    if (tab != Tab.HOME) BackHandler { tab = Tab.HOME }
    Scaffold(bottomBar = {
        NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
            Tab.values().forEach { t ->
                NavigationBarItem(
                    tab == t, { tab = t }, icon = { Icon(t.icon, null) }, label = { Text(if (t == Tab.CHARACTER) scene?.mode?.tab ?: t.label else t.label) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = MaterialTheme.colorScheme.onPrimary, indicatorColor = MaterialTheme.colorScheme.primary,
                    ),
                )
            }
        }
    }, contentWindowInsets = WindowInsets(0)) { pad ->
        Box(Modifier.padding(pad)) {
            when (tab) {
                Tab.HOME -> HomeScreen(ready, missing, refresh, onFixSetup)
                Tab.CALENDAR -> CalendarScreen()
                Tab.CHARACTER -> scene?.let { if (it.mode == SceneMode.RPG) CharacterShopScreen() else SceneShopScreen(it) }
                Tab.SETTINGS -> SettingsScreen({ resetPin = true }, { credits = true }, { apps = true })
            }
        }
    }
}
