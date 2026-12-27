package app.focuslock.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy.Companion.ABORT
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
    @Query("SELECT MIN(date) FROM DailyRecord") suspend fun firstDate(): String?
    @Query("SELECT * FROM DailyRecord WHERE date BETWEEN :from AND :to ORDER BY date")
    fun between(from: String, to: String): Flow<List<DailyRecord>>
}

@Dao
interface LedgerDao {
    @Insert suspend fun add(e: CashLedger)
    @Query("SELECT COALESCE(SUM(delta), 0) FROM CashLedger") suspend fun balance(): Long
    @Query("SELECT COALESCE(SUM(delta), 0) FROM CashLedger") fun balanceFlow(): Flow<Long>
    @Query("SELECT COUNT(*) FROM CashLedger WHERE reason = :reason") suspend fun countReason(reason: String): Int
}

@Dao
interface CharacterDao {
    @Query("SELECT * FROM CharacterProfile WHERE id = 1") suspend fun get(): CharacterProfile?
    @Query("SELECT * FROM CharacterProfile WHERE id = 1") fun flow(): Flow<CharacterProfile?>
    @Insert(onConflict = REPLACE) suspend fun put(p: CharacterProfile)
}

@Dao
interface PurchaseDao {
    @Insert(onConflict = ABORT) suspend fun add(p: Purchase)
    @Query("SELECT itemId FROM Purchase WHERE cls = :cls") suspend fun owned(cls: String): List<String>
    @Query("SELECT itemId FROM Purchase WHERE cls = :cls") fun ownedFlow(cls: String): Flow<List<String>>
    @Query("SELECT COUNT(*) > 0 FROM Purchase WHERE itemId = :itemId") suspend fun has(itemId: String): Boolean
}

@Dao
interface EquippedDao {
    @Query("SELECT * FROM Equipped WHERE cls = :cls") suspend fun forClass(cls: String): List<Equipped>
    @Query("SELECT * FROM Equipped WHERE cls = :cls") fun forClassFlow(cls: String): Flow<List<Equipped>>
    @Insert(onConflict = REPLACE) suspend fun put(e: Equipped)
    @Query("DELETE FROM Equipped WHERE cls = :cls AND slot = :slot") suspend fun remove(cls: String, slot: String)
}

@Dao
interface SceneDao {
    @Query("SELECT * FROM ModeState WHERE id = 1") suspend fun mode(): ModeState?
    @Query("SELECT * FROM ModeState WHERE id = 1") fun modeFlow(): Flow<ModeState?>
    @Insert(onConflict = REPLACE) suspend fun putMode(m: ModeState)
    @Query("SELECT * FROM Placement") fun placementsFlow(): Flow<List<Placement>>
    @Insert(onConflict = REPLACE) suspend fun place(p: Placement)
    @Query("DELETE FROM Placement WHERE itemId = :itemId") suspend fun unplace(itemId: String)
}
