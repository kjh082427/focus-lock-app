package app.focuslock.platform

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LaunchThrottleTest {
    private val own = "app.focuslock"

    @Test fun samePackageWithin300msSuppressed() {
        val t = LaunchThrottle()
        assertTrue(t.shouldLaunch("a", own, 1000))
        assertFalse(t.shouldLaunch("a", own, 1200))
    }

    @Test fun differentPackageWithin300msLaunched() {
        val t = LaunchThrottle()
        assertTrue(t.shouldLaunch("a", own, 1000))
        assertTrue(t.shouldLaunch("b", own, 1100))
    }

    @Test fun samePackageAfter300msLaunched() {
        val t = LaunchThrottle()
        assertTrue(t.shouldLaunch("a", own, 1000))
        assertTrue(t.shouldLaunch("a", own, 1300))
    }

    @Test fun ownEventResetsThrottle() {
        val t = LaunchThrottle()
        assertTrue(t.shouldLaunch("a", own, 1000))
        assertFalse(t.shouldLaunch(own, own, 1050))
        assertTrue(t.shouldLaunch("a", own, 1100))
    }
}
