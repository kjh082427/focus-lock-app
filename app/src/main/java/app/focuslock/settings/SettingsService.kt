package app.focuslock.settings

import app.focuslock.data.Repository
import app.focuslock.domain.MAX_DAY_MS
import java.time.LocalDate

class SettingsService(private val repo: Repository, private val today: () -> LocalDate) {
    private val pinRegex = Regex("[0-9]{4}")

    /** 현재 비밀번호 없이 언제든 재설정 가능(명세). */
    suspend fun setPin(pin: String, confirm: String): Result<Unit> {
        if (repo.lockState().active) return lockedFailure()
        if (!pinRegex.matches(pin)) return Result.failure(IllegalArgumentException("비밀번호는 숫자 4자리여야 합니다"))
        if (pin != confirm) return Result.failure(IllegalArgumentException("비밀번호 확인이 일치하지 않습니다"))
        val salt = PinHasher.newSalt()
        repo.saveSettings(repo.settings().copy(pinHash = PinHasher.hash(pin, salt), pinSalt = salt))
        return Result.success(Unit)
    }

    suspend fun hasPin(): Boolean = repo.settings().pinHash != null

    /** 오입력 횟수는 제한하지도 세지도 않는다. */
    suspend fun checkPin(pin: String): Boolean {
        val s = repo.settings()
        val h = s.pinHash ?: return false
        val salt = s.pinSalt ?: return false
        return PinHasher.hash(pin, salt) == h
    }

    private fun lockedFailure(): Result<Unit> = Result.failure(IllegalStateException("잠금 중에는 변경할 수 없습니다"))

    suspend fun setDailyGoal(ms: Long): Result<Unit> {
        if (repo.lockState().active) return lockedFailure()
        if (ms <= 0) return Result.failure(IllegalArgumentException("목표는 0보다 커야 합니다"))
        if (ms > MAX_DAY_MS) return Result.failure(IllegalArgumentException("목표는 최대 15시간입니다"))
        val date = today().toString()
        return repo.inTransaction {
            val s = repo.settings()
            if (s.goalChangedDate == date) {
                Result.failure(IllegalStateException("목표는 하루에 한 번만 변경할 수 있습니다"))
            } else {
                repo.saveSettings(s.copy(dailyGoalMs = ms, goalChangedDate = date))
                repo.dailyRecord(date)?.let { repo.saveDaily(it.copy(goalMs = ms)) }
                Result.success(Unit)
            }
        }
    }
}
