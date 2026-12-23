package app.focuslock.ui

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import app.focuslock.platform.AppGraph
import app.focuslock.platform.FocusAccessibilityService

data class SetupStatus(
    val accessibility: Boolean, val dnd: Boolean, val battery: Boolean, val alarm: Boolean, val notif: Boolean,
) {
    val ok get() = accessibility && dnd && battery && alarm && notif
}

fun readSetup(c: Context): SetupStatus {
    val me = ComponentName(c, FocusAccessibilityService::class.java)
    val enabled = Settings.Secure.getString(c.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES).orEmpty()
        .split(':').any { ComponentName.unflattenFromString(it) == me }
    return SetupStatus(
        accessibility = enabled,
        dnd = c.getSystemService(NotificationManager::class.java).isNotificationPolicyAccessGranted,
        battery = c.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(c.packageName),
        alarm = c.getSystemService(AlarmManager::class.java).canScheduleExactAlarms(),
        notif = c.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED,
    )
}

@Composable
fun OnboardingScreen(status: SetupStatus, hasPin: Boolean, onPinSet: () -> Unit) {
    val c = LocalContext.current
    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    fun open(i: Intent) { runCatching { c.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } }
    val pkg = Uri.parse("package:${c.packageName}")
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("처음 설정", style = MaterialTheme.typography.headlineSmall)
        Text("아래 항목을 모두 완료해야 잠금을 쓸 수 있습니다.")
        Item("접근성 서비스", status.accessibility, "설정 열기") { open(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
        Item("방해 금지 접근 권한", status.dnd, "설정 열기") { open(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)) }
        Item("배터리 최적화 제외", status.battery, "설정 열기",
            hint = "삼성폰: 설정에서 \"사용하지 않는 앱 자동 비활성화\"를 끄고, 최근 앱에서 이 앱 아이콘을 눌러 \"이 앱 고정\"(앱 고정) 안내를 확인하세요.") {
            open(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, pkg))
        }
        Item("정확한 알람", status.alarm, "설정 열기") { open(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, pkg)) }
        Item("알림 권한", status.notif, "허용") { notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) }
        Text("비밀번호", style = MaterialTheme.typography.titleMedium)
        if (hasPin) Text("설정됨") else {
            Text("잠금 해제에 쓸 숫자 4자리를 정하세요.")
            PinForm("비밀번호 설정") { p, q -> AppGraph.settings.setPin(p, q).onSuccess { onPinSet() } }
        }
    }
}

@Composable
private fun Item(title: String, done: Boolean, button: String, hint: String? = null, onClick: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        Text(if (done) "완료" else "필요")
        hint?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
        if (!done) OutlinedButton(onClick) { Text(button) }
    }
}
