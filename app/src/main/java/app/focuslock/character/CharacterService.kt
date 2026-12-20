package app.focuslock.character

import app.focuslock.data.CashLedger
import app.focuslock.data.CharacterProfile
import app.focuslock.data.Equipped
import app.focuslock.data.Purchase
import app.focuslock.data.Repository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map

data class CharacterState(
    val cls: GameClass?,
    val gender: Gender?,
    val equipped: Map<Slot, String>,
    val owned: Set<String>,
    val balance: Long,
)

const val V2_BONUS_CASH = 300L

class CharacterService(
    private val repo: Repository,
    private val today: () -> String,
    private val now: () -> Long,
) {
    @OptIn(ExperimentalCoroutinesApi::class)
    fun state(): Flow<CharacterState> = repo.characterProfileFlow().flatMapLatest { p ->
        val cls = GameClass.of(p?.selectedClass)
        val gender = Gender.of(p?.gender)
        if (cls == null) {
            repo.cashBalanceFlow().map { CharacterState(null, gender, emptyMap(), emptySet(), it) }
        } else {
            combine(repo.equippedFlow(cls.id), repo.ownedItemsFlow(cls.id), repo.cashBalanceFlow()) { eq, owned, bal ->
                val basics = Slot.values().mapNotNull { ItemCatalog.basic(cls, it)?.id }
                CharacterState(
                    cls, gender,
                    eq.mapNotNull { e -> Slot.values().firstOrNull { it.id == e.slot }?.let { it to e.itemId } }.toMap(),
                    owned.toSet() + basics,
                    bal,
                )
            }
        }
    }

    suspend fun chooseClass(cls: GameClass, gender: Gender): Result<Unit> = guarded {
        repo.saveCharacterProfile(CharacterProfile(selectedClass = cls.id, gender = gender.id))
        if (repo.equipped(cls.id).isEmpty()) {
            for (s in listOf(Slot.BODY, Slot.FEET)) {
                repo.putEquipped(Equipped(cls.id, s.id, ItemCatalog.basic(cls, s)!!.id))
            }
        }
        if (repo.ledgerCount("V2_BONUS") == 0) repo.addLedger(CashLedger(date = today(), delta = V2_BONUS_CASH, reason = "V2_BONUS"))
        Result.success(Unit)
    }

    suspend fun buy(itemId: String): Result<Unit> = guarded {
        val item = currentItem(itemId) ?: return@guarded fail("지금 직업 아이템이 아니야")
        if (item.basic) return@guarded fail("지금 직업 아이템이 아니야")
        if (repo.hasItem(itemId)) return@guarded fail("이미 갖고 있어")
        if (repo.cashBalance() < item.price) return@guarded fail("캐시가 모자라")
        repo.addLedger(CashLedger(date = today(), delta = -item.price, reason = "PURCHASE"))
        repo.addPurchase(Purchase(itemId, item.cls.id, now()))
        Result.success(Unit)
    }

    suspend fun equip(itemId: String): Result<Unit> = guarded {
        val item = currentItem(itemId) ?: return@guarded fail("지금 직업 아이템이 아니야")
        if (!item.basic && !repo.hasItem(itemId)) return@guarded fail("아직 안 산 아이템이야")
        repo.putEquipped(Equipped(item.cls.id, item.slot.id, itemId))
        Result.success(Unit)
    }

    suspend fun unequip(slot: Slot): Result<Unit> = guarded {
        val cls = GameClass.of(repo.characterProfile()?.selectedClass) ?: return@guarded fail("직업을 먼저 골라줘")
        if (slot.clearable) repo.removeEquipped(cls.id, slot.id)
        else repo.putEquipped(Equipped(cls.id, slot.id, ItemCatalog.basic(cls, slot)!!.id))
        Result.success(Unit)
    }

    private suspend fun currentItem(itemId: String): Item? {
        val cls = GameClass.of(repo.characterProfile()?.selectedClass) ?: return null
        return ItemCatalog.byId(itemId)?.takeIf { it.cls == cls }
    }

    private fun fail(msg: String): Result<Unit> = Result.failure(IllegalStateException(msg))

    /** 잠금 확인과 쓰기를 한 트랜잭션에서 — 연타·동시 호출에도 한 번만 반영된다. */
    private suspend fun guarded(block: suspend () -> Result<Unit>): Result<Unit> = repo.inTransaction {
        if (repo.lockState().active) fail("잠금 중에는 바꿀 수 없어") else block()
    }
}
