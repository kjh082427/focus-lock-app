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
    suspend fun firstRecordDate(): String? = db.daily().firstDate()
    fun dailyRecordsInMonth(ym: YearMonth): Flow<List<DailyRecord>> =
        db.daily().between(ym.atDay(1).toString(), ym.atEndOfMonth().toString())

    suspend fun addSession(s: FocusSession) = db.sessions().add(s)

    suspend fun cashBalance(): Long = db.ledger().balance()
    fun cashBalanceFlow(): Flow<Long> = db.ledger().balanceFlow()
    suspend fun addLedger(e: CashLedger) = db.ledger().add(e)

    suspend fun ledgerCount(reason: String): Int = db.ledger().countReason(reason)

    suspend fun characterProfile(): CharacterProfile? = db.character().get()
    fun characterProfileFlow(): Flow<CharacterProfile?> = db.character().flow()
    suspend fun saveCharacterProfile(p: CharacterProfile) = db.character().put(p)

    suspend fun ownedItems(cls: String): List<String> = db.purchases().owned(cls)
    fun ownedItemsFlow(cls: String): Flow<List<String>> = db.purchases().ownedFlow(cls)
    suspend fun hasItem(id: String): Boolean = db.purchases().has(id)
    suspend fun addPurchase(p: Purchase) = db.purchases().add(p)

    suspend fun equipped(cls: String): List<Equipped> = db.equipped().forClass(cls)
    fun equippedFlow(cls: String): Flow<List<Equipped>> = db.equipped().forClassFlow(cls)
    suspend fun putEquipped(e: Equipped) = db.equipped().put(e)
    suspend fun removeEquipped(cls: String, slot: String) = db.equipped().remove(cls, slot)

    suspend fun <T> inTransaction(block: suspend () -> T): T = db.withTransaction(block)
}
