package app.focuslock.character

import org.junit.Assert.*
import org.junit.Test

class BattleScriptTest {
    private val ranges = GameClass.values().map { it.range }
    private fun BattleFrame.target() = monsters.first { it.index == round }

    @Test fun monsterWalksInFromAfarAndStopsAtRange() {
        for (r in ranges) {
            val start = BattleScript.frame(0, r).target().distance
            val mid = BattleScript.frame(BattleScript.APPROACH_MS / 2, r).target().distance
            val end = BattleScript.frame(BattleScript.APPROACH_MS, r)
            assertTrue(start > mid && mid > r)
            assertEquals(r.toFloat(), end.target().distance, 0.01f)
            assertTrue(end.attacking)
        }
    }

    @Test fun rangesDifferWarriorShortestMageLongest() {
        assertTrue(GameClass.WARRIOR.range < GameClass.ROGUE.range && GameClass.ROGUE.range < GameClass.MAGE.range)
    }

    /** 직업 간 능력 차이 없음: 같은 시간에 같은 수를 쓰러뜨린다. */
    @Test fun killRateIsSameForEveryClass() {
        for (t in 0L..20_000L step 333) assertEquals(1, ranges.map { BattleScript.frame(t, it).round }.toSet().size)
    }

    @Test fun fallsOnHitAndThenSlidesBackWithTheGround() {
        val r = GameClass.WARRIOR.range
        val hit = BattleScript.APPROACH_MS + BattleScript.HIT_MS
        assertFalse(BattleScript.frame(hit - 1, r).target().down)
        assertTrue(BattleScript.frame(hit, r).target().down)
        val later = BattleScript.frame(BattleScript.ROUND_MS + 500, r).monsters.first { it.index == 0L }
        assertTrue(later.down && later.distance < r)
    }

    @Test fun worldIsContinuousAcrossRounds() {
        val r = GameClass.ROGUE.range
        val a = BattleScript.frame(BattleScript.ROUND_MS - 1, r)
        val b = BattleScript.frame(BattleScript.ROUND_MS, r)
        assertEquals(a.monsters.first { it.index == 1L }.distance, b.monsters.first { it.index == 1L }.distance, 0.5f)
        assertEquals(a.scroll, b.scroll, 0.5f)
    }

    @Test fun staysSaneAfterDays() {
        val f = BattleScript.frame(30L * 24 * 3600 * 1000, 40)
        assertTrue(f.scroll in 0f..BattleScript.SCROLL_WRAP.toFloat())
        assertTrue(f.monsters.isNotEmpty())
    }

    @Test fun mageCastsBareHandedOnlyWithoutStaff() {
        assertEquals(Pose.CAST2, attackPose(GameClass.MAGE, armed = false, step = 1))
        assertEquals(Pose.ATK2, attackPose(GameClass.MAGE, armed = true, step = 1))
        assertEquals(Pose.ATK2, attackPose(GameClass.WARRIOR, armed = false, step = 1))
    }

    @Test fun everyMageStaffHasItsOwnMagic() {
        val kinds = ItemCatalog.forClass(GameClass.MAGE, Slot.WEAPON).map { effectFor(GameClass.MAGE, it.id) }
        assertEquals(3, kinds.toSet().size)
        assertEquals("orb", effectFor(GameClass.MAGE, null))
        assertFalse("orb" in kinds)
    }
}
