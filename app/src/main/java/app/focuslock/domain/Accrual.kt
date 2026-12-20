package app.focuslock.domain

data class Accrual(val focusedMs: Long, val lastElapsed: Long, val bootCount: Int)

fun accrue(prev: Accrual, nowElapsed: Long, nowBootCount: Int): Accrual {
    val sameBoot = nowBootCount == prev.bootCount && nowElapsed >= prev.lastElapsed
    val add = if (sameBoot) nowElapsed - prev.lastElapsed else nowElapsed
    return Accrual(prev.focusedMs + add, nowElapsed, nowBootCount)
}
