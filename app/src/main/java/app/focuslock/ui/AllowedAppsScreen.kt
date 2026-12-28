package app.focuslock.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import app.focuslock.platform.AllowedApps
import app.focuslock.platform.AppInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun AllowedAppsScreen(onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    val chosen by AllowedApps.chosen.collectAsState()
    var query by remember { mutableStateOf("") }
    // 켜 둔 앱을 위로. 누르는 동안 줄이 움직이지 않게 처음 열 때의 순서를 지킨다.
    val apps by produceState<List<AppInfo>?>(null) {
        value = withContext(Dispatchers.IO) { val on = AllowedApps.chosen.value; AllowedApps.choosable().sortedByDescending { it.pkg in on } }
    }
    Column(Modifier.fillMaxSize().systemBarsPadding().padding(horizontal = 20.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        TextButton(onBack) { Text("‹ 뒤로") }
        Text("허용할 앱", style = MaterialTheme.typography.headlineSmall)
        Text("켜 둔 앱은 잠금 중에도 쓸 수 있습니다. 쓴 시간은 결과 화면에 따로 나옵니다.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(), placeholder = { Text("앱 이름 찾기") }, singleLine = true)
        LazyColumn(Modifier.weight(1f)) {
            if (query.isBlank()) {
                item { AppRow("전화", "항상 켜짐", true, null, {}) }
                item { AppRow("문자", "항상 켜짐", true, null, {}) }
            }
            if (apps == null) item { Text("앱 목록을 읽는 중…", Modifier.padding(16.dp), color = MaterialTheme.colorScheme.onSurfaceVariant) }
            items(apps.orEmpty().filter { it.label.contains(query.trim(), ignoreCase = true) }, { it.pkg }) { a ->
                AppRow(a.label, null, a.pkg in chosen, a.pkg) { AllowedApps.set(a.pkg, it) }
            }
        }
    }
}

/** [pkg]가 null이면 바꿀 수 없는 줄. */
@Composable
private fun AppRow(label: String, note: String?, on: Boolean, pkg: String?, onChange: (Boolean) -> Unit) = Row(
    Modifier.fillMaxWidth().toggleable(on, enabled = pkg != null, role = Role.Switch, onValueChange = onChange).padding(vertical = 10.dp),
    Arrangement.spacedBy(14.dp), Alignment.CenterVertically,
) {
    if (pkg != null) AppIcon(pkg, 40.dp) else Spacer(Modifier.size(40.dp))
    Column(Modifier.weight(1f)) {
        Text(label, style = MaterialTheme.typography.titleMedium)
        note?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
    Switch(on, null, enabled = pkg != null)
}

@Composable
fun AppIcon(pkg: String, size: Dp) {
    val pm = LocalContext.current.packageManager
    val icon by produceState<ImageBitmap?>(null, pkg) {
        value = withContext(Dispatchers.IO) { runCatching { pm.getApplicationIcon(pkg).toBitmap(120, 120).asImageBitmap() }.getOrNull() }
    }
    Box(Modifier.size(size)) { icon?.let { Image(it, null, Modifier.fillMaxSize()) } }
}
