package app.focuslock.platform

/** 허용 앱이 켜진 화면에 떠 있던 시간을 잰다. 접근성 서비스가 알리고 잠금 엔진이 가져간다. */
class AppUseMeter(private val clock: () -> Long) {
    private var inApp = false
    private var screenOn = true
    private var since: Long? = null
    private var sum = 0L

    @Synchronized fun foreground(chosen: Boolean) { inApp = chosen; update() }
    @Synchronized fun screen(on: Boolean) { screenOn = on; update() }
    @Synchronized fun take(): Long { settle(); return sum.also { sum = 0 } }

    private fun update() { settle(); since = if (inApp && screenOn) clock() else null }
    private fun settle() { since?.let { val t = clock(); sum += (t - it).coerceAtLeast(0); since = t } }
}
