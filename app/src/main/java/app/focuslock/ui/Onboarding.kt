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
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.focuslock.platform.FocusAccessibilityService

data class SetupStatus(
    val accessibility: Boolean, val dnd: Boolean, val battery: Boolean, val alarm: Boolean, val notif: Boolean,
) {
    /** 꺼진 첫 권한의 이름. 다 켜졌으면 null. */
    val missing: String? get() = when {
        !accessibility -> "접근성"
        !dnd -> "방해 금지 접근"
        !battery -> "배터리 최적화 제외"
        !alarm -> "정확한 알람"
        !notif -> "알림"
        else -> null
    }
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

private class Step(val title: String, val why: String, val button: String, val action: () -> Unit)

/** 처음 빠진 항목 하나만 전체 화면으로 보여 준다. 설정에서 켜고 돌아오면 저절로 다음 단계가 된다. */
@Composable
fun OnboardingScreen(status: SetupStatus, hasPin: Boolean, onPinSet: () -> Unit) {
    val c = LocalContext.current
    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    fun open(i: Intent) { runCatching { c.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } }
    val pkg = Uri.parse("package:${c.packageName}")
    val steps = listOf(
        Step("접근성 켜기", "잠금 중에 다른 앱을 막으려면 필요합니다. 설정의 '설치된 앱'에서 '집중 잠금'을 켜 주세요. 화면 내용은 읽지 않습니다.", "설정 열기") {
            open(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        },
        Step("방해 금지 접근 허용", "잠금 중에 알림이 화면을 켜지 않게 하는 데 필요합니다. 목록에서 '집중 잠금'을 허용해 주세요.", "설정 열기") {
            open(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))
        },
        Step("배터리 최적화 제외", "잠금이 중간에 꺼지지 않게 합니다.\n\n삼성폰은 설정에서 '사용하지 않는 앱 자동 비활성화'도 끄고, 최근 앱 화면에서 이 앱을 고정해 주세요.", "허용하기") {
            open(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, pkg))
        },
        Step("정확한 알람 허용", "시간 잠금을 정한 시각에 끝내는 데 필요합니다.", "설정 열기") {
            open(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, pkg))
        },
        Step("알림 허용", "잠금 중이라는 표시를 띄워 잠금을 유지합니다.", "허용하기") { notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
    )
    val now = listOf(status.accessibility, status.dnd, status.battery, status.alarm, status.notif, hasPin).indexOf(false)
    if (now == 5) { PinSetup(null, onPinSet); return }
    val step = steps.getOrNull(now) ?: return
    Column(Modifier.fillMaxSize().systemBarsPadding().padding(24.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            repeat(6) { i ->
                Box(Modifier.weight(1f).height(6.dp).background(
                    if (i <= now) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant, CircleShape))
            }
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), Arrangement.spacedBy(16.dp, Alignment.CenterVertically)) {
            Text("${now + 1} / 6", color = MaterialTheme.colorScheme.secondary, style = MaterialTheme.typography.titleMedium)
            Text(step.title, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Text(step.why, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        PrimaryButton(step.button, onClick = step.action)
    }
}
