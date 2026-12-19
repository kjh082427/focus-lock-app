package app.focuslock.platform

/** 우리 apply가 일으킨 DND 변경 방송에 다시 반응해 무한 반복하지 않게 막는다. */
class ReapplyGuard(private val windowMs: Long = 1_000) {
    private var lastApplied: Long? = null

    fun shouldReapply(lockActive: Boolean, nowMs: Long): Boolean {
        if (!lockActive) return false
        val last = lastApplied ?: return true
        return nowMs - last >= windowMs
    }

    fun markApplied(nowMs: Long) { lastApplied = nowMs }
}
