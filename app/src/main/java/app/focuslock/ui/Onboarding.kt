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
import app.focuslock.platform.AppGraph
import app.focuslock.platform.FocusAccessibilityService
import kotlinx.coroutines.delay

data class SetupStatus(
    val accessibility: Boolean, val dnd: Boolean, val battery: Boolean, val alarm: Boolean, val notif: Boolean,
    /** 설정에는 켜져 있는데 실제로는 멈춘 상태(강제 종료 뒤 등). */
    val stalled: Boolean = false,
) {
    /** 홈에 보여 줄 경고. 다 켜졌으면 null. */
    val warning: String? get() = if (stalled) "접근성이 멈춰 있습니다. 눌러서 다시 켜기" else missing?.let { "$it 권한이 꺼져 있습니다. 눌러서 켜기" }
    private val missing: String? get() = when {
        !accessibility -> "접근성"
        !dnd -> "방해 금지 접근"
        !battery -> "배터리 최적화 제외"
        !alarm -> "정확한 알람"
        !notif -> "알림"
        else -> null
    }
}

/** [alive]: 접근성 서비스가 실제로 연결돼 있는지. */
fun readSetup(c: Context, alive: Boolean): SetupStatus {
    val me = ComponentName(c, FocusAccessibilityService::class.java)
    val enabled = Settings.Secure.getString(c.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES).orEmpty()
        .split(':').any { ComponentName.unflattenFromString(it) == me }
    return SetupStatus(
        accessibility = enabled && alive, stalled = enabled && !alive,
        dnd = c.getSystemService(NotificationManager::class.java).isNotificationPolicyAccessGranted,
        battery = c.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(c.packageName),
        alarm = c.getSystemService(AlarmManager::class.java).canScheduleExactAlarms(),
        notif = c.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED,
    )
}

/** 다른 앱을 실제로 막을 수 있는 상태인지. 앱이 막 켜졌을 때는 서비스가 조금 늦게 붙으므로 잠깐은 멈춘 것으로 보지 않는다. */
@Composable
fun blockerAlive(): Boolean {
    val connected by FocusAccessibilityService.connected.collectAsState()
    return produceState(true, connected) { if (!connected) delay(AppGraph.BLOCKER_WAIT_MS); value = connected }.value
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
        Step(
            if (status.stalled) "접근성 다시 켜기" else "접근성 켜기",
            if (status.stalled) "설정에는 켜져 있지만 작동하지 않아 다른 앱을 막을 수 없습니다. 설정의 '설치된 앱'에서 '집중 잠금'을 껐다가 다시 켜 주세요."
            else "잠금 중에 다른 앱을 막으려면 필요합니다. 설정의 '설치된 앱'에서 '집중 잠금'을 켜 주세요. 화면 내용은 읽지 않습니다.", "설정 열기",
        ) {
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
