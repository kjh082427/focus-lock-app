package app.focuslock.scene

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.focuslock.data.*
import app.focuslock.lock.SessionFinisher
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.ZoneId

@RunWith(RobolectricTestRunner::class)
class SceneServiceTest {
    private lateinit var db: AppDatabase
    private lateinit var repo: Repository
    private lateinit var svc: SceneService

    @Before fun setUp() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), AppDatabase::class.java)
            .allowMainThreadQueries().build()
        repo = Repository(db); svc = SceneService(repo, { "2026-12-27" }, { 1000L })
        runBlocking { repo.addLedger(CashLedger(date = "2026-12-27", delta = 1700, reason = "GOAL")) }
    }
    @After fun tearDown() = db.close()
    private suspend fun st() = svc.state().first()

    @Test fun startsInRpgWithEmptyRoom() = runBlocking {
        val s = st()
        assertEquals(SceneMode.RPG, s.mode); assertTrue(s.placed.isEmpty()); assertEquals("snow_hero_kid", s.picked(Group.HERO))
        assertEquals(SceneCatalog.basics, s.owned)
    }

    @Test fun modesShareCashAndKeepPurchases() = runBlocking {
        svc.setMode(SceneMode.CAT); assertTrue(svc.buy("cat_ball").isSuccess)
        svc.setMode(SceneMode.SNOW); assertTrue(svc.buy("snow_hero_penguin").isSuccess)
        var s = st()
        assertEquals(50L, s.balance); assertEquals("snow_hero_penguin", s.picked(Group.HERO))
        assertTrue(svc.buy("snow_scarf_green").isFailure) // 모자라면 안 산다
        svc.setMode(SceneMode.CAT); s = st()
        assertTrue("cat_ball" in s.owned); assertEquals(50L, s.balance)
    }

    @Test fun boughtFurnitureIsPlacedMovedStoredAndPlacedAgain() = runBlocking {
        svc.buy("cat_ball"); assertEquals(Furniture.of("cat_ball")!!.home, st().placed["cat_ball"])
        svc.place("cat_ball", Spot(100f, 200f)); assertEquals(Spot(100f, 200f), st().placed["cat_ball"])
        svc.store("cat_ball"); assertNull(st().placed["cat_ball"]); assertTrue("cat_ball" in st().owned)
        assertTrue(svc.place("cat_ball", Spot(120f, 210f)).isSuccess)
        assertTrue(svc.place("cat_sofa", Spot(120f, 210f)).isFailure) // 안 산 것
    }

    @Test fun doubleBuyChargesOnce() = runBlocking {
        svc.buy("cat_ball"); assertTrue(svc.buy("cat_ball").isFailure); assertEquals(1550L, st().balance)
    }

    @Test fun nothingChangesWhileLocked() = runBlocking {
        svc.buy("cat_ball"); repo.saveLockState(LockState(active = true))
        assertTrue(svc.setMode(SceneMode.CAT).isFailure); assertTrue(svc.buy("cat_rug").isFailure)
        assertTrue(svc.place("cat_ball", Spot(1f, 1f)).isFailure); assertTrue(svc.store("cat_ball").isFailure); assertTrue(svc.pick("cat_wall_violet").isFailure)
        assertEquals(1550L, st().balance)
    }

    @Test fun furnitureStaysInsideRoom() {
        Furniture.all.forEach { f ->
            for (s in listOf(Spot(-500f, -500f), Spot(900f, 900f), Spot(900f, -500f))) {
                val p = f.clamp(s); assertTrue(f.id, p.x in 0f..SCENE_W && p.y in 0f..SCENE_H)
                if (f.wall) assertTrue(p.y + f.h <= FLOOR_TOP) else assertTrue(p.y > FLOOR_TOP)
            }
            assertEquals(f.id, f.home, f.clamp(f.home)); assertNotNull(SceneCatalog.byId(f.id))
        }
        assertEquals(SceneCatalog.of(Group.FURNITURE).map { it.id }.toSet(), Furniture.all.map { it.id }.toSet())
    }

    @Test fun snowmanEvery30MinutesCarriesOver() = runBlocking {
        val fin = SessionFinisher(repo, ZoneId.of("Asia/Seoul")); val min = 60_000L
        suspend fun focus(m: Long) = fin.finish(LockState(active = true, startedAt = 1_700_000_000_000, focusedMs = m * min), 1_700_000_000_000 + m * min, EndReason.PIN)
        assertEquals(0, focus(60).snowmen); assertEquals(0L, st().villageMs) // RPG 모드에서는 쌓이지 않는다
        svc.setMode(SceneMode.SNOW)
        assertEquals(0, focus(20).snowmen); assertEquals(1, focus(15).snowmen); assertEquals(2, focus(60).snowmen)
        assertEquals(3, snowmenAt(st().villageMs)); assertEquals(5f, buildMinutes(st().villageMs), .01f)
    }

    @Test fun oldestSnowmanGivesUpItsSeat() {
        assertTrue(seated(0).isEmpty()); assertEquals(setOf(0, 1, 2), seated(3).values.toSet())
        val s = seated(11); assertEquals((3..10).toSet(), s.values.toSet()); assertEquals(8, s[0]); assertEquals(8, s.size)
    }

    @Test fun catVisitsWhatIsPlaced() {
        val empty = CatRoutine(emptyMap()); assertTrue(empty.steps.none { it.thing != null }); assertTrue(empty.steps.any { it.act == Act.SLEEP })
        val at = mapOf("cat_ball" to Spot(300f, 250f), "cat_wheel" to Spot(200f, 120f), "cat_tower" to Spot(20f, 290f), "cat_cushion" to Spot(390f, 290f))
        val r = CatRoutine(at)
        assertEquals(at.keys, r.steps.mapNotNull { it.thing }.toSet())
        r.steps.zipWithNext { a, b -> assertEquals(a.start + a.length, b.start, .001f) }
        var t = 0f; while (t < r.length * 2) { val p = r.at(t).at(t % r.length); assertTrue(p.x in 0f..SCENE_W && p.y in 0f..SCENE_H); t += .1f }
    }
}
