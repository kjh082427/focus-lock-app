package app.focuslock.lock

import app.focuslock.data.*
import app.focuslock.domain.addCapped
import app.focuslock.domain.cashForStreakDay
import app.focuslock.domain.dateOf
import app.focuslock.domain.messageFor
import java.time.ZoneId

data class FinishResult(
    val focusedMs: Long,
    val todayTotalMs: Long,
    val message: String,
    val starAwarded: Boolean,
    val cashAwarded: Int,
)

class SessionFinisher(private val repo: Repository, private val zone: ZoneId) {
    suspend fun finish(state: LockState, endedAt: Long, reason: EndReason): FinishResult =
        repo.inTransaction {
            val day = dateOf(state.startedAt, zone)
            val date = day.toString()
            repo.addSession(FocusSession(
                startDate = date, startedAt = state.startedAt, endedAt = endedAt,
                focusedMs = state.focusedMs, endReason = reason,
            ))
            val old = repo.dailyRecord(date) ?: DailyRecord(date, 0, repo.settings().dailyGoalMs)
            var rec = old.copy(totalMs = addCapped(old.totalMs, state.focusedMs))
            var award = false
            var cash = 0
            if (rec.totalMs >= rec.goalMs && !rec.starAwarded) {
                val prev = repo.dailyRecord(day.minusDays(1).toString())
                val streak = if (prev != null && prev.starAwarded) prev.streakDay + 1 else 1
                cash = cashForStreakDay(streak)
                rec = rec.copy(starAwarded = true, streakDay = streak, cashAwarded = cash.toLong())
                repo.addLedger(CashLedger(date = date, delta = cash.toLong(), reason = "GOAL"))
                award = true
            }
            repo.saveDaily(rec)
            FinishResult(state.focusedMs, rec.totalMs, messageFor(state.focusedMs), award, cash)
        }
}
