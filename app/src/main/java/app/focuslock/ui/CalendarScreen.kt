package app.focuslock.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.focuslock.platform.AppGraph
import java.time.YearMonth

@Composable
fun CalendarScreen() {
    var ym by rememberSaveable(stateSaver = androidx.compose.runtime.saveable.Saver<YearMonth, String>({ it.toString() }, { YearMonth.parse(it) })) {
        mutableStateOf(YearMonth.now())
    }
    val records by remember(ym) { AppGraph.repository.dailyRecordsInMonth(ym) }.collectAsState(emptyList())
    val cells = calendarCells(ym, records)
    Column(Modifier.fillMaxSize().statusBarsPadding().padding(16.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            TextButton({ ym = ym.minusMonths(1) }) { Text("이전 달") }
            Text("${ym.year}년 ${ym.monthValue}월", style = MaterialTheme.typography.titleLarge)
            TextButton({ ym = ym.plusMonths(1) }) { Text("다음 달") }
        }
        Row(Modifier.fillMaxWidth()) {
            listOf("일", "월", "화", "수", "목", "금", "토").forEach { Text(it, Modifier.weight(1f), textAlign = TextAlign.Center) }
        }
        cells.chunked(7).forEach { week ->
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                for (i in 0 until 7) {
                    val c = week.getOrNull(i)
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        if (c?.date != null) {
                            Text("${c.date.dayOfMonth}", style = MaterialTheme.typography.bodyMedium)
                            Text(if (c.totalMs > 0) formatClock(c.totalMs) else "—", style = MaterialTheme.typography.labelSmall)
                            Text(if (c.star) "★" else " ", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }
    }
}
