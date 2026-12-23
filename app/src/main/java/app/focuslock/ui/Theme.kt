package app.focuslock.ui

import android.content.Context
import android.graphics.Color as AndroidColor
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.focuslock.data.LockMode
import kotlinx.coroutines.flow.MutableStateFlow

/** 색 값은 UI 설계 §3.2에서 확정된 것. */
enum class AppTheme(val label: String, val dark: Boolean, val colors: ColorScheme) {
    DARK("다크", true, scheme(
        true, bg = 0xFF0F1220, card = 0xFF1A1E31, track = 0xFF2A3049, text = 0xFFF2F4FA, sub = 0xFFA3A9C2,
        point = 0xFFFFD84A, onPoint = 0xFF231C00, accent = 0xFF4AE3B5,
    )),
    LIGHT("라이트", false, scheme(
        false, bg = 0xFFFFF8EC, card = 0xFFFFFFFF, track = 0xFFF0E4D0, text = 0xFF2B2B33, sub = 0xFF6F6A66,
        point = 0xFFFF8A5B, onPoint = 0xFF33130A, accent = 0xFF6C8CFF,
    )),
    MONO("흑백", true, scheme(
        true, bg = 0xFF000000, card = 0xFF141414, track = 0xFF2B2B2B, text = 0xFFFFFFFF, sub = 0xFF9C9C9C,
        point = 0xFFFFFFFF, onPoint = 0xFF000000, accent = 0xFF888888,
    )),
}

private fun scheme(
    dark: Boolean, bg: Long, card: Long, track: Long, text: Long, sub: Long, point: Long, onPoint: Long, accent: Long,
): ColorScheme = (if (dark) darkColorScheme() else lightColorScheme()).copy(
    primary = Color(point), onPrimary = Color(onPoint), primaryContainer = Color(track), onPrimaryContainer = Color(text),
    secondary = Color(accent), onSecondary = Color(bg), secondaryContainer = Color(track), onSecondaryContainer = Color(text),
    background = Color(bg), onBackground = Color(text), surface = Color(bg), onSurface = Color(text),
    surfaceVariant = Color(track), onSurfaceVariant = Color(sub), surfaceTint = Color(card),
    surfaceContainerLowest = Color(card), surfaceContainerLow = Color(card), surfaceContainer = Color(card),
    surfaceContainerHigh = Color(card), surfaceContainerHighest = Color(track),
    outline = Color(sub), outlineVariant = Color(track),
)

private val base = Typography()
/** 숫자가 흔들리지 않게 고정폭 숫자를 쓴다. */
private fun TextStyle.digits() = copy(fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum")
private val type = base.copy(
    displayLarge = base.displayLarge.copy(fontSize = 60.sp, lineHeight = 68.sp).digits(),
    displayMedium = base.displayMedium.copy(fontSize = 48.sp, lineHeight = 56.sp).digits(),
    headlineSmall = base.headlineSmall.copy(fontWeight = FontWeight.Bold),
    titleLarge = base.titleLarge.copy(fontWeight = FontWeight.Bold),
    titleMedium = base.titleMedium.copy(fontWeight = FontWeight.SemiBold),
)
private val shapes = Shapes(small = RoundedCornerShape(10.dp), medium = RoundedCornerShape(16.dp), large = RoundedCornerShape(20.dp))

@Composable
fun FocusTheme(content: @Composable () -> Unit) {
    val theme by UiPrefs.theme.collectAsState()
    MaterialTheme(theme.colors, shapes, type) { Surface(color = MaterialTheme.colorScheme.background, content = content) }
}

/** 상태바·내비게이션바 아이콘 색을 테마에 맞춘다. */
@Composable
fun ComponentActivity.SystemBars() {
    val theme by UiPrefs.theme.collectAsState()
    LaunchedEffect(theme) {
        val style = if (theme.dark) SystemBarStyle.dark(AndroidColor.TRANSPARENT)
        else SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
        enableEdgeToEdge(style, style)
    }
}

/** 화면 취향 값만 둔다(테마, 지난번 잠금 모드·시간). 잃어도 되는 값이라 DB에 넣지 않는다. */
object UiPrefs {
    private lateinit var p: android.content.SharedPreferences
    val theme = MutableStateFlow(AppTheme.DARK)

    fun init(c: Context) {
        p = c.getSharedPreferences("ui", Context.MODE_PRIVATE)
        theme.value = AppTheme.values().firstOrNull { it.name == p.getString("theme", null) } ?: AppTheme.DARK
    }

    fun setTheme(t: AppTheme) { theme.value = t; p.edit().putString("theme", t.name).apply() }

    var lastMode: LockMode
        get() = LockMode.values().firstOrNull { it.name == p.getString("mode", null) } ?: LockMode.TIMED
        set(v) = p.edit().putString("mode", v.name).apply()
    var lastMinutes: Int
        get() = p.getInt("minutes", 60)
        set(v) = p.edit().putInt("minutes", v).apply()
    /** 처음 설정을 한 번 끝냈는지. 그 뒤 권한이 빠지면 온보딩 대신 홈에서 경고한다. */
    var setupDone: Boolean
        get() = p.getBoolean("setupDone", false)
        set(v) = p.edit().putBoolean("setupDone", v).apply()
}
