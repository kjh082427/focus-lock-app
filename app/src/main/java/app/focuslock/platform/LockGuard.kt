package app.focuslock.platform

/**
 * 막아야 할 앱이 뜬 뒤 잠금 화면이 자리를 잡을 때까지 지켜본다.
 * 잠금 화면이 올라오는 도중에 홈이 또 눌리면 실행이 취소되는데, 홈 화면은 창이 바뀐 적이 없어 새 이벤트가 오지 않는다.
 * 그래서 이벤트만 믿지 않고 [check]로 다시 본다.
 */
class LockGuard {
    private var calm = 0
    var watching = false; private set

    fun watch() { watching = true; calm = 0 }
    fun clear() { watching = false }

    /** 잠금 화면을 다시 띄워야 하면 true. [CALM]번 이어서 앞에 있으면 그만 지켜본다. */
    fun check(lockOnTop: Boolean): Boolean {
        if (!watching) return false
        if (!lockOnTop) { calm = 0; return true }
        if (++calm >= CALM) watching = false
        return false
    }

    companion object { const val CALM = 3 }
}
