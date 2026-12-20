package app.focuslock.data

import androidx.room.withTransaction
import kotlinx.coroutines.flow.Flow
import java.time.YearMonth

class Repository(private val db: AppDatabase) {
    suspend fun lockState(): LockState = db.lockState().get() ?: LockState().also { db.lockState().put(it) }
    /** 행이 아직 없으면 null. */
    fun lockStateFlow(): Flow<LockState?> = db.lockState().flow()
    suspend fun saveLockState(s: LockState) = db.lockState().put(s)

    suspend fun settings(): Settings = db.settings().get() ?: Settings().also { db.settings().put(it) }
    suspend fun saveSettings(s: Settings) = db.settings().put(s)

    suspend fun dailyRecord(date: String): DailyRecord? = db.daily().get(date)
    suspend fun saveDaily(r: DailyRecord) = db.daily().put(r)
    fun dailyRecordsInMonth(ym: YearMonth): Flow<List<DailyRecord>> =
        db.daily().between(ym.atDay(1).toString(), ym.atEndOfMonth().toString())

    suspend fun addSession(s: FocusSession) = db.sessions().add(s)

    suspend fun cashBalance(): Long = db.ledger().balance()
    fun cashBalanceFlow(): Flow<Long> = db.ledger().balanceFlow()
    suspend fun addLedger(e: CashLedger) = db.ledger().add(e)

    suspend fun <T> inTransaction(block: suspend () -> T): T = db.withTransaction(block)
}
