package app.focuslock.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.background
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/** 숫자 4자리 패드. 입력값은 화면·로그·저장 상태에 남기지 않는다(점으로만 표시). */
@Composable
fun PinPad(title: String, error: String?, onComplete: (String) -> Unit, onCancel: () -> Unit, onTyping: () -> Unit = {}) {
    var digits by remember { mutableStateOf("") }
    fun press(d: String) {
        onTyping()
        val n = digits + d
        if (n.length == 4) { digits = ""; onComplete(n) } else digits = n
    }
    Column(Modifier.fillMaxWidth().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(title, style = MaterialTheme.typography.titleLarge)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            repeat(4) { i ->
                Box(Modifier.size(16.dp).background(
                    if (i < digits.length) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant, CircleShape))
            }
        }
        Text(error ?: " ", color = MaterialTheme.colorScheme.error)
        listOf(listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9"), listOf("취소", "0", "⌫")).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                row.forEach { k ->
                    OutlinedButton(
                        onClick = { when (k) { "취소" -> onCancel(); "⌫" -> digits = digits.dropLast(1); else -> press(k) } },
                        modifier = Modifier.size(width = 88.dp, height = 56.dp),
                    ) { Text(k) }
                }
            }
        }
    }
}
