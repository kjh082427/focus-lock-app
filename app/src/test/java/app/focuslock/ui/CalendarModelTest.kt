package app.focuslock.ui

import app.focuslock.data.DailyRecord
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class CalendarModelTest {
    @Test fun dec2026HasTwoLeadingBlanksAnd31Days() {
        val c = calendarCells(YearMonth.of(2026, 12), emptyList())
        assertEquals(2 + 31, c.size)
        assertTrue(c.take(2).all { it.date == null })
        assertEquals(LocalDate.of(2026, 12, 1), c[2].date)
        assertEquals(LocalDate.of(2026, 12, 31), c.last().date)
    }

    @Test fun starredAndEmptyDays() {
        val r = DailyRecord("2026-12-05", 3_600_000L, 7_200_000L, starAwarded = true)
        val c = calendarCells(YearMonth.of(2026, 12), listOf(r)).filter { it.date != null }
        assertEquals(3_600_000L, c.first { it.date == LocalDate.of(2026, 12, 5) }.totalMs)
        assertTrue(c.first { it.date == LocalDate.of(2026, 12, 5) }.star)
        val e = c.first { it.date == LocalDate.of(2026, 12, 6) }
        assertEquals(0L, e.totalMs); assertFalse(e.star)
    }

    @Test fun leapFebruary2028() {
        // 2028-02-01 is a Tuesday -> 2 blanks
        val c = calendarCells(YearMonth.of(2028, 2), emptyList())
        assertEquals(29, c.count { it.date != null })
        assertEquals(2, c.count { it.date == null })
    }

    @Test fun sundayStartNoBlankWhenFirstIsSunday() {
        // 2026-02-01 is a Sunday
        assertEquals(LocalDate.of(2026, 2, 1), calendarCells(YearMonth.of(2026, 2), emptyList())[0].date)
    }
}
