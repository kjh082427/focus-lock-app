package app.focuslock.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.focuslock.platform.AppGraph
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

@Composable
fun CalendarScreen() {
    var ym by rememberSaveable(stateSaver = Saver<YearMonth, String>({ it.toString() }, { YearMonth.parse(it) })) { mutableStateOf(YearMonth.now()) }
    var picked by remember(ym) { mutableStateOf<LocalDate?>(null) }
    val context = LocalContext.current
    val today = LocalDate.now()
    val since by produceState(today) {
        val installed = Instant.ofEpochMilli(context.packageManager.getPackageInfo(context.packageName, 0).firstInstallTime)
            .atZone(ZoneId.systemDefault()).toLocalDate()
        val first = AppGraph.repository.firstRecordDate()?.let(LocalDate::parse)
        value = listOfNotNull(installed, first).min()
    }
    val records by remember(ym) { AppGraph.repository.dailyRecordsInMonth(ym) }.collectAsState(emptyList())
    val cells = calendarCells(ym, records, today, since)
    Page("캘린더") {
        Panel(Modifier.pointerInput(Unit) {
            var dx = 0f
            detectHorizontalDragGestures(
                onDragStart = { dx = 0f },
                onDragEnd = { if (dx > 60.dp.toPx()) ym = ym.minusMonths(1) else if (dx < -60.dp.toPx()) ym = ym.plusMonths(1) },
            ) { _, d -> dx += d }
        }) {
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                IconButton({ ym = ym.minusMonths(1) }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "이전 달") }
                Text("${ym.year}년 ${ym.monthValue}월", style = MaterialTheme.typography.titleLarge)
                IconButton({ ym = ym.plusMonths(1) }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "다음 달") }
            }
            Row(Modifier.fillMaxWidth()) {
                listOf("일", "월", "화", "수", "목", "금", "토").forEach {
                    Text(it, Modifier.weight(1f), textAlign = TextAlign.Center, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            cells.chunked(7).forEach { week ->
                Row(Modifier.fillMaxWidth()) {
                    for (i in 0 until 7) Box(Modifier.weight(1f).aspectRatio(1f).padding(3.dp)) {
                        week.getOrNull(i)?.takeIf { it.date != null }?.let { c -> Day(c, c.date == picked) { picked = c.date } }
                    }
                }
            }
        }
        cells.firstOrNull { it.date != null && it.date == picked }?.let { c ->
            Panel {
                Text("${c.date!!.monthValue}월 ${c.date.dayOfMonth}일", style = MaterialTheme.typography.titleMedium)
                Text("누적 ${formatHm(c.totalMs)}")
                Text(c.goalMs?.let { "목표 ${formatHm(it)}" } ?: "잠근 기록이 없습니다", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

private val cellShape = RoundedCornerShape(10.dp)

@Composable
private fun Day(c: CalendarCell, picked: Boolean, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val look = when (c.state) {
        DayState.DONE -> Modifier.shadow(8.dp, cellShape, ambientColor = cs.primary, spotColor = cs.primary).background(cs.primary, cellShape)
        DayState.MISSED -> Modifier.clip(cellShape).background(cs.surfaceVariant)
        DayState.TODAY -> Modifier.border(2.dp, cs.primary, cellShape)
        DayState.NONE -> Modifier
    }
    val say = when (c.state) { DayState.DONE -> "목표 달성"; DayState.MISSED -> "목표 미달"; DayState.TODAY -> "오늘"; DayState.NONE -> "" }
    Box(
        look.fillMaxSize().then(if (picked) Modifier.border(2.dp, cs.onSurface, cellShape) else Modifier)
            .clip(cellShape).clickable(onClick = onClick).semantics { contentDescription = "${c.date!!.dayOfMonth}일 $say" },
        Alignment.Center,
    ) {
        // 색이 안 보여도 구분되도록 금 간 모양을 함께 그린다.
        if (c.state == DayState.MISSED) Canvas(Modifier.fillMaxSize()) {
            val pts = listOf(.62f to 0f, .5f to .22f, .72f to .4f, .4f to .62f, .52f to .8f, .3f to 1f).map { Offset(it.first * size.width, it.second * size.height) }
            pts.zipWithNext { a, b -> drawLine(cs.surfaceContainer, a, b, 2.dp.toPx()) }
            drawLine(cs.surfaceContainer, pts[2], Offset(size.width, size.height * .52f), 1.5.dp.toPx())
            drawLine(cs.surfaceContainer, pts[3], Offset(0f, size.height * .5f), 1.5.dp.toPx())
        }
        Text(
            "${c.date!!.dayOfMonth}", fontWeight = if (c.state == DayState.DONE) FontWeight.Bold else FontWeight.Normal,
            color = when (c.state) { DayState.DONE -> cs.onPrimary; DayState.TODAY -> cs.onSurface; else -> cs.onSurfaceVariant },
        )
    }
}
