package app.focuslock.lock

import app.focuslock.data.*
import app.focuslock.domain.addCapped
import app.focuslock.domain.cashForStreakDay
import app.focuslock.domain.dateOf
import app.focuslock.domain.messageFor
import app.focuslock.scene.SceneMode
import app.focuslock.scene.snowmenAt
import java.time.ZoneId

data class FinishResult(
    val focusedMs: Long,
    val todayTotalMs: Long,
    val message: String,
    val starAwarded: Boolean,
    val cashAwarded: Int,
    val allowedMs: Long = 0,
    /** 이번 잠금에서 완성한 눈사람 수(눈사람 마을 모드일 때만). */
    val snowmen: Int = 0,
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
            val mode = repo.modeState()
            var snowmen = 0
            if (mode.mode == SceneMode.SNOW.id) {
                val total = mode.villageMs + state.focusedMs
                snowmen = snowmenAt(total) - snowmenAt(mode.villageMs)
                repo.saveModeState(mode.copy(villageMs = total))
            }
            FinishResult(state.focusedMs, rec.totalMs, messageFor(state.focusedMs), award, cash,
                allowedMs = state.allowedMs.coerceIn(0, state.focusedMs), snowmen = snowmen)
        }
}
