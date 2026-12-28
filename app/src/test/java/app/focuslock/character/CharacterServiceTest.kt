package app.focuslock.character

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.focuslock.data.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class CharacterServiceTest {
    private lateinit var db: AppDatabase
    private lateinit var repo: Repository
    private lateinit var svc: CharacterService
    private val W = GameClass.WARRIOR
    private val sword = "warrior_weapon_ironsword"

    @Before fun setUp() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), AppDatabase::class.java)
            .allowMainThreadQueries().build()
        repo = Repository(db)
        svc = CharacterService(repo, { "2026-12-20" }, { 1000L })
    }

    @After fun tearDown() = db.close()

    private suspend fun st() = svc.state().first()

    @Test fun firstChoiceEquipsBasicAndGrants300() = runBlocking {
        assertTrue(svc.chooseClass(W, Gender.MALE).isSuccess)
        val s = st()
        assertEquals(W, s.cls); assertEquals(Gender.MALE, s.gender)
        assertEquals(mapOf(Slot.BODY to "warrior_body_basic", Slot.FEET to "warrior_feet_basic"), s.equipped)
        assertEquals(300L, s.balance)
        assertTrue("warrior_body_basic" in s.owned)
    }

    @Test fun bonusGrantedOnlyOnce() = runBlocking {
        svc.chooseClass(W, Gender.MALE); svc.chooseClass(GameClass.ROGUE, Gender.MALE); svc.chooseClass(W, Gender.MALE)
        assertEquals(1, repo.ledgerCount("V2_BONUS"))
        assertEquals(300L, repo.cashBalance())
    }

    @Test fun switchKeepsEachClassEquipment() = runBlocking {
        svc.chooseClass(W, Gender.MALE); svc.buy(sword); svc.equip(sword)
        svc.chooseClass(GameClass.ROGUE, Gender.MALE)
        assertNull(st().equipped[Slot.WEAPON])
        svc.chooseClass(W, Gender.MALE)
        assertEquals(sword, st().equipped[Slot.WEAPON])
    }

    @Test fun genderChangeKeepsEquipment() = runBlocking {
        svc.chooseClass(W, Gender.MALE); svc.buy(sword); svc.equip(sword)
        assertTrue(svc.chooseClass(W, Gender.FEMALE).isSuccess)
        val s = st()
        assertEquals(Gender.FEMALE, s.gender); assertEquals(sword, s.equipped[Slot.WEAPON])
        assertEquals(1, repo.ledgerCount("V2_BONUS"))
    }

    @Test fun buyChargesAndRecords() = runBlocking {
        svc.chooseClass(W, Gender.MALE)
        val p = ItemCatalog.byId(sword)!!.price
        assertTrue(svc.buy(sword).isSuccess)
        assertEquals(300 - p, st().balance)
        assertTrue(sword in st().owned)
        assertNull(st().equipped[Slot.WEAPON])
    }

    @Test fun buyTwiceChargesOnce() = runBlocking {
        svc.chooseClass(W, Gender.MALE)
        assertTrue(svc.buy(sword).isSuccess)
        assertEquals("이미 갖고 있습니다", svc.buy(sword).exceptionOrNull()?.message)
        assertEquals(1, repo.ledgerCount("PURCHASE"))
        assertEquals(1, repo.ownedItems("warrior").size)
    }

    @Test fun buyFailsWhenInsufficient() = runBlocking {
        svc.chooseClass(W, Gender.MALE)
        assertEquals("캐시가 모자랍니다", svc.buy("warrior_weapon_longsword").exceptionOrNull()?.message)
        assertEquals(300L, repo.cashBalance())
    }

    @Test fun buyRejectsOtherClassItem() = runBlocking {
        svc.chooseClass(W, Gender.MALE)
        assertEquals("지금 직업의 아이템이 아닙니다", svc.buy("rogue_weapon_dagger").exceptionOrNull()?.message)
        assertEquals(0, repo.ledgerCount("PURCHASE"))
    }

    @Test fun equipRequiresOwnership() = runBlocking {
        svc.chooseClass(W, Gender.MALE)
        assertEquals("아직 사지 않은 아이템입니다", svc.equip(sword).exceptionOrNull()?.message)
        assertTrue(svc.equip("warrior_body_basic").isSuccess)
    }

    @Test fun unequipHeadEmptiesButBodyRevertsToBasic() = runBlocking {
        db.ledger().add(CashLedger(date = "2026-12-20", delta = 5000, reason = "GOAL"))
        svc.chooseClass(W, Gender.MALE)
        svc.buy("warrior_head_mailcoif"); svc.equip("warrior_head_mailcoif")
        svc.buy("warrior_body_leather"); svc.equip("warrior_body_leather")
        assertTrue(svc.unequip(Slot.HEAD).isSuccess); assertTrue(svc.unequip(Slot.BODY).isSuccess)
        val s = st()
        assertNull(s.equipped[Slot.HEAD]); assertEquals("warrior_body_basic", s.equipped[Slot.BODY])
    }

    @Test fun actionsRejectedWhileLocked() = runBlocking {
        svc.chooseClass(W, Gender.MALE)
        repo.saveLockState(LockState(active = true))
        val before = repo.cashBalance()
        assertTrue(svc.chooseClass(GameClass.ROGUE, Gender.FEMALE).isFailure)
        assertTrue(svc.buy(sword).isFailure)
        assertTrue(svc.equip("warrior_body_basic").isFailure)
        assertTrue(svc.unequip(Slot.BODY).isFailure)
        assertEquals(before, repo.cashBalance())
        assertEquals(W, st().cls); assertEquals(0, repo.ownedItems("warrior").size)
    }
}
