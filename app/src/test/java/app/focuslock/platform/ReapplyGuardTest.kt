package app.focuslock.platform

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReapplyGuardTest {
    @Test fun inactiveNeverReapplies() {
        assertFalse(ReapplyGuard().shouldReapply(lockActive = false, nowMs = 10_000))
    }

    @Test fun activeOutsideWindowReapplies() {
        val g = ReapplyGuard()
        assertTrue(g.shouldReapply(true, 10_000))
        g.markApplied(10_000)
        assertTrue(g.shouldReapply(true, 11_000))
    }

    @Test fun withinWindowAfterOwnApplySuppressed() {
        val g = ReapplyGuard()
        g.markApplied(10_000)
        assertFalse(g.shouldReapply(true, 10_500))
    }
}
