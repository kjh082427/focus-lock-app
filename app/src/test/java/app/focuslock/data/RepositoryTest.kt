package app.focuslock.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.flow.first
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.YearMonth

@RunWith(RobolectricTestRunner::class)
class RepositoryTest {
    private lateinit var db: AppDatabase
    private lateinit var repo: Repository

    @Before fun setUp() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), AppDatabase::class.java)
            .allowMainThreadQueries().build()
        repo = Repository(db)
    }

    @After fun tearDown() = db.close()

    @Test fun cashBalanceIsLedgerSum() = runBlocking {
        assertEquals(0L, repo.cashBalance())
        repo.addLedger(CashLedger(date = "2026-12-01", delta = 100, reason = "GOAL"))
        repo.addLedger(CashLedger(date = "2026-12-02", delta = 110, reason = "GOAL"))
        repo.addLedger(CashLedger(date = "2026-12-03", delta = -50, reason = "PURCHASE"))
        assertEquals(160L, repo.cashBalance())
        assertEquals(160L, repo.cashBalanceFlow().first())
    }

    @Test fun monthQueryReturnsOnlyThatMonth() = runBlocking {
        listOf("2026-11-30", "2026-12-01", "2026-12-31", "2027-01-01").forEach {
            repo.saveDaily(DailyRecord(date = it, totalMs = 1, goalMs = 2))
        }
        val got = repo.dailyRecordsInMonth(YearMonth.of(2026, 12)).first().map { it.date }
        assertEquals(listOf("2026-12-01", "2026-12-31"), got)
    }

    @Test fun defaultsOnFirstRead() = runBlocking {
        assertFalse(repo.lockState().active)
        assertEquals(2 * 60 * 60 * 1000L, repo.settings().dailyGoalMs)
        repo.saveLockState(repo.lockState().copy(active = true))
        assertTrue(repo.lockState().active)
    }

    @Test fun lockStateFlowReflectsSave() = runBlocking {
        assertNull(repo.lockStateFlow().first())
        repo.saveLockState(LockState(active = true))
        assertTrue(repo.lockStateFlow().first()!!.active)
    }

    @Test fun inTransactionReturnsValue() = runBlocking {
        val r = repo.inTransaction {
            repo.addLedger(CashLedger(date = "2026-12-01", delta = 5, reason = "GOAL"))
            repo.cashBalance()
        }
        assertEquals(5L, r)
    }

    @Test fun characterTablesRoundTrip() = runBlocking {
        assertNull(repo.characterProfile())
        repo.saveCharacterProfile(CharacterProfile(selectedClass = "mage", gender = "female"))
        assertEquals("mage", repo.characterProfile()?.selectedClass)
        assertEquals("female", repo.characterProfile()?.gender)
        assertEquals("mage", repo.characterProfileFlow().first()?.selectedClass)
        assertEquals("female", repo.characterProfileFlow().first()?.gender)

        repo.putEquipped(Equipped("mage", "head", "mage_head_a"))
        repo.putEquipped(Equipped("mage", "head", "mage_head_b"))
        assertEquals(listOf(Equipped("mage", "head", "mage_head_b")), repo.equipped("mage"))
        repo.removeEquipped("mage", "head")
        assertTrue(repo.equipped("mage").isEmpty())

        repo.addPurchase(Purchase("mage_head_a", "mage", 1L))
        assertTrue(repo.hasItem("mage_head_a"))
        assertEquals(listOf("mage_head_a"), repo.ownedItems("mage"))
        assertEquals(listOf("mage_head_a"), repo.ownedItemsFlow("mage").first())
        assertTrue(runCatching { repo.addPurchase(Purchase("mage_head_a", "mage", 2L)) }.isFailure)

        repo.addLedger(CashLedger(date = "2026-12-01", delta = 300, reason = "V2_BONUS"))
        assertEquals(1, repo.ledgerCount("V2_BONUS"))
    }
}
