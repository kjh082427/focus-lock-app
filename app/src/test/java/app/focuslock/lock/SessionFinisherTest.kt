package app.focuslock.lock

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.focuslock.data.*
import app.focuslock.domain.messageFor
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.LocalDateTime
import java.time.ZoneId

@RunWith(RobolectricTestRunner::class)
class SessionFinisherTest {
    private val zone = ZoneId.of("Asia/Seoul")
    private val H = 3_600_000L
    private lateinit var db: AppDatabase
    private lateinit var repo: Repository
    private lateinit var fin: SessionFinisher

    private fun ms(m: Int, d: Int, h: Int, min: Int = 0) =
        LocalDateTime.of(2026, m, d, h, min).atZone(zone).toInstant().toEpochMilli()

    private fun state(startedAt: Long, focused: Long) =
        LockState(active = true, startedAt = startedAt, focusedMs = focused)

    private suspend fun finish(startedAt: Long, focused: Long) =
        fin.finish(state(startedAt, focused), startedAt + focused, EndReason.PIN)

    @Before fun setUp() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), AppDatabase::class.java)
            .allowMainThreadQueries().build()
        repo = Repository(db)
        fin = SessionFinisher(repo, zone)
        runBlocking { repo.saveSettings(repo.settings().copy(dailyGoalMs = H)) }
    }

    @After fun tearDown() = db.close()

    @Test fun a_goalReachedAwardsStarAndCash() = runBlocking {
        val r = finish(ms(12, 5, 10), H)
        assertTrue(r.starAwarded); assertEquals(100, r.cashAwarded)
        assertEquals(100L, repo.cashBalance())
        assertTrue(repo.dailyRecord("2026-12-05")!!.starAwarded)
    }

    @Test fun b_secondSessionSameDayNoSecondAward() = runBlocking {
        finish(ms(12, 5, 10), H)
        val r = finish(ms(12, 5, 14), H)
        assertFalse(r.starAwarded); assertEquals(0, r.cashAwarded)
        assertEquals(2 * H, r.todayTotalMs)
        assertEquals(100L, repo.cashBalance())
    }

    @Test fun c_consecutiveDayPays110() = runBlocking {
        finish(ms(12, 4, 10), H)
        val r = finish(ms(12, 5, 10), H)
        assertEquals(110, r.cashAwarded)
        assertEquals(2, repo.dailyRecord("2026-12-05")!!.streakDay)
        assertEquals(210L, repo.cashBalance())
    }

    @Test fun d_gapResetsTo100() = runBlocking {
        finish(ms(12, 3, 10), H)
        finish(ms(12, 4, 10), 10 * 60_000L) // missed goal
        val r = finish(ms(12, 5, 10), H)
        assertEquals(100, r.cashAwarded)
        assertEquals(1, repo.dailyRecord("2026-12-05")!!.streakDay)
    }

    @Test fun e_midnightSessionBelongsToStartDate() = runBlocking {
        finish(ms(12, 1, 23), 2 * H)
        assertEquals(2 * H, repo.dailyRecord("2026-12-01")!!.totalMs)
        assertNull(repo.dailyRecord("2026-12-02"))
    }

    @Test fun f_capAt15hButMessageUncapped() = runBlocking {
        repo.saveDaily(DailyRecord("2026-12-05", totalMs = 14 * H, goalMs = H))
        val r = finish(ms(12, 5, 1), 3 * H)
        assertEquals(15 * H, r.todayTotalMs)
        assertEquals(15 * H, repo.dailyRecord("2026-12-05")!!.totalMs)
        assertEquals(messageFor(3 * H), r.message)
        assertEquals(3 * H, r.focusedMs)
    }

    @Test fun g_belowGoalNoAwardButSaved() = runBlocking {
        val r = finish(ms(12, 5, 10), H / 2)
        assertFalse(r.starAwarded); assertEquals(0, r.cashAwarded)
        assertEquals(0L, repo.cashBalance())
        assertEquals(H / 2, repo.dailyRecord("2026-12-05")!!.totalMs)
        assertEquals(H, repo.dailyRecord("2026-12-05")!!.goalMs)
    }
}
