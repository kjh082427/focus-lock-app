package app.focuslock.domain

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

const val MAX_DAY_MS = 15 * 60 * 60 * 1000L

/** 상한(15시간) 초과분은 버린다. 오버플로 없이 계산. */
fun addCapped(totalMs: Long, addMs: Long): Long {
    val room = MAX_DAY_MS - totalMs.coerceIn(0, MAX_DAY_MS)
    return totalMs.coerceIn(0, MAX_DAY_MS) + addMs.coerceIn(0, room)
}

fun dateOf(epochMs: Long, zone: ZoneId): LocalDate =
    Instant.ofEpochMilli(epochMs).atZone(zone).toLocalDate()
