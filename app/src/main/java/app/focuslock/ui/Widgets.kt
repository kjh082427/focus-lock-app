package app.focuslock.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp

@Composable
fun PrimaryButton(text: String, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) =
    Button(onClick, modifier.fillMaxWidth().heightIn(min = 56.dp), enabled = enabled, shape = MaterialTheme.shapes.medium) {
        Text(text, style = MaterialTheme.typography.titleMedium)
    }

/** 탭 화면의 공통 틀: 큰 제목 + 세로 스크롤. */
@Composable
fun Page(title: String, content: @Composable ColumnScope.() -> Unit) = Column(
    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding().padding(horizontal = 20.dp, vertical = 16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
) {
    Text(title, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(bottom = 4.dp))
    content()
}

@Composable
fun Panel(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) =
    Surface(modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainer) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp), content = content)
    }

/** 오늘 누적 ÷ 목표. */
@Composable
fun GoalBar(totalMs: Long, goalMs: Long, modifier: Modifier = Modifier) {
    val f = if (goalMs > 0) (totalMs.toFloat() / goalMs).coerceIn(0f, 1f) else 0f
    val color = if (f >= 1f) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary
    Box(
        modifier.fillMaxWidth().height(10.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant)
            .semantics { contentDescription = "목표 진행"; stateDescription = "${(f * 100).toInt()}퍼센트" },
    ) { Box(Modifier.fillMaxHeight().fillMaxWidth(f).clip(CircleShape).background(color)) }
}

/** 둘 이상 중 하나 고르기. */
@Composable
fun <T> Segments(options: List<T>, selected: T, label: (T) -> String, modifier: Modifier = Modifier, enabled: Boolean = true, onSelect: (T) -> Unit) =
    Row(modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).background(MaterialTheme.colorScheme.surfaceVariant).padding(4.dp)) {
        options.forEach { o ->
            val on = o == selected
            Box(
                Modifier.weight(1f).heightIn(min = 44.dp).clip(RoundedCornerShape(12.dp))
                    .background(if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant)
                    .clickable(enabled = enabled) { onSelect(o) }
                    .semantics { stateDescription = if (on) "선택됨" else "선택 안 됨" },
                Alignment.Center,
            ) {
                Text(
                    label(o), style = MaterialTheme.typography.titleMedium,
                    color = if (on) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }

/** 끝에 닿은 스크롤을 삼켜서 휠을 돌리다 하단 시트가 닫히지 않게 한다. */
private val keepScroll = object : NestedScrollConnection {
    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource) = available
    override suspend fun onPostFling(consumed: Velocity, available: Velocity) = available
}

@Composable
private fun Wheel(count: Int, initial: Int, unit: String, onChange: (Int) -> Unit) {
    val row = 46.dp
    val rowPx = with(LocalDensity.current) { row.toPx() }
    val st = rememberLazyListState(initial.coerceIn(0, count - 1))
    val center by remember { derivedStateOf { (st.firstVisibleItemIndex + if (st.firstVisibleItemScrollOffset > rowPx / 2) 1 else 0).coerceAtMost(count - 1) } }
    val report by rememberUpdatedState(onChange)
    LaunchedEffect(st) { snapshotFlow { center }.collect { report(it) } }
    Row(verticalAlignment = Alignment.CenterVertically) {
        LazyColumn(
            Modifier.width(76.dp).height(row * 3).nestedScroll(keepScroll)
                .semantics { contentDescription = unit; stateDescription = "$center$unit" },
            state = st, contentPadding = PaddingValues(vertical = row), flingBehavior = rememberSnapFlingBehavior(st),
        ) {
            items(count) { i ->
                Box(Modifier.fillMaxWidth().height(row), Alignment.Center) {
                    Text(
                        "%02d".format(i), style = MaterialTheme.typography.headlineMedium,
                        fontWeight = if (i == center) FontWeight.Bold else FontWeight.Normal,
                        color = if (i == center) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                    )
                }
            }
        }
        Text(unit, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** 시·분 휠. [minutes]는 처음 위치로만 쓴다. */
@Composable
fun TimeWheel(minutes: Int, maxHour: Int, onChange: (Int) -> Unit) {
    var h by remember { mutableIntStateOf(minutes / 60) }
    var m by remember { mutableIntStateOf(minutes % 60) }
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(20.dp, Alignment.CenterHorizontally), Alignment.CenterVertically) {
        Wheel(maxHour + 1, h, "시간") { h = it; onChange(h * 60 + m) }
        Wheel(60, m, "분") { m = it; onChange(h * 60 + m) }
    }
}
