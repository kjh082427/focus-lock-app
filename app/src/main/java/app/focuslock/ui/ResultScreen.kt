package app.focuslock.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.focuslock.lock.FinishResult

@Composable
fun ResultScreen(result: FinishResult, onDone: () -> Unit) {
    Surface(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically)) {
            Text("이번 집중 시간", style = MaterialTheme.typography.titleMedium)
            Text(formatHm(result.focusedMs), style = MaterialTheme.typography.displaySmall)
            Text("오늘 누적 시간: ${formatHm(result.todayTotalMs)}")
            Text(result.message, style = MaterialTheme.typography.bodyLarge)
            if (result.starAwarded) Text("★  캐시 +${result.cashAwarded}", style = MaterialTheme.typography.titleLarge)
            Button(onClick = onDone) { Text("확인") }
        }
    }
}
