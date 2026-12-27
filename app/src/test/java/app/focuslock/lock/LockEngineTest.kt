package app.focuslock.lock

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.focuslock.data.*
import app.focuslock.settings.SettingsService
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

class FakeEnforcer(private val calls: MutableList<String> = mutableListOf()) : LockEnforcer {
    var started = 0; var ended = 0
    override fun onLockStarted() { started++ }
    override fun onLockEnded() { ended++; calls += "ended" }
}

class FakePolicy(private val calls: MutableList<String> = mutableListOf()) : NotificationPolicy {
    var current = "ORIGINAL"
    val applied = mutableListOf<Boolean>()
    val restored = mutableListOf<String?>()
    var failNextRestore = false
    override fun apply(notifOn: Boolean): String {
        applied += notifOn
        return current.also { current = "LOCKED_$notifOn" }
    }
    override fun restore(prev: String?) {
        calls += "restore"
        if (failNextRestore) { failNextRestore = false; throw IllegalStateException("crash") }
        restored += prev; prev?.let { current = it }
    }
}

class FakeScheduler : Scheduler {
    val scheduled = mutableListOf<Long>(); var cancelled = 0
    override fun scheduleEnd(atEpochMs: Long) { scheduled += atEpochMs }
    override fun cancelEnd() { cancelled++ }
}

@RunWith(RobolectricTestRunner::class)
class LockEngineTest {
    private val zone = ZoneId.of("Asia/Seoul")
    private val H = 3_600_000L
    private val MIN = 60_000L
    private lateinit var db: AppDatabase
    private lateinit var repo: Repository
    private lateinit var settings: SettingsService
    private val calls = mutableListOf<String>()
    private val enforcer = FakeEnforcer(calls)
    private val policy = FakePolicy(calls)
    private val scheduler = FakeScheduler()
    private var now = LocalDateTime.of(2026, 12, 5, 10, 0).atZone(zone).toInstant().toEpochMilli()
    private var elapsed = 1_000_000L
    private var boot = 3

    private var finished = 0

    private fun engine() = LockEngine(
        repo, settings, SessionFinisher(repo, zone), enforcer, policy, scheduler,
        { now }, { elapsed }, { boot }, { finished++ },
    )

    private fun advance(ms: Long) { now += ms; elapsed += ms }

    private fun sessionEndedAt() =
        db.openHelper.readableDatabase.query("SELECT endedAt FROM FocusSession").use { it.moveToFirst(); it.getLong(0) }

    private fun sessionCount() =
        db.openHelper.readableDatabase.query("SELECT COUNT(*) FROM FocusSession").use { it.moveToFirst(); it.getInt(0) }

