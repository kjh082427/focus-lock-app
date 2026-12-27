package app.focuslock.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import app.focuslock.domain.bandOf
import app.focuslock.lock.FinishResult

@Composable
fun ResultScreen(result: FinishResult, onDone: () -> Unit) {
    BackHandler(onBack = onDone)
    val dim = MaterialTheme.colorScheme.onSurfaceVariant
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).systemBarsPadding().padding(24.dp)) {
        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
            Arrangement.spacedBy(10.dp, Alignment.CenterVertically), Alignment.CenterHorizontally,
        ) {
            Text("이번 집중", color = dim)
            Text(formatTotal(result.focusedMs), style = MaterialTheme.typography.displayLarge)
            Text("오늘 누적  ${formatTotal(result.todayTotalMs)}", style = MaterialTheme.typography.titleMedium, color = dim)
            if (result.allowedMs >= 1000) Text("허용 앱 사용  ${formatTotal(result.allowedMs)}", color = dim)
            if (result.snowmen > 0) Text("눈사람 ${result.snowmen}개 완성!", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.secondary)
            Spacer(Modifier.height(18.dp))
            Message(bandOf(result.focusedMs), result.message)
            if (result.starAwarded) { Spacer(Modifier.height(10.dp)); GoalCard(result.cashAwarded) }
        }
        PrimaryButton("확인", onClick = onDone)
    }
}

/** 높은 구간일수록 조금씩 더 꾸민다. 읽기를 방해하지 않는 정도까지만. */
@Composable
private fun Message(band: Int, text: String) {
    val cs = MaterialTheme.colorScheme
    val shape = MaterialTheme.shapes.medium
    val box = when (band) {
        1, 2 -> Modifier
        3 -> Modifier.border(1.dp, cs.secondary.copy(alpha = .5f), shape)
        4 -> Modifier.border(1.5.dp, cs.onSurfaceVariant, shape)
        5 -> Modifier.background(cs.primary.copy(alpha = .10f), shape)
        else -> Modifier.background(cs.primary.copy(alpha = .16f), shape).border(2.dp, cs.primary, shape)
    }
    val color = when (band) { 1, 2 -> cs.onSurfaceVariant; 3 -> cs.secondary; 4 -> cs.onSurface; else -> cs.primary }
    Column(box.padding(horizontal = 20.dp, vertical = 14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        if (band == 6) Text("✦  ✦  ✦", color = cs.primary)
        Text(
            "\"$text\"", color = color, textAlign = TextAlign.Center, style = MaterialTheme.typography.titleMedium,
            fontWeight = if (band >= 5) FontWeight.Bold else FontWeight.Medium,
            textDecoration = if (band == 2) TextDecoration.Underline else null,
        )
    }
}

/** 목표를 처음 채운 잠금에서만 보인다. 빛이 한 번 퍼지고 멈춘다. */
@Composable
private fun GoalCard(cash: Int) {
    val cs = MaterialTheme.colorScheme
    val glow = remember { Animatable(0f) }
    LaunchedEffect(Unit) { glow.animateTo(1f, tween(1100)) }
    Row(
        Modifier.fillMaxWidth().drawBehind {
            val g = glow.value
            val grow = 22.dp.toPx() * g
            drawRoundRect(
                cs.primary.copy(alpha = .45f * (1 - g)), Offset(-grow, -grow),
                Size(size.width + grow * 2, size.height + grow * 2), CornerRadius(20.dp.toPx() + grow),
            )
        }.background(cs.primary, MaterialTheme.shapes.large).padding(20.dp),
        Arrangement.SpaceBetween, Alignment.CenterVertically,
    ) {
        Text("목표 달성!", style = MaterialTheme.typography.titleLarge, color = cs.onPrimary)
        Text("+$cash", style = MaterialTheme.typography.titleLarge, color = cs.onPrimary)
    }
}
