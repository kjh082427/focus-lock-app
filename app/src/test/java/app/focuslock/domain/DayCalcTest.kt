package app.focuslock.domain

import org.junit.Assert.assertEquals
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Test

class DayCalcTest {
    private val h = 60 * 60 * 1000L
    private val seoul = ZoneId.of("Asia/Seoul")

    @Test fun dateOfLocalMidnight() {
        val at2300 = ZonedDateTime.of(2026, 12, 1, 23, 0, 0, 0, seoul).toInstant().toEpochMilli()
        assertEquals(LocalDate.of(2026, 12, 1), dateOf(at2300, seoul))
        assertEquals(LocalDate.of(2026, 12, 2), dateOf(at2300 + 2 * h, seoul))
    }

    @Test fun addCapped() {
        assertEquals(15 * h, addCapped(14 * h, 3 * h))
        assertEquals(15 * h, addCapped(15 * h, 1))
        assertEquals(5 * h, addCapped(2 * h, 3 * h))
        assertEquals(MAX_DAY_MS, addCapped(1 * h, Long.MAX_VALUE))
    }
}
