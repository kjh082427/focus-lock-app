package app.focuslock.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import app.focuslock.BuildConfig
import app.focuslock.domain.messageFor
import app.focuslock.lock.FinishResult
import app.focuslock.platform.AllowedApps
import app.focuslock.platform.AppGraph
import app.focuslock.platform.UpdateState
import app.focuslock.platform.Updater
import app.focuslock.scene.SceneMode
import kotlinx.coroutines.launch
import java.time.LocalDate

private const val MAX_GOAL_MIN = 15 * 60

/** [onResetPin]·[onCredits]·[onApps]: 탭 밖 전체 화면으로 여는 것들. */
@Composable
fun SettingsScreen(onResetPin: () -> Unit, onCredits: () -> Unit, onApps: () -> Unit) {
    val scope = rememberCoroutineScope()
    val ctx = LocalContext.current
    var reload by remember { mutableIntStateOf(0) }
    val s by produceState<app.focuslock.data.Settings?>(null, reload) { value = AppGraph.repository.settings() }
    val locked by AppGraph.repository.lockStateFlow().collectAsState(null)
    val free = locked?.active != true
    val changedToday = s?.goalChangedDate == LocalDate.now().toString()
    val theme by UiPrefs.theme.collectAsState()
    val update by Updater.state.collectAsState()
    val scene by remember { AppGraph.scenes.state() }.collectAsState(null)
    val apps by AllowedApps.chosen.collectAsState()
    var goalDialog by remember { mutableStateOf(false) }
    val dim = MaterialTheme.colorScheme.onSurfaceVariant

    Page("설정") {
        if (!free) Text("잠금 중에는 이 화면을 쓸 수 없습니다.", color = MaterialTheme.colorScheme.error)
        Panel {
            Text("일일 목표", style = MaterialTheme.typography.titleMedium)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(s?.let { formatHm(it.dailyGoalMs) } ?: "", Modifier.weight(1f), style = MaterialTheme.typography.headlineSmall)
                OutlinedButton({ goalDialog = true }, enabled = free && s != null && !changedToday) { Text("변경") }
            }
            Text(if (changedToday) "오늘은 이미 바꿨습니다" else "하루에 한 번만 바꿀 수 있습니다", style = MaterialTheme.typography.bodySmall, color = dim)
        }
        Panel {
            Text("화면 모드", style = MaterialTheme.typography.titleMedium)
            scene?.let { sc -> Segments(SceneMode.values().toList(), sc.mode, { if (it == SceneMode.SNOW) "눈사람" else it.label }, enabled = free) { m -> scope.launch { AppGraph.scenes.setMode(m) } } }
            Text("잠금 화면과 상점이 함께 바뀝니다. 산 물건과 캐시는 남습니다.", style = MaterialTheme.typography.bodySmall, color = dim)
        }
        Panel {
            Line(if (apps.isEmpty()) "허용할 앱" else "허용할 앱 ${apps.size}개", free, onApps)
            Text("전화와 문자 말고도 잠금 중에 쓸 앱을 골라 둘 수 있습니다", style = MaterialTheme.typography.bodySmall, color = dim)
        }
        Panel {
            Text("테마", style = MaterialTheme.typography.titleMedium)
            Segments(AppTheme.values().toList(), theme, { it.label }, enabled = free) { UiPrefs.setTheme(it) }
        }
        Panel {
            Line("비밀번호 재설정", free, onResetPin)
            Line("그림 출처 보기", true, onCredits)
        }
        if (!BuildConfig.DEV) Panel {
            Text("버전 ${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.titleMedium)
            Text(
                when (val u = update) {
                    UpdateState.Idle -> "새 버전이 나오면 여기서 바로 업데이트할 수 있습니다"
                    UpdateState.Checking -> "확인하는 중…"
                    UpdateState.Latest -> "최신 버전입니다"
                    is UpdateState.Available -> "새 버전(${u.version})이 나왔습니다"
                    is UpdateState.Downloading -> "받는 중 ${u.percent}%"
                    UpdateState.Installing -> "설치 창에서 '업데이트'를 눌러 주세요"
                    is UpdateState.Failed -> u.message
                }, style = MaterialTheme.typography.bodySmall, color = dim,
            )
            val u = update
            val busy = u is UpdateState.Checking || u is UpdateState.Downloading
            OutlinedButton({ scope.launch { if (u is UpdateState.Available) Updater.install(ctx, u) else Updater.check() } }, enabled = free && !busy) {
                Text(if (u is UpdateState.Available) "지금 업데이트" else "업데이트 확인")
            }
        } else DevPanel()
    }
    if (goalDialog) s?.let { GoalDialog((it.dailyGoalMs / 60_000).toInt(), { goalDialog = false }) { reload++; goalDialog = false } }
}

@Composable
private fun Line(text: String, enabled: Boolean, onClick: () -> Unit) = Row(
    Modifier.fillMaxWidth().clickable(enabled = enabled, onClick = onClick).padding(vertical = 10.dp), Arrangement.SpaceBetween,
) {
    Text(text, style = MaterialTheme.typography.titleMedium)
    Text("›", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.titleMedium)
}

@Composable
private fun GoalDialog(initial: Int, onDismiss: () -> Unit, onSaved: () -> Unit) {
    var min by remember { mutableIntStateOf(initial) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    AlertDialog(
        onDismiss, title = { Text("일일 목표") },
        text = {
            Column {
                TimeWheel(initial, 15) { min = it }
                Text(error ?: if (min > MAX_GOAL_MIN) "최대 15시간까지 정할 수 있습니다" else " ", color = MaterialTheme.colorScheme.error)
            }
        },
        confirmButton = {
            TextButton({ scope.launch { AppGraph.settings.setDailyGoal(min * 60_000L).fold({ onSaved() }, { error = it.message }) } }, enabled = min in 1..MAX_GOAL_MIN) { Text("확인") }
        },
        dismissButton = { TextButton(onDismiss) { Text("취소") } },
    )
}

/** 개발자용 빌드에만 있다: 오래 잠가야 볼 수 있는 결과 화면을 바로 열어 본다. */
@Composable
private fun DevPanel() = Panel {
    Text("개발자용 ${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.titleMedium)
    Text("잠금 해제 비밀번호는 0000입니다. 캐시는 다시 켤 때마다 채워집니다.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Text("결과 화면 미리 보기 (구간)")
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf(5L, 20L, 45L, 90L, 150L, 200L).forEachIndexed { i, m ->
            FilledTonalButton({
                AppGraph.showResult(FinishResult(m * 60_000, m * 60_000 + 1_234_000, messageFor(m * 60_000), i % 2 == 1, 130))
            }, Modifier.weight(1f), contentPadding = PaddingValues(0.dp)) { Text("${i + 1}") }
        }
    }
    val scope = rememberCoroutineScope()
    OutlinedButton({ scope.launch { AppGraph.scenes.skipVillage(5 * 60_000) } }) { Text("눈사람 마을 5분 앞으로") }
}
