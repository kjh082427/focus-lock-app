package app.focuslock.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.focuslock.data.LockMode
import app.focuslock.platform.AppGraph
import kotlinx.coroutines.launch
import java.time.LocalDate

/** [refresh]: 앱이 다시 앞으로 올 때마다 바뀌는 값(잠금 종료 후 기록 다시 읽기). */
@Composable
fun HomeScreen(ready: Boolean, setupOk: Boolean, refresh: Int) {
    val repo = AppGraph.repository
    val cash by repo.cashBalanceFlow().collectAsState(0L)
    // 오늘 누적, 연속 일수
    val today by produceState(0L to 0, refresh, cash) {
        val d = LocalDate.now()
        val t = repo.dailyRecord(d.toString())
        val y = repo.dailyRecord(d.minusDays(1).toString())
        val streak = when {
            t?.starAwarded == true -> t.streakDay
            y?.starAwarded == true -> y.streakDay
            else -> 0
        }
        value = (t?.totalMs ?: 0L) to streak
    }
    var mode by rememberSaveable { mutableStateOf(LockMode.TIMED) }
    var h by rememberSaveable { mutableStateOf("1") }
    var m by rememberSaveable { mutableStateOf("0") }
    var notif by rememberSaveable { mutableStateOf(true) }
    var msg by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(mode, h, m, notif) { msg = null }
    val scope = rememberCoroutineScope()
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val durMs = ((h.toLongOrNull() ?: 0) * 60 + (m.toLongOrNull() ?: 0)) * 60_000
    val timedOk = mode == LockMode.UNLIMITED || durMs > 0

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("오늘 집중 시간", style = MaterialTheme.typography.titleMedium)
        Text(formatHm(today.first), style = MaterialTheme.typography.displaySmall)
        Text("캐시 ${cash}  ·  연속 ${today.second}일")
        HorizontalDivider()
        Text("잠금 시작", style = MaterialTheme.typography.titleLarge)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(mode == LockMode.TIMED, { mode = LockMode.TIMED }, { Text("시간 잠금") })
            FilterChip(mode == LockMode.UNLIMITED, { mode = LockMode.UNLIMITED }, { Text("무제한 잠금") })
        }
        if (mode == LockMode.TIMED) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            NumField(h, { h = it }, "시간", Modifier.weight(1f), maxLen = 2)
            NumField(m, { m = it }, "분", Modifier.weight(1f), maxLen = 2)
        }
        Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("잠금 중 알림 받기")
                Text("지금 시작할 때만 고를 수 있고, 잠금 중에는 바꿀 수 없습니다.", style = MaterialTheme.typography.bodySmall)
            }
            Switch(notif, { notif = it })
        }
        Button(enabled = ready && setupOk && timedOk, onClick = {
            scope.launch {
                // 예외가 rememberCoroutineScope 밖으로 나가면 프로세스(접근성 서비스 포함)가 죽는다.
                runCatching {
                    val r = AppGraph.startLock(mode, if (mode == LockMode.TIMED) durMs else null, notif)
                    msg = r.exceptionOrNull()?.message
                    if (r.isSuccess) ctx.startActivity(android.content.Intent(ctx, LockActivity::class.java))
                }.onFailure { if (it is kotlinx.coroutines.CancellationException) throw it; msg = "처리 중 오류가 발생했습니다" }
            }
        }) { Text("잠금 시작") }
        when {
            !setupOk -> Text("필수 설정이 끝나지 않아 시작할 수 없습니다.")
            !ready -> Text("준비 중입니다…")
            !timedOk -> Text("시간은 0보다 커야 합니다.")
        }
        msg?.let { Text(it) }
    }
}
