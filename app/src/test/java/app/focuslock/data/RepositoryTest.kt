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
}
