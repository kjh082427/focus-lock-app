package app.focuslock.ui

import android.content.Intent
import android.os.Bundle
import android.os.SystemClock
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import app.focuslock.data.DailyRecord
import app.focuslock.data.LockMode
import app.focuslock.data.LockState
import app.focuslock.domain.addCapped
import app.focuslock.domain.dateOf
import app.focuslock.platform.AllowedApps
import app.focuslock.platform.AppGraph
import app.focuslock.platform.AppInfo
import app.focuslock.platform.FocusAccessibilityService
import app.focuslock.platform.SystemPackageSources
import app.focuslock.scene.SceneMode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

class LockActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // 잠금 중에는 뒤로가기 무시. 결과 화면(잠금 종료 후)에서는 확인 버튼으로만 나간다.
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {}
        })
        // 화면이 꺼진 채 끝났을 때 결과를 폰 잠금화면 위에 보여 준다. 멈춘 액티비티에서도 돌아야 해서 앱 스코프를 쓴다.
        resultWatch = AppGraph.scope.launch {
            AppGraph.pendingResult.collect { r -> withContext(Dispatchers.Main) { setShowWhenLocked(r != null) } }
        }
        setContent { SystemBars(); FocusTheme { LockScreen { finish() } } }
    }

    private var resultWatch: Job? = null
    override fun onDestroy() { resultWatch?.cancel(); super.onDestroy() }
    override fun onResume() { super.onResume(); onTop = true }
    override fun onPause() { onTop = false; super.onPause() }
    companion object { /** 잠금 화면이 지금 앞에 있는지. 접근성 서비스가 본다. */ @Volatile var onTop = false; private set }

    // 앱이 여러 개면 암시적 인텐트가 선택 창을 띄우고, 선택 창은 허용 패키지가 아니라 튕겨 나간다 —
    // 기본 앱을 직접 띄운다. QUERY_ALL_PACKAGES 없이 안 보이는 패키지면 MAIN/LAUNCHER+setPackage로
    // startActivity(가시성 필터 없음)에 맡긴다.
    private val sources by lazy { SystemPackageSources(this) }
    private fun dial() = launchDefault(sources.dialer(), Intent(Intent.ACTION_DIAL))
    private fun sms() = launchDefault(sources.sms(), Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_MESSAGING))

    private fun launchDefault(pkg: String?, fallback: Intent) {
        FocusAccessibilityService.leaving()
        val explicit = pkg?.let {
            packageManager.getLaunchIntentForPackage(it)
                ?: Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setPackage(it)
        }
        runCatching { startActivity(explicit!!.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            .recoverCatching { startActivity(fallback.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }

    @Composable
    private fun LockScreen(onFinish: () -> Unit) {
        var state by remember { mutableStateOf<LockState?>(null) }
        var loaded by remember { mutableStateOf(false) }
        val pending by AppGraph.pendingResult.collectAsState()
        var showPad by remember { mutableStateOf(false) }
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
        // 이번 잠금은 끝날 때 시작한 날짜에 더해진다 — 미리 더해서 보여 준다.
        val day by produceState<DailyRecord?>(null, st.startedAt) {
            val date = dateOf(st.startedAt, ZoneId.systemDefault()).toString()
            value = AppGraph.repository.dailyRecord(date) ?: DailyRecord(date, 0, AppGraph.repository.settings().dailyGoalMs)
        }
        val scenes by remember { AppGraph.scenes.state() }.collectAsState(null)
        val apps by produceState(emptyList<AppInfo>()) { value = withContext(Dispatchers.IO) { AllowedApps.openable() } }
        var showApps by remember { mutableStateOf(false) }
        if (showPad) {
            PinPad("비밀번호 4자리", onCancel = { showPad = false }) { pin ->
                // 예외가 새면 프로세스(접근성 서비스 포함)가 죽는다. 성공 결과는 onFinished → pendingResult로 온다.
                try { if (AppGraph.unlock(pin).isSuccess) null else "비밀번호가 틀렸습니다" }
                catch (e: CancellationException) { throw e } catch (e: Exception) { "처리 중 오류가 발생했습니다" }
            }
            return
        }
        val alive = blockerAlive()
        val dim = MaterialTheme.colorScheme.onSurfaceVariant
        Column(
            Modifier.fillMaxSize().systemBarsPadding().verticalScroll(rememberScrollState()).padding(vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(36.dp))
            if (!alive) Text(
                "접근성이 꺼져 다른 앱을 막지 못하고 있습니다. 눌러서 '집중 잠금'을 다시 켜 주세요", color = MaterialTheme.colorScheme.error,
                modifier = Modifier.fillMaxWidth().clickable { runCatching { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) } }
                    .padding(horizontal = 24.dp, vertical = 12.dp),
            )
            Text(formatStopwatch(ms), style = MaterialTheme.typography.displayLarge)
            val end = st.endAt
            Text(
                if (st.mode == LockMode.TIMED && end != null)
                    "시간 잠금 · 종료 " + Instant.ofEpochMilli(end).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("HH:mm"))
                else "무제한 잠금",
                color = dim, style = MaterialTheme.typography.titleMedium,
            )
            Spacer(Modifier.height(28.dp))
            day?.let { d ->
                val total = addCapped(d.totalMs, ms)
                Column(Modifier.padding(horizontal = 24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                        Text("오늘 누적 ${formatTotal(total)}", color = dim)
                        Text("목표 ${formatClock(d.goalMs)}", color = dim)
                    }
                    GoalBar(total, d.goalMs)
                }
            }
            Spacer(Modifier.height(28.dp))
            ModeScene(extraMs = ms)
            scenes?.takeIf { it.mode == SceneMode.SNOW }?.let { Text(villageLine(it.villageMs + ms), Modifier.padding(top = 10.dp), color = dim) }
            Spacer(Modifier.height(36.dp))
            Row(Modifier.padding(horizontal = 24.dp), Arrangement.spacedBy(14.dp)) {
                BigButton("전화", Icons.Default.Phone, Modifier.weight(1f)) { dial() }
                BigButton("문자", Icons.Default.Email, Modifier.weight(1f)) { sms() }
            }
            if (apps.isNotEmpty()) FilledTonalButton({ showApps = true }, Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 14.dp).heightIn(min = 52.dp), shape = MaterialTheme.shapes.large) {
                Text("허용 앱 ${apps.size}")
            }
            Spacer(Modifier.height(20.dp))
            TextButton({ showPad = true }) { Text("해제", color = dim) }
        }
        if (showApps) AppsSheet(apps) { showApps = false }
    }

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    private fun AppsSheet(apps: List<AppInfo>, onDismiss: () -> Unit) = ModalBottomSheet(onDismiss) {
        LazyColumn(Modifier.padding(horizontal = 12.dp).padding(bottom = 20.dp)) {
            items(apps, { it.pkg }) { a ->
                Row(
                    Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).clickable { onDismiss(); launchDefault(a.pkg, Intent()) }.padding(12.dp),
                    Arrangement.spacedBy(14.dp), Alignment.CenterVertically,
                ) { AppIcon(a.pkg, 40.dp); Text(a.label, style = MaterialTheme.typography.titleMedium) }
            }
        }
    }

    @Composable
    private fun BigButton(text: String, icon: ImageVector, modifier: Modifier, onClick: () -> Unit) =
        Surface(onClick, modifier.height(76.dp), shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainer) {
            Row(Modifier.fillMaxSize(), Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally), Alignment.CenterVertically) {
                Icon(icon, null, tint = MaterialTheme.colorScheme.secondary)
                Text(text, style = MaterialTheme.typography.titleMedium)
            }
        }
}
