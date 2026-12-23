package app.focuslock.ui

import app.focuslock.data.LockMode
import app.focuslock.data.LockState
import org.junit.Assert.assertEquals
import org.junit.Test

class StopwatchTest {
    private val min = 60_000L
    private fun st(mode: LockMode = LockMode.UNLIMITED, endAt: Long? = null) = LockState(
        active = true, mode = mode, startedAt = 1_000, endAt = endAt,
        focusedMs = 5 * min, lastElapsed = 100_000, lastBootCount = 7,
    )

    @Test fun addsSinceLastTick() = assertEquals(5 * min + 30_000, displayFocusedMs(st(), 130_000, 7))
    @Test fun tenMinutesSinceTick() = assertEquals(15 * min, displayFocusedMs(st(), 100_000 + 10 * min, 7))
    @Test fun rebootAddsOnlyNowElapsed() = assertEquals(5 * min + 20_000, displayFocusedMs(st(), 20_000, 8))
    @Test fun elapsedBackwardsTreatedAsReboot() = assertEquals(5 * min + 50_000, displayFocusedMs(st(), 50_000, 7))
    @Test fun timedCappedAtLockLength() =
        assertEquals(30 * min, displayFocusedMs(st(LockMode.TIMED, 1_000 + 30 * min), 100_000 + 60 * min, 7))
    @Test fun timedBelowCapNotCapped() =
        assertEquals(5 * min + 30_000, displayFocusedMs(st(LockMode.TIMED, 1_000 + 30 * min), 130_000, 7))
    @Test fun unlimitedNotCapped() = assertEquals(5 * min + 600 * min, displayFocusedMs(st(endAt = 2_000), 100_000 + 600 * min, 7))
}
