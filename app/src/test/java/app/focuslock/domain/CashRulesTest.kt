package app.focuslock.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class CashRulesTest {
    @Test fun streak() {
        assertEquals(listOf(100, 110, 130, 160, 200, 250, 300), (1..7).map { cashForStreakDay(it) })
    }
}
