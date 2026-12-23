package app.focuslock.ui

import app.focuslock.data.DailyRecord
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class CalendarModelTest {
    private val today = LocalDate.of(2026, 12, 10)
    private val since = LocalDate.of(2026, 12, 3)
    private fun calendarCells(ym: YearMonth, r: List<DailyRecord>) = calendarCells(ym, r, today, since)

    @Test fun dec2026HasTwoLeadingBlanksAnd31Days() {
        val c = calendarCells(YearMonth.of(2026, 12), emptyList())
        assertEquals(2 + 31, c.size)
        assertTrue(c.take(2).all { it.date == null })
        assertEquals(LocalDate.of(2026, 12, 1), c[2].date)
        assertEquals(LocalDate.of(2026, 12, 31), c.last().date)
    }

    @Test fun dayStates() {
        val rs = listOf(
            DailyRecord("2026-12-05", 7_200_000L, 7_200_000L, starAwarded = true),
            DailyRecord("2026-12-06", 60_000L, 7_200_000L),
        )
        val by = calendarCells(YearMonth.of(2026, 12), rs).filter { it.date != null }.associateBy { it.date!!.dayOfMonth }
        assertEquals(DayState.DONE, by[5]!!.state); assertEquals(7_200_000L, by[5]!!.goalMs)
        assertEquals(DayState.MISSED, by[6]!!.state); assertEquals(60_000L, by[6]!!.totalMs)
        assertEquals(DayState.MISSED, by[7]!!.state) // 잠금을 안 한 지난 날도 미달
        assertEquals(DayState.NONE, by[2]!!.state)   // 앱을 쓰기 전
        assertEquals(DayState.TODAY, by[10]!!.state)
        assertEquals(DayState.NONE, by[11]!!.state)  // 미래
    }

    @Test fun todayTurnsDoneAsSoonAsGoalIsMet() {
        val r = DailyRecord("2026-12-10", 7_200_000L, 7_200_000L, starAwarded = true)
        assertEquals(DayState.DONE, calendarCells(YearMonth.of(2026, 12), listOf(r)).first { it.date == today }.state)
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
