package app.focuslock.ui

import app.focuslock.data.DailyRecord
import java.time.LocalDate
import java.time.YearMonth

data class CalendarCell(val date: LocalDate?, val totalMs: Long, val star: Boolean)

/** 한 주는 일요일 시작(한국 달력 관례). 1일 앞은 date=null 빈칸. */
fun calendarCells(ym: YearMonth, records: List<DailyRecord>): List<CalendarCell> {
    val byDate = records.associateBy { it.date }
    val blanks = ym.atDay(1).dayOfWeek.value % 7 // 일=7→0, 월=1 …
    return List(blanks) { CalendarCell(null, 0, false) } +
        (1..ym.lengthOfMonth()).map {
            val d = ym.atDay(it)
            val r = byDate[d.toString()]
            CalendarCell(d, r?.totalMs ?: 0L, r?.starAwarded ?: false)
        }
}
