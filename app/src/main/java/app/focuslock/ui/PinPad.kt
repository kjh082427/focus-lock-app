package app.focuslock.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import app.focuslock.platform.AppGraph
import kotlinx.coroutines.launch

/**
 * 전체 화면 숫자 4자리 패드. 4자리가 차면 바로 [onComplete], 오류 문구를 돌려주면 흔들고 다시 받는다.
 * 입력값은 화면·로그·저장 상태에 남기지 않는다(점으로만 표시).
 */
@Composable
fun PinPad(title: String, hint: String = " ", onCancel: (() -> Unit)?, onComplete: suspend (String) -> String?) {
    var digits by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    val shake = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    if (onCancel != null) BackHandler(onBack = onCancel)
    fun press(d: String) {
        if (busy || digits.length == 4) return
        error = null; digits += d
        if (digits.length == 4) scope.launch {
            busy = true
            val e = onComplete(digits)
            digits = ""; error = e; busy = false
            if (e != null) for (x in listOf(-14f, 14f, -8f, 8f, 0f)) shake.animateTo(x, tween(50))
        }
    }
    Column(Modifier.fillMaxSize().systemBarsPadding().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.fillMaxWidth().height(48.dp)) { onCancel?.let { TextButton(it) { Text("취소") } } }
        Spacer(Modifier.weight(1f))
        Text(title, style = MaterialTheme.typography.headlineSmall)
        Row(
            Modifier.padding(vertical = 22.dp).offset { IntOffset(shake.value.dp.roundToPx(), 0) }
                .semantics { contentDescription = "${digits.length}자리 입력됨" },
            Arrangement.spacedBy(18.dp),
        ) {
            repeat(4) { i ->
                Box(Modifier.size(16.dp).background(
                    if (i < digits.length) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant, CircleShape))
            }
        }
        Text(
            error ?: hint, textAlign = TextAlign.Center,
            color = if (error != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.weight(1f))
        listOf(listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9"), listOf("", "0", "⌫")).forEach { row ->
            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), Arrangement.SpaceEvenly) {
                row.forEach { key ->
                    Box(
                        Modifier.size(76.dp).clip(CircleShape).then(
                            if (key.isEmpty()) Modifier else Modifier
                                .background(if (key == "⌫") MaterialTheme.colorScheme.background else MaterialTheme.colorScheme.surfaceContainer)
                                .clickable { if (key == "⌫") digits = digits.dropLast(1) else press(key) }
                                .semantics { contentDescription = if (key == "⌫") "지우기" else key },
                        ),
                        Alignment.Center,
                    ) { Text(key, style = MaterialTheme.typography.headlineMedium) }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
    }
}

/** 새 비밀번호 → 한 번 더. 두 번이 다르면 처음부터. */
@Composable
fun PinSetup(onCancel: (() -> Unit)?, onDone: () -> Unit) {
    var first by remember { mutableStateOf<String?>(null) }
    var hint by remember { mutableStateOf("잠금을 풀어 줄 분이 정해 주세요") }
    val f = first
    if (f == null) key(hint) { PinPad("새 비밀번호 4자리", hint, onCancel) { first = it; null } }
    else key(f) {
        PinPad("한 번 더 입력", "같은 번호를 다시 눌러 주세요", { first = null }) { pin ->
            if (pin != f) { hint = "두 번호가 다릅니다. 처음부터 다시 입력해 주세요"; first = null; null }
            else AppGraph.settings.setPin(f, pin).fold({ onDone(); null }, { it.message ?: "처리하지 못했습니다" })
        }
    }
}