    @Before fun setUp() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), AppDatabase::class.java)
            .allowMainThreadQueries().build()
        repo = Repository(db)
        settings = SettingsService(repo) { LocalDate.of(2026, 12, 5) }
        runBlocking { settings.setPin("1234", "1234") }
    }

    @After fun tearDown() = db.close()

    @Test fun onFinishedFiresOncePerEnd() = runBlocking {
        val e = engine()
        e.start(LockMode.UNLIMITED, null, true); advance(MIN)
        e.unlock("1234"); assertEquals(1, finished)
        e.start(LockMode.TIMED, 10 * MIN, true); advance(10 * MIN)
        assertFalse(e.tick()); assertEquals(2, finished)
        e.tick(); e.recover(); assertEquals(2, finished)
        e.start(LockMode.TIMED, 10 * MIN, true); advance(11 * MIN)
        e.recover(); e.recover(); assertEquals(3, finished)
    }

    @Test fun startTimedSideEffects() = runBlocking {
        val start = now
        assertTrue(engine().start(LockMode.TIMED, H, notifOn = false).isSuccess)
        val s = repo.lockState()
        assertTrue(s.active)
        assertEquals(LockMode.TIMED, s.mode)
        assertEquals(start, s.startedAt)
        assertEquals(start + H, s.endAt)
        assertFalse(s.notifOn)
        assertEquals(0L, s.focusedMs)
        assertEquals(elapsed, s.lastElapsed)
        assertEquals(boot, s.lastBootCount)
        assertEquals("ORIGINAL", s.prevDnd)
        assertEquals(listOf(false), policy.applied)
        assertEquals(1, enforcer.started)
        assertEquals(listOf(start + H), scheduler.scheduled)
    }

    @Test fun startUnlimitedSchedulesNothing() = runBlocking {
        assertTrue(engine().start(LockMode.UNLIMITED, null, notifOn = true).isSuccess)
        assertNull(repo.lockState().endAt)
        assertTrue(scheduler.scheduled.isEmpty())
    }

    @Test fun startFailures() = runBlocking {
        val e = engine()
        assertTrue(e.start(LockMode.TIMED, null, true).isFailure)
        assertTrue(e.start(LockMode.TIMED, 0, true).isFailure)
        assertTrue(e.start(LockMode.TIMED, -5, true).isFailure)
        assertFalse(repo.lockState().active)
        assertTrue(e.start(LockMode.UNLIMITED, null, true).isSuccess)
        assertTrue(e.start(LockMode.UNLIMITED, null, true).isFailure) // already active
        assertEquals(1, policy.applied.size)
    }

    @Test fun startFailsWithoutPin() = runBlocking {
        repo.saveSettings(repo.settings().copy(pinHash = null, pinSalt = null))
        assertTrue(engine().start(LockMode.UNLIMITED, null, true).isFailure)
        assertFalse(repo.lockState().active)
        assertEquals(0, enforcer.started)
    }

    @Test fun wrongPinManyTimesKeepsLock() = runBlocking {
        val e = engine()
        e.start(LockMode.UNLIMITED, null, true)
        repeat(50) { assertTrue(e.unlock("0000").isFailure) }
        assertTrue(repo.lockState().active)
        assertEquals(0, enforcer.ended)
        assertTrue(policy.restored.isEmpty())
        assertEquals(0, sessionCount())
    }

    @Test fun correctPinEndsAndRestores() = runBlocking {
        val e = engine()
        e.start(LockMode.TIMED, H, true)
        advance(20 * MIN)
        val r = e.unlock("1234").getOrThrow()
        assertEquals(20 * MIN, r.focusedMs)
        assertEquals(listOf<String?>("ORIGINAL"), policy.restored)
        assertEquals(1, scheduler.cancelled)
        assertEquals(1, enforcer.ended)
        assertFalse(repo.lockState().active)
        assertEquals(0L, repo.lockState().focusedMs)
        assertEquals(1, sessionCount())
        assertEquals(r, e.lastResult())
    }

    @Test fun recoverAfterEndAtFinishesOnce() = runBlocking {
        val start = now
        engine().start(LockMode.TIMED, H, true)
        advance(2 * H)
        val e = engine() // fresh process
        val r = e.recover()
        assertNotNull(r)
        assertEquals(H, r!!.focusedMs)
        assertEquals(start + H, sessionEndedAt())
        assertEquals(r, e.lastResult())
        assertNull(e.recover())
        assertNull(engine().recover())
        assertEquals(1, sessionCount())
        assertFalse(repo.lockState().active)
        assertEquals(listOf<String?>("ORIGINAL"), policy.restored)
    }

    @Test fun crashBeforeRestoreIsRepairedByRecover() = runBlocking {
        val e = engine()
        e.start(LockMode.UNLIMITED, null, true)
        advance(10 * MIN)
        policy.failNextRestore = true
        assertTrue(runCatching { e.unlock("1234") }.isFailure)
        assertEquals("ORIGINAL", repo.lockState().prevDnd) // kept for repair
        assertNull(engine().recover())
        assertEquals(listOf<String?>("ORIGINAL"), policy.restored)
        assertEquals(1, sessionCount())
        assertNull(repo.lockState().prevDnd)
        assertFalse(repo.lockState().active)
        assertNull(engine().recover())
        assertEquals(1, policy.restored.size)
    }

    @Test fun enforcementEndsBeforeRestoreEvenIfRestoreThrows() = runBlocking {
        val e = engine()
        e.start(LockMode.UNLIMITED, null, true)
        policy.failNextRestore = true
        assertTrue(runCatching { e.unlock("1234") }.isFailure)
        assertEquals(1, enforcer.ended) // LockFlag 꺼짐 — 닫힌 잠금 화면에 갇히지 않는다
        assertEquals(listOf("ended", "restore"), calls)
        assertFalse(repo.lockState().active)
    }

    @Test fun recoverActiveReappliesKeepingPrevDnd() = runBlocking {
        engine().start(LockMode.TIMED, H, true)
        advance(10 * MIN)
        val e = engine()
        assertNull(e.recover())
        val s = repo.lockState()
        assertTrue(s.active)
        assertEquals("ORIGINAL", s.prevDnd)
        assertEquals(10 * MIN, s.focusedMs)
        assertEquals(listOf(true, true), policy.applied)
        assertEquals(2, enforcer.started)
        assertEquals(s.endAt, scheduler.scheduled.last())
        e.unlock("1234")
        assertEquals(listOf<String?>("ORIGINAL"), policy.restored)
    }

    @Test fun recoverAfterRebootSkipsOffTime() = runBlocking {
        val e = engine()
        e.start(LockMode.UNLIMITED, null, true)
        advance(10 * MIN); e.tick()
        // phone off for 2h, then reboot: elapsed restarts near 0
        now += 2 * H
        boot += 1
        elapsed = 5 * MIN
        engine().recover()
        assertEquals(15 * MIN, repo.lockState().focusedMs)
    }

    @Test fun unlimitedNeverEndsViaTick() = runBlocking {
        val e = engine()
        e.start(LockMode.UNLIMITED, null, true)
        repeat(10) { advance(5 * H); e.tick() }
        assertTrue(repo.lockState().active)
        assertEquals(50 * H, repo.lockState().focusedMs)
        assertEquals(0, sessionCount())
    }

    @Test fun tickTimedEndsExactlyAtEndAt() = runBlocking {
        val e = engine()
        e.start(LockMode.TIMED, H, true)
        advance(H - 1); e.tick()
        assertTrue(repo.lockState().active)
        assertEquals(H - 1, repo.lockState().focusedMs)
        advance(1); e.tick()
        assertFalse(repo.lockState().active)
        assertEquals(H, e.lastResult()!!.focusedMs)
        e.tick()
        assertEquals(1, sessionCount())
    }

    @Test fun reapplyPolicyKeepsPrevDndAndSkipsWhenInactive() = runBlocking {
        val e = engine()
        assertFalse(e.reapplyPolicy { it })
        assertTrue(policy.applied.isEmpty())
        e.start(LockMode.UNLIMITED, null, false)
        policy.current = "USER_TURNED_OFF"
        assertTrue(e.reapplyPolicy { it })
        assertEquals(listOf(false, false), policy.applied)
        assertEquals("ORIGINAL", repo.lockState().prevDnd)
        assertFalse(e.reapplyPolicy { false })
        assertEquals(2, policy.applied.size)
    }

    @Test fun tickReportsActiveInsideMutex() = runBlocking {
        val e = engine()
        assertFalse(e.tick())
        e.start(LockMode.TIMED, H, true)
        advance(10 * MIN)
        assertTrue(e.tick())
        advance(H)
        assertFalse(e.tick()) // TIMEOUT tick
        assertFalse(e.tick())
        assertEquals(1, sessionCount())
    }

    @Test fun recoverActiveReportsStateInsideMutex() = runBlocking {
        assertFalse(engine().recoverActive())
        engine().start(LockMode.TIMED, H, true)
        advance(10 * MIN)
        assertTrue(engine().recoverActive())
        advance(H)
        assertFalse(engine().recoverActive())
        assertEquals(1, sessionCount())
        assertFalse(repo.lockState().active)
    }

    @Test fun allowedAppTimeIsReportedButStillCounts() = runBlocking {
        var used = 99 * MIN // 잠금 전에 남은 값은 버려야 한다
        val e = LockEngine(repo, settings, SessionFinisher(repo, zone), enforcer, policy, scheduler, { now }, { elapsed }, { boot }, {}, { used.also { used = 0 } })
        e.start(LockMode.UNLIMITED, null, true)
        advance(10 * MIN); used = 4 * MIN; e.tick()
        advance(10 * MIN); used = 3 * MIN
        val r = e.unlock("1234").getOrThrow()
        assertEquals(20 * MIN, r.focusedMs); assertEquals(7 * MIN, r.allowedMs)
        e.start(LockMode.TIMED, 5 * MIN, true); used = 2 * MIN; advance(6 * MIN); e.tick()
        assertEquals(2 * MIN, e.lastResult()!!.allowedMs); assertEquals(5 * MIN, e.lastResult()!!.focusedMs)
    }
}
