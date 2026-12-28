package app.focuslock.data

import androidx.room.withTransaction
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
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

    suspend fun modeState(): ModeState = db.scene().mode() ?: ModeState()
    fun modeStateFlow(): Flow<ModeState> = db.scene().modeFlow().map { it ?: ModeState() }
    suspend fun saveModeState(m: ModeState) = db.scene().putMode(m)
    fun placementsFlow(): Flow<List<Placement>> = db.scene().placementsFlow()
    suspend fun place(p: Placement) = db.scene().place(p)
    suspend fun unplace(itemId: String) = db.scene().unplace(itemId)

    suspend fun <T> inTransaction(block: suspend () -> T): T = db.withTransaction(block)

    /** 잠금 확인과 쓰기를 한 트랜잭션에서 — 연타·동시 호출에도 한 번만 반영된다. */
    suspend fun whenUnlocked(block: suspend () -> Result<Unit>): Result<Unit> = inTransaction {
        if (lockState().active) Result.failure(IllegalStateException("잠금 중에는 바꿀 수 없습니다")) else block()
    }

    /** 사기: 모든 모드가 잔액 하나를 같이 쓴다. [whenUnlocked] 안에서만 부른다. */
    suspend fun purchase(itemId: String, owner: String, price: Long, date: String, now: Long): Result<Unit> {
        if (hasItem(itemId)) return Result.failure(IllegalStateException("이미 갖고 있습니다"))
        if (cashBalance() < price) return Result.failure(IllegalStateException("캐시가 모자랍니다"))
        addLedger(CashLedger(date = date, delta = -price, reason = "PURCHASE"))
        addPurchase(Purchase(itemId, owner, now))
        return Result.success(Unit)
    }
}
