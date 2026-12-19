package app.focuslock.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

@Composable
fun NumField(value: String, onChange: (String) -> Unit, label: String, modifier: Modifier = Modifier, mask: Boolean = false, maxLen: Int = 4) =
    OutlinedTextField(
        value, { v -> if (v.length <= maxLen && v.all { it.isDigit() }) onChange(v) },
        modifier, label = { Text(label) }, singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = if (mask) KeyboardType.NumberPassword else KeyboardType.Number),
        visualTransformation = if (mask) PasswordVisualTransformation() else androidx.compose.ui.text.input.VisualTransformation.None,
    )

/** 새 비밀번호 + 재입력 폼. 성공/실패 메시지를 보여 준다. */
@Composable
fun PinForm(button: String, enabled: Boolean = true, onSubmit: suspend (String, String) -> Result<Unit>) {
    var pin by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var msg by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        NumField(pin, { pin = it }, "새 비밀번호 (숫자 4자리)", Modifier.fillMaxWidth(), mask = true)
        NumField(confirm, { confirm = it }, "비밀번호 확인", Modifier.fillMaxWidth(), mask = true)
        Button(enabled = enabled, onClick = {
            scope.launch {
                val r = onSubmit(pin, confirm)
                msg = r.fold({ pin = ""; confirm = ""; "비밀번호가 저장되었습니다" }, { it.message })
            }
        }) { Text(button) }
        msg?.let { Text(it) }
    }
}
