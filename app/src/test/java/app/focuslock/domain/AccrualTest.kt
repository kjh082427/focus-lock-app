package app.focuslock.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class AccrualTest {
    private val prev = Accrual(focusedMs = 1_000, lastElapsed = 100_000, bootCount = 5)

    @Test fun sameBoot30s() {
        assertEquals(Accrual(31_000, 130_000, 5), accrue(prev, 130_000, 5))
    }

    @Test fun sameBootLongGapStillCounts() {
        assertEquals(Accrual(601_000, 700_000, 5), accrue(prev, 700_000, 5))
    }

    @Test fun bootCountChangedAddsOnlyTimeSinceBoot() {
        assertEquals(Accrual(1_000 + 40_000, 40_000, 6), accrue(prev, 40_000, 6))
    }

    @Test fun elapsedWentBackwardTreatedAsReboot() {
        assertEquals(Accrual(1_000 + 40_000, 40_000, 5), accrue(prev, 40_000, 5))
    }
}
