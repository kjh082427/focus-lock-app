package app.focuslock.ui

import app.focuslock.data.DailyRecord
import java.time.LocalDate
import java.time.YearMonth

/** DONE 목표 달성, MISSED 지난 날 중 미달(잠금을 안 한 날 포함), TODAY 진행 중, NONE 미래·사용 전. */
enum class DayState { DONE, MISSED, TODAY, NONE }

data class CalendarCell(val date: LocalDate?, val totalMs: Long, val goalMs: Long?, val state: DayState)

/** 한 주는 일요일 시작(한국 달력 관례). 1일 앞은 date=null 빈칸. [since]: 앱을 쓰기 시작한 날. */
fun calendarCells(ym: YearMonth, records: List<DailyRecord>, today: LocalDate, since: LocalDate): List<CalendarCell> {
    val byDate = records.associateBy { it.date }
    val blanks = ym.atDay(1).dayOfWeek.value % 7 // 일=7→0, 월=1 …
    return List(blanks) { CalendarCell(null, 0, null, DayState.NONE) } +
        (1..ym.lengthOfMonth()).map {
            val d = ym.atDay(it)
            val r = byDate[d.toString()]
            val state = when {
                r?.starAwarded == true -> DayState.DONE
                d == today -> DayState.TODAY
                d < today && d >= since -> DayState.MISSED
                else -> DayState.NONE
            }
            CalendarCell(d, r?.totalMs ?: 0L, r?.goalMs, state)
        }
}
