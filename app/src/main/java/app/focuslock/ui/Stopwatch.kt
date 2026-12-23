package app.focuslock.ui

import app.focuslock.data.LockMode
import app.focuslock.data.LockState
import app.focuslock.domain.Accrual
import app.focuslock.domain.accrue

/** 잠금 화면 스톱워치 값. 엔진은 ~30초마다만 저장하므로 마지막 저장 이후 시간을 더해 보여 준다. */
fun displayFocusedMs(state: LockState, nowElapsed: Long, nowBootCount: Int): Long {
    val ms = accrue(Accrual(state.focusedMs, state.lastElapsed, state.lastBootCount), nowElapsed, nowBootCount).focusedMs
    val capped = if (state.mode == LockMode.TIMED && state.endAt != null) minOf(ms, state.endAt - state.startedAt) else ms
    return capped.coerceAtLeast(0)
}
