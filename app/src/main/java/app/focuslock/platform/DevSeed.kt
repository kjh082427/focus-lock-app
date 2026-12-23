package app.focuslock.platform

import app.focuslock.data.CashLedger
import app.focuslock.data.DailyRecord
import app.focuslock.data.Repository
import app.focuslock.settings.SettingsService
import java.time.LocalDate

/** 개발자용 빌드(BuildConfig.DEV)에서만 부른다: 비밀번호 0000, 넉넉한 캐시, 달력 예시 기록. */
object DevSeed {
    const val PIN = "0000"
    private const val CASH = 9_999_999L

    suspend fun run(repo: Repository, settings: SettingsService, today: LocalDate) {
        if (!settings.hasPin()) settings.setPin(PIN, PIN)
        val short = CASH - repo.cashBalance()
        if (short > 0) repo.addLedger(CashLedger(date = today.toString(), delta = short, reason = "DEV"))
        if (repo.firstRecordDate() == null) for (i in 1L..20L) {
            val done = i % 4 != 0L
            repo.saveDaily(DailyRecord(today.minusDays(i).toString(), if (done) 9_000_000 else 1_500_000, 7_200_000, starAwarded = done, streakDay = if (done) 3 else 0))
        }
    }
}
