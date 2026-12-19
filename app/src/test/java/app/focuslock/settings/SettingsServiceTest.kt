package app.focuslock.settings

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.focuslock.data.*
import app.focuslock.domain.MAX_DAY_MS
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
class SettingsServiceTest {
    private lateinit var db: AppDatabase
    private lateinit var repo: Repository
    private var today = LocalDate.of(2026, 12, 19)
    private lateinit var svc: SettingsService
    private val H = 60 * 60 * 1000L

    @Before fun setUp() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), AppDatabase::class.java)
            .allowMainThreadQueries().build()
        repo = Repository(db)
        svc = SettingsService(repo) { today }
    }

    @After fun tearDown() = db.close()

    @Test fun pinRoundTrip() = runBlocking {
        assertFalse(svc.hasPin())
        assertFalse(svc.checkPin("1234"))
        assertTrue(svc.setPin("1234", "1234").isSuccess)
        assertTrue(svc.hasPin())
        assertTrue(svc.checkPin("1234"))
        assertFalse(svc.checkPin("0000"))
        assertFalse(svc.checkPin("0000"))
        assertTrue(svc.checkPin("1234")) // 오입력 제한 없음
    }

    @Test fun invalidPinRejectedAndUnchanged() = runBlocking {
        svc.setPin("1234", "1234")
        val before = repo.settings()
        listOf("12a4" to "12a4", "1234" to "1235", "123" to "123", "12345" to "12345", "١٢٣٤" to "١٢٣٤")
            .forEach { (p, c) -> assertTrue("$p/$c", svc.setPin(p, c).isFailure) }
        assertEquals(before, repo.settings())
    }

    @Test fun pinResetWithoutCurrentPin() = runBlocking {
        svc.setPin("1234", "1234")
        assertTrue(svc.setPin("5678", "5678").isSuccess)
        assertTrue(svc.checkPin("5678"))
        assertFalse(svc.checkPin("1234"))
    }

    @Test fun goalChangeOncePerDay() = runBlocking {
        assertTrue(svc.setDailyGoal(3 * H).isSuccess)
        assertEquals(3 * H, repo.settings().dailyGoalMs)
        assertEquals("2026-12-19", repo.settings().goalChangedDate)
        assertTrue(svc.setDailyGoal(4 * H).isFailure)
        assertEquals(3 * H, repo.settings().dailyGoalMs)
        today = today.plusDays(1)
        assertTrue(svc.setDailyGoal(4 * H).isSuccess)
        assertEquals(4 * H, repo.settings().dailyGoalMs)
    }

    @Test fun goalOutOfRangeRejected() = runBlocking {
        val before = repo.settings()
        assertTrue(svc.setDailyGoal(0).isFailure)
        assertTrue(svc.setDailyGoal(-1).isFailure)
        assertTrue(svc.setDailyGoal(16 * H).isFailure)
        assertEquals(before, repo.settings())
        assertTrue(svc.setDailyGoal(MAX_DAY_MS).isSuccess)
    }

    @Test fun pinAndGoalRefusedWhileLocked() = runBlocking {
        svc.setPin("1234", "1234")
        val before = repo.settings()
        repo.saveLockState(LockState(active = true))
        assertTrue(svc.setPin("5678", "5678").isFailure)
        assertEquals("잠금 중에는 변경할 수 없습니다", svc.setDailyGoal(3 * H).exceptionOrNull()?.message)
        assertEquals(before, repo.settings())
        assertTrue(svc.checkPin("1234"))
        repo.saveLockState(LockState())
        assertTrue(svc.setPin("5678", "5678").isSuccess)
        assertTrue(svc.setDailyGoal(3 * H).isSuccess)
        assertEquals(3 * H, repo.settings().dailyGoalMs)
    }

    @Test fun goalUpdatesTodayRecordOnly() = runBlocking {
        repo.saveDaily(DailyRecord("2026-12-18", totalMs = 1, goalMs = 2 * H))
        repo.saveDaily(DailyRecord("2026-12-19", totalMs = 5, goalMs = 2 * H, starAwarded = true))
        svc.setDailyGoal(3 * H)
        assertEquals(2 * H, repo.dailyRecord("2026-12-18")!!.goalMs)
        val t = repo.dailyRecord("2026-12-19")!!
        assertEquals(3 * H, t.goalMs)
        assertEquals(5L, t.totalMs)
        assertTrue(t.starAwarded)
    }
}
