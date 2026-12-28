package app.focuslock.platform

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LockGuardTest {
    private val g = LockGuard()

    @Test fun relaunchesUntilLockIsOnTop() {
        g.watch()
        // 홈 연타로 첫 실행이 취소되면 새 창 이벤트가 오지 않는다. 그래도 계속 다시 띄워야 한다.
        repeat(3) { assertTrue(g.check(lockOnTop = false)) }
        assertFalse(g.check(lockOnTop = true)); assertTrue(g.watching)
    }

    @Test fun catchesHomePressedRightAfterLockCameUp() {
        g.watch(); g.check(lockOnTop = true)
        assertTrue(g.check(lockOnTop = false))
    }

    @Test fun stopsOnceLockStays() {
        g.watch(); repeat(LockGuard.CALM) { assertFalse(g.check(lockOnTop = true)) }
        assertFalse(g.watching); assertFalse(g.check(lockOnTop = false))
    }

    @Test fun leavesAllowedAppAlone() {
        g.watch(); g.clear()
        assertFalse(g.watching); assertFalse(g.check(lockOnTop = false))
    }
}
