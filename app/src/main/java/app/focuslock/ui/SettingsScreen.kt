package app.focuslock.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.focuslock.platform.AppGraph
import kotlinx.coroutines.launch
import java.time.LocalDate

@Composable
fun SettingsScreen() {
    val scope = rememberCoroutineScope()
    var reload by remember { mutableIntStateOf(0) }
    val s by produceState<app.focuslock.data.Settings?>(null, reload) { value = AppGraph.repository.settings() }
    var h by remember { mutableStateOf("") }
    var m by remember { mutableStateOf("") }
    var msg by remember { mutableStateOf<String?>(null) }
    val locked by AppGraph.repository.lockStateFlow().collectAsState(null)
    val lockActive = locked?.active == true
    var showCredits by remember { mutableStateOf(false) }
    if (showCredits) { CreditsScreen { showCredits = false }; return }
    val changedToday = s?.goalChangedDate == LocalDate.now().toString()
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (lockActive) Text("잠금 중에는 이 화면을 쓸 수 없습니다.", style = MaterialTheme.typography.titleMedium)
        Text("비밀번호 재설정", style = MaterialTheme.typography.titleLarge)
        Text("현재 비밀번호 없이 바꿀 수 있습니다(잠금 중에는 이 화면을 쓸 수 없습니다).", style = MaterialTheme.typography.bodySmall)
        PinForm("비밀번호 변경", enabled = !lockActive) { p, q -> AppGraph.settings.setPin(p, q) }
        HorizontalDivider()
        Text("하루 목표", style = MaterialTheme.typography.titleLarge)
        s?.let { Text("현재 목표: ${formatHm(it.dailyGoalMs)}") }
        Text(if (changedToday) "오늘은 이미 목표를 바꿨습니다. 내일 다시 바꿀 수 있습니다." else "목표는 하루에 한 번, 최대 15시간까지 바꿀 수 있고 오늘부터 적용됩니다.", style = MaterialTheme.typography.bodySmall)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            NumField(h, { h = it }, "시간", Modifier.weight(1f), maxLen = 2)
            NumField(m, { m = it }, "분", Modifier.weight(1f), maxLen = 2)
        }
        Button(enabled = !changedToday && !lockActive, onClick = {
            val ms = ((h.toLongOrNull() ?: 0) * 60 + (m.toLongOrNull() ?: 0)) * 60_000
            scope.launch {
                msg = AppGraph.settings.setDailyGoal(ms).fold({ reload++; h = ""; m = ""; "목표를 바꿨습니다" }, { it.message })
            }
        }) { Text("목표 변경") }
        msg?.let { Text(it) }
        HorizontalDivider()
        TextButton({ showCredits = true }) { Text("그림 출처 보기") }
    }
}
