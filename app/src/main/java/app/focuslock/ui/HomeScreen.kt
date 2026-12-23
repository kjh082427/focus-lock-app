package app.focuslock.ui

import android.content.Intent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import app.focuslock.data.LockMode
import app.focuslock.platform.AppGraph
import app.focuslock.platform.UpdateState
import app.focuslock.platform.Updater
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.time.LocalDate

private data class Today(val totalMs: Long, val goalMs: Long, val streak: Int)

/** [refresh]: 앱이 다시 앞으로 올 때마다 바뀌는 값(잠금 종료 후 기록 다시 읽기). [missing]: 꺼진 권한 이름. */
@Composable
fun HomeScreen(ready: Boolean, missing: String?, refresh: Int, onFixSetup: () -> Unit) {
    val repo = AppGraph.repository
    val cash by repo.cashBalanceFlow().collectAsState(0L)
    val today by produceState(Today(0, 0, 0), refresh, cash) {
        val d = LocalDate.now()
        val t = repo.dailyRecord(d.toString())
        val y = repo.dailyRecord(d.minusDays(1).toString())
        val streak = when {
            t?.starAwarded == true -> t.streakDay
            y?.starAwarded == true -> y.streakDay
            else -> 0
        }
        value = Today(t?.totalMs ?: 0L, t?.goalMs ?: repo.settings().dailyGoalMs, streak)
    }
    val update by Updater.state.collectAsState()
    val scope = rememberCoroutineScope()
    val ctx = LocalContext.current
    var sheet by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().statusBarsPadding().padding(20.dp)) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            (update as? UpdateState.Available)?.let { u ->
                Panel(Modifier.clip(MaterialTheme.shapes.large).clickable { scope.launch { Updater.install(ctx, u) } }) {
                    Text("새 버전 ${u.version} 나왔어", style = MaterialTheme.typography.titleMedium)
                    Text("누르면 앱 안에서 바로 업데이트해", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            (update as? UpdateState.Downloading)?.let { Text("업데이트 받는 중 ${it.percent}%", color = MaterialTheme.colorScheme.onSurfaceVariant) }
            (update as? UpdateState.Failed)?.let { Text(it.message, color = MaterialTheme.colorScheme.error) }
            Panel {
                Text("오늘 누적", color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(formatTotal(today.totalMs), style = MaterialTheme.typography.displayMedium, color = MaterialTheme.colorScheme.primary)
                GoalBar(today.totalMs, today.goalMs)
                Text(
                    if (today.goalMs > 0 && today.totalMs >= today.goalMs) "오늘 목표 달성!" else "목표 ${formatClock(today.goalMs)}",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Stat("캐시", "%,d".format(cash), Modifier.weight(1f))
                Stat("연속 달성", "${today.streak}일", Modifier.weight(1f))
            }
            BattleScene(Modifier.clip(MaterialTheme.shapes.large), animate = false)
        }
        Spacer(Modifier.height(14.dp))
        missing?.let {
            Text(
                "$it 권한이 꺼져 있습니다. 눌러서 켜기", color = MaterialTheme.colorScheme.error,
                modifier = Modifier.fillMaxWidth().clickable(onClick = onFixSetup).padding(vertical = 12.dp),
            )
        }
        PrimaryButton("잠금 시작", enabled = ready) { if (missing != null) onFixSetup() else sheet = true }
    }
    if (sheet) LockSheet({ sheet = false }) { mode, durMs, notif ->
        // 예외가 rememberCoroutineScope 밖으로 나가면 프로세스(접근성 서비스 포함)가 죽는다.
        try {
            val r = AppGraph.startLock(mode, durMs, notif)
            if (r.isSuccess) { sheet = false; ctx.startActivity(Intent(ctx, LockActivity::class.java)) }
            r.exceptionOrNull()?.message
        } catch (e: CancellationException) { throw e } catch (e: Exception) { "처리 중 오류가 발생했습니다" }
    }
}

@Composable
private fun Stat(label: String, value: String, modifier: Modifier) = Panel(modifier) {
    Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Text(value, style = MaterialTheme.typography.titleLarge)
}

/** 잠글 때 선택. 지난번에 쓴 모드와 시간에서 시작한다. [onStart]는 오류 문구를 돌려준다. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LockSheet(onDismiss: () -> Unit, onStart: suspend (LockMode, Long?, Boolean) -> String?) {
    var mode by remember { mutableStateOf(UiPrefs.lastMode) }
    var minutes by remember { mutableIntStateOf(UiPrefs.lastMinutes) }
    var notif by remember { mutableStateOf(true) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    ModalBottomSheet(onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            Segments(listOf(LockMode.TIMED, LockMode.UNLIMITED), mode, { if (it == LockMode.TIMED) "시간 잠금" else "무제한 잠금" }) { mode = it }
            if (mode == LockMode.TIMED) TimeWheel(minutes, 23) { minutes = it }
            else Text("비밀번호를 눌러야만 풀려", color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("알림", style = MaterialTheme.typography.titleMedium)
                    Text("잠글 때만 정할 수 있어. 잠금 중엔 못 바꿔.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(notif, { notif = it })
            }
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            PrimaryButton("시작", enabled = !busy && (mode == LockMode.UNLIMITED || minutes > 0)) {
                busy = true
                scope.launch {
                    UiPrefs.lastMode = mode
                    if (mode == LockMode.TIMED) UiPrefs.lastMinutes = minutes
                    error = onStart(mode, if (mode == LockMode.TIMED) minutes * 60_000L else null, notif)
                    busy = false
                }
            }
        }
    }
}
