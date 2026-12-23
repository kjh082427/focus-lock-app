package app.focuslock.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy.Companion.REPLACE
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface LockStateDao {
    @Query("SELECT * FROM LockState WHERE id = 1") suspend fun get(): LockState?
    @Query("SELECT * FROM LockState WHERE id = 1") fun flow(): Flow<LockState?>
    @Insert(onConflict = REPLACE) suspend fun put(s: LockState)
}

@Dao
interface SettingsDao {
    @Query("SELECT * FROM Settings WHERE id = 1") suspend fun get(): Settings?
    @Insert(onConflict = REPLACE) suspend fun put(s: Settings)
}

@Dao
interface SessionDao {
    @Insert suspend fun add(s: FocusSession)
}

@Dao
interface DailyDao {
    @Query("SELECT * FROM DailyRecord WHERE date = :date") suspend fun get(date: String): DailyRecord?
    @Insert(onConflict = REPLACE) suspend fun put(r: DailyRecord)
    @Query("SELECT * FROM DailyRecord WHERE date BETWEEN :from AND :to ORDER BY date")
    fun between(from: String, to: String): Flow<List<DailyRecord>>
}

@Dao
interface LedgerDao {
    @Insert suspend fun add(e: CashLedger)
    @Query("SELECT COALESCE(SUM(delta), 0) FROM CashLedger") suspend fun balance(): Long
    @Query("SELECT COALESCE(SUM(delta), 0) FROM CashLedger") fun balanceFlow(): Flow<Long>
}
